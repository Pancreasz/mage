# UI Rework Phase 1: FlatLaf "Midnight Slate" Look

- **Date:** 2026-12-11
- **Branch:** `ui-rework` (fork: Pancreasz/mage)
- **Status:** Design approved, ready for implementation plan
- **Module:** `Mage.Client` only

## 1. Goal and scope

Give the whole XMage client one modern, consistent dark look ("Midnight Slate")
by replacing the Nimbus look-and-feel with FlatLaf, removing the old
selectable themes, and dimming background images under a slate overlay.

### In scope

- Swap Nimbus for FlatLaf Dark with a custom slate palette.
- Reduce `ThemeType` to a single theme.
- Delete the unused theme image folders.
- Dim every background image (default, random, user-selected) with a slate overlay.
- Fix hardcoded colors **only where they visibly break** on the dark theme,
  found via the visual checklist in section 7.

### Out of scope (later phases or never)

- Layout changes to any screen or dialog.
- Redrawing custom game widgets (phase/skip buttons, player panels, stack/hand
  areas) beyond recoloring through existing `ThemeType` fields. That belongs to
  the later in-game phase.
- Card rendering (`org.mage.card.arcane.*Renderer`, `CardPanelRenderModeImage`):
  cards must look exactly as they do today.
- Dark/light variants or keeping old themes selectable.
- A Preferences setting for overlay strength.
- Removing dead Nimbus-era code that is not in the way (e.g. the unused
  `MageSynthStyleFactory`).
- Any server, protocol or version change. The client must stay compatible
  with stock servers of the same version.

### Constraints

- **Java 8.** The project builds with `java.version=8`, and the release ships
  a Java 1.8 runtime. All code and dependencies must run on Java 8.
- **No copyrighted third-party images in the repo.** The fork is public.
  The default background stays XMage's own image. Personal images (e.g. the
  owner's WWE meme) are set locally via Preferences and never committed.
- **NetBeans GUI-builder code.** Avoid editing generated sections of
  `.java` files that have a matching `.form` file. Where unavoidable, edit the
  `.form` file consistently with the generated code.

## 2. Visual specification

Palette ("Midnight Slate", from the approved mockup):

| Role | Color |
|---|---|
| Window / base background | `#1b1e23` |
| Panels, toolbars, tables | `#22262c` |
| Raised elements (buttons, inputs, tabs) | `#2c313a` |
| Borders and separators | `#363c46` |
| Primary text | `#e6e9ee` |
| Muted / secondary text | `#8b93a1` |
| Accent (primary buttons, selection, focus) | `#4c8dff` |
| Text on accent | `#ffffff` |
| Positive highlight (e.g. life total) | `#6fdc8c` |
| Background overlay color | `#14171c` at 75% opacity |

The feel is flat: no gradients or gloss on controls, small rounded corners
(FlatLaf defaults), and the accent used sparingly for primary actions and selection.

## 3. Components

### 3.1 FlatLaf dependency

- Add to `Mage.Client/pom.xml`:
  `com.formdev:flatlaf:3.8` (Apache-2.0).
- Verified: FlatLaf 3.8 base classes are class-file major version 52 (Java 8).
- The client release packaging must include the jar in `mage-client/lib`.
  Check this in the built distribution, not only in the IDE.

### 3.2 Look-and-feel switch

File: `Mage.Client/src/main/java/mage/client/util/gui/GuiDisplayUtil.java`,
method `refreshThemeSettings()`.

- Replace `UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel")`
  and the `nimbus*` / `control` / `info` / `text` `UIManager.put` calls with
  `MidnightSlateLaf.setup()` (3.3).
- Keep the existing logic after it that re-renders all open frames and
  hidden or shared components.
- Keep the debug "print full LaF params" block as it is.

### 3.3 Look-and-feel class and palette properties file

New class: `Mage.Client/src/main/java/mage/client/themes/MidnightSlateLaf.java`

- `public class MidnightSlateLaf extends FlatDarkLaf`
- `public static final String NAME = "Midnight Slate";` returned by `getName()`
- `public static boolean setup()` delegating to `FlatLaf.setup(new MidnightSlateLaf())`

New file: `Mage.Client/src/main/resources/mage/client/themes/MidnightSlateLaf.properties`

- FlatLaf automatically loads a `.properties` file that has the same name and
  package as the look-and-feel class, on top of its parent's (`FlatDarkLaf`)
  properties. No registration code is needed.
