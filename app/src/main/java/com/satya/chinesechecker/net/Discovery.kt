package com.satya.chinesechecker.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper

/** Advertises a hosted game and finds games on the local network using Android NSD (mDNS). */
class Discovery(context: Context) {

    data class FoundGame(val name: String, val host: String, val port: Int)

    private val app = context.applicationContext
    private val nsd = app.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val main = Handler(Looper.getMainLooper())
    private var regListener: NsdManager.RegistrationListener? = null
    private var discListener: NsdManager.DiscoveryListener? = null
    private val resolveQueue = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    private val found = LinkedHashMap<String, FoundGame>()
    private var multicastLock: WifiManager.MulticastLock? = null

    var onChanged: ((List<FoundGame>) -> Unit)? = null

    fun advertise(gameName: String, port: Int) {
        stopAdvertising()
        val info = NsdServiceInfo().apply {
            serviceName = gameName
            serviceType = NetSession.SERVICE_TYPE
            setPort(port)
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) {}
            override fun onRegistrationFailed(i: NsdServiceInfo, code: Int) {}
            override fun onServiceUnregistered(i: NsdServiceInfo) {}
            override fun onUnregistrationFailed(i: NsdServiceInfo, code: Int) {}
        }
        regListener = l
        try { nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l) } catch (_: Exception) { regListener = null }
    }

    fun stopAdvertising() {
        regListener?.let { try { nsd.unregisterService(it) } catch (_: Exception) { } }
        regListener = null
    }

    fun startDiscovery() {
        stopDiscovery()
        found.clear(); publish()
        try {
            val wifi = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
            multicastLock = wifi.createMulticastLock("cc-discovery").apply { setReferenceCounted(false); acquire() }
        } catch (_: Exception) { }
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceFound(info: NsdServiceInfo) {
                main.post { resolveQueue.add(info); resolveNext() }
            }
            override fun onServiceLost(info: NsdServiceInfo) {
                main.post { if (found.remove(info.serviceName) != null) publish() }
            }
        }
        discListener = l
        try { nsd.discoverServices(NetSession.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l) } catch (_: Exception) { discListener = null }
    }

    @Suppress("DEPRECATION")
    private fun resolveNext() {
        if (resolving) return
        val info = resolveQueue.removeFirstOrNull() ?: return
        resolving = true
        try {
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(i: NsdServiceInfo, errorCode: Int) {
                    main.post { resolving = false; resolveNext() }
                }
                override fun onServiceResolved(i: NsdServiceInfo) {
                    val addr = if (Build.VERSION.SDK_INT >= 34) i.hostAddresses.firstOrNull { it.address.size == 4 } ?: i.hostAddresses.firstOrNull()
                    else i.host
                    main.post {
                        resolving = false
                        addr?.hostAddress?.let { found[i.serviceName] = FoundGame(i.serviceName, it, i.port); publish() }
                        resolveNext()
                    }
                }
            })
        } catch (_: Exception) { resolving = false }
    }

    private fun publish() { onChanged?.invoke(found.values.toList()) }

    fun stopDiscovery() {
        discListener?.let { try { nsd.stopServiceDiscovery(it) } catch (_: Exception) { } }
        discListener = null
        resolveQueue.clear(); resolving = false
        try { multicastLock?.release() } catch (_: Exception) { }
        multicastLock = null
    }

    fun stopAll() { stopAdvertising(); stopDiscovery() }
}
