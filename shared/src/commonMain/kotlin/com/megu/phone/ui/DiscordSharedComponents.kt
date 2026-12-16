package com.megu.phone.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.megu.textSecondary,
        modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp)
    )
}

@Composable
internal fun HelperText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.megu.textSecondary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp)
    )
}

/** The rounded dark block that holds a group of rows. */
@Composable
internal fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.megu.card),
        content = content
    )
}

/** The thin line between two rows, starting after the icon. */
@Composable
internal fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp),
        color = MaterialTheme.megu.elevated
    )
}

/** An icon, a title with an optional line under it, and a switch. */
@Composable
internal fun PresenceRow(
    glyph: GlyphKind,
    title: String,
    description: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val palette = MaterialTheme.megu
    val dim = if (enabled) 1f else 0.5f
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowGlyph(glyph, palette.textPrimary.copy(alpha = dim))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp, color = palette.textPrimary.copy(alpha = dim))
            if (description != null) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary.copy(alpha = dim)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, colors = meguSwitchColors())
    }
}

/** An icon, a title, the current value and an arrow. Tapping opens a choice. */
@Composable
internal fun ValueRow(glyph: GlyphKind, title: String, value: String, onClick: () -> Unit) {
    val palette = MaterialTheme.megu
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowGlyph(glyph, palette.textPrimary)
        Spacer(Modifier.width(16.dp))
        Text(title, fontSize = 18.sp, color = palette.textPrimary, modifier = Modifier.weight(1f))
        Text(value, fontSize = 18.sp, color = palette.textSecondary)
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary
        )
    }
}

/** The row icons, drawn here so the app needs no extra icon library. */
internal enum class GlyphKind { Play, Tag, Hide, Wave, Hd, Picture, Tune, Button, Gear, Speed, Bookmark, Look }

@Composable
internal fun RowGlyph(kind: GlyphKind, tint: Color) {
    if (kind == GlyphKind.Hd || kind == GlyphKind.Speed) {
        Box(
            Modifier
                .size(24.dp)
                .border(1.5.dp, tint, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (kind == GlyphKind.Hd) "HD" else "2x",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = tint
            )
        }
        return
    }
    Canvas(Modifier.size(24.dp)) {
        val w = size.width
        val sw = 2.dp.toPx()
        val line = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            GlyphKind.Play -> {
                val p = Path()
                p.moveTo(w * 0.32f, w * 0.2f)
                p.lineTo(w * 0.8f, w * 0.5f)
                p.lineTo(w * 0.32f, w * 0.8f)
                p.close()
                drawPath(p, tint, style = line)
            }
            GlyphKind.Tag -> {
                val p = Path()
                p.moveTo(w * 0.12f, w * 0.12f)
                p.lineTo(w * 0.55f, w * 0.12f)
                p.lineTo(w * 0.9f, w * 0.47f)
                p.lineTo(w * 0.47f, w * 0.9f)
                p.lineTo(w * 0.12f, w * 0.55f)
                p.close()
                drawPath(p, tint, style = line)
                drawCircle(tint, radius = sw, center = Offset(w * 0.3f, w * 0.3f))
            }
            GlyphKind.Hide -> {
                drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, w * 0.5f), style = line)
                drawLine(
                    tint,
                    Offset(w * 0.22f, w * 0.78f),
                    Offset(w * 0.78f, w * 0.22f),
                    strokeWidth = sw,
                    cap = StrokeCap.Round
                )
            }
            GlyphKind.Wave -> {
                val heights = floatArrayOf(0.25f, 0.5f, 0.8f, 1f, 0.65f, 0.4f, 0.2f)
                for (i in 0 until heights.size) {
                    val x = w * (0.1f + i * 0.13f)
                    val half = w * 0.4f * heights[i]
                    drawLine(
                        tint,
                        Offset(x, w * 0.5f - half),
                        Offset(x, w * 0.5f + half),
                        strokeWidth = sw,
                        cap = StrokeCap.Round
                    )
                }
            }
            GlyphKind.Picture -> {
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.1f, w * 0.15f),
                    size = Size(w * 0.8f, w * 0.7f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                    style = line
                )
                drawCircle(tint, radius = sw, center = Offset(w * 0.34f, w * 0.38f))
                val m = Path()
                m.moveTo(w * 0.14f, w * 0.78f)
                m.lineTo(w * 0.42f, w * 0.55f)
                m.lineTo(w * 0.6f, w * 0.7f)
                m.lineTo(w * 0.72f, w * 0.6f)
                m.lineTo(w * 0.86f, w * 0.75f)
                drawPath(m, tint, style = line)
            }
            GlyphKind.Tune -> {
                val ys = floatArrayOf(0.22f, 0.5f, 0.78f)
                val xs = floatArrayOf(0.65f, 0.35f, 0.7f)
                val r = w * 0.1f
                for (i in 0 until ys.size) {
                    drawLine(
                        tint,
                        Offset(w * 0.08f, w * ys[i]),
                        Offset(w * xs[i] - r, w * ys[i]),
                        strokeWidth = sw,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        tint,
                        Offset(w * xs[i] + r, w * ys[i]),
                        Offset(w * 0.92f, w * ys[i]),
                        strokeWidth = sw,
                        cap = StrokeCap.Round
                    )
                    drawCircle(tint, radius = r, center = Offset(w * xs[i], w * ys[i]), style = line)
                }
            }
            GlyphKind.Button -> {
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.08f, w * 0.3f),
                    size = Size(w * 0.84f, w * 0.4f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                    style = line
                )
                drawLine(
                    tint,
                    Offset(w * 0.3f, w * 0.5f),
                    Offset(w * 0.7f, w * 0.5f),
                    strokeWidth = sw,
                    cap = StrokeCap.Round
                )
            }
            GlyphKind.Gear -> {
                val c = Offset(w * 0.5f, w * 0.5f)
                drawCircle(tint, radius = w * 0.13f, center = c, style = line)
                drawCircle(tint, radius = w * 0.3f, center = c, style = line)
                // Eight short teeth around the ring.
                for (i in 0 until 8) {
                    val a = i * 0.7853982f
                    val dx = kotlin.math.cos(a)
                    val dy = kotlin.math.sin(a)
                    drawLine(
                        tint,
                        Offset(c.x + dx * w * 0.3f, c.y + dy * w * 0.3f),
                        Offset(c.x + dx * w * 0.44f, c.y + dy * w * 0.44f),
                        strokeWidth = sw,
                        cap = StrokeCap.Round
                    )
                }
            }
            GlyphKind.Bookmark -> {
                val p = Path()
                p.moveTo(w * 0.27f, w * 0.12f)
                p.lineTo(w * 0.73f, w * 0.12f)
                p.lineTo(w * 0.73f, w * 0.88f)
                p.lineTo(w * 0.5f, w * 0.68f)
                p.lineTo(w * 0.27f, w * 0.88f)
                p.close()
                drawPath(p, tint, style = line)
            }
            GlyphKind.Look -> {
                // A circle with its left half filled: light and dark.
                drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, w * 0.5f), style = line)
                drawArc(
                    tint,
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(w * 0.12f, w * 0.12f),
                    size = Size(w * 0.76f, w * 0.76f)
                )
            }
            GlyphKind.Hd, GlyphKind.Speed -> {}
        }
    }
}
