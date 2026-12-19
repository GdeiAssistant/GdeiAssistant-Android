# On-device schedule import

Warehouse adapters are third-party JavaScript. An adapter runs in the school's
page and can read page contents, including what the user types there. It can
make requests with the page's privileges. Other scripts on that page can also
call the import bridge. Treat every result as untrusted.

The engine validates each submission in memory and hands the completed session
to its caller. It has no backend or persistence step.

Use a fresh, dedicated WebView. For a school adapter, load the catalogue URL
and explicitly call `runAdapter()` after login. The main frame receives a
message port only on the exact HTTPS origin or the explicitly listed academic
parent with the same port.

Redirects to other origins can display login pages without receiving the
bridge. Navigation closes the port. Third-party cookies are disabled because
no verified flow requires them. File access, content access and mixed content
are disabled. The component demo loads a local document with network access
blocked.

Close the import helper before destroying the WebView.

The generator excludes test tools except the offline component demo, adapters
with missing or non-HTTPS import URLs, fixed credentials or key-like literals,
raw IPv4 addresses in import hosts or scripts, and scripts over 600 lines.

The bundled catalogue and scripts are pinned to the warehouse commit in [SOURCE.json](../app/src/main/assets/schedule-import/SOURCE.json). Updates require a reviewed snapshot change. Review source, destinations, personal data and licensing before including new scripts. Regenerate from a clean checkout and verify with the same checkout. Set `WAREHOUSE` to its path.

```sh
python3 scripts/schedule_import.py "$WAREHOUSE"
python3 scripts/schedule_import.py "$WAREHOUSE" --check
```

Review any obsolete paths reported by the generator and update [the MIT notice](../THIRD_PARTY_NOTICES.md) with the new commit. The app never downloads adapter updates.
