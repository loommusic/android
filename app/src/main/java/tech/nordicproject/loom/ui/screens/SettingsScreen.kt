package tech.nordicproject.loom.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import tech.nordicproject.loom.R
import androidx.compose.foundation.layout.fillMaxHeight
import tech.nordicproject.loom.data.AudioCache
import tech.nordicproject.loom.ui.components.LoomIconButton
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.BuildConfig
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.DAILY_MIX_ART
import tech.nordicproject.loom.ui.components.LoomPrimaryButton
import tech.nordicproject.loom.ui.components.LoomUserAvatar
import tech.nordicproject.loom.ui.components.PageTitle
import tech.nordicproject.loom.ui.components.WovenArt
import tech.nordicproject.loom.ui.theme.LOOM_ACCENT_PRESETS
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

/** One tile of the settings, and the page it opens. */
private enum class Section(val title: String, val icon: ImageVector) {
    Appearance("Appearance", Icons.Rounded.Palette),
    Cache("Cache", Icons.Rounded.DownloadDone),
    Profile("Profile", Icons.Rounded.Person),
    Playback("Playback", Icons.Rounded.GraphicEq),
}

@Composable
fun SettingsScreen(
    state: LoomUiState,
    onBack: () -> Unit,
    onPickAvatar: () -> Unit,
    onSaveSettings: (String, String, String, Boolean, String) -> Unit,
    onSetDarkMode: (Boolean) -> Unit,
    onSetAccentHex: (Long) -> Unit,
    onCheckForUpdates: () -> Unit,
    onStartYouTubeConnect: () -> Unit,
    onDisconnectYouTube: () -> Unit,
    onSignOut: () -> Unit,
    onSetCacheLimit: (Long) -> Unit,
    onSetSaveAhead: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onShowToast: (String) -> Unit,
    bottomPadding: Dp,
) {
    var section by rememberSaveable { mutableStateOf<Section?>(null) }
    val covered = state.nowPlayingOpen || state.visualOpen || state.studioSheetOpen || state.queueSheetOpen
    BackHandler(enabled = section != null && !covered) { section = null }

    AnimatedContent(
        targetState = section,
        transitionSpec = {
            val way = if (targetState != null) 1 else -1
            (slideInHorizontally { it * way / 5 } + fadeIn()) togetherWith (slideOutHorizontally { -it * way / 5 } + fadeOut())
        },
        label = "settings",
    ) { open ->
        when (open) {
            null -> SettingsHub(
                state = state,
                onBack = onBack,
                onOpen = { section = it },
                onCheckForUpdates = onCheckForUpdates,
                onSignOut = onSignOut,
                bottomPadding = bottomPadding,
            )
            else -> SettingsPage(open.title, { section = null }, bottomPadding) {
                when (open) {
                    Section.Appearance -> AppearanceSettings(state, onSetDarkMode, onSetAccentHex)
                    Section.Cache -> CacheSettings(state, onSetCacheLimit, onSetSaveAhead, onClearCache)
                    Section.Profile -> ProfileSettings(state, onPickAvatar, onSaveSettings)
                    Section.Playback -> PlaybackSettings(state, onSaveSettings, onStartYouTubeConnect, onDisconnectYouTube, onShowToast)
                }
            }
        }
    }
}

