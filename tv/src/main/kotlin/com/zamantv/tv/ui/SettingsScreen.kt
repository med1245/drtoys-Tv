package com.zamantv.tv.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zamantv.tv.TvMode
import com.zamantv.tv.TvUiState
import com.zamantv.tv.ui.theme.Amber
import com.zamantv.tv.ui.theme.Cream
import com.zamantv.tv.ui.theme.Ink
import com.zamantv.tv.ui.theme.Muted
import com.zamantv.tv.ui.theme.Panel
import com.zamantv.tv.ui.theme.SignalRed
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    ui: TvUiState,
    lanAddress: String?,
    port: Int,
    pairedDevices: List<String>,
    connectedPhones: Int,
    serverRunning: Boolean,
    onClose: () -> Unit,
    onToggleCrt: (Boolean) -> Unit,
    onToggleBoot: (Boolean) -> Unit,
    onSleep: (Int) -> Unit,
    onEditCatalog: (Boolean) -> Unit,
    onApplyCatalog: (String) -> Unit,
    onUnpairAll: () -> Unit,
    onRotatePin: () -> Unit,
    viewMode: TvMode = TvMode.ORIGINAL,
    onSetViewMode: (TvMode) -> Unit = {},
    onOpenSiteDiagnostics: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(200)
        runCatching { closeFocus.requestFocus() }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xF20A0C11), Color(0xFA040509))))
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FocusButton(
                    onClick = onClose,
                    modifier = Modifier.focusRequester(closeFocus),
                    accent = Amber
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ArrowBack, "Back", tint = Cream, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("BACK", color = Cream, fontSize = 10.sp, letterSpacing = 2.sp)
                    }
                }
                Spacer(Modifier.width(22.dp))
                Column {
                    Text(
                        "TELEVISION SETUP",
                        color = Cream,
                        fontSize = 24.sp,
                        letterSpacing = 5.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "PICTURE · VIEWING MODE · TIMERS · PHONES",
                        color = Amber,
                        fontSize = 10.sp,
                        letterSpacing = 2.sp
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionTitle("VIEWING MODE")
                SettingRow(
                    title = "Original Zaman TV website (primary)",
                    value = if (viewMode == TvMode.ORIGINAL) "ACTIVE" else "SWITCH",
                    onClick = { onSetViewMode(TvMode.ORIGINAL) }
                )
                SettingRow(
                    title = "Native player (Media3)",
                    value = if (viewMode == TvMode.NATIVE) "ACTIVE" else "SWITCH",
                    onClick = { onSetViewMode(TvMode.NATIVE) }
                )
                SettingRow(
                    title = "Original site diagnostics",
                    value = "OPEN",
                    onClick = onOpenSiteDiagnostics
                )

                SectionTitle("PICTURE")
                SettingRow(
                    title = "CRT scanlines & vignette",
                    value = if (ui.crtEffects) "ON" else "OFF",
                    onClick = { onToggleCrt(!ui.crtEffects) }
                )
                SettingRow(
                    title = "Startup sequence",
                    value = if (ui.bootAnimation) "ON" else "OFF",
                    onClick = { onToggleBoot(!ui.bootAnimation) }
                )

                SectionTitle("TIMERS")
                SettingRow(
                    title = "Sleep timer",
                    value = if (ui.sleepMinutes > 0) "${ui.sleepMinutes} MIN" else "OFF",
                    onClick = {
                        val options = listOf(0, 15, 30, 60, 90)
                        val next = options[(options.indexOf(ui.sleepMinutes).coerceAtLeast(0) + 1) % options.size]
                        onSleep(next)
                    }
                )

                SectionTitle("AUTHORIZED CHANNEL SOURCE")
                SettingRow(
                    title = "Channel catalogue URL (JSON)",
                    value = ui.catalogUrl.ifBlank { "BUNDLED ONLY" }.let {
                        if (it.length > 46) it.take(44) + "…" else it
                    },
                    onClick = { onEditCatalog(true) }
                )

                SectionTitle("PHONE REMOTE")
                SettingRow(
                    title = "Paired phones",
                    value = if (pairedDevices.isEmpty()) "NONE" else pairedDevices.joinToString(", ").let {
                        if (it.length > 34) it.take(32) + "…" else it
                    },
                    onClick = { onRotatePin() }
                )
                SettingRow(
                    title = "Unpair all phones",
                    value = "RESET",
                    danger = true,
                    onClick = onUnpairAll
                )

                SectionTitle("SYSTEM")
                InfoRow("Local control server", when {
                    !serverRunning -> "UNAVAILABLE (PORT BUSY)"
                    else -> "LISTENING · PORT $port"
                })
                InfoRow("LAN address", lanAddress ?: "NO PRIVATE IPv4 ADDRESS FOUND")
                InfoRow("Connected phones", "$connectedPhones")
                InfoRow("Protocol", "Zaman Remote Protocol v1 · LAN only")

                Spacer(Modifier.height(24.dp))
            }
        }

        if (ui.editingCatalog) {
            CatalogEditor(
                initial = ui.catalogUrl,
                onCancel = { onEditCatalog(false) },
                onApply = onApplyCatalog
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Row(Modifier.padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 16.dp, height = 2.dp).background(Amber))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Amber, fontSize = 10.sp, letterSpacing = 3.sp)
    }
}

@Composable
private fun SettingRow(
    title: String,
    value: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    FocusButton(onClick = onClick, accent = if (danger) SignalRed else Amber) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = Cream, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(
                value.uppercase(),
                color = if (danger) SignalRed else Amber,
                fontSize = 10.sp,
                letterSpacing = 1.5.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Panel.copy(alpha = 0.6f))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(value.uppercase(), color = Cream.copy(alpha = 0.85f), fontSize = 10.sp, letterSpacing = 1.sp)
    }
}

@Composable
private fun CatalogEditor(
    initial: String,
    onCancel: () -> Unit,
    onApply: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    val fieldFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(250)
        runCatching { fieldFocus.requestFocus() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xD9000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .width(760.dp)
                .background(Panel)
                .padding(28.dp)
        ) {
            Text(
                "AUTHORIZED CHANNEL CATALOGUE",
                color = Cream,
                fontSize = 16.sp,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Paste the https:// URL of a channel JSON catalogue you have the right to use. " +
                    "Channels with matching ids override the bundled stream URLs; new ids are added. " +
                    "Leave empty to return to the bundled line-up.",
                color = Muted,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Ink)
                    .padding(14.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = TextStyle(color = Cream, fontSize = 15.sp, fontFamily = FontFamily.Monospace),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(fieldFocus)
                )
                if (text.isEmpty()) {
                    Text("https://example.com/zaman-channels.json", color = Muted, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusButton(onClick = { onApply(text) }, accent = Amber) {
                    Row(
                        Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Check, null, tint = Cream, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("APPLY", color = Cream, fontSize = 11.sp, letterSpacing = 2.sp)
                    }
                }
                FocusButton(onClick = onCancel, accent = Muted) {
                    Text(
                        "CANCEL",
                        color = Cream,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}
