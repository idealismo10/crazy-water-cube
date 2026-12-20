# 疯狂水立方 · Wear OS 原生版

给三星 Galaxy Watch5 Pro（SM-R920）和其他 Wear OS 3+ 手表用的原生客户端。
用 Kotlin + Jetpack Compose for Wear OS 重写界面，图鉴与所有滚动界面支持
**旋转表冠 / 物理表圈 / 触控表圈**滚动；棋盘继续用滑动操作。

界面采用 **Material 3 Expressive**（Compose for Wear OS 1.7.2 最新稳定版）：`MotionScheme.expressive()`
动效、大圆角 `Shapes`、`ScreenScaffold` + `TimeText` + `TransformingLazyColumn` + `ScrollIndicator`、
`Card` / `ListHeader`、`ButtonGroup` + `TextToggleButton`、`EdgeButton` 贴边主按钮，以及带按压
形变/弹簧的图标与标签控件。M3 Expressive 库本身支持 Wear OS 3+，所以**没有提高 minSdk**（仍为 30）。

- 规则引擎、词条池、配方、文案与手机网页版**同源**：都由 `src/game/*.ts` 生成（见下）。
- 存档 key 与 `JWC1.` 存档码与网页版兼容，手机 ↔ 手表可以手动搬进度。
- 不联网、不申请除震动外的运行时权限。

## 功能

- 完整游戏规则：4×4 棋盘、固定合成链、49 条图鉴、7 种特殊配方、传奇池、隐藏真通关、
  限时 / 永久增益（多个增益乘算叠加）、最多 20 步撤销、词条首次收录解释卡、假通关 / 真通关、
  传奇现世全屏弹层、结束判定、版本更新提示。
- v4.1.0 机制已同步：已收录词条抽取降权（×0.45、下限 0.15）、棋盘上等着配对的词条让伙伴加权
  （×3、封顶 8）、记赢赢只认记赢赢与「会成」（其余相撞只滑动不合）；版本更新提示带更新说明
  （如 v4.1.1「电脑端图鉴改版」）。
- 图鉴：合成链 / 词条两页，悬念规则与网页版一致（未收录不剧透、进度条不显示总数直到集齐、
  特殊产物首次触发前打码、传奇分区在记赢赢首次收集前整节隐藏）。
- 旋转输入：`ScalingLazyColumn` 自带 rotary 支持（`androidx.wear.compose.foundation.lazy`），
  开场、图鉴、所有弹层（解释卡 / 通关 / 关于 / 存档 / 导入编辑框）都能用表冠 / 触控表圈滚动；
  触控滑动始终可用。Watch5 Pro 没有物理旋转表圈，触控表圈在系统设置里可被用户关闭，
  所以**触控滚动是主路径，旋转是增强**。
- 触感：普通合成、特殊合成、通关、传奇现世、无效移动、结束各有不同震动；列表滚动的
  触感由 Wear Compose 自带 rotary 触感处理。
- 音效：沿用网页版的猫叫 / 失败音效（`res/raw/merge_sfx.mp3`、`over_sfx.mp3`，
  由 `src/ui/*-sfx.ts` 的内联 data URI 提取），SoundPool 按网页版同样的 rate 区分
  merge / special / win / truewin；失败音效与合成音效互斥。
- 常亮与存档：进入游戏（含图鉴 / 弹层）后保持屏幕常亮；退到后台 / 息屏由 `onStop`
  立刻落盘并停音；每步移动也同步落盘（SharedPreferences `commit()`）。
- Wear OS 能力：使用官方 `tiles` 1.6.2 + `protolayout-material3` 1.4.2 做 **瓷砖**
  （最高分 / 图鉴进度 / 继续游戏入口），`watchface-complications-data-source` 1.3.0 做
  **表盘复杂功能**（SHORT_TEXT，显示最高分，点按打开游戏）。
