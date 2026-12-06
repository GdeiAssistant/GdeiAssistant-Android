# Lingnan motifs (Android)

Traced single-colour line art shared with Web, iOS and the WeChat Mini Program. The drawables are VectorDrawables converted from the shared SVGs without redrawing (paths unchanged). They are tinted at runtime with the theme tokens `illustration` and `kapok` (`MaterialTheme.extendedColors`).

Motifs are faint and few: empty / error / done states, the login background and the home next-class card in season. Function icons stay standard Material icons.

| Drawable | Use |
| --- | --- |
| `ic_motif_rams` | Study empty states (`EmptyCategory.Study`) |
| `ic_motif_qilou` | Life empty states: card, electricity, library loans, delivery, second-hand, lost-and-found (`Life`) |
| `ic_motif_frangipani` | Community empty states (`Community`) |
| `ic_motif_tower` | Messages, notices and news empty states (`Messages`) |
| `ic_motif_chenjiaci` | Search with no results (`NoResults`) |
| `ic_motif_diaolou` | Load, network failure and missing-detail states (`LoadError`) |
| `ic_motif_lion` | Completed actions (`Done`) |
| `ic_motif_kapok` | Kapok sprig on the home next-class card, 1 Feb to 31 Mar |
| `ic_motif_skyline_line`, `ic_motif_skyline_kapok`, `ic_motif_skyline_wave` | Login background skyline; the kapok sprig is a separate drawable so it can take its own colour; the wave is stored once and drawn 20 times at 50% opacity with the SVG's offsets |

Code lives in `ui/components/Motifs.kt`. `EmptyState(category = ...)` draws a qilou-arch at ~13% illustration colour with the motif at ~85% opacity; without a category it keeps the icon block.
