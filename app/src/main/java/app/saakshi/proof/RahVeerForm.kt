package app.saakshi.proof

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import app.saakshi.core.HospitalArrival
import app.saakshi.core.ProofBundle
import app.saakshi.core.latestImpact
import app.saakshi.core.RiderProfile
import app.saakshi.core.SeverityReport
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Personal incident summary. No official form, financial fields or identity documents.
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
            var y = 40f
            val left = 36f
            canvas.drawText("SAAKSHI   /   PERSONAL INCIDENT RECORD", left, y, titlePaint)
            y += 18f
            canvas.drawText(
                "Personal record only. Hospital and police verification required.",
                left,
                y,
                subPaint,
            )
            y += 22f

            val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
            val crashRec = bundle.latestImpact()
            val crashTime = crashRec?.ts?.let { dateFmt.format(Date(it)) } ?: "N/A"
            val coords = if (crashRec?.lat != null && crashRec.lon != null) {
                String.format(Locale.US, "%.5f, %.5f", crashRec.lat, crashRec.lon)
            } else "Unavailable"

            val lines = buildList {
                add("Reported by the rider (unverified)")
                add("Name  ${profile.name.ifBlank { "Unknown" }}    Blood group  ${profile.bloodGroup.label}")
                add("Allergies  ${profile.allergies.ifBlank { "Unknown" }}")
                add("Possible impact  $crashTime    GPS  $coords")
                if (severity != null) add(String.format(Locale.US,
                    "Phone motion only    Peak %.1f g    Stillness %.0f s", severity.peakG, severity.noMovementSeconds))
                add("Good Samaritan (Helper) Name: ${helperName.ifBlank { "____________________" }}")
                if (hospitalArrival != null) {
                    val golden = if (hospitalArrival.withinGoldenHour) "Phone nearby within 60 min" else "Phone nearby after 60 min"
                    add("GPS proximity only: ${hospitalArrival.hospital.name} (${hospitalArrival.minutesSinceCrash} min) — $golden")
                } else {
                    add("Hospital proximity unknown")
                }
                add("Signing status    " + if (bundle.records.isEmpty() || bundle.records.any { it.signature.isBlank() })
                    "Incomplete" else "Signatures present. Identity unverified.")
            }

            for (line in lines) {
                var remaining = line.replace('\n', ' ').replace('\r', ' ')
                while (remaining.isNotEmpty() && y < 350f) {
                    val count = bodyPaint.breakText(remaining, true, 518f, null).coerceAtLeast(1)
                    canvas.drawText(remaining.take(count), left, y, bodyPaint)
                    remaining = remaining.drop(count)
                    y += 16f
                }
            }

            y += 8f
            canvas.drawText("RECENT TIMELINE   /   Last ${minOf(14, bundle.records.size)} of ${bundle.records.size} events", left, y, subPaint)
            y += 14f

            for (rec in bundle.records.takeLast(14)) {
                val tsStr = dateFmt.format(Date(rec.ts))
                val entry = "#${rec.seq} [${rec.type.name}] $tsStr  hash=${rec.recordHash.take(12)}.. sig=${rec.signature.take(10)}.."
                canvas.drawText(entry, left, y, bodyPaint)
                y += 13f
                if (y > 630f) break
            }

            canvas.drawLine(left, 676f, 559f, 676f, subPaint)
            canvas.drawText("What this record can show", left, 700f, subPaint)
            canvas.drawText("It describes phone events and voluntary entries. GPS proximity cannot establish admission.",
                left, 721f, bodyPaint)
            canvas.drawText("This document does not establish identity, injury, eligibility, dispatch or payment.",
                left, 738f, bodyPaint)
            canvas.drawText("This is a private copy. Share only with a trusted recipient.", left, 764f, subPaint)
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
                putExtra(Intent.EXTRA_SUBJECT, "Saakshi personal incident record")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open / Share Supporting PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }
}
