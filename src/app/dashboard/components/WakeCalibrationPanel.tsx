"use client";
import { useEffect, useRef, useState } from "react";
import { androidWake, type WakePhrase, type WakeSensitivity } from "@/lib/voice/speech";
import { CALIBRATION_SENSITIVITIES, calibrationSummary, recommendSensitivity, type CalibrationTrial } from "@/lib/voice/wakeCalibration";

export default function WakeCalibrationPanel({ phrase, status, disabled, onApply }: {
  phrase: WakePhrase; status: string; disabled: boolean; onApply: (sensitivity: WakeSensitivity) => Promise<void>;
}) {
  const [trials, setTrials] = useState<CalibrationTrial[]>([]);
  const [sensitivity, setSensitivity] = useState<WakeSensitivity>("balanced");
  const [active, setActive] = useState<CalibrationTrial["kind"] | null>(null);
  const [notice, setNotice] = useState("");
  const running = useRef(false);
  const alive = useRef(true);
  useEffect(() => {
    alive.current = true;
    return () => { alive.current = false; void androidWake.cancelCalibration().catch(() => {}); };
  }, []);
  async function run(kind: CalibrationTrial["kind"]) {
    if (disabled || running.current || trials.length >= 90) return;
    running.current = true;
    setActive(kind);
    setNotice("");
    try {
      const reply = await androidWake.calibrate(phrase, sensitivity);
      if (!alive.current) return;
      if (typeof reply.detected !== "boolean") throw new Error("Invalid calibration response.");
      setTrials(previous => [...previous, { sensitivity, kind, detected: reply.detected }]);
      setNotice(reply.detected ? "Keyword detected." : "No keyword detected during the trial.");
    } catch (error) {
      if (alive.current) setNotice(error instanceof Error ? error.message : String((error as { message?: string })?.message ?? "Trial failed; not counted."));
    } finally {
      running.current = false;
      if (alive.current) setActive(null);
    }
  }
  const recommendation = recommendSensitivity(trials);
  const label = `Hey ${phrase[0].toUpperCase()}${phrase.slice(1)}`;
  return <details className="grid gap-2 border border-line r-md p-2 my-2">
    <summary>Calibrate wake recognition</summary>
    <p className="text-ink2 my-2">Turn off hands-free listening and keep this screen open. Each trial uses Sherpa offline for up to eight seconds after it is ready. No recording or voiceprint is saved and no command is executed.</p>
    <label className="flex items-center justify-between gap-2">Trial sensitivity
      <select className="chip r-md min-h-9 px-2" value={sensitivity} disabled={!!active || disabled} onChange={event => setSensitivity(event.target.value as WakeSensitivity)}>
        {CALIBRATION_SENSITIVITIES.map(value => <option key={value} value={value}>{value}</option>)}
      </select>
    </label>
    <div className="flex flex-wrap gap-2 my-2">
      <button type="button" className="chip min-h-11 px-2" disabled={!!active || disabled || trials.length >= 90} onClick={() => void run("spoken")}>Spoken trial</button>
      <button type="button" className="chip min-h-11 px-2" disabled={!!active || disabled || trials.length >= 90} onClick={() => void run("background")}>Background trial</button>
      {active && <button type="button" className="chip min-h-11 px-2" onClick={() => void androidWake.cancelCalibration().catch(() => {})}>Cancel trial</button>}
    </div>
    <p role="status" className="my-2">{active ? status === "calibration_listening" ? active === "spoken" ? `Say ${label} once, naturally.` : "Keep normal background sound; do not say the wake phrase." : "Preparing detector or releasing microphone…" : notice}</p>
    <table className="w-full text-left text-xs"><thead><tr><th>Sensitivity</th><th>Hits/trials</th><th>False wakes/trials</th></tr></thead><tbody>
      {CALIBRATION_SENSITIVITIES.map(value => { const counts = calibrationSummary(trials, value); return <tr key={value}><td>{value}</td><td>{counts.hits}/{counts.spoken}</td><td>{counts.falseTriggers}/{counts.background}</td></tr>; })}
    </tbody></table>
    <p className="text-ink2 my-2">At least 5 spoken and 3 background trials per tested profile. Recommendation requires at least 80% spoken detection and no observed false wakes. Small samples are not a reliability guarantee; compare in your usual environment.</p>
    {recommendation && <button type="button" className="chip min-h-11 px-2" disabled={!!active || disabled} onClick={() => void onApply(recommendation)}>Apply {recommendation} sensitivity</button>}
    <button type="button" className="chip min-h-11 px-2 ml-2" disabled={!!active} onClick={() => { setTrials([]); setNotice(""); }}>Reset trial results</button>
  </details>;
}
