/** Small, on-device calibration sample; never a speaker authentication decision. */
export const CALIBRATION_SENSITIVITIES = ["conservative", "balanced", "high"] as const;
export type CalibrationSensitivity = typeof CALIBRATION_SENSITIVITIES[number];
export type CalibrationTrial = { sensitivity: CalibrationSensitivity; kind: "spoken" | "background"; detected: boolean };
export const MIN_SPOKEN = 5;
export const MIN_BACKGROUND = 3;
export function calibrationSummary(trials: readonly CalibrationTrial[], sensitivity: CalibrationSensitivity) {
  const spoken = trials.filter(t => t.sensitivity === sensitivity && t.kind === "spoken");
  const background = trials.filter(t => t.sensitivity === sensitivity && t.kind === "background");
  return { spoken: spoken.length, hits: spoken.filter(t => t.detected).length,
    background: background.length, falseTriggers: background.filter(t => t.detected).length };
}
export function recommendSensitivity(trials: readonly CalibrationTrial[]): CalibrationSensitivity | null {
  const qualified = CALIBRATION_SENSITIVITIES.map(sensitivity => ({ sensitivity, ...calibrationSummary(trials, sensitivity) }))
    .filter(s => s.spoken >= MIN_SPOKEN && s.background >= MIN_BACKGROUND && s.falseTriggers === 0 && s.hits / s.spoken >= 0.8);
  // Compare observed recall, then prefer the less sensitive profile on a tie.
  qualified.sort((a, b) => b.hits / b.spoken - a.hits / a.spoken);
  return qualified[0]?.sensitivity ?? null;
}
