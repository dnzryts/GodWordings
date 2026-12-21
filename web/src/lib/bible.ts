// The Bible text the phone app ships with, served from data/ (one file per book: chapters → verses).

export interface Book { n: number; en: string; ta: string; t: 'OT' | 'NT'; ch: number }
export const TRANSLATIONS = [
  { id: 'kjv', label: 'KJV', name: 'King James Version', lang: 'en' },
  { id: 'tauv', label: 'தமிழ் UV', name: 'Tamil Union Version', lang: 'ta' },
  { id: 'tairv', label: 'தமிழ் IRV', name: 'Tamil IRV (CC BY-SA)', lang: 'ta' },
] as const;
export type TranslationId = (typeof TRANSLATIONS)[number]['id'];

let booksCache: Promise<Book[]> | null = null;
export const books = () => (booksCache ??= fetch('data/bible/books.json').then((r) => r.json()));

const bookCache = new Map<string, Promise<string[][]>>();
export function bookText(t: TranslationId, n: number): Promise<string[][]> {
  const key = `${t}/${n}`;
  if (!bookCache.has(key)) {
    bookCache.set(key, fetch(`data/bible/${t}/${String(n).padStart(2, '0')}.json`).then((r) => {
      if (!r.ok) throw new Error('Could not load this book');
      return r.json();
    }));
  }
  return bookCache.get(key)!;
}
export async function chapter(t: TranslationId, n: number, c: number): Promise<string[]> {
  return (await bookText(t, n))[c - 1] ?? [];
}

/** Verse of the day: the same list and choice (day of the year) as the phone app. */
export interface DailyVerse { book: number; chapter: number; v1: number; v2: number; topic: string; ref: { en: string; ta: string }; text: { en: string; ta: string } }
let dailyCache: Promise<[number, number, number, number, string][]> | null = null;
export async function dailyVerse(date = new Date()): Promise<DailyVerse> {
  const refs = await (dailyCache ??= fetch('data/daily_verses.json').then((r) => r.json()));
  const start = new Date(date.getFullYear(), 0, 0);
  const dayOfYear = Math.floor((date.getTime() - start.getTime()) / 86400000);
  const [book, ch, v1, v2, topic] = refs[(dayOfYear - 1) % refs.length];
  const bs = await books();
  const b = bs[book - 1];
  const pick = async (t: TranslationId) => {
    const c = await chapter(t, book, ch);
    return c.slice(v1 - 1, v2).filter(Boolean).join(' ');
  };
  const span = `${ch}:${v1}${v2 > v1 ? `-${v2}` : ''}`;
  return {
    book, chapter: ch, v1, v2, topic,
    ref: { en: `${b.en} ${span}`, ta: `${b.ta} ${span}` },
    text: { en: await pick('kjv'), ta: await pick('tauv').catch(() => pick('tairv')) },
  };
}

export const TOPICS: Record<string, { en: string; ta: string }> = {
  love: { en: 'Love', ta: 'அன்பு' }, faith: { en: 'Faith', ta: 'விசுவாசம்' }, hope: { en: 'Hope', ta: 'நம்பிக்கை' },
  peace: { en: 'Peace', ta: 'சமாதானம்' }, strength: { en: 'Strength', ta: 'பெலன்' }, guidance: { en: 'Guidance', ta: 'வழிநடத்துதல்' },
  comfort: { en: 'Comfort', ta: 'ஆறுதல்' }, praise: { en: 'Praise', ta: 'துதி' },
};
