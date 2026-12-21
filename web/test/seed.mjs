// Fills the local Firebase emulators with a sample church for the screenshot check.
// Writes go straight to the emulator as the "owner" (no rules); nothing touches the real project.
const PID = 'godwordings-e09ef';
const FS = `http://127.0.0.1:8080/v1/projects/${PID}/databases/(default)/documents`;
const AUTH = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1';

const val = (v) => {
  if (v === null || v === undefined) return { nullValue: null };
  if (v instanceof Date) return { timestampValue: v.toISOString() };
  if (typeof v === 'boolean') return { booleanValue: v };
  if (typeof v === 'number') return Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v };
  if (typeof v === 'string') return { stringValue: v };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(val) } };
  return { mapValue: { fields: Object.fromEntries(Object.entries(v).map(([k, x]) => [k, val(x)])) } };
};
async function put(path, data) {
  const r = await fetch(`${FS}/${path}`, {
    method: 'PATCH', headers: { Authorization: 'Bearer owner', 'Content-Type': 'application/json' },
    body: JSON.stringify({ fields: Object.fromEntries(Object.entries(data).map(([k, v]) => [k, val(v)])) }),
  });
  if (!r.ok) throw new Error(`${path}: ${r.status} ${await r.text()}`);
}
async function user(email, name) {
  const r = await fetch(`${AUTH}/accounts:signUp?key=test`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password: 'prayer123', displayName: name, returnSecureToken: true }),
  });
  const j = await r.json();
  if (!j.localId) throw new Error(JSON.stringify(j));
  return j.localId;
}

const now = Date.now();
const ago = (h) => new Date(now - h * 3600000);
const iso = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
const day = (n) => { const d = new Date(); d.setDate(d.getDate() + n); return d; };

const pastor = await user('pastor@example.com', 'Pastor Daniel Raj');
const leader = await user('leader@example.com', 'Grace Thomas');
const people = [];
for (const [e, n] of [['priya@example.com', 'Priya Selvam'], ['john@example.com', 'John Samuel'], ['ruth@example.com', 'Ruth Mary'], ['anand@example.com', 'Anand Kumar'], ['esther@example.com', 'Esther Joseph']]) people.push([await user(e, n), n]);

const cid = 'grace';
await put(`churches/${cid}`, {
  name: 'Grace Community Church', city: 'Singapore', code: 'GRC234', ownerUid: pastor, createdAt: ago(900),
  premiumUntil: new Date(now + 300 * 86400000),
  about: 'A family of believers in the heart of the city. Tamil and English worship every Sunday — everyone is welcome.',
  address: '12 Hope Street, #03-01\nSingapore 238888', mapUrl: 'https://maps.google.com/?q=Singapore', phone: '+65 6123 4567',
  email: 'hello@gracechurch.example', website: 'https://gracechurch.example',
  services: JSON.stringify([
    { id: 1, title: 'Sunday Tamil Service', days: [7], date: '', time: '09:00', remind: 30 },
    { id: 2, title: 'Sunday English Service', days: [7], date: '', time: '11:30', remind: 30 },
    { id: 3, title: 'Friday Prayer', days: [5], date: '', time: '19:30', remind: 60 },
  ]),
  channels: JSON.stringify([{ key: 'c:UCaaaaaaaaaaaaaaaaaaaaaa', title: 'Grace Church Sermons', url: '' }]),
  verseTime: '06:30',
  verses: JSON.stringify([
    { date: iso(day(0)), ref: 'Isaiah 41:10', text: 'Fear thou not; for I am with thee: be not dismayed; for I am thy God: I will strengthen thee; yea, I will help thee.' },
    { date: iso(day(1)), ref: 'Psalm 46:1', text: 'God is our refuge and strength, a very present help in trouble.' },
    { date: iso(day(2)), ref: 'Philippians 4:13', text: 'I can do all things through Christ which strengtheneth me.' },
  ]),
  logoAt: 0, backgrounds: [], planId: 'gospels30', planStart: iso(day(-4)), pastorAt: 0,
});
await put(`churches/${cid}/members/${pastor}`, { name: 'Pastor Daniel Raj', role: 'pastor', joinedAt: ago(900), groups: ['youth'], e2eKey: '' });
await put(`churches/${cid}/members/${leader}`, { name: 'Grace Thomas', role: 'leader', joinedAt: ago(700), groups: ['youth', 'women'], e2eKey: '' });
for (const [i, [u, n]] of people.entries()) await put(`churches/${cid}/members/${u}`, { name: n, role: 'member', joinedAt: ago(20 + i * 60), groups: i % 2 ? ['youth'] : ['women'], e2eKey: '' });
for (const u of [pastor, leader, ...people.map((p) => p[0])]) await put(`users/${u}`, { churches: [cid] });

