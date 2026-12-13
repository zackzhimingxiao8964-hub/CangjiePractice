import java.security.MessageDigest
import java.util.Properties

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.multiplatform) apply false
}

tasks.register("verifyReleaseData") {
    group = "verification"
    description = "Verify the pinned release dictionary and all bundled fonts"
    val manifest = layout.projectDirectory.file("gradle/assets.properties").asFile
    val assets = layout.projectDirectory.dir("app/src/main/assets").asFile
    inputs.file(manifest)
    inputs.file(assets.resolve("cangjie.dbz"))
    inputs.dir(assets.resolve("fonts"))
    doLast {
        val values = Properties().apply { manifest.inputStream().use { load(it) } }
        val names = values.stringPropertyNames().filter { it.startsWith("fonts/") }.toSet()
        check(names.size >= 3 && names == assets.resolve("fonts").listFiles().orEmpty().map { "fonts/${it.name}" }.toSet())
        val buffer = ByteArray(65536)
        for (name in names + "cangjie.dbz") {
            val digest = MessageDigest.getInstance("SHA-256")
            assets.resolve(name).inputStream().use { input ->
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            check(digest.digest().joinToString("") { "%02x".format(it) } == values.getProperty(name)) {
                "Release asset changed: $name. Run the dictionary and font audits before updating the manifest."
            }
        }
    }
}

/**
 * 一句出齊兩個平台：Android APK（`apk/`）同 Linux 安裝檔（`dist/`，連 SHA256SUMS.txt），
 * 版本一律係 gradle.properties 嘅 CJ_VERSION —— 唔會再出現手機版同桌面版唔係同一份碼。
 * Windows msi／macOS dmg 要喺嗰個系統度行 `:desktop:packageMsi`／`packageDmg`（jpackage 唔跨平台）。
 */
tasks.register("packageAll") {
    group = "distribution"
    description = "打包 APK、目前平台嘅桌面版同源碼"
    dependsOn(":shared:desktopTest", ":app:lintRelease", ":app:packageApk", "packageSource")
    val host = System.getProperty("os.name").lowercase()
    if (host.contains("linux")) dependsOn(":desktop:packageLinuxDist")
    else if (host.contains("win")) dependsOn(":desktop:packageWindowsDist")
    else if (host.contains("mac")) dependsOn(":desktop:packageDmg")
}

/**
 * 源碼包：`dist/倉頡練習-<版本>-src.tar.gz`。淨係收版本控制應該有嘅嘢 ——
 * build 出嚟嘅嘢、`tools/data/` 嗰幾十 MB 原始資料（`tools/fetch_sources.sh` 攞得返）、
 * keystore 同 `signing.properties`（簽名密碼）、`local.properties`（本機 SDK 路徑）一律唔入。
 * 碼表（`cangjie.dbz`）同兩隻字型照入：冇佢哋 build 唔到，而重新生成要成套原始資料。
 *
 * 唔保留檔案時間、檔案次序固定：同一份源碼打包兩次出嚟一模一樣，checksum 對得返。
 */
tasks.register<Tar>("packageSource") {
    dependsOn("verifyReleaseData")
    group = "distribution"
    description = "出源碼包去 dist/，唔入 build 輸出、原始資料同簽名"
    val version = providers.gradleProperty("CJ_VERSION").get()
    archiveFileName.set("倉頡練習-$version-src.tar.gz")
    destinationDirectory.set(layout.projectDirectory.dir("dist"))
    compression = Compression.GZIP
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    // 打包唔會跟返檔案系統嘅權限：一律 644，腳本自己標返可以執行，唔係解壓出嚟 ./gradlew 行唔到
    filePermissions { unix("rw-r--r--") }
    dirPermissions { unix("rwxr-xr-x") }
    filesMatching(listOf("**/gradlew", "**/*.sh")) { permissions { unix("rwxr-xr-x") } }
    into("cangjie-practice-$version") {
        from(layout.projectDirectory) {
            // Never sweep arbitrary root files or an old archive containing local signing data.
            include(
                "gradlew", "gradlew.bat", "gradle.properties", "settings.gradle.kts", "build.gradle.kts",
                "LICENSE", "LICENSES.md", "PRIVACY.md", "README.md", "gradle/**",
                "app/build.gradle.kts", "app/proguard-rules.pro", "app/src/**", "art/**",
                "shared/build.gradle.kts", "shared/src/**", "desktop/build.gradle.kts",
                "desktop/icons/**", "desktop/src/**", "tools/*.py", "tools/*.sh", "tools/requirements-*.txt",
                "third_party/**", "docs/**"
            )
            exclude(
                "**/*.7z", "**/*.rar", "**/*.tar.gz", "**/*.zip",
                "**/build/**", ".gradle/**", ".kotlin/**", ".idea/**", "**/*.iml",
                ".git/**", ".tools/**", ".audit/**", ".codex/**",
                "apk/**", "dist/**", "tools/data/**", "**/__pycache__/**",
                "local.properties", "signing.properties", "**/*.keystore", "**/*.jks",
                "**/.env", "**/.env.*", "**/*.pem", "**/*.p12", "**/*.pfx", "**/*.key",
                ".claude/**", "hs_err_pid*.log", "replay_pid*.log"
            )
        }
    }
}
