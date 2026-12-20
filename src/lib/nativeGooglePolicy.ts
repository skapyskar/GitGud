// Only claims already cryptographically verified by Google Auth Library belong here.
export const androidGoogleClientId = "727135514232-a4fusjig2mao6gvi0t51ffjqqd8l5u9j.apps.googleusercontent.com";
export const nativeGoogleSecretPattern = /^[A-Za-z0-9_-]{43}$/;
export function validGoogleServerClientId(value: unknown): value is string {
  return typeof value === "string" && /^[0-9]+-[A-Za-z0-9_-]+\.apps\.googleusercontent\.com$/.test(value) &&
    value !== androidGoogleClientId && value.startsWith("727135514232-");
}
export function verifiedNativeGoogleIdentity(value: unknown, audience: string, now = Date.now()) {
  if (!validGoogleServerClientId(audience) || !value || typeof value !== "object") return null;
  const p = value as Record<string, unknown>;
  if (p.aud !== audience || !["accounts.google.com", "https://accounts.google.com"].includes(String(p.iss)) ||
    (p.azp !== undefined && p.azp !== audience && p.azp !== androidGoogleClientId) ||
    typeof p.sub !== "string" || !p.sub || p.sub.length > 255 ||
    typeof p.exp !== "number" || !Number.isFinite(p.exp) || p.exp * 1000 <= now ||
    typeof p.nonce !== "string" || !nativeGoogleSecretPattern.test(p.nonce)) return null;
  return { sub: p.sub, nonce: p.nonce,
    email: p.email_verified === true && typeof p.email === "string" && p.email.length <= 254 && p.email.includes("@") ? p.email.toLowerCase() : null,
    name: typeof p.name === "string" ? p.name.slice(0, 120) : null };
}
