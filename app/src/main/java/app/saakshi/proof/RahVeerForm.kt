package app.saakshi.proof

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import app.saakshi.core.HospitalArrival
import app.saakshi.core.ProofBundle
import app.saakshi.core.RiderProfile
import app.saakshi.core.SeverityReport
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates an offline PDF supporting the Rah-Veer verification by police and hospital.
 * Helper ID and bank details are left as blank handwritten fields and never stored by the app.
 */
object RahVeerForm {

    fun generatePdf(
        context: Context,
        profile: RiderProfile,
        bundle: ProofBundle,
        severity: SeverityReport?,
        hospitalArrival: HospitalArrival?,
        helperName: String,
    ): File? {
        return runCatching {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 points
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.BLACK
                textSize = 18f
                isFakeBoldText = true
            }
            val subPaint = Paint().apply {
                color = Color.DKGRAY
                textSize = 11f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.BLACK
                textSize = 10.5f
            }
            val boxPaint = Paint().apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }

            var y = 40f
            val left = 36f
            canvas.drawText("SAAKSHI — PROOF OF RESCUE RECORD", left, y, titlePaint)
            y += 18f
            canvas.drawText(
                "Supporting evidence for the Rah-Veer verification by police and hospital.",
                left,
                y,
                subPaint,
            )
            y += 22f

            val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
            val crashRec = bundle.records.firstOrNull()
            val crashTime = crashRec?.ts?.let { dateFmt.format(Date(it)) } ?: "N/A"
            val coords = if (crashRec?.lat != null && crashRec.lon != null) {
                String.format(Locale.US, "%.5f, %.5f", crashRec.lat, crashRec.lon)
            } else "Unavailable"

            val lines = buildList {
                add("Rider: ${profile.name.ifBlank { "Unknown" }}  |  Blood group: ${profile.bloodGroup.label}")
                add("Allergies: ${profile.allergies.ifBlank { "None recorded" }}")
                add("Crash timestamp: $crashTime  |  Coordinates: $coords")
                if (severity != null) {
                    add(
                        String.format(
                            Locale.US,
                            "Peak Impact: %.1f g  |  Est. Fall: %.2f m  |  Stillness: %.0f s  |  Flags: %s",
                            severity.peakG,
                            severity.estimatedFallHeightMeters,
                            severity.noMovementSeconds,
                            severity.flags.joinToString().ifBlank { "NONE" },
                        ),
                    )
                }
                add("Good Samaritan (Helper) Name: ${helperName.ifBlank { "____________________" }}")
                if (hospitalArrival != null) {
                    val golden = if (hospitalArrival.withinGoldenHour) "Arrived within the golden hour" else "Arrived after 60 min"
                    add("Hospital: ${hospitalArrival.hospital.name} (${hospitalArrival.minutesSinceCrash} min) — $golden")
                } else {
                    add("Hospital arrival: Pending / Not yet recorded")
                }
                add("Hardware Keystore Attested: ${bundle.attested}  |  PubKey: ${bundle.publicKeyDerBase64.take(28)}...")
            }

            for (line in lines) {
                canvas.drawText(line, left, y, bodyPaint)
                y += 16f
            }

            y += 8f
            canvas.drawText("SIGNED TIMELINE (${bundle.records.size} records)", left, y, subPaint)
            y += 14f

            for (rec in bundle.records.take(14)) {
                val tsStr = dateFmt.format(Date(rec.ts))
                val entry = "#${rec.seq} [${rec.type.name}] $tsStr  hash=${rec.recordHash.take(12)}.. sig=${rec.signature.take(10)}.."
                canvas.drawText(entry, left, y, bodyPaint)
                y += 13f
                if (y > 630f) break
            }

            // Handwritten fields for helper ID and bank details (never stored by app)
            y = maxOf(y + 18f, 650f)
            canvas.drawRect(left, y, 559f, 805f, boxPaint)
            y += 16f
            canvas.drawText(
                "FOR HOSPITAL / POLICE DESK ONLY (FILLED BY HAND — NEVER STORED BY SAAKSHI):",
                left + 10f,
                y,
                subPaint,
            )
            y += 22f
            canvas.drawText("Helper Govt ID (Aadhaar / Driving Licence): ____________________________________", left + 10f, y, bodyPaint)
            y += 22f
            canvas.drawText("Helper Phone: _______________________   Signature: __________________________", left + 10f, y, bodyPaint)
            y += 22f
            canvas.drawText("Bank Account No: ___________________________   IFSC: ______________________", left + 10f, y, bodyPaint)
            y += 22f
            canvas.drawText("Hospital Casualty Officer Stamp & Police GD Entry No: _____________________________", left + 10f, y, bodyPaint)

            doc.finishPage(page)

            val dir = File(context.filesDir, "proofs").apply { mkdirs() }
            val outFile = File(dir, "rah_veer_supporting_evidence_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
            doc.close()
            outFile
        }.getOrNull()
    }

    fun sharePdf(context: Context, pdfFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Saakshi Supporting Evidence (Rah-Veer)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open / Share Supporting PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }
}
