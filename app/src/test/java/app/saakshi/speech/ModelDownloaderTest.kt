package app.saakshi.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ModelDownloaderTest {
    private val payload = "hello".toByteArray()
    private val helloSha = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824"

    @Test
    fun matchingHashIsSaved() {
        val dir = Files.createTempDirectory("models").toFile()
        val dest = File(dir, "m.onnx")
        ModelDownloader.downloadVerified(payload.inputStream(), helloSha, dest)
        assertEquals("hello", dest.readText())
        assertFalse(File(dir, "m.onnx.part").exists())
    }

    @Test
    fun tamperedFileIsRejectedAndDeleted() {
        val dir = Files.createTempDirectory("models").toFile()
        val dest = File(dir, "m.onnx")
        val threw = runCatching {
            ModelDownloader.downloadVerified("hellX".toByteArray().inputStream(), helloSha, dest)
        }.exceptionOrNull() is SecurityException
        assertTrue(threw)
        assertFalse(dest.exists())
        assertFalse(File(dir, "m.onnx.part").exists())
    }
}
