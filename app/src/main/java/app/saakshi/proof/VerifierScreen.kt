package app.saakshi.proof

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.saakshi.core.ProofBundle
import app.saakshi.core.ProofBundleCodec
import app.saakshi.core.ProofChain
import app.saakshi.core.ProofVerificationResult
import app.saakshi.ui.theme.SaakshiBlack
import app.saakshi.ui.theme.SaakshiBorder
import app.saakshi.ui.theme.SaakshiMutedText
import app.saakshi.ui.theme.SaakshiRed
import app.saakshi.ui.theme.SaakshiSuccessGreen
import app.saakshi.ui.theme.SaakshiSurface
import app.saakshi.ui.theme.SaakshiWhite
import app.saakshi.ui.theme.SaakshiYellow
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

/**
 * Offline Proof of Rescue verifier screen using CameraX + bundled ML Kit QR scanner.
 * Recomputes SHA-256 hashes and verifies every ECDSA signature against the embedded public key.
 */
@Composable
fun VerifierScreen(
    proofStore: ProofStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val hasCamera = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED

    var scanningActive by remember { mutableStateOf(hasCamera) }
    var activeBundle by remember { mutableStateOf<ProofBundle?>(null) }
    var verificationResult by remember { mutableStateOf<ProofVerificationResult?>(null) }
    var statusNote by remember { mutableStateOf("Scan a Proof QR or load the latest proof on this device.") }

    fun verifyBundle(bundle: ProofBundle, note: String) {
        activeBundle = bundle
        verificationResult = ProofChain.verifyBundle(bundle)
        statusNote = note
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SaakshiBlack)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "PROOF VERIFIER (OFFLINE)",
            style = MaterialTheme.typography.headlineLarge,
            color = SaakshiYellow,
        )
        Text(
            text = statusNote,
            style = MaterialTheme.typography.bodyLarge,
            color = SaakshiMutedText,
        )

        if (scanningActive && hasCamera) {
            QrScannerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                onQrDetected = { raw ->
                    runCatching {
                        val decoded = ProofBundleCodec.decodeFromQrOrJson(raw)
                        scanningActive = false
                        verifyBundle(decoded, "Scanned QR proof (${decoded.records.size} records).")
                    }.onFailure {
                        statusNote = "QR scanned, but not a full Saakshi Proof bundle (${raw.take(24)}...)."
                    }
                },
            )
        } else if (!hasCamera) {
            Text(
                text = "Camera permission not granted — grant Camera in Permissions to scan another phone's QR.",
                style = MaterialTheme.typography.bodyMedium,
                color = SaakshiYellow,
            )
        }

        // Verification banner: GREEN Verified vs RED TAMPERED
        verificationResult?.let { res ->
            val (bg, border, heading, details) = when (res) {
                is ProofVerificationResult.Verified -> Quad(
                    SaakshiSurface,
                    SaakshiSuccessGreen,
                    "Verified, unchanged",
                    "${res.recordCount} signed records verified: unchanged since signing. (Which phone signed them is not checked here.)",
                )
                is ProofVerificationResult.Tampered -> Quad(
                    SaakshiRed,
                    SaakshiWhite,
                    "TAMPERED at record #${res.recordIndex}",
                    res.reason,
                )
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = bg,
                border = BorderStroke(3.dp, border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = heading,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        color = if (res is ProofVerificationResult.Verified) SaakshiSuccessGreen else SaakshiWhite,
                    )
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodyLarge,
                        color = SaakshiWhite,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = {
                    val loaded = proofStore.loadLatestBundle()
                    if (loaded != null) {
                        verifyBundle(loaded, "Loaded latest local proof from device storage.")
                    } else {
                        statusNote = "No saved proof bundle found on this phone yet."
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(62.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SaakshiYellow,
                    contentColor = SaakshiBlack,
                ),
            ) {
                Text("LOAD LATEST", fontSize = 18.sp, fontWeight = FontWeight.Black)
            }

            if (hasCamera && !scanningActive) {
                OutlinedButton(
                    onClick = { scanningActive = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(62.dp),
                    border = BorderStroke(2.dp, SaakshiYellow),
                ) {
                    Text("SCAN QR", fontSize = 18.sp, color = SaakshiYellow)
                }
            }
        }

        Button(
            onClick = {
                val base = activeBundle ?: proofStore.loadLatestBundle()
                if (base == null) {
                    statusNote = "Load or scan a proof first before running tamper demo."
                } else {
                    val tampered = ProofBundleCodec.createTamperedCopy(base)
                    verifyBundle(tampered, "Tamper demo: flipped 1 byte in last record payload and re-verified.")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SaakshiRed,
                contentColor = SaakshiWhite,
            ),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("TAMPER DEMO (FLIP 1 BYTE)", fontSize = 22.sp, fontWeight = FontWeight.Black)
        }

        activeBundle?.let { bundle ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SaakshiSurface,
                border = BorderStroke(1.dp, SaakshiBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("CHAIN RECORDS (${bundle.records.size})", color = SaakshiYellow, fontWeight = FontWeight.Bold)
                    bundle.records.forEach { r ->
                        Text(
                            text = "#${r.seq} ${r.type.name} hash=${r.recordHash.take(10)}.. payload=${r.payload}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SaakshiWhite,
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            border = BorderStroke(1.dp, SaakshiBorder),
        ) {
            Text("BACK", color = SaakshiWhite)
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@OptIn(ExperimentalGetImage::class)
@Composable
private fun QrScannerBox(
    modifier: Modifier,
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

    DisposableEffect(Unit) {
        onDispose {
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
                            if (mediaImage != null) {
                                val input = InputImage.fromMediaImage(
                                    mediaImage,
                                    imageProxy.imageInfo.rotationDegrees,
                                )
                                scanner.process(input)
                                    .addOnSuccessListener { barcodes ->
                                        val raw = barcodes.firstNotNullOfOrNull { it.rawValue }
                                        if (raw != null) onQrDetected(raw)
                                    }
                                    .addOnCompleteListener { imageProxy.close() }
                            } else {
                                imageProxy.close()
                            }
                        }
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis,
                        )
                    }
                },
                ContextCompat.getMainExecutor(ctx),
            )
            previewView
        },
    )
}
