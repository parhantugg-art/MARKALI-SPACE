package com.markali.space.proxy

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Base64
import androidx.core.app.NotificationCompat
import com.markali.space.MainActivity
import com.markali.space.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

class LocalProxyRelayService : Service() {
    companion object {
        const val ACTION_START = "com.markali.space.proxy.START"
        const val ACTION_STOP = "com.markali.space.proxy.STOP"
        const val EXTRA_NAME = "name"
        const val EXTRA_PROTOCOL = "protocol"
        const val EXTRA_HOST = "host"
        const val EXTRA_PORT = "port"
        const val EXTRA_USER = "user"
        const val EXTRA_PASS = "pass"
        const val EXTRA_LOCAL_PORT = "local_port"
        private const val CHANNEL_ID = "markali_proxy_channel"
        private const val NOTIF_ID = 4202
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRelay(null)
            stopSelf()
            return START_NOT_STICKY
        }

        val name = intent?.getStringExtra(EXTRA_NAME).orEmpty().ifBlank { "Proxy" }
        val proto = intent?.getStringExtra(EXTRA_PROTOCOL).orEmpty().ifBlank { "HTTP" }.uppercase()
        val host = intent?.getStringExtra(EXTRA_HOST).orEmpty()
        val port = intent?.getIntExtra(EXTRA_PORT, 8080) ?: 8080
        val user = intent?.getStringExtra(EXTRA_USER).orEmpty()
        val pass = intent?.getStringExtra(EXTRA_PASS).orEmpty()
        val localPort = (intent?.getIntExtra(EXTRA_LOCAL_PORT, 10808) ?: 10808).coerceIn(1024, 65535)

        startFg(buildNotification("Menjalankan relay 127.0.0.1:$localPort -> $host:$port"))
        startRelay(name, proto, host, port, user, pass, localPort)
        return START_STICKY
    }

    private fun startRelay(
        name: String,
        proto: String,
        host: String,
        port: Int,
        user: String,
        pass: String,
        localPort: Int
    ) {
        stopRelaySocketOnly()
        scope.launch {
            val bound = runCatching {
                ServerSocket(localPort, 50, InetAddress.getByName("127.0.0.1"))
            }
            val ss = bound.getOrNull()
            if (ss == null) {
                stopRelay("Port lokal $localPort tidak tersedia: ${bound.exceptionOrNull()?.message}")
                stopSelf()
                return@launch
            }
            serverSocket = ss
            ProxyStateHolder.update {
                it.copy(
                    running = true,
                    profileName = name,
                    protocol = proto,
                    localBindAddress = "127.0.0.1",
                    localPort = localPort,
                    upstreamHost = host,
                    upstreamPort = port,
                    activeConnections = 0,
                    lastError = null
                )
            }
            while (isActive && !ss.isClosed) {
                val client = runCatching { ss.accept() }.getOrNull() ?: break
                launch { handleClient(client, proto, host, port, user, pass) }
            }
        }
    }

    private fun handleClient(
        client: Socket,
        proto: String,
        upHost: String,
        upPort: Int,
        user: String,
        pass: String
    ) {
        ProxyStateHolder.update { it.copy(activeConnections = it.activeConnections + 1) }
        try {
            client.use { c ->
                c.soTimeout = 15000
                val cIn = c.getInputStream()
                val cOut = c.getOutputStream()
                val headBytes = readHttpHeader(cIn)
                if (headBytes.isEmpty()) return
                val headerText = String(headBytes, Charsets.ISO_8859_1)
                val firstLine = headerText.lineSequence().firstOrNull().orEmpty()
                val parts = firstLine.split(" ")
                if (parts.size < 3) return
                val method = parts[0]
                val target = parts[1]

                val upstream = ProxyTester.openUpstream(proto, upHost, upPort)
                upstream.use { u ->
                    u.soTimeout = 15000
                    val uIn = u.getInputStream()
                    val uOut = u.getOutputStream()

                    if (proto == "SOCKS5") {
                        val (tHost, tPort) = parseTarget(method, target)
                        ProxyTester.performSocks5Handshake(u, user, pass, tHost, tPort)
                        if (method.equals("CONNECT", ignoreCase = true)) {
                            cOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                            cOut.flush()
                        } else {
                            uOut.write(headBytes)
                            uOut.flush()
                        }
                    } else {
                        val patched = injectProxyAuth(headerText, user, pass)
                        uOut.write(patched.toByteArray(Charsets.ISO_8859_1))
                        uOut.flush()
                    }

                    val t1 = scope.launch { pipe(cIn, uOut) }
                    pipe(uIn, cOut)
                    t1.cancel()
                }
            }
        } catch (_: Exception) {
        } finally {
            ProxyStateHolder.update { it.copy(activeConnections = (it.activeConnections - 1).coerceAtLeast(0)) }
        }
    }

    private fun parseTarget(method: String, target: String): Pair<String, Int> {
        if (method.equals("CONNECT", ignoreCase = true)) {
            val h = target.substringBeforeLast(":")
            val p = target.substringAfterLast(":", "443").toIntOrNull() ?: 443
            return h to p
        }
        val clean = target.removePrefix("http://").removePrefix("https://").substringBefore("/")
        val h = clean.substringBefore(":")
        val p = clean.substringAfter(":", "80").toIntOrNull() ?: 80
        return h to p
    }

    private fun injectProxyAuth(header: String, user: String, pass: String): String {
        if (user.isEmpty() || header.contains("Proxy-Authorization:", ignoreCase = true)) return header
        val token = Base64.encodeToString("$user:$pass".toByteArray(), Base64.NO_WRAP)
        val lines = header.split("\r\n").toMutableList()
        if (lines.size > 1) {
            lines.add(1, "Proxy-Authorization: Basic $token")
        }
        return lines.joinToString("\r\n")
    }

    private fun readHttpHeader(inp: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        var matched = 0
        while (out.size() < 16384) {
            val b = inp.read()
            if (b == -1) break
            out.write(b)
            matched = when {
                b == '\r'.code && (matched == 0 || matched == 2) -> matched + 1
                b == '\n'.code && (matched == 1 || matched == 3) -> matched + 1
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) break
        }
        return out.toByteArray()
    }

    private fun pipe(inp: InputStream, out: OutputStream) {
        val buf = ByteArray(8192)
        runCatching {
            while (true) {
                val n = inp.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
                out.flush()
            }
        }
    }

    private fun stopRelaySocketOnly() {
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun stopRelay(error: String?) {
        stopRelaySocketOnly()
        ProxyStateHolder.reset(error)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        stopRelay(null)
        scope.cancel()
        super.onDestroy()
    }

    private fun startFg(notification: Notification) {
        ensureChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(text: String): Notification {
        ensureChannel()
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentTitle("MARKALI Proxy Relay")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "MARKALI Proxy Relay", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }
}
