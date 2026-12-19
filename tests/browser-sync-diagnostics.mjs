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
const context = await browser.newContext({ baseURL: origin.origin, viewport: { width: 360, height: 740 } });
const userId = `syncdiag_${randomUUID()}`;
const username = `diag${randomUUID().replaceAll("-", "").slice(0, 20)}`;
const password = `${randomUUID()}aZ!1`;

try {
  const passwordHash = await bcrypt.hash(password, 10);
  await pool.query(
    'INSERT INTO "User" ("id", "username", "password", "email", "name", "createdAt", "updatedAt") VALUES ($1,$2,$3,$4,$5,NOW(),NOW())',
    [userId, username, passwordHash, `${username}@example.invalid`, "Sync diagnostics browser fixture"],
  );

  const readiness = await context.request.get("/api/mobile/health");
  assert.equal(readiness.status(), 200, "isolated backend should be ready");
  assert.deepEqual(await readiness.json(), { status: "ready" });
  const login = await context.request.post("/api/auth/credentials-login", { data: { username, password } });
  assert.equal(login.status(), 200, "seeded fixture must authenticate through the normal credentials route");
  assert.equal((await login.json()).userId, userId);

  const page = await context.newPage();
  await page.route("**/api/sync/pull*", route => route.abort("failed"));
  await page.goto("/dashboard");
  const failedBadge = page.getByRole("button", { name: "Sync failed", exact: true });
  await failedBadge.waitFor();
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
  await page.close();
  console.log("Browser sync diagnostics acceptance passed: authenticated failure, safe report, explicit retry and recovery.");
} finally {
  await context.close();
  await browser.close();
  await pool.query('DELETE FROM "User" WHERE "id"=$1', [userId]);
  await pool.end();
}
