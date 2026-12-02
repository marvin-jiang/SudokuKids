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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sudokukids.engine.HintEngine
import com.example.sudokukids.engine.Lesson
import com.example.sudokukids.engine.Lessons
import com.example.sudokukids.engine.Puzzle
import com.example.sudokukids.engine.Tech
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max

@Composable
fun LessonScreen(env: AppEnv, lesson: Lesson, onBack: () -> Unit, onNext: () -> Unit) {
    BackHandler(onBack = onBack)
    val puzzle by produceState<Puzzle?>(null, lesson.no) {
        value = withContext(Dispatchers.Default) { Lessons.puzzleFor(lesson) }
    }
    val p = puzzle
    if (p == null) Loading("正在准备课堂…") else LessonBody(env, lesson, p, onBack, onNext)
}

private val PLACEMENTS = listOf(Tech.FULL_HOUSE, Tech.NAKED_SINGLE, Tech.HIDDEN_SINGLE)

@Composable
private fun LessonBody(env: AppEnv, lesson: Lesson, p: Puzzle, onBack: () -> Unit, onNext: () -> Unit) {
    val n = p.n
    val gs = remember(p) { GameState(p) }
    val engine = remember(p) { HintEngine(n, p.region) }
    val elim = remember(p) { mutableStateListOf<Int>().apply { repeat(n * n) { add(0) } } }
    var showHint by remember(p) { mutableStateOf(true) }
    var seconds by remember(p) { mutableIntStateOf(0) }
    var solved by remember(p) { mutableStateOf(false) }
    var msg by remember(p) { mutableStateOf("") }
    var summary by remember(p) { mutableStateOf<Summary?>(null) }

    LaunchedEffect(p, solved) { while (!solved) { delay(1000); seconds++ } }

    // 只把“已确认正确”的数字交给提示引擎，填错的格子仍视为空格
    val eff = IntArray(n * n) { val x = gs.values[it]; if (x != 0 && x == p.solution[it]) x else 0 }
    val userFilled = (0 until n * n).count { eff[it] != 0 && p.givens[it] == 0 }
    val elimFirst = lesson.tech.first() == Tech.POINTING || lesson.tech.first() == Tech.NAKED_PAIR
    val order = if (!elimFirst || userFilled == 0) (lesson.tech + PLACEMENTS).distinct() else (PLACEMENTS + lesson.tech)
    val step = if (solved) null else engine.find(eff, elim.toIntArray(), order)
    val targetCell = step?.target ?: -1
    // 第一步强制按提示走：只能点亮起的目标格
    val lock = lesson.forceFirst && userFilled == 0 && targetCell >= 0

    LaunchedEffect(targetCell, lock) { if (lock) gs.selected = targetCell }

    fun input(d: Int) {
        if (solved) return
        when (gs.enter(d)) {
            Entry.CORRECT -> env.fb.correct()
            Entry.WRONG -> { gs.errors++; env.fb.wrong() }
            Entry.NOTE -> env.fb.click()
            Entry.NONE -> {}
        }
        msg = ""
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

    Box(Modifier.fillMaxSize().background(Color(0xFFF1F3F6)).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TopBar("第${lesson.no}节", "课堂", onBack, env)
            StatsCard(seconds, gs.filled(), n * n, gs.errors)
            InfoRow(lesson.title, "${n}×${n} 教学盘面") { gs.reset(); elim.indices.forEach { elim[it] = 0 }; msg = "" }

            // 教学提示卡
            Column(
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFFFF8E1)).border(1.dp, Color(0xFFFFE082), RoundedCornerShape(16.dp)).padding(12.dp)
            ) {
                Text("📖 ${lesson.intro}", fontSize = 13.sp, color = Color(0xFF6D4C41))
                Spacer(Modifier.height(6.dp))
                if (showHint && !solved) {
                    val text = when {
                        step == null -> "没有更多提示啦，自己试试看，填完点“检查并提交”。"
                        step.target >= 0 -> step.text + "（把 ${step.digit} 填进闪烁的格子）"
                        else -> step.text
                    }
                    Text("💡 $text", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                    if (step != null && step.target < 0) {
                        Spacer(Modifier.height(8.dp))
                        BigButton("明白了，下一步", color = Color(0xFFFFA726), height = 42.dp) {
                            step.elims.forEach { (c, d) -> elim[c] = elim[c] or (1 shl (d - 1)) }
                            env.fb.click()
                        }
                    }
                    if (lock) {
                        Spacer(Modifier.height(6.dp))
                        Text("👉 第一步请先点亮着的格子，按提示填写", fontSize = 13.sp, color = Color(0xFFE65100))
                    }
                } else if (!showHint) {
                    Text("提示已关闭", fontSize = 14.sp, color = Color(0xFF90A4AE))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (showHint) "关闭提示" else "打开提示", color = Blue, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.clickable { if (!lock) showHint = !showHint }
                )
            }

            BoardView(
                gs, if (showHint) step else null,
                { !solved && (!lock || it == targetCell) },
                Modifier.padding(horizontal = 12.dp).fillMaxWidth()
            )
            Keypad(gs, ::input) { gs.erase(); env.fb.click() }
            if (msg.isNotEmpty()) Text(msg, color = Color(0xFFE53935), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
            BigButton(if (solved) "下一节" else "检查并提交", Modifier.padding(horizontal = 16.dp)) { submit() }
            Spacer(Modifier.height(16.dp))
        }
        summary?.let { s ->
            Modal {
                Text("🎉 本节完成！", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color(0xFFFB8C00))
                Spacer(Modifier.height(8.dp))
                Text("用时 ${fmtTime(seconds)} · 错误 ${gs.errors} 次", color = Ink)
                Text("得分 ${s.score}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Blue)
                when (s.rec) {
                    2 -> Text("🏆 打破了历史记录！", color = Color(0xFFE53935), fontWeight = FontWeight.Bold)
                    1 -> Text("已记录为最佳成绩", color = Ink)
                    else -> Text("历史最高分：${s.best}", color = Ink)
                }
                Spacer(Modifier.height(16.dp))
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
