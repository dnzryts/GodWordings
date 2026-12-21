import { signOut } from 'firebase/auth';
import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { auth } from '../firebase';
import { createChurch, findChurch, joinChurch, myChurches, myName } from '../lib/church';
import { useSession } from '../lib/session';
import { isLeader, isPremium, type Church } from '../lib/types';
import { useAction, useLoad } from '../lib/use';
import { ChurchLogo } from '../ui/church';
import { Empty, ErrorBox, Field, Loaded, Modal, Spinner, roleBadge } from '../ui/kit';

/** Your churches: open one, join with a code, or create a new church. */
export default function Churches() {
  const { user, ready } = useSession();
  const nav = useNavigate();
  const { data, error, loading, reload } = useLoad(() => (user ? myChurches() : Promise.resolve([])), [user?.uid]);
  const [dialog, setDialog] = useState<'join' | 'create' | null>(null);
  if (!ready) return <Spinner />;
  if (!user) return <Navigate to="/signin" replace />;
  return (
    <div style={{ minHeight: '100%', background: 'linear-gradient(180deg,#eef3fa,#fffdf8 280px)' }}>
      <div className="section-wrap" style={{ maxWidth: 900 }}>
        <div className="row" style={{ marginBottom: 28 }}>
          <Link to="/" className="row" style={{ fontWeight: 800, color: 'var(--ink)' }}><img src="icon.svg" alt="" width={32} />Bible Wordings</Link>
          <div className="grow" />
          <span className="muted">{myName()}</span>
          <button className="btn plain small" onClick={() => signOut(auth).then(() => nav('/'))}>Sign out</button>
        </div>
        <div className="row between wrap" style={{ marginBottom: 18 }}>
          <div>
            <h1>Your churches</h1>
            <p className="muted">Open a church, or join one with the code your pastor shared.</p>
          </div>
          <div className="row">
            <button className="btn ghost" onClick={() => setDialog('join')}>Join with a code</button>
            <button className="btn" onClick={() => setDialog('create')}>＋ Create a church</button>
          </div>
        </div>
        <Loaded data={data} error={error} loading={loading}>{(list) => list.length === 0 ? (
          <div className="card"><Empty icon="⛪" title="You haven't joined a church yet">Ask your pastor for the church code, or create your church if you're the pastor.</Empty></div>
        ) : (
          <div className="col">
            {list.map(({ church, me }) => (
              <div key={church.id} className="card row wrap" style={{ gap: 16 }}>
                <div style={{ width: 56, height: 56, borderRadius: 14, background: 'var(--soft)', display: 'flex', alignItems: 'center', justifyContent: 'center', overflow: 'hidden' }}>
                  <ChurchLogo cid={church.id} version={church.info.logoAt} size={52} />
                </div>
                <div className="grow" style={{ minWidth: 200 }}>
                  <h2>{church.name}</h2>
                  <div className="row wrap" style={{ marginTop: 4, gap: 8 }}>
                    {roleBadge(me.role)}
                    {church.city && <span className="faint">{church.city}</span>}
                    {isPremium(church) ? <span className="badge green">Church Plus</span> : <span className="badge">Free plan</span>}
                  </div>
                </div>
                <Link className="btn ghost" to={`/app/${church.id}`}>Open</Link>
                {isLeader(me.role) && <Link className="btn gold" to={`/admin/${church.id}`}>Dashboard</Link>}
              </div>
            ))}
          </div>
        )}</Loaded>
      </div>
      {dialog === 'join' && <JoinDialog onClose={() => setDialog(null)} onDone={(id) => { reload(); nav(`/app/${id}`); }} />}
      {dialog === 'create' && <CreateDialog onClose={() => setDialog(null)} onDone={(id) => nav(`/admin/${id}`)} />}
    </div>
  );
}

function JoinDialog({ onClose, onDone }: { onClose: () => void; onDone: (id: string) => void }) {
  const [code, setCode] = useState('');
  const [found, setFound] = useState<Church | null>(null);
  const act = useAction();
  return (
    <Modal title="Join a church" onClose={onClose} actions={<>
      <button className="btn plain" onClick={onClose}>Cancel</button>
      {found ? <button className="btn" disabled={act.busy} onClick={() => act.run(() => joinChurch(found)).then((ok) => ok && onDone(found.id))}>Join {found.name}</button>
        : <button className="btn" disabled={act.busy || code.trim().length < 6} onClick={() => act.run(async () => {
          const c = await findChurch(code);
          if (!c) throw new Error('No church has that code. Check it with your pastor.');
          setFound(c);
        })}>Find church</button>}
    </>}>
      <Field label="Church code" hint="6 letters and numbers, from your pastor."><input className="input" style={{ letterSpacing: '.2em', fontWeight: 800, textTransform: 'uppercase' }} maxLength={6} value={code} onChange={(e) => { setCode(e.target.value); setFound(null); }} /></Field>
      {found && <div className="ok">Found: {found.name}{found.city ? `, ${found.city}` : ''}</div>}
      <ErrorBox error={act.error} />
    </Modal>
  );
}

function CreateDialog({ onClose, onDone }: { onClose: () => void; onDone: (id: string) => void }) {
  const [name, setName] = useState('');
  const [city, setCity] = useState('');
  const act = useAction();
  return (
    <Modal title="Create your church" onClose={onClose} actions={<>
      <button className="btn plain" onClick={onClose}>Cancel</button>
      <button className="btn" disabled={act.busy || !name.trim()} onClick={() => act.run(async () => onDone(await createChurch(name, city)))}>Create</button>
    </>}>
      <p className="muted">You'll be the pastor. Members join with the code shown in your dashboard.</p>
      <Field label="Church name"><input className="input" value={name} onChange={(e) => setName(e.target.value)} /></Field>
      <Field label="City"><input className="input" value={city} onChange={(e) => setCity(e.target.value)} /></Field>
      <ErrorBox error={act.error} />
    </Modal>
  );
}
