# Backup document writer — W14-03 / #81

`FavoritesBackupDocumentWriter.write(uri, json)` writes the supplied text without
parsing or reserializing it. It opens the selected URI through `ContentResolver`
in truncate mode, writes UTF-8 on `Dispatchers.IO`, and closes the stream before
returning. Exceptions propagate to the caller.

`rememberFavoritesBackupExport(createJson, onResult)` belongs in the Compose host
for Favorites. Its returned callback opens `CreateDocument("application/json")`
with `favorites.json` as the suggested name.

Connect W14-04 and W14-08 in the Favorites route using this shape:

Supply a suspending `createJson: suspend () -> String` producer from W14-02/W14-08
and an `onResult: (BackupFileWriteResult) -> Unit` callback from W14-08.
Pass the returned `() -> Unit` directly to the Export backup action from W14-04.
The JSON producer runs on the I/O dispatcher after the user chooses a URI, so
cancelling the picker does not invoke it. The result callback runs on the main
thread. Do not perform another write in that callback.

Outcomes for W14-08/W14-10:

- `Success(uri)`: the write and stream close completed successfully.
- `Cancelled`: Android returned a null URI; no JSON was requested or written.
- `Failure(error)`: preparing JSON, launching the picker, opening, writing or
  closing the stream failed; this must not be displayed as a successful export.

Coroutine cancellation propagates rather than becoming a file error.
The writer needs no broad storage permission and does not modify Room.
W14-02, W14-04 and W14-08 are separate tasks; this change does not add a sample
export button to the production Favorites screen or replace their implementations.

For W14-06, select the document saved by this flow with `OpenDocument` and read
the selected URI as UTF-8. Its contents should equal the original JSON exactly.

## Local validation — 2026-12-01

- `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest`, and
  `lintDebug` passed without a TMDB token.
- Two device tests cover exact UTF-8 text, replacing longer previous content,
  calling the writer from the main dispatcher, and unavailable-provider errors.
- On Medium Phone API 36, a temporary debug host used the same Compose helper
  with the exact sample from https://github.com/qaldosh-dev/MovieLibraryProject/issues/79.
  Android's save dialog suggested `favorites.json` with MIME type
  `application/json`. Saving in Downloads produced the exact 346-byte sample.
- The Files app displayed the document in Downloads. An additional save was
  named `favorites (1).json` by Android because the first file already existed.
  The success callback supplied a readable URI after writing finished, and
  reading that URI returned the exact original sample.
- Back from the picker returned `Cancelled` and did not call the JSON producer.
- The temporary debug host and its sample export action are outside the
  repository. The production Favorites actions and ViewModel integration remain
  pending W14-02/W14-04/W14-08; a real Room export was not tested here.

W14-06 can select `Downloads/favorites.json` on this emulator for its read check.
Select it through the picker; do not hard-code a URI from this device.
