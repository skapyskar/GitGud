import test from "node:test";
import assert from "node:assert/strict";
import { registerHooks } from "node:module";
import { existsSync } from "node:fs";
import { fileURLToPath } from "node:url";

const pluginSource = `
export const Capacitor = { getPlatform: () => "android" };
export function registerPlugin() { return globalThis.__skarSpeechTestPlugin; }
`;
registerHooks({
  resolve(specifier, context, nextResolve) {
    if (specifier === "@capacitor/core") return { url: "skar-test:capacitor-core", shortCircuit: true };
    if (specifier.startsWith(".") && !specifier.endsWith(".ts") && context.parentURL) {
      const candidate = fileURLToPath(new URL(`${specifier}.ts`, context.parentURL));
      if (existsSync(candidate)) return nextResolve(`${specifier}.ts`, context);
    }
    return nextResolve(specifier, context);
  },
  load(url, context, nextLoad) {
    if (url === "skar-test:capacitor-core") return { format: "module", source: pluginSource, shortCircuit: true };
    return nextLoad(url, context);
  },
});

let eventListeners;
let nativeCalls;
let resolveRecognition;
let rejectRecognition;
let recognition;

function setupNativeSpeech() {
  eventListeners = new Map();
  nativeCalls = [];
  recognition = new Promise((resolve, reject) => {
    resolveRecognition = resolve;
    rejectRecognition = reject;
  });
  return recognition;
}

globalThis.__skarSpeechTestPlugin = {
  addListener(name, callback) {
    eventListeners.set(name, callback);
    return Promise.resolve({ remove() { eventListeners.delete(name); } });
  },
  listen() { return recognition; },
  finishListening() { nativeCalls.push("finishListening"); return Promise.resolve(); },
  stop() { nativeCalls.push("stop"); return Promise.resolve(); },
};
setupNativeSpeech();
const { startListening } = await import("../src/lib/voice/speech.ts");

test("Android silence endpoint asks native recognizer for final results before stopping", async () => {
  setupNativeSpeech();
  const results = [];
  const errors = [];
  startListening(text => results.push(text), error => errors.push(error), undefined,
    () => {}, { recognitionTimeoutMs: 15_000, silenceTimeoutMs: 1_000 });
  await new Promise(resolve => setImmediate(resolve));
  assert.ok(eventListeners.has("speechPartial"), "native partial-result listener should be installed");
  eventListeners.get("speechPartial")?.({ transcript: "Show my tasks" });
  await new Promise(resolve => setTimeout(resolve, 1_100));

  assert.deepEqual(nativeCalls, ["finishListening"], "endpointing should request a final transcript, not cancel recognition");
  assert.deepEqual(results, []);
  assert.deepEqual(errors, []);

  resolveRecognition({ transcript: "Show my tasks", confidence: 0.9 });
  await new Promise(resolve => setImmediate(resolve));
  assert.deepEqual(results, ["Show my tasks"]);
  assert.deepEqual(errors, []);
});

test("Android partial speech is never submitted when native finalization fails", async () => {
  setupNativeSpeech();
  const results = [];
  const errors = [];
  startListening(text => results.push(text), error => errors.push(error), undefined,
    () => {}, { recognitionTimeoutMs: 15_000, silenceTimeoutMs: 1_000 });
  await new Promise(resolve => setImmediate(resolve));
  eventListeners.get("speechPartial")?.({ transcript: "delete my task" });
  await new Promise(resolve => setTimeout(resolve, 1_100));
  assert.deepEqual(nativeCalls, ["finishListening"]);

  rejectRecognition(new Error("no-match"));
  await new Promise(resolve => setImmediate(resolve));
  assert.deepEqual(results, [], "uncertain partial text must not be returned as a final command");
  assert.deepEqual(errors, ["no-speech"]);
});
