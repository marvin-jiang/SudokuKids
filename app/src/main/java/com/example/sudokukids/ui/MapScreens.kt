package com.example.sudokukids.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sudokukids.engine.Lessons
import com.example.sudokukids.engine.Levels

private val OceanBrush = Brush.verticalGradient(
    listOf(Color(0xFFD6F1FF), Color(0xFF8ED3F7), Color(0xFF3FA9EA), Color(0xFF1E88D8))
)

// ───────────────────────── 主菜单 ─────────────────────────

@Composable
fun MainMenu(env: AppEnv, onIsland: () -> Unit, onLessons: () -> Unit) {
    Box(Modifier.fillMaxSize().background(OceanBrush).systemBarsPadding()) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color(0xFFFFE082), size.width * 0.12f, Offset(size.width * 0.82f, size.height * 0.12f))
            fun cloud(x: Float, y: Float, s: Float) {
                val c = Color.White.copy(alpha = 0.92f)
                drawRoundRect(c, Offset(x - s, y), Size(s * 2, s * 0.6f), CornerRadius(s * 0.3f))
                drawCircle(c, s * 0.5f, Offset(x - s * 0.3f, y))
                drawCircle(c, s * 0.65f, Offset(x + s * 0.2f, y - s * 0.1f))
            }
            cloud(size.width * 0.22f, size.height * 0.16f, size.width * 0.12f)
            cloud(size.width * 0.70f, size.height * 0.30f, size.width * 0.09f)
            for (k in 0..5) {
                drawArc(
                    Color.White.copy(alpha = 0.3f), 200f, 140f, false,
                    Offset(size.width * (0.05f + 0.18f * k), size.height * (0.84f + 0.03f * (k % 2))),
                    Size(size.width * 0.14f, size.height * 0.025f), style = Stroke(3.dp.toPx())
                )
            }
        }
        Row(Modifier.align(Alignment.TopEnd).padding(8.dp)) { ToggleChips(env) }
        Column(
            Modifier.align(Alignment.Center).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("儿童数独训练", fontSize = 36.sp, fontWeight = FontWeight.Black, color = Color.White)
            Text("快乐闯关 · 轻松学数独", fontSize = 15.sp, color = Color.White.copy(alpha = 0.9f))
            Spacer(Modifier.height(48.dp))
            MenuButton("🏝  海岛闯关", Color(0xFFFFA726), onIsland)
            Spacer(Modifier.height(22.dp))
            MenuButton("📚  数独课堂", Blue, onLessons)
        }
    }
}

@Composable
private fun MenuButton(text: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(86.dp).clip(RoundedCornerShape(43.dp))
            .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.85f), color)))
            .border(3.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(43.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
    }
}

// ───────────────────────── 海岛地图 ─────────────────────────

private data class IslandItem(val id: Int, val name: String, val n: Int, val contest: Boolean)

