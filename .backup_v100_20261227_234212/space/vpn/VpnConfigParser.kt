package com.markali.space.vpn

import com.markali.space.core.Formatters
import com.markali.space.domain.ParsedVpnConfig
import org.json.JSONObject

object VpnConfigParser {
    fun parse(nameHint: String, raw: String): ParsedVpnConfig {
        val text = raw.trim()
        if (text.startsWith("{")) {
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (json != null) {
                val host = json.optString("host", json.optString("server", "1.1.1.1"))
                val port = json.optInt("port", 53)
                val dns = json.optString("dns", "1.1.1.1")
                val addr = json.optString("address", "10.88.0.2")
                val proto = json.optString("protocol", "DNS_TUNNEL").uppercase()
                val nativeOk = proto == "DNS_TUNNEL"
                return ParsedVpnConfig(
                    name = json.optString("name", nameHint).ifBlank { "JSON VPN" },
                    protocol = proto,
                    serverHost = host,
                    serverPort = if (Formatters.isValidPort(port)) port else 53,
                    dnsServer = if (Formatters.isValidIpv4(dns)) dns else "1.1.1.1",
                    tunnelAddress = if (Formatters.isValidIpv4(addr)) addr else "10.88.0.2",
                    rawConfig = text,
                    isNativeTunnelSupported = nativeOk,
                    note = if (nativeOk) "Didukung penuh oleh VpnService DNS Tunnel bawaan."
                    else "Profil $proto tersimpan terenkripsi untuk diagnostik. Mesin kripto eksternal diperlukan untuk handshake penuh."
                )
            }
        }

        if (text.contains("[Interface]") && text.contains("[Peer]")) {
            val endpoint = Regex("(?m)^Endpoint\\s*=\\s*([^:\\s]+):(\\d+)").find(text)
            val dns = Regex("(?m)^DNS\\s*=\\s*([0-9.]+)").find(text)?.groupValues?.get(1) ?: "1.1.1.1"
            val addr = Regex("(?m)^Address\\s*=\\s*([0-9.]+)").find(text)?.groupValues?.get(1) ?: "10.88.0.2"
            return ParsedVpnConfig(
                name = nameHint.ifBlank { "WireGuard Profile" },
                protocol = "WIREGUARD",
                serverHost = endpoint?.groupValues?.get(1) ?: "",
                serverPort = endpoint?.groupValues?.get(2)?.toIntOrNull() ?: 51820,
                dnsServer = dns,
                tunnelAddress = addr,
                rawConfig = text,
                isNativeTunnelSupported = false,
                note = "Konfigurasi WireGuard tervalidasi & tersimpan terenkripsi. Tunnel VpnService aktif menggunakan DNS Tunnel sampai library native wireguard-tunnel ditambahkan."
            )
        }

        if (text.contains("remote ")) {
            val remote = Regex("(?m)^remote\\s+(\\S+)\\s+(\\d+)").find(text)
            val dns = Regex("(?m)DNS\\s+([0-9.]+)").find(text)?.groupValues?.get(1) ?: "1.1.1.1"
            return ParsedVpnConfig(
                name = nameHint.ifBlank { "OpenVPN Profile" },
                protocol = "OPENVPN",
                serverHost = remote?.groupValues?.get(1) ?: "",
                serverPort = remote?.groupValues?.get(2)?.toIntOrNull() ?: 1194,
                dnsServer = dns,
                tunnelAddress = "10.88.0.2",
                rawConfig = text,
                isNativeTunnelSupported = false,
                note = "Konfigurasi OpenVPN tervalidasi & tersimpan terenkripsi. Handshake TLS penuh membutuhkan binary libopenvpn."
            )
        }

        return ParsedVpnConfig(
            name = nameHint.ifBlank { "DNS Tunnel" },
            protocol = "DNS_TUNNEL",
            serverHost = "1.1.1.1",
            serverPort = 53,
            dnsServer = "1.1.1.1",
            tunnelAddress = "10.88.0.2",
            rawConfig = text,
            isNativeTunnelSupported = true,
            note = "Mode DNS Tunnel VpnService resmi Android."
        )
    }
}
