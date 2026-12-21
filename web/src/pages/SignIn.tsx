import { createUserWithEmailAndPassword, GoogleAuthProvider, sendPasswordResetEmail, signInWithEmailAndPassword, signInWithPopup, updateProfile } from 'firebase/auth';
import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { auth } from '../firebase';
import { saveProfileName } from '../lib/church';
import { useSession } from '../lib/session';
import { useAction } from '../lib/use';
import { ErrorBox, Field } from '../ui/kit';

/** Same accounts as the phone app: Google or email + password. */
export default function SignIn() {
  const { user } = useSession();
  const nav = useNavigate();
  const [mode, setMode] = useState<'in' | 'up'>('in');
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [sent, setSent] = useState(false);
  const act = useAction();
  useEffect(() => { if (user) nav('/churches', { replace: true }); }, [user, nav]);

  const google = () => act.run(() => signInWithPopup(auth, new GoogleAuthProvider()));
  const submit = () => act.run(async () => {
    if (mode === 'in') await signInWithEmailAndPassword(auth, email.trim(), password);
    else {
      const c = await createUserWithEmailAndPassword(auth, email.trim(), password);
      if (name.trim()) { await updateProfile(c.user, { displayName: name.trim() }); await saveProfileName(name.trim()); }
    }
  });
  return (
    <div className="auth-wrap">
      <div className="auth-card col" style={{ gap: 14 }}>
        <Link to="/" className="row" style={{ fontWeight: 800, color: 'var(--ink)' }}><img src="icon.svg" alt="" width={30} />Bible Wordings</Link>
        <div>
          <h1 style={{ fontSize: 24 }}>{mode === 'in' ? 'Welcome back' : 'Create your account'}</h1>
          <p className="muted" style={{ marginTop: 4 }}>Use the same account as the phone app.</p>
        </div>
        <button className="btn google" onClick={google} disabled={act.busy}>
          <svg width="18" height="18" viewBox="0 0 48 48"><path fill="#FFC107" d="M43.6 20.5H42V20H24v8h11.3C33.7 32.7 29.2 36 24 36c-6.6 0-12-5.4-12-12s5.4-12 12-12c3 0 5.8 1.1 7.9 3l5.7-5.7C34 6.1 29.3 4 24 4 12.9 4 4 12.9 4 24s8.9 20 20 20 20-8.9 20-20c0-1.3-.1-2.4-.4-3.5z"/><path fill="#FF3D00" d="m6.3 14.7 6.6 4.8C14.7 15.1 19 12 24 12c3 0 5.8 1.1 7.9 3l5.7-5.7C34 6.1 29.3 4 24 4 16.3 4 9.7 8.3 6.3 14.7z"/><path fill="#4CAF50" d="M24 44c5.2 0 9.9-2 13.4-5.2l-6.2-5.2C29.2 35.1 26.7 36 24 36c-5.2 0-9.6-3.3-11.3-8l-6.5 5C9.5 39.6 16.2 44 24 44z"/><path fill="#1976D2" d="M43.6 20.5H42V20H24v8h11.3c-.8 2.2-2.2 4.2-4.1 5.6l6.2 5.2C36.9 39.2 44 34 44 24c0-1.3-.1-2.4-.4-3.5z"/></svg>
          Continue with Google
        </button>
        <div className="or">or with email</div>
        {mode === 'up' && <Field label="Your name"><input className="input" value={name} onChange={(e) => setName(e.target.value)} autoComplete="name" /></Field>}
        <Field label="Email"><input className="input" type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" /></Field>
        <Field label="Password"><input className="input" type="password" value={password} onChange={(e) => setPassword(e.target.value)}
          autoComplete={mode === 'in' ? 'current-password' : 'new-password'} onKeyDown={(e) => e.key === 'Enter' && submit()} /></Field>
        <ErrorBox error={act.error} />
        {sent && <div className="ok">Password reset email sent.</div>}
        <button className="btn" disabled={act.busy || !email || password.length < 6} onClick={submit}>{mode === 'in' ? 'Sign in' : 'Create account'}</button>
        <div className="row between">
          <button className="btn plain small" onClick={() => setMode(mode === 'in' ? 'up' : 'in')}>{mode === 'in' ? 'New here? Create an account' : 'Have an account? Sign in'}</button>
          {mode === 'in' && <button className="btn plain small" disabled={!email} onClick={() => act.run(() => sendPasswordResetEmail(auth, email.trim())).then((ok) => ok && setSent(true))}>Forgot password?</button>}
        </div>
      </div>
    </div>
  );
}
