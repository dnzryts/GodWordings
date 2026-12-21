import { signOut } from 'firebase/auth';
import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import { Link, NavLink, Navigate, useNavigate, useParams } from 'react-router-dom';
import { auth } from '../firebase';
import { media, myChurch } from '../lib/church';
import { dataUrl } from '../lib/image';
import { useSession } from '../lib/session';
import type { MyChurch } from '../lib/types';
import { useLoad } from '../lib/use';
import { ErrorBox, Spinner } from './kit';

const Ctx = createContext<(MyChurch & { reload: () => void }) | null>(null);
export const useChurch = () => useContext(Ctx)!;

/** Loads the church in the address (/app/:cid or /admin/:cid) for everything inside it. */
export function ChurchScope({ children }: { children: ReactNode }) {
  const { cid = '' } = useParams();
  const { user, ready } = useSession();
  const { data, error, reload } = useLoad(() => (user ? myChurch(cid) : Promise.resolve(null)), [cid, user?.uid]);
  if (!ready) return <Spinner />;
  if (!user) return <Navigate to="/signin" replace />;
  if (error) return <div className="main"><ErrorBox error={error} /><p style={{ marginTop: 12 }}><Link to="/churches">← Your churches</Link></p></div>;
  if (!data) return <Spinner />;
  return <Ctx.Provider value={{ ...data, reload }}>{children}</Ctx.Provider>;
}

const logoCache = new Map<string, string | null>();
export function ChurchLogo({ cid, version, size = 40, fallback = '⛪' }: { cid: string; version: number; size?: number; fallback?: string }) {
  const key = `${cid}/${version}`;
  const [src, setSrc] = useState<string | null>(logoCache.get(key) ?? null);
  useEffect(() => {
    if (!version || logoCache.has(key)) return;
    media(cid, 'logo').then((b) => { const u = b ? dataUrl(b) : null; logoCache.set(key, u); setSrc(u); }).catch(() => {});
  }, [cid, version, key]);
  return src ? <img src={src} alt="" style={{ width: size, height: size, objectFit: 'contain' }} /> : <span style={{ fontSize: size * 0.55 }}>{fallback}</span>;
}

export interface NavItem { to: string; icon: string; label: string; count?: number; section?: string }

/** Sidebar layout shared by the members' app and the dashboard. */
export function Shell({ items, switchTo, children }: { items: NavItem[]; switchTo?: { to: string; label: string }; children: ReactNode }) {
  const { church, me } = useChurch();
  const [open, setOpen] = useState(false);
  const nav = useNavigate();
  return (
    <div className="shell">
      <div className="topbar">
        <button onClick={() => setOpen(true)} aria-label="Menu">☰</button>
        <strong className="grow">{church.name}</strong>
      </div>
      <aside className={`side ${open ? 'open' : ''}`} onClick={() => setOpen(false)}>
        <Link to="/" className="brand"><img src="icon.svg" alt="" />Bible Wordings</Link>
        <div className="church">
          <div className="logo"><ChurchLogo cid={church.id} version={church.info.logoAt} /></div>
          <div className="grow">
            <div style={{ color: '#fff', fontWeight: 800, lineHeight: 1.2 }}>{church.name}</div>
            <div style={{ fontSize: 12, color: '#9fb4d3' }}>{[church.city, me.role[0].toUpperCase() + me.role.slice(1)].filter(Boolean).join(' · ')}</div>
          </div>
        </div>
        {items.map((it) => (
          <div key={it.to}>
            {it.section && <div className="section">{it.section}</div>}
            <NavLink to={it.to} end className={({ isActive }) => `nav ${isActive ? 'active' : ''}`}>
              <span className="ic">{it.icon}</span>{it.label}{!!it.count && <span className="count">{it.count}</span>}
            </NavLink>
          </div>
        ))}
        <div className="foot">
          {switchTo && <Link className="btn white small" to={switchTo.to}>{switchTo.label}</Link>}
          <Link className="btn plain small" style={{ color: '#cfe0f5' }} to="/churches">⇄ Switch church</Link>
          <button className="btn plain small" style={{ color: '#cfe0f5' }} onClick={() => signOut(auth).then(() => nav('/'))}>↩ Sign out</button>
        </div>
      </aside>
      <main className="main">{children}</main>
    </div>
  );
}
