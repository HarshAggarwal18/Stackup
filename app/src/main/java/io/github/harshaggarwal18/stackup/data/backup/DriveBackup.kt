package io.github.harshaggarwal18.stackup.data.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Optional backup to the person's own Google Drive, in the hidden app folder (drive.appdata scope: StackUp can see
 * only its own backup files, nothing else in Drive). No server of ours is involved and nothing runs in the
 * background beyond the optional "after each workout" upload. Needs an Android OAuth client for this app's
 * package name and signing key in the owner's Google Cloud project (see README).
 */
class DriveBackup(private val context: Context) {
    sealed interface Auth {
        data class Token(val token: String, val email: String?) : Auth
        /** Google needs the person to pick an account or agree; launch this from an activity. */
        data class NeedsUser(val intent: PendingIntent) : Auth
        data class Failed(val reason: String) : Auth
    }

    data class RemoteFile(val id: String, val name: String, val size: Long, val modified: String)

    private fun request() = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    suspend fun authorize(): Auth = suspendCancellableCoroutine { cont ->
        Identity.getAuthorizationClient(context).authorize(request())
            .addOnSuccessListener { r -> cont.resume(toAuth(r)) }
            .addOnFailureListener { e -> cont.resume(Auth.Failed(explain(e))) }
    }

    /** Reads the result of the account/consent screen. */
    fun resultFrom(data: Intent?): Auth = try {
        toAuth(Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data))
    } catch (e: Exception) {
        Auth.Failed(explain(e))
    }

    private fun toAuth(r: AuthorizationResult): Auth = when {
        r.hasResolution() -> r.pendingIntent?.let { Auth.NeedsUser(it) } ?: Auth.Failed("Google sign-in could not start.")
        r.accessToken != null -> Auth.Token(r.accessToken!!, null)
        else -> Auth.Failed("Google did not grant access to Drive.")
    }

    private fun explain(e: Exception): String {
        val m = e.message.orEmpty()
        return when {
            "DEVELOPER_ERROR" in m || " 10:" in m || m.startsWith("10:") ->
                "Google Drive backup is not set up for this copy of StackUp yet (the app's Google Cloud project is missing or does not match this app's signing key)."
            "network" in m.lowercase() || " 7:" in m -> "No internet connection."
            else -> "Google sign-in failed: $m"
        }
    }

    suspend fun list(token: String): List<RemoteFile> = withContext(Dispatchers.IO) {
        val q = "spaces=appDataFolder&orderBy=" + enc("modifiedTime desc") + "&pageSize=50&fields=" + enc("files(id,name,size,modifiedTime)")
        val body = http("GET", "$API/files?$q", token).decodeToString()
        Json.parseToJsonElement(body).jsonObject["files"]?.jsonArray.orEmpty().map {
            val o = it.jsonObject
            RemoteFile(o["id"]!!.jsonPrimitive.content, o["name"]?.jsonPrimitive?.content ?: "", o["size"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0, o["modifiedTime"]?.jsonPrimitive?.content ?: "")
        }
    }

    /** Resumable upload (works for any size), then keeps only the newest [keep] backups. */
    suspend fun upload(token: String, file: File, name: String, keep: Int = 5) = withContext(Dispatchers.IO) {
        val start = open("$UPLOAD/files?uploadType=resumable")
        val location = try {
            start.requestMethod = "POST"
            start.doOutput = true
            start.setRequestProperty("Authorization", "Bearer $token")
            start.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            start.setRequestProperty("X-Upload-Content-Type", "application/zip")
            start.setRequestProperty("X-Upload-Content-Length", file.length().toString())
            start.outputStream.use { it.write("""{"name":${Json.encodeToString(kotlinx.serialization.json.JsonPrimitive.serializer(), kotlinx.serialization.json.JsonPrimitive(name))},"parents":["appDataFolder"]}""".toByteArray()) }
            check(start)
            start.getHeaderField("Location") ?: throw IOException("Drive did not start the upload.")
        } finally { start.disconnect() }
        val put = open(location)
        try {
            put.requestMethod = "PUT"
            put.doOutput = true
            put.setFixedLengthStreamingMode(file.length())
            put.setRequestProperty("Content-Type", "application/zip")
            file.inputStream().use { input -> put.outputStream.use { input.copyTo(it) } }
            check(put)
        } finally { put.disconnect() }
        list(token).filter { it.name.startsWith(PREFIX) }.drop(keep).forEach { runCatching { http("DELETE", "$API/files/${it.id}", token) } }
    }

    suspend fun download(token: String, id: String, dest: File) = withContext(Dispatchers.IO) {
        val c = open("$API/files/${enc(id)}?alt=media")
        try {
            c.setRequestProperty("Authorization", "Bearer $token")
            check(c)
            c.inputStream.use { input -> dest.outputStream().use { input.copyTo(it) } }
        } finally { c.disconnect() }
    }

    private fun http(method: String, url: String, token: String): ByteArray {
        val c = open(url)
        try {
            c.requestMethod = method
            c.setRequestProperty("Authorization", "Bearer $token")
            check(c)
            return if (method == "DELETE") ByteArray(0) else c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 20_000; readTimeout = 60_000 }

    private fun check(c: HttpURLConnection) {
        val code = c.responseCode
        if (code == 401) {
            throw IOException("Google sign-in expired. Try again.")
        }
        if (code !in 200..299) throw IOException("Google Drive answered $code.")
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    companion object {
        const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val PREFIX = "stackup-backup-"
        private const val API = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
    }
}
