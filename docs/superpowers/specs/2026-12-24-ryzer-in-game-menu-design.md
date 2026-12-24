# The Ryzer menu: one menu in every game

Status: approved and built; checked on an Android 14 emulator with a stand-in game, not yet on a real handheld.

## What was asked for

Everything should be fluid; using it shouldn't feel like using an emulator. Every game gets the same menu, to quit the game and do other things, and to go back to Ryzer. The best console-like experience, better than Cocoon.

Done well means: the same button opens the same menu in every game; Resume is instant; Quit ends on the shelf, never in an emulator's own screens; no emulator list or file browser is ever seen on the way in or out.

## What it is

The game freezes and the Ryzer menu slides over it, with the game still visible behind.

| Item | Works in |
|---|---|
| Resume | every emulator |
| Back to Ryzer (game stays paused, its case lies open) | every emulator |
| Quit game (asks first; back to the shelf, the case closes) | every emulator, see Limits |
| Switch game (the last few played) | every emulator |
| Emulator options (opens that emulator's own menu) | emulators that open it with Back: most |
| Save state, load state, fast forward, restart | RetroArch, once its "Network Commands" setting is on |
| Screenshot into the game's album | Android 9 and newer |
| Swap screens, brightness, volume, notes, play time | every emulator |

Items that can't work in the running emulator are left out, not greyed out.

## How it opens

1. **Home button.** If Ryzer is the device's home app, Home opens the menu instead of the shelf. No permission needed.
2. **A button combination** (SELECT + START held for a moment; can be changed). Needs the accessibility service "Ryzer menu button", switched on once by the user. It looks only at that combination and passes every other button on. It never reads what is on the screen.
3. **Two screens:** a Menu button on the Now Playing panel.

A setup page explains the switch, opens the right Android page and shows when it works. On Android 13 and newer, an app installed from a file also needs "Allow restricted settings" in its App info; the page shows how.

## Fluid hand-offs

- Going in: the 3D scene ends in black, and Ryzer keeps the screen covered until the emulator is in front. The cover always goes away by itself after a few seconds, so it can't hide a game that asks something.
- Coming back: straight to the shelf, on the game you left, with its case open.
- Quit: the menu fades to the shelf first; the emulator is closed behind it.

## How it is built

- `GameMenuActivity`: a see-through screen in its own task. Opening it takes the emulator out of the foreground, which is what makes emulators pause themselves.
- `MenuButtonService` (accessibility service): the button combination and Android's Back and Screenshot actions. Its decision logic (`ComboWatch`) is free of Android and unit tested: press order, hold time, let-go, combinations started and abandoned.
- `MenuRules` and `RetroLink`: what an emulator supports (state, fast forward, own menu). RetroArch: UDP to this device, port 55355, checked with `VERSION` before the items are offered.
- The existing Paused game logic (`suspendedGame`, `resumeSuspended`, `quitSuspended`) stays the one place that knows which game is running.

## Limits, said plainly

- Android doesn't let one app fully control another. Save states from this menu work only where the emulator offers a way in. RetroArch does; others open their own menu through "Emulator options".
- Closing: up to Android 13, Ryzer can close an emulator once it is in the background. From Android 14 on no app can close another. RetroArch closes itself when asked (Network Commands on); any other emulator stays in Android's recent apps until it is swiped away or Android needs the memory. The game is over for Ryzer either way, the next one starts fresh, and Ryzer says which it was.
- An emulator's own start logo can't be removed, only covered.
- An emulator that doesn't pause in the background keeps running behind the menu. Which ones do has to be tested on real devices.

## Choices

- **Recommended: accessibility service + Home button.** One switch, once, and it stays on after a restart.
- Shizuku: can truly stop any app, but has to be started again after every reboot on most devices. Possible later as an extra.
- Building emulator cores into Ryzer: the only way to have no other app at all. A project of its own, with licences to check per core. Not part of this.

## Order

1. Menu, Home button, Resume / Back / Quit / Switch game, panel button.
2. Button combination and setup page; screenshot; emulator options.
3. RetroArch save states, fast forward, restart.
4. Covered hand-offs, then tests: unit tests for the combination and control logic, and an emulator run with a stand-in game that reports pause, resume and close.
