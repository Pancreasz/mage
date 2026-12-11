# FlatLaf "Midnight Slate" Look Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the XMage client's Nimbus look and its 6 themes with one FlatLaf-based dark "Midnight Slate" look, with background images dimmed under a slate overlay.

**Architecture:** A `MidnightSlateLaf` subclass of `FlatDarkLaf` carries the palette in a same-named `.properties` file. `GuiDisplayUtil.refreshThemeSettings()` installs it, falling back to Nimbus on failure. `ThemeType` shrinks to a single `DEFAULT` theme with slate colors for XMage's custom-painted parts. A small `BackgroundDimmer` darkens every background image once, at load time, in `ThemePluginImpl`. Hardcoded colors are fixed only where a visual checklist shows them broken.

**Tech Stack:** Java 8 target (`--release 8`), Swing, FlatLaf 3.8, Maven 3.9, JUnit 4 API on the JUnit 5 platform (as the existing client tests use), Temurin JDK 17 for building.

**Spec:** `docs/superpowers/specs/2026-12-11-flatlaf-midnight-slate-design.md`

## Global Constraints

- All code and dependencies must run on **Java 8** (`java.version=8`, `java.release=8` in the root `pom.xml`). No Java 9+ APIs (`List.of`, `var`, `String.isBlank`, ...).
- FlatLaf dependency: **`com.formdev:flatlaf:3.8`** exactly.
- Build with **Temurin JDK 17** via `D:\xmage_rework\tools\xm-env.ps1` (Task 1), never the machine default JDK 23.
- Only `Mage.Client` changes. No changes to the server, network protocol or `MageVersion`.
- **Do not touch card renderers:** `org.mage.card.arcane.*Renderer*`, `CardPanelRenderModeImage`, and the card image drawing in `ImageManagerImpl`.
- Do not edit generated GUI-builder code (sections between `//GEN-BEGIN` and `//GEN-END` in `.java` files that have a `.form` file).
- **No copyrighted third-party images in the repo.** Personal background images are set via Preferences only.
- **Never run `git commit`.** The repo owner commits. Each task ends by staging its files and handing off with a suggested commit message.
- Work on branch `ui-rework` in `D:\xmage_rework\mage`. Build/run output lives outside the repo in `D:\xmage_rework\run\` and `D:\xmage_rework\tools\`.
- Palette: background `#1b1e23`, panels `#22262c`, raised `#2c313a`, borders `#363c46`, text `#e6e9ee`, muted text `#8b93a1`, accent `#4c8dff`, overlay `#14171c` at `0.75`.

## File Map

| File | Status | Responsibility |
|---|---|---|
| `Mage.Client/pom.xml` | modify | add FlatLaf dependency |
| `Mage.Client/src/main/java/mage/client/themes/MidnightSlateLaf.java` | create | the look-and-feel class |
| `Mage.Client/src/main/resources/mage/client/themes/MidnightSlateLaf.properties` | create | the palette |
| `Mage.Client/src/main/java/mage/client/util/gui/GuiDisplayUtil.java` | modify | install the LaF, Nimbus fallback |
| `Mage.Client/src/main/java/mage/client/themes/ThemeType.java` | modify | one theme, slate colors, overlay settings |
| `Mage.Client/src/main/resources/{background,buttons,phases,winloss}/*-theme/` | delete | old theme images |
| `Mage.Client/src/main/java/mage/client/themes/BackgroundDimmer.java` | create | image dimming |
| `Mage.Client/src/main/java/org/mage/plugins/theme/ThemePluginImpl.java` | modify | dim backgrounds, slate viewport tint |
| `Mage.Client/src/test/java/mage/client/themes/*Test.java` | create | unit tests |
| Misc. UI component files | modify (Task 7) | hardcoded color fixes found by the checklist |

---

### Task 1: Toolchain and baseline build

No repo changes. Produces a working build environment, a stock client+server build to compare against, and "before" screenshots.

