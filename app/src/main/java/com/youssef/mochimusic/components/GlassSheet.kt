package com.youssef.mochimusic.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
        GlassCard(Modifier.fillMaxWidth(), corner = 26.dp) {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (title != null) {
                        Text(
                            title,
                            style = TextStyle(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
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
                                    color = scheme.onSurface,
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
