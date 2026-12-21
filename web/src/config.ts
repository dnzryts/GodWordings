// Same Firebase project as the phone app (values from shared/.../files/firebase.json; the API key is public by design).
export const firebaseConfig = {
  apiKey: 'AIzaSyB-vcokPFz7jAqp16pXJolPVTvCxcqBMDY',
  authDomain: 'godwordings-e09ef.firebaseapp.com',
  projectId: 'godwordings-e09ef',
};
export const PUSH_URL = 'https://godwordings-push.shenidkumar93.workers.dev';
export const APK_URL = 'https://github.com/dnzryts/GodWordings/releases/latest';
/** Test builds talk to the local Firebase emulators instead of the real project. */
export const EMULATOR = import.meta.env.VITE_EMULATOR === '1';
