package com.markali.space.vpn

import android.net.VpnService
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class DnsTunnelForwarder(
    private val service: VpnService,
    private val dnsServer: String,
    private val onForwarded: () -> Unit
) {
    suspend fun run(tunFd: ParcelFileDescriptor) = withContext(Dispatchers.IO) {
        val input = FileInputStream(tunFd.fileDescriptor)
        val output = FileOutputStream(tunFd.fileDescriptor)
        val upstream = DatagramSocket()
        service.protect(upstream)
        upstream.soTimeout = 3000

        val upstreamAddr = InetAddress.getByName(dnsServer)
        val packet = ByteArray(32767)
        val replyBuf = ByteArray(4096)

        try {
            while (currentCoroutineContext().isActive) {
                val len = input.read(packet)
                if (len <= 0) continue
                val version = (packet[0].toInt() ushr 4) and 0x0F
                if (version != 4 || len < 28) continue
                val ihl = (packet[0].toInt() and 0x0F) * 4
                val protocol = packet[9].toInt() and 0xFF
                if (protocol != 17 || len < ihl + 8) continue

                val dstPort = readU16(packet, ihl + 2)
                if (dstPort != 53) continue

                val srcPort = readU16(packet, ihl)
                val udpLen = readU16(packet, ihl + 4)
                val dnsStart = ihl + 8
                val dnsLen = (udpLen - 8).coerceAtLeast(0)
                if (dnsLen == 0 || dnsStart + dnsLen > len) continue

                val query = packet.copyOfRange(dnsStart, dnsStart + dnsLen)
                val respLen = runCatching {
                    upstream.send(DatagramPacket(query, query.size, upstreamAddr, 53))
                    val dp = DatagramPacket(replyBuf, replyBuf.size)
                    upstream.receive(dp)
                    dp.length
                }.getOrDefault(0)

                if (respLen > 0) {
                    val outPkt = buildIpv4UdpResponse(
                        srcIp = packet.copyOfRange(16, 20),
                        dstIp = packet.copyOfRange(12, 16),
                        srcPort = 53,
                        dstPort = srcPort,
                        payload = replyBuf.copyOfRange(0, respLen)
                    )
                    output.write(outPkt)
                    onForwarded()
                }
            }
        } finally {
            runCatching { upstream.close() }
        }
    }

    private fun readU16(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun writeU16(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 1] = (value and 0xFF).toByte()
    }

    private fun buildIpv4UdpResponse(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val totalLen = 20 + 8 + payload.size
        val out = ByteArray(totalLen)
        out[0] = 0x45.toByte()
        writeU16(out, 2, totalLen)
        out[8] = 64
        out[9] = 17
        System.arraycopy(srcIp, 0, out, 12, 4)
        System.arraycopy(dstIp, 0, out, 16, 4)
        val csum = ipv4Checksum(out, 20)
        writeU16(out, 10, csum)
        writeU16(out, 20, srcPort)
        writeU16(out, 22, dstPort)
        writeU16(out, 24, 8 + payload.size)
        writeU16(out, 26, 0)
        System.arraycopy(payload, 0, out, 28, payload.size)
        return out
    }

    private fun ipv4Checksum(hdr: ByteArray, len: Int): Int {
        var sum = 0
        var i = 0
        while (i < len) {
            if (i != 10) sum += readU16(hdr, i)
            i += 2
        }
        while ((sum ushr 16) != 0) sum = (sum and 0xFFFF) + (sum ushr 16)
        return sum.inv() and 0xFFFF
    }
}
