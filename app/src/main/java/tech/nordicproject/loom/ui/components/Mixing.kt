package tech.nordicproject.loom.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import tech.nordicproject.loom.state.MixSorting
import tech.nordicproject.loom.state.SortUndo
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.R
import tech.nordicproject.loom.audio.DETAIL_RATE
import tech.nordicproject.loom.audio.MixBass
import tech.nordicproject.loom.audio.MixChoice
import tech.nordicproject.loom.audio.MixEffect
import tech.nordicproject.loom.audio.MixPlan
import tech.nordicproject.loom.audio.MixStyle
import tech.nordicproject.loom.audio.MixVolume
import tech.nordicproject.loom.audio.SongAnalysis
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.data.HeardSong
import tech.nordicproject.loom.data.MixSettings
import tech.nordicproject.loom.data.SungLine
import tech.nordicproject.loom.data.planBetween
import tech.nordicproject.loom.state.MixEditor
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont
import java.util.Locale

class MixActions(
    val setOn: (source: String, on: Boolean) -> Unit,
    val setStyle: (source: String, style: MixStyle) -> Unit,
    val edit: (source: String, from: ApiTrack, to: ApiTrack) -> Unit,
    val sort: (source: String) -> Unit = {},
    val stopSorting: () -> Unit = {},
    val undoSort: () -> Unit = {},
    val keepSort: () -> Unit = {},
    val move: (source: String, from: Int, to: Int) -> Unit = { _, _, _ -> },
    val newestFirst: () -> Unit = {},
)

private fun bars(n: Int) = "$n bars"

/** What a transition is made of, each with its own line over the two songs. */
private enum class MixPart(val label: String, private val light: Color, private val dark: Color) {
    Volume("Volume", Color(0xFF1F7FB8), Color(0xFF5FB9EA)),
    Bass("EQ", Color(0xFFA87400), Color(0xFFF2C230)),
    Effect("Effects", Color(0xFFA63FC4), Color(0xFFDB94F0));

    val ink: Color get() = if (LoomColors.IsDark) dark else light
}

/** Keys that go well together have neighbouring colours. */
@Composable
private fun KeyBadge(song: SongAnalysis) {
    Text(
        song.camelot,
        fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xFF17171B),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.hsl((song.key - 1) * 30f, 0.72f, if (song.major) 0.80f else 0.72f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

fun HeardSong.tempoAndKey(): String = "%.0f BPM, %s".format(Locale.US, analysis.bpm, analysis.camelot)

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val back by animateColorAsState(if (selected) LoomColors.BrandPrimary else LoomColors.BgWhite, label = "chip")
    Box(
        Modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(back)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontFamily = LoomUiFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = if (selected) LoomColors.OnAccent else LoomColors.TextPrimary,
        )
    }
}

/** Puts the songs in the order that mixes best, shows how far it is, then offers a way back. */
@Composable
private fun SortRow(source: String, sorting: MixSorting?, undo: SortUndo?, ownOrder: Boolean, actions: MixActions) {
    val mine = sorting?.takeIf { it.source == source }
    val sorted = undo?.source == source
    val idle = mine == null && !sorted
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = idle && sorting == null, role = Role.Button) { actions.sort(source) }
            .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_sort), null, tint = LoomColors.TextPrimary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(if (sorted) "Sorted for mixing" else "Sort for mixing", fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = LoomColors.TextPrimary)
                Text(
                    when {
                        mine != null && mine.heard < mine.toHear -> "Listening to your songs, ${mine.heard + 1} of ${mine.toHear}"
                        mine != null -> "Finding the best order…"
                        else -> "Songs that go well together, side by side."
                    },
                    fontFamily = LoomUiFont, fontSize = 13.sp, lineHeight = 18.sp, color = LoomColors.TextSecondary,
                )
            }
            when {
                mine != null -> SortButton("Stop", actions.stopSorting)
                sorted -> {
                    SortButton("Undo", actions.undoSort)
                    SortButton("Keep", actions.keepSort)
                }
                ownOrder -> SortButton("Newest first", actions.newestFirst)
            }
        }
        if (mine != null && mine.toHear > 0) {
            val done by animateFloatAsState(mine.heard.toFloat() / mine.toHear, label = "sort")
            Box(
                Modifier.padding(start = 38.dp, end = 8.dp, top = 8.dp).fillMaxWidth().height(5.dp).clip(CircleShape).background(LoomColors.BgHover),
            ) {
                Box(Modifier.fillMaxWidth(done.coerceAtLeast(0.03f)).height(5.dp).clip(CircleShape).background(LoomColors.BrandPrimary))
            }
        }
    }
}

