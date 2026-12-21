import { useEffect, useRef, useState } from 'react';
import { deleteMessage, messages, uid } from '../lib/church';
import type { Message } from '../lib/types';
import { useAction, useLoad } from '../lib/use';
import { ago } from '../lib/util';
import { ErrorBox, Spinner } from './kit';

/** A conversation (group chat, private chat or replies to a prayer request), refreshed every 15 s. */
export function ChatBox({ parent, coll = 'messages', onSend, canDelete, placeholder = 'Write a message…' }: {
  parent: string; coll?: string; onSend: (text: string) => Promise<unknown>; canDelete?: boolean; placeholder?: string;
}) {
  const { data, error, reload } = useLoad(() => messages(parent, coll), [parent, coll]);
  const [text, setText] = useState('');
  const act = useAction();
  const end = useRef<HTMLDivElement>(null);
  useEffect(() => { const t = setInterval(reload, 15000); return () => clearInterval(t); }, [reload]);
  useEffect(() => { end.current?.scrollIntoView({ block: 'end' }); }, [data?.length]);
  const submit = async () => {
    if (!text.trim()) return;
    if (await act.run(() => onSend(text))) { setText(''); reload(); }
  };
  return (
    <div className="col">
      <ErrorBox error={error || act.error} />
      {!data ? <Spinner /> : (
        <div className="chat">
          {data.length === 0 && <p className="faint" style={{ textAlign: 'center', padding: 20 }}>No messages yet.</p>}
          {data.map((m: Message) => (
            <div key={m.id} className={`bubble ${m.uid === uid() ? 'me' : ''}`}>
              {m.uid !== uid() && <div className="who">{m.name}</div>}
              <div className={`pre ${m.locked ? 'lock' : ''}`}>{m.locked ? '🔒 Encrypted — open it in the phone app' : m.text}</div>
              <div className="when row">
                {ago(m.createdAt)}
                {(canDelete || m.uid === uid()) && (
                  <button className="btn plain small" style={{ padding: '0 6px', fontSize: 11 }}
                    onClick={() => confirm('Delete this message?') && act.run(() => deleteMessage(`${parent}/${coll}/${m.id}`)).then(reload)}>Delete</button>
                )}
              </div>
            </div>
          ))}
          <div ref={end} />
        </div>
      )}
      <div className="row">
        <textarea className="input grow" style={{ minHeight: 48 }} rows={2} value={text} placeholder={placeholder}
          onChange={(e) => setText(e.target.value)} onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); submit(); } }} />
        <button className="btn" disabled={act.busy || !text.trim()} onClick={submit}>Send</button>
      </div>
    </div>
  );
}
