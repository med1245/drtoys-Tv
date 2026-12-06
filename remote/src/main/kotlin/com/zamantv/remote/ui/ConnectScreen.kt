package com.zamantv.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zamantv.remote.data.SavedTv
import com.zamantv.remote.net.DiscoveredTv
import com.zamantv.remote.net.RemoteClient
import com.zamantv.remote.ui.theme.Amber
import com.zamantv.remote.ui.theme.Coral
import com.zamantv.remote.ui.theme.Cream
import com.zamantv.remote.ui.theme.Night
import com.zamantv.remote.ui.theme.Panel
import com.zamantv.remote.ui.theme.PanelHi
import com.zamantv.remote.ui.theme.Sand
import com.zamantv.remote.ui.theme.Teal

@Composable
fun ConnectScreen(
    saved: SavedTv?,
    nearby: List<DiscoveredTv>,
    connection: RemoteClient.Connection,
    status: String?,
    onScanQr: () -> Unit,
    onConnect: (String, Int?, String) -> Unit,
    onReconnect: (SavedTv) -> Unit,
    onForget: () -> Unit,
    onRefreshNearby: () -> Unit
) {
    var showForm by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    val busy = connection.phase == RemoteClient.Phase.CONNECTING ||
        connection.phase == RemoteClient.Phase.RECONNECTING

    Column(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0D1017), Night, Color(0xFF06070A)))
            )
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(26.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "ZAMAN",
                    color = Cream,
                    fontSize = 13.sp,
                    letterSpacing = 6.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Remote",
                    color = Amber,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black
                )
            }
            HandsetGlyph()
        }

        Text(
            "The missing remote for your living-room TV. " +
                "Channels, volume and playback — straight from your phone, over your own Wi-Fi.",
            color = Sand,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
        )

        if (busy) {
            StatusCard(
                title = if (connection.phase == RemoteClient.Phase.RECONNECTING) "Reconnecting…" else "Connecting…",
                detail = "Talking to ${connection.deviceName} on your local network.",
                tone = Amber,
                showSpinner = true
            )
            Spacer(Modifier.height(14.dp))
        }

        if (connection.phase == RemoteClient.Phase.FAILED || status != null) {
            StatusCard(
                title = "Not connected",
                detail = status ?: connection.message ?: "The TV did not answer.",
                tone = Coral
            )
            Spacer(Modifier.height(14.dp))
        }

        if (saved != null) {
            PanelCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Teal.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Tv, null, tint = Teal, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("YOUR PAIRED TV", color = Sand, fontSize = 9.sp, letterSpacing = 1.5.sp)
                        Text(saved.name, color = Cream, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("${saved.host}:${saved.port}", color = Sand, fontSize = 11.sp)
                    }
                    TextButton(onClick = onForget) {
                        Text("Forget", color = Sand, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { onReconnect(saved) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Night)
                ) {
                    Text("Reconnect", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        PrimaryAction(
            title = "Scan the QR code",
            subtitle = "Point at the code on your TV screen",
            icon = Icons.Rounded.QrCodeScanner,
            onClick = onScanQr
        )

        Spacer(Modifier.height(12.dp))

        PanelCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Keyboard, null, tint = Amber, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "Pair with a code",
                    color = Cream,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { showForm = !showForm }) {
                    Text(if (showForm) "Hide" else "Enter", color = Amber, fontSize = 12.sp)
                }
            }

            if (showForm) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("TV address (e.g. 192.168.1.24)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = remoteFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { value -> pin = value.filter(Char::isDigit).take(6) },
                    label = { Text("6-digit pairing PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = remoteFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { onConnect(address, null, pin) },
                    enabled = !busy && address.isNotBlank() && pin.length >= 4,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Night)
                ) {
                    Text("Connect", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Wifi, null, tint = Teal, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "TELEVISIONS ON THIS NETWORK",
                color = Sand,
                fontSize = 9.sp,
                letterSpacing = 1.5.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRefreshNearby) {
                Icon(Icons.Rounded.Refresh, "Search again", tint = Amber, modifier = Modifier.size(18.dp))
            }
        }

        if (nearby.isEmpty()) {
            Text(
                "Nothing found yet. Make sure Zaman TV is open on the television and both devices " +
                    "are on the same Wi-Fi, then tap refresh — or scan the QR code.",
                color = Sand,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            nearby.forEach { device ->
                NearbyRow(device) {
                    address = device.host
                    showForm = true
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(22.dp))
        Text(
            "No internet is required. The phone talks directly to the TV on your local network; " +
                "the TV never exposes its control server to the internet.",
            color = Sand.copy(alpha = 0.7f),
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun remoteFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Amber,
    unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
    focusedLabelColor = Amber,
    unfocusedLabelColor = Sand,
    focusedTextColor = Cream,
    unfocusedTextColor = Cream,
    cursorColor = Amber
)

@Composable
private fun PanelCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Panel)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        content()
    }
}

@Composable
private fun StatusCard(
    title: String,
    detail: String,
    tone: Color,
    showSpinner: Boolean = false
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tone.copy(alpha = 0.10f))
            .border(1.dp, tone.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showSpinner) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = tone,
                strokeWidth = 2.dp,
                trackColor = Color.White.copy(alpha = 0.1f)
            )
        } else {
            Box(Modifier.size(8.dp).background(tone, CircleShape))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = tone, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Cream.copy(alpha = 0.8f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun PrimaryAction(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(76.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Night)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(subtitle, fontSize = 11.sp, color = Night.copy(alpha = 0.7f))
            }
            Icon(Icons.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun NearbyRow(device: DiscoveredTv, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PanelHi)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Tv, null, tint = Amber, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(device.name, color = Cream, fontSize = 14.sp)
            Text("${device.host}:${device.port}", color = Sand, fontSize = 11.sp)
        }
        TextButton(onClick = onClick) {
            Text("Pair", color = Amber, fontSize = 12.sp)
        }
    }
}

@Composable
private fun HandsetGlyph() {
    Box(
        Modifier
            .size(width = 76.dp, height = 116.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(PanelHi, Panel)))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(7.dp).background(Amber, CircleShape))
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Panel)
                    .border(1.dp, Amber.copy(alpha = 0.6f), CircleShape)
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(6.dp).background(Teal, CircleShape))
                Box(Modifier.size(6.dp).background(Amber, CircleShape))
                Box(Modifier.size(6.dp).background(Coral, CircleShape))
            }
        }
    }
}
