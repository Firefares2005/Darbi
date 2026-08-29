package com.example.core.config

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

object B2Config {

    private val client = OkHttpClient()

    suspend fun uploadToB2(
        context: Context,
        uri: Uri,
        userId: String,
        category: String,
        filename: String = "photo.jpg"
    ): String? = withContext(Dispatchers.IO) {
        try {
            val key = when (category) {
                "users"    -> "users/$userId/profile.jpg"
                "receipts" -> "receipts/$userId/$filename"
                else       -> "cars/$userId/$filename"
            }

            // قراءة بايتات الصورة
            val bytes = context.contentResolver.openInputStream(uri)?.readBytes()
                ?: run {
                    android.util.Log.e("B2Config", "Failed to read image bytes")
                    return@withContext null
                }

            android.util.Log.d("B2Config", "Read ${bytes.size} bytes, key=$key")

            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"

            // ── الخطوة 1: b2_authorize_account ──
            android.util.Log.d("B2Config", "=== START UPLOAD ===")
            android.util.Log.d("B2Config", "KEY_ID: '${AppKeys.B2_KEY_ID}'")
            android.util.Log.d("B2Config", "APP_KEY length: ${AppKeys.B2_APPLICATION_KEY.length}")
            android.util.Log.d("B2Config", "BUCKET_ID: '${AppKeys.B2_BUCKET_ID}'")
            android.util.Log.d("B2Config", "BUCKET_NAME: '${AppKeys.B2_BUCKET_NAME}'")
            android.util.Log.d("B2Config", "key path: '$key'")
            android.util.Log.d("B2Config", "mimeType: '$mimeType'")
            android.util.Log.d("B2Config", "bytes size: ${bytes.size}")

            val authCredentials = "${AppKeys.B2_KEY_ID}:${AppKeys.B2_APPLICATION_KEY}"
            val authEncoded = Base64.encodeToString(authCredentials.toByteArray(), Base64.NO_WRAP)
            android.util.Log.d("B2Config", "Auth encoded length: ${authEncoded.length}")

            val authRequest = Request.Builder()
                .url("https://api.backblazeb2.com/b2api/v2/b2_authorize_account")
                .addHeader("Authorization", "Basic $authEncoded")
                .get()
                .build()

            android.util.Log.d("B2Config", "Calling b2_authorize_account...")
            val authResponse = client.newCall(authRequest).execute()
            val authBody = authResponse.body?.string() ?: ""
            android.util.Log.d("B2Config", "Auth response code: ${authResponse.code}")
            android.util.Log.d("B2Config", "Auth response body: $authBody")

            if (!authResponse.isSuccessful) {
                android.util.Log.e("B2Config", "❌ Auth FAILED with code: ${authResponse.code}")
                return@withContext null
            }

            val authToken = extractJson(authBody, "authorizationToken")
            val apiUrl = extractJson(authBody, "apiUrl")
            android.util.Log.d("B2Config", "authToken extracted: ${authToken?.take(20)}...")
            android.util.Log.d("B2Config", "apiUrl extracted: $apiUrl")

            if (authToken == null) {
                android.util.Log.e("B2Config", "❌ authorizationToken is NULL in response")
                return@withContext null
            }
            if (apiUrl == null) {
                android.util.Log.e("B2Config", "❌ apiUrl is NULL in response")
                return@withContext null
            }

            // ── الخطوة 2: b2_get_upload_url ──
            val getUploadUrlBody = """{"bucketId":"${AppKeys.B2_BUCKET_ID}"}"""
            android.util.Log.d("B2Config", "Calling b2_get_upload_url with body: $getUploadUrlBody")

            val getUploadUrlRequest = Request.Builder()
                .url("$apiUrl/b2api/v2/b2_get_upload_url")
                .addHeader("Authorization", authToken)
                .post(getUploadUrlBody.toRequestBody("application/json".toMediaTypeOrNull()))
                .build()

            val getUploadUrlResponse = client.newCall(getUploadUrlRequest).execute()
            val getUploadUrlBody2 = getUploadUrlResponse.body?.string() ?: ""
            android.util.Log.d("B2Config", "GetUploadUrl response code: ${getUploadUrlResponse.code}")
            android.util.Log.d("B2Config", "GetUploadUrl response body: $getUploadUrlBody2")

            if (!getUploadUrlResponse.isSuccessful) {
                android.util.Log.e("B2Config", "❌ Get upload URL FAILED with code: ${getUploadUrlResponse.code}")
                return@withContext null
            }

            val uploadUrl = extractJson(getUploadUrlBody2, "uploadUrl")
            val uploadAuthToken = extractJson(getUploadUrlBody2, "authorizationToken")
            android.util.Log.d("B2Config", "uploadUrl: $uploadUrl")
            android.util.Log.d("B2Config", "uploadAuthToken: ${uploadAuthToken?.take(20)}...")

            if (uploadUrl == null) {
                android.util.Log.e("B2Config", "❌ uploadUrl is NULL")
                return@withContext null
            }
            if (uploadAuthToken == null) {
                android.util.Log.e("B2Config", "❌ uploadAuthToken is NULL")
                return@withContext null
            }

            // ── الخطوة 3: رفع الملف ──
            val sha1 = sha1Hex(bytes)
            android.util.Log.d("B2Config", "SHA1: $sha1")
            android.util.Log.d("B2Config", "Uploading to: $uploadUrl")

            val uploadRequest = Request.Builder()
                .url(uploadUrl)
                .addHeader("Authorization", uploadAuthToken)
                .addHeader("X-Bz-File-Name", key)
                .addHeader("Content-Type", mimeType)
                .addHeader("X-Bz-Content-Sha1", sha1)
                .post(bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
                .build()

            val uploadResponse = client.newCall(uploadRequest).execute()
            val uploadResponseBody = uploadResponse.body?.string() ?: ""
            android.util.Log.d("B2Config", "Upload response code: ${uploadResponse.code}")
            android.util.Log.d("B2Config", "Upload response body: $uploadResponseBody")

            return@withContext if (uploadResponse.isSuccessful) {
                // استخدام Cloudflare Worker كـ proxy للصور الخاصة
                val publicUrl = "${AppKeys.CF_WORKER_URL}/$key"
                android.util.Log.d("B2Config", "✅ Upload SUCCESS: $publicUrl")
                publicUrl
            } else {
                android.util.Log.e("B2Config", "❌ Upload FAILED: ${uploadResponse.code} - $uploadResponseBody")
                null
            }

        } catch (e: Exception) {
            android.util.Log.e("B2Config", "❌ EXCEPTION: ${e.javaClass.simpleName}: ${e.message}", e)
            null
        }
    }

    private fun extractJson(json: String, key: String): String? {
        return try {
            """"$key"\s*:\s*"([^"]+)"""".toRegex().find(json)?.groupValues?.get(1)
        } catch (e: Exception) {
            null
        }
    }

    private fun sha1Hex(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-1").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
