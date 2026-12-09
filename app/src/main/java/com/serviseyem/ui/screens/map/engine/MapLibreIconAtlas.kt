package com.serviseyem.ui.screens.map.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import org.maplibre.android.maps.Style

/**
 * مولّد أيقونات المتجهات المضمّنة (Atlas) لخرائط MapLibre Native:
 * يرسم دبابيس حادة وعالية التباين للمعالم، الجولات، المساجد، الصالات، المستشفيات، المحلات، الفنيين،
 * وأسهم التوجيه وراية الوجهة بدون أي اعتماد على الشبكة.
 */
object MapLibreIconAtlas {
    const val ICON_PROVIDER = "poi-provider"
    const val ICON_STORE = "poi-store"
    const val ICON_MEDICAL = "poi-medical"
    const val ICON_RESTAURANT = "poi-restaurant"
    const val ICON_PROPERTY = "poi-property"
    const val ICON_MOSQUE = "poi-mosque"
    const val ICON_ROUNDABOUT = "poi-roundabout"
    const val ICON_WEDDING = "poi-wedding"
    const val ICON_SCHOOL = "poi-school"
    const val ICON_MARKET = "poi-market"
    const val ICON_FUEL = "poi-fuel"
    const val ICON_POST = "poi-post"
    const val ICON_POLICE = "poi-police"
    const val ICON_EXCHANGE = "poi-exchange"
    const val ICON_LANDMARK = "poi-landmark"
    const val ICON_DEST_FLAG = "poi-dest-flag"
    const val ICON_ROUTE_CHEVRON = "route-chevron"
    const val ICON_HAZARD = "hazard-warn"
    const val ICON_USER_PUCK = "user-puck"
    const val ICON_USER_PUCK_GREEN = "user-puck-green"

    fun registerAll(context: Context, style: Style) {
        val density = context.resources.displayMetrics.density.coerceIn(1.5f, 3.5f)
        val sizePx = (34f * density).toInt().coerceIn(56, 128)

        fun add(name: String, bmp: Bitmap) {
            if (style.getImage(name) == null) {
                style.addImage(name, bmp)
            }
        }

        add(ICON_PROVIDER, drawPinBadge(sizePx, Color.parseColor("#2563EB"), Color.WHITE, "wrench"))
        add(ICON_STORE, drawPinBadge(sizePx, Color.parseColor("#0284C7"), Color.WHITE, "bag"))
        add(ICON_MEDICAL, drawPinBadge(sizePx, Color.parseColor("#DC2626"), Color.WHITE, "cross"))
        add(ICON_RESTAURANT, drawPinBadge(sizePx, Color.parseColor("#EA580C"), Color.WHITE, "fork"))
        add(ICON_PROPERTY, drawPinBadge(sizePx, Color.parseColor("#7C3AED"), Color.WHITE, "home"))
        add(ICON_MOSQUE, drawPinBadge(sizePx, Color.parseColor("#059669"), Color.WHITE, "dome"))
        add(ICON_ROUNDABOUT, drawRoundaboutBadge((26f * density).toInt().coerceIn(48, 96)))
        add(ICON_WEDDING, drawPinBadge(sizePx, Color.parseColor("#9333EA"), Color.WHITE, "star"))
        add(ICON_SCHOOL, drawPinBadge(sizePx, Color.parseColor("#0D9488"), Color.WHITE, "cap"))
        add(ICON_MARKET, drawPinBadge(sizePx, Color.parseColor("#0891B2"), Color.WHITE, "bag"))
        add(ICON_FUEL, drawPinBadge(sizePx, Color.parseColor("#D97706"), Color.WHITE, "drop"))
        add(ICON_POST, drawPinBadge(sizePx, Color.parseColor("#1D4ED8"), Color.WHITE, "mail"))
        add(ICON_POLICE, drawPinBadge(sizePx, Color.parseColor("#1E3A8A"), Color.WHITE, "shield"))
        add(ICON_EXCHANGE, drawPinBadge(sizePx, Color.parseColor("#CA8A04"), Color.WHITE, "coin"))
        add(ICON_LANDMARK, drawPinBadge((28f * density).toInt().coerceIn(48, 100), Color.parseColor("#475569"), Color.WHITE, "pin"))
        add(ICON_DEST_FLAG, drawDestFlag((38f * density).toInt().coerceIn(68, 140)))
        add(ICON_ROUTE_CHEVRON, drawChevron((20f * density).toInt().coerceIn(32, 64)))
        add(ICON_HAZARD, drawHazardTriangle((30f * density).toInt().coerceIn(54, 112)))
        val puckPx = (34f * density).toInt().coerceIn(62, 128)
        add(ICON_USER_PUCK, drawUserPuck(puckPx, "#2563EB", Color.argb(72, 37, 99, 235)))
        add(ICON_USER_PUCK_GREEN, drawUserPuck(puckPx, "#10B981", Color.argb(72, 16, 185, 129)))
    }

