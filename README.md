# 儿童数独训练（Android · Kotlin + Jetpack Compose + Material 3）

包名 `com.example.sudokukids`，minSdk 24 / targetSdk 35 / Java 17 / AGP 8.6.1 / Gradle 8.7 / Kotlin 1.9.24。
完全离线：运行时无任何联网依赖；所有界面（海岛、拱门、椰子树、棋盘、礼花、图标）均由 Canvas / Shape / 渐变 / Vector 代码绘制，无外部图片资源。

## 功能概览
- **主菜单**：「海岛闯关」「数独课堂」；音效 / 震动开关（SharedPreferences 持久化）。
- **lastRoute**：每次切换页面都会保存；重新打开 App 直接回到上次的关卡 / 课程 / 比赛。顶部有「返回主菜单 / 地图 / 课堂」按钮。
- **海岛闯关**：9 个错落的海岛（四宫入门、四宫进阶、六宫入门、六宫进阶、九宫入门、九宫基础、九宫进阶、不规则数独、比赛模拟）。
- **数独课堂**：12 节课，每节为固定种子生成的预设盘面（每次打开相同），起始盘面保证能演示该节技巧；
  半透明黄色遮罩圈出目标行/列/宫，橙圈标出关键格，目标格闪烁描边，并配文字说明；
  排除类技巧（区块排除、数对）会先显示“明白了，下一步”并标出可划掉的候选数 ×d；多节课「第一步强制按提示走」。
- **比赛模拟**：开局确认框 → 连续 5 题（4×4；6×6 2行3列宫；6×6 3行2列宫；6×6 异形；9×9）→ 总计时不重置、顶部显示「比赛 n/5」、
  不可跳过（必须答对才能“提交并进入下一题”，错误则加罚 15 秒并扣 150 分）→ 比赛中无单题礼花 → 第 5 题后 3 秒盛大礼花 +
  结算面板（总耗时、错误次数、总得分、破纪录高亮、「返回地图」「再赛一次」）。
- **引擎**：位掩码回溯 + MRV 求解器，挖空时逐格校验唯一解；异形宫通过“相邻格交换 + 连通性检查”随机生成；题目在后台协程生成。
- **计分**：关卡、课程、比赛分别持久化最高分。

## 目录结构
```
SudokuKids/
├─ .github/workflows/build-apk.yml
├─ build.gradle.kts / settings.gradle.kts / gradle.properties
└─ app/
   ├─ build.gradle.kts, proguard-rules.pro
   └─ src/main/
      ├─ AndroidManifest.xml
      ├─ res/ (strings.xml, themes.xml, drawable/ic_launcher.xml 矢量图标)
      └─ java/com/example/sudokukids/
         ├─ MainActivity.kt   单 Activity + 路由 + lastRoute 恢复
         ├─ Prefs.kt          SharedPreferences（路由、开关、最高分）
         ├─ Feedback.kt       ToneGenerator 音效 + 震动
         ├─ engine/ Sudoku.kt（生成/求解/异形宫）Hints.kt（教学提示引擎）Content.kt（关卡、课程、比赛题型）
         └─ ui/ Common.kt（顶栏/弹窗/礼花）Board.kt（棋盘/键盘/状态）MapScreens.kt（主菜单/海岛/课堂列表）
                LevelScreen.kt LessonScreen.kt ContestScreen.kt
```

## 上传到 GitHub 并构建 APK
1. 在 GitHub 新建一个空仓库（例如 `SudokuKids`）。
2. 把本目录**所有文件（含隐藏的 `.github` 文件夹）**上传/推送到仓库的 `main` 分支：
   ```bash
   git init && git add . && git commit -m "init"
   git branch -M main
   git remote add origin https://github.com/<你的用户名>/SudokuKids.git
   git push -u origin main
   ```
3. 推送到 `main` 会自动触发构建；也可打开仓库 **Actions → Build Debug APK → Run workflow** 手动触发。
4. 构建完成后，进入该次运行页面，在底部 **Artifacts** 下载 `SudokuKids-debug-apk`，解压得到 `app-debug.apk`，复制到手机安装（需允许“安装未知来源应用”）。

工作流使用 `gradle/actions/setup-gradle` 安装 Gradle 8.7，因此仓库中无需包含 gradle-wrapper.jar。
本地构建：安装 JDK 17 + Android SDK + Gradle 8.7，执行 `gradle assembleDebug`（或用 Android Studio 打开）。

## 默认假设
- 重新打开 App 恢复到“上次所在的关卡/课程/比赛”，普通关卡会生成新题（课程盘面固定；比赛重新进入时先显示确认框）。
- 音效使用系统 ToneGenerator（不同提示音区分 点击/填对/填错/完成）。
- 比赛得分 = max(0, 5000 − 总秒数×2 − 错误次数×150)，每次错误另加罚 15 秒；关卡/课程得分按用时与错误次数递减。
- 课堂“播放按钮”仅为样式（第 1 节），所有课程均直接进入互动盘面。
