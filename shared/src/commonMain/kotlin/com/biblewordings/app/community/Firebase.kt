package com.biblewordings.app.community

import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Firebase project settings (from google-services.json). The app talks to Firebase over its
 * REST APIs so the same code runs on Android and iPhone. [authHost]/[firestoreHost] point at
 * the local emulators in tests.
 */
@Serializable
data class FirebaseConfig(
    val apiKey: String,
    val projectId: String,
    val webClientId: String = "",
    /** Agora project App ID for in-app audio/video calls (empty = calls off). */
    val agoraAppId: String = "",
    /** Address of the push service (Cloudflare Worker) that sends instant notifications; empty = off. */
    val pushUrl: String = "",
    val authHost: String? = null,
    val firestoreHost: String? = null,
)

internal val FireJson = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }

class FirebaseException(val status: Int, val code: String, message: String) : Exception(message) {
    val permissionDenied get() = status == 403 || code == "PERMISSION_DENIED"
}

private suspend fun HttpResponse.jsonOrThrow(): JsonElement {
    val text = bodyAsText()
    if (!status.isSuccess()) {
        val err = runCatching { FireJson.parseToJsonElement(text).jsonObject["error"]?.jsonObject }.getOrNull()
        val msg = err?.get("message")?.jsonPrimitive?.contentOrNull ?: text.take(200)
        val code = err?.get("status")?.jsonPrimitive?.contentOrNull ?: msg.substringBefore(' ').substringBefore(':')
        throw FirebaseException(status.value, code, msg)
    }
    return if (text.isBlank()) JsonObject(emptyMap()) else FireJson.parseToJsonElement(text)
}

// ---------------------------------------------------------------- Auth

@Serializable
data class Session(
    val uid: String,
    val idToken: String,
    val refreshToken: String,
    val expiresAt: Long,
    val email: String = "",
    val name: String = "",
)

/** Where a signed-in session is kept between app launches. */
interface SessionStore {
    fun load(): Session?
    fun save(s: Session?)
}

class FireAuth(private val cfg: FirebaseConfig, private val http: HttpClient, private val store: SessionStore? = null) {
    var session: Session? = store?.load()
        private set
    private val lock = Mutex()

    private fun idt(method: String) =
        (cfg.authHost?.let { "$it/identitytoolkit.googleapis.com" } ?: "https://identitytoolkit.googleapis.com") +
            "/v1/accounts:$method?key=${cfg.apiKey}"

    private val tokenUrl get() =
        (cfg.authHost?.let { "$it/securetoken.googleapis.com" } ?: "https://securetoken.googleapis.com") + "/v1/token?key=${cfg.apiKey}"

    private suspend fun call(method: String, body: JsonObject): JsonObject =
        http.post(idt(method)) { contentType(ContentType.Application.Json); setBody(body.toString()) }.jsonOrThrow().jsonObject

    private fun JsonObject.s(k: String) = this[k]?.jsonPrimitive?.contentOrNull ?: ""

    private fun keep(r: JsonObject, fallbackName: String = ""): Session {
        val s = Session(
            uid = r.s("localId"),
            idToken = r.s("idToken"),
            refreshToken = r.s("refreshToken"),
            expiresAt = Clock.System.now().toEpochMilliseconds() + (r.s("expiresIn").toLongOrNull() ?: 3600) * 1000,
            email = r.s("email"),
            name = r.s("displayName").ifBlank { fallbackName },
        )
        session = s; store?.save(s)
        return s
    }

    suspend fun signUp(email: String, password: String, name: String): Session {
        val r = call("signUp", buildJsonObject { put("email", email.trim()); put("password", password); put("returnSecureToken", true) })
        val s = keep(r, name)
        if (name.isNotBlank()) runCatching {
            call("update", buildJsonObject { put("idToken", s.idToken); put("displayName", name); put("returnSecureToken", false) })
        }
        return s
    }

    suspend fun signIn(email: String, password: String): Session =
        keep(call("signInWithPassword", buildJsonObject { put("email", email.trim()); put("password", password); put("returnSecureToken", true) }))

    /** Signs in with an ID token from Google sign-in on the phone. */
    suspend fun signInWithGoogle(googleIdToken: String): Session =
        keep(call("signInWithIdp", buildJsonObject {
            // The web app signs in with a Google access token ("access:<token>"); phones send an ID token.
            put("postBody", if (googleIdToken.startsWith("access:")) "access_token=${googleIdToken.removePrefix("access:")}&providerId=google.com"
                else "id_token=$googleIdToken&providerId=google.com")
            put("requestUri", "http://localhost")
            put("returnSecureToken", true)
            put("returnIdpCredential", true)
        }))

