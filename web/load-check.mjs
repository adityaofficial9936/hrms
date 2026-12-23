import { chromium, expect } from "@playwright/test";
// Fixed loopback demo only. Never log response data or session identifiers.
const root = "http://127.0.0.1:18099/";
const browser = await chromium.launch({ channel: "chrome" });
try {
  const clients = [];
  for (let i = 0; i < 4; i++) {
    const p = await browser.newPage();
    await p.goto(root);
    await expect(p.locator("nav")).toBeVisible();
    clients.push(p.request);
  }
  for (const route of ["employees?limit=10", "workspace"]) {
    const times = [];
    let errors = 0;
    async function read(client, measure) {
      const start = performance.now();
      const response = await client.get(root + "api/v1/" + route, {
        timeout: 5000,
        maxRedirects: 0,
      });
      try {
        if (!response.ok()) throw Error("HTTP " + response.status());
        if (!response.headers()["cache-control"]?.includes("no-store"))
          throw Error("Private response missing no-store");
        const body = await response.json();
        if (
          route.startsWith("employees") &&
          (!body.items?.length ||
            body.items.length > 10 ||
            body.items.some((row) => "email" in row))
        )
          throw Error("Unexpected directory fields");
        if (measure) times.push(performance.now() - start);
      } finally {
        await response.dispose();
      }
    }
    for (let n = 0; n < 3; n++)
      await Promise.all(clients.map((c) => read(c, false)));
    const start = performance.now();
    await Promise.all(
      clients.map(async (c) => {
        for (let n = 0; n < 30; n++) {
          try {
            await read(c, true);
          } catch {
            errors++;
          }
        }
      }),
    );
    times.sort((a, b) => a - b);
    const p95 = times[Math.ceil(times.length * 0.95) - 1];
    console.log(
      JSON.stringify({
        route,
        clients: clients.length,
        requests: 120,
        errors,
        durationMs: Math.round(performance.now() - start),
        p95Ms: Math.ceil(p95),
      }),
    );
    expect(errors).toBe(0);
    expect(p95).toBeLessThan(300);
  }
} finally {
  await browser.close();
}
