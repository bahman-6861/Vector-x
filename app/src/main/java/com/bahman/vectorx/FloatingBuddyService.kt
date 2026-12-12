package com.bahman.vectorx

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.abs

class FloatingBuddyService : Service() {
    private lateinit var windowManager: WindowManager
    private var bubble: FrameLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private val channelId = "vector_x_buddy"

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Vector X فعال است")
            .setContentText("برای بازکردن ربات، حباب شناور را لمس کن.")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(42, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(42, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE) {
            removeBubble()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (bubble == null) showBubble()
        return START_STICKY
    }

    private fun showBubble() {
        if (Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        val root = FrameLayout(this)
        val face = BuddyFace(this)
        root.addView(face, FrameLayout.LayoutParams(dp(76), dp(76), Gravity.BOTTOM or Gravity.START))
        val close = TextView(this).apply {
            text = "×"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(165, 55, 65))
            setOnClickListener {
                removeBubble()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        root.addView(close, FrameLayout.LayoutParams(dp(25), dp(25), Gravity.TOP or Gravity.END))
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                   else WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(
            dp(84), dp(84), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(180)
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragged = false
        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX; downY = event.rawY
                    startX = lp.x; startY = lp.y
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) + abs(dy) > dp(5)) dragged = true
                    lp.x = startX + dx
                    lp.y = startY + dy
                    windowManager.updateViewLayout(root, lp)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        startActivity(open)
                    }
                    true
                }
                else -> true
            }
        }
        try {
            windowManager.addView(root, lp)
            bubble = root
            params = lp
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun removeBubble() {
        bubble?.let { try { windowManager.removeView(it) } catch (_: Exception) {} }
        bubble = null
        params = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "Vector X شناور", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()

    override fun onDestroy() {
        removeBubble()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private class BuddyFace(context: Context) : View(context) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            p.color = Color.rgb(16, 34, 54)
            canvas.drawRoundRect(RectF(1f, 1f, w - 1f, h - 1f), w * .28f, w * .28f, p)
            p.color = Color.rgb(40, 100, 130)
            canvas.drawRoundRect(RectF(w*.08f, h*.12f, w*.92f, h*.88f), w*.23f, w*.23f, p)
            p.color = Color.rgb(100, 230, 255)
            canvas.drawRoundRect(RectF(w*.20f, h*.27f, w*.43f, h*.57f), w*.11f, w*.11f, p)
            canvas.drawRoundRect(RectF(w*.57f, h*.27f, w*.80f, h*.57f), w*.11f, w*.11f, p)
            p.color = Color.WHITE
            canvas.drawCircle(w*.34f, h*.42f, w*.035f, p)
            canvas.drawCircle(w*.71f, h*.42f, w*.035f, p)
            p.color = Color.rgb(100, 230, 255)
            p.style = Paint.Style.STROKE
            p.strokeWidth = w*.035f
            canvas.drawArc(RectF(w*.38f, h*.57f, w*.62f, h*.76f), 15f, 150f, false, p)
            p.style = Paint.Style.FILL
        }
    }

    companion object {
        const val ACTION_SHOW = "com.bahman.vectorx.SHOW_BUBBLE"
        const val ACTION_HIDE = "com.bahman.vectorx.HIDE_BUBBLE"
    }
}

// Floating companion overlay for user-controlled, draggable access across apps.
