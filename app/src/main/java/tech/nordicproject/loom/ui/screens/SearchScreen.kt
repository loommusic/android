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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.state.AppPage
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.state.SearchTab
import tech.nordicproject.loom.ui.components.LoomCoverImage
import tech.nordicproject.loom.ui.components.LoomTrackRow
import tech.nordicproject.loom.ui.components.SectionHeading
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

private data class GenreCardSpec(
    val name: String,
    val lightBg: Color,
    val darkBg: Color,
    val darkAccentBorder: Color,
)

private val INTERNATIONAL_GENRES = listOf(
    GenreCardSpec("Pop", Color(0xFFFFF0EB), Color(0xFF281A18), Color(0xFF4A2B26)),
    GenreCardSpec("Rap", Color(0xFFEEEFFF), Color(0xFF1A1B2E), Color(0xFF303358)),
    GenreCardSpec("Electronic", Color(0xFFEAF7FF), Color(0xFF14222D), Color(0xFF233E52)),
    GenreCardSpec("R&B", Color(0xFFFFEFF6), Color(0xFF281823), Color(0xFF4C2841)),
    GenreCardSpec("Rock", Color(0xFFF3F1ED), Color(0xFF23201D), Color(0xFF413B34)),
    GenreCardSpec("Indie", Color(0xFFEDF8F1), Color(0xFF15251D), Color(0xFF264736)),
    GenreCardSpec("Jazz", Color(0xFFFFF7E8), Color(0xFF282115), Color(0xFF4A3C23)),
    GenreCardSpec("Lo-Fi", Color(0xFFF2EEFF), Color(0xFF201A2F), Color(0xFF3B2E59)),
    GenreCardSpec("Afrobeats", Color(0xFFFFEFE6), Color(0xFF2A1D15), Color(0xFF503423)),
    GenreCardSpec("Classical", Color(0xFFF0F4F8), Color(0xFF182029), Color(0xFF2C3B4C)),
)

