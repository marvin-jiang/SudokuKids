package com.example.sudokukids.engine

enum class Tech { FULL_HOUSE, NAKED_SINGLE, HIDDEN_SINGLE, TWO_CHOICE, POINTING, NAKED_PAIR, HIDDEN_PAIR }

/**
 * 一个“讲解画面”。棋盘按它叠加图层：
 *  unit   黄色遮罩：当前讲的行/列/宫
 *  shade  灰色遮罩：被某个数字“挡住”的格子
 *  digit  绿色发光：盘面上所有该数字
 *  marks  橙色圆圈：关键线索格
 *  target 闪烁：结论落点
 *  elims  红色 ×d：可以划掉的候选数
 *  cands  在格子里显示候选数小字
 */
class Stage(
    val text: String,
    val unit: List<Int> = emptyList(),
    val marks: List<Int> = emptyList(),
    val shade: List<Int> = emptyList(),
    val digit: Int = 0,
    val target: Int = -1,
    val elims: List<Pair<Int, Int>> = emptyList(),
    val cands: List<Pair<Int, Int>> = emptyList()
)

/** 一步完整的教学：多个 Stage 依次是 线索来源 → 被排除的区域 → 结论落点 */
class Step(
    val tech: Tech,
    val title: String,
    val target: Int,          // 要填的格子，排除类为 -1
    val digit: Int,
    val elims: List<Pair<Int, Int>>,
    val stages: List<Stage>
)

enum class ShowKind { NONE, ROW, COL, REGION, DIGIT }
class Show(val kind: ShowKind, val idx: Int = 0)

class HintEngine(private val n: Int, private val region: IntArray) {
    private val full = (1 shl n) - 1

    private class U(val name: String, val cells: IntArray)

    private val rows = List(n) { r -> U("第${r + 1}行", IntArray(n) { r * n + it }) }
    private val cols = List(n) { c -> U("第${c + 1}列", IntArray(n) { it * n + c }) }
    private val regs = List(n) { k -> U("第${k + 1}宫", (0 until n * n).filter { region[it] == k }.toIntArray()) }
    private val units = rows + cols + regs
    private val lines = rows + cols

    private fun ntz(x: Int) = Integer.numberOfTrailingZeros(x)

    private fun digitsOf(mask: Int): String =
        (1..n).filter { (mask and (1 shl (it - 1))) != 0 }.joinToString("、")

    /** 数字 d 的“势力范围”：d 所在的行、列、宫里的所有格子 */
    fun shadeOf(v: IntArray, d: Int): List<Int> {
        val s = LinkedHashSet<Int>()
        for (x in v.indices) if (v[x] == d) {
            rows[x / n].cells.forEach { s.add(it) }
            cols[x % n].cells.forEach { s.add(it) }
            regs[region[x]].cells.forEach { s.add(it) }
        }
        return s.toList()
    }

    private fun bestDigit(v: IntArray): Int {
        var best = 1
        var bc = -1
        for (d in 1..n) {
            val c = v.count { it == d }
            if (c > bc) { bc = c; best = d }
        }
        return best
    }

    /** 知识卡片配套的演示图层(认识行/列/宫、数字的势力范围) */
    fun cardStage(show: Show, v: IntArray): Stage? = when (show.kind) {
        ShowKind.NONE -> null
        ShowKind.ROW -> Stage("", unit = rows[show.idx % n].cells.toList())
        ShowKind.COL -> Stage("", unit = cols[show.idx % n].cells.toList())
        ShowKind.REGION -> Stage("", unit = regs[show.idx % n].cells.toList())
        ShowKind.DIGIT -> {
            val d = bestDigit(v)
            Stage("", digit = d, shade = shadeOf(v, d))
        }
    }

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

    /** v：已确认正确的数字(0=空)；elim：教学中已划掉的候选；order：按优先级尝试的技巧 */
    fun find(v: IntArray, elim: IntArray, order: List<Tech>): Step? {
        val c = candidates(v, elim)
        for (t in order) {
            val s = when (t) {
                Tech.FULL_HOUSE -> fullHouse(v)
                Tech.NAKED_SINGLE -> nakedSingle(v, c)
                Tech.HIDDEN_SINGLE -> hiddenSingle(v, c, elim)
                Tech.TWO_CHOICE -> twoChoice(v, c)
                Tech.POINTING -> blocks(v, c)
                Tech.NAKED_PAIR -> nakedPair(c)
                Tech.HIDDEN_PAIR -> hiddenPair(v, c)
            }
            if (s != null) return s
        }
        return null
    }

