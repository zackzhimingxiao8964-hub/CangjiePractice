# Privacy

Cangjie Practice performs lookup, practice, scoring and scheduling locally.
The Android manifest requests no Internet permission. The application has no
account system, advertising service, analytics uploader or cloud sync service.

Settings and learning progress are stored in the OS application profile.
These files are not encrypted by the app; access depends on device/account
protections. Settings and progress can be reset separately through existing
app controls. Uninstalling or deleting a profile can remove local data.

Android OS backup and device transfer are enabled for settings and progress,
under the user's system/account backup settings. These OS operations differ
from app network requests. The bundled dictionary is excluded from OS backup.

Custom `.cjbak` destinations are selected by the user. Signed-mode backups
are not encrypted; their public embedded key detects corruption, without
proving the creator's identity. Password mode uses PBKDF2 and AES-256-GCM.
A forgotten password cannot be recovered by the app. Keep backups private
and preserve a working copy before replacing existing learning data.

Desktop `--self-test` uses a separate temporary profile and prints its path
for diagnosis. It does not read or replace an existing learning profile.
Error logs can contain local filenames; review them before sharing.

Opening credited source links hands the URL to the system browser; the
destination site's privacy terms apply. This release invents no support
address, telemetry recipient or publisher identity.
