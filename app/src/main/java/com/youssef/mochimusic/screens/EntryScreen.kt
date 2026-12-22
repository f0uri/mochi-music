package com.youssef.mochimusic.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.youssef.mochimusic.R
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.components.GoogleMark
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

// The approved sheet's own values: screens/A-entry-*.html.
private val TitleStyle = TextStyle(fontSize = 27.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
private val TaglineStyle = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal)
private val ButtonStyle = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)

/**
 * First run only, drawn to the sheet rather than to taste.
 *
 * The wash is the sheet's own hero photograph, blurred and veiled, because glass over a flat
 * field is a grey box. The mark is the tile-and-dot the design draws, not the launcher icon:
 * loading the adaptive icon as a bitmap is what crashed this screen on a fresh install.
 */
@Composable
internal fun EntryScreen(
    onSignIn: () -> Unit,
    onContinueAsGuest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val isDark = scheme.isDark

    Box(modifier.fillMaxSize().background(Color.Black)) {
        // The wash: the hero blown up, blurred, then veiled so the type stays readable.
        Image(
            painter = painterResource(R.drawable.entry_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(24.dp),
        )
        Box(
            Modifier.fillMaxSize().background(
                if (isDark) {
                    Brush.verticalGradient(
                        0f to Color(0xFF08080E).copy(alpha = 0.30f),
                        0.40f to Color(0xFF05050A).copy(alpha = 0.52f),
                        1f to Color(0xFF020204).copy(alpha = 0.80f),
                    )
                } else {
                    Brush.verticalGradient(
                        0f to Color(0xFFFCFCFF).copy(alpha = 0.34f),
                        0.42f to Color(0xFFF9F9FD).copy(alpha = 0.72f),
                        1f to Color(0xFFF6F6FA).copy(alpha = 0.90f),
                    )
                },
            ),
        )

        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // The mark: a dark tile with a white disc and the accent dot inside it.
                Box(
                    Modifier
                        .size(104.dp)
                        .clip(MochiRoundedRectangle(32.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF17171D), Color(0xFF08080A))))
                        .padding(1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(62.dp).clip(CircleShape).background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(18.dp).clip(CircleShape).background(scheme.primary))
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.app_name), style = TitleStyle, color = scheme.onSurface)
                Spacer(Modifier.height(7.dp))
                Text(stringResource(R.string.entry_tagline), style = TaglineStyle, color = scheme.onSurfaceVariant)
            }

            Column(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 42.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Primary: the accent, with the G in its own white disc.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(MochiRoundedRectangle(26.dp))
                        .background(scheme.primary)
                        .clickable { tap.tap(); onSignIn() },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        GoogleMark(size = 18.dp)
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(stringResource(R.string.entry_sign_in_google), style = ButtonStyle, color = Color.White)
                }

                // Secondary: glass, the same capsule as everything else that floats.
                GlassCard(Modifier.fillMaxWidth().height(52.dp), corner = 26.dp) {
                    Box(
                        Modifier.fillMaxSize().clickable { tap.tap(); onContinueAsGuest() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.entry_continue_guest), style = ButtonStyle, color = scheme.onSurface)
                    }
                }
            }
        }
    }
}
