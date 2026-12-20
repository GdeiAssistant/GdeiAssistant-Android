# On-device schedule import and local mode

Students of schools that the GdeiAssistant backend does not serve can import
a timetable on the phone and use the app without an account. No app backend
participates: the client fetches adapter scripts from a public third-party
repository, runs one in a dedicated WebView, and keeps the result on the device.

## Verification status

Read this before enabling or shipping the feature. The import and local-mode
screens have not been run on a device or emulator, and no adapter has been
exercised against a real school site. Unit tests cover the engine, catalogue,
bridge validation, view models and the pin generator only.

## Where it lives

| Area | Path |
| --- | --- |
| Engine, catalogue, WebView, local storage | `app/src/main/java/cn/gdeiassistant/scheduleimport/` |
| Screens (import flow, local home, login-screen entry) | `app/src/main/java/cn/gdeiassistant/ui/scheduleimport/` |
| Bridge shim | `app/src/main/assets/schedule-import-bridge.js` |
| Pinned file list | `app/src/main/assets/schedule-import/pin.json` |
| Pin generator and tests | `scripts/schedule_import.py`, `scripts/tests/` |
| Debug-only offline catalogue | `app/src/debug/assets/schedule-import/`, `app/src/debug/java/cn/gdeiassistant/di/DebugImportModule.kt` |

## Routing

The start destination is chosen in `ui/MainActivity.kt` and
`startRoute` in `ui/scheduleimport/ImportPresentation.kt`:

1. An active account session opens the normal home.
2. Otherwise a readable saved timetable opens local mode (`Routes.LOCAL_HOME`).
3. Otherwise the login screen opens.

The decision waits at most 1.5 seconds for local storage and falls back to
login. The login screen has a secondary action that resumes a saved timetable
or starts a new import. Local mode has no account or community features.
Leaving local mode, discarding a review or signing in keeps the saved file.
Explicit deletion removes it.

## Catalogue and downloads

Release builds bind `warehouseSnapshot` (`di/ReleaseImportModule.kt`), which
reads `pin.json` and serves the catalogue from the public
`ShiGuangSchedule/shiguang_warehouse` repository. The app ships no catalogue
snapshot.

The pin holds the repository, one commit, the MIT licence marker and a map of
path to SHA-256 and byte size. It covers the root index, each school's
`adapters.yaml` and each referenced script.

For each pinned path the client tries jsDelivr first and GitHub raw content
second, both addressed by the pinned commit. The dedicated OkHttp client has
no app credentials, interceptors or cookies and follows no redirects. The
providers can see which school paths are requested.

A download is accepted only if the path is listed and the byte count and
digest match. Verified bytes are published by atomic rename under the commit
in `noBackupFilesDir/schedule-import` and are rechecked on every read. If
both mirrors fail the caller can retry; another revision is never substituted.

Create the catalogue with `warehouseImportCatalog(context)` on an IO
dispatcher. Reading `schools` or calling `search` loads only the index. Call
`openSchool(id)` on the same dispatcher to read that school's adapters and
prepare their scripts. Never download while constructing the WebView.

## What is hidden and why

`openSchool` hides an adapter instead of listing it. The reason is recorded in
`School.hidden` (`HiddenReason`).

| Reason | Why |
| --- | --- |
| Upstream test tools (`GENERAL_TOOL_01`, `GENERAL_TOOL_02` in `GLOBAL_TOOLS`) | Not for students |
| Blank or malformed entry URL, credentials in the authority, IP literal, other schemes | The page cannot be tied to a school |
| `http` outside school domains under `edu.cn` | Cleartext is limited to schools |

The bare `edu.cn` suffix cannot identify a school. The school screen
explains hidden entries in two plain groups (missing address, unverified
address) and says nothing about test tools.

These checks apply to entry URLs only. Script contents are not inspected for
destinations or embedded data.

## Trust model

Third-party scripts can read the page and user input and make requests with
the page's privileges. Other scripts in the same page can call the bridge.

A matching digest proves file identity, not that the script is safe. Review each pin update for script behaviour, destinations, personal data and
[licence](../THIRD_PARTY_NOTICES.md).

`ImportWebView` (`scheduleimport/ImportWebView.kt`) is a fresh, dedicated
WebView. Load the entry URL, then call `runAdapter()` explicitly on the
timetable page after login; it never runs on every redirect. Close the helper
before destroying the view.

- The bridge requires the entry scheme and effective port. For hosts under
  `edu.cn` the label before that suffix identifies the school, and the school
  root and all its subdomains qualify. Other HTTPS hosts must match exactly.
  Matching uses canonical DNS labels, ignoring case and one final dot.
- Only the main frame receives a message port targeted at its exact current
  origin. Navigation closes the port. HTTPS login redirects can leave the school
  without gaining bridge access. Changing scheme never transfers permission.
- File and content access, mixed content and third-party cookies are disabled,
  and pop-up windows are not allowed.
- Submissions are validated in memory and handed to the caller as a session.

## HTTP policy

`app/src/main/res/xml/network_security_config.xml` permits cleartext for
`edu.cn` and its subdomains app-wide, plus the existing development hosts
(emulator loopback and `localhost`). Everything else is HTTPS only. The import
WebView adds its own check: `http` requests that do not match the adapter's
allowed origin are blocked.

HTTP exposes credentials and timetable data to interception and tampering, and
an attacker can change the page that receives the bridge. Use
`ScheduleAdapter.isUnencrypted` before loading and `ImportWebView.isUnencrypted`
for the current page. A timetable imported over HTTP carries a warning flag.

## Local data

The app holds an import in memory for review. Saving replaces one timetable in
`noBackupFilesDir/local-timetable.json` (`LocalTimetableStore`), which is
excluded from backup. The file holds courses, time slots, configuration, combo
schedules, school and adapter identifiers, school name, catalogue commit,
import time and the HTTP flag, plus a format version and checksum.

The timetable is never uploaded. No passwords, cookies or page content are
stored. Unreadable data and unknown versions appear as no timetable.

## Debug builds

Debug builds bind `DebugImportModule` instead: an offline catalogue with one
school and one adapter (`schedule-import/catalog.json` and
`scripts/GLOBAL_TOOLS/school.js` under `app/src/debug/assets/`). The WebView
blocks network loads, so the flow can be exercised without any school site.
Debug builds do not read the pin or contact the warehouse. Do not place this
data in `app/src/main/`.

## Updating the pin

Check out the warehouse at the commit to adopt, review the changes, and run
from the Android repository root. The tree must be clean for `index`,
`resources` and `LICENSE`.

```sh
python3 scripts/schedule_import.py "$WAREHOUSE"
python3 scripts/schedule_import.py "$WAREHOUSE" --check
python3 -m unittest discover -s scripts/tests
```

`--output` selects another JSON file; `--check` compares bytes without
writing. The generator verifies raw bytes against Git blobs and pins the root
index, each school's `adapters.yaml` and each distinct referenced script,
including files of hidden entries.

The disabled second test tool references an absent `test.js` upstream; only
that reference is tolerated. Review the pin diff and ship it with the app.