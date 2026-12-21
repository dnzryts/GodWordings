package com.biblewordings.web

// Small bridges to the browser. Bytes cross as base64 text.

internal fun jsOpen(url: String): Unit = js("window.open(url, '_blank', 'noopener')")

internal fun jsToast(message: String): Unit = js("""{
    let box = document.getElementById('bw-toast');
    if (!box) {
        box = document.createElement('div'); box.id = 'bw-toast';
        box.style.cssText = 'position:fixed;left:50%;bottom:96px;transform:translateX(-50%);max-width:80vw;background:rgba(30,30,30,.92);color:#fff;padding:10px 16px;border-radius:20px;font:14px system-ui,sans-serif;z-index:9999;transition:opacity .3s;pointer-events:none;text-align:center';
        document.body.appendChild(box);
    }
    box.textContent = message; box.style.opacity = '1';
    clearTimeout(window.__bwToast); window.__bwToast = setTimeout(() => box.style.opacity = '0', 2600);
}""")

internal fun jsShareText(text: String): Boolean = js("""{
    if (navigator.share) { navigator.share({ text: text }).catch(() => {}); return true; }
    if (navigator.clipboard) navigator.clipboard.writeText(text);
    return false;
}""")

/** Shares a file with the phone/computer share sheet when the browser can, else downloads it. */
internal fun jsShareFile(b64: String, name: String, mime: String, text: String?): Unit = js("""{
    const bin = atob(b64); const arr = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) arr[i] = bin.charCodeAt(i);
    const file = new File([arr], name, { type: mime });
    const data = { files: [file] }; if (text) data.text = text;
    if (navigator.canShare && navigator.canShare(data)) { navigator.share(data).catch(() => {}); return; }
    const a = document.createElement('a'); a.href = URL.createObjectURL(file); a.download = name;
    document.body.appendChild(a); a.click(); a.remove();
    if (text && navigator.clipboard) navigator.clipboard.writeText(text);
}""")

internal fun jsDownload(b64: String, name: String, mime: String): Unit = js("""{
    const bin = atob(b64); const arr = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) arr[i] = bin.charCodeAt(i);
    const a = document.createElement('a'); a.href = URL.createObjectURL(new Blob([arr], { type: mime })); a.download = name;
    document.body.appendChild(a); a.click(); a.remove();
}""")

/** Lets the person choose a file; gives its bytes as base64 (or null when cancelled). */
internal fun jsPickFile(accept: String, capture: Boolean, done: (String?) -> Unit): Unit = js("""{
    const input = document.createElement('input'); input.type = 'file'; input.accept = accept;
    if (capture) input.setAttribute('capture', 'environment');
    input.style.display = 'none'; document.body.appendChild(input);
    let picked = false;
    input.onchange = () => {
        picked = true;
        const f = input.files && input.files[0]; input.remove();
        if (!f) { done(null); return; }
        const r = new FileReader();
        r.onload = () => { const s = r.result; done(s.substring(s.indexOf(',') + 1)); };
        r.onerror = () => done(null);
        r.readAsDataURL(f);
    };
    window.addEventListener('focus', () => setTimeout(() => { if (!picked) { input.remove(); } }, 1500), { once: true });
    input.click();
}""")

internal fun jsLocation(done: (Double, Double, Boolean) -> Unit): Unit = js("""{
    if (!navigator.geolocation) { done(0, 0, false); return; }
    navigator.geolocation.getCurrentPosition(p => done(p.coords.latitude, p.coords.longitude, true), () => done(0, 0, false), { timeout: 15000 });
}""")

// ---- Read aloud (Web Speech) ----

internal fun jsSpeak(text: String, lang: String, rate: Double, pitch: Double, voice: String?, done: (Boolean) -> Unit): Unit = js("""{
    const s = window.speechSynthesis; if (!s) { done(false); return; }
    const u = new SpeechSynthesisUtterance(text);
    u.lang = lang === 'ta' ? 'ta-IN' : 'en-US'; u.rate = rate; u.pitch = pitch;
    const all = s.getVoices();
    let v = voice ? all.find(x => x.voiceURI === voice || x.name === voice) : null;
    if (!v) v = all.find(x => x.lang && x.lang.toLowerCase().startsWith(lang));
    if (lang === 'ta' && !v && all.length > 0) { done(false); return; }
    if (v) u.voice = v;
    const id = (window.__bwSpeech = (window.__bwSpeech || 0) + 1);
    u.onend = () => { if (window.__bwSpeech === id) done(true); };
    u.onerror = (e) => { if (window.__bwSpeech === id && e.error !== 'interrupted' && e.error !== 'canceled') done(false); };
    s.cancel(); s.speak(u);
}""")

