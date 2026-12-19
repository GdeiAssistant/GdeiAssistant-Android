# On-device schedule import

Release builds contain the bridge shim and engine. The school catalogue and
adapter scripts are supplied separately. Snapshot delivery and authentication
are still open decisions. The engine has no downloader.

Build a `SourceImportCatalog` with a `DirectoryImportSource` pointing to a
verified, immutable snapshot in app-private storage. Pass that catalogue and
one of its adapters to `ImportWebView`. Debug builds also offer
`DebugImportSource` with one offline component test. It runs in a local
document with network loads blocked.

## Trust and navigation

Third-party adapters run in the school's page. They can read page contents
and user input and make requests with the page's privileges. Other scripts
on that page can call the bridge. Review the scripts, destinations, personal
data and [licence](../THIRD_PARTY_NOTICES.md) before distributing a snapshot.
The engine validates submissions in memory and returns the session to its caller.

Use a fresh, dedicated WebView. Load the adapter's HTTPS entry URL and call
`runAdapter()` explicitly on the timetable page after login. Only the main
frame can receive the message port. Navigation closes it. File and content
access, mixed content and third-party cookies are disabled. Close the helper
before destroying the WebView.

For a host under `edu.cn`, `allowed_hosts` lists the school domain (the label
immediately before `edu.cn` plus that suffix) and any additional HTTPS hosts
found in script literals within that domain. The domain and all its subdomains
qualify, including sibling login and timetable hosts. Other suffixes require
the exact entry host.

The engine checks the policy against the entry URL and rejects out-of-scope
entries. It compares canonical DNS labels, ignoring case and one final dot.
HTTPS and the same effective port are required. The port transfer targets the
page's exact origin, including a final dot or non-default port when present.

## Generate and check a snapshot

Use a clean, reviewed warehouse checkout and a dedicated output directory.
The default output is `build/schedule-import` at the project root.

```sh
python3 scripts/schedule_import.py "$WAREHOUSE" --output "$SNAPSHOT"
python3 scripts/schedule_import.py "$WAREHOUSE" --output "$SNAPSHOT" --check
```

The generator skips both test tools, empty or non-HTTPS entry URLs, known
fixed authentication material and key-like literals, raw IPv4 addresses in
entry hosts or scripts, and literal HTTP URLs in scripts. The HTTP check skips
comments and known XML namespace URIs. Literal checks cannot detect every
dynamically constructed request or credential.

Each snapshot contains `catalog.json`, the referenced files under `scripts/`
and provenance and counts in `SOURCE.json`. The `files` map in `manifest.json`
records each other file by relative path with its SHA-256 hex digest
(`sha256`) and byte count (`size`). The manifest excludes itself.

Before using a snapshot, a future installer must authenticate the manifest
independently and verify the file set, sizes and digests. Hashes alone cannot
establish who supplied the scripts. For local review, `--check` compares all
files byte for byte and reports missing, changed or obsolete files without
writing to the output directory.
