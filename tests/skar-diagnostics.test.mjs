import test from "node:test";
import assert from "node:assert/strict";
import { registerHooks } from "node:module";
import { existsSync } from "node:fs";
import { fileURLToPath } from "node:url";

registerHooks({ resolve(specifier, context, nextResolve) {
  if (specifier.startsWith(".") && !specifier.endsWith(".ts") && context.parentURL) {
    const candidate = fileURLToPath(new URL(`${specifier}.ts`, context.parentURL));
    if (existsSync(candidate)) return nextResolve(`${specifier}.ts`, context);
  }
  return nextResolve(specifier, context);
} });

const { createSkarDiagnostics, SKAR_DIAGNOSTIC_MAX_EVENTS, SKAR_DIAGNOSTIC_RETENTION_MS } =
  await import("../src/lib/voice/diagnostics.ts");

function memoryStorage() {
  const values = new Map();
  return {
    getItem: key => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, String(value)),
    removeItem: key => values.delete(key),
  };
}

test("Skar diagnostics are opt-in, account-scoped, and contain only allowlisted fields", () => {
  const storage = memoryStorage();
  const first = createSkarDiagnostics(storage, "account-one", () => 1000);
  first.record({ kind: "chat", outcome: "succeeded", requestId: "request_12345678", transcript: "private text" });
  assert.deepEqual(first.read(), []);
  first.setEnabled(true);
  first.record({ kind: "chat", outcome: "succeeded", requestId: "request_12345678", transcript: "private text" });
  assert.deepEqual(first.read(), [{ at: 1000, kind: "chat", outcome: "succeeded", requestId: "request_12345678" }]);
  assert.deepEqual(createSkarDiagnostics(storage, "account-two", () => 1000).read(), []);
  first.setEnabled(false);
  first.record({ kind: "chat", outcome: "failed" });
  assert.equal(first.read().length, 1);
  first.clear();
  assert.deepEqual(first.read(), []);
});

test("Skar diagnostic retention prunes expired, malformed, future, and unsafe correlation data", () => {
  const storage = memoryStorage();
  const now = 10_000_000;
  const diagnostics = createSkarDiagnostics(storage, "account", () => now);
  diagnostics.setEnabled(true);
  const eventKey = "gitgud-skar-diagnostics-events:account";
  storage.setItem(eventKey, JSON.stringify([
    { at: now - SKAR_DIAGNOSTIC_RETENTION_MS - 1, kind: "chat", outcome: "succeeded" },
    { at: now + 1, kind: "chat", outcome: "succeeded" },
    { at: now, kind: "arbitrary", outcome: "succeeded" },
    { at: now, kind: "wake", outcome: "succeeded", correlationId: "private transcript" },
  ]));
  diagnostics.record({ kind: "wake", outcome: "succeeded", correlationId: "wake_12345678" });
  assert.deepEqual(diagnostics.read(), [
    { at: now, kind: "wake", outcome: "succeeded" },
    { at: now, kind: "wake", outcome: "succeeded", correlationId: "wake_12345678" },
  ]);
});

test("Skar diagnostic event storage is strictly bounded", () => {
  const storage = memoryStorage();
  let now = 1_000_000;
  const diagnostics = createSkarDiagnostics(storage, "account", () => now++);
  diagnostics.setEnabled(true);
  for (let i = 0; i < SKAR_DIAGNOSTIC_MAX_EVENTS + 25; i++) diagnostics.record({ kind: "chat", outcome: "started" });
  assert.equal(diagnostics.read().length, SKAR_DIAGNOSTIC_MAX_EVENTS);
});


test("API timing exports are opt-in, bounded and contain no URL or payload", () => {
  const storage = memoryStorage(); const d = createSkarDiagnostics(storage, "a", () => 1000);
  const event = {kind:"api",outcome:"succeeded",route:"fam-detail",durationMs:234,httpStatus:200,url:"/api/fam/private",body:"private"};
  d.record(event); assert.deepEqual(d.read(), []); d.setEnabled(true); d.record(event);
  assert.deepEqual(d.read(), [{at:1000,kind:"api",outcome:"succeeded",route:"fam-detail",durationMs:234,httpStatus:200}]);
  d.record({...event,route:"private",durationMs:-1}); assert.equal(d.read()[1].route, undefined); assert.equal(d.read()[1].durationMs, undefined);
  assert.deepEqual(createSkarDiagnostics(storage,"b",()=>1000).read(),[]);
});
