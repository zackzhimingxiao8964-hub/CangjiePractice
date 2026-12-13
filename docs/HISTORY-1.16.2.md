> 以下為 1.16.2 發行時的 README 原文，只供歷史比對。現行用法請看 [README](../README.md) 和 [建置說明](TOOLCHAIN.md)。

# 倉頡練習 Cangjie Practice

## 目前版本 1.16.2

- 喺「設定 → 介面語言」揀香港廣東話、台灣繁體中文或者跟系統。設定即時生效。
- 刪減重複標題同提示，縮短練習、字典、課程同備份文案。
- 更新 Kotlin、Compose Multiplatform、AGP、Gradle、Navigation 3 同 Skiko。版本同建置要求見[工具鏈](docs/TOOLCHAIN.md)。

## 1.16.1 歷史說明

- 練習接受同代嘅長短收錄碼。例如「練」打到 `VFDW` 可以撳剔、Enter 或空格確認，亦可以繼續打完 `VFDWF`。
- 三代收錄「捏」`QHXM` 同「撐」`QFBQ` 兩個舊版 Big5 相容碼。用 Microsoft 倉頡嘅話，可以喺設定揀三代。字典反查會顯示實際搵到嘅碼。
- 鍵盤同題目會跟可用空間排位，支援細屏幕、橫向、可縮放視窗同放大字體。修正生存挑戰旋轉畫面後失去進度、限時挑戰補題同錯字簿更新問題。

碼表 v10 收錄 103,943 個字、248,877 條編碼。

## 1.16.0 歷史說明

離線倉頡三代／五代練習程式，以 **Kotlin／Compose Multiplatform** 共用 Android
同桌面核心及介面。保留字典、漸進課程、拆字動畫、自適應重溫同實體鍵盤操作。
本次以資料安全、可靠儲存同 Android／Windows／Linux 發行為重點。

- 碼表資料庫 **v9**：**103,943** 個字、**248,875** 條編碼、**83,188** 條拆字資料，
  常用詞語 **29,606** 條。
- 已移除 words.hk 非商用字義及詞語內容；資料核對中相關非商用內容記錄為 **0**。
  教育部、Unihan、CC-CEDICT／CC-Canto 等來源仍按各自授權使用。
- 原創應用程式碼採 **GPL-3.0-or-later**；可以按條款商業發行，並須保留對應源碼、
  第三方署名及告示。其餘資料／字型授權唔會因應用程式選用 GPL 而消失。
- 使用固定嘅前沿版本，包括 Kotlin **2.5.0-Beta2**、Compose **1.13.0-beta01**、
  AGP **9.6.0-alpha02** 同 Gradle **9.8.2**；包含預覽版套件。
- 加強備份驗證及失敗回滾、設定持久化、碼表雜湊校驗、寫入失敗重試同桌面離開前儲存，
  並修正提示／重試評分及極端題庫抽樣問題。

詳見 [1.16.0 發行說明](docs/RELEASE-1.16.0.md)、
[安全審查](docs/SECURITY-REVIEW.md)、[資料安全改動](docs/DATA-SAFETY.md)、
[商用發行及授權審查](docs/COMMERCIAL-READINESS.md) 同
[資料核對記錄](docs/commercial-data-audit.json)。實際測試通過項目及可用發行檔，
以最終發行驗證報告為準；新增測試唔代表已執行通過。

---

## 1.15.0 歷史說明（以下保留原文）

以下內容描述審查前嘅 **1.15.0**。當中舊詞語數量、粵典字義、工具鏈、資料庫版本、
授權狀態同發行流程可能已由上面嘅 **1.16.0** 說明取代，唔應當作目前版本嘅驗證結果。

一個倉頡輸入法練習 app —— **Android 同桌面（Linux／Windows／macOS）行同一套碼**。
支援**倉頡三代同五代**，碼表覆蓋 **Unicode 所有漢字**。

- 收錄 **103,943 個字**，其中 **102,999 個漢字**可以攞嚟出題
- 跟 **Unicode 18.0**（2026）：完整覆蓋 CJK 基本區、擴展 A–J 區、相容漢字區（**每個區都係 100%**）——
  連 17.0 加入嘅**擴展 J 區 4,298 字**、18.0 喺擴展 D 區尾加嘅 **U+2B81E**（「欥」嘅日字旁寫法）都有
- 內置罕用字字型，擴展 B 區以上唔會出現豆腐格 □
- **字義**：香港粵語釋義 1,727 字（粵典 words.hk）、台灣國語釋義 11,217 字（教育部《重編國語辭典修訂本》）、
  英文 24,183 字（Unihan＋CC-CEDICT），再加 **31,305 個常用詞語**（連粵拼、拼音同英文）；
  **字義同異體字標準揀香港定台灣**（綫／線、衞／衛、温／溫…），出題嗰陣揀得中文、英文定兩樣都出
- **由字根開始嘅漸進課程**：21 課加 4 個**階段溫習**，跟口訣次序，第 1 課一次過教四個字母、之後逐個字母一課。
  每課四步：認字根（連**本課字例**同拆解）→ 字根測驗 → **拆碼練習**（四揀一練「點拆、每件取咩碼」）→ 打字，
  打字只會出「淨係用學過嘅字母砌得出」嘅字 —— 每一隻字你都拆得返出嚟，唔使靠估；八條拆碼規則喺用得着嗰課先出
- **自適應重溫**：唔再係固定 1／3／7／21 日。每隻字（連字根字形）各自記住「穩定度」同「難度」，
  按你揀嘅**目標保留率**（預設 90%）排到期時間；答得快又啱就拉長間隔，答錯或者要睇答案就縮返
  （淨係睇咗碼數就升少啲），
  仲會按你實際嘅成功率自己微調成套間隔
- 實體鍵盤全程用得：答錯直接打就係再試、`/` 提示、`Esc` 睇答案、`Tab` 下一題、字根測驗 `1`–`4` 揀字形
- 介面用 **Material 3 Expressive**，顏色支援 **Material You**（跟系統桌布），
  亦可以自己揀主色、色彩風格、對比度
- **Navigation 3** ＋ Material 3 adaptive：窄機出底欄、平板／摺機打開／橫向自動變側欄；
  打字區夠闊就左邊出題右邊鍵盤，字典夠闊就清單同字卡並排
- **拆字動畫**：字典字卡一撳就播 —— 原字留喺上面做參照，部件（或者連體字嘅字根，順住書寫次序）
  逐件落格，每一步有字幕講緊做乜，有「上一步／下一步」逐段睇；Android 開咗「移除動畫」都照播

---

## 1.15.0 改咗乜

- **字典同拆碼表合併**：以前「拆碼表 → 逐字拆解」自己有個搜尋欄同一套拆解卡，同字典做緊同一件事。
  而家拆解（逐件部件、本身嘅碼、點取、拆字動畫）直接喺**字典字卡**度；字典未打嘢就按常用度列出全部字，
  代替舊嗰個瀏覽清單。拆碼表改名「拆碼法」，淨係講八條規則，撳字例開字卡。
  字根表、字根測驗、課程、拆碼法嗰幾版各自砌嘅「字例＋字根」、規則卡、查碼亦統一做共用元件。
- **拆字動畫重做**：
  - Android「無障礙 → 顏色及動作 → **移除動畫**」以前會令動畫即刻跳到最後一格（成個拆字過程冇咗）。
    拆字動畫係用家自己撳先播嘅教材，而家照正常速度播；其他純裝飾嘅過渡照跟系統設定。
  - 連體字唔再係成串字根由正中間彈出嚟：一條光帶順住書寫次序掃落去，掃到邊個字根就由嗰度浮出、
    彈落佢嘅格（落地有少少回彈），原字由頭到尾留喺上面做參照。
  - 分體字一樣：部件框標喺原字上面，部件逐件落格，再演「本身成串碼 → 劃走唔要嘅 → 定案」。
  - 每段有字幕（「字首「言」本身卜一一口，取首尾 → 卜口」），有**播放／暫停、上一步、下一步、慢速**。
- **課程加內容**：每課多咗「拆碼練習」一步同「本課字例」（撳一隻睇佢點拆）；
  學完哲理、筆畫、人體、字形每一類之後各有一個**階段溫習**（字形 12、拆碼 10、打字 20 題，唔擋下一課）。
- **Unicode 18.0**：Unihan 18（四百幾個字筆畫更正、一百幾個讀音同八十幾條英文釋義更新）、補 U+2B81E；
  教育部辭典 2026-09-29 版、CC-CEDICT 2026-10-11 版。碼表版本 v8，升級會自動換。
- **工具鏈**：Gradle 9.8.1、Kotlin 2.4.21、Material 3 adaptive 1.3.0、Navigation 3 UI 1.2.0-rc01。
- **安全同 bug**（詳見〈安全〉）：還原一個型別亂咗嘅備份會令 Android 版每次開都閃退；gzip 炸彈、
  揀錯幾 GB 嘅檔會爆記憶體；檔頭寫離譜 PBKDF2 圈數會卡死；簽名密碼由 `gradle.properties` 搬走；
  字根測驗出題池得一個字形會死循環；文章模式貼超長文字會令 Android 轉背景時閃退；
  桌面 `XDG_DATA_HOME` 唔係絕對路徑會寫錯位；擴展 J 區範圍改返跟 Blocks.txt（U+3347F）。

---

## 功能

