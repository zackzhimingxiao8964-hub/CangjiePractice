# Security and data-integrity review — 1.16.0

Review date: 2026-11-04. Scope: the offline Android/Kotlin JVM and desktop
application, bundled data, backup/restore, persistence, and release packaging.
This is a source review and targeted remediation record, not a penetration-test
certificate. Build and runtime outcomes are recorded in the final release
verification report.

## Findings and changes

| Priority | Finding | Implemented change |
| --- | --- | --- |
| High: local data loss | The backup parser silently skipped malformed records or accepted missing content, so restoring an authenticated file could replace progress with partial or empty data. The embedded default-mode key is public, so authentication alone cannot establish that input is safe. | Validate the content header, required sections, recognized row shapes, UTF-8, duplicate records, dates, code points, generations and progress ranges before replacement. Reject trailing file bytes and invalid unused header fields. |
| High: local data loss | Settings could be replaced before SQL restoration failed, leaving settings and learning progress from different states. Platform persistence failures could also be reported as success. | Replace progress in one SQL transaction; persist settings immediately before commit. On failure, roll SQL back and attempt to restore the previous settings snapshot. Report settings commit/write failures and retain rollback failures as suppressed exceptions. |
| Medium: resource exhaustion | Decoding large compressed text and splitting it into lines could multiply allocations. Extreme valid preference integers could trigger invalid UI sizes or excessive work. | Parse gzip incrementally with explicit file, content, line, record and section limits; apply matching export validity/size limits. Bound integer preferences on read and write. UTF-8 export encoding is incremental, although progress objects and serialized text still occupy memory. |
| Medium: persistence reliability | Delayed desktop writes, deterministic temporary filenames, malformed settings, or immediate quit could lose data or prevent startup. | Use exclusive unpredictable temporary files, no-follow writes, file flush and replacement; serialize settings access. Quarantine malformed settings before allowing replacement and show a recovery warning. Retain failed progress writes in FIFO order for explicit retry. Desktop quit waits asynchronously for progress and settings to persist. |
| Medium: bundled-data integrity | A sufficiently large corrupt extracted dictionary was previously accepted as ready, and simultaneous installation could share temporary paths. | Check exact decompressed size and SHA-256, bound extraction, serialize installers with JVM and OS file locks, clean failed temporary files, and restrict obsolete-cache cleanup to recognized filenames. Digest I/O runs off Main. |
| Correctness | Hinted answers could increase challenge speed; retry accounting could reduce an earlier clean lesson score. Skewed quiz pools could repeatedly fail to produce distractors. | Count first-attempt unassisted answers for challenge speed, correct hint/retry accounting, saturate elapsed-time conversion, and use bounded distractor selection. |

The main implementation is in `Backup.kt`, `ProgressDb.kt`, `Prefs.kt`,
`CangjieDb.kt`, the platform settings stores, `PendingWrites.kt`,
`AppViewModel.kt`, `TypingSession.kt`, and `RadicalQuiz.kt`.

## Limits and protection model

- Backup files: at most **64 MiB**; decoded content: **256 MiB**; a line:
  **4,096 UTF-16 characters**; records: **1,000,000**; sections: **32**.
  These are rejection limits, not a guarantee that the largest permitted
  backup fits the heap of every Android device.
- Default backup mode uses HMAC-SHA256 with an embedded application key.
  It detects accidental corruption; anyone who has the app/source can forge
  that mode. It does not authenticate the backup's author or conceal data.
- Password mode uses PBKDF2 and AES-256-GCM, a minimum eight-character password,
  and 210,000 derivation iterations for newly created backups. Import bounds
  derivation work to 10,000–2,000,000 iterations. Android API 24–25 uses the
  supported PBKDF2-HMAC-SHA1 fallback. Derived key material is cleared after use;
  password strength and device compromise remain relevant.
- Normal settings and progress are platform files, without a separate
  application-level encryption layer. Account/device protections apply.
- Password dialogs use Material 3 secure text fields with non-saveable state,
  clear text/undo history on disposal or submission, and copy directly into
  operation-owned character arrays. Those arrays are cleared after use.
  Missing file-picker state cancels export rather than silently downgrading a
  password backup to default mode. These measures do not guarantee erasure of
  every managed-heap copy or protect against a compromised input method.
- No Android `INTERNET` or broad storage permission is requested in the source
  manifest; cleartext traffic is disabled. Custom file access uses Android's
  document picker or the desktop native file dialog. OS-managed cloud/device
  transfer backup remains enabled for selected settings/progress files.
- The pinned dictionary digest detects changes against the bundled expected
  data. It does not prove publisher identity if both code and asset are replaced.

## Distribution and remaining risks

The release pipeline must keep signing files, passwords, local SDK settings,
`.tools/` and the preserved original non-commercial database out of source
archives. APK export refuses unsigned or ambiguous output. Android signing and
Windows Authenticode are separate mechanisms; no Windows publisher certificate
is configured by this review. Checksums detect changed downloads but do not
replace publisher signatures. There is no automatic updater.

Compensation across settings and SQL is not a cross-file atomic transaction:
sudden power loss can still interrupt the two-store sequence. Atomic-move
fallbacks and directory durability depend on the filesystem. The progress
queue survives screen/ViewModel cancellation within the running process;
forced process termination can still discard accepted but uncommitted work.

New regression coverage targets malformed/oversized backups, failed restore
rollback, preference bounds, platform write failures/recovery, dictionary
corruption and concurrent preparation, queue failure/order/caller cancellation,
quiz selection, and score accounting. Tests added are not equivalent to tests
passed; consult the final verification results. Native Linux and Android UI,
upgrade, accessibility and low-memory behavior still require platform testing
until separately recorded as verified.

Data restrictions and source-distribution obligations are documented in
[COMMERCIAL-READINESS.md](COMMERCIAL-READINESS.md), with implementation details
in [DATA-SAFETY.md](DATA-SAFETY.md). Original words.hk dictionary content was
removed; the application's selected GPL-3.0-or-later license does not replace
the separate licenses of bundled data, fonts or runtime dependencies.
