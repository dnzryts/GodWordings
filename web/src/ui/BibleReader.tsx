import { useEffect, useState } from 'react';
import { books, chapter, TRANSLATIONS, type Book, type TranslationId } from '../lib/bible';
import { Spinner } from './kit';

const load = <T,>(k: string, d: T): T => { try { const v = localStorage.getItem(k); return v ? JSON.parse(v) : d; } catch { return d; } };
const save = (k: string, v: unknown) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* private mode */ } };

/** The Bible in English and Tamil, with an optional second translation underneath each verse. */
export function BibleReader({ start }: { start?: { book: number; chapter: number } }) {
  const [all, setAll] = useState<Book[] | null>(null);
  const [tr, setTr] = useState<TranslationId>(load('bw.tr', 'kjv'));
  const [second, setSecond] = useState<TranslationId | ''>(load('bw.tr2', ''));
  const [pos, setPos] = useState(start ?? load('bw.pos', { book: 43, chapter: 1 }));
  const [verses, setVerses] = useState<string[] | null>(null);
  const [verses2, setVerses2] = useState<string[] | null>(null);
  const [size, setSize] = useState<number>(load('bw.size', 18));

  useEffect(() => { books().then(setAll); }, []);
  useEffect(() => {
    save('bw.pos', pos); save('bw.tr', tr); save('bw.tr2', second); save('bw.size', size);
    setVerses(null);
    chapter(tr, pos.book, pos.chapter).then(setVerses).catch(() => setVerses([]));
    if (second) chapter(second, pos.book, pos.chapter).then(setVerses2).catch(() => setVerses2(null)); else setVerses2(null);
    window.scrollTo({ top: 0 });
  }, [tr, second, pos.book, pos.chapter, size]);

  if (!all) return <Spinner />;
  const b = all[pos.book - 1];
  const ta = TRANSLATIONS.find((t) => t.id === tr)?.lang === 'ta';
  const go = (d: number) => {
    let { book, chapter: c } = pos;
    c += d;
    if (c < 1) { if (book === 1) return; book -= 1; c = all[book - 1].ch; }
    if (c > all[book - 1].ch) { if (book === 66) return; book += 1; c = 1; }
    setPos({ book, chapter: c });
  };
  return (
    <div>
      <div className="card tight row wrap" style={{ position: 'sticky', top: 8, zIndex: 5, marginBottom: 20 }}>
        <select className="input" style={{ width: 'auto' }} value={pos.book} onChange={(e) => setPos({ book: +e.target.value, chapter: 1 })}>
          <optgroup label="Old Testament">{all.filter((x) => x.t === 'OT').map((x) => <option key={x.n} value={x.n}>{ta ? x.ta : x.en}</option>)}</optgroup>
          <optgroup label="New Testament">{all.filter((x) => x.t === 'NT').map((x) => <option key={x.n} value={x.n}>{ta ? x.ta : x.en}</option>)}</optgroup>
        </select>
        <select className="input" style={{ width: 'auto' }} value={pos.chapter} onChange={(e) => setPos({ ...pos, chapter: +e.target.value })}>
          {Array.from({ length: b.ch }, (_, i) => <option key={i} value={i + 1}>{i + 1}</option>)}
        </select>
        <select className="input" style={{ width: 'auto' }} value={tr} onChange={(e) => setTr(e.target.value as TranslationId)}>
          {TRANSLATIONS.map((t) => <option key={t.id} value={t.id}>{t.label}</option>)}
        </select>
        <select className="input" style={{ width: 'auto' }} value={second} onChange={(e) => setSecond(e.target.value as TranslationId | '')}>
          <option value="">No second version</option>
          {TRANSLATIONS.filter((t) => t.id !== tr).map((t) => <option key={t.id} value={t.id}>+ {t.label}</option>)}
        </select>
        <div className="grow" />
        <button className="btn plain small" onClick={() => setSize(Math.max(14, size - 1))} title="Smaller text">A−</button>
        <button className="btn plain small" onClick={() => setSize(Math.min(26, size + 1))} title="Larger text">A+</button>
        <button className="btn ghost small" onClick={() => go(-1)}>‹ Prev</button>
        <button className="btn ghost small" onClick={() => go(1)}>Next ›</button>
      </div>
      <div className="reader">
        <div className="ch-title"><div className="book">{ta ? b.ta : b.en}</div><div className="num">{pos.chapter}</div></div>
        {!verses ? <Spinner /> : verses.map((v, i) => v && (
          <p key={i} className={`v ${ta ? 'ta' : ''}`} style={{ fontSize: size }}>
            <sup>{i + 1}</sup>{v}
            {verses2?.[i] && <span className="second">{verses2[i]}</span>}
          </p>
        ))}
        <div className="row between" style={{ marginTop: 30 }}>
          <button className="btn ghost" onClick={() => go(-1)}>‹ Previous chapter</button>
          <button className="btn ghost" onClick={() => go(1)}>Next chapter ›</button>
        </div>
      </div>
    </div>
  );
}
