import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { APK_URL } from '../../config';
import { publicPage } from '../../lib/church';
import { dailyVerse } from '../../lib/bible';
import { dataUrl } from '../../lib/image';
import type { ChurchService } from '../../lib/types';
import { useLoad } from '../../lib/use';
import { channelUrl, isoDate, time12, WEEKDAYS } from '../../lib/util';
import { Empty, Spinner } from '../../ui/kit';

export const serviceWhen = (s: ChurchService) =>
  (s.date ? new Date(s.date + 'T00:00').toLocaleDateString(undefined, { weekday: 'long', day: 'numeric', month: 'long' })
    : s.days.length === 7 ? 'Every day' : s.days.map((d) => WEEKDAYS[d - 1]).join(', ')) + ' · ' + time12(s.time);

/** A church's public page: anyone with the link can see it, no sign-in. */
export default function ChurchPage() {
  const { cid = '' } = useParams();
  const { data, error, loading } = useLoad(() => publicPage(cid), [cid]);
  const [daily, setDaily] = useState<{ ref: string; text: string } | null>(null);
  useEffect(() => { dailyVerse().then((v) => setDaily({ ref: v.ref.en, text: v.text.en })).catch(() => {}); }, []);
  if (loading) return <Spinner />;
  if (error || !data || !data.enabled) {
    return <div className="section-wrap"><div className="card"><Empty icon="⛪" title="This church page isn't available">The pastor hasn't published it, or the link is wrong.</Empty></div></div>;
  }
  const today = data.verses.find((v) => v.date === isoDate());
  const verse = today ? { ref: today.ref, text: today.text } : daily;
  document.title = `${data.name} · Bible Wordings`;
  return (
    <div className="landing">
      <header className="hero" style={{ paddingBottom: 110 }}>
        <nav>
          <Link to="/" className="brand"><img src="icon.svg" alt="" />Bible Wordings</Link>
          <div className="grow" />
          <Link className="btn white small" to="/signin">Members sign in</Link>
        </nav>
        <div className="inner">
          <div className="row" style={{ gap: 20, alignItems: 'flex-start' }}>
            {data.logo && <img src={dataUrl(data.logo)} alt="" style={{ width: 96, height: 96, objectFit: 'contain', background: 'rgba(255,255,255,.9)', borderRadius: 22, padding: 8 }} />}
            <div>
              <h1>{data.name}</h1>
              {data.city && <p className="lead" style={{ marginTop: 6 }}>{data.city}</p>}
              {data.about && <p style={{ marginTop: 14, opacity: .92, maxWidth: 560 }} className="pre">{data.about}</p>}
            </div>
          </div>
          {verse && (
            <div className="glass">
              <span className="faint" style={{ color: '#ffe7a3', fontWeight: 800, letterSpacing: '.08em' }}>{today ? "PASTOR'S VERSE FOR TODAY" : 'VERSE OF THE DAY'}</span>
              <p className="verse-text" style={{ fontSize: 20, marginTop: 12 }}>“{verse.text}”</p>
              <p className="verse-ref">— {verse.ref}</p>
            </div>
          )}
        </div>
        <div className="hills" />
      </header>
      <section className="section-wrap">
        <div className="grid two">
          <div className="card">
            <h2>🕊️ Join us</h2>
            {data.services.length === 0 ? <p className="muted" style={{ marginTop: 10 }}>Service times coming soon.</p> : (
              <div className="col" style={{ marginTop: 14 }}>
                {data.services.map((s) => (
                  <div key={s.id} className="row" style={{ alignItems: 'flex-start' }}>
                    <span className="badge gold" style={{ marginTop: 2 }}>⛪</span>
                    <div><strong>{s.title || 'Service'}</strong><div className="muted">{serviceWhen(s)}</div>{s.address && <div className="faint">{s.address}</div>}</div>
                  </div>
                ))}
              </div>
            )}
          </div>
          <div className="card col">
            <h2>📍 Find us</h2>
            {data.address && <p className="pre">{data.address}</p>}
            <div className="row wrap">
              {data.mapUrl && <a className="btn ghost small" href={data.mapUrl} target="_blank" rel="noreferrer">Open map</a>}
              {data.phone && <a className="btn ghost small" href={`tel:${data.phone}`}>📞 {data.phone}</a>}
              {data.email && <a className="btn ghost small" href={`mailto:${data.email}`}>✉️ Email</a>}
              {data.website && <a className="btn ghost small" href={data.website} target="_blank" rel="noreferrer">🌐 Website</a>}
            </div>
            {data.channels.length > 0 && <>
              <div className="divider" />
              <h3>▶️ Watch</h3>
              <div className="row wrap">{data.channels.map((c) => <a key={c.key} className="btn ghost small" href={channelUrl(c)} target="_blank" rel="noreferrer">{c.title || c.key}</a>)}</div>
            </>}
          </div>
        </div>
        <div className="card row wrap" style={{ marginTop: 16, gap: 20, background: 'linear-gradient(120deg,#fff7df,#fff)' }}>
          <div className="grow" style={{ minWidth: 240 }}>
            <h2>Stay connected all week</h2>
            <p className="muted" style={{ marginTop: 4 }}>Get the daily verse, church news and prayer requests on your phone. Ask us for the church code to join.</p>
          </div>
          <a className="btn" href={APK_URL}>Get the Android app</a>
          <Link className="btn ghost" to="/signin">Use it on the web</Link>
        </div>
      </section>
      <footer className="footer">{data.name} · powered by Bible Wordings</footer>
    </div>
  );
}
