import { auth } from '../firebase';
import { EMULATOR, PUSH_URL } from '../config';

/**
 * Tells the push service something was saved, so members' phones get a notification right away
 * (same call the phone app makes). Never blocks or fails the save.
 */
export function notify(kind: string, path: string) {
  if (EMULATOR) return;
  const u = auth.currentUser;
  if (!u) return;
  u.getIdToken()
    .then((token) => fetch(`${PUSH_URL}/notify`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ kind, path }),
    }))
    .catch(() => {});
}
