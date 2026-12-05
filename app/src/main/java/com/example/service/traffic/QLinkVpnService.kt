package com.example.service.traffic

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.MonitoringMode
import com.example.data.repository.QLinkRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer

class QLinkVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var vpnJob: Job? = null
    private val serviceScope = CoroutineScope(Dispatchers.IO)

    private val ipToHostMap = mutableMapOf<String, String>()
    private val hostLastSeenMap = mutableMapOf<String, Long>()

    private val appPreferences by lazy {
        AppPreferences.getInstance(applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            stopVpn()
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildForegroundNotification())
        startVpn()
        return START_STICKY
    }

    private fun startVpn() {
        if (vpnJob != null && vpnJob?.isActive == true) return

        try {
            val builder = Builder()
                .setSession("qlinkwatcher Traffic Monitor")
                .addAddress("10.0.0.2", 32)
                .addRoute("0.0.0.0", 0) // Route all internet traffic through TUN interface
                .addDnsServer("8.8.8.8")
                .addDnsServer("1.1.1.1")
                .setMtu(1500)

            // Per-App Routing: Focus Mode vs All Apps
            val mode = appPreferences.monitoringMode.value
            val selectedApps = appPreferences.selectedPackages.value

            if (mode == MonitoringMode.FOCUS_APPS && selectedApps.isNotEmpty()) {
                for (pkg in selectedApps) {
                    try {
                        builder.addAllowedApplication(pkg)
                        Log.d(TAG, "Routing focused app: $pkg")
                    } catch (e: Exception) {
                        Log.w(TAG, "Cannot add allowed package $pkg: ${e.message}")
                    }
                }
            } else {
                // All Apps mode: exclude our own app to prevent loops
                try {
                    builder.addDisallowedApplication(packageName)
                } catch (e: Exception) {
                    Log.w(TAG, "Cannot disallow own package: ${e.message}")
                }
            }

            vpnInterface = builder.establish()
            _isVpnRunning.value = true

            vpnJob = serviceScope.launch {
                runTrafficLoop()
            }
            Log.i(TAG, "qlinkwatcher VPN Traffic Watcher established successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to establish VPN interface: ${e.message}", e)
            _isVpnRunning.value = false
            stopSelf()
        }
    }

    private suspend fun runTrafficLoop() {
        val pfd = vpnInterface ?: return
        val inputStream = FileInputStream(pfd.fileDescriptor)
        val outputStream = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteBuffer.allocate(32768)

        // Protect socket for real outbound DNS resolution so it bypasses our VPN loop
        val realDnsSocket = DatagramSocket()
        protect(realDnsSocket)
        val realDnsServer = InetAddress.getByName("8.8.8.8")

        val repository = QLinkRepository.getInstance(applicationContext)

        while (serviceScope.isActive && vpnInterface != null) {
            try {
                buffer.clear()
                val bytesRead = inputStream.read(buffer.array())
                if (bytesRead <= 0) continue

                val packetInfo = PacketParser.parseIpPacket(buffer, bytesRead)
                if (packetInfo != null) {
                    // 1. Process DNS Query to learn domain mappings
                    if (packetInfo.isDns && packetInfo.host != null) {
                        val host = packetInfo.host
                        ipToHostMap[packetInfo.dstIp] = host
                        recordDetectedTraffic(repository, host, packetInfo.payloadLength.toLong(), "DNS / Resolving")

                        // Forward DNS request to real internet so internet continues smoothly
                        serviceScope.launch(Dispatchers.IO) {
                            try {
                                val dnsPayload = ByteArray(packetInfo.payloadLength)
                                buffer.position(bytesRead - packetInfo.payloadLength)
                                buffer.get(dnsPayload)
                                val forwardPacket = DatagramPacket(dnsPayload, dnsPayload.size, realDnsServer, 53)
                                realDnsSocket.send(forwardPacket)
                            } catch (_: Exception) {}
                        }
                    }

                    // 2. Process TLS SNI (Actual HTTPS stream domain, e.g. *.fbcdn.net, *.googlevideo.com)
                    if (packetInfo.isTlsClientHello && packetInfo.host != null) {
                        val sniHost = packetInfo.host
                        ipToHostMap[packetInfo.dstIp] = sniHost
                        recordDetectedTraffic(repository, sniHost, packetInfo.payloadLength.toLong(), "HTTPS Handshake (TLS SNI)")
                    } else if (packetInfo.dstPort == 443 || packetInfo.dstPort == 80) {
                        // Ongoing TCP connection to known IP
                        val knownHost = ipToHostMap[packetInfo.dstIp]
                        if (knownHost != null) {
                            recordDetectedTraffic(repository, knownHost, packetInfo.payloadLength.toLong(), "Active Traffic (${packetInfo.protocol})")
                        }
                    }
                }
            } catch (e: Exception) {
                if (!serviceScope.isActive) break
            }
        }

        try {
            realDnsSocket.close()
            inputStream.close()
            outputStream.close()
        } catch (_: Exception) {}
    }

    private fun recordDetectedTraffic(
        repository: QLinkRepository,
        host: String,
        bytes: Long,
        trafficType: String
    ) {
        val cleanHost = host.trim().lowercase()
        if (cleanHost.length < 3 || !cleanHost.contains(".")) return

        val now = System.currentTimeMillis()
        val lastSeen = hostLastSeenMap[cleanHost] ?: 0L

        // Throttle database writes to once every 4 seconds per unique host
        if (now - lastSeen < 4_000L) {
            return
        }
        hostLastSeenMap[cleanHost] = now

        serviceScope.launch {
            val fullUrl = "https://$cleanHost"
            val appLabel = guessAppForHost(cleanHost)
            val title = formatTitleForHost(cleanHost, trafficType)

            repository.recordVisit(
                rawUrl = fullUrl,
                sourceApp = appLabel,
                durationSeconds = 0,
                dataBytes = bytes.coerceAtLeast(1024),
                title = title
            )
        }
    }

    private fun guessAppForHost(host: String): String {
        return when {
            host.contains("fbcdn.net") || host.contains("facebook.com") || host.contains("fb.me") -> "Facebook"
            host.contains("cdninstagram.com") || host.contains("instagram.com") -> "Instagram"
            host.contains("googlevideo.com") || host.contains("youtube.com") || host.contains("youtu.be") -> "YouTube"
            host.contains("whatsapp.net") || host.contains("whatsapp.com") -> "WhatsApp"
            host.contains("telegram.org") || host.contains("t.me") -> "Telegram"
            host.contains("tiktokcdn.com") || host.contains("tiktok.com") || host.contains("byteoversea") -> "TikTok"
            host.contains("twitter.com") || host.contains("twimg.com") || host.contains("x.com") -> "X (Twitter)"
            host.contains("google.com") || host.contains("gstatic.com") -> "Google Services"
            else -> host.substringBefore(".").replaceFirstChar { it.uppercase() }
        }
    }

    private fun formatTitleForHost(host: String, trafficType: String): String {
        return when {
            host.contains("video") || host.contains("googlevideo") -> "Video Media Stream ($host)"
            host.contains("cdn") || host.contains("scontent") -> "CDN Content Delivery ($host)"
            host.contains("graph") || host.contains("api") -> "Backend API Data ($host)"
            else -> "$host • $trafficType"
        }
    }

    private fun stopVpn() {
        vpnJob?.cancel()
        vpnJob = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {}
        vpnInterface = null
        _isVpnRunning.value = false
        Log.i(TAG, "qlinkwatcher VPN Traffic Watcher stopped")
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "qlinkwatcher Traffic Watcher",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Status pemantau lalu lintas jaringan paket keluar/masuk"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("qlinkwatcher Traffic Watcher Aktif")
            .setContentText("Memantau seluruh lalu lintas paket data, video stream, dan koneksi internet.")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "QLinkVpnService"
        const val ACTION_START = "com.example.START_VPN"
        const val ACTION_STOP = "com.example.STOP_VPN"
        private const val NOTIFICATION_ID = 2001
        private const val CHANNEL_ID = "qlink_traffic_channel"

        private val _isVpnRunning = MutableStateFlow(false)
        val isVpnRunning = _isVpnRunning.asStateFlow()

        fun startService(context: Context) {
            val intent = Intent(context, QLinkVpnService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, QLinkVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
