package com.regain.clone.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.regain.clone.MainActivity
import com.regain.clone.R
import com.regain.clone.RegainApp
import com.regain.clone.data.db.BlockedSiteEntity
import com.regain.clone.data.engine.BlockingContext
import com.regain.clone.data.engine.BlockingEngine
import com.regain.clone.data.engine.SafeSearch
import com.regain.clone.data.model.BlockReason
import com.regain.clone.util.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap

/**
 * Local on-device DNS-only VpnService.
 * Routes ONLY DNS queries sent to 10.111.222.2:53 through the TUN interface:
 * - Zero HTTP/HTTPS interception, zero TLS decryption, zero remote proxy servers.
 * - Blocked domains return RFC 1035 NXDOMAIN instantaneously.
 * - With safe search on, search engines resolve to their filtered hosts (see [SafeSearch]).
 * - Allowed domains are forwarded via protected UDP socket to system DNS servers (fallback 1.1.1.1).
 */
class RegainDnsVpnService : VpnService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var vpnInterface: ParcelFileDescriptor? = null
    private var readJob: Job? = null
    private var sitesJob: Job? = null
    private val writeLock = Any()
    private val forwardLimiter = Semaphore(32)
    private val lastLoggedDomain = ConcurrentHashMap<String, Long>()
    private var lastPruneMillis: Long = 0L

    @Volatile private var blockedSites: List<BlockedSiteEntity> = emptyList()

    override fun onCreate() {
        super.onCreate()
        val app = runCatching { RegainApp.instance }.getOrNull() ?: return
        sitesJob = scope.launch {
            app.repository.blockedSites.collect { blockedSites = it }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always satisfy startForeground contract first on Android 8–16
        startForegroundCompat(buildNotification())
        if (intent?.action == ACTION_STOP) {
            stopTunnel()
            stopSelf()
            return START_NOT_STICKY
        }
        startTunnel()
        return START_STICKY
    }

    private fun startTunnel() {
        if (vpnInterface != null) return
        if (prepare(this) != null) {
            markDnsDisabled()
            stopTunnel()
            stopSelf()
            return
        }
        val builder = Builder()
            .setSession("Regain Local DNS Shield")
            .addAddress(VPN_CLIENT_IP, 32)
            .addDnsServer(VPN_DNS_IP)
            .addRoute(VPN_DNS_IP, 32)
            .setMtu(TUN_MTU)
            .setBlocking(true)

        val pfd = runCatching { builder.establish() }.getOrNull() ?: run {
            markDnsDisabled()
            stopTunnel()
            stopSelf()
            return
        }
        vpnInterface = pfd
        runCatching { RegainApp.instance.updateServiceHealth { it.copy(dnsVpnRunning = true) } }

        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)

        readJob = scope.launch {
            val buffer = ByteArray(2048)
            try {
                while (vpnInterface != null) {
                    val length = input.read(buffer)
                    if (length <= 0) continue
                    val packet = buffer.copyOf(length)
                    handlePacket(packet, output)
                }
            } catch (_: Exception) {
                // Closed when stopping tunnel or unexpected TUN error
            } finally {
                stopTunnel()
                stopSelf()
            }
        }
    }

    private fun handlePacket(packet: ByteArray, output: FileOutputStream) {
        if (packet.size < 28) return
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || packet.size < ihl + 8) return
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return // UDP only

        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)
        val srcPort = readUInt16(packet, ihl)
        val dstPort = readUInt16(packet, ihl + 2)
        val udpLen = readUInt16(packet, ihl + 4)
        if (dstPort != 53 || udpLen < 20 || ihl + udpLen > packet.size) return

        val dnsOffset = ihl + 8
        val dnsPayload = packet.copyOfRange(dnsOffset, ihl + udpLen)
        if (dnsPayload.size < 12) return

        val domain = parseDnsQuestionDomain(dnsPayload)
        if (domain.isNotEmpty() && shouldBlockDomain(domain)) {
            val responseDns = buildNxDomainResponse(dnsPayload)
            val replyPacket = buildIpv4UdpPacket(dstIp, srcIp, dstPort, srcPort, responseDns)
            if (replyPacket.size <= TUN_MTU) {
                synchronized(writeLock) { runCatching { output.write(replyPacket) } }
            }
            logBlockedDomain(domain)
            return
        }

        val safeHost = if (safeSearchOn()) SafeSearch.safeHostFor(domain) else null

        // Drop excess concurrent lookups instead of queueing unbounded coroutines
        if (!forwardLimiter.tryAcquire()) return
        scope.launch {
            try {
                val upstream = pickUpstreamDns()
                val replyDns = if (safeHost != null) {
                    answerWithSafeHost(dnsPayload, safeHost, upstream)
                } else {
                    forwardDnsQuery(dnsPayload, upstream)
                } ?: return@launch
                val replyPacket = buildIpv4UdpPacket(dstIp, srcIp, dstPort, srcPort, replyDns)
                if (replyPacket.size <= TUN_MTU) {
                    synchronized(writeLock) { runCatching { output.write(replyPacket) } }
                }
            } finally {
                forwardLimiter.release()
            }
        }
    }

    private fun safeSearchOn(): Boolean =
        runCatching { RegainApp.instance.settingsStore.current.safeSearchEnabled }.getOrDefault(false)

    /**
     * Answers a search engine's name with its filtered host's address. A failed lookup returns
     * nothing, so the app retries instead of falling back to unfiltered results.
     */
    private fun answerWithSafeHost(query: ByteArray, safeHost: String, upstream: InetAddress): ByteArray? {
        val type = SafeSearch.questionType(query)
        // HTTPS and other records could point around the filter, so they get "no data".
        if (type != SafeSearch.TYPE_A && type != SafeSearch.TYPE_AAAA) {
            return SafeSearch.buildAddressReply(query, emptyList())
        }
        val id = ((query[0].toInt() and 0xFF) shl 8) or (query[1].toInt() and 0xFF)
        val lookup = forwardDnsQuery(SafeSearch.buildQuery(id, safeHost, type), upstream) ?: return null
        return SafeSearch.buildAddressReply(query, SafeSearch.addressesOf(lookup, type))
    }

    private fun shouldBlockDomain(domain: String): Boolean {
        val app = runCatching { RegainApp.instance }.getOrNull() ?: return false
        val ctx = BlockingContext(
            nowMillis = System.currentTimeMillis(),
            minuteOfDay = TimeFormatters.currentMinuteOfDay(),
            isoDayOfWeek = TimeFormatters.currentIsoDayOfWeek(),
            settings = app.settingsStore.current,
            timerState = app.timerState.value,
            appRules = emptyMap(),
            appGroups = emptyList(),
            schedules = emptyList(),
            blockedSites = blockedSites,
            youtubeRules = emptyList(),
            todayAppUsageMinutes = emptyMap(),
            todayAppLaunches = emptyMap(),
            ownPackageName = packageName,
        )
        return BlockingEngine.evaluateWebsiteUrl(domain, ctx).shouldBlock
    }

    private fun logBlockedDomain(domain: String) {
        val now = System.currentTimeMillis()
        if (now - lastPruneMillis >= 5 * 60_000L) {
            lastPruneMillis = now
            lastLoggedDomain.entries.removeIf { now - it.value >= 5 * 60_000L }
        }
        val prev = lastLoggedDomain[domain] ?: 0L
        runCatching {
            RegainApp.instance.updateServiceHealth {
                it.copy(dnsBlockedCount = it.dnsBlockedCount + 1, lastDnsBlockedDomain = domain)
            }
        }
        if (now - prev >= 60_000L) {
            lastLoggedDomain[domain] = now
            scope.launch {
                runCatching {
                    RegainApp.instance.repository.logBlockEvent(
                        packageName = "dns.vpn",
                        targetLabel = domain,
                        reason = BlockReason.BLOCKED_WEBSITE,
                        estimatedSecondsSaved = 180,
                    )
                }
            }
        }
    }

    private fun pickUpstreamDns(): InetAddress {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = cm?.activeNetwork
        val servers = active?.let { cm.getLinkProperties(it)?.dnsServers }.orEmpty()
        val ipv4 = servers.firstOrNull { addr ->
            addr is Inet4Address && addr.hostAddress != VPN_DNS_IP && !addr.isLoopbackAddress
        }
        return ipv4 ?: InetAddress.getByName("1.1.1.1")
    }

    private fun forwardDnsQuery(query: ByteArray, upstream: InetAddress): ByteArray? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            if (!protect(socket)) return null
            socket.soTimeout = 2500
            socket.send(DatagramPacket(query, query.size, upstream, 53))
            // Cap UDP payload to 1472 bytes so IPv4 (20) + UDP (8) + payload <= 1500 MTU
            val recvBuf = ByteArray(TUN_MTU - 28)
            val recvPacket = DatagramPacket(recvBuf, recvBuf.size)
            socket.receive(recvPacket)
            recvBuf.copyOf(recvPacket.length)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun parseDnsQuestionDomain(dns: ByteArray): String {
        val sb = StringBuilder()
        var idx = 12
        var guard = 0
        while (idx < dns.size && guard < 128) {
            guard++
            val len = dns[idx].toInt() and 0xFF
            if (len == 0) break
            if ((len and 0xC0) == 0xC0) break
            if (idx + 1 + len > dns.size) return ""
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(dns, idx + 1, len, Charsets.US_ASCII))
            idx += 1 + len
        }
        return sb.toString().lowercase()
    }

    /**
     * Truncates right after the DNS Question section so trailing EDNS0 OPT records are not orphaned.
     */
    private fun buildNxDomainResponse(query: ByteArray): ByteArray {
        var idx = 12
        var guard = 0
        while (idx < query.size && guard < 128) {
            guard++
            val len = query[idx].toInt() and 0xFF
            if (len == 0) {
                idx++
                break
            }
            if ((len and 0xC0) == 0xC0) {
                idx += 2
                break
            }
            if (idx + 1 + len > query.size) break
            idx += 1 + len
        }
        val questionEnd = (idx + 4).coerceAtMost(query.size)
        val resp = query.copyOf(questionEnd)
        // QR = 1, RD copied, RA = 1, RCODE = 3 (NXDOMAIN)
        resp[2] = ((resp[2].toInt() and 0x01) or 0x80).toByte()
        resp[3] = 0x83.toByte()
        resp[4] = 0; resp[5] = 1 // QDCOUNT = 1
        resp[6] = 0; resp[7] = 0 // ANCOUNT = 0
        resp[8] = 0; resp[9] = 0 // NSCOUNT = 0
        resp[10] = 0; resp[11] = 0 // ARCOUNT = 0
        return resp
    }

    private fun buildIpv4UdpPacket(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 20 + udpLen
        val out = ByteArray(totalLen)
        out[0] = 0x45.toByte()
        out[1] = 0x00
        writeUInt16(out, 2, totalLen)
        writeUInt16(out, 4, 0)
        out[6] = 0x40; out[7] = 0x00
        out[8] = 64
        out[9] = 17
        System.arraycopy(srcIp, 0, out, 12, 4)
        System.arraycopy(dstIp, 0, out, 16, 4)
        writeUInt16(out, 10, ipv4Checksum(out, 0, 20))
        writeUInt16(out, 20, srcPort)
        writeUInt16(out, 22, dstPort)
        writeUInt16(out, 24, udpLen)
        writeUInt16(out, 26, 0)
        System.arraycopy(payload, 0, out, 28, payload.size)
        return out
    }

    private fun ipv4Checksum(data: ByteArray, offset: Int, len: Int): Int {
        var sum = 0
        var i = offset
        while (i < offset + len) {
            if (i == offset + 10) {
                i += 2
                continue
            }
            val word = ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            sum += word
            while (sum > 0xFFFF) sum = (sum and 0xFFFF) + (sum ushr 16)
            i += 2
        }
        return sum.inv() and 0xFFFF
    }

    private fun readUInt16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun writeUInt16(data: ByteArray, offset: Int, value: Int) {
        data[offset] = ((value ushr 8) and 0xFF).toByte()
        data[offset + 1] = (value and 0xFF).toByte()
    }

    private fun markDnsDisabled() {
        runCatching { RegainApp.instance.settingsStore.update { it.copy(dnsVpnEnabled = false) } }
    }

    private fun stopTunnel() {
        val currentRead = readJob
        readJob = null
        currentRead?.cancel()
        val pfd = vpnInterface
        vpnInterface = null
        runCatching { pfd?.close() }
        runCatching { RegainApp.instance.updateServiceHealth { it.copy(dnsVpnRunning = false) } }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            61,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, RegainApp.CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notif_focus)
            .setContentTitle("Regain Local DNS Shield Active")
            .setContentText("Filtering adult & blocked domains on-device (DNS-only)")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setColor(0xFF22E58B.toInt())
            .build()
    }

    override fun onRevoke() {
        markDnsDisabled()
        stopTunnel()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        sitesJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4203
        const val TUN_MTU = 1500
        const val VPN_CLIENT_IP = "10.111.222.1"
        const val VPN_DNS_IP = "10.111.222.2"
        const val ACTION_START = "com.regain.clone.dns.START"
        const val ACTION_STOP = "com.regain.clone.dns.STOP"

        fun start(context: Context) {
            runCatching {
                context.startForegroundService(Intent(context, RegainDnsVpnService::class.java).setAction(ACTION_START))
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, RegainDnsVpnService::class.java).setAction(ACTION_STOP))
            }
        }
    }
}
