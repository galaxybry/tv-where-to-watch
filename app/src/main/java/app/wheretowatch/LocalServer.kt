package app.wheretowatch

import android.os.Handler
import android.os.Looper
import java.io.BufferedInputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicInteger

/**
 * Tiny web server on the TV, reachable from a phone on the same Wi-Fi.
 * It lets you paste the TMDB access token on your phone instead of typing it with the remote.
 */
class LocalServer(
    private val prefs: Prefs,
    private val tmdb: Tmdb,
    private val onSaved: () -> Unit,
) {
    private var server: ServerSocket? = null
    private val main = Handler(Looper.getMainLooper())

    val port: Int get() = server?.localPort ?: 0

    /** Shown on the TV. Proves the person on the phone can see the TV screen. */
    val pin: String = (SecureRandom().nextInt(900_000) + 100_000).toString()
    private val sessionCookie = randomToken()
    private val failedPins = AtomicInteger(0)

    fun start(): Int {
        if (server != null) return port
        val s = runCatching { ServerSocket(PREFERRED_PORT) }.getOrElse { ServerSocket(0) }
        server = s
        Thread({
            while (!s.isClosed) {
                val client = runCatching { s.accept() }.getOrNull() ?: break
                Thread { handle(client) }.start()
            }
        }, "LocalServer").start()
        return s.localPort
    }

    fun stop() {
        runCatching { server?.close() }
        server = null
    }

    private fun handle(socket: Socket): Unit = socket.use { sock ->
        sock.soTimeout = 15_000
        val input = BufferedInputStream(sock.getInputStream())
        val requestLine = readLine(input) ?: return
        val headers = HashMap<String, String>()
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val i = line.indexOf(':')
            if (i > 0) headers[line.substring(0, i).trim().lowercase()] = line.substring(i + 1).trim()
        }
        val parts = requestLine.split(" ")
        if (parts.size < 2) return
        val method = parts[0]
        val target = parts[1]
        val path = target.substringBefore('?')
        val query = parseForm(target.substringAfter('?', ""))
        val len = headers["content-length"]?.toIntOrNull()?.coerceAtMost(16_384) ?: 0
        val body = if (len > 0) String(readBytes(input, len)) else ""

        val (status, extraHeaders, html) = try {
            val cookies = parseCookies(headers["cookie"].orEmpty())
            if (cookies["wtw"] == sessionCookie) {
                route(method, path, parseForm(body))
            } else {
                checkPin(method, path, query, parseForm(body))
            }
        } catch (e: Exception) {
            Triple("500 Internal Server Error", emptyMap(), page("Error", "<p>${esc(e.message ?: e.toString())}</p><p><a href='/'>Back</a></p>"))
        }
        val bytes = html.toByteArray()
        val out = StringBuilder("HTTP/1.1 $status\r\n")
            .append("Content-Type: text/html; charset=utf-8\r\n")
            .append("Content-Length: ${bytes.size}\r\n")
            .append("Cache-Control: no-store\r\n")
            .append("Connection: close\r\n")
        extraHeaders.forEach { (k, v) -> out.append("$k: $v\r\n") }
        out.append("\r\n")
        sock.getOutputStream().apply {
            write(out.toString().toByteArray())
            write(bytes)
            flush()
        }
        Unit
    }

    /** Gate for every page: the PIN shown on the TV (the QR code carries it). */
    private fun checkPin(
        method: String, path: String, query: Map<String, String>, form: Map<String, String>,
    ): Triple<String, Map<String, String>, String> {
        if (failedPins.get() >= MAX_PIN_TRIES) {
            return Triple("403 Forbidden", emptyMap(), page("Locked",
                "<p>Too many wrong PINs. On the TV, press Back and open Setup again to get a new PIN.</p>"))
        }
        val given = (if (method == "POST" && path == "/pin") form["pin"] else query["pin"])?.trim()
        if (given != null) {
            if (constantTimeEquals(given, pin)) {
                failedPins.set(0)
                val next = form["next"]?.takeIf { it.startsWith("/") && !it.startsWith("//") } ?: path.takeIf { it != "/pin" } ?: "/"
                return Triple("303 See Other", mapOf(
                    "Location" to next,
                    "Set-Cookie" to "wtw=$sessionCookie; Path=/; HttpOnly; SameSite=Lax",
                ), "")
            }
            failedPins.incrementAndGet()
        }
        val next = if (path == "/pin") "/" else path
        val error = if (given != null) "<p class='err'>That PIN is not right.</p>" else ""
        return Triple("200 OK", emptyMap(), page("Enter PIN", error + """
            <p>Enter the 6-digit PIN shown on your TV.</p>
            <form method='post' action='/pin'>
              <input type='hidden' name='next' value='${esc(next)}'>
              <label>PIN<input name='pin' inputmode='numeric' pattern='[0-9]*' maxlength='6' autocomplete='off' autofocus></label>
              <button class='btn' type='submit'>Continue</button>
            </form>
        """.trimIndent()))
    }

    private fun route(method: String, path: String, form: Map<String, String>): Triple<String, Map<String, String>, String> {
        val ok = "200 OK"
        return when {
            path == "/" && method == "GET" -> Triple(ok, emptyMap(), tokenPage())
            path == "/token" && method == "POST" -> {
                val t = form["token"].orEmpty().trim()
                if (t.isEmpty()) return Triple(ok, emptyMap(), tokenPage("Please paste the token."))
                val problem = runCatching { tmdb.check(t) }.getOrElse { "Could not reach TMDB: ${it.message}" }
                if (problem != null) return Triple(ok, emptyMap(), tokenPage(problem))
                prefs.token = t
                main.post(onSaved)
                Triple(ok, emptyMap(), page("Saved", "<p>&#10003; The token works and is saved on the TV. Look at your TV.</p><p>You can close this page.</p>"))
            }
            else -> Triple("404 Not Found", emptyMap(), page("Not found", "<p><a href='/'>Home</a></p>"))
        }
    }

    private fun tokenPage(error: String? = null) = page(
        "TV Where to Watch setup",
        (error?.let { "<p class='err'>${esc(it)}</p>" } ?: "") +
            (if (prefs.hasToken) "<p>&#10003; A token is already saved. Paste a new one to replace it.</p>" else "") +
            """
            <p>Paste your TMDB <b>API Read Access Token</b> (the long one, usually starting with <code>eyJ</code>),
            from <a href='https://www.themoviedb.org/settings/api'>themoviedb.org/settings/api</a>.
            Not the short API Key.</p>
            <form method='post' action='/token'>
              <label>API Read Access Token<input name='token' type='password' autocapitalize='off' autocorrect='off' autocomplete='off'></label>
              <button class='btn' type='submit'>Save</button>
            </form>
            """.trimIndent()
    )

    private fun page(title: String, body: String) = """
        <!DOCTYPE html><html><head><meta charset='utf-8'>
        <meta name='viewport' content='width=device-width,initial-scale=1'>
        <title>${esc(title)}</title>
        <style>
          body{font-family:-apple-system,system-ui,sans-serif;max-width:560px;margin:24px auto;padding:0 16px;line-height:1.5;color:#222}
          label{display:block;margin:14px 0;font-weight:600}
          input{display:block;width:100%;box-sizing:border-box;font-size:16px;padding:10px;margin-top:4px;border:1px solid #bbb;border-radius:8px}
          .btn{display:inline-block;background:#1a73e8;color:#fff;text-decoration:none;border:0;border-radius:8px;padding:12px 20px;font-size:17px}
          .small{font-size:14px;color:#666;font-weight:400}.err{color:#b00020}
        </style></head><body><h1>${esc(title)}</h1>$body</body></html>
    """.trimIndent()

    companion object {
        private fun randomToken(): String {
            val b = ByteArray(24)
            SecureRandom().nextBytes(b)
            return b.joinToString("") { "%02x".format(it) }
        }

        const val PREFERRED_PORT = 8765
        private const val MAX_PIN_TRIES = 5

        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("'", "&#39;").replace("\"", "&quot;")

        fun parseCookies(header: String): Map<String, String> =
            header.split(';').mapNotNull {
                val i = it.indexOf('=')
                if (i > 0) it.substring(0, i).trim() to it.substring(i + 1).trim() else null
            }.toMap()

        private fun constantTimeEquals(a: String, b: String): Boolean {
            if (a.length != b.length) return false
            var r = 0
            for (i in a.indices) r = r or (a[i].code xor b[i].code)
            return r == 0
        }

        fun parseForm(s: String): Map<String, String> =
            if (s.isEmpty()) emptyMap() else s.split('&').filter { it.isNotEmpty() }.associate {
                val k = it.substringBefore('=')
                val v = it.substringAfter('=', "")
                URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(v, "UTF-8")
            }

        /** The TV's private IPv4 address on the local network, if any. */
        fun localIp(): String? = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { it.isSiteLocalAddress }?.hostAddress
        }.getOrNull()

        private fun readLine(input: InputStream): String? {
            val sb = StringBuilder()
            while (true) {
                val c = input.read()
                if (c == -1) return if (sb.isEmpty()) null else sb.toString()
                if (c == '\n'.code) return sb.toString().trimEnd('\r')
                if (sb.length > 8192) return null
                sb.append(c.toChar())
            }
        }

        private fun readBytes(input: InputStream, n: Int): ByteArray {
            val buf = ByteArray(n)
            var off = 0
            while (off < n) {
                val r = input.read(buf, off, n - off)
                if (r == -1) break
                off += r
            }
            return buf.copyOf(off)
        }
    }
}
