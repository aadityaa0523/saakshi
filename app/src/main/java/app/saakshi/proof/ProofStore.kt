package app.saakshi.proof

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import app.saakshi.core.ProofBundle
import app.saakshi.core.ProofBundleCodec
import java.io.File

/**
 * Local-only persistence and FileProvider sharing for signed ProofBundle files.
 */
class ProofStore(private val context: Context) {

    private fun proofsDir(): File = File(context.filesDir, "proofs").apply { mkdirs() }

    fun saveBundle(bundle: ProofBundle): File? {
        return runCatching {
            val json = ProofBundleCodec.toJson(bundle, includeCertChain = true)
            val latest = File(proofsDir(), LATEST_FILE_NAME)
            latest.writeText(json, Charsets.UTF_8)
            val ts = bundle.records.firstOrNull()?.ts ?: System.currentTimeMillis()
            val archived = File(proofsDir(), "proof_$ts.json")
            archived.writeText(json, Charsets.UTF_8)
            latest
        }.getOrNull()
    }

    fun loadLatestBundle(): ProofBundle? {
        return runCatching {
            val latest = File(proofsDir(), LATEST_FILE_NAME)
            if (!latest.exists()) return null
            ProofBundleCodec.fromJson(latest.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun clearAll() {
        runCatching {
            proofsDir().deleteRecursively()
            File(context.filesDir, "photos").deleteRecursively()
            File(context.filesDir, "traces").deleteRecursively()
        }
    }

    fun shareBundleFile(bundle: ProofBundle): Boolean {
        val file = saveBundle(bundle) ?: return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Saakshi Proof of Rescue")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share Proof of Rescue").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val LATEST_FILE_NAME = "latest_proof.json"
    }
}
