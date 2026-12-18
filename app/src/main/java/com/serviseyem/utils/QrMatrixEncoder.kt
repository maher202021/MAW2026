package com.serviseyem.utils

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 🔳 QrMatrixEncoder
 * مولّد أكواد QR حقيقي بالكامل بلغة Kotlin (مع تصحيح الأخطاء Reed-Solomon GF(256))
 * بدون أي مكتبات خارجية لتضخيم حجم التطبيق.
 * يدعم الإصدارات 1–5 (حتى 106 بايت بمستوى تصحيح أخطاء L).
 */
object QrMatrixEncoder {

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val eccCodewords: Int,
        val alignCenters: IntArray
    )

    private val VERSIONS = listOf(
        VersionSpec(1, 21, 19, 7, intArrayOf()),
        VersionSpec(2, 25, 34, 10, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, intArrayOf(6, 30))
    )

    // GF(256) lookup tables with primitive polynomial 0x11D
    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) {
                x = x xor 0x11D
            }
        }
        for (i in 255 until 512) {
            gfExp[i] = gfExp[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return gfExp[gfLog[a] + gfLog[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val factor = intArrayOf(1, gfExp[i])
            val next = IntArray(poly.size + 1)
            for (p in poly.indices) {
                for (q in factor.indices) {
                    next[p + q] = next[p + q] xor gfMul(poly[p], factor[q])
                }
            }
            poly = next
        }
        return poly
    }

    private fun computeEcc(data: IntArray, eccLen: Int): IntArray {
        val gen = rsGeneratorPoly(eccLen)
        val buffer = IntArray(data.size + eccLen)
        System.arraycopy(data, 0, buffer, 0, data.size)
        for (i in data.indices) {
            val coef = buffer[i]
            if (coef != 0) {
                for (j in 1 until gen.size) {
                    buffer[i + j] = buffer[i + j] xor gfMul(gen[j], coef)
                }
            }
        }
        return buffer.copyOfRange(data.size, buffer.size)
    }

    private fun truncateUtf8Safely(text: String, maxBytes: Int): ByteArray {
        val full = text.toByteArray(Charsets.UTF_8)
        if (full.size <= maxBytes) return full
        var end = maxBytes
        // Back up while pointing at a UTF-8 continuation byte (10xxxxxx)
        while (end > 0 && (full[end].toInt() and 0xC0) == 0x80) {
            end--
        }
        return full.copyOf(end)
    }

    fun encode(text: String): Array<BooleanArray> {
        val payload = truncateUtf8Safely(text, 106)
        val spec = VERSIONS.firstOrNull { payload.size + 2 <= it.dataCodewords } ?: VERSIONS.last()

        val bits = ArrayList<Int>(spec.dataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in (count - 1) downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }

        // Byte mode indicator (0100) + 8-bit character count
        appendBits(0b0100, 4)
        appendBits(payload.size, 8)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val totalDataBits = spec.dataCodewords * 8
        val terminator = minOf(4, totalDataBits - bits.size)
        repeat(terminator) { bits.add(0) }
        while (bits.size % 8 != 0) {
            bits.add(0)
        }

        val dataCodewords = IntArray(spec.dataCodewords)
        var byteIdx = 0
        var bitPos = 0
        while (bitPos + 8 <= bits.size && byteIdx < dataCodewords.size) {
            var v = 0
            for (k in 0 until 8) {
                v = (v shl 1) or bits[bitPos + k]
            }
            dataCodewords[byteIdx++] = v
            bitPos += 8
        }
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (byteIdx < dataCodewords.size) {
            dataCodewords[byteIdx++] = padBytes[padIdx % 2]
            padIdx++
        }

        val eccCodewords = computeEcc(dataCodewords, spec.eccCodewords)
        val allCodewords = IntArray(dataCodewords.size + eccCodewords.size)
        System.arraycopy(dataCodewords, 0, allCodewords, 0, dataCodewords.size)
        System.arraycopy(eccCodewords, 0, allCodewords, dataCodewords.size, eccCodewords.size)

        val n = spec.size
        val modules = Array(n) { BooleanArray(n) }
        val isFunction = Array(n) { BooleanArray(n) }

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (r in -1..7) {
                for (c in -1..7) {
                    val rr = top + r
                    val cc = left + c
                    if (rr !in 0 until n || cc !in 0 until n) continue
                    val dark = (r in 0..6 && c in 0..6) && (
                        r == 0 || r == 6 || c == 0 || c == 6 || (r in 2..4 && c in 2..4)
                        )
                    setFunc(rr, cc, dark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        // Timing patterns
        for (i in 8 until n - 8) {
            val dark = (i % 2 == 0)
            if (!isFunction[6][i]) setFunc(6, i, dark)
            if (!isFunction[i][6]) setFunc(i, 6, dark)
        }

        // Alignment patterns
        if (spec.alignCenters.isNotEmpty()) {
            for (rCenter in spec.alignCenters) {
                for (cCenter in spec.alignCenters) {
                    val overlapsFinder =
                        (rCenter < 9 && cCenter < 9) ||
                        (rCenter < 9 && cCenter > n - 10) ||
                        (rCenter > n - 10 && cCenter < 9)
                    if (overlapsFinder) continue
                    for (dr in -2..2) {
                        for (dc in -2..2) {
                            val dark = kotlin.math.max(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
                            setFunc(rCenter + dr, cCenter + dc, dark)
                        }
                    }
                }
            }
        }

        // Reserve format info areas & dark module
        for (i in 0..8) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0..7) {
            setFunc(8, n - 1 - i, false)
            setFunc(n - 1 - i, 8, false)
        }
        setFunc(n - 8, 8, true) // Mandatory dark module

        // Place data bits with mask 0: (r + c) % 2 == 0
        var totalBitsPlaced = 0
        val totalStreamBits = allCodewords.size * 8
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col-- // Skip vertical timing column
            for (step in 0 until n) {
                val r = if (upward) (n - 1 - step) else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunction[r][c]) {
                        val bit = if (totalBitsPlaced < totalStreamBits) {
                            val cw = allCodewords[totalBitsPlaced ushr 3]
                            (cw ushr (7 - (totalBitsPlaced and 7))) and 1
                        } else {
                            0
                        }
                        totalBitsPlaced++
                        val masked = if ((r + c) % 2 == 0) bit xor 1 else bit
                        modules[r][c] = (masked == 1)
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Write format information for EC Level L (01) and Mask 0 (000) -> 0b01000
        val formatBits = computeFormatBits(ecLevelBits = 0b01, maskId = 0)
        for (i in 0..14) {
            val dark = ((formatBits ushr i) and 1) == 1
            // First copy (around top-left finder)
            when {
                i < 6 -> setFunc(8, i, dark)
                i < 8 -> setFunc(8, i + 1, dark)
                else -> setFunc(14 - i, 8, dark)
            }
            // Second copy (top-right & bottom-left)
            if (i < 8) {
                setFunc(n - 1 - i, 8, dark)
            } else {
                setFunc(8, n - 15 + i, dark)
            }
        }
        setFunc(n - 8, 8, true)

        return modules
    }

    private fun computeFormatBits(ecLevelBits: Int, maskId: Int): Int {
        val data = ((ecLevelBits and 0x3) shl 3) or (maskId and 0x7)
        var rem = data shl 10
        val poly = 0x537
        for (i in 14 downTo 10) {
            if (((rem ushr i) and 1) != 0) {
                rem = rem xor (poly shl (i - 10))
            }
        }
        return ((data shl 10) or rem) xor 0x5412
    }

    /**
     * رسم رمز QR مباشرة على مستند PDF
     */
    fun drawQrOnPdfCanvas(
        canvas: AndroidCanvas,
        payload: String,
        left: Float,
        top: Float,
        sizePx: Float
    ) {
        val matrix = encode(payload)
        val dim = matrix.size
        val quietModules = 2
        val totalModules = dim + quietModules * 2
        val cell = sizePx / totalModules.toFloat()

        val bgPaint = AndroidPaint().apply {
            color = AndroidColor.WHITE
            style = AndroidPaint.Style.FILL
        }
        val fgPaint = AndroidPaint().apply {
            color = AndroidColor.rgb(15, 23, 42)
            style = AndroidPaint.Style.FILL
        }

        canvas.drawRect(left, top, left + sizePx, top + sizePx, bgPaint)
        for (r in 0 until dim) {
            for (c in 0 until dim) {
                if (matrix[r][c]) {
                    val x = left + (c + quietModules) * cell
                    val y = top + (r + quietModules) * cell
                    canvas.drawRect(x, y, x + cell + 0.35f, y + cell + 0.35f, fgPaint)
                }
            }
        }
    }
}

@Composable
fun QrCodeBox(
    data: String,
    modifier: Modifier = Modifier,
    foregroundColor: Color = Color(0xFF0F172A),
    backgroundColor: Color = Color.White
) {
    val matrix = remember(data) { QrMatrixEncoder.encode(data) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(backgroundColor)
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dim = matrix.size
            if (dim == 0) return@Canvas
            val cellW = size.width / dim.toFloat()
            val cellH = size.height / dim.toFloat()
            for (r in 0 until dim) {
                for (c in 0 until dim) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = foregroundColor,
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW + 0.4f, cellH + 0.4f)
                        )
                    }
                }
            }
        }
    }
}
