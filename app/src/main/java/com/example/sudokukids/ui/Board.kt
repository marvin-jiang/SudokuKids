package com.example.sudokukids.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sudokukids.engine.Puzzle
import com.example.sudokukids.engine.Stage

enum class Entry { NONE, NOTE, CORRECT, WRONG }

class GameState(val p: Puzzle) {
    val n = p.n
    val values = mutableStateListOf<Int>().apply { p.givens.forEach { add(it) } }
    val notes = mutableStateListOf<Int>().apply { repeat(p.n * p.n) { add(0) } }
    var selected by mutableIntStateOf(-1)
    var noteMode by mutableStateOf(false)
    var errors by mutableIntStateOf(0)

    fun isGiven(i: Int) = p.givens[i] != 0
    fun isFull() = values.none { it == 0 }
    fun isSolved() = (0 until n * n).all { values[it] == p.solution[it] }
    fun filled() = values.count { it != 0 }

    fun enter(d: Int): Entry {
        val s = selected
        if (s < 0 || isGiven(s)) return Entry.NONE
        if (noteMode) {
            if (values[s] != 0) return Entry.NONE
            notes[s] = notes[s] xor (1 shl (d - 1))
            return Entry.NOTE
        }
        values[s] = d
        notes[s] = 0
        // 自动清除同行/列/宫格子里该数字的草稿
        val bit = (1 shl (d - 1)).inv()
        for (j in 0 until n * n) {
            if (j / n == s / n || j % n == s % n || p.region[j] == p.region[s]) notes[j] = notes[j] and bit
        }
        return if (d == p.solution[s]) Entry.CORRECT else Entry.WRONG
    }

    fun erase() {
        val s = selected
        if (s < 0 || isGiven(s)) return
        values[s] = 0
        notes[s] = 0
    }

    fun reset() {
        for (i in 0 until n * n) { values[i] = p.givens[i]; notes[i] = 0 }
        selected = -1
    }

    fun conflicts(): Set<Int> {
        val out = HashSet<Int>()
        val reg = p.region
        for (i in 0 until n * n) {
            val v = values[i]
            if (v == 0) continue
            for (j in i + 1 until n * n) {
                if (values[j] == v && (i / n == j / n || i % n == j % n || reg[i] == reg[j])) {
                    out.add(i); out.add(j)
                }
            }
        }
        return out
    }
}

/** 马卡龙色板 */
val Palette = listOf(
    Color(0xFFD8F3D2), Color(0xFFD3E9FA), Color(0xFFFFE3C7),
    Color(0xFFFBD9E5), Color(0xFFE6DCF7), Color(0xFFFFF3BF)
)

/** 给相邻的宫贪心上色，保证相邻宫颜色不同(标准宫与异形宫通用)。 */
fun regionColors(n: Int, region: IntArray): IntArray {
    val adj = Array(n) { mutableSetOf<Int>() }
    for (r in 0 until n) for (c in 0 until n) {
        val a = region[r * n + c]
        if (c + 1 < n && region[r * n + c + 1] != a) { adj[a].add(region[r * n + c + 1]); adj[region[r * n + c + 1]].add(a) }
        if (r + 1 < n && region[(r + 1) * n + c] != a) { adj[a].add(region[(r + 1) * n + c]); adj[region[(r + 1) * n + c]].add(a) }
    }
    val col = IntArray(n) { -1 }
    for (i in 0 until n) {
        val used = adj[i].map { col[it] }.toSet()
        var c = 0
        while (c in used) c++
        col[i] = c
    }
    return col
}

