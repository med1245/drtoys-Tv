package com.zamantv.remote.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import com.zamantv.shared.ZamanProtocol

data class DiscoveredTv(val name: String, val host: String, val port: Int)

/**
 * Finds televisions that advertise `_zamanremote._tcp` via Android NSD.
 *
 * Android only allows one `resolveService` call in flight per NsdManager, and a
 * second concurrent call throws `IllegalArgumentException` (a crash on several
 * Android 10+ builds). Found services are therefore queued and resolved one at a
 * time, and every NsdManager call is wrapped: discovery is best-effort and must
 * never take the app down.
 */
class DeviceDiscovery(context: Context) {

    private val manager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val pending = ArrayDeque<NsdServiceInfo>()
    private var resolving = false

    fun start(onDevice: (DiscoveredTv) -> Unit, onFinished: (String) -> Unit = {}) {
        val nsd = manager ?: run {
            onFinished("This phone does not support network discovery.")
            return
        }
        stop()
        pending.clear()
        resolving = false

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                onFinished("Network discovery is unavailable on this Wi-Fi.")
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType != ZamanProtocol.SERVICE_TYPE) return
                synchronized(pending) { pending.addLast(serviceInfo) }
                resolveNext(nsd, onDevice)
            }
        }
        discoveryListener = listener
        runCatching {
            nsd.discoverServices(ZamanProtocol.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            Log.w(TAG, "discovery failed", it)
            onFinished("Network discovery could not start.")
        }
    }

    private fun resolveNext(nsd: NsdManager, onDevice: (DiscoveredTv) -> Unit) {
        synchronized(pending) {
            if (resolving) return
            val next = pending.removeFirstOrNull() ?: return
            resolving = true

            runCatching {
                nsd.resolveService(next, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                        Log.d(TAG, "resolve failed: $errorCode")
                        finishResolve(nsd, onDevice)
                    }

                    override fun onServiceResolved(info: NsdServiceInfo) {
                        val host = info.host?.hostAddress
                        if (host != null) {
                            val name = info.attributes?.get("name")?.toString(Charsets.UTF_8)
                                ?: info.serviceName
                            onDevice(DiscoveredTv(name, host, info.port))
                        }
                        finishResolve(nsd, onDevice)
                    }
                })
            }.onFailure {
                Log.w(TAG, "resolve threw", it)
                synchronized(pending) { resolving = false }
            }
        }
    }

    private fun finishResolve(nsd: NsdManager, onDevice: (DiscoveredTv) -> Unit) {
        synchronized(pending) { resolving = false }
        resolveNext(nsd, onDevice)
    }

    fun stop() {
        val nsd = manager ?: return
        val listener = discoveryListener ?: return
        runCatching { nsd.stopServiceDiscovery(listener) }
        discoveryListener = null
        synchronized(pending) { pending.clear() }
        resolving = false
    }

    private companion object {
        const val TAG = "DeviceDiscovery"
    }
}
