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
        Level(7, "不规则数独", 9, 3, 3, true, 38)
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

/** 讲解卡片：emoji + 标题 + 正文 + 棋盘上的配套演示图层 */
class Card(val emoji: String, val title: String, val body: String, val show: Show = Show(ShowKind.NONE))

/**
 * 数独课堂。每节课的教学流程：
 *  ① 知识卡片(cards)：用大白话讲清概念，棋盘同步演示
 *  ② 看演示：老师带你把第一步的“线索 → 排除 → 落点”完整走一遍
 *  ③ 跟我做(guided 步)：必须按提示操作，一步一步被带着做
 *  ④ 自己练：随时点“提示”，分三档逐步揭示；做完还能“再练一题”
 */
class Lesson(
    val no: Int, val title: String, val goal: String, val cards: List<Card>,
    val n: Int, val br: Int, val bc: Int, val holes: Int,
    val tech: List<Tech>, val guided: Int, val jig: Boolean = false
)

object Lessons {
    private fun show(k: ShowKind, i: Int = 0) = Show(k, i)

    val all = listOf(
        Lesson(
            1, "数独王国", "认识行、列、宫，会用“只差一格”填数。",
            listOf(
                Card("🏝", "欢迎来到数独王国", "数独是一个“填数字”的游戏。这节课的棋盘有 4 行 4 列，一共 16 个小格子，我们要往空格里填上数字 1、2、3、4。"),
                Card("➡️", "认识“行”", "横着的一排叫做“行”。看，黄色的这一排就是第 1 行，它有 4 个格子。", show(ShowKind.ROW, 0)),
                Card("⬇️", "认识“列”", "竖着的一排叫做“列”。黄色的这一排就是第 1 列，也有 4 个格子。", show(ShowKind.COL, 0)),
                Card("🧱", "认识“宫”", "被粗线围起来的一小块叫做“宫”。这里每个宫是 2×2，有 4 个格子。黄色的这一块是第 1 宫。", show(ShowKind.REGION, 0)),
                Card("📜", "数独的规则", "每一行、每一列、每一个宫里，1、2、3、4 都要出现，而且每个数字只能出现 1 次，不能重复！"),
                Card("🔍", "第一个小本领：只差一格", "如果某一行、某一列或某一宫只剩 1 个空格，就看看里面缺哪个数字，把它填进去就行啦！先看我演示一遍。")
            ),
            4, 2, 2, 4, listOf(Tech.FULL_HOUSE), 3
        ),
        Lesson(
            2, "趣味二选一", "遇到“二选一”不乱猜，用线索排除后确定答案。",
            listOf(
                Card("🤔", "什么是“二选一”", "有的格子看起来能填两个数字，比如“2 或 3”，这就是“二选一”。很多小朋友会想：猜一个吧！可是数独只有一个正确答案，猜错了，后面会全乱。"),
                Card("🕵️", "不用猜，要查线索", "秘诀：拿其中一个数字去检查——它是不是已经被同一行、同一列或同一宫里的另一个格子“预定”了？如果是，它就不能填这里，答案就是另一个数字！"),
                Card("🎬", "来看演示", "接下来的演示里，我们会看到：一个数字怎么被“预定”，二选一怎么变成唯一的答案。")
            ),
            4, 2, 2, 8, listOf(Tech.TWO_CHOICE), 2
        ),
        Lesson(
            3, "放眼望全局", "从“数字”出发，在整行、整列、整宫里找唯一的位置。",
            listOf(
                Card("👀", "换个方式找数字", "以前我们盯着一个格子问：“你能填几？”现在换一种：先选一个数字，比如图上的绿色数字，再问：“它还能放在哪里？”", show(ShowKind.DIGIT)),
                Card("🟢", "数字的“势力范围”", "绿色的格子是同一个数字。它会管住自己的同一行、同一列、同一宫——这些灰色的地方，都不能再放这个数字了。", show(ShowKind.DIGIT)),
                Card("⭐", "看谁没被盖住", "找一个还没有这个数字的行、列或宫，数一数没被灰色盖住的空格。如果只剩 1 个，就是它啦！", show(ShowKind.DIGIT))
            ),
            4, 2, 2, 9, listOf(Tech.HIDDEN_SINGLE), 2
        ),
        Lesson(
            4, "超级排除法", "选数字、画排除线，把不可能的格子划掉，只剩一个就填。",
            listOf(
                Card("🎯", "排除法：把不可能的划掉", "9×9 的棋盘变大了，但方法没变：选一个数字，用它的“势力范围”把不可能的格子一个个排除，最后只剩一个格子，就是答案！", show(ShowKind.DIGIT)),
                Card("📏", "像扫描线一样检查", "看黄色的这一行：已经填好的数字会用它们的列和宫，挡住这一行里的一些格子。我们可以一个数字一个数字地检查，就像用扫描线扫过去。", show(ShowKind.ROW, 4)),
                Card("📝", "三步口诀", "① 选一个数字；② 画出它的灰色排除线；③ 在一行（一列、一宫）里只剩一个白格，就填它！")
            ),
            9, 3, 3, 28, listOf(Tech.HIDDEN_SINGLE), 2
        ),
        Lesson(
            5, "排除法进阶", "行、列、宫的线索一起用，层层缩小范围。",
            listOf(
                Card("🤝", "行、列、宫一起上", "有时候一条线上还剩两个可能的位置。别着急，看看这两个位置所在的列和宫，有没有别的相同数字把其中一个挡住。", show(ShowKind.DIGIT)),
                Card("🧭", "固定观察顺序", "建议顺序：① 先看宫里能不能确定；② 再看行；③ 最后看列。每次都从一个数字出发，不要东看一眼西看一眼。", show(ShowKind.REGION, 4))
            ),
            9, 3, 3, 38, listOf(Tech.HIDDEN_SINGLE), 1
        ),
        Lesson(
            6, "六宫行列排除基础", "在 6×6 里用“选数字→画线→只剩一格”完成排除。",
            listOf(
                Card("6️⃣", "认识六宫数独", "六宫数独是 6×6 的棋盘，要填数字 1~6。黄色的是一个宫，它有 6 个格子（2 行 3 列）。规则不变：每行、每列、每宫里 1~6 各出现一次。", show(ShowKind.REGION, 0)),
                Card("✏️", "六宫排除三步走", "① 选一个数字；② 把它所在的行、列画上灰线；③ 看一行（或一列）还剩几个白格——只剩一个就填！", show(ShowKind.DIGIT))
            ),
            6, 2, 3, 14, listOf(Tech.HIDDEN_SINGLE), 2
        ),
        Lesson(
            7, "六宫行列排除进阶", "把行、列、宫的线索联合起来，找出唯一落点。",
            listOf(
                Card("🧩", "三方联动", "这一课已知数字更少。一个数字在一行里可能有两个位置：一个被它的列挡住，另一个被它的宫挡住……要把行、列、宫的线索合起来看。", show(ShowKind.DIGIT)),
                Card("🌉", "宫是桥梁", "如果行和列不够用，就先看“宫”里这个数字更可能在哪里，再回到行和列去检查。", show(ShowKind.REGION, 1))
            ),
            6, 3, 2, 20, listOf(Tech.HIDDEN_SINGLE), 1
        ),
        Lesson(
            8, "唯一余数法", "盯住一个格子，看行、列、宫缺哪个数字。",
            listOf(
                Card("🔭", "换个角度：盯住一个格子", "之前我们是“数字找格子”，现在反过来：盯住一个空格，问：1~9 里，哪些数字已经在它的行、列、宫里出现过了？"),
                Card("☝️", "只缺一个，就是它", "如果 9 个数字里，8 个都出现过了，这个格子就只能填剩下的那 1 个！这叫“唯一余数法”。"),
                Card("💡", "小技巧", "先找“关系网”最密的格子：同一行、同一列、同一宫里已知数字都很多的格子，最容易用这个方法。")
            ),
            9, 3, 3, 34, listOf(Tech.NAKED_SINGLE), 2
        ),
        Lesson(
            9, "六宫区块排除法", "用“宫里的区块”去划掉行或列里的不可能。",
            listOf(
                Card("🧱", "区块是什么", "有时候，一个数字在宫里还不能确定具体位置，但它所有可能的位置，都排在同一行（或同一列）上。这几个位置连在一起，就叫“区块”。", show(ShowKind.REGION, 0)),
                Card("✨", "区块的魔法", "既然这个数字一定落在这条线上的这个宫里，那么这条线上其他宫的格子，就不用再考虑它了——可以划掉！"),
                Card("✂️", "划掉不是填数", "区块排除不一定能马上填数，它是帮我们“删掉不可能”，为下一步创造机会。")
            ),
            6, 3, 2, 20, listOf(Tech.POINTING), 2
        ),
        Lesson(
            10, "九宫区块排除法", "在 9×9 里找到区块，划掉候选，为下一步铺路。",
            listOf(
                Card("👣", "找“共同的足迹”", "在一个宫里，一个数字最后只剩 2~3 个可能的位置。如果它们恰好排成一行（或一列），区块就成立啦。", show(ShowKind.REGION, 4)),
                Card("🛤", "删候选，铺路", "把线上其他格子的这个数字划掉后，常常有的格子会变成“只剩一个可能”，下一步就能填数了。")
            ),
            9, 3, 3, 46, listOf(Tech.POINTING), 1
        ),
        Lesson(
            11, "数对标记法", "发现“两格锁两数”，划掉同组里其他候选。",
            listOf(
                Card("👯", "两个格子，两个数字", "有时在一行（列、宫）里，有两个格子都只能填同样的两个数字，比如都只能填“3 或 7”。这就叫“数对”。"),
                Card("🔒", "一对一，锁定！", "两个格子、两个数字，正好一对一：3 和 7 一定在这两格里。所以这一组其他格子，都不能再填 3 和 7。"),
                Card("🌱", "拓展：隐藏数对", "还有反过来的情况：两个数字只能放在同样的两个格子里。那这两个格子就只属于它们，格子里别的候选数可以划掉。")
            ),
            9, 3, 3, 50, listOf(Tech.NAKED_PAIR, Tech.HIDDEN_PAIR), 1
        ),
        Lesson(
            12, "数独综合大比拼", "综合运用所有方法，独立完成完整的九宫题目。",
            listOf(
                Card("🏆", "毕业大考", "把学过的方法都用上：只差一格 → 排除法 → 唯一余数 → 区块 → 数对。卡住的时候，换一个数字或换一个格子再看看。"),
                Card("🗺", "推荐解题顺序", "① 先找“只差一格”的行列宫；② 选数字扫描排除；③ 找候选数最少的格子；④ 实在没有进展，再找区块和数对。")
            ),
            9, 3, 3, 44, listOf(Tech.HIDDEN_SINGLE), 1
        )
    )

    /**
     * round=0：固定种子的教学盘面(每次打开一样)，并保证起始盘面能演示该节技巧。
     * round>=1：随机的“再练一题”，同样保证能用到本节技巧。
     */
    fun puzzleFor(l: Lesson, round: Int): Puzzle {
        var last: Puzzle? = null
        val base = if (round == 0) 1000L * l.no else System.nanoTime()
        for (attempt in 0 until 250) {
            val p = Sudoku.generate(l.n, l.br, l.bc, l.jig, l.holes, Random(base + attempt))
            last = p
            val s = HintEngine(p.n, p.region).find(p.givens, IntArray(p.n * p.n), l.tech)
            if (s != null) return p
        }
        return last!!
    }
}
