# Data safety changes

Review: 2026-11-04. Kotlin/JVM regression results are recorded in the final
release verification report; this file describes implementation guarantees.

- Backup import validates the authenticated content header, required sections,
  exact recognized row shapes, UTF-8, dates, code points, generations, scheduler
  ranges and duplicate records before touching stored learning data.
- Backup import caps compressed file size at 64 MiB, decoded text at 256 MiB,
  lines at 4096 UTF-16 characters and records at one million. Export applies
  the same validity and size limits, so it reports unsupported histories rather
  than returning a file that the same release cannot restore. Export encodes
  UTF-8 incrementally into gzip.
- SQL replacement is one transaction. Settings persistence occurs immediately
  before SQL commit; a settings/SQL failure rolls SQL back and attempts to
  restore the prior settings snapshot. A rollback failure is retained as a
  suppressed exception. This is compensation across two stores, not an atomic
  transaction across files during sudden power loss.
- Desktop settings, fonts and user-selected backups use unpredictable temporary
  files, no-follow writes, a forced file flush and replacement. Filesystems
  without atomic moves use their normal replacement operation. Directory
  durability on sudden power loss is filesystem-specific.
- Malformed or unreadable desktop settings no longer abort startup. A failed
  partial parse is discarded. The exact original is moved to a unique
  `settings-recovery-*.properties` file before the original path may be written.
  If preserving the original fails, writes report failure and leave it intact.
  The app displays the startup recovery warning. A recovered file can be copied
  elsewhere for inspection; do not blindly restore its malformed contents.
- Integer preferences are bounded on read and write. Best-score comparison and
  replacement use one SQLite statement to prevent concurrent lower-score writes
  from replacing a higher score.

Remaining practical limits: a very large but permitted backup still materializes
parsed progress objects and can require substantial heap space on small devices.
There is no claim that the maximum supported file fits every device heap. The
default backup mode detects corruption using an embedded public application key;
it cannot authenticate the creator against deliberate forgery. Password mode
uses PBKDF2 and AES-GCM. App settings and progress at rest are ordinary platform
files, subject to the platform account/device protections.

The optional desktop `-Dcangjie.dataDir=<absolute path>` system property creates
an isolated profile for packaged-runtime checks. Normal launches retain the
existing operating-system profile paths. Relative overrides are rejected.

Independent source-isolation verification passed: all three
`test_commercial_data.py` tests and `commercial_data.py --check` reported zero
excluded words.hk character definitions, word provenance flags and word glosses,
with SQLite integrity `ok`. Corresponding license conditions remain documented
in `COMMERCIAL-READINESS.md`.
