import { useEffect, useState } from 'react';
import { deleteMedia, media, publicPage, publishPublicPage, saveChurchSettings, saveMedia } from '../../lib/church';
import { books, chapter, TRANSLATIONS, type Book, type TranslationId } from '../../lib/bible';
import { coverJpeg, dataUrl, fitPng, smallPngFromBase64 } from '../../lib/image';
import { READING_PLANS, type ChurchInfo, type ChurchService, type DayVerse } from '../../lib/types';
import { useAction, useLoad } from '../../lib/use';
import { channelUrl, isoDate, time12, WEEKDAYS } from '../../lib/util';
import { useChurch } from '../../ui/church';
import { Empty, ErrorBox, Field, Modal, PageHead, Tabs } from '../../ui/kit';
import { serviceWhen } from '../public/ChurchPage';

type Tab = 'details' | 'services' | 'verse' | 'plan' | 'pictures' | 'sermons' | 'public';

/** Church settings: everything here reaches every member's phone when saved. */
export default function Settings() {
  const { church, me, reload } = useChurch();
  const [tab, setTab] = useState<Tab>('details');
  const [name, setName] = useState(church.name);
  const [city, setCity] = useState(church.city);
  const [info, setInfo] = useState<ChurchInfo>(church.info);
  const [saved, setSaved] = useState(false);
  const act = useAction();
  const pastor = me.role === 'pastor';
  const dirty = name !== church.name || city !== church.city || JSON.stringify(info) !== JSON.stringify(church.info);
  const set = (p: Partial<ChurchInfo>) => { setInfo({ ...info, ...p }); setSaved(false); };
  const save = (next = info) => act.run(async () => { await saveChurchSettings(church.id, name, city, next); setSaved(true); reload(); });

  return (
    <>
      <PageHead title="Church settings" sub="Saved settings reach every member's phone automatically.">
        {saved && !dirty && <span className="badge green">✓ Saved and sent to members</span>}
        {pastor && <button className="btn gold" disabled={act.busy || !dirty || !name.trim()} onClick={() => save()}>Save changes</button>}
      </PageHead>
      {!pastor && <div className="note" style={{ marginBottom: 14 }}>Only the pastor can change church settings. You can look around.</div>}
      <ErrorBox error={act.error} />
      <Tabs value={tab} onChange={setTab} items={[
        ['details', '⛪ Details'], ['services', '🕊️ Service times'], ['verse', '🌅 Verse of the day'], ['plan', '📚 Reading plan'],
        ['pictures', '🖼️ Logo & verse cards'], ['sermons', '▶️ Sermons'], ['public', '🌐 Public page'],
      ]} />
      <fieldset disabled={!pastor} style={{ border: 'none', padding: 0, margin: 0 }}>
        {tab === 'details' && (
          <div className="card col" style={{ maxWidth: 820 }}>
            <div className="grid two">
              <Field label="Church name"><input className="input" value={name} onChange={(e) => { setName(e.target.value); setSaved(false); }} /></Field>
              <Field label="City"><input className="input" value={city} onChange={(e) => { setCity(e.target.value); setSaved(false); }} /></Field>
            </div>
            <Field label="About the church"><textarea className="input" rows={4} value={info.about} onChange={(e) => set({ about: e.target.value })} /></Field>
            <Field label="Address"><textarea className="input" rows={2} value={info.address} onChange={(e) => set({ address: e.target.value })} /></Field>
            <div className="grid two">
              <Field label="Map link" hint="Google Maps share link"><input className="input" value={info.mapUrl} onChange={(e) => set({ mapUrl: e.target.value })} /></Field>
              <Field label="Phone"><input className="input" value={info.phone} onChange={(e) => set({ phone: e.target.value })} /></Field>
              <Field label="Email"><input className="input" value={info.email} onChange={(e) => set({ email: e.target.value })} /></Field>
              <Field label="Website"><input className="input" value={info.website} onChange={(e) => set({ website: e.target.value })} /></Field>
            </div>
            <div className="row"><span className="faint">Join code:</span><strong style={{ letterSpacing: '.15em' }}>{church.code}</strong></div>
          </div>
        )}
        {tab === 'services' && <Services services={info.services} onChange={(services) => set({ services })} />}
        {tab === 'verse' && <VerseSchedule time={info.verseTime} verses={info.verses} onChange={(verseTime, verses) => set({ verseTime, verses })} />}
        {tab === 'plan' && (
          <div className="card col" style={{ maxWidth: 720 }}>
            <p className="muted">The whole church reads together. Members see today's chapters and mark them read; you see how many are reading.</p>
            <div className="col" style={{ gap: 8 }}>
              <label className="check"><input type="radio" checked={!info.planId} onChange={() => set({ planId: '', planStart: '' })} /> No reading plan</label>
              {READING_PLANS.map((p) => (
                <label key={p.id} className="check"><input type="radio" checked={info.planId === p.id} onChange={() => set({ planId: p.id, planStart: info.planStart || isoDate() })} /> {p.en}</label>
              ))}
            </div>
            {info.planId && <Field label="First day"><input className="input" type="date" style={{ width: 200 }} value={info.planStart} onChange={(e) => set({ planStart: e.target.value })} /></Field>}
          </div>
        )}
        {tab === 'pictures' && <Pictures info={info} onChange={(p) => { const next = { ...info, ...p }; setInfo(next); save(next); }} />}
        {tab === 'sermons' && <Sermons info={info} onChange={(channels) => set({ channels })} />}
      </fieldset>
      {tab === 'public' && <PublicTab pastor={pastor} />}
    </>
  );
}

