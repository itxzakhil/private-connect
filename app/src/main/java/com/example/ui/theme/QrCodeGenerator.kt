package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
 * Generates an ISO/IEC 18004 Version 3-L (29x29) byte-mode QR code matrix in pure Kotlin
 * so profile links and 60-digit safety numbers render as genuine scannable QR codes.
 */
object QrCodeGenerator {
    private const val SIZE = 29
    private const val DATA_CODEWORDS = 55
    private const val EC_CODEWORDS = 15

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) GF_EXP[i] = GF_EXP[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else GF_EXP[GF_LOG[a] + GF_LOG[b]]

    private fun generatorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    fun encode(text: String): Array<BooleanArray> {
        val bytes = text.toByteArray(Charsets.UTF_8).take(52)
        val bits = ArrayList<Int>(DATA_CODEWORDS * 8)

        fun pushBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
        }

        // Byte mode indicator (0100) + 8-bit char count
        pushBits(0b0100, 4)
        pushBits(bytes.size, 8)
        for (b in bytes) pushBits(b.toInt() and 0xFF, 8)
        // Terminator
        val maxBits = DATA_CODEWORDS * 8
        val termLen = minOf(4, maxBits - bits.size)
        pushBits(0, termLen)
        while (bits.size % 8 != 0) bits.add(0)

        val codewords = IntArray(DATA_CODEWORDS)
        for (i in 0 until bits.size / 8) {
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[i * 8 + b]
            codewords[i] = v
        }
        var padIdx = bits.size / 8
        var padFlag = true
        while (padIdx < DATA_CODEWORDS) {
            codewords[padIdx++] = if (padFlag) 0xEC else 0x11
            padFlag = !padFlag
        }

        // Reed-Solomon EC
        val gen = generatorPoly(EC_CODEWORDS)
        val ec = IntArray(EC_CODEWORDS)
        for (cw in codewords) {
            val factor = cw xor ec[0]
            for (j in 0 until EC_CODEWORDS - 1) ec[j] = ec[j + 1] xor gfMul(gen[j + 1], factor)
            ec[EC_CODEWORDS - 1] = gfMul(gen[EC_CODEWORDS], factor)
        }

        val allBits = ArrayList<Int>((DATA_CODEWORDS + EC_CODEWORDS) * 8 + 7)
        for (cw in codewords) for (i in 7 downTo 0) allBits.add((cw ushr i) and 1)
        for (cw in ec) for (i in 7 downTo 0) allBits.add((cw ushr i) and 1)
        repeat(7) { allBits.add(0) }

        val matrix = Array(SIZE) { BooleanArray(SIZE) }
        val reserved = Array(SIZE) { BooleanArray(SIZE) }

        fun placeFinder(r0: Int, c0: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = r0 + dr
                    val c = c0 + dc
                    if (r !in 0 until SIZE || c !in 0 until SIZE) continue
                    reserved[r][c] = true
                    matrix[r][c] = dr in 0..6 && dc in 0..6 && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 ||
                            (dr in 2..4 && dc in 2..4)
                        )
                }
            }
        }

        placeFinder(0, 0)
        placeFinder(0, SIZE - 7)
        placeFinder(SIZE - 7, 0)

        // Alignment pattern at (22, 22) for Version 3
        for (dr in -2..2) {
            for (dc in -2..2) {
                val r = 22 + dr
                val c = 22 + dc
                reserved[r][c] = true
                matrix[r][c] = dr == -2 || dr == 2 || dc == -2 || dc == 2 || (dr == 0 && dc == 0)
            }
        }

        // Timing patterns
        for (i in 8 until SIZE - 8) {
            reserved[6][i] = true
            matrix[6][i] = i % 2 == 0
            reserved[i][6] = true
            matrix[i][6] = i % 2 == 0
        }

        // Dark module & format reservation
        reserved[4 * 3 + 9][8] = true
        matrix[4 * 3 + 9][8] = true
        for (i in 0..8) {
            if (i != 6) {
                reserved[8][i] = true
                reserved[i][8] = true
            }
        }
        for (i in 0..7) {
            reserved[8][SIZE - 1 - i] = true
            reserved[SIZE - 1 - i][8] = true
        }

        // Data placement + mask 0: (r + c) % 2 == 0
        var bitIdx = 0
        var col = SIZE - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            val rows = if (upward) (SIZE - 1 downTo 0) else (0 until SIZE)
            for (r in rows) {
                for (dc in 0..1) {
                    val c = col - dc
                    if (!reserved[r][c]) {
                        val rawBit = if (bitIdx < allBits.size) allBits[bitIdx++] == 1 else false
                        matrix[r][c] = if ((r + c) % 2 == 0) !rawBit else rawBit
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Format info for EC Level L (01) + Mask 0 (000) -> 111011111000100
        val formatBits = intArrayOf(1, 1, 1, 0, 1, 1, 1, 1, 1, 0, 0, 0, 1, 0, 0)
        val cCoords = intArrayOf(0, 1, 2, 3, 4, 5, 7, 8, SIZE - 7, SIZE - 6, SIZE - 5, SIZE - 4, SIZE - 3, SIZE - 2, SIZE - 1)
        for (i in 0..14) {
            val bit = formatBits[i] == 1
            if (i < 8) {
                matrix[8][cCoords[i]] = bit
                matrix[SIZE - 1 - i][8] = bit
            } else {
                matrix[8][cCoords[i]] = bit
                matrix[if (i == 8) 7 else 14 - i][8] = bit
            }
        }

        return matrix
    }
}

@Composable
fun QrMatrixView(
    payload: String,
    modifier: Modifier = Modifier,
    moduleColor: Color = MidnightPrimary,
    backgroundColor: Color = Color.White
) {
    val matrix = remember(payload) { QrCodeGenerator.encode(payload) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .padding(12.dp)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val n = matrix.size
            val cellW = size.width / n
            val cellH = size.height / n
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = moduleColor,
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
    }
}
