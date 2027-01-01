package com.mooncyer.minielement.data

/**
 * Minimal zero-dependency LZMA1 decoder specialized for MiniElement's packed data asset:
 * header = 4-byte big-endian uncompressed length, followed by raw LZMA1 stream (lc=2, lp=0, pb=0).
 * Decodes directly into the output ByteArray because rawLen < dictionary size (256 KiB).
 */
internal object Lzma1 {
    private const val STATES = 12
    private const val LC = 2
    private const val TOP_MASK = -(1 shl 24)
    private const val INIT_PROB: Short = 1024

    private fun probs(n: Int): ShortArray = ShortArray(n) { INIT_PROB }

    fun decode(input: ByteArray): ByteArray {
        val outLen = ((input[0].toInt() and 0xFF) shl 24) or
            ((input[1].toInt() and 0xFF) shl 16) or
            ((input[2].toInt() and 0xFF) shl 8) or
            (input[3].toInt() and 0xFF)
        val out = ByteArray(outLen)
        val rc = RangeDecoder(input, 4)

        val isMatch = probs(STATES)
        val isRep = probs(STATES)
        val isRepG0 = probs(STATES)
        val isRepG1 = probs(STATES)
        val isRepG2 = probs(STATES)
        val isRep0Long = probs(STATES)
        val litProbs = probs((1 shl LC) * 0x300)
        val posSlot = Array(4) { probs(64) }
        val posDecoders = probs(114)
        val posAlign = probs(16)
        val lenDec = LenDecoder()
        val repLenDec = LenDecoder()

        var state = 0
        var rep0 = 0
        var rep1 = 0
        var rep2 = 0
        var rep3 = 0
        var pos = 0

        while (pos < outLen) {
            if (rc.bit(isMatch, state) == 0) {
                val prev = if (pos == 0) 0 else out[pos - 1].toInt() and 0xFF
                val base = (prev ushr (8 - LC)) * 0x300
                var sym = 1
                if (state < 7) {
                    do {
                        sym = (sym shl 1) or rc.bit(litProbs, base + sym)
                    } while (sym < 0x100)
                } else {
                    var matchByte = out[pos - rep0 - 1].toInt() and 0xFF
                    var offset = 0x100
                    do {
                        matchByte = matchByte shl 1
                        val matchBit = matchByte and offset
                        val bit = rc.bit(litProbs, base + offset + matchBit + sym)
                        sym = (sym shl 1) or bit
                        offset = offset and (((bit shl 8) xor matchBit).inv())
                    } while (sym < 0x100)
                }
                out[pos++] = sym.toByte()
                state = if (state < 4) 0 else if (state < 10) state - 3 else state - 6
            } else {
                val len: Int
                if (rc.bit(isRep, state) != 0) {
                    if (rc.bit(isRepG0, state) == 0) {
                        if (rc.bit(isRep0Long, state) == 0) {
                            state = if (state < 7) 9 else 11
                            out[pos] = out[pos - rep0 - 1]
                            pos++
                            continue
                        }
                    } else {
                        val dist = if (rc.bit(isRepG1, state) == 0) {
                            rep1
                        } else {
                            val d = if (rc.bit(isRepG2, state) == 0) rep2 else {
                                val d3 = rep3; rep3 = rep2; d3
                            }
                            rep2 = rep1
                            d
                        }
                        rep1 = rep0
                        rep0 = dist
                    }
                    len = repLenDec.decode(rc) + 2
                    state = if (state < 7) 8 else 11
                } else {
                    rep3 = rep2
                    rep2 = rep1
                    rep1 = rep0
                    len = lenDec.decode(rc) + 2
                    state = if (state < 7) 7 else 10
                    val lenState = if (len - 2 < 4) len - 2 else 3
                    val slot = rc.tree(posSlot[lenState], 6)
                    if (slot < 4) {
                        rep0 = slot
                    } else {
                        val directBits = (slot shr 1) - 1
                        var dist = (2 or (slot and 1)) shl directBits
                        if (slot < 14) {
                            dist += rc.revTree(posDecoders, dist - slot - 1, directBits)
                        } else {
                            dist += rc.direct(directBits - 4) shl 4
                            dist += rc.revTree(posAlign, 0, 4)
                        }
                        rep0 = dist
                        if (rep0 == -1 || rep0 >= pos) break
                    }
                }
                val srcBase = pos - rep0 - 1
                var i = 0
                while (i < len && pos < outLen) {
                    out[pos++] = out[srcBase + i]
                    i++
                }
            }
        }
        return out
    }

    private class LenDecoder {
        private val choice = probs(2)
        private val low = probs(8)
        private val mid = probs(8)
        private val high = probs(256)

        fun decode(rc: RangeDecoder): Int = when {
            rc.bit(choice, 0) == 0 -> rc.tree(low, 3)
            rc.bit(choice, 1) == 0 -> 8 + rc.tree(mid, 3)
            else -> 16 + rc.tree(high, 8)
        }
    }

    private class RangeDecoder(private val buf: ByteArray, start: Int) {
        private var pos = start
        private var range = -1
        private var code = 0

        init {
            repeat(5) {
                code = (code shl 8) or nextByte()
            }
        }

        private fun nextByte(): Int = if (pos < buf.size) buf[pos++].toInt() and 0xFF else 0

        private fun normalize() {
            if ((range and TOP_MASK) == 0) {
                code = (code shl 8) or nextByte()
                range = range shl 8
            }
        }

        fun bit(table: ShortArray, index: Int): Int {
            normalize()
            val prob = table[index].toInt()
            val bound = (range ushr 11) * prob
            return if ((code xor Int.MIN_VALUE) < (bound xor Int.MIN_VALUE)) {
                range = bound
                table[index] = (prob + ((2048 - prob) ushr 5)).toShort()
                0
            } else {
                range -= bound
                code -= bound
                table[index] = (prob - (prob ushr 5)).toShort()
                1
            }
        }

        fun tree(table: ShortArray, bits: Int): Int {
            var m = 1
            repeat(bits) {
                m = (m shl 1) or bit(table, m)
            }
            return m - (1 shl bits)
        }

        fun revTree(table: ShortArray, offset: Int, bits: Int): Int {
            var m = 1
            var res = 0
            for (i in 0 until bits) {
                val b = bit(table, offset + m)
                m = (m shl 1) or b
                res = res or (b shl i)
            }
            return res
        }

        fun direct(bits: Int): Int {
            var res = 0
            repeat(bits) {
                normalize()
                range = range ushr 1
                code -= range
                val t = 0 - (code ushr 31)
                code += range and t
                res = (res shl 1) or (t + 1)
            }
            return res
        }
    }
}
