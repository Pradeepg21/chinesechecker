package com.satya.chinesechecker.net

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Online play over the local network (Wi-Fi or mobile hotspot).
 * One device hosts (authoritative game state); others connect with TCP.
 * Messages are single-line JSON objects with a "t" (type) field.
 *
 * Lives as a singleton so the connection survives moving from the lobby to the game screen.
 */
object NetSession {
    const val DEFAULT_PORT = 47615
    const val SERVICE_TYPE = "_ccmulti._tcp."
    const val PROTOCOL = 1

    interface Listener {
        /** [clientId] is the sender (host side) or 0 for messages from the host (client side). */
        fun onMessage(clientId: Int, msg: JSONObject)
        fun onDisconnected(clientId: Int)
    }

    private val main = Handler(Looper.getMainLooper())
    private val pending = ArrayList<Pair<Int, Any>>() // queued while no listener is attached
    var listener: Listener? = null
        set(v) {
            field = v
            if (v != null) {
                val copy = ArrayList(pending); pending.clear()
                for ((id, m) in copy) if (m is JSONObject) v.onMessage(id, m) else v.onDisconnected(id)
            }
        }

    var isHost = false; private set

    /** Host side: which seat each connected client plays. */
    val clientSeats = ConcurrentHashMap<Int, Int>()
    val isActive get() = server != null || hostConn != null

    private var server: ServerSocket? = null
    private val clients = ConcurrentHashMap<Int, Conn>()
    private val nextId = AtomicInteger(1)
    private var hostConn: Conn? = null

    private fun dispatch(id: Int, msg: JSONObject) = main.post {
        val l = listener; if (l != null) l.onMessage(id, msg) else pending.add(id to msg)
    }

    private fun dispatchGone(id: Int) = main.post {
        val l = listener; if (l != null) l.onDisconnected(id) else pending.add(id to Unit)
    }

    private class Conn(val id: Int, val socket: Socket) {
        private val out = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
        private val writer = Executors.newSingleThreadExecutor()
        @Volatile var closed = false

        fun start(onMsg: (JSONObject) -> Unit, onGone: () -> Unit) {
            Thread({
                try {
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    while (true) {
                        val line = reader.readLine() ?: break
                        try { onMsg(JSONObject(line)) } catch (_: Exception) { }
                    }
                } catch (_: Exception) { }
                if (!closed) { close(); onGone() }
            }, "cc-net-$id").start()
        }

        fun send(msg: JSONObject) {
            if (closed) return
            val line = msg.toString()
            writer.execute {
                try { out.write(line); out.write("\n"); out.flush() } catch (_: Exception) { }
            }
        }

        fun close() {
            closed = true
            writer.execute { try { socket.close() } catch (_: Exception) { } }
            writer.shutdown()
        }
    }

    // ------------------------------------------------------------------ host

    /** Opens the server socket. Returns the port, calls back on the main thread. */
    fun startHost(onReady: (port: Int?) -> Unit) {
        close()
        isHost = true
        Thread {
            val ss = try {
                ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(DEFAULT_PORT)) }
            } catch (e: Exception) {
                try { ServerSocket(0) } catch (e2: Exception) { null }
            }
            server = ss
            main.post { onReady(ss?.localPort) }
            if (ss == null) return@Thread
            while (!ss.isClosed) {
                try {
                    val s = ss.accept()
                    s.tcpNoDelay = true
                    val id = nextId.getAndIncrement()
                    val c = Conn(id, s)
                    clients[id] = c
                    c.start({ dispatch(id, it) }, { clients.remove(id); dispatchGone(id) })
                } catch (_: Exception) { break }
            }
        }.start()
    }

    fun sendTo(clientId: Int, msg: JSONObject) { clients[clientId]?.send(msg) }

    fun broadcast(msg: JSONObject, except: Int = -1) {
        for ((id, c) in clients) if (id != except) c.send(msg)
    }

    fun kick(clientId: Int) { clients.remove(clientId)?.close() }

    fun clientIds(): Set<Int> = clients.keys

    // ------------------------------------------------------------------ client

    fun connect(host: String, port: Int, onResult: (ok: Boolean, error: String?) -> Unit) {
        close()
        isHost = false
        Thread {
            try {
                val s = Socket()
                s.connect(InetSocketAddress(host, port), 6000)
                s.tcpNoDelay = true
                val c = Conn(0, s)
                hostConn = c
                c.start({ dispatch(0, it) }, { hostConn = null; dispatchGone(0) })
                main.post { onResult(true, null) }
            } catch (e: Exception) {
                main.post { onResult(false, e.message ?: "Could not connect") }
            }
        }.start()
    }

    fun sendToHost(msg: JSONObject) { hostConn?.send(msg) }

    // ------------------------------------------------------------------ common

    fun close() {
        try { server?.close() } catch (_: Exception) { }
        server = null
        clients.values.forEach { it.close() }
        clients.clear()
        clientSeats.clear()
        hostConn?.close(); hostConn = null
        pending.clear()
    }

    /** Best guess at this device's LAN IPv4 address (Wi-Fi or hotspot). */
    fun localIpAddress(): String? = try {
        val candidates = ArrayList<Pair<String, String>>()
        for (ni in NetworkInterface.getNetworkInterfaces()) {
            if (!ni.isUp || ni.isLoopback) continue
            for (a in ni.inetAddresses) if (a is Inet4Address && !a.isLoopbackAddress && a.isSiteLocalAddress) {
                candidates.add(ni.name to a.hostAddress!!)
            }
        }
        (candidates.firstOrNull { it.first.startsWith("wlan") || it.first.startsWith("ap") || it.first.startsWith("swlan") }
            ?: candidates.firstOrNull())?.second
    } catch (_: Exception) { null }

    fun msg(type: String) = JSONObject().put("t", type)
}
