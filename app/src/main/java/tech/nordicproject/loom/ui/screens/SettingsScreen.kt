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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import tech.nordicproject.loom.ui.components.DomedPrimarySurface
import tech.nordicproject.loom.ui.components.LoomUserAvatar
import tech.nordicproject.loom.ui.theme.LOOM_ACCENT_PRESETS
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont

@OptIn(ExperimentalLayoutApi::class)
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
                Text(
                    text = "Settings",
                    fontFamily = LoomDisplayFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp,
                    color = LoomColors.TextPrimary,
                )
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
                    listOf(
                        Triple(false, "Light", Color(0xFFFFFFFF) to Color(0xFFF1F1F5)),
                        Triple(true, "Dark", Color(0xFF0E0E13) to Color(0xFF1D1D27)),
                    ).forEach { (darkOpt, label, previewPalette) ->
                        val selected = state.darkMode == darkOpt
                        val (bgPreview, cardPreview) = previewPalette
                        val fgPreview = if (darkOpt) Color(0xFFF5F5FA) else Color(0xFF111114)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(LoomColors.BgWhite)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) LoomColors.BrandPrimary else LoomColors.BorderSubtle,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable { onSetDarkMode(darkOpt) }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bgPreview)
                                    .border(1.dp, LoomColors.BorderDefault, RoundedCornerShape(10.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(fgPreview.copy(alpha = 0.85f)),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(16.dp)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(LoomColors.BrandPrimary),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    repeat(3) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(18.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(cardPreview),
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = label,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    color = LoomColors.TextPrimary,
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(LoomColors.BrandPrimary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                            }
                        }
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
                            text = "#%06X".format(state.accentHex and 0xFFFFFFL),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = LoomColors.BrandPrimary,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LOOM_ACCENT_PRESETS.forEach { preset ->
                        val selected = (state.accentHex and 0xFFFFFFL) == (preset.argb and 0xFFFFFFL)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(LoomColors.BgWhite)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) preset.color else LoomColors.BorderSubtle,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { onSetAccentHex(preset.argb) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(preset.color),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = preset.name,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = LoomColors.TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        // Profile & Avatar Card
        item {
            SettingsCard(title = "Profile") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LoomUserAvatar(user = user, size = 64.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user?.displayName?.ifBlank { user.username } ?: "User",
                            fontFamily = LoomDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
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
                                Text("Photo", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = LoomColors.BrandPrimary)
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
                                color = if (active) Color.White else LoomColors.TextPrimary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                DomedPrimarySurface(
                    radius = 12.dp,
                    enabled = !state.settingsSaving,
                    onClick = { onSaveSettings(displayName, username, bio, isPublic, quality) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    if (state.settingsSaving) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Text("Save Changes", fontWeight = FontWeight.Bold, color = Color.White)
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
                                color = LoomColors.BrandPrimary,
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
                            .border(1.dp, LoomColors.BorderDefault, RoundedCornerShape(12.dp))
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
                                color = LoomColors.BrandPrimary,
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
                    .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(14.dp))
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
            .clip(RoundedCornerShape(20.dp))
            .background(LoomColors.BgAlabaster)
            .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Text(
            text = title,
            fontFamily = LoomDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = LoomColors.TextPrimary,
        )
        Spacer(Modifier.height(12.dp))
        content()
    }
}
