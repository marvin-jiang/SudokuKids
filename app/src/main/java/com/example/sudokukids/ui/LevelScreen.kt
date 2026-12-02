package com.example.sudokukids.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sudokukids.engine.Level
import com.example.sudokukids.engine.Puzzle
import com.example.sudokukids.engine.Sudoku
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.random.Random

@Composable
fun LevelScreen(env: AppEnv, level: Level, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var round by remember { mutableIntStateOf(0) }
    val puzzle by produceState<Puzzle?>(null, level.id, round) {
        value = null
        value = withContext(Dispatchers.Default) {
            Sudoku.generate(level.n, level.br, level.bc, level.jig, level.holes, Random(System.nanoTime()))
        }
    }
    val p = puzzle
    if (p == null) Loading("正在生成题目…")
    else key(p) { LevelBody(env, level, p, onBack) { round++ } }
}

@Composable
private fun LevelBody(env: AppEnv, level: Level, p: Puzzle, onBack: () -> Unit, onNext: () -> Unit) {
    val gs = remember(p) { GameState(p) }
    var seconds by remember(p) { mutableIntStateOf(0) }
    var solved by remember(p) { mutableStateOf(false) }
    var msg by remember(p) { mutableStateOf("") }
    var summary by remember(p) { mutableStateOf<Summary?>(null) }

    LaunchedEffect(p, solved) {
        while (!solved) { delay(1000); seconds++ }
    }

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
        if (solved) { onNext(); return }
        if (!gs.isFull()) { msg = "还没填完哦，继续加油！"; env.fb.click(); return }
        if (!gs.isSolved()) { gs.errors++; msg = "有些数字不对哦，看看红色的格子！"; env.fb.wrong(); return }
        solved = true
        val base = when (p.n) { 4 -> 500; 6 -> 800; else -> 1200 }
        val score = max(50, base - seconds * 2 - gs.errors * 40)
        val key = "level_${level.id}"
        val rec = env.prefs.saveScore(key, score, seconds)
        summary = Summary(score, rec, env.prefs.best(key))
        env.fb.complete()
    }

    Box(Modifier.fillMaxSize().background(Color(0xFFEAF6FD)).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TopBar(level.name, "地图", onBack, env)
            StatsCard(seconds, gs.filled(), p.n * p.n, gs.errors)
            InfoRow(level.name, "${p.n}×${p.n} · 每行每列每宫填满 1~${p.n}") { gs.reset(); msg = "" }
            BoardView(gs, null, { !solved }, Modifier.padding(horizontal = 12.dp).fillMaxWidth())
            Keypad(gs, ::input) { gs.erase(); env.fb.click() }
            if (msg.isNotEmpty()) Text(msg, color = Color(0xFFE53935), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
            BigButton(if (solved) "下一题" else "检查并提交", Modifier.padding(horizontal = 16.dp)) { submit() }
            Spacer(Modifier.height(16.dp))
        }
        summary?.let { s ->
            Modal {
                Text("🎉 太棒了！", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color(0xFFFB8C00))
                Spacer(Modifier.height(8.dp))
                Text("用时 ${fmtTime(seconds)} · 错误 ${gs.errors} 次", color = Ink)
                Text("得分 ${s.score}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Blue)
                when (s.rec) {
                    2 -> Text("🏆 打破了历史记录！", color = Color(0xFFE53935), fontWeight = FontWeight.Bold)
                    1 -> Text("已记录为最佳成绩", color = Ink)
                    else -> Text("历史最高分：${s.best}", color = Ink)
                }
                Spacer(Modifier.height(16.dp))
                BigButton("下一题") { onNext() }
                Spacer(Modifier.height(10.dp))
                BigButton("返回地图", color = Color(0xFF90A4AE)) { onBack() }
            }
            Confetti(grand = false, runKey = p)
        }
    }
}