@Composable
fun MapScreen(env: AppEnv, onBack: () -> Unit, onOpen: (Int) -> Unit) {
    BackHandler(onBack = onBack)
    val items = remember {
        Levels.all.map { IslandItem(it.id, it.name, it.n, false) } +
            IslandItem(Levels.CONTEST_ID, Levels.CONTEST_NAME, 9, true)
    }
    Box(Modifier.fillMaxSize().background(OceanBrush).systemBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            TopBar("海岛闯关", "主菜单", onBack, env)
            Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                // 背景：虚线航线与海浪
                Canvas(Modifier.matchParentSize()) {
                    val itemH = 172.dp.toPx()
                    val half = 110.dp.toPx()
                    val pad = 20.dp.toPx()
                    fun cx(i: Int) = if (i % 2 == 0) pad + half else size.width - pad - half
                    fun cy(i: Int) = 8.dp.toPx() + i * itemH + itemH / 2
                    for (i in 0 until items.size - 1) {
                        drawLine(
                            Color.White.copy(alpha = 0.85f), Offset(cx(i), cy(i)), Offset(cx(i + 1), cy(i + 1)),
                            4.dp.toPx(), StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 18f))
                        )
                    }
                    var k = 0
                    var y = 40.dp.toPx()
                    while (y < size.height) {
                        val x = ((k * 97) % 100) / 100f * (size.width - 60.dp.toPx())
                        drawArc(
                            Color.White.copy(alpha = 0.35f), 200f, 140f, false, Offset(x, y),
                            Size(36.dp.toPx(), 12.dp.toPx()), style = Stroke(3.dp.toPx())
                        )
                        k++
                        y += 70.dp.toPx()
                    }
                }
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    items.forEachIndexed { i, it ->
                        Box(Modifier.fillMaxWidth().height(172.dp)) {
                            val best = env.prefs.best(if (it.contest) "contest" else "level_${it.id}")
                            Island(
                                it.name, it.n, i, it.contest, best,
                                Modifier.align(if (i % 2 == 0) Alignment.CenterStart else Alignment.CenterEnd)
                                    .padding(horizontal = 20.dp)
                            ) { env.fb.click(); onOpen(it.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Island(
    name: String, n: Int, accent: Int, contest: Boolean, best: Int,
    modifier: Modifier, onClick: () -> Unit
) {
    Box(
        modifier.size(220.dp, 160.dp).clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null
        ) { onClick() }
    ) {
        Canvas(Modifier.fillMaxSize()) { drawIsland(n, accent, contest) }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(name, color = Color(0xFF8B5A2B), fontWeight = FontWeight.Black, fontSize = 18.sp)
            if (best > 0) Text("★ 最佳 $best", fontSize = 11.sp, color = Color(0xFFB08968))
        }
    }
}

/** 纯代码绘制海岛：云朵底座、沙滩草地、木拱门+迷你彩色数独、椰子树、草丛。 */
private fun DrawScope.drawIsland(n: Int, accent: Int, contest: Boolean) {
    val w = size.width
    val h = size.height
    val pastel = listOf(Color(0xFFBFE8B8), Color(0xFFBFE0F7), Color(0xFFFFD9B0), Color(0xFFFFC8D9))

    // 水面倒影
    drawOval(Color.White.copy(alpha = 0.22f), Offset(0f, h * 0.72f), Size(w, h * 0.26f))
    // 白色云朵底座
    val cloud = Color.White
    drawRoundRect(cloud, Offset(w * 0.08f, h * 0.64f), Size(w * 0.84f, h * 0.28f), CornerRadius(h * 0.14f))
    drawCircle(cloud, h * 0.15f, Offset(w * 0.24f, h * 0.66f))
    drawCircle(cloud, h * 0.20f, Offset(w * 0.50f, h * 0.62f))
    drawCircle(cloud, h * 0.15f, Offset(w * 0.76f, h * 0.66f))
    // 沙滩与草地
    drawOval(Color(0xFFF1D48A), Offset(w * 0.12f, h * 0.44f), Size(w * 0.76f, h * 0.26f))
    drawOval(Color(0xFF86CB6B), Offset(w * 0.17f, h * 0.41f), Size(w * 0.66f, h * 0.22f))
    val ground = h * 0.53f

    // 木质拱门
    val ax = w * 0.38f
    val aw = w * 0.26f
    val top = h * 0.10f
    val pw = w * 0.035f
    val wood = Color(0xFF9C6B3C)
    val woodD = Color(0xFF7A4E27)
    drawRoundRect(wood, Offset(ax - aw / 2, top), Size(pw, ground - top), CornerRadius(pw / 2))
    drawRoundRect(wood, Offset(ax + aw / 2 - pw, top), Size(pw, ground - top), CornerRadius(pw / 2))
    drawRoundRect(woodD, Offset(ax - aw / 2 - pw * 0.6f, top - h * 0.04f), Size(aw + pw * 1.2f, h * 0.06f), CornerRadius(h * 0.03f))

    // 挂在拱门下的迷你彩色数独格
    val g = aw * 0.72f
    val gx = ax - g / 2
    val gy = top + h * 0.09f
    drawLine(woodD, Offset(gx + g * 0.15f, top + h * 0.02f), Offset(gx + g * 0.15f, gy), 1.5.dp.toPx())
    drawLine(woodD, Offset(gx + g * 0.85f, top + h * 0.02f), Offset(gx + g * 0.85f, gy), 1.5.dp.toPx())
    val bR = if (n == 9) 3 else 2
    val bC = if (n == 4) 2 else 3
    val cell = g / n
    drawRect(Color.White, Offset(gx - 1.5.dp.toPx(), gy - 1.5.dp.toPx()), Size(g + 3.dp.toPx(), g + 3.dp.toPx()))
    for (r in 0 until n) for (c in 0 until n) {
        drawRect(
            pastel[((r / bR) + (c / bC) * 2 + accent) % 4],
            Offset(gx + c * cell, gy + r * cell), Size(cell, cell)
        )
    }
    for (k in 1 until n) {
        val thickLine = (k % bC == 0)
        drawLine(
            if (thickLine) Color(0xFF90A4AE) else Color.White, Offset(gx + k * cell, gy), Offset(gx + k * cell, gy + g),
            if (thickLine) 1.2.dp.toPx() else 0.6.dp.toPx()
        )
        val thickRow = (k % bR == 0)
        drawLine(
            if (thickRow) Color(0xFF90A4AE) else Color.White, Offset(gx, gy + k * cell), Offset(gx + g, gy + k * cell),
            if (thickRow) 1.2.dp.toPx() else 0.6.dp.toPx()
        )
    }
    if (contest) { // 比赛岛：拱门顶插一面红旗
        drawLine(woodD, Offset(ax, top - h * 0.04f), Offset(ax, top - h * 0.10f), 2.dp.toPx())
        val flag = Path().apply {
            moveTo(ax, top - h * 0.10f)
            lineTo(ax + w * 0.07f, top - h * 0.075f)
            lineTo(ax, top - h * 0.05f)
            close()
        }
        drawPath(flag, Color(0xFFE53935))
    }

    // 椰子树
    val tx = w * 0.72f
    val trunk = Path().apply {
        moveTo(tx, ground)
        quadraticBezierTo(tx + w * 0.05f, ground - h * 0.18f, tx - w * 0.01f, h * 0.17f)
    }
    drawPath(trunk, Color(0xFF8D5A2B), style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round))
    val topP = Offset(tx - w * 0.01f, h * 0.17f)
    listOf(-20f, 25f, 65f, 155f, 200f, 245f).forEach { ang ->
        rotate(ang, topP) {
            drawOval(Color(0xFF3FA34D), Offset(topP.x, topP.y - h * 0.025f), Size(w * 0.15f, h * 0.06f))
        }
    }
    drawCircle(Color(0xFF6D4C41), 3.dp.toPx(), Offset(topP.x - 3.dp.toPx(), topP.y + 6.dp.toPx()))
    drawCircle(Color(0xFF6D4C41), 3.dp.toPx(), Offset(topP.x + 3.dp.toPx(), topP.y + 7.dp.toPx()))

    // 草丛
    fun tuft(x: Float, y: Float) {
        val p = Path().apply {
            moveTo(x, y)
            lineTo(x + w * 0.012f, y - h * 0.07f)
            lineTo(x + w * 0.025f, y)
            lineTo(x + w * 0.037f, y - h * 0.06f)
            lineTo(x + w * 0.05f, y)
            close()
        }
        drawPath(p, Color(0xFF4CAF50))
    }
    tuft(w * 0.19f, ground + h * 0.02f)
    tuft(w * 0.57f, ground + h * 0.06f)
    tuft(w * 0.78f, ground + h * 0.05f)
}

// ───────────────────────── 数独课堂列表 ─────────────────────────

@Composable
fun LessonListScreen(env: AppEnv, onBack: () -> Unit, onOpen: (Int) -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(Color(0xFFF1F3F6)).systemBarsPadding()) {
        TopBar("数独课堂", "主菜单", onBack, env)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Lessons.all.forEach { l ->
                val best = env.prefs.best("lesson_${l.no}")
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                        .clickable { env.fb.click(); onOpen(l.no) }.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (l.no == 1) {
                        Canvas(Modifier.size(38.dp)) {
                            drawCircle(Blue)
                            val p = Path().apply {
                                moveTo(size.width * 0.40f, size.height * 0.30f)
                                lineTo(size.width * 0.72f, size.height * 0.50f)
                                lineTo(size.width * 0.40f, size.height * 0.70f)
                                close()
                            }
                            drawPath(p, Color.White)
                        }
                    } else {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(19.dp)).background(Color(0xFFE3EAF2)), contentAlignment = Alignment.Center) {
                            Text("${l.no}", fontWeight = FontWeight.Bold, color = Color(0xFF607D8B))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("第${l.no}节 ${l.title}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text(
                            if (best > 0) "✓ 已完成 · 最高分 $best" else "${l.n}×${l.n} · 未完成",
                            fontSize = 12.sp, color = if (best > 0) Color(0xFF43A047) else Color(0xFF90A4AE)
                        )
                    }
                    Text("›", fontSize = 26.sp, color = Color(0xFFB0BEC5))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