    private fun drawPinBadge(size: Int, bgColor: Int, fgColor: Int, glyph: String): Bitmap {
        val h = (size * 1.15f).toInt()
        val bmp = Bitmap.createBitmap(size, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val r = size * 0.40f
        val cy = r + size * 0.06f

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(85, 0, 0, 0)
            style = Paint.Style.FILL
        }
        c.drawCircle(cx, h - size * 0.08f, r * 0.36f, shadowPaint)

        // Pin body path
        val pinPath = Path().apply {
            addCircle(cx, cy, r, Path.Direction.CW)
            moveTo(cx - r * 0.52f, cy + r * 0.70f)
            lineTo(cx, h - size * 0.08f)
            lineTo(cx + r * 0.52f, cy + r * 0.70f)
            close()
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        c.drawPath(pinPath, borderPaint)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        c.drawCircle(cx, cy, r * 0.86f, fillPaint)
        val tailInner = Path().apply {
            moveTo(cx - r * 0.42f, cy + r * 0.62f)
            lineTo(cx, h - size * 0.14f)
            lineTo(cx + r * 0.42f, cy + r * 0.62f)
            close()
        }
        c.drawPath(tailInner, fillPaint)

        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            style = Paint.Style.FILL
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            style = Paint.Style.STROKE
            strokeWidth = r * 0.18f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val s = r * 0.44f
        when (glyph) {
            "cross" -> {
                val bar = s * 0.36f
                c.drawRoundRect(cx - bar, cy - s, cx + bar, cy + s, bar * 0.3f, bar * 0.3f, glyphPaint)
                c.drawRoundRect(cx - s, cy - bar, cx + s, cy + bar, bar * 0.3f, bar * 0.3f, glyphPaint)
            }
            "bag" -> {
                c.drawRoundRect(cx - s * 0.85f, cy - s * 0.35f, cx + s * 0.85f, cy + s * 0.85f, s * 0.25f, s * 0.25f, glyphPaint)
                c.drawArc(RectF(cx - s * 0.45f, cy - s * 0.85f, cx + s * 0.45f, cy + s * 0.05f), 180f, 180f, false, strokePaint)
            }
            "home" -> {
                val p = Path().apply {
                    moveTo(cx, cy - s * 0.9f)
                    lineTo(cx + s * 0.9f, cy)
                    lineTo(cx + s * 0.65f, cy)
                    lineTo(cx + s * 0.65f, cy + s * 0.8f)
                    lineTo(cx - s * 0.65f, cy + s * 0.8f)
                    lineTo(cx - s * 0.65f, cy)
                    lineTo(cx - s * 0.9f, cy)
                    close()
                }
                c.drawPath(p, glyphPaint)
            }
            "dome" -> {
                c.drawArc(RectF(cx - s * 0.78f, cy - s * 0.55f, cx + s * 0.78f, cy + s * 0.7f), 180f, 180f, true, glyphPaint)
                c.drawRect(cx - s * 0.82f, cy + s * 0.1f, cx + s * 0.82f, cy + s * 0.75f, glyphPaint)
                c.drawLine(cx, cy - s * 0.95f, cx, cy - s * 0.45f, strokePaint)
            }
            "fork" -> {
                c.drawLine(cx - s * 0.35f, cy - s * 0.8f, cx - s * 0.35f, cy + s * 0.8f, strokePaint)
                c.drawLine(cx + s * 0.35f, cy - s * 0.8f, cx + s * 0.35f, cy + s * 0.8f, strokePaint)
                c.drawLine(cx - s * 0.58f, cy - s * 0.3f, cx - s * 0.12f, cy - s * 0.3f, strokePaint)
            }
            "wrench" -> {
                c.drawLine(cx - s * 0.55f, cy + s * 0.55f, cx + s * 0.45f, cy - s * 0.45f, strokePaint)
                c.drawCircle(cx + s * 0.45f, cy - s * 0.45f, s * 0.32f, glyphPaint)
            }
            "cap" -> {
                val p = Path().apply {
                    moveTo(cx, cy - s * 0.75f)
                    lineTo(cx + s, cy - s * 0.15f)
                    lineTo(cx, cy + s * 0.45f)
                    lineTo(cx - s, cy - s * 0.15f)
                    close()
                }
                c.drawPath(p, glyphPaint)
                c.drawRect(cx - s * 0.45f, cy + s * 0.25f, cx + s * 0.45f, cy + s * 0.72f, glyphPaint)
            }
            "shield" -> {
                val p = Path().apply {
                    moveTo(cx, cy - s * 0.85f)
                    lineTo(cx + s * 0.75f, cy - s * 0.45f)
                    lineTo(cx + s * 0.6f, cy + s * 0.35f)
                    lineTo(cx, cy + s * 0.9f)
                    lineTo(cx - s * 0.6f, cy + s * 0.35f)
                    lineTo(cx - s * 0.75f, cy - s * 0.45f)
                    close()
                }
                c.drawPath(p, glyphPaint)
            }
            "mail" -> {
                val rect = RectF(cx - s * 0.82f, cy - s * 0.55f, cx + s * 0.82f, cy + s * 0.55f)
                c.drawRoundRect(rect, s * 0.15f, s * 0.15f, strokePaint)
                c.drawLine(cx - s * 0.75f, cy - s * 0.45f, cx, cy + s * 0.1f, strokePaint)
                c.drawLine(cx + s * 0.75f, cy - s * 0.45f, cx, cy + s * 0.1f, strokePaint)
            }
            "drop" -> {
                val p = Path().apply {
                    moveTo(cx, cy - s * 0.85f)
                    cubicTo(cx + s * 0.8f, cy + s * 0.05f, cx + s * 0.75f, cy + s * 0.85f, cx, cy + s * 0.85f)
                    cubicTo(cx - s * 0.75f, cy + s * 0.85f, cx - s * 0.8f, cy + s * 0.05f, cx, cy - s * 0.85f)
                    close()
                }
                c.drawPath(p, glyphPaint)
            }
            "coin" -> {
                c.drawCircle(cx, cy, s * 0.72f, strokePaint)
                c.drawCircle(cx, cy, s * 0.28f, glyphPaint)
            }
            else -> {
                c.drawCircle(cx, cy, s * 0.46f, glyphPaint)
            }
        }
        return bmp
    }

    private fun drawRoundaboutBadge(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val r = size * 0.42f
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D97706")
            style = Paint.Style.STROKE
            strokeWidth = size * 0.14f
        }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D97706") }
        c.drawCircle(cx, cx, r, bg)
        c.drawCircle(cx, cx, r * 0.68f, ring)
        c.drawCircle(cx, cx, r * 0.24f, dot)
        return bmp
    }

