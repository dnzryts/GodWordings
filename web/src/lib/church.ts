// Church data on Firestore — the same documents and fields the phone app reads and writes,
// so anything done on the web shows up on phones (and the other way round).
import {
  Timestamp, addDoc, collection, deleteDoc, doc, getDoc, getDocs, limit, orderBy, query, setDoc, where,
  type DocumentData, type DocumentSnapshot, type QueryConstraint,
} from 'firebase/firestore';
import { auth, db } from '../firebase';
import { notify } from './push';
import type {
  Announcement, Church, ChurchInfo, ChurchService, DayVerse, Group, Meeting, Member, Message, MyChurch, PlanProgress,
  PrayerRequest, PublicPage, Reflection, RequestStatus, Role, SharedChannel, Testimony, Thread,
} from './types';
import { isoDate, newChannel, newCode, nums, num, parseJson, str, strs, toDate } from './util';

export const uid = () => auth.currentUser?.uid ?? '';
export const myName = () => {
  const u = auth.currentUser;
  return (u?.displayName || u?.email?.split('@')[0] || '').trim();
};
const now = () => Timestamp.now();
const merge = (path: string, data: DocumentData) => setDoc(doc(db, path), data, { merge: true });
const list = async (path: string, ...c: QueryConstraint[]) => (await getDocs(query(collection(db, path), ...c))).docs;

// ------------------------------------------------------------------ mapping

export function toChurch(d: DocumentSnapshot): Church {
  const x = d.data() ?? {};
  const info: ChurchInfo = {
    address: str(x.address), mapUrl: str(x.mapUrl), phone: str(x.phone), email: str(x.email), website: str(x.website), about: str(x.about),
    services: parseJson<ChurchService[]>(x.services, []),
    channels: parseJson<SharedChannel[]>(x.channels, []),
    verseTime: str(x.verseTime),
    verses: parseJson<DayVerse[]>(x.verses, []),
    logoAt: num(x.logoAt), backgrounds: strs(x.backgrounds), planId: str(x.planId), planStart: str(x.planStart), pastorAt: num(x.pastorAt),
    card: {
      logo: str(x.cardLogo) || 'top', photo: str(x.cardPhoto) || 'right', lettering: str(x.cardLettering) || 'elegant',
      frame: str(x.cardFrame) || 'circle', ink: str(x.cardInk) || 'gold', bold: typeof x.cardBold === 'boolean' ? x.cardBold : true,
    },
  };
  return {
    id: d.id, name: str(x.name), city: str(x.city), code: str(x.code), ownerUid: str(x.ownerUid),
    premiumUntil: toDate(x.premiumUntil), trialUntil: toDate(x.trialUntil), info,
  };
}
const toMember = (d: DocumentSnapshot): Member => {
  const x = d.data() ?? {};
  return { uid: d.id, name: str(x.name), role: (['pastor', 'leader'].includes(x.role) ? x.role : 'member') as Role, joinedAt: toDate(x.joinedAt), groups: strs(x.groups), encrypted: !!str(x.e2eKey) };
};
const toAnnouncement = (d: DocumentSnapshot): Announcement => {
  const x = d.data() ?? {};
  return { id: d.id, title: str(x.title), body: str(x.body), uid: str(x.uid), name: str(x.name), createdAt: toDate(x.createdAt), pinned: !!x.pinned };
};
const toGroup = (d: DocumentSnapshot): Group => {
  const x = d.data() ?? {};
  return { id: d.id, name: str(x.name), description: str(x.description), leaderUid: str(x.leaderUid), leaderName: str(x.leaderName), days: nums(x.days), time: str(x.time), place: str(x.place) };
};
const toMessage = (d: DocumentSnapshot): Message => {
  const x = d.data() ?? {};
  return { id: d.id, uid: str(x.uid), name: str(x.name), text: str(x.text), createdAt: toDate(x.createdAt), locked: !!x.enc };
};
const toRequest = (d: DocumentSnapshot): PrayerRequest => {
  const x = d.data() ?? {};
  return {
    id: d.id, uid: str(x.uid), name: str(x.name), text: str(x.text), pastorOnly: !!x.pastorOnly,
    status: (['praying', 'answered'].includes(x.status) ? x.status : 'open') as RequestStatus,
    createdAt: toDate(x.createdAt), lastReplyAt: toDate(x.lastReplyAt), lastReplyFrom: str(x.lastReplyFrom),
    locked: !!x.enc, public: !!x.public, prayedCount: num(x.prayedCount),
  };
};
const toMeeting = (d: DocumentSnapshot): Meeting => {
  const x = d.data() ?? {};
  return {
    id: d.id, title: str(x.title), description: str(x.description), startsAt: toDate(x.startsAt), durationMin: num(x.durationMin) || 60,
    link: str(x.link), inApp: !!x.inApp, video: !!x.video, groupId: str(x.groupId), createdBy: str(x.createdBy), createdByName: str(x.createdByName),
  };
};
const toTestimony = (d: DocumentSnapshot): Testimony => {
  const x = d.data() ?? {};
  return { id: d.id, uid: str(x.uid), name: str(x.name), text: str(x.text), approved: !!x.approved, createdAt: toDate(x.createdAt), praises: num(x.praises) };
};