@Composable
fun SearchScreen(
    state: LoomUiState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSelectTab: (SearchTab) -> Unit,
    onBrowseGenre: (String) -> Unit,
    onClearGenre: () -> Unit,
    onPlaySearchSong: (ApiTrack) -> Unit,
    onPlayGenreTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onOpenPage: (AppPage) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    bottomPadding: Dp,
) {
    val hasResults = state.searchResults.isNotEmpty() ||
        state.searchBundle.artists.isNotEmpty() ||
        state.searchBundle.albums.isNotEmpty() ||
        state.searchBundle.playlists.isNotEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 14.dp),
            ) {
                Text(
                    text = "Search",
                    fontFamily = LoomDisplayFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = LoomColors.TextPrimary,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Songs, artists, albums, playlists...") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, null, tint = LoomColors.TextMuted)
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, "Clear", tint = LoomColors.TextMuted)
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearch(state.searchQuery) }),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LoomColors.BrandPrimary,
                        unfocusedBorderColor = LoomColors.BorderDefault,
                        focusedContainerColor = LoomColors.BgAlabaster,
                        unfocusedContainerColor = LoomColors.BgAlabaster,
                        focusedTextColor = LoomColors.TextPrimary,
                        unfocusedTextColor = LoomColors.TextPrimary,
                        focusedPlaceholderColor = LoomColors.TextMuted,
                        unfocusedPlaceholderColor = LoomColors.TextMuted,
                        cursorColor = LoomColors.BrandPrimary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Active Genre View
        if (state.activeGenre != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClearGenre) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary)
                    }
                    SectionHeading(state.activeGenre, "tracks")
                }
            }
            if (state.genreLoading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = LoomColors.BrandPrimary)
                    }
                }
            } else {
                items(state.genreTracks, key = { it.id }) { track ->
                    LoomTrackRow(
                        track = track,
                        isCurrent = state.currentTrack?.id == track.id,
                        isLiked = track.id in state.likedIds,
                        onPlay = { onPlayGenreTrack(track, state.genreTracks) },
                        onArtistClick = onArtistClick,
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
            return@LazyColumn
        }

        if (state.searchLoading) {
            item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = LoomColors.BrandPrimary)
                }
            }
            return@LazyColumn
        }

        // Multi-Entity Results Tabs (All / Songs / Artists / Albums / Playlists)
        if (hasResults) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(SearchTab.entries) { tab ->
                        val active = state.searchTab == tab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) LoomColors.BrandPrimary else LoomColors.BgSubtle)
                                .clickable { onSelectTab(tab) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = tab.label,
                                fontFamily = LoomUiFont,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                color = if (active) Color.White else LoomColors.TextSecondary,
                            )
                        }
                    }
                }
            }

            // Artists Section
            if ((state.searchTab == SearchTab.All || state.searchTab == SearchTab.Artists) &&
                state.searchBundle.artists.isNotEmpty()
            ) {
                item {
                    Column {
                        SectionHeading("Top", "artists", modifier = Modifier.padding(horizontal = 20.dp))
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.searchBundle.artists, key = { it.browseId }) { art ->
                                Column(
                                    modifier = Modifier
                                        .width(114.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(LoomColors.BgAlabaster)
                                        .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(16.dp))
                                        .clickable { onOpenPage(AppPage.Artist(art.browseId)) }
                                        .padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    LoomCoverImage(
                                        url = art.avatarUrl,
                                        size = 84.dp,
                                        radius = 42.dp,
                                        modifier = Modifier.clip(CircleShape),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = art.name,
                                        fontFamily = LoomUiFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = LoomColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = art.subtitle.ifEmpty { "Artist" },
                                        fontFamily = LoomUiFont,
                                        fontSize = 11.sp,
                                        color = LoomColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Songs Section (powered by Loom API /search -> auto-radio similar queue on tap!)
            if ((state.searchTab == SearchTab.All || state.searchTab == SearchTab.Songs) &&
                state.searchResults.isNotEmpty()
            ) {
                item {
                    SectionHeading("Songs", "", modifier = Modifier.padding(horizontal = 20.dp))
                }
                val list = if (state.searchTab == SearchTab.All) state.searchResults.take(6) else state.searchResults
                items(list, key = { it.id }) { track ->
                    LoomTrackRow(
                        track = track,
                        isCurrent = state.currentTrack?.id == track.id,
                        isLiked = track.id in state.likedIds,
                        onPlay = { onPlaySearchSong(track) },
                        onArtistClick = onArtistClick,
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }

            // Albums Section
            if ((state.searchTab == SearchTab.All || state.searchTab == SearchTab.Albums) &&
                state.searchBundle.albums.isNotEmpty()
            ) {
                item {
                    Column {
                        SectionHeading("Albums", "& EPs", modifier = Modifier.padding(horizontal = 20.dp))
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.searchBundle.albums, key = { it.browseId }) { alb ->
                                Column(
                                    modifier = Modifier
                                        .width(134.dp)
                                        .clickable { onOpenPage(AppPage.Album(alb.browseId)) },
                                ) {
                                    LoomCoverImage(alb.coverUrl, size = 134.dp, radius = 16.dp)
                                    Spacer(Modifier.height(7.dp))
                                    Text(
                                        text = alb.title,
                                        fontFamily = LoomUiFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp,
                                        color = LoomColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = alb.subtitle.ifEmpty { "Album" },
                                        fontFamily = LoomUiFont,
                                        fontSize = 11.5.sp,
                                        color = LoomColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Playlists Section
            if ((state.searchTab == SearchTab.All || state.searchTab == SearchTab.Playlists) &&
                state.searchBundle.playlists.isNotEmpty()
            ) {
                item {
                    Column {
                        SectionHeading("Featured", "playlists", modifier = Modifier.padding(horizontal = 20.dp))
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.searchBundle.playlists, key = { it.browseId }) { pl ->
                                Column(
                                    modifier = Modifier
                                        .width(134.dp)
                                        .clickable { onOpenPage(AppPage.ExternalPlaylist(pl.browseId)) },
                                ) {
                                    LoomCoverImage(pl.coverUrl, size = 134.dp, radius = 16.dp)
                                    Spacer(Modifier.height(7.dp))
                                    Text(
                                        text = pl.title,
                                        fontFamily = LoomUiFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp,
                                        color = LoomColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = pl.subtitle.ifEmpty { "Playlist" },
                                        fontFamily = LoomUiFont,
                                        fontSize = 11.5.sp,
                                        color = LoomColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Recent Searches + International Genre Browser
            if (state.recentSearches.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        SectionHeading("Recent", "searches")
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.recentSearches) { q ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(LoomColors.BgAlabaster)
                                        .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(12.dp))
                                        .clickable { onSubmitSearch(q) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Text(q, fontFamily = LoomUiFont, fontSize = 13.sp, color = LoomColors.TextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SectionHeading("Browse", "genres")
                    Spacer(Modifier.height(12.dp))
                    INTERNATIONAL_GENRES.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { spec ->
                                val bg = if (LoomColors.IsDark) spec.darkBg else spec.lightBg
                                val borderCol = if (LoomColors.IsDark) spec.darkAccentBorder else LoomColors.BorderSubtle
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(68.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(bg)
                                        .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                                        .clickable { onBrowseGenre(spec.name) }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        text = spec.name,
                                        fontFamily = LoomDisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.5.sp,
                                        color = LoomColors.TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