    // ───────── 只差一格 ─────────
    private fun fullHouse(v: IntArray): Step? {
        for (u in units) {
            val empty = u.cells.filter { v[it] == 0 }
            if (empty.size != 1) continue
            var present = 0
            for (x in u.cells) if (v[x] != 0) present = present or (1 shl (v[x] - 1))
            val missing = full and present.inv()
            if (Integer.bitCount(missing) != 1) continue
            val d = ntz(missing) + 1
            val t = empty[0]
            val cells = u.cells.toList()
            val filled = cells.filter { v[it] != 0 }
            return Step(
                Tech.FULL_HOUSE, "只差一格", t, d, emptyList(), listOf(
                    Stage("先看黄色的${u.name}：一共 $n 个格子，现在只剩 1 个空格啦！", unit = cells),
                    Stage("这一组里已经有：${digitsOf(present)}（圈出来的）。数字 1~$n 里，缺的是哪一个呢？", unit = cells, marks = filled),
                    Stage("缺的是 $d！所以闪烁的空格只能填 $d。", unit = cells, marks = filled, target = t)
                )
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

    // ───────── 唯一余数：盯住一个格子 ─────────
    private fun nakedSingle(v: IntArray, c: IntArray): Step? {
        for (i in c.indices) {
            if (Integer.bitCount(c[i]) != 1) continue
            val d = ntz(c[i]) + 1
            val ps = peers(i)
            val filled = ps.filter { v[it] != 0 }
            var present = 0
            filled.forEach { present = present or (1 shl (v[it] - 1)) }
            return Step(
                Tech.NAKED_SINGLE, "唯一余数", i, d, emptyList(), listOf(
                    Stage("先盯住闪烁的这个空格。问自己：它的行、列、宫（黄色区域）里，已经出现了哪些数字？", unit = ps, target = i),
                    Stage("出现过的数字有：${digitsOf(present)}（圈出来的）。它们都不能再填进这一格了！", unit = ps, marks = filled, target = i),
                    Stage("排除之后，只剩 $d 一个数字可以填。所以这里只能填 $d！", unit = ps, marks = filled, target = i)
                )
            )
        }
        return null
    }

    // ───────── 排除法：数字找位置 ─────────
    private fun hiddenSingle(v: IntArray, c: IntArray, elim: IntArray): Step? {
        for (u in units) {
            for (d in 1..n) {
                val bit = 1 shl (d - 1)
                if (u.cells.any { v[it] == d }) continue
                val pos = u.cells.filter { (c[it] and bit) != 0 }
                if (pos.size != 1) continue
                val cells = u.cells.toList()
                val shade = (shadeOf(v, d) + cells.filter { v[it] == 0 && (elim[it] and bit) != 0 }).distinct()
                return Step(
                    Tech.HIDDEN_SINGLE, "排除法：找数字 $d", pos[0], d, emptyList(), listOf(
                        Stage("今天来找数字 $d。看黄色的${u.name}：这里还没有 $d，它会藏在哪个空格里呢？", unit = cells, digit = d),
                        Stage("绿色的 $d 会“挡住”自己的同行、同列、同宫——灰色的格子都不能再放 $d 了。", unit = cells, digit = d, shade = shade),
                        Stage("黄色区域里，只有闪烁的这一格没有被挡住！所以这里只能填 $d。", unit = cells, digit = d, shade = shade, target = pos[0])
                    )
                )
            }
        }
        return null
    }

    // ───────── 二选一：不猜，查线索 ─────────
    private fun twoChoice(v: IntArray, c: IntArray): Step? {
        for (i in c.indices) {
            if (Integer.bitCount(c[i]) != 2) continue
            val a = ntz(c[i]) + 1
            val b = ntz(c[i] and (c[i] - 1)) + 1
            for ((bad, other) in listOf(a to b, b to a)) {
                val bit = 1 shl (bad - 1)
                for (u in units) {
                    if (u.cells.any { v[it] == bad }) continue
                    val pos = u.cells.filter { (c[it] and bit) != 0 }
                    if (pos.size != 1 || pos[0] == i) continue
                    val j = pos[0]
                    val rel = when {
                        j / n == i / n -> "行"
                        j % n == i % n -> "列"
                        region[j] == region[i] -> "宫"
                        else -> continue
                    }
                    val shade = shadeOf(v, bad)
                    val cands = listOf(i to c[i])
                    return Step(
                        Tech.TWO_CHOICE, "二选一", i, other, emptyList(), listOf(
                            Stage("闪烁的这一格，看上去既能填 $a，也能填 $b——这就是“二选一”。千万别瞎猜，先查线索！", target = i, cands = cands),
                            Stage("我们来检查 $bad：看黄色的${u.name}，$bad 在这里只能放到圈出的那一格，其他格子都被灰色挡住了。", unit = u.cells.toList(), marks = listOf(j), digit = bad, shade = shade, target = i, cands = cands),
                            Stage("圈出的格子已经被 $bad “预定”了，而它和我们的格子在同一${rel}里，同一${rel}不能有两个 $bad。所以 $bad 不属于这一格！", unit = u.cells.toList(), marks = listOf(j), digit = bad, target = i, cands = cands),
                            Stage("二选一只剩 $other 啦！这里填 $other。", marks = listOf(j), target = i, cands = cands)
                        )
                    )
                }
            }
        }
        return null
    }

    // ───────── 区块排除 ─────────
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
            val shade = shadeOf(v, d)
            val elims = el.map { it to d }
            return Step(
                Tech.POINTING, "区块排除：数字 $d", -1, d, elims, listOf(
                    Stage("看黄色的${a.name}里的数字 $d。先把被挡住的灰色格子去掉，$d 还能放在圈出的这几个格子里。", unit = a.cells.toList(), marks = pos, digit = d, shade = shade),
                    Stage("神奇的事情发生了：圈出的格子全都在同一条${b.name}上！不管 $d 最后落在哪一格，它一定在这条线上。", unit = b.cells.toList(), marks = pos, digit = d),
                    Stage("既然 $d 一定在${a.name}和${b.name}交汇的地方，那么${b.name}里“${a.name}以外”的格子，就不可能再有 $d 了——划掉它们（×$d）！", unit = b.cells.toList(), marks = pos, digit = d, elims = elims)
                )
            )
        }
        return null
    }

    // ───────── 显性数对 ─────────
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
                val a = ntz(m) + 1
                val bb = ntz(m and (m - 1)) + 1
                val pairCands = listOf(cs[i] to m, cs[j] to m)
                val cells = u.cells.toList()
                return Step(
                    Tech.NAKED_PAIR, "数对标记", -1, a, el, listOf(
                        Stage("看黄色的${u.name}：圈出的两个格子，每一个都只能填 $a 或 $bb。", unit = cells, marks = listOf(cs[i], cs[j]), cands = pairCands),
                        Stage("两个格子，两个数字，正好一对一：$a 和 $bb 一定会被这两格“用完”。", unit = cells, marks = listOf(cs[i], cs[j]), cands = pairCands),
                        Stage("所以这一组里别的格子，不能再填 $a 和 $bb。把它们划掉！", unit = cells, marks = listOf(cs[i], cs[j]), cands = pairCands, elims = el)
                    )
                )
            }
        }
        return null
    }

    // ───────── 隐性数对 ─────────
    private fun hiddenPair(v: IntArray, c: IntArray): Step? {
        for (u in units) {
            val free = (1..n).filter { d -> u.cells.none { v[it] == d } }
            for (i1 in free.indices) for (i2 in i1 + 1 until free.size) {
                val d1 = free[i1]
                val d2 = free[i2]
                val b1 = 1 shl (d1 - 1)
                val b2 = 1 shl (d2 - 1)
                val p1 = u.cells.filter { (c[it] and b1) != 0 }
                val p2 = u.cells.filter { (c[it] and b2) != 0 }
                if (p1.size != 2 || p1 != p2) continue
                val el = ArrayList<Pair<Int, Int>>()
                for (x in p1) for (dd in 1..n) {
                    if (dd == d1 || dd == d2) continue
                    if ((c[x] and (1 shl (dd - 1))) != 0) el.add(x to dd)
                }
                if (el.isEmpty()) continue
                val cells = u.cells.toList()
                val cc = p1.map { it to c[it] }
                return Step(
                    Tech.HIDDEN_PAIR, "隐藏数对", -1, d1, el, listOf(
                        Stage("看黄色的${u.name}：数字 $d1 和 $d2，在这一组里都只能放进圈出的那两个格子，别的格子都放不了。", unit = cells, marks = p1, cands = cc),
                        Stage("两个数字只有这两个格子可去，这两格就被它们“订下”了，不能再放别的数字。", unit = cells, marks = p1, cands = cc),
                        Stage("所以这两个格子里别的候选数可以划掉！", unit = cells, marks = p1, cands = cc, elims = el)
                    )
                )
            }
        }
        return null
    }
}
