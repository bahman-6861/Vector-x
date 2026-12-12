package com.bahman.vectorx

import android.app.*
import android.content.*
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.*
import android.widget.*
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.*

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val prefs by lazy { getSharedPreferences("vector_private", MODE_PRIVATE) }
    private val worker = Executors.newSingleThreadExecutor()
    private var tts: TextToSpeech? = null
    private lateinit var face: VectorFace
    private lateinit var status: TextView
    private lateinit var chat: TextView
    private lateinit var input: EditText
    private var mood = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 12)
            setBackgroundColor(Color.rgb(7, 14, 27))
        }
        root.addView(TextView(this).apply {
            text = "VECTOR X  •  نسخه ۲"; textSize = 22f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(91, 220, 255))
        })
        face = VectorFace()
        root.addView(face, LinearLayout.LayoutParams(-1, 0, 1.1f))
        status = TextView(this).apply {
            text = "سلام! من وکتور ایکس هستم."; gravity = Gravity.CENTER
            textSize = 15f; setTextColor(Color.WHITE)
        }
        root.addView(status)
        val actions = LinearLayout(this).apply { gravity = Gravity.CENTER }
        actions.addView(actionButton("بینایی خصوصی") { startActivity(Intent(this@MainActivity, FaceDetectionActivity::class.java)) })
        actions.addView(actionButton("حباب شناور") { enableBubble() })
        actions.addView(actionButton("تنظیمات") { settings() })
        root.addView(actions)
        chat = TextView(this).apply {
            text = "وکتور: آماده‌ام باهات حرف بزنم."; textSize = 14f
            setTextColor(Color.rgb(160, 220, 245)); setPadding(10, 12, 10, 12)
        }
        root.addView(ScrollView(this).apply { addView(chat) }, LinearLayout.LayoutParams(-1, 0, .8f))
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply {
            hint = "پیامت را بنویس..."; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            setSingleLine(true); setBackgroundColor(Color.rgb(25, 40, 60))
        }
        row.addView(input, LinearLayout.LayoutParams(0, 52, 1f))
        row.addView(actionButton("ارسال") { send() })
        row.addView(actionButton("🎙") { listen() })
        root.addView(row)
        setContentView(root)
    }

    private fun actionButton(label: String, click: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; textSize = 12f; setOnClickListener { click() }
    }

    private fun enableBubble() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            status.text = "اجازه نمایش روی برنامه‌های دیگر را فعال کن و دوباره بزن."
            return
        }
        ContextCompat.startForegroundService(this, Intent(this, VectorOverlayService::class.java))
        status.text = "وکتور شناور فعال شد."
    }

    private fun send() {
        val message = input.text.toString().trim()
        if (message.isEmpty()) return
        input.text.clear(); append("تو", message)
        mood = 2; face.invalidate(); status.text = "دارم فکر می‌کنم..."
        val key = prefs.getString("api_key", "").orEmpty()
        worker.execute {
            val result = if (key.isNotBlank()) onlineReply(key, message) ?: localReply(message) else localReply(message)
            runOnUiThread {
                append("وکتور", result); status.text = "گوش می‌دهم."
                mood = 1; face.invalidate()
                tts?.speak(result, TextToSpeech.QUEUE_FLUSH, null, "vector-reply")
            }
        }
    }

    private fun append(who: String, value: String) { chat.append("\n\n$who: $value") }

    private fun localReply(text: String): String {
        val s = text.lowercase(Locale("fa"))
        return when {
            "سلام" in s || "درود" in s -> "سلام رفیق! خوشحالم برگشتی."
            "خوبی" in s -> "من آماده‌ام و حالم خوبه! تو چطوری؟"
            "اسمت" in s || "کی هستی" in s -> "من Vector X هستم؛ همراه فارسی‌زبان تو."
            "خداحافظ" in s -> "فعلاً! هر وقت خواستی من اینجام."
            "ممنون" in s || "مرسی" in s -> "قربونت! خوشحالم کمک می‌کنم."
            else -> "فرمانت رو گرفتم: «$text». برای پاسخ هوشمندتر، اتصال آنلاین رو در تنظیمات فعال کن."
        }
    }

    private fun onlineReply(key: String, prompt: String): String? {
        var c: HttpURLConnection? = null
        return try {
            val endpoint = prefs.getString("api_url", "https://api.openai.com/v1/chat/completions")!!
            val model = prefs.getString("model", "gpt-4o-mini")!!
            c = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 12000; readTimeout = 20000; doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $key")
            }
            val msgs = JSONArray()
            msgs.put(JSONObject().put("role", "system").put("content", "تو Vector X هستی. فارسی روان و صمیمی ایران پاسخ بده."))
            msgs.put(JSONObject().put("role", "user").put("content", prompt))
            c.outputStream.use { it.write(JSONObject().put("model", model).put("messages", msgs).toString().toByteArray()) }
            if (c.responseCode !in 200..299) return null
            JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                .optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                ?.takeIf { it.isNotBlank() }
        } catch (_: Exception) { null } finally { c?.disconnect() }
    }

    private fun settings() {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 8, 20, 0) }
        val endpoint = EditText(this).apply { hint = "نشانی API"; setSingleLine(); setText(prefs.getString("api_url", "https://api.openai.com/v1/chat/completions")) }
        val model = EditText(this).apply { hint = "مدل"; setSingleLine(); setText(prefs.getString("model", "gpt-4o-mini")) }
        val key = EditText(this).apply {
            hint = "کلید API (فقط روی گوشی)"; setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(prefs.getString("api_key", ""))
        }
        panel.addView(endpoint); panel.addView(model); panel.addView(key)
        AlertDialog.Builder(this).setTitle("تنظیم هوش آنلاین").setView(panel)
            .setPositiveButton("ذخیره") { _, _ ->
                prefs.edit().putString("api_url", endpoint.text.toString()).putString("model", model.text.toString()).putString("api_key", key.text.toString()).apply()
            }.setNegativeButton("بستن", null).show()
    }

    private fun listen() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
        }
        try { startActivityForResult(i, 55) } catch (_: Exception) { status.text = "تشخیص گفتار در این گوشی در دسترس نیست." }
    }

    @Deprecated("Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 55 && resultCode == RESULT_OK) {
            input.setText(data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty())
            send()
        }
    }

    override fun onInit(code: Int) { if (code == TextToSpeech.SUCCESS) tts?.language = Locale("fa", "IR") }
    override fun onDestroy() { worker.shutdownNow(); tts?.shutdown(); super.onDestroy() }

    inner class VectorFace : View(this@MainActivity) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val began = System.currentTimeMillis()
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0 || h <= 0) return
            val t = (System.currentTimeMillis() - began) / 1000f
            p.color = Color.rgb(13, 30, 50); c.drawRoundRect(4f, 4f, w-4, h-4, 48f, 48f, p)
            p.color = Color.rgb(27, 55, 80); c.drawRoundRect(w*.08f, h*.1f, w*.92f, h*.82f, 45f, 45f, p)
            val blink = if (t % 4.2f < .12f) .08f else 1f
            p.color = Color.rgb(88, 225, 255)
            val eyeH = h*.13f*blink; val shift = sin(t*.8f)*w*.015f
            c.drawRoundRect(w*.22f+shift, h*.35f-eyeH, w*.43f+shift, h*.35f+eyeH, 30f, 30f, p)
            c.drawRoundRect(w*.57f+shift, h*.35f-eyeH, w*.78f+shift, h*.35f+eyeH, 30f, 30f, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 6f
            val mouth = RectF(w*.4f, h*.48f, w*.6f, h*.65f)
            if (mood == 1) c.drawArc(mouth, 15f, 150f, false, p)
            else if (mood == 2) c.drawOval(RectF(w*.46f,h*.52f,w*.54f,h*.62f), p)
            else c.drawLine(w*.44f,h*.57f,w*.56f,h*.57f,p)
            p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.textSize = 16f
            c.drawText("VECTOR X", w/2, h*.91f, p)
            postInvalidateDelayed(80)
        }
    }
}
