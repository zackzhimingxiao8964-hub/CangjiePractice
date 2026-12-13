import java.util.Properties
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

/**
 * 版本號一個位定曬（gradle.properties 嘅 CJ_VERSION），連共用碼都由呢度攞
 * —— 備份檔要寫低係邊個版本整嘅，關於視窗又要顯示。`:app` 閂咗 BuildConfig，
 * 桌面又冇呢樣嘢，所以自己生一個細細哋嘅 Kotlin 檔，兩個平台一齊用。
 */
val appVersion = providers.gradleProperty("CJ_VERSION")
val generateAppInfo = tasks.register("generateAppInfo") {
    val version = appVersion
    val outDir = layout.buildDirectory.dir("generated/appinfo")
    val manifest = rootProject.layout.projectDirectory.file("gradle/assets.properties").asFile
    inputs.file(manifest)
    inputs.property("version", version)
    outputs.dir(outDir)
    doLast {
        val f = outDir.get().file("com/cangjie/practice/AppInfo.kt").asFile
        f.parentFile.mkdirs()
        val assets = Properties().apply { manifest.inputStream().use { load(it) } }
        val fonts = assets.stringPropertyNames().filter { it.startsWith("fonts/") }.sorted().joinToString(", ") {
            "\"" + it.substringAfter("/") + "\" to \"" + assets.getProperty(it) + "\""
        }
        f.writeText(
            """|// 由 shared/build.gradle.kts 生成，唔好手改。版本喺 gradle.properties 嘅 CJ_VERSION。
               |package com.cangjie.practice
               |
               |object AppInfo {
               |    const val NAME: String = "倉頡練習"
               |    const val VERSION: String = "${version.get()}"
               |    const val DICTIONARY_VERSION = "${assets.getProperty("db.version")}"
               |    const val DICTIONARY_BYTES = ${assets.getProperty("db.rawSize")}L
               |    const val DICTIONARY_SHA256 = "${assets.getProperty("db.rawSha256")}"
               |    val FONT_DIGESTS = mapOf($fonts)
               |}
               |""".trimMargin()
        )
    }
}

kotlin {
    // AGP 9.4 將 `androidLibrary {}` 改名做 `android {}`（舊名 deprecated）
    android {
        namespace = "com.cangjie.practice.shared"
        compileSdk { version = release(libs.versions.androidSdk.get().toInt()) { minorApiLevel = libs.versions.androidMinor.get().toInt() } }
        minSdk = libs.versions.androidMin.get().toInt()
        compilerOptions { jvmTarget.set(JvmTarget.fromTarget(libs.versions.jvmTarget.get())) }
    }
    jvm("desktop") {
        compilerOptions { jvmTarget.set(JvmTarget.fromTarget(libs.versions.jvmTarget.get())) }
    }

    compilerOptions {
        // K2 嘅額外檢查（多餘嘅型別轉換、冇用嘅變數…），而家一條警告都冇，保持住
        freeCompilerArgs.add("-Wextra")
    }

    /*
     * Android 同 desktop 兩邊都係 JVM，所以 App 嘅正身唔放 commonMain 而係放 jvmCommonMain：
     * 咁 java.io.File、SimpleDateFormat、Calendar、GZIPInputStream 呢啲照用得，
     * 唔使為咗遷就一個假設會有 iOS／wasm 嘅 commonMain 而改寫（呢個 App 唔會有）。
     * 真正兩邊唔同嘅嘢（設定儲存、檔案位置、字型、動態色、SQLite driver）
     * 就用 expect/actual，見 platform/Platform.kt。
     *
     * 以前係人手 `dependsOn`，Kotlin 會嘈「Default Kotlin Hierarchy Template Not Applied Correctly」
     * （而且 Gradle 10 會取消 `by creating` 嗰種寫法）。而家行官方嘅 hierarchy template，
     * 自己加一個 jvmCommon 組：androidMain、desktopMain 自動掛喺 jvmCommonMain 下面。
     */
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("jvmCommon") {
                withJvm()
                withCompilations { it.platformType == KotlinPlatformType.androidJvm }
            }
        }
    }

    sourceSets {
        getByName("jvmCommonMain") {
            kotlin.srcDir(generateAppInfo)
            dependencies {
                implementation(libs.jb.compose.runtime)
                implementation(libs.jb.compose.foundation)
                implementation(libs.jb.compose.ui)
                // Expressive：androidx 個 material3 1.5 喺 desktop 得 jvmStubs（行起上嚟會拋
                // 錯），所以兩邊一齊行 JetBrains 個 port，API 對得返 androidx 1.5。
                implementation(libs.jb.material3)
                implementation(libs.jb.material3.adaptive.navigation.suite)
                implementation(libs.jb.adaptive)
                implementation(libs.jb.adaptive.layout)
                implementation(libs.jb.adaptive.navigation3)
                // nav3：runtime 係 androidx 自己出嘅 KMP（有真 desktop target）；
                // ui（NavDisplay）androidx 側仲係 jvmStubs，所以行 JetBrains 個 port。
                implementation(libs.navigation3.runtime)
                implementation(libs.jb.navigation3.ui)
                implementation(libs.jb.lifecycle.viewmodel.compose)
                implementation(libs.jb.icons.extended)
                implementation(libs.sqlite)
            }
        }
        getByName("androidMain") {
            dependencies {
                implementation(libs.core.ktx)
                implementation(libs.activity.compose)
                implementation(libs.lifecycle.runtime.compose)
                implementation(libs.sqlite.framework)
            }
        }
        getByName("desktopMain") {
            dependencies {
                // Compose 1.13 supplies all desktop natives through the explicit UI dependency.
                implementation(libs.jb.compose.ui)
                // 桌面冇系統 SQLite，用捆綁嗰個（自帶 native library）
                implementation(libs.sqlite.bundled)
                // Dispatchers.Main：桌面上就係 Swing 個 EDT。viewModelScope 預設行 Main，
                // 冇呢個就一開機拋「Module with the Main dispatcher is missing」。
                implementation(libs.coroutines.swing)
            }
        }
        // 測試行喺桌面 target 度（兩個平台共用同一份碼，測一次就夠），
        // 而且同 desktopMain 係同一個 module，所以 internal 嘅嘢（SettingsStore
        // 個構造式、openProgressDb）都掂得到，唔使為咗測試放寬可見性。
        getByName("desktopTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.sqlite.bundled)
            }
        }
    }
}

// 測試用 sqlite-bundled，佢會 System.loadLibrary() 自己隻 native library。同桌面版一樣
// 開 native access（見 desktop/build.gradle.kts），唔係每次行測試都嘈四行 WARNING，
// 將來嘅 JDK 仲會直接封鎖。
tasks.withType<Test>().configureEach {
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    // Exercise the shipped resource paths without touching a learner's profile.
    classpath += files(rootProject.layout.projectDirectory.dir("app/src/main/assets"))
    systemProperty("cangjie.dataDir", layout.buildDirectory.dir("test-profile").get().asFile.absolutePath)
}
