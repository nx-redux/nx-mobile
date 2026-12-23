package com.nxredux.mobile.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import com.nxredux.mobile.achievements.RaGameView
import com.nxredux.mobile.achievements.RaProfile
import com.nxredux.mobile.achievements.RaProfileUnlock
import com.nxredux.mobile.ui.components.CentredNote
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.NX_SECTION_GAP
import com.nxredux.mobile.ui.components.NxBadge
import com.nxredux.mobile.ui.components.NxBar
import com.nxredux.mobile.ui.components.NxHintBar
import com.nxredux.mobile.ui.components.NxPageTitle
import com.nxredux.mobile.ui.components.NxSectionTitle
import com.nxredux.mobile.ui.components.NxTagPill
import com.nxredux.mobile.ui.components.StepScroll
import com.nxredux.mobile.ui.components.nxListLabelSize
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.nxStepScroll
import com.nxredux.mobile.ui.components.rememberStepScroll
import com.nxredux.mobile.ui.components.withScrollHint
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/** A game's progress in the profile: "18 of 42 achievements". */
internal fun raProfileProgress(g: RaGameView): String = "${g.unlocked} of ${g.total} achievements"

/** An unlock's second line in the profile: its game, then when ("1942 · Today, 01:27"). */
internal fun raProfileUnlockLine(u: RaProfileUnlock, time: (Long) -> String): String =
    listOf(u.game, time(u.at * 1000)).filter { it.isNotBlank() }.joinToString(" · ")

/**
 * The player's summary beside the RetroAchievements page on a split window ([RaPageWithProfile]): three sums, the
 * latest unlocks and the games nearest to mastery. To read, not to move through: the pad stays on the page's words.
 * [start]: from the pane's left edge (beside the page: a gap from its words; its own page: the page inset, as its title).
 * [scroll]: its own page's, which the pad steps there; beside the page only a drag moves it.
 */
@Composable
internal fun RaProfilePane(p: RaProfile, modifier: Modifier = Modifier, top: Dp = 28.dp, start: Dp = 20.dp, scroll: StepScroll = rememberStepScroll()) {
    val colors = LocalNxColors.current
    val label = NxTextSizes.secondary(nxListLabelSize())
    val small = NxTextSizes.secondary(label)
    Column(
        modifier.fillMaxSize().nxStepScroll(scroll)
            // the content edge on the right, as the words on the left (not a highlight's, a list inset further out)
            .padding(start = start, end = nxPageInset().end, top = top, bottom = pageContentBottom()),   // its end right on the hints' row
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfileSum(groupThousands(p.achievements), if (p.achievements == 1) "Achievement" else "Achievements", colors.listText, Modifier.weight(1f))
            ProfileSum(groupThousands(p.played), if (p.played == 1) "Game played" else "Games played", colors.listText, Modifier.weight(1f))
            ProfileSum(groupThousands(p.mastered), "Mastered", if (p.mastered > 0) colors.success else colors.listText, Modifier.weight(1f))
        }
        if (p.empty) {
            Spacer(Modifier.height(18.dp))
            CentredNote("Play a game with achievements and your unlocks show here.", Modifier.fillMaxWidth())
            return@Column
        }
        if (p.recent.isNotEmpty()) {
            ProfileSection("Recent unlocks")
            p.recent.forEach { u ->
                ProfileRow(u.badge, u.title, raProfileUnlockLine(u, ::formatUnlockTime), label, small) {
                    if (u.points > 0) NxTagPill(u.points.toString())
                }
            }
        }
        if (p.inProgress.isNotEmpty()) {
            ProfileSection("In progress")
            p.inProgress.forEach { g ->
                ProfileRow(g.art, g.title, raProfileProgress(g), label, small, share = g.unlocked.toFloat() / g.total)
            }
        }
    }
}

/** The profile page's line while it has no summary: only a read on its way waits, with the spinner. */
internal enum class RaProfileNote(val text: String, val wait: Boolean) {
    SIGNED_OUT("Sign in under Settings to see your profile.", false),
    READING("Reading your achievements…", true),
    FAILED("Couldn't read your achievements.", false),
}

/** Which [RaProfileNote] the page shows with no summary: signed out first, then a failed read, else the read on its way. */
internal fun raProfileNote(signedOut: Boolean, failed: Boolean): RaProfileNote = when {
    signedOut -> RaProfileNote.SIGNED_OUT
    failed -> RaProfileNote.FAILED
    else -> RaProfileNote.READING
}

/**
 * Tools -> RetroAchievements -> Profile ([Screen.RaProfile]): the summary under its page title, over a Back hint (and
 * Scroll while it is taller than the page: UP and DOWN step it, [AppState.raReadScroll]); a line instead while signed
 * out, before its first read or after that read failed ([raProfileNote]). [split]: the column browser's focused right pane.
 */
@Composable
internal fun RaProfileScreen(state: AppState, onHint: ((NxButton) -> Unit)? = null, split: Boolean = false) {
    val profile by state.raProfile.collectAsState()
    val failed by state.raProfileFailed.collectAsState()
    val scroll = rememberStepScroll(steps = state.raReadScroll)
    Column(Modifier.fillMaxSize()) {
        NxPageTitle(toolPageTitleHead(Screen.RaProfile, split).orEmpty())
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val p = profile
            if (p != null) RaProfilePane(p, top = 8.dp, start = if (split) 20.dp else nxPageInset().start, scroll = scroll)
            else {
                val note = raProfileNote(signedOut = state.settings.raToken == null, failed = failed)
                CentredNote(note.text, Modifier.fillMaxSize().padding(horizontal = 28.dp), wait = note.wait)
            }
        }
        // The Scroll hint's tap is the page's own: a step down, and back to the top from the end.
        NxHintBar(
            listOf(Hint(NxButton.B, "Back")).withScrollHint(scroll.canScroll),
            onHint = onHint?.let { hint -> { b -> if (b == NxButton.DOWN) scroll.onScrollHint() else hint(b) } },
        )
    }
}

@Composable
private fun ProfileSum(value: String, name: String, ink: Color, modifier: Modifier) {
    val colors = LocalNxColors.current
    Column(modifier.background(colors.modalCard, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 9.dp)) {
        Text(value, color = ink, fontFamily = LocalNxFont.current, fontWeight = FontWeight.Bold, fontSize = NxTextSizes.cardFigure(small = true), maxLines = 1)
        Text(name, color = colors.hint, fontFamily = LocalNxFont.current, fontSize = NxTextSizes.cardSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProfileSection(text: String) {
    Spacer(Modifier.height(18.dp))
    NxSectionTitle(text)
    Spacer(Modifier.height(NX_SECTION_GAP))
}

/** A picture ([image]; its room kept without one), a name and a dim line under it; [share]: a progress bar under them; [trailing] at the end. */
@Composable
private fun ProfileRow(
    image: String?, title: String, line: String, label: TextUnit, small: TextUnit, share: Float? = null,
    trailing: @Composable () -> Unit = {},
) {
    val colors = LocalNxColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(38.dp).height(38.dp).clip(RoundedCornerShape(6.dp)).background(colors.pictureGround)) { NxBadge(image, 38.dp, corner = 6.dp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.listText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line, color = colors.hint, fontFamily = LocalNxFont.current, fontSize = small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (share != null) {
                Spacer(Modifier.height(4.dp))
                NxBar({ share })
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}
