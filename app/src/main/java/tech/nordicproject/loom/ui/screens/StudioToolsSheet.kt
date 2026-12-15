package tech.nordicproject.loom.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.R
import tech.nordicproject.loom.audio.EQ_BAND_LABELS
import tech.nordicproject.loom.audio.EqCategory
import tech.nordicproject.loom.audio.EqPreset
import tech.nordicproject.loom.audio.STUDIO_EQ_PRESETS
import tech.nordicproject.loom.data.VisualLyricsMode
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.state.StudioSheetView
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioToolsSheet(
    state: LoomUiState,
    hasSyllableLyrics: Boolean,
    onDismiss: () -> Unit,
    onSelectView: (StudioSheetView) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onToggleLink: () -> Unit,
    onToggleKeep: () -> Unit,
    onToggleReverb: () -> Unit,
    onApplyVibe: (Float, Boolean) -> Unit,
    onResetFx: () -> Unit,
    onToggleEq: () -> Unit,
    onApplyEqPreset: (EqPreset) -> Unit,
    onSetEqBand: (Int, Float) -> Unit,
    onResetEq: () -> Unit,
    onOpenVisualMode: (VisualLyricsMode) -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onAdjustSleepMinutes: (Int) -> Unit,
    onSetSleepEndOfTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LoomColors.BgWhite,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        AnimatedContent(
            targetState = state.studioSheetView,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "studio-sheet",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) { view ->
            when (view) {
                StudioSheetView.Menu -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Studio Tools",
                            fontFamily = LoomDisplayFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp,
                            color = LoomColors.TextPrimary,
                        )
                        // Compact single-line tiles (zero verbose descriptions, matching desktop!)
                        CompactToolTile(
                            icon = Icons.Rounded.Speed,
                            title = "Audio FX",
                            badge = if (state.fx.hasActiveSpeedFx) "${"%.2f".format(state.fx.speed)}x" else "Off",
                            active = state.fx.hasActiveSpeedFx,
                            onClick = { onSelectView(StudioSheetView.AudioFx) },
                        )
                        CompactToolTile(
                            icon = Icons.Rounded.Equalizer,
                            title = "Equalizer",
                            badge = if (state.fx.eqEnabled) state.fx.eqPresetName else "Off",
                            active = state.fx.eqEnabled,
                            onClick = { onSelectView(StudioSheetView.Equalizer) },
                        )
                        CompactToolTile(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Visual Lyrics",
                            badge = if (state.visualOpen) state.visualMode.label else "Studio",
                            active = state.visualOpen,
                            onClick = { onSelectView(StudioSheetView.VisualLyrics) },
                        )
                        val sleepBadge = when {
                            state.sleepTimerEndMs != null -> {
                                val s = state.sleepRemainingSecs
                                "%02d:%02d".format(s / 60, s % 60)
                            }
                            state.sleepEndOfTrack -> "Track end"
                            else -> "Off"
                        }
                        CompactToolTile(
                            icon = Icons.Rounded.Bedtime,
                            title = "Sleeper",
                            badge = sleepBadge,
                            active = state.hasActiveSleepTimer,
                            onClick = { onSelectView(StudioSheetView.Sleeper) },
                        )
                    }
                }

                StudioSheetView.AudioFx -> {
                    AudioFxPanel(
                        state = state,
                        onBack = { onSelectView(StudioSheetView.Menu) },
                        onSetSpeed = onSetSpeed,
                        onSetPitch = onSetPitch,
                        onToggleLink = onToggleLink,
                        onToggleKeep = onToggleKeep,
                        onToggleReverb = onToggleReverb,
                        onApplyVibe = onApplyVibe,
                        onReset = onResetFx,
                    )
                }

                StudioSheetView.Equalizer -> {
                    EqualizerPanel(
                        state = state,
                        onBack = { onSelectView(StudioSheetView.Menu) },
                        onToggleEq = onToggleEq,
                        onApplyPreset = onApplyEqPreset,
                        onSetBand = onSetEqBand,
                        onReset = onResetEq,
                    )
                }

                StudioSheetView.VisualLyrics -> {
                    VisualLyricsPickerPanel(
                        state = state,
                        hasSyllableLyrics = hasSyllableLyrics,
                        onBack = { onSelectView(StudioSheetView.Menu) },
                        onSelectMode = onOpenVisualMode,
                    )
                }

                StudioSheetView.Sleeper -> {
                    SleeperPanel(
                        state = state,
                        onBack = { onSelectView(StudioSheetView.Menu) },
                        onSetMinutes = onSetSleepMinutes,
                        onAdjustMinutes = onAdjustSleepMinutes,
                        onSetEndOfTrack = onSetSleepEndOfTrack,
                        onCancel = onCancelSleepTimer,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactToolTile(
    icon: ImageVector,
    title: String,
    badge: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(LoomColors.BgAlabaster)
            .border(1.dp, if (active) LoomColors.BrandPrimary else LoomColors.BorderSubtle, RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) LoomColors.BrandPrimary else LoomColors.BrandTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (active) Color.White else LoomColors.BrandPrimary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            fontFamily = LoomDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = LoomColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(if (active) LoomColors.BrandTint else LoomColors.BgSubtle)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = badge,
                fontFamily = LoomUiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (active) LoomColors.BrandPrimary else LoomColors.TextMuted,
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = LoomColors.TextMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun AudioFxPanel(
    state: LoomUiState,
    onBack: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onToggleLink: () -> Unit,
    onToggleKeep: () -> Unit,
    onToggleReverb: () -> Unit,
    onApplyVibe: (Float, Boolean) -> Unit,
    onReset: () -> Unit,
) {
    val fx = state.fx
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("Audio FX", fontFamily = LoomDisplayFont, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            TextButton(onClick = onReset) {
                Text("Reset", color = LoomColors.BrandPrimary, fontWeight = FontWeight.Bold)
            }
        }

        // Quick Vibe Presets
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(
                Triple("Slowed + Reverb", 0.84f, true),
                Triple("Normal", 1.0f, false),
                Triple("Sped Up", 1.22f, false),
            ).forEach { (lbl, spd, rev) ->
                val active = kotlin.math.abs(fx.speed - spd) < 0.02f && fx.reverbEnabled == rev
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (active) LoomColors.BrandPrimary else LoomColors.BgSubtle)
                        .clickable { onApplyVibe(spd, rev) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = lbl,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else LoomColors.TextPrimary,
                        maxLines = 1,
                    )
                }
            }
        }

        // Speed Presets Strip
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(0.8f, 0.9f, 1.0f, 1.15f, 1.25f, 1.35f)) { s ->
                val active = kotlin.math.abs(fx.speed - s) < 0.015f
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) LoomColors.BrandTint else LoomColors.BgAlabaster)
                        .border(1.dp, if (active) LoomColors.BrandPrimary else LoomColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable { onSetSpeed(s) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "x${"%.2f".format(s).trimEnd('0').trimEnd('.')}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) LoomColors.BrandPrimary else LoomColors.TextSecondary,
                    )
                }
            }
        }

        // Speed Slider
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Speed", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                Text("${"%.2f".format(fx.speed)}x", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = LoomColors.BrandPrimary)
            }
            Slider(
                value = fx.speed,
                onValueChange = onSetSpeed,
                valueRange = 0.5f..2.0f,
                colors = SliderDefaults.colors(
                    thumbColor = LoomColors.BrandPrimary,
                    activeTrackColor = LoomColors.BrandPrimary,
                    inactiveTrackColor = LoomColors.BgSubtle,
                ),
            )
        }

        // Pitch Slider
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Pitch", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                val pitchLabel = if (fx.linkSpeedPitch) "Linked (Vinyl)" else "${"%+.1f".format(fx.pitchSemitones)} st"
                Text(pitchLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = LoomColors.BrandPrimary)
            }
            Slider(
                value = fx.pitchSemitones,
                onValueChange = onSetPitch,
                valueRange = -12f..12f,
                colors = SliderDefaults.colors(
                    thumbColor = LoomColors.BrandPrimary,
                    activeTrackColor = LoomColors.BrandPrimary,
                    inactiveTrackColor = LoomColors.BgSubtle,
                ),
            )
        }

        // Toggles
        FxToggleRow("Link Speed & Pitch (Vinyl)", fx.linkSpeedPitch, onToggleLink)
        FxToggleRow("Keep Across Tracks", fx.keepAcrossTracks, onToggleKeep)
        FxToggleRow("Stereo Reverb", fx.reverbEnabled, onToggleReverb)
    }
}