// ------------------------------------------------------------------ service times

function Services({ services, onChange }: { services: ChurchService[]; onChange: (s: ChurchService[]) => void }) {
  const [edit, setEdit] = useState<ChurchService | null>(null);
  const blank = (): ChurchService => ({ id: Date.now(), title: 'Sunday Service', days: [7], date: '', time: '09:00', address: '', map: '', remind: 30 });
  return (
    <div className="card col" style={{ maxWidth: 820 }}>
      <p className="muted">Members get these in their app with a reminder before each service.</p>
      {services.length === 0 && <Empty icon="🕊️" title="No service times yet" />}
      {services.map((s) => (
        <div key={s.id} className="row" style={{ padding: '8px 0', borderBottom: '1px solid var(--line)' }}>
          <div className="grow"><strong>{s.title || 'Service'}</strong><div className="faint">{serviceWhen(s)}{s.remind >= 0 && ` · reminder ${s.remind} min before`}</div></div>
          <button className="btn plain small" onClick={() => setEdit(s)}>Edit</button>
          <button className="btn danger small" onClick={() => onChange(services.filter((x) => x.id !== s.id))}>Remove</button>
        </div>
      ))}
      <div><button className="btn ghost" onClick={() => setEdit(blank())}>＋ Add a service</button></div>
      {edit && (
        <Modal title="Service time" onClose={() => setEdit(null)} actions={<>
          <button className="btn plain" onClick={() => setEdit(null)}>Cancel</button>
          <button className="btn" disabled={!edit.title.trim() || (!edit.date && edit.days.length === 0)} onClick={() => {
            onChange(services.some((x) => x.id === edit.id) ? services.map((x) => (x.id === edit.id ? edit : x)) : [...services, edit]);
            setEdit(null);
          }}>Done</button>
        </>}>
          <Field label="Name"><input className="input" value={edit.title} onChange={(e) => setEdit({ ...edit, title: e.target.value })} /></Field>
          <div className="row">
            <label className="check"><input type="radio" checked={!edit.date} onChange={() => setEdit({ ...edit, date: '' })} /> Every week</label>
            <label className="check"><input type="radio" checked={!!edit.date} onChange={() => setEdit({ ...edit, date: isoDate() })} /> One date</label>
          </div>
          {edit.date ? <Field label="Date"><input className="input" type="date" value={edit.date} onChange={(e) => setEdit({ ...edit, date: e.target.value })} /></Field> : (
            <div className="row wrap">{WEEKDAYS.map((d, i) => (
              <button key={d} type="button" className={`chip ${edit.days.includes(i + 1) ? 'on' : ''}`}
                onClick={() => setEdit({ ...edit, days: edit.days.includes(i + 1) ? edit.days.filter((x) => x !== i + 1) : [...edit.days, i + 1].sort() })}>{d}</button>
            ))}</div>
          )}
          <div className="row">
            <Field label="Time"><input className="input" type="time" value={edit.time} onChange={(e) => setEdit({ ...edit, time: e.target.value })} /></Field>
            <div className="grow"><Field label="Reminder">
              <select className="input" value={edit.remind} onChange={(e) => setEdit({ ...edit, remind: +e.target.value })}>
                <option value={-1}>No reminder</option><option value={0}>At the start</option>
                {[15, 30, 60, 120].map((m) => <option key={m} value={m}>{m} minutes before</option>)}
              </select>
            </Field></div>
          </div>
          <Field label="Place (if different from the church address)"><input className="input" value={edit.address ?? ''} onChange={(e) => setEdit({ ...edit, address: e.target.value })} /></Field>
        </Modal>
      )}
    </div>
  );
}