| 頁面 | 內容 |
|---|---|
| **練習** | 隨機出字，用內置倉頡鍵盤打碼（出題卡下面顯示讀音、筆畫同字義）。範圍分兩組揀：按常用程度（小一小二 970 字 → 全部 Unicode 102,998 字）或者**按 Unicode 區塊**（基本區、擴展 A 至 J 區、相容漢字區，逐個區練）。仲可以揀每組題數、提示程度 |
| **課程** | **由字根開始嘅漸進課程**，21 課加 4 個階段溫習。字母次序跟口訣（日月金木水火土…），第 1 課一次過教「日月金木」四個字母，之後逐個字母一課。每課四步：**認字根**（字形本體、說明、字例連碼，有需要仲會講埋一條拆碼規則；最底有「本課字例」，撳一隻展開佢嘅拆解同動畫）→ **字根測驗** 8 題 → **拆碼練習** 6 題（四揀一：「謝」入面嘅「言」出咩碼？「明」點拆？答完用字卡嗰個拆解解釋）→ **打字** 12 題，出嘅字全部淨係用學過嘅字母砌得出。字根測驗同拆碼練習要 75%、打字要 80%（用咗提示唔計答啱）先解鎖下一課；已經識倉頡就撳「我已經識，跳去第幾課」。每學完一類字母有一個**階段溫習**：成類一齊考（字形 12、拆碼 10、打字 20 題），做完會喺課表剔低，唔做都照樣解鎖下一課 |
| **挑戰** | 兩隻玩法。**限時挑戰**：1／2／3 分鐘，計字／分鐘同準確率。**生存挑戰**：三條命、逐題倒數（第一關 9 秒，每過一關少半秒，最短 3.5 秒），答錯或者爆時間扣一條命；連住答啱有連擊倍數（每五題升一倍，最多五倍），每答啱五題升一關、字越嚟越罕（小學字 → 常用字 → 擴展區），每三關回一條命。兩隻都記個人最佳 |
| **文章** | 逐字打完一整篇文。內置千字文（一千個唔重複嘅字）、百家姓、倉頡短句，亦可以貼上自訂文字 |
| **字典** | 字→碼、碼→字雙向查，支援 `*` `?` 萬用字元；亦可以直接打字根（例如 `人戈日口` 查到「倉」）；未打嘢就按常用度列出全部字，碌到邊載到邊。字卡顯示兩代嘅碼（逐段染部件色）、**拆碼**（結構縮圖、逐件部件同佢本身嘅碼、點取，撳「睇拆字動畫」播動畫）、粵拼、普通話、台灣注音、部首、筆畫（Unihan 查唔到音嘅罕用字會用異體字同聲旁推返，並且標明；台灣審定音同大陸音唔同嗰啲字會標「台」），跟住係**港台字形標準**、**香港粵語釋義**（粵典，連英文同例句）、**台灣國語釋義**（教育部，異體字會連埋正字嗰份原文）、**英文**（Unihan 同 CC-CEDICT 按讀音分）、**常用詞語**（最多十二個，按常用度排），最底有出處標籤，撳落去開「資料來源與授權」 |
| **三五代差異** | 三代同五代取碼唔同嘅字，按常用度排列（作 OHS→OOS、面 MWYL→MWSL、應 IGP→IOGP…） |
| **字根表** | 「總表」一頁過睇曬四大類 24 個字母同佢哋 215 個輔助字形嘅**字形本體**（向量圖，唔靠字型）；「逐個字母」逐組睇字形、字例同說明，說明入面提到嘅字形直接畫出嚟（例如「灬」減一點）。可以搵字例（照）、字母（F）或者主根（火） |
| **字根測驗** | 兩種玩法：睇字形揀字母（用倉頡鍵盤答）、睇字母揀字形（四揀一）。即時睇答案、說明同字例，計連勝同最佳紀錄。實體鍵盤一樣答得：A–Z 答字母、1–4 揀字形（選項左上角有號碼）、Enter／Space 落下一題、Tab 轉玩法 |
| **拆碼法** | 八條取碼規則同字例；撳字例就開嗰個字嘅字卡，睇逐件拆解（例：謝 ⿰ 言 YMMR 取首尾 → 卜口，射 HHDI 取首次尾 → 竹竹戈）同拆字動畫。逐字拆解喺字典字卡度，收錄 **80,118 個字**嘅拆解 |
| **進度** | 連續練習日數、累計題數、準確率、最快速度、21 日練習量圖、每日目標 |
| **錯字簿同重溫** | 答錯或者用過提示嘅字自動收錄。幾時翻叮**唔再係固定間隔**，而係由自適應排程器計（見下面〈自適應重溫〉）：每組練習會優先安排到期嘅字，重溫預設**只撈返而家練緊嗰個範圍嘅字**，所以揀咗「只練罕用字」唔會突然彈返啲小學常用字出嚟；三個開關（要唔要重溫、限唔限範圍、最多佔幾多）喺練習頁個範圍掣同設定入面都改得。錯字簿嗰五級（同進度頁嗰五粒點）而家係由排程器嗰個間隔推返（1／3／7／21 日做界），所以望落同以前一樣 |

其他：
- 拆字動畫：原字留喺上面個框做參照；分體字先喺原字上面標出部件位置，部件逐件落格，
  有得演嘅仲會出「本身成串碼 → 劃走唔要嘅 → 剩返嘅定案」；連體字就係一條光帶順住書寫次序掃落去，
  字根逐個由嗰度彈落格，標住首、次、三、尾。每一段有字幕；撳畫面暫停／繼續，下面有上一步、下一步同慢速。
  Android 開咗「移除動畫」都照播（見〈拆字動畫同「移除動畫」〉）
- 內置倉頡鍵盤按實體鍵盤字根排位（方便將來過渡到盲打），字根下面可顯示英文字母；
  **鍵盤大小**喺設定度調得（80%–130%，打字區同字根測驗都跟），矮螢幕照樣會自動縮，唔會迫走出題區
- 支援實體鍵盤（平板、Chromebook、接咗鍵盤嘅手機）。打字區同字根測驗行同一個按鍵處理
  （`cangjieHardwareKeys`），兩個平台一樣；接咗實體鍵盤，掣旁邊會標住撳邊粒（設定入面閂得）：

  | 鍵 | 打字（練習、課程、挑戰、文章、重溫） | 字根測驗 |
  |---|---|---|
  | A–Z | 打碼；**答錯咗直接打就係再試**（由頭打過） | 睇字形揀字母 |
  | Backspace | 刪一個碼；**答錯咗就刪最後一個碼、前面留返接住改** | 落下一題 |
  | Enter／Space | 確認；有結果之後落下一題 | 落下一題 |
  | `/`（`?`） | 提示，再撳再多啲 | — |
  | Esc | 睇答案 | — |
  | Tab | 未打碼就跳過；打咗就當錯落下一題 | 轉玩法 |
  | 1–4 | — | 睇字母揀字形 |

  結果頁同遊戲介紹頁撳 Enter／Space 就「再嚟一組」／「開始」（限時挑戰 1–3 揀分鐘）。
  答啱之後唔使等自動跳題，直接打下一個字嘅碼就得。成張表喺設定 →「鍵盤快捷鍵一覽」，桌面版撳 Ctrl+/ 都得。

  **畫面上啲掣唔會搶焦點**（`noFocus()`）。1.10 或之前，桌面用滑鼠撳「再試」、或者喺字根測驗撳一格字形，
  焦點會跟咗去嗰粒掣；嗰粒掣隨即收埋（或者 disable），焦點冇咗著落，之後實體鍵盤打乜都冇反應，
  要用滑鼠撳一下畫面鍵盤先打得返 —— 「揀字形淨係用得滑鼠」就係咁嚟。
- 提示分四級：碼數 → 第一個字根 → 除最後一個字根外 → 全部答案；用咗提示唔會當完全答啱
- 一個碼都未打就撳嗰粒掣，佢會寫住「跳過」：唔計啱錯、唔入錯字簿。打過碼先撳先至當答錯
- **判斷模式**三檔（設定入面揀）：
  - **嚴格** —— 打錯一個碼、個碼冇可能再啱就即刻當錯，唔畀改；打啱曬即刻過
  - **普通**（預設）—— 打到最後一個碼即刻出結果：全部啱就自動過，錯就即刻當錯。
    碼位未滿之前落錯咗碼，自己 backspace 改得返。呢個就係 1.6 或之前閂咗嚴格模式嘅手感
  - **寬鬆** —— 打完最後一個碼都唔會即刻判啱錯，撳鍵盤右下角個剔先出結果，
    同真係用倉頡打字一樣；未撳個剔之前想點改都得

  挑戰同小遊戲鬥緊快，一律打到最後一個碼即刻出結果（唔使撳剔）；不過揀咗「嚴格」就連遊戲都照嚴格
- **課程同自適應重溫**（設定入面一組）：課程做到第幾課（可以重設）、**目標保留率**（70–95%，預設 90%）、
  **每日新字上限**（預設 10 隻 —— 重溫量係跟住新字量滾雪球嘅，所以要有個掣）、每節重溫上限（預設 40 題）。
  進度頁會寫住排程器而家校準到邊：「目標保留 90%・實測 84%・間隔 ×0.78」
- 自動跳下一題、按鍵震動、出題字型大小。開咗震動嘅話，答啱答錯仲會用唔同嘅震（Confirm／Reject），
  唔使望住個畫面都知結果
- 揀咗個喺呢一代冇字嘅範圍（例如三代嘅「相容漢字補充」），範圍選單會灰咗佢；
  已經揀咗嘅就出一版「呢個範圍冇字練」連「換範圍」掣，唔會扮做完咗一組彈「完成！0%」
- 限時挑戰嘅倒數用牆鐘計：行緊嗰陣轉咗去第個 tab 都照行，返嚟過咗鐘就直接出結果，
  字／分鐘停喺夠鐘嗰刻計
- **顏色**：主色可以跟系統桌布（Material You，Android 12+）或者自己揀 —— 十隻預設色，
  或者直接喺色相條同鮮豔度拉出一隻。再加七款色彩風格（紙感、柔和、鮮明、活潑、淡雅、
  忠於原色、單色）、三檔對比度、純黑背景（OLED 慳電）。
  成套配色係即場由主色用 HCT 色彩空間算出嚟，改完即刻見到
- 主題：淺色／深色／跟隨系統（連系統嘅「加強對比度」都跟）
- 一個字有多個編碼（例如 `x` 開頭嘅重碼字）全部當啱
- **字義**：出題卡下面顯示釋義，四檔揀（唔顯示／中文／英文／中英）。
  中文有兩本 —— 粵典（香港粵語）同教育部《重編國語辭典修訂本》（**原文照搬**，授權禁止改作）——
  邊本行先跟「字義同異體字標準」（香港／台灣，預設香港）。出題位細就喺畫面度截住尾，
  完整原文喺字典嘅字卡度睇得返曬；兩本都冇收嗰啲罕用字自動出英文。
  另外可以開「出題時顯示詞語」，出題卡下面出兩個常用詞語同英文（「銀行 bank・旅行 to travel」）
- **港台異體字**：遇到兩地寫法唔同嘅字，出題卡會標住「香港寫「衞」」／「台灣寫「衛」」；
  教育部淨係寫「「線」的異體字。」嗰啲字（綫、裏、峯、温…），出題卡同字卡會連埋正字嗰份原文一齊出
- **恢復默認設定**：所有設定抹返做出廠值，練習紀錄同錯字簿唔會郁
- **備份／還原**（實驗性）：設定、練習紀錄、錯字簿、最佳紀錄存做一個 `.cjbak` 檔，
  擺喺邊自己揀。防篡改兩種模式，詳情見下面〈備份〉
- **恢復默認設定**同**重設課程進度**分開：前者唔郁學習資料；後者連階段溫習嘅剔號一齊清

**完全離線**，冇任何網絡權限。

---

## 備份（實驗性）

設定 → 備份與還原（桌面亦可以喺「檔案」餐單度撳，Ctrl+S／Ctrl+O）。

