import { Timestamp } from 'firebase/firestore';

export const toDate = (v: unknown): Date | null =>
  v instanceof Timestamp ? v.toDate() : v instanceof Date ? v : typeof v === 'string' && v ? new Date(v) : null;
export const str = (v: unknown) => (typeof v === 'string' ? v : '');
export const num = (v: unknown) => (typeof v === 'number' ? v : typeof v === 'string' ? Number(v) || 0 : 0);
export const strs = (v: unknown) => (Array.isArray(v) ? v.filter((x) => typeof x === 'string') as string[] : []);
export const nums = (v: unknown) => (Array.isArray(v) ? v.map(Number).filter((x) => !Number.isNaN(x)) : []);
export const parseJson = <T,>(v: unknown, fallback: T): T => {
  try { return typeof v === 'string' && v ? (JSON.parse(v) as T) : fallback; } catch { return fallback; }
};

export const isoDate = (d = new Date()) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

export const WEEKDAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

export function time12(hm: string) {
  const [h, m] = hm.split(':').map(Number);
  if (Number.isNaN(h)) return hm;
  return `${((h + 11) % 12) + 1}:${String(m || 0).padStart(2, '0')} ${h < 12 ? 'AM' : 'PM'}`;
}

export function ago(d: Date | null) {
  if (!d) return '';
  const s = (Date.now() - d.getTime()) / 1000;
  if (s < 60) return 'just now';
  if (s < 3600) return `${Math.floor(s / 60)} min ago`;
  if (s < 86400) return `${Math.floor(s / 3600)} h ago`;
  if (s < 7 * 86400) return `${Math.floor(s / 86400)} d ago`;
  return d.toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: d.getFullYear() === new Date().getFullYear() ? undefined : 'numeric' });
}

export const fmtDateTime = (d: Date | null) =>
  d ? d.toLocaleString(undefined, { weekday: 'short', day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' }) : '';

export function friendlyError(e: unknown): string {
  const msg = e instanceof Error ? e.message : String(e);
  if (/permission|insufficient/i.test(msg)) return "You don't have permission for this. Some features need Church Plus, or a pastor's role.";
  if (/network|offline|unavailable/i.test(msg)) return 'No connection. Check your internet and try again.';
  if (/auth\/(invalid-credential|wrong-password|user-not-found)/.test(msg)) return 'Email or password is not right.';
  if (/auth\/email-already-in-use/.test(msg)) return 'That email already has an account. Sign in instead.';
  if (/auth\/weak-password/.test(msg)) return 'Use a password of at least 6 characters.';
  if (/auth\/popup-closed|cancelled-popup/.test(msg)) return 'Sign-in was closed before it finished.';
  if (/auth\/unauthorized-domain/.test(msg)) return 'This web address is not yet allowed for Google sign-in (Firebase → Authentication → Settings → Authorized domains).';
  return msg.replace(/^Firebase: /, '');
}

const CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
export const newCode = () => Array.from({ length: 6 }, () => CODE_CHARS[Math.floor(Math.random() * CODE_CHARS.length)]).join('');
export const newChannel = () => 'bw_' + Array.from({ length: 24 }, () => 'abcdefghijkmnpqrstuvwxyz23456789'[Math.floor(Math.random() * 32)]).join('');

/** Link for a shared YouTube channel ("c:UC…") or playlist ("p:PL…"). */
export const channelUrl = (c: { key: string; url: string }) =>
  c.url || (c.key.startsWith('p:') ? `https://www.youtube.com/playlist?list=${c.key.slice(2)}` : `https://www.youtube.com/channel/${c.key.slice(2)}`);

/** First name for greetings, skipping titles ("Pastor Daniel Raj" → "Daniel"). */
export const firstName = (name: string) =>
  name.trim().split(/\s+/).find((w) => !/^(pastor|ps\.?|rev\.?|reverend|fr\.?|father|bro\.?|brother|sis\.?|sister|dr\.?|mr\.?|mrs\.?|ms\.?)$/i.test(w)) ?? '';
