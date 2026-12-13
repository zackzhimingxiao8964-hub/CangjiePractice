# Commercial release review

## 1.17.0 data update, 13 December 2026

The shipped database is **v11**. [Dictionary verification](DICTIONARY.md) records the current inputs, coverage and limits. Both the full build and the upgrade retained 29,606 words with zero excluded words.hk dictionary rows or orphan links. The updated [CJ3 and CJ5 sources](../third_party/data/cangjie/manifest.json) and the Noto Sans CJK HK Regular font have their notices in the application. The linked dated review remains relevant to distribution. These engineering checks do not establish legal clearance or publisher identity.

The [radical source register](../third_party/data/radicals/manifest.json) now lists the 217 SVG records, their Commons page revisions, timestamps, hashes and author Cangjie6. All files had CC0 1.0 metadata. The saved Wikibooks group order matches revision 178023. Attribution and adaptation of the explanatory text still need individual review. The 1.17.0 [platform report](RELEASE-1.17.0.md) supersedes the historical execution notes below.

## Historical review

Review date: **2026-11-04**. The owner selected open-source commercial
distribution with corresponding source. `LICENSE` and `LICENSES.md` record
GPL-3.0-or-later for application-owned code and separate third-party terms.
This report distinguishes a verified data change
from remaining distribution decisions. Build/test results and produced
installers are recorded separately by the release workflow.

## Known non-commercial dependency removed