@Composable
private fun SortButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.height(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = LoomColors.AccentInk, maxLines = 1)
    }
}

/** Turns mixing on for a whole list, picks its style, and sorts the list for it. */
@Composable
fun MixCard(
    source: String,
    settings: MixSettings,
    actions: MixActions,
    modifier: Modifier = Modifier,
    sorting: MixSorting? = null,
    sortUndo: SortUndo? = null,
    sortable: Boolean = false,
) {
    val now = settings.source(source)
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(if (now.on) LoomColors.BrandTint else LoomColors.BgAlabaster),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(now.on, role = Role.Switch) { actions.setOn(source, it) }
                .padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_mix), null,
                tint = if (now.on) LoomColors.AccentInk else LoomColors.TextPrimary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Mix these songs", fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = LoomColors.TextPrimary)
                Text(
                    if (now.on && now.choice.style != MixStyle.Auto) now.choice.style.note else "They flow into each other on the beat, away from the lyrics.",
                    fontFamily = LoomUiFont, fontSize = 13.sp, lineHeight = 18.sp, color = LoomColors.TextSecondary,
                )
            }
            Switch(
                checked = now.on,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = LoomColors.BrandPrimary,
                    checkedThumbColor = Color.White,
                    checkedBorderColor = Color.Transparent,
                    uncheckedTrackColor = LoomColors.BgHover,
                    uncheckedThumbColor = LoomColors.TextMuted,
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        }
        if (now.on) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MixStyle.entries.filter { it != MixStyle.Off }.forEach { style ->
                    Chip(style.label, now.choice.style == style) { actions.setStyle(source, style) }
                }
            }
        }
        if (sortable) {
            HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = LoomColors.TextPrimary.copy(alpha = 0.08f))
            SortRow(source, sorting, sortUndo, source == MixSettings.LIKED && settings.likedOrder.isNotEmpty(), actions)
        }
    }
}