    private fun drawDestFlag(size: Int): Bitmap {
        val bmp = drawPinBadge(size, Color.parseColor("#EF4444"), Color.WHITE, "star")
        val c = Canvas(bmp)
        val cx = size / 2f
        val cy = size * 0.46f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        c.drawCircle(cx, cy, size * 0.14f, p)
        return bmp
    }

    private fun drawChevron(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = size * 0.18f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path().apply {
            moveTo(size * 0.24f, size * 0.64f)
            lineTo(size * 0.50f, size * 0.30f)
            lineTo(size * 0.76f, size * 0.64f)
        }
        c.drawPath(path, p)
        return bmp
    }

    private fun drawHazardTriangle(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
        val pStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7F1D1D")
            style = Paint.Style.STROKE
            strokeWidth = size * 0.09f
            strokeJoin = Paint.Join.ROUND
        }
        val tri = Path().apply {
            moveTo(size * 0.5f, size * 0.10f)
            lineTo(size * 0.90f, size * 0.85f)
            lineTo(size * 0.10f, size * 0.85f)
            close()
        }
        c.drawPath(tri, pFill)
        c.drawPath(tri, pStroke)
        val pExcl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            style = Paint.Style.FILL
            strokeWidth = size * 0.10f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(size * 0.5f, size * 0.36f, size * 0.5f, size * 0.62f, pExcl)
        c.drawCircle(size * 0.5f, size * 0.74f, size * 0.055f, pExcl)
        return bmp
    }

    private fun drawUserPuck(size: Int, dotHex: String = "#2563EB", haloColor: Int = Color.argb(72, 37, 99, 235)): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        c.drawCircle(cx, cx, size * 0.46f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = haloColor })
        c.drawCircle(cx, cx, size * 0.30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        c.drawCircle(cx, cx, size * 0.23f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(dotHex) })
        return bmp
    }

    /**
     * يرسم شارة نصية عربية حادة بهالة بيضاء/داكنة متوافقة مع التشكيل والربط العربي 100% أوفلاين وأونلاين.
     */
    fun drawLabelBadge(
        context: Context,
        label: String,
        textColorHex: String = "#1E293B",
        haloColorHex: String = "#FFFFFF",
        fontSizeSp: Float = 11.5f
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceIn(1.5f, 3.5f)
        val clean = label.trim().take(28)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = runCatching { Color.parseColor(textColorHex) }.getOrDefault(Color.DKGRAY)
            textSize = fontSizeSp * density
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val haloPaint = Paint(textPaint).apply {
            color = runCatching { Color.parseColor(haloColorHex) }.getOrDefault(Color.WHITE)
            style = Paint.Style.STROKE
            strokeWidth = 3.2f * density
            strokeJoin = Paint.Join.ROUND
        }
        val textW = textPaint.measureText(clean).coerceAtLeast(24f * density)
        val fm = textPaint.fontMetrics
        val textH = (fm.descent - fm.ascent).coerceAtLeast(16f * density)
        val pad = (6f * density).toInt()
        val w = (textW + pad * 2).toInt().coerceIn(32, 640)
        val h = (textH + pad * 2).toInt().coerceIn(24, 140)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val baseline = (h / 2f) - ((fm.ascent + fm.descent) / 2f)
        c.drawText(clean, w / 2f, baseline, haloPaint)
        c.drawText(clean, w / 2f, baseline, textPaint)
        return bmp
    }

    /**
     * يرسم شارة داكنة أنيقة (كبسولة) بنص أبيض حاد للمواقع المحددة في البحث أو معالم الملاحة ثلاثية الأبعاد.
     */
    fun drawPillBadge(
        context: Context,
        label: String,
        bgColorHex: String = "#0F172A",
        textColorHex: String = "#F8FAFC",
        borderColorHex: String = "#38BDF8",
        fontSizeSp: Float = 11.5f
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceIn(1.5f, 3.5f)
        val clean = label.trim().take(28)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = runCatching { Color.parseColor(textColorHex) }.getOrDefault(Color.WHITE)
            textSize = fontSizeSp * density
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val textW = textPaint.measureText(clean).coerceAtLeast(28f * density)
        val fm = textPaint.fontMetrics
        val textH = (fm.descent - fm.ascent).coerceAtLeast(16f * density)
        val padH = (11f * density).toInt()
        val padV = (5f * density).toInt()
        val w = (textW + padH * 2).toInt().coerceIn(48, 680)
        val h = (textH + padV * 2).toInt().coerceIn(28, 140)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rect = RectF(1.5f * density, 1.5f * density, w - 1.5f * density, h - 1.5f * density)
        val radius = h / 2f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = runCatching { Color.parseColor(bgColorHex) }.getOrDefault(Color.parseColor("#0F172A"))
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = runCatching { Color.parseColor(borderColorHex) }.getOrDefault(Color.parseColor("#38BDF8"))
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * density
        }
        c.drawRoundRect(rect, radius, radius, bgPaint)
        c.drawRoundRect(rect, radius, radius, borderPaint)
        val baseline = (h / 2f) - ((fm.ascent + fm.descent) / 2f)
        c.drawText(clean, w / 2f, baseline, textPaint)
        return bmp
    }
}
