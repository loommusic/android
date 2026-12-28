package tech.nordicproject.loom.ui.screens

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
    onShowToast: (String) -> Unit,
    bottomPadding: Dp,
) {
    val context = LocalContext.current
    val user = state.user
    var displayName by remember(user?.displayName) { mutableStateOf(user?.displayName.orEmpty()) }
    var username by remember(user?.username) { mutableStateOf(user?.username.orEmpty()) }
    var bio by remember(user?.bio) { mutableStateOf(user?.bio.orEmpty()) }
    var isPublic by remember(user?.isPublic) { mutableStateOf(user?.isPublic ?: true) }
    var quality by remember(user?.preferences?.audioQuality) {
        mutableStateOf(user?.preferences?.audioQuality ?: "high")
    }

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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding + 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = LoomColors.TextPrimary,
                    )
                }
                Spacer(Modifier.width(8.dp))
                PageTitle("Settings", "")
            }
        }

        // Personalization / Appearance Card (Theme Mode + Accent Picker)
        item {
            SettingsCard(title = "Appearance") {
                Text(
                    text = "Theme Mode",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = LoomColors.TextPrimary,
                )
                Text(
                    text = "Switch between pure crisp Light mode and studio Dark mode.",
                    fontSize = 12.sp,
                    color = LoomColors.TextMuted,
                )
                Spacer(Modifier.height(10.dp))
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
                            text = "Accent Color",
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
        }

        // Profile & Avatar Card
        item {
            SettingsCard(title = "Profile") {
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
                    label = { Text("Display Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Public Profile", fontWeight = FontWeight.Medium, fontSize = 14.sp, color = LoomColors.TextPrimary)
                    Switch(
                        checked = isPublic,
                        onCheckedChange = { isPublic = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = LoomColors.BrandPrimary),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("Audio Quality", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = LoomColors.TextSecondary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("low" to "Data Saver", "medium" to "Standard", "high" to "High (AAC)").forEach { (k, label) ->
                        val active = quality == k
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) LoomColors.BrandPrimary else LoomColors.BgWhite)
                                .border(1.dp, if (active) LoomColors.BrandPrimary else LoomColors.BorderDefault, RoundedCornerShape(10.dp))
                                .clickable { quality = k }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) LoomColors.OnAccent else LoomColors.TextPrimary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                LoomPrimaryButton(
                    radius = 10.dp,
                    enabled = !state.settingsSaving,
                    onClick = { onSaveSettings(displayName, username, bio, isPublic, quality) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    if (state.settingsSaving) {
                        CircularProgressIndicator(color = LoomColors.OnAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Text("Save Changes", fontWeight = FontWeight.Bold, color = LoomColors.OnAccent)
                    }
                }
            }
        }

        // Connected Accounts + Optional YouTube Reliability Connection
        item {
            SettingsCard(title = "Connected Accounts") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("YouTube Playback (Optional)", fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = LoomColors.TextPrimary)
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

        // App Updates & Version
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoomColors.BgAlabaster)
                    .clickable(enabled = !state.updateChecking && !state.updateDownloading, onClick = onCheckForUpdates)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = LoomColors.BrandPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = when {
                                state.updateDownloading -> "Downloading update..."
                                state.updateChecking -> "Checking for updates..."
                                else -> "Check for Updates"
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = LoomColors.TextPrimary,
                            fontSize = 14.sp,
                        )
                    }
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        fontSize = 12.sp,
                        color = LoomColors.TextMuted,
                    )
                }
            }
        }

        // Sign Out
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoomColors.DangerBg)
                    .border(1.dp, LoomColors.Danger.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onSignOut)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = LoomColors.Danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", fontWeight = FontWeight.Bold, color = LoomColors.Danger, fontSize = 14.5.sp)
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LoomColors.BgAlabaster)
            .padding(16.dp),
    ) {
        Text(
            text = title,
            fontFamily = LoomDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            color = LoomColors.TextPrimary,
        )
        Spacer(Modifier.height(12.dp))
        content()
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
