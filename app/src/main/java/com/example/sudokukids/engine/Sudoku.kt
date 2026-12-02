package com.example.sudokukids.engine

import kotlin.random.Random

/** n×n 题目。region[r*n+c] 为该格所属宫的编号(0..n-1)——即“区域 ID 矩阵”展平；标准宫与异形宫统一用它表示。 */
class Puzzle(val n: Int, val region: IntArray, val givens: IntArray, val solution: IntArray)

object Sudoku {
    /** 标准宫：br 行 × bc 列，生成对应的区域 ID 矩阵 */
    fun stdRegions(n: Int, br: Int, bc: Int): IntArray =
        IntArray(n * n) { i -> (i / n / br) * (n / bc) + (i % n) / bc }

    /**
     * 位掩码回溯求解器(MRV：每次选候选数最少的格子)。
     * 行/列/宫的“已用数字”掩码按 region 表索引，所以对异形宫完全通用。
     * maxNodes 防止极端情况下卡死：超限则 aborted=true。
     */
    class Solver(
        private val n: Int,
        private val region: IntArray,
        private val rnd: Random? = null,
        private val maxNodes: Int = Int.MAX_VALUE
    ) {
        private val full = (1 shl n) - 1
        private val g = IntArray(n * n)
        private val rowM = IntArray(n)
        private val colM = IntArray(n)
        private val regM = IntArray(n)
        private var limit = 1
        private var found = 0
        private var nodes = 0
        private var sol: IntArray? = null
        var aborted = false
            private set

        fun solution(): IntArray? = sol

        fun run(start: IntArray, limit: Int): Int {
            g.fill(0); rowM.fill(0); colM.fill(0); regM.fill(0)
            this.limit = limit
            found = 0; nodes = 0; aborted = false; sol = null
            for (i in start.indices) if (start[i] != 0) place(i, start[i])
            rec()
            return found
        }

        private fun place(i: Int, v: Int) {
            val b = 1 shl (v - 1)
            g[i] = v
            rowM[i / n] = rowM[i / n] or b
            colM[i % n] = colM[i % n] or b
            regM[region[i]] = regM[region[i]] or b
        }

        private fun unplace(i: Int, v: Int) {
            val b = (1 shl (v - 1)).inv()
            g[i] = 0
            rowM[i / n] = rowM[i / n] and b
            colM[i % n] = colM[i % n] and b
            regM[region[i]] = regM[region[i]] and b
        }

        private fun rec() {
            if (++nodes > maxNodes) { aborted = true; return }
            var best = -1
            var bc = 99
            var bm = 0
            for (i in g.indices) {
                if (g[i] != 0) continue
                val used = rowM[i / n] or colM[i % n] or regM[region[i]]
                val m = full and used.inv()
                val c = Integer.bitCount(m)
                if (c < bc) {
                    bc = c; best = i; bm = m
                    if (c <= 1) break
                }
            }
            if (best < 0) {
                found++
                if (sol == null) sol = g.copyOf()
                return
            }
            if (bc == 0) return
            var vals = (1..n).filter { (bm and (1 shl (it - 1))) != 0 }
            if (rnd != null) vals = vals.shuffled(rnd)
            for (v in vals) {
                place(best, v)
                rec()
                unplace(best, v)
                if (found >= limit || aborted) return
            }
        }
    }

    /**
     * 生成唯一解题目：
     *  1) 取区域 ID 矩阵：标准盘面按 br×bc 计算；异形盘面从预设模板中随机抽取；
     *  2) 在该 Region Map 上用随机回溯填满终盘(等价于数字的随机置换)；
     *  3) 随机顺序“挖洞”，每挖一格都校验仍然唯一解。holes 是目标挖空数。
     */
    fun generate(n: Int, br: Int, bc: Int, jig: Boolean, holes: Int, rnd: Random): Puzzle {
        while (true) {
            val region = if (jig) RegionTemplates.pick(n, rnd) else stdRegions(n, br, bc)
            val filler = Solver(n, region, rnd, 200_000)
            if (filler.run(IntArray(n * n), 1) == 0) continue
            val sol = filler.solution() ?: continue
            val puz = sol.copyOf()
            val checker = Solver(n, region, null, 300_000)
            var removed = 0
            for (i in (0 until n * n).shuffled(rnd)) {
                if (removed >= holes) break
                val keep = puz[i]
                puz[i] = 0
                val cnt = checker.run(puz, 2)
                if (cnt == 1 && !checker.aborted) removed++ else puz[i] = keep
            }
            return Puzzle(n, region, puz, sol)
        }
    }
}
