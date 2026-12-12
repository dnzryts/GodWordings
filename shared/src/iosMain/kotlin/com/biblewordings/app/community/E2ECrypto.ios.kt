package com.biblewordings.app.community

/** iPhone encryption arrives with the iPhone release; until then iPhone users send normally. */
actual object E2ECrypto {
    actual val supported: Boolean = false
    actual fun newKeyPair(): Pair<String, String> = error("Not supported on iPhone yet")
    actual fun encrypt(text: String, recipients: Map<String, String>): Sealed = error("Not supported on iPhone yet")
    actual fun decrypt(sealed: Sealed, uid: String, privateKey: String): String? = null
}
