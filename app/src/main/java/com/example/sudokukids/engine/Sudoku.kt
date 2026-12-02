package com.example.sudokukids.engine

import kotlin.random.Random

/** n×n 题目。region[i] 为第 i 格所属宫编号(0..n-1)，标准宫与异形宫统一用这张表表示。 */
class Puzzle(val n: Int, val region: IntArray, val givens: IntArray, val solution: IntArray)

object Sudoku {
    private val DIRS = listOf(0 to 1, 1 to 0, 0 to -1, -1 to 0)

    /** 标准宫：br 行 × bc 列 */
    fun stdRegions(n: Int, br: Int, bc: Int): IntArray =
        IntArray(n * n) { i -> (i / n / br) * (n / bc) + (i % n) / bc }

    private fun connected(reg: IntArray, n: Int, id: Int): Boolean {
        var start = -1
        var total = 0
        for (i in reg.indices) if (reg[i] == id) {
            total++
            if (start < 0) start = i
        }
        if (start < 0) return false
        val seen = BooleanArray(reg.size)
        val stack = ArrayList<Int>()
        stack.add(start)
        seen[start] = true
        var cnt = 0
        while (stack.isNotEmpty()) {
            val x = stack.removeAt(stack.size - 1)
            cnt++
            val r = x / n
            val c = x % n
            for ((dr, dc) in DIRS) {
                val rr = r + dr
                val cc = c + dc
                if (rr < 0 || rr >= n || cc < 0 || cc >= n) continue
                val y = rr * n + cc
                if (!seen[y] && reg[y] == id) {
                    seen[y] = true
                    stack.add(y)
                }
            }
        }
        return cnt == total
    }

    /**
     * 异形宫生成：从标准宫出发，反复交换相邻且属于不同宫的两格，
     * 仅当交换后两个宫仍保持连通时接受。每个宫始终正好 n 格。
     */
    fun jigsaw(n: Int, br: Int, bc: Int, rnd: Random): IntArray {
        val reg = stdRegions(n, br, bc)
        var swaps = 0
        var tries = 0
        while (swaps < n * n * 3 && tries < n * n * 80) {
            tries++
            val a = rnd.nextInt(n * n)
            val (dr, dc) = DIRS[rnd.nextInt(4)]
            val rr = a / n + dr
            val cc = a % n + dc
            if (rr < 0 || rr >= n || cc < 0 || cc >= n) continue
            val b = rr * n + cc
            if (reg[a] == reg[b]) continue
            val ra = reg[a]
            val rb = reg[b]
            reg[a] = rb
            reg[b] = ra
            if (connected(reg, n, ra) && connected(reg, n, rb)) swaps++
            else {
                reg[a] = ra
                reg[b] = rb
            }
        }
        return reg
    }

    /** 位掩码回溯求解器(MRV 启发)。可数解(最多 limit 个)，也可随机填满空盘。 */
    class Solver(private val n: Int, private val region: IntArray, private val rnd: Random? = null) {
        private val full = (1 shl n) - 1
        private val g = IntArray(n * n)
        private val rowM = IntArray(n)
        private val colM = IntArray(n)
        private val regM = IntArray(n)
        private var limit = 1
        private var found = 0
        private var sol: IntArray? = null

        fun solution(): IntArray? = sol

        fun run(start: IntArray, limit: Int): Int {
            g.fill(0); rowM.fill(0); colM.fill(0); regM.fill(0)
            this.limit = limit
            found = 0
            sol = null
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
                if (found >= limit) return
            }
        }
    }

    /** 生成唯一解题目。holes 为目标挖空数，无法再挖(会失去唯一性)时提前停止。 */
    fun generate(n: Int, br: Int, bc: Int, jig: Boolean, holes: Int, rnd: Random): Puzzle {
        while (true) {
            val region = if (jig) jigsaw(n, br, bc, rnd) else stdRegions(n, br, bc)
            val filler = Solver(n, region, rnd)
            if (filler.run(IntArray(n * n), 1) == 0) continue // 个别异形宫无解则重来
            val sol = filler.solution()!!
            val puz = sol.copyOf()
            val checker = Solver(n, region, null)
            var removed = 0
            for (i in (0 until n * n).shuffled(rnd)) {
                if (removed >= holes) break
                val keep = puz[i]
                puz[i] = 0
                if (checker.run(puz, 2) == 1) removed++ else puz[i] = keep
            }
            return Puzzle(n, region, puz, sol)
        }
    }
}
