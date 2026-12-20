import { setMeta } from "../src/lib/offline/db";
import { registerPlugin } from "@capacitor/core";
import { recordSkarDiagnostic, type DiagnosticRoute } from "../src/lib/voice/diagnostics";

interface NativeRequest {
  request(options: { path: string; method?: string; account?: string; body?: string; approval?: boolean }):
    Promise<{ status: number; body: string }>;
  openGoogleSignIn(options: { challenge: string }): Promise<void>;
  nativeGoogleSignIn(options: { serverClientId: string; nonce: string }): Promise<{ idToken: string }>;
  clearSession(): Promise<void>;
}
const api = registerPlugin<NativeRequest>("GitGudApi");
export const activeKey = "gitgud.mobile.account";
const browserFetch = globalThis.fetch.bind(globalThis);

function waitForNativeRequest<T>(request: Promise<T>, signal?: AbortSignal | null): Promise<T> {
  if (!signal) return request;
  return new Promise((resolve, reject) => {
    const abort = () => reject(signal.reason);
    signal.addEventListener("abort", abort, { once: true });
    if (signal.aborted) abort();
    void request.then(resolve, reject).finally(() => signal.removeEventListener("abort", abort));
  });
}

export function installMobileTransport() {
  globalThis.fetch = async (input, init) => {
    if (typeof input !== "string" || !input.startsWith("/api/")) return browserFetch(input, init);
    init?.signal?.throwIfAborted();
    const headers = new Headers(init?.headers);
    const started = performance.now();
    const path = input.split("?", 1)[0];
    const measuredRoute: DiagnosticRoute | null = path === "/api/auth/complete-profile" ? "account" : path === "/api/fam/mine" ? "fam-list" : /^\/api\/fam\/[^/]+$/.test(path) ? "fam-detail" : path === "/api/sync/pull" ? "sync-pull" : path === "/api/sync/push" ? "sync-push" : path === "/api/assistant/rules" ? "rules" : path === "/api/sync/realtime-token" ? "realtime-token" : null;
    const account = headers.get("X-GitGud-Account") ?? localStorage.getItem(activeKey) ?? undefined;
    const measure = (status?: number) => {
      if (!measuredRoute || !account || account !== localStorage.getItem(activeKey)) return;
      recordSkarDiagnostic(account, { kind: "api", route: measuredRoute, durationMs: Math.min(600_000, Math.max(0, Math.round(performance.now() - started))),
        outcome: status === undefined ? (init?.signal?.aborted ? "cancelled" : "failed") : status >= 200 && status < 300 ? "succeeded" : "failed", ...(status === undefined ? {} : { httpStatus: status }) });
    };
    let reply: Awaited<ReturnType<NativeRequest["request"]>>;
    try {
      reply = await waitForNativeRequest(api.request({ path: input, method: init?.method ?? "GET",
        body: typeof init?.body === "string" ? init.body : undefined, account,
        approval: headers.get("X-GitGud-Approval") === "user" }), init?.signal);
    } catch (error) { measure(); throw error; }
    measure(reply.status);
    if (reply.status === 401 && account === (localStorage.getItem(activeKey) ?? undefined) && !["/api/auth/credentials-login", "/api/auth/signup", "/api/auth/mobile-exchange"].includes(input)) {
      window.dispatchEvent(new Event("gitgud:reauthenticate"));
    }
    return new Response(reply.status === 204 ? null : reply.body, { status: reply.status });
  };
}

function base64Url(bytes: Uint8Array) {
  return btoa(String.fromCharCode(...bytes)).replaceAll("+", "-").replaceAll("/", "_").replace(/=+$/, "");
}
const googlePendingKey = "gitgud.mobile.google-sign-in";

export async function checkMobileBackend() {
  if (!navigator.onLine) throw new Error("You're offline. Connect to sign in or load your account.");
  const response = await fetch("/api/mobile/health");
  if (response.status === 404) throw new Error("The live GitGud site still needs the Android backend update.");
  const body = await response.json().catch(() => null);
  if (body?.status === "schema_pending") throw new Error("GitGud's database update is still pending. Try again after the migration.");
  if (!response.ok || body?.status !== "ready") throw new Error("GitGud's server is temporarily unavailable. Try again shortly.");
}

export async function nativeGoogleSignIn() {
  cancelGoogleSignIn();
  if (!navigator.onLine) throw new Error("Connect to the internet to sign in with Google.");
  const verifier = base64Url(crypto.getRandomValues(new Uint8Array(32)));
  const challenge = base64Url(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(verifier))));
  const response = await fetch("/api/auth/mobile-exchange", { method: "POST", body: JSON.stringify({ mode: "native-google-challenge", challenge }) });
  const config = await response.json().catch(() => null);
  if (!response.ok || typeof config?.serverClientId !== "string" || typeof config?.nonce !== "string") {
    throw new Error("Native Google sign-in is not available on this server yet. Use credentials or the browser fallback.");
  }
  const { idToken } = await api.nativeGoogleSignIn({ serverClientId: config.serverClientId, nonce: config.nonce });
  if (!idToken) throw new Error("Google did not return a sign-in token.");
  return fetch("/api/auth/mobile-exchange", { method: "POST", body: JSON.stringify({ mode: "native-google-exchange", idToken, verifier }) });
}

export async function openGoogleSignIn() {
  const verifier = base64Url(crypto.getRandomValues(new Uint8Array(32)));
  const challenge = base64Url(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(verifier))));
  localStorage.setItem(googlePendingKey, JSON.stringify({ verifier, challenge }));
  try {
    await api.openGoogleSignIn({ challenge });
  } catch (error) {
    localStorage.removeItem(googlePendingKey);
    throw error;
  }
}

export function cancelGoogleSignIn() {
  localStorage.removeItem(googlePendingKey);
}

export async function finishGoogleSignIn(link: string) {
  const url = new URL(link);
  if (url.protocol !== "com.gitgud.app:" || url.host !== "auth" || url.pathname) return null;
  const pending = localStorage.getItem(googlePendingKey);
  if (!pending) return null;
  const { verifier, challenge } = JSON.parse(pending);
  const code = url.searchParams.get("code");
  if (!code || url.searchParams.get("challenge") !== challenge) return null;
  localStorage.removeItem(googlePendingKey);
  return fetch("/api/auth/mobile-exchange", { method: "POST", body: JSON.stringify({ code, verifier }) });
}

export async function signOut() {
  const account = localStorage.getItem(activeKey);
  try {
    if (navigator.onLine) await fetch("/api/auth/mobile-logout", { method: "POST" });
  } finally {
    await api.clearSession();
    if (account) await setMeta(account, "famPreviewV1", null).catch(() => {});
    localStorage.removeItem(activeKey);
    localStorage.removeItem(googlePendingKey);
    location.reload();
  }
}

export function useRouter() {
  return {
    refresh: () => window.dispatchEvent(new Event("gitgud:sync-updated")),
    replace: (url: string) => history.replaceState(null, "", url),
  };
}

export function useSearchParams() { return new URLSearchParams(location.search); }
