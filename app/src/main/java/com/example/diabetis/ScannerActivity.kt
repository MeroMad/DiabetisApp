package com.example.diabetis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.os.Bundle
import android.util.Size
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.common.InputImage
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class ScannerActivity : AppCompatActivity() {

    private lateinit var previewView: androidx.camera.view.PreviewView
    private val cameraExecutor = Executors.newSingleThreadExecutor()

    private val reqPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera() else {
            Toast.makeText(this, "Se necesita permiso de cámara", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        previewView = androidx.camera.view.PreviewView(this).also {
            it.layoutParams = androidx.appcompat.widget.LinearLayoutCompat.LayoutParams(
                androidx.appcompat.widget.LinearLayoutCompat.LayoutParams.MATCH_PARENT,
                androidx.appcompat.widget.LinearLayoutCompat.LayoutParams.MATCH_PARENT
            )
        }
        setContentView(previewView)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            reqPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val cameraProvider = providerFuture.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val analysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(1280, 720))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            val scanner = BarcodeScanning.getClient()
            val analyzer = SingleFileBarcodeAnalyzer(scanner) { digits ->
                setResult(RESULT_OK, Intent().putExtra("barcode", digits))
                finish()
            }

            analysis.setAnalyzer(cameraExecutor, analyzer)

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            } catch (e: Exception) {
                Toast.makeText(this, "Error cámara: ${e.message}", Toast.LENGTH_SHORT).show()
                finish()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }

    // ==========================
    //  ANALYZER (en el mismo archivo, sin API experimental)
    // ==========================
    private class SingleFileBarcodeAnalyzer(
        private val scanner: BarcodeScanner,
        private val onCode: (String) -> Unit
    ) : ImageAnalysis.Analyzer {

        private val delivered = AtomicBoolean(false)

        override fun analyze(proxy: ImageProxy) {
            if (delivered.get()) {
                proxy.close()
                return
            }

            try {
                val nv21 = yuv420888ToNv21(proxy)
                val image = InputImage.fromByteArray(
                    nv21,
                    proxy.width,
                    proxy.height,
                    proxy.imageInfo.rotationDegrees,
                    ImageFormat.NV21
                )

                scanner.process(image)
                    .addOnSuccessListener { barcodes ->
                        for (b in barcodes) {
                            val raw = b.rawValue ?: continue
                            val digits = raw.filter { it.isDigit() }
                            if (digits.length in 11..13) {
                                if (delivered.compareAndSet(false, true)) {
                                    onCode(digits)
                                }
                                break
                            }
                        }
                    }
                    .addOnFailureListener {
                        // Ignorar frame fallido
                    }
                    .addOnCompleteListener {
                        proxy.close()
                    }
            } catch (_: Throwable) {
                proxy.close()
            }
        }

        // ---- Utils: YUV_420_888 -> NV21 (maneja rowStride/pixelStride) ----
        private fun yuv420888ToNv21(proxy: ImageProxy): ByteArray {
            val width = proxy.width
            val height = proxy.height
            val ySize = width * height
            val uvSize = ySize / 2
            val out = ByteArray(ySize + uvSize) // NV21 = Y + VU

            val yPlane = proxy.planes[0]
            val uPlane = proxy.planes[1]
            val vPlane = proxy.planes[2]

            // Copiar Y
            copyPlane(yPlane.buffer, yPlane.rowStride, 1, width, height, out, 0)

            // Copiar UV -> NV21 (VU interleaved)
            val chromaWidth = width / 2
            val chromaHeight = height / 2
            val uBuffer = uPlane.buffer
            val vBuffer = vPlane.buffer
            val uvRowStride = uPlane.rowStride
            val uvPixelStride = uPlane.pixelStride // suele ser 2

            var offset = ySize
            val rowU = ByteArray(uPlane.rowStride)
            val rowV = ByteArray(vPlane.rowStride)

            for (row in 0 until chromaHeight) {
                uBuffer.position(row * uvRowStride)
                vBuffer.position(row * uvRowStride)

                uBuffer.get(rowU, 0, minOf(uvRowStride, uBuffer.remaining()))
                vBuffer.get(rowV, 0, minOf(uvRowStride, vBuffer.remaining()))

                var col = 0
                while (col < chromaWidth) {
                    val u = rowU[col * uvPixelStride]
                    val v = rowV[col * uvPixelStride]
                    out[offset++] = v // NV21 = V primero
                    out[offset++] = u
                    col++
                }
            }
            return out
        }

        private fun copyPlane(
            src: ByteBuffer,
            rowStride: Int,
            pixelStride: Int,
            width: Int,
            height: Int,
            out: ByteArray,
            outOffset: Int
        ) {
            var offset = outOffset
            val row = ByteArray(rowStride)

            for (y in 0 until height) {
                if (pixelStride == 1) {
                    // fila contigua
                    src.position(y * rowStride)
                    val len = minOf(width, src.remaining())
                    src.get(out, offset, len)
                    offset += len
                } else {
                    // muestrear cada pixelStride
                    src.position(y * rowStride)
                    val len = minOf(rowStride, src.remaining())
                    src.get(row, 0, len)
                    var x = 0
                    while (x < width) {
                        out[offset++] = row[x * pixelStride]
                        x++
                    }
                }
            }
        }
    }
}
