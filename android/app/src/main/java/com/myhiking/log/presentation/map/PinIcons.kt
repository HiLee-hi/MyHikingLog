package com.myhiking.log.presentation.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.myhiking.log.R
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.naver.maps.map.overlay.OverlayImage

// vector drawables -> bitmaps (naver needs bitmaps), group icons drawn with the count badge
internal class PinIcons(private val context: Context) {

    private val density = context.resources.displayMetrics.density
    private val cache = HashMap<String, OverlayImage>()

    // pins point down, dots sit on the spot
    fun anchor(style: MapStyle): PointF = if (style == MapStyle.STAMPS) PinAnchor else CenterAnchor

    // finder dot sits below the badge -> anchor on the dot center
    fun groupAnchor(style: MapStyle): PointF =
        if (style == MapStyle.STAMPS) PinAnchor
        else PointF(0.5f, (BADGE_DP - OVERLAP_DP + DOT_DP / 2) / (BADGE_DP - OVERLAP_DP + DOT_DP))

    fun leaf(style: MapStyle, visited: Boolean): OverlayImage = when (style) {
        MapStyle.STAMPS -> drawable(if (visited) R.drawable.map_pin_visited else R.drawable.map_pin_not_yet)
        MapStyle.FINDER -> drawable(R.drawable.map_dot)
    }

    fun selected(style: MapStyle): OverlayImage = when (style) {
        MapStyle.STAMPS -> drawable(R.drawable.map_pin_selected)
        MapStyle.FINDER -> drawable(R.drawable.map_dot_selected)
    }

    // stamps: "visited/total" on a green pin if any visited, else white. finder: count on the dot
    fun group(style: MapStyle, visited: Int, total: Int): OverlayImage {
        val text = if (style == MapStyle.STAMPS) "$visited/$total" else total.toString()
        val key = "group:$style:$text"
        return cache.getOrPut(key) {
            val base = when (style) {
                MapStyle.STAMPS -> bitmapOf(if (visited > 0) R.drawable.map_pin_visited else R.drawable.map_pin_not_yet)
                // same dot as a single result, the number says it's a group
                MapStyle.FINDER -> bitmapOf(R.drawable.map_dot)
            }
            // nothing visited in the group -> quiet white badge, visited ones stand out
            val quiet = style == MapStyle.STAMPS && visited == 0
            val fill = when {
                quiet -> AcornColors.Surface
                style == MapStyle.STAMPS -> AcornColors.AcornBrown
                else -> AcornColors.Forest
            }
            val ink = if (quiet) AcornColors.InkMuted else AcornColors.Surface
            val ring = if (quiet) AcornColors.OutlineStrong else AcornColors.Cream
            OverlayImage.fromBitmap(withBadge(base, text, fill.toArgb(), ink.toArgb(), ring.toArgb(), ringDp = if (quiet) 1f else 2f))
        }
    }

    private fun drawable(@DrawableRes id: Int): OverlayImage =
        cache.getOrPut("res:$id") { OverlayImage.fromBitmap(bitmapOf(id)) }

    private fun bitmapOf(@DrawableRes id: Int): Bitmap =
        requireNotNull(ContextCompat.getDrawable(context, id)).toBitmap()

    // badge centered above the icon, overlapping its top a little
    private fun withBadge(base: Bitmap, text: String, color: Int, textColor: Int, ringColor: Int, ringDp: Float): Bitmap {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = textColor
            textSize = 11f * density
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val height = BADGE_DP * density
        val stroke = ringDp * density
        val badgeWidth = maxOf(height, textPaint.measureText(text) + 12f * density)
        val overlap = OVERLAP_DP * density
        val width = maxOf(base.width.toFloat(), badgeWidth)
        val out = Bitmap.createBitmap(width.toInt(), (base.height + height - overlap).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(base, (width - base.width) / 2f, height - overlap, null)
        val rect = RectF((width - badgeWidth) / 2f, 0f, (width + badgeWidth) / 2f, height)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.color = ringColor
        canvas.drawRoundRect(rect, height / 2, height / 2, fill)
        rect.inset(stroke, stroke)
        fill.color = color
        canvas.drawRoundRect(rect, rect.height() / 2, rect.height() / 2, fill)
        val baseline = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2
        canvas.drawText(text, rect.centerX(), baseline, textPaint)
        return out
    }

    private companion object {
        val PinAnchor = PointF(0.5f, 1f)
        val CenterAnchor = PointF(0.5f, 0.5f)
        const val BADGE_DP = 20f
        const val OVERLAP_DP = 4f
        // map_dot size
        const val DOT_DP = 16f
    }
}
