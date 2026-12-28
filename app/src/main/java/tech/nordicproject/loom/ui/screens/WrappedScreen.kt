package tech.nordicproject.loom.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.R
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.LoomCoverImage
import tech.nordicproject.loom.ui.components.LoomThread
import tech.nordicproject.loom.ui.components.PageTitle
import tech.nordicproject.loom.ui.components.SectionHeading
import tech.nordicproject.loom.ui.components.WovenArt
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
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column {
                PageTitle("Your", "Wrapped")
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

        // Poster: listening time first, then the numbers and the most played track
        item {
            val topTrack = w.topTracks.firstOrNull()
            val time = if (w.totalMinutes >= 60) "${w.totalMinutes / 60}h ${w.totalMinutes % 60}m" else "${w.totalMinutes} min"
            val ink = LoomColors.OnAccent
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoomColors.BrandPrimary),
            ) {
                WovenArt(R.drawable.woven_wrapped_m, Modifier.matchParentSize())
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(
                        text = time,
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (time.length > 6) 60.sp else 76.sp,
                        lineHeight = 78.sp,
                        letterSpacing = (-2).sp,
                        color = ink,
                        maxLines = 1,
                    )
                    Text(
                        text = w.topArtists.firstOrNull()?.let { "of pure music, mostly with ${it.name}." } ?: "of pure music.",
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        color = ink,
                        modifier = Modifier.widthIn(max = 230.dp),
                    )
                    Row(
                        modifier = Modifier.padding(top = 22.dp),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                    ) {
                        PosterStat("${w.totalPlays}", if (w.totalPlays == 1L) "play" else "plays", ink)
                        PosterStat("${w.activeDaysCount}", if (w.activeDaysCount == 1L) "active day" else "active days", ink)
                    }
                    Spacer(Modifier.height(96.dp))
                    if (topTrack != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LoomColors.BgWhite)
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LoomCoverImage(topTrack.coverUrl, size = 60.dp, radius = 8.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = topTrack.title,
                                    fontFamily = LoomUiFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = LoomColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Your most played track",
                                    fontFamily = LoomUiFont,
                                    fontSize = 13.sp,
                                    color = LoomColors.TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top artists, each drawn as a thread as long as its share of plays
        if (w.topArtists.isNotEmpty()) {
            val most = w.topArtists.maxOf { it.plays }.coerceAtLeast(1)
            item { SectionHeading("Top", "artists") }
            itemsIndexed(w.topArtists.take(6)) { _, art ->
                Column(Modifier.fillMaxWidth().clickable { onArtistClick(art.name) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = art.name,
                            fontFamily = LoomUiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.5.sp,
                            color = LoomColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text("${art.plays} plays", fontFamily = LoomUiFont, fontSize = 13.sp, color = LoomColors.TextMuted)
                    }
                    LoomThread(
                        fraction = (art.plays.toFloat() / most.toFloat()).coerceIn(0.05f, 1f),
                        moving = false,
                        amplitude = 4.dp,
                        restColor = null,
                        modifier = Modifier.fillMaxWidth().height(16.dp),
                    )
                }
            }
        }

        // Top tracks
        if (w.topTracks.isNotEmpty()) {
            item { SectionHeading("Top", "tracks") }
            itemsIndexed(w.topTracks.take(8)) { _, tr ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LoomCoverImage(tr.coverUrl, size = 50.dp, radius = 8.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = tr.title,
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = LoomColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text("${tr.plays} plays", fontFamily = LoomUiFont, fontSize = 13.sp, color = LoomColors.TextMuted)
                }
            }
        }
    }
}

@Composable
private fun PosterStat(value: String, label: String, color: Color) {
    Column {
        Text(value, fontFamily = LoomDisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 28.sp, color = color)
        Text(label, fontFamily = LoomUiFont, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = color)
    }
}
