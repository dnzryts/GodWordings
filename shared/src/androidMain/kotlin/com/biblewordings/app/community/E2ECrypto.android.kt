package com.biblewordings.app.community

import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

actual object E2ECrypto {
    actual val supported: Boolean = true
    private val random = SecureRandom()

    private fun b64(b: ByteArray) = Base64.getEncoder().encodeToString(b)
    private fun unb64(s: String) = Base64.getDecoder().decode(s)
    private fun bytes(n: Int) = ByteArray(n).also(random::nextBytes)
    private fun ecPair() = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1"), random) }.generateKeyPair()
    private fun pub(s: String): PublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(unb64(s)))
    private fun priv(s: String): PrivateKey = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(unb64(s)))

    private fun ecdh(mine: PrivateKey, theirs: PublicKey): ByteArray =
        KeyAgreement.getInstance("ECDH").run { init(mine); doPhase(theirs, true); generateSecret() }

    /** HKDF-SHA256 (RFC 5869) with an all-zero salt, 32-byte output. */
    private fun hkdf(secret: ByteArray, info: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(ByteArray(32), "HmacSHA256"))
        val prk = mac.doFinal(secret)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        mac.update(info); mac.update(1.toByte())
        return mac.doFinal()
    }

    private fun gcm(mode: Int, key: ByteArray, iv: ByteArray, data: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run { init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv)); doFinal(data) }

    private fun info(uid: String) = "bw-e2e-v1:$uid".encodeToByteArray()

    actual fun newKeyPair(): Pair<String, String> = ecPair().let { b64(it.public.encoded) to b64(it.private.encoded) }

    actual fun encrypt(text: String, recipients: Map<String, String>): Sealed {
        val contentKey = bytes(32)
        val iv = bytes(12)
        val ct = gcm(Cipher.ENCRYPT_MODE, contentKey, iv, text.encodeToByteArray())
        val eph = ecPair()
        val keys = recipients.mapValues { (uid, publicKey) ->
            val kek = hkdf(ecdh(eph.private, pub(publicKey)), info(uid))
            val wiv = bytes(12)
            b64(wiv + gcm(Cipher.ENCRYPT_MODE, kek, wiv, contentKey))
        }
        return Sealed(b64(eph.public.encoded), b64(iv), b64(ct), keys)
    }

    actual fun decrypt(sealed: Sealed, uid: String, privateKey: String): String? = runCatching {
        val wrapped = unb64(sealed.keys[uid] ?: return null)
        val kek = hkdf(ecdh(priv(privateKey), pub(sealed.epk)), info(uid))
        val contentKey = gcm(Cipher.DECRYPT_MODE, kek, wrapped.copyOfRange(0, 12), wrapped.copyOfRange(12, wrapped.size))
        gcm(Cipher.DECRYPT_MODE, contentKey, unb64(sealed.iv), unb64(sealed.ct)).decodeToString()
    }.getOrNull()
}
