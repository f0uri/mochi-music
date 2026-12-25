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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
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
 * The colour the sheet's pane actually lands on, so a surface drawn inside the sheet can work out
 * its own ink instead of inheriting the pane's. Null outside a sheet, and null inside one whose
 * backdrop has no pixels yet: a surface then keeps the theme's own ink.
 */
private val LocalSheetPane = staticCompositionLocalOf<Color?> { null }

/** The dark ink every derived foreground in the app uses, rather than pure black. */
private val SheetInk = Color(0xFF14141A)

/**
 * How far the pane's own paint may be pulled toward its ink to clear the contrast bar. A few
 * percent: past that the tint is what is wrong, not the scrim, and more paint is not the answer.
 */
private const val ScrimCap = 0.06f
private const val ScrimStep = 0.005f

/** WCAG contrast between two colours: 1 is invisible, 21 is black on white. */
private fun contrastOf(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/**
 * The ink for a surface, chosen by contrast rather than by a luminance threshold.
 *
 * The threshold was the bug, and a new threshold would be the same bug with a better number. Two
 * inks cannot be sorted by one cut placed by eye; the cut is not a constant at all, it is wherever
 * the two contrast ratios cross, and that moves with the ink colours. So both candidates are
 * measured against the surface and the better one wins. For [SheetInk] against white that crossover
 * falls at a relative luminance of 0.19; it is computed there, never typed.
 *
 * The surface has to be the one the ink actually lands on. A saturated pink pane measures 0.30, so
 * the old 0.35 cut kept white on it at 3.0:1 while the same pane gave dark ink 6.1:1, and the field
 * and the Done pill over that pane were worse - the pill was white on 1.6:1, which is not text.
 */
internal fun inkOn(surface: Color): Color =
    if (contrastOf(surface, Color.White) > contrastOf(surface, SheetInk)) Color.White else SheetInk

/** [over] painted at [alpha] on top of [base]: the same arithmetic the glass itself does. */
private fun lift(base: Color, over: Color, alpha: Float): Color = Color(
    base.red + (over.red - base.red) * alpha,
    base.green + (over.green - base.green) * alpha,
    base.blue + (over.blue - base.blue) * alpha,
)

/** Ink laid over a surface at [alpha]: what a variant label actually measures against it. */
private fun inkAt(ink: Color, surface: Color, alpha: Float): Color = lift(surface, ink, alpha)

/**
 * The faintest a variant label may be and still clear WCAG AA for body text on [surface].
 *
 * Walked up from half strength rather than down from full: the question is how faint the label can
 * be and still be read, and a full-strength ink that cannot clear 4.5:1 on its own surface is the
 * one case where no alpha helps, so it stays at full.
 */
private fun variantAlpha(ink: Color, surface: Color): Float {
    var a = 0.5f
    while (a < 1f && contrastOf(inkAt(ink, surface, a), surface) < 4.5f) a += 0.05f
    return a
}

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
    //
    // The tone is read from the bottom half of the artwork, where the sheet actually sits: the
    // whole-cover average was dark on a cover that is dark at the top and bright at the bottom,
    // which is how white ended up on a pale pink pane in the first place.
    val backdrop = Backdrops.top
    val paneAlpha = if (scheme.isDark) 0.06f else 0.42f
    val averageTone = backdrop?.averageTone()
    val basePane = averageTone?.let { lift(it, Color.White, paneAlpha) }
    val ink = basePane?.let { inkOn(it) } ?: scheme.onSurface
    // The scrim, sized from the measurement and never typed.
    //
    // With white and #14141A as the only candidates there is a band of pane luminance where neither
    // ink reaches 4.5:1: white clears it at or below 0.183 and #14141A at or above 0.207, and a pane
    // that lands inside that band cannot be labelled at any ink. That is not a theory - the
    // dark-cover sheet in the dark theme ran from 0.11 to 0.185 across its own height, and the label
    // in its bright corner came out at 3.75:1 while the one above it was 5.69:1.
    //
    // The cheap way out is down, and the paint moves away from the ink rather than toward it: white
    // ink needs the pane darker, dark ink needs it lighter. A scrim in the ink's own colour would
    // move the pane the wrong way, and would do nothing at all when the ink is already white.
    //
    // The amount is found by measuring the worst sample the ink can land on, and it goes into the
    // tint the pane is painted with rather than a rectangle laid over it: one surface, no edge for
    // him to see before he sees the text.
    val worstTone = backdrop?.worstToneFor(ink)
    val scrimColour = if (ink == Color.White) Color.Black else Color.White
    var scrim = 0f
    if (worstTone != null) {
        while (scrim < ScrimCap &&
            contrastOf(ink, lift(worstTone, lift(Color.White, scrimColour, scrim), paneAlpha)) < 4.5f
        ) {
            scrim += ScrimStep
        }
    }
    val tint = lift(Color.White, scrimColour, scrim)
    val pane: Color? = averageTone?.let { lift(it, tint, paneAlpha) }
    // The surface a label can actually land on, at the worst place in the pane. Variant alphas are
    // sized against this, not the average: a faint label measured on the middle of the pane passed
    // while the same label in the bright corner of it did not.
    val worstSurface = worstTone?.let { lift(it, tint, paneAlpha) }
    val sheetScheme = if (pane == null) {
        scheme
    } else {
        // A variant label is the same ink at less than full strength, so its contrast is measured
        // as the blend it is: at the old two-thirds it came out at 3.5:1 on a saturated pane, under
        // the AA floor, and the alpha is now the strongest faintness that still clears 4.5:1.
        val variant = ink.copy(alpha = variantAlpha(ink, worstSurface ?: pane))
        scheme.copy(
            onSurface = ink,
            onSurfaceVariant = variant,
            onBackground = ink,
            inverseOnSurface = ink,
        )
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
        // SPIKE: the sheet samples the snapshot the app hands it through LocalMochiBackdrop, so it
        // is the library's real surface rather than a card painting a wash.
        ui.feice.mochi.effect.glass.MochiGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            material = MochiTheme.materials.sheetGlass,
            cornerRadius = 26.dp,
        ) {
            // Everything inside the pane reads the derived scheme, so a label added to a sheet
            // later inherits the rule instead of having to remember it.
            CompositionLocalProvider(LocalSheetPane provides pane) {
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
                        // The pill is a pane on the pane: it carries its own tint over the sheet, so
                        // it is lighter than the sheet in the light theme and takes its own ink
                        // rather than the sheet's.
                        val pillInk = pane?.let {
                            inkOn(lift(it, Color.White, if (scheme.isDark) 0.06f else 0.72f))
                        } ?: sheetScheme.onSurface
                        GlassCard(Modifier.height(32.dp), corner = 16.dp) {
                            Row(
                                Modifier.clickable { onDone() }.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    doneLabel,
                                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                    color = pillInk,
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
    // The field is a surface on a surface: it paints white (or black) of its own over the pane, so
    // the ink it takes is measured against the field's own colour, not the sheet's. This is the
    // place the old rule failed hardest - the field is lighter than the pane it sits on, so it needs
    // dark ink before the pane does.
    val sheetPane = LocalSheetPane.current
    val fieldSurface = sheetPane?.let {
        lift(it, if (scheme.isDark) Color.Black else Color.White, 0.34f)
    }
    val fieldInk = fieldSurface?.let { inkOn(it) } ?: scheme.onSurface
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
                            color = fieldInk.copy(
                                alpha = fieldSurface?.let { variantAlpha(fieldInk, it) } ?: 0.72f,
                            ),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = ComposeTextStyle(fontSize = 15.sp, color = fieldInk),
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
