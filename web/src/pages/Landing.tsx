import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { APK_URL } from '../config';
import { dailyVerse, type DailyVerse } from '../lib/bible';
import { useSession } from '../lib/session';

const FEATURES: [string, string, string][] = [
  ['📖', 'The Bible in English & Tamil', 'King James Version, Tamil Union Version and Tamil IRV, side by side if you like.'],
  ['🌅', 'A verse every day', "Today's verse on the web and as a phone notification — or your pastor's own verse of the day."],
  ['🙏', 'Pray together', 'Prayer wall with “I prayed”, private requests to your pastor, replies and answered prayers.'],
  ['⛪', 'Your church, connected', 'News, cell groups and their chats, meetings, testimonies and the church reading plan.'],
  ['🧭', 'Dashboard for pastors', 'Manage members, posts, prayer requests, groups, service times and verse cards from a computer.'],
  ['🌐', 'A public church page', 'One link with your service times, address and verse of the day — for visitors and newcomers.'],
];

export default function Landing() {
  const { user } = useSession();
  const [v, setV] = useState<DailyVerse | null>(null);
  const [ta, setTa] = useState(false);
  useEffect(() => { dailyVerse().then(setV).catch(() => {}); }, []);
  return (
    <div className="landing">
      <header className="hero">
        <nav>
          <Link to="/" className="brand"><img src="icon.svg" alt="" />Bible Wordings</Link>
          <div className="grow" />
          <a className="btn plain" style={{ color: '#fff' }} href={APK_URL}>Android app</a>
          {user ? <Link className="btn gold" to="/churches">Open my church</Link> : <Link className="btn white" to="/signin">Sign in</Link>}
        </nav>
        <div className="inner">
          <div>
            <span className="badge gold">English · தமிழ்</span>
            <h1 style={{ marginTop: 14 }}>God's word every day,<br />and your church together.</h1>
            <p className="lead">Read the Bible, pray with your church family and stay close to your pastor — on your phone and now on the web. Pastors run everything from a simple dashboard.</p>
            <div className="row wrap" style={{ marginTop: 26 }}>
              <Link className="btn gold" to={user ? '/churches' : '/signin'}>{user ? 'Go to my church' : 'Get started — it’s free'}</Link>
              <Link className="btn white" to="/bible">Read the Bible</Link>
            </div>
          </div>
          <div className="glass">
            <div className="row between">
              <span className="faint" style={{ color: '#ffe7a3', fontWeight: 800, letterSpacing: '.08em' }}>VERSE OF THE DAY</span>
              <button className="chip" style={{ padding: '3px 10px' }} onClick={() => setTa(!ta)}>{ta ? 'English' : 'தமிழ்'}</button>
            </div>
            {v ? (
              <>
                <p className="verse-text" style={{ fontSize: 21, marginTop: 14 }}>“{ta ? v.text.ta : v.text.en}”</p>
                <p className="verse-ref">— {ta ? v.ref.ta : v.ref.en}</p>
              </>
            ) : <p style={{ marginTop: 14, opacity: .8 }}>…</p>}
          </div>
        </div>
        <div className="hills" />
      </header>

      <section className="section-wrap">
        <div className="grid three">
          {FEATURES.map(([ic, t, d]) => (
            <div key={t} className="card feature">
              <div className="ic">{ic}</div>
              <h3>{t}</h3>
              <p className="muted" style={{ marginTop: 6 }}>{d}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="section-wrap">
        <div className="card row wrap" style={{ gap: 24, background: 'linear-gradient(120deg,#fff7df,#fff)' }}>
          <div className="grow" style={{ minWidth: 260 }}>
            <h2>Are you a pastor?</h2>
            <p className="muted" style={{ marginTop: 6 }}>Create your church in a minute, share the join code with members, and manage it from the dashboard or the phone app.</p>
          </div>
          <Link className="btn" to={user ? '/churches' : '/signin'}>Create your church</Link>
          <a className="btn ghost" href={APK_URL}>Download for Android</a>
        </div>
      </section>
      <footer className="footer">Bible Wordings · Made with prayer · KJV public domain · Tamil IRV CC BY-SA 4.0 (freebiblesindia.in)</footer>
    </div>
  );
}
