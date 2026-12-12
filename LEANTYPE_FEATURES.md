# LeanType Features → SamBoard Patch Suggestions

What of [LeanType's feature set](FEATURES.md) is worth porting into SamBoard, and how.
Suggestion document only — no code. Tiers are feasibility against the existing SamBoard
patch architecture (see `AGENTS.md` → "Patch architecture").

## How SamBoard would implement each tier

| Tier | Meaning | Technique |
| :--- | :--- | :--- |
| **A** | Fits the current architecture with little or no new Gboard bytecode work | Feature marker patch + extension runtime (`extensions/extension`) + existing settings UI (`GboardPatchesSheet`, `gboard_settings_text.xml`). Reuse `GboardFlagFamilyComposer` where a Gboard flag already gates the behavior. |
| **B** | Real feature, but needs new resolved Gboard targets | New entries in `gboard-version-bindings.json` + structural fingerprints (`GboardStructuralFingerprint`), bytecode or lifecycle patch, catalog entry in `gboard-port-product-catalog.json`, contract tests. Fails closed when Gboard changes. |
| **C** | Conflicts with Gboard internals or SamBoard conventions | Needs a layout-engine rewrite, a bundled model runtime, or a network permission. Not worth it — see reasons. |

Shared building blocks already in the repo that do most of the work:

- `GboardFlagFamilyComposer` — flag-backed toggles (tier A/B).
- `GboardKeyboardViewHolderTouchComposer`, `GboardGestureFamilyComposer` — pointer/gesture hooks (tier B).
- `GboardAccessPointContributionsPatch` — toolbar insertion (tier A/B).
- `GboardLifecycleDelegate` — keyboard show/hide/app-switch callbacks (tier B).
- Extension clipboard/theme/keyeffects/backup services — persistence, import/export, settings (tier A).

## Tier A — do first (extension-heavy, low breakage risk)

| LeanType feature | SamBoard path | Notes |
| :--- | :--- | :--- |
| **#12 Text expander extras** (clipboard modifiers, placeholders) | Extend `textshortcuts` store + parser | Bulk/regex import already shipped; add `:clipboard:`-style modifiers to the same expansion pass. |
| **#13 Searchable clipboard + gestures** | Extension runtime over existing clipboard service | Search box, pin/fold; swipe-to-delete via existing touch composer. |
| **#39 Granular backup / key export** | Extend `backuprestore` | Selective sections + optional key redaction. No new permissions. |
| **#20 Direct IME switch** | Extension: `Settings.Secure` input-method switch + lifecycle hook | One-tap switch to a chosen keyboard. No Gboard internals. |
| **#26 Remote sound-pack repository** | Extend `keyeffects` zip import | Keep manual import primary; remote fetch is optional and needs a network permission — ship only if you accept that. |
| **#22 In-app update checker** | Extension + GitHub releases API | Same network-permission caveat; could instead read the bundled `patches-bundle.json`. |
| **#18 Dictionary/suggestion tuning** | Extend `languagemodels` flag family | More knobs on the existing resource-version selection. |
| **#19 Glide-typing tuning** | `GboardFlagFamilyComposer` flags | Most glide options are Gboard flags already. |
| **#30 Extra keycodes / capitalization controls** | Extend `longpressquickactions` + `editingaccesspoints` | Long-press action catalog grows without new bytecode. |
| **#36 Storage/cache screen** | Extension settings page | Reads Gboard cache dirs; display only. |

## Tier B — worth it, budget binding work per feature

| LeanType feature | Technique | Cost driver |
| :--- | :--- | :--- |
| **#9 Touchpad mode + trackpad gestures** | `GboardKeyboardViewHolderTouchComposer` + custom drawn overlay | New targets for pointer handling; medium. |
| **#34 Full-keyboard horizontal swipe / 2D backspace** | `GboardGestureFamilyComposer` gesture routes | Fingerprints on gesture dispatch; medium. |
| **#40 Exact line-delete swipe (Android 14+)** | Gesture route → delete-left action | Small once #34 lands. |
| **#10 Floating/resizable keyboard (native)** | Enable Gboard's own float mode via flag + lifecycle | Mostly flag discovery; small-medium. |
| **#35 Auto-float in landscape** | Flag + `GboardLifecycleDelegate` orientation hook | Small. |
| **#8 Smart auto-spanning toolbar** | Access-point contributions + flag | Medium; toolbar internals vary per version. |
| **#11 Dual toolbar / split suggestions** | Flag family on top of existing split-keyboard patch (`splitkeyboard`) | Medium. |
| **#14 Screenshot suggestions** | Lifecycle hook + extension suggestion pill | Medium; permission-free (reads screenshot via share intent). |
| **#27 Per-app profiles** | Flag store keyed by package + lifecycle app tracking | Medium-high; must not log text (privacy rule). |
| **#28 Hardware keyboard suggestions** | Flags + hardware-key event hook | Small-medium. |
| **#41 Foldable/large-display ergonomics** | Resource patches + lifecycle size hooks | Medium; needs a foldable to test. |
| **#31 GIF search / custom media picker** | Access-point insertion + extension picker over Gboard's GIF intent | Medium. |
| **#38 Action pill + multi-select clipboard** | Extension UI over clipboard service | Medium. |
| **#15 Emoji search** | Extension filter over emoji picker if exposed; else skip to tier C | Unknown until targets are probed. |
| **#16 Blocked words / regex blacklist** | Hook suggestion candidate pipeline, filter in extension | Medium-high; touches core suggestion path — contract tests required. |
| **#29 Height/gap/ergonomics controls** | Resource XML patches next to `roundedkeyboard` | Small-medium. |

## Tier C — reject (or revisit only with a strong reason)

| LeanType feature | Why not |
| :--- | :--- |
| **#1–#5 Cloud AI, GGUF proofreading, Whisper, translation, handwriting** | Bundled model runtimes (JNI `llama.cpp`, ML Kit), API-key storage, outbound network. Collides with the "no network permissions or telemetry for local features" convention and bloats the `.mpp` enormously. Gboard's own AI features can be enabled via flags instead (`writingtools`, `featureflags`). |
| **#24 Camera OCR / screenshot extraction** | Camera + ML Kit runtime; same objections. |
| **#7 Dedicated text editing panel** | Requires injecting a custom layout into Gboard's suggestion/panel view — layout engine internals, breaks on every Gboard version. |
| **#21 Custom layout profiles, #33 Hex honeycomb, #32 CJK plugin engine** | Full layout-engine rewrites. SamBoard targets one Gboard version and fails closed; these would need constant per-version re-reversing. |
| **#37 System wallpaper blur (FastBlurEngine)** | Reads system wallpaper (permission/privilege) and duplicates `frostedglass`. |
| **#23 Flavor architecture** | Build-level concern; SamBoard already has package rename (`packagerename`). |

## Version conflict: upstream bumps, we append

Upstream GboardSamsung bumps the bundle version whenever it gains a new Gboard target
(`4.23.0` → `4.24.0`). SamBoard's scheme (README → Versioning) already handles this:

1. **Base tracks upstream.** On each upstream sync, take their `gradle.properties`
   `version` as the new base and reset the counter: `4.24.0-dev.1`.
2. **`-dev.N` counts SamBoard-only builds.** Increment on every SamBoard release that
   carries local changes; drop the suffix for a stable tag (`v4.24.0`).
3. **semantic-release interplay.** `.releaserc` computes versions from conventional
   commits (`bump` = new Gboard support → patch, `feat` → minor). When syncing upstream,
   keep their version-bump commits intact so the analyzer and `gradle.properties` agree;
   if they diverge, `gradle.properties` wins for the `.mpp` name and release.yml's
   validation fails closed rather than publishing a mismatched asset.
4. **Port order after a Gboard bump:**
   1. Regenerate `gboard-version-bindings.json` for the new Gboard version (binding
      generator/compiler; no patch code changes yet).
   2. Re-run the suite — tier A features pass untouched (no bytecode targets), tier B
      features fail closed on changed fingerprints.
   3. Repair tier B fingerprints/bindings one feature at a time; a feature that cannot
      be re-resolved gets disabled in the catalog rather than silently skipped.
5. **Keep LeanType features behind marker patches + catalog entries** so an upstream
   rebase touches only bindings and fingerprints, never settings or extension runtime.

## Suggested order

1. Tier A batch 1: text-expander modifiers, searchable clipboard, granular backup.
2. Tier A batch 2: direct IME switch, glide/dictionary tuning, storage screen.
3. Tier B pilot: touchpad mode (validates the gesture-composer path for #34/#40).
4. Tier B batch: floating auto-landscape, toolbar spanning, per-app profiles.
5. Never: tier C model runtimes and layout-engine rewrites.
