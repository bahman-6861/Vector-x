package com.bahman.vectorx

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import android.graphics.RectF
import java.util.Locale
import kotlin.math.sin

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private lateinit var status: TextView
    private lateinit var face: VectorFace
    private var mood = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 32, 24, 24)
            setBackgroundColor(Color.rgb(12, 18, 30))
        }
        face = VectorFace()
        root.addView(face, LinearLayout.LayoutParams(-1, 0, 1f))
        val title = TextView(this).apply { text = "VECTOR X"; textSize = 25f; setTextColor(Color.WHITE); gravity = Gravity.CENTER }
        root.addView(title)
        status = TextView(this).apply { text = "سلام! من آماده‌ام."; textSize = 17f; setTextColor(Color.rgb(180, 220, 255)); gravity = Gravity.CENTER; setPadding(8, 16, 8, 16) }
        root.addView(status)
        root.addView(Button(this).apply { text = "🎙 صحبت با من"; textSize = 18f; setOnClickListener { listen() } }, LinearLayout.LayoutParams(-1, 58))
        root.addView(Button(this).apply { text = "✨ تغییر حالت چهره"; setOnClickListener { mood = (mood + 1) % 4; face.invalidate() } }, LinearLayout.LayoutParams(-1, 54))
        setContentView(root)
    }

    override fun onInit(code: Int) { if (code == TextToSpeech.SUCCESS) tts?.language = Locale("fa", "IR") }

    private fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "با من صحبت کن")
        }
        try { startActivityForResult(intent, 41) } catch (_: Exception) { status.text = "تشخیص گفتار در دسترس نیست." }
    }

    @Deprecated("Deprecated by Android; retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41 && resultCode == RESULT_OK) {
            val words = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            val s = words.lowercase(Locale("fa"))
            mood = when { s.contains("سلام") -> 0; s.contains("خسته") -> 2; s.contains("ناراحت") -> 3; else -> 1 }
            val reply = when {
                s.contains("سلام") -> "سلام! خوشحالم که با من حرف می‌زنی."
                s.contains("اسمت") -> "من وکتور ایکس هستم."
                s.contains("خوبی") -> "من خوبم و آماده‌ام باهات وقت بگذرونم!"
                s.contains("خداحافظ") -> "فعلاً، مراقب خودت باش."
                else -> "شنیدم چی گفتی! هنوز دارم یاد می‌گیرم. دوباره برام توضیح بده."
            }
            face.invalidate()
            status.text = "تو: $words\nمن: $reply"
            tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "vector-reply")
        }
    }

    override fun onDestroy() { tts?.stop(); tts?.shutdown(); super.onDestroy() }

    inner class VectorFace : View(this@MainActivity) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c: Canvas) {
            super.onDraw(c)
            val w = width.toFloat()
            val h = height.toFloat()
            val y = h * 0.46f
            val phase = (System.currentTimeMillis() % 3600L).toFloat() / 3600f
            val blink = if (phase < 0.10f) sin((phase / 0.10f) * Math.PI).toFloat() else 0f
            val baseEyeH = if (mood == 2) h * 0.075f else h * 0.16f
            val eyeH = baseEyeH * (1f - 0.94f * blink).coerceAtLeast(0.06f)
            val drift = (sin(phase * 2.0 * Math.PI).toFloat()) * w * 0.008f

            p.color = Color.rgb(18, 29, 47)
            c.drawRoundRect(RectF(8f, 8f, w - 8f, h - 8f), 44f, 44f, p)

            p.color = Color.rgb(85, 220, 255)
            c.drawRoundRect(RectF(w*.18f + drift, y-eyeH, w*.43f + drift, y+eyeH), 34f, 34f, p)
            c.drawRoundRect(RectF(w*.57f + drift, y-eyeH, w*.82f + drift, y+eyeH), 34f, 34f, p)

            p.color = Color.rgb(85, 220, 255)
            p.strokeWidth = 8f
            p.style = Paint.Style.STROKE
            val mouth = RectF(w*.38f, y+h*.12f, w*.62f, y+h*.34f)
            if (mood == 0) c.drawArc(mouth, 10f, 160f, false, p)
            else if (mood == 3) c.drawArc(mouth, 190f, 160f, false, p)
            else c.drawLine(w*.43f, y+h*.22f, w*.57f, y+h*.22f, p)

            p.style = Paint.Style.FILL
            p.textSize = 18f
            p.textAlign = Paint.Align.CENTER
            p.color = Color.LTGRAY
            c.drawText("I'm here!", w/2f, h*.86f, p)

            // Keep the face alive: blink and make a tiny idle eye movement.
            postInvalidateDelayed(45L)
        }
    }
}