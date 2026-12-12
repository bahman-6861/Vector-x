package com.bahman.vectorx

import android.Manifest
import androidx.activity.ComponentActivity
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.Executors

/** Live face-presence detection only. Frames stay in memory on this device. */
class FaceDetectionActivity : ComponentActivity() {
    private lateinit var preview: PreviewView
    private lateinit var status: TextView
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var detector: FaceDetector
    private var controller: LifecycleCameraController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        detector = FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST).enableTracking().build())
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(16,16,16,16); setBackgroundColor(Color.rgb(7,14,27))
        }
        root.addView(TextView(this).apply {
            text = "بینایی خصوصی Vector X"; textSize = 21f; gravity = Gravity.CENTER; setTextColor(Color.CYAN)
        })
        root.addView(TextView(this).apply {
            text = "تصویر فقط در حافظه موقت گوشی پردازش می‌شود؛ هیچ عکس یا ویدیویی ذخیره یا آپلود نمی‌شود. این نسخه حضور چهره را تشخیص می‌دهد، نه هویت اشخاص را."
            textSize = 14f; gravity = Gravity.CENTER; setTextColor(Color.LTGRAY); setPadding(4,12,4,12)
        })
        preview = PreviewView(this)
        root.addView(preview, LinearLayout.LayoutParams(-1,0,1f))
        status = TextView(this).apply { text = "در انتظار اجازه دوربین"; gravity = Gravity.CENTER; setTextColor(Color.WHITE) }
        root.addView(status)
        root.addView(Button(this).apply { text = "خاموش‌کردن دوربین"; setOnClickListener { stopCamera(); finish() } })
        setContentView(root)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        else ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 701)
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == 701 && results.firstOrNull() == PackageManager.PERMISSION_GRANTED) startCamera()
        else if (code == 701) { status.text = "اجازه دوربین داده نشد."; finish() }
    }

    private fun startCamera() {
        try {
            val c = LifecycleCameraController(this)
            c.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
            c.setImageAnalysisBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            c.setImageAnalysisAnalyzer(executor) { proxy ->
                val media = proxy.image
                if (media == null) { proxy.close(); return@setImageAnalysisAnalyzer }
                detector.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees))
                    .addOnSuccessListener { faces ->
                        if (!isFinishing) runOnUiThread {
                            status.text = when (faces.size) {
                                0 -> "چهره‌ای دیده نمی‌شود"
                                1 -> "یک چهره دیده شد"
                                else -> "${faces.size} چهره دیده شد"
                            }
                        }
                    }.addOnFailureListener {
                        if (!isFinishing) runOnUiThread { status.text = "خطا در تشخیص چهره" }
                    }.addOnCompleteListener { proxy.close() }
            }
            c.bindToLifecycle(this); controller = c; preview.controller = c
            status.text = "دوربین فعال است؛ پردازش فقط روی گوشی"
        } catch (_: Exception) { status.text = "دوربین در دسترس نیست"; stopCamera() }
    }

    private fun stopCamera() {
        controller?.clearImageAnalysisAnalyzer(); controller?.unbind(); controller = null
        if (::preview.isInitialized) preview.controller = null
    }
    override fun onPause() { stopCamera(); super.onPause() }
    override fun onDestroy() { stopCamera(); detector.close(); executor.shutdown(); super.onDestroy() }
}
