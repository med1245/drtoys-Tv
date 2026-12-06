package com.zamantv.remote.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import com.zamantv.shared.ZamanProtocol

data class DiscoveredTv(val name: String, val host: String, val port: Int)

/**
 * Finds televisions that advertise `_zamanremote._tcp` via Android NSD.
 * Discovery is best-effort: QR scanning and manual address entry always work.
 */
class DeviceDiscovery(context: Context) {

    private val manager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var resolving = false

    fun start(onDevice: (DiscoveredTv) -> Unit, onFinished: (String) -> Unit = {}) {
        val nsd = manager ?: run {
            onFinished("This phone does not support network discovery.")
            return
        }
        stop()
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
                if (resolving) return
                resolving = true
                nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                        resolving = false
                        Log.d(TAG, "resolve failed: $errorCode")
                    }

                    override fun onServiceResolved(info: NsdServiceInfo) {
                        resolving = false
                        val host = info.host?.hostAddress ?: return
                        val name = info.attributes?.get("name")?.toString(Charsets.UTF_8)
                            ?: info.serviceName
                        onDevice(DiscoveredTv(name, host, info.port))
                    }
                })
            }
        }
        discoveryListener = listener
        runCatching {
            nsd.discoverServices(ZamanProtocol.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            onFinished("Network discovery could not start.")
        }
    }

    fun stop() {
        val nsd = manager ?: return
        val listener = discoveryListener ?: return
        runCatching { nsd.stopServiceDiscovery(listener) }
        discoveryListener = null
    }

    private companion object {
        const val TAG = "DeviceDiscovery"
    }
}
