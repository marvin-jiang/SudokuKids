package com.example.sudokukids.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sudokukids.engine.HintEngine
import com.example.sudokukids.engine.Lesson
import com.example.sudokukids.engine.Lessons
import com.example.sudokukids.engine.Puzzle
import com.example.sudokukids.engine.Stage
import com.example.sudokukids.engine.Step
import com.example.sudokukids.engine.Tech
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max

private enum class LPhase { CARDS, DEMO, PRACTICE }

private val PLACEMENTS = listOf(Tech.FULL_HOUSE, Tech.NAKED_SINGLE, Tech.HIDDEN_SINGLE, Tech.TWO_CHOICE)
private val ELIM_TECHS = listOf(Tech.POINTING, Tech.NAKED_PAIR, Tech.HIDDEN_PAIR)

@Composable
fun LessonScreen(env: AppEnv, lesson: Lesson, onBack: () -> Unit, onNext: () -> Unit) {
    BackHandler(onBack = onBack)
    var round by remember { mutableIntStateOf(0) }
    val puzzle by produceState<Puzzle?>(null, lesson.no, round) {
        value = null
        value = withContext(Dispatchers.Default) { Lessons.puzzleFor(lesson, round) }
    }
    val p = puzzle
    if (p == null) Loading("正在准备课堂…")
    else key(p) { LessonBody(env, lesson, p, round, onBack, onNext) { round++ } }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFFFF8E1)).border(1.dp, Color(0xFFFFE082), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content
    )
}