@Composable
private fun FxToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LoomColors.BgAlabaster)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontFamily = LoomUiFont, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, color = LoomColors.TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedTrackColor = LoomColors.BrandPrimary),
        )
    }
}

@Composable
private fun EqualizerPanel(
    state: LoomUiState,
    onBack: () -> Unit,
    onToggleEq: () -> Unit,
    onApplyPreset: (EqPreset) -> Unit,
    onSetBand: (Int, Float) -> Unit,
    onReset: () -> Unit,
) {
    var category by remember { mutableStateOf(EqCategory.Enhance) }
    val presets = STUDIO_EQ_PRESETS.filter { it.category == category }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("10-Band EQ", fontFamily = LoomDisplayFont, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onReset) {
                    Text("Flat", color = LoomColors.TextSecondary, fontSize = 12.5.sp)
                }
                Switch(
                    checked = state.fx.eqEnabled,
                    onCheckedChange = { onToggleEq() },
                    colors = SwitchDefaults.colors(checkedTrackColor = LoomColors.BrandPrimary),
                )
            }
        }

        // Category Tabs (Enhance / Genres / Devices)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LoomColors.BgSubtle)
                .padding(3.dp),
        ) {
            EqCategory.entries.forEach { cat ->
                val active = category == cat
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) LoomColors.BgWhite else Color.Transparent)
                        .clickable { category = cat }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = cat.label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) LoomColors.TextPrimary else LoomColors.TextMuted,
                    )
                }
            }
        }

        // Preset Pills
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            contentPadding = PaddingValues(horizontal = 2.dp),
        ) {
            items(presets) { preset ->
                val active = state.fx.eqEnabled && state.fx.eqPresetName == preset.name
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) LoomColors.BrandPrimary else LoomColors.BgAlabaster)
                        .border(1.dp, if (active) LoomColors.BrandPrimary else LoomColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable { onApplyPreset(preset) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = preset.name,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) Color.White else LoomColors.TextPrimary,
                    )
                }
            }
        }

        // 10 Vertical Bipolar Faders (32Hz - 16KHz)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LoomColors.BgAlabaster)
                .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(16.dp))
                .padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0 until 10) {
                val db = state.fx.eqBandsDb.getOrElse(i) { 0f }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "%+.0f".format(db),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (kotlin.math.abs(db) > 0.2f && state.fx.eqEnabled) LoomColors.BrandPrimary else LoomColors.TextMuted,
                    )
                    Slider(
                        value = db,
                        onValueChange = { onSetBand(i, it) },
                        valueRange = -12f..12f,
                        colors = SliderDefaults.colors(
                            thumbColor = if (state.fx.eqEnabled) LoomColors.BrandPrimary else LoomColors.TextMuted,
                            activeTrackColor = if (state.fx.eqEnabled) LoomColors.BrandPrimary else LoomColors.TextMuted,
                            inactiveTrackColor = LoomColors.BorderDefault,
                        ),
                        modifier = Modifier
                            .graphicsLayer {
                                rotationZ = 270f
                                transformOrigin = TransformOrigin(0f, 0f)
                            }
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(
                                    Constraints(
                                        minWidth = constraints.minHeight,
                                        maxWidth = constraints.maxHeight,
                                        minHeight = constraints.minWidth,
                                        maxHeight = constraints.maxWidth,
                                    )
                                )
                                layout(placeable.height, placeable.width) {
                                    placeable.place(-placeable.width, 0)
                                }
                            }
                            .width(136.dp)
                            .height(28.dp),
                    )
                    Text(
                        text = EQ_BAND_LABELS[i],
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LoomColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun VisualLyricsPickerPanel(
    state: LoomUiState,
    hasSyllableLyrics: Boolean,
    onBack: () -> Unit,
    onSelectMode: (VisualLyricsMode) -> Unit,
) {
    val lyricsPending = state.lyricsLoading || (state.currentTrack != null && state.currentLyrics == null)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("Visual Lyrics", fontFamily = LoomDisplayFont, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        when {
                            hasSyllableLyrics -> LoomColors.SuccessBg
                            lyricsPending -> LoomColors.BrandTint
                            else -> LoomColors.BgSubtle
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = when {
                        hasSyllableLyrics -> "Syllable Ready"
                        lyricsPending -> "Ready to Load"
                        else -> "Syllable Only"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        hasSyllableLyrics -> LoomColors.Success
                        lyricsPending -> LoomColors.BrandPrimary
                        else -> LoomColors.TextMuted
                    },
                )
            }
        }

        // ONLY the 2 Visual Modes: Tunnel & Book!
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VisualLyricsMode.entries.forEach { mode ->
                val active = state.visualOpen && state.visualMode == mode
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(LoomColors.BgAlabaster)
                        .border(
                            width = if (active) 2.dp else 1.dp,
                            color = if (active) LoomColors.BrandPrimary else LoomColors.BorderDefault,
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(10.dp),
                ) {
                    // Mode Preview Swatch
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .clip(RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (mode == VisualLyricsMode.Tunnel) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0xFF020204), Color(0xFF0A0A12), Color(0xFF3A1D24))
                                        )
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "grind",
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = Color.White,
                                )
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(R.drawable.book_paper),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0xE0FDE047))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "word",
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = Color(0xFF141210),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = mode.label,
                            fontFamily = LoomDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (active) LoomColors.BrandPrimary else LoomColors.TextPrimary,
                        )
                        Text(mode.tag, fontSize = 11.sp, color = LoomColors.TextMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun SleeperPanel(
    state: LoomUiState,
    onBack: () -> Unit,
    onSetMinutes: (Int) -> Unit,
    onAdjustMinutes: (Int) -> Unit,
    onSetEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
) {
    val active = state.hasActiveSleepTimer
    val hasCountdown = state.sleepTimerEndMs != null
    val remSecs = state.sleepRemainingSecs
    val countdownText = when {
        hasCountdown -> {
            val h = remSecs / 3600
            val m = (remSecs % 3600) / 60
            val s = remSecs % 60
            if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
        }
        state.sleepEndOfTrack -> "End of current track"
        else -> "Timer Off"
    }
    val presets = listOf(10, 15, 30, 45, 60, 90)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = LoomColors.TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Sleeper",
                    fontFamily = LoomDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = LoomColors.TextPrimary,
                )
            }
            if (active) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LoomColors.DangerBg)
                        .clickable(onClick = onCancel)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "Turn Off",
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = LoomColors.Danger,
                    )
                }
            }
        }

        // Countdown Hero Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (active) LoomColors.BrandTint else LoomColors.BgAlabaster)
                .border(
                    width = 1.dp,
                    color = if (active) LoomColors.BrandPrimary else LoomColors.BorderSubtle,
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = countdownText,
                fontFamily = LoomDisplayFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (hasCountdown) 30.sp else 18.sp,
                color = if (active) LoomColors.BrandPrimary else LoomColors.TextPrimary,
            )
            Text(
                text = if (active) {
                    "Music will fade out gently and pause automatically."
                } else {
                    "Choose a duration to auto-pause before sleep."
                },
                fontFamily = LoomUiFont,
                fontSize = 12.sp,
                color = LoomColors.TextMuted,
            )
            if (hasCountdown) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(-5 to "-5 min", 5 to "+5 min").forEach { (delta, lbl) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(LoomColors.BgWhite)
                                .border(1.dp, LoomColors.BorderDefault, RoundedCornerShape(10.dp))
                                .clickable { onAdjustMinutes(delta) }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = lbl,
                                fontFamily = LoomUiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = LoomColors.TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        // 2x3 Quick Duration Presets
        presets.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { mins ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LoomColors.BgAlabaster)
                            .border(1.dp, LoomColors.BorderDefault, RoundedCornerShape(12.dp))
                            .clickable { onSetMinutes(mins) }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$mins min",
                            fontFamily = LoomUiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = LoomColors.TextPrimary,
                        )
                    }
                }
            }
        }

        // End of Track Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (state.sleepEndOfTrack) LoomColors.BrandPrimary else LoomColors.BgAlabaster)
                .border(
                    width = 1.dp,
                    color = if (state.sleepEndOfTrack) LoomColors.BrandPrimary else LoomColors.BorderDefault,
                    shape = RoundedCornerShape(12.dp),
                )
                .clickable(onClick = onSetEndOfTrack)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Stop at end of current track",
                fontFamily = LoomUiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = if (state.sleepEndOfTrack) Color.White else LoomColors.TextPrimary,
            )
        }
    }
}