**Files (all outside the repo):**
- Create: `D:\xmage_rework\tools\xm-env.ps1`
- Create: `D:\xmage_rework\tools\rebuild-client.ps1`
- Create: `D:\xmage_rework\tools\screenshot.ps1`
- Create: `D:\xmage_rework\run\baseline\client\`, `D:\xmage_rework\run\baseline\server\`

**Interfaces:**
- Produces: `. D:\xmage_rework\tools\xm-env.ps1` (sets `JAVA_HOME` to JDK 17 and puts `mvn` on `PATH` for the current PowerShell session); `D:\xmage_rework\tools\rebuild-client.ps1` (rebuilds `Mage.Client` and refreshes `D:\xmage_rework\run\rework\client`); `D:\xmage_rework\tools\screenshot.ps1 -Name <name>` (saves `D:\xmage_rework\screens\<name>.png`). The project's own modules are installed in `~/.m2`, so later tasks can build `Mage.Client` alone.

- [ ] **Step 1: Install Temurin JDK 17 (portable zip, checksum-verified)**

```powershell
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$a = Invoke-RestMethod "https://api.adoptium.net/v3/assets/latest/17/hotspot?architecture=x64&image_type=jdk&os=windows&vendor=eclipse"
$pkg = ($a | Where-Object { $_.binary.package.name -like '*.zip' } | Select-Object -First 1).binary.package
$dl = "$env:TEMP\xm-jdk17"; New-Item -ItemType Directory -Force $dl | Out-Null
Invoke-WebRequest $pkg.link -OutFile "$dl\jdk.zip" -UseBasicParsing
$actual = (Get-FileHash "$dl\jdk.zip" -Algorithm SHA256).Hash.ToLower()
if ($actual -ne $pkg.checksum) { throw "JDK checksum mismatch: $actual vs $($pkg.checksum)" }
$dest = "$env:LOCALAPPDATA\Programs\temurin-17"
New-Item -ItemType Directory -Force $dest | Out-Null
Expand-Archive "$dl\jdk.zip" -DestinationPath $dest -Force
Get-ChildItem $dest -Directory | Select-Object -ExpandProperty FullName
```

Expected: checksum passes; prints one folder like `...\temurin-17\jdk-17.0.21.1+2`.

- [ ] **Step 2: Install Maven 3.9.16 (portable zip, checksum-verified)**

```powershell
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$v = "3.9.16"; $base = "https://repo1.maven.org/maven2/org/apache/maven/apache-maven/$v"
$dl = "$env:TEMP\xm-maven"; New-Item -ItemType Directory -Force $dl | Out-Null
Invoke-WebRequest "$base/apache-maven-$v-bin.zip" -OutFile "$dl\maven.zip" -UseBasicParsing
$expected = (Invoke-WebRequest "$base/apache-maven-$v-bin.zip.sha512" -UseBasicParsing).Content.Trim().Split(' ')[0].ToLower()
$actual = (Get-FileHash "$dl\maven.zip" -Algorithm SHA512).Hash.ToLower()
if ($actual -ne $expected) { throw "Maven checksum mismatch" }
$dest = "$env:LOCALAPPDATA\Programs\maven"
New-Item -ItemType Directory -Force $dest | Out-Null
Expand-Archive "$dl\maven.zip" -DestinationPath $dest -Force
Get-ChildItem $dest -Directory | Select-Object -ExpandProperty FullName
```

Expected: checksum passes; prints `...\maven\apache-maven-3.9.16`.

- [ ] **Step 3: Create the helper scripts**

`D:\xmage_rework\tools\xm-env.ps1`:

```powershell
# Dot-source me:  . D:\xmage_rework\tools\xm-env.ps1
# Points this PowerShell session at JDK 17 + Maven for building XMage (machine default JDK stays untouched).
$jdk = Get-ChildItem "$env:LOCALAPPDATA\Programs\temurin-17" -Directory | Select-Object -First 1
$mvn = Get-ChildItem "$env:LOCALAPPDATA\Programs\maven" -Directory | Select-Object -First 1
$env:JAVA_HOME = $jdk.FullName
$env:PATH = "$($jdk.FullName)\bin;$($mvn.FullName)\bin;$env:PATH"
$env:MAVEN_OPTS = "-Xmx4g"
```

`D:\xmage_rework\tools\rebuild-client.ps1`:

```powershell
# Rebuilds Mage.Client and refreshes D:\xmage_rework\run\rework\client (keeps its db/ and other runtime files).
$ErrorActionPreference = "Stop"
. D:\xmage_rework\tools\xm-env.ps1
Push-Location D:\xmage_rework\mage\Mage.Client
try {
    mvn -q -B package assembly:single -DskipTests
    if ($LASTEXITCODE -ne 0) { throw "Mage.Client build failed" }
    $dest = "D:\xmage_rework\run\rework\client"
    New-Item -ItemType Directory -Force $dest | Out-Null
    if (Test-Path "$dest\lib") { Remove-Item -Recurse -Force "$dest\lib" }
    Expand-Archive target\mage-client.zip -DestinationPath $dest -Force
    Write-Output "Client refreshed in $dest"
} finally { Pop-Location }
```

`D:\xmage_rework\tools\screenshot.ps1`:

```powershell
# Usage: D:\xmage_rework\tools\screenshot.ps1 -Name before-lobby
param([Parameter(Mandatory = $true)][string]$Name, [string]$Dir = "D:\xmage_rework\screens")
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
New-Item -ItemType Directory -Force $Dir | Out-Null
$b = [System.Windows.Forms.SystemInformation]::VirtualScreen
$bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.CopyFromScreen($b.Left, $b.Top, 0, 0, $bmp.Size)
$path = Join-Path $Dir "$Name.png"
$bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
$g.Dispose(); $bmp.Dispose()
Write-Output $path
```

- [ ] **Step 4: Verify the toolchain**

```powershell
. D:\xmage_rework\tools\xm-env.ps1; mvn -v
```

Expected: `Apache Maven 3.9.16` and `Java version: 17.0.x`.

- [ ] **Step 5: Full build of the stock code (one-time, 10+ minutes)**

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\mage; mvn -B clean install -DskipTests
```

Run it in the background. Expected: `BUILD SUCCESS` for every module. If it runs out of memory, raise `MAVEN_OPTS` in `xm-env.ps1` to `-Xmx6g` and rerun.

- [ ] **Step 6: Package and extract the baseline client and server**

```powershell
. D:\xmage_rework\tools\xm-env.ps1
Set-Location D:\xmage_rework\mage\Mage.Client; mvn -B package assembly:single -DskipTests
Set-Location D:\xmage_rework\mage\Mage.Server; mvn -B package assembly:single -DskipTests
New-Item -ItemType Directory -Force D:\xmage_rework\run\baseline\client, D:\xmage_rework\run\baseline\server | Out-Null
Expand-Archive D:\xmage_rework\mage\Mage.Client\target\mage-client.zip -DestinationPath D:\xmage_rework\run\baseline\client -Force
Expand-Archive D:\xmage_rework\mage\Mage.Server\target\mage-server.zip -DestinationPath D:\xmage_rework\run\baseline\server -Force
Get-ChildItem D:\xmage_rework\run\baseline\client, D:\xmage_rework\run\baseline\server | Select-Object FullName
```

Expected: each folder has `lib\` and start scripts; the server folder also has `plugins\` and `config\`.

- [ ] **Step 7: Run the baseline and take "before" screenshots (needs the user)**

Start the server (first start builds the card database, which takes a few minutes):

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\run\baseline\server; java -Xmx2000m -jar lib\mage-server-1.4.63.jar
```

