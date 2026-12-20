package com.biblewordings.app.community

/** Private (encrypted) chats stay on the phone app for now; the web shows normal messages. */
actual object E2ECrypto {
    actual val supported: Boolean = false
    actual fun newKeyPair(): Pair<String, String> = throw UnsupportedOperationException("Encryption is available in the phone app")
    actual fun encrypt(text: String, recipients: Map<String, String>): Sealed = throw UnsupportedOperationException("Encryption is available in the phone app")
    actual fun decrypt(sealed: Sealed, uid: String, privateKey: String): String? = null
}
