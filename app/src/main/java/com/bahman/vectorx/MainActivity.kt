package com.bahman.vectorx

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.MotionEvent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.sin
import kotlin.math.max
import kotlin.math.abs

class MainActivity : Activity(), TextToSpeech.OnInitListener, SensorEventListener {
    private val prefs by lazy { getSharedPreferences("vector_x_private", Context.MODE_PRIVATE) }
    private val executor = Executors.newSingleThreadExecutor()
    private var tts: TextToSpeech? = null
    private lateinit var status: TextView
    private lateinit var face: VectorFace
    private lateinit var transcript: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private var mood = Mood.IDLE
    private lateinit var sensorManager: SensorManager
    private var lastMotionAt = 0L
    private var lastTouchAt = 0L
    private val history = mutableListOf<Pair<String, String>>()
    private enum class Mood { IDLE, LISTENING, THINKING, HAPPY, SAD, TALKING }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 13, 25)
        window.navigationBarColor = Color.rgb(7, 13, 25)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        loadHistory()
        tts = TextToSpeech(this, this)
        buildInterface()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        if (history.isEmpty()) addMessage("Vector X", "سلام! من وکتور ایکس هستم. می‌توانیم فارسی صحبت کنیم. برای هوش آنلاین، کلید API خودت را از تنظیمات وارد کن؛ فرمان‌های پایه بدون آن هم کار می‌کنند.")
        else history.takeLast(12).forEach { (role, text) -> addMessage(if (role == "user") "تو" else "Vector X", text) }
    }


    private fun enableFloatingBuddy() {
        if (Settings.canDrawOverlays(this)) {
            startService(Intent(this, VectorOverlayService::class.java))
            Toast.makeText(this, "وکتور شناور فعال شد.", Toast.LENGTH_SHORT).show()
        } else {
            AlertDialog.Builder(this)
                .setTitle("اجازه نمایش روی برنامه‌ها")
                .setMessage("برای اینکه چهره Vector X روی برنامه‌های دیگر هم دیده شود، اجازه «نمایش روی سایر برنامه‌ها» را فعال کن. بعد به Vector X برگرد و دوباره روی حباب شناور بزن.")
                .setPositiveButton("رفتن به تنظیمات") { _, _ ->
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    startActivity(intent)
                }
                .setNegativeButton("فعلاً نه", null)
                .show()
        }
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(14), dp(18), dp(12))
            clipToPadding = false
            setBackgroundColor(Color.rgb(7, 13, 25))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(TextView(this).apply {
            text = "VECTOR X"; textSize = 23f; setTextColor(Color.rgb(110, 224, 255)); letterSpacing = 0.12f
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(smallButton("بینایی خصوصی") { startActivity(Intent(this, FaceDetectionActivity::class.java)) })
        header.addView(smallButton("حباب شناور") { enableFloatingBuddy() })
        header.addView(smallButton("⚙") { showSettings() })
        root.addView(header)
        face = VectorFace()
        face.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    face.setGaze(event.x / face.width.coerceAtLeast(1), event.y / face.height.coerceAtLeast(1))
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) face.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val now = System.currentTimeMillis()
                    if (now - lastTouchAt > 450L) {
                        lastTouchAt = now
                        mood = Mood.HAPPY
                        face.invalidate()
                        status.text = "لمست منو! 😊"
                        face.postDelayed({ if (mood == Mood.HAPPY) { mood = Mood.IDLE; status.text = "آماده‌ام؛ با من حرف بزن."; face.invalidate() } }, 1300L)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> true
            }
        }
        root.addView(face, LinearLayout.LayoutParams(-1, 0, 0.88f).apply { topMargin = dp(6); bottomMargin = dp(4) })
        status = TextView(this).apply {
            text = "آماده‌ام؛ با من حرف بزن."; textSize = 14f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(160, 205, 230)); setPadding(dp(4), dp(5), dp(4), dp(8))
        }
        root.addView(status)
        scroll = ScrollView(this).apply { isFillViewport = false; setBackgroundColor(Color.rgb(14, 23, 39)) }
        transcript = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12, 10, 12, 10) }
        scroll.addView(transcript)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1.12f).apply { bottomMargin = dp(9) })
        scroll.clipToPadding = false
        scroll.isVerticalScrollBarEnabled = false
        val composer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply {
            hint = "پیامت را بنویس..."; textSize = 15f; isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_SEND
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setPadding(dp(12), dp(2), dp(12), dp(2))
            setBackgroundColor(Color.rgb(26, 39, 59))
            setOnEditorActionListener { _, action, _ -> if (action == EditorInfo.IME_ACTION_SEND) { sendTypedMessage(); true } else false }
        }
        composer.addView(input, LinearLayout.LayoutParams(0, dp(52), 1f))
        composer.addView(smallButton("➤") { sendTypedMessage() })
        composer.addView(smallButton("🎙") { listen() })
        root.addView(composer)
        root.addView(TextView(this).apply {
            text = "حافظه و کلید API روی همین دستگاه نگهداری می‌شوند."; textSize = 10f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(105, 130, 155)); setPadding(0, dp(7), 0, 0)
        })
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.also { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    override fun onPause() {
        sensorManager.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!::face.isInitialized || event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
        val rotation = FloatArray(9)
        val orientation = FloatArray(3)
        SensorManager.getRotationMatrixFromVector(rotation, event.values)
        SensorManager.getOrientation(rotation, orientation)
        face.setTilt(orientation[2], orientation[1])
        val now = System.currentTimeMillis()
        if (now - lastMotionAt > 1100L && (abs(orientation[2]) > 0.62f || abs(orientation[1]) > 0.72f)) {
            lastMotionAt = now
            mood = Mood.HAPPY
            status.text = "وای! تکونم دادی!"
            face.invalidate()
            face.postDelayed({ if (mood == Mood.HAPPY) { mood = Mood.IDLE; status.text = "آماده‌ام؛ با من حرف بزن."; face.invalidate() } }, 1000L)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun smallButton(label: String, action: () -> Unit): Button =
        Button(this).apply { text = label; textSize = 13f; isAllCaps = false; setTextColor(Color.WHITE); setOnClickListener { action() } }

    private fun addMessage(who: String, message: String) {
        transcript.addView(TextView(this).apply {
            text = "$who: $message"; textSize = 14f
            setTextColor(if (who == "تو") Color.rgb(190, 215, 235) else Color.rgb(130, 225, 255))
            setPadding(5, 7, 5, 7)
        })
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendTypedMessage() {
        val message = input.text.toString().trim()
        if (message.isEmpty()) return
        input.setText("")
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input.windowToken, 0)
        handleMessage(message)
    }

    private fun handleMessage(message: String) {
        addMessage("تو", message)
        history.add("user" to message)
        trimHistory()
        saveHistory()
        mood = Mood.THINKING
        face.invalidate()
        status.text = "دارم فکر می‌کنم..."
        val key = prefs.getString("api_key", "").orEmpty()
        if (key.isNotBlank()) {
            executor.execute {
                val answer = requestOnline(key)
                runOnUiThread {
                    if (answer != null) deliverAnswer(answer, Mood.HAPPY)
                    else deliverAnswer(localReply(message) + "\n(ارتباط آنلاین برقرار نشد؛ پاسخ محلی)", Mood.IDLE)
                }
            }
        } else {
            executor.execute { val answer = localReply(message); runOnUiThread { deliverAnswer(answer, Mood.HAPPY) } }
        }
    }

    private fun deliverAnswer(answer: String, expression: Mood) {
        addMessage("Vector X", answer)
        history.add("assistant" to answer)
        trimHistory()
        saveHistory()
        mood = expression
        face.invalidate()
        status.text = "گوش می‌دهم..."
        tts?.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "vector-reply")
    }

    private fun localReply(raw: String): String {
        val s = raw.lowercase(Locale("fa"))
        val rememberedName = prefs.getString("user_name", "").orEmpty()
        val match = Regex("(?:اسم من|نام من|منو)\\s+([\\p{L}‌]+)").find(raw)
        if (match != null) {
            val name = match.groupValues[1]
            prefs.edit().putString("user_name", name).apply()
            return "خوشبختم $name! اسمت را در حافظه همین گوشی نگه داشتم."
        }
        if (s.contains("سلام") || s.contains("درود")) return if (rememberedName.isNotBlank()) "سلام $rememberedName جان! خوشحالم برگشتی." else "سلام رفیق! چه خبر؟"
        if (s.contains("اسمت") || s.contains("کی هستی")) return "من Vector X هستم؛ یک همراه فارسی‌زبان که هنوز در حال رشد و یادگیری است."
        if (s.contains("خوبی") || s.contains("چه خبر")) return "من آماده‌ام و حواسم به توست! تو چطوری؟"
        if (s.contains("اسم من") || s.contains("نام من")) return "دوست دارم اسمت را به خاطر بسپارم؛ لطفاً بگو «اسم من ... است»."
        if (s.contains("یادت") || s.contains("یادته")) return if (rememberedName.isNotBlank()) "یادم هست اسمت $rememberedName است. گفت‌وگوهای اخیر هم روی گوشی ذخیره می‌شوند." else "گفت‌وگوهای اخیر را روی گوشی نگه می‌دارم؛ حافظه بلندمدت پیشرفته‌ام هنوز کامل نشده."
        if (s.contains("خداحافظ") || s.contains("فعلا")) return "فعلاً! هر وقت خواستی من اینجا هستم."
        if (s.contains("ممنون") || s.contains("مرسی")) return "قربونت! خوشحالم که می‌توانم کمکت کنم."
        if (s.contains("ناراحت") || s.contains("غمگین")) return "متأسفم که حالت خوب نیست. اگر دوست داری برام بگو چی شده؛ گوش می‌دهم."
        if (s.contains("کمک")) return "می‌توانی با من صوتی یا نوشتاری حرف بزنی. برای پاسخ‌های هوشمندتر، از تنظیمات کلید API سازگار با OpenAI را اضافه کن."
        return "این فرمان را دریافت کردم: «$raw». در حالت آفلاین هنوز پاسخ‌های عمومی محدودی دارم. با فعال‌کردن اتصال هوشمند، می‌توانم طبیعی‌تر پاسخ بدهم."
    }

    private fun requestOnline(key: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val endpoint = prefs.getString("api_url", "https://api.openai.com/v1/chat/completions").orEmpty().trim()
            val model = prefs.getString("model", "gpt-4o-mini").orEmpty().trim()
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 15000; readTimeout = 25000; doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $key")
            }
            val messages = JSONArray()
            messages.put(JSONObject().put("role", "system").put("content", "تو Vector X هستی، یک ربات همراه فارسی‌زبان، صمیمی، دقیق و ایمن. همیشه فارسی روان ایران پاسخ بده. پاسخ‌ها طبیعی و متناسب با سؤال باشند. ادعای انجام کارهایی که انجام نداده‌ای نکن."))
            history.takeLast(12).forEach { (role, content) -> messages.put(JSONObject().put("role", role).put("content", content)) }
            val body = JSONObject().put("model", model).put("messages", messages).put("temperature", 0.7)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (code !in 200..299) return null
            JSONObject(response).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                ?.optString("content")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) { null } finally { connection?.disconnect() }
    }

    private fun trimHistory() { while (history.size > 24) history.removeAt(0) }

    private fun saveHistory() {
        val array = JSONArray()
        history.forEach { (role, content) -> array.put(JSONObject().put("role", role).put("content", content)) }
        prefs.edit().putString("history", array.toString()).apply()
    }

    private fun loadHistory() {
        try {
            val array = JSONArray(prefs.getString("history", "[]"))
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                history.add(item.optString("role") to item.optString("content"))
            }
        } catch (_: Exception) { history.clear() }
    }

    private fun showSettings() {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 8, 22, 0) }
        val endpoint = EditText(this).apply { hint = "نشانی API"; setSingleLine(true); setText(prefs.getString("api_url", "https://api.openai.com/v1/chat/completions")) }
        val model = EditText(this).apply { hint = "نام مدل"; setSingleLine(true); setText(prefs.getString("model", "gpt-4o-mini")) }
        val key = EditText(this).apply {
            hint = "کلید API (روی گوشی ذخیره می‌شود)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true); setText(prefs.getString("api_key", ""))
        }
        panel.addView(TextView(this).apply { text = "اتصال هوش آنلاین (سازگار با OpenAI)"; setTextColor(Color.WHITE); textSize = 16f })
        panel.addView(endpoint); panel.addView(model); panel.addView(key)
        AlertDialog.Builder(this).setTitle("تنظیمات Vector X").setView(panel)
            .setPositiveButton("ذخیره") { _, _ ->
                prefs.edit().putString("api_url", endpoint.text.toString().trim().ifBlank { "https://api.openai.com/v1/chat/completions" })
                    .putString("model", model.text.toString().trim().ifBlank { "gpt-4o-mini" })
                    .putString("api_key", key.text.toString().trim()).apply()
                Toast.makeText(this, "تنظیمات روی گوشی ذخیره شد.", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("پاک‌کردن حافظه") { _, _ ->
                prefs.edit().remove("history").remove("user_name").apply()
                history.clear(); transcript.removeAllViews(); addMessage("Vector X", "حافظه گفت‌وگو پاک شد.")
            }.setNegativeButton("بستن", null).show()
    }

    private fun listen() {
        mood = Mood.LISTENING; face.invalidate(); status.text = "دارم گوش می‌دهم..."
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "با Vector X صحبت کن")
        }
        try { startActivityForResult(intent, 41) } catch (_: Exception) {
            mood = Mood.IDLE; face.invalidate(); status.text = "تشخیص گفتار در دسترس نیست."
            Toast.makeText(this, "می‌توانی پیام را تایپ کنی.", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated by Android; retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41) {
            if (resultCode == RESULT_OK) {
                val words = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
                if (words.isNotBlank()) handleMessage(words)
            } else { mood = Mood.IDLE; face.invalidate(); status.text = "هر وقت آماده‌ای صحبت کن." }
        }
    }

    override fun onInit(code: Int) {
        if (code == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("fa", "IR"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED)
                status.text = "صدای فارسی در موتور گفتار گوشی نصب نیست؛ متن همچنان کار می‌کند."
        }
    }

    override fun onDestroy() {
        sensorManager.unregisterListener(this)
        tts?.stop(); tts?.shutdown(); executor.shutdownNow(); super.onDestroy()
    }

    inner class VectorFace : View(this@MainActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val start = System.currentTimeMillis()
        private var tiltX = 0f
        private var tiltY = 0f
        private var gazeX = 0f
        private var gazeY = 0f
        fun setTilt(x: Float, y: Float) { tiltX = x.coerceIn(-0.75f, 0.75f); tiltY = y.coerceIn(-0.75f, 0.75f); invalidate() }
        fun setGaze(x: Float, y: Float) { gazeX = ((x - 0.5f) * 2f).coerceIn(-1f, 1f); gazeY = ((y - 0.46f) * 2f).coerceIn(-1f, 1f); invalidate() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val t = (System.currentTimeMillis() - start) / 1000f
            val blinkPhase = (t % 4.1f) / 4.1f
            val blink = if (blinkPhase < 0.075f) sin((blinkPhase / 0.075f) * Math.PI).toFloat() else 0f
            val bob = sin(t * 1.25f) * h * 0.008f
            val cy = h * 0.46f + bob
            val eyeW = w * 0.23f
            val baseEye = h * when (mood) { Mood.SAD -> 0.095f; Mood.THINKING -> 0.125f; else -> 0.155f }
            val eyeH = max(5f, baseEye * (1f - 0.94f * blink))
            val look = (if (mood == Mood.THINKING) sin(t * 2.5f) * 0.018f else sin(t * 0.7f) * 0.009f) * w + tiltX * w * 0.035f + gazeX * w * 0.035f
            val lookY = (tiltY * h * 0.025f + gazeY * h * 0.025f)
            paint.color = Color.rgb(13, 25, 43)
            canvas.drawRoundRect(RectF(3f, 3f, w-3f, h-3f), 38f, 38f, paint)
            paint.color = Color.rgb(23, 47, 70)
            canvas.drawRoundRect(RectF(w*.08f, h*.12f, w*.92f, h*.82f), 52f, 52f, paint)
            paint.color = Color.argb(55, 60, 220, 255)
            canvas.drawRoundRect(RectF(w*.15f, h*.2f, w*.85f, h*.75f), 45f, 45f, paint)
            paint.color = if (mood == Mood.SAD) Color.rgb(105, 190, 255) else Color.rgb(88, 225, 255)
            val left = RectF(w*.20f+look, cy-eyeH+lookY, w*.20f+eyeW+look, cy+eyeH+lookY)
            val right = RectF(w*.57f+look, cy-eyeH+lookY, w*.57f+eyeW+look, cy+eyeH+lookY)
            canvas.drawRoundRect(left, 38f, 38f, paint); canvas.drawRoundRect(right, 38f, 38f, paint)
            paint.color = Color.WHITE
            val pupil = max(3f, eyeH*.18f)
            canvas.drawCircle(left.centerX()+eyeW*.12f, cy+lookY, pupil, paint)
            canvas.drawCircle(right.centerX()+eyeW*.12f, cy, pupil, paint)
            paint.color = Color.rgb(88, 225, 255); paint.style = Paint.Style.STROKE; paint.strokeWidth = 7f
            val mouth = RectF(w*.39f, cy+h*.13f, w*.61f, cy+h*.33f)
            when (mood) {
                Mood.HAPPY -> canvas.drawArc(mouth, 15f, 150f, false, paint)
                Mood.SAD -> canvas.drawArc(mouth, 195f, 150f, false, paint)
                Mood.LISTENING -> canvas.drawOval(RectF(w*.46f, cy+h*.18f, w*.54f, cy+h*.30f), paint)
                Mood.TALKING -> canvas.drawOval(RectF(w*.44f, cy+h*.18f, w*.56f, cy+h*.31f), paint)
                else -> canvas.drawLine(w*.44f, cy+h*.23f, w*.56f, cy+h*.23f, paint)
            }
            paint.style = Paint.Style.FILL; paint.textSize = 15f; paint.textAlign = Paint.Align.CENTER; paint.color = Color.LTGRAY
            val label = when (mood) {
                Mood.LISTENING -> "I'm listening"; Mood.THINKING -> "Thinking..."
                Mood.HAPPY -> "Hello, friend!"; Mood.SAD -> "I'm here"; Mood.TALKING -> "Speaking..."; else -> "Vector X"
            }
            canvas.drawText(label, w/2f, h*.91f, paint)
            postInvalidateDelayed(70L)
        }
    }
}
