package com.bahman.vectorx

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Privacy-first face presence detection.
 * Frames are analyzed in memory on-device only. No capture, file writes,
 * network calls, uploads, or face identity database exist in this activity.
 */
class FaceDetectionActivity : Activity() {
    private lateinit var previewView: PreviewView
    private lateinit var status: TextView
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var detector: FaceDetector
    private var cameraProvider: ProcessCameraProvider? = null
    private var started = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .enableTracking()
            .build()
        detector = FaceDetection.getClient(options)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(7, 13, 25))
            setPadding(16, 16, 16, 16)
        }
        val title = TextView(this).apply {
            text = "بینایی خصوصی Vector X"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(110, 224, 255))
        }
        val privacy = TextView(this).apply {
            text = "پردازش فقط روی همین گوشی انجام می‌شود. هیچ عکس یا ویدیویی ذخیره یا ارسال نمی‌شود. این بخش فقط چهره‌ها را در تصویر زنده تشخیص می‌دهد."
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY)
            setPadding(4, 12, 4, 12)
        }
        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        status = TextView(this).apply {
            text = "دوربین خاموش است."
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(4, 12, 4, 12)
        }
        val close = Button(this).apply {
            text = "خاموش‌کردن دوربین و بستن"
            isAllCaps = false
            setOnClickListener { stopCamera(); finish() }
        }
        root.addView(title)
        root.addView(privacy)
        root.addView(previewView, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(status)
        root.addView(close)
        setContentView(root)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), REQUEST_CAMERA)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CAMERA) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startCamera()
            else {
                status.text = "بدون اجازه دوربین، قابلیت بینایی فعال نمی‌شود."
                previewView.postDelayed({ finish() }, 1800)
            }
        }
    }

    private fun startCamera() {
        if (started || isFinishing) return
        started = true
        status.text = "در حال آماده‌سازی دوربین محلی..."
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (isFinishing) return@addListener
            val provider = future.get()
            cameraProvider = provider
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(cameraExecutor) { imageProxy -> analyzeFrame(imageProxy) }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                runOnUiThread { status.text = "دوربین روشن است؛ فقط تشخیص چهره روی گوشی انجام می‌شود." }
            } catch (_: Exception) {
                runOnUiThread { status.text = "راه‌اندازی دوربین ناموفق بود." }
                stopCamera()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    @OptIn(ExperimentalGetImage::class)
    private fun analyzeFrame(imageProxy: androidx.camera.core.ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        detector.process(inputImage)
            .addOnSuccessListener { faces ->
                if (!isFinishing) runOnUiThread {
                    status.text = when (faces.size) {
                        0 -> "چهره‌ای دیده نمی‌شود."
                        1 -> "یک چهره شناسایی شد."
                        else -> "${faces.size} چهره شناسایی شد."
                    }
                }
            }
            .addOnFailureListener {
                if (!isFinishing) runOnUiThread { status.text = "تشخیص چهره موقتاً با خطا روبه‌رو شد." }
            }
            .addOnCompleteListener { imageProxy.close() }
    }

    private fun stopCamera() {
        cameraProvider?.unbindAll()
        cameraProvider = null
        started = false
        if (::status.isInitialized) status.text = "دوربین خاموش شد."
    }

    override fun onPause() {
        stopCamera()
        super.onPause()
    }

    override fun onDestroy() {
        stopCamera()
        if (::detector.isInitialized) detector.close()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_CAMERA = 702
    }
}