// ------------------------------------------------------------------ churches

export async function saveProfileName(name: string) {
  await merge(`users/${uid()}`, { name, email: auth.currentUser?.email ?? '' });
}

/** Your churches. A church you were removed from (or that was deleted) is left out. */
export async function myChurches(): Promise<MyChurch[]> {
  const ids = strs((await getDoc(doc(db, `users/${uid()}`))).data()?.churches);
  const out: MyChurch[] = [];
  for (const id of ids) {
    try {
      const c = await getDoc(doc(db, `churches/${id}`));
      const m = await getDoc(doc(db, `churches/${id}/members/${uid()}`));
      if (c.exists() && m.exists()) out.push({ church: toChurch(c), me: toMember(m) });
    } catch (e) {
      if (!/permission/i.test(String(e))) throw e;
    }
  }
  return out;
}

export async function myChurch(cid: string): Promise<MyChurch> {
  const c = await getDoc(doc(db, `churches/${cid}`));
  const m = await getDoc(doc(db, `churches/${cid}/members/${uid()}`));
  if (!c.exists() || !m.exists()) throw new Error("You're not a member of this church.");
  return { church: toChurch(c), me: toMember(m) };
}

async function setMyChurches(change: (ids: string[]) => string[]) {
  const ids = strs((await getDoc(doc(db, `users/${uid()}`))).data()?.churches);
  await merge(`users/${uid()}`, { churches: [...new Set(change(ids))], name: myName(), email: auth.currentUser?.email ?? '' });
}

const memberFields = (role: Role) => ({ name: myName(), role, joinedAt: now(), groups: [], e2eKey: '' });

export async function findChurch(code: string): Promise<Church | null> {
  const docs = await list('churches', where('code', '==', code.trim().toUpperCase()));
  return docs[0] ? toChurch(docs[0]) : null;
}

export async function createChurch(name: string, city: string): Promise<string> {
  let code = newCode();
  while (await findChurch(code)) code = newCode();
  const ref = await addDoc(collection(db, 'churches'), { name: name.trim(), city: city.trim(), code, ownerUid: uid(), createdAt: now() });
  await setDoc(doc(db, `churches/${ref.id}/members/${uid()}`), memberFields('pastor'));
  await setMyChurches((ids) => [...ids, ref.id]);
  return ref.id;
}

export async function joinChurch(c: Church) {
  const m = await getDoc(doc(db, `churches/${c.id}/members/${uid()}`)).catch(() => null);
  if (!m?.exists()) await setDoc(doc(db, `churches/${c.id}/members/${uid()}`), memberFields('member'));
  await setMyChurches((ids) => [...ids, c.id]);
}

