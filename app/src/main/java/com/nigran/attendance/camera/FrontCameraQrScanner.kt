package com.nigran.attendance.camera

import android.annotation.SuppressLint
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

@Composable
fun FrontCameraQrScanner(
    modifier: Modifier = Modifier,
    isScanningEnabled: Boolean = true,
    onQrDetected: (String) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember { BarcodeScanning.getClient() }
    val isProcessing = remember { AtomicBoolean(false) }
    val lastCode = remember { AtomicReference<String?>(null) }
    val lastCodeTime = remember { AtomicLong(0L) }
    val providerRef = remember { arrayOfNulls<ProcessCameraProvider>(1) }
    val previewRef = remember { arrayOfNulls<Preview>(1) }
    val analysisRef = remember { arrayOfNulls<ImageAnalysis>(1) }

    val scanningEnabled by rememberUpdatedState(isScanningEnabled)
    val onDetected by rememberUpdatedState(onQrDetected)

    DisposableEffect(Unit) {
        onDispose {
            try {
                val provider = providerRef[0]
                val preview = previewRef[0]
                val analysis = analysisRef[0]
                if (provider != null && preview != null && analysis != null) {
                    provider.unbind(preview, analysis)
                }
            } catch (_: Exception) {
            }
            barcodeScanner.close()
            cameraExecutor.shutdown()
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }

            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                providerRef[0] = cameraProvider

                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            if (!scanningEnabled || isProcessing.get()) {
                                imageProxy.close()
                                return@setAnalyzer
                            }
                            processBarcodeFrame(
                                imageProxy = imageProxy,
                                scanner = barcodeScanner,
                                onStart = { isProcessing.set(true) },
                                onFinish = { isProcessing.set(false) },
                                onFound = { rawValue ->
                                    val now = System.currentTimeMillis()
                                    val isSame = rawValue == lastCode.get()
                                    if (!isSame || now - lastCodeTime.get() > 3000L) {
                                        lastCode.set(rawValue)
                                        lastCodeTime.set(now)
                                        ContextCompat.getMainExecutor(ctx).execute {
                                            onDetected(rawValue)
                                        }
                                    }
                                }
                            )
                        }
                    }

                previewRef[0] = preview
                analysisRef[0] = imageAnalysis

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_FRONT_CAMERA,
                        preview,
                        imageAnalysis
                    )
                } catch (_: Exception) {
                    // لائف سائیکل ختم ہو رہا ہو تو بائنڈنگ ایرر نظر انداز
                }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        }
    )
}

@SuppressLint("UnsafeOptInUsageError")
private fun processBarcodeFrame(
    imageProxy: ImageProxy,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    onFound: (String) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }

    onStart()
    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

    scanner.process(inputImage)
        .addOnSuccessListener { barcodes ->
            for (barcode in barcodes) {
                if (barcode.format == Barcode.FORMAT_QR_CODE) {
                    val value = barcode.rawValue?.trim()
                    if (!value.isNullOrEmpty()) {
                        onFound(value)
                        break
                    }
                }
            }
        }
        .addOnCompleteListener {
            onFinish()
            imageProxy.close()
        }
}
