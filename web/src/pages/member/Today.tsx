import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { announcements, markPlanDay, meetings, myName, planProgress, reflect, reflections, uid } from '../../lib/church';
import { books, dailyVerse, TOPICS, type Book, type DailyVerse } from '../../lib/bible';
import { READING_PLANS } from '../../lib/types';
import { useAction, useLoad } from '../../lib/use';
import { ago, firstName, fmtDateTime, isoDate } from '../../lib/util';
import { useChurch } from '../../ui/church';
import { Avatar, ErrorBox } from '../../ui/kit';
import { greeting, Sky } from '../../ui/Sky';

export default function Today() {
  const { church, me } = useChurch();
  const [daily, setDaily] = useState<DailyVerse | null>(null);
  const [ta, setTa] = useState(false);
  useEffect(() => { dailyVerse().then(setDaily).catch(() => {}); }, []);
  const pastorVerse = church.info.verses.find((v) => v.date === isoDate());
  const verse = pastorVerse ? { text: pastorVerse.text, ref: pastorVerse.ref } : daily ? { text: ta ? daily.text.ta : daily.text.en, ref: ta ? daily.ref.ta : daily.ref.en } : null;

  const refl = useLoad(() => reflections(church.id), [church.id]);
  const news = useLoad(() => announcements(church.id), [church.id]);
  const meets = useLoad(() => meetings(church.id, me), [church.id]);
  const mine = refl.data?.find((r) => r.uid === uid());
  const [text, setText] = useState('');
  const act = useAction();
  useEffect(() => { if (mine?.text) setText(mine.text); }, [mine?.text]);

  const upcoming = (meets.data ?? []).filter((m) => m.startsAt && m.startsAt.getTime() + m.durationMin * 60000 > Date.now()).slice(0, 3);
  return (
    <div className="col" style={{ gap: 20 }}>
      <Sky>
        <div className="row between wrap">
          <div>
            <div style={{ opacity: .85, fontWeight: 700 }}>{new Date().toLocaleDateString(undefined, { weekday: 'long', day: 'numeric', month: 'long' })}</div>
            <h1 style={{ fontSize: 30 }}>{greeting()}{firstName(myName()) ? `, ${firstName(myName())}` : ''}</h1>
          </div>
          {!pastorVerse && <button className="chip" onClick={() => setTa(!ta)}>{ta ? 'English' : 'தமிழ்'}</button>}
        </div>
        <div style={{ marginTop: 26 }}>
          <span className="badge gold">{pastorVerse ? "Pastor's verse for today" : daily ? (ta ? TOPICS[daily.topic]?.ta : TOPICS[daily.topic]?.en) ?? 'Verse of the day' : 'Verse of the day'}</span>
          {verse ? <>
            <p className="verse-text" style={{ marginTop: 12 }}>“{verse.text}”</p>
            <p className="verse-ref">— {verse.ref}</p>
          </> : <p style={{ marginTop: 12 }}>…</p>}
        </div>
      </Sky>

      <div className="grid two">
        <div className="card col">
          <div className="row between"><h2>✍️ Reflect</h2>{mine?.amen && <span className="badge green">You said Amen</span>}</div>
          <textarea className="input" placeholder="What is God saying to you today?" value={text} maxLength={500} onChange={(e) => setText(e.target.value)} />
          <ErrorBox error={act.error} />
          <div className="row">
            <button className="btn gold" disabled={act.busy} onClick={() => act.run(() => reflect(church.id, mine?.text ?? null, true)).then(refl.reload)}>🙏 Amen</button>
            <button className="btn" disabled={act.busy || !text.trim()} onClick={() => act.run(() => reflect(church.id, text, true)).then(refl.reload)}>Share reflection</button>
          </div>
          <div className="divider" />
          <h3 className="muted">From the church today</h3>
          {(refl.data ?? []).filter((r) => r.text).length === 0 ? <p className="faint">No reflections yet. Be the first.</p> :
            (refl.data ?? []).filter((r) => r.text).slice(0, 6).map((r) => (
              <div key={r.uid} className="row" style={{ alignItems: 'flex-start' }}>
                <Avatar name={r.name} size={30} />
                <div><strong>{r.name}</strong> <span className="faint">{ago(r.at)}</span><p className="pre">{r.text}</p></div>
              </div>
            ))}
          {(refl.data?.filter((r) => r.amen).length ?? 0) > 0 && <p className="faint">🙏 {refl.data!.filter((r) => r.amen).length} said Amen today</p>}
        </div>

        <div className="col" style={{ gap: 16 }}>
          <ReadingPlanCard />
          <div className="card col">
            <div className="row between"><h2>📣 Latest news</h2><Link to={`/app/${church.id}/news`}>All</Link></div>
            {(news.data ?? []).slice(0, 3).map((a) => (
              <div key={a.id}>
                <strong>{a.pinned && '📌 '}{a.title || 'Announcement'}</strong>
                <p className="muted pre" style={{ display: '-webkit-box', WebkitLineClamp: 3, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>{a.body}</p>
                <span className="faint">{a.name} · {ago(a.createdAt)}</span>
              </div>
            ))}
            {news.data?.length === 0 && <p className="faint">No news yet.</p>}
            <ErrorBox error={news.error} />
          </div>
          {upcoming.length > 0 && (
            <div className="card col">
              <h2>📅 Coming up</h2>
              {upcoming.map((m) => <div key={m.id}><strong>{m.title}</strong><div className="faint">{fmtDateTime(m.startsAt)}</div></div>)}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

function ReadingPlanCard() {
  const { church } = useChurch();
  const plan = READING_PLANS.find((p) => p.id === church.info.planId);
  const [all, setAll] = useState<Book[] | null>(null);
  const progress = useLoad(() => (plan ? planProgress(church.id) : Promise.resolve([])), [church.id, plan?.id]);
  const act = useAction();
  useEffect(() => { books().then(setAll); }, []);
  if (!plan || !church.info.planStart || !all) return null;
  const start = new Date(church.info.planStart + 'T00:00');
  const dayIndex = Math.floor((Date.now() - start.getTime()) / 86400000);
  if (dayIndex < 0 || dayIndex >= plan.days) return null;
  const chapters: [number, number][] = [];
  for (let b = plan.first; b <= plan.last; b++) for (let c = 1; c <= all[b - 1].ch; c++) chapters.push([b, c]);
  const from = Math.floor(chapters.length * dayIndex / plan.days);
  const to = Math.max(Math.floor(chapters.length * (dayIndex + 1) / plan.days), from + 1);
  const todays = chapters.slice(from, to);
  const mine = progress.data?.find((p) => p.uid === uid());
  const done = mine?.planId === plan.id ? mine.done : [];
  const readToday = done.includes(dayIndex);
  const readers = (progress.data ?? []).filter((p) => p.planId === plan.id && p.done.includes(dayIndex));
  return (
    <div className="card col">
      <div className="row between"><h2>📚 Reading plan</h2><span className="badge blue">Day {dayIndex + 1} of {plan.days}</span></div>
      <p className="muted">{plan.en}</p>
      <p><strong>Today: </strong>{todays.map(([b, c]) => `${all[b - 1].en} ${c}`).join(', ')}</p>
      <ErrorBox error={act.error} />
      <div className="row">
        <button className={`btn ${readToday ? 'ghost' : 'gold'}`} disabled={act.busy || readToday}
          onClick={() => act.run(() => markPlanDay(church.id, plan.id, church.info.planStart, [...new Set([...done, dayIndex])])).then(progress.reload)}>
          {readToday ? '✓ Read today' : 'Mark as read'}
        </button>
        <span className="faint">{readers.length} in the church read today</span>
      </div>
    </div>
  );
}
