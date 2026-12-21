import { useState } from 'react';
import {
  announcements, groupMembers, groups, joinGroup, meetings, myRequests, pendingTestimonies, postRequest, praise, prayerWall, prayFor,
  reply, requestPath, sendDirect, send, shareTestimony, testimonies, threadPath, uid,
} from '../../lib/church';
import { isPremium, type Group, type PrayerRequest } from '../../lib/types';
import { useAction, useLoad } from '../../lib/use';
import { ago, channelUrl, fmtDateTime, time12, WEEKDAYS } from '../../lib/util';
import { ChatBox } from '../../ui/ChatBox';
import { useChurch } from '../../ui/church';
import { Avatar, Empty, ErrorBox, Loaded, Modal, PageHead, Tabs } from '../../ui/kit';
import { serviceWhen } from '../public/ChurchPage';

function PlusNote() {
  const { church } = useChurch();
  return isPremium(church) ? null : <div className="note">This needs Church Plus. Ask your pastor to switch it on for the church.</div>;
}

// ------------------------------------------------------------------ news

export function News() {
  const { church } = useChurch();
  const { data, error, loading } = useLoad(() => announcements(church.id), [church.id]);
  return (
    <>
      <PageHead title="Church news" sub="Announcements from your pastor and leaders." />
      <Loaded data={data} error={error} loading={loading}>{(list) => list.length === 0 ? <div className="card"><Empty icon="📣" title="No news yet" /></div> : (
        <div className="col" style={{ maxWidth: 820 }}>
          {list.map((a) => (
            <article key={a.id} className="card">
              <div className="row between"><h2>{a.pinned && '📌 '}{a.title || 'Announcement'}</h2></div>
              <p className="pre" style={{ marginTop: 8 }}>{a.body}</p>
              <div className="row" style={{ marginTop: 12 }}><Avatar name={a.name} size={26} /><span className="faint">{a.name} · {ago(a.createdAt)}</span></div>
            </article>
          ))}
        </div>
      )}</Loaded>
    </>
  );
}

// ------------------------------------------------------------------ prayer

export function Prayer() {
  const [tab, setTab] = useState<'wall' | 'mine'>('wall');
  const [asking, setAsking] = useState(false);
  const [n, setN] = useState(0);
  return (
    <>
      <PageHead title="Prayer" sub="Pray for one another, and bring your needs to the pastor.">
        <button className="btn gold" onClick={() => setAsking(true)}>＋ Ask for prayer</button>
      </PageHead>
      <Tabs value={tab} onChange={setTab} items={[['wall', '🕯️ Prayer wall'], ['mine', '🙏 My requests']]} />
      {tab === 'wall' ? <PrayerWall key={n} /> : <MyRequests key={n} />}
      {asking && <AskDialog onClose={() => setAsking(false)} onDone={() => { setAsking(false); setN(n + 1); }} />}
    </>
  );
}

function PrayerWall() {
  const { church } = useChurch();
  const { data, error, loading, setData } = useLoad(() => prayerWall(church.id), [church.id]);
  const act = useAction();
  const [prayed, setPrayed] = useState<Set<string>>(new Set());
  return (
    <Loaded data={data} error={error} loading={loading}>{(list) => list.length === 0 ? <div className="card"><Empty icon="🕯️" title="The prayer wall is empty">Requests shared with the whole church appear here.</Empty></div> : (
      <div className="grid two">
        <ErrorBox error={act.error} />
        {list.map((r) => (
          <div key={r.id} className="card col">
            <div className="row"><Avatar name={r.name} /><div className="grow"><strong>{r.name}</strong><div className="faint">{ago(r.createdAt)}</div></div>
              {r.status === 'answered' && <span className="badge green">Answered 🙌</span>}</div>
            <p className="pre">{r.text}</p>
            <div className="row">
              <button className={`btn ${prayed.has(r.id) ? 'ghost' : 'gold'} small`} disabled={act.busy || prayed.has(r.id)}
                onClick={() => act.run(async () => {
                  const count = await prayFor(church.id, r.id);
                  setPrayed(new Set([...prayed, r.id]));
                  setData(list.map((x) => (x.id === r.id ? { ...x, prayedCount: count } : x)));
                })}>{prayed.has(r.id) ? '✓ Prayed' : '🙏 I prayed'}</button>
              <span className="faint">{r.prayedCount} {r.prayedCount === 1 ? 'person has' : 'people have'} prayed</span>
            </div>
          </div>
        ))}
      </div>
    )}</Loaded>
  );
}