    suspend fun sendPasswordReset(email: String) {
        call("sendOobCode", buildJsonObject { put("requestType", "PASSWORD_RESET"); put("email", email.trim()) })
    }

    fun signOut() { session = null; store?.save(null) }

    /** Updates the display name kept with the session (not the Firebase account). */
    fun rename(name: String) { session = session?.copy(name = name)?.also { store?.save(it) } }

    /** A valid ID token, refreshed when it is about to expire. */
    suspend fun token(): String = lock.withLock {
        val s = session ?: throw FirebaseException(401, "UNAUTHENTICATED", "Not signed in")
        if (s.expiresAt - Clock.System.now().toEpochMilliseconds() > 120_000) return@withLock s.idToken
        val r = http.post(tokenUrl) {
            contentType(ContentType.Application.FormUrlEncoded)
            setBody("grant_type=refresh_token&refresh_token=${s.refreshToken.encodeURLParameter()}")
        }.jsonOrThrow().jsonObject
        val n = s.copy(
            idToken = r.s("id_token"),
            refreshToken = r.s("refresh_token").ifBlank { s.refreshToken },
            expiresAt = Clock.System.now().toEpochMilliseconds() + (r.s("expires_in").toLongOrNull() ?: 3600) * 1000,
        )
        session = n; store?.save(n)
        n.idToken
    }

    /** For tests: make the next call refresh the token. */
    fun expireNow() { session = session?.copy(expiresAt = 0) }
}

// ---------------------------------------------------------------- Firestore

/** A Firestore document: its id, full path and decoded fields. */
data class Doc(val id: String, val path: String, val fields: Map<String, Any?>) {
    fun str(k: String) = fields[k] as? String ?: ""
    fun long(k: String) = (fields[k] as? Long) ?: (fields[k] as? Double)?.toLong() ?: 0L
    fun bool(k: String) = fields[k] as? Boolean ?: false
    fun time(k: String) = fields[k] as? Instant
    @Suppress("UNCHECKED_CAST")
    fun strings(k: String) = (fields[k] as? List<Any?>)?.filterIsInstance<String>() ?: emptyList()
    fun ints(k: String) = (fields[k] as? List<*>)?.mapNotNull { (it as? Long)?.toInt() } ?: emptyList()
}

sealed class Where(val field: String, val op: String, val value: Any?) {
    class Eq(field: String, value: Any?) : Where(field, "EQUAL", value)
    class Gt(field: String, value: Any?) : Where(field, "GREATER_THAN", value)
}

class FireStore(private val cfg: FirebaseConfig, private val http: HttpClient, private val auth: FireAuth) {
    private val root = "projects/${cfg.projectId}/databases/(default)/documents"
    private val base = (cfg.firestoreHost ?: "https://firestore.googleapis.com") + "/v1/" + root

    private suspend fun HttpRequestBuilder.authed() { header("Authorization", "Bearer ${auth.token()}") }

    suspend fun get(path: String): Doc? = try {
        decodeDoc(http.get("$base/$path") { authed() }.jsonOrThrow().jsonObject)
    } catch (e: FirebaseException) {
        if (e.status == 404) null else throw e
    }

    /** Creates a document in [collection] (e.g. "churches/x/groups"); a random id unless [id] is given. */
    suspend fun create(collection: String, fields: Map<String, Any?>, id: String? = null): Doc {
        val url = "$base/$collection" + (id?.let { "?documentId=$it" } ?: "")
        return decodeDoc(http.post(url) { authed(); json(fieldsBody(fields)) }.jsonOrThrow().jsonObject)
    }

    /**
     * Writes only the given fields, creating the document if needed.
     * A key like "names.u12" sets one entry inside the map field "names".
     */
    suspend fun merge(path: String, fields: Map<String, Any?>): Doc {
        val mask = fields.keys.joinToString("&") { "updateMask.fieldPaths=${it.encodeURLParameter()}" }
        return decodeDoc(http.patch("$base/$path?$mask") { authed(); json(fieldsBody(nest(fields))) }.jsonOrThrow().jsonObject)
    }