// ------------------------------------------------------------------ verse of the day

function VerseSchedule({ time, verses, onChange }: { time: string; verses: DayVerse[]; onChange: (t: string, v: DayVerse[]) => void }) {
  const [adding, setAdding] = useState(false);
  const today = isoDate();
  const upcoming = [...verses].filter((v) => v.date >= today).sort((a, b) => a.date.localeCompare(b.date));
  return (
    <div className="card col" style={{ maxWidth: 860 }}>
      <p className="muted">Your verse reaches every member's phone at the time you choose. On days without one, members get the app's own verse of the day.</p>
      <Field label="Send at"><input className="input" type="time" style={{ width: 160 }} value={time} onChange={(e) => onChange(e.target.value, verses)} /></Field>
      <div className="divider" />
      <div className="row between"><h3>Scheduled verses</h3><button className="btn ghost small" onClick={() => setAdding(true)}>＋ Add a verse</button></div>
      {upcoming.length === 0 && <p className="faint">No verses scheduled.</p>}
      {upcoming.map((v) => (
        <div key={v.date} className="row" style={{ alignItems: 'flex-start', padding: '8px 0', borderBottom: '1px solid var(--line)' }}>
          <span className="badge blue" style={{ whiteSpace: 'nowrap' }}>{v.date === today ? 'Today' : new Date(v.date + 'T00:00').toLocaleDateString(undefined, { weekday: 'short', day: 'numeric', month: 'short' })}</span>
          <div className="grow"><strong>{v.ref}</strong><p className="muted">{v.text}</p></div>
          <button className="btn danger small" onClick={() => onChange(time, verses.filter((x) => x.date !== v.date))}>Remove</button>
        </div>
      ))}
      {time && <p className="faint">Members get it at {time12(time)}.</p>}
      {adding && <VersePicker taken={verses.map((v) => v.date)} onClose={() => setAdding(false)}
        onPick={(v) => { onChange(time || '06:30', [...verses.filter((x) => x.date !== v.date), v]); setAdding(false); }} />}
    </div>
  );
}

