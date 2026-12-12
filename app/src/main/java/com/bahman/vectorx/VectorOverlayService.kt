package com.bahman.vectorx

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.FrameLayout
import android.widget.TextView

class VectorOverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private var bubble: View? = null
    private lateinit var params: WindowManager.LayoutParams
    private var downX = 0f; private var downY = 0f; private var startX = 0; private var startY = 0

    override fun onCreate() {
        super.onCreate()
        val channelId = "vector_companion"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "Vector companion", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channelId).setContentTitle("Vector X فعال است").setSmallIcon(android.R.drawable.ic_dialog_info).build() else Notification.Builder(this).setContentTitle("Vector X فعال است").setSmallIcon(android.R.drawable.ic_dialog_info).build()
        startForeground(7, notification)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showFace()
    }

    private fun showFace() {
        val face = FrameLayout(this)
        val bg = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.rgb(25, 32, 48)); setStroke(3, Color.rgb(80, 190, 255)) }
        face.background = bg
        val eyes = TextView(this).apply { text = "●  ●"; textSize = 23f; setTextColor(Color.rgb(80, 220, 255)); gravity = Gravity.CENTER }
        face.addView(eyes, FrameLayout.LayoutParams(150, 100, Gravity.CENTER))
        params = WindowManager.LayoutParams(160, 110, if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = 20; y = 220 }
        face.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { downX = event.rawX; downY = event.rawY; startX = params.x; startY = params.y; true }
                MotionEvent.ACTION_MOVE -> { params.x = startX + (event.rawX - downX).toInt(); params.y = startY + (event.rawY - downY).toInt(); windowManager.updateViewLayout(face, params); true }
                MotionEvent.ACTION_UP -> {
                    if (kotlin.math.abs(event.rawX - downX) < 8 && kotlin.math.abs(event.rawY - downY) < 8) eyes.text = if (eyes.text == "●  ●") "◕  ◕" else "●  ●"
                    val metrics = resources.displayMetrics
                    params.x = if (params.x + face.width / 2 < metrics.widthPixels / 2) 0 else metrics.widthPixels - face.width
                    windowManager.updateViewLayout(face, params); true
                }
                else -> true
            }
        }
        bubble = face
        windowManager.addView(face, params)
    }

    override fun onDestroy() { bubble?.let { windowManager.removeView(it) }; bubble = null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
