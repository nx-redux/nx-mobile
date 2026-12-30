package com.nxredux.mobile.ui

import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nav_icon_delete
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.HintTouch
import com.nxredux.mobile.ui.components.NxDialog
import com.nxredux.mobile.ui.pad.NxButton
import androidx.compose.runtime.Composable

/** A card's picture: the resume frame, else the scraped screenshot unless it failed to load; null: the box chain. */
internal fun switcherCardPicture(resumeFrame: String?, screenshot: String?, failed: Set<String>): String? =
    resumeFrame ?: screenshot?.takeIf { it !in failed }

/**
 * The switcher's hints: B Back, and with a game Y Remove (touch: a trash icon) and A Resume (Start for one with no state
 * to resume). [gameBehind]: the switcher was opened from a running game, so A on another card is Switch; on that game's
 * own ([live]) A goes back to it, and there is no Remove.
 */
internal fun switcherHints(entry: SwitcherEntry?, live: Boolean = false, gameBehind: Boolean = false): List<Hint> = when {
    entry == null -> listOf(Hint(NxButton.B, "Back"))
    live -> listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Back to game"))
    else -> listOf(
        Hint(NxButton.B, "Back"), Hint(NxButton.Y, "Remove", HintTouch.Icon(Res.drawable.nav_icon_delete)),
        Hint(NxButton.A, if (gameBehind) "Switch" else if (entry.resume.canResume) "Resume" else "Start"),
    )
}

@Composable
internal fun RemoveDialog(entry: SwitcherEntry, onButton: (NxButton) -> Unit) = NxDialog(
    "Remove", "Remove \"${entry.game.shownName}\" from recents?",
    onConfirm = { onButton(NxButton.A) }, confirmLabel = "Remove", onCancel = { onButton(NxButton.B) },
)
