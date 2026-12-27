package com.markali.space.proxy

import android.util.Base64
import com.markali.space.domain.ProxyTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

object ProxyTester {
    suspend fun test(
        protocol: String,
        host: String,
        port: Int,
        username: String,
        password: String
    ): ProxyTestResult = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        runCatching {
            val socket = openUpstream(protocol, host, port)
            socket.use { s ->
                s.soTimeout = 5000
                when (protocol.uppercase()) {
                    "SOCKS5" -> testSocks5(s, username, password)
                    else -> testHttpConnect(s, username, password)
                }
            }
            val ms = System.currentTimeMillis() - t0
            ProxyTestResult(true, ms, "OK (${ms}ms) via $protocol")
        }.getOrElse { err ->
            val ms = System.currentTimeMillis() - t0
            ProxyTestResult(false, ms, err.message ?: "Koneksi proxy gagal")
        }
    }

    fun openUpstream(protocol: String, host: String, port: Int): Socket {
        val raw = Socket()
        raw.connect(InetSocketAddress(host.trim(), port), 5000)
        return if (protocol.equals("HTTPS", ignoreCase = true)) {
            val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(raw, host.trim(), port, true) as SSLSocket
            ssl.startHandshake()
            ssl
        } else {
            raw
        }
    }

    fun performSocks5Handshake(
        socket: Socket,
        username: String,
        password: String,
        targetHost: String,
        targetPort: Int
    ) {
        val out = socket.getOutputStream()
        val inp = BufferedInputStream(socket.getInputStream())
        val useAuth = username.isNotEmpty()
        if (useAuth) out.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
        else out.write(byteArrayOf(0x05, 0x01, 0x00))
        out.flush()

        val ver = inp.read()
        val method = inp.read()
        if (ver != 0x05 || method == 0xFF || method == -1) error("SOCKS5 greeting ditolak")
        if (method == 0x02) {
            val u = username.toByteArray(Charsets.UTF_8)
            val p = password.toByteArray(Charsets.UTF_8)
            out.write(byteArrayOf(0x01, u.size.toByte()))
            out.write(u)
            out.write(byteArrayOf(p.size.toByte()))
            out.write(p)
            out.flush()
            val av = inp.read()
            val ast = inp.read()
            if (av != 0x01 || ast != 0x00) error("Autentikasi SOCKS5 gagal")
        }

        val hostBytes = targetHost.toByteArray(Charsets.UTF_8)
        out.write(byteArrayOf(0x05, 0x01, 0x00, 0x03, hostBytes.size.toByte()))
        out.write(hostBytes)
        out.write(byteArrayOf(((targetPort ushr 8) and 0xFF).toByte(), (targetPort and 0xFF).toByte()))
        out.flush()

        val rVer = inp.read()
        val rep = inp.read()
        inp.read() // RSV
        val atyp = inp.read()
        if (rVer != 0x05 || rep != 0x00) error("SOCKS5 CONNECT gagal (kode=$rep)")
        val skipLen = when (atyp) {
            0x01 -> 4 + 2
            0x04 -> 16 + 2
            0x03 -> (inp.read().coerceAtLeast(0)) + 2
            else -> 0
        }
        repeat(skipLen) { inp.read() }
    }

    private fun testSocks5(socket: Socket, username: String, password: String) {
        performSocks5Handshake(socket, username, password, "example.com", 443)
    }

    private fun testHttpConnect(socket: Socket, username: String, password: String) {
        val out: OutputStream = socket.getOutputStream()
        val authHeader = if (username.isNotEmpty()) {
            val token = Base64.encodeToString("$username:$password".toByteArray(), Base64.NO_WRAP)
            "Proxy-Authorization: Basic $token\r\n"
        } else ""
        val req = "CONNECT example.com:443 HTTP/1.1\r\nHost: example.com:443\r\n${authHeader}\r\n"
        out.write(req.toByteArray(Charsets.US_ASCII))
        out.flush()
        val header = readHttpStatusLine(socket)
        if (!header.contains(" 200 ")) error("Respon proxy: $header")
    }

    private fun readHttpStatusLine(socket: Socket): String {
        val inp = socket.getInputStream()
        val sb = StringBuilder()
        var b: Int
        while (inp.read().also { b = it } != -1) {
            if (b == '\n'.code) break
            if (b != '\r'.code) sb.append(b.toChar())
            if (sb.length > 256) break
        }
        return sb.toString().ifBlank { "EOF" }
    }
}
