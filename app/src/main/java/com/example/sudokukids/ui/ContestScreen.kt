package com.example.sudokukids.ui

import android.os.SystemClock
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sudokukids.engine.ContestQuestions
import com.example.sudokukids.engine.Puzzle
import com.example.sudokukids.engine.Sudoku
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.random.Random

/** 比赛状态机：CONFIRM → LOADING → PLAYING(第1..5题) → FINISHED */
private enum class Phase { CONFIRM, LOADING, PLAYING, FINISHED }

private const val ERROR_PENALTY_SEC = 15
private const val ERROR_PENALTY_SCORE = 150

private class ContestResult(val sec: Int, val errors: Int, val score: Int, val rec: Int, val best: Int)

@Composable
fun ContestScreen(env: AppEnv, onBack: () -> Unit) {
    val total = ContestQuestions.size
    var phase by remember { mutableStateOf(Phase.CONFIRM) }
    var puzzles by remember { mutableStateOf<List<Puzzle>>(emptyList()) }
    var idx by remember { mutableIntStateOf(0) }
    var errors by remember { mutableIntStateOf(0) }
    var penalty by remember { mutableIntStateOf(0) }
    var startMs by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(0L) }
    var gs by remember { mutableStateOf<GameState?>(null) }
    var msg by remember { mutableStateOf("") }
    var showExit by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ContestResult?>(null) }

    BackHandler { if (phase == Phase.PLAYING) showExit = true else onBack() }

    // 载入：后台协程一次性生成 5 道题
    LaunchedEffect(phase) {
        if (phase == Phase.LOADING) {
            val list = withContext(Dispatchers.Default) {
                ContestQuestions.map { Sudoku.generate(it.n, it.br, it.bc, it.jig, it.holes, Random(System.nanoTime())) }
            }
            puzzles = list
            idx = 0; errors = 0; penalty = 0; msg = ""; result = null
            gs = GameState(list[0])
            startMs = SystemClock.elapsedRealtime()
            nowMs = startMs
            phase = Phase.PLAYING
        }
    }
    // 计时：基于系统时钟，换题不重置，无法暂停
    LaunchedEffect(phase) {
        while (phase == Phase.PLAYING) { delay(250); nowMs = SystemClock.elapsedRealtime() }
    }
    val seconds = if (phase == Phase.PLAYING) ((nowMs - startMs) / 1000).toInt() + penalty else (result?.sec ?: 0)

    fun finish() {
        val sec = ((SystemClock.elapsedRealtime() - startMs) / 1000).toInt() + penalty
        val score = max(0, 5000 - sec * 2 - errors * ERROR_PENALTY_SCORE)
        val rec = env.prefs.saveScore("contest", score, sec)
        result = ContestResult(sec, errors, score, rec, env.prefs.best("contest"))
        phase = Phase.FINISHED
        env.fb.complete()
    }

    fun submit() {
        val g = gs ?: return
        if (!g.isFull()) { msg = "还没有填完，不能提交哦"; env.fb.click(); return }
        if (!g.isSolved()) {
            errors++; penalty += ERROR_PENALTY_SEC
            msg = "答案有错误！已加罚 ${ERROR_PENALTY_SEC} 秒、扣 ${ERROR_PENALTY_SCORE} 分，请继续检查"
            env.fb.wrong()
            return
        }
        env.fb.click() // 比赛中只播放点击音效，不放单题礼花
        msg = ""
        if (idx < total - 1) {
            idx++
            gs = GameState(puzzles[idx])
        } else finish()
    }

    fun input(d: Int) {
        val g = gs ?: return
        if (phase != Phase.PLAYING) return
        g.enter(d)
        env.fb.click()
        msg = ""
    }

    val g = gs
    Box(Modifier.fillMaxSize().background(Color(0xFFEAF6FD)).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TopBar(
                if (phase == Phase.PLAYING || phase == Phase.FINISHED) "比赛 ${idx + 1}/$total" else "比赛模拟",
                if (phase == Phase.PLAYING) "退出" else "地图",
                { if (phase == Phase.PLAYING) showExit = true else onBack() }, env
            )
            if (g != null && phase != Phase.CONFIRM && phase != Phase.LOADING) {
                val q = ContestQuestions[idx]
                StatsCard(seconds, g.filled(), g.n * g.n, errors)
                InfoRow("第 ${idx + 1} 题 · ${q.label}", "连续挑战，不可跳过，必须答对才能进入下一题") { g.reset(); msg = "" }
                BoardView(g, null, { phase == Phase.PLAYING }, Modifier.padding(horizontal = 12.dp).fillMaxWidth())
                Keypad(g, ::input) { g.erase(); env.fb.click() }
                if (msg.isNotEmpty()) Text(msg, color = Color(0xFFE53935), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                BigButton(
                    if (idx < total - 1) "提交并进入下一题" else "提交并结算",
                    Modifier.padding(horizontal = 16.dp)
                ) { if (phase == Phase.PLAYING) submit() }
                Spacer(Modifier.height(16.dp))
            }
        }

        when (phase) {
            Phase.CONFIRM -> Modal {
                Text("🏁 比赛模拟", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color(0xFFFB8C00))
                Spacer(Modifier.height(10.dp))
                Text("即将进行 5 题连续挑战，中途不可暂停，准备好开始了吗？", color = Ink, fontSize = 17.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                BigButton("开始比赛") { env.fb.click(); phase = Phase.LOADING }
                Spacer(Modifier.height(10.dp))
                BigButton("再等等", color = Color(0xFF90A4AE)) { onBack() }
            }
            Phase.LOADING -> Modal {
                Text("正在生成 5 道比赛题目…", color = Ink, fontSize = 17.sp)
            }
            Phase.FINISHED -> {
              val r = result
              if (r != null) {
                Modal {
                    Text("🏆 比赛成功！", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color(0xFFFB8C00))
                    Spacer(Modifier.height(10.dp))
                    Text("总耗时  ${fmtTime(r.sec)}", fontSize = 18.sp, color = Ink)
                    Text("错误次数  ${r.errors}", fontSize = 18.sp, color = Ink)
                    Text("总得分  ${r.score}", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Blue)
                    Spacer(Modifier.height(6.dp))
                    when (r.rec) {
                        2 -> Text("🎉 打破了历史记录！", color = Color(0xFFE53935), fontWeight = FontWeight.Black, fontSize = 18.sp)
                        1 -> Text("⭐ 首次成绩，已记为最佳成绩", color = Color(0xFFE53935), fontWeight = FontWeight.Bold)
                        else -> Text("历史最佳：${r.best} 分", color = Ink)
                    }
                    Spacer(Modifier.height(16.dp))
                    BigButton("再赛一次") { phase = Phase.CONFIRM }
                    Spacer(Modifier.height(10.dp))
                    BigButton("返回地图", color = Color(0xFF90A4AE)) { onBack() }
                }
                Confetti(grand = true, runKey = r) // 比赛成功：更盛大、持续 3 秒
              }
            }
            Phase.PLAYING -> {
                if (showExit) {
                    Modal {
                        Text("确定退出比赛吗？", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text("本次成绩将不会保存。", color = Ink)
                        Spacer(Modifier.height(16.dp))
                        BigButton("继续比赛") { showExit = false }
                        Spacer(Modifier.height(10.dp))
                        BigButton("退出", color = Color(0xFF90A4AE)) { onBack() }
                    }
                }
            }
        }
    }
}