const statusBadge = (r: PrayerRequest) =>
  r.status === 'answered' ? <span className="badge green">Answered</span> : r.status === 'praying' ? <span className="badge blue">Being prayed for</span> : <span className="badge">Open</span>;

function MyRequests() {
  const { church } = useChurch();
  const { data, error, loading } = useLoad(() => myRequests(church.id), [church.id]);
  const [open, setOpen] = useState<PrayerRequest | null>(null);
  return (
    <>
      <Loaded data={data} error={error} loading={loading}>{(list) => list.length === 0 ? <div className="card"><Empty icon="🙏" title="You haven't asked for prayer yet" /></div> : (
        <div className="col" style={{ maxWidth: 820 }}>
          {list.map((r) => (
            <div key={r.id} className="card hover col" onClick={() => setOpen(r)}>
              <div className="row between">{statusBadge(r)}<span className="faint">{r.public ? 'Prayer wall' : r.pastorOnly ? 'Pastor only' : 'Pastoral team'} · {ago(r.createdAt)}</span></div>
              <p className={`pre ${r.locked ? 'lock' : ''}`}>{r.locked ? '🔒 Encrypted — open it in the phone app' : r.text}</p>
              {r.lastReplyAt && r.lastReplyFrom !== uid() && <span className="badge gold">💬 New reply</span>}
            </div>
          ))}
        </div>
      )}</Loaded>
      {open && (
        <Modal title="Your prayer request" onClose={() => setOpen(null)}>
          <p className="pre muted">{open.locked ? '🔒 Encrypted' : open.text}</p>
          <ChatBox parent={requestPath(church.id, open.id)} coll="replies" placeholder="Reply…" onSend={(t) => reply(church.id, open.id, t)} />
        </Modal>
      )}
    </>
  );
}

function AskDialog({ onClose, onDone }: { onClose: () => void; onDone: () => void }) {
  const { church } = useChurch();
  const [text, setText] = useState('');
  const [who, setWho] = useState<'wall' | 'team' | 'pastor'>('team');
  const act = useAction();
  return (
    <Modal title="Ask for prayer" onClose={onClose} actions={<>
      <button className="btn plain" onClick={onClose}>Cancel</button>
      <button className="btn" disabled={act.busy || !text.trim()} onClick={() => act.run(() => postRequest(church.id, text, who === 'pastor', who === 'wall')).then((ok) => ok && onDone())}>Send</button>
    </>}>
      <PlusNote />
      <textarea className="input" rows={5} placeholder="What would you like prayer for?" value={text} onChange={(e) => setText(e.target.value)} />
      <div className="col" style={{ gap: 8 }}>
        <label className="check"><input type="radio" checked={who === 'wall'} onChange={() => setWho('wall')} /> 🕯️ Prayer wall — the whole church can pray</label>
        <label className="check"><input type="radio" checked={who === 'team'} onChange={() => setWho('team')} /> 👥 Pastor and leaders</label>
        <label className="check"><input type="radio" checked={who === 'pastor'} onChange={() => setWho('pastor')} /> 🔒 Pastor only</label>
      </div>
      <ErrorBox error={act.error} />
    </Modal>
  );
}

// ------------------------------------------------------------------ testimonies

