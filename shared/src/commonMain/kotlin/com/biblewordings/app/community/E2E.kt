package com.biblewordings.app.community

import kotlinx.serialization.Serializable

/**
 * A message sealed for several readers: the text is encrypted once with a random key ([iv], [ct]);
 * that key is wrapped separately for each reader ([keys], by account id) using an ECDH agreement
 * between the one-time key [epk] and the reader's public key.
 */
data class Sealed(val epk: String, val iv: String, val ct: String, val keys: Map<String, String>)

/** End-to-end encryption primitives: EC P-256 key agreement, HKDF-SHA256, AES-256-GCM. */
expect object E2ECrypto {
    /** False where this device can't encrypt yet (then messages are sent normally). */
    val supported: Boolean
    /** A new key pair as (public, private), base64. */
    fun newKeyPair(): Pair<String, String>
    /** Encrypts [text] for every reader in [recipients] (account id → public key). */
    fun encrypt(text: String, recipients: Map<String, String>): Sealed
    /** The text, or null when it wasn't sealed for [uid] or the key doesn't match. */
    fun decrypt(sealed: Sealed, uid: String, privateKey: String): String?
}

/** This person's encryption key on this phone. */
@Serializable
data class E2EKey(val publicKey: String, val privateKey: String, val enabled: Boolean)

/** Where the private key is kept (a file on the phone; memory in tests). */
interface KeyStore {
    fun load(uid: String): E2EKey?
    fun save(uid: String, key: E2EKey)
}

class MemoryKeyStore : KeyStore {
    private val keys = mutableMapOf<String, E2EKey>()
    override fun load(uid: String) = keys[uid]
    override fun save(uid: String, key: E2EKey) { keys[uid] = key }
}

/** Whether a conversation's next message will be encrypted, and if not, who is missing a key. */
data class E2EStatus(val youEnabled: Boolean, val encrypted: Boolean, val missing: List<String>)
