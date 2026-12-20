// Focused mobile-browser acceptance for the sync failure panel.
// The disposable account is seeded only in gitgud_test, then authenticates via the real login route.
import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import bcrypt from "bcryptjs";
import { chromium } from "playwright-core";
import { Pool } from "pg";

const origin = new URL(process.env.GITGUD_TEST_ORIGIN ?? "");
const databaseUrl = new URL(process.env.GITGUD_TEST_DATABASE_URL ?? "");
assert.ok(["127.0.0.1", "localhost"].includes(origin.hostname), "Browser acceptance must target loopback");
assert.ok(["127.0.0.1", "localhost"].includes(databaseUrl.hostname) && databaseUrl.pathname === "/gitgud_test",
  "Browser sync diagnostics acceptance requires the explicitly disposable local gitgud_test database");

const pool = new Pool({ connectionString: databaseUrl.href });
const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH ?? "/usr/bin/chromium" });
const context = await browser.newContext({ baseURL: origin.origin, timezoneId: "Asia/Kolkata", viewport: { width: 390, height: 844 } });
const userId = `syncdiag_${randomUUID()}`;
const username = `diag${randomUUID().replaceAll("-", "").slice(0, 20)}`;
const password = `${randomUUID()}aZ!1`;

try {
  const passwordHash = await bcrypt.hash(password, 10);
  await pool.query(
    'INSERT INTO "User" ("id", "username", "password", "email", "name", "createdAt", "updatedAt") VALUES ($1,$2,$3,$4,$5,NOW(),NOW())',
    [userId, username, passwordHash, `${username}@example.invalid`, "Sync diagnostics browser fixture"],
  );

  await pool.query(`INSERT INTO "Task" (id, "userId", title, type, "repeatDays", "plannedDate", "updatedAt")
      VALUES ($1,$2,'Monday reading','WEEKLY','1',NOW(),NOW()),($3,$2,'Tuesday tea','WEEKLY','2',NOW(),NOW())`,
    [randomUUID(), userId, randomUUID()]);
  const readiness = await context.request.get("/api/mobile/health");
  assert.equal(readiness.status(), 200, "isolated backend should be ready");
  assert.deepEqual(await readiness.json(), { status: "ready" });
  const login = await context.request.post("/api/auth/credentials-login", { data: { username, password } });
  assert.equal(login.status(), 200, "seeded fixture must authenticate through the normal credentials route");
  assert.equal((await login.json()).userId, userId);

  const page = await context.newPage();
  await page.route("**/api/sync/pull*", route => route.abort("failed"));
  const hydrationErrors = [];
  page.on("pageerror", error => { if (/hydration|react error #418/i.test(error.message)) hydrationErrors.push(error.name); });
  const started = performance.now();
  await page.goto("/dashboard");
  const failedBadge = page.getByRole("button", { name: "Sync failed", exact: true });
  await failedBadge.waitFor();
  console.log("Dashboard to initial sync status (ms)", Math.round(performance.now() - started));
  await failedBadge.click();

  const panel = page.getByRole("region", { name: "Sync needs attention" });
  await panel.waitFor();
  await page.getByText(/could not be reached.*queued changes stay/i).waitFor();
  const report = panel.locator("pre");
  await panel.getByText("Safe diagnostics to share").click();
  const reportText = await report.textContent();
  assert.match(reportText, /Network: online/);
  assert.match(reportText, /Failure category: NETWORK/);
  assert.match(reportText, /Queued changes: 0/);
  assert.match(reportText, /Realtime: disabled|Realtime: checking|Realtime: reconnecting/);
  assert.doesNotMatch(reportText, new RegExp(username));
  assert.doesNotMatch(reportText, new RegExp(userId));
  await context.grantPermissions(["clipboard-read", "clipboard-write"], { origin: origin.origin });
  await panel.getByRole("button", { name: "Copy diagnostics" }).click();
  await page.getByRole("status").filter({ hasText: "Safe diagnostics copied." }).waitFor();
  const copiedReport = await page.evaluate(() => navigator.clipboard.readText());
  assert.equal(copiedReport, reportText, "the clipboard receives exactly the safe report shown in the panel");
  assert.doesNotMatch(copiedReport, new RegExp(userId));

  await page.unroute("**/api/sync/pull*");
  await panel.getByRole("button", { name: "Retry sync" }).click();
  await page.getByRole("button", { name: "Synced", exact: true }).waitFor();
  assert.equal(await page.getByRole("region", { name: "Sync needs attention" }).count(), 0,
    "a successful authoritative pull clears the failure panel");
  let onlinePosts = 0;
  page.on("request", request => {
    if (request.url().endsWith("/api/assistant/chat")) onlinePosts++;
  });
  const ask = async text => {
    await page.getByRole("button", { name: "Assistant", exact: true }).click();
    const replies = page.locator(".field-assistant-messages .mobile-chat-reply");
    const before = await replies.count();
    await page.getByLabel("Assistant command").fill(text);
    await page.getByTitle("Send").click();
    await replies.nth(before).waitFor({ state: "attached", timeout: 8000 });
    await page.getByRole("button", { name: "Assistant", exact: true }).click();
    return replies.last().innerText();
  };
  const monday = await ask("what are my monday tasks?");
  assert.match(monday, /Monday reading/);
  assert.doesNotMatch(monday, /Tuesday tea/);
  const habits = await ask("what are my habits?");
  assert.match(habits, /Tuesday tea/);
  assert.match(habits, /Monday reading/);
  assert.match(await ask("start a focus timer of 25 mins"), /started.*25/i);
  await page.getByRole("button", { name: "Focus", exact: true }).press("Enter");
  const timer = page.locator('[data-focus-state="running"]');
  await timer.waitFor();
  assert.match(await timer.innerText(), /2[45]:[0-5]\d/);
  assert.match(await ask("start a focus timer of 25 mins"), /already running/i);
  assert.match(await ask("pause my focus timer"), /paused/i);
  assert.match(await ask("start a focus timer of 25 mins"), /paused/i);
  assert.match(await ask("stop my focus timer"), /stopped|reset/i);
  assert.match(await ask("how much time is left on my focus timer?"), /active focus session/i);
  assert.equal(onlinePosts, 0);
  assert.equal((await pool.query('SELECT count(*)::int AS n FROM "Task" WHERE "userId"=$1 AND NOT "isCompleted"', [userId])).rows[0].n, 2);
  console.log("Skar UI passed Monday recurrence, habits, Focus state, duplicate guard, pause and stop without chat API calls");
  const work = await page.evaluate(async account => {
    let scans = 0;
    const original = IDBObjectStore.prototype.getAll;
    IDBObjectStore.prototype.getAll = function (...args) {
      if (this.name === "tasks") scans++;
      return original.apply(this, args);
    };
    try {
      const burst = async domains => {
        scans = 0;
        for (let i = 0; i < 10; i++) window.dispatchEvent(new CustomEvent("gitgud:sync-updated", { detail: { userId: account, domains } }));
        await new Promise(resolve => setTimeout(resolve, 300));
        return scans;
      };
      return { idle: await burst([]), dirty: await burst(["tasks"]) };
    } finally { IDBObjectStore.prototype.getAll = original; }
  }, userId);
  console.log("Ten idle and ten dirty events, task scans", work, "hydration errors", hydrationErrors.length);
  assert.deepEqual(work, { idle: 0, dirty: 1 });
  assert.deepEqual(hydrationErrors, []);
  await page.close();
  console.log("Browser sync diagnostics acceptance passed: authenticated failure, safe report, explicit retry and recovery.");
} finally {
  await context.close();
  await browser.close();
  await pool.query('DELETE FROM "User" WHERE "id"=$1', [userId]);
  await pool.end();
}
