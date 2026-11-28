package com.coinkeeper.app.network

import android.graphics.Bitmap
import android.util.Base64
import com.coinkeeper.app.data.NotificationSample
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class VisionResult(
    val coins: Int,
    val cash: Double,
    val rawText: String = ""
)

object DeepSeekClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun analyzeBalanceScreenshot(
        bitmap: Bitmap,
        apiKey: String,
        baseUrl: String,
        model: String
    ): Result<VisionResult> = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(Exception("请先在「设置」中填入 DeepSeek API Key"))
            }

            val cropHeight = (bitmap.height * 0.42f).toInt().coerceAtLeast(100)
            val cropped = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, cropHeight)

            val baos = ByteArrayOutputStream()
            cropped.compress(Bitmap.CompressFormat.JPEG, 75, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            cropped.recycle()

            val prompt = "这是手机刷金币App的福利页顶部截图。请提取用户当前的「金币余额」和「现金余额（元）」。" +
                "忽略任务奖励数字，只提取顶部资产卡片的当前余额。" +
                "严格只返回一段合法 JSON，不要任何多余文字或Markdown标记，格式：{"coins": 400, "cash": 7.73}。如果某项没有则填0。"

            val contentArray = JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "text")
                    put("text", prompt)
                })
                put(JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", JSONObject().apply {
                        put("url", "data:image/jpeg;base64,$b64")
                    })
                })
            }

            val payload = JSONObject().apply {
                put("model", model)
                put("temperature", 0.0)
                put("messages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", contentArray)
                    })
                })
            }

            val req = Request.Builder()
                .url(baseUrl)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("API错误(${resp.code}): $bodyStr"))
                }
                val root = JSONObject(bodyStr)
                val msg = root.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .trim()

                val jsonStart = msg.indexOf("{")
                val jsonEnd = msg.lastIndexOf("}")
                if (jsonStart == -1 || jsonEnd == -1) {
                    return@withContext Result.failure(Exception("未解析到JSON: $msg"))
                }
                val parsed = JSONObject(msg.substring(jsonStart, jsonEnd + 1))
                Result.success(VisionResult(parsed.optInt("coins", 0), parsed.optDouble("cash", 0.0), msg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 基于用户历史标记样本的少样本通知分类器
     * 返回 true 表示有用（放行），false 表示垃圾（收纳）
     */
    suspend fun classifyNotificationWithSamples(
        appName: String,
        title: String,
        content: String,
        samples: List<NotificationSample>,
        apiKey: String,
        baseUrl: String,
        textModel: String
    ): Boolean? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || samples.isEmpty()) return@withContext null
        try {
            val usefulExamples = samples.filter { it.isUseful }.take(10)
                .joinToString("
") { "- [${it.appName}] ${it.title} | ${it.content}" }
            val spamExamples = samples.filterNot { it.isUseful }.take(10)
                .joinToString("
") { "- [${it.appName}] ${it.title} | ${it.content}" }

            val prompt = buildString {
                appendLine("你是用户的手机通知过滤助手。用户只想保留真正能领金币/领现金/到账提醒的推送，屏蔽小说推荐、新闻、商品、伪福利广告。")
                if (usefulExamples.isNotBlank()) {
                    appendLine("用户标记为【有用】的历史样本：")
                    appendLine(usefulExamples)
                }
                if (spamExamples.isNotBlank()) {
                    appendLine("用户标记为【垃圾】的历史样本：")
                    appendLine(spamExamples)
                }
                appendLine("请判断以下新推送是否对用户有用：")
                appendLine("[$appName] $title | $content")
                appendLine("严格只回复一个词：USEFUL 或 SPAM")
            }

            val payload = JSONObject().apply {
                put("model", textModel)
                put("temperature", 0.0)
                put("max_tokens", 10)
                put("messages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", prompt)
                    })
                })
            }

            val req = Request.Builder()
                .url(baseUrl)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val bodyStr = resp.body?.string().orEmpty()
                val reply = JSONObject(bodyStr)
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .trim()
                    .uppercase()
                when {
                    reply.contains("USEFUL") -> true
                    reply.contains("SPAM") -> false
                    else -> null
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
