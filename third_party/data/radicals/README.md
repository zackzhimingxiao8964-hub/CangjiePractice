# 倉頡輔助字形

[原始圖檔](https://commons.wikimedia.org/wiki/File:Cjrm-a0.svg)由 [Cangjie6](https://commons.wikimedia.org/wiki/User:Cangjie6) 繪製，217 幅圖的 Commons 檔案頁均標示 [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/)。原作者及授權資料只適用於這批 SVG。教學文字另按原有出處及授權處理。

[逐檔清單](manifest.json)記錄 2026 年 12 月 13 日透過 [Commons API](https://www.mediawiki.org/wiki/API:Imageinfo) 取得的檔案頁修訂號、檔案上載時間和 SHA-1，以及本機計算的 SHA-256。檔名接在清單的 `commons_file_prefix` 後就是來源頁，修訂號可配合 `https://commons.wikimedia.org/w/index.php?oldid=` 查閱當時的描述。分組和次序取自[維基教科書第 178023 版](https://zh.wikibooks.org/w/index.php?oldid=178023)。

- `download` 共 37 幅，由 Commons 直接取得。
- `reserialized` 共 180 幅。為減少對圖檔伺服器的請求，沿用已取得的 Illustrator SVG 版頭、結尾及換行格式，把專案既有的路徑寫回 SVG。只保留整份檔案的 SHA-1 與 Commons 獨立提供的同一檔名雜湊完全相同的結果。校對過程沒有改動座標或筆畫。
- 逐檔保留原本的 CRLF 換行。不要自動排版這批 SVG。程式使用 `AuxGlyphs.kt` 的路徑，毋須連線載入圖片。

安裝 `tools/requirements-font-audit.txt` 後，在源碼根目錄執行 `python tools/audit_radicals.py --require-complete`。工具會比對兩種雜湊、解析 SVG、逐條比較繪圖指令，並檢查三代與五代的分組、次序、重複路徑、留白和邊界。加入 `--wikibook PAGE.html` 可再比對另存的繁體版原頁。
