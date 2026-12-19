"use client";

import { useEffect, useState, type FormEvent } from "react";
import { validatePassword } from "@/lib/password";
import { normalizeUsername, validateUsername } from "@/lib/username";
import { inputCls, labelCls, HudButton } from "./ui";

type Profile = { username: string | null; hasPassword: boolean; recentOAuth: boolean };

export default function AccountCredentials({ userId, onSaved }: { userId: string; onSaved?: () => void }) {
  // Keyed by account at each mount; no credential values are cached or persisted.
  const [profile, setProfile] = useState<Profile | null>(null);
  const [username, setUsername] = useState("");
  const [currentPassword, setCurrentPassword] = useState("");
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [show, setShow] = useState(false);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    void (async () => {
      try {
        const res = await fetch("/api/auth/complete-profile", { headers: { "X-GitGud-Account": userId }, cache: "no-store", signal: controller.signal });
        const data = await res.json();
        if (!res.ok || typeof data?.hasPassword !== "boolean") throw new Error("Account settings unavailable.");
        if (active) { setProfile(data); setUsername(data.username ?? ""); setNotice(""); }
      } catch { if (active) setNotice("Could not load account settings. Connect and retry."); }
    })();
    return () => { active = false; controller.abort(); };
  }, [userId, retry]);

  const valid = !validateUsername(normalizeUsername(username)) && (!password || (!validatePassword(password) && password === confirm));
  const authorized = profile?.hasPassword ? !!currentPassword : profile?.recentOAuth;
  const changed = normalizeUsername(username) !== profile?.username || !!password;
  async function save(e: FormEvent) {
    e.preventDefault();
    if (!profile || !valid || !authorized || !changed || busy) return;
    setBusy(true); setNotice("");
    try {
      const res = await fetch("/api/auth/complete-profile", { method: "POST", headers: { "Content-Type": "application/json", "X-GitGud-Account": userId }, body: JSON.stringify({ username, currentPassword, password }) });
      const data = await res.json();
      if (!res.ok || !data?.success) { setNotice(data?.error ?? "Could not save credentials."); return; }
      setProfile({ username: data.username, hasPassword: data.hasPassword, recentOAuth: false });
      setUsername(data.username); setNotice("Account credentials updated."); onSaved?.();
    } catch { setNotice("Could not confirm the update. Reload account settings before retrying."); }
    finally { setCurrentPassword(""); setPassword(""); setConfirm(""); setShow(false); setBusy(false); }
  }

  function generate() {
    const bytes = crypto.getRandomValues(new Uint8Array(16));
    const value = "Aa1!" + Array.from(bytes, b => b.toString(16).padStart(2, "0")).join("");
    setPassword(value); setConfirm(value); setShow(true);
  }

  return <section className="mobile-brief grid gap-3 p-4" aria-label="Account credentials">
    <h2 className="font-bold">Account credentials</h2>
    {notice && <p role="status" className="text-sm text-ink2">{notice}</p>}
    {!profile ? <><p className="text-sm text-ink3">Load your username and password status from the server.</p><HudButton onClick={() => setRetry(n => n + 1)}>Reload</HudButton></> : <form className="grid gap-3" onSubmit={save}>
      <p className="text-sm text-ink3">{profile.hasPassword ? "Password login is enabled. Verify your current password to make changes." : "Password login is optional. You can continue to use your linked sign-in provider."}</p>
      {!profile.hasPassword && !profile.recentOAuth && <p className="text-sm">Sign out and sign in again with Google or GitHub to change these settings. A fresh OAuth sign-in is valid for 10 minutes and can be used once.</p>}
      <label className={labelCls}>Username<input className={inputCls} value={username} onChange={e => setUsername(e.target.value)} autoComplete="username" autoCapitalize="none" spellCheck={false} required /></label>
      {profile.hasPassword && <label className={labelCls}>Current password<input className={inputCls} type="password" value={currentPassword} onChange={e => setCurrentPassword(e.target.value)} autoComplete="current-password" required /></label>}
      <label className={labelCls}>{profile.hasPassword ? "New password (optional)" : "Set password (optional)"}<input className={inputCls} type={show ? "text" : "password"} value={password} onChange={e => setPassword(e.target.value)} autoComplete="new-password" /></label>
      <div className="flex flex-wrap gap-2"><HudButton type="button" variant="ghost" onClick={generate} disabled={busy}>Generate password</HudButton><HudButton type="button" variant="ghost" onClick={() => setShow(v => !v)}>{show ? "Hide" : "Show"}</HudButton></div>
      {!!password && <><label className={labelCls}>Confirm password<input className={inputCls} type="password" value={confirm} onChange={e => setConfirm(e.target.value)} autoComplete="new-password" /></label><p className="text-xs text-ink3">{validatePassword(password) ?? (password !== confirm ? "Passwords do not match." : "Save this password in your password manager before continuing. Other signed-in sessions will be revoked.")}</p></>}
      <HudButton type="submit" variant="primary" disabled={!valid || !authorized || !changed || busy}>{busy ? "Saving…" : "Save credentials"}</HudButton>
    </form>}
  </section>;
}