await put(`churches/${cid}/announcements/a1`, { title: 'Christmas Carol Service', body: 'Join us on 24 December at 7 pm for carols, the Christmas story and fellowship. Bring your family and friends!', uid: pastor, name: 'Pastor Daniel Raj', createdAt: ago(5), pinned: true });
await put(`churches/${cid}/announcements/a2`, { title: 'Youth camp registration', body: 'Registration for the January youth camp is open until 31 December. Speak to Grace.', uid: leader, name: 'Grace Thomas', createdAt: ago(30), pinned: false });
await put(`churches/${cid}/announcements/a3`, { title: 'Food drive', body: 'This Sunday we collect rice, dhal and oil for families in need.', uid: pastor, name: 'Pastor Daniel Raj', createdAt: ago(80), pinned: false });

await put(`churches/${cid}/groups/youth`, { name: 'Youth Fellowship', description: 'Young adults 18–30: worship, Bible study and fun.', leaderUid: leader, leaderName: 'Grace Thomas', days: [6], time: '18:00', place: 'Church hall', createdAt: ago(600) });
await put(`churches/${cid}/groups/women`, { name: "Women's Prayer Circle", description: 'Praying for our families and our city.', leaderUid: leader, leaderName: 'Grace Thomas', days: [3], time: '10:30', place: 'Online', createdAt: ago(500) });
await put(`churches/${cid}/groups/youth/members/${leader}`, { name: 'Grace Thomas', joinedAt: ago(600) });
await put(`churches/${cid}/groups/youth/members/${pastor}`, { name: 'Pastor Daniel Raj', joinedAt: ago(600) });
await put(`churches/${cid}/groups/youth/messages/m1`, { uid: leader, name: 'Grace Thomas', text: 'See you all on Saturday! We start with worship at 6.', createdAt: ago(3) });
await put(`churches/${cid}/groups/youth/messages/m2`, { uid: people[1][0], name: people[1][1], text: 'Amen, I will bring snacks 🙂', createdAt: ago(2) });

const [p0, p1, p2] = people;
await put(`churches/${cid}/requests/r1`, { uid: p0[0], name: p0[1], text: 'Please pray for my mother’s surgery on Thursday, for the doctors and for a quick recovery.', pastorOnly: false, status: 'open', createdAt: ago(4), public: true, prayedCount: 12 });
await put(`churches/${cid}/requests/r2`, { uid: p1[0], name: p1[1], text: 'Pray for my job interview next week.', pastorOnly: false, status: 'praying', createdAt: ago(26), public: true, prayedCount: 7 });
await put(`churches/${cid}/requests/r3`, { uid: p2[0], name: p2[1], text: 'Going through a hard season at home. Please pray for peace and wisdom.', pastorOnly: true, status: 'open', createdAt: ago(9), public: false, prayedCount: 0, lastReplyAt: ago(8), lastReplyFrom: p2[0] });
await put(`churches/${cid}/requests/r4`, { uid: p0[0], name: p0[1], text: 'Thank God — my visa was approved!', pastorOnly: false, status: 'answered', createdAt: ago(200), public: false, prayedCount: 0 });
await put(`churches/${cid}/requests/r3/replies/x1`, { uid: pastor, name: 'Pastor Daniel Raj', text: 'Praying with you, Ruth. “The Lord is nigh unto them that are of a broken heart.” Psalm 34:18', createdAt: ago(8.5) });

