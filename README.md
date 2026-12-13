# 倉頡練習　Cangjie Practice

**1.19.0**　Android 及桌面離線練習。支援倉頡三代、五代，香港粵語和台灣繁體中文介面。

[下載最新版本](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases/latest) · [所有發行版本](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases) · [安裝與備份](#安裝與備份) · [從原始碼建置](#從原始碼建置)

## 開始練習

1. 在「設定」選擇三代或五代。介面語言和字形地區可以分開設定。
2. 從「練習」選擇範圍。初學者可以先到「課程」認識字根，用「字典」查看部件和拆字動畫。
3. 用畫面或實體鍵盤輸入。字碼同時是另一個答案的開頭時，按 ✓、Enter 或空白鍵交短碼，亦可繼續打長碼。例子是「練」的 VFDW 和 VFDWF。
4. 按 / 取提示，Esc 看答案，Tab 轉題。未操作就略過不計對錯，重試同一題只記第一次結果。另有文章、自訂文字、限時及生存挑戰，進度頁可重溫錯字。

字典可查「倉」、OIAR、人戈日口、全形字母或 U+5009。`?` 代表一碼，`*` 代表任意長度。資料庫收錄 102,999 個已指派漢字，擴展區至 J。自動拆字中的「推定」標記及異碼詳見[字庫說明](docs/DICTIONARY.md)。

新安裝預設跟隨系統明暗。Android 裝置若能讀取「加強深色主題」設定，系統深色時會自動使用純黑背景。也可在「設定 → 主題」手動開啟「深色時用純黑背景」。選擇晴海、杏紙、春櫻、夜靛、松煙或墨夜會套用固定配色和明暗，按「跟系統」即可恢復自動切換。

字根表、課程和測驗會按版本選用輔助字形。三代有 215 幅，五代另加「水」和「尸」兩幅。

## 查字、看拆碼和選讀音

- 在「字根表」搜尋「氵」、「三點水」或全形「Ｅ」。點選例字「江」可直接查看水 E 和一 M 的取碼，返回時保留搜尋結果。
- 在「字典」開啟字卡，點「睇拆字動畫」或「查看拆字動畫」。試用「車、馬、鳥、江、謝、國」，可逐步看字根、部件和取碼。沒有可靠部件位置時仍會按所選代別播放碼序。
- 在「設定 → 顯示 → 練習讀音」逐項開關粵拼、普通話拼音和注音。字典列表和字卡另有「讀音」選單，控制查字及例詞。兩邊各自記住選擇，可以只留一項、混合顯示或全部關閉。台灣介面稱普通話拼音為漢語拼音。
- 字典會分辨教育部收錄的注音、異體字參照和拼音轉寫。粵拼、普通話拼音與注音各有來源，讀音數目和聲調可能不同。開關控制讀音欄，原辭典釋義保留原文。

## 選擇練習用字

在「設定 → 地區同練習字形」選香港或台灣。先試「日常常用字」練首 1,000 字，再按需要練「次常用字」或「較少用字」。字典會顯示兩地的練習排名。「小學常用字」取全校參考字和當地首千字的交集。按年級練習亦可關閉字頻篩選，練完整的該組參考字。兩地的來源與選字方法見[字頻說明](docs/REGIONAL-FREQUENCY.md)。

「加入異體字」、「加入常見簡化字」及「加入古已有之的字形」可以分開開啟。想集中練「云、后、网」等字形，可以直接在範圍中選「古已有之的字形」。[字形說明](docs/REGIONAL-FORMS.md)列出核對來源與用法。

## 安裝與備份

| 平台 | 下載 1.19.0 | 安裝方法 |
|---|---|---|
| Android 7.0 或以上 | [APK](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases/download/v1.19.0/CangjiePractice-1.19.0.apk) | 可用同一簽署證書覆蓋安裝。 |
| Windows x64 | [EXE](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases/download/v1.19.0/CangjiePractice-1.19.0.exe) · [MSI](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases/download/v1.19.0/CangjiePractice-1.19.0.msi) · [免安裝 ZIP](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases/download/v1.19.0/CangjiePractice-1.19.0-windows-x64.zip) | 執行安裝檔，或完整解壓 ZIP 後開啟 `CangjiePractice.exe`。 |
| Linux x64 | [DEB](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases/download/v1.19.0/cangjie-practice_1.19.0_amd64.deb) · [tar.gz](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases/download/v1.19.0/cangjie-practice-1.19.0-linux-x64.tar.gz) | Debian 系統可用 DEB。使用壓縮包可解壓後執行 `bin/cangjie-practice`。 |

[SHA-256 校驗清單](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases/download/v1.19.0/SHA256SUMS-1.19.0.txt) · [程式原始碼](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases/download/v1.19.0/CangjiePractice-1.19.0-src.tar.gz) · [OpenJDK 原始碼](https://github.com/zackzhimingxiao8964-hub/CangjiePractice/releases/download/v1.19.0/OpenJDK27U-jdk-sources_27.0.1.1_4.tar.gz)

桌面包已附 Java 執行環境。Windows 成品沒有發行人 Authenticode 簽署。Linux 版本在 Windows 打包，已驗證封裝及內容，本版未在 Linux 實機或虛擬機啟動。建議升級前先從設定匯出 `.cjbak` 備份，另存到安全位置。使用加密備份時請保管好密碼。詳見[私隱政策](PRIVACY.md)和[資料安全](docs/DATA-SAFETY.md)。

## 從原始碼建置

使用 JDK 27、Android SDK 37.2 和 Build Tools 37.0.0。設定 `JAVA_HOME`、`ANDROID_HOME`，執行 `./gradlew :shared:desktopTest :app:lintRelease :app:assembleDebug :desktop:run`。Windows PowerShell 改用 `.\gradlew.bat`。日常編譯直接讀取已核實字庫，毋須先下載辭典。正式簽署和打包步驟見[工具鏈](docs/TOOLCHAIN.md)。

- `shared/src/jvmCommonMain` 包含共用學習引擎、資料存取、Compose 畫面及字型選擇。`androidMain`、`desktopMain` 各自處理本機資源、儲存和系統介面。
- `app` 負責 Android 入口和共用字庫、字型、授權資源。`desktop` 負責桌面啟動器、選單和發行包。
- `gradle/libs.versions.toml` 管理工具和相依套件，`gradle/assets.properties` 管理字庫及字型的版本與雜湊。`tools` 提供資料查核、建庫及發行驗證工具。

[版本比對](docs/BASELINE.md) · [1.19.0 更新與實測](docs/RELEASE-1.19.0.md) · [1.18.0 更新與實測](docs/RELEASE-1.18.0.md) · [1.17.0 更新與實測](docs/RELEASE-1.17.0.md) · [舊版說明](docs/HISTORY-1.16.2.md) · [授權](LICENSES.md) · [發佈前覆核](docs/COMMERCIAL-READINESS.md)

只分發 `packageSource` 產生並通過驗證的原始碼包，另備對應的 Java 原始碼及第三方授權。不要直接壓縮工作目錄，當中的本機簽署設定和歷史檔案應留在本機。
