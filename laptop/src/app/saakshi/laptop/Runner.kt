package app.saakshi.laptop

import app.saakshi.core.*
import app.saakshi.service.RescueController
import com.sun.net.httpserver.HttpServer
import com.sun.net.httpserver.HttpExchange
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.util.Base64
import java.util.concurrent.Executors
import javax.imageio.ImageIO

private const val HOST = "127.0.0.1"
private const val DEMO_PORT = 18442
private val trace by lazy {
    File(".runtime/crash_01.csv").bufferedReader().useLines { CrashTraceCsvParser.parseLines(it) }
        .also { require(it.isNotEmpty()) }
}

private fun json(value: Any?): String = when (value) {
    null -> "null"
    is Boolean, is Number -> value.toString()
    is Map<*, *> -> value.entries.joinToString(",", "{", "}") { json(it.key) + ":" + json(it.value) }
    is Iterable<*> -> value.joinToString(",", "[", "]") { json(it) }
    else -> "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"")
        .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\""
}

// No Android service callbacks, persisted profile, location provider or external dispatch.
private fun runTrace(scenario: Practice, threshold: Double): Map<String, Any> {
    val samples = scenario.samples(trace)
    var now = 0L
    val controller = RescueController(clockMs = { now }, crashDetector = CrashDetector(threshold))
    controller.startRide()
    val samplesOut = samples.map { sample ->
        now = sample.timestampMs
        controller.onCrashSample(sample, RoadDrill.LAT, RoadDrill.LON)
        mapOf("ms" to now, "g" to sample.accelMagnitudeG,
            "kmh" to sample.speedMps.takeIf { it.isFinite() }?.times(3.6),
            "state" to controller.snapshot.value.state.name)
    }
    val countdown = controller.snapshot.value.state == RescueState.COUNTDOWN
    return mapOf("scenario" to scenario.name, "name" to scenario.label, "description" to scenario.explanation,
        "countdown" to countdown, "expected" to (scenario == Practice.IMPACT), "samples" to samplesOut)
}

private fun makeQr(text: String): String {
    val size = 720
    val matrix = CheckedQr.encode(text, size)
    val pixels = IntArray(size * size) { if (matrix[it % size, it / size]) 0xff000000.toInt() else -1 }
    val image = BufferedImage(size, size, BufferedImage.TYPE_BYTE_BINARY)
    image.setRGB(0, 0, size, size, pixels, 0, size)
    val bytes = ByteArrayOutputStream()
    ImageIO.write(image, "png", bytes)
    return "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes.toByteArray())
}

private fun api(path: String, p: Map<String, String>): Any {
    fun opt(key: String) = p[key].orEmpty()
    fun observation(key: String) = Observation.entries.find { it.name == opt(key) } ?: Observation.UNKNOWN
    val threshold = opt("threshold").toDoubleOrNull()?.takeIf { it in 2.5..8.0 } ?: 4.0
    return when (path) {
        "/api/face" -> {
            val phase = CallPhase.valueOf(opt("phase").ifBlank { "ASK" })
            val reply = opt("reply").takeIf { it.isNotEmpty() }?.let { CallReply.valueOf(it) }
            require(reply == null || reply in phase.replies())
            val current = if (reply == null) phase else CallExchange(phase).respond(reply).phase
            val witness = AppLanguage.fromCode(opt("witness"))
            val helper = AppLanguage.fromCode(opt("helper"))
            val card = CallExchange(current).applyTo(Relay(0L, null, null, practice = true,
                confirmedLandmark = RoadDrill.LANDMARK, toward = RoadDrill.TOWARD))
            mapOf(
                "phase" to current.name,
                "question" to current.helperPrompt(helper),
                "answer" to current.witnessPrompt(witness),
                "hint" to current.witnessHint(witness, practice = true),
                "connected" to card.connected.name,
                "brief" to card.callBrief(helper),
                "choices" to current.replies().map {
                    val side = if (it.forWitness) witness else helper
                    mapOf("id" to it.name, "label" to it.label(side))
                },
            )
        }
        "/api/repeat" -> (0..2).shuffled().mapIndexed { index, variant ->
            val d = RepeatDrill.round(index, variant)
            mapOf("sign" to d.sign, "code" to d.code, "toward" to d.toward,
                "heardCode" to d.heardCode, "heardToward" to d.heardToward, "result" to d.result.name)
        }
        "/api/run" -> runTrace(Practice.valueOf(opt("scenario")), threshold)
        "/api/bench" -> {
            val start = System.nanoTime()
            val results = Practice.entries.map { runTrace(it, threshold) }
            mapOf("traces" to results, "threshold" to threshold,
                "elapsed" to (System.nanoTime() - start) / 1_000_000.0)
        }
        "/api/card" -> {
            val hasFix = opt("gps") != "off"
            val clue = Landmark.clean(opt("landmark"))
            val toward = Landmark.clean(opt("toward"))
            require(opt("landmark").isBlank() || clue != null)
            require(opt("toward").isBlank() || toward != null)
            val language = AppLanguage.fromCode(opt("lang"))
            val scene = Scene(
                People.entries.find { it.name == opt("people") } ?: People.UNKNOWN,
                Risk.entries.filter { it.name in opt("risks").split(',') }.toSet(),
                Caller.entries.find { it.name == opt("caller") } ?: Caller.UNKNOWN)
            fun level(key: String) = opt(key).takeIf { it.isNotEmpty() }?.let { RoadLevel.valueOf(it) }
            val flyover = FlyoverReport.compare(level("firstLevel"), level("secondLevel"))
            val card = Relay(opt("at").toLongOrNull()?.takeIf { it > 0 } ?: System.currentTimeMillis(),
                RoadDrill.LAT.takeIf { hasFix }, RoadDrill.LON.takeIf { hasFix },
                observation("responds"), observation("breathing"), observation("connected"),
                practice = true, confirmedLandmark = clue, toward = toward, scene = scene, flyover = flyover)
            val text = card.summary(language)
            mapOf("message" to text, "brief" to card.callBrief(language), "pin" to card.digiPin, "gps" to card.location,
                "level" to flyover.name, "levelLine" to flyover.line(language),
                "landmark" to clue, "toward" to toward,
                "qr" to if (opt("qr") == "yes") runCatching { makeQr(text) }.getOrNull() else null,
                "result" to if (card.digiPin != null)
                    compareReadback(card.digiPin, toward, opt("heardCode"), opt("heardToward")).name
                else compareLandmarkReadback(clue, toward, opt("heardLandmark"), opt("heardToward")).name)
        }
        "/api/locate" -> {
            val pin = DigiPin.encode(opt("lat").toDoubleOrNull(), opt("lon").toDoubleOrNull())
            val center = DigiPin.center(opt("code").ifBlank { pin.orEmpty() })
            mapOf("pin" to pin, "latitude" to center?.latitude, "longitude" to center?.longitude)
        }
        else -> throw IllegalArgumentException()
    }
}

