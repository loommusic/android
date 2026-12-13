package tech.nordicproject.loom.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.LoomCoverImage
import tech.nordicproject.loom.ui.components.SectionHeading
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

@Composable
fun WrappedScreen(
    state: LoomUiState,
    onSelectPeriod: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    bottomPadding: Dp,
) {
    val periods = listOf("7d" to "7 Days", "30d" to "30 Days", "90d" to "90 Days", "all" to "All Time")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Loom Wrapped",
                    fontFamily = LoomDisplayFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = LoomColors.TextPrimary,
                )
                Text(
                    text = "Your listening story & top obsessions",
                    fontSize = 13.5.sp,
                    color = LoomColors.TextSecondary,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LoomColors.BgSubtle)
                        .padding(4.dp),
                ) {
                    periods.forEach { (key, label) ->
                        val active = state.wrappedPeriod == key
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) LoomColors.BgWhite else Color.Transparent)
                                .clickable { onSelectPeriod(key) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontFamily = LoomUiFont,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (active) LoomColors.TextPrimary else LoomColors.TextMuted,
                            )
                        }
                    }
                }
            }
        }

        if (state.wrappedLoading) {
            item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = LoomColors.BrandPrimary)
                }
            }
            return@LazyColumn
        }

        val w = state.wrapped
        if (w == null) {
            item {
                Text("Listen to a few tracks to unlock your Wrapped.", color = LoomColors.TextSecondary)
            }
            return@LazyColumn
        }

        // Editorial Magazine Hero Card (Top #1 Most Played + Listening Minutes)
        item {
            val shape = RoundedCornerShape(24.dp)
            val topTrack = w.topTracks.firstOrNull()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF18151C), Color(0xFF2B1C1B), Color(0xFF3E221A))
                        )
                    )
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "LISTENING TIME",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                color = LoomColors.BrandPeach,
                            )
                            Text(
                                text = "${w.totalMinutes} min",
                                fontFamily = LoomDisplayFont,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 34.sp,
                                color = Color.White,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${w.totalPlays} plays", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                            Text("${w.activeDaysCount} active days", fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                        }
                    }

                    if (topTrack != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LoomCoverImage(topTrack.coverUrl, size = 56.dp, radius = 12.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#1 MOST PLAYED",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LoomColors.BrandPeach,
                                )
                                Text(
                                    text = topTrack.title,
                                    fontFamily = LoomDisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.5.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${topTrack.plays} plays",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Artists
        if (w.topArtists.isNotEmpty()) {
            item { SectionHeading("Top", "artists") }
            itemsIndexed(w.topArtists.take(6)) { idx, art ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LoomColors.BgAlabaster)
                        .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(14.dp))
                        .clickable { onArtistClick(art.name) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#${idx + 1}",
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = if (idx == 0) LoomColors.BrandPrimary else LoomColors.TextMuted,
                        modifier = Modifier.width(34.dp),
                    )
                    Text(
                        text = art.name,
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = LoomColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${art.plays} plays",
                        fontSize = 12.5.sp,
                        color = LoomColors.TextMuted,
                    )
                }
            }
        }

        // Top Tracks
        if (w.topTracks.isNotEmpty()) {
            item { SectionHeading("Top", "tracks") }
            itemsIndexed(w.topTracks.take(8)) { idx, tr ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LoomColors.BgAlabaster)
                        .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#${idx + 1}",
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (idx == 0) LoomColors.BrandPrimary else LoomColors.TextMuted,
                        modifier = Modifier.width(30.dp),
                    )
                    LoomCoverImage(tr.coverUrl, size = 44.dp, radius = 10.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = tr.title,
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = LoomColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("${tr.plays}×", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = LoomColors.BrandPrimary)
                }
            }
        }
    }
}
