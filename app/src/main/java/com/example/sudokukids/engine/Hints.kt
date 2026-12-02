package com.example.sudokukids.engine

enum class Tech { FULL_HOUSE, NAKED_SINGLE, HIDDEN_SINGLE, POINTING, NAKED_PAIR }

/**
 * 一步教学提示。
 * unit：需要用半透明遮罩圈出的格子；marks：用圆圈标出的关键格子；
 * target：要填入的格子(排除类提示为 -1)；elims：可以划掉的候选数(格子, 数字)。
 */
class Step(
    val tech: Tech,
    val unit: List<Int>,
    val marks: List<Int>,
    val target: Int,
    val digit: Int,
    val text: String,
    val elims: List<Pair<Int, Int>>
)

class HintEngine(private val n: Int, private val region: IntArray) {
    private val full = (1 shl n) - 1

    private class U(val name: String, val cells: IntArray, val line: Boolean)

    private val rows = List(n) { r -> U("第${r + 1}行", IntArray(n) { r * n + it }, true) }
    private val cols = List(n) { c -> U("第${c + 1}列", IntArray(n) { it * n + c }, true) }
    private val regs = List(n) { k -> U("第${k + 1}宫", (0 until n * n).filter { region[it] == k }.toIntArray(), false) }
    private val units = rows + cols + regs
    private val lines = rows + cols

    fun candidates(v: IntArray, elim: IntArray): IntArray {
        val rm = IntArray(n)
        val cm = IntArray(n)
        val gm = IntArray(n)
        for (i in v.indices) if (v[i] != 0) {
            val b = 1 shl (v[i] - 1)
            rm[i / n] = rm[i / n] or b
            cm[i % n] = cm[i % n] or b
            gm[region[i]] = gm[region[i]] or b
        }
        return IntArray(n * n) { i ->
            if (v[i] != 0) 0
            else full and (rm[i / n] or cm[i % n] or gm[region[i]]).inv() and elim[i].inv()
        }
    }

    /** v：当前已确认正确的数字(0=空)；elim：教学中已划掉的候选；order：按优先级尝试的技巧 */
    fun find(v: IntArray, elim: IntArray, order: List<Tech>): Step? {
        val c = candidates(v, elim)
        for (t in order) {
            val s = when (t) {
                Tech.FULL_HOUSE -> fullHouse(v)
                Tech.NAKED_SINGLE -> nakedSingle(v, c)
                Tech.HIDDEN_SINGLE -> hiddenSingle(v, c)
                Tech.POINTING -> blocks(v, c)
                Tech.NAKED_PAIR -> nakedPair(c)
            }
            if (s != null) return s
        }
        return null
    }

    private fun fullHouse(v: IntArray): Step? {
        for (u in units) {
            val empty = u.cells.filter { v[it] == 0 }
            if (empty.size != 1) continue
            var present = 0
            for (x in u.cells) if (v[x] != 0) present = present or (1 shl (v[x] - 1))
            val missing = full and present.inv()
            if (Integer.bitCount(missing) != 1) continue
            val d = Integer.numberOfTrailingZeros(missing) + 1
            return Step(
                Tech.FULL_HOUSE, u.cells.toList(), emptyList(), empty[0], d,
                "${u.name}只剩一个空格啦！这一组里缺少的数字是 $d，所以这里只能填 $d。", emptyList()
            )
        }
        return null
    }

    private fun peers(i: Int): List<Int> {
        val set = LinkedHashSet<Int>()
        rows[i / n].cells.forEach { set.add(it) }
        cols[i % n].cells.forEach { set.add(it) }
        regs[region[i]].cells.forEach { set.add(it) }
        return set.toList()
    }

    private fun nakedSingle(v: IntArray, c: IntArray): Step? {
        for (i in c.indices) {
            if (Integer.bitCount(c[i]) != 1) continue
            val d = Integer.numberOfTrailingZeros(c[i]) + 1
            val ps = peers(i)
            return Step(
                Tech.NAKED_SINGLE, ps, ps.filter { v[it] != 0 }, i, d,
                "这一格所在的行、列、宫里已经出现了其他所有数字（圈出的格子），只剩 $d 可以填，这里只能填 $d。",
                emptyList()
            )
        }
        return null
    }

    private fun hiddenSingle(v: IntArray, c: IntArray): Step? {
        for (u in units) {
            for (d in 1..n) {
                val bit = 1 shl (d - 1)
                if (u.cells.any { v[it] == d }) continue
                val pos = u.cells.filter { (c[it] and bit) != 0 }
                if (pos.size != 1) continue
                val marks = (0 until n * n).filter { v[it] == d }
                return Step(
                    Tech.HIDDEN_SINGLE, u.cells.toList(), marks, pos[0], d,
                    "看${u.name}：数字 $d 被圈出的 $d 挡住了其他空格（同行、同列、同宫都不能再放），只有这一格能放，这里只能填 $d。",
                    emptyList()
                )
            }
        }
        return null
    }

    private fun blocks(v: IntArray, c: IntArray): Step? {
        for (a in regs) for (b in lines) checkBlock(a, b, v, c)?.let { return it }
        for (a in lines) for (b in regs) checkBlock(a, b, v, c)?.let { return it }
        return null
    }

    private fun checkBlock(a: U, b: U, v: IntArray, c: IntArray): Step? {
        val bs = b.cells.toSet()
        val aset = a.cells.toSet()
        for (d in 1..n) {
            val bit = 1 shl (d - 1)
            if (a.cells.any { v[it] == d }) continue
            val pos = a.cells.filter { (c[it] and bit) != 0 }
            if (pos.size < 2 || !pos.all { it in bs }) continue
            val el = b.cells.filter { it !in aset && (c[it] and bit) != 0 }
            if (el.isEmpty()) continue
            return Step(
                Tech.POINTING, a.cells.toList() + b.cells.toList(), pos, -1, d,
                "区块排除：${a.name}里的数字 $d 只可能出现在圈出的格子里，而它们都在${b.name}。" +
                    "所以${b.name}里${a.name}以外的格子都不能再填 $d（已标出 ×$d）。",
                el.map { it to d }
            )
        }
        return null
    }

    private fun nakedPair(c: IntArray): Step? {
        for (u in units) {
            val cs = u.cells.filter { Integer.bitCount(c[it]) == 2 }
            for (i in cs.indices) for (j in i + 1 until cs.size) {
                if (c[cs[i]] != c[cs[j]]) continue
                val m = c[cs[i]]
                val el = ArrayList<Pair<Int, Int>>()
                for (x in u.cells) {
                    if (x == cs[i] || x == cs[j]) continue
                    for (d in 1..n) {
                        val bit = 1 shl (d - 1)
                        if ((m and bit) != 0 && (c[x] and bit) != 0) el.add(x to d)
                    }
                }
                if (el.isEmpty()) continue
                val a = Integer.numberOfTrailingZeros(m) + 1
                val bb = Integer.numberOfTrailingZeros(m and (m - 1)) + 1
                return Step(
                    Tech.NAKED_PAIR, u.cells.toList(), listOf(cs[i], cs[j]), -1, a,
                    "数对标记：${u.name}里圈出的两格都只能填 $a 或 $bb。它们俩一定占用这两个数字，" +
                        "所以${u.name}其他格子不能再填 $a、$bb（已标出）。",
                    el
                )
            }
        }
        return null
    }
}
