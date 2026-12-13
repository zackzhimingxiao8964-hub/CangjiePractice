# 字庫 v11　倉頡三代與五代

1.17.0 採用完整重建的 SQLite 字庫。另從 1.16.2 的 v10 只升級字碼和拆字，逐行比對 `chars`、`codes`、`split`、`words`、`cw`、`meta` 六張表，507,194 行全部相符。兩種流程的頁面排列不同，壓縮檔的雜湊亦不同。同一批輸入、Python 3.12.14、SQLite 3.53.1 連續兩次完整重建，最終檔案的 SHA-256 相同。

| 項目 | 1.16.2 | 1.17.0 |
|---|---:|---:|
| 字元總數 | 103,943 | 103,943 |
| 已指派的漢字 | 102,999 | 102,999 |
| 字碼對應 | 248,877 | 250,344 |
| 三代有拆解 | 80,468 | 81,369 |
| 五代有拆解 | 80,118 | 80,168 |
| 合併相同拆解後的儲存列 | 83,188 | 84,594 |
| 例詞 | 29,606 | 29,606 |

## 碼表與拆字

- [倉頡三代增補計劃](https://github.com/Arthurmcarthur/Cangjie3-Plus/tree/26a3e71f6328ab3aa0505304803bb8d8092ee785) 的主表和補充表共同匯入。補回 1,002 個相容漢字及 388 個非練習字元的 1,446 個碼。另從相容表保留「捏」QHXM 和「撐」QFBQ，首碼仍為 QAG 和 QFBH。「相容漢字」是特定 Unicode 碼位，輸入和索引都保留原碼位。
- [倉頡五代](https://github.com/Jackchows/Cangjie5/commit/c9b64e77951cba48bdfa5de8eaedd1a908666b9b) 有 65 個字的碼表改動，新增 47 個碼、移除 26 個。例子是 XVOP 由「𡛐」改配「㤀」。保留「𡬯」的 HXDI 作首碼，HLDI 仍可輸入。U+2B81E 的 ANO 有五代表依據，三代沿用本機擴充，沒有當作三代上游原碼。
- 上游版本和 SHA-256 見[碼表清單](../third_party/data/cangjie/manifest.json)。[逐項升級報告](commercial-data-audit.json) 記下碼表增刪、改用的拆解碼與推定部分的數量。[完整建庫報告](dictionary-rebuild.json) 包含 15 個來源檔、碼表、IDS 的雜湊、重複建置及各表逐行比對結果。
- [CJKVI／CHISE IDS](../third_party/data/cjkvi-ids/README.md) 提供結構。三代新增 901 筆拆解、更新 591 筆，五代新增 50 筆、更新 30 筆。兩代都沒有移除既有拆解。部件可以用相容漢字，這些新增形體不參與猜音，避免無證據的讀音變更。
- 同一部件組能直接解釋等長首碼時優先用首碼。保留「練」VFDWF 和「哥」MRMNR 等較適合教學的長碼。三代 724 筆及五代 700 筆使用同代的其他有效碼，介面會標明。沒有可信拆解時只顯示收錄碼。
- 核查會按每個碼位和代別比對正查、首碼、全部異碼、反查、部件長度、結構及取碼。F、H、T、D、S、E 必須符合部件本碼。L 是按其他字推算的字形碼，只能檢查該段長度及整碼一致，介面標作「推定」。自動測試不能代替逐筆人工判讀。拼音、注音、粵拼以 Unihan 和欄位來源核查，異體和聲旁推導仍有不確定性。

## 字根和輔助字形

按[倉頡字母](https://www.pascal-man.com/5cjbook/02-2.shtml)和[輔助字形表](https://zh.wikibooks.org/zh-hant/倉頡輸入法/輔助字形)核對 24 個字母。另有 X「難」、Z「重」兩個特殊鍵，保留在鍵盤，不作一般字根出題。三代共 99 組、215 幅。五代有 101 組、217 幅，包括補回的[水](https://commons.wikimedia.org/wiki/File:Cjr5m-e1.svg)和[尸](https://commons.wikimedia.org/wiki/File:Cjr5m-s1.svg)，兩幅由 Cangjie6 以 CC0 提供。字根表、字形搜尋、測驗和課程按所選版本顯示，例字只列該代首碼包含所教字根的字。

[向量核查報告](radicals-1.17.0.json)記錄 217 幅圖均與 Commons 的檔案雜湊和繪圖路徑相符，101 組次序亦符合[輔助字形表第 178023 版](https://zh.wikibooks.org/w/index.php?oldid=178023)。[來源及核查方法](../third_party/data/radicals/README.md)分列直接下載的 37 幅和由舊路徑還原、再以完整檔案雜湊核實的 180 幅。安裝 `tools/requirements-font-audit.txt` 後，執行 `python tools/audit_radicals.py --require-complete` 可離線重做核查。另加 `--wikibook PAGE.html` 可比對原始網頁。向量相同不能取代專人判斷每個例字的取碼方式。

## Unicode 與字型

以 [Unicode 18.0.0 UnicodeData.txt](https://www.unicode.org/Public/18.0.0/ucd/UnicodeData.txt) 的已指派統一及相容漢字為範圍，排除區塊內保留碼位。核對檔案的 SHA-256 為 `0736451de439ae7baf1425136617da495e09ee5afbe6e394374db7009ea08950`。[Unihan](https://www.unicode.org/Public/18.0.0/ucd/Unihan.zip) 提供讀音和字元屬性。兩代練習池都覆蓋 102,999 個漢字。另有 944 個字元供查詢，部首及符號不會當成練習漢字。

[Noto Sans CJK HK 2.004](https://github.com/notofonts/noto-cjk/releases/tag/Sans2.004) 負責 27,924 個漢字，[Plangothic 2.9.5795](https://github.com/Fitzgerald-Porthmouth-Koenigsegg/Plangothic_Project/releases/tag/V2.9.5795) P1、P2 分別負責 61,646、13,429 個。按碼位分段，同一字串可混排多平面漢字，變體選擇符留在前字旁。地區設定獨立於介面語言，字型提供地區字形時才會有筆畫差別。

[字型檢查](font-audit-1.17.0.json) 驗證所有練習字都映射到非空字形，並以 HarfBuzz 抽查港台語系。非練習符號 ≒（U+2252）仍交給系統字型。此檢查不保證所有字形符合每個地區的手寫規範，亦未覆蓋所有異體序列或每個實體裝置。

## 離線核查與重建

在專案根目錄執行。已內附碼表、IDS、授權及應用字庫。日常編譯毋須下載原始辭典。

```sh
python tools/commercial_data.py --check
python tools/audit_dictionary.py
python -m pip install -r tools/requirements-font-audit.txt
python tools/audit_fonts.py --report font-check.json
python -m unittest discover -s tools -p "test_*.py" -v
```

如需完整重建，準備 Python 3.12、Bash、curl、unzip，並在虛擬環境安裝建庫工具。部分外部連結會更新，須對照報告的來源雜湊。下載後的新版原始檔可能產生不同結果。

```sh
python -m pip install -r tools/requirements-dictionary.txt
bash tools/fetch_sources.sh
python tools/audit_dictionary.py --unicode-data tools/data/UnicodeData.txt
python tools/rebuild_dictionary.py
python tools/verify_readings.py .tools/dictionary-candidate/cangjie.dbz
python tools/compare_dictionaries.py app/src/main/assets/cangjie.dbz .tools/dictionary-candidate/cangjie.dbz
```

`rebuild_dictionary.py` 在隔離目錄內依次建庫、加入教育部釋義及詞語、核查讀音、檢查資料來源並驗證各代字碼。輸出到 `.tools/dictionary-candidate/`。只升級舊字庫可用 `python tools/commercial_data.py --codes-only --input OLD.dbz --output candidate.dbz --report upgrade.json`，輸入限已清理的 v9 至 v11。明確指定 `--apply` 才會備份並取代應用字庫。正式更新時同步修改 `gradle/assets.properties` 的版本、壓縮檔與原始資料庫雜湊及長度，再重跑全部測試。

例詞由 CC-CEDICT 和 CC-Canto 產生。保留獨立發佈的詞頻排序資料，沒有回填舊版移除的粵典釋義。授權及尚需覆核的發佈條件見 [LICENSES](../LICENSES.md) 和[發佈覆核](COMMERCIAL-READINESS.md)。