export async function leaveChurch(cid: string) {
  await deleteDoc(doc(db, `churches/${cid}/members/${uid()}`)).catch(() => {});
  await setMyChurches((ids) => ids.filter((i) => i !== cid));
}

/** Saves the church settings every member's phone picks up (pastor only). Same fields as the phone app. */
export async function saveChurchSettings(cid: string, name: string, city: string, info: ChurchInfo) {
  const path = `churches/${cid}`;
  await merge(path, {
    name: name.trim(), city: city.trim(),
    address: info.address.trim(), mapUrl: info.mapUrl.trim(), phone: info.phone.trim(), email: info.email.trim(),
    website: info.website.trim(), about: info.about.trim(),
    services: JSON.stringify(info.services.map((s) => ({ ...s, fromChurch: '' }))),
    channels: JSON.stringify(info.channels),
    verseTime: info.verseTime.trim(),
    verses: JSON.stringify([...info.verses].sort((a, b) => a.date.localeCompare(b.date)).slice(-60)),
    logoAt: info.logoAt, backgrounds: info.backgrounds.slice(0, 12), planId: info.planId, planStart: info.planStart,
    pastorAt: info.pastorAt, cardLogo: info.card.logo, cardPhoto: info.card.photo, cardLettering: info.card.lettering,
    cardFrame: info.card.frame, cardInk: info.card.ink, cardBold: info.card.bold,
    settingsAt: now(),
  });
  notify('settings', path);
}

// ------------------------------------------------------------------ members

export async function members(cid: string): Promise<Member[]> {
  const order: Record<Role, number> = { pastor: 0, leader: 1, member: 2 };
  return (await list(`churches/${cid}/members`)).map(toMember)
    .sort((a, b) => order[a.role] - order[b.role] || a.name.localeCompare(b.name));
}
export const setRole = (cid: string, memberUid: string, role: Role) => merge(`churches/${cid}/members/${memberUid}`, { role });
export const removeMember = (cid: string, memberUid: string) => deleteDoc(doc(db, `churches/${cid}/members/${memberUid}`));

// ------------------------------------------------------------------ announcements

export async function announcements(cid: string): Promise<Announcement[]> {
  const all = (await list(`churches/${cid}/announcements`, orderBy('createdAt', 'desc'), limit(60))).map(toAnnouncement);
  return [...all.filter((a) => a.pinned), ...all.filter((a) => !a.pinned)];
}
export async function postAnnouncement(cid: string, title: string, body: string) {
  const ref = await addDoc(collection(db, `churches/${cid}/announcements`), {
    title: title.trim(), body: body.trim(), uid: uid(), name: myName(), createdAt: now(), pinned: false,
  });
  notify('announcement', ref.path);
}
export const pinAnnouncement = (cid: string, id: string, pinned: boolean) => merge(`churches/${cid}/announcements/${id}`, { pinned });
export const deleteAnnouncement = (cid: string, id: string) => deleteDoc(doc(db, `churches/${cid}/announcements/${id}`));

// ------------------------------------------------------------------ groups

export async function groups(cid: string): Promise<Group[]> {
  return (await list(`churches/${cid}/groups`)).map(toGroup).sort((a, b) => a.name.localeCompare(b.name));
}
export async function saveGroup(cid: string, id: string | null, g: Omit<Group, 'id'>) {
  const fields = { name: g.name.trim(), description: g.description.trim(), leaderUid: g.leaderUid, leaderName: g.leaderName, days: [...g.days].sort(), time: g.time, place: g.place.trim() };
  if (id) await merge(`churches/${cid}/groups/${id}`, fields);
  else await addDoc(collection(db, `churches/${cid}/groups`), { ...fields, createdAt: now() });
}
export const deleteGroup = (cid: string, id: string) => deleteDoc(doc(db, `churches/${cid}/groups/${id}`));
export async function groupMembers(cid: string, gid: string) {
  return (await list(`churches/${cid}/groups/${gid}/members`)).map((d) => ({ uid: d.id, name: str(d.data().name) }));
}
export async function joinGroup(cid: string, gid: string, join: boolean, myGroups: string[]) {
  if (join) await setDoc(doc(db, `churches/${cid}/groups/${gid}/members/${uid()}`), { name: myName(), joinedAt: now() }, { merge: true });
  else await deleteDoc(doc(db, `churches/${cid}/groups/${gid}/members/${uid()}`)).catch(() => {});
  const next = join ? [...new Set([...myGroups, gid])] : myGroups.filter((g) => g !== gid);
  await merge(`churches/${cid}/members/${uid()}`, { groups: next });
  return next;
}

