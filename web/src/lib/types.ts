// The same data the phone app keeps in Firestore (see shared/.../community/Community.kt).

export type Role = 'pastor' | 'leader' | 'member';
export const isLeader = (r: Role) => r === 'pastor' || r === 'leader';

/** A church service; stored inside the church doc as JSON text, exactly like the phone app. */
export interface ChurchService {
  id: number;
  title: string;
  days: number[];      // ISO weekday 1 = Monday … 7 = Sunday
  date: string;        // yyyy-MM-dd for a one-time service, else ''
  time: string;        // HH:mm
  church?: string;
  address?: string;
  map?: string;
  remind: number;      // minutes before; -1 = none
}
export interface SharedChannel { key: string; title: string; url: string }
export interface DayVerse { date: string; ref: string; text: string }
export interface CardDesign { logo: string; photo: string; lettering: string; frame: string; ink: string; bold: boolean }

export interface ChurchInfo {
  address: string; mapUrl: string; phone: string; email: string; website: string; about: string;
  services: ChurchService[]; channels: SharedChannel[];
  verseTime: string; verses: DayVerse[];
  logoAt: number; backgrounds: string[]; planId: string; planStart: string; pastorAt: number;
  card: CardDesign;
}

export interface Church {
  id: string; name: string; city: string; code: string; ownerUid: string;
  premiumUntil: Date | null; trialUntil: Date | null;
  info: ChurchInfo;
}
export const isPremium = (c: Church) => {
  const now = Date.now();
  return (c.premiumUntil?.getTime() ?? 0) > now || (c.trialUntil?.getTime() ?? 0) > now;
};

export interface Member { uid: string; name: string; role: Role; joinedAt: Date | null; groups: string[]; encrypted: boolean }
export interface MyChurch { church: Church; me: Member }

export interface Announcement { id: string; title: string; body: string; uid: string; name: string; createdAt: Date | null; pinned: boolean }
export interface Group { id: string; name: string; description: string; leaderUid: string; leaderName: string; days: number[]; time: string; place: string }
export interface Message { id: string; uid: string; name: string; text: string; createdAt: Date | null; locked: boolean }
export type RequestStatus = 'open' | 'praying' | 'answered';
export interface PrayerRequest {
  id: string; uid: string; name: string; text: string; pastorOnly: boolean; status: RequestStatus;
  createdAt: Date | null; lastReplyAt: Date | null; lastReplyFrom: string; locked: boolean; public: boolean; prayedCount: number;
}
export interface Thread { memberUid: string; memberName: string; lastText: string; lastAt: Date | null; lastFrom: string }
export interface Meeting {
  id: string; title: string; description: string; startsAt: Date | null; durationMin: number; link: string;
  inApp: boolean; video: boolean; groupId: string; createdBy: string; createdByName: string;
}
export interface Testimony { id: string; uid: string; name: string; text: string; approved: boolean; createdAt: Date | null; praises: number }
export interface Reflection { uid: string; name: string; text: string; amen: boolean; at: Date | null }
export interface PlanProgress { uid: string; name: string; planId: string; start: string; done: number[]; at: Date | null }

/** The church's public web page (only what the pastor publishes). */
export interface PublicPage {
  enabled: boolean; name: string; city: string; about: string; address: string; mapUrl: string; phone: string;
  email: string; website: string; services: ChurchService[]; channels: SharedChannel[];
  verses: DayVerse[]; logo: string; updatedAt: Date | null;
}

export const READING_PLANS = [
  { id: 'gospels30', en: 'The Gospels in 30 days', first: 40, last: 43, days: 30 },
  { id: 'nt90', en: 'New Testament in 90 days', first: 40, last: 66, days: 90 },
  { id: 'psalms30', en: 'Psalms in 30 days', first: 19, last: 19, days: 30 },
  { id: 'proverbs31', en: 'Proverbs in 31 days', first: 20, last: 20, days: 31 },
  { id: 'acts28', en: 'Acts in 28 days', first: 44, last: 44, days: 28 },
  { id: 'bible365', en: 'Whole Bible in a year', first: 1, last: 66, days: 365 },
];
