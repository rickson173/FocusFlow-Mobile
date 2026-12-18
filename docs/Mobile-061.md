# Mobile BUILD 061 — sync and backup review

Requires BUILD 060. No SQLite schema, pairing secrets, on-wire protocol, release version, signing or ZIP backup format change.

## Backup and restore
- Extracted the existing v1 portable dump codec into a pure Java class. Validates record IDs, uniqueness, types, payloads and task/goal references before writing. Compressed/expanded limits and strict UTF-8 remain enforced. ZIP files are checked for a valid central directory, expected entries, lengths and CRC before parsing.
- Exports are generated in app-private temporary storage, read back and compared against the selected DB snapshot before transfer. The destination bytes are cross-checked before reporting success. Temporary files are removed in finally blocks; failed MediaStore pending entries are deleted. On a manual document-provider failure, the selected file may remain incomplete; the app does not delete a user-selected document.
- For restore, the selected archive is copied to bounded private staging and validated on a dedicated background thread before changing pairing, timer, sync preferences or data. The user sees record counts for tasks, goals and completed sessions (and whether active focus exists), including a warning that existing phone records will be replaced. Cancel or invalid input leaves existing settings and records unchanged by restore. The exact validated records are passed to the existing transactional restore; the external URI isn't reopened after confirmation. Once confirmed, existing maintenance/disconnect rules apply. This is a portable active-record backup, not the full event journal, settings, category catalog or credentials. No encryption; store privately. The active focus is not resumed.
- Android 10+ still uses Downloads; Android 7–9 uses the system document selector. Some document providers may not allow opening the created file for verification; the app then reports failure rather than falsely confirming a successful backup.

## Sync stability and visibility
- The device center shows local outgoing event count, received events awaiting application, actual conflicts and other reviewable events. Backlog/invalid/conflict states prevent a verified/synced label in the overview.
- Shared bounded retry policy for failed exchanges in Activity and active-focus background service (1–30 seconds); successful exchanges return to their previous normal cadence. Manual Sync now resets the foreground delay. Removed duplicate callback scheduling while category operations are busy. No cursor or transport changes.
- Updated the obsolete TemporalPreviewTest expectation to reflect documented BUILD 013 support for standalone legacy history (READY if valid and absent, CONFLICT if history already exists, grouped events remain PROTECTED). Runtime temporal rules were not altered.

## Validation
29 new backup/retry/status tests (valid round-trip, v1 compatibility, duplicate and orphan records, malformed manifests, missing ZIP central directory, truncated/CRC-corrupted data, unexpected paths and size limits); all 23 portable self-test classes passed, including the corrected regression and 816 overview checks. Updated Java files parsed as Java 11, and ZIP integrity checked.

Android Gradle/APK build not available in this environment. Device checks before release: export and restore on both Android storage paths; reject a corrupted archive without changing pairing; cancel validated restore; restore a valid test archive with a current backup; verify PC and phone reconnect, manual retry, pending events, and background timer sync. DEV header/About 061.