- 外观：跟随系统 / 浅色 / 深色三态（图鉴 → 关于 里切换），偏好写入 `jun2048.theme`。
- 返回：弹层 / 图鉴里返回是关闭；棋盘界面返回弹「要退出吗？」确认，避免手势误退。
- 存档导入导出：开场或图鉴里的「存档」入口；导出为可复制的 `JWC1.` 码，导入支持
  剪贴板粘贴或输入框输入。导入后直接重新载入内存数据（不需要像网页那样刷新页面）。

### 与网页版的差异（已知取舍）

- 未移植开发者模式 / 魔法码 `JWC1.DEV-2048`、开发者工具面板。
- 图鉴词条页是纵向卡片列表（不是网页的网格）；信息与悬念规则一致。
- 没有 ambient（息屏常亮）模式：游戏时靠 keep-awake，退到后台保存。
- 手机 ↔ 手表**自动**同步未做（需要手机端配套 App 走 Wear Data Layer）；当前用 `JWC1.` 手动搬。
- 存档码较长，在表上输入不友好；建议在手机网页版导出，再粘贴 / 抄到手表。
- 棋盘每格约 34dp（圆屏内接正方形限制），长词条（4 字 / OLD FIVE）自动缩字或分两行。

## 构建

需要：

- JDK 17+（本机用 JDK 21 验证）
- Android SDK Platform **37.2**（`compileSdkMinor = 2`）、Build-Tools 36.0.0
- 首次构建会由 Gradle Wrapper 下载 Gradle 9.9.4 与依赖

```bash
cd watch
./gradlew :core:test              # 41 个 JVM 用例：内容 / 引擎 / 存档 / 版本 / 差分向量
./gradlew :app:assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
```

> 本仓库在一台 arm64 Linux 环境（proot）里用 x86_64 的 aapt2 + qemu 用户态模拟完成过构建；
> 那种环境需要额外传 `-Pandroid.aapt2FromMavenOverride=/path/to/aapt2`；普通 x86_64 开发机不需要。
> 仓库里不提交 `local.properties` / 签名文件 / APK。

发布签名（可选；不配置时 release 输出未签名包）：

```bash
cd watch
keytool -genkeypair -keystore watercube-release.jks -alias watercube \
  -keyalg RSA -keysize 2048 -validity 10000
cat > signing.properties <<'EOF'
storeFile=watercube-release.jks
storePassword=你的密码
keyAlias=watercube
keyPassword=你的密码
EOF
./gradlew :app:assembleRelease
```

`watercube-release.jks` 与 `signing.properties` 都在 `watch/.gitignore` 里，不会入库。

## 内容同源：改了网页词条之后

手表端的词条 / 配方 / 文案 / 等级表不是手抄的，而是由 `scripts/export-watch-content.mjs`
从 `src/game/*.ts` 生成：

```bash
# 仓库根目录
npm run watch-content          # 生成 watch/core/.../ContentGenerated.kt 和 golden.json
node scripts/export-watch-content.mjs --check   # 校验生成物是否最新（CI 可用）
cd watch && ./gradlew :core:test               # 重新跑差分测试
```

- 加词条 / 配方 / 文案：只改 `src/game/`，再运行上面两条命令；若改了规则引擎本身
  （例如 v4.1.0 的动态抽取权重），还需要同步移植 `watch/core/.../Engine.kt` 与 `Content.kt`，
  golden 差分测试会对照 TS 引擎抓出偏差。
- 生成的 `ContentGenerated.kt`（包 `com.idealismo.watercube.core`）和
  `watch/core/src/test/resources/golden.json` 不要手改。

## 安装到三星 Galaxy Watch5 Pro

1. 手表开启开发者选项：设置 → 关于手表 → 软件版本连点 5 次；开发者选项里打开 ADB 调试 /
   无线调试（不同 One UI Watch 版本文字略有差异）。
2. 让电脑 / 手机与手表在同一 Wi-Fi，按手表显示的 IP / 端口 `adb connect`（Wear OS 3 一般是
   `:5555`；Wear OS 4/5 的无线调试需要 `adb pair`）。
