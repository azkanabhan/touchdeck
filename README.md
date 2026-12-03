# TouchDeck

A Windows desktop application for creating **non-focus-stealing on-screen touch pads**, **custom keyboard hotkeys**, and **conditional multi-step macros**—built with Java 21, JavaFX 21, and Win32 APIs via JNA.

Tap floating buttons on a touchscreen (or press bound keys like `M`, `I`, `F1`, or `Ctrl+1`) to send keyboard shortcuts, text, and exact-pixel mouse clicks to your active work window without stealing focus.

---

## Features

- **Non-Focus-Stealing Touch Overlay**: Uses Win32 `WS_EX_NOACTIVATE | WS_EX_TOPMOST` so tapping overlay buttons sends input to your target app without taking away cursor focus.
- **Trigger Modes**:
  - **Tap (Run Once)** — executes the macro sequence once on release.
  - **Hold to Repeat** — repeats continuously while held and stops on release.
  - **Toggle Loop** — tap/press once to start repeating, tap/press again to stop.
- **Per-Button Trigger Hotkeys**: Bind any key or combo (e.g., `M`, `I`, `F1`, `Ctrl+1`) to trigger a button's macro or coordinate click globally.
- **Multi-Step Macro Builder**:
  - Keyboard combos (`Ctrl+Shift+S`, `Alt+Tab`, `F1–F24`, etc.)
  - Unicode text typing
  - Mouse clicks at the current cursor or a visually picked screen coordinate `(x, y)`
  - Fixed or randomized delay jitter (`min–max ms`)
  - **Wait for Pixel Color** (`#RRGGBB` with tolerance & timeout)
- **Intuitive Pause & Safety Controls**:
  - **`F12`** — Global Emergency Stop All
  - **`Ctrl+Alt+P`** — Global Pause / Resume (also suspends custom button hotkeys so you can type normally)
  - **Auto-Pause on Window Lost** — pauses loops if you switch away from the target app
  - **Auto-Pause on Physical Mouse Move** — pauses auto-clicking the moment you move the mouse manually
- **Profiles & Auto-Switching**: Save multiple layouts as JSON and auto-switch profiles based on the active foreground `.exe`.

---

## 1. Prerequisites (Windows)

- **Windows 10 or Windows 11** (64-bit)
- **Java 21 JDK (LTS)** (e.g., [Eclipse Temurin 21](https://adoptium.net/) or Oracle JDK 21)
- Internet connection on first build (the included Maven Wrapper `mvnw.cmd` automatically downloads Apache Maven 3.9.9 and project dependencies—no manual Maven installation required).

Verify Java 21 is installed by opening **PowerShell** and running:

```powershell
java -version
```

You should see version `21.x.x`.

---

## 2. Build from Scratch

Open **PowerShell** in the project root directory and run:

```powershell
# 1. Run unit tests (first run downloads Maven & dependencies automatically)
.\mvnw.cmd test

# 2. Package the runnable shaded JAR
.\mvnw.cmd package
```

When the build succeeds, the runnable JAR is created at:

```text
target\touch-keymap-1.0.0.jar
```

---

## 3. Run the Application

From the project root in PowerShell:

```powershell
java -jar target\touch-keymap-1.0.0.jar
```

*(Alternatively, you can launch directly with `.\mvnw.cmd javafx:run`.)*

### Optional: Build a Standalone `TouchDeck.exe`

JDK 21 includes `jpackage`, so you can bundle the app and its runtime into a double-clickable Windows `.exe` (no separate Java install required on target PCs):

```powershell
.\build-exe.ps1
```

This creates `target\dist\TouchDeck\TouchDeck.exe`. *(If you want a setup installer `.exe` instead of a portable folder, install WiX Toolset 3.x and change `--type app-image` to `--type exe` in `build-exe.ps1`.)*

On first launch, a floating **TouchDeck Overlay** window appears with a starter profile (`General Work Pad`) containing example buttons (`Copy`, `Paste`, `Save`, `Undo`, and `Auto Click`).

---

## 4. Quick Start: Set Up Your First Coordinate Click & Hotkey

1. Click **Studio** on the overlay's top control bar.
2. Click **+ Add Button** (or select an existing button on the left).
3. Configure the button:
   - **Label**: e.g. `Click Target`
   - **Trigger Mode**: `Tap (Run Once)` or `Toggle Loop`
   - **Trigger Hotkey** *(optional)*: e.g. `M`, `I`, `F1`, or `Ctrl+1`
4. Add macro steps in the **Multi-Step Macro Sequence** section:
   - Click **+ Pick Click (X,Y)** — the screen dims with a crosshair showing live `(X, Y)` coordinates and pixel color. Click the exact spot you want automated (or press `ESC` to cancel).
   - Optionally add **+ Delay**, **+ Key Combo**, or **+ Wait Pixel**.
5. Configure safety conditions if using loops:
   - Check **Auto-pause if physical mouse moves** and/or **Auto-pause if target window loses focus**.
   - Set **Loop Interval Min / Max (ms)**.
6. Click **Save & Apply to Overlay**.

Now you can either **tap the button on the overlay** or **press your Trigger Hotkey** (e.g. `M`) to click that exact coordinate.

---

## 5. Controls & Data Storage

| Control | Action |
| :--- | :--- |
| **`F12`** | Emergency Stop All running macros |
| **`Ctrl+Alt+P`** | Pause / Resume All (re-enables normal typing for single-key hotkeys) |
| **Arrange** (top bar) | Drag buttons on the overlay to reposition them; click **Done** to save |
| **`⋮⋮` Drag Handle** | Move the floating overlay anywhere on screen |
| **`◢` Corner Grip** | Resize the overlay window |

Profiles are stored automatically as JSON files in:

```text
%APPDATA%\TouchKeymap\profiles\
```

---

## 6. Troubleshooting

- **Clicks or keys do not affect an Administrator window**: Windows UIPI blocks non-elevated `SendInput` calls from interacting with elevated (Run as Administrator) apps. Launch PowerShell as Administrator and run `java -jar target\touch-keymap-1.0.0.jar` if you need to automate an elevated app.
- **Single-letter hotkey (`M`, `I`) blocks typing**: Press **`Ctrl+Alt+P`** (or click **Pause** on the overlay) to temporarily suspend button hotkeys while typing, then press **`Ctrl+Alt+P`** again to resume.
- **First build fails behind a proxy / offline**: `mvnw.cmd` requires internet access on the first run to download Maven 3.9.9 and Maven Central dependencies into `%USERPROFILE%\.m2`.