@Composable
private fun SettingsHub(
    state: LoomUiState,
    onBack: () -> Unit,
    onOpen: (Section) -> Unit,
    onCheckForUpdates: () -> Unit,
    onSignOut: () -> Unit,
    bottomPadding: Dp,
) {
    val user = state.user
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(LoomColors.BgWhite),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
    ) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp))
                    .background(LoomColors.BrandPrimary),
            ) {
                WovenArt(R.drawable.woven_wrapped_m, Modifier.matchParentSize())
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 26.dp)) {
                    LoomIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, background = LoomColors.BgWhite)
                    LoomUserAvatar(
                        user = user,
                        size = 92.dp,
                        modifier = Modifier.padding(top = 30.dp).border(4.dp, LoomColors.BgWhite, CircleShape).clip(CircleShape),
                    )
                    Text(
                        text = user?.displayName?.ifBlank { user.username } ?: "Listener",
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 42.sp,
                        lineHeight = 44.sp,
                        letterSpacing = (-1).sp,
                        color = LoomColors.OnAccent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                    Text(
                        text = "@${user?.username.orEmpty()}",
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = LoomColors.OnAccent,
                    )
                }
            }
        }
        item {
            val accentName = LOOM_ACCENT_PRESETS.firstOrNull { it.argb and 0xFFFFFFL == state.accentHex and 0xFFFFFFL }?.name ?: "Custom"
            val notes = mapOf(
                Section.Appearance to "${if (state.darkMode) "Dark" else "Light"}, $accentName",
                Section.Cache to "${formatSize(state.cacheBytes)} of ${formatSize(state.cacheLimitBytes)}",
                Section.Profile to if (user?.isPublic != false) "Visible to everyone" else "Private",
                Section.Playback to if (state.ytConnected) "YouTube connected" else "Quality and YouTube",
            )
            Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Section.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { SettingsTile(it, notes.getValue(it), { onOpen(it) }, Modifier.weight(1f)) }
                    }
                }
                SettingsRow(
                    icon = Icons.Rounded.SystemUpdate,
                    label = when {
                        state.updateDownloading -> "Downloading update..."
                        state.updateChecking -> "Checking for updates..."
                        else -> "Check for updates"
                    },
                    note = BuildConfig.VERSION_NAME,
                    enabled = !state.updateChecking && !state.updateDownloading,
                    onClick = onCheckForUpdates,
                )
                SettingsRow(Icons.AutoMirrored.Rounded.Logout, "Sign out", "", onClick = onSignOut, ink = LoomColors.Danger)
            }
        }
    }
}

@Composable
private fun SettingsTile(section: Section, note: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .height(146.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(LoomColors.BgAlabaster)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Box(Modifier.size(46.dp).background(LoomColors.BrandPeach, CircleShape), contentAlignment = Alignment.Center) {
            Icon(section.icon, null, tint = if (LoomColors.IsDark) LoomColors.TextPrimary else LoomColors.AccentDeep, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(section.title, fontFamily = LoomDisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = LoomColors.TextPrimary, maxLines = 1)
        Text(note, fontFamily = LoomUiFont, fontSize = 13.sp, color = LoomColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    label: String,
    note: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    ink: Color = LoomColors.TextPrimary,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(LoomColors.BgAlabaster)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(22.dp))
        Text(label, fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = ink, modifier = Modifier.weight(1f).padding(start = 14.dp))
        Text(note, fontFamily = LoomUiFont, fontSize = 13.5.sp, color = LoomColors.TextMuted)
    }
}

@Composable
private fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    bottomPadding: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomPadding + 24.dp),
    ) {
        LoomIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
        PageTitle(title, "", size = 46.sp, modifier = Modifier.padding(top = 18.dp, bottom = 22.dp))
        content()
    }
}

