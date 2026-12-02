package com.example.sudokukids

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.sudokukids.engine.Lessons
import com.example.sudokukids.engine.Levels
import com.example.sudokukids.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val env = AppEnv(applicationContext)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) { AppRoot(env) }
        }
    }
}

/**
 * 路由：menu / map / lessons / level:<id> / lesson:<no> / contest
 * 每次切换都写入 SharedPreferences 的 lastRoute，下次启动直接回到上次位置。
 */
@Composable
fun AppRoot(env: AppEnv) {
    var route by remember { mutableStateOf(env.prefs.lastRoute) }
    fun go(r: String) {
        route = r
        env.prefs.lastRoute = r
    }

    val r = route
    when {
        r == "map" -> MapScreen(env, onBack = { go("menu") }, onOpen = { id ->
            go(if (id == Levels.CONTEST_ID) "contest" else "level:$id")
        })
        r == "lessons" -> LessonListScreen(env, onBack = { go("menu") }, onOpen = { go("lesson:$it") })
        r == "contest" -> ContestScreen(env, onBack = { go("map") })
        r.startsWith("level:") -> {
            val lv = Levels.all.firstOrNull { it.id == r.substringAfter(":").toIntOrNull() }
            if (lv != null) key(lv.id) { LevelScreen(env, lv, onBack = { go("map") }) }
            else MainMenu(env, { go("map") }, { go("lessons") })
        }
        r.startsWith("lesson:") -> {
            val ls = Lessons.all.firstOrNull { it.no == r.substringAfter(":").toIntOrNull() }
            if (ls != null) key(ls.no) {
                LessonScreen(env, ls, onBack = { go("lessons") }, onNext = {
                    if (ls.no < Lessons.all.size) go("lesson:${ls.no + 1}") else go("lessons")
                })
            } else MainMenu(env, { go("map") }, { go("lessons") })
        }
        else -> MainMenu(env, { go("map") }, { go("lessons") })
    }
}