function VersePicker({ taken, onPick, onClose }: { taken: string[]; onPick: (v: DayVerse) => void; onClose: () => void }) {
  const [all, setAll] = useState<Book[]>([]);
  const firstFree = (() => { const d = new Date(); while (taken.includes(isoDate(d))) d.setDate(d.getDate() + 1); return isoDate(d); })();
  const [date, setDate] = useState(firstFree);
  const [tr, setTr] = useState<TranslationId>('kjv');
  const [book, setBook] = useState(19);
  const [ch, setCh] = useState(23);
  const [v1, setV1] = useState(1);
  const [v2, setV2] = useState(1);
  const [text, setText] = useState('');
  const [verses, setVerses] = useState<string[]>([]);
  useEffect(() => { books().then(setAll); }, []);
  useEffect(() => { chapter(tr, book, ch).then(setVerses).catch(() => setVerses([])); }, [tr, book, ch]);
  useEffect(() => { setText(verses.slice(v1 - 1, Math.max(v1, v2)).filter(Boolean).join(' ')); }, [verses, v1, v2]);
  const b = all[book - 1];
  const ta = tr !== 'kjv';
  const ref = b ? `${ta ? b.ta : b.en} ${ch}:${v1}${v2 > v1 ? `-${v2}` : ''}` : '';
  return (
    <Modal title="Add a verse of the day" onClose={onClose} actions={<>
      <button className="btn plain" onClick={onClose}>Cancel</button>
      <button className="btn" disabled={!text.trim() || !date} onClick={() => onPick({ date, ref, text: text.trim() })}>Schedule</button>
    </>}>
      <div className="row">
        <Field label="Date"><input className="input" type="date" value={date} onChange={(e) => setDate(e.target.value)} /></Field>
        <div className="grow"><Field label="Bible">
          <select className="input" value={tr} onChange={(e) => setTr(e.target.value as TranslationId)}>{TRANSLATIONS.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}</select>
        </Field></div>
      </div>
      <div className="row">
        <div className="grow"><Field label="Book"><select className="input" value={book} onChange={(e) => { setBook(+e.target.value); setCh(1); setV1(1); setV2(1); }}>
          {all.map((x) => <option key={x.n} value={x.n}>{ta ? x.ta : x.en}</option>)}</select></Field></div>
        <Field label="Chapter"><select className="input" value={ch} onChange={(e) => { setCh(+e.target.value); setV1(1); setV2(1); }}>
          {Array.from({ length: b?.ch ?? 1 }, (_, i) => <option key={i} value={i + 1}>{i + 1}</option>)}</select></Field>
        <Field label="Verse"><select className="input" value={v1} onChange={(e) => { setV1(+e.target.value); setV2(+e.target.value); }}>
          {verses.map((_, i) => <option key={i} value={i + 1}>{i + 1}</option>)}</select></Field>
        <Field label="to"><select className="input" value={v2} onChange={(e) => setV2(+e.target.value)}>
          {verses.map((_, i) => i + 1 >= v1 && i + 1 <= v1 + 6 && <option key={i} value={i + 1}>{i + 1}</option>)}</select></Field>
      </div>
      <Field label={`Text · ${ref}`} hint="You can edit the wording."><textarea className="input" rows={4} value={text} onChange={(e) => setText(e.target.value)} /></Field>
      {taken.includes(date) && <div className="note">This replaces the verse already set for that day.</div>}
    </Modal>
  );
}

// ------------------------------------------------------------------ logo and verse-card pictures

function Picture({ cid, id, version, height = 120 }: { cid: string; id: string; version: number; height?: number }) {
  const { data } = useLoad(() => (version || id.startsWith('bg_') ? media(cid, id) : Promise.resolve(null)), [cid, id, version]);
  return data ? <img src={dataUrl(data)} alt="" style={{ height, maxWidth: '100%', objectFit: 'contain', borderRadius: 12, background: 'repeating-conic-gradient(#f3efe6 0 25%, #fff 0 50%) 0 0/16px 16px' }} />
    : <div style={{ height, width: height, borderRadius: 12, background: 'var(--soft)', display: 'flex', alignItems: 'center', justifyContent: 'center', color: 'var(--ink-3)' }}>None</div>;
}