export function Testimonies() {
  const { church } = useChurch();
  const { data, error, loading, setData } = useLoad(() => testimonies(church.id), [church.id]);
  const pending = useLoad(() => pendingTestimonies(church.id, false), [church.id]);
  const [writing, setWriting] = useState(false);
  const [text, setText] = useState('');
  const act = useAction();
  return (
    <>
      <PageHead title="Testimonies" sub="Answered prayers and what God has done — shared after your pastor approves.">
        <button className="btn gold" onClick={() => setWriting(true)}>＋ Share a testimony</button>
      </PageHead>
      {(pending.data?.length ?? 0) > 0 && <div className="note" style={{ marginBottom: 14 }}>You have {pending.data!.length} testimony waiting for approval.</div>}
      <ErrorBox error={act.error} />
      <Loaded data={data} error={error} loading={loading}>{(list) => list.length === 0 ? <div className="card"><Empty icon="✨" title="No testimonies yet" /></div> : (
        <div className="grid two">
          {list.map((t) => (
            <div key={t.id} className="card col">
              <p className="pre serif" style={{ fontSize: 20, lineHeight: 1.5 }}>“{t.text}”</p>
              <div className="row between">
                <span className="row"><Avatar name={t.name} size={28} /><span className="faint">{t.name} · {ago(t.createdAt)}</span></span>
                <button className="btn ghost small" disabled={act.busy} onClick={() => act.run(async () => {
                  const n = await praise(church.id, t.id);
                  setData(list.map((x) => (x.id === t.id ? { ...x, praises: n } : x)));
                })}>🙌 Praise God · {t.praises}</button>
              </div>
            </div>
          ))}
        </div>
      )}</Loaded>
      {writing && (
        <Modal title="Share a testimony" onClose={() => setWriting(false)} actions={<>
          <button className="btn plain" onClick={() => setWriting(false)}>Cancel</button>
          <button className="btn" disabled={act.busy || !text.trim()} onClick={() => act.run(() => shareTestimony(church.id, text)).then((ok) => { if (ok) { setWriting(false); setText(''); pending.reload(); } })}>Send for approval</button>
        </>}>
          <textarea className="input" rows={6} maxLength={3000} placeholder="What has God done for you?" value={text} onChange={(e) => setText(e.target.value)} />
        </Modal>
      )}
    </>
  );
}

// ------------------------------------------------------------------ groups

export const groupWhen = (g: Group) =>
  [g.days.length ? g.days.map((d) => WEEKDAYS[d - 1]).join(', ') : '', g.time ? time12(g.time) : '', g.place].filter(Boolean).join(' · ');

export function Groups() {
  const { church, me, reload } = useChurch();
  const { data, error, loading } = useLoad(() => groups(church.id), [church.id]);
  const [mine, setMine] = useState(me.groups);
  const [chat, setChat] = useState<Group | null>(null);
  const [people, setPeople] = useState<{ g: Group; list: { uid: string; name: string }[] } | null>(null);
  const act = useAction();
  return (
    <>
      <PageHead title="Groups" sub="Cell groups and ministries. Join one to chat and get its meetings." />
      <ErrorBox error={act.error} />
      <Loaded data={data} error={error} loading={loading}>{(list) => list.length === 0 ? <div className="card"><Empty icon="👥" title="No groups yet" /></div> : (
        <div className="grid two">
          {list.map((g) => {
            const joined = mine.includes(g.id);
            return (
              <div key={g.id} className="card col">
                <div className="row between"><h2>{g.name}</h2>{joined && <span className="badge green">Joined</span>}</div>
                {g.description && <p className="muted pre">{g.description}</p>}
                <p className="faint">{groupWhen(g)}{g.leaderName && ` · Led by ${g.leaderName}`}</p>
                <div className="row wrap">
                  {joined ? <>
                    <button className="btn small" onClick={() => setChat(g)}>💬 Open chat</button>
                    <button className="btn ghost small" onClick={() => act.run(async () => setPeople({ g, list: await groupMembers(church.id, g.id) }))}>Members</button>
                    <button className="btn danger small" disabled={act.busy} onClick={() => act.run(async () => { setMine(await joinGroup(church.id, g.id, false, mine)); reload(); })}>Leave</button>
                  </> : <button className="btn gold small" disabled={act.busy} onClick={() => act.run(async () => { setMine(await joinGroup(church.id, g.id, true, mine)); reload(); })}>Join group</button>}
                </div>
              </div>
            );
          })}
        </div>
      )}</Loaded>
      {chat && (
        <Modal title={`💬 ${chat.name}`} onClose={() => setChat(null)}>
          <PlusNote />
          <ChatBox parent={`churches/${church.id}/groups/${chat.id}`} onSend={(t) => send(`churches/${church.id}/groups/${chat.id}`, t)} />
        </Modal>
      )}
      {people && (
        <Modal title={`${people.g.name} · ${people.list.length} members`} onClose={() => setPeople(null)}>
          {people.list.map((p) => <div key={p.uid} className="row"><Avatar name={p.name} size={30} />{p.name}</div>)}
        </Modal>
      )}
    </>
  );
}