- Holds the section 2 palette as FlatLaf properties (base colors, accent,
  component overrides such as `Panel.background`, `Table.background`,
  `Button.background`, `Component.focusColor`, `TabbedPane.*`, tooltip colors).
- Colors live in this file, not in Java code.

### 3.4 `ThemeType` reduced to one theme

File: `Mage.Client/src/main/java/mage/client/themes/ThemeType.java`.

- Delete constants `GREY`, `SUNSET_VAPORWAVE`, `COFFEE`, `ISLAND`, `CARBON_FIBER`.
- Keep constant `DEFAULT`, set its display name to `"Midnight Slate"`, and keep
  `path = ""` so it continues to use the default resource images (skip buttons,
  phase icons, win/loss images, battle background).
- Retune the XMage-specific color fields for the slate palette:
  `mageToolbar`, `playerPanel_inactiveBackgroundColor`,
  `playerPanel_activeBackgroundColor`, `playerPanel_deadBackgroundColor`,
  `deckEditorToolbarBackgroundColor`, `textColor`.
- Keep `cardIconsFillColor`, `cardIconsStrokeColor`, `cardIconsTextColor` at their
  current `DEFAULT` values: those icons are drawn on the cards, and cards must
  look unchanged.
- Remove the Nimbus-only fields `nimbusBlueGrey`, `control`,
  `nimbusLightBackground`, `info`, `nimbusBase`, with their constructor parameters
  and getters. Verified on 2026-12-11: their only reader is
  `GuiDisplayUtil.refreshThemeSettings()`, which 3.2 rewrites.
- Add constant: background overlay alpha `0.75f` and overlay color `#14171c`,
  exposed through getters (used by 3.6).
- `valueByName` is unchanged. It already falls back to `DEFAULT`, so saved
  preferences naming old themes ("Coffee", "Grey", ...) load the new look.
- The Preferences theme dropdown (`PreferencesDialog.cbTheme`) stays and simply
  lists one entry. It is not hidden, to avoid editing GUI-builder code.

### 3.5 Theme image cleanup

- Delete the image folders that only the removed themes used, under
  `Mage.Client/src/main/resources/background/` and any other resource
  folder keyed by the removed themes' `path` values (`grey-theme/`,
  `16bit-theme/`, `coffee-theme/`, `island-theme/`, `carbon_fiber-theme/`, and
  so on). Before deleting, grep for each folder name to confirm no remaining
  code references it.
- Keep the default images (`background/background.png`,
  `background/battle-background.png`, and the default skip/phase/win-loss images).

### 3.6 Background dimming

New class: `Mage.Client/src/main/java/mage/client/themes/BackgroundDimmer.java`.

- `public static BufferedImage dim(BufferedImage source, Color overlay, float alpha)`:
  - returns `null` if `source` is `null`
  - otherwise returns a new image of the same width and height: `source` drawn,
    then a full-size rectangle of `overlay` painted at `alpha`
  - never modifies `source`
- `public static BufferedImage dim(BufferedImage source)`: convenience overload
  that uses the current theme's overlay color and alpha
  (`PreferencesDialog.getCurrentTheme()`). Unit tests use the explicit overload,
  so they don't load the Preferences dialog.

Call sites in `Mage.Client/src/main/java/org/mage/plugins/theme/ThemePluginImpl.java`:

- `applyInGame(...)`: dim the final `backgroundImage` (whichever of
  default, random or selected was loaded) once, before creating the `ImagePanel`.
- `createImagePanelInstance()`: dim `background` once after it is loaded
  (default, custom or fallback), before it is cached in the field.
- `updateTable(...)`: replace the `new Color(255, 255, 255, 50)` viewport tint
  with a translucent slate (overlay color at low alpha) so the lobby table list
  doesn't look washed out.

Dimming runs once per load, never per paint.

### 3.7 Nimbus-specific components

- `MageJDesktop`: its override is guarded by a `"Nimbus"` check and will not run
  under FlatLaf. If the desktop background does not pick up the slate base
  color, set it from `UIManager` in `updateUI()`. No other change.
- `MageSynthStyleFactory` / `TranslucentSynthSytle`: unused, so left untouched.

### 3.8 Hardcoded color fixes

About 480 hardcoded colors exist in `Mage.Client`. They are triaged as:

- **Do not touch:** card renderers (`org.mage.card.arcane.*`,
  `CardPanelRenderModeImage`, `ImageManagerImpl` card image drawing).
