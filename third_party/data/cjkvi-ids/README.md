# Exact IDS inputs retained for source distribution

These are byte-for-byte copies of the local `tools/data/ids.txt` and
`tools/data/ids-ext-cdef.txt` used by the existing database build pipeline.
SHA-256 hashes and sizes are recorded in `manifest.json`. The original
downloaded commit was not recorded, so no commit identifier is invented here.

Upstream: <https://github.com/cjkvi/cjkvi-ids>. `UPSTREAM-README.md` is its
unmodified README retrieved on 2026-11-03. Its licensing section defers
`ids.txt` to CHISE, names an exception for `ids-ext-cde.txt`, and identifies
other data as GPLv2. This project's actual input is `ids-ext-cdef.txt`; the
named exception is therefore not assumed to cover it.

CHISE upstream: <https://gitlab.chise.org/CHISE/ids>, author-maintained mirror
<https://github.com/chise/ids>. Its README identifies GPL version 2 or later.
The GPL version 2 text is included as `COPYING`. Full copies of both upstream
READMEs also ship under `app/src/main/assets/licenses/`.

The application's `tools/build_split.py` derives component/code alignments
and compact split records; `tools/readings.py` also uses these IDS inputs to
infer phonetic readings. These conversion scripts are included in the source
archive. Original IDS files remain unchanged. `tools/build_split.py` contains
an explicitly named local supplement for U+2B81E.

To use these exact inputs for rebuilding, copy them into `tools/data/` before
running the documented build scripts. Other required dictionary/code-table
inputs are separate dependencies with their own licenses.

This source kit preserves the inputs and license evidence; it does not decide
whether the mixed database or combined application is a derivative work.
Resolve that question for the chosen distribution model before commercial
publication. See `docs/COMMERCIAL-READINESS.md`.
