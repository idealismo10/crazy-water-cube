package com.idealismo.watercube

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView

class MainActivity : ComponentActivity() {
    private val vm: WaterCubeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WaterCubeTheme(vm.themeMode) {
                WaterCubeRoot(vm, onExit = { finish() })
            }
        }
    }

    override fun onStop() {
        super.onStop()
        vm.onAppStop()
    }
}

@Composable
fun WaterCubeRoot(vm: WaterCubeViewModel, onExit: () -> Unit) {
    BackHandler {
        when {
            vm.dialog != null -> vm.dismissDialog()
            vm.codexOpen -> vm.closeCodex()
            vm.showIntro -> {
                vm.onAppStop()
                onExit()
            }
            else -> vm.onBackFromGame()
        }
    }

    LaunchedEffect(vm.exitRequested) {
        if (vm.exitRequested) {
            vm.consumeExitRequest()
            vm.onAppStop()
            onExit()
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (vm.showIntro) {
            IntroScreen(vm)
        } else {
            GameScreen(vm)
        }
        if (vm.codexOpen) {
            CodexScreen(vm)
        }
        DialogLayer(vm)
    }

    // 游戏中保持屏幕常亮；进入图鉴 / 弹层同样需要阅读，所以只要不在开场界面就常亮。
    // 退到后台由 onStop 自动存档并停止音效。
    val view = LocalView.current
    DisposableEffect(vm.showIntro) {
        view.keepScreenOn = !vm.showIntro
        onDispose { view.keepScreenOn = false }
    }
}
