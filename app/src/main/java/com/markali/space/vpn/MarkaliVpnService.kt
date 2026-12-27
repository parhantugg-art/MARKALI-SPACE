package com.markali.space.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.markali.space.MainActivity
import com.markali.space.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MarkaliVpnService : VpnService() {
    companion object {
        const val ACTION_CONNECT = "com.markali.space.vpn.CONNECT"
        const val ACTION_DISCONNECT = "com.markali.space.vpn.DISCONNECT"
        const val EXTRA_PROFILE_NAME = "profile_name"
        const val EXTRA_SERVER_HOST = "server_host"
        const val EXTRA_SERVER_PORT = "server_port"
        const val EXTRA_DNS_SERVER = "dns_server"
        const val EXTRA_TUNNEL_ADDR = "tunnel_addr"
        const val EXTRA_PROTOCOL = "protocol"
        const val EXTRA_AUTO_RECONNECT = "auto_reconnect"
        private const val CHANNEL_ID = "markali_vpn_channel"
        private const val NOTIF_ID = 4101
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunInterface: ParcelFileDescriptor? = null
    private var tunnelJob: Job? = null
    private var timerJob: Job? = null
    private var userRequestedStop = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISCONNECT) {
            userRequestedStop = true
            teardown("Diputus oleh pengguna", null)
            stopSelf()
            return START_NOT_STICKY
        }

        userRequestedStop = false
        val name = intent?.getStringExtra(EXTRA_PROFILE_NAME).orEmpty().ifBlank { "MARKALI DNS Tunnel" }
        val host = intent?.getStringExtra(EXTRA_SERVER_HOST).orEmpty().ifBlank { "1.1.1.1" }
        val port = intent?.getIntExtra(EXTRA_SERVER_PORT, 53) ?: 53
        val dns = intent?.getStringExtra(EXTRA_DNS_SERVER).orEmpty().ifBlank { "1.1.1.1" }
        val addr = intent?.getStringExtra(EXTRA_TUNNEL_ADDR).orEmpty().ifBlank { "10.88.0.2" }
        val proto = intent?.getStringExtra(EXTRA_PROTOCOL).orEmpty().ifBlank { "DNS_TUNNEL" }
        val autoReconnect = intent?.getBooleanExtra(EXTRA_AUTO_RECONNECT, true) ?: true

        startFg(buildNotification("Menghubungkan $name..."))
        establishWithRetry(name, host, port, dns, addr, proto, autoReconnect)
        return START_STICKY
    }

    private fun establishWithRetry(
        name: String,
        host: String,
        port: Int,
        dns: String,
        addr: String,
        proto: String,
        autoReconnect: Boolean
    ) {
        tunnelJob?.cancel()
        timerJob?.cancel()
        tunnelJob = scope.launch {
            var attempt = 0
            while (isActive && !userRequestedStop) {
                attempt++
                VpnStateHolder.update {
                    it.copy(
                        connecting = true,
                        reconnecting = attempt > 1,
                        activeProfileName = name,
                        serverHost = host,
                        serverPort = port,
                        dnsServer = dns,
                        protocol = proto,
                        diagnosticsNote = if (attempt == 1) "Membangun interface TUN..." else "Rekoneksi percobaan #$attempt..."
                    )
                }

                val built = runCatching {
                    Builder()
                        .setSession(name)
                        .setMtu(1500)
                        .addAddress(addr, 32)
                        .addDnsServer(dns)
                        .addRoute(dns, 32)
                        .addDisallowedApplication(packageName)
                        .establish()
                }

                val pfd = built.getOrNull()
                if (pfd == null) {
                    val msg = built.exceptionOrNull()?.message ?: "VpnService.establish() mengembalikan null (cek izin VPN)."
                    if (!autoReconnect || attempt >= 3) {
                        teardown("Gagal terhubung", msg)
                        stopSelf()
                        return@launch
                    }
                    delay(2000L * attempt)
                    continue
                }

                tunInterface = pfd
                val startedAt = System.currentTimeMillis()
                VpnStateHolder.update {
                    it.copy(
                        connected = true,
                        connecting = false,
                        reconnecting = false,
                        connectedAtMs = startedAt,
                        durationSec = 0L,
                        dnsQueriesForwarded = 0L,
                        diagnosticsNote = "Tunnel DNS aktif ($dns/32). Lalu lintas aplikasi lain tetap normal.",
                        lastError = null
                    )
                }
                updateNotification("Aktif • $name (DNS $dns)")

                timerJob?.cancel()
                timerJob = launch {
                    while (isActive) {
                        val sec = (System.currentTimeMillis() - startedAt) / 1000L
                        VpnStateHolder.update { it.copy(durationSec = sec) }
                        delay(1000L)
                    }
                }

                val fwd = DnsTunnelForwarder(this@MarkaliVpnService, dns) {
                    VpnStateHolder.update { it.copy(dnsQueriesForwarded = it.dnsQueriesForwarded + 1) }
                }
                runCatching { fwd.run(pfd) }
                runCatching { pfd.close() }
                tunInterface = null
                timerJob?.cancel()

                if (userRequestedStop || !autoReconnect) break
                delay(2500L)
            }
            if (!userRequestedStop) {
                teardown("Tunnel berhenti", null)
                stopSelf()
            }
        }
    }

    private fun teardown(note: String, error: String?) {
        tunnelJob?.cancel()
        timerJob?.cancel()
        runCatching { tunInterface?.close() }
        tunInterface = null
        VpnStateHolder.reset(note, error)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onRevoke() {
        userRequestedStop = true
        teardown("Izin VPN dicabut oleh sistem", null)
        super.onRevoke()
    }

    override fun onDestroy() {
        userRequestedStop = true
        teardown("Service dihentikan", null)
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

    private fun updateNotification(text: String) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        ensureChannel()
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentTitle("MARKALI SPACE VPN")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "MARKALI VPN Status", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }
}