/** Between two rows: how the first song goes into the second. */
@Composable
fun MixLink(
    source: String,
    settings: MixSettings,
    from: ApiTrack,
    to: ApiTrack,
    heard: Map<String, HeardSong>,
    /** This very transition is ready and comes next. */
    live: Boolean,
    onEdit: () -> Unit,
) {
    val own = settings.ownChoice(source, from.id, to.id)
    val choice = own ?: settings.source(source).choice
    val a = heard[from.id]
    val b = heard[to.id]
    val label = remember(a, b, choice) {
        val plan = if (a != null && b != null) planBetween(a, b, choice) else null
        when {
            plan != null -> "${if (choice.byHand) "Custom" else plan.style.label}, ${bars(plan.bars)}"
            choice.style == MixStyle.Off -> "No transition"
            else -> choice.style.label
        }
    }
    val strong = own != null || live
    val ink = if (strong) LoomColors.AccentInk else LoomColors.TextMuted
    Row(
        Modifier
            .padding(start = 62.dp)
            .height(36.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = "Edit the transition", onClick = onEdit)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_mix), null, tint = ink, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontFamily = LoomUiFont, fontWeight = if (strong) FontWeight.Bold else FontWeight.Medium, fontSize = 12.5.sp, color = ink, maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MixEditorSheet(
    editor: MixEditor,
    settings: MixSettings,
    heard: Map<String, HeardSong>,
    onChoose: (MixChoice?) -> Unit,
    onHear: (outMs: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LoomColors.BgWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        MixEditorContent(editor, settings, heard, onChoose, onHear)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MixEditorContent(
    editor: MixEditor,
    settings: MixSettings,
    heard: Map<String, HeardSong>,
    onChoose: (MixChoice?) -> Unit,
    onHear: (outMs: Long) -> Unit,
) {
    val own = settings.ownChoice(editor.source, editor.from.id, editor.to.id)
    val choice = own ?: settings.source(editor.source).choice
    val a = heard[editor.from.id]
    val b = heard[editor.to.id]
    val plan = remember(a, b, choice) { if (a != null && b != null) planBetween(a, b, choice) else null }
    var part by rememberSaveable { mutableStateOf(MixPart.Volume) }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            "Transition",
            fontFamily = LoomDisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, letterSpacing = (-0.7).sp,
            color = LoomColors.TextPrimary,
        )
        Spacer(Modifier.height(16.dp))
        SongHead(editor.from, a)
        Spacer(Modifier.height(10.dp))
        if (a != null && b != null && plan != null) {
            Stage(a, b, plan, part)
        } else {
            Notice(
                when {
                    a != null && b != null && choice.style == MixStyle.Off -> "These two songs just follow each other."
                    a != null && b != null -> "One of these songs is too short to be mixed."
                    else -> editor.error ?: "Listening to both songs…"
                }
            )
        }
        Spacer(Modifier.height(10.dp))
        SongHead(editor.to, b)
        Spacer(Modifier.height(20.dp))

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(LoomColors.BgAlabaster).padding(14.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MixStyle.entries.forEach { style ->
                    Chip(style.label, choice.style == style && !choice.byHand) { onChoose(MixChoice(style, choice.bars)) }
                }
            }
            Text(
                when {
                    choice.byHand -> "Your own transition."
                    plan != null && choice.style == MixStyle.Auto -> "Loom picked ${plan.style.label}. ${plan.style.note}"
                    else -> choice.style.note
                },
                fontFamily = LoomUiFont, fontSize = 13.sp, lineHeight = 18.sp, color = LoomColors.TextSecondary,
                modifier = Modifier.padding(start = 4.dp, top = 10.dp),
            )
            if (plan != null) Parts(plan, choice, part, { part = it }, onChoose)
            if (choice.style != MixStyle.Off) {
                Text(
                    "Length",
                    fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = LoomColors.TextPrimary,
                    modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 2, 4, 8, 16).forEach { n ->
                        Chip(if (n == 0) plan?.takeIf { choice.bars == 0 }?.let { "Auto, ${bars(it.bars)}" } ?: "Auto" else bars(n), choice.bars == n) { onChoose(choice.copy(bars = n)) }
                    }
                }
            }
        }

        if (plan != null || own != null) {
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (plan != null) {
                    LoomPrimaryButton(
                        radius = 26.dp,
                        onClick = { onHear((plan.out * 1000).toLong()) },
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        modifier = Modifier.height(52.dp).then(if (own == null) Modifier.fillMaxWidth() else Modifier),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = LoomColors.OnAccent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Hear it", fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = LoomColors.OnAccent)
                        }
                    }
                }
                if (own != null) {
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(CircleShape).background(LoomColors.BgSubtle).clickable { onChoose(null) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Same as the list", fontFamily = LoomUiFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = LoomColors.TextPrimary)
                    }
                }
            }
        }
    }
}