- **Covered by 3.4:** `ThemeType` definitions.
- **Fix on evidence:** the remaining UI components. Change a color only when the
  section 7 checklist shows it visibly broken on the dark theme (dark-on-dark
  text, white or light boxes, light-grey borders, bright tints). Replace it with
  the matching `UIManager` color (e.g. `UIManager.getColor("Panel.background")`,
  `"Label.foreground"`, `"Component.borderColor"`) or a `ThemeType` getter.
  No grep-and-replace sweep.

## 4. Data flow

1. Client startup → `PreferencesDialog.getCurrentTheme()` → `ThemeType.valueByName(saved)`
   → `DEFAULT` (Midnight Slate).
2. `GuiDisplayUtil.refreshThemeSettings()` → `MidnightSlateLaf.setup()` (FlatLaf Dark +
   `MidnightSlateLaf.properties`) → all Swing components pick up the palette.
3. XMage custom components read `ThemeType` getters (player panels, toolbar,
   card icons) exactly as today, now with slate values.
4. Lobby/editor background and battlefield background images load through
   `ThemePluginImpl` → `BackgroundDimmer.dim(...)` → `ImagePanel`.

## 5. Error handling

| Failure | Behavior |
|---|---|
| FlatLaf setup fails (`setup()` returns false or throws, e.g. missing jar) | Log the error and fall back to stock Nimbus (default Nimbus colors) so the client still opens styled. |
| Key missing from `MidnightSlateLaf.properties` | FlatLaf Dark default is used for that key; no crash. |
| Custom background image missing or unreadable | Existing fallback to the default image (`ThemePluginImpl.applyInGame`, `createImagePanelInstance`). |
| `BackgroundDimmer.dim(null)` | Returns `null`, so existing fallbacks still run. |
| Saved preference names a removed theme | `valueByName` → `DEFAULT`. |

## 6. Compatibility

- Network protocol, server and `MageVersion` are untouched. The reworked client
  connects to stock servers of the same version, and stock clients connect to
  servers run by the owner.
- Friends who want the new look need the owner's client build. The server
  doesn't care which client look is used.

## 7. Testing

### Unit tests (JUnit, `Mage.Client/src/test/java`)

- `BackgroundDimmerTest`:
  - output has the same width and height as the input
  - an all-white input pixel becomes, per RGB channel, within ±2 of
    `255·(1−α) + overlayChannel·α` (about `(79, 81, 85)` for the real values)
  - `dim(null)` returns `null`
  - the input image is not modified
- `ThemeTypeTest`: `valueByName("Coffee")` and `valueByName("nonsense")` return `DEFAULT`.
- `MidnightSlateLafTest`: the properties file is actually loaded
  (`Panel.background` is `#1b1e23` and `Component.focusColor` is `#4c8dff`).

### Java 8 runtime check

Run the built client with the bundled Java 1.8 runtime
(`D:\mtg_xmage\mage-full_1.4.63-dev_2026-11-17_18-06\java\jre1.8.0_201\bin\java`)
and confirm it starts and reaches the lobby without `UnsupportedClassVersionError`
or `NoSuchMethodError`.

### Visual checklist

Take before (stock) and after screenshots of each screen. A screen passes when
there is no dark-on-dark text, no white or light boxes, no glossy Nimbus
controls, and card rendering looks the same as before.

1. Connect dialog; lobby / tables list; New Table dialog
2. Preferences: every tab
3. Deck editor (card selector, deck area, toolbar); collection viewer
4. Game vs AI on a local server: dimmed battlefield background, hand, stack,
   player panels (active / inactive / dead), chat and game log, phase and skip
   buttons, popups (choices, targets, mulligan), game-end dialog
5. Booster draft vs AI bots
6. Menus, tooltips, scrollbars, right-click popups throughout
7. Battlefield and lobby with a custom image set in Preferences (overlay applied)

## 8. Practical notes

- Build with a JDK 17 (the version CI uses), not the machine's default JDK 23:
  the project's JaCoCo 0.8.11 agent officially supports only up to Java 21.
- FlatLaf's `@accentColor` defaults to the Windows system accent color, so the
  properties file must set it explicitly to `#4c8dff`.

- The first full Maven build of the project takes 10+ minutes because of the
  card set modules. After that, rebuild only `Mage.Client`.
- In-game checks (checklist item 4) need a local `Mage.Server` running.
