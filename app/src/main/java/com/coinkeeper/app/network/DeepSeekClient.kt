package com.coinkeeper.app.network

import android.graphics.Bitmap
import android.util.Base64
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
    val type: String, // "balance" or "withdraw"
    val coins: Int = 0,
    val cash: Double = 0.0,
    val withdrawAmount: Double = 0.0,
    val rawText: String = ""
)

object DeepSeekClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun analyzeScreenshot(
        bitmap: Bitmap,
        isWithdrawPage: Boolean,
        apiKey: String,
        baseUrl: String,
        model: String
    ): Result<VisionResult> = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(Exception("请先在设置中填入 DeepSeek API Key"))
            }

            val processed: Bitmap = if (isWithdrawPage) {
                val targetW = bitmap.width.coerceAtMost(720)
                val targetH = (bitmap.height * (targetW.toFloat() / bitmap.width)).toInt().coerceAtLeast(100)
                Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
            } else {
                val cropHeight = (bitmap.height * 0.35f).toInt().coerceAtLeast(120)
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, cropHeight)
            }

            val baos = ByteArrayOutputStream()
            processed.compress(Bitmap.CompressFormat.JPEG, 75, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (processed != bitmap) {
                processed.recycle()
            }

            val prompt = listOf(
                "你是手机刷金币App的记账视觉助手。请判断这张截图是【余额福利页】还是【提现页/提现成功页】。",
                "1) 如果是余额福利页，只提取顶部主资产区的当前金币余额和现金余额（元），忽略下方任务奖励数字。",
                "严格返回JSON：{\"type\":\"balance\",\"coins\":8790,\"cash\":4.93,\"withdrawAmount\":0}",
                "2) 如果是提现申请/提现成功/已到账页面，提取本次提现的金额（元）。",
                "严格返回JSON：{\"type\":\"withdraw\",\"coins\":0,\"cash\":0,\"withdrawAmount\":15.00}",
                "严格只输出一段合法JSON，不要Markdown代码块或任何解释。"
            ).joinToString("")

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
                val type = parsed.optString("type", "balance")
                Result.success(
                    VisionResult(
                        type = type,
                        coins = parsed.optInt("coins", 0),
                        cash = parsed.optDouble("cash", 0.0),
                        withdrawAmount = parsed.optDouble("withdrawAmount", 0.0),
                        rawText = msg
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
