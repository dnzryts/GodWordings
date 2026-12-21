// Opens the test build (talking to the emulators), signs in as the sample pastor and takes a
// screenshot of each screen. Prints them as base64 so the build log carries them.
import { chromium } from 'playwright';

const url = process.argv[2] || 'http://localhost:5173/';
const browser = await chromium.launch({ channel: 'chromium' });
const errors = [];
const dump = (name, png) => { const b = png.toString('base64'); for (let i = 0; i < b.length; i += 4000) console.log(`BW64 ${name} ${b.slice(i, i + 4000)}`); };

async function page(w, h) {
  const p = await browser.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: 1 });
  p.on('console', (m) => { if (m.type() === 'error') errors.push(`${m.text()}`); });
  p.on('pageerror', (e) => errors.push(`pageerror ${e.message}`));
  return p;
}
async function shot(p, hash, name, wait = 2500) {
  await p.goto(url + '#' + hash);
  await p.waitForTimeout(wait);
  dump(name, await p.screenshot());
  console.log('SHOT ' + name);
}

const d = await page(1366, 860);
await shot(d, '/', 'landing');
await shot(d, '/c/grace', 'public');
await d.goto(url + '#/signin');
await d.waitForTimeout(1500);
await d.fill('input[type=email]', 'pastor@example.com');
await d.fill('input[type=password]', 'prayer123');
await d.click('button:has-text("Sign in")');
await d.waitForTimeout(3000);
dump('churches', await d.screenshot()); console.log('SHOT churches');
await shot(d, '/admin/grace', 'admin_overview', 4000);
await shot(d, '/admin/grace/members', 'admin_members');
await shot(d, '/admin/grace/requests', 'admin_requests');
await shot(d, '/admin/grace/announcements', 'admin_announcements');
await shot(d, '/admin/grace/meetings', 'admin_meetings');
await shot(d, '/admin/grace/testimonies', 'admin_testimonies');
await shot(d, '/admin/grace/settings', 'admin_settings');
await d.click('button:has-text("Verse of the day")'); await d.waitForTimeout(800);
dump('admin_settings_verse', await d.screenshot()); console.log('SHOT admin_settings_verse');
await shot(d, '/app/grace', 'member_today', 4000);
await shot(d, '/app/grace/prayer', 'member_prayer');
await shot(d, '/app/grace/groups', 'member_groups');
await shot(d, '/app/grace/bible', 'member_bible', 3500);

const m = await page(390, 844);
await shot(m, '/', 'phone_landing');
await shot(m, '/c/grace', 'phone_public');

console.log('ERRORS ' + errors.length);
errors.slice(0, 30).forEach((e) => console.log('ERR ' + e.slice(0, 400)));
await browser.close();
