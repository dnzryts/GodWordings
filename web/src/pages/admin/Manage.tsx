import { useState } from 'react';
import {
  allRequests, announcements, approveTestimony, deleteAnnouncement, deleteGroup, deleteMeeting, deleteRequest, deleteTestimony,
  groupMembers, groups, meetings, members, pendingTestimonies, pinAnnouncement, postAnnouncement, removeMember, reply,
  requestPath, saveGroup, saveMeeting, sendDirect, send, setRequestStatus, setRole, testimonies, threadPath, threads, uid,
} from '../../lib/church';
import type { Group, Meeting, Member, PrayerRequest, RequestStatus, Role, Thread } from '../../lib/types';
import { useAction, useLoad } from '../../lib/use';
import { ago, fmtDateTime, WEEKDAYS } from '../../lib/util';
import { ChatBox } from '../../ui/ChatBox';
import { useChurch } from '../../ui/church';
import { Avatar, Empty, ErrorBox, Field, Loaded, Modal, PageHead, Tabs, roleBadge } from '../../ui/kit';
import { groupWhen } from '../member/Pages';

// ------------------------------------------------------------------ members

export function Members() {
  const { church, me } = useChurch();
  const { data, error, loading, reload } = useLoad(() => members(church.id), [church.id]);
  const gs = useLoad(() => groups(church.id), [church.id]);
  const [q, setQ] = useState('');
  const act = useAction();
  const pastor = me.role === 'pastor';
  const gName = (id: string) => gs.data?.find((g) => g.id === id)?.name;
  return (
    <>
      <PageHead title="Members" sub={`${data?.length ?? '…'} people in ${church.name}. Share the join code ${church.code} to invite more.`}>
        <input className="input" style={{ width: 240 }} placeholder="Search names…" value={q} onChange={(e) => setQ(e.target.value)} />
      </PageHead>
      <ErrorBox error={act.error} />
      <Loaded data={data} error={error} loading={loading}>{(list) => (
        <div className="card" style={{ padding: 6 }}>
          <table className="list">
            <thead><tr><th>Name</th><th>Role</th><th>Groups</th><th>Joined</th><th /></tr></thead>
            <tbody>
              {list.filter((m) => m.name.toLowerCase().includes(q.toLowerCase())).map((m: Member) => (
                <tr key={m.uid}>
                  <td><div className="row"><Avatar name={m.name} size={32} /><strong>{m.name || '(no name)'}</strong>{m.uid === uid() && <span className="faint">you</span>}{m.encrypted && <span title="Uses encrypted messages">🔒</span>}</div></td>
                  <td>{pastor && m.uid !== uid() && m.uid !== church.ownerUid ? (
                    <select className="input" style={{ width: 130, padding: '6px 10px' }} value={m.role} disabled={act.busy}
                      onChange={(e) => act.run(() => setRole(church.id, m.uid, e.target.value as Role)).then(reload)}>
                      <option value="member">Member</option><option value="leader">Leader</option><option value="pastor">Pastor</option>
                    </select>) : roleBadge(m.role)}</td>
                  <td className="faint">{m.groups.map(gName).filter(Boolean).join(', ') || '—'}</td>
                  <td className="faint">{m.joinedAt?.toLocaleDateString() ?? ''}</td>
                  <td style={{ textAlign: 'right' }}>{pastor && m.uid !== uid() && m.uid !== church.ownerUid &&
                    <button className="btn danger small" disabled={act.busy} onClick={() => confirm(`Remove ${m.name} from the church?`) && act.run(() => removeMember(church.id, m.uid)).then(reload)}>Remove</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}</Loaded>
      {!pastor && <p className="faint" style={{ marginTop: 10 }}>Only the pastor can change roles or remove members.</p>}
    </>
  );
}

// ------------------------------------------------------------------ announcements

export function Announcements() {
  const { church } = useChurch();
  const { data, error, loading, reload } = useLoad(() => announcements(church.id), [church.id]);
  const [title, setTitle] = useState('');
  const [body, setBody] = useState('');
  const act = useAction();
  return (
    <>
      <PageHead title="Announcements" sub="Posts go to every member's phone as a notification." />
      <div className="grid two" style={{ alignItems: 'start' }}>
        <div className="card col">
          <h2>New announcement</h2>
          <Field label="Title"><input className="input" value={title} maxLength={200} onChange={(e) => setTitle(e.target.value)} /></Field>
          <Field label="Message"><textarea className="input" rows={7} maxLength={5000} value={body} onChange={(e) => setBody(e.target.value)} /></Field>
          <ErrorBox error={act.error} />
          <button className="btn gold" disabled={act.busy || !body.trim()} onClick={() => act.run(() => postAnnouncement(church.id, title, body)).then((ok) => { if (ok) { setTitle(''); setBody(''); reload(); } })}>📣 Post to everyone</button>
        </div>
        <Loaded data={data} error={error} loading={loading}>{(list) => (
          <div className="col">
            {list.length === 0 && <div className="card"><Empty icon="📣" title="Nothing posted yet" /></div>}
            {list.map((a) => (
              <div key={a.id} className="card col">
                <div className="row between"><h3>{a.pinned && '📌 '}{a.title || 'Announcement'}</h3><span className="faint">{ago(a.createdAt)}</span></div>
                <p className="pre muted">{a.body}</p>
                <div className="row">
                  <span className="faint grow">by {a.name}</span>
                  <button className="btn plain small" onClick={() => act.run(() => pinAnnouncement(church.id, a.id, !a.pinned)).then(reload)}>{a.pinned ? 'Unpin' : '📌 Pin'}</button>
                  <button className="btn danger small" onClick={() => confirm('Delete this announcement?') && act.run(() => deleteAnnouncement(church.id, a.id)).then(reload)}>Delete</button>
                </div>
              </div>
            ))}
          </div>
        )}</Loaded>
      </div>
    </>
  );
}

// ------------------------------------------------------------------ prayer requests

const STATUSES: [RequestStatus, string][] = [['open', 'Open'], ['praying', 'Praying'], ['answered', 'Answered']];

export function Requests({ onChange }: { onChange: () => void }) {
  const { church, me } = useChurch();
  const { data, error, loading, reload } = useLoad(() => allRequests(church.id, me.role), [church.id]);
  const [filter, setFilter] = useState<'active' | 'answered' | 'all'>('active');
  const [open, setOpen] = useState<PrayerRequest | null>(null);
  const act = useAction();
  const refresh = () => { reload(); onChange(); };
  return (
    <>
      <PageHead title="Prayer requests" sub={me.role === 'pastor' ? 'Everything members asked, including “pastor only”.' : 'Requests shared with the pastoral team.'} />
      <Tabs value={filter} onChange={setFilter} items={[['active', 'Needs prayer'], ['answered', 'Answered'], ['all', 'All']]} />
      <ErrorBox error={act.error} />
      <Loaded data={data} error={error} loading={loading}>{(all) => {
        const list = all.filter((r) => filter === 'all' || (filter === 'answered' ? r.status === 'answered' : r.status !== 'answered'));
        return list.length === 0 ? <div className="card"><Empty icon="🙏" title="Nothing here" /></div> : (
          <div className="grid two">
            {list.map((r) => (
              <div key={r.id} className="card col">
                <div className="row"><Avatar name={r.name} /><div className="grow"><strong>{r.name}</strong><div className="faint">{ago(r.createdAt)} · {r.public ? 'Prayer wall' : r.pastorOnly ? '🔒 Pastor only' : 'Pastoral team'}{r.public && ` · ${r.prayedCount} prayed`}</div></div></div>
                <p className={`pre ${r.locked ? 'lock' : ''}`}>{r.locked ? '🔒 Encrypted — read it in the phone app' : r.text}</p>
                <div className="row wrap">
                  <select className="input" style={{ width: 'auto', padding: '6px 10px' }} value={r.status} disabled={act.busy}
                    onChange={(e) => act.run(() => setRequestStatus(church.id, r.id, e.target.value as RequestStatus)).then(refresh)}>
                    {STATUSES.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
                  </select>
                  <button className="btn small" onClick={() => setOpen(r)}>💬 Reply{r.lastReplyAt && r.lastReplyFrom === r.uid ? ' • new' : ''}</button>
                  {me.role === 'pastor' && <button className="btn danger small" onClick={() => confirm('Delete this request?') && act.run(() => deleteRequest(church.id, r.id)).then(refresh)}>Delete</button>}
                </div>
              </div>
            ))}
          </div>
        );
      }}</Loaded>
      {open && (
        <Modal title={`Prayer request · ${open.name}`} onClose={() => { setOpen(null); refresh(); }}>
          <p className="pre muted">{open.locked ? '🔒 Encrypted' : open.text}</p>
          <ChatBox parent={requestPath(church.id, open.id)} coll="replies" canDelete placeholder="Write an encouragement or a promise from the Word…" onSend={(t) => reply(church.id, open.id, t)} />
        </Modal>
      )}
    </>
  );
}

// ------------------------------------------------------------------ member chats

export function Chats() {
  const { church } = useChurch();
  const { data, error, loading, reload } = useLoad(() => threads(church.id), [church.id]);
  const [open, setOpen] = useState<Thread | null>(null);
  return (
    <>
      <PageHead title="Member chats" sub="Private conversations members started with the pastoral team." />
      <Loaded data={data} error={error} loading={loading}>{(list) => list.length === 0 ? <div className="card"><Empty icon="💬" title="No chats yet" /></div> : (
        <div className="card" style={{ padding: 6, maxWidth: 820 }}>
          {list.map((t) => (
            <div key={t.memberUid} className="row" style={{ padding: 12, cursor: 'pointer', borderBottom: '1px solid var(--line)' }} onClick={() => setOpen(t)}>
              <Avatar name={t.memberName} />
              <div className="grow"><strong>{t.memberName}</strong><p className="faint" style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{t.lastText}</p></div>
              <span className="faint">{ago(t.lastAt)}</span>
              {t.lastFrom === t.memberUid && <span className="badge gold">New</span>}
            </div>
          ))}
        </div>
      )}</Loaded>
      {open && (
        <Modal title={`💬 ${open.memberName}`} onClose={() => { setOpen(null); reload(); }}>
          <ChatBox parent={threadPath(church.id, open.memberUid)} canDelete onSend={(t) => sendDirect(church.id, open.memberUid, t, open.memberName)} />
        </Modal>
      )}
    </>
  );
}

// ------------------------------------------------------------------ groups

export function AdminGroups() {
  const { church } = useChurch();
  const { data, error, loading, reload } = useLoad(() => groups(church.id), [church.id]);
  const mem = useLoad(() => members(church.id), [church.id]);
  const [edit, setEdit] = useState<Group | 'new' | null>(null);
  const [chat, setChat] = useState<Group | null>(null);
  const [people, setPeople] = useState<{ g: Group; list: { uid: string; name: string }[] } | null>(null);
  const act = useAction();
  return (
    <>
      <PageHead title="Groups" sub="Cell groups and ministries with their regular meeting.">
        <button className="btn gold" onClick={() => setEdit('new')}>＋ New group</button>
      </PageHead>
      <ErrorBox error={act.error} />
      <Loaded data={data} error={error} loading={loading}>{(list) => list.length === 0 ? <div className="card"><Empty icon="👥" title="No groups yet">Create cell groups so members can join and chat.</Empty></div> : (
        <div className="grid two">
          {list.map((g) => (
            <div key={g.id} className="card col">
              <h2>{g.name}</h2>
              {g.description && <p className="muted pre">{g.description}</p>}
              <p className="faint">{groupWhen(g) || 'No regular time set'}{g.leaderName && ` · Leader: ${g.leaderName}`}</p>
              <div className="row wrap">
                <button className="btn small" onClick={() => setChat(g)}>💬 Chat</button>
                <button className="btn ghost small" onClick={() => act.run(async () => setPeople({ g, list: await groupMembers(church.id, g.id) }))}>Members</button>
                <button className="btn plain small" onClick={() => setEdit(g)}>Edit</button>
                <button className="btn danger small" onClick={() => confirm(`Delete ${g.name}?`) && act.run(() => deleteGroup(church.id, g.id)).then(reload)}>Delete</button>
              </div>
            </div>
          ))}
        </div>
      )}</Loaded>
      {edit && <GroupDialog group={edit === 'new' ? null : edit} members={mem.data ?? []} onClose={() => setEdit(null)} onDone={() => { setEdit(null); reload(); }} />}
      {chat && <Modal title={`💬 ${chat.name}`} onClose={() => setChat(null)}><ChatBox parent={`churches/${church.id}/groups/${chat.id}`} canDelete onSend={(t) => send(`churches/${church.id}/groups/${chat.id}`, t)} /></Modal>}
      {people && <Modal title={`${people.g.name} · ${people.list.length} members`} onClose={() => setPeople(null)}>{people.list.length === 0 ? <p className="faint">Nobody has joined yet.</p> : people.list.map((p) => <div key={p.uid} className="row"><Avatar name={p.name} size={30} />{p.name}</div>)}</Modal>}
    </>
  );
}

function GroupDialog({ group, members: ms, onClose, onDone }: { group: Group | null; members: Member[]; onClose: () => void; onDone: () => void }) {
  const { church } = useChurch();
  const [g, setG] = useState<Omit<Group, 'id'>>(group ?? { name: '', description: '', leaderUid: '', leaderName: '', days: [], time: '19:30', place: '' });
  const act = useAction();
  return (
    <Modal title={group ? 'Edit group' : 'New group'} onClose={onClose} actions={<>
      <button className="btn plain" onClick={onClose}>Cancel</button>
      <button className="btn" disabled={act.busy || !g.name.trim()} onClick={() => act.run(() => saveGroup(church.id, group?.id ?? null, g)).then((ok) => ok && onDone())}>Save</button>
    </>}>
      <Field label="Name"><input className="input" value={g.name} onChange={(e) => setG({ ...g, name: e.target.value })} /></Field>
      <Field label="Description"><textarea className="input" rows={3} value={g.description} onChange={(e) => setG({ ...g, description: e.target.value })} /></Field>
      <Field label="Leader">
        <select className="input" value={g.leaderUid} onChange={(e) => setG({ ...g, leaderUid: e.target.value, leaderName: ms.find((m) => m.uid === e.target.value)?.name ?? '' })}>
          <option value="">— No leader —</option>
          {ms.map((m) => <option key={m.uid} value={m.uid}>{m.name}</option>)}
        </select>
      </Field>
      <Field label="Meets on">
        <div className="row wrap">{WEEKDAYS.map((d, i) => (
          <button key={d} type="button" className={`chip ${g.days.includes(i + 1) ? 'on' : ''}`}
            onClick={() => setG({ ...g, days: g.days.includes(i + 1) ? g.days.filter((x) => x !== i + 1) : [...g.days, i + 1] })}>{d}</button>
        ))}</div>
      </Field>
      <div className="row">
        <Field label="Time"><input className="input" type="time" value={g.time} onChange={(e) => setG({ ...g, time: e.target.value })} /></Field>
        <div className="grow"><Field label="Place"><input className="input" value={g.place} onChange={(e) => setG({ ...g, place: e.target.value })} /></Field></div>
      </div>
      <ErrorBox error={act.error} />
    </Modal>
  );
}

// ------------------------------------------------------------------ meetings

export function AdminMeetings() {
  const { church, me } = useChurch();
  const { data, error, loading, reload } = useLoad(() => meetings(church.id, me), [church.id]);
  const gs = useLoad(() => groups(church.id), [church.id]);
  const [edit, setEdit] = useState<Meeting | 'new' | null>(null);
  const [past, setPast] = useState(false);
  const act = useAction();
  return (
    <>
      <PageHead title="Meetings" sub="Prayer meetings and gatherings. Members get a notification and a reminder.">
        <button className="btn gold" onClick={() => setEdit('new')}>＋ Schedule a meeting</button>
      </PageHead>
      <Tabs value={past ? 'past' : 'next'} onChange={(v) => setPast(v === 'past')} items={[['next', 'Upcoming'], ['past', 'Past']]} />
      <ErrorBox error={act.error} />
      <Loaded data={data} error={error} loading={loading}>{(all) => {
        const now = Date.now();
        const list = all.filter((m) => ((m.startsAt?.getTime() ?? 0) + m.durationMin * 60000 > now) !== past);
        if (past) list.reverse();
        return list.length === 0 ? <div className="card"><Empty icon="📅" title={past ? 'No past meetings' : 'Nothing scheduled'} /></div> : (
          <div className="col" style={{ maxWidth: 860 }}>
            {list.map((m) => (
              <div key={m.id} className="card row wrap" style={{ gap: 16 }}>
                <div className="grow">
                  <h2>{m.title}</h2>
                  <p className="faint">{fmtDateTime(m.startsAt)} · {m.durationMin} min · {m.groupId ? gs.data?.find((g) => g.id === m.groupId)?.name ?? 'Group' : 'Whole church'} · {m.link ? 'Online link' : m.inApp ? (m.video ? 'Video call in the app' : 'Audio call in the app') : 'In person'}</p>
                  {m.description && <p className="muted pre" style={{ marginTop: 4 }}>{m.description}</p>}
                </div>
                <button className="btn plain small" onClick={() => setEdit(m)}>Edit</button>
                <button className="btn danger small" onClick={() => confirm('Delete this meeting?') && act.run(() => deleteMeeting(church.id, m.id)).then(reload)}>Delete</button>
              </div>
            ))}
          </div>
        );
      }}</Loaded>
      {edit && <MeetingDialog meeting={edit === 'new' ? null : edit} groups={gs.data ?? []} onClose={() => setEdit(null)} onDone={() => { setEdit(null); reload(); }} />}
    </>
  );
}

const localInput = (d: Date) => new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 16);

function MeetingDialog({ meeting, groups: gs, onClose, onDone }: { meeting: Meeting | null; groups: Group[]; onClose: () => void; onDone: () => void }) {
  const { church } = useChurch();
  const next = new Date(); next.setDate(next.getDate() + 1); next.setHours(19, 30, 0, 0);
  const [m, setM] = useState({
    title: meeting?.title ?? '', description: meeting?.description ?? '', when: localInput(meeting?.startsAt ?? next),
    durationMin: meeting?.durationMin ?? 60, link: meeting?.link ?? '', mode: meeting ? (meeting.link ? 'link' : meeting.inApp ? (meeting.video ? 'video' : 'audio') : 'place') : 'video',
    groupId: meeting?.groupId ?? '',
  });
  const act = useAction();
  const save = () => act.run(() => saveMeeting(church.id, meeting?.id ?? null, {
    title: m.title, description: m.description, startsAt: new Date(m.when), durationMin: m.durationMin,
    link: m.mode === 'link' ? m.link : '', inApp: m.mode === 'video' || m.mode === 'audio', video: m.mode === 'video', groupId: m.groupId,
  })).then((ok) => ok && onDone());
  return (
    <Modal title={meeting ? 'Edit meeting' : 'Schedule a meeting'} onClose={onClose} actions={<>
      <button className="btn plain" onClick={onClose}>Cancel</button>
      <button className="btn" disabled={act.busy || !m.title.trim() || !m.when} onClick={save}>Save</button>
    </>}>
      <Field label="Title"><input className="input" value={m.title} onChange={(e) => setM({ ...m, title: e.target.value })} placeholder="Friday prayer meeting" /></Field>
      <div className="row">
        <div className="grow"><Field label="Starts"><input className="input" type="datetime-local" value={m.when} onChange={(e) => setM({ ...m, when: e.target.value })} /></Field></div>
        <Field label="Minutes"><input className="input" type="number" min={15} step={15} style={{ width: 100 }} value={m.durationMin} onChange={(e) => setM({ ...m, durationMin: +e.target.value || 60 })} /></Field>
      </div>
      <Field label="For">
        <select className="input" value={m.groupId} onChange={(e) => setM({ ...m, groupId: e.target.value })}>
          <option value="">The whole church</option>
          {gs.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
        </select>
      </Field>
      <Field label="Where">
        <select className="input" value={m.mode} onChange={(e) => setM({ ...m, mode: e.target.value })}>
          <option value="video">🎥 Video call in the app</option><option value="audio">🎙️ Audio call in the app</option>
          <option value="link">🔗 Online link (Zoom, Meet, WhatsApp)</option><option value="place">⛪ In person</option>
        </select>
      </Field>
      {m.mode === 'link' && <Field label="Link"><input className="input" value={m.link} onChange={(e) => setM({ ...m, link: e.target.value })} placeholder="https://" /></Field>}
      <Field label="Details"><textarea className="input" rows={3} value={m.description} onChange={(e) => setM({ ...m, description: e.target.value })} /></Field>
      <ErrorBox error={act.error} />
    </Modal>
  );
}

// ------------------------------------------------------------------ testimonies

export function TestimonyReview({ onChange }: { onChange: () => void }) {
  const { church } = useChurch();
  const pending = useLoad(() => pendingTestimonies(church.id, true), [church.id]);
  const shared = useLoad(() => testimonies(church.id), [church.id]);
  const act = useAction();
  const refresh = () => { pending.reload(); shared.reload(); onChange(); };
  return (
    <>
      <PageHead title="Testimonies" sub="Approve testimonies to share them with the whole church." />
      <ErrorBox error={act.error} />
      <h2 style={{ margin: '6px 0 12px' }}>Waiting for approval</h2>
      <Loaded data={pending.data} error={pending.error} loading={pending.loading}>{(list) => list.length === 0 ? <p className="faint">Nothing waiting. 🙌</p> : (
        <div className="grid two">{list.map((t) => (
          <div key={t.id} className="card col">
            <p className="pre">{t.text}</p>
            <div className="row"><span className="faint grow">{t.name} · {ago(t.createdAt)}</span>
              <button className="btn danger small" onClick={() => confirm('Delete this testimony?') && act.run(() => deleteTestimony(church.id, t.id)).then(refresh)}>Delete</button>
              <button className="btn gold small" disabled={act.busy} onClick={() => act.run(() => approveTestimony(church.id, t.id)).then(refresh)}>✓ Approve & share</button></div>
          </div>
        ))}</div>
      )}</Loaded>
      <h2 style={{ margin: '26px 0 12px' }}>Shared with the church</h2>
      <Loaded data={shared.data} error={shared.error} loading={shared.loading}>{(list) => list.length === 0 ? <p className="faint">None yet.</p> : (
        <div className="grid two">{list.map((t) => (
          <div key={t.id} className="card col">
            <p className="pre serif" style={{ fontSize: 19 }}>“{t.text}”</p>
            <div className="row"><span className="faint grow">{t.name} · 🙌 {t.praises}</span>
              <button className="btn danger small" onClick={() => confirm('Remove this testimony?') && act.run(() => deleteTestimony(church.id, t.id)).then(refresh)}>Remove</button></div>
          </div>
        ))}</div>
      )}</Loaded>
    </>
  );
}
