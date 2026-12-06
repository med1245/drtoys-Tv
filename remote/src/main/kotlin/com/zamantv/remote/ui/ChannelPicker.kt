package com.zamantv.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zamantv.remote.ui.theme.Amber
import com.zamantv.remote.ui.theme.Coral
import com.zamantv.remote.ui.theme.Cream
import com.zamantv.remote.ui.theme.Night
import com.zamantv.remote.ui.theme.Panel
import com.zamantv.remote.ui.theme.Sand
import com.zamantv.shared.ChannelInfo

/** Full channel picker pushed from the phone: tapping a station tunes the TV instantly. */
@Composable
fun ChannelPickerOverlay(
    channels: List<ChannelInfo>,
    currentId: String?,
    onSelect: (String) -> Unit,
    onClose: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0C0F16), Night)))
            .statusBarsPadding()
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "CHANNELS",
                        color = Cream,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp
                    )
                    Text(
                        "${channels.size} stations · tap to tune the TV",
                        color = Sand,
                        fontSize = 11.sp
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, "Close", tint = Cream)
                }
            }
            Spacer(Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
            ) {
                items(channels, key = { it.id }) { channel ->
                    val accent = channel.accent.toColorSafe()
                    val selected = channel.id == currentId
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (selected) accent.copy(alpha = 0.18f) else Panel
                            )
                            .border(
                                1.dp,
                                if (selected) accent.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.05f),
                                RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelect(channel.id) }
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    channel.logoText,
                                    color = Cream,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    channel.name,
                                    color = Cream,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    channel.category.uppercase(),
                                    color = Sand,
                                    fontSize = 8.sp,
                                    letterSpacing = 1.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            when {
                                selected -> "NOW ON THE TV"
                                channel.available -> "READY"
                                else -> "NO SOURCE SET"
                            },
                            color = when {
                                selected -> accent
                                channel.available -> Sand
                                else -> Coral
                            },
                            fontSize = 8.sp,
                            letterSpacing = 1.2.sp
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

private fun String?.toColorSafe(fallback: Color = Amber): Color =
    runCatching { Color(android.graphics.Color.parseColor(this ?: "")) }.getOrDefault(fallback)