// ------------------------------------------------------------------ messages (group chat, private chat, replies)

export async function messages(parent: string, coll = 'messages'): Promise<Message[]> {
  return (await list(`${parent}/${coll}`, orderBy('createdAt', 'desc'), limit(100))).map(toMessage).reverse();
}
export async function send(parent: string, text: string, coll = 'messages') {
  const ref = await addDoc(collection(db, `${parent}/${coll}`), { uid: uid(), name: myName(), text: text.trim(), createdAt: now() });
  const kind = coll === 'replies' ? 'reply' : parent.includes('/groups/') ? 'group' : parent.includes('/threads/') ? 'direct' : '';
  if (kind) notify(kind, ref.path);
  return ref;
}
export const deleteMessage = (path: string) => deleteDoc(doc(db, path));

// ------------------------------------------------------------------ prayer requests

export async function postRequest(cid: string, text: string, pastorOnly: boolean, isPublic: boolean) {
  const ref = await addDoc(collection(db, `churches/${cid}/requests`), {
    uid: uid(), name: myName(), text: text.trim(), pastorOnly: pastorOnly && !isPublic, status: 'open',
    createdAt: now(), public: isPublic, prayedCount: 0,
  });
  notify('request', ref.path);
}
export async function myRequests(cid: string) {
  return (await list(`churches/${cid}/requests`, where('uid', '==', uid()))).map(toRequest)
    .sort((a, b) => (b.createdAt?.getTime() ?? 0) - (a.createdAt?.getTime() ?? 0));
}
/** What the pastoral team can see: all for the pastor, shared ones for leaders. */
export async function allRequests(cid: string, role: Role) {
  const c = role === 'pastor' ? [] : [where('pastorOnly', '==', false)];
  return (await list(`churches/${cid}/requests`, ...c)).map(toRequest)
    .sort((a, b) => ((b.lastReplyAt ?? b.createdAt)?.getTime() ?? 0) - ((a.lastReplyAt ?? a.createdAt)?.getTime() ?? 0));
}
export async function prayerWall(cid: string) {
  return (await list(`churches/${cid}/requests`, where('public', '==', true))).map(toRequest)
    .sort((a, b) => (b.createdAt?.getTime() ?? 0) - (a.createdAt?.getTime() ?? 0));
}
export const setRequestStatus = (cid: string, id: string, status: RequestStatus) => merge(`churches/${cid}/requests/${id}`, { status });
export const deleteRequest = (cid: string, id: string) => deleteDoc(doc(db, `churches/${cid}/requests/${id}`));
export const requestPath = (cid: string, id: string) => `churches/${cid}/requests/${id}`;
export async function reply(cid: string, id: string, text: string) {
  await send(requestPath(cid, id), text, 'replies');
  await merge(requestPath(cid, id), { lastReplyAt: now(), lastReplyFrom: uid() });
}
/** "I prayed" — once per person; the count is everyone who prayed. */
export async function prayFor(cid: string, id: string) {
  const base = requestPath(cid, id);
  const mine = await getDoc(doc(db, `${base}/prayed/${uid()}`));
  if (!mine.exists()) {
    await setDoc(doc(db, `${base}/prayed/${uid()}`), { uid: uid(), name: myName(), at: now() });
    notify('prayed', `${base}/prayed/${uid()}`);
  }
  const n = (await list(`${base}/prayed`)).length;
  await merge(base, { prayedCount: n });
  return n;
}
export async function prayedBy(cid: string, id: string) {
  return (await list(`${requestPath(cid, id)}/prayed`)).map((d) => str(d.data().name));
}

