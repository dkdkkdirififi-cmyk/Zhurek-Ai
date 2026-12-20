package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.ConnectionMode
import com.example.data.model.ZhurekModels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class ChatPayloadMessage(
    val role: String,
    val content: String
)

sealed class OpenRouterError(message: String) : Exception(message) {
    data object MissingCredentials : OpenRouterError("missing_credentials")
    data object Unauthorized : OpenRouterError("unauthorized")
    data object PaymentRequired : OpenRouterError("payment_required")
    data object RateLimited : OpenRouterError("rate_limited")
    data object NetworkUnavailable : OpenRouterError("network_unavailable")
    data class HttpFailure(val code: Int, val detail: String) : OpenRouterError(detail)
}

sealed class StreamEvent {
    data class Delta(val text: String) : StreamEvent()
    data object Completed : StreamEvent()
    data class Failure(val error: OpenRouterError) : StreamEvent()
}

sealed class GeneratedImageResult {
    data class Base64Data(val mimeType: String, val base64: String) : GeneratedImageResult()
    data class RemoteUrl(val url: String) : GeneratedImageResult()
}

/**
 * Secure OpenRouter API client.
 *
 * Security design:
 * 1. Prefers an external HTTPS backend proxy (BuildConfig.DEFAULT_BACKEND_URL) so no API key
 *    ever ships in the APK for production builds.
 * 2. Falls back to Secrets Gradle Plugin BuildConfig.OPENROUTER_API_KEY in AI Studio prototype mode.
 * 3. Redacts Authorization headers in HTTP logs and never leaks key material to UI or exceptions.
 */
class OpenRouterApiClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
                else HttpLoggingInterceptor.Level.NONE
                redactHeader("Authorization")
                redactHeader("HTTP-Referer")
            }
        )
        .build()

    private val backendBaseUrl: String
        get() = BuildConfig.DEFAULT_BACKEND_URL.trim().trimEnd('/')

    private val secretApiKey: String
        get() {
            val raw = BuildConfig.OPENROUTER_API_KEY.trim().trim('"')
            return if (raw.isEmpty() || raw.equals("YOUR_OPENROUTER_API_KEY", ignoreCase = true)) {
                ""
            } else {
                raw
            }
        }

    fun connectionMode(): ConnectionMode = when {
        backendBaseUrl.isNotEmpty() -> ConnectionMode.BACKEND_PROXY
        secretApiKey.isNotEmpty() -> ConnectionMode.DIRECT_SECRET
        else -> ConnectionMode.UNCONFIGURED
    }

    fun isConfigured(): Boolean = connectionMode() != ConnectionMode.UNCONFIGURED

    private fun resolveEndpoint(path: String): String {
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return if (backendBaseUrl.isNotEmpty()) {
            "$backendBaseUrl/v1$cleanPath"
        } else {
            "${ZhurekModels.OPENROUTER_BASE_URL}$cleanPath"
        }
    }

    private fun buildAuthorizedRequest(url: String, jsonBody: String): Request? {
        val builder = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("HTTP-Referer", "https://zhurek.ai")
            .header("X-Title", "ZHUREK AI")

        when (connectionMode()) {
            ConnectionMode.BACKEND_PROXY -> {
                // Backend proxy holds OPENROUTER_API_KEY server-side.
            }
            ConnectionMode.DIRECT_SECRET -> {
                builder.header("Authorization", "Bearer $secretApiKey")
            }
            ConnectionMode.UNCONFIGURED -> return null
        }

        return builder.build()
    }

    private fun mapHttpError(code: Int, rawBody: String): OpenRouterError {
        val serverMsg = runCatching {
            val json = JSONObject(rawBody)
            json.optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
            .replace(secretApiKey.ifEmpty { "___never___" }, "[redacted]")

        return when (code) {
            401, 403 -> OpenRouterError.Unauthorized
            402 -> OpenRouterError.PaymentRequired
            429 -> OpenRouterError.RateLimited
            else -> OpenRouterError.HttpFailure(code, serverMsg.ifBlank { "HTTP $code" })
        }
    }

    fun streamChatCompletion(
        modelId: String,
        messages: List<ChatPayloadMessage>,
        temperature: Double = 0.7
    ): Flow<StreamEvent> = callbackFlow {
        val payload = JSONObject().apply {
            put("model", modelId)
            put("stream", true)
            put("temperature", temperature)
            put("messages", JSONArray().apply {
                messages.forEach { msg ->
                    put(JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                    })
                }
            })
        }

        val url = resolveEndpoint("/chat/completions")
        val request = buildAuthorizedRequest(url, payload.toString())
        if (request == null) {
            trySend(StreamEvent.Failure(OpenRouterError.MissingCredentials))
            close()
            return@callbackFlow
        }

        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!call.isCanceled()) {
                    trySend(StreamEvent.Failure(OpenRouterError.NetworkUnavailable))
                }
                close()
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                        trySend(StreamEvent.Failure(mapHttpError(resp.code, errBody)))
                        close()
                        return
                    }

                    val body = resp.body
                    if (body == null) {
                        trySend(StreamEvent.Failure(OpenRouterError.HttpFailure(500, "Empty response")))
                        close()
                        return
                    }

                    try {
                        val reader = BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8))
                        var line: String?
                        while (reader.readLine().also { line = it } != null && !call.isCanceled()) {
                            val current = line?.trim().orEmpty()
                            if (current.isEmpty() || current.startsWith(":")) continue
                            if (!current.startsWith("data:")) continue

                            val data = current.removePrefix("data:").trim()
                            if (data == "[DONE]") {
                                break
                            }

                            val chunk = runCatching { JSONObject(data) }.getOrNull() ?: continue
                            val errObj = chunk.optJSONObject("error")
                            if (errObj != null) {
                                trySend(
                                    StreamEvent.Failure(
                                        OpenRouterError.HttpFailure(
                                            errObj.optInt("code", 500),
                                            errObj.optString("message", "Stream error")
                                        )
                                    )
                                )
                                close()
                                return
                            }

                            val choices = chunk.optJSONArray("choices") ?: continue
                            if (choices.length() == 0) continue
                            val first = choices.optJSONObject(0) ?: continue
                            val delta = first.optJSONObject("delta")
                            val messageObj = first.optJSONObject("message")
                            val content = when {
                                delta != null && !delta.isNull("content") -> delta.optString("content", "")
                                messageObj != null && !messageObj.isNull("content") -> messageObj.optString("content", "")
                                else -> ""
                            }
                            if (content.isNotEmpty()) {
                                trySend(StreamEvent.Delta(content))
                            }
                        }
                        if (!call.isCanceled()) {
                            trySend(StreamEvent.Completed)
                        }
                    } catch (_: IOException) {
                        if (!call.isCanceled()) {
                            trySend(StreamEvent.Failure(OpenRouterError.NetworkUnavailable))
                        }
                    } finally {
                        close()
                    }
                }
            }
        })

        awaitClose {
            call.cancel()
        }
    }

    suspend fun generateImage(
        prompt: String,
        modelId: String = ZhurekModels.DEFAULT_IMAGE_MODEL
    ): Result<GeneratedImageResult> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(OpenRouterError.MissingCredentials)
        }

        val isProxy = connectionMode() == ConnectionMode.BACKEND_PROXY
        val url = if (isProxy) {
            resolveEndpoint("/images/generations")
        } else {
            resolveEndpoint("/chat/completions")
        }

        val payload = if (isProxy) {
            JSONObject().apply {
                put("model", modelId)
                put("prompt", prompt)
            }
        } else {
            JSONObject().apply {
                put("model", modelId)
                put("modalities", JSONArray().apply {
                    put("image")
                    put("text")
                })
                put("messages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", "Generate a high-quality image matching this description: $prompt")
                    })
                })
            }
        }

        val request = buildAuthorizedRequest(url, payload.toString())
            ?: return@withContext Result.failure(OpenRouterError.MissingCredentials)

        try {
            client.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(mapHttpError(resp.code, raw))
                }

                val parsed = extractImageFromOpenRouterResponse(raw)
                if (parsed != null) {
                    Result.success(parsed)
                } else {
                    Result.failure(
                        OpenRouterError.HttpFailure(
                            502,
                            "Model did not return an image asset. Try another image model or clearer prompt."
                        )
                    )
                }
            }
        } catch (_: IOException) {
            Result.failure(OpenRouterError.NetworkUnavailable)
        }
    }

    private fun extractImageFromOpenRouterResponse(rawJson: String): GeneratedImageResult? {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null

        // Standard OpenAI-style data[0].b64_json or url
        root.optJSONArray("data")?.optJSONObject(0)?.let { dataObj ->
            val b64 = dataObj.optString("b64_json")
            if (b64.isNotBlank()) {
                return GeneratedImageResult.Base64Data("image/png", b64)
            }
            val url = dataObj.optString("url")
            if (url.isNotBlank()) {
                return parseImageUrlOrDataUri(url)
            }
        }

        // OpenRouter multimodal chat/completions choices[0].message.images[]
        val choices = root.optJSONArray("choices") ?: return null
        val message = choices.optJSONObject(0)?.optJSONObject("message") ?: return null

        val images = message.optJSONArray("images")
        if (images != null && images.length() > 0) {
            val imgObj = images.optJSONObject(0)
            val urlStr = imgObj?.optJSONObject("image_url")?.optString("url")
                ?: imgObj?.optString("url")
                ?: ""
            if (urlStr.isNotBlank()) {
                return parseImageUrlOrDataUri(urlStr)
            }
        }

        // Fallback: content array or markdown embedded data URI
        val contentArr = message.optJSONArray("content")
        if (contentArr != null) {
            for (i in 0 until contentArr.length()) {
                val part = contentArr.optJSONObject(i) ?: continue
                val urlStr = part.optJSONObject("image_url")?.optString("url").orEmpty()
                if (urlStr.isNotBlank()) {
                    return parseImageUrlOrDataUri(urlStr)
                }
            }
        }

        val contentStr = message.optString("content")
        if (contentStr.contains("data:image/")) {
            val regex = Regex("""data:(image/[a-zA-Z0-9+.-]+);base64,([A-Za-z0-9+/=]+)""")
            regex.find(contentStr)?.let { match ->
                return GeneratedImageResult.Base64Data(match.groupValues[1], match.groupValues[2])
            }
        }
        if (contentStr.contains("http")) {
            val urlRegex = Regex("""https?://\S+\.(png|jpg|jpeg|webp)(\?\S*)?""", RegexOption.IGNORE_CASE)
            urlRegex.find(contentStr)?.let { match ->
                return GeneratedImageResult.RemoteUrl(match.value.trimEnd(')', ']', '"'))
            }
        }

        return null
    }

    private fun parseImageUrlOrDataUri(value: String): GeneratedImageResult {
        if (value.startsWith("data:image/")) {
            val commaIdx = value.indexOf(',')
            if (commaIdx > 0) {
                val header = value.substring(5, commaIdx) // image/png;base64
                val mime = header.substringBefore(';').ifBlank { "image/png" }
                val base64 = value.substring(commaIdx + 1)
                return GeneratedImageResult.Base64Data(mime, base64)
            }
        }
        return GeneratedImageResult.RemoteUrl(value)
    }
}