Run it in the background, and wait until `mageserver.log` (or the console) shows `Started MAGE server - listening on 0.0.0.0:17171`. Then start the client:

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\run\baseline\client; java -Xmx2000m -jar lib\mage-client-1.4.63.jar
```

Ask the user to connect to `localhost:17171`. Then go through the spec's section 7 checklist screens (1–6) in the client. For each screen, ask the user to say when it's showing, and capture it with `D:\xmage_rework\tools\screenshot.ps1 -Name before-<screen>`. The user can also capture screenshots themselves with Win+Shift+S into `D:\xmage_rework\screens\`. Use these names: `before-connect`, `before-lobby`, `before-newtable`, `before-prefs-<tab>`, `before-deckeditor`, `before-collection`, `before-game`, `before-gameend`, `before-draft`, `before-menus`.

Expected: the stock client connects, plays a game vs AI, and screenshots exist in `D:\xmage_rework\screens\`.

Note: XMage stores client preferences in the Java Preferences store (Windows registry), so baseline and rework clients share settings. Leave the theme setting on the first entry.

- [ ] **Step 8: Hand off**

No repo files changed in this task. Report the toolchain versions and the screenshot list to the user.

---

### Task 2: FlatLaf dependency and the `MidnightSlateLaf` look-and-feel

**Files:**
- Modify: `Mage.Client/pom.xml` (the `<dependencies>` block, after the `jsoup` dependency)
- Create: `Mage.Client/src/main/java/mage/client/themes/MidnightSlateLaf.java`
- Create: `Mage.Client/src/main/resources/mage/client/themes/MidnightSlateLaf.properties`
- Test: `Mage.Client/src/test/java/mage/client/themes/MidnightSlateLafTest.java`

**Interfaces:**
- Consumes: the Task 1 toolchain (`xm-env.ps1`; project modules installed in `~/.m2`).
- Produces: `public class mage.client.themes.MidnightSlateLaf extends com.formdev.flatlaf.FlatDarkLaf` with `public static final String NAME = "Midnight Slate"`, `public static boolean setup()`, and `public String getName()`.

- [ ] **Step 1: Add the FlatLaf dependency**

In `Mage.Client/pom.xml`, find the `jsoup` dependency block:

```xml
        <dependency>
            <groupId>org.jsoup</groupId>
            <artifactId>jsoup</artifactId>
```

Read the full block around it first (it may contain more lines). Insert this as a new dependency directly after that block's closing `</dependency>`:

```xml
        <dependency>
            <!-- modern Swing look and feel (Midnight Slate theme), Java 8 compatible -->
            <groupId>com.formdev</groupId>
            <artifactId>flatlaf</artifactId>
            <version>3.8</version>
        </dependency>
```

- [ ] **Step 2: Write the failing test**

`Mage.Client/src/test/java/mage/client/themes/MidnightSlateLafTest.java`:

```java
package mage.client.themes;

import org.junit.Assert;
import org.junit.Test;

import javax.swing.UIDefaults;
import java.awt.Color;

/**
 * Checks that the Midnight Slate palette file is found and applied on top of FlatLaf Dark.
 */
public class MidnightSlateLafTest {

    @Test
    public void test_Name() {
        Assert.assertEquals("Midnight Slate", new MidnightSlateLaf().getName());
    }

    @Test
    public void test_PaletteFileIsLoaded() {
        UIDefaults defaults = new MidnightSlateLaf().getDefaults();
        // FlatDarkLaf's own background is #3c3f41, so this only passes if MidnightSlateLaf.properties was loaded
        Assert.assertEquals(new Color(0x1b1e23), defaults.getColor("Panel.background"));
        // must be our accent, not the Windows system accent color
        Assert.assertEquals(new Color(0x4c8dff), defaults.getColor("Component.focusColor"));
    }
}
```

- [ ] **Step 3: Run the test to verify it fails**

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\mage; mvn -B -pl Mage.Client test -Dtest=MidnightSlateLafTest -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: FAIL, with a compilation error `cannot find symbol ... class MidnightSlateLaf`.

- [ ] **Step 4: Create the look-and-feel class**

`Mage.Client/src/main/java/mage/client/themes/MidnightSlateLaf.java`:

```java
package mage.client.themes;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;

/**
 * XMage "Midnight Slate" look and feel: FlatLaf Dark with XMage's slate palette.
 * <p>
 * Colors are not set in code: FlatLaf automatically loads MidnightSlateLaf.properties
 * (same package, same name) on top of FlatDarkLaf.properties.
 */
public class MidnightSlateLaf extends FlatDarkLaf {

    public static final String NAME = "Midnight Slate";

    /**
     * Installs this look and feel.
     *
     * @return true on success, false if FlatLaf could not be applied (the error is logged by FlatLaf)
     */
    public static boolean setup() {
        return FlatLaf.setup(new MidnightSlateLaf());
    }

    @Override
    public String getName() {
        return NAME;
    }
}
```

- [ ] **Step 5: Run the test to verify the palette check still fails**

Same command as Step 3. Expected: `test_Name` passes; `test_PaletteFileIsLoaded` FAILS with `expected:<java.awt.Color[r=27,g=30,b=35]> but was:<...[r=60,g=63,b=65]>`, because the properties file doesn't exist yet.

- [ ] **Step 6: Create the palette file**

`Mage.Client/src/main/resources/mage/client/themes/MidnightSlateLaf.properties`:

```properties
# XMage "Midnight Slate" palette.
# FlatLaf loads this file automatically on top of FlatDarkLaf.properties because it has
# the same name and package as mage.client.themes.MidnightSlateLaf.
# Keys reference: FlatDarkLaf.properties / FlatLaf.properties inside the flatlaf jar.

#---- base colors ----
@background = #1b1e23
@foreground = #e6e9ee
@componentBackground = #22262c
@buttonBackground = #2c313a
@menuBackground = #22262c

#---- accent (set explicitly: FlatLaf would otherwise use the Windows accent color) ----
@accentColor = #4c8dff
@accentBaseColor = #4c8dff

#---- borders and separators ----
Component.borderColor = #363c46
Separator.foreground = #363c46
Table.gridColor = #363c46

