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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zamantv.tv.data.Channel
import com.zamantv.tv.ui.theme.Amber
import com.zamantv.tv.ui.theme.Cream
import com.zamantv.tv.ui.theme.Ink
import com.zamantv.tv.ui.theme.Muted
import com.zamantv.tv.ui.theme.Panel
import com.zamantv.tv.ui.theme.SignalRed
import com.zamantv.tv.ui.theme.Teal
import kotlinx.coroutines.delay

/**
 * Full-screen channel guide. Grouped by catalogue category, three stations per row,
 * fully D-pad navigable. Selecting a station tunes the TV and closes the guide.
 */
@Composable
fun GuideScreen(
    channels: List<Channel>,
    currentId: String?,
    favorites: Set<String>,
    recents: List<String> = emptyList(),
    onSelect: (String) -> Unit,
    onClose: () -> Unit,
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
            .background(
                Brush.verticalGradient(listOf(Color(0xF20A0C11), Color(0xFA040509)))
            )
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 26.dp)) {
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
                        "PROGRAMME GUIDE",
                        color = Cream,
                        fontSize = 24.sp,
                        letterSpacing = 5.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "ZAMAN TV · ALL STATIONS · ${channels.size} CHANNELS",
                        color = Amber,
                        fontSize = 10.sp,
                        letterSpacing = 2.sp
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            val grouped = channels.groupBy { it.category }
            val recentChannels = recents
                .mapNotNull { id -> channels.firstOrNull { it.id == id } }
                .distinctBy { it.id }
                .take(3)
            LazyColumn(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (recentChannels.isNotEmpty()) {
                    item(key = "recent-head") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(width = 18.dp, height = 2.dp).background(Teal))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "RECENTLY WATCHED",
                                color = Teal,
                                fontSize = 11.sp,
                                letterSpacing = 3.sp
                            )
                        }
                    }
                    item(key = "recent-row") {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            recentChannels.forEach { channel ->
                                GuideCard(
                                    channel = channel,
                                    selected = channel.id == currentId,
                                    favorite = favorites.contains(channel.id),
                                    modifier = Modifier.weight(1f),
                                    onClick = { onSelect(channel.id) }
                                )
                            }
                            repeat(3 - recentChannels.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                grouped.forEach { (category, list) ->
                    item(key = "head-$category") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(width = 18.dp, height = 2.dp).background(Amber))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                category.uppercase(),
                                color = Amber,
                                fontSize = 11.sp,
                                letterSpacing = 3.sp
                            )
                        }
                    }
                    list.chunked(3).forEachIndexed { rowIndex, row ->
                        item(key = "row-$category-$rowIndex") {
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                row.forEach { channel ->
                                    GuideCard(
                                        channel = channel,
                                        selected = channel.id == currentId,
                                        favorite = favorites.contains(channel.id),
                                        modifier = Modifier.weight(1f),
                                        onClick = { onSelect(channel.id) }
                                    )
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}

@Composable
private fun GuideCard(
    channel: Channel,
    selected: Boolean,
    favorite: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val accent = channel.accent.toComposeColor()
    FocusButton(
        onClick = onClick,
        modifier = modifier,
        accent = accent,
        selected = selected
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelEmblem(
                    logoText = channel.logoText,
                    accent = accent,
                    size = 46,
                    dimmed = !channel.isAvailable
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            channel.name,
                            color = Cream,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (favorite) {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.Star, null, tint = Amber, modifier = Modifier.size(11.dp))
                        }
                    }
                    if (channel.nameAr.isNotBlank()) {
                        Text(channel.nameAr, color = Muted, fontSize = 11.sp)
                    }
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (channel.isAvailable) accent.copy(alpha = 0.18f) else Panel)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        if (channel.isAvailable) if (channel.demo) "DEMO" else "ON AIR" else "NO SRC",
                        color = if (channel.isAvailable) accent else SignalRed,
                        fontSize = 8.sp,
                        letterSpacing = 1.sp
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                channel.description,
                color = Muted,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