/** Volume, EQ and effects side by side, then the options of the chosen one. */
@Composable
private fun Parts(plan: MixPlan, choice: MixChoice, part: MixPart, onPart: (MixPart) -> Unit, onChoose: (MixChoice) -> Unit) {
    val mix = plan.mix
    // Once one part is picked by hand, the others stay as they are heard now.
    val keep = choice.copy(style = plan.style, volume = mix.volume, bass = mix.bass, effect = mix.effect)
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MixPart.entries.forEach { one ->
            val back by animateColorAsState(if (one == part) LoomColors.BgWhite else LoomColors.BgAlabaster, label = "part")
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(back)
                    .selectable(one == part, role = Role.Tab) { onPart(one) }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
            ) {
                Text(one.label, fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = one.ink)
                Text(
                    when (one) {
                        MixPart.Volume -> mix.volume.label
                        MixPart.Bass -> mix.bass.label
                        MixPart.Effect -> mix.effect.label
                    },
                    fontFamily = LoomUiFont, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp,
                    color = LoomColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        when (part) {
            MixPart.Volume -> MixVolume.entries.forEach { v -> Chip(v.label, mix.volume == v) { onChoose(keep.copy(volume = v)) } }
            MixPart.Bass -> MixBass.entries.forEach { v -> Chip(v.label, mix.bass == v) { onChoose(keep.copy(bass = v)) } }
            MixPart.Effect -> MixEffect.entries.forEach { v -> Chip(v.label, mix.effect == v) { onChoose(keep.copy(effect = v)) } }
        }
    }
}

@Composable
private fun SongHead(track: ApiTrack, song: HeardSong?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LoomCoverImage(track.coverUrl, size = 48.dp, radius = 13.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title, fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                color = LoomColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artistLine(), fontFamily = LoomUiFont, fontSize = 13.sp,
                color = LoomColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (song != null) {
            Text(
                "%.0f BPM".format(Locale.US, song.analysis.bpm),
                fontFamily = LoomUiFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = LoomColors.TextPrimary,
                modifier = Modifier.padding(start = 10.dp, end = 8.dp),
            )
            KeyBadge(song.analysis)
        }
    }
}

private val LANE = 84.dp
private val LINE = 22.dp

@Composable
private fun Notice(text: String) {
    Box(
        Modifier.fillMaxWidth().height((LANE + LINE) * 2 + 37.dp).clip(RoundedCornerShape(24.dp)).background(LoomColors.BgAlabaster).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = LoomUiFont, fontSize = 14.sp, color = LoomColors.TextSecondary, textAlign = TextAlign.Center)
    }
}

/**
 * Both songs on the same timeline: the first on top, the second below, the passage lit up with its
 * bar lines, what happens to each song drawn over it, and the lines sung on each side.
 */
@Composable
private fun Stage(a: HeardSong, b: HeardSong, p: MixPlan, part: MixPart) {
    val around = (p.len * 0.3).coerceIn(2.5, 8.0)
    val from = -around
    val span = p.len + around * 2
    val lit = LoomColors.BrandTint
    val rule = LoomColors.TextPrimary.copy(alpha = 0.09f)

    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(LoomColors.BgAlabaster)) {
        val w = maxWidth
        Canvas(Modifier.matchParentSize()) {
            fun x(t: Double) = ((t - from) / span * size.width).toFloat()
            drawRect(lit, Offset(x(0.0), 0f), Size(x(p.len) - x(0.0), size.height))
            val bar = p.beat * 4
            var t = bar
            while (t < p.len - bar * 0.3) {
                drawRect(rule, Offset(x(t), 0f), Size(1.dp.toPx(), size.height))
                t += bar
            }
        }
        Column(Modifier.padding(vertical = 15.dp)) {
            LyricLine(a, a.lastLine, a.lastLine?.let { it.at - p.out }, false, w, from, span, LoomColors.BrandPrimary)
            Spacer(Modifier.height(3.dp))
            Lane(a.analysis, 0, p, part, from, span) { t -> (p.out + t).takeIf { it < a.analysis.seconds } }
            Spacer(Modifier.height(3.dp))
            Lane(b.analysis, 1, p, part, from, span) { t ->
                if (t < p.len) p.bIn + t * p.ratio else p.bIn + p.len * p.ratio + t - p.len
            }
            Spacer(Modifier.height(3.dp))
            LyricLine(b, b.firstLine, b.firstLine?.let { (it.at - p.bIn) / p.ratio }, true, w, from, span, LoomColors.TextPrimary)
        }
    }
}