internal fun jsStopSpeaking(): Unit = js("{ window.__bwSpeech = (window.__bwSpeech || 0) + 1; if (window.speechSynthesis) window.speechSynthesis.cancel(); }")

/** Voices for a language as lines of "id|region|gender|online". */
internal fun jsVoices(lang: String, done: (String) -> Unit): Unit = js("""{
    const s = window.speechSynthesis; if (!s) { done(''); return; }
    const list = () => s.getVoices().filter(v => v.lang && v.lang.toLowerCase().startsWith(lang)).map(v => {
        const n = v.name.toLowerCase();
        const g = n.includes('female') || /\b(samantha|victoria|karen|moira|tessa|zira|susan|heera|veena|neerja|pallavi|swara)\b/.test(n) ? 'f'
            : (n.includes('male') || /\b(daniel|alex|fred|david|mark|george|ravi|prabhat|valluvar)\b/.test(n) ? 'm' : '');
        const region = v.name.replace(/^(Microsoft|Google)\s*/, '') + (v.lang ? ' (' + v.lang + ')' : '');
        return [v.voiceURI, region.replace(/\|/g, ' '), g, v.localService ? '0' : '1'].join('|');
    }).join('\n');
    const now = list();
    if (now || s.getVoices().length) { done(now); return; }
    s.onvoiceschanged = () => { s.onvoiceschanged = null; done(list()); };
    setTimeout(() => done(list()), 1500);
}""")

// ---- Sounds ----

internal fun jsPlay(b64: String, mime: String, channel: String, loop: Boolean, volume: Double): Unit = js("""{
    window.__bwAudio = window.__bwAudio || {};
    const old = window.__bwAudio[channel]; if (old) { old.pause(); URL.revokeObjectURL(old.src); }
    const bin = atob(b64); const arr = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) arr[i] = bin.charCodeAt(i);
    const a = new Audio(URL.createObjectURL(new Blob([arr], { type: mime })));
    a.loop = loop; a.volume = volume; window.__bwAudio[channel] = a; a.play().catch(() => {});
}""")

internal fun jsStop(channel: String): Unit = js("""{
    const a = window.__bwAudio && window.__bwAudio[channel];
    if (a) { a.pause(); URL.revokeObjectURL(a.src); delete window.__bwAudio[channel]; }
}""")

internal fun jsWakeLock(on: Boolean): Unit = js("""{
    try {
        if (on && navigator.wakeLock) navigator.wakeLock.request('screen').then(l => window.__bwWake = l).catch(() => {});
        else if (!on && window.__bwWake) { window.__bwWake.release(); window.__bwWake = null; }
    } catch (e) {}
}""")

// ---- Google sign-in (Google Identity Services popup) ----

internal fun jsGoogleSignIn(clientId: String, done: (String?, String?) -> Unit): Unit = js("""{
    const go = () => {
        try {
            const c = google.accounts.oauth2.initTokenClient({
                client_id: clientId, scope: 'openid email profile',
                callback: (r) => { if (r && r.access_token) done(r.access_token, null); else done(null, (r && r.error) || 'Sign-in cancelled'); },
                error_callback: (e) => done(null, (e && e.type) === 'popup_closed' ? 'Sign-in cancelled' : 'Sign-in failed: ' + ((e && e.type) || 'unknown')),
            });
            c.requestAccessToken({ prompt: 'select_account' });
        } catch (e) { done(null, 'Google sign-in could not start: ' + e); }
    };
    if (window.google && google.accounts && google.accounts.oauth2) { go(); return; }
    const s = document.createElement('script'); s.src = 'https://accounts.google.com/gsi/client'; s.async = true;
    s.onload = go; s.onerror = () => done(null, 'Could not reach Google sign-in');
    document.head.appendChild(s);
}""")

internal fun jsHideLoader(): Unit = js("{ const l = document.getElementById('bw-loading'); if (l) { l.style.opacity = '0'; setTimeout(() => l.remove(), 400); } }")

internal fun jsQuery(): String = js("window.location.search")

internal fun jsDescribe(v: JsAny?): String = js("String((v && (v.stack || v.message)) || v)")

/** Downloads a file from the site (base64), or null. */
internal fun jsFetch(url: String, done: (String?) -> Unit): Unit = js("""{
    fetch(url).then(r => r.ok ? r.arrayBuffer() : null).then(buf => {
        if (!buf) { done(null); return; }
        const b = new Uint8Array(buf); let s = '';
        for (let i = 0; i < b.length; i += 0x8000) s += String.fromCharCode.apply(null, b.subarray(i, i + 0x8000));
        done(btoa(s));
    }).catch(() => done(null));
}""")
