package com.markali.space.vpn

import com.markali.space.domain.DiagnosticsResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

object VpnDiagnostics {
    suspend fun run(host: String, port: Int, dnsServer: String): DiagnosticsResult = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        val hostOk = runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress(host.trim(), port.coerceIn(1, 65535)), 3500)
            }
            true
        }.getOrDefault(false)
        val latency = System.currentTimeMillis() - t0

        val dnsOk = runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress(dnsServer.trim(), 53), 3000)
            }
            true
        }.getOrDefault(false)

        val summary = buildString {
            append(if (hostOk) "Server $host:$port OK (${latency}ms)" else "Server $host:$port tidak merespons TCP")
            append(" • ")
            append(if (dnsOk) "DNS $dnsServer:53 OK" else "DNS $dnsServer:53 gagal/timeout")
        }
        DiagnosticsResult(hostOk, dnsOk, latency, summary)
    }
}
