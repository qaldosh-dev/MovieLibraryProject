# Backup document reader — W14-06 / #84

`FavoritesBackupDocumentReader.read(uri)` opens a selected URI through
`ContentResolver`, reads UTF-8 text on `Dispatchers.IO`, and closes the stream
before returning. The text is not parsed, validated, normalized or written to Room.
Empty files and malformed JSON are returned as text for W14-01 to validate.
Unavailable streams and file access errors are not converted into empty text.

`rememberFavoritesBackupImport(onResult)` belongs in the Compose host for
Favorites. Pass its returned `() -> Unit` to the Import backup action from W14-04.
It launches `OpenDocument` with the MIME filter `application/json`.

Result contract for W14-08/W14-10:

- `Success(uri, json)`: reading and closing the stream succeeded. Pass `json`
  through W14-01 validation and then W14-05 restore. This is read success,
  not import success; do not report a completed Room import at this point.
- `Cancelled`: Android returned a null URI. Return to idle without parsing or
  changing Room.
- `Failure(error)`: launching the picker, opening, reading or closing failed.
  Do not invoke validation or Room restore.

Result callbacks run on the main thread. Coroutine cancellation propagates
rather than becoming a file error. The reader needs no broad storage permission
or persisted URI permission for this immediate read.

W14-04 and W14-08 are separate tasks. Their production buttons and ViewModel
callbacks are not replaced by sample import actions in this change.

For the cross-task check, select `Downloads/favorites.json` saved by W14-03 on
the emulator and compare the returned text with the original W14-01 sample:
https://github.com/qaldosh-dev/MovieLibraryProject/issues/79.

## Validation — 2026-12-01

- `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug` passed
  without a TMDB token supplied through the environment.
- Two instrumented reader tests passed on Medium Phone, Android API 36.
  They check exact UTF-8 text (including Cyrillic, emoji and line breaks), empty
  text, malformed JSON returned without parsing, and an unavailable provider
  reported as an I/O error. The reader is called from the main dispatcher and
  switches to its I/O dispatcher for stream access.
- A temporary debug Compose host outside the repository used the production
  import hook to open the Android document picker. Selecting
  `Downloads/favorites.json`, previously saved by W14-03 with the W14-01 sample,
  returned exactly the exported 346 bytes. SHA-256:
  `9bc505764477b5f0b1711f2cada689af62d4ebaed7ce233ce0e8da211c65b054`.
- Back from the picker returned `Cancelled` without JSON. No parser or Room
  restore was invoked. The temporary host was removed by rebuilding and
  reinstalling the normal app.
- Production Favorites action wiring and end-to-end Room import remain for
  W14-04/W14-08. This check demonstrates document selection and reading, not
  validation or restoring saved records.
