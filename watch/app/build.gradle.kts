import java.util.Properties

plugins {
    id("com.android.application")
    // AGP 9 起内置 Kotlin 支持，不需要再应用 kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// 可选：在仓库根目录（watch/）放 signing.properties 即可给 release 签名。
// 内容：storeFile / storePassword / keyAlias / keyPassword。
// 没有这个文件时 release 仍可构建，但产物是未签名包（供个人构建者使用）。
val signingPropsFile = rootProject.file("signing.properties")
val signingProps = Properties().apply {
    if (signingPropsFile.isFile) {
        signingPropsFile.inputStream().use { load(it) }
    }
}
val hasReleaseSigning = signingPropsFile.isFile &&
    !signingProps.getProperty("storeFile").isNullOrBlank()

android {
    namespace = "com.idealismo.watercube"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.idealismo.watercube"
        minSdk = 30
        targetSdk = 36
        versionCode = 4120
        versionName = "4.1.1-watch.2"
        // 三星手表（SM-R920 等）与 Wear OS 3+ 都是 arm64-v8a / armeabi-v7a；不限制 ABI。
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(signingProps.getProperty("storeFile"))
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(project(":core"))

    // Wear Compose 1.7.2 配套 Compose 1.10.0（不跟 BOM 走，避免与手表库错位）
    implementation("androidx.compose.ui:ui:1.10.0")
    implementation("androidx.compose.foundation:foundation:1.10.0")
    implementation("androidx.compose.runtime:runtime:1.10.0")
    implementation("androidx.compose.animation:animation:1.10.0")
    implementation("androidx.wear.compose:compose-material3:1.7.2")
    implementation("androidx.wear.compose:compose-foundation:1.7.2")

    implementation("androidx.activity:activity-compose:1.12.2")
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")

    // Wear OS 系统能力：瓷砖（Tile）与复杂功能（Complication）
    implementation("androidx.wear.tiles:tiles:1.6.2")
    implementation("androidx.wear.tiles:tiles-material:1.6.2")
    implementation("androidx.wear.protolayout:protolayout:1.4.2")
    implementation("androidx.wear.protolayout:protolayout-material3:1.4.2")
    implementation("androidx.wear:wear:1.4.0")
    implementation("androidx.wear.watchface:watchface-complications-data-source-ktx:1.3.0")

    debugImplementation("androidx.compose.ui:ui-tooling:1.10.0")
    debugImplementation("androidx.compose.ui:ui-tooling-preview:1.10.0")

    testImplementation(kotlin("test"))
}
