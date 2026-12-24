package com.youssef.mochimusic.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/**
 * A glass sheet, ours rather than the library's.
 *
 * The library's sheet renders glass at its medium detent and crossfades to an opaque surface as it
 * expands to full height, and its only sizes are that medium detent and full height. The account
 * sheet needs full height and has to be glass, so this is the replacement: a full-height glass
 * surface over the page's wash, with the same corners and hairline as the rest of the app, sized
 * to its content and scrolling when the content is taller than the screen.
 *
 * It is drawn inside the app's own window, not in a dialog or a popup, because the glass samples
 * the wash by its position in that window: a new window would have nothing behind it to frost.
 * PARITY records the replacement and the reason.
 */
@Composable
internal fun GlassSheetSurface(
    onDismiss: () -> Unit,
    /** Null for a sheet whose rows say what it is: the header then carries only the Done pill. */
    title: String? = null,
    onDone: (() -> Unit)? = null,
    doneLabel: String = "",
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    // The sheet's ink is derived from the tone the pane lands on, never from the theme alone.
    //
    // His screenshot: a pale cover under the dark theme gave white text on a pale pane, and nothing
    // on the sheet could be read - the title, the Done label, the field labels, the two picture
    // buttons. The theme's onSurface answers "what is this app's surface", not "what colour is this
    // pane", and once the pane takes the backdrop's tone those are different questions. So the
    // backdrop's average tone is read once, the pane is composited over it at the same alpha the
    // card draws, and the ink follows that result. A page does not move behind a modal sheet, so
    // this does not recompute while it is open.
    val sheetScheme = run {
        val tone = Backdrops.top?.averageTone()
        if (tone == null) {
            scheme
        } else {
            val alpha = if (scheme.isDark) 0.06f else 0.42f
            val pane = Color(
                tone.red + (1f - tone.red) * alpha,
                tone.green + (1f - tone.green) * alpha,
                tone.blue + (1f - tone.blue) * alpha,
            )
            // Three bands, not a threshold. A light pane needs dark ink in either theme and a dark
            // pane needs light ink, but in the middle the theme's own ink is right and the extremes
            // are wrong: the field adds a third of white (or black) of its own and the Done pill is
            // a pane on the pane, so both are lighter than the sheet in the light theme and darker
            // in the dark one. Flipping the ink on a mid pane put white text on the field and on the
            // pill - readable-ish on the sheet, unreadable on them, which is exactly what the four
            // pictures showed before this line changed.
            val ink = when {
                pane.luminance() > 0.65f -> Color(0xFF14141A)
                pane.luminance() < 0.35f -> Color.White
                else -> scheme.onSurface
            }
            scheme.copy(
                onSurface = ink,
                onSurfaceVariant = ink.copy(alpha = 0.66f),
                onBackground = ink,
                inverseOnSurface = ink,
            )
        }
    }
    Box(Modifier.fillMaxSize()) {
    // The tap-away target: the whole page behind the sheet.
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.30f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    )
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .heightIn(max = 720.dp)
            .padding(horizontal = 8.dp)
            .padding(bottom = 8.dp)
            .clip(MochiRoundedRectangle(26.dp)),
    ) {
        // The pane he can see through. At the card default (white 72% in the light theme) a sheet
        // over a pale page read as a flat white panel while the bar at the bottom of the same
        // screen read as glass: same material, two different looks. This is the same white with
        // less of it, so the artwork behind the sheet reads through in the light theme as it
        // already did in the dark one, and the rim and the shadow carry the edge.
        GlassCard(
            Modifier.fillMaxWidth(),
            corner = 26.dp,
            tint = androidx.compose.ui.graphics.SolidColor(
                Color.White.copy(alpha = if (scheme.isDark) 0.06f else 0.42f),
            ),
        ) {
            // Everything inside the pane reads the derived scheme, so a label added to a sheet
            // later inherits the rule instead of having to remember it.
            ui.feice.mochi.theme.MochiHostTheme(
                colors = sheetScheme,
                textStyles = MochiTheme.textStyles,
                shapes = MochiTheme.shapes,
                contentColor = sheetScheme.onSurface,
            ) {
            Column {
                // The drag handle, on the same glass: the library's sheet drew one and losing it
                // would make this read as a different object from every other sheet he has seen.
                Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(MochiRoundedRectangle(2.dp))
                            .background(sheetScheme.onSurface.copy(alpha = 0.22f)),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (title != null) {
                        Text(
                            title,
                            style = TextStyle(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
                            color = sheetScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (onDone != null) {
                        // A glass pill with the label, not an icon button: the label is what he
                        // reads, and it is the same surface as everything else in the sheet.
                        GlassCard(Modifier.height(32.dp), corner = 16.dp) {
                            Row(
                                Modifier.clickable { onDone() }.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    doneLabel,
                                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                    color = sheetScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content,
                )
            }
            }
        }
    }
    }
}

/**
 * One group of rows on glass.
 *
 * The library's list section draws a flat panel, which is what he pointed at twice. This is the
 * same grouping in the app's own glass, so a sheet cannot drift back to a flat panel one screen at
 * a time.
 */
@Composable
internal fun GlassListSection(
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
        if (header != null) {
            Text(
                header.uppercase(),
                style = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
            )
        }
        GlassCard(Modifier.fillMaxWidth(), corner = 18.dp) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
        if (footer != null) {
            Text(
                footer,
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp),
            )
        }
    }
}

/** One row on glass: 56dp, leading slot, title and optional value or subtitle, trailing slot. */
@Composable
internal fun GlassListRow(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    destructive: Boolean = false,
    chevron: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val scheme = MochiTheme.colorScheme
    val row = Modifier
        .fillMaxWidth()
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 14.dp, vertical = 12.dp)
    Row(
        row,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = TextStyle(fontSize = 15.sp, lineHeight = 19.sp),
                color = if (destructive) Color(0xFFE5484D) else scheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        if (value != null) {
            Text(
                value,
                style = TextStyle(fontSize = 13.sp, lineHeight = 17.sp),
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
        }
        if (trailing != null) trailing()
        if (chevron) {
            MochiLucideIcon("chevron-right", tint = scheme.onSurfaceVariant, size = 16.dp)
        }
    }
}

/**
 * A text field on the app's glass.
 *
 * The library's field is a flat grey rectangle. He photographed the search one sinking into a
 * blue-purple gradient: the pane had no edge against what was behind it, so the field read as a
 * smudge rather than a surface, and its grey placeholder was hard to read on the gradient.
 *
 * So this is the bar's treatment, not a card's: the same rim, hairline and shadow, with a pane
 * deliberately stronger than a card's, because a field is a surface over artwork rather than a
 * suggestion of one. The placeholder is the body colour at 72%, not the grey variant, so it holds
 * against a pale cover as well as a dark gradient.
 */
@Composable
internal fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    /** Drawn after the editable text, for a mark that belongs to the name but is not text. */
    trailing: (@Composable () -> Unit)? = null,
    height: Dp = 44.dp,
) {
    val scheme = MochiTheme.colorScheme
    GlassCard(modifier.height(height), corner = height / 2) {
        Box(
            Modifier
                .fillMaxSize()
                // The extra pane. White in the light theme, black in the dark one: the field has to
                // stay a surface whether the artwork behind it is a pale cover or a deep gradient,
                // and one alpha of white cannot do both.
                .background(
                    if (scheme.isDark) Color.Black.copy(alpha = 0.34f)
                    else Color.White.copy(alpha = 0.34f),
                ),
        ) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leading != null) {
                    leading()
                    Spacer(Modifier.width(8.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            style = ComposeTextStyle(fontSize = 15.sp, lineHeight = 19.sp),
                            color = scheme.onSurface.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = ComposeTextStyle(fontSize = 15.sp, color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        interactionSource = remember { MutableInteractionSource() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
        }
    }
}

/** A glass pill with a label: the sheet's own Done control, the same surface as everything else. */
@Composable
internal fun GlassPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MochiTheme.colorScheme
    GlassCard(modifier.height(32.dp), corner = 16.dp) {
        Row(
            Modifier.clickable(onClick = onClick).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
            )
        }
    }
}

/**
 * A sheet's own title row: the title, and its Done pill.
 *
 * The sheets draw this themselves rather than the host, because Done has to save what the sheet is
 * holding - the edit sheet's name lives inside it - and a host that owned the button would need
 * that state handed back out of the sheet for one tap.
 */
@Composable
internal fun SheetTitleRow(title: String, doneLabel: String, onDone: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = TextStyle(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        GlassPill(doneLabel, onDone)
    }
}
