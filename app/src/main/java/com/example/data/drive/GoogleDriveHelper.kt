package com.example.data.drive

import android.content.Context
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class DriveBackupFile(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val modifiedTime: String
)

sealed interface DriveAuthState {
    data class Authorized(val accessToken: String) : DriveAuthState
    data class NeedsResolution(val intentSender: IntentSender) : DriveAuthState
    data class Error(val message: String) : DriveAuthState
}

/**
 * Lightweight Google Drive REST API v3 client using the non-restricted `drive.file` scope.
 * Backups sit in "PHV Tracker Backups" and exports in "PHV Tracker Exports" owned by the user.
 */
object GoogleDriveHelper {
    const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val BACKUPS_FOLDER_NAME = "PHV Tracker Backups"
    const val EXPORTS_FOLDER_NAME = "PHV Tracker Exports"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun requestAuthorization(context: Context): DriveAuthState =
        suspendCancellableCoroutine { cont ->
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()
            Identity.getAuthorizationClient(context)
                .authorize(request)
                .addOnSuccessListener { result ->
                    if (result.hasResolution()) {
                        val pending = result.pendingIntent
                        if (pending != null) {
                            cont.resume(DriveAuthState.NeedsResolution(pending.intentSender))
                        } else {
                            cont.resume(DriveAuthState.Error("Unable to launch Google Drive permission dialog."))
                        }
                    } else {
                        val token = result.accessToken
                        if (!token.isNullOrBlank()) {
                            cont.resume(DriveAuthState.Authorized(token))
                        } else {
                            cont.resume(DriveAuthState.Error("No access token returned by Google Play Services."))
                        }
                    }
                }
                .addOnFailureListener { e ->
                    cont.resume(DriveAuthState.Error(e.message ?: "Google Drive authorization failed."))
                }
        }

    suspend fun ensureFolder(accessToken: String, folderName: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val query = "name = '$folderName' and mimeType = 'application/vnd.google-apps.folder' and trashed = false"
            val url = "https://www.googleapis.com/drive/v3/files?q=${java.net.URLEncoder.encode(query, "UTF-8")}&fields=files(id,name)&spaces=drive"
            val listReq = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(listReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Drive folder lookup failed (${resp.code})")
                val body = resp.body?.string().orEmpty()
                val files = JSONObject(body).optJSONArray("files")
                if (files != null && files.length() > 0) {
                    return@runCatching files.getJSONObject(0).getString("id")
                }
            }

            val meta = JSONObject().apply {
                put("name", folderName)
                put("mimeType", "application/vnd.google-apps.folder")
            }
            val createReq = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?fields=id")
                .header("Authorization", "Bearer $accessToken")
                .post(meta.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(createReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Drive folder creation failed (${resp.code})")
                val body = resp.body?.string().orEmpty()
                JSONObject(body).getString("id")
            }
        }
    }

    suspend fun uploadZipToFolder(
        accessToken: String,
        folderName: String,
        zipFile: File
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val folderId = ensureFolder(accessToken, folderName).getOrThrow()
            val metadata = JSONObject().apply {
                put("name", zipFile.name)
                put("parents", org.json.JSONArray().put(folderId))
            }
            val multipart = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadata.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .addPart(zipFile.asRequestBody("application/zip".toMediaType()))
                .build()

            val uploadReq = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name")
                .header("Authorization", "Bearer $accessToken")
                .post(multipart)
                .build()

            client.newCall(uploadReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Drive upload failed (${resp.code})")
                val json = JSONObject(resp.body?.string().orEmpty())
                json.getString("id")
            }
        }
    }

    suspend fun listBackupFiles(accessToken: String): Result<List<DriveBackupFile>> = withContext(Dispatchers.IO) {
        runCatching {
            val folderId = ensureFolder(accessToken, BACKUPS_FOLDER_NAME).getOrThrow()
            val query = "'$folderId' in parents and trashed = false and mimeType = 'application/zip'"
            val url = "https://www.googleapis.com/drive/v3/files?q=${java.net.URLEncoder.encode(query, "UTF-8")}" +
                "&orderBy=modifiedTime%20desc&fields=files(id,name,size,modifiedTime)"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Drive list failed (${resp.code})")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files")
                buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            add(
                                DriveBackupFile(
                                    id = obj.getString("id"),
                                    name = obj.getString("name"),
                                    sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L,
                                    modifiedTime = obj.optString("modifiedTime", "")
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    suspend fun downloadFile(
        accessToken: String,
        fileId: String,
        targetFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Drive download failed (${resp.code})")
                val body = resp.body ?: throw IllegalStateException("Empty download response")
                FileOutputStream(targetFile).use { fos ->
                    body.byteStream().copyTo(fos)
                }
                targetFile
            }
        }
    }
}
