# 建置及發行　1.19.0

2026 年 12 月 13 日於 Windows x64 驗證。程式碼共用 Kotlin Multiplatform JVM 來源集。Android 應用使用 AGP 內建 Kotlin，資料層、引擎及 Compose 介面由 `:shared` 提供。應用版本源自 `gradle.properties` 的 `CJ_VERSION`。產生 `AppInfo` 時同時讀取 `gradle/assets.properties`，讓兩個平台共用同一套字庫版本與完整性資料。

| 項目 | 建置版本 |
|---|---|
| [Gradle](https://services.gradle.org/versions/current) | 9.9.4，Wrapper 及發行檔 SHA-256 已校驗 |
| [Kotlin](https://kotlinlang.org/docs/releases.html) 和 Compose 編譯器 | 2.5.0 |
| [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform/releases/tag/v1.13.0) 及 JetBrains Material 3 | 1.13.0 |
| [Android Gradle Plugin](https://developer.android.com/build/releases/gradle-plugin) | 9.5.3 |
| AndroidX Compose BOM、Activity、Core | 2026.12.00、1.13.0、1.19.1 |
| AndroidX Compose UI、Material 3 | 1.13.1、1.5.0 |
| Adaptive、Navigation 3 runtime、JetBrains Navigation 3 UI | 1.3.0、1.2.2、1.2.0 |
| JetBrains Lifecycle、AndroidX Lifecycle Runtime Compose | 2.11.0、2.11.1 |
| Icons、SQLite、Coroutines、Skiko | 1.7.3、2.7.1、1.11.0、0.156.1 |
| Android compile SDK、target、最低 API、Build Tools | 37.2、37、24、37.0.0 |
| Android 模擬器、Platform Tools、Command-line Tools | 37.3.10、37.0.3、24.0 |
| [Temurin](https://github.com/adoptium/temurin27-binaries/releases/tag/jdk-27.0.1.1%2B4)、JVM 目標 | 27.0.1.1+4、21 |
| 其他工具 | Windows 封裝使用 Python 3.13.12 和 WiX 3.14.1。完整建庫及發行核查使用 Python 3.12.14 |

## 版本及 API 覆核（沿用 1.18.0 紀錄）

1.19.0 使用相同工具版本和相依套件離線建置。以下版本覆核及快取統計來自 1.18.0 的核查。

2026 年 12 月 13 日逐一比對 Maven Central、Google Maven 與 Gradle 實際選用的 30 個模組，涵蓋版本目錄中的所有程式庫、主要建置插件、Skiko 及 Android 介面元件。這批模組均已使用各自最新的正式版，沿用 1.17.0 的建置版本。[逐項記錄](toolchain-metadata.json)列出查詢網址、Gradle 組態、選用版本及穩定版。上游的最新項目可能是預覽版，穩定版以純數字段比較。Android CLI 列出的 API 38.0-beta1 和 Build Tools 38.0.0-rc1 仍屬預覽。現有程式沒有使用 37.2 的額外 SDK 擴充功能。

本機逐一計算 Gradle 快取中 1,359 個檔案的 SHA-256，全部符合 `gradle/verification-metadata.xml`。桌面及 Android 發行版的執行相依樹沒有選用 alpha、beta、RC 或里程碑版本。建置工具仍間接引用 Jetifier 1.0.0-beta10 和 JUnit BOM 5.11.0-M2。核查未涵蓋每個間接相依套件的最新版本。

[Kotlin 2.5.0 的完整支援範圍](https://kotlinlang.org/docs/gradle-configure-project.html)列至 Gradle 9.8.1 和 AGP 9.4.1。官方容許使用更新的版本，但提醒部分新功能可能受限。這次保留較新的穩定版本，以專案測試和建置結果確認實際相容性。介面仍有明確採用實驗性 API 的地方，包括 Material 3 Expressive 和 Adaptive。Android 的「加強深色主題」設定名稱也未列為 37.2 公開 SDK 常數。讀取失敗時會沿用一般深色主題，用戶可手動選純黑背景。

字典及練習用字從本機資料讀取，沒有需要更新的網上查字 API。字庫本身的來源及版本另見[字庫說明](DICTIONARY.md)。

在已備妥依賴的工作區可用以下命令重查選用版本。第三行需要 Android CLI 及網絡連線。

```powershell
.\gradlew.bat --offline --warning-mode all :desktop:dependencies --configuration runtimeClasspath :app:dependencies --configuration releaseRuntimeClasspath :shared:dependencies --configuration desktopRuntimeClasspath
.\gradlew.bat --offline --warning-mode all :buildEnvironment :app:dependencies --configuration debugRuntimeClasspath :desktop:dependencies --configuration linuxNativeRuntime
& "$env:ANDROID_HOME\cmdline-tools\latest\bin\android.exe" sdk list --all
```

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
& "$env:ANDROID_HOME\build-tools\37.0.0\apksigner.bat" verify --verbose --print-certs 'apk\倉頡練習-1.19.0.apk'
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

先完成本版實測並更新 `docs/release-validation-1.19.0.json`，再打包原始碼。核查工具會檢查 Android、Windows、Linux、原始碼和對應的 JDK 原始碼，以及 JVM 測試紀錄，最後在 `dist/` 產生帶版本號的 SHA-256 清單及發行報告。對 Windows 安裝檔的自動核查限於容器格式及雜湊。實際執行的測試和範圍見[發行紀錄](RELEASE-1.19.0.md)。
