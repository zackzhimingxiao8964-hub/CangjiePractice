// 要 import：build script 入面 `java` 係 java {} 嗰個 extension，寫全名 java.util… 會認錯
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// 版本喺 gradle.properties 一個位定曬（CJ_VERSION），Android 同桌面兩邊攞同一條數。
val appVersion = providers.gradleProperty("CJ_VERSION").get()
val versionParts = appVersion.split(".").map { it.toIntOrNull() ?: -1 }
require(versionParts.size == 3 && versionParts.none { it < 0 || it > 99 }) {
    "CJ_VERSION 要寫成「主.次.修」，每段 0–99（例如 1.9.0），而家係「$appVersion」"
}

/**
 * 簽名設定。密碼**唔可以**寫喺 gradle.properties —— 嗰個檔跟源碼一齊派出去。
 * 次序：根目錄嘅 signing.properties（.gitignore 咗）→ 環境變數 → -P 參數。
 * 經 providers 讀，組態快取先追蹤得到個檔改咗。
 */
val signingProps: Properties = Properties().apply {
    val text = providers.fileContents(rootProject.layout.projectDirectory.file("signing.properties")).asText.orNull
    if (text != null) load(text.reader())
}

fun signingValue(key: String): String? =
    signingProps.getProperty(key)
        ?: providers.environmentVariable(key).orNull
        ?: providers.gradleProperty(key).orNull

android {
    namespace = "com.cangjie.practice"
    compileSdk { version = release(libs.versions.androidSdk.get().toInt()) { minorApiLevel = libs.versions.androidMinor.get().toInt() } }
    buildToolsVersion = libs.versions.androidBuildTools.get()

    defaultConfig {
        applicationId = "com.cangjie.practice"
        minSdk = libs.versions.androidMin.get().toInt()
        targetSdk = libs.versions.androidSdk.get().toInt()
        versionName = appVersion
        // versionCode 由版本號砌返出嚟（1.9.0 → 10900），咁就唔會出現「改咗
        // versionName 唔記得加 versionCode，部機當同一個版本唔肯升級」。
        // 舊版係人手加上去嘅 9，10900 大過佢，升得返。
        val (major, minor, patch) = versionParts
        versionCode = major * 10_000 + minor * 100 + patch
    }

    signingConfigs {
        create("release") {
            val store = signingValue("CJ_STORE_FILE")
            if (store != null && rootProject.file(store).exists()) {
                storeFile = rootProject.file(store)
                storePassword = signingValue("CJ_STORE_PASSWORD")
                keyAlias = signingValue("CJ_KEY_ALIAS")
                keyPassword = signingValue("CJ_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // 冇 keystore（例如由源碼包自己 build）就出未簽名嘅 APK，唔好成個 build 失敗
            signingConfigs.getByName("release").takeIf { it.storeFile != null }?.let { signingConfig = it }
            // R8：Compose 淨係用得着嘅 composable 先入 APK，慳 dex 又慳執行時嘅類別載入。
            // 規則見 proguard-rules.pro —— 呢個 app 冇反射，所以只需要極少量 keep。
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.jvmTarget.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.jvmTarget.get())
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.fromTarget(libs.versions.jvmTarget.get()))
        }
    }
    buildFeatures {
        compose = true
        // 冇用到 BuildConfig／resValues／shaders，閂咗就唔會生成同打包
        buildConfig = false
        resValues = false
        shaders = false
    }
    packaging {
        resources.excludes += "/META-INF/*.version"
        resources.excludes += "DebugProbesKt.bin"
        // 字型檔保持未壓縮，執行時可以直接 mmap，唔使將二十幾 MB 讀入記憶體
        jniLibs.useLegacyPackaging = false
    }
    androidResources {
        noCompress += listOf("dbz", "ttf", "otf")
    }
    // 打包資訊區塊（依賴清單）唔上 Play，唔使佢
    dependenciesInfo {
        includeInApk = true
        includeInBundle = true
    }
}

/**
 * 出貨用：build 完 release APK 就抄一份落 `apk/`，檔名帶住版本
 * （`apk/倉頡練習-1.9.0.apk`）。同桌面版嘅 `packageDeb`／`packageMsi` 對齊 ——
 * 三個平台都係一句 gradle 出一個帶版本號嘅安裝檔，唔使再自己抄自己改名。
 */
tasks.register<Copy>("packageApk") {
    // 攞落嚟做本地變數：rename 嗰個 lambda 唔可以捉住成個 build script，
    // 唔係組態快取會嗌「cannot serialize Gradle script object references」。
    val apkName = "倉頡練習-$appVersion.apk"
    group = "distribution"
    description = "將簽好名嘅 release APK 抄去 apk/$apkName"
    dependsOn("assembleRelease", ":verifyReleaseData")
    from(layout.buildDirectory.dir("outputs/apk/release")) { include("*.apk") }
    val apkDir = rootProject.layout.projectDirectory.dir("apk").asFile
    val releaseApkDir = layout.buildDirectory.dir("outputs/apk/release").get().asFile
    into(apkDir)
    rename { apkName }
    doFirst {
        val releaseApks = releaseApkDir.listFiles { f -> f.extension == "apk" }.orEmpty()
        check(releaseApks.size == 1 && !releaseApks.single().name.contains("unsigned")) {
            "Refusing to publish an unsigned or ambiguous APK. Configure CJ_STORE_FILE and signing credentials."
        }
    }
}

dependencies {
    // App 嘅正身（連成個 UI）喺 :shared，兩個平台共用；呢個 module 剩返個 Android 外殼。
    implementation(project(":shared"))
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    debugImplementation(libs.compose.ui.tooling)
}
