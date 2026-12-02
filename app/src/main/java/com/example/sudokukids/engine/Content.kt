package com.example.sudokukids.engine

import kotlin.random.Random

/** 海岛关卡 */
class Level(
    val id: Int, val name: String, val n: Int, val br: Int, val bc: Int,
    val jig: Boolean, val holes: Int
)

object Levels {
    const val CONTEST_ID = 8
    val all = listOf(
        Level(0, "四宫入门", 4, 2, 2, false, 6),
        Level(1, "四宫进阶", 4, 2, 2, false, 9),
        Level(2, "六宫入门", 6, 2, 3, false, 14),
        Level(3, "六宫进阶", 6, 3, 2, false, 20),
        Level(4, "九宫入门", 9, 3, 3, false, 30),
        Level(5, "九宫基础", 9, 3, 3, false, 40),
        Level(6, "九宫进阶", 9, 3, 3, false, 50),
        Level(7, "不规则数独", 6, 2, 3, true, 16)
    )
    const val CONTEST_NAME = "比赛模拟"
}

/** 比赛 5 道固定题型 */
class ContestQ(val n: Int, val br: Int, val bc: Int, val jig: Boolean, val holes: Int, val label: String)

val ContestQuestions = listOf(
    ContestQ(4, 2, 2, false, 8, "4×4 标准数独（2×2 宫）"),
    ContestQ(6, 2, 3, false, 16, "6×6 标准数独（2行3列宫）"),
    ContestQ(6, 3, 2, false, 16, "6×6 标准数独（3行2列宫）"),
    ContestQ(6, 2, 3, true, 16, "6×6 异形数独（不规则宫）"),
    ContestQ(9, 3, 3, false, 38, "9×9 标准数独（3×3 宫）")
)

/** 数独课堂：每节课使用固定种子生成的预设盘面，并保证起始盘面能演示该节课的技巧。 */
class Lesson(
    val no: Int, val title: String, val intro: String,
    val n: Int, val br: Int, val bc: Int, val holes: Int,
    val tech: List<Tech>, val forceFirst: Boolean, val jig: Boolean = false
)

object Lessons {
    val all = listOf(
        Lesson(1, "数独王国", "数独王国的规则：每一行、每一列、每个宫里，数字都不能重复，要把 1~4 填满。先试试：只差一格的行、列、宫，缺哪个就填哪个！", 4, 2, 2, 4, listOf(Tech.FULL_HOUSE), true),
        Lesson(2, "趣味二选一", "有些格子只剩两个数字可选。看看它所在的行、列、宫里已经有哪些数，排除一个，答案就出来啦！", 4, 2, 2, 7, listOf(Tech.NAKED_SINGLE), true),
        Lesson(3, "放眼望全局", "不要只盯着一个格子，要看整行、整列或整个宫：某个数字只有一个位置能放，那就是它！", 4, 2, 2, 9, listOf(Tech.HIDDEN_SINGLE), false),
        Lesson(4, "超级排除法", "用已经填好的数字去“挡”别的格子：有这个数字的行和列，其他格子就不能再填它。", 9, 3, 3, 28, listOf(Tech.HIDDEN_SINGLE), true),
        Lesson(5, "排除法进阶", "多个相同数字的行、列一起排除，范围越缩越小，答案就藏在最后留下的那一格。", 9, 3, 3, 38, listOf(Tech.HIDDEN_SINGLE), false),
        Lesson(6, "六宫行列排除基础", "在 6×6 的盘面里，沿着行和列排除：有某个数字的行和列，都不能再放这个数字。", 6, 2, 3, 14, listOf(Tech.HIDDEN_SINGLE), true),
        Lesson(7, "六宫行列排除进阶", "提示数字更少了，要同时观察行、列、宫的排除结果。", 6, 3, 2, 20, listOf(Tech.HIDDEN_SINGLE), false),
        Lesson(8, "唯一余数法", "盯住一个格子，看它所在的行、列、宫已经出现了哪些数字，剩下的唯一数字就是答案。", 9, 3, 3, 34, listOf(Tech.NAKED_SINGLE), true),
        Lesson(9, "六宫区块排除法", "如果一个宫里的某个数字只能出现在同一行（或同一列），这一行里其他宫的格子就要排除它。", 6, 3, 2, 20, listOf(Tech.POINTING), true),
        Lesson(10, "九宫区块排除法", "九宫里同样可以用区块排除：先找出只能在一条线上的数字，再把这条线上别处的它划掉。", 9, 3, 3, 46, listOf(Tech.POINTING), true),
        Lesson(11, "数对标记法", "同一组里有两格只能填同样的两个数字（数对），这两个数字就不能出现在这一组的其他格子里。", 9, 3, 3, 50, listOf(Tech.NAKED_PAIR), true),
        Lesson(12, "数独综合大比拼", "综合运用前面学过的所有方法，挑战完整的九宫题目！", 9, 3, 3, 44, listOf(Tech.HIDDEN_SINGLE), false)
    )

    /** 同一节课每次得到同一盘面(固定种子)；并要求该节课的技巧在起始盘面上有用武之地。 */
    fun puzzleFor(l: Lesson): Puzzle {
        var last: Puzzle? = null
        for (attempt in 0 until 250) {
            val p = Sudoku.generate(l.n, l.br, l.bc, l.jig, l.holes, Random(1000L * l.no + attempt))
            last = p
            val s = HintEngine(p.n, p.region).find(p.givens, IntArray(p.n * p.n), l.tech)
            if (s != null) return p
        }
        return last!!
    }
}
