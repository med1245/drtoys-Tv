package com.zamantv.remote.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.zamantv.remote.ui.theme.Amber
import com.zamantv.remote.ui.theme.Cream
import com.zamantv.remote.ui.theme.Night
import com.zamantv.remote.ui.theme.Sand
import java.util.concurrent.Executors

/**
 * CameraX preview with a ZXing QR decoder running on the luma plane.
 * Only QR codes are decoded, and only the first successful result is delivered.
 */
@Composable
fun QrScannerScreen(onResult: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted = it }

    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        bindCamera(this, lifecycleOwner) { raw -> onResult(raw) }
                    }
                }
            )

            // Viewfinder frame
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(248.dp)
                    .border(2.dp, Amber.copy(alpha = 0.85f), RoundedCornerShape(28.dp))
            )
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.QrCodeScanner, null, tint = Amber, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(14.dp))
                Text(
                    "Camera access is needed to scan the pairing code on your TV.",
                    color = Cream,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Night),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Allow camera", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Top scrim + title
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
        )
        Column(Modifier.statusBarsPadding().padding(18.dp)) {
            RowClose(onClose)
            Spacer(Modifier.height(14.dp))
            Text(
                "SCAN THE TV",
                color = Cream,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp
            )
            Text(
                "Open Zaman TV → Connect Phone, then point the camera at the QR code.",
                color = Sand,
                fontSize = 12.sp,
                modifier = Modifier.width(300.dp)
            )
        }
    }
}

@Composable
private fun RowClose(onClose: () -> Unit) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color(0x66000000))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.Close, "Close scanner", tint = Cream, modifier = Modifier.size(20.dp))
    }
}

private fun bindCamera(
    previewView: PreviewView,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    onResult: (String) -> Unit
) {
    val context: Context = previewView.context
    val future = ProcessCameraProvider.getInstance(context)
    future.addListener({
        val provider = runCatching { future.get() }.getOrNull() ?: return@addListener
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        analysis.setAnalyzer(CameraExecutor, QrAnalyzer(onResult))
        runCatching {
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
        }
    }, ContextCompat.getMainExecutor(context))
}

private val CameraExecutor = Executors.newSingleThreadExecutor()

private class QrAnalyzer(private val onResult: (String) -> Unit) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
    }

    @Volatile
    private var delivered = false
    private var lastAttempt = 0L

    private data class Rotated(val pixels: IntArray, val width: Int, val height: Int)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        try {
            if (delivered) return
            val now = System.currentTimeMillis()
            if (now - lastAttempt < 400) return
            lastAttempt = now

            val image = imageProxy.image ?: return
            val plane = image.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.get(data)

            val width = image.width
            val height = image.height
            if (width <= 0 || height <= 0) return
            val pixels = IntArray(width * height)
            for (row in 0 until height) {
                val rowStart = row * plane.rowStride
                for (col in 0 until width) {
                    val index = rowStart + col * plane.pixelStride
                    if (index >= data.size) break
                    val luma = data[index].toInt() and 0xFF
                    pixels[row * width + col] = (0xFF shl 24) or (luma shl 16) or (luma shl 8) or luma
                }
            }

            val rotated = rotate(pixels, width, height, imageProxy.imageInfo.rotationDegrees) ?: return
            val source = RGBLuminanceSource(rotated.width, rotated.height, rotated.pixels)
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val result = runCatching { reader.decode(bitmap) }.getOrNull() ?: return
            delivered = true
            onResult(result.text)
        } catch (_: Throwable) {
            // A single bad frame must never crash the scanner.
        } finally {
            reader.reset()
            imageProxy.close()
        }
    }

    private fun rotate(src: IntArray, w: Int, h: Int, degrees: Int): Rotated? {
        return when (((degrees % 360) + 360) % 360) {
            0 -> Rotated(src, w, h)
            90 -> {
                val out = IntArray(w * h)
                for (y in 0 until h) for (x in 0 until w) out[x * h + (h - 1 - y)] = src[y * w + x]
                Rotated(out, h, w)
            }
            180 -> {
                val out = IntArray(w * h)
                for (index in src.indices) out[w * h - 1 - index] = src[index]
                Rotated(out, w, h)
            }
            270 -> {
                val out = IntArray(w * h)
                for (y in 0 until h) for (x in 0 until w) out[(w - 1 - x) * h + y] = src[y * w + x]
                Rotated(out, h, w)
            }
            else -> Rotated(src, w, h)
        }
    }
}
