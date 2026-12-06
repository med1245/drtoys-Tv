package com.zamantv.tv.control

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import com.zamantv.shared.ZamanProtocol

/**
 * Advertises the TV on the local network with Android NSD so the phone app can
 * discover it without typing an IP address. Failure is non-fatal: the QR code
 * and manual address entry remain available.
 */
class NsdAdvertiser(private val context: Context) {

    private var manager: NsdManager? = null
    private var listener: NsdManager.RegistrationListener? = null

    fun start(port: Int, deviceName: String, requiresPin: Boolean) {
        stop()
        val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "${ZamanProtocol.SERVICE_NAME}-${android.os.Build.MODEL ?: "TV"}"
            serviceType = ZamanProtocol.SERVICE_TYPE
            setPort(port)
            setAttribute("name", deviceName)
            setAttribute("v", ZamanProtocol.VERSION.toString())
            setAttribute("pin", if (requiresPin) "1" else "0")
        }
        val registration = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                Log.i(TAG, "NSD registered as ${info.serviceName}")
            }

            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                Log.w(TAG, "NSD registration failed: $errorCode")
            }

            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit

            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
        }
        manager = nsd
        listener = registration
        runCatching { nsd.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registration) }
            .onFailure { Log.w(TAG, "NSD unavailable", it) }
    }

    fun stop() {
        val nsd = manager
        val registration = listener
        if (nsd != null && registration != null) {
            runCatching { nsd.unregisterService(registration) }
        }
        manager = null
        listener = null
    }

    private companion object {
        const val TAG = "NsdAdvertiser"
    }
}
