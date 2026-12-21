// Opens the built site in headless Chrome, waits for the app to start, and prints screenshots
// (base64) of each screen plus any console errors, so the build log shows how it looks.
import { chromium } from 'playwright';

const url = process.argv[2] || 'http://localhost:8080/';
// The CI machine has no GPU: let Chrome draw WebGL in software (test only).
const browser = await chromium.launch({ channel: 'chromium', args: ['--enable-unsafe-swiftshader', '--use-angle=swiftshader', '--ignore-gpu-blocklist', '--enable-webgl'] });
const errors = [];

function dump(name, png) {
  const b = png.toString('base64');
  for (let i = 0; i < b.length; i += 4000) console.log('BW64 ' + name + ' ' + b.slice(i, i + 4000));
}

async function open(w, h) {
  const page = await browser.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: 1 });
  page.on('console', m => { if (m.type() === 'error') errors.push(`[${w}] ${m.text()}`); });
  page.on('pageerror', e => errors.push(`[${w} pageerror] ${e.name}: ${e.message}`));
  const t0 = Date.now();
  await page.goto(url);
  try { await page.waitForSelector('#bw-loading', { state: 'detached', timeout: 90000 }); console.log(`STARTED ${w}x${h} after ${((Date.now() - t0) / 1000).toFixed(1)}s`); }
  catch { console.log(`NOT STARTED ${w}x${h}`); }
  await page.waitForTimeout(5000);
  return page;
}

// Phone size: every tab, then Tamil.
const W = 412, H = 860;
const phone = await open(W, H);
const tabs = ['today', 'bible', 'stories', 'pray', 'church'];
for (let i = 0; i < tabs.length; i++) {
  await phone.mouse.click(W * (0.155 + i * 0.1725), H - 42);
  await phone.waitForTimeout(3000);
  dump('p_' + tabs[i], await phone.screenshot());
}
await phone.mouse.click(W * 0.155, H - 42);            // back to Today
await phone.waitForTimeout(1500);
await phone.mouse.click(36, 32);                       // language menu
await phone.waitForTimeout(1200);
await phone.mouse.click(40, 135);                      // தமிழ்
await phone.waitForTimeout(3500);
dump('p_today_ta', await phone.screenshot());
await phone.mouse.click(W * 0.3275, H - 42);           // Bible in Tamil
await phone.waitForTimeout(3500);
dump('p_bible_ta', await phone.screenshot());

// Desktop size.
const desk = await open(1280, 800);
dump('d_today', await desk.screenshot());

console.log('ERRORS ' + errors.length);
errors.slice(0, 30).forEach(e => console.log(e.slice(0, 500)));
await browser.close();
