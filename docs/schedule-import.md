# On-device schedule import

Release builds carry the engine, bridge shim and a reviewed file list in
`app/src/main/assets/schedule-import/pin.json`. The client fetches the
catalogue and adapters directly from the public
`ShiGuangSchedule/shiguang_warehouse` repository. No app backend participates.
Debug builds also offer `DebugImportSource` for an offline component test
with network loads blocked.

## Loading a school

Create an `ImportCatalog` with `warehouseImportCatalog(context)` on an IO
dispatcher. Accessing `schools` or calling `search` loads only the index.
Search by school name or initial. Call `openSchool(id)` on the same dispatcher
to read that school's adapter list and prepare its eligible scripts. The
returned school records hidden adapter IDs and reasons in `hidden`.

Pass the same catalogue and a returned adapter to `ImportWebView` on the UI
thread. Use a fresh, dedicated WebView. Load the entry URL and call
`runAdapter()` explicitly on the timetable page after login. Close the helper
before destroying the view. The engine validates submissions in memory and
returns the session to its caller.

## Local mode

Local mode has no app account or community features. The school may still
require sign-in on its site. The app holds an import in memory for review.
Saving replaces one timetable in app-private, no-backup storage.

The file contains courses, time slots, configuration, combo schedules, school
and adapter identifiers, school name, catalogue revision, import time and
the HTTP warning flag.

The app never uploads the saved timetable. It stores no passwords, cookies
or page content in the timetable file. Unreadable data and unknown versions
appear as no timetable. An active app account takes precedence. Leaving local
mode, discarding a review or signing in keeps the file. Explicit deletion
removes it.

## Downloads and verification

For each pinned path the client tries jsDelivr
(`https://cdn.jsdelivr.net/gh/<owner>/<repo>@<commit>/<path>`) first and
GitHub raw content
(`https://raw.githubusercontent.com/<owner>/<repo>/<commit>/<path>`) second.
The dedicated client uses HTTPS without app credentials, cookies or redirects.
The providers can see the requested school paths.

The signed app supplies the trusted repository, commit, MIT licence and
file map. The client requires a listed path, exact byte count and SHA-256
digest. It publishes verified bytes by atomic rename under the commit in
app-private storage and rechecks cached files on read. If both downloads
fail, the caller can retry. The client never substitutes another revision.

## Eligibility and trust

The catalogue hides both upstream test tools, blank or malformed entry URLs,
credentials in the authority, IP literals, unsupported schemes and HTTP
outside school domains under `edu.cn`. The bare suffix cannot identify a
school. These checks apply to entry URLs. They do not inspect script contents
for network destinations or embedded data.

Third-party scripts can read the page and user input and make requests with
the page's privileges. Other scripts in the same page can call the bridge.
Review each pin update for script behavior, destinations, personal data and
[licence](../THIRD_PARTY_NOTICES.md). A matching digest verifies file
identity. The scripts still run with access to sensitive data.

The bridge requires the entry scheme and effective port. For hosts under
`edu.cn`, the label before that suffix identifies the school. The school
root and all its subdomains qualify, including sibling login and timetable
hosts. Other HTTPS hosts must match exactly. Matching uses canonical DNS
labels and ignores case and one final dot.

Only the main frame receives a port targeted at its exact current origin.
Navigation closes the port. HTTPS login redirects can leave the school
without gaining bridge access. Changing schemes never transfers bridge
permission, even on the same host and port. File and content access,
mixed content and third-party cookies stay disabled.

Android permits cleartext for `edu.cn` and its subdomains app-wide.
The existing development exceptions for emulator loopback and `localhost` remain.
The import WebView further checks HTTP requests against the adapter policy.

HTTP exposes credentials and timetable data to interception and tampering.
An attacker can change the page that receives the bridge. Use
`ScheduleAdapter.isUnencrypted` before loading and `ImportWebView.isUnencrypted`
for the current page.

## Updating the pin

Review a clean warehouse checkout at the desired commit. Run the following
from the Android repository root, then review the pin diff. The optional
`--output` argument selects another JSON file. `--check` compares bytes
without writing.

```sh
python3 scripts/schedule_import.py "$WAREHOUSE"
python3 scripts/schedule_import.py "$WAREHOUSE" --check
python3 -m unittest discover -s scripts/tests
```

The generator checks raw bytes against Git and pins the root index, each school's
`adapters.yaml` and each distinct referenced script, including files for
hidden entries. The disabled second test tool references an absent
`test.js` upstream. Only that missing reference is tolerated. Review and ship
the updated pin with the app.
