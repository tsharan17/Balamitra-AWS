package com.balamitra.cloud

import android.content.Context
import android.util.Base64
import com.balamitra.app.BuildConfig
import com.balamitra.privacy.KeystoreVault
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Worker sign-in with Amazon Cognito (USER_PASSWORD_AUTH). The password is never stored.
 * The refresh token is kept encrypted by the Android Keystore so background sync can get
 * a fresh ID token; the ID token itself is kept in memory only.
 */
class CognitoAuth(context: Context) {
    data class Session(val idToken: String, val username: String, val groups: List<String>, val centreId: String?, val expiresAtMs: Long)

    private val vault = KeystoreVault(context)
    private val http = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var cached: Session? = null

    private fun call(authFlow: String, params: Map<String, String>): Pair<String, String?> {
        val body = buildJsonObject {
            put("AuthFlow", authFlow)
            put("ClientId", BuildConfig.COGNITO_CLIENT_ID)
            put("AuthParameters", buildJsonObject { params.forEach { (k, v) -> put(k, v) } })
        }.toString()
        val req = Request.Builder()
            .url("https://cognito-idp.${BuildConfig.COGNITO_REGION}.amazonaws.com/")
            .header("X-Amz-Target", "AWSCognitoIdentityProviderService.InitiateAuth")
            .post(body.toRequestBody("application/x-amz-json-1.1".toMediaType()))
            .build()
        http.newCall(req).execute().use { res ->
            val obj = runCatching { json.parseToJsonElement(res.body?.string() ?: "").jsonObject }.getOrNull()
            if (!res.isSuccessful || obj == null) {
                val type = obj?.get("__type")?.jsonPrimitive?.contentOrNull ?: ""
                throw CloudException(res.code, if (type.contains("NotAuthorized") || type.contains("UserNotFound")) "Wrong username or password" else "Sign-in failed")
            }
            if (obj["ChallengeName"] != null) throw CloudException(400, "Account needs a password reset by the admin")
            val r = obj["AuthenticationResult"]!!.jsonObject
            return r["IdToken"]!!.jsonPrimitive.content to r["RefreshToken"]?.jsonPrimitive?.contentOrNull
        }
    }

    fun signIn(username: String, password: String): Session {
        val (id, refresh) = call("USER_PASSWORD_AUTH", mapOf("USERNAME" to username, "PASSWORD" to password))
        vault.put(REFRESH, refresh)
        return parse(id).also { cached = it }
    }

    /** A valid ID token for background work, refreshing it if needed; null if not signed in. */
    fun currentSession(): Session? {
        cached?.takeIf { it.expiresAtMs - 60_000 > System.currentTimeMillis() }?.let { return it }
        val refresh = vault.get(REFRESH) ?: return null
        return runCatching { parse(call("REFRESH_TOKEN_AUTH", mapOf("REFRESH_TOKEN" to refresh)).first) }
            .getOrNull()?.also { cached = it }
    }

    fun isSignedIn(): Boolean = vault.get(REFRESH) != null

    fun signOut() { cached = null; vault.put(REFRESH, null) }

    companion object {
        private const val REFRESH = "cognito_refresh"

        fun parse(idToken: String): Session {
            val part = idToken.split(".").getOrNull(1) ?: throw IllegalArgumentException("bad token")
            val c = Json.parseToJsonElement(String(Base64.decode(part, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP))).jsonObject
            return Session(
                idToken = idToken,
                username = c["cognito:username"]?.jsonPrimitive?.contentOrNull ?: "",
                groups = (c["cognito:groups"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                centreId = c["custom:centre_id"]?.jsonPrimitive?.contentOrNull,
                expiresAtMs = (c["exp"]?.jsonPrimitive?.longOrNull ?: 0L) * 1000
            )
        }
    }
}
