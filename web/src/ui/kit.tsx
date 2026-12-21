import { useEffect, type ReactNode } from 'react';

export function Spinner() { return <div className="spinner" aria-label="Loading" />; }

export function ErrorBox({ error }: { error: string | null | undefined }) {
  return error ? <div className="error" role="alert">{error}</div> : null;
}

export function Empty({ icon, title, children }: { icon: string; title: string; children?: ReactNode }) {
  return (
    <div className="empty">
      <div className="big">{icon}</div>
      <h3 style={{ color: 'var(--ink-2)' }}>{title}</h3>
      {children && <div style={{ marginTop: 6 }}>{children}</div>}
    </div>
  );
}

/** Shows a spinner, an error, or the content once [data] is ready. */
export function Loaded<T>({ data, error, loading, children }: { data: T | null; error: string | null; loading: boolean; children: (d: T) => ReactNode }) {
  if (error && !data) return <ErrorBox error={error} />;
  if (loading && !data) return <Spinner />;
  return data ? <>{children(data)}</> : null;
}

export function PageHead({ title, sub, children }: { title: string; sub?: ReactNode; children?: ReactNode }) {
  return (
    <div className="head">
      <div>
        <h1>{title}</h1>
        {sub && <p className="muted">{sub}</p>}
      </div>
      {children && <div className="row wrap">{children}</div>}
    </div>
  );
}

export function Modal({ title, onClose, children, actions }: { title: string; onClose: () => void; children: ReactNode; actions?: ReactNode }) {
  useEffect(() => {
    const k = (e: KeyboardEvent) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', k);
    return () => window.removeEventListener('keydown', k);
  }, [onClose]);
  return (
    <div className="modal-bg" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className="modal" role="dialog" aria-label={title}>
        <h2 style={{ marginBottom: 16 }}>{title}</h2>
        <div className="col">{children}</div>
        {actions && <div className="row" style={{ justifyContent: 'flex-end', marginTop: 20 }}>{actions}</div>}
      </div>
    </div>
  );
}

export function Field({ label, children, hint }: { label: string; children: ReactNode; hint?: string }) {
  return (
    <label className="field">
      {label}
      {children}
      {hint && <span className="faint" style={{ fontWeight: 500 }}>{hint}</span>}
    </label>
  );
}

const COLORS = ['#1b4f86', '#7a4fa0', '#2f8f5b', '#c0633a', '#a2416b', '#38707c', '#8a6514'];
export function Avatar({ name, size = 36 }: { name: string; size?: number }) {
  const initials = name.trim().split(/\s+/).slice(0, 2).map((p) => p[0]?.toUpperCase() ?? '').join('') || '🙂';
  const color = COLORS[[...name].reduce((a, c) => a + c.charCodeAt(0), 0) % COLORS.length];
  return <span className="avatar" style={{ background: color, width: size, height: size, fontSize: size * 0.38 }}>{initials}</span>;
}

export function Tabs<T extends string>({ value, onChange, items }: { value: T; onChange: (v: T) => void; items: [T, string][] }) {
  return (
    <div className="tabs">
      {items.map(([k, label]) => <button key={k} className={k === value ? 'on' : ''} onClick={() => onChange(k)}>{label}</button>)}
    </div>
  );
}

export const roleBadge = (role: string) =>
  role === 'pastor' ? <span className="badge gold">Pastor</span> : role === 'leader' ? <span className="badge blue">Leader</span> : <span className="badge">Member</span>;
