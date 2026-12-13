# 建置及發行　1.17.0

2026 年 12 月 13 日於 Windows x64 驗證。程式碼共用 Kotlin Multiplatform JVM 來源集。Android 應用使用 AGP 內建 Kotlin，資料層、引擎及 Compose 介面由 `:shared` 提供。應用版本源自 `gradle.properties` 的 `CJ_VERSION`。產生 `AppInfo` 時同時讀取 `gradle/assets.properties`，讓兩個平台共用同一套字庫版本與完整性資料。

| 項目 | 建置版本 |
|---|---|
| [Gradle](https://services.gradle.org/versions/current) | 9.9.4，Wrapper 及發行檔 SHA-256 已校驗 |
| [Kotlin](https://kotlinlang.org/docs/releases.html) 和 Compose 編譯器 | 2.5.0 |
| [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform/releases) 及 Material 3 | 1.13.0 |
| [Android Gradle Plugin](https://developer.android.com/build/releases/gradle-plugin) | 9.5.3 |
| AndroidX Compose BOM、Activity、Core | 2026.12.00、1.13.0、1.19.1 |
| Adaptive、Navigation 3 runtime、JetBrains Navigation 3 UI | 1.3.0、1.2.2、1.2.0 |
| JetBrains Lifecycle、AndroidX Lifecycle Runtime Compose | 2.11.0、2.11.1 |
| Icons、SQLite、Coroutines、Skiko | 1.7.3、2.7.1、1.11.0、0.156.1 |
| Android compile SDK、target、最低 API、Build Tools | 37.2、37、24、37.0.0 |
| Android 模擬器、Platform Tools、Command-line Tools | 37.3.10、37.0.3、24.0 |
| [Temurin](https://github.com/adoptium/temurin27-binaries/releases/tag/jdk-27.0.1.1%2B4)、JVM 目標 | 27.0.1.1+4、21 |
| 其他工具 | Windows 封裝使用 Python 3.13.12 和 WiX 3.14.1。完整建庫及發行核查使用 Python 3.12.14 |

直接相依套件選用[上游倉庫記錄](toolchain-metadata.json)中的穩定版。1.16.2 的 AGP 9.6 alpha、Adaptive 1.4 alpha、Navigation 1.3 alpha 及 SQLite 2.8 alpha 都回到各自穩定分支。Gradle 驗證清單含 1,359 個項目，包括工具鏈要求的 Jetifier 1.0.0-beta10 和 JUnit BOM 5.11.0-M2 描述檔。這些是間接建置相依項目。沒有改寫其版本或關閉驗證。

## 開發與測試

設定 `JAVA_HOME` 指向 JDK 27，`ANDROID_HOME` 指向 SDK。安裝 `platforms;android-37.2`、`build-tools;37.0.0` 和 `platform-tools`。可用本機 `local.properties` 指定 SDK，請勿放進原始碼包。第一輪需要下載相依套件，快取完整後可加 `--offline`。以下為 Windows PowerShell 語法，其他平台改用 `./gradlew`。

```powershell
.\gradlew.bat :verifyReleaseData :shared:desktopTest :app:lintRelease :app:assembleDebug
.\gradlew.bat :desktop:run
python -m unittest discover -s tools -p 'test_*.py' -v
python tools/commercial_data.py --check
python tools/audit_dictionary.py
```

Python 測試中兩個 Windows 封裝案例須分別設定 `WINDOWS_LAUNCHER_FIXTURE` 和 `WINDOWS_NO_MANIFEST_FIXTURE`，指向有內嵌清單的舊版未簽署啟動器，以及未加入清單的 JDK 27 jpackage 啟動器。沒有這兩份測試檔時會跳過對應案例。字型及建庫步驟見 [DICTIONARY](DICTIONARY.md)。製作圖示才需要 `tools/requirements-icons.txt` 和 Noto Serif CJK TC Bold。發行包沿用原版圖示，沒有重新繪製。

## Android 簽署

使用原有的私密 `signing.properties`，或設定 `CJ_STORE_FILE`、`CJ_STORE_PASSWORD`、`CJ_KEY_ALIAS`、`CJ_KEY_PASSWORD`。共用原有簽署身分才能覆蓋舊版。`:app:packageApk` 遇到未簽署的發行包會停止。

```powershell
.\gradlew.bat :app:packageApk
& "$env:ANDROID_HOME\build-tools\37.0.0\apksigner.bat" verify --verbose --print-certs 'apk\倉頡練習-1.17.0.apk'
& "$env:ANDROID_HOME\build-tools\37.0.0\zipalign.exe" -c -P 16 4 app\build\outputs\apk\release\app-release.apk
```

在此 Windows 環境，zipalign 無法辨識中文檔名。核對兩份 APK 的 SHA-256 一致後，改以 Gradle 原檔檢查對齊。編譯和測試除錯版不需發行密鑰。

## Windows

把 `CJ_PYTHON` 設為 Python 可執行檔，`WIX_PATH` 設為已驗證的 WiX 3.14.1 工具資料夾，並將該目錄加入 PATH。Compose 的 WiX 3.11 自動下載已關閉。沿用現有 WiX 3.14.1 是這次封裝的例外。WiX 3 已停止社群支援，升級至 [WiX 7](https://docs.firegiant.com/wix/osmf/faq/) 要先由權利人接受 EULA。此建置沒有代為接受條款。

```powershell
.\gradlew.bat :desktop:packageWindowsDist :desktop:packageWindowsInstallers
```

Temurin 27 的啟動器未附 RT_MANIFEST，建置步驟會套用 `desktop/src/windows/launcher.manifest`，指定 UTF-8、一般使用者權限及每個顯示器的 DPI 感知。若啟動器本身已有清單，則保留原設定並更新 UTF-8。只處理尚未數碼簽署的建置副本，不改系統語言。發行人簽署須另行處理。

## Linux 與發行核查

`:desktop:exportLinuxRuntime` 會收集本版 JVM 程式和 Linux x64 原生程式庫。把 [runtime-source.json](runtime-source.json) 中 `linux_jre.download` 的檔案按原名存進 `.tools/`，再把 `download` 的完整 JDK 原始碼按原名存進 `dist/`。工具會核對 SHA-256、ELF 架構、連結路徑、版本和啟動腳本權限。另可在 Linux 原生主機使用 `:desktop:packageLinuxDist` 產生 jpackage RPM、DEB 及 tar。

```powershell
.\gradlew.bat :desktop:exportLinuxRuntime
python tools/package_linux.py
.\gradlew.bat packageSource
python tools/verify_release.py
```

先完成本版實測並更新 `docs/release-validation-1.17.0.json`，再打包原始碼。核查工具會檢查 Android、Windows、Linux、原始碼和對應的 JDK 原始碼，以及 JVM 測試紀錄，最後在 `dist/` 產生帶版本號的 SHA-256 清單及發行報告。對 Windows 安裝檔的自動核查限於容器格式及雜湊。實際執行的測試和範圍見[發行紀錄](RELEASE-1.17.0.md)。
