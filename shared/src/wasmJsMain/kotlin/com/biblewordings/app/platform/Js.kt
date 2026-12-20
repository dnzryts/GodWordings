package com.biblewordings.app.platform

// Browser local storage, used for the web app's files and settings.

internal fun lsGet(key: String): String? = js("localStorage.getItem(key)")

internal fun lsSet(key: String, value: String): Boolean = js("""{
    try { localStorage.setItem(key, value); return true; } catch (e) { return false; }
}""")

internal fun lsRemove(key: String): Unit = js("localStorage.removeItem(key)")

internal fun lsKeys(prefix: String): String = js("""{
    const out = [];
    for (let i = 0; i < localStorage.length; i++) { const k = localStorage.key(i); if (k && k.startsWith(prefix)) out.push(k); }
    return out.join("\n");
}""")

