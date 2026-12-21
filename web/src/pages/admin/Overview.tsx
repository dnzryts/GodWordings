import { Link } from 'react-router-dom';
import { allRequests, announcements, groups, meetings, members, pendingTestimonies, planProgress, reflections } from '../../lib/church';
import { isPremium, READING_PLANS } from '../../lib/types';
import { useLoad } from '../../lib/use';
import { ago, firstName, fmtDateTime, isoDate } from '../../lib/util';
import { useChurch } from '../../ui/church';
import { Avatar, PageHead, Spinner } from '../../ui/kit';

export default function Overview() {
  const { church, me } = useChurch();
  const { data } = useLoad(async () => {
    const [m, g, a, r, t, mt, refl, plan] = await Promise.all([
      members(church.id), groups(church.id), announcements(church.id), allRequests(church.id, me.role),
      pendingTestimonies(church.id, true), meetings(church.id, me), reflections(church.id).catch(() => []), planProgress(church.id).catch(() => []),
    ]);
    return { m, g, a, r, t, mt, refl, plan };
  }, [church.id]);
  const base = `/admin/${church.id}`;
  if (!data) return <Spinner />;
  const weekAgo = Date.now() - 7 * 86400000;
  const newMembers = data.m.filter((x) => (x.joinedAt?.getTime() ?? 0) > weekAgo);
  const open = data.r.filter((x) => x.status !== 'answered');
  const upcoming = data.mt.filter((x) => x.startsAt && x.startsAt.getTime() > Date.now()).slice(0, 4);
  const todayVerse = church.info.verses.find((v) => v.date === isoDate());
  const plan = READING_PLANS.find((p) => p.id === church.info.planId);
  const stats: [string, number | string, string, string][] = [
    ['👪', data.m.length, 'Members', `${newMembers.length} joined this week`],
    ['🙏', open.length, 'Open prayer requests', `${data.r.length} in total`],
    ['👥', data.g.length, 'Groups', `${data.m.filter((x) => x.groups.length > 0).length} members in a group`],
    ['✨', data.t.length, 'Testimonies to review', 'Approve to share with all'],
  ];
  return (
    <>
      <PageHead title={`Welcome, ${firstName(me.name) || 'Pastor'}`} sub={new Date().toLocaleDateString(undefined, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}>
        <Link className="btn gold" to={`${base}/announcements`}>＋ New announcement</Link>
      </PageHead>
      <div className="grid four">
        {stats.map(([ic, n, label, sub]) => (
          <div key={label} className="card">
            <div className="row between"><span style={{ fontSize: 22 }}>{ic}</span></div>
            <div className="stat" style={{ marginTop: 8 }}>{n}</div>
            <div style={{ fontWeight: 700 }}>{label}</div>
            <div className="faint">{sub}</div>
          </div>
        ))}
      </div>

      <div className="grid two" style={{ marginTop: 16 }}>
        <div className="card col">
          <div className="row between"><h2>🙏 Needs prayer</h2><Link to={`${base}/requests`}>All requests</Link></div>
          {open.length === 0 ? <p className="faint">No open requests. 🙌</p> : open.slice(0, 5).map((r) => (
            <div key={r.id} className="row" style={{ alignItems: 'flex-start' }}>
              <Avatar name={r.name} size={30} />
              <div className="grow"><strong>{r.name}</strong> <span className="faint">{ago(r.createdAt)}</span>
                <p className={`muted ${r.locked ? 'lock' : ''}`} style={{ display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>{r.locked ? '🔒 Encrypted' : r.text}</p></div>
            </div>
          ))}
        </div>
        <div className="col" style={{ gap: 16 }}>
          <div className="card col">
            <div className="row between"><h2>🌅 Verse of the day</h2><Link to={`${base}/settings`}>Schedule</Link></div>
            {todayVerse ? <><p className="serif" style={{ fontSize: 20 }}>“{todayVerse.text}”</p><p className="faint">— {todayVerse.ref}</p></>
              : <p className="faint">No verse scheduled for today — members get the app's verse of the day.</p>}
            <p className="faint">🙏 {data.refl.filter((x) => x.amen).length} Amen · ✍️ {data.refl.filter((x) => x.text).length} reflections today</p>
          </div>
          <div className="card col">
            <div className="row between"><h2>📅 Coming up</h2><Link to={`${base}/meetings`}>Meetings</Link></div>
            {upcoming.length === 0 ? <p className="faint">Nothing scheduled.</p> : upcoming.map((m) => <div key={m.id}><strong>{m.title}</strong><div className="faint">{fmtDateTime(m.startsAt)}</div></div>)}
          </div>
        </div>
      </div>

      <div className="grid three" style={{ marginTop: 16 }}>
        <div className="card col">
          <h3>🔑 Join code</h3>
          <div style={{ fontSize: 30, fontWeight: 800, letterSpacing: '.2em', color: 'var(--navy)' }}>{church.code}</div>
          <p className="faint">Members enter this in the app to join.</p>
        </div>
        <div className="card col">
          <h3>📚 Reading plan</h3>
          {plan ? <><strong>{plan.en}</strong><p className="faint">{data.plan.filter((p) => p.planId === plan.id).length} members reading</p></> : <p className="faint">No plan yet. Choose one in Church settings.</p>}
        </div>
        <div className="card col">
          <h3>💎 Plan</h3>
          {isPremium(church) ? <><span className="badge green">Church Plus active</span><p className="faint">Group chat, prayer requests, chats and calls are on.</p></>
            : <><span className="badge">Free plan</span><p className="faint">Group chat, prayer requests and calls need Church Plus — start the trial from the phone app.</p></>}
        </div>
      </div>
      <div className="card" style={{ marginTop: 16 }}>
        <div className="row between"><h2>📣 Recent announcements</h2><Link to={`${base}/announcements`}>Manage</Link></div>
        {data.a.slice(0, 3).map((a) => <div key={a.id} style={{ marginTop: 10 }}><strong>{a.title || 'Announcement'}</strong> <span className="faint">· {ago(a.createdAt)}</span></div>)}
        {data.a.length === 0 && <p className="faint" style={{ marginTop: 8 }}>Nothing posted yet.</p>}
      </div>
    </>
  );
}
