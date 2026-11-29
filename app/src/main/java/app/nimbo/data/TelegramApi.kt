package app.nimbo.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.buffer
import okio.source
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

class TgException(
    val code: Int,
    message: String,
    val retryAfter: Int = 0,
    val network: Boolean = false
) : Exception(message)

data class SentFile(val messageId: Long, val fileId: String, val thumbFileId: String?)

class TelegramApi {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.MINUTES)
        .writeTimeout(10, TimeUnit.MINUTES)
        .build()

    private fun apiUrl(token: String, method: String) = try {
        "https://api.telegram.org/bot$token/$method".toHttpUrl()
    } catch (e: IllegalArgumentException) {
        throw TgException(401, "Token inválido")
    }

    private fun call(request: Request): JSONObject {
        try {
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = try {
                    JSONObject(body)
                } catch (e: Exception) {
                    throw TgException(resp.code, "Resposta inesperada (${resp.code})")
                }
                if (!json.optBoolean("ok")) {
                    val retry = json.optJSONObject("parameters")?.optInt("retry_after") ?: 0
                    throw TgException(
                        json.optInt("error_code", resp.code),
                        json.optString("description", "Erro"),
                        retry
                    )
                }
                return json
            }
        } catch (e: IOException) {
            throw TgException(0, e.message ?: "Sem conexão", network = true)
        }
    }

    suspend fun getMe(token: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(apiUrl(token, "getMe")).get().build()
        call(req).getJSONObject("result").optString("username")
    }

    suspend fun sendMessage(token: String, chat: String, text: String) {
        withContext(Dispatchers.IO) {
            val form = FormBody.Builder().add("chat_id", chat).add("text", text).build()
            call(Request.Builder().url(apiUrl(token, "sendMessage")).post(form).build())
        }
    }

    suspend fun detectChats(token: String): List<ChatCandidate> = withContext(Dispatchers.IO) {
        val url = apiUrl(token, "getUpdates").newBuilder().addQueryParameter("limit", "100").build()
        val result = call(Request.Builder().url(url).get().build()).getJSONArray("result")
        val found = LinkedHashMap<String, String>()
        val keys = listOf("message", "edited_message", "channel_post", "edited_channel_post", "my_chat_member")
        for (i in 0 until result.length()) {
            val upd = result.getJSONObject(i)
            for (k in keys) {
                val chat = upd.optJSONObject(k)?.optJSONObject("chat") ?: continue
                val id = chat.optLong("id").toString()
                val title = chat.optString("title").ifEmpty { chat.optString("first_name") }
                found[id] = title.ifEmpty { id }
            }
        }
        found.map { ChatCandidate(it.key, it.value) }
    }

    suspend fun sendDocument(
        token: String,
        chat: String,
        name: String,
        mime: String,
        length: Long,
        open: () -> InputStream,
        thumb: ByteArray?,
        offset: Long = 0L
    ): SentFile = withContext(Dispatchers.IO) {
        val fileBody = StreamBody(mime.toMediaTypeOrNull(), length, offset, open)
        val builder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", chat)
            .addFormDataPart("disable_content_type_detection", "true")
            .addFormDataPart("document", name, fileBody)
        if (thumb != null) {
            builder.addFormDataPart(
                "thumbnail", "thumb.jpg",
                thumb.toRequestBody("image/jpeg".toMediaType())
            )
        }
        val req = Request.Builder().url(apiUrl(token, "sendDocument")).post(builder.build()).build()
        val result = call(req).getJSONObject("result")
        val doc = result.optJSONObject("document")
            ?: result.optJSONObject("animation")
            ?: result.optJSONObject("video")
            ?: throw TgException(0, "Resposta sem arquivo")
        val th = (doc.optJSONObject("thumbnail") ?: doc.optJSONObject("thumb"))
            ?.optString("file_id")?.takeIf { it.isNotEmpty() }
        SentFile(result.getLong("message_id"), doc.getString("file_id"), th)
    }

    suspend fun deleteMessage(token: String, chat: String, messageId: Long): Boolean =
        withContext(Dispatchers.IO) {
            val form = FormBody.Builder()
                .add("chat_id", chat)
                .add("message_id", messageId.toString())
                .build()
            call(Request.Builder().url(apiUrl(token, "deleteMessage")).post(form).build())
                .optBoolean("result")
        }

    suspend fun getFilePath(token: String, fileId: String): String = withContext(Dispatchers.IO) {
        val form = FormBody.Builder().add("file_id", fileId).build()
        call(Request.Builder().url(apiUrl(token, "getFile")).post(form).build())
            .getJSONObject("result").getString("file_path")
    }

    suspend fun download(token: String, path: String, dest: File) = withContext(Dispatchers.IO) {
        val url = try {
            "https://api.telegram.org/file/bot$token/$path".toHttpUrl()
        } catch (e: IllegalArgumentException) {
            throw TgException(401, "Token inválido")
        }
        try {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) throw TgException(resp.code, "Falha ao baixar (${resp.code})")
                val body = resp.body ?: throw TgException(resp.code, "Sem conteúdo")
                body.byteStream().use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                }
            }
        } catch (e: IOException) {
            throw TgException(0, e.message ?: "Sem conexão", network = true)
        }
    }

    private class StreamBody(
        private val type: okhttp3.MediaType?,
        private val length: Long,
        private val offset: Long,
        private val open: () -> InputStream
    ) : RequestBody() {
        override fun contentType() = type
        override fun contentLength() = length
        override fun writeTo(sink: BufferedSink) {
            open().use { input ->
                val src = input.source().buffer()
                if (offset > 0) src.skip(offset)
                sink.write(src, length)
            }
        }
    }
}