3. `adb install -r watch/app/build/outputs/apk/release/app-release.apk`
4. 手表应用列表启动「疯狂水立方」；瓷砖在瓷砖栏里添加；表盘复杂功能在表盘编辑里选
   「疯狂水立方 · 最高分」。
5. 换签名要重装时先 `adb uninstall com.idealismo.watercube`——会清本机存档，先在
   游戏里导出 `JWC1.` 存档码。

`gradle.properties` 里没有机器相关的 SDK 路径；`local.properties` 由各自开发机填写
（`sdk.dir=/path/to/android-sdk`）。当前版本 `4.1.1-watch.2`（versionCode 4120，对应网页版 4.1.1）。

## 验证状态

- ✅ JVM：41 个 core 用例全绿（`--rerun-tasks`），含对照 TS 引擎的差分向量、v4.1.0 规则
  一 / 二 / 三专项断言、存档码、版本检测（含更新说明）、内容规模（33 + 7 + 9 = 49、权重和 66、
  签名 `jun|win|water|lec|liu`）。
- ✅ 构建：`:app:assembleDebug` / `:app:assembleRelease` 成功；APK 签名用 v2 校验通过；
  Lint 0 error（约 20 warning 多为依赖版本提示与故意关闭的滑动返回）。
- ✅ 手机冒烟测试（Android 17，**不是穿戴设备**，仅验证界面/逻辑启动）：v4.1.1-watch.2 的同一
  APK 装到手机上走通了新版 Material 3 Expressive 开场（`TimeText` / 按钮 / 卡片）、棋盘滑动与合成、
  新游戏确认弹层（EdgeButton 主按钮）、图鉴两页（TransformingLazyColumn / ButtonGroup /
  TextToggleButton / M3 卡片）、关于弹层、存档导入导出与剪贴板导入（含图鉴 6 条）、深浅色。
  测试后已从手机卸载；测试用剪贴板已清空。
- ⚠️ **尚未在真机（SM-R920）上安装目视验证**：手机无法替代圆屏。UI 圆屏尺寸与字体、
  触控表圈 / 旋转表冠滚动、震动强度、瓷砖与表盘复杂功能、表上输入体验仍需在手表上确认。
  真机遇到问题请按 `docs/手表版交接.md` 的排查顺序反馈。

## 目录

```
watch/
  settings.gradle.kts / build.gradle.kts / gradle.properties / gradlew
  core/                      纯 Kotlin JVM 规则层（可单测，不依赖 Android）
    src/main/kotlin/com/idealismo/watercube/core/
      Content.kt             手写数据模型与派生函数
      ContentGenerated.kt    自动生成（不要手改）
      Engine.kt              开局 / 移动 / 判负 / 存档 / 旧档迁移
      SaveTransfer.kt        JWC1 存档码
      Version.kt             版本更新检测
      Json.kt                数字 / JSON 辅助
    src/test/...             41 个用例 + golden.json 差分向量
  app/                       Wear OS 应用
    src/main/kotlin/com/idealismo/watercube/
      MainActivity.kt        入口 / 返回处理 / 常亮 / 退出
      WaterCubeViewModel.kt  状态机 / 移动管线 / 弹层队列 / 存档 / 导入导出
      GameScreen.kt          棋盘、HUD、底部栏、滑动、爱心粒子
      BoardTileView / TileFace 方块绘制与动画
      IntroScreen.kt         开场
      CodexScreen.kt         图鉴（合成链 / 词条两页，ScalingLazyColumn 支持旋转）
      DialogLayer.kt         全部弹层（ScalingLazyColumn 支持旋转）
      Common.kt              主题背景 / 按钮
      Theme.kt               水主题深浅色
      WatchStore.kt          SharedPreferences KV（沿用 jun2048.* key）
      GameAudio.kt           SoundPool 音效
      GameHaptics.kt         震动
      GameTileService.kt     Wear OS 瓷砖
      ScoreComplicationService.kt  表盘复杂功能
    src/main/res/raw/        从网页版内联音频提取的 mp3
```

更多约定（存档 key、生成链路、测试、已知风险）见 `docs/手表版交接.md`。
