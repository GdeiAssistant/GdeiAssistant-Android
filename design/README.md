# Design assets

| Output | Source | Command |
| --- | --- | --- |
| `ui/theme/GeneratedDesignTokens.kt` | `design/tokens.json` in the main `GdeiAssistant` repository | run `generate-tokens.mjs` there, then copy the Kotlin file |
| `res/drawable/scenery_*.xml` | `frontend/src/assets/scenery/*.svg` in the main repository | `python3 design/import-scenery.py ../GdeiAssistant/frontend/src/assets/scenery` |
| `res/font/noto_serif_sc_black.ttf` | Noto Serif SC variable font (OFL, see `NOTO-SERIF-OFL.txt`) | `python3 design/build-display-font.py <NotoSerifSC-VF.ttf>` (needs `fonttools`) |

Never edit the outputs by hand. The font holds common Chinese characters plus every character used in the string resources, so run its script again when new copy brings new characters; anything missing falls back to the system font.

`HomeFeatureIcons` are Lucide icons (`LUCIDE-LICENSE`). The conventions for pages are in [`docs/design.md`](../docs/design.md).
