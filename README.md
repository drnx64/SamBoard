<div align="center">

<img src="docs/assets/logo_sam.png" alt="SamBoard logo" width="92"/>

# SamBoard

**The best of Google. The ergonomics of Samsung One UI.**

A no-root [Morphe](https://github.com/MorpheApp/morphe-manager) patch suite for Gboard that pairs Google's typing engine with Samsung Keys Cafe-style visuals, Samsung-grade gestures, AMOLED black, whole-block clipboard, Text Shortcuts, and a scientific calculator in the suggestion row.

Maintained by **Shinn** ([@drnx64](https://github.com/drnx64)).

**Personal use only.** This fork is built for my own devices; releases are published only in case someone else needs them. There is no guarantee of maintenance, support, fixes, or updates. Use it at your own risk.

<p>
  <a href="https://morphe.software/add-source?github=drnx64/SamBoard"><img src="https://img.shields.io/badge/Add%20to%20Morphe-1--Tap%20Install-1a73e8?style=for-the-badge&logo=android&logoColor=white" alt="Add to Morphe: 1-Tap Install" /></a>
  <a href="https://github.com/drnx64/SamBoard"><img src="https://img.shields.io/badge/GitHub-drnx64%2FSamBoard-181717?style=for-the-badge&logo=github&logoColor=white" alt="GitHub: drnx64/SamBoard" /></a>
</p>

<p>
  <a href="https://github.com/drnx64/SamBoard/releases/latest"><img src="https://img.shields.io/github/v/release/drnx64/SamBoard?style=flat-square&label=release&color=00ACC1" alt="Latest Release" /></a>
  <a href="https://github.com/drnx64/SamBoard/releases"><img src="https://img.shields.io/github/downloads/drnx64/SamBoard/total?style=flat-square&label=downloads&color=brightgreen" alt="Total Downloads" /></a>
  <a href="https://github.com/drnx64/SamBoard/actions/workflows/ci.yml"><img src="https://github.com/drnx64/SamBoard/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
  <img src="https://img.shields.io/badge/patches-42-blue?style=flat-square" alt="42 Patches" />
  <img src="https://img.shields.io/badge/Gboard-18.8.3%20APKM-1428A0?style=flat-square" alt="Target Gboard 18.8.3 APKM" />
  <img src="https://img.shields.io/badge/languages-20-6f42c1?style=flat-square" alt="20 Languages" />
  <a href="LICENSE"><img src="https://img.shields.io/github/license/drnx64/SamBoard?style=flat-square&color=green" alt="GPL-3.0 License" /></a>
</p>

[Install](#install) · [Features](#features) · [Patch Catalog](#active-patch-catalog-43-patches) · [Preview](#preview) · [Versioning](#versioning) · [Build](#build--verification) · [Provenance](#provenance--license)

</div>

---

## Install

1. **[Add SamBoard to Morphe in 1 tap](https://morphe.software/add-source?github=drnx64/SamBoard)** — or open [Morphe Manager](https://github.com/MorpheApp/morphe-manager) → **Sources** → **Add source** and paste:
   ```text
   https://github.com/drnx64/SamBoard
   ```
2. Select the stock **Gboard `18.8.3` APKM bundle** (`18.8.3.1022711984-release-arm64-v8a`). Morphe Helper's APKPure fallback downloads a stripped single `.apk` without `libdictation_jni.so`, so for **Advanced Voice Typing** grab the `.apkm` from APKMirror manually (a standalone `.apk` still patches fine without it).
3. Pick your patches — keep **Package Rename** enabled to install alongside stock Gboard — and tap **Patch**.
4. Install the patched APK and enable **SamBoard** in Android **Settings → System → Keyboard**.

Updating: install the new patched APK over the existing one instead of uninstalling first. Your learned dictionary, slang, sound packs, and preferences stay intact.

**Compatibility:** Gboard `18.8.3.1022711984-release-arm64-v8a`, tested on Samsung Galaxy S22 / Android 16 / One UI 8. No root. Releases publish `.mpp` bundles and refresh `patches-bundle.json` for Morphe Manager.

---

## Features

SamBoard is **the GboardSamsung feature set plus a small layer of SamBoard work on top**. Everything in the first table is inherited; everything in the second is what this fork adds.

### Inherited from GboardSamsung

These come from [vortexnode/GboardSamsung](https://github.com/vortexnode/GboardSamsung) and are unchanged here except where noted:

| Feature | What it does |
| :--- | :--- |
| **Keys Cafe Key Press Visual Effects** | 8 keyboard underlay effects + 6 keycap color effects, independent 4-color palettes, visual HSV picker, live-animated studio previews. |
| **Custom Key Press Sounds** | `.zip` sound pack import (key / backspace / function roles), volume slider, stock sound auto-mute, Backup & Restore. |
| **Smooth Suggestion Animations** | 6 Keys Cafe-style suggestion strip animations with a live visual studio. |
| **Samsung Spacebar Gestures** | Swipe spacebar to switch languages in 3 modes, long-press 2D cursor, One UI «Cursor control» veil, optional `< Language >` chevrons. |
| **Text Shortcuts** | Samsung Keyboard-style case-sensitive shortcuts with a top-bar suggestion pill, optional Space auto-replace, toolbar tile. |
| **WhatsApp Enter Key** | Newline Enter instead of Send, in WhatsApp chats only. |
| **Samsung Clipboard** | Whole-block copy mode, one-tap clear of unpinned items, floating Backspace with hold-to-repeat. |
| **AMOLED Black Theme** | Pure `#000000` keyboard and nav bar with `#141414` keycaps, Material You accents preserved. |
| **Toolbar Round Chips** | Adaptive circular backgrounds behind 3–8 toolbar icons + a fixed circle behind `⊞`. |
| **Key Press Effects, Sounds & Theme Studio** | Unified in-app studios for effects, sound packs, and theme imports (Rboard PackRepoBeta). |
| **Frosted Glass** | Live background blur, custom-theme opacity, seamless nav bar. |
| **Custom Theme** | Import ZIP themes and Rboard repository themes. |
| **Floating Web Search** | Open a floating web page straight from the keyboard. |
| **Clipboard Enhancements** | Retention time, item limit, preview lines, timestamps, clear button. |
| **Long-Press Editing Shortcuts** | Select all / Undo / Copy / Cut / Paste / Redo on long-press. |
| **Editing Toolbar Buttons** | Select All, Copy, Cut, Paste in the toolbar menu. |
| **Quick Insert** | Quick Insert panel and toolbar access point. |
| **Dictionaries & Predictions** | Resource version selection for dictionaries, predictions, and correction. |
| **AI Writing Tools, Grammar Checker, Inline Suggestions** | Flag-gated Gboard features unlocked across languages. |
| **Advanced Voice Typing** | Auto-punctuation plus a silenced Rambler start/stop beep. |
| **Top 20 World Languages** | Settings localized across 20 locales with a lazy single-locale catalog. |
| **Backup & Restore** | Settings, sound packs, shortcuts, personal dictionary, pinned clipboard, stock Gboard flags. |
| **New Settings Highlight & What's New Sheet** | Teal unread dot on the Patches row plus a color-coded What's New dialog. |

### Added by SamBoard

Built on top of the set above:

| Feature | What it does |
| :--- | :--- |
| **Scientific Simple Calculator** | The suggestion-row calculator now evaluates `sqrt`, `sin`, `log`, powers, factorials, percentages, constants, and DEG/RAD — not just four operators. |
| **Readable equation rendering** | Token-aware display pass that spaces operators and `=`: results read `16 + 12 = 28` and `sqrt(2) = 1.414`. |
| **Text Shortcuts bulk import & regex triggers** | Paste/export whole shortcut sets via a plain-text `=== trigger ===` format, plus `regex:` and `!immediate` rules. |
| **Unified feature sheet** | One bottom-sheet builder (`GboardPatchesSheet`) behind every feature dialog, so dialogs, drag handles, switches, and actions match the main settings screen. |
| **Backup & search fixes** | Restore merge preserves case-sensitive shortcut keys; the packaged settings search index is regenerated against the current feature tree. |
| **SamBoard identity** | Renamed bundle, app display name, spell-checker label, launcher icon, and default package ID (`dev.drnx64.com.google.android.inputmethod.latin`); English-only patch descriptions and settings copy. |
| **Smart Suggestions** | On-chip suggestions above the suggestion strip: expand relative dates and weekdays (`tomorrow`, `next Monday`, `15:30`), convert units and temperature (`5 km` → `3.11 mi`, `100 c` → `212 °F`), tidy typed contacts (strip URL tracking params, lowercase emails, compact phone numbers), plus a full snippet engine: type a trigger word to insert a saved body with `{date}`, `{time}`, `{clipboard}`, `{app}`, `{typed}`, or custom `{name}` variables — every detector has its own toggle and runs on-device only. |

---

## Preview

### v4.22.0 - Autofill Toolbar Key, Full-Bottom Cursor Veil & Translate Cursor Fix

<table>
  <tr>
    <td align="center" valign="top" width="33%">
      <img src="docs/assets/preview-autofill-toolbar.jpg" alt="Autofill Toolbar Button" width="260"/><br/>
      <sub><b>Autofill Key on Toolbar</b>: One-tap access to saved passwords and passkeys (Bitwarden, Google, Samsung Pass) even when system autofill does not pop up automatically (off by default in Patch settings)</sub>
    </td>
    <td align="center" valign="top" width="33%">
      <img src="docs/assets/preview-spacebar-cursor-veil.jpg" alt="Full-Bottom Cursor Control Veil" width="260"/><br/>
      <sub><b>Full-Bottom Cursor Veil</b>: The spacebar cursor dimming veil now extends smoothly all the way down under the system navigation buttons</sub>
    </td>
    <td align="center" valign="top" width="33%">
      <img src="docs/assets/preview-spacebar-translate-cursor.jpg" alt="Translate Input Cursor Control" width="260"/><br/>
      <sub><b>Translate Input Cursor</b>: Sliding on the spacebar inside Gboard's Translate bar moves the cursor accurately inside the translation box without dimming the screen</sub>
    </td>
  </tr>
</table>

### v4.20.0 — Keys Cafe-Style Visual Effects, Custom Sounds & Suggestion Studio

<p align="center">
  <img src="docs/assets/preview-key-effects-en.gif" alt="Keys Cafe-style Key Press Visual Effects" width="380"/>
</p>

<table>
  <tr>
    <td align="center" valign="top" width="25%">
      <img src="docs/assets/preview-key-effects-studio-keyboard.jpg" alt="Effects Studio — Keyboard Underlay" width="210"/><br/>
      <sub><b>Effects Studio · Keyboard</b> — 8 live-animated underlay effects + independent palette</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/assets/preview-key-effects-studio-keycolor.jpg" alt="Effects Studio — Key Color" width="210"/><br/>
      <sub><b>Effects Studio · Key Color</b> — 6 keycap effects behind crisp letters + own palette</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/assets/preview-custom-sounds.jpg" alt="Custom Key Sounds" width="210"/><br/>
      <sub><b>Custom Key Sounds</b> — .zip pack import, volume slider &amp; stock sound auto-mute</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/assets/preview-smooth-suggestions-studio.jpg" alt="Smooth Suggestion Animations Studio" width="210"/><br/>
      <sub><b>Suggestion Animations</b> — 6 selectable Keys Cafe-style animations with live preview</sub>
    </td>
  </tr>
</table>

### Text Shortcuts, Clipboard Backspace & Full Backup (Light / Dark)

<table>
  <tr>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-text-shortcuts-dark.jpg" alt="Text Shortcuts Dark" width="205"/>
      <img src="docs/assets/preview-text-shortcuts-light.jpg" alt="Text Shortcuts Light" width="205"/><br/>
      <sub><b>Text Shortcuts</b> — Samsung-style case-sensitive shortcut list (Dark &amp; Light)</sub>
    </td>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-text-shortcuts-add-dark.jpg" alt="Add Text Shortcut Dark" width="205"/>
      <img src="docs/assets/preview-text-shortcuts-add-light.jpg" alt="Add Text Shortcut Light" width="205"/><br/>
      <sub><b>Add Text Shortcut</b> — instant shortcut creation dialog (Dark &amp; Light)</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-clipboard-backspace-dark.jpg" alt="Clipboard Backspace Dark" width="205"/>
      <img src="docs/assets/preview-clipboard-backspace-light.jpg" alt="Clipboard Backspace Light" width="205"/><br/>
      <sub><b>Clipboard Backspace</b> — adaptive floating Backspace button with hold-to-repeat</sub>
    </td>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-backup-result-dark.jpg" alt="Full Backup Result Dark" width="205"/>
      <img src="docs/assets/preview-backup-result-light.jpg" alt="Full Backup Result Light" width="205"/><br/>
      <sub><b>Full Backup &amp; Restore</b> — Patches settings, sound packs, shortcuts, dictionary &amp; pinned clipboard</sub>
    </td>
  </tr>
</table>

### AMOLED Black, Clear Clipboard & Adaptive Toolbar Round Chips

<table>
  <tr>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-amoled-black.jpg" alt="AMOLED Black Theme" width="420"/><br/>
      <sub><b>AMOLED Black Theme</b> — pure <code>#000000</code> background extending seamlessly to the bottom navigation bar + charcoal keys &amp; Material You accents</sub>
    </td>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-clipboard-clear-all.jpg" alt="One-Tap Clear Clipboard Button" width="420"/><br/>
      <sub><b>Clear Unpinned Clipboard Button</b> — native trash icon in the Clipboard header deletes all unpinned items in one tap while keeping pinned items</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-material-you-dark.jpg" alt="Material You Dark" width="420"/><br/>
      <sub><b>Material You Dark</b> — dynamic toolbar chips + fixed ⊞ &amp; mic</sub>
    </td>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-material-you-light.jpg" alt="Material You Light" width="420"/><br/>
      <sub><b>Material You Light</b> — dynamic pastel chips + white ⊞ &amp; mic</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-system-dark.jpg" alt="System Dark" width="420"/><br/>
      <sub><b>System Dark</b> — neutral dark chips matching the mic button</sub>
    </td>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-system-light.jpg" alt="System Light" width="420"/><br/>
      <sub><b>System Light</b> — crisp white chips matching the mic button</sub>
    </td>
  </tr>
</table>

### Samsung Clipboard vs. Stock Gboard

<table>
  <tr>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-clipboard-samsung.jpg" alt="Samsung Clipboard" width="420"/><br/>
      <sub><b>Samsung Clipboard</b> — keeps the same copied text as one clean whole block</sub>
    </td>
    <td align="center" valign="top" width="50%">
      <img src="docs/assets/preview-clipboard-google.jpg" alt="Stock Gboard Clipboard" width="420"/><br/>
      <sub><b>Stock Gboard</b> — splits one copied text into 4 separate cards (full text, date, number, location)</sub>
    </td>
  </tr>
</table>

---

## SamBoard vs. Stock Gboard

| Capability | **SamBoard** | Stock Gboard |
| :--- | :---: | :---: |
| **Keys Cafe-Style Visual Effects (8 Underlay + 6 Key Color + HSV Picker)** |  |  |
| **Custom Key Press Sounds (.zip Packs, Volume, Auto-Mute, Backup)** |  |  |
| **6 Suggestion Strip Animation Styles with Live Visual Studio** |  |  |
| **Samsung Spacebar Swipe (3 modes) + 2D Cursor + Cursor Control Veil** |  |  |
| **Case-Sensitive Text Shortcuts (Suggestion Pill + Space Auto-Expand)** |  |  |
| **Scientific Calculator in the Suggestion Row** |  |  |
| **WhatsApp Enter Key (Newline instead of Send)** |  |  |
| **AMOLED Pure `#000000` Theme (incl. Nav Bar & Material You accents)** |  |  |
| **Samsung Clipboard (Whole-Block + Clear Unpinned + Floating Backspace)** |  |  |
| **Disable Rambler Microphone Start/Stop Beep** |  |  |
| **Disable Long-Press Enter → One-Handed Mode** |  |  |
| **Adaptive Toolbar Round Chips + `⊞` Circle** |  |  |
| **Top 20 World Languages + Live Animated What's New Sheet** |  |  |
| **Disable Play Store Updates Patch & APKM-First Auto-Selection** |  |  |
| **Curated Power Features (AI, Frosted Glass, Custom Themes, etc.)** |  *(33 curated)* |  |

---

## Active Patch Catalog (43 patches)

**43 patches** — the GboardSamsung feature set plus SamBoard's additions. Categories below:

<details>
<summary><b> Samsung One UI &amp; Keys Cafe Experience (10 patches)</b></summary>

- **Key Press Visual Effects** — Inspired by Samsung Keys Cafe: 8 underlay effects rendered beneath the key grid & suggestion strip + 6 keycap color effects behind crisp letters, with independent 4-color palettes, visual HSV color picker, and live-animated studio previews.
- **Custom Key Press Sounds** — Inspired by Samsung Keys Cafe: `.zip` sound pack import (key, backspace, function roles), dedicated volume slider, automatic muting of stock Gboard keypress sound, and full Backup & Restore support.
- **Smooth Suggestion Animations** — 6 selectable Keys Cafe-style animations (Soft wave, Bounce, Shrink pop, Zoom pop, Wobble, Slide wave) with a live visual studio for predicted words in the top bar.
- **Samsung Spacebar Gestures** — Swipe spacebar to switch languages in 3 selectable modes, long-press for **2D cursor control** with the **Samsung-style «Cursor control» dimmed veil** (auto-matching active keyboard layout across 20 locales), and optional `< Language >` chevrons.
- **Simple Calculator** — Scrollable equation plus answer in the suggestion row, with **scientific functions** (`sqrt`, `sin`, `log`, …) and readable spacing in results (`16 + 12 = 28`).
- **Text Shortcuts** — Samsung Keyboard-style case-sensitive Text Shortcuts with top-bar suggestion pill, optional Space auto-replace, bulk import, `regex:` triggers, and quick-access toolbar tile.
- **WhatsApp Enter Key** — Shows the newline Enter key instead of the Send button in WhatsApp chats without affecting Search in other apps.
- **Toolbar Round Chips** — Adaptive circular backgrounds for 3–8 toolbar icons (Dynamic Material You & standard themes) + separate toggle for the `⊞` menu button (synced with Clipboard trash button).
- **Custom App Icon** — Adaptive Light/Dark SamBoard launcher icon fitted inside One UI's squircle safe zone.
- **Disable Play Store updates** — Optional patch (`default: off`) setting max `versionCode` (`2147483647`) to block Play Store updates.

</details>

<details>
<summary><b> Themes, Appearance &amp; Layout (13 patches)</b></summary>

- **Access Points menu style** — Switch between new and legacy Access Points menu styles.
- **Change emoji size** — Adjust emoji size on the keyboard.
- **Custom Emoji Font** — Import a TTF/OTF/TTC emoji font (up to 64 MB, stored on-device only) and render it in the Gboard emoji picker instead of the phone's system emoji font.
- **Custom Theme** — Import custom ZIP themes and themes from the Rboard repository.
- **Emojis, stickers &amp; GIFs Tab Order** — Reorder bottom tabs with drag-and-drop.
- **Enable split keyboard** — Enable split keyboard layout.
- **Frosted Glass** — Live background blur, custom-theme opacity, seamless nav bar, and **AMOLED black theme** (`#000000` background extending to the bottom navigation bar + `#141414` keys preserving Material You accents in Dark Mode).
- **Key Shape Selection** — Enable Key shape options (including rounded/rectangular keys) in Theme details.
- **Keypress Vibration Intensity Control** — Control vibration intensity instead of duration.
- **Rounded Keyboard Panel** — Customize rounded corners and radii of the keyboard panel.
- **Settings Homepage Override** — Switch between new and legacy Gboard settings pages.
- **Top Toolbar Item Count** — Customize the number of top toolbar Access Points (3–8).
- **Swipe Down to Dismiss Keyboard** — Swipe down from suggestions or toolbar to close the keyboard.

</details>

<details>
<summary><b> Typing, Editing &amp; Keyboard Tools (9 patches)</b></summary>

- **Clipboard Custom Character Limit** — Customize max character count per clipboard item.
- **Clipboard Enhancements** — Includes **Samsung Clipboard** (whole-block copy mode without entity splitting), **Clear unpinned clipboard button** (synced with toolbar chip style), **floating Samsung Clipboard Backspace**, plus extended retention time, item limit, preview lines, and timestamps.
- **Close Proactive Suggestions** — Show a dismiss button in proactive suggestions.
- **Custom Symbols** — Dedicated custom symbols tab via long-press comma.
- **Floating Web Search** — Open a floating web page directly from Gboard.
- **Long-Press Editing Shortcuts** — Long-press Select All, Undo, Copy, Cut, Paste, Redo shortcuts, plus **Disable long-press Enter one-handed mode**.
- **Quick Insert** — Enable the Quick Insert panel and toolbar access point.
- **Simple Calculator** — Evaluate typed math expressions directly in the suggestion strip.
- **Toolbar Editing Buttons** — Add Select All, Copy, Cut, and Paste actions to the toolbar menu.

</details>

<details>
<summary><b> Language, AI, Suggestions &amp; Voice (8 patches)</b></summary>

- **AI Writing Tools** — Enable AI writing tools across all languages.
- **Advanced Voice Typing** — Enable Advanced Voice Typing with auto-punctuation and **Disable Rambler microphone beep** (silences the Rambler voice start/stop beep regardless of volume).
- **Dictionaries &amp; Predictions** — Choose resource versions (including Pixel Delight catalogs) and inspect loaded models.
- **Enable Inline Autofill Suggestions** — Enable inline autofill suggestions.
- **Grammar Checker** — Enable Text correction → Grammar check.
- **Inline Suggestions** — Enable Text correction → Smart Compose.
- **Smart Suggestions** — Chips above the suggestion strip for date/time expansion, unit and temperature conversion, URL/email/phone tidy-up, trigger-word snippets with variables, text transforms on the selection, timezone and date math, and a privacy-first OTP code chip; per-detector toggles, on-device only.
- **`Use Bluetooth Microphone`** — Enable Voice typing → Use Bluetooth microphone.

</details>

<details>
<summary><b> Packaging, Security &amp; Utilities (5 patches)</b></summary>

- **Add Gboard Signature Bypass** — Bypass Gboard signature whitelist checks.
- **Backup &amp; Restore** — Export/restore Patches settings, imported custom sound packs, Text Shortcuts, personal dictionary, pinned clipboard, and stock Gboard settings.
- **Developer options** — Unlock localized Developer options and Flag Editor.
- **Incognito Mode Toggle** — Toolbar Incognito toggle with clipboard privacy controls.
- **Package Rename** — Custom Android package name (default: `dev.drnx64.com.google.android.inputmethod.latin`).

</details>

<details>
<summary><b> Excluded Upstream Patches (13 removed from upstream)</b></summary>

To keep the project focused, clean, and free of unused dependencies or conflicting gestures, the following 13 upstream patches from `jasonwu1994/Gboard-patches` are intentionally **not included**:

1. `Enable OCR / Scan Text`
2. `Enable accessibility layout`
3. `Enable cursor trackpad mode` *(replaced by Samsung Spacebar Gestures)*
4. `English QWERTY Up-Flick Uppercase`
5. `FTP Server`
6. `G Logo on Spacebar`
7. `Latin Globe Key Ignore Interval`
8. `Shift + Backspace Forward Delete`
9. `Swipeable Custom Top Row`
10. `Web Clipboard`
11. `Zhuyin Bottom Row Key Sizes` *(Taiwan-specific)*
12. `Zhuyin Quick Traditional/Simplified Toggle` *(Taiwan-specific)*
13. `Zhuyin Slide Input` *(Taiwan-specific)*

</details>

---

## Versioning

Versions are produced automatically by `semantic-release` from conventional commits pushed to `main`:

- **`feat:`** bumps the minor version; **`fix:`**, **`bump:`**, and **`perf:`** bump the patch version (`4.23.0` → `4.23.1` → `4.24.0`).
- Every release ships generated changelog notes, a git tag, and a published `.mpp` — no manual release steps.
- The **target Gboard version** (`18.8.3`) is tracked separately from the bundle version and appears in the badge above.

---

## Build & Verification

```bash
./gradlew :patches:test :extensions:extension:testDebugUnitTest :extensions:calculator:testDebugUnitTest
./gradlew :patches:buildAndroid
```

Building requires Morphe GitHub Packages credentials — see `AGENTS.md` for the exact setup.

---

## Credits

SamBoard is maintained by **Shinn** ([@drnx64](https://github.com/drnx64)). Bugs, patch requests, and build issues belong in [SamBoard issues](https://github.com/drnx64/SamBoard/issues).

This project would not exist without the people who built the layers below it:

- [jasonwu1994/Gboard-patches](https://github.com/jasonwu1994/Gboard-patches) — original Morphe patch suite by Jason Wu.
- [vortexnode/GboardSamsung](https://github.com/vortexnode/GboardSamsung) — Samsung One UI adaptation, Keys Cafe-style effects, and most runtime features.

## Provenance & License

- **Lineage:** [jasonwu1994/Gboard-patches](https://github.com/jasonwu1994/Gboard-patches) → [vortexnode/GboardSamsung](https://github.com/vortexnode/GboardSamsung) → **SamBoard**.
- **Original author:** Jason Wu (`jasonwu1994`).
- **Upstream adapter:** [vortexnode](https://github.com/vortexnode).
- **Fork maintainer:** Shinn (`@drnx64`).
- **License:** [GNU General Public License v3.0](LICENSE) (see also [NOTICE](NOTICE)).
