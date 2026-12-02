# Document cancellation and errors — W14-10 / #88

Branch: `feature/niyazbek-backup-file-errors`, based on main `3672b7c`.

## Result contract

Both Compose document callbacks delegate to `BackupDocumentResults.kt`:

- A null URI returns `Cancelled` without reading, preparing JSON or writing.
- A successful read returns `Success(uri, json)` only after the stream closes.
- A successful write returns `Success(uri)` only after writing and closing.
- File opening, stream access, I/O and export-preparation exceptions return
  `Failure(error)`; they are not treated as empty data or success.
- Coroutine `CancellationException` propagates instead of producing an error.
- Picker launch exceptions still return `Failure` from the Compose launcher.

W14-08 must send **only** read `Success.json` to validation and Room import.
`Cancelled` should reset operation state to idle; `Failure` should provide error
feedback through W14-09. Do not show import completion merely because reading
succeeded. A failed write may leave a partial document at the provider; no
successful export is reported and no automatic deletion is attempted.

## Verified on 2026-12-02

Device: Medium Phone emulator, Android API 36.

- Built a temporary debug Compose host outside the repository using the actual
  `rememberFavoritesBackupExport` and `rememberFavoritesBackupImport` hooks,
  a sample JSON backup and the existing empty Favorites screen.
- Opened Android CreateDocument, then pressed Back: Favorites was visible again,
  result was `Cancelled`, JSON preparation count was zero.
- Opened Android OpenDocument, then pressed Back: Favorites was visible again,
  result was `Cancelled`, and no JSON text was returned.
- Six new instrumented result tests passed. A test-only ContentProvider wrapped
  by ContentResolver returns a null stream, throws FileNotFoundException or
  SecurityException, or supplies a broken reliable pipe. The real reader and
  writer report Failure for all four cases in each direction. Provider stream
  operations assert that they run off the main thread.
- The failure consumer test starts zero imports because no read Success exists.
  Other tests check cancelled operations skip I/O, export-preparation failure
  skips writing, lifecycle cancellation propagates, exact read text is preserved,
  and write success follows completion.
- The four existing document reader/writer tests also passed: **10 device tests
  total**. Build, 20 unit tests and lint passed with:

  ```bash
  bash ./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug
  ```

Run the new tests on a connected emulator (API 29+):

```bash
bash ./gradlew connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.movielibraryproject.ui.navigation.BackupDocumentResultsTest
```

The temporary host is not committed. The normal app is rebuilt and reinstalled
after the manual picker checks.

## Integration boundary

This verifies picker cancellation and the typed results of controlled file
failures, not the final snackbar or operation-state UI. W14-04/W14-08/W14-09 are
not connected in the tested main revision. After integration, repeat Back from
both Favorites actions, trigger provider errors, and check idle/error feedback
and that the ViewModel never calls validation/Room after read Failure. No final
UI feedback or full Room-import check is claimed here.
