package com.example.sudokukids.engine

import kotlin.random.Random

/**
 * 异形数独的“区域 ID 矩阵”(Region Map) 预设模板。
 *
 * 每个模板是 n 行字符串，字符 '0'..'n-1' 表示该格属于第几个不规则宫：
 *  - 6×6：6 个宫，每宫 6 格；9×9：9 个宫，每宫 9 格；
 *  - 每个宫都是“边相邻”连通的块(不允许只有角对角相连)。
 * 模板均已用程序离线校验(格数、连通性、存在合法终盘)；运行时仍会再次校验，不合格的模板自动丢弃。
 *
 * 引擎里所有逻辑——冲突校验、回溯求解、提示引擎、棋盘画线——都只读取这张展平后的 Region Map
 * (region[r * n + c])，不再依赖固定的 br×bc 方块宫。
 */
object RegionTemplates {
    private val RAW_6 = listOf(
        listOf("001111", "000011", "222235", "244335", "244355", "443355"),
        listOf("001111", "000011", "222233", "244335", "244335", "445555"),
        listOf("001111", "000011", "224335", "224335", "244355", "244355"),
        listOf("000331", "200331", "202311", "222311", "445555", "444455"),
        listOf("001111", "000011", "222233", "224333", "444355", "445555")
    )

    private val RAW_9 = listOf(
        listOf("000122222", "000121222", "003111155", "033344155", "333344155", "344444555", "666888888", "666677778", "667777788"),
        listOf("000002222", "001111222", "001114552", "331144552", "333344455", "333444885", "666668885", "667777885", "667777788"),
        listOf("001111112", "000112222", "330012255", "330044255", "334444258", "336444558", "636777558", "666777778", "666788888"),
        listOf("001111222", "000011222", "303411522", "303441552", "303444555", "333444855", "667777858", "666777888", "666677888"),
        listOf("000112222", "000111112", "330112222", "330444455", "330444555", "633448555", "636778588", "666778888", "666777778")
    )

    private fun parse(rows: List<String>): IntArray {
        val n = rows.size
        return IntArray(n * n) { rows[it / n][it % n] - '0' }
    }

    /** 校验：ID 范围正确、每个宫恰好 n 格、且按上下左右(边相邻)连通 */
    fun validate(n: Int, region: IntArray): Boolean {
        if (region.size != n * n) return false
        for (id in 0 until n) {
            val cells = region.indices.filter { region[it] == id }
            if (cells.size != n) return false
            val seen = HashSet<Int>()
            val stack = ArrayList<Int>()
            stack.add(cells[0]); seen.add(cells[0])
            while (stack.isNotEmpty()) {
                val x = stack.removeAt(stack.size - 1)
                val r = x / n
                val c = x % n
                val nb = listOf(
                    if (c + 1 < n) x + 1 else -1, if (c > 0) x - 1 else -1,
                    if (r + 1 < n) x + n else -1, if (r > 0) x - n else -1
                )
                for (y in nb) if (y >= 0 && region[y] == id && seen.add(y)) stack.add(y)
            }
            if (seen.size != n) return false
        }
        return true
    }

    private val six: List<IntArray> by lazy { RAW_6.map { parse(it) }.filter { validate(6, it) } }
    private val nine: List<IntArray> by lazy { RAW_9.map { parse(it) }.filter { validate(9, it) } }

    /** 镜像/转置(共 8 种)：仍然是合法的区域图，只是让同一模板看起来不同 */
    private fun transform(src: IntArray, n: Int, t: Int): IntArray {
        val out = IntArray(n * n)
        for (r in 0 until n) for (c in 0 until n) {
            var rr = r
            var cc = c
            if (t and 1 != 0) cc = n - 1 - cc
            if (t and 2 != 0) rr = n - 1 - rr
            if (t and 4 != 0) { val tmp = rr; rr = cc; cc = tmp }
            out[rr * n + cc] = src[r * n + c]
        }
        return out
    }

    /** 随机抽取一个预设模板(并随机镜像/转置)，返回展平的 Region Map */
    fun pick(n: Int, rnd: Random): IntArray {
        val pool = if (n == 6) six else if (n == 9) nine else emptyList()
        if (pool.isEmpty()) return Sudoku.stdRegions(n, if (n == 9) 3 else 2, 3.coerceAtMost(n))
        return transform(pool[rnd.nextInt(pool.size)], n, rnd.nextInt(8))
    }

    /** 方便查看/调试：展平数组 → 二维矩阵 */
    fun toMatrix(n: Int, region: IntArray): Array<Array<Int>> =
        Array(n) { r -> Array(n) { c -> region[r * n + c] } }
}