// ------------------------------------------------------------------ private chats with the pastoral team

export const threadPath = (cid: string, memberUid: string) => `churches/${cid}/threads/${memberUid}`;
export async function threads(cid: string): Promise<Thread[]> {
  return (await list(`churches/${cid}/threads`, orderBy('lastAt', 'desc'), limit(100))).map((d) => {
    const x = d.data();
    return { memberUid: d.id, memberName: str(x.memberName), lastText: str(x.lastText), lastAt: toDate(x.lastAt), lastFrom: str(x.lastFrom) };
  });
}
export async function sendDirect(cid: string, memberUid: string, text: string, memberName?: string) {
  const path = threadPath(cid, memberUid);
  await send(path, text);
  const f: DocumentData = { lastText: text.trim().slice(0, 120), lastAt: now(), lastFrom: uid() };
  if (memberUid === uid()) f.memberName = myName();
  else if (memberName) f.memberName = memberName;
  await merge(path, f);
}

// ------------------------------------------------------------------ meetings

export async function meetings(cid: string, me: Member): Promise<Meeting[]> {
  let docs: DocumentSnapshot[];
  if (me.role !== 'member') docs = await list(`churches/${cid}/meetings`);
  else {
    docs = [];
    for (const g of ['', ...me.groups]) docs.push(...(await list(`churches/${cid}/meetings`, where('groupId', '==', g)).catch(() => [])));
  }
  const seen = new Set<string>();
  return docs.map(toMeeting).filter((m) => !seen.has(m.id) && !!seen.add(m.id))
    .sort((a, b) => (a.startsAt?.getTime() ?? 0) - (b.startsAt?.getTime() ?? 0));
}
export async function saveMeeting(cid: string, id: string | null, m: { title: string; description: string; startsAt: Date; durationMin: number; link: string; inApp: boolean; video: boolean; groupId: string }) {
  const fields = { ...m, title: m.title.trim(), description: m.description.trim(), link: m.link.trim(), startsAt: Timestamp.fromDate(m.startsAt) };
  if (id) await merge(`churches/${cid}/meetings/${id}`, fields);
  else {
    const ref = await addDoc(collection(db, `churches/${cid}/meetings`), { ...fields, channel: newChannel(), createdBy: uid(), createdByName: myName(), createdAt: now() });
    notify('meeting', ref.path);
  }
}
export const deleteMeeting = (cid: string, id: string) => deleteDoc(doc(db, `churches/${cid}/meetings/${id}`));

// ------------------------------------------------------------------ testimonies

export async function testimonies(cid: string) {
  return (await list(`churches/${cid}/testimonies`, where('approved', '==', true))).map(toTestimony)
    .sort((a, b) => (b.createdAt?.getTime() ?? 0) - (a.createdAt?.getTime() ?? 0));
}
export async function pendingTestimonies(cid: string, leader: boolean) {
  const docs = leader ? await list(`churches/${cid}/testimonies`, where('approved', '==', false))
    : (await list(`churches/${cid}/testimonies`, where('uid', '==', uid()))).filter((d) => !d.data().approved);
  return docs.map(toTestimony);
}
export async function shareTestimony(cid: string, text: string) {
  const ref = await addDoc(collection(db, `churches/${cid}/testimonies`), { uid: uid(), name: myName(), text: text.trim(), approved: false, praises: 0, createdAt: now() });
  notify('testimonyNew', ref.path);
}
export async function approveTestimony(cid: string, id: string) {
  await merge(`churches/${cid}/testimonies/${id}`, { approved: true, approvedBy: uid(), approvedAt: now() });
  notify('testimony', `churches/${cid}/testimonies/${id}`);
}
export const deleteTestimony = (cid: string, id: string) => deleteDoc(doc(db, `churches/${cid}/testimonies/${id}`));
export async function praise(cid: string, id: string) {
  const base = `churches/${cid}/testimonies/${id}`;
  const mine = await getDoc(doc(db, `${base}/praise/${uid()}`));
  if (!mine.exists()) await setDoc(doc(db, `${base}/praise/${uid()}`), { uid: uid(), at: now() });
  const n = (await list(`${base}/praise`)).length;
  await merge(base, { praises: n });
  return n;
}

