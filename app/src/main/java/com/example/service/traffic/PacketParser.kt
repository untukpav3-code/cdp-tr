package com.example.service.traffic

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets

data class ParsedPacketInfo(
    val protocol: String,
    val srcIp: String,
    val dstIp: String,
    val srcPort: Int,
    val dstPort: Int,
    val payloadLength: Int,
    val host: String? = null,
    val isDns: Boolean = false,
    val isTlsClientHello: Boolean = false
)

object PacketParser {

    fun parseIpPacket(buffer: ByteBuffer, packetLength: Int): ParsedPacketInfo? {
        if (packetLength < 20) return null

        val versionAndIhl = buffer.get(0).toInt() and 0xFF
        val version = versionAndIhl shr 4
        if (version != 4) {
            // Focus on IPv4 for robust parsing
            return null
        }

        val ihl = (versionAndIhl and 0x0F) * 4
        if (packetLength < ihl) return null

        val protocolNum = buffer.get(9).toInt() and 0xFF
        val srcIp = getIpAddress(buffer, 12)
        val dstIp = getIpAddress(buffer, 16)

        val protocol = when (protocolNum) {
            6 -> "TCP"
            17 -> "UDP"
            else -> "IP-$protocolNum"
        }

        if (protocolNum != 6 && protocolNum != 17) {
            return ParsedPacketInfo(
                protocol = protocol,
                srcIp = srcIp,
                dstIp = dstIp,
                srcPort = 0,
                dstPort = 0,
                payloadLength = packetLength - ihl
            )
        }

        if (packetLength < ihl + 8) return null

        val srcPort = ((buffer.get(ihl).toInt() and 0xFF) shl 8) or (buffer.get(ihl + 1).toInt() and 0xFF)
        val dstPort = ((buffer.get(ihl + 2).toInt() and 0xFF) shl 8) or (buffer.get(ihl + 3).toInt() and 0xFF)

        var payloadOffset = ihl + 8
        if (protocolNum == 6) {
            // TCP header length
            val dataOffset = ((buffer.get(ihl + 12).toInt() and 0xFF) shr 4) * 4
            payloadOffset = ihl + dataOffset
        }

        val payloadLength = (packetLength - payloadOffset).coerceAtLeast(0)

        var detectedHost: String? = null
        var isDns = false
        var isTls = false

        // Check DNS (Port 53 UDP)
        if (protocolNum == 17 && (dstPort == 53 || srcPort == 53) && payloadLength > 12) {
            isDns = true
            detectedHost = parseDnsQuestion(buffer, payloadOffset, payloadLength)
        }

        // Check TLS SNI (HTTPS Port 443 TCP)
        if (protocolNum == 6 && dstPort == 443 && payloadLength > 5) {
            val contentType = buffer.get(payloadOffset).toInt() and 0xFF
            // 22 = Handshake
            if (contentType == 22) {
                isTls = true
                detectedHost = parseTlsClientHelloSni(buffer, payloadOffset, payloadLength)
            }
        }

        return ParsedPacketInfo(
            protocol = protocol,
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            payloadLength = payloadLength,
            host = detectedHost,
            isDns = isDns,
            isTlsClientHello = isTls
        )
    }

    private fun getIpAddress(buffer: ByteBuffer, offset: Int): String {
        return "${buffer.get(offset).toInt() and 0xFF}." +
            "${buffer.get(offset + 1).toInt() and 0xFF}." +
            "${buffer.get(offset + 2).toInt() and 0xFF}." +
            "${buffer.get(offset + 3).toInt() and 0xFF}"
    }

    private fun parseDnsQuestion(buffer: ByteBuffer, offset: Int, length: Int): String? {
        return try {
            // DNS header is 12 bytes
            var pos = offset + 12
            val end = offset + length
            val sb = StringBuilder()

            while (pos < end) {
                val len = buffer.get(pos).toInt() and 0xFF
                if (len == 0) break
                pos++
                if (pos + len > end) return null

                val bytes = ByteArray(len)
                for (i in 0 until len) {
                    bytes[i] = buffer.get(pos + i)
                }
                if (sb.isNotEmpty()) sb.append(".")
                sb.append(String(bytes, StandardCharsets.US_ASCII))
                pos += len
            }

            val result = sb.toString().trim()
            if (result.length >= 3 && result.contains(".")) result else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Extracts Server Name Indication (SNI) from TLS Client Hello packet.
     * Works 100% without breaking SSL/TLS connections or needing MITM root certificates.
     */
    private fun parseTlsClientHelloSni(buffer: ByteBuffer, offset: Int, length: Int): String? {
        return try {
            var pos = offset

            // TLS Record header: Type (1 byte) + Version (2 bytes) + Length (2 bytes)
            if (length < 5) return null
            pos += 5

            // Handshake Type (1 byte): 1 = Client Hello
            if ((buffer.get(pos).toInt() and 0xFF) != 1) return null
            pos += 4 // Skip Handshake Type + 3 bytes length

            // Skip Client Version (2 bytes) + Random (32 bytes)
            pos += 34

            if (pos >= offset + length) return null

            // Session ID Length
            val sessionLen = buffer.get(pos).toInt() and 0xFF
            pos += 1 + sessionLen

            if (pos + 2 >= offset + length) return null

            // Cipher Suites Length
            val cipherLen = ((buffer.get(pos).toInt() and 0xFF) shl 8) or (buffer.get(pos + 1).toInt() and 0xFF)
            pos += 2 + cipherLen

            if (pos + 1 >= offset + length) return null

            // Compression Methods Length
            val compLen = buffer.get(pos).toInt() and 0xFF
            pos += 1 + compLen

            if (pos + 2 >= offset + length) return null

            // Extensions Length
            val extEnd = pos + 2 + (((buffer.get(pos).toInt() and 0xFF) shl 8) or (buffer.get(pos + 1).toInt() and 0xFF))
            pos += 2

            // Iterate extensions to find SNI (Extension Type 0)
            while (pos + 4 <= extEnd && pos + 4 <= offset + length) {
                val extType = ((buffer.get(pos).toInt() and 0xFF) shl 8) or (buffer.get(pos + 1).toInt() and 0xFF)
                val extLen = ((buffer.get(pos + 2).toInt() and 0xFF) shl 8) or (buffer.get(pos + 3).toInt() and 0xFF)
                pos += 4

                if (extType == 0) { // Server Name Indication
                    if (pos + 5 <= offset + length) {
                        // Skip Server Name List length (2 bytes) + Name Type (1 byte, 0 = host_name)
                        pos += 3
                        val nameLen = ((buffer.get(pos).toInt() and 0xFF) shl 8) or (buffer.get(pos + 1).toInt() and 0xFF)
                        pos += 2

                        if (pos + nameLen <= offset + length && nameLen > 0) {
                            val hostBytes = ByteArray(nameLen)
                            for (i in 0 until nameLen) {
                                hostBytes[i] = buffer.get(pos + i)
                            }
                            return String(hostBytes, StandardCharsets.US_ASCII).lowercase()
                        }
                    }
                    return null
                } else {
                    pos += extLen
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }
}