@Composable
private fun Lane(song: SongAnalysis, which: Int, p: MixPlan, part: MixPart, from: Double, span: Double, time: (Double) -> Double?) {
    val ink = LoomColors.TextPrimary
    val lines = MixPart.entries.map { it to it.ink }
    Canvas(Modifier.fillMaxWidth().height(LANE)) {
        val n = (size.width / 1.5.dp.toPx()).toInt().coerceAtLeast(2)
        fun place(i: Int): Int? = time(from + i * span / n)?.takeIf { it >= 0 }?.let { (it * DETAIL_RATE).toInt() }
        val levels = FloatArray(n) { i ->
            val at = place(i) ?: return@FloatArray 0f
            (at..maxOf(at, place(i + 1) ?: at)).maxOf { song.detailAt(it) }
        }
        // A quiet ending still deserves to be seen.
        val most = levels.max().coerceAtLeast(0.25f)
        val middle = size.height / 2

        // One solid shape, brighter inside the passage.
        fun stretch(range: IntRange, strength: Float) {
            if (range.last <= range.first) return
            val path = Path()
            fun x(i: Int) = i * size.width / n
            fun h(i: Int) = (levels[i] / most * (middle - 3.dp.toPx())).coerceAtLeast(0.75.dp.toPx())
            path.moveTo(x(range.first), middle - h(range.first))
            for (i in range) path.lineTo(x(i), middle - h(i))
            for (i in range.reversed()) path.lineTo(x(i), middle + h(i))
            path.close()
            drawPath(path, ink.copy(alpha = strength))
        }
        fun at(t: Double) = ((t - from) / span * n).toInt().coerceIn(0, n - 1)
        val first = at(0.0)
        val last = at(p.len)
        stretch(0..first, 0.16f)
        stretch(first..last, 0.36f)
        stretch(last until n, 0.16f)

        // Volume, bass and effect, from nothing at the bottom to everything at the top.
        val x0 = (-from / span * size.width).toFloat()
        val x1 = ((p.len - from) / span * size.width).toFloat()
        val steps = (x1 - x0).toInt().coerceIn(1, 600)
        val paths = lines.map { Path() }
        val edge = 3.dp.toPx()
        for (i in 0..steps) {
            val t = i.toDouble() / steps
            val shape = p.mix.shape(t, p.beats)
            val values = listOf(shape.volume, shape.bass, shape.effect)
            paths.forEachIndexed { k, path ->
                // Lines that say the same thing stay apart.
                val inset = edge * (k + 1)
                val y = size.height - inset - (size.height - 2 * inset) * values[k][which]
                val x = x0 + (x1 - x0) * t.toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }
        lines.forEachIndexed { k, (one, color) ->
            val bold = one == part
            drawPath(paths[k], color.copy(alpha = if (bold) 1f else 0.75f), style = Stroke((if (bold) 2.5.dp else 1.5.dp).toPx(), join = StrokeJoin.Round))
        }
    }
}

/** A line of the lyrics, tied to the moment it ends or starts. */
@Composable
private fun LyricLine(song: HeardSong, line: SungLine?, at: Double?, right: Boolean, w: Dp, from: Double, span: Double, ink: Color) {
    val spot = at?.takeIf { it in from..(from + span) }?.let { w * ((it - from) / span).toFloat() }
    val text = when {
        line != null && spot != null -> "“${line.text}”"
        line != null -> "No singing near the transition"
        !song.lyricsKnown -> "The lyrics could not be loaded"
        else -> "No timed lyrics for this song"
    }
    val gap = 12.dp
    // On the side of the moment where the song is sung, as long as there is room for it there.
    val before = spot != null && if (right) w - spot < 120.dp else spot > 120.dp
    Box(Modifier.fillMaxWidth().height(LINE)) {
        if (spot != null) {
            Box(Modifier.align(Alignment.CenterStart).offset(x = (spot - 4.dp).coerceIn(0.dp, w - 8.dp)).size(8.dp).background(ink, CircleShape))
        }
        val space = when {
            spot == null -> w - 32.dp
            before -> spot - gap - 14.dp
            else -> w - spot - gap - 14.dp
        }.coerceAtLeast(0.dp).coerceAtMost(260.dp)
        val x = when {
            spot == null -> if (right) w - 16.dp - space else 16.dp
            before -> spot - gap - space
            else -> spot + gap
        }
        Text(
            text,
            fontFamily = LoomUiFont, fontSize = 13.sp,
            fontWeight = if (spot != null) FontWeight.SemiBold else FontWeight.Normal,
            color = if (spot != null) LoomColors.TextPrimary else LoomColors.TextMuted,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = if (if (spot == null) right else before) TextAlign.End else TextAlign.Start,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = x).width(space),
        )
    }
}