// ------------------------------------------------------------------ meetings

export function Meetings() {
  const { church, me } = useChurch();
  const { data, error, loading } = useLoad(() => meetings(church.id, me), [church.id]);
  return (
    <>
      <PageHead title="Meetings" sub="Prayer meetings and gatherings for the church and your groups." />
      <Loaded data={data} error={error} loading={loading}>{(all) => {
        const list = all.filter((m) => m.startsAt && m.startsAt.getTime() + m.durationMin * 60000 > Date.now());
        return list.length === 0 ? <div className="card"><Empty icon="📅" title="No upcoming meetings" /></div> : (
          <div className="col" style={{ maxWidth: 820 }}>
            {list.map((m) => (
              <div key={m.id} className="card row wrap" style={{ gap: 16 }}>
                <div style={{ textAlign: 'center', minWidth: 64 }}>
                  <div className="faint" style={{ fontWeight: 800 }}>{m.startsAt!.toLocaleDateString(undefined, { month: 'short' }).toUpperCase()}</div>
                  <div className="stat">{m.startsAt!.getDate()}</div>
                </div>
                <div className="grow">
                  <h2>{m.title}</h2>
                  <p className="faint">{fmtDateTime(m.startsAt)} · {m.durationMin} min{m.createdByName && ` · ${m.createdByName}`}</p>
                  {m.description && <p className="muted pre" style={{ marginTop: 4 }}>{m.description}</p>}
                </div>
                {m.link ? <a className="btn" href={m.link} target="_blank" rel="noreferrer">Join</a>
                  : m.inApp ? <span className="badge blue">{m.video ? '🎥' : '🎙️'} Join in the phone app</span> : null}
              </div>
            ))}
          </div>
        );
      }}</Loaded>
    </>
  );
}

// ------------------------------------------------------------------ private chat with the pastor

export function PastorChat() {
  const { church } = useChurch();
  return (
    <>
      <PageHead title="Message the pastor" sub="A private conversation with your pastor and leaders." />
      <div className="card" style={{ maxWidth: 820 }}>
        <PlusNote />
        <ChatBox parent={threadPath(church.id, uid())} onSend={(t) => sendDirect(church.id, uid(), t)} />
      </div>
    </>
  );
}

// ------------------------------------------------------------------ about

export function About() {
  const { church } = useChurch();
  const i = church.info;
  return (
    <>
      <PageHead title={church.name} sub={church.city} />
      <div className="grid two">
        <div className="card col">
          <h2>⛪ About</h2>
          {i.about ? <p className="pre">{i.about}</p> : <p className="faint">Your pastor hasn't added a description yet.</p>}
          {i.address && <><h3>📍 Address</h3><p className="pre">{i.address}</p></>}
          <div className="row wrap">
            {i.mapUrl && <a className="btn ghost small" href={i.mapUrl} target="_blank" rel="noreferrer">Open map</a>}
            {i.phone && <a className="btn ghost small" href={`tel:${i.phone}`}>📞 {i.phone}</a>}
            {i.email && <a className="btn ghost small" href={`mailto:${i.email}`}>✉️ {i.email}</a>}
            {i.website && <a className="btn ghost small" href={i.website} target="_blank" rel="noreferrer">🌐 Website</a>}
          </div>
        </div>
        <div className="card col">
          <h2>🕊️ Services</h2>
          {i.services.length === 0 ? <p className="faint">No service times yet.</p> : i.services.map((s) => (
            <div key={s.id}><strong>{s.title || 'Service'}</strong><div className="muted">{serviceWhen(s)}</div></div>
          ))}
          {i.channels.length > 0 && <>
            <div className="divider" /><h3>▶️ Sermons</h3>
            <div className="row wrap">{i.channels.map((c) => <a key={c.key} className="btn ghost small" href={channelUrl(c)} target="_blank" rel="noreferrer">{c.title || c.key}</a>)}</div>
          </>}
        </div>
      </div>
    </>
  );
}