一個 `.cjbak` 檔入面有：**所有設定、練習紀錄（`attempts`）、錯字簿（`srs`）、
最佳紀錄（`best`）**。碼表唔會入去 —— 嗰三十三 MB 係開機由 App 內置資源解出嚟，
隨時砌得返，冇理由拖住個備份。個檔擺喺邊由你自己揀：Android 行
[Storage Access Framework](https://developer.android.com/privacy-and-security/risks/backup-best-practices)
（App 唔使攞儲存權限，個檔亦唔會落喺一個第三方 App 讀得到嘅公共資料夾），
桌面行系統原生嘅檔案對話框。

### 防篡改

兩種模式，備份嗰陣揀：

| 模式 | 點做 | 擋到啲乜 |
|---|---|---|
| **簽章**（預設） | App 內置密鑰做 HMAC-SHA256，連檔頭一齊簽 | 個檔壞咗、傳輸途中改咗、有人手改個分數 —— 改一個 byte 都還原唔到 |
| **密碼** | PBKDF2（210,000 圈）由你個密碼拉條匙出嚟，成份資料行 AES-256-GCM；密碼最少 8 個字 | 上面全部，加埋「冇密碼就睇唔到、改唔到、還原唔到」 |

**講清楚**：簽章模式條密鑰印咗喺 App 入面，所以佢**唔係秘密** ——
有心人反編譯攞到條匙就簽得返。佢係 tamper-**evident**（察覺得到），
唔係 tamper-**proof**（阻止得到）。要真係鎖實就用密碼模式，因為條匙唔喺 App 度，
喺你個腦度；密碼唔記得咗就冇得救，冇後門。

### 檔案格式

頭 76 個 byte 係檔頭，之後就係內容：

```
 0..3   "CJBK"
 4      格式版本
 5      模式：0 簽章、1 密碼
 6      KDF：0 無、1 PBKDF2-HMAC-SHA256、2 PBKDF2-HMAC-SHA1（Android 7 冇 SHA256）
 7      保留
 8..11  PBKDF2 圈數（大端 int32）
 12..27 salt
 28..39 GCM 個 iv
 40..71 HMAC（簽章模式先用）
 72..75 內容長度（大端 int32）
 76..   內容：簽章模式係 gzip 過嘅純文字，密碼模式係嗰嚿嘢再 AES-GCM 加密
```

檔頭頭 40 個 byte 會一齊落 HMAC／GCM 嘅 AAD，所以連檔頭都改唔到。
內容係行對行嘅純文字（`#settings`／`#best`／`#srs`／`#attempts` 四段，tab 分欄），
**唔用 JSON 反射式序列化** —— R8 會改走類別名，同 Nav3 個 back stack 一樣道理。

呢個係實驗性功能，格式將來可能會改；讀舊格式一定得，讀新格式就會叫你更新 App。

### 讀備份嗰陣擋住乜

簽章模式條匙印咗喺 App 度，即係**任何人都整得出一個「簽啱」嘅備份** —— 所以讀檔嗰邊唔可以信佢：

- **檔案大細**：最多讀 64 MB（`Backup.readLimited`），揀錯咗一段幾 GB 嘅影片唔會先讀曬入記憶體再爆。
- **gzip 炸彈**：內容解壓最多 256 MB，幾十 KB 解開係幾 GB 嗰種一到上限就停。
- **PBKDF2 圈數**：寫喺檔頭，即係由個檔話事；淨係接受 10,000–2,000,000 圈，唔會俾一個寫住二十億圈嘅檔卡死部機。
- **設定**：淨係還原 App 認得嘅 key，而且型別一定要啱（`Prefs.schema`）。以前一個將 `gen` 寫成字串嘅備份，
  Android 一 `getInt` 就 `ClassCastException`，而設定係開 App 第一下就讀 —— 即係**每次開都閃退**，
  唔清資料救唔返。而家 Android 嗰邊讀錯型別亦會當冇設過，兩重保險。

### Android 嘅 Auto Backup

`allowBackup` 照開，但係 `res/xml/backup_rules.xml`（Android 11 或以下）同
`res/xml/data_extraction_rules.xml`（API 31+）列明**淨係**備份 `settings.xml`、
`progress.db` 同 `progress.db-wal`。最緊要係**唔好備份三十三 MB 嘅碼表** ——
Auto Backup 每個 App 得 25 MB 配額，超咗成個備份會靜靜雞失敗，
連設定同練習紀錄都上唔到雲。`progress.db` 開咗 WAL，所以 `-wal` 要一齊帶走；
`-shm` 唔使，SQLite 開檔嗰陣自己重新整一個。

---

## 安裝

已簽名嘅 APK 放喺 `apk/`：`apk/倉頡練習-1.15.0.apk`（約 50 MB），
自己 build 就係 `./gradlew :app:packageApk`。

```bash
adb install apk/倉頡練習-1.15.0.apk
```

或者直接將個 APK 傳落手機，喺檔案管理員撳開（要先喺系統設定允許安裝未知來源嘅應用程式）。

首次啟動要幾秒解壓碼表（33 MB），之後即開即用。舊版升級上嚟會自動換走舊碼表。

### 桌面版

同 Android 一樣，一句 gradle 出一個帶版本號嘅安裝檔。三個 `package*` task 邊部機
都見到，但係 **jpackage 唔跨平台** —— 要出 Windows 個 msi 就一定要喺 Windows 行，
喺 Linux 撳 `packageMsi` 只會失敗：

| 系統 | 指令 | 出嚟嘅嘢 |
|---|---|---|
| Linux（Debian／Ubuntu） | `./gradlew :desktop:packageDeb` | `cangjie-practice_1.15.0_amd64.deb`，裝落 `/opt/cangjie-practice` |
| Linux（Fedora／openSUSE） | `./gradlew :desktop:packageRpm` | `cangjie-practice-1.15.0-1.x86_64.rpm`（部機要有 `rpmbuild`） |
| Windows | `gradlew :desktop:packageMsi` | `倉頡練習-1.15.0.msi`，per-user 安裝，唔使 admin |
| macOS | `./gradlew :desktop:packageDmg` | `倉頡練習-1.15.0.dmg` |

出好嘅 Linux 安裝檔同免安裝版會抄一份去 `dist/`（連 `SHA256SUMS.txt`；舊版本嘅檔會順手清走，`apk/` 一樣）：
`cangjie-practice_1.15.0_amd64.deb`、`cangjie-practice-1.15.0-1.x86_64.rpm`、
`倉頡練習-1.15.0-linux-x64.tar.gz`（解壓就行 `倉頡練習/bin/倉頡練習`，自帶 JRE，唔使裝 Java）。

唔想裝嘅話：

```bash
./gradlew :desktop:createDistributable   # 出 desktop/build/compose/binaries/main/app/倉頡練習/bin/倉頡練習
./gradlew :desktop:run                   # 開發嗰陣直接行
```

`TargetFormat.AppImage` 係 jpackage 個 app-image（一個唔使裝嘅目錄，即係上面
`createDistributable` 出嗰個），唔係 `.AppImage` 檔。

App 個名三個平台一律叫「倉頡練習」（Windows「開始」餐單、Linux 應用程式選單、
macOS 個 .app 都係），淨係**套件識別碼**先跟返各個系統嘅規矩用 ASCII：
deb 叫 `cangjie-practice`、Android 個 applicationId 同 macOS 個 bundleID 叫
`com.cangjie.practice`。Windows 嗰邊個安裝檔靠 `upgradeUuid` 認返係同一隻 app
先升到級，所以 `desktop/build.gradle.kts` 入面嗰個 UUID 唔好改。

桌面版嘅碼表、進度同設定放喺系統慣例嗰個位：
Linux `~/.local/share/cangjie-practice`、Windows `%APPDATA%\CangjiePractice`、
macOS `~/Library/Application Support/CangjiePractice`。
字型第一次行嗰陣會由 jar 解出嚟（Skia 要真檔案先 mmap 到），同碼表一樣淨係解一次。

打字直接用實體鍵盤（A–Z 打碼、Backspace 刪、Enter／Space 確認；字根測驗揀字形用 1–4），
畫面上嗰個倉頡鍵盤照撳得。
窗口夠闊就左邊出題右邊鍵盤、字典清單同字卡並排 —— 同平板橫向嗰個 layout 係同一套。
**「跟桌布」（Material You）喺桌面冇得揀**，同 Android 12 以下一樣會 disable 咗，主色自己揀。

#### 餐單

桌面版有一條餐單，但係**唔會另起一套介面** —— 每一項撳落去都係撳緊 App 入面本來就有
嗰粒掣（`ui/nav/AppCommands.kt`），所以兩個平台望落做落一樣，桌面淨係多咗鍵盤捷徑：

| 餐單 | 項目 |
|---|---|
| 檔案 | 備份學習資料…（Ctrl+S）、由備份還原…（Ctrl+O）、離開（Ctrl+Q） |
| 前往 | 練習／課程／挑戰／文章／字典／進度（Ctrl+1…6）、字根表（Ctrl+R）、拆碼法（Ctrl+T）、設定（Ctrl+,） |
| 說明 | 鍵盤快捷鍵…（Ctrl+/）、資料來源與授權、關於（同設定頁嗰啲係同一個對話框／同一版，所以跟得返主題，唔會彈個預設紫色窗出嚟） |

「前往」入面六個項目就係底欄嗰六版，清單同底欄係同一份（`AppCommands.tabs`），
唔會出現一邊加咗版另一邊唔記得。碼表未載入完嗰陣啲項目會 disable。

#### 記住個窗

閂 App 嗰陣會記低個窗幾大、擺喺邊、係咪最大化，下次開返原位（`window.properties`，同碼表擺埋一齊）。
呢個檔同 App 設定分開：佢係「呢部機」嘅嘢，唔會跟住備份去到另一部機，「恢復默認設定」亦唔會郁佢。
上次個窗喺一個而家已經拔咗嘅螢幕度，就唔用舊位置，交返俾系統擺。

設定檔（`settings.properties`）改為喺背景寫：拉「鍵盤大小」、「鮮豔度」嗰啲拉桿，一拉就改幾十次值，
以前每次都即刻喺 UI 執行緒寫一次檔，拉起上嚟會窒。而家改完先標住，四百毫秒之後一次過寫
（寫 `.tmp` 再原子改名），App 收工（撳交叉、Ctrl+Q、SIGTERM）嗰陣會補寫；還原備份就即刻寫。

#### 視窗最細幾多

`Main.kt` 落咗 **420 × 660**（AWT 呢個尺寸同 Compose 嘅 dp 同一套單位）。
個數係度返出嚟嘅：頂欄＋進度欄＋底欄大約 195dp，出題區（出題卡、藥丸、字義、碼格、
三粒掣）要 250dp，鍵盤縮到最矮 140dp。冇呢個下限嘅話，jpackage 出嘅 app-image
可以俾人拉到得幾十 px 闊，成個介面會變形。

#### 字型：一定要標明繁體

Skia 喺 Linux 係問 fontconfig 攞字型。**冇語言提示嘅話 fontconfig 會揀簡體或者日文字型**
（實測 Kali 上面第一位係 WenQuanYi Zen Hei、第二位 IPAGothic），而骨、直、令、戶、兌、者、過
呢啲字三套字型嘅字形係唔同嘅 —— 對住一個練倉頡嘅人嚟講，字形出錯就係教錯。

所以 `main()` 一開波就 `Locale.setDefault(Locale.forLanguageTag("zh-Hant-HK"))`，
成個 App 攞繁體字型；出字嗰幾個位（`ui/HanText.kt`、鍵帽、碼格）另外仲會自己標一次
`localeList`，所以就算部機語言設成英文（Android 上面一樣會跌落 Noto Sans CJK SC）
都唔會走樣。日期一律明文寫死 `Locale.US`，唔會俾呢個影響。

#### 揀唔到畫面 API 嗰陣

Compose 桌面版喺 Linux 行 OpenGL（Skiko 個 `LinuxOpenGLRedrawer`）。某啲 X11／驅動／
合成器組合之下，Skiko 會喺 `XVisualIDFromVisual` 度 SIGSEGV（`hs_err_pid*.log`），
或者卡死喺 `glXSwapBuffers`。呢個係上游問題，唔喺呢個 App 度修得到；撞到就改行軟件繪圖：

```bash
JAVA_TOOL_OPTIONS=-Dskiko.renderApi=SOFTWARE_FAST ./gradlew :desktop:run
# 裝咗嘅版本一樣：JAVA_TOOL_OPTIONS=-Dskiko.renderApi=SOFTWARE_FAST cangjie-practice
```

#### JVM 同 JRE

桌面版行（同打包入安裝檔）嘅 JRE 係 **JDK 25**（最新 LTS），由 Gradle toolchain 自己搵：
優先 OpenJDK 系嘅發行版（Adoptium、Debian、Red Hat、Azul…），唔會靜靜雞將 Oracle JDK 包入安裝檔；
部機冇 JDK 25 就退返用行緊 Gradle 嗰個 JDK。Kotlin 照舊出 JVM 21 bytecode（同 Android 一樣），
淨係「行嗰個 JVM」升咗級 —— 用 25 嗰陣會開 `-XX:+UseCompactObjectHeaders`（JEP 519，物件頭由 12 byte
縮到 8 byte），Compose 嗰大堆細物件慳到一成幾記憶體。


Skiko 同 androidx.sqlite 都要 `System.load()` 自己隻 native library，JDK 24（JEP 472）
開始每次都會喺 stderr 嘈四行 `WARNING: A restricted method … has been called`。
`desktop/build.gradle.kts` 落咗 `--enable-native-access=ALL-UNNAMED`，`:desktop:run`
同 jpackage 出嘅安裝檔兩邊都收到聲；`:shared:desktopTest` 嘅測試 JVM 都一樣有（`shared/build.gradle.kts`）。呢個唔淨只係眼不見為淨 —— 個 warning 自己都寫住
「Restricted methods will be blocked in a future release」，遲早唔加就開唔到。

---

## 自己編譯

使用 JDK 25、Android SDK 37.2 同 Build Tools 37.0.0。Gradle Wrapper 固定發行版嘅 SHA-256，
依賴版本集中喺 `gradle/libs.versions.toml`。Android 用 AGP 內置 Kotlin，`targetSdk 37`、
`minSdk 24`。Android 同桌面共用 JVM 21 bytecode。完整版本及打包步驟見[工具鏈](docs/TOOLCHAIN.md)。

UI 用 Material 3 Expressive。因為要兩個平台共用，material3 同 adaptive 呢兩批
**行 JetBrains 個 Compose Multiplatform port**（`org.jetbrains.compose.material3` 同 `…material3.adaptive`），
androidx 嘅 `material3:1.5.0-alpha28` 喺 JVM 只出到 `jvmStubs`（stub，行起上嚟會拋錯），
桌面用唔到。JetBrains 個 port 嘅 expressive API 齊晒（`ShortNavigationBar`、
`ToggleButton`、`ButtonGroup`、`LinearWavyProgressIndicator`、`ContainedLoadingIndicator`、
`MotionScheme` 同 `*Emphasized` 字體）。

Navigation 3 就啱啱相反：`navigation3-runtime` androidx 自己已經係 KMP（有真 desktop
target），照用；但 `navigation3-ui`（`NavDisplay`）androidx 側仲係 `jvmStubs`，所以
行 `org.jetbrains.androidx.navigation3:navigation3-ui`（1.2.0-rc01）。

Release build 開咗 R8（`isMinifyEnabled` + `isShrinkResources`）—— 呢個 app 冇反射、
冇 JNI、冇序列化，所以 `app/proguard-rules.pro` 淨係得幾條。開完 APK 由 65 MB 跌到 46 MB（1.11 加咗詞語同字義，碼表由 11 MB 大到 14 MB，而家約 50 MB），
淨低嗰啲差唔多全部係兩隻字型（33 MB）同碼表（14 MB）。**字型同碼表照樣唔壓縮**
（`androidResources.noCompress`），執行時仲係直接 mmap。

```bash
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew packageAll        # 兩個平台一次過出齊（連源碼包）
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew :app:packageApk   # 淨係 Android
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew :desktop:packageLinuxDist   # 淨係 Linux
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew packageSource     # 淨係源碼包
```

**`packageAll` 一句出齊兩個平台**，版本一律係 `CJ_VERSION`：APK 抄去 `apk/`，
deb、rpm、免安裝版 tar.gz 抄去 `dist/`，再寫 `dist/SHA256SUMS.txt`（連 APK 一齊計，
喺 `dist/` 行 `sha256sum -c SHA256SUMS.txt` 驗得返）。以前 APK 同桌面版係分開人手出，
試過手機裝住嘅同桌面嗰個唔係同一份碼 —— 一句出齊就唔會。
`JAVA_HOME` 用 21 或以上都得；打包入安裝檔嘅 JRE 見上面〈JVM 同 JRE〉。

`packageAll` 仲會出一個**源碼包** `dist/倉頡練習-<版本>-src.tar.gz`（`packageSource`）：
淨係收版本控制應該有嘅嘢 —— build 出嚟嘅嘢、`tools/data/` 嗰幾十 MB 原始資料、
keystore、`signing.properties`、`local.properties` 一律唔入。

### 簽名

密碼**唔再**寫喺 `gradle.properties`（嗰個檔係源碼一部分，會跟住源碼包派出去）。
`app/build.gradle.kts` 順序搵：

1. 根目錄嘅 `signing.properties`（已經 `.gitignore`，唔入源碼包）：

   ```properties
   CJ_STORE_FILE=release.keystore
   CJ_STORE_PASSWORD=…
   CJ_KEY_ALIAS=…
   CJ_KEY_PASSWORD=…
   ```
2. 同名嘅環境變數（CI 用）；
3. `-PCJ_STORE_PASSWORD=…` 呢類 Gradle 參數。

三樣都冇（例如由源碼包自己 build）就出一個**未簽名**嘅 release APK，唔會成個 build 失敗。
keystore（`release.keystore`）同樣唔入版本控制；要正式發佈請用自己嘅 keystore。

### 版本號

`gradle.properties` 嘅 **`CJ_VERSION`** 一個位定曬，APK、deb、msi、dmg 全部攞同一條數，
唔會出現「Android 係 1.8、桌面係 1.8.0」噉樣各行各路。要寫成「主.次.修」三段 ——
jpackage 唔收兩段嘅版本，所以三段係硬性要求。

Android 個 `versionCode` 唔使人手加，由版本號砌返出嚟（`1.9.0` → `10900`，
即係 `主×10000 + 次×100 + 修`），咁就唔會改咗 `versionName` 唔記得加 `versionCode`、
部機當同一個版本唔肯升級。舊版嗰個人手加上去嘅 `9` 細過佢，升得返。

### 圖標

深綠底、米白色嘅「倉」（倉頡個「倉」）。母版係向量，擺喺 `art/`：

```
art/icon.svg             整個圖標：圓角綠底 + 倉
art/icon-foreground.svg  淨係個「倉」，透明底（Android adaptive icon 嘅前景層）
```

三個平台嘅圖標全部由呢兩個檔生出嚟，行 `python3 tools/make_icons.py` 重新生成：

| 平台 | 檔案 | 點用 |
|---|---|---|
| Android | `res/drawable/ic_launcher_foreground.xml` | adaptive icon 嘅前景，一個 vector drawable 應付曬所有密度；主題化圖標（單色層）照用同一條路徑 |
| Android（API 24–25） | `res/mipmap-*/ic_launcher.png` | 舊系統冇 adaptive icon，跌返落呢五張點陣圖 |
| Linux | `desktop/icons/icon.png` | jpackage 攞去做 `.desktop` 個 `Icon=` |
| Windows | `desktop/icons/icon.ico` | 一個檔入面擺曬 16–256 px，工作列同檔案總管各自揀啱嗰個 |
| macOS | `desktop/icons/icon.icns` | app bundle 個圖標 |
| 桌面（行緊嗰陣） | `icon.png`（喺 jar 度） | 視窗左上角同工作列，見 `desktop/Main.kt` |

「倉」字唔係靠字型渲染 —— 同 `AuxGlyphs.kt` 嗰啲字形一樣，輪廓由 Noto Serif CJK TC Bold
抽咗出嚟變成一條路徑（`fontTools` 抽，Y 軸要反轉），所以邊部機都畫到一模一樣，
唔會因為個系統冇襯線中文字型就變樣。字身大細同圓角比例（字高 = 本體 62.5%、
圓角 = 18.75%）係由舊版 PNG 度返嚟，望落同以前一樣。

**置中**：向量同點陣圖（PNG／ICO／ICNS）用同一條計法擺位（`Glyph.placement`）。唔係淨係將外框置中 ——
「倉」頂係個尖尖嘅人字頂，重嘅係下面嗰幾橫同口字，外框置中之後重心低咗、望落會沉，
所以對準中心嘅係由外框中心行向重心一半（`OPTICAL = 0.5`）嗰點，個字向上、向左移少少。
1.11.0 或之前 PNG 用 PIL 嘅 `anchor="mm"` 擺位（對準字型行高中線，唔係個字實際嘅墨），
成個字低咗 3.6／108，桌面版同舊 Android 嘅圖標一睇就知唔置中。

---

## 重建碼表資料庫

`app/src/main/assets/cangjie.dbz` 係一個 gzip 咗嘅 SQLite 資料庫，由 `tools/` 生成：

```bash
./tools/fetch_sources.sh          # 下載碼表、Unihan、教育部辭典、字型
python3 tools/build_db.py         # 產生 tools/data/cangjie.db.gz（單線程，2026 年嘅手提電腦約半分鐘）
cp tools/data/cangjie.db.gz app/src/main/assets/cangjie.dbz
python3 tools/patch_readings.py   # 補讀音（粵拼、拼音、注音）
python3 tools/patch_meanings.py   # 補中文釋義（教育部）
python3 tools/patch_lexicon.py    # 補粵典釋義、英文、詞語、港台字形標準（要喺 patch_meanings 之後）
python3 tools/verify_readings.py app/src/main/assets/cangjie.dbz   # 核一次讀音，冇問題先返 0
```

1.15.0 嗰次（碼表 v8）用嘅版本：Unihan **18.0.0**、Cangjie5／Cangjie3-Plus／cjkvi-ids 2026-10 嘅 master
（兩個碼表同 v7 嗰次逐個字比過，一個碼都冇變）、教育部辭典 2026-09-29、CC-CEDICT 2026-10-11。
`patch_lexicon.py` 會將 Unihan 個版本寫落 `meta.unicode`，設定頁「資料」嗰格會顯示。

**上游未收嘅新字**：Unicode 18.0 喺擴展 D 區尾加咗 **U+2B81E**（IRG 文件講明係 U+6B25「欥」
拆出嚟嘅日字旁寫法，即係 ⿰日欠），兩個碼表同 IDS 都未收。日同曰都係 A，所以碼同欥一樣係 `ano`。
`build_db.py` 嘅 `SUPPLEMENT`、`build_split.py` 嘅 `IDS_EXTRA`、`readings.py` 嘅 `EXTRA_VARIANTS`
（借欥嘅讀音，來源照標「異體」，唔會俾聲旁推導讀成「欠」）三處一齊補；上游一收錄就用返上游嗰份。

> 注意：asset 唔可以用 `.gz` 做副檔名 —— aapt2 會自動解壓佢再改名，令 app 搵唔到個檔。所以用 `.dbz`。

### 資料庫結構

```sql
chars(cp PRIMARY KEY, cj3, cj5, p3, p5, sk, rad, jp, py, df, tier, flags, rank, blk, bpmf, rsrc, zh,
      en, yue, hkf, twf)           -- en／yue／hkf／twf 係 v7 加嘅，見下面〈詞語、英文、香港粵語釋義〉
codes(gen, code, cp, pri)          -- 248,875 行，反查用
split(cp, gen, op, code, parts)    -- 83,188 行，逐字拆碼；gen 0 = 兩代通用
words(w PRIMARY KEY, jp, py, en, yue, hen, src)   -- 31,321 個詞語
cw(cp, r, w)                       -- 字 → 詞語，每字最多 12 個，r 係常用度名次
meta(k, v)
```

`split.parts` 用緊湊格式：每個部件三個單位 —— 部件字 + 佢出幾多個碼 + 取碼方式
（`F` 全取、`H` 首尾、`T` 首次尾、`D` 首次、`S` 只取首、`E` 只取尾、`L` 部件本身嘅碼同貢獻嘅碼唔同）。
例如「謝」係 `言2H射3T`，配 `code` 欄 `yrhhi` 就還原到 言→YR、射→HHI。

`tier` 由常用度分層：**0 唔係漢字**（部首、筆畫、假名、注音、希臘字母、標點…碼表照收、
查得到，但唔會出題）、1–3 香港小學一至六年級（Unihan `kGradeLevel`）、4 Big5 常用字區、
5 Big5 次常用字區、6 HKSCS／國際核心字集、7 其餘基本區、8 擴展 A 與相容區、9 擴展 B 以上。
所有練習範圍都由 tier 1 起計，所以「全部 Unicode 漢字」出到嘅一定係漢字。

`blk` 係 Unicode 區塊代號（`URO`、`ExtA`…`ExtJ`、`Compat`、`CompatSupp`，
連 `Kangxi`、`Strokes` 呢啲非漢字區）。區塊表喺 `tools/blocks.py` 同
`app/.../data/UnicodeBlocks.kt` 兩邊，改就兩邊一齊改。
App 唔用 `Character.isIdeographic` —— 佢跟裝置嗰個 ICU 嘅 Unicode 版本，
舊機唔識擴展 H／I／J 區，會當隻字唔係漢字。

---

### 讀音（粵拼、拼音、注音）點嚟

Unihan 得四萬幾個字有普通話音（`kMandarin`）、三萬個有粵音（`kCantonese`），
碼表十萬個字**一大半查唔到音**，多數係擴展 B 區以上嘅罕用字。`tools/readings.py`
分三層補，每個字標返個來源落 `rsrc` 欄（粵拼低 4 bit、拼音 bit 4–7、
bit 8 = 兩地讀音有分歧，見下面注音嗰段）：

| `rsrc` | 來源 | 粵拼 | 拼音 |
|---|---|---:|---:|
| 1 | 字典（Unihan `kMandarin`／`kCantonese`／`kHanyuPinyin`／`kXHC1983`／`kTGHZ2013`／`kSMSZD2003Readings`／`kCheungBauer`…） | 29,946 | 44,368 |
| 2 | 異體字（相容漢字、繁簡、康熙部首…借佢本字個音） | 1,289 | 1,454 |
| 3 | 聲旁推導 | 25,455 | 15,378 |
| 0 | 補唔到，留空 | 47,253 | 42,743 |

聲旁推導：由 IDS 拆出形旁（同隻字個部首對得上嗰件）同聲旁，再由「同一個聲旁、
已知讀音」嗰班字投票。隻字有另一種讀音（推粵拼嗰陣就係拼音）就先篩返夾得埋嗰批，
準確率高一大截。攞有字典音嘅字做交叉驗證：**全對約 65%、聲韻啱約 82%（聲調最易錯）**。
投票分歧大嗰批（交叉驗證得兩成幾啱）唔要 —— 讀錯過冇得讀更誤導；想睇嘅話
`readings.complete(keep_guess=True)`。

推返嚟嘅音 app 一定會標住（字典查字卡度寫「異體」／「推」同解釋，出題嗰陣個藥丸加「?」），
唔會扮字典音。

注音（`bpmf`）Unihan 根本冇呢欄，係由普通話拼音轉（`tools/bopomofo.py`）。
聲母韻母對照跟教育部[《漢語拼音與通用拼音對照表》](https://crptransfer.moe.gov.tw/files/970918duizhao.pdf)，
Unihan 出現過嘅 439 個音節，除咗三個爛資料（`r`、`l`、`zn`）全部轉得到。兩個位要注意：

- **注音跟台灣審定音。** UAX #38 講明 `kMandarin`「When there are two values, then the
  first is preferred for zh-Hans (CN) and the second is preferred for zh-Hant (TW)」——
  即係有兩個值嗰陣，第一個係大陸音、第二個先係台灣音。注音係台灣用嘅，所以由第二個轉；
  拼音欄就照 Unihan 原本次序（大陸音行先）。全碼表有 **118 個字**兩地讀音唔同
  （地 dì／de、乾 gān／qián、堤 tí／dī…），呢啲字兩行讀音望落唔對頭，
  所以 `rsrc` bit 8 會標住，UI 出個「台」字同一句解釋。
- **輕聲個點標喺前面。** 拼音冇調符即係輕聲（Unihan 就係咁寫：「了」`le`、「的」`de`），
  注音要跟教育部寫法將「˙」擺喺注音符號**之前** —— 「了」＝ `˙ㄌㄜ`、「的」＝ `˙ㄉㄜ`
  （對得返[《重編國語辭典修訂本》](https://dict.revised.moe.edu.tw/)嘅「ㄌㄨㄛˊ ˙ㄅㄛ」蘿蔔）。
  全碼表 **351 個字**有輕聲讀音，其中 **53 個**首選音就係輕聲（Unihan 18 補返好多擴展區字漏咗嘅聲調，
  以前 494／215 個入面有一大批其實唔係輕聲，係字典冇標調）。
- **一個字讀成幾個音節**：「瓲」Unihan 18 寫 `túnwǎ`（一個字代表「噸瓦」）。注音逐個音節各自帶調再連埋
  （`ㄊㄨㄣˊㄨㄚˇ`），同「浬 hǎilǐ」「瓩 qiānwǎ」一樣；`verify_readings.py` 認得呢種寫法。

其餘兩地讀音本身嘅分歧（「和」hàn／hé 之類）唔係轉換錯，係兩地標準本來就唔同。

改完讀音唔使成個碼表重 build（`build_db.py` 要成個重新拆碼），
`python3 tools/patch_readings.py` 直接套落 `cangjie.dbz`。套完（或者 Unihan 出新版
重 build 完）行 `python3 tools/verify_readings.py` 核一次：格式、同官方 Unihan 對唔對得返、
注音係咪跟台灣序、輕聲點位置、來源標記 —— 一句問題都冇先返 0。

---

### 中文釋義點嚟

Unihan 個 `kDefinition` 係英文，而且得 **23,285 字**有。中文就用中華民國教育部
[《重編國語辭典修訂本》](https://language.moe.gov.tw/001/Upload/Files/site_content/M0001/respub/dict_reviseddict_download.html)
嘅開放資料（`tools/meanings.py` 抽單字條目，`tools/patch_meanings.py` 套落碼表）：
全本 163,920 條入面有 **11,327 個單字**，其中 **11,217 個**喺碼表度。

覆蓋率按常用度：

| 層 | 內容 | 有中文釋義 |
|---|---|---:|
| 1–3 | 香港小學一至六年級 | 2,621 / 2,632（**99.6%**） |
| 4 | Big5 常用字區 | 2,797 / 2,827（99%） |
| 5 | Big5 次常用字區 | 4,248 / 7,641（56%） |
| 6–9 | HKSCS 以上、擴展區 | 1,551 / 89,899（2%） |

即係練小學字同常用字幾乎每個都有中文；再罕用嘅就靠英文補，所以設定入面揀「中文」
實際上係**中文行先、冇先出英文**，唔會出一版吉。

**點解揀呢本**：教育部《異體字字典》收字最多（十萬幾），但係到而家都未開放授權；
《重編國語辭典修訂本》係公眾授權，而且係台灣教育部嘅審定本，夠權威。

**授權要留意**：呢批資料係「創用 CC 姓名標示－**禁止改作** 3.0 臺灣」。所以由
`meanings.py` 到畫面，`釋義` 一路都係**原文照搬** —— 唔改寫、唔摘要、唔淨係攞第一條。
出題卡位細就淨係喺畫面度截住尾（同 CSS 個 ellipsis 一樣），完整原文喺字典嘅字卡度
睇得返曬，下面仲會標明出處。多音字（「行」ㄒㄧㄥˊ／ㄏㄤˊ）每個音一條，全部保留。

存落 `chars.zh` 用緊湊格式：一條係 `注音 + US(\x1f) + 釋義`，條同條之間用 `RS(\x1e)` 分隔。
App 側見 `data/CharMeaning.kt`。

---

### 詞語、英文、香港粵語釋義、港台字形標準點嚟

`tools/lexicon.py` 讀原始資料，`tools/patch_lexicon.py` 套落碼表（v7）。App 側見 `data/Lexicon.kt`，
書目同授權一份清單（`data/Sources.kt`）同時畀 App 嘅「資料來源與授權」頁同呢份 README 用。

| 內容 | 來源 | 點用 | 授權 |
|---|---|---|---|
| 香港粵語釋義、例句、詞語粵語解釋 | 粵典 words.hk（Lau et al., 2022, LREC DCLRL 工作坊） | **淨係收「已公開」條目**（16,601／59,370 條）；1,727 個字、13,744 個詞 | Non-Commercial Open Data License 1.0 |
| 英文釋義（按讀音分）、詞語英文同拼音 | CC-CEDICT（MDBG，2026-10-11） | 11,695 字、100,186 個詞候選；交叉參考 `著\|着[zhao2]` 改寫做 `著 (zháo)` | CC BY-SA 4.0 |
| CC-CEDICT 詞語嘅粵拼 | CC-CEDICT Cantonese Readings（Pleco，2015） | 粵典冇收嗰啲詞 | CC BY-SA 3.0 |
| 詞語排序 | SUBTLEX-CH（Cai & Brysbaert, 2010, *PLOS ONE*）＋ 粵典語料庫詞頻 | **淨係排次序，數字唔入 App** | 論文 CC BY；詞頻表公有領域 |
| 香港標準字形 | 《常用字字形表》（香港教育學院，2000），經 Unihan `kHKGlyph` | 邊啲字係字形表收錄嘅寫法 | Unicode License |
| 港台慣用字形對照 | OpenCC `HKVariants`／`TWVariants` | 衛→衞、溫→温、着→著… | Apache-2.0 |

**詞語點揀**：候選係 CC-CEDICT 同粵典嘅二至四字詞，分數 =
log₁₀(1 + SUBTLEX 每百萬) + log₁₀(1 + 粵典語料每百萬) + 粵典有收（+0.5）−
專名（冇粵典條目又全部讀音都係專名，−1）。兩個詞頻一個係普通話字幕、一個係香港粵語語料，
一齊計先唔會偏向任何一邊（「銀包」「散銀」呢啲香港詞同「分析」「執行」呢啲書面詞都揀得到）。
每字取頭 12 個；有詞頻證據嘅唔夠 6 個先用冇詞頻嘅補。

**港台標準字形點定**：
- 香港：OpenCC HKVariants 有寫就跟佢；唔係就睇 Unihan `kHKGlyph`（《常用字字形表》）有冇收；
  冇就搵字形表**自己標**嘅異體（`kSemanticVariant` 來源寫 `kHKGlyph`）或者 Z／相容／繁簡異體。
  其他來源（Lau、Matthews…）嘅語義異體唔信 —— 佢哋只係話意思通，唔等於同一個字：
  一開始照信，「蟹」推咗做香港寫「蠏」、「吊」變「弔」。字形表同一個編號收兩個寫法嘅（綫／線、裏／裡），兩個都當香港標準。
- 台灣：教育部有正式釋義就係正字；釋義淨係「「X」的異體字。」就跟 X；教育部冇收（着）就睇 OpenCC TWVariants。
- 結果：6,466 字有香港標準、14,064 字有台灣標準，兩地寫法唔同 189 字。

**授權要留意**：
- 粵典個授權只包「已公開」條目，其餘係版權保留，`load_wordshk()` 一律跳過；發佈要附英文版權告示、
  免責聲明、《特別鳴謝》名單同網站連結（App「資料來源與授權」頁撳「睇授權告示」有齊，一字不改），
  **唔可以商用、唔可以再授權** —— 呢個 App 免費、冇廣告，所以得；想商用要自己搵粵典傾。
  粵典嘅下載頁要交一張「索取資料」表格（三欄都唔係必填），`fetch_sources.sh` 會交一張空白表格攞連結。
- CC-CEDICT 係 CC BY-SA：由佢衍生嘅詞語同英文資料（`words.en`、`chars.en`）同樣以 CC BY-SA 4.0 發佈。
- 教育部嗰份照舊原文照搬。異體字（綫）出正字（線）嗰份嗰陣，前面個「〔同「線」〕」係 App 自己加、
  用六角括號分開，唔會混入原文。

**冇用嘅**：香港教育局《香港小學學習字詞表》同《中英對照香港學校中文學習基礎字詞》
（有字詞同英文解釋，本來最啱）。[教育局網站嘅版權告示](https://www.edb.gov.hk/tc/important-notices/)寫明
「除非獲明確准許或事先書面授權，嚴禁將該等版權作品複製、改編、分發、散布，或提供予公眾」，
包入一個會派出去嘅 App 就係分發。教育部《異體字字典》都仲未開放授權（要個案申請）。
中大《漢語多功能字庫》版權所有，同樣冇用。

---

### 逐字拆碼點嚟

`tools/build_split.py` 用 CHISE／CJKVI 嘅 IDS 部件資料，試將每個字嘅倉頡碼切成幾段，
每段都要係對應部件嘅合法取碼（全碼／首尾／首次尾…）。**砌返埋一定要等於該字嘅倉頡碼**，
對唔上就寧願唔收，所以唔會出現亂拆。

部件本身嘅碼唔一定等於佢喺字入面貢獻嘅碼（「亻」單獨係 OL，喺字入面只出 O），
呢啲對應係反覆推斷自動學返嚟：淨低一個未知部件嗰陣反推佢嘅碼段，夠票數先收。
咁樣學到 亻→人、氵→水、艹→廿、辶→卜、忄→心、扌→手、宀→十 等等三百幾個部件。

覆蓋率（五代）：小學用字 85–95%、Big5 常用字 95–98%、擴展 B 區以上 71%。
拆唔到嘅字（連體字、字形太特殊）會顯示連體字取碼法或者逐個字根。

拆解圖同動畫（`ui/SplitDiagram.kt`）嘅部件位置係由 IDS 嘅結構運算子（⿰⿱⿴…）推返出嚟，
用向量畫 —— 好多系統字型根本冇呢啲描述符，直接寫出嚟會變豆腐格。`split` 表有時拆得比運算子深
（標住 ⿰ 但拆到三件），呢種情況就順住讀序排落去，位置只求睇得出結構，唔係要同真字形一模一樣。

### 拆字動畫同「移除動畫」

時間表（`SplitTimeline`）係純計數，一段一段：開頭睇成個字 →（分體字）喺原字上面標出部件位置 →
逐件落格（演埋「本身成串碼 → 劃走 → 定案」）→ 砌返埋。每段完結就係「下一步」停嘅位，每段一句字幕。
落地用調細咗彈力嘅 easeOutBack（`settle()`），比純減速嗰種「啪」一聲擺返入位清楚好多；
以前連體字成串字根同一條曲線由正中間平移出嚟，生硬就係嚟自呢度。

Android「無障礙 → 顏色及動作 → 移除動畫」會將 Compose 嘅 `MotionDurationScale` 設做 0，
所有 `animateTo` 一開始就跳去終點。拆字動畫係用家自己撳先播、隨時暫停得嘅**教材**，
所以播放嗰段包住 `withContext(TeachingMotion)`（`scaleFactor = 1`），照正常速度行；
卡片變色、展開收埋嗰啲純裝飾嘅過渡照跟系統。偵測到系統閂咗動畫會出一句細字講明點解呢度仲會郁，
同埋可以用「上一步／下一步」逐段睇。`TeachingMotionTest` 用一個假時鐘證明：唔包就一兩格跳去尾，
包住就逐格行足一秒。

## 技術

Kotlin Multiplatform ・ Compose ・ Material 3 Expressive ・ Navigation 3 ・
targetSdk 37 ／ minSdk 24 ／ JVM 21

### 一套碼、兩個平台

```
shared/    App 嘅正身：成個 UI、engine、data 都喺呢度
  jvmCommonMain/ ← 一萬五千幾行差唔多全部喺呢度
  androidMain/   ← 14 個 actual
  desktopMain/   ← 14 個 actual
  desktopTest/ ← 測試（兩個平台共用同一份碼，測一次就夠）
app/       Android 外殼：MainActivity（edge-to-edge）＋ Application（入 context）＋ assets
desktop/   桌面外殼：main() 開個窗、掛條餐單；icons/ 係 jpackage 打包用嘅圖標
art/       圖標母版（SVG），三個平台嘅圖標都由佢生出嚟
tools/     資料同資產嘅生成工具（碼表、讀音、拆碼、圖標）
```

**個正身唔放 `commonMain` 而係放 `jvmCommonMain`。** 兩個 target 都係 JVM，所以
`java.io.File`、`SimpleDateFormat`、`Calendar`、`GZIPInputStream` 呢啲照用得，
唔使為咗遷就一個假設會有 iOS／wasm 嘅 `commonMain` 而改寫（呢個 app 唔會有）。
`shared/build.gradle.kts` 用 Kotlin 官方嘅 hierarchy template 加咗一個 `jvmCommon` 組
（`withJvm()` 加 Android 嗰個 target），`androidMain` 同 `desktopMain` 自動掛喺 `jvmCommonMain` 下面 ——
1.12 或之前係人手 `dependsOn`，Kotlin 每次 build 都嘈「Default Kotlin Hierarchy Template Not Applied Correctly」。

真正要 `expect`／`actual` 嘅得十四樣（`platform/Platform.kt`）：
資料夾位置、平台名、內置資源（assets／classpath）、SQLite driver、設定儲存、字型、
震動、有冇實體鍵盤、備份檔嘅存／讀（Android SAF、桌面 `FileDialog`），
同埋四樣 Android 專屬嘅系統嘢（動態色支唔支援、Material You 主色、系統對比度、
狀態列圖示深淺 —— 桌面全部係 no-op 或者 `null`）。

`SettingsStore` 個 `snapshot()`／`restore()` 係備份用嘅，值一定要**連型別**一齊帶
（`i:20`、`b:true`、`s:practice`）—— Android 嘅 SharedPreferences 分 int／boolean／string，
攞錯型別會即刻 `ClassCastException`，桌面嗰個 properties 檔就冇呢個分別。
`SettingsStore` 本身係普通 interface（兩邊各自實作：Android `SharedPrefsSettingsStore`、
桌面 `FileSettingsStore`），淨係 `settingsStore()` 呢個工廠函數係 `expect`。

碼表同進度庫由 `android.database.sqlite` 換咗做 **`androidx.sqlite`**：兩邊寫同一套查詢，
只係 driver 唔同（Android 用系統嗰個 `AndroidSQLiteDriver`，桌面用自帶 native library
嘅 `BundledSQLiteDriver`）。要留意 `SQLiteConnection` **唔係** thread-safe（以前個
`SQLiteDatabase` 係），所以 `data/Sql.kt` 每個操作都攞住同一把鎖 —— 作答紀錄喺背景線寫、
進度頁同時喺度讀，冇鎖會撞。

### 測試

```bash
./gradlew :shared:desktopTest
```

測試放喺 `shared/src/desktopTest`（同 `desktopMain` 同一個 module，所以
`internal` 嘅嘢都掂到，唔使為咗測試放寬可見性）。測住嘅係淨係讀碼唔夠放心嗰啲：

- `BackupTest` —— 「防篡改」一定要真係改個檔試：逐個 byte 咁翻（檔頭全部、內容抽樣），
  確認每一 byte 改咗都還原唔到，同埋密碼模式錯密碼開唔到、加咗密之後個檔入面搵唔返明文。
  仲有惡意檔案：gzip 炸彈解到上限就停、讀一個「無限長」嘅檔讀到 64 MB 就停、
  檔頭寫二十億圈 PBKDF2 即刻拒絕、型別亂咗或者認唔到嘅設定還原時丟走。
- `SplitQuizTest` —— 拆碼練習：四個唔同選項、答案一定喺入面、干擾項唔可以係另一個收錄碼（車 JWJ 同 XJWJ）、
  部件取碼題嘅選項全部係同一件部件嘅其他取法、部件用咗未學嘅字母就唔考、題庫唔夠出少啲唔會死循環。
- `SplitTimelineTest`、`TeachingMotionTest` —— 拆字動畫：逐步停留點遞增、每到一個停留點嗰段已經做完、
  原字由頭到尾留低做參照；系統閂咗動畫都照逐格播。
- `SplitTakeTest` —— 由部件本身嘅碼反推「取咗邊幾個位」（動畫同拆碼練習都靠佢）。
- `TypingSessionTest` —— 停錶、跳過、三個判斷模式；每題流水號（延時跳題靠佢認返
  過咗期未，唔會一下跳兩題）；答錯再試返啱唔會當多一次作答；答錯撳 Backspace 淨係刪最後一個碼。
- `LexiconTest` —— 碼表緊湊格式（粵典條目、CC-CEDICT）解唔解得返；教育部「「X」的異體字」認唔認得出；
  字義標準揀香港／台灣邊本行先；異體字出正字嗰條嗰陣標記同原文分開。
- `RadicalQuizTest` —— 字根測驗：答啱落下一題之後，淡出緊嗰個答案框攞到嘅照舊係
  上一題、照舊係「答啱」（1.10.1 桌面版就係喺呢度閃一下紅色「答錯」）；連撳兩下只計一次、
  選項四個唔同字母、唔會連續出同一個字形；出題池得一個字形（課程重複放幾次做加權）唔會死循環。
- `SchedulerTest` —— 自適應重溫嘅公式：`R(S) = 0.9` 呢個定義、目標保留率同間隔嘅關係、
  答啱一定升穩定度答錯一定跌（但永遠大過零）、**停咗一排返嚟答啱嘅得益大過準時答啱**、
  連錯廿次唔會爆數、四個鐘之內再答唔會當多一次複習、同一堂唔會連扣兩次、
  自我校準嘅方向同上下限、積壓最多佔配額三成、同一個 seed 出同一個結果。
- `CurriculumTest` —— 課表：24 個字母唔重唔漏而且次序同口訣一樣、第 1 課一定要夠四個字母
  （唔係字根測驗出唔到四揀一）、每課都有字形可以考（空 list 會令 `RadicalQuiz` 一開就爆）、
  八條拆碼規則逐條有課教到、過關條件（三部分都要夠、用咗提示唔計答啱、一路跳過過唔到關、
  拆碼練習出唔到題就唔計嗰部分）、四個階段溫習跟喺每類最後一課後面而且唔考未教嘅字母。
- `SettingsStoreTest` —— 桌面版設定檔改咗喺背景寫之後，改完一定寫得落檔、重開讀得返；
  還原備份即刻寫；測試用嘅臨時資料夾刪咗之後唔會幫佢起返；寫檔失敗（磁碟滿、權限）之後
  再改設定照樣會再排寫檔（1.13.0 或之前會一路唔寫，要等收工先補）。
- `ProgressDbTest` —— 排程寫落資料庫嗰層：`INSERT OR REPLACE` 有冇寫齊全部欄
  （漏一個就每答一題靜靜雞抹走成個記憶狀態，而且測試好可能仲係綠）、錯字簿嗰個格數
  係咪真係由間隔推返、由舊版升級到期時間有冇郁過、還原舊備份（冇 `#sched` 嗰段）會唔會
  變成成本簿一次過到期、**積壓三百個嗰陣啱啱到期嗰啲仲撈唔撈得返出嚟**、
  剔走一隻字會唔會連排程一齊清、今日新字點計。

### 狀態機同畫面分開

出題、判啱錯、計分全部喺 `engine/`：`TypingSession`（練習、課程、挑戰、文章、重溫）、
`SurvivalGame`（生存挑戰嘅命同分）、`RadicalQuiz`（字根測驗）、`SplitQuiz`（課程嘅拆碼練習）、
`Scheduler`（自適應重溫嘅公式），連埋答題狀態 `CodeState`（1.15 之前擺錯咗喺 `ui/`，令 engine 倒過嚟依賴畫面層）。
五個都唔識畫嘢、亦唔識資料庫，所以上面啲測試直接喺 JVM 度行，唔使開畫面；
畫面（`ui/screens/`）淨係讀佢哋嘅 state、將撳掣轉做呼叫。狀態機放喺 `AppViewModel`，
轉 tab 再返嚟題目同分數都仲喺度。課表（`data/Curriculum.kt`）一樣係純資料加純函數；
拆字動畫嘅時間表（`ui/SplitDiagram.kt` 嘅 `SplitTimeline`）亦係純計數，測得到。

共用嘅畫面元件：字典字卡、課程字例、拆碼練習答案框都用同一個 `SplitBreakdown`（`ui/SplitBreakdown.kt`）；
字根表、字根測驗、課程、拆碼法嘅「字例＋字根」、規則卡同查碼都喺 `ui/Examples.kt`。

**動畫淡出嗰陣唔好即場讀「而家」嘅狀態。** `AnimatedVisibility` 收起嗰幾百毫秒仲會照畫，
嗰陣題目通常已經換咗 —— 所以答案框畫嘅係答完嗰刻影低嘅結果（`RadicalQuiz.lastVerdict`、`SplitQuiz.lastVerdict`、
`TypingArea` 嘅 `FeedbackRow`）。同一段碼 Android 同桌面行出嚟可以唔同：1.10.1 喺 Android
睇唔到，桌面版就每答啱一題都閃一下紅色「答錯」，所以兩邊都要試。

### 自適應重溫（`engine/Scheduler.kt`）

舊版係 Leitner 五格：固定 0／1／3／7／21 日，答啱升一格、答錯跌返零格。三個死症 ——
分辨率得五格（一隻你識到爛同一隻啱啱記得住嘅字，喺第五格係一模一樣）；
**完全唔理你隔咗幾耐先答**（停咗兩個月返嚟答啱，同準時答啱一樣升一格，但前者其實
證明咗你記得實好多）；亦冇得按你自己嘅表現調校。

而家行 FSRS 嘅簡化版，三個量：**穩定度 S**（記憶跌到九成嗰陣嘅日數）、**難度 D**（1–10）、
**可提取度 R**（而家仲記得嘅機會）。

```
R(t) = (1 + F·t/S)^(−C)          C = 0.5，F 由 R(S) = 0.9 定死
間隔 = (S/F)·(目標保留率^(−1/C) − 1) × 全域倍數
```

- **目標保留率**（設定入面 70–95%，預設 90%）就係個旋鈕：90% 嗰陣間隔啱啱好等於 S，
  85% 係 1.64 倍（練少啲、忘多啲），95% 係 0.46 倍（練密啲）。
- **評分**由你自己嘅資料推：答錯或者露咗答案 = Again；用過提示、或者慢過自己平均兩倍 = Hard；
  快過平均七成 = Easy；其餘 Good。「平均」係每碼幾多毫秒嘅滾動基線（EWMA，夾住 200–8000ms，
  所以中途去咗沖涼嗰題唔會搞爛個基線），而且**逐個碼長分開存** —— 作答時間包住「諗個碼」
  嗰段固定開銷，除以碼長只係部分修正，共用一條線嘅話一碼字（日、月）次次判「慢」、
  五碼字次次判「秒答」，啱啱同「碼長越長越難」相反。
- **停咗一排返嚟唔會蝕底**：R 越低嗰陣答啱，穩定度升得越多 —— 呢個正正係 Leitner 睇唔到嗰樣嘢。
- **同一堂之內撞返同一隻字**（重溫池同新字池都有佢、或者答錯咗即刻重做）唔會當一次獨立複習：
  四個鐘之內再答，只計次數，唔郁穩定度同到期時間；同一堂亦唔會連扣兩次。
  （同 `TypingSession.takeFirstResult()` 守緊嘅係同一條原則。）
- **自我校準**：每儲夠 50 次「隔咗一日以上」嘅複習就計一次實測保留率（＝ 冇答錯嘅比率；
  用咗提示、答得慢都仍然係「記得返」，所以照計），
  再按佢調一個**全域間隔倍數**（一次最多郁 ±0.15 —— 係 log 尺度，即係最多 ×1.16／×0.86，
  夾喺 0.5–2.0）。唔使訓練十七個參數，
  淨係調一個標量，但佢直接對準用家最關心嗰個數。字同字根字形各有各嘅倍數。
  進度頁會寫返出嚟（「目標保留 90%・實測 84%・間隔 ×0.78」），唔會係個黑箱。
- **積壓唔會嚇死人**：停練一個月返嚟，唔會就咁 `ORDER BY due` 將最舊（即係最難、最脆弱）
  嗰批全部推到最前 —— 分兩桶：啱啱到期嗰啲佔七成、按過期程度排；積壓嗰啲佔三成、
  按穩定度由細到大排（先救最快冧嗰批）。
- **間隔會打散**（三日以上 ±5%）：一日教十隻新字，冇打散嗰十隻字一年之後永遠同一日到期。

資料放 `progress.db` 嘅 `sched` 表（`kind`／`key`／`gen` 做主鍵：`kind 0` 係字、`kind 1` 係字根字形，
所以字根測驗都有得排期重溫）。**冇郁過舊嘅 `srs` 表**：佢仲係「錯字簿」嗰個角色，只係
`box` 同 `due` 改由排程器嗰個間隔推返（門檻 1／3／7／21 日），所以進度頁啲數、五粒點、
備份嗰七個欄全部唔使改。S、D、間隔一律 ×100 存整數 —— `data/Sql.kt` 得 `int()`／`long()`／`str()`，
傳個 Double 落去會靜靜雞變咗存字串。

升級：`PRAGMA user_version` 做記號，開 App 之後喺寫入線行一次 `migrateAsync()`，
由錯字簿砌返一份排程，**到期時間原封不動照搬** —— 升級嗰日「待重溫」同升級之前一樣。
備份加咗 `#sched`（十一欄）同 `#schedmeta`（校準出嚟嗰幾個純量，換部機都帶得走）兩段，
但係**冇升格式版本**：`readText` 個 `when` 冇 `else` 分支，
舊版讀新備份會靜靜雞跳過嗰段，其餘照還原；新版讀舊備份（冇嗰段）就由錯字簿重新推算。

### 課程（`data/Curriculum.kt`）

21 課加 4 個階段溫習，字母次序照 `Cangjie.categories`（即係口訣次序），所以同字根表、字根測驗、四大類完全對得返。
試過用「貪心」次序（每次揀加咗之後解鎖最多字嗰個字母，出嚟係 `ubtdmrog…`）：中段的確多字練
（第 12 課 1732 隻 vs 935 隻），但頭三課一樣咁少（6／19／40 vs 5／9／17），即係換次序救唔到頭幾課，
代價反而係打爛成套口訣。所以**唔換次序，改為合併頭幾課**：第 1 課一次過教 `abcd`
（單獨一個 `a` 喺 tier 1–5 得五隻字，`abcd` 有 34 隻，而且啱啱夠四個唔同字母出到四揀一）。
`z`（重）唔教（tier≤5 得「兀」「嗀」兩隻），`x`（難）唔開課，留喺最後一課講第八條拆碼規則。

取字就係一句 SQL（`CangjieDb.lessonPool`）：

```sql
SELECT cp FROM chars WHERE tier BETWEEN 1 AND 5 AND p5<>''
  AND p5 NOT GLOB '*[^abcd]*'     -- 淨係用學過嘅字母
  AND p5 GLOB '*[abcd]*'          -- 至少用到呢一課新教嗰個
ORDER BY rank LIMIT ?
```

兩個坑寫咗落註釋：字母集**空**嘅時候 `'abc' NOT GLOB '*[^]*'` 係 **1**（會原封不動撈返成個碼表，
所以要喺 Kotlin 度先截住），同埋 GLOB 分大細楷（字母集一定要細楷）。

**一課四步**（`LessonScreen`）：認字根 → 字根測驗（`RadicalQuiz`）→ 拆碼練習（`SplitQuiz`）→ 打字（`TypingSession`）。
拆碼練習係 1.15 加嘅：字根測驗考「認得字形」、打字考「打得出」，中間差一步「識唔識拆」——
以前答錯打字題淨係見到正確答案，唔知錯喺邊。兩種題：

- **部件取碼**：「謝」入面嘅「言」（本身卜一一口）喺呢度出咩碼？選項係同一件部件嘅其他取法
  （全取、首尾、首次、首次尾、首、尾），即係學倉頡最常犯嘅錯。部件本身嘅碼要淨係用學過嘅字母先出。
- **成個碼**：「明」點拆？干擾項係調轉次序、換一個學過嘅字根、少一個或多一個碼、同課其他字嘅碼；
  一定唔可以係嗰個字另一個收錄碼。

學過嘅字母太少、砌唔出四揀一（頭一兩課有機會）就跳過呢步，過關條件唔計佢。
答完個框用返字典字卡嗰個 `SplitBreakdown` 解釋，連拆字動畫都撳得。

**階段溫習**（`Curriculum.CHECKPOINTS`）：每類最後一課（第 4、11、15、21 課）後面一個，
`newKeys` 係成類字母，所以出嘅字至少用到嗰類其中一個；題數多啲（字形 12、拆碼 10、打字 20）。
**唔擋下一課** —— 做完存喺 `Prefs.checkpointsDone`（bitmask，同 `lessonDone` 一樣係學習進度，
「恢復默認設定」唔會清，「重設課程進度」先會清）。

### 導覽（Navigation 3）

冇路由字串、冇 nav graph —— back stack 就係一條 `SnapshotStateList<NavKey>`，
push 即係 `+=`。`ui/nav/NavKeys.kt` 定義有邊啲頁，`ui/nav/TopLevelBackStack.kt`
幫六個底欄項目各自開一條 stack 再攤平（官方 recipe 嗰隻做法），所以喺「字典」入面
撳咗個字入詳情、跳去「練習」、再撳返「字典」，仲係停返喺詳情度。

存檔用自訂 `Saver` 逐個 key 轉字串（`practice`、`lookup>char:38754`），
**唔用** `rememberNavBackStack` 嗰條 kotlinx-serialization 反射路 —— R8 會改走類別名。

### 跨裝置適應

三層，全部由實際攞到嘅空間決定，唔靠 `Configuration.orientation` 咁樣估：

1. **導覽** —— `NavigationSuiteScaffold`：窄機出 Expressive 嗰個矮身底欄，
   平板／摺機打開／橫向自動變左邊側欄。
2. **場景** —— Nav3 嘅 `ListDetailSceneStrategy`：字典夠闊就清單同字卡並排，
   唔夠闊就一版一版噉行。同一條 back stack，兩邊都係嗰兩個 `NavEntry`。
3. **版面** —— `ui/Adaptive.kt` 同 `TypingArea`：夠闊就左邊出題右邊鍵盤；
   窄機上下擺，鍵盤高度按剩返幾多位計，出題個大字同啲罅再按剩返嘅高度縮。

「某啲型號介面變形」真兇有兩個，兩個都喺呢度處理：
**一**，矮螢幕（分屏、細平板、非 20:9 嗰啲機）擺唔落出題卡＋碼格＋提示掣＋鍵盤，
所以出題區永遠捲得，而且大字同啲罅係按**鍵盤攞剩幾多高度**計，唔係按成個畫面計；
**二**，系統字型倍數最大 2.0 倍，`sp` 會跟住乘 —— 擺喺固定高度盒入面嘅字
（鍵帽、碼格、出題個大字）改用 `fixedSp()` 由 dp 換算，唔跟倍數；正文照用 `sp`，
因為開大字嗰啲人係真係要睇清楚。`Activity` 自己 handle `configChanges`，
所以摺開摺埋、轉方向都唔會重建，Compose 直接重新度位。

### 記憶體同執行緒

- 碼表（21 MB SQLite）唯讀開一次，process 內單例；字型 mmap 唔入 heap。
- 所有 SQLite 存取一律離開主執行緒。作答紀錄同破紀錄行同一條
  `Dispatchers.IO.limitedParallelism(1)` —— 打得快嗰陣唔會幾個 coroutine 撞埋一齊搶鎖。
- `progress.db` 開 WAL 加 `synchronous=NORMAL`（WAL 之下唔會整爛資料庫，但每答一題唔使 fsync 一次）；
  一次作答要寫 `attempts`、`srs` 同 `sched` 三張表，包埋做一個 transaction。
  個庫係 lazy 開：開檔同建表喺寫入線做，唔會喺主執行緒 construct view model 嗰陣做。
- 碼表開 `query_only`（萬一有碼寫錯落去即刻爆出嚟）、`mmap`（三十幾 MB 唯讀檔直接 map 入嚟讀）
  同 `temp_store=MEMORY`（`ORDER BY RANDOM()` 嘅暫存 B-tree 唔寫暫存檔）。
- 字典查碼用 `GLOB` 唔用 `LIKE`：碼一律細楷，GLOB 本身就係 `*`／`?` 萬用字元而且分大細楷，
  前綴查詢用得到 `ix_codes(gen, code)` 索引（LIKE 唔分大細楷，SQLite 唔會用 BINARY 索引）。
  實測前綴 `oi`：LIKE 24 ms、GLOB 1.6 ms。
- 設定值冇變就唔寫落底層（拉桿拉一下會連續 set 幾十次同一個值）。
- 設定頁嗰五個 meta 值一次過查（`allMeta()`），錯字簿嗰兩百個字嘅字料一次過查定，
  唔會碌到邊查到邊。
- 建置：configuration cache、build cache、R8 full mode、Kotlin 編譯行 in-process。

配色由 `ui/theme/Hct.kt` 自己算：HCT 色彩空間（CAM16 色相彩度 + CIE L\* 明度），
同 Google `material-color-utilities` 一樣嘅演算法，輸出對得返官方 baseline 配色
（每個色道最多差 1／255）。咁就唔使為咗一個 Material You 拉多個 library 入嚟。
`ui/theme/Palettes.kt` 負責由色階砌成 `ColorScheme`，包埋三檔對比度同純黑底。

字型分派：系統字型負責基本平面，`PlangothicP1` 負責輔助平面（擴展 B–F、I），
`PlangothicP2` 負責第三平面（擴展 G、H、J）。APK 內字型唔壓縮，執行時直接 mmap，唔使讀入記憶體。

### 安全

- **完全離線**：冇 `INTERNET` 權限，亦冇任何網絡碼；唯一對外嘅 activity 係 launcher。
- **備份檔當唔可信**：簽章條匙喺 App 度，即係人人簽得出合法備份 —— 讀檔有大細上限、解壓有上限、
  PBKDF2 圈數有上下限、設定淨係還原認得而型別又啱嘅 key（見〈讀備份嗰陣擋住乜〉）。
  Android `SharedPrefsSettingsStore` 讀到型別唔啱嘅值當冇設過，唔會令 App 一開就閃退。
- **Auto Backup** 淨係帶 `settings.xml`、`progress.db`、`progress.db-wal`（見上面〈Android 嘅 Auto Backup〉）。
- **SQL**：使用者打嘅嘢一律 bind 落去；`GLOB` 樣式先濾剩 `a–z * ?`。直接嵌入 SQL 嘅只有
  `Scope`／`Curriculum` 生成嘅常數同整數碼位。
- **簽名密碼**唔喺任何會派出去嘅檔度（見〈簽名〉）；源碼包唔入 keystore、`signing.properties`、`local.properties`。
- **桌面資料夾**：`XDG_DATA_HOME`／`APPDATA` 唔係絕對路徑就唔用（XDG 規格咁寫），
  唔會跟住「喺邊個資料夾開 App」寫落一個相對路徑。
- **文章模式**自訂文字封頂兩萬個字元：佢會跟 `rememberSaveable` 入 Android 嘅 Bundle，
  貼一本小說入嚟會超過 Binder 1 MB 上限，一轉背景就 `TransactionTooLargeException`。

---

## 資料來源與授權

| 資料 | 來源 | 授權 |
|---|---|---|
| 倉頡五代碼表 | [Jackchows/Cangjie5](https://github.com/Jackchows/Cangjie5) | 見原專案 |
| 倉頡三代碼表 | [Arthurmcarthur/Cangjie3-Plus](https://github.com/Arthurmcarthur/Cangjie3-Plus)（倉頡三代補完計畫） | 見原專案 |
| 字音、英文釋義、部首筆畫、程度分級 | [Unicode Unihan Database](https://www.unicode.org/charts/unihan.html)（18.0，欄位定義見 [UAX #38](https://www.unicode.org/reports/tr38/)） | Unicode License |
| 中文釋義（台灣） | 中華民國教育部[《重編國語辭典修訂本》](https://language.moe.gov.tw/001/Upload/Files/site_content/M0001/respub/index.html) | 創用 CC 姓名標示－**禁止改作** 3.0 臺灣（所以 App 入面一律原文照搬，一個字都冇改過） |
| 香港粵語釋義、詞語 | [粵典 words.hk](https://words.hk/)（Lau et al., 2022） | Non-Commercial Open Data License 1.0（淨係「已公開」條目；唔可以商用、唔可以再授權）。Copyright (c) 2015-2025, Hong Kong Lexicography Limited |
| 英文釋義、詞語 | [CC-CEDICT](https://www.mdbg.net/chinese/dictionary?page=cc-cedict)（MDBG） | CC BY-SA 4.0（衍生資料同樣 CC BY-SA 4.0） |
| 詞語粵拼 | [CC-CEDICT Cantonese Readings](https://cantonese.org/)（Pleco） | CC BY-SA 3.0 |
| 港台慣用字形 | [OpenCC](https://github.com/BYVoid/OpenCC) HKVariants／TWVariants | Apache-2.0 |
| 詞語排序（冇轉載） | [SUBTLEX-CH](https://doi.org/10.1371/journal.pone.0010729)（Cai & Brysbaert, 2010）、粵典語料庫詞頻 | 論文 CC BY；詞頻表公有領域 |
| 注音寫法（拼音對照、輕聲位置） | 教育部[《漢語拼音與通用拼音對照表》](https://crptransfer.moe.gov.tw/files/970918duizhao.pdf)、[《重編國語辭典修訂本》](https://dict.revised.moe.edu.tw/) | 教育部版權所有，此處只作對照查核 |
| 輔助字形字例與說明 | 維基教科書《倉頡輸入法／輔助字形》 | CC BY-SA |
| 輔助字形字形本體（向量） | 維基共享資源 [Cjrm-*.svg](https://commons.wikimedia.org/wiki/Category:Cangjie_input_method)（作者 Cangjie6） | CC0 |
| 部件拆解（IDS） | [CHISE / CJKVI IDS](https://github.com/cjkvi/cjkvi-ids) | 見原專案 |
| 千字文、百家姓 | 維基文庫 | 公有領域 |
| Plangothic 字型 | [Plangothic Project](https://github.com/Fitzgerald-Porthmouth-Koenigsegg/Plangothic_Project) | SIL OFL 1.1 |
| 圖標個「倉」字嘅輪廓 | [Noto Serif CJK TC](https://github.com/notofonts/noto-cjk) Bold | SIL OFL 1.1（OFL 准許攞字型輪廓整圖案，出嚟嗰個圖唔受 OFL 約束） |

倉頡輸入法由朱邦復先生於 1976 年發明，編碼規則本身無版權。
