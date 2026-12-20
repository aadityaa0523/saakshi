package app.saakshi.proof

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.saakshi.core.*
import app.saakshi.ui.screens.*
import app.saakshi.ui.theme.*
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*

@Composable
fun VerifierScreen(proofStore: ProofStore, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var bundle by remember { mutableStateOf<ProofBundle?>(null) }
    var verification by remember { mutableStateOf<ProofVerificationResult?>(null) }
    var note by remember { mutableStateOf("Choose a saved record or scan a private verification QR.") }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        scanning = it
        if (!it) note = "Camera access unavailable. You can still check your saved record."
    }
    fun verify(label: String, load: () -> ProofBundle?) {
        if (busy) return
        busy = true
        scanning = false
        bundle = null
        verification = null
        scope.launch {
            try {
                val pair = withContext(Dispatchers.IO) {
                    runCatching { load()?.let { it to ProofChain.verifyBundle(it) } }.getOrNull()
                }
                bundle = pair?.first
                verification = pair?.second
                note = if (pair != null) label else "No readable record. Use a private verification QR. The public 112 card is plain text."
            } finally { busy = false }
        }
    }
    PhonePage {
        Kicker("PRIVATE  /  OFFLINE")
        Text("Rescue records", style = MaterialTheme.typography.headlineLarge, color = SaakshiWhite)
        Note(note)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (scanning) {
            QrScannerBox(Modifier.fillMaxWidth().height(260.dp),
                onError = { scanning = false; note = "Camera unavailable. Close other camera apps and try again." },
                onQrDetected = { raw ->
                    if (!raw.trimStart().startsWith("SAAKSHI1:") && !raw.trimStart().startsWith("{")) {
                        scanning = false
                        verification = null
                        bundle = null
                        note = "This is not a private record. For the public 112 card use a regular QR reader. Scan the verification QR from Private record here."
                    } else verify("Scanned record") { ProofBundleCodec.decodeFromQrOrJson(raw) }
                })
            Action("Stop scanning") { scanning = false }
        } else if (!busy) {
            Action("Check latest record", primary = true) { verify("Latest local record") { proofStore.loadLatestBundle() } }
            Action("Scan verification QR") {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
                    scanning = true
                else request.launch(Manifest.permission.CAMERA)
            }
        }
        verification?.let { result ->
            Panel {
                when (result) {
                    is ProofVerificationResult.Verified -> {
                        Kicker("SIGNATURES MATCH", SaakshiSuccessGreen)
                        Note("${result.recordCount} records match the included key. Signer identity, event accuracy and eligibility are unverified.")
                    }
                    is ProofVerificationResult.Tampered -> {
                        Kicker("COULD NOT VERIFY")
                        Note(result.reason)
                    }
                }
                bundle?.let { original ->
                    original.records.takeLast(14).forEach { r ->
                        Note("#${r.seq}  ${r.type.name.replace('_', ' ')}  ·  ${r.recordHash.take(10)}")
                    }
                    if (result is ProofVerificationResult.Verified) Action("Test an edited copy") {
                        verify("Simulation · Changed one entry in memory. The original is safe.") {
                            ProofBundleCodec.createTamperedCopy(original)
                        }
                    }
                }
            }
        }
        Action("Back to ride", onClick = onBack)
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun QrScannerBox(
    modifier: Modifier,
    onError: () -> Unit,
    onQrDetected: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        val opts = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(opts)
    }

    val active = remember { AtomicBoolean(true) }
    val consumed = remember { AtomicBoolean(false) }
    val cleanup = remember { mutableListOf<() -> Unit>() }
    DisposableEffect(Unit) {
        onDispose {
            active.set(false)
            cleanup.forEach { it() }
            runCatching { scanner.close() }
            runCatching { executor.shutdown() }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener(
                {
                    if (!active.get()) return@addListener
                    runCatching {
                        val provider = providerFuture.get()
                        val preview = Preview.Builder().build().apply {
                            surfaceProvider = previewView.surfaceProvider
                        }
                        @Suppress("DEPRECATION")
                        val analysis = ImageAnalysis.Builder()
                            .setTargetResolution(Size(1280, 720))
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(executor) { imageProxy ->
                            val mediaImage = imageProxy.image
                            if (mediaImage == null || !active.get() || consumed.get()) {
                                imageProxy.close()
                                return@setAnalyzer
                            }
                            runCatching {
                                val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                scanner.process(input)
                                    .addOnSuccessListener { codes ->
                                        val raw = codes.firstNotNullOfOrNull { it.rawValue }
                                        if (raw != null && active.get() && consumed.compareAndSet(false, true))
                                            onQrDetected(raw)
                                    }
                                    .addOnFailureListener { if (active.get()) onError() }
                                    .addOnCompleteListener { imageProxy.close() }
                            }.onFailure {
                                imageProxy.close()
                                ContextCompat.getMainExecutor(ctx).execute { if (active.get()) onError() }
                            }
                        }
                        cleanup.add {
                            analysis.clearAnalyzer()
                            provider.unbind(preview, analysis)
                        }
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis,
                        )
                    }.onFailure { if (active.get()) onError() }
                },
                ContextCompat.getMainExecutor(ctx),
            )
            previewView
        },
    )
}