// ------------------------------------------------------------------ verse of the day reflections, reading plan

export async function reflections(cid: string, date = isoDate()): Promise<Reflection[]> {
  return (await list(`churches/${cid}/days/${date}/reflections`)).map((d) => {
    const x = d.data();
    return { uid: d.id, name: str(x.name), text: str(x.text), amen: !!x.amen, at: toDate(x.at) };
  }).sort((a, b) => (b.at?.getTime() ?? 0) - (a.at?.getTime() ?? 0));
}
export async function reflect(cid: string, text: string | null, amen: boolean, date = isoDate()) {
  const f: DocumentData = { uid: uid(), name: myName(), amen, at: now() };
  if (text !== null) f.text = text.trim().slice(0, 500);
  await merge(`churches/${cid}/days/${date}/reflections/${uid()}`, f);
}
export async function planProgress(cid: string): Promise<PlanProgress[]> {
  return (await list(`churches/${cid}/plan`)).map((d) => {
    const x = d.data();
    return { uid: str(x.uid), name: str(x.name), planId: str(x.planId), start: str(x.start), done: nums(x.done), at: toDate(x.at) };
  });
}
export async function markPlanDay(cid: string, planId: string, start: string, done: number[]) {
  await merge(`churches/${cid}/plan/${uid()}`, { uid: uid(), name: myName(), planId, start, done, at: now() });
}

// ------------------------------------------------------------------ pictures (logo, pastor photo, card backgrounds)

export async function saveMedia(cid: string, id: string, kind: string, base64: string) {
  await merge(`churches/${cid}/media/${id}`, { kind, data: base64, uid: uid(), at: now() });
}
export async function media(cid: string, id: string): Promise<string | null> {
  const d = await getDoc(doc(db, `churches/${cid}/media/${id}`));
  return str(d.data()?.data) || null;
}
export const deleteMedia = (cid: string, id: string) => deleteDoc(doc(db, `churches/${cid}/media/${id}`)).catch(() => {});

// ------------------------------------------------------------------ public web page

export async function publicPage(cid: string): Promise<PublicPage | null> {
  const d = await getDoc(doc(db, `public/${cid}`));
  if (!d.exists()) return null;
  const x = d.data();
  return {
    enabled: x.enabled !== false, name: str(x.name), city: str(x.city), about: str(x.about), address: str(x.address),
    mapUrl: str(x.mapUrl), phone: str(x.phone), email: str(x.email), website: str(x.website),
    services: Array.isArray(x.services) ? x.services : [], channels: Array.isArray(x.channels) ? x.channels : [],
    verses: Array.isArray(x.verses) ? x.verses : [], logo: str(x.logo), updatedAt: toDate(x.updatedAt),
  };
}
export async function publishPublicPage(c: Church, enabled: boolean, logo: string) {
  const today = isoDate();
  await setDoc(doc(db, `public/${c.id}`), {
    enabled, name: c.name, city: c.city, about: c.info.about, address: c.info.address, mapUrl: c.info.mapUrl,
    phone: c.info.phone, email: c.info.email, website: c.info.website,
    services: c.info.services.map(({ id, title, days, date, time, address }) => ({ id, title, days, date, time, address: address ?? '' })),
    channels: c.info.channels,
    verses: c.info.verses.filter((v) => v.date >= today).slice(0, 14),
    logo, updatedAt: now(),
  });
}