function Pictures({ info, onChange }: { info: ChurchInfo; onChange: (p: Partial<ChurchInfo>) => void }) {
  const { church } = useChurch();
  const act = useAction();
  const pick = (accept: string, f: (file: File) => Promise<void>) => {
    const input = document.createElement('input');
    input.type = 'file'; input.accept = accept;
    input.onchange = () => { const file = input.files?.[0]; if (file) act.run(() => f(file)); };
    input.click();
  };
  const c = info.card;
  const setCard = (p: Partial<typeof c>) => onChange({ card: { ...c, ...p } });
  const choice = (label: string, value: string, opts: [string, string][], key: keyof typeof c) => (
    <Field label={label}><div className="row wrap">{opts.map(([k, l]) => <button key={k} type="button" className={`chip ${value === k ? 'on' : ''}`} onClick={() => setCard({ [key]: k } as Partial<typeof c>)}>{l}</button>)}</div></Field>
  );
  return (
    <div className="col" style={{ maxWidth: 900 }}>
      <ErrorBox error={act.error} />
      {act.busy && <div className="note">Uploading…</div>}
      <div className="grid two">
        <div className="card col">
          <h3>Church logo</h3>
          <p className="faint">Shown in the app, on verse cards and on the public page. A PNG with a see-through background looks best.</p>
          <Picture cid={church.id} id="logo" version={info.logoAt} />
          <div className="row">
            <button className="btn ghost small" onClick={() => pick('image/*', async (f) => { await saveMedia(church.id, 'logo', 'logo', await fitPng(f, 720)); onChange({ logoAt: Date.now() }); })}>Upload logo</button>
            {info.logoAt > 0 && <button className="btn danger small" onClick={() => act.run(async () => { await deleteMedia(church.id, 'logo'); onChange({ logoAt: 0 }); })}>Remove</button>}
          </div>
        </div>
        <div className="card col">
          <h3>Pastor's photo</h3>
          <p className="faint">A small portrait on verse cards. To cut out the background automatically, upload it from the phone app; here, use a PNG that's already cut out.</p>
          <Picture cid={church.id} id="pastor" version={info.pastorAt} />
          <div className="row">
            <button className="btn ghost small" onClick={() => pick('image/*', async (f) => { await saveMedia(church.id, 'pastor', 'pastor', await fitPng(f, 1000)); onChange({ pastorAt: Date.now() }); })}>Upload photo</button>
            {info.pastorAt > 0 && <button className="btn danger small" onClick={() => act.run(async () => { await deleteMedia(church.id, 'pastor'); onChange({ pastorAt: 0 }); })}>Remove</button>}
          </div>
        </div>
      </div>
      <div className="card col">
        <div className="row between"><h3>Verse card backgrounds</h3>
          <button className="btn ghost small" disabled={info.backgrounds.length >= 12} onClick={() => pick('image/*', async (f) => {
            const id = 'bg_' + Array.from({ length: 10 }, () => 'abcdefghijkmnpqrstuvwxyz23456789'[Math.floor(Math.random() * 32)]).join('');
            await saveMedia(church.id, id, 'background', await coverJpeg(f));
            onChange({ backgrounds: [...info.backgrounds, id] });
          })}>＋ Add a picture</button></div>
        <p className="faint">Members can share the daily verse over these pictures (up to 12).</p>
        <div className="row wrap">{info.backgrounds.map((id) => (
          <div key={id} className="col" style={{ gap: 6, alignItems: 'center' }}>
            <Picture cid={church.id} id={id} version={0} height={150} />
            <button className="btn danger small" onClick={() => act.run(async () => { await deleteMedia(church.id, id); onChange({ backgrounds: info.backgrounds.filter((x) => x !== id) }); })}>Remove</button>
          </div>
        ))}{info.backgrounds.length === 0 && <p className="faint">No pictures yet.</p>}</div>
      </div>
      <div className="card col">
        <h3>Verse card design</h3>
        <div className="grid two">
          {choice('Logo', c.logo, [['top', 'Top'], ['bottom', 'Bottom']], 'logo')}
          {choice("Pastor's photo", c.photo, [['left', 'Left'], ['right', 'Right'], ['none', 'Hidden']], 'photo')}
          {choice('Photo style', c.frame, [['circle', 'Circle'], ['fade', 'Soft edges'], ['cutout', 'Cut-out']], 'frame')}
          {choice('Text colour', c.ink, [['gold', 'Gold'], ['white', 'White'], ['auto', 'Automatic']], 'ink')}
          {choice('Lettering', c.lettering, [['elegant', 'Elegant'], ['script', 'Handwritten'], ['classic', 'Classic']], 'lettering')}
          <Field label="Bold letters"><label className="check"><input type="checkbox" checked={c.bold} onChange={(e) => setCard({ bold: e.target.checked })} /> Bold verse text</label></Field>
        </div>
        <p className="faint">Picture and design changes are saved straight away.</p>
      </div>
    </div>
  );
}