#---- surfaces ----
Desktop.background = #1b1e23
ToolBar.background = #22262c
TableHeader.background = #22262c
ToolTip.background = #2c313a
ToolTip.foreground = #e6e9ee
```

- [ ] **Step 7: Run the test to verify it passes**

Same command as Step 3. Expected: `Tests run: 2, Failures: 0, Errors: 0` and `BUILD SUCCESS`.

- [ ] **Step 8: Stage and hand off**

```powershell
Set-Location D:\xmage_rework\mage
git add Mage.Client/pom.xml Mage.Client/src/main/java/mage/client/themes/MidnightSlateLaf.java Mage.Client/src/main/resources/mage/client/themes/MidnightSlateLaf.properties Mage.Client/src/test/java/mage/client/themes/MidnightSlateLafTest.java
git status -sb
```

Do not commit. Suggested message for the user: `ui: add FlatLaf and Midnight Slate look and feel`.

---

### Task 3: Install `MidnightSlateLaf` instead of Nimbus

**Files:**
- Modify: `Mage.Client/src/main/java/mage/client/util/gui/GuiDisplayUtil.java` (imports; `refreshThemeSettings()`, about lines 474–500)

**Interfaces:**
- Consumes: `MidnightSlateLaf.setup()` (Task 2).
- Produces: `GuiDisplayUtil.refreshThemeSettings()` no longer calls `ThemeType.getNimbusBlueGrey/getControl/getNimbusLightBackground/getInfo/getNimbusBase/getTextColor`. Task 4 depends on this when it removes the first five getters.

- [ ] **Step 1: Add the import**

In `GuiDisplayUtil.java`, after `import mage.client.table.PlayersChatPanel;` add:

```java
import mage.client.themes.MidnightSlateLaf;
```

- [ ] **Step 2: Replace the Nimbus setup**

Replace this exact block:

```java
    public static void refreshThemeSettings() {
        // apply Nimbus's look and fill
        // possible settings:
        // https://docs.oracle.com/en/java/javase/23/docs/api/java.desktop/javax/swing/plaf/nimbus/doc-files/properties.html

        // enable nimbus
        try {
            UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
        } catch (ClassNotFoundException
                 | InstantiationException
                 | IllegalAccessException
                 | UnsupportedLookAndFeelException e) {
            logger.error("Can't apply current theme: " + PreferencesDialog.getCurrentTheme() + " - " + e, e);
        }

        // enable new style from current theme
        //UIManager.put("desktop", new Color(0, 0, 0, 0));
        UIManager.put("nimbusBlueGrey", PreferencesDialog.getCurrentTheme().getNimbusBlueGrey()); // buttons, scrollbar background, disabled inputs
        UIManager.put("control", PreferencesDialog.getCurrentTheme().getControl()); // window bg
        UIManager.put("nimbusLightBackground", PreferencesDialog.getCurrentTheme().getNimbusLightBackground()); // inputs, table rows
        UIManager.put("info", PreferencesDialog.getCurrentTheme().getInfo()); // tooltips
        UIManager.put("nimbusBase", PreferencesDialog.getCurrentTheme().getNimbusBase()); // title bars, scrollbar foreground

	    UIManager.put("text", PreferencesDialog.getCurrentTheme().getTextColor()); // Default text color

        //UIManager.put("nimbusDisabledText", Color.green); // TODO: improve disabled color
        //UIManager.put("Table.rowHeight", GUISizeHelper.tableRowHeight);
```

(Note: the `UIManager.put("text", ...)` line starts with a tab in the original file. Match it exactly.)

with:

```java
    public static void refreshThemeSettings() {
        // apply XMage's FlatLaf based look and feel
        // colors: Mage.Client/src/main/resources/mage/client/themes/MidnightSlateLaf.properties
        boolean flatLafApplied;
        try {
            flatLafApplied = MidnightSlateLaf.setup();
        } catch (LinkageError | RuntimeException e) {
            // example: flatlaf jar missing from lib folder (NoClassDefFoundError)
            logger.error("Can't apply FlatLaf theme, fallback to Nimbus - " + e, e);
            flatLafApplied = false;
        }
        if (!flatLafApplied) {
            try {
                UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
            } catch (ClassNotFoundException
                     | InstantiationException
                     | IllegalAccessException
                     | UnsupportedLookAndFeelException e) {
                logger.error("Can't apply fallback Nimbus theme - " + e, e);
            }
        }

        //UIManager.put("Table.rowHeight", GUISizeHelper.tableRowHeight);
```

Leave everything after it (the debug block and the re-render loops) unchanged.

- [ ] **Step 3: Compile and rerun the existing theme test**

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\mage; mvn -B -pl Mage.Client test -Dtest=MidnightSlateLafTest -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, 2 tests pass.

- [ ] **Step 4: Smoke-run the client**

```powershell
D:\xmage_rework\tools\rebuild-client.ps1
Get-ChildItem D:\xmage_rework\run\rework\client\lib -Filter "flatlaf*.jar" | Select-Object -ExpandProperty Name
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\run\rework\client; java -Xmx2000m -jar lib\mage-client-1.4.63.jar
```

Run the client in the background. Expected: `flatlaf-3.8.jar` is listed; the client window opens with flat dark controls. Ask the user to confirm the look and that the Connect dialog works. Capture it with `D:\xmage_rework\tools\screenshot.ps1 -Name task3-connect`. In `D:\xmage_rework\run\rework\client\mageclient.log`, confirm there's no `Can't apply FlatLaf theme` error. Close the client.

- [ ] **Step 5: Stage and hand off**

```powershell
Set-Location D:\xmage_rework\mage; git add Mage.Client/src/main/java/mage/client/util/gui/GuiDisplayUtil.java; git status -sb
```

Do not commit. Suggested message: `ui: install Midnight Slate look and feel with Nimbus fallback`.

---

### Task 4: Reduce `ThemeType` to the single Midnight Slate theme

**Files:**
- Modify: `Mage.Client/src/main/java/mage/client/themes/ThemeType.java`
- Delete: 17 theme image folders under `Mage.Client/src/main/resources/` (Step 7)
- Test: `Mage.Client/src/test/java/mage/client/themes/ThemeTypeTest.java`

**Interfaces:**
- Consumes: Task 3 (nothing reads the Nimbus getters anymore).
- Produces: `ThemeType` has exactly one constant, `DEFAULT`, named `"Midnight Slate"`. New methods: `public Color getBackgroundOverlayColor()` (returns `#14171c`) and `public float getBackgroundOverlayAlpha()` (returns `0.75f`). Removed: `getNimbusBlueGrey()`, `getControl()`, `getNimbusLightBackground()`, `getInfo()`, `getNimbusBase()`. All other getters are unchanged.

- [ ] **Step 1: Write the failing test**

`Mage.Client/src/test/java/mage/client/themes/ThemeTypeTest.java`:

```java
package mage.client.themes;

import org.junit.Assert;
import org.junit.Test;

import java.awt.Color;

public class ThemeTypeTest {

    @Test
    public void test_OnlyMidnightSlateExists() {
        Assert.assertEquals(1, ThemeType.values().length);
        Assert.assertEquals("Midnight Slate", ThemeType.DEFAULT.getName());
    }

    @Test
    public void test_OldSavedThemeNamesFallBackToDefault() {
        // users upgrading from stock XMage may have any of the removed themes saved in preferences
        Assert.assertSame(ThemeType.DEFAULT, ThemeType.valueByName("Coffee"));
        Assert.assertSame(ThemeType.DEFAULT, ThemeType.valueByName("Grey"));
        Assert.assertSame(ThemeType.DEFAULT, ThemeType.valueByName("Default"));
        Assert.assertSame(ThemeType.DEFAULT, ThemeType.valueByName("nonsense"));
        Assert.assertSame(ThemeType.DEFAULT, ThemeType.valueByName(null));
    }

    @Test
    public void test_BackgroundOverlaySettings() {
        Assert.assertEquals(new Color(0x14171c), ThemeType.DEFAULT.getBackgroundOverlayColor());
        Assert.assertEquals(0.75f, ThemeType.DEFAULT.getBackgroundOverlayAlpha(), 0.0001f);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\mage; mvn -B -pl Mage.Client test -Dtest=ThemeTypeTest -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: FAIL, with compilation error `cannot find symbol ... getBackgroundOverlayColor()`.

- [ ] **Step 3: Replace the enum constants, fields and constructor**

In `ThemeType.java`, replace everything from the line `public enum ThemeType {` down to and including the closing `}` of the constructor (the `}` right after `this.textColor = textColor;`, about line 239) with:

```java
public enum ThemeType {
    DEFAULT("Midnight Slate",                  // name
            "",                                // path
            true,                              // hasBackground
            false,                             // hasLoginBackground
            true,                              // hasBattleBackground
            true,                              // hasSkipButtons
            true,                              // hasPhaseIcons
            true,                              // hasWinLossImages
            true,                              // shortcutsVisibleForSkipButtons
            new Color(0x22, 0x26, 0x2c),       // mageToolbar
            new Color(0x2c, 0x31, 0x3a, 220),  // playerPanel_inactiveBackgroundColor
            new Color(0x2f, 0x4a, 0x73, 230),  // playerPanel_activeBackgroundColor
            new Color(0x4a, 0x2a, 0x2a, 220),  // playerPanel_deadBackgroundColor
            new Color(0x22, 0x26, 0x2c, 200),  // deckEditorToolbarBackgroundColor
            new Color(169, 176, 190),          // cardIconsFillColor (unchanged: drawn on cards)
            Color.black,                       // cardIconsStrokeColor (unchanged: drawn on cards)
            new Color(51, 98, 140),            // cardIconsTextColor (unchanged: drawn on cards)
            new Color(0xe6, 0xe9, 0xee)        // textColor
    );

    // background images are dimmed under this overlay, see BackgroundDimmer
    private static final Color BACKGROUND_OVERLAY_COLOR = new Color(0x14, 0x17, 0x1c);
    private static final float BACKGROUND_OVERLAY_ALPHA = 0.75f;

    private final String name;
    private final String path;
    private final boolean hasBackground;
    private final boolean hasLoginBackground;
    private final boolean hasBattleBackground;
    private final boolean hasSkipButtons;
    private final boolean hasPhaseIcons;
    private final boolean hasWinLossImages;
    private final boolean shortcutsVisibleForSkipButtons; // Whether to display skip button shortcuts
    private final Color mageToolbar;
    private final Color playerPanel_inactiveBackgroundColor;
    private final Color playerPanel_activeBackgroundColor;
    private final Color playerPanel_deadBackgroundColor;
    private final Color deckEditorToolbarBackgroundColor;
    // card icons settings (example: flying icon)
    private final Color cardIconsFillColor;
    private final Color cardIconsStrokeColor;
    private final Color cardIconsTextColor;
    private final Color textColor;

    ThemeType(String name,
              String path,
              boolean hasBackground,
              boolean hasLoginBackground,
              boolean hasBattleBackground,
              boolean hasSkipButtons,
              boolean hasPhaseIcons,
              boolean hasWinLossImages,
              boolean shortcutsVisibleForSkipButtons,
              Color mageToolbar,
              Color playerPanel_inactiveBackgroundColor,
              Color playerPanel_activeBackgroundColor,
              Color playerPanel_deadBackgroundColor,
              Color deckEditorToolbarBackgroundColor,
              Color cardIconsFillColor,
              Color cardIconsStrokeColor,
              Color cardIconsTextColor,
              Color textColor
    ) {
        this.name = name;
        this.path = path;
        this.hasBackground = hasBackground;
        this.hasLoginBackground = hasLoginBackground;
        this.hasBattleBackground = hasBattleBackground;
        this.hasSkipButtons = hasSkipButtons;
        this.hasPhaseIcons = hasPhaseIcons;
        this.hasWinLossImages = hasWinLossImages;
        this.shortcutsVisibleForSkipButtons = shortcutsVisibleForSkipButtons;
        this.mageToolbar = mageToolbar;
        this.playerPanel_inactiveBackgroundColor = playerPanel_inactiveBackgroundColor;
        this.playerPanel_activeBackgroundColor = playerPanel_activeBackgroundColor;
        this.playerPanel_deadBackgroundColor = playerPanel_deadBackgroundColor;
        this.deckEditorToolbarBackgroundColor = deckEditorToolbarBackgroundColor;
        this.cardIconsFillColor = cardIconsFillColor;
        this.cardIconsStrokeColor = cardIconsStrokeColor;
        this.cardIconsTextColor = cardIconsTextColor;
        this.textColor = textColor;
    }
```

The class Javadoc above `public enum ThemeType {` stays.

- [ ] **Step 4: Replace the Nimbus getters with the overlay getters**

Replace this exact block:

```java
    public Color getNimbusBlueGrey() {
        return nimbusBlueGrey;
    }

    public Color getControl() {
        return control;
    }

    public Color getNimbusLightBackground() {
        return nimbusLightBackground;
    }

    public Color getInfo() {
        return info;
    }

    public Color getNimbusBase() {
        return nimbusBase;
    }
```

with:

```java
    public Color getBackgroundOverlayColor() {
        return BACKGROUND_OVERLAY_COLOR;
    }

    public float getBackgroundOverlayAlpha() {
        return BACKGROUND_OVERLAY_ALPHA;
    }
```

- [ ] **Step 5: Check that nothing else used the removed constants or getters**

Use the Grep tool on `Mage.Client/src` (glob `*.java`) with the pattern:

`getNimbusBlueGrey|getNimbusLightBackground|getNimbusBase|ThemeType\.(GREY|SUNSET_VAPORWAVE|COFFEE|ISLAND|CARBON_FIBER)|getCurrentTheme\(\)\.(getControl|getInfo)\(`

Expected: no matches.

- [ ] **Step 6: Run the tests to verify they pass**

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\mage; mvn -B -pl Mage.Client test -Dtest="ThemeTypeTest,MidnightSlateLafTest" -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `Tests run: 5, Failures: 0, Errors: 0`, `BUILD SUCCESS`.

- [ ] **Step 7: Delete the old theme image folders (ask the user first)**

The repo owner's rule: ask before deleting files. Tell the user that the following 17 folders will be removed with `git rm -r` (recoverable from git history), and wait for a yes:

```powershell
Set-Location D:\xmage_rework\mage\Mage.Client\src\main\resources
git rm -r -q background/16bit-theme background/carbon_fiber-theme background/coffee-theme background/island-theme buttons/16bit-theme buttons/carbon_fiber-theme buttons/coffee-theme buttons/island-theme phases/16bit-theme phases/carbon_fiber-theme phases/coffee-theme phases/island-theme winloss/16bit-theme winloss/carbon_fiber-theme winloss/coffee-theme winloss/grey-theme winloss/island-theme
Get-ChildItem -Recurse -Directory -Filter "*-theme" | Measure-Object | Select-Object -ExpandProperty Count
```

Expected: the final count prints `0`. The default images (`background/background.png`, `background/battle-background.png`, and the files directly in `buttons/`, `phases/`, `winloss/`) remain.

- [ ] **Step 8: Rebuild and smoke-run**

```powershell
D:\xmage_rework\tools\rebuild-client.ps1
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\run\rework\client; java -Xmx2000m -jar lib\mage-client-1.4.63.jar
```

Expected: the client starts. Preferences → theme dropdown shows only "Midnight Slate", and phase/skip button images still load (no missing-image errors in `mageclient.log`). Close the client.

- [ ] **Step 9: Stage and hand off**

```powershell
Set-Location D:\xmage_rework\mage; git add Mage.Client/src/main/java/mage/client/themes/ThemeType.java Mage.Client/src/test/java/mage/client/themes/ThemeTypeTest.java; git status -sb
```

(The deletions are already staged by `git rm`.) Do not commit. Suggested message: `ui: reduce themes to Midnight Slate, remove old theme images`.

---

### Task 5: Dim background images

**Files:**
- Create: `Mage.Client/src/main/java/mage/client/themes/BackgroundDimmer.java`
- Modify: `Mage.Client/src/main/java/org/mage/plugins/theme/ThemePluginImpl.java` (imports; `applyInGame` about line 80; `updateTable` about line 151; `createImagePanelInstance` about line 190)
- Test: `Mage.Client/src/test/java/mage/client/themes/BackgroundDimmerTest.java`

**Interfaces:**
- Consumes: `ThemeType.getBackgroundOverlayColor()`, `ThemeType.getBackgroundOverlayAlpha()` (Task 4).
- Produces: `public static BufferedImage BackgroundDimmer.dim(BufferedImage source, Color overlay, float alpha)` and `public static BufferedImage BackgroundDimmer.dim(BufferedImage source)` (uses the current theme).

- [ ] **Step 1: Write the failing test**

`Mage.Client/src/test/java/mage/client/themes/BackgroundDimmerTest.java`:

```java
package mage.client.themes;

import org.junit.Assert;
import org.junit.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class BackgroundDimmerTest {

    // the real theme values (no PreferencesDialog needed)
    private static final Color OVERLAY = ThemeType.DEFAULT.getBackgroundOverlayColor();
    private static final float ALPHA = ThemeType.DEFAULT.getBackgroundOverlayAlpha();

    private static BufferedImage whiteImage(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);
        g.dispose();
        return image;
    }

    private static void assertChannel(String channelName, int actual, int overlayChannel) {
        double expected = 255 * (1 - ALPHA) + overlayChannel * ALPHA;
        Assert.assertEquals(channelName + " channel", expected, actual, 2.0);
    }

    @Test
    public void test_NullStaysNull() {
        Assert.assertNull(BackgroundDimmer.dim(null, OVERLAY, ALPHA));
    }

    @Test
    public void test_SizeIsKept() {
        BufferedImage result = BackgroundDimmer.dim(whiteImage(40, 30), OVERLAY, ALPHA);
        Assert.assertEquals(40, result.getWidth());
        Assert.assertEquals(30, result.getHeight());
    }

    @Test
    public void test_WhiteBecomesDimmedSlate() {
        BufferedImage result = BackgroundDimmer.dim(whiteImage(10, 10), OVERLAY, ALPHA);
        Color pixel = new Color(result.getRGB(5, 5));
        // about (79, 81, 85) for #14171c at 0.75
        assertChannel("red", pixel.getRed(), OVERLAY.getRed());
        assertChannel("green", pixel.getGreen(), OVERLAY.getGreen());
        assertChannel("blue", pixel.getBlue(), OVERLAY.getBlue());
    }

    @Test
    public void test_SourceIsNotModified() {
        BufferedImage source = whiteImage(10, 10);
        BackgroundDimmer.dim(source, OVERLAY, ALPHA);
        Assert.assertEquals(Color.WHITE.getRGB(), source.getRGB(5, 5));
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\mage; mvn -B -pl Mage.Client test -Dtest=BackgroundDimmerTest -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: FAIL, with compilation error `cannot find symbol ... BackgroundDimmer`.

- [ ] **Step 3: Implement `BackgroundDimmer`**

`Mage.Client/src/main/java/mage/client/themes/BackgroundDimmer.java`:

```java
package mage.client.themes;

import mage.client.dialog.PreferencesDialog;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Dims background images under a translucent overlay so cards and UI stay readable on top of them.
 * Call it once when an image is loaded, not on every paint.
 */
public final class BackgroundDimmer {

    private BackgroundDimmer() {
    }

    /**
     * Dims with the current theme's overlay color and strength.
     */
    public static BufferedImage dim(BufferedImage source) {
        ThemeType theme = PreferencesDialog.getCurrentTheme();
        return dim(source, theme.getBackgroundOverlayColor(), theme.getBackgroundOverlayAlpha());
    }

    /**
     * @return a new image (same size) with the overlay painted over the source, or null for a null source;
     * the source image is never modified
     */
    public static BufferedImage dim(BufferedImage source, Color overlay, float alpha) {
        if (source == null) {
            return null;
        }
        BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        try {
            g.drawImage(source, 0, 0, null);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            g.setColor(overlay);
            g.fillRect(0, 0, result.getWidth(), result.getHeight());
        } finally {
            g.dispose();
        }
        return result;
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Same command as Step 2. Expected: `Tests run: 4, Failures: 0, Errors: 0`, `BUILD SUCCESS`.

- [ ] **Step 5: Dim the battlefield background**

In `ThemePluginImpl.java`, add the import next to the other `mage.client` imports:

```java
import mage.client.themes.BackgroundDimmer;
```

In `applyInGame`, replace:

```java
            if (backgroundImage == null) {
                throw new FileNotFoundException("Couldn't find in resources.");
            }
```

with:

```java
            if (backgroundImage == null) {
                throw new FileNotFoundException("Couldn't find in resources.");
            }

            // dim under the theme overlay so cards stay readable (default, random and user images alike)
            backgroundImage = BackgroundDimmer.dim(backgroundImage);
```

- [ ] **Step 6: Dim the lobby/editor background**

In `createImagePanelInstance`, replace:

```java
            } catch (Exception e) {
                log.error(e.getMessage(), e);
                return null;
            }
        }
        return new ImagePanel(background, ImagePanelStyle.SCALED);
```

with:

```java
                // dim once before caching, so every screen using it gets the overlay
                background = BackgroundDimmer.dim(background);
            } catch (Exception e) {
                log.error(e.getMessage(), e);
                return null;
            }
        }
        return new ImagePanel(background, ImagePanelStyle.SCALED);
```

The new lines go at the end of the `try` block, after the fallback `if (background == null) { ... }` block.

- [ ] **Step 7: Replace the white lobby viewport tint**

In `updateTable`, replace:

```java
            viewport.setBackground(new Color(255, 255, 255, 50));
```

with:

```java
            // light slate tint (a white tint looks like grey fog on the dark theme)
            Color overlay = PreferencesDialog.getCurrentTheme().getBackgroundOverlayColor();
            viewport.setBackground(new Color(overlay.getRed(), overlay.getGreen(), overlay.getBlue(), 60));
```

- [ ] **Step 8: Run all theme tests**

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\mage; mvn -B -pl Mage.Client test -Dtest="BackgroundDimmerTest,ThemeTypeTest,MidnightSlateLafTest" -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `Tests run: 9, Failures: 0, Errors: 0`, `BUILD SUCCESS`.

- [ ] **Step 9: Smoke-run with backgrounds**

Rebuild with `D:\xmage_rework\tools\rebuild-client.ps1`. Start the baseline server (Task 1 Step 7 command) if it isn't running, then start the rework client:

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\run\rework\client; java -Xmx2000m -jar lib\mage-client-1.4.63.jar
```

Ask the user to connect, open the lobby, and start a game vs AI. Expected: the lobby background and the battlefield background are clearly darkened, and the lobby table list has no white haze. Capture `task5-lobby` and `task5-game` with the screenshot script.

- [ ] **Step 10: Stage and hand off**

```powershell
Set-Location D:\xmage_rework\mage; git add Mage.Client/src/main/java/mage/client/themes/BackgroundDimmer.java Mage.Client/src/main/java/org/mage/plugins/theme/ThemePluginImpl.java Mage.Client/src/test/java/mage/client/themes/BackgroundDimmerTest.java; git status -sb
```

Do not commit. Suggested message: `ui: dim background images under slate overlay`.

---

### Task 6: Java 8 check and first visual checklist pass

No code changes. Produces a findings list of hardcoded colors to fix in Task 7.

**Files (outside the repo):**
- Create: `D:\xmage_rework\run\findings.md`

**Interfaces:**
- Consumes: the rework client from Tasks 2–5 in `D:\xmage_rework\run\rework\client`.
- Produces: `D:\xmage_rework\run\findings.md`, one line per visibly broken spot: `- [ ] <screen>: <what looks wrong> (screenshot: <file>)`.

- [ ] **Step 1: Java 8 runtime check**

```powershell
D:\xmage_rework\tools\rebuild-client.ps1
$jre8 = "D:\mtg_xmage\mage-full_1.4.63-dev_2026-11-17_18-06\java\jre1.8.0_201\bin\java.exe"
Set-Location D:\xmage_rework\run\rework\client; & $jre8 -Xmx2000m -jar lib\mage-client-1.4.63.jar
```

Run it in the background. Expected: the client reaches the Connect dialog with the slate look. Search `mageclient.log` for `UnsupportedClassVersionError`, `NoSuchMethodError` and `Can't apply FlatLaf theme`; expected: no matches. If a JavaFX-related warning appears, start the baseline client the same way with `$jre8`. If the warning shows up there too, it's pre-existing and not a failure. Close the client.

- [ ] **Step 2: Visual checklist pass (needs the user)**

With the baseline server running, start the rework client (JDK 17 is fine here) and ask the user to walk through the spec's section 7 checklist screens 1–7. For item 7, the user sets their own image under Preferences → background and battlefield image. Capture each screen as `after1-<screen>` with the same names as the Task 1 `before-*` screenshots. View the `before-*` and `after1-*` pairs with the Read tool.

- [ ] **Step 3: Write the findings list**

A spot is a finding only if it's visibly broken: dark-on-dark or unreadable text, a white or light box or panel, light-grey borders, a bright tint, or a leftover glossy Nimbus control. Check specifically the main window's desktop area (`MageJDesktop`, behind internal windows): it should be slate `#1b1e23`. If it isn't, log a finding; the fix is to set its background from `UIManager.getColor("Desktop.background")` in `MageJDesktop.updateUI()` after `super.updateUI()` (spec 3.7). Also log as a finding any change to card rendering compared with the `before-*` screenshots; that one gets reverted, not fixed. Write each to `D:\xmage_rework\run\findings.md` as:

```markdown
- [ ] Lobby: chat panel text is black on #1b1e23 (screenshot: after1-lobby.png)
```

- [ ] **Step 4: Hand off**

Show the findings list to the user and ask whether anything listed is acceptable as-is (remove those lines) or anything is missing (add it).

---

### Task 7: Fix hardcoded colors from the findings list

Repeat Steps 1–5 for each unchecked line in `D:\xmage_rework\run\findings.md`.

**Files:**
- Modify: only the UI component files that the findings point to. Never the card renderer files listed in Global Constraints.

**Interfaces:**
- Consumes: `D:\xmage_rework\run\findings.md` (Task 6); `ThemeType` getters (Task 4); FlatLaf `UIManager` keys (Task 2).
- Produces: the fixed screens; each findings line checked off.

- [ ] **Step 1: Locate the color**

Find the component class for the screen (e.g. lobby chat → `mage.client.chat.ChatPanelBasic`). Use Grep in that file for `new Color\(|Color\.(white|WHITE|black|BLACK|lightGray|LIGHT_GRAY|gray|GRAY)\b|setForeground|setBackground`. Find the line that produces the broken color.

If the line is inside a `//GEN-BEGIN ... //GEN-END` section, don't edit it there. Instead, override the color right after the `initComponents();` call in the constructor, for example `chatPanel.setBackground(UIManager.getColor("Panel.background"));`.

- [ ] **Step 2: Replace it with a theme color**

Use this mapping (from FlatLaf `UIManager` keys, plus `ThemeType` for XMage-specific parts):

| Broken color used for | Replace with |
|---|---|
| normal text | `UIManager.getColor("Label.foreground")` |
| secondary text | `UIManager.getColor("Label.disabledForeground")` |
| window/panel background | `UIManager.getColor("Panel.background")` |
| list/table/text area background | `UIManager.getColor("Table.background")` |
| borders and separators | `UIManager.getColor("Component.borderColor")` |
| highlighted/selected | `UIManager.getColor("Component.focusColor")` |
| player panel text | `PreferencesDialog.getCurrentTheme().getTextColor()` |

Example (an illustration, not a known finding):

```java
// before
txtConversation.setBackground(new Color(255, 255, 255, 120));
// after
txtConversation.setBackground(UIManager.getColor("Table.background"));
```

Add `import javax.swing.UIManager;` if the file doesn't already import `javax.swing.*`. If a color is semantic (red for errors, green for a legal deck), leave it alone unless it's unreadable. If it is unreadable, make it lighter rather than replacing it.

- [ ] **Step 3: Rebuild and check the screen**

```powershell
D:\xmage_rework\tools\rebuild-client.ps1
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\run\rework\client; java -Xmx2000m -jar lib\mage-client-1.4.63.jar
```

Ask the user to open that screen. Capture `fix-<n>-<screen>`, view it, and confirm the finding is gone without breaking anything nearby.

- [ ] **Step 4: Check off the finding**

Change its `- [ ]` to `- [x]` in `D:\xmage_rework\run\findings.md`.

- [ ] **Step 5: Stage**

```powershell
Set-Location D:\xmage_rework\mage; git add <the files changed for this finding>; git status -sb
```

Group related findings into one hand-off where they share a file. Do not commit. Suggested message per group: `ui: fix <screen> colors for dark theme`.

---

### Task 8: Final verification

**Files:** none changed (unless a check fails, in which case go back to Task 7).

**Interfaces:**
- Consumes: everything above.
- Produces: a verification report for the user.

- [ ] **Step 1: All theme unit tests**

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\mage; mvn -B -pl Mage.Client test -Dtest="BackgroundDimmerTest,ThemeTypeTest,MidnightSlateLafTest" -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `Tests run: 9, Failures: 0, Errors: 0`, `BUILD SUCCESS`.

- [ ] **Step 2: Full client compile from clean**

```powershell
. D:\xmage_rework\tools\xm-env.ps1; Set-Location D:\xmage_rework\mage; mvn -B -pl Mage.Client clean install -DskipTests
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 3: Java 8 runtime check again**

Repeat Task 6 Step 1. Expected: same clean result.

- [ ] **Step 4: Final checklist pass (needs the user)**

Repeat Task 6 Step 2 with names `final-<screen>`. Every line in `findings.md` must be checked, and no new findings may appear. Compare card rendering in `before-game` and `final-game`: the cards must look the same.

- [ ] **Step 5: Diff review**

```powershell
Set-Location D:\xmage_rework\mage; git status -sb; git diff --cached --stat
```

Expected: only `Mage.Client` files, the `docs/superpowers/` files, and the theme folder deletions. No card renderer files. No files outside `Mage.Client` except `docs/`.

- [ ] **Step 6: Report**

Give the user: test results, Java 8 check result, the before/final screenshot pairs, the staged file list, and a reminder that committing is theirs (suggested message: `ui: Midnight Slate look (FlatLaf)`).