@Composable
private fun ColumnScope.CacheSettings(
    state: LoomUiState,
    onSetLimit: (Long) -> Unit,
    onSetSaveAhead: (Boolean) -> Unit,
    onClear: () -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    val songs = "${state.cachedTracks.size} song${if (state.cachedTracks.size == 1) "" else "s"}"
    val ahead = state.cacheAheadBytes.coerceAtMost(state.cacheBytes)
    val played = state.cacheBytes - ahead
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(LoomColors.AccentDeep)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 20.dp)) {
                Text(
                    text = formatSize(state.cacheBytes),
                    fontFamily = LoomDisplayFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 42.sp,
                    letterSpacing = (-1).sp,
                    color = LoomColors.Thread,
                    maxLines = 1,
                )
                Text(
                    text = "$songs, out of ${formatSize(state.cacheLimitBytes)} allowed",
                    fontFamily = LoomUiFont,
                    fontSize = 14.5.sp,
                    color = LoomColors.Thread.copy(alpha = 0.8f),
                )
            }
            WovenArt(R.drawable.woven_saved, Modifier.size(148.dp))
        }
        Row(
            Modifier
                .padding(start = 20.dp, end = 20.dp, top = 16.dp)
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(LoomColors.Thread.copy(alpha = 0.16f)),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val limit = state.cacheLimitBytes.coerceAtLeast(1L).toFloat()
            listOf(played to LoomColors.BrandPrimary, ahead to LoomColors.Thread).forEach { (bytes, fill) ->
                if (bytes > 0) Box(Modifier.weight((bytes / limit).coerceIn(0.02f, 1f)).fillMaxHeight().background(fill, CircleShape))
            }
            val free = 1f - state.cacheBytes / limit
            if (free > 0.01f) Spacer(Modifier.weight(free))
        }
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            listOf(Triple("Played", played, LoomColors.BrandPrimary), Triple("Saved ahead", ahead, LoomColors.Thread)).forEach { (label, bytes, dot) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(dot, CircleShape))
                    Text(
                        "$label ${formatSize(bytes)}",
                        modifier = Modifier.padding(start = 7.dp),
                        fontFamily = LoomUiFont,
                        fontSize = 13.5.sp,
                        color = LoomColors.Thread,
                    )
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 26.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text("Save songs ahead on Wi-Fi", fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = LoomColors.TextPrimary)
            Text(
                "Loom guesses what you will play next from your quick picks, mixes and recent likes, and gets it ready.",
                fontFamily = LoomUiFont,
                fontSize = 13.5.sp,
                color = LoomColors.TextSecondary,
            )
        }
        Switch(
            checked = state.saveAhead,
            onCheckedChange = onSetSaveAhead,
            colors = SwitchDefaults.colors(checkedTrackColor = LoomColors.BrandPrimary),
        )
    }
    SettingLabel("Space limit", "When it is full, the songs you play least make room for new ones.")
    Choices(
        options = AudioCache.LIMITS.map { it to if (it < AudioCache.GB) "512 MB" else "${it / AudioCache.GB} GB" },
        selected = state.cacheLimitBytes,
        onSelect = onSetLimit,
    )
    Spacer(Modifier.height(28.dp))
    SettingsRow(
        icon = Icons.Rounded.Delete,
        label = if (confirming) "Tap again to remove all songs" else "Clear the cache",
        note = if (confirming) "Your likes and playlists stay." else "",
        enabled = state.cachedTracks.isNotEmpty(),
        ink = LoomColors.Danger,
        onClick = {
            if (confirming) onClear()
            confirming = !confirming
        },
    )
}

