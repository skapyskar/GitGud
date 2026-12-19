"use client";

import React, { useEffect, useRef, useState } from "react";
import { Cloud, CloudOff, RefreshCw, AlertTriangle, X, Copy, Bug } from "lucide-react";
import { createClient, type SupabaseClient } from "@supabase/supabase-js";
import {
  canReapplyConflict,
  getSyncStatus,
  resolveConflict,
  synchronizeNow,
  type SyncFailureCode,
  type SyncStatusSnapshot,
} from "@/lib/offline/syncEngine";
import { buildSyncDiagnosticReport, syncFailureGuidance, type RealtimeDiagnostic } from "@/lib/offline/syncDiagnostics";
import { setActiveOfflineUserId } from "./taskApi";

type BadgeProps = { userId: string; inline?: boolean; bootstrapSync?: Promise<SyncStatusSnapshot> };

export default function SyncStatusBadge({ userId, inline = false, bootstrapSync }: BadgeProps) {
  return <AccountSyncStatus key={userId} userId={userId} inline={inline} bootstrapSync={bootstrapSync} />;
}

function AccountSyncStatus({ userId, inline, bootstrapSync }: BadgeProps) {
  const [statusRecord, setStatusRecord] = useState<{ userId: string; snapshot: SyncStatusSnapshot } | null>(null);
  const [syncing, setSyncing] = useState(true);
  const [syncErrorCode, setSyncErrorCode] = useState<SyncFailureCode | null>(null);
  const [showConflicts, setShowConflicts] = useState(false);
  const [showDiagnostics, setShowDiagnostics] = useState(false);
  const [realtimeDiagnostic, setRealtimeDiagnostic] = useState<RealtimeDiagnostic>({ state: "checking" });
  const [diagnosticsCopied, setDiagnosticsCopied] = useState(false);
  const [diagnosticsCopyError, setDiagnosticsCopyError] = useState(false);
  const [resolving, setResolving] = useState(false);
  const [resolutionError, setResolutionError] = useState("");
  const announced = useRef(new Set<string>());
  const activeUserId = useRef(userId);

  const status = statusRecord?.userId === userId ? statusRecord.snapshot : null;
  const storeStatus = (snapshot: SyncStatusSnapshot) => setStatusRecord({ userId, snapshot });

  const refresh = async () => {
    try {
      const s = await getSyncStatus(userId);
      if (activeUserId.current !== userId) return;
      storeStatus(s);
      setSyncErrorCode(s.lastFailureCode);
    } catch {
      // IndexedDB unavailable in restricted contexts
    }
  };

  const handleSync = async (requestFreshAfterCurrent = false, initial = false) => {
    // synchronizeNow coalesces overlapping requests and queues subscription catch-up.
    if (!initial) setSyncing(true);
    try {
      // A cold mobile launch already pulled this account to obtain its first profile.
      const s = await (initial && bootstrapSync ? bootstrapSync : synchronizeNow(userId, requestFreshAfterCurrent));
      if (activeUserId.current !== userId) return false;
      storeStatus(s);
      setSyncErrorCode(null);
      if (s.conflicts.some(conflict => !announced.current.has(conflict.clientMutationId))) setShowConflicts(true);
      announced.current = new Set(s.conflicts.map(conflict => conflict.clientMutationId));
      return true;
    } catch {
      // Never put raw transport/server details into a tooltip or user-facing diagnostic.
      const failedStatus = await getSyncStatus(userId).catch(() => null);
      if (activeUserId.current !== userId) return false;
      if (failedStatus) {
        storeStatus(failedStatus);
        setSyncErrorCode(failedStatus.lastFailureCode ?? "UNKNOWN");
      } else {
        setSyncErrorCode("UNKNOWN");
      }
      return false;
    } finally {
      if (activeUserId.current === userId) setSyncing(false);
    }
  };

  const handleResolve = async (clientMutationId: string, resolution: "keep_server" | "force_local") => {
    setResolving(true);
    setResolutionError("");
    try {
      const s = await resolveConflict(userId, clientMutationId, resolution);
      if (activeUserId.current !== userId) return;
      storeStatus(s);
      if (s.conflicts.length === 0) setShowConflicts(false);
    } catch (error) {
      if (activeUserId.current !== userId) return;
      setResolutionError(error instanceof Error ? error.message : "Could not update sync status.");
      await refresh();
    } finally {
      if (activeUserId.current === userId) setResolving(false);
    }
  };

  useEffect(() => {
    setActiveOfflineUserId(userId);
    activeUserId.current = userId;
    // Restore durable status before the first pull. Ignore stale reads after unmount.
    void getSyncStatus(userId).then(snapshot => {
      if (!disposed) storeStatus(snapshot);
    }).catch(() => {}).then(() => {
      if (!disposed) void handleSync(false, true).then(ok => {
        if (ok && !disposed) window.dispatchEvent(new CustomEvent("gitgud:account-snapshot-synced", { detail: { userId } }));
      });
    });
    let realtime: SupabaseClient | null = null;
    let realtimeChannel: ReturnType<SupabaseClient["channel"]> | null = null;
    let tokenRefresh: number | undefined;
    let reconnectTimer: number | undefined;
    let fallbackTimer: number | undefined;
    let coalesceTimer: number | undefined;
    let realtimeReady = false;
    let disposed = false;
    let connectingRealtime = false;
    let reconnectAttempt = 0;

    const scheduleRealtimeReconnect = () => {
      if (disposed || reconnectTimer !== undefined) return;
      const delay = Math.min(60_000, 1000 * (2 ** Math.min(reconnectAttempt++, 6)));
      reconnectTimer = window.setTimeout(() => {
        reconnectTimer = undefined;
        if (realtimeChannel && realtime) {
          const oldChannel = realtimeChannel;
          realtimeChannel = null;
          void realtime.removeChannel(oldChannel);
        }
        void connectRealtime();
      }, delay);
    };

    const queueAuthoritativeSync = () => {
      if (disposed || coalesceTimer !== undefined) return;
      coalesceTimer = window.setTimeout(() => {
        coalesceTimer = undefined;
        void handleSync(true);
      }, 125);
    };

    const setRealtimeReady = (ready: boolean) => {
      if (realtimeReady === ready || disposed) return;
      realtimeReady = ready;
      if (fallbackTimer !== undefined) window.clearInterval(fallbackTimer);
      // Retain a slow reconciliation fallback for missed events and SDK outages.
      // A connected private channel reduces that safety poll to once every five minutes.
      fallbackTimer = window.setInterval(() => {
        if (document.visibilityState === "visible" && navigator.onLine) void handleSync();
        else void refresh();
      }, realtimeReady ? 5 * 60_000 : 60_000);
    };

    const connectRealtime = async () => {
      if (disposed || connectingRealtime) return;
      connectingRealtime = true;
      setRealtimeDiagnostic({ state: realtimeReady ? "reconnecting" : "checking" });
      try {
        const response = await fetch("/api/sync/realtime-token", {
          headers: { "X-GitGud-Account": userId }, cache: "no-store",
        });
        if (disposed) return;
        if (!response.ok) {
          const failureCode: SyncFailureCode = response.status === 401 ? "AUTHENTICATION"
            : response.status === 403 ? "ACCESS_DENIED"
              : response.status === 429 || response.status >= 500 ? "TEMPORARY_SERVER" : "UNKNOWN";
          setRealtimeDiagnostic({ state: "reconnecting", failureCode });
          scheduleRealtimeReconnect();
          return;
        }
        const config = await response.json() as { enabled?: boolean; url?: string; anonKey?: string; token?: string; expiresAt?: number };
        if (disposed) return;
        if (config.enabled === false) {
          setRealtimeDiagnostic({ state: "disabled" });
          return;
        }
        if (!config.url || !config.anonKey || !config.token || !config.expiresAt) {
          setRealtimeDiagnostic({ state: "unavailable", failureCode: "INVALID_RESPONSE" });
          return;
        }
        if (!realtime) realtime = createClient(config.url, config.anonKey, {
          auth: { persistSession: false, autoRefreshToken: false, detectSessionInUrl: false },
        });
        await realtime.realtime.setAuth(config.token);
        if (disposed) return;
        if (!realtimeChannel) {
          realtimeChannel = realtime.channel(`user:${userId}`, {
            config: { private: true, broadcast: { ack: false, self: false } },
          }).on("broadcast", { event: "sync-invalidate" }, queueAuthoritativeSync);
          const subscribedChannel = realtimeChannel;
          realtimeChannel.subscribe((status) => {
            if (disposed || subscribedChannel !== realtimeChannel) return;
            if (status === "SUBSCRIBED") {
              if (reconnectTimer !== undefined) window.clearTimeout(reconnectTimer);
              reconnectTimer = undefined;
              reconnectAttempt = 0;
              setRealtimeReady(true);
              setRealtimeDiagnostic({ state: "connected" });
              // Catch changes committed between the first pull and subscription.
              queueAuthoritativeSync();
            } else if (status === "CHANNEL_ERROR" || status === "TIMED_OUT" || status === "CLOSED") {
              setRealtimeReady(false);
              setRealtimeDiagnostic({ state: "reconnecting", failureCode: "UNKNOWN" });
              scheduleRealtimeReconnect();
            }
          });
        }
        if (tokenRefresh !== undefined) window.clearTimeout(tokenRefresh);
        tokenRefresh = window.setTimeout(() => { void connectRealtime(); }, Math.max(15_000, config.expiresAt - Date.now() - 60_000));
      } catch {
        // Realtime is an optimization. Existing authenticated pull/reconnect paths remain authoritative.
        if (!disposed) {
          setRealtimeDiagnostic({ state: "reconnecting", failureCode: "UNKNOWN" });
          scheduleRealtimeReconnect();
        }
      } finally {
        connectingRealtime = false;
      }
    };
    void connectRealtime();
    fallbackTimer = window.setInterval(() => {
      if (document.visibilityState === "visible" && navigator.onLine) void handleSync();
      else void refresh();
    }, 60_000);

    const onOnline = () => { void handleSync(); if (!realtimeReady) void connectRealtime(); };
    const onOffline = () => void refresh();
    const onSyncUpdated = (event: Event) => {
      const detail = (event as CustomEvent).detail;
      if (detail?.userId && detail.userId !== userId) return;
      void refresh();
    };
    const onVisibility = () => {
      if (document.visibilityState === "visible" && navigator.onLine) {
        void handleSync();
        if (!realtimeReady) void connectRealtime();
      }
    };

    window.addEventListener("online", onOnline);
    window.addEventListener("offline", onOffline);
    window.addEventListener("gitgud:sync-updated", onSyncUpdated);
    document.addEventListener("visibilitychange", onVisibility);
    // One bounded polling fallback remains for missed events and disabled Realtime.
    return () => {
      window.removeEventListener("online", onOnline);
      window.removeEventListener("offline", onOffline);
      window.removeEventListener("gitgud:sync-updated", onSyncUpdated);
      document.removeEventListener("visibilitychange", onVisibility);
      activeUserId.current = "";
      disposed = true;
      if (tokenRefresh !== undefined) window.clearTimeout(tokenRefresh);
      if (reconnectTimer !== undefined) window.clearTimeout(reconnectTimer);
      if (fallbackTimer !== undefined) window.clearInterval(fallbackTimer);
      if (coalesceTimer !== undefined) window.clearTimeout(coalesceTimer);
      if (realtimeChannel && realtime) void realtime.removeChannel(realtimeChannel);
      if (realtime) void realtime.removeAllChannels();
      setActiveOfflineUserId(null);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [userId]);

  if (!status) return null;

  const isOffline = status.state === "offline" || status.state === "delayed_warning";
  const hasConflict = status.state === "conflict";
  const effectiveFailureCode = syncErrorCode ?? status.lastFailureCode;
  const hasSyncFailure = !!effectiveFailureCode;
  const diagnosticReport = buildSyncDiagnosticReport(
    status,
    typeof navigator === "undefined" || navigator.onLine,
    realtimeDiagnostic,
    effectiveFailureCode,
  );

  return (
    <>
      <button
        type="button"
        onClick={() => (hasConflict ? setShowConflicts(true) : hasSyncFailure ? setShowDiagnostics(true) : void handleSync())}
        aria-expanded={hasSyncFailure ? showDiagnostics : undefined}
        aria-controls={hasSyncFailure ? "sync-diagnostics" : undefined}
        title={hasSyncFailure
          ? "Sync failed. Tap to view safe diagnostics and retry."
          : status.delayedWarning
            ? "Changes are saved on this device and will sync when you reconnect."
            : hasConflict
              ? "Click to resolve sync conflicts"
              : status.lastSyncAt
                ? `Last synced: ${new Date(status.lastSyncAt).toLocaleTimeString()}`
                : "Click to synchronize"}
        className={(inline ? "" : "fixed top-[calc(env(safe-area-inset-top)+0.75rem)] right-3 z-40 ") + "field-sync-badge flex items-center gap-1.5 min-h-11 rounded-full border border-line px-3 py-1.5 text-xs font-medium text-ink"}
      >
        {syncing ? (
          <RefreshCw className="h-3.5 w-3.5 motion-safe:animate-spin text-hab" />
        ) : hasSyncFailure ? (
          <AlertTriangle className="h-3.5 w-3.5 text-rosy" />
        ) : hasConflict || status.delayedWarning ? (
          <AlertTriangle className="h-3.5 w-3.5 text-gold" />
        ) : isOffline ? (
          <CloudOff className="h-3.5 w-3.5 text-ink3" />
        ) : (
          <Cloud className={`h-3.5 w-3.5 ${status.pendingCount > 0 ? "text-hab" : "text-acc"}`} />
        )}
        <span>
          {syncing
            ? "Syncing..."
            : hasSyncFailure ? "Sync failed" : hasConflict
              ? `Conflict (${status.conflicts.length})`
              : status.delayedWarning
                ? `Saved offline (${status.pendingCount})`
                : isOffline
                  ? `Offline (${status.pendingCount})`
                  : status.pendingCount > 0
                    ? `Pending (${status.pendingCount})`
                    : "Synced"}
        </span>
      </button>

      {showDiagnostics && hasSyncFailure && (
        <section
          id="sync-diagnostics"
          role="region"
          aria-labelledby="sync-diagnostics-heading"
          className="field-sync-dialog fixed left-3 right-3 top-[calc(env(safe-area-inset-top)+4.25rem)] z-50 mx-auto max-h-[min(70dvh,34rem)] max-w-lg overflow-y-auto r-lg border p-4 shadow-xl"
        >
          <div className="mb-2 flex items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <Bug className="h-4 w-4 text-rosy" aria-hidden="true" />
              <h3 id="sync-diagnostics-heading" className="text-base font-semibold">Sync needs attention</h3>
            </div>
            <button type="button" onClick={() => setShowDiagnostics(false)} aria-label="Close sync diagnostics" className="grid h-11 w-11 shrink-0 place-items-center r-md text-ink2 hover:text-ink">
              <X className="h-4 w-4" />
            </button>
          </div>
          <p className="mb-3 text-sm text-ink2">{syncFailureGuidance(effectiveFailureCode)}</p>
          <dl className="mb-3 grid grid-cols-2 gap-x-4 gap-y-2 text-xs">
            <div><dt className="text-ink3">Network</dt><dd>{typeof navigator === "undefined" || navigator.onLine ? "Online" : "Offline"}</dd></div>
            <div><dt className="text-ink3">Queued changes</dt><dd>{status.pendingCount}</dd></div>
            <div><dt className="text-ink3">Conflicts</dt><dd>{status.conflicts.length}</dd></div>
            <div><dt className="text-ink3">Realtime</dt><dd>{realtimeDiagnostic.state}</dd></div>
            <div><dt className="text-ink3">Last successful sync</dt><dd>{status.lastSyncAt ? new Date(status.lastSyncAt).toLocaleString() : "Not recorded"}</dd></div>
            <div><dt className="text-ink3">Last attempt</dt><dd>{status.lastAttemptAt ? new Date(status.lastAttemptAt).toLocaleString() : "Not recorded"}</dd></div>
          </dl>
          <details className="mb-3">
            <summary className="min-h-11 cursor-pointer content-center text-sm text-ink2">Safe diagnostics to share</summary>
            <pre tabIndex={0} className="max-h-40 overflow-auto whitespace-pre-wrap select-text rounded-md border border-line bg-[var(--field-well)] p-3 text-xs">{diagnosticReport}</pre>
          </details>
          {diagnosticsCopied && <p role="status" className="mb-2 text-xs text-ink2">Safe diagnostics copied.</p>}
          {diagnosticsCopyError && <p role="status" className="mb-2 text-xs text-ink2">Copy is unavailable here. Expand the report above and select its text.</p>}
          <div className="flex flex-wrap justify-end gap-2">
            <button
              type="button"
              onClick={() => void (async () => {
                setDiagnosticsCopied(false);
                setDiagnosticsCopyError(false);
                try {
                  if (!navigator.clipboard?.writeText) throw new Error("Clipboard unavailable");
                  await navigator.clipboard.writeText(diagnosticReport);
                  setDiagnosticsCopied(true);
                } catch {
                  setDiagnosticsCopyError(true);
                }
              })()}
              className="chip chip-hover inline-flex min-h-11 items-center gap-2 r-md px-3"
            >
              <Copy className="h-4 w-4" aria-hidden="true" /> Copy diagnostics
            </button>
            <button
              type="button"
              disabled={syncing || (typeof navigator !== "undefined" && !navigator.onLine)}
              onClick={() => { setShowDiagnostics(false); void handleSync(); }}
              className="grad-primary inline-flex min-h-11 items-center gap-2 r-md px-4 font-semibold disabled:opacity-50"
            >
              <RefreshCw className={`h-4 w-4 ${syncing ? "motion-safe:animate-spin" : ""}`} aria-hidden="true" />
              {syncing ? "Retrying…" : "Retry sync"}
            </button>
          </div>
        </section>
      )}

      {showConflicts && (
        <div className="field-overlay fixed inset-0 z-50 flex items-center justify-center p-4">
          <div role="dialog" aria-modal="true" aria-labelledby="sync-heading" className="field-sync-dialog w-full max-w-md r-lg border p-4">
            <div className="mb-3 flex items-center justify-between">
              <h3 id="sync-heading" className="text-base font-semibold">Review sync changes</h3>
              <button type="button" onClick={() => setShowConflicts(false)} aria-label="Close sync changes" className="grid h-11 w-11 place-items-center r-md text-ink2 hover:text-ink">
                <X className="h-4 w-4" />
              </button>
            </div>
            {resolutionError && <p role="alert" className="mb-3 text-sm text-rosy">{resolutionError}</p>}
            <div className="flex max-h-72 flex-col gap-3 overflow-y-auto text-xs">
              {status.conflicts.map((c) => (
                <div key={c.clientMutationId} className="r-md border border-line p-3">
                  <p className="font-medium text-gold">{c.rejected ? "Change rejected" : "Changed on another device"}</p>
                  <p>{c.lastError}</p>
                  <p className="mt-1 text-ink2">Local title: {String(c.payload.title ?? "(unchanged)")}</p>
                  <p className="text-ink2">Server title: {String(c.conflictServerTask?.title ?? "(unknown)")}</p>
                  <div className="mt-2.5 flex gap-2">
                    <button
                      type="button"
                      onClick={() => void handleResolve(c.clientMutationId, "keep_server")}
                      disabled={resolving}
                      className="chip chip-hover min-h-11 r-md px-3 disabled:opacity-50"
                    >
                      {c.rejected ? "Discard change" : "Keep Server"}
                    </button>
                    {canReapplyConflict(c) && <button
                      type="button" disabled={resolving}
                      onClick={() => void handleResolve(c.clientMutationId, "force_local")}
                      className="grad-primary min-h-11 r-md px-3 font-semibold disabled:opacity-50"
                    >
                      Reapply my change
                    </button>}
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </>
  );
}