    private fun nest(fields: Map<String, Any?>): Map<String, Any?> {
        val out = mutableMapOf<String, Any?>()
        for ((k, v) in fields) {
            val parts = k.split('.')
            var m = out
            for (p in parts.dropLast(1)) {
                @Suppress("UNCHECKED_CAST")
                m = m.getOrPut(p) { mutableMapOf<String, Any?>() } as MutableMap<String, Any?>
            }
            m[parts.last()] = v
        }
        return out
    }

    suspend fun delete(path: String) { http.delete("$base/$path") { authed() }.jsonOrThrow() }

    /** Runs a query on [collection] under [parent] ("" for top level). */
    suspend fun query(
        parent: String,
        collection: String,
        where: List<Where> = emptyList(),
        orderBy: String? = null,
        descending: Boolean = false,
        limit: Int? = null,
    ): List<Doc> {
        val q = buildJsonObject {
            putJsonArray("from") { add(buildJsonObject { put("collectionId", collection) }) }
            if (where.isNotEmpty()) {
                val filters = where.map { w ->
                    buildJsonObject {
                        putJsonObject("fieldFilter") {
                            putJsonObject("field") { put("fieldPath", w.field) }
                            put("op", w.op)
                            put("value", encode(w.value))
                        }
                    }
                }
                if (filters.size == 1) put("where", filters[0])
                else putJsonObject("where") {
                    putJsonObject("compositeFilter") { put("op", "AND"); put("filters", JsonArray(filters)) }
                }
            }
            if (orderBy != null) putJsonArray("orderBy") {
                add(buildJsonObject {
                    putJsonObject("field") { put("fieldPath", orderBy) }
                    put("direction", if (descending) "DESCENDING" else "ASCENDING")
                })
            }
            if (limit != null) put("limit", limit)
        }
        val url = if (parent.isEmpty()) "$base:runQuery" else "$base/$parent:runQuery"
        val res = http.post(url) { authed(); json(buildJsonObject { put("structuredQuery", q) }) }.jsonOrThrow()
        return res.jsonArray.mapNotNull { it.jsonObject["document"]?.jsonObject?.let(::decodeDoc) }
    }

    private fun HttpRequestBuilder.json(o: JsonObject) { contentType(ContentType.Application.Json); setBody(o.toString()) }

    private fun fieldsBody(fields: Map<String, Any?>) = buildJsonObject {
        put("fields", JsonObject(fields.mapValues { encode(it.value) }))
    }

    private fun decodeDoc(o: JsonObject): Doc {
        val name = o["name"]!!.jsonPrimitive.content
        val path = name.substringAfter("$root/")
        val fields = o["fields"]?.jsonObject?.mapValues { decode(it.value.jsonObject) } ?: emptyMap()
        return Doc(path.substringAfterLast('/'), path, fields)
    }

    companion object {
        fun encode(v: Any?): JsonObject = buildJsonObject {
            when (v) {
                null -> put("nullValue", JsonNull)
                is String -> put("stringValue", v)
                is Boolean -> put("booleanValue", v)
                is Int -> put("integerValue", v.toString())
                is Long -> put("integerValue", v.toString())
                is Double -> put("doubleValue", v)
                is Instant -> put("timestampValue", v.toString())
                is List<*> -> putJsonObject("arrayValue") { put("values", JsonArray(v.map { encode(it) })) }
                is Map<*, *> -> putJsonObject("mapValue") {
                    put("fields", JsonObject(v.entries.associate { it.key.toString() to encode(it.value) }))
                }
                else -> put("stringValue", v.toString())
            }
        }

        fun decode(v: JsonObject): Any? {
            val (type, value) = v.entries.firstOrNull() ?: return null
            return when (type) {
                "stringValue" -> value.jsonPrimitive.content
                "booleanValue" -> value.jsonPrimitive.content.toBoolean()
                "integerValue" -> value.jsonPrimitive.content.toLongOrNull()
                "doubleValue" -> value.jsonPrimitive.content.toDoubleOrNull()
                "timestampValue" -> runCatching { Instant.parse(value.jsonPrimitive.content) }.getOrNull()
                "arrayValue" -> value.jsonObject["values"]?.jsonArray?.map { decode(it.jsonObject) } ?: emptyList<Any?>()
                "mapValue" -> value.jsonObject["fields"]?.jsonObject?.mapValues { decode(it.value.jsonObject) } ?: emptyMap<String, Any?>()
                else -> null
            }
        }
    }
}