@Composable
private fun SettingLabel(title: String, note: String = "") {
    Text(title, fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = LoomColors.TextPrimary, modifier = Modifier.padding(top = 26.dp))
    if (note.isNotEmpty()) {
        Text(note, fontFamily = LoomUiFont, fontSize = 13.5.sp, lineHeight = 19.sp, color = LoomColors.TextSecondary)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().background(LoomColors.BgSubtle, CircleShape).padding(5.dp)) {
        options.forEach { (value, label) ->
            val active = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (active) LoomColors.BrandPrimary else Color.Transparent)
                    .selectable(selected = active, role = Role.RadioButton) { onSelect(value) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontFamily = LoomUiFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = if (active) LoomColors.OnAccent else LoomColors.TextSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AppearanceSettings(state: LoomUiState, onSetDarkMode: (Boolean) -> Unit, onSetAccentHex: (Long) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        listOf(false to "Light", true to "Dark").forEach { (darkOption, label) ->
            ThemePreview(
                dark = darkOption,
                label = label,
                selected = state.darkMode == darkOption,
                onClick = { onSetDarkMode(darkOption) },
                modifier = Modifier.weight(1f),
            )
        }
    }

    Spacer(Modifier.height(16.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Accent color",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = LoomColors.TextPrimary,
            )
            Text(
                text = "Highlights buttons, active controls & progress",
                fontSize = 12.sp,
                color = LoomColors.TextMuted,
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(LoomColors.BrandTint)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = LOOM_ACCENT_PRESETS.firstOrNull { it.argb and 0xFFFFFFL == state.accentHex and 0xFFFFFFL }?.name ?: "Custom",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = LoomColors.AccentInk,
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    LOOM_ACCENT_PRESETS.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            row.forEach { preset ->
                val selected = (state.accentHex and 0xFFFFFFL) == (preset.argb and 0xFFFFFFL)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .border(2.dp, if (selected) preset.color else Color.Transparent, CircleShape)
                            .clickable(onClickLabel = preset.name) { onSetAccentHex(preset.argb) }
                            .padding(5.dp)
                            .background(preset.color, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(Icons.Rounded.Check, preset.name, tint = LoomColors.OnAccent, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSettings(
    state: LoomUiState,
    onPickAvatar: () -> Unit,
    onSaveSettings: (String, String, String, Boolean, String) -> Unit,
) {
    val user = state.user
    var displayName by remember(user?.displayName) { mutableStateOf(user?.displayName.orEmpty()) }
    var username by remember(user?.username) { mutableStateOf(user?.username.orEmpty()) }
    var bio by remember(user?.bio) { mutableStateOf(user?.bio.orEmpty()) }
    var isPublic by remember(user?.isPublic) { mutableStateOf(user?.isPublic ?: true) }
    val quality = user?.preferences?.audioQuality ?: "high"
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = LoomColors.BrandPrimary,
        unfocusedBorderColor = LoomColors.BorderDefault,
        focusedContainerColor = LoomColors.BgWhite,
        unfocusedContainerColor = LoomColors.BgWhite,
        focusedTextColor = LoomColors.TextPrimary,
        unfocusedTextColor = LoomColors.TextPrimary,
        focusedLabelColor = LoomColors.BrandPrimary,
        unfocusedLabelColor = LoomColors.TextSecondary,
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        LoomUserAvatar(user = user, size = 72.dp)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = user?.displayName?.ifBlank { user.username } ?: "User",
                fontFamily = LoomDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                color = LoomColors.TextPrimary,
            )
            Text(user?.email ?: "@${user?.username.orEmpty()}", fontSize = 12.5.sp, color = LoomColors.TextMuted)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(LoomColors.BrandTint)
                .clickable(enabled = !state.avatarUploading, onClick = onPickAvatar)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (state.avatarUploading) {
                CircularProgressIndicator(
                    color = LoomColors.BrandPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CameraAlt, null, tint = LoomColors.BrandPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Photo", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = LoomColors.AccentInk)
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(
        value = displayName,
        onValueChange = { displayName = it },
        label = { Text("Display name") },
        singleLine = true,
        shape = RoundedCornerShape(20.dp),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = username,
        onValueChange = { username = it },
        label = { Text("Username") },
        singleLine = true,
        shape = RoundedCornerShape(20.dp),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = bio,
        onValueChange = { bio = it },
        label = { Text("Bio") },
        maxLines = 3,
        shape = RoundedCornerShape(20.dp),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Public profile", fontWeight = FontWeight.Medium, fontSize = 14.sp, color = LoomColors.TextPrimary)
        Switch(
            checked = isPublic,
            onCheckedChange = { isPublic = it },
            colors = SwitchDefaults.colors(checkedTrackColor = LoomColors.BrandPrimary),
        )
    }
    Spacer(Modifier.height(14.dp))
    LoomPrimaryButton(
        enabled = !state.settingsSaving,
        onClick = { onSaveSettings(displayName, username, bio, isPublic, quality) },
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
    ) {
        if (state.settingsSaving) {
            CircularProgressIndicator(color = LoomColors.OnAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
            Text("Save changes", fontWeight = FontWeight.Bold, color = LoomColors.OnAccent)
        }
    }
}

@Composable
private fun ColumnScope.PlaybackSettings(
    state: LoomUiState,
    onSaveSettings: (String, String, String, Boolean, String) -> Unit,
    onStartYouTubeConnect: () -> Unit,
    onDisconnectYouTube: () -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val user = state.user
    var quality by remember(user?.preferences?.audioQuality) { mutableStateOf(user?.preferences?.audioQuality ?: "high") }
    Text("Audio quality", fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = LoomColors.TextPrimary)
    Spacer(Modifier.height(12.dp))
    Choices(listOf("low" to "Data saver", "medium" to "Standard", "high" to "High"), quality) { picked ->
        quality = picked
        if (user != null) {
            onSaveSettings(user.displayName.orEmpty(), user.username.orEmpty(), user.bio.orEmpty(), user.isPublic ?: true, picked)
        }
    }
    SettingLabel("Connected accounts")
    Column(Modifier.fillMaxWidth().background(LoomColors.BgAlabaster, RoundedCornerShape(26.dp)).padding(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("YouTube playback (optional)", fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = LoomColors.TextPrimary)
                Text(
                    text = if (state.ytConnected) "Connected for enhanced reliability" else "Works without login; link for extra stability",
                    fontSize = 12.sp,
                    color = LoomColors.TextMuted,
                )
            }
            if (state.ytConnected) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LoomColors.DangerBg)
                        .clickable(onClick = onDisconnectYouTube)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text("Disconnect", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = LoomColors.Danger)
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LoomColors.BrandTint)
                        .clickable(enabled = !state.ytConnecting, onClick = onStartYouTubeConnect)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = if (state.ytConnecting) "Waiting..." else "Connect",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = LoomColors.AccentInk,
                    )
                }
            }
        }

        state.ytChallenge?.let { ch ->
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LoomColors.BgWhite)
                    .padding(12.dp),
            ) {
                Text("Enter this code on Google:", fontSize = 12.sp, color = LoomColors.TextSecondary)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = ch.userCode,
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        color = LoomColors.AccentInk,
                    )
                    Row {
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("YouTube Code", ch.userCode))
                            onShowToast("Code copied!")
                        }) {
                            Icon(Icons.Rounded.ContentCopy, "Copy", tint = LoomColors.TextPrimary)
                        }
                        IconButton(onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ch.verificationUrl)))
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open", tint = LoomColors.BrandPrimary)
                        }
                    }
                }
            }
        }

        if (state.oauthAccounts.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            state.oauthAccounts.forEach { acc ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = acc.provider.replaceFirstChar { it.uppercase() },
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = LoomColors.TextPrimary,
                    )
                    Text(acc.email ?: "Linked", fontSize = 12.5.sp, color = LoomColors.TextMuted)
                }
            }
        }
    }
}

/** Miniature of the app in light or dark, with the current accent. */
@Composable
private fun ThemePreview(
    dark: Boolean,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val page = if (dark) Color(0xFF17171D) else Color.White
    val ink = if (dark) Color(0xFFF5F5FA) else Color(0xFF111114)
    Column(modifier.clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .border(2.dp, if (selected) LoomColors.BrandPrimary else Color.Transparent, RoundedCornerShape(14.dp))
                .padding(5.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (dark) Color(0xFF0E0E13) else Color(0xFFE9E9EC))
                .padding(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(page)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.width(62.dp).height(8.dp).background(ink, RoundedCornerShape(3.dp)))
                Box(Modifier.width(44.dp).height(8.dp).background(LoomColors.BrandPrimary, RoundedCornerShape(3.dp)))
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    DAILY_MIX_ART.take(3).forEach { art ->
                        WovenArt(art, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(5.dp)))
                    }
                }
            }
        }
        Text(
            text = label,
            fontFamily = LoomUiFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = LoomColors.TextPrimary,
            modifier = Modifier.padding(start = 6.dp, top = 6.dp),
        )
    }
}