// ------------------------------------------------------------------ sermons (YouTube)

function Sermons({ info, onChange }: { info: ChurchInfo; onChange: (c: ChurchInfo['channels']) => void }) {
  const [url, setUrl] = useState('');
  const [title, setTitle] = useState('');
  const [err, setErr] = useState<string | null>(null);
  const add = () => {
    const ch = url.match(/\/channel\/(UC[\w-]{22})/)?.[1] ?? url.match(/^(UC[\w-]{22})$/)?.[1];
    const pl = url.match(/[?&]list=([\w-]{10,})/)?.[1];
    const key = ch ? `c:${ch}` : pl ? `p:${pl}` : '';
    if (!key) { setErr('Paste a channel link like youtube.com/channel/UC… or a playlist link. For an @handle, add it from the phone app.'); return; }
    if (info.channels.some((c) => c.key === key)) { setErr('Already added.'); return; }
    onChange([...info.channels, { key, title: title.trim() || (pl ? 'Playlist' : 'YouTube channel'), url: url.trim() }]);
    setUrl(''); setTitle(''); setErr(null);
  };
  return (
    <div className="card col" style={{ maxWidth: 820 }}>
      <p className="muted">Sermons from these YouTube channels and playlists show in every member's app.</p>
      {info.channels.map((c) => (
        <div key={c.key} className="row" style={{ padding: '6px 0', borderBottom: '1px solid var(--line)' }}>
          <span>▶️</span><a className="grow" href={channelUrl(c)} target="_blank" rel="noreferrer">{c.title || c.key}</a>
          <button className="btn danger small" onClick={() => onChange(info.channels.filter((x) => x.key !== c.key))}>Remove</button>
        </div>
      ))}
      <div className="row wrap">
        <input className="input grow" style={{ minWidth: 260 }} placeholder="https://www.youtube.com/channel/UC… or playlist link" value={url} onChange={(e) => setUrl(e.target.value)} />
        <input className="input" style={{ width: 200 }} placeholder="Name" value={title} onChange={(e) => setTitle(e.target.value)} />
        <button className="btn ghost" disabled={!url.trim()} onClick={add}>Add</button>
      </div>
      <ErrorBox error={err} />
    </div>
  );
}

// ------------------------------------------------------------------ public page

function PublicTab({ pastor }: { pastor: boolean }) {
  const { church } = useChurch();
  const page = useLoad(() => publicPage(church.id), [church.id]);
  const act = useAction();
  const link = `${location.origin}${location.pathname}#/c/${church.id}`;
  const publish = (enabled: boolean) => act.run(async () => {
    let logo = '';
    if (enabled && church.info.logoAt) { const b = await media(church.id, 'logo'); if (b) logo = await smallPngFromBase64(b); }
    await publishPublicPage(church, enabled, logo);
    page.reload();
  });
  const on = !!page.data?.enabled;
  return (
    <div className="card col" style={{ maxWidth: 820 }}>
      <p className="muted">A page anyone can open — no sign-in — with your church's details, service times and verse of the day. It never shows members, the join code or anything private.</p>
      <div className="row">{on ? <span className="badge green">Published</span> : <span className="badge">Not published</span>}
        {page.data?.updatedAt && <span className="faint">Last updated {page.data.updatedAt.toLocaleString()}</span>}</div>
      {on && <div className="row wrap"><input className="input grow" readOnly value={link} onFocus={(e) => e.target.select()} />
        <button className="btn ghost small" onClick={() => navigator.clipboard?.writeText(link)}>Copy link</button>
        <a className="btn ghost small" href={link} target="_blank" rel="noreferrer">Open</a></div>}
      <ErrorBox error={act.error} />
      {pastor && <div className="row">
        <button className="btn gold" disabled={act.busy} onClick={() => publish(true)}>{on ? 'Update with the latest settings' : 'Publish the page'}</button>
        {on && <button className="btn danger" disabled={act.busy} onClick={() => publish(false)}>Unpublish</button>}
      </div>}
      <p className="faint">Save your settings first; the page shows what was saved. Update it after changing service times or scheduling verses.</p>
    </div>
  );
}