The original bundled database contained **1,727** words.hk character entries
and **10,023** words with words.hk-derived dictionary content. The upstream
[Non-Commercial Open Data License 1.0](https://words.hk/base/hoifong/) restricts
commercial purposes unless its stated exceptions or a separate agreement
apply. No separate agreement was found in this workspace; no exception is
assumed on the user's behalf.

`tools/commercial_data.py --apply` preserved the exact original bundle under
the private `.tools/original-data/` directory and generated database version
**9**, profile `without-wordshk-dictionary-v1`:

| Property | Result |
| --- | ---: |
| Character records retained | 103,943 |
| Cangjie code records retained | 248,875 |
| Split records retained | 83,188 |
| Rebuilt word entries | 29,606 |
| Remaining words.hk character definitions | 0 |
| Remaining words.hk word provenance flags | 0 |
| Remaining words.hk word glosses | 0 |
| Orphan word links | 0 |
| SQLite integrity check | `ok` |

Bundled compressed database SHA-256:
`305a34cc54a3a56011146e3e25a8dfc8adbf59714f8e0017f6f8b2c4538d9d24`
(13,703,724 bytes). The decompressed database is 32,583,680 bytes, SHA-256
`5b4e143816dada0dd062b42bea83dffa11298ae46f8ce4385694216205040648`.

The sanitizer clears `chars.yue`, rebuilds character `en` from CC-CEDICT, and
rebuilds **all** `words`/`cw` rows from CC-CEDICT plus CC-Canto readings. This
also replaces the Jyutping field in overlapping source rows; deleting only
words with `src=1` would have left words.hk readings in rows with `src=3`.
Character-level `jp`/`py`/`bpmf` originate from Unihan and the IDS reading
pipeline, rather than the words.hk dictionary, so they are preserved.

The separately published words.hk **corpus frequency table** remains a
ranking input. Its own [download page](https://words.hk/faiman/analysis/existingwordcount/)
explicitly identifies that table as public domain. It is a distinct dataset
from the non-commercial dictionary export; numeric frequency fields are not
shipped in the database.

`docs/commercial-data-audit-v9.json` records the version 9 source/output hashes and counts.
Run `python tools/commercial_data.py --check` to check a release bundle without
the raw source downloads. Run `python -m unittest discover -s tools -p
test_commercial_data.py -v` for the data regression tests.
Regeneration requires the hash-recorded CC-CEDICT, CC-Canto, SUBTLEX and corpus
frequency inputs in `tools/data/`. Raw words.hk dictionary data are never
opened by this sanitizer. The current `patch_lexicon.py` also excludes the words.hk dictionary.

## Historical version 10 code update

Database version 10 adds the Big5 compatibility codes for 捏 (`qhxm`) and 撐
(`qfbq`) to Cangjie 3. Both are secondary codes in the dictionary and in answer
checking. The primary codes remain `qag` and `qfbh`. The two mappings come
from the MIT-licensed [Cangjie3-Plus IME compatibility table](https://github.com/Arthurmcarthur/Cangjie3-Plus/blob/41ff4f3dcd44d286052ee2c7fde569af54be0182/cj3-special.txt).

The following inputs describe the historical version 10 bundle.

| Input | Source | SHA-256 |
| --- | --- | --- |
| Cangjie 3 | [Cangjie3-Plus cj3.txt](https://github.com/Arthurmcarthur/Cangjie3-Plus/blob/41ff4f3dcd44d286052ee2c7fde569af54be0182/cj3.txt) | `1cd45efb3e434d625abbaa1f5017e14ebe932e5f93681c90312d265e04cc5147` |
| Cangjie 5 | [Cangjie5.txt](https://github.com/Jackchows/Cangjie5/blob/e4a4242f518ab0d34066bbd8aa44cb0cefd61db2/Cangjie5.txt) | `62aa81f226c0342688e873e76f1ea0f231a975a756539b2f51c265845077ec9b` |

`python tools/commercial_data.py --codes-only --apply --report .tools/commercial-data/cangjie-v10-audit.json`
was used in 1.16.1 to update the sanitized version 9 bundle without the raw
dictionary downloads. It checks the sanitized profile first and preserves the
input under `.tools/original-data/`. Version 10 retains 103,943 character
records, 83,188 splits and 29,606 word entries, with 248,877 code records.
SQLite integrity and the excluded words.hk data checks passed.

The compressed version 10 database is 13,705,882 bytes, SHA-256
`1c3f7cf00d73f3908f824c0d30f12cc1d70f7e2f1445fd2d62db7c74e224d736`.
The decompressed database is 32,591,872 bytes, SHA-256
`c42be5a06b6f5454acc9ef073eae9c0d7528139fab648b1a45196da07366458d`.

## License conditions still require distribution review

| Material | Verified primary evidence | Distribution consequence |
| --- | --- | --- |
| Cangjie 5 / Cangjie 3 Plus | Upstream [Cangjie5 MIT](https://github.com/Jackchows/Cangjie5/blob/master/LICENSE), [Cangjie3-Plus MIT](https://github.com/Arthurmcarthur/Cangjie3-Plus/blob/master/LICENSE) | Both permit commercial distribution with their copyright/permission notices. Full texts now ship in assets. |
| Unihan | [Unicode License v3](https://www.unicode.org/license.txt) | Copyright and permission notice must accompany distributed data/documentation. Full text now ships. |
| CC-CEDICT adaptations | [MDBG's download/license page](https://www.mdbg.net/chinese/dictionary?page=cc-cedict), input download header | Retain attribution and CC BY-SA 4.0 notices; distribute adapted dictionary material under the required share-alike terms. This is not an application-wide license assignment. |
| CC-Canto readings | [Pleco's source page](https://cantonese.org/download.html), input header | Copyright Pleco Software; CC BY-SA 3.0. Keep attribution and applicable share-alike terms for the selected/reformatted readings. |
| Taiwan Ministry of Education definitions | [Official data download](https://language.moe.gov.tw/001/Upload/Files/site_content/M0001/respub/dict_reviseddict_download.html) | CC BY-ND 3.0 TW permits commercial distribution but prohibits adaptations. The sanitizer leaves the stored original definition text unchanged. Preserve attribution and check extraction/formatting against the publisher's instructions. |
| OpenCC variant mappings | [Upstream Apache 2.0](https://github.com/BYVoid/OpenCC/blob/master/LICENSE) | Preserve license/notices and identify transformations of the dictionaries. |
| Plangothic P1/P2 fonts | Font-embedded license/copyright records; [upstream OFL](https://github.com/Fitzgerald-Porthmouth-Koenigsegg/Plangothic_Project/blob/main/LICENSE-OFL.txt) | OFL 1.1 permits software bundling, including paid software; keep copyright/license and reserved-name rules. Both shipped binaries are unmodified. |
| IDS-derived splits and phonetic readings | [CJKVI README](https://github.com/cjkvi/cjkvi-ids/blob/master/README.md), [CHISE author's mirror README](https://github.com/chise/ids/blob/main/README.md#license) | **Release review outstanding.** See below. |

The CJKVI README defers `ids.txt` to CHISE's terms. CHISE identifies GPL
version 2 or later. CJKVI names a separate exception for `ids-ext-cde.txt`,
while the actual file used here is **`ids-ext-cdef.txt`**; that exception is
not assumed to cover a different filename. Its general rule identifies other
data as GPLv2. Do not relabel this entire input set as permissive data.

The database's `split` table and some inferred character readings are derived
from those IDS inputs. The exact input files, copyright headers, upstream
README and GPL text are now retained under `third_party/data/cjkvi-ids/`;
conversion scripts are included in `tools/`. Distribute the corresponding
source alongside affected binary/data distributions, preserve the notices,
identify changes, and ensure recipients receive the applicable license.
See the actual [GPLv2 terms](https://www.gnu.org/licenses/old-licenses/gpl-2.0.html),
especially sections 1–3, for the relevant source-distribution alternatives.

Whether the combined SQLite database or application constitutes an adaptation
or a mere aggregation of the GPL/CC datasets needs a distribution-specific
review. Supplying notices/source alone does not establish that mixed-license
combination is compatible. The user's subsequent application-license choice
is recorded in `LICENSES.md`; third-party data retain their original terms.
Resolve the remaining data-combination position, or replace IDS-derived data with a
clearly compatible source, before representing the product as commercially
cleared. GPL itself does **not** prohibit charging for software.

The current Sources screen also credits Wikibooks explanations and Commons
radical artwork. Its broad project/category links are not a complete
per-asset provenance record; exact revisions, files/authors and license
versions still need to be matched to `AuxGlyphs.kt`/`CangjieRadicals.kt`.
Preserve the existing attributions while completing that record.

Full downloaded data/font license texts, their exact URLs and SHA-256 hashes
now ship in `app/src/main/assets/licenses/`. `THIRD-PARTY-NOTICES.txt` names
the source-specific modifications. A complete runtime dependency SBOM/license
inventory (Compose/Skiko/SQLite/Kotlin and the bundled JRE) remains separate
from this data/font inventory; retain license material supplied by those
dependencies rather than globally stripping it during packaging.

## Packaging and publication checks

The input workspace contained existing **1.15.0** Android and Linux artifacts;
those are pre-review outputs and must not be relabeled as newly verified
releases. There was no Windows artifact, no `.git` history, and no CI workflow
at the start of review. The review therefore cannot establish earlier key
provenance or successful device tests from repository history.

The original APK packaging task permitted an unsigned `assembleRelease`
output to be copied to a filename described as signed. A production packaging
task should fail clearly when signing material is absent/incomplete and verify
the resulting APK certificate. Source archives must exclude signing secrets,
`.tools/`, original data backups and local SDK configuration. An existing
local release keystore is not by itself evidence of compromise; preserve the
user's signing identity for upgrades.

Desktop installers use `jpackage`. JetBrains documents that native packages
must be built on the [corresponding OS](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html).
The jpackage `.deb`/`.rpm` tasks require an actual Linux runner/host.
The new `tools/package_linux.py` is a separate portable packaging path: it
constructs fresh tar/deb archives from the current JVM jars, exact Linux
native libraries and verified Linux JRE. It validates contents and ELF
architecture without claiming native Linux execution. `createDistributable`
produces a self-contained app directory; `TargetFormat.AppImage` in this
project refers to that directory target, **not** a portable `.AppImage` file.
On Windows a zipped app image can contain a working `.exe`; MSI/EXE installers
add their own platform tooling requirements. Verify the packaged launcher,
not only a Gradle `run` session. Authenticode publisher signing is a separate
step from building a Windows executable and from Android APK signing.

Keep one application version across platforms, record platform/architecture,
artifact sizes and SHA-256, test backup/restore and upgrades using packaged
runtimes, and retain symbol/mapping files privately for crash diagnosis.
Publishing/store submission and using a commercial signing service require
the owner's actual publisher identity; do not invent either.

## UX/privacy checks still needing device verification

Static inspection confirms no Android `INTERNET` permission. Android system
cloud/device-transfer backup is nevertheless enabled for settings/progress;
the privacy disclosure should distinguish app networking from OS-managed
backup. Existing custom backup encryption is reviewed separately.

The UI adapts to narrow/wide screens and supplies physical-keyboard actions.
However, training controls deliberately use `noFocus()` and intercept Tab,
and virtual keys can shrink below 48 dp. Those choices require TalkBack,
screen-reader, switch-access and keyboard-only testing on the intended
platforms. Decorative icons with null descriptions are not automatically
defects, but functional custom-drawn glyph/animation content needs meaningful
semantics. No accessibility certification or device test is inferred from
source inspection. Release 1.17.0 uses stable direct dependencies. See [the build notes](TOOLCHAIN.md) for versions and platform tooling.
