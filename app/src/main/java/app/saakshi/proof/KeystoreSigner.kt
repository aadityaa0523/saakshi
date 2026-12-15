package app.saakshi.proof

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.ProviderException
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

data class KeystoreSigningMaterial(
    val publicKeyDerBase64: String,
    val certChainBase64: List<String>,
    val attested: Boolean,
    val backedByStrongBox: Boolean,
)

/**
 * Generates and uses an EC P-256 hardware-backed key ("saakshi_proof") in AndroidKeyStore.
 * Tries StrongBox + key attestation first, falling back cleanly to TEE and non-attested EC key
 * if the device lacks StrongBox or attestation keys.
 */
class KeystoreSigner {

    private var cachedMaterial: KeystoreSigningMaterial? = null

    @Synchronized
    fun ensureKey(): KeystoreSigningMaterial? {
        cachedMaterial?.let { return it }
        val ks = runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        }.getOrNull() ?: return null

        if (!ks.containsAlias(KEY_ALIAS)) {
            val generated = generateKeyWithFallbacks()
            if (!generated) return null
            ks.load(null)
        }

        val entry = runCatching {
            ks.getEntry(KEY_ALIAS, null) as? KeyStore.PrivateKeyEntry
        }.getOrNull() ?: return null

        val chain = runCatching { ks.getCertificateChain(KEY_ALIAS)?.toList().orEmpty() }.getOrDefault(emptyList())
        val pubB64 = Base64.getEncoder().encodeToString(entry.certificate.publicKey.encoded)
        val certsB64 = chain.map { cert -> Base64.getEncoder().encodeToString(cert.encoded) }
        val material = KeystoreSigningMaterial(
            publicKeyDerBase64 = pubB64,
            certChainBase64 = certsB64,
            attested = certsB64.size > 1,
            backedByStrongBox = false,
        )
        cachedMaterial = material
        return material
    }

    @Synchronized
    fun sign(data: ByteArray): String {
        ensureKey() ?: return ""
        return runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val privateKey = ks.getKey(KEY_ALIAS, null) as? java.security.PrivateKey ?: return ""
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initSign(privateKey)
            sig.update(data)
            Base64.getEncoder().encodeToString(sig.sign())
        }.getOrDefault("")
    }

    private fun generateKeyWithFallbacks(): Boolean {
        val attempts = listOf(
            Attempt(strongBox = true, attest = true),
            Attempt(strongBox = false, attest = true),
            Attempt(strongBox = false, attest = false),
        )
        for (attempt in attempts) {
            if (attempt.strongBox && Build.VERSION.SDK_INT < Build.VERSION_CODES.P) continue
            val ok = tryGenerate(attempt.strongBox, attempt.attest)
            if (ok) return true
        }
        return false
    }

    private fun tryGenerate(strongBox: Boolean, attest: Boolean): Boolean {
        return try {
            val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
            val builder = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
            )
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)

            if (attest) {
                builder.setAttestationChallenge("saakshi-proof-v1".toByteArray(Charsets.UTF_8))
            }
            if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                builder.setIsStrongBoxBacked(true)
            }
            kpg.initialize(builder.build())
            kpg.generateKeyPair()
            true
        } catch (_: StrongBoxUnavailableException) {
            false
        } catch (_: ProviderException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    private data class Attempt(val strongBox: Boolean, val attest: Boolean)

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "saakshi_proof"
    }
}
