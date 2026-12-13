# 港台字形、繁簡與古代用字

## 看懂字卡

「字頭」指指定版本的字表列出的代表字。同一地區可以有多種寫法，字表沒有列作字頭也不足以判錯。遇到「綫」，香港 2000 年《常用字字形表》索引把它和「線」放在同一號，2007 年重排本以「線」為字頭，台灣《重編國語辭典修訂本》則把「綫」列作「線」的異體。練習仍按題目所示的字取碼。

- [香港教育局重排本說明](https://www.edb.gov.hk/attachment/tc/curriculum-development/kla/chi-edu/resources/primary/lang/curriculum-materials/ziXingBiao_jianJie_TC.pdf)解釋重排時把部分音義有別的字分開。重排本共 4,762 個字頭。舊版的 [Unihan kHKGlyph](https://www.unicode.org/reports/tr38/#kHKGlyph) 索引有 4,759 個編號，涉及 4,823 個碼位，不能當作新版字頭。
- [台灣教育部常用國字標準字體表](https://language.moe.gov.tw/material/info?m=9fe3ff5a-5a8c-4817-9e60-6337dd55a509)有 4,808 個字頭。[原表](https://language.moe.gov.tw/uploads/files/17694982751710.ods) A02149「汨」旁邊的 Unicode 欄誤指向「汩」。核對[教育部條目](https://dict.variants.moe.edu.tw/dictView.jsp?ID=23423)後按「常用字」欄比對。A01266 則按[「彞」](https://dict.variants.moe.edu.tw/dictView.jsp?ID=13995)處理。
- 用[香港重排本的文字轉錄](https://github.com/NightFurySL2001/cjktables/blob/master/hong_kong/hk-xizibiao.txt)和上述台灣原表逐碼交叉檢查，兩表有 4,699 個相同碼位。只選 33 對有明確對應的字頭展示地域差別，包括「衞／衛、温／溫、裏／裡、説／說、户／戶、麪／麵」。另處理「線／綫、枱／檯、着／著、台／臺」。[粵語「晒」](https://jyut.net/query?q=%E6%99%92)還有程度等用法，不能把「唔該晒」機械改成另一個詞。
- 其餘字卡標明現有證據，例如舊版香港字表索引或台灣辭典有條目。軟件換字表、辭典收錄和教育部的常用字表分開看。

## 練習選字

預設保留兩地各 3,000 字的原有排序，包括粵語「吓、晒」和台灣用字。香港小學參考資料有七個舊寫法按本程式用字調整，將「参弃烟协踪叙迹」逐一對應「參棄煙協蹤敍跡」。合併重複項後由 2,632 個碼位變成 2,627 個。跨級重複的「棄」歸較早級別。這是練習選字規則，不改動字典。日常與學校資料另見[字頻方法](REGIONAL-FREQUENCY.md)。

「加入異體字」加練上述字形對。「加入常見簡化字」用 [Unicode 18.0 Unihan](https://www.unicode.org/reports/tr38/#kTraditionalVariant) 的雙向轉換資料，排除自指後有 6,924 對。只有在 [kTGH](https://www.unicode.org/reports/tr38/#kTGH) 對應[《通用規範漢字表》一、二級](https://www.moe.gov.cn/jyb_xwfb/s271/202009/t20200915_488073.html)的簡化對應字才會額外加入，避免「開」帶出「𫔭」等罕見形。「線」透過「綫」對應「线」。仍可在字典查閱低頻字和一對多的「发／發、髮」。只取直接對應，不會從「發」經「发」再加「髮」。

## 古已有之的 20 個例子

古籍見過同一字形，未必有今天的所有意思。開啟加練時會從相關的現代字加入以下對應字。關閉亦保留本來就有獨立意義的常用字，例如「皇后」「面孔」。以下連結指向教育部《異體字字典》的個別考證，例子屬選錄。

| 類別 | 查核例子 |
|---|---|
| 古文字、古代寫法 | [云](https://dict.variants.moe.edu.tw/dictView.jsp?ID=568)古可指雲，也有「說」義。[网](https://dict.variants.moe.edu.tw/dictView.jsp?ID=33519)與網、[从](https://dict.variants.moe.edu.tw/dictView.jsp?ID=-14337)與從、[气](https://dict.variants.moe.edu.tw/dictView.jsp?ID=23213)與氣、[无](https://dict.variants.moe.edu.tw/dictView.jsp?ID=25857)與無、[礼](https://dict.variants.moe.edu.tw/dictView.jsp?ID=-31001)與禮均有歷史淵源。 |
| 舊時俗字 | [万](https://dict.variants.moe.edu.tw/dictView.jsp?ID=54004)與萬、[众](https://dict.variants.moe.edu.tw/dictView.jsp?ID=-29747)與眾。 |
| 古今用法分化 | [采](https://dict.variants.moe.edu.tw/dictView.jsp?ID=46886)與採、[后](https://dict.variants.moe.edu.tw/dictView.jsp?ID=5542)與後、[于](https://dict.variants.moe.edu.tw/dictView.jsp?ID=565)與於、[舍](https://dict.variants.moe.edu.tw/dictView.jsp?ID=17542)與捨。 |
| 另有傳統用義 | 茶[几](https://dict.variants.moe.edu.tw/dictView.jsp?ID=3329)、[干](https://dict.variants.moe.edu.tw/dictView.jsp?ID=12978)涉、北[斗](https://dict.variants.moe.edu.tw/dictView.jsp?educode=A01746)、公[里](https://dict.variants.moe.edu.tw/dictView.jsp?ID=46921)、[余](https://dict.variants.moe.edu.tw/dictView.jsp?ID=1153)姓、[面](https://dict.variants.moe.edu.tw/dictView.jsp?ID=49834)孔、[范](https://dict.variants.moe.edu.tw/dictView.jsp?ID=37480)姓、酒[帘](https://dict.variants.moe.edu.tw/dictView.jsp?ID=12756)。 |

## 核查方式

在專案根目錄執行 `python tools/regional_forms.py`，用 `tools/data/Unihan.zip` 核對索引。加 `--write` 可重建。另以 `--audit-hk 路徑/hk-xizibiao.txt --audit-tw 路徑/frequency-4808.ods` 檢查 33 對字頭。核對檔案以 SHA-256 固定，只作比對，不隨程式收錄兩份字表。自動測試見 `RegionalFormsTest.kt`。