private fun HttpExchange.respond(status: Int, mime: String, data: ByteArray) {
    responseHeaders.set("Content-Type", mime)
    responseHeaders.set("Cache-Control", "no-store")
    responseHeaders.set("X-Content-Type-Options", "nosniff")
    responseHeaders.set("Content-Security-Policy", "default-src 'self'; script-src 'self' 'wasm-unsafe-eval'; style-src 'self' 'unsafe-inline'; worker-src 'self' blob:; img-src 'self' data: blob:; connect-src 'self' blob:; frame-ancestors 'none'; base-uri 'none'; form-action 'none'")
    sendResponseHeaders(status, data.size.toLong())
    responseBody.use { it.write(data) }
}

private fun HttpExchange.route() {
    val path = requestURI.path
    val authority = "$HOST:${localAddress.port}"
    if (requestHeaders.getFirst("Host") != authority) {
        return respond(403, "text/plain", "Loopback only".toByteArray())
    }
    if (requestMethod == "POST" && path.startsWith("/api/")) {
        require(requestHeaders.getFirst("Origin")?.let { it == "http://$authority" } != false)
        require(requestHeaders.getFirst("X-Saakshi") == "drill")
        val bytes = requestBody.readNBytes(4097)
        require(bytes.size <= 4096)
        val params = bytes.toString(Charsets.UTF_8).split('&').associate {
            it.substringBefore('=') to URLDecoder.decode(it.substringAfter('=', ""), Charsets.UTF_8)
        }
        val reply = json(api(path, params))
        return respond(200, "application/json; charset=utf-8", reply.toByteArray())
    }
    val name = if (path == "/") "index.html" else path.removePrefix("/")
    val asset = if (name.startsWith("vendor/")) File(".runtime", name) else File("web", name)
    if (requestMethod != "GET" || !Regex("(vendor/)?[A-Za-z0-9][A-Za-z0-9_.-]*").matches(name) || !asset.isFile)
        return respond(404, "text/plain", "Unknown resource".toByteArray())
    val mime = when (asset.extension) {
        "html" -> "text/html; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "js" -> "text/javascript; charset=utf-8"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "woff2" -> "font/woff2"
        else -> "application/octet-stream"
    }
    respond(200, mime, asset.readBytes())
}

fun main(args: Array<String>) {
    check(trace.size > 0)
    // Verification uses an OS-selected port, even when the interactive demo is open.
    val port = when (args.toList()) {
        emptyList<String>() -> DEMO_PORT
        listOf("--verify") -> 0
        else -> error("Only --verify is supported")
    }
    val server = HttpServer.create(InetSocketAddress(HOST, port), 8)
    server.executor = Executors.newFixedThreadPool(3)
    server.createContext("/") { exchange ->
        exchange.use {
            try { it.route() }
            catch (_: Exception) {
                if (it.responseCode == -1) it.respond(400, "text/plain", "Check the drill input".toByteArray())
            }
        }
    }
    server.start()
    println("Saakshi practice running at http://$HOST:${server.address.port}/")
}