await put(`churches/${cid}/testimonies/t1`, { uid: p1[0], name: p1[1], text: 'After months of searching, God opened a door for a new job — closer to home and to church. He is faithful!', approved: true, praises: 9, createdAt: ago(100), approvedAt: ago(99) });
await put(`churches/${cid}/testimonies/t2`, { uid: p0[0], name: p0[1], text: 'My father was healed after the church prayed together. Thank you all for standing with us.', approved: false, praises: 0, createdAt: ago(6) });

await put(`churches/${cid}/meetings/mt1`, { title: 'Friday Prayer Meeting', description: 'Praying for the Christmas outreach.', startsAt: new Date(day(3).setHours(19, 30, 0, 0)), durationMin: 60, link: '', inApp: true, video: true, groupId: '', channel: 'bw_test', createdBy: pastor, createdByName: 'Pastor Daniel Raj', createdAt: ago(10) });
await put(`churches/${cid}/meetings/mt2`, { title: 'Youth Bible Study', description: 'Gospel of John, chapter 15.', startsAt: new Date(day(5).setHours(18, 0, 0, 0)), durationMin: 90, link: 'https://meet.google.com/abc-defg-hij', inApp: false, video: false, groupId: 'youth', channel: 'bw_test2', createdBy: leader, createdByName: 'Grace Thomas', createdAt: ago(10) });

await put(`churches/${cid}/threads/${p2[0]}`, { memberName: p2[1], lastText: 'Thank you Pastor, that verse helped.', lastAt: ago(7), lastFrom: p2[0] });
await put(`churches/${cid}/threads/${p2[0]}/messages/c1`, { uid: p2[0], name: p2[1], text: 'Thank you Pastor, that verse helped.', createdAt: ago(7) });

const today = iso(day(0));
await put(`churches/${cid}/days/${today}/reflections/${p0[0]}`, { uid: p0[0], name: p0[1], text: 'His strength is enough for my mother’s surgery. I will not fear.', amen: true, at: ago(2) });
await put(`churches/${cid}/days/${today}/reflections/${p1[0]}`, { uid: p1[0], name: p1[1], amen: true, at: ago(1) });
await put(`churches/${cid}/days/${today}/reflections/${leader}`, { uid: leader, name: 'Grace Thomas', text: 'Reminded that He holds my right hand today.', amen: true, at: ago(0.5) });
for (const [u, n] of [p0, p1]) await put(`churches/${cid}/plan/${u}`, { uid: u, name: n, planId: 'gospels30', start: iso(day(-4)), done: [0, 1, 2, 3, 4], at: ago(1) });

await put(`public/${cid}`, {
  enabled: true, name: 'Grace Community Church', city: 'Singapore',
  about: 'A family of believers in the heart of the city. Tamil and English worship every Sunday — everyone is welcome.',
  address: '12 Hope Street, #03-01\nSingapore 238888', mapUrl: 'https://maps.google.com/?q=Singapore', phone: '+65 6123 4567',
  email: 'hello@gracechurch.example', website: 'https://gracechurch.example',
  services: [
    { id: 1, title: 'Sunday Tamil Service', days: [7], date: '', time: '09:00', address: '' },
    { id: 2, title: 'Sunday English Service', days: [7], date: '', time: '11:30', address: '' },
    { id: 3, title: 'Friday Prayer', days: [5], date: '', time: '19:30', address: '' },
  ],
  channels: [{ key: 'c:UCaaaaaaaaaaaaaaaaaaaaaa', title: 'Grace Church Sermons', url: '' }],
  verses: [{ date: today, ref: 'Isaiah 41:10', text: 'Fear thou not; for I am with thee: be not dismayed; for I am thy God: I will strengthen thee; yea, I will help thee.' }],
  logo: '', updatedAt: new Date(),
});
console.log('Seeded church', cid);