@Composable
private fun LessonBody(
    env: AppEnv, lesson: Lesson, p: Puzzle, round: Int,
    onBack: () -> Unit, onNext: () -> Unit, onAgain: () -> Unit
) {
    val n = p.n
    val gs = remember(p) { GameState(p) }
    val engine = remember(p) { HintEngine(n, p.region) }
    val elim = remember(p) { mutableStateListOf<Int>().apply { repeat(n * n) { add(0) } } }
    var elimApplied by remember(p) { mutableIntStateOf(0) }
    var phase by remember(p) { mutableStateOf(if (round == 0) LPhase.CARDS else LPhase.PRACTICE) }
    var cardIdx by remember(p) { mutableIntStateOf(0) }
    var demoIdx by remember(p) { mutableIntStateOf(0) }
    var seconds by remember(p) { mutableIntStateOf(0) }
    var solved by remember(p) { mutableStateOf(false) }
    var msg by remember(p) { mutableStateOf("") }
    var summary by remember(p) { mutableStateOf<Summary?>(null) }

    val primary = lesson.tech
    val elimFirst = primary.first() == Tech.POINTING || primary.first() == Tech.NAKED_PAIR
    val demoStep = remember(p) {
        engine.find(p.givens, IntArray(n * n), (primary + PLACEMENTS + ELIM_TECHS).distinct())
    }

    LaunchedEffect(p, solved, phase) {
        while (!solved && phase == LPhase.PRACTICE) { delay(1000); seconds++ }
    }

    // 只把“已确认正确”的数字交给提示引擎，填错的格子仍视为空格
    val eff = IntArray(n * n) { val x = gs.values[it]; if (x != 0 && x == p.solution[it]) x else 0 }
    val userFilled = (0 until n * n).count { eff[it] != 0 && p.givens[it] == 0 }
    val actions = userFilled + elimApplied
    val order = if (elimFirst && actions > 0) (PLACEMENTS + primary + ELIM_TECHS).distinct()
    else (primary + PLACEMENTS + ELIM_TECHS).distinct()
    val step: Step? = if (solved || phase != LPhase.PRACTICE) null else engine.find(eff, elim.toIntArray(), order)
    val stepKey = "${step?.tech}-${step?.target}-${step?.digit}-${step?.elims?.size}-$actions"
    var stageIdx by remember(stepKey) { mutableIntStateOf(0) }   // “跟我做”阶段正在讲第几个画面
    var hintLevel by remember(stepKey) { mutableIntStateOf(0) }  // 自由练习：已揭示几档提示
    val guided = round == 0 && actions < lesson.guided && step != null
    val targetCell = step?.target ?: -1
    val lockTap = guided && targetCell >= 0

    LaunchedEffect(stageIdx, lockTap, targetCell) { if (lockTap) gs.selected = targetCell }

    val cardIdxSafe = cardIdx.coerceIn(0, lesson.cards.size - 1)
    val cardStage: Stage? = if (phase == LPhase.CARDS) engine.cardStage(lesson.cards[cardIdxSafe].show, p.givens) else null
    val boardStage: Stage? = when (phase) {
        LPhase.CARDS -> cardStage
        LPhase.DEMO -> demoStep?.stages?.getOrNull(demoIdx)
        LPhase.PRACTICE -> when {
            step == null -> null
            guided -> step.stages[stageIdx.coerceIn(0, step.stages.size - 1)]
            hintLevel > 0 -> step.stages[(hintLevel - 1).coerceIn(0, step.stages.size - 1)]
            else -> null
        }
    }

    fun applyElims(s: Step) {
        s.elims.forEach { (c, d) -> elim[c] = elim[c] or (1 shl (d - 1)) }
        elimApplied++
        env.fb.correct()
    }

    fun input(d: Int) {
        if (solved || phase != LPhase.PRACTICE) return
        when (gs.enter(d)) {
            Entry.CORRECT -> { env.fb.correct(); msg = "" }
            Entry.WRONG -> {
                gs.errors++
                env.fb.wrong()
                msg = if (guided && step != null && step.target >= 0) "不对哦，别着急～再看看上面的讲解，应该填 ${step.digit}。"
                else "这个数字不对哦，红色的是和别的格子重复了。需要的话点“提示”。"
            }
            Entry.NOTE -> env.fb.click()
            Entry.NONE -> {}
        }
    }

    fun submit() {
        if (solved) { if (lesson.no < Lessons.all.size) onNext() else onBack(); return }
        if (!gs.isFull()) { msg = "还没填完哦，继续加油！"; env.fb.click(); return }
        if (!gs.isSolved()) { gs.errors++; msg = "有些数字不对哦，看看红色的格子！"; env.fb.wrong(); return }
        solved = true
        val score = max(50, 600 - seconds * 2 - gs.errors * 30)
        val key = "lesson_${lesson.no}"
        val rec = env.prefs.saveScore(key, score, seconds)
        summary = Summary(score, rec, env.prefs.best(key))
        env.fb.complete()
    }

    fun toPractice() { phase = LPhase.PRACTICE; msg = ""; env.fb.click() }

    Box(Modifier.fillMaxSize().background(Color(0xFFF1F3F6)).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TopBar("第${lesson.no}节", "课堂", onBack, env)
            StatsCard(seconds, gs.filled(), n * n, gs.errors)
            InfoRow(
                lesson.title,
                when (phase) {
                    LPhase.CARDS -> "① 知识卡片  ${cardIdxSafe + 1}/${lesson.cards.size}"
                    LPhase.DEMO -> "② 看老师演示"
                    LPhase.PRACTICE -> if (guided) "③ 跟我做" else if (round == 0) "④ 自己练" else "⑤ 巩固练习"
                }
            ) { gs.reset(); elim.indices.forEach { elim[it] = 0 }; elimApplied = 0; msg = "" }

            // ───────── 讲解面板 ─────────
            when (phase) {
                LPhase.CARDS -> {
                    val c = lesson.cards[cardIdxSafe]
                    Panel {
                        Text("${c.emoji} ${c.title}", fontSize = 19.sp, fontWeight = FontWeight.Black, color = Color(0xFF5D4037))
                        Text(c.body, fontSize = 16.sp, color = Ink, lineHeight = 23.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (cardIdxSafe > 0) BigButton("‹ 上一页", Modifier.weight(1f), Color(0xFF90A4AE), 42.dp) { cardIdx = cardIdxSafe - 1; env.fb.click() }
                            BigButton(
                                if (cardIdxSafe < lesson.cards.size - 1) "下一页 ›" else if (demoStep != null) "看演示 ›" else "开始练习 ›",
                                Modifier.weight(1f), Blue, 42.dp
                            ) {
                                env.fb.click()
                                if (cardIdxSafe < lesson.cards.size - 1) cardIdx = cardIdxSafe + 1
                                else if (demoStep != null) { phase = LPhase.DEMO; demoIdx = 0 } else toPractice()
                            }
                        }
                        Text(
                            "跳过讲解，直接练习", fontSize = 12.sp, color = Color(0xFF90A4AE), textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().clickable { toPractice() }
                        )
                    }
                }
                LPhase.DEMO -> demoStep?.let { ds ->
                    val last = ds.stages.size - 1
                    val di = demoIdx.coerceIn(0, last)
                    Panel {
                        Text("👀 看演示：${ds.title}（${di + 1}/${ds.stages.size}）", fontSize = 13.sp, color = Color(0xFF8D6E63))
                        Text(ds.stages[di].text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink, lineHeight = 24.sp)
                        Text("🟡 黄色=正在看的范围　⚪ 灰色=被挡住　🟢 绿色=同一个数字　🟠 圆圈=线索", fontSize = 11.sp, color = Color(0xFF8D6E63))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (di > 0) BigButton("‹ 上一步", Modifier.weight(1f), Color(0xFF90A4AE), 42.dp) { demoIdx = di - 1; env.fb.click() }
                            if (di < last) BigButton("下一步 ›", Modifier.weight(1f), Blue, 42.dp) { demoIdx = di + 1; env.fb.click() }
                            else BigButton("我来试试 ›", Modifier.weight(1f), Color(0xFFFFA726), 42.dp) { toPractice() }
                        }
                    }
                }
                LPhase.PRACTICE -> {
                    if (!solved) {
                        if (step == null) {
                            Panel { Text("没有更多提示啦，自己试试看，填完点“检查并提交”。", fontSize = 15.sp, color = Ink) }
                        } else if (guided) {
                            val si = stageIdx.coerceIn(0, step.stages.size - 1)
                            Panel {
                                Text("🧑‍🏫 跟我做 · 第 ${actions + 1} 步：${step.title}", fontSize = 13.sp, color = Color(0xFF8D6E63))
                                Text(step.stages[si].text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink, lineHeight = 24.sp)
                                if (si < step.stages.size - 1) {
                                    BigButton("下一步 ›", color = Blue, height = 42.dp) { stageIdx = si + 1; env.fb.click() }
                                } else if (step.target >= 0) {
                                    Text("👉 现在轮到你：点亮着的格子，再按数字 ${step.digit}", fontSize = 15.sp, color = Color(0xFFE65100), fontWeight = FontWeight.Bold)
                                } else {
                                    BigButton("✂ 划掉它们", color = Color(0xFFFFA726), height = 42.dp) { applyElims(step) }
                                }
                            }
                        } else {
                            Panel {
                                if (hintLevel == 0) {
                                    Text("遇到困难了吗？点“提示”，我会一步一步告诉你，不会直接给答案。", fontSize = 15.sp, color = Ink)
                                    BigButton("💡 提示", color = Color(0xFFFFA726), height = 42.dp) { hintLevel = 1; env.fb.click() }
                                } else {
                                    val hl = hintLevel.coerceIn(1, step.stages.size)
                                    Text("💡 提示 $hl/${step.stages.size} · ${step.title}", fontSize = 13.sp, color = Color(0xFF8D6E63))
                                    Text(step.stages[hl - 1].text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink, lineHeight = 24.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        BigButton("收起", Modifier.weight(1f), Color(0xFF90A4AE), 42.dp) { hintLevel = 0 }
                                        if (hl < step.stages.size) BigButton("再提示一下", Modifier.weight(1f), Blue, 42.dp) { hintLevel = hl + 1; env.fb.click() }
                                        else if (step.target < 0) BigButton("✂ 划掉它们", Modifier.weight(1f), Color(0xFFFFA726), 42.dp) { applyElims(step) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            BoardView(
                gs, boardStage,
                { phase == LPhase.PRACTICE && !solved && (!lockTap || it == targetCell) },
                Modifier.padding(horizontal = 12.dp).fillMaxWidth()
            )
            if (phase == LPhase.PRACTICE) {
                Keypad(gs, ::input) { gs.erase(); env.fb.click() }
                if (msg.isNotEmpty()) Text(msg, color = Color(0xFFE53935), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                BigButton(if (solved) "下一节" else "检查并提交", Modifier.padding(horizontal = 16.dp)) { submit() }
            }
            Spacer(Modifier.height(16.dp))
        }
        summary?.let { s ->
            Modal {
                Text("🎉 本节完成！", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color(0xFFFB8C00))
                Spacer(Modifier.height(8.dp))
                Text("你学会了：${lesson.goal}", color = Ink, fontSize = 15.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text("用时 ${fmtTime(seconds)} · 错误 ${gs.errors} 次", color = Ink)
                Text("得分 ${s.score}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Blue)
                when (s.rec) {
                    2 -> Text("🏆 打破了历史记录！", color = Color(0xFFE53935), fontWeight = FontWeight.Bold)
                    1 -> Text("已记录为最佳成绩", color = Ink)
                    else -> Text("历史最高分：${s.best}", color = Ink)
                }
                Spacer(Modifier.height(16.dp))
                BigButton("再练一题（巩固）", color = Color(0xFFFFA726)) { onAgain() }
                Spacer(Modifier.height(10.dp))
                if (lesson.no < Lessons.all.size) {
                    BigButton("下一节") { onNext() }
                    Spacer(Modifier.height(10.dp))
                }
                BigButton("返回课堂", color = Color(0xFF90A4AE)) { onBack() }
            }
            Confetti(grand = false, runKey = p)
        }
    }
}
