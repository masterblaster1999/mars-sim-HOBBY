# Swing UI Smoke Checklist

This checklist focuses on quick validation of Swing tool/pop-up window stability and keyboard UX.

## Automated subset

Use one of these commands:

- Windows (PowerShell): `.\dev.ps1 -Task ui-smoke`
- Unix/macOS: `./dev.sh ui-smoke`

Current automation covers:

1. `mars-sim-ui` compile (`-DskipTests`) to catch integration and wiring breaks.
2. Targeted smoke tests:
   - `ImageLoaderTest`
   - `KeyboardNavigationUtilTest`
   - `ToolWindowMetadataSmokeTest`
3. Source guard checks for:
   - `KeyboardNavigationUtil.enhance(...)` usage in window wrappers.
   - EDT-safe `openToolWindow(...)` wrappers in desktop/docking hosts.
   - Lazy-init hooks in heavy popup subviews:
     - Resupply item dialogs.
     - Monitor chart/filter selectors.
     - Commander mission/resource panels.

## Manual checklist

Run this section after the automated subset passes.

1. Launch Swing UI and start/load a scenario.
2. Open each tool window once:
   - Navigator, Search, Time, Monitor, Settlement, Resupply, Commander.
3. For each opened window:
   - Confirm it appears within 2 seconds.
   - Confirm no UI freeze while opening/closing.
   - Confirm close and reopen works without stale/blank content.
4. Keyboard smoke pass:
   - Use `Tab`/`Shift+Tab` to traverse controls.
   - Use `Alt+<mnemonic>` where visible and confirm focus/action follows.
   - Confirm initial focus lands on an interactive control.
5. Resize and overlap test:
   - Resize main window and at least two tool windows.
   - Bring windows to front repeatedly and confirm no visual corruption.
6. Popup/sub-window pass:
   - Trigger at least one popup from each of Monitor, Settlement, and Commander flows.
   - Confirm popup opens, is interactive, and closes cleanly.

## Pass criteria

- No hangs or deadlocks during open/close operations.
- No blank or non-responsive sub-window content.
- Keyboard traversal and mnemonics behave consistently in sampled windows.
