export const SKAR_DIAGNOSTIC_RETENTION_MS = 7 * 24 * 60 * 60 * 1000;
export const SKAR_DIAGNOSTIC_MAX_EVENTS = 200;

export type SkarDiagnosticKind = "wake" | "recognition" | "chat" | "workflow" | "sync" | "api";
export type DiagnosticRoute = "account" | "fam-list" | "fam-detail" | "sync-pull" | "sync-push" | "rules" | "realtime-token";
export type SkarDiagnosticOutcome = "started" | "succeeded" | "failed" | "pending" | "cancelled" | "unknown" | "unsupported";
export type SkarDiagnosticCode = "permission" | "timeout" | "no-speech" | "network" | "provider" | "other";
export interface SkarDiagnosticEvent {
  at: number;
  kind: SkarDiagnosticKind;
  outcome: SkarDiagnosticOutcome;
  requestId?: string;
  correlationId?: string;
  code?: SkarDiagnosticCode;
  route?: DiagnosticRoute;
  durationMs?: number;
  httpStatus?: number;
}

const KINDS = new Set<SkarDiagnosticKind>(["wake", "recognition", "chat", "workflow", "sync", "api"]);
const ROUTES = new Set<DiagnosticRoute>(["account", "fam-list", "fam-detail", "sync-pull", "sync-push", "rules", "realtime-token"]);
function safeTiming(event: Record<string, unknown>) {
  if (event.kind !== "api" || !ROUTES.has(event.route as DiagnosticRoute) || typeof event.durationMs !== "number" || !Number.isSafeInteger(event.durationMs) || event.durationMs < 0 || event.durationMs > 600_000) return {};
  return { route: event.route as DiagnosticRoute, durationMs: event.durationMs, ...(typeof event.httpStatus === "number" && Number.isSafeInteger(event.httpStatus) && event.httpStatus >= 100 && event.httpStatus <= 599 ? { httpStatus: event.httpStatus } : {}) };
}
const OUTCOMES = new Set<SkarDiagnosticOutcome>(["started", "succeeded", "failed", "pending", "cancelled", "unknown", "unsupported"]);
const CODES = new Set<SkarDiagnosticCode>(["permission", "timeout", "no-speech", "network", "provider", "other"]);
const SAFE_ID = /^[A-Za-z0-9_-]{8,100}$/;

function keys(accountId: string) {
  const account = encodeURIComponent(accountId.slice(0, 160));
  return { enabled: `gitgud-skar-diagnostics-enabled:${account}`, events: `gitgud-skar-diagnostics-events:${account}` };
}

function normalizeEvents(value: unknown, now: number): SkarDiagnosticEvent[] {
  if (!Array.isArray(value)) return [];
  return value.flatMap(item => {
    if (!item || typeof item !== "object") return [];
    const event = item as Record<string, unknown>;
    if (!Number.isSafeInteger(event.at) || Number(event.at) > now || now - Number(event.at) > SKAR_DIAGNOSTIC_RETENTION_MS ||
      !KINDS.has(event.kind as SkarDiagnosticKind) || !OUTCOMES.has(event.outcome as SkarDiagnosticOutcome)) return [];
    return [{
      at: Number(event.at), kind: event.kind as SkarDiagnosticKind, outcome: event.outcome as SkarDiagnosticOutcome, ...safeTiming(event),
      ...(typeof event.requestId === "string" && SAFE_ID.test(event.requestId) ? { requestId: event.requestId } : {}),
      ...(typeof event.correlationId === "string" && SAFE_ID.test(event.correlationId) ? { correlationId: event.correlationId } : {}),
      ...(typeof event.code === "string" && CODES.has(event.code as SkarDiagnosticCode) ? { code: event.code as SkarDiagnosticCode } : {}),
    }];
  }).sort((a, b) => a.at - b.at).slice(-SKAR_DIAGNOSTIC_MAX_EVENTS);
}

/** Local, account-scoped, consent-gated diagnostics. Never accepts free-form content. */
export function createSkarDiagnostics(storage: Pick<Storage, "getItem" | "setItem" | "removeItem">, accountId: string,
  clock: () => number = Date.now) {
  if (!accountId || accountId.length > 160) throw new Error("Invalid diagnostics account scope.");
  const scoped = keys(accountId);
  const enabled = () => storage.getItem(scoped.enabled) === "1";
  const setEnabled = (value: boolean) => value ? storage.setItem(scoped.enabled, "1") : storage.setItem(scoped.enabled, "0");
  const read = () => {
    try { return normalizeEvents(JSON.parse(storage.getItem(scoped.events) ?? "[]"), clock()); }
    catch { return []; }
  };
  const record = (event: Omit<SkarDiagnosticEvent, "at">) => {
    if (!enabled() || !KINDS.has(event.kind) || !OUTCOMES.has(event.outcome)) return;
    const safe: SkarDiagnosticEvent = {
      at: clock(), kind: event.kind, outcome: event.outcome, ...safeTiming({ ...event }),
      ...(event.requestId && SAFE_ID.test(event.requestId) ? { requestId: event.requestId } : {}),
      ...(event.correlationId && SAFE_ID.test(event.correlationId) ? { correlationId: event.correlationId } : {}),
      ...(event.code && CODES.has(event.code) ? { code: event.code } : {}),
    };
    storage.setItem(scoped.events, JSON.stringify([...read(), safe].slice(-SKAR_DIAGNOSTIC_MAX_EVENTS)));
  };
  const clear = () => storage.removeItem(scoped.events);
  return { enabled, setEnabled, read, record, clear };
}

export function recordSkarDiagnostic(accountId: string | undefined, event: Omit<SkarDiagnosticEvent, "at">) {
  if (typeof window === "undefined" || !accountId) return;
  try { createSkarDiagnostics(window.localStorage, accountId).record(event); } catch { /* Diagnostics must never affect assistant behavior. */ }
}