@Composable
fun BoardView(gs: GameState, stage: Stage?, canTap: (Int) -> Boolean, modifier: Modifier = Modifier) {
    val n = gs.n
    val tm = rememberTextMeasurer()
    val tint = remember(gs.p) { regionColors(n, gs.p.region) }
    val pulse by rememberInfiniteTransition(label = "pulse")
        .animateFloat(0.25f, 0.9f, infiniteRepeatable(tween(750), RepeatMode.Reverse), label = "pulseA")
    val conflicts = gs.conflicts()
    val tapState by rememberUpdatedState(canTap)
    val sel = gs.selected
    val selVal = if (sel >= 0) gs.values[sel] else 0

    Canvas(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).pointerInput(gs) {
            detectTapGestures { off ->
                val cs = size.width / n.toFloat()
                val c = (off.x / cs).toInt().coerceIn(0, n - 1)
                val r = (off.y / cs).toInt().coerceIn(0, n - 1)
                val i = r * n + c
                if (tapState(i)) gs.selected = i
            }
        }
    ) {
        val side = size.width
        val cs = side / n
        val reg = gs.p.region
        val sr = if (sel >= 0) sel / n else -1
        val sc = if (sel >= 0) sel % n else -1
        val sg = if (sel >= 0) reg[sel] else -1

        // 1) 马卡龙底色 + 选中高亮 + 冲突红色
        for (i in 0 until n * n) {
            val r = i / n
            val c = i % n
            val tl = Offset(c * cs, r * cs)
            val sz = Size(cs, cs)
            drawRect(Palette[tint[reg[i]] % Palette.size], tl, sz)
            if (sel >= 0) {
                if (r == sr || c == sc || reg[i] == sg) drawRect(Color.White.copy(alpha = 0.5f), tl, sz)
                if (selVal != 0 && gs.values[i] == selVal) drawRect(Color(0xFF64B5F6).copy(alpha = 0.35f), tl, sz)
            }
            if (i == sel) drawRect(Color(0xFF42A5F5).copy(alpha = 0.55f), tl, sz)
            if (i in conflicts) drawRect(Color(0xFFEF5350).copy(alpha = 0.38f), tl, sz)
        }

        // 2) 教学图层：黄色遮罩(当前讲的行/列/宫) → 灰色(被挡住) → 绿色发光(同一数字) → 橙圈(线索) → 闪烁(落点)
        if (stage != null) {
            for (i in stage.unit) {
                drawRect(Color(0xFFFFD54F).copy(alpha = 0.42f), Offset((i % n) * cs, (i / n) * cs), Size(cs, cs))
            }
            for (i in stage.shade) {
                drawRect(Color(0xFF546E7A).copy(alpha = 0.30f), Offset((i % n) * cs, (i / n) * cs), Size(cs, cs))
            }
            if (stage.digit != 0) {
                for (i in 0 until n * n) {
                    if (gs.values[i] != stage.digit) continue
                    val tl = Offset((i % n) * cs, (i / n) * cs)
                    drawRect(Color(0xFF43A047).copy(alpha = 0.50f), tl, Size(cs, cs))
                    drawCircle(Color(0xFF2E7D32), cs * 0.44f, Offset((i % n + 0.5f) * cs, (i / n + 0.5f) * cs), style = Stroke(2.5.dp.toPx()))
                }
            }
            for (i in stage.marks) {
                drawCircle(
                    Color(0xFFFB8C00), cs * 0.42f, Offset((i % n + 0.5f) * cs, (i / n + 0.5f) * cs),
                    style = Stroke(3.dp.toPx())
                )
            }
            if (stage.target >= 0) {
                val t = stage.target
                val m = 2.dp.toPx()
                drawRect(Color(0xFFFF7043).copy(alpha = pulse * 0.45f), Offset((t % n) * cs, (t / n) * cs), Size(cs, cs))
                drawRect(
                    Color(0xFFFF5722).copy(alpha = 0.5f + pulse * 0.5f),
                    Offset((t % n) * cs + m, (t / n) * cs + m), Size(cs - 2 * m, cs - 2 * m),
                    style = Stroke(4.dp.toPx())
                )
            }
        }

        // 3) 线条：格间极细白线；宫界粗灰线(按 region 表绘制，异形宫自动贴合)
        val thin = 1.2.dp.toPx()
        for (k in 1 until n) {
            drawLine(Color.White, Offset(k * cs, 0f), Offset(k * cs, side), thin)
            drawLine(Color.White, Offset(0f, k * cs), Offset(side, k * cs), thin)
        }
        val thick = 3.5.dp.toPx()
        val gray = Color(0xFF90A4AE)
        for (r in 0 until n) for (c in 0 until n) {
            val a = reg[r * n + c]
            if (c + 1 < n && reg[r * n + c + 1] != a)
                drawLine(gray, Offset((c + 1) * cs, r * cs), Offset((c + 1) * cs, (r + 1) * cs), thick, StrokeCap.Square)
            if (r + 1 < n && reg[(r + 1) * n + c] != a)
                drawLine(gray, Offset(c * cs, (r + 1) * cs), Offset((c + 1) * cs, (r + 1) * cs), thick, StrokeCap.Square)
        }
        drawRect(gray, Offset(thick / 2, thick / 2), Size(side - thick, side - thick), style = Stroke(thick))

        // 4) 数字：大号、深灰 #37474F、无衬线粗体
        val big = TextStyle(fontSize = (cs * 0.52f).toSp(), fontWeight = FontWeight.Bold)
        for (i in 0 until n * n) {
            val v = gs.values[i]
            if (v == 0) continue
            val col = when {
                i in conflicts -> Color(0xFFD32F2F)
                gs.isGiven(i) -> Color(0xFF37474F)
                else -> Color(0xFF1565C0)
            }
            val tl = tm.measure("$v", big.copy(color = col))
            drawText(tl, topLeft = Offset((i % n) * cs + (cs - tl.size.width) / 2f, (i / n) * cs + (cs - tl.size.height) / 2f))
        }

        // 5) 草稿笔记 与 教学候选数
        val sub = if (n == 4) 2 else 3
        val ns = cs / sub
        fun notes(cell: Int, bits: Int, color: Color) {
            val st = TextStyle(fontSize = (ns * 0.7f).toSp(), fontWeight = FontWeight.Medium, color = color)
            for (d in 1..n) {
                if ((bits and (1 shl (d - 1))) == 0) continue
                val idx = d - 1
                val tl = tm.measure("$d", st)
                drawText(
                    tl, topLeft = Offset(
                        (cell % n) * cs + (idx % sub) * ns + (ns - tl.size.width) / 2f,
                        (cell / n) * cs + (idx / sub) * ns + (ns - tl.size.height) / 2f
                    )
                )
            }
        }
        for (i in 0 until n * n) {
            if (gs.notes[i] != 0 && gs.values[i] == 0) notes(i, gs.notes[i], Color(0xFF546E7A))
        }
        if (stage != null) {
            for ((cell, mask) in stage.cands) {
                if (gs.values[cell] == 0) notes(cell, mask, Color(0xFFD84315))
            }
            // 6) 可以划掉的候选数
            val red = TextStyle(fontSize = (cs * 0.26f).toSp(), fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
            for ((cell, d) in stage.elims) {
                val tl = tm.measure("×$d", red)
                drawText(
                    tl, topLeft = Offset(
                        (cell % n) * cs + (cs - tl.size.width) / 2f,
                        (cell / n + 1) * cs - tl.size.height - 2.dp.toPx()
                    )
                )
            }
        }
    }
}

@Composable
private fun KeyBox(
    label: String, modifier: Modifier, big: Boolean = false, active: Boolean = false,
    alpha: Float = 1f, onClick: () -> Unit
) {
    Box(
        modifier.height(if (big) 52.dp else 46.dp).alpha(alpha).clip(RoundedCornerShape(12.dp))
            .background(if (active) Color(0xFFBBDEFB) else Color.White)
            .border(1.dp, Color(0xFFCFD8DC), RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = if (big) 24.sp else 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF37474F))
    }
}

/** 数字键盘：按盘面大小动态生成 1-4 / 1-6 / 1-9，另有草稿与退格键 */
@Composable
fun Keypad(gs: GameState, onDigit: (Int) -> Unit, onErase: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (d in 1..gs.n) {
                val done = gs.values.count { it == d } >= gs.n
                KeyBox("$d", Modifier.weight(1f), big = true, alpha = if (done) 0.35f else 1f) { onDigit(d) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyBox(if (gs.noteMode) "✎ 草稿 开" else "✎ 草稿", Modifier.weight(1f), active = gs.noteMode) {
                gs.noteMode = !gs.noteMode
            }
            KeyBox("⌫ 退格", Modifier.weight(1f)) { onErase() }
        }
    }
}
