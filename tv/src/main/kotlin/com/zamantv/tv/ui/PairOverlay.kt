package com.zamantv.tv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.zamantv.shared.PairingPayload
import com.zamantv.tv.ui.theme.Amber
import com.zamantv.tv.ui.theme.Cream
import com.zamantv.tv.ui.theme.DeepInk
import com.zamantv.tv.ui.theme.Muted
import com.zamantv.tv.ui.theme.Panel
import com.zamantv.tv.ui.theme.Teal
import kotlinx.coroutines.delay

/**
 * "Connect Phone" panel: QR code, short-lived PIN and live connection status.
 * Mirrors the reference site's pairing guide, but talks to the native remote app.
 */
@Composable
fun PairOverlay(
    deviceName: String,
    pin: String,
    lanAddress: String?,
    port: Int,
    pairedDevices: List<String>,
    connectedPhones: Int,
    serverRunning: Boolean,
    onRotatePin: () -> Unit,
    onUnpairAll: () -> Unit,
    onClose: () -> Unit
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(200)
        runCatching { closeFocus.requestFocus() }
    }

    val payload = remember(lanAddress, port, pin, deviceName) {
        lanAddress?.let { PairingPayload(it, port, pin, deviceName).toUri() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF20A0C11)),
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier
                .padding(28.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(Panel, DeepInk)))
                .padding(30.dp),
            horizontalArrangement = Arrangement.spacedBy(34.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "SCAN TO CONNECT",
                    color = Amber,
                    fontSize = 11.sp,
                    letterSpacing = 3.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .size(240.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                        .padding(10.dp)
                ) {
                    if (payload != null) {
                        QrCode(payload, Modifier.fillMaxSize())
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                "No LAN address",
                                color = Color.Black.copy(alpha = 0.6f),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (payload != null) "Scan with Zaman Remote · new code every 5 minutes"
                    else "Connect the TV to Wi-Fi or Ethernet",
                    color = Muted,
                    fontSize = 10.sp,
                    letterSpacing = 0.5.sp,
                    maxLines = 1
                )
            }

            Column(Modifier.width(430.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PhoneAndroid, null, tint = Amber, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "ZAMAN REMOTE",
                        color = Cream,
                        fontSize = 20.sp,
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Install Zaman Remote on a phone on the same Wi-Fi, then scan this code — " +
                        "or open the app and type the pairing PIN below.",
                    color = Muted,
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(18.dp))
                Text("PAIRING PIN", color = Amber, fontSize = 10.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pin.forEach { digit ->
                        Box(
                            Modifier
                                .size(width = 46.dp, height = 62.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0B0D12))
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                digit.toString(),
                                color = Amber,
                                fontSize = 30.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    FocusButton(onClick = onRotatePin, accent = Teal) {
                        Column(
                            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.Refresh, "New code", tint = Teal, modifier = Modifier.size(18.dp))
                            Text("NEW", color = Teal, fontSize = 8.sp, letterSpacing = 1.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "The PIN expires automatically every 5 minutes.",
                    color = Muted,
                    fontSize = 10.sp
                )

                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(
                                if (connectedPhones > 0) Teal else if (serverRunning) Amber else com.zamantv.tv.ui.theme.SignalRed,
                                RoundedCornerShape(4.dp)
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            !serverRunning -> "Control server unavailable — free port ${port} and reopen the app"
                            connectedPhones > 0 -> "$connectedPhones phone${if (connectedPhones == 1) "" else "s"} connected"
                            else -> "Waiting for a phone · server on port $port"
                        },
                        color = Cream,
                        fontSize = 12.sp
                    )
                }

                if (pairedDevices.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "KNOWN PHONES",
                        color = Amber,
                        fontSize = 9.sp,
                        letterSpacing = 2.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    pairedDevices.take(3).forEach { device ->
                        Text("· $device", color = Muted, fontSize = 11.sp)
                    }
                }

                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FocusButton(onClick = onUnpairAll, accent = com.zamantv.tv.ui.theme.SignalRed) {
                        Text(
                            "UNPAIR ALL",
                            color = Cream,
                            fontSize = 10.sp,
                            letterSpacing = 2.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                    FocusButton(
                        onClick = onClose,
                        accent = Amber,
                        modifier = Modifier.focusRequester(closeFocus)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Close, null, tint = Cream, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("DONE", color = Cream, fontSize = 10.sp, letterSpacing = 2.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QrCode(payload: String, modifier: Modifier = Modifier) {
    val matrix = remember(payload) {
        runCatching {
            QRCodeWriter().encode(
                payload,
                BarcodeFormat.QR_CODE,
                512,
                512,
                mapOf(EncodeHintType.MARGIN to 0)
            )
        }.getOrNull()
    }
    Canvas(modifier) {
        val modules = matrix ?: return@Canvas
        val count = modules.width
        if (count == 0) return@Canvas
        val cell = size.minDimension / count
        for (y in 0 until count) {
            for (x in 0 until count) {
                if (modules.get(x, y)) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(x * cell, y * cell),
                        size = Size(cell + 0.6f, cell + 0.6f)
                    )
                }
            }
        }
    }
}
