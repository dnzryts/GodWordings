// Opens the built site in headless Chrome (phone-sized), waits for the app to start,
// prints console errors and a screenshot (base64) so the build log shows how it looks.
import { chromium } from 'playwright';

const url = process.argv[2] || 'http://localhost:8080/';
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 412, height: 860 }, deviceScaleFactor: 1 });
const errors = [];
page.on('console', m => { const t = `[${m.type()}] ${m.text()}`; if (m.type() === 'error' || m.type() === 'warning' || m.text().includes('BW-')) errors.push(t); console.log('CONSOLE ' + t.slice(0, 1500)); });
page.on('pageerror', e => { errors.push(`[pageerror] ${e.message}`); console.log('PAGEERROR ' + e.message + ' ' + (e.stack || '').slice(0, 3000)); });
const t0 = Date.now();
// 1) Plain Compose test page.
const probe = await browser.newPage({ viewport: { width: 412, height: 300 } });
probe.on('console', m => console.log('PROBE ' + m.type() + ' ' + m.text().slice(0, 1500)));
probe.on('pageerror', e => console.log('PROBE-PAGEERROR ' + e.message));
await probe.goto(url + '?probe=1');
try { await probe.waitForSelector('#bw-loading', { state: 'detached', timeout: 60000 }); console.log('PROBE STARTED'); } catch { console.log('PROBE NOT STARTED'); }
const pb = (await probe.screenshot()).toString('base64');
for (let i = 0; i < pb.length; i += 4000) console.log('BW64 probe ' + pb.slice(i, i + 4000));
await probe.close();
await page.goto(url);
let started = true;
try { await page.waitForSelector('#bw-loading', { state: 'detached', timeout: 90000 }); }
catch { started = false; }
console.log(`STARTED=${started} after ${((Date.now() - t0) / 1000).toFixed(1)}s`);
await page.waitForTimeout(6000);
const shots = [['today', null]];
for (const [name] of shots) {
  const png = await page.screenshot();
  console.log(`BWSHOT ${name} ${png.length}`);
  const b64 = png.toString('base64');
  for (let i = 0; i < b64.length; i += 4000) console.log('BW64 ' + name + ' ' + b64.slice(i, i + 4000));
}
// Tap the second bottom tab (Bible) and capture again.
await page.mouse.click(412 * 0.3, 860 - 50);
await page.waitForTimeout(5000);
const png2 = await page.screenshot();
const b2 = png2.toString('base64');
for (let i = 0; i < b2.length; i += 4000) console.log('BW64 bible ' + b2.slice(i, i + 4000));
console.log('ERRORS ' + errors.length);
errors.slice(0, 40).forEach(e => console.log(e.slice(0, 500)));
await browser.close();
