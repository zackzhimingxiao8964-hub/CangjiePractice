import org.jetbrains.compose.desktop.application.dsl.TargetFormat
// 要 import：喺 build script 入面 `java` 係 java {} 嗰個 extension，寫全名 java.security… 會認錯
import java.security.MessageDigest

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

// 同 :app 攞同一條版本號（gradle.properties 嘅 CJ_VERSION）
val appVersion = providers.gradleProperty("CJ_VERSION").get()

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.fromTarget(libs.versions.jvmTarget.get())) }
}
java {
    sourceCompatibility = JavaVersion.toVersion(libs.versions.jvmTarget.get())
    targetCompatibility = JavaVersion.toVersion(libs.versions.jvmTarget.get())
}

sourceSets {
    main {
        // 碼表同三款字型同 Android 版共用同一批檔案，唔另外抄一份入 repo。
        // 打包嗰陣會入到 jar 度，行時再解出嚟（見 :shared 嘅 platform）。
        resources.srcDir(rootProject.file("app/src/main/assets"))
        // 視窗左上角個圖標同打包用嘅圖標係同一批檔（tools/make_icons.py 生成）。
        // 淨係 icon.png 要入 jar 畀 Main.kt 讀；.ico／.icns 係 jpackage 嘅嘢。
        resources.srcDir(rootProject.file("desktop/icons"))
        resources.exclude("*.ico", "*.icns")
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.jb.compose.ui)
    implementation(libs.jb.compose.foundation)
    implementation(libs.jb.material3)
}

// Only the Skiko runtime is host-specific; compile the shared JVM application once,
// and resolve the Linux native runtime explicitly for the portable Linux package.
val linuxNativeRuntime = configurations.create("linuxNativeRuntime")
dependencies {
    add(linuxNativeRuntime.name, "org.jetbrains.skiko:skiko-awt-runtime-linux-x64:${libs.versions.skiko.get()}")
}

