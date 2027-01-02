package com.teamtokito.tokito.net

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.system.OsConstants
import android.util.Log
import com.teamtokito.tokito.security.AuditLog
import com.teamtokito.tokito.security.ThreatHostList
import com.teamtokito.tokito.sync.ThreatSync
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors

/**
 * Web protection for every app: a local VPN that carries only DNS lookups (nothing else is routed through it).
 * A lookup for a known phishing host, or a domain on the user's blocklist, gets "no such name"; every other lookup is
 * passed on to the phone's normal DNS server. Nothing is inspected beyond the name being asked for, and no name is stored
 * (the audit log keeps a short hash).
 */
class DnsGuardService : VpnService() {
    private var tun: ParcelFileDescriptor? = null
    @Volatile private var running = false
    @Volatile private var upstream: InetAddress = InetAddress.getByName("1.1.1.1")
    private val connectivity by lazy { getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }

    /** The DNS server of home Wi-Fi cannot be reached from mobile data, so it changes with the network. */
    private val networkWatcher = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, link: LinkProperties) { dnsOf(link)?.let { upstream = it } }
    }
    private val pool = Executors.newFixedThreadPool(4)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stop(); stopSelf(); return START_NOT_STICKY }
        if (!running) start()
        return START_STICKY
    }

    private fun dnsOf(link: LinkProperties?): InetAddress? = link?.dnsServers?.let { all -> all.firstOrNull { it.address.size == 4 } ?: all.firstOrNull() }

    private fun start() {
        connectivity.activeNetwork?.let { dnsOf(connectivity.getLinkProperties(it)) }?.let { upstream = it } // read before our own DNS server replaces it
        tun = Builder().setSession("Tokito web protection")
            .addAddress(CLIENT_IP, 32).addDnsServer(DNS_IP).addRoute(DNS_IP, 32) // only DNS comes here
            .allowFamily(OsConstants.AF_INET6) // without this Android blocks IPv6 for every app
            .setBlocking(true).establish() ?: run { prefs().edit().putBoolean(PREF_ON, false).apply(); return }
        running = true
        prefs().edit().putBoolean(PREF_ON, true).apply()
        val real = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build()
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) connectivity.registerBestMatchingNetworkCallback(real, networkWatcher, Handler(Looper.getMainLooper()))
            else connectivity.registerNetworkCallback(real, networkWatcher)
        }.onFailure { Log.w(TAG, "cannot follow network changes: ${it.message}") }
        Thread({ loop(tun!!) }, "dns-guard").start()
    }

    private fun loop(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val buf = ByteArray(32767)
        try {
            while (running) {
                val n = input.read(buf)
                if (n <= 0) continue
                val packet = buf.copyOf(n)
                val q = DnsPacket.parseQuery(packet, n) ?: continue
                pool.execute { answer(q, output) }
            }
        } catch (e: Exception) {
            if (running) Log.w(TAG, "tunnel closed: ${e.message}")
        }
    }

    /** Why this lookup is stopped, or null when it may go through. The user's own blocklist wins over the built-in list. */
    private fun blockReason(name: String): DnsBlockReason? {
        ThreatHostList.ensureLoaded(this)
        return when {
            DnsPacket.matches(name) { ThreatSync.isBlocked(this, it) } -> DnsBlockReason.UserBlocklist
            DnsPacket.matches(name) { ThreatHostList.listedAs(it) != null } -> DnsBlockReason.PhishingList
            else -> null
        }
    }

    private fun answer(q: DnsQuery, out: FileOutputStream) {
        try {
            val reason = blockReason(q.name)
            val dnsReply = if (reason != null) {
                prefs().edit().putInt(PREF_BLOCKED, prefs().getInt(PREF_BLOCKED, 0) + 1).apply()
                AuditLog.record(this, "dns.block", "ok", q.name)
                DnsBlockNotifier.notify(this, q.name, reason)
                DnsPacket.nxdomain(q.dns)
            } else {
                DatagramSocket().use { s ->
                    protect(s) // our own lookup must not loop back into the tunnel
                    s.soTimeout = 4000
                    s.send(DatagramPacket(q.dns, q.dns.size, upstream, 53))
                    val r = ByteArray(4096)
                    val p = DatagramPacket(r, r.size)
                    s.receive(p)
                    r.copyOf(p.length)
                }
            }
            synchronized(out) { out.write(DnsPacket.reply(q, dnsReply)) }
        } catch (e: Exception) {
            Log.d(TAG, "lookup failed: ${e.javaClass.simpleName}") // the app retries
        }
    }

    private fun stop() {
        running = false
        runCatching { connectivity.unregisterNetworkCallback(networkWatcher) }
        prefs().edit().putBoolean(PREF_ON, false).apply()
        runCatching { tun?.close() }
        tun = null
    }

    override fun onDestroy() { stop(); pool.shutdownNow(); super.onDestroy() }
    override fun onRevoke() { stop(); super.onRevoke() }

    private fun prefs() = getSharedPreferences("tokito_prefs", MODE_PRIVATE)

    companion object {
        private const val TAG = "DnsGuard"
        const val ACTION_STOP = "com.teamtokito.tokito.DNS_GUARD_STOP"
        const val PREF_ON = "dns_guard_on"
        const val PREF_BLOCKED = "dns_guard_blocked"
        private const val CLIENT_IP = "10.77.0.2"
        private const val DNS_IP = "10.77.0.1"

        fun isOn(context: Context) = context.getSharedPreferences("tokito_prefs", 0).getBoolean(PREF_ON, false)
        fun blockedCount(context: Context) = context.getSharedPreferences("tokito_prefs", 0).getInt(PREF_BLOCKED, 0)
        /** The system consent dialog to show first, or null when the user already approved. */
        fun consentIntent(context: Context): Intent? = VpnService.prepare(context)
        fun start(context: Context) { context.startService(Intent(context, DnsGuardService::class.java)) }
        /** After a reboot or an update nothing runs although the switch says on: starts it again, or turns the switch off if Android's consent is gone. */
        fun restore(context: Context) {
            if (!isOn(context)) return
            if (consentIntent(context) == null) runCatching { start(context) }.onFailure { Log.w(TAG, "could not restart: ${it.message}") }
            else context.getSharedPreferences("tokito_prefs", 0).edit().putBoolean(PREF_ON, false).apply()
        }
        fun stop(context: Context) { context.startService(Intent(context, DnsGuardService::class.java).setAction(ACTION_STOP)) }
    }
}
