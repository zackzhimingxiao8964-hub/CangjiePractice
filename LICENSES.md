# Licensing and corresponding source

The owner selected open-source commercial distribution on 2026-11-04.
Application-owned Kotlin code, build scripts and original project tooling are
licensed under GNU GPL version 3 or, at your option, any later version
(`GPL-3.0-or-later`). See `LICENSE`. Existing copyright ownership is retained.
Third-party material retains its own license; it is not relicensed by this notice.

| Material | Terms |
| --- | --- |
| Cangjie 3 Plus / Cangjie 5 tables | MIT |
| Unicode/Unihan | Unicode License v3 |
| [words.hk corpus frequencies](https://words.hk/faiman/analysis/existingwordcount/) | Public domain. Used for the HK practice ranking. |
| [國家教育研究院《臺灣華語文語料庫》通用詞頻表](https://coct.naer.edu.tw/page.jsp?ID=41) | CC BY as identified by the publisher. Written and spoken frequencies transformed into character rankings. Selection and modification details in [the methodology](docs/REGIONAL-FREQUENCY.md). |
| CC-CEDICT words, definitions and pinyin transcribed into Bopomofo | CC BY-SA 4.0 |
| CC-Canto readings | CC BY-SA 3.0 |
| Taiwan Ministry of Education definitions and original Bopomofo fields for characters and words | CC BY-ND 3.0 TW. Original text preserved |
| OpenCC mappings | Apache 2.0 |
| CJKVI / CHISE IDS, splits and inferred readings | Preserve original GPLv2 / CHISE notices and the corresponding source's stated later-version permissions |
| Wikibooks-derived radical descriptions/examples | Original Wikibooks contributors; CC BY-SA as credited in Sources.kt; converted to Kotlin structures and glyph placeholders |
| Commons Cjrm and Cjr5m glyph paths | Cangjie6. CC0. Paths extracted from SVG as credited in AuxGlyphs.kt. |
| Plangothic P1/P2, Noto Sans CJK HK Regular and Noto Serif CJK TC icon material | SIL OFL 1.1; original copyright/reserved-name notices retained |
| Temurin/OpenJDK runtime | GPLv2 with Classpath Exception and bundled third-party notices |

Full downloaded texts, source URLs, hashes and modification notices are in
`app/src/main/assets/licenses/`. Exact IDS inputs and upstream headers are in
`third_party/data/cjkvi-ids/`. Exact Cangjie tables and checksums are in `third_party/data/cangjie/`. Runtime `legal/` directories are retained.

Wikibooks: [original page](https://zh.wikibooks.org/wiki/倉頡輸入法/輔助字形),
[contributors/history](https://zh.wikibooks.org/w/index.php?title=倉頡輸入法/輔助字形&action=history).
The [Commons collection](https://commons.wikimedia.org/wiki/Category:Cangjie_input_method) includes
[Cjr5m-e1](https://commons.wikimedia.org/wiki/File:Cjr5m-e1.svg) and
[Cjr5m-s1](https://commons.wikimedia.org/wiki/File:Cjr5m-s1.svg), added as e9 and s11 in 1.17.0.
The [source register](third_party/data/radicals/manifest.json) records the
217 SVG file hashes, authorship, current file-page revisions and upload dates
verified for 1.17.0. The [audit method](third_party/data/radicals/README.md)
explains how the files were checked. Historical import revisions for the
adapted explanatory text are still unknown.

The release database omits words.hk non-commercial dictionary definitions,
glosses and dictionary-derived word readings. A separately published
public-domain corpus frequency table remains only a ranking input. See
`docs/commercial-data-audit.json`, `docs/dictionary-rebuild.json` and `docs/dictionary-v12.json`.

Distribute the version-matched application source archive alongside binaries.
It contains Kotlin source, build scripts, conversion tools, bundled data/fonts,
notices and exact IDS source inputs. Also distribute
`OpenJDK27U-jdk-sources_27.0.1.1_4.tar.gz`, identified by hash in
`docs/runtime-source.json`, alongside desktop packages containing that runtime.
Private signing material and caches are excluded by source-package verification.

Charging for distribution remains subject to the selected license terms.
Choosing GPL for program code does not automatically resolve every combination
of third-party datasets. `docs/COMMERCIAL-READINESS.md` records remaining
evidence and review limits without relabeling third-party material.