tasks.register<Sync>("exportLinuxRuntime") {
    group = "distribution"
    description = "Export current JVM application and Linux x64 native runtime for tools/package_linux.py"
    dependsOn(tasks.named("jar"), ":verifyReleaseData")
    from(configurations.runtimeClasspath) {
        exclude("skiko-awt-runtime-windows-*", "skiko-awt-runtime-macos-*", "skiko-awt-runtime-all-*")
    }
    from(linuxNativeRuntime) { include("skiko-awt-runtime-linux-x64-*.jar") }
    from(tasks.named("jar"))
    // AndroidX and JetBrains can publish distinct artifacts with the same basename.
    // Preserve both when their bytes differ; deduplicate only byte-identical inputs.
    filesMatching("*.jar") {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { stream ->
            val buffer = ByteArray(65536)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val suffix = digest.digest().joinToString("") { "%02x".format(it) }.take(16)
        name = "${file.nameWithoutExtension}-$suffix.jar"
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    into(layout.buildDirectory.dir("release/linux-libs"))
}

val prepareWindowsLauncher = tasks.register<Exec>("prepareWindowsLauncher") {
    group = "distribution"
    description = "Enable process-local UTF-8 for Unicode installation paths before signing/packaging"
    dependsOn("createDistributable")
    onlyIf { System.getProperty("os.name").lowercase().contains("win") }
    val script = rootProject.layout.projectDirectory.file("tools/windows_launcher.py")
    val manifest = layout.projectDirectory.file("src/windows/launcher.manifest")
    inputs.files(script, manifest)
    commandLine(
        providers.environmentVariable("CJ_PYTHON").orElse("python").get(), script.asFile.absolutePath,
        layout.buildDirectory.file("compose/binaries/main/app/CangjiePractice/CangjiePractice.exe").get().asFile.absolutePath,
        "--manifest-if-missing", manifest.asFile.absolutePath
    )
}

tasks.register<Copy>("packageWindowsInstallers") {
    group = "distribution"
    description = "Build and collect the current Windows EXE and MSI installers"
    dependsOn("packageExe", "packageMsi")
    val output = layout.buildDirectory.dir("compose/binaries/main")
    val names = listOf("CangjiePractice-$appVersion.exe", "CangjiePractice-$appVersion.msi")
    from(output.map { it.dir("exe") }) { include(names[0]) }
    from(output.map { it.dir("msi") }) { include(names[1]) }
    into(rootProject.layout.projectDirectory.dir("dist"))
    doFirst {
        check(System.getProperty("os.name").lowercase().startsWith("windows"))
        check(names.all { output.get().file("${it.substringAfterLast('.')}/$it").asFile.isFile }) {
            "Missing versioned Windows installers"
        }
    }
}

tasks.register<Zip>("packageWindowsDist") {
    group = "distribution"
    description = "Self-contained Windows x64 executable and runtime in a portable ZIP"
    dependsOn(prepareWindowsLauncher)
    archiveFileName.set("CangjiePractice-$appVersion-windows-x64.zip")
    destinationDirectory.set(rootProject.layout.projectDirectory.dir("dist"))
    from(layout.buildDirectory.dir("compose/binaries/main/app"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    doFirst { check(System.getProperty("os.name").lowercase().contains("win")) }
}

/**
 * 桌面版行（同打包入安裝檔）嘅 JRE：跟版本目錄嘅穩定版（JDK 27）。
 *
 * Kotlin／Java 仲係出 JVM 21 bytecode（同 Android 一樣），但係行嗰個 JVM 越新越好：
 * JDK 25 嘅 compact object headers（JEP 519）令 Compose 嗰大堆細物件慳一成幾記憶體，
 * 開 App 亦快啲。個 JDK 由 Gradle toolchain 自己搵（/usr/lib/jvm、SDKMAN… 都認得），
 * 部機冇指定版本就退返用行緊 Gradle 嗰個 JDK，照樣出到安裝檔。
 */
val runtimeJdk: JavaLauncher? = listOf(
    // 打包會將成個 JRE 抄入安裝檔再派出去，所以優先揀 OpenJDK 系嘅發行版，
    // 唔好靜靜雞將 Oracle JDK（另一套授權條款）包咗入去；真係冇先至同一 Java 版本都得
    JvmVendorSpec.ADOPTIUM, JvmVendorSpec.matching("Debian"), JvmVendorSpec.matching("Red Hat"),
    JvmVendorSpec.AZUL, JvmVendorSpec.AMAZON, JvmVendorSpec.BELLSOFT, JvmVendorSpec.MICROSOFT, null
).firstNotNullOfOrNull { vendorSpec ->
    runCatching {
        javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(libs.versions.runtimeJdk.get().toInt()))
            if (vendorSpec != null) vendor.set(vendorSpec)
        }.get()
    }.getOrNull()
}

compose.desktop {
    application {
        mainClass = "com.cangjie.practice.desktop.MainKt"
        runtimeJdk?.let { javaHome = it.metadata.installationPath.asFile.absolutePath }

        /*
         * Skiko（Compose 個繪圖層）要 System.load() 佢自己隻 native library。
         * 由 JEP 472 開始，JVM 每次見到呢啲「受限方法」都會喺 stderr 嘈四行：
         *
         *   WARNING: A restricted method in java.lang.System has been called
         *   WARNING: java.lang.System::load has been called by org.jetbrains.skiko.LibraryLoader …
         *   WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning …
         *   WARNING: Restricted methods will be blocked in a future release unless native access is enabled
         *
         * 最後嗰句唔係嚇你 —— 將來嘅 JDK 會直接**封鎖**，冇呢個 flag 就開唔到 App。
         * 所以呢個 flag 唔淨只係收聲，係擺定。`jvmArgs` 兩邊都算數：`:desktop:run`
         * 直接加落去，jpackage 就寫入安裝好之後嗰個 .cfg。
         */
        jvmArgs += "--enable-native-access=ALL-UNNAMED"
        // macOS：視窗外框（標題列、捲軸）跟系統嘅淺色／深色行，
        // 唔會出現 App 入面係深色、個窗框仲係白色嘅甩漏
        jvmArgs += "-Dapple.awt.application.appearance=system"
        // 物件頭由 12 byte 縮到 8 byte（JDK 25 起係正式功能）。舊 JDK 唔識呢個 flag 會開唔到，
        // 所以淨係用緊 25 或以上先加
        if ((runtimeJdk?.metadata?.languageVersion?.asInt() ?: JavaVersion.current().majorVersion.toInt()) >= 25) {
            jvmArgs += "-XX:+UseCompactObjectHeaders"
        }
        nativeDistributions {
            // 每個格式淨係喺自己嗰個系統上面 build 得到（Compose 只會喺對應系統
            // 開對應嘅 task）：Linux 出 packageDeb／createDistributable、
            // Windows 出 packageMsi、macOS 出 packageDmg。
            targetFormats(
                TargetFormat.Deb,       // Linux 安裝檔（Debian／Ubuntu／Kali）
                TargetFormat.Rpm,       // Linux 安裝檔（Fedora／openSUSE），部機要有 rpmbuild
                TargetFormat.AppImage,  // jpackage 個 app-image：一個唔使裝、直接行嘅目錄
                TargetFormat.Msi,       // Windows 安裝檔
                TargetFormat.Exe,
                TargetFormat.Dmg,       // macOS 磁碟映像
            )
            packageName = "CangjiePractice"
            packageVersion = appVersion
            description = "Cangjie input method practice"
            vendor = "CangjiePractice"

            linux {
                // deb 個套件名要細楷 ASCII，同資料夾 ~/.local/share/cangjie-practice 對齊
                packageName = "cangjie-practice"
                iconFile.set(project.file("icons/icon.png"))
                menuGroup = "Education"
                appCategory = "Education"
                shortcut = true
            }
            windows {
                iconFile.set(project.file("icons/icon.ico"))
                menuGroup = "Cangjie Practice"
                // 「開始」餐單同桌面都擺個捷徑，裝嗰陣揀得位置
                menu = true
                shortcut = true
                dirChooser = true
                // 裝落使用者自己個 profile，唔使 admin 權限
                perUserInstall = true
                // 升級靠呢個 UUID 認返係同一隻 app（換咗就會變成裝多一份），
                // 由 com.cangjie.practice 生出嚟，唔好改。
                upgradeUuid = "aa892cdd-3c98-5c35-adad-9ba536a5f9f7"
            }
            macOS {
                iconFile.set(project.file("icons/icon.icns"))
                bundleID = "com.cangjie.practice"
                appCategory = "public.app-category.education"
            }
        }
    }
}

tasks.matching { it.name in setOf("packageExe", "packageExeImpl", "packageMsi", "packageMsiImpl") }
    .configureEach { dependsOn(prepareWindowsLauncher) }

/**
 * Linux 出貨：deb、rpm 同免安裝版（tar.gz，自帶 JRE）一次過出齊，抄去 `dist/`，
 * 再寫一份 `SHA256SUMS.txt`（`apk/` 入面同版本嗰個 APK、`dist/` 嘅源碼包都計埋）。
 *
 * 同 `:app:packageApk` 對齊：兩個平台都係一句 gradle、同一條版本號出齊。
 * 兩邊一齊出就行根目錄嘅 `./gradlew packageAll`。rpm 要部機有 `rpmbuild`，
 * tar.gz 用系統個 `tar`（要保留執行權限），所以呢個 task 淨係喺 Linux 行。
 */
tasks.register("packageLinuxDist") {
    group = "distribution"
    description = "deb、rpm、tar.gz 一次過出齊，抄去 dist/ 連 SHA256SUMS.txt"
    dependsOn("packageDeb", "packageRpm", "createDistributable")
    // 同一次 build 有出 APK／源碼包嘅話，等佢哋出埋先計 checksum
    mustRunAfter(":app:packageApk", ":packageSource")

    // 全部攞落本地變數：doLast 唔可以捉住成個 build script（組態快取）
    val version = appVersion
    val binaries = layout.buildDirectory.dir("compose/binaries/main").get().asFile
    val dist = rootProject.layout.projectDirectory.dir("dist").asFile
    val apk = rootProject.layout.projectDirectory.file("apk/倉頡練習-$appVersion.apk").asFile
    val src = rootProject.layout.projectDirectory.file("dist/倉頡練習-$appVersion-src.tar.gz").asFile

    doLast {
        dist.mkdirs()
        fun pick(dir: String, match: (String) -> Boolean): File =
            File(binaries, dir).listFiles()?.singleOrNull { match(it.name) }
                ?: error("喺 $binaries/$dir 搵唔到 $version 嘅安裝檔")
        val deb = pick("deb") { it.endsWith("_${version}_amd64.deb") }
        val rpm = pick("rpm") { it.contains("-$version-") && it.endsWith(".rpm") }
        deb.copyTo(File(dist, deb.name), overwrite = true)
        rpm.copyTo(File(dist, rpm.name), overwrite = true)

        val tgz = File(dist, "cangjie-practice-$version-linux-x64.tar.gz")
        val image = File(binaries, "app").listFiles()?.singleOrNull {
            it.isDirectory && it.name in setOf("cangjie-practice", "CangjiePractice") && File(it, "bin").isDirectory
        } ?: error("Expected a single Linux application image with a bin directory")
        val tar = ProcessBuilder("tar", "czf", tgz.absolutePath, "-C", image.parent, image.name)
            .inheritIO().start()
        check(tar.waitFor() == 0) { "tar 打包失敗" }

        // 格式同 sha256sum 一樣（「雜湊  檔名」），喺 dist/ 度行 `sha256sum -c SHA256SUMS.txt` 驗得返
        val entries = listOf(rpm.name, deb.name, tgz.name).map { File(dist, it) to it } +
            (if (src.exists()) listOf(src to src.name) else emptyList()) +
            (if (apk.exists()) listOf(apk to "../apk/${apk.name}") else emptyList())
        val sums = entries.joinToString("") { (f, label) ->
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { input ->
                val buf = ByteArray(1 shl 16)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) } + "  " + label + "\n"
        }
        File(dist, "SHA256SUMS.txt").writeText(sums)
        println(sums)
    }
}
