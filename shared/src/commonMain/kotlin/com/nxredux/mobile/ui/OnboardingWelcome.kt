package com.nxredux.mobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nx_logo
import com.nxredux.mobile.ui.components.NxPillButton
import com.nxredux.mobile.ui.components.NxPillWeight
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import org.jetbrains.compose.resources.painterResource

/** The welcome's button: its share of the page's width, up to a cap. */
private const val WELCOME_BUTTON_SHARE = 0.6f
private val WELCOME_BUTTON_MAX = 280.dp
/** The one large button: taller than the app's button, as the page's only way on. */
private val WELCOME_BUTTON_HEIGHT = 52.dp

/**
 * Onboarding's welcome: the NX mark, the name ([Screen.Onboarding.details] first) and the pitch (second), and one large
 * button (the only row), all centred both ways. No page title, no hint bar: A or a tap on the button is the one way on.
 */
@Composable
internal fun OnboardingWelcomePage(screen: Screen.Onboarding, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 32.dp), contentAlignment = Alignment.Center) {
        val buttonW = min(maxWidth * WELCOME_BUTTON_SHARE, WELCOME_BUTTON_MAX)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(painterResource(Res.drawable.nx_logo), contentDescription = null, modifier = Modifier.size(width = 80.dp, height = 77.dp), colorFilter = ColorFilter.tint(colors.listText))
            Spacer(Modifier.height(12.dp))
            screen.details.getOrNull(0)?.let {
                Text(it, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.displayTitle, textAlign = TextAlign.Center)
            }
            screen.details.getOrNull(1)?.let {
                Spacer(Modifier.height(2.dp))
                Text(it, color = colors.hint, fontFamily = font, fontSize = NxTextSizes.pageText, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(12.dp))
            screen.rows.firstOrNull()?.let { row ->
                NxPillButton(
                    row.label, NxPillWeight.MAIN, Modifier.width(buttonW), minHeight = WELCOME_BUTTON_HEIGHT, padding = PaddingValues(0.dp),
                    textSize = NxTextSizes.buttonLarge,
                ) { onPick(0) }
            }
        }
    }
}
