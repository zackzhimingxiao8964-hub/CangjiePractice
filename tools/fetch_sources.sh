#!/usr/bin/env bash
# 下載重建碼表所需嘅原始資料，放入 tools/data/。
set -euo pipefail
D="$(dirname "$0")/data"; mkdir -p "$D"; cd "$D"

# Pinned CJ3/5 and IDS inputs are included with the source distribution.
cp ../../third_party/data/cjkvi-ids/ids.txt ../../third_party/data/cjkvi-ids/ids-ext-cdef.txt .
# Unicode Unihan（字音、字義、部首、筆畫、香港小學程度、字集歸屬）
curl -fsSL -o UnicodeData.txt https://www.unicode.org/Public/18.0.0/ucd/UnicodeData.txt
curl -fsSL -o Unihan.zip   https://www.unicode.org/Public/18.0.0/ucd/Unihan.zip
unzip -oq Unihan.zip -d unihan Unihan_Readings.txt Unihan_DictionaryLikeData.txt \
  Unihan_IRGSources.txt Unihan_OtherMappings.txt Unihan_Variants.txt   # build_db.py 只用呢 5 個

# 中文釋義：教育部《重編國語辭典修訂本》（創用 CC 姓名標示－禁止改作 3.0 臺灣）
# 個檔名帶住發布日期，逐次改，所以由下載頁度撈返個最新嘅連結，唔寫死。
MOE_BASE=https://language.moe.gov.tw/001/Upload/Files/site_content/M0001/respub
MOE_ZIP=$(curl -fsSL "$MOE_BASE/dict_reviseddict_download.html" \
  | grep -oE 'download/dict_revised_[0-9_]+\.zip' | sort -u | tail -1 || true)
if [ -n "$MOE_ZIP" ]; then
  curl -fsSL -o dict_revised.zip "$MOE_BASE/$MOE_ZIP"
  # 個 zip 入面有兩個 xlsx：正本同「欄位說明」，兩個都解出嚟（meanings.py 只讀正本）
  unzip -oq dict_revised.zip
else
  echo "搵唔到教育部辭典下載連結，請檢查 $MOE_BASE。" >&2
  exit 1
fi

# ---- 詞語、英文、粵拼、港台字形標準（lexicon.py／patch_lexicon.py 用）----

# CC-CEDICT（CC BY-SA 4.0）：英文釋義、詞語、拼音
curl -fsSL -o cedict.zip https://www.mdbg.net/chinese/export/cedict/cedict_1_0_ts_utf-8_mdbg.zip
unzip -oq cedict.zip cedict_ts.u8
# CC-CEDICT 詞語嘅粵拼（Pleco，CC BY-SA 3.0）
curl -fsSL -o ccread.zip https://cantonese.org/cccedict-canto-readings-150923.zip
unzip -oq ccread.zip && mv -f cccedict-canto-readings-150923.txt cccedict-canto-readings.txt
# SUBTLEX-CH 詞頻（Cai & Brysbaert 2010，PLOS ONE 附件）—— 淨係攞嚟排詞語次序，數字唔入 App
curl -fsSL -o subtlex.zip "https://doi.org/10.1371/journal.pone.0010729.s002"
unzip -oq subtlex.zip SUBTLEX-CH-WF
# OpenCC 港台慣用字形表（Apache-2.0）
curl -fsSL -O https://raw.githubusercontent.com/BYVoid/OpenCC/master/data/dictionary/HKVariants.txt
curl -fsSL -O https://raw.githubusercontent.com/BYVoid/OpenCC/master/data/dictionary/TWVariants.txt

# Only the separately published public-domain word frequency list is used.
WH=https://words.hk
curl -fsSL -o wordshk-wordfreq.csv "$WH/faiman/analysis/existingwordcount.csv"

# 罕用字字型（Plangothic，SIL OFL 1.1）：P1 涵蓋擴展 B–F、I，P2 涵蓋擴展 G、H、J
curl -fsSL -o NotoSansCJKhk-Regular.otf \
  "https://raw.githubusercontent.com/notofonts/noto-cjk/Sans2.004/Sans/OTF/TraditionalChineseHK/NotoSansCJKhk-Regular.otf"
V=V2.9.5795
curl -fsSL -o PlangothicP1-Regular.ttf \
  "https://github.com/Fitzgerald-Porthmouth-Koenigsegg/Plangothic_Project/releases/download/$V/PlangothicP1-Regular.ttf"
curl -fsSL -o PlangothicP2-Regular.ttf \
  "https://github.com/Fitzgerald-Porthmouth-Koenigsegg/Plangothic_Project/releases/download/$V/PlangothicP2-Regular.ttf"
echo "下載完成，喺專案目錄執行 python3 tools/rebuild_dictionary.py"
echo "完整重建步驟見 docs/DICTIONARY.md"
