# Backup import verification — W14-11 / #89

## Automated results (2026-12-01)

Base: `main` at `7c31b65`. Device: Medium Phone emulator, Android API 36.

`FavoritesBackupImportTest` uses the real W14-01 parser, W14-02 exporter,
W14-05 restore repository and a separate file-backed Room database. No fake DAO,
TMDB request or production favorites database is used. The fixture
`app/src/androidTest/assets/favorites-v1.json` reproduces the sample from
[W14-01 / #79](https://github.com/qaldosh-dev/MovieLibraryProject/issues/79).

All five instrumented tests passed:

| Scenario | Verified result |
| --- | --- |
| Valid sample, then close/reopen Room | One row; ID, title, year, genres, rating, overview, nullable poster, note and original `addedAt` match. Observable saved details match after reopening. |
| Existing ID with a newer local note; repeated IDs inside the backup | Only the missing movie is inserted; row count is two. Local title, note and timestamp remain unchanged. Re-import adds zero rows, including after reopening. |
| Malformed JSON | Parser rejects the document; complete existing rows are unchanged after reopening. |
| Valid first record, invalid second ID | Whole-document validation rejects the import; no partial insert occurs. |
| Export two rows, remove older row, import, close/reopen Room | Both complete rows return with original timestamps and notes. The Room flow and actual `MovieUiState.favoriteMovies` give newer-before-older for Recently added and the opposite order for Title. Saved details are available with an empty online catalog. |

The last test deliberately restores the **older** movie after the newer movie
already exists. Giving the restored row the current time would reverse Recently
added and fail the test. Timestamps are distinct; no wall-clock sleep is needed.

Passed build checks:

```bash
bash ./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug
```

The unit suite passed 20 tests with zero failures/errors. To run only the new
device tests on a connected emulator:

```bash
bash ./gradlew connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.movielibraryproject.data.local.FavoritesBackupImportTest
```

## Integrated app check — pending UI integration

Closing/reopening a Room database in an instrumented test is not a complete app
restart. The Favorites backup actions and ViewModel wiring from
[W14-04 / #82](https://github.com/qaldosh-dev/MovieLibraryProject/issues/82) and
[W14-08 / #86](https://github.com/qaldosh-dev/MovieLibraryProject/issues/86)
are absent from the tested main revision. The full picker/feedback/navigation
scenario below has **not** been run on this branch. It must be checked on the
integrated build; these tests do not establish that the buttons are wired.

Use a disposable emulator or preserve existing favorites before this check.

1. Save movie A, then movie B, with different `addedAt` values. Choose titles
   whose alphabetical order differs from Recently added. Add a recognizable
   multiline note to A and press Save note. Select Recently added; record B → A.
2. Export backup to `favorites.json` in Downloads. Inspect the JSON and record
   both IDs, A's note, details and the two original timestamps.
3. Remove A from Favorites. Check that only B remains, then import the saved
   file. Wait for import completion. Check two rows, A's full details and note,
   and B → A in Recently added. A must not jump above B merely because it was
   imported later.
4. Fully stop the app without clearing data:

   ```bash
   adb shell am force-stop com.example.movielibraryproject
   ```

   Disable network and open the app from its launcher. Open Favorites and A's
   details. Verify both saved movies and A's exact note remain. Confirm the
   selected sort order and actual B → A order, not just the highlighted chip.
5. Change A's note to a newer local value and save it. Import the original file
   again. Check that there are still two rows and the newer local note survives.
6. Import a malformed JSON file. Verify an error, with both movies, notes and
   ordering unchanged. Do not treat failed import as an empty successful list.

For PR evidence, record the tested commit/device, both IDs and timestamps,
actual before/after order, exact note, and screenshots after the force-stop.
Report any failed step instead of marking this pending scenario as passed.
