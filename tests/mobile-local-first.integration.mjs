// Use the compiled mobile bundle in Chromium. Simulate only the Capacitor HTTP bridge.
import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import { resolve } from "node:path";
import { chromium } from "playwright-core";
import { Pool } from "pg";
import bcrypt from "bcryptjs";

const base = new URL(process.env.GITGUD_TEST_ORIGIN);
const db = new URL(process.env.GITGUD_TEST_DATABASE_URL);
assert.equal(base.hostname, "127.0.0.1");
assert.equal(db.hostname, "127.0.0.1");
assert.equal(db.pathname, "/gitgud_test");
const bundle = resolve(process.env.GITGUD_TEST_BUNDLE || "mobile-dist");
const pool = new Pool({ connectionString: db.href });
const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH });
const uid = randomUUID(), fam = randomUUID(), username = "qa" + uid.slice(0, 8), password = randomUUID() + "Aa1!";
try {
  await pool.query('INSERT INTO "User" (id, username, password, email, "updatedAt") VALUES ($1,$2,$3,$4,NOW())',
    [uid, username, await bcrypt.hash(password, 10), username + "@example.invalid"]);
  await pool.query('INSERT INTO "Fam" (id,name,"ownerId","updatedAt") VALUES ($1,$2,$3,NOW())', [fam, "Study lab", uid]);
  await pool.query('INSERT INTO "FamMembership" (id,"userId","famId",role) VALUES ($1,$2,$3,\'OWNER\')', [randomUUID(), uid, fam]);
  const page = await browser.newPage({ baseURL: base.origin, viewport: { width: 390, height: 844 } });
  page.setDefaultTimeout(10000);
  await page.route("**/*", route => {
    const { origin, pathname } = new URL(route.request().url());
    if (origin !== base.origin) return route.abort();
    if (pathname.startsWith("/api/")) return route.continue();
    if (["/index.html", "/app.css", "/app.js"].includes(pathname)) return route.fulfill({ path: resolve(bundle, pathname.slice(1)) });
    return route.fulfill({ status: 204 });
  });
  await page.addInitScript(() => {
    const send = window.fetch.bind(window);
    window.samples = [];
    window.Capacitor = {
      PluginHeaders: [{ name: "GitGudApi", methods: [{ name: "request", rtype: "promise" }] }],
      async nativePromise(plugin, method, input) {
        if (plugin !== "GitGudApi" || method !== "request" || !input.path.startsWith("/api/")) throw Error("Unsupported");
        if (sessionStorage.offline) throw Error("Offline");
        const headers = { "Content-Type": "application/json" };
        if (input.account) headers["X-GitGud-Account"] = input.account;
        const response = await send(input.path, { method: input.method, body: input.body, headers });
        const body = await response.text();
        window.samples.push({ pull: input.path.startsWith("/api/sync/pull?"), bytes: new TextEncoder().encode(body).length });
        return { body, status: response.status };
      },
    };
  });
  await page.goto("/index.html");
  await page.locator('[name="username"]').fill(username);
  await page.locator("#mobile-password").fill(password);
  const button = name => page.getByRole("button", { name, exact: true });
  let start = performance.now();
  await button("Sign in").click();
  await button("Account and appearance").waitFor();
  const cold = Math.round(performance.now() - start);
  await button("Synced").waitFor();
  const samples = await page.evaluate(() => { sessionStorage.offline = "1"; return window.samples; });
  assert.equal(samples.filter(s => s.pull).length, 1);
  start = performance.now();
  await page.reload();
  await button("Account and appearance").waitFor();
  const warm = Math.round(performance.now() - start);
  start = performance.now();
  await button("Fam").click();
  await page.getByText("Last synced Fams · Study lab").waitFor();
  const famMs = Math.round(performance.now() - start);
  start = performance.now();
  await button("Account and appearance").click();
  await page.getByText("Username: " + username, { exact: true }).waitFor();
  assert.equal(await button("Save credentials").count(), 0);
  console.log({ coldLoginMs: cold, warmShellMs: warm, famMs, profileMs: Math.round(performance.now() - start),
    completedRequests: samples.length, pulls: samples.filter(s => s.pull).length, bytes: samples.reduce((n,s) => n + s.bytes, 0) });
} finally {
  await browser.close();
  await pool.query('DELETE FROM "Fam" WHERE id=$1 AND "ownerId"=$2', [fam, uid]);
  await pool.query('DELETE FROM "User" WHERE id=$1', [uid]);
  await pool.end();
}
