package com.bahman.vectorx

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.abs

class VectorOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private lateinit var params: WindowManager.LayoutParams
    private var downX=0f; private var downY=0f; private var originX=0; private var originY=0

    override fun onCreate() {
        super.onCreate()
        val channel = "vector_buddy"
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(channel, "Vector X", NotificationManager.IMPORTANCE_LOW))
        val notification = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, channel).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Vector X فعال است").setOngoing(true).build()
        else Notification.Builder(this).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Vector X فعال است").build()
        startForeground(23, notification)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createBubble()
    }

    private fun createBubble() {
        val face = FrameLayout(this)
        face.background = GradientDrawable().apply { shape=GradientDrawable.OVAL; setColor(Color.rgb(15,32,52)); setStroke(3,Color.rgb(70,210,255)) }
        val eyes = TextView(this).apply { text="●   ●"; textSize=22f; gravity=Gravity.CENTER; setTextColor(Color.rgb(90,225,255)) }
        face.addView(eyes, FrameLayout.LayoutParams(-1,-1))
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        params = WindowManager.LayoutParams(132,112,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT)
            .apply { gravity=Gravity.TOP or Gravity.START; x=12; y=220 }
        face.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX=e.rawX; downY=e.rawY; originX=params.x; originY=params.y; true }
                MotionEvent.ACTION_MOVE -> { params.x=originX+(e.rawX-downX).toInt(); params.y=originY+(e.rawY-downY).toInt(); wm.updateViewLayout(face,params); true }
                MotionEvent.ACTION_UP -> {
                    if (abs(e.rawX-downX)<9 && abs(e.rawY-downY)<9) eyes.text=if(eyes.text.toString().contains("◕")) "●   ●" else "◕   ◕"
                    val width=resources.displayMetrics.widthPixels
                    params.x=if(params.x+face.width/2<width/2) 0 else width-face.width
                    wm.updateViewLayout(face,params); true
                }
                else -> true
            }
        }
        bubble=face; wm.addView(face,params)
    }
    override fun onDestroy() { bubble?.let { wm.removeView(it) }; bubble=null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
