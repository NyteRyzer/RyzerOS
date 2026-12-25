# Changelog

Every version of Ryzer OS, newest first. Downloads for each one are on the [Releases page](https://github.com/NyteRyzer/RyzerOS/releases).

## 4.4.0: New consoles

Every console on the 3D shelf has been rebuilt from scratch.

#### New
- **27 new 3D consoles**, on the shelf and in the launch animation: curved, stepped and sloped shapes instead of plain boxes, with controller ports, coloured buttons, sticks, vents, speakers, memory card slots and disc lids you can look into. All are our own designs in the spirit of each machine.
- **More materials**: glossy glass, metal, rubber, wood and several colours on every console.
- **They switch on**: power lights brighten when the game goes in, and most handhelds then show your game's cover on their screen.

## 4.3.0: A better shelf

The 3D shelf gets consoles, name cards, stickers and a faster way around, and every menu now looks like your room.

#### New
- **Menus like your room**: Settings, search, option lists and the other menus stand in front of your own wall, in its colours, by day and by night. The cards on the Tools top screen match too.
- **Consoles beside their games**: each system's console stands at the start of its shelf.
- **Name cards** on the edge of every shelf.
- **Stickers on the cases**: a star for favorites, a tick for games you beat or completed, a red spark for new ones.
- **Go to**: press **L2** or **R2** on the shelf, or tap the shelf's name, to see every system and collection at once. Pick one to go straight there.
- **Battery**: five bars and the percentage beside the clock, on two screens and on one. Red at 20 % and below, with a bolt while charging.
- Each of these can be switched off in *Settings → Look & feel → My shelf*, except the battery, which follows the battery setting you already had.

## 4.2.0: One menu in every game

The same Ryzer menu now opens in every game, whichever emulator runs it. The game pauses behind it.

#### New
- **The Ryzer menu**: Resume, Back to Ryzer, Switch game, volume, brightness, your notes, and Quit, which takes you straight back to the shelf. Where the emulator and device allow it: a screenshot, swap screens, and the emulator's own menu. What can't work in a game isn't shown.
- **Three ways to open it**: press **Home** if Ryzer is your home app (Home again goes to the shelf), hold **SELECT + START** in any game, or tap **Menu** on the Now Playing panel, where the Ryzer button used to be.
- **Setup page** (*Settings → Ryzer menu in games*): switch on the button pair, pick other buttons and set how long to hold them. The pair needs Android's accessibility switch "Ryzer menu button". It only looks for those two buttons, passes every button on to the game, and can't read your screen.
- **RetroArch**: save state, load state, fast forward, restart and a clean quit from the menu, once *Settings → Network → Network Commands* is on in RetroArch.

#### Better
- Going back to a paused game no longer shows the shelf for a moment before the emulator appears.
- If Android cleared Ryzer from memory while you played, Home brings you to the menu without the boot animation.
- After Quit, Ryzer tells you if the emulator is still in recent apps. From Android 14 on, no app can close another; swipe it away there.

## 4.1.0: My shelf

Make the 3D shelf your own, and a round of fixes.

#### New
- **My shelf** (*Settings → Look & feel → My shelf*): change the room while you look at it. Six ready-made rooms, or pick your own wood or paint for the shelves, your own wall, and day or night light. The top screen changes along.
- **Arrange by**: put every system's games in order of name, last played, most played, rating or cover colour. Holding left or right still jumps ahead on long shelves.

#### Fixed
- Holding a direction while you press A no longer skips the opening scene.
- The swap-screens buttons no longer swap the screens in the middle of the scene; like any other button, they skip it. A tap on the top screen skips it too.
- A case turned with the right stick no longer stays turned after you go back from the scene.
- A button let go while a game was in front no longer counts as held afterwards, which could open the quick menu or scroll by itself.
- L + R on the tablet or phone goes back to the app you were on instead of closing the screen.
- Installing or removing an app no longer changes which app is chosen.
- Changes made while a box is turned around no longer swap it for another game.
- *Random* no longer starts a game if you leave Ryzer while the camera is on its way.

## 4.0.0: The 3D shelf

Your games now stand on a real 3D shelf, each in the kind of case its console had. Pick one, press A, and the case opens and the game goes into its console.

#### The Game shelf
- **A new Home in 3D.** Wooden shelves with your games in jewel cases, keep cases, card cases and cardboard boxes, in true-to-life sizes. Your box art is on the front, and the title and system are on the spine.
- **Day and night.** Daylight by day, lamps from 7 in the evening. *Settings → Look & feel → Light* keeps it on one of them.
- **Two screens, one room.** The top screen shows the chosen game up close, and the touch screen the whole shelf. On single-screen handhelds everything fits on one.
- **Turn a case by hand** with the right stick.

#### Playing
- **The case opens and the game goes in.** Cartridges, cards and discs go into a console drawn for that system. Any button skips it, B goes back, and *Launch animation* turns it off.
- **Turn the box around** with START: the back has the description and your own screenshots of the game, and everything you can do with the game is next to it.
- **A paused game's case lies open** on the shelf until you go on or quit.
- If an emulator never appears, Ryzer now says so and doesn't count any play time.

#### Apps and tools
- **A new ANDROID tab**: your Android games on a 3D tablet and your apps on a 3D phone.
- **A desk for your tools**: settings, mini-games, stats and the rest are objects you can pick up.

#### Good to know
- **Updating keeps your look.** Ryzer asks once whether you want to try the shelf. *Restore my previous look* always brings the old one back, and Blades and the five console styles are all still here.
- **New installs start on the shelf.**
- **3D quality** sets itself to what your handheld can do. You can also choose High, Medium or Low. If a device can't show 3D, Ryzer goes on with Blades.
- Put your own box backs next to your covers as `<name>-back.png`, or in ES-DE's `backcovers` folder.
- All cases, consoles and furniture are original designs without logos. Ryzer isn't affiliated with any console maker.

## 3.4.0: Console styles

Make Ryzer feel like your favourite handheld. *Settings → Look & feel → Console style* changes everything in one go: Home, theme, boot animation, sounds and top screen. All five are original designs, inspired by classic consoles.

#### Five new styles
- **Pocket Wave** (PSP-inspired): a row of categories with your games listed below, over a rippling wave whose colour follows the time of day.
- **Twin Lens** (3DS-inspired): the 3DS-style Home, upgraded. A layered banner with real depth on top, and icons you can zoom with L / R or a pinch. Comes in light and dark.
- **Snap Row** (DSi-inspired): one big row of square icons that snaps into place, with a clock, calendar and your latest game on top.
- **Classic Duo** (DS-inspired): two columns of big, crisp buttons made for a stylus, and a **doodle pad**: what you draw shows on the top screen.
- **Arcade Stick**: a reel of neon marquee cards, with a lit sign, your high scores and "Press A to start" on top.

#### Trying them on
- Every style shows a **preview** before you put it on, and **Restore my previous look** brings back exactly what you had, theme mix and day / night themes included.
- Mix freely: change the theme, sounds, boot animation or Home on their own afterwards.
- The **setup wizard** lets new players pick a style on first start.
- **6 new themes** (27 built in), **5 new boot animations** and **3 new sound packs** (Glass, Pip and Arcade), which work with any Home.

#### Also
- Home keeps your selection on the same item when a library scan finishes or a paused game appears (new styles).
- In the Twin Lens (3DS) layout, L / R now zoom instead of jumping four columns.
- Icons without a picture are easier to see on light themes.

## 3.3.0: Console update

Inspired by the best handheld frontends, and built the Ryzer way.

#### Playing
- **Paused game card.** Press the Ryzer button mid-game and Home shows a *Paused* card first: A goes straight back to the game, START quits it.
- **Two-screen launch.** On dual-screen handhelds the box art splits across both screens and sweeps away as the game starts.
- **Game info page.** INFO, SCREENSHOTS and ACTIVITY tabs (L / R): details, every screenshot you took of that game, and a 14-day chart of your play.
- **Screenshot album.** *Tools → Screenshot album* files the screenshots from RetroArch, PPSSPP, Dolphin, DuckStation, Azahar and your device under each game.

#### Home
- **Home widgets.** After 10 seconds without a press the top screen turns into a dashboard: clock, last played, a random pick (A plays it), your pinned picture, today's play, weather and the weekly challenge. Choose and order them in *Look & feel → Top screen & widgets*.
- **Cover Flow.** A new Home layout with a 3D shelf of covers and reflections, and a Cover Flow view for game lists (SELECT switches list / grid / Cover Flow). Grid size is now adjustable (Auto, 3–7).
- **Mix-and-match themes.** Take the colours from one theme, the background from another and the wallpaper from a third (SELECT in Themes).

#### Library
- **Select several.** In a game's options choose *Select several*, tick games with A (X ticks all) and use START to favorite, tag, queue, set status, add to a collection, hide or delete them in one go. The paused game is never deleted.
- **Setup wizard** on first start: your name, game folders, emulators (with store links for missing ones), Home layout and theme. *Personalize → Run setup again* reopens it.

#### Quick menu
- **Wi-Fi, Bluetooth and Do Not Disturb switches**, as far as your Android version allows (newer versions open the system panel instead).

#### Look
- Menus have icons and section headings; the top screen shows the highlighted setting large with its value.
- New top screens for Themes (a big preview), Play stats (30 days of play), Quick menu (time, battery, storage) and Notifications (the whole message).
- Taller game-list rows with cover thumbnails; toasts and banners slide in.
- Seasonal effects are off by default on new installs.

## 3.2.1: made for the AYN Thor

- **3DS-style layout on big-top handhelds.** On the AYN Thor and AYANEO Pocket DS (a large top screen and a small touch screen below), Ryzer now puts its menus, tabs and game lists on the bottom touch screen and the big banner, cover art and info on the top screen. Ryzer decides from the screens' sizes; L3 / R3 or *Settings → Display & dual screen → Swap screens* still switch it, and your choice is kept.
- **Checked at the Thor's sizes.** Home, game lists, Settings, Themes, Stats and the icon sheet were drawn at 1920×1080 (top) and 1240×1080 (bottom) and checked; the top-screen info now keeps a readable width on wide screens.
- **120 fps menus** for 120 Hz screens (*Display → Menu frame rate*).

## 3.2.0: 20 small new features

#### Home
1. **Weather on the top screen**: set your city in *Settings → Look & feel → Weather* to see the temperature and sky, from Open-Meteo (free, no account). It updates once an hour.
2. **Up Next**: queue games from their options (START). They come first on the Continue tab and leave the list once you play them.
3. **Arrange your systems**: open a system, press START and use *Position on Home* to move it left or right.
4. **Console facts**: the top screen shows a fact about the selected system, like when it came out or what it was known for.
5. **Low-battery alert while you play**: the Now Playing screen flashes a warning at 15%, since Ryzer's own warning can't be seen during a game.
6. **Start with my last game**: Ryzer can open straight into the game you played last (*Look & feel*).

#### Library
7. **Tags**: give games your own labels (Co-op, RPG, Short...) and filter any list by tag.
8. **Region badges**: USA, EUR, JPN and others, read from the file name, next to each game in lists.
9. **Your own covers**: *Set cover from gallery* in a game's options uses any picture as its box art.
10. **Rescan one system**: from a system's list options, without rescanning everything.
11. **Storage per system**: the Library check-up shows how much space each system's games take.
12. **Forgotten Favorites**: a smart collection of favorites you haven't played in 60 days.

#### Playing
13. **Brightness buttons** on the Now Playing screen.
14. **Clock page** on Now Playing: tap *Info* again for a big clock and your session time.
15. **Play with...**: start a game once with another emulator, without changing its default.
16. **Search this list**: search inside any game list (its options), typos allowed.

#### Stats and fun
17. **Completion per system**: the Stats Systems page shows how much of each system you've beaten or completed.
18. **Weekly challenges**: a small new goal every week ("Play 3 different systems"), in *Goals & reminders*, with a notice when you finish it.

#### Comfort
19. **Typo-tolerant search**: "zelda minsh" still finds The Minish Cap.
20. **Vibration strength**: off, light, medium or strong.

## 3.1.1: smoother and more polished

- **Smoother on slow chips.** Home, game lists, Now Playing and the clock no longer create new objects every frame (date formatters, paints, shapes), which means less stutter on handhelds like the RG DS.
- **Sharper details.** On the Systems tab the cover behind a console icon is darker, so its printed title no longer shows through. The 3DS layout's selected icon now glows square, matching the icon. The console icons now also appear on the 3DS layout's top-screen banner and the launch splash, where the system's short name still showed. Titles are measured in the right font from the very first frame.
- **Fixes.** A game list's play-time meter updates after you play. After you edit a theme's accent colour in Theme Studio, its background stripes follow the new colour. Big covers no longer stay in memory after you scroll past them.
- **Safer releases.** A new version is only published if the emulator tests ran on that exact code and passed (speed, random-input stress test, no errors).

## 3.1.0: console icons and new themes

- **Every system has its own icon now**: 27 console-shaped icons (3DS and DS flip handhelds, PSP, PS2, GBA, Game Boy, SNES and N64 controllers, Switch, arcade cabinet and more), drawn in each system's colour. They're on the Systems tab (over your most-played game's cover), the top-screen hero, the 3DS, Ribbon and Grid layouts, game lists, Now Playing and *Settings → Emulators*. A picture in `RyzerOS/tiles` still replaces the icon. See them all in *Tools → System icons*.
- **All 21 built-in themes redesigned for Blades**: deeper colours, glowing accents and five new background patterns: speedlines, hex, circuit, halftone and aurora. Light themes (Snow, Arctic, Mint, Cherry Blossom) got stronger accents and easier-to-read text. Your chosen theme stays selected, and Theme Studio has the new patterns too.

## 3.0.1: switching games fixed

- **Picking another game now really starts it.** If you went back to Ryzer while a game was still open (the *Ryzer* button on Now Playing, or the Home key) and then chose a different game for the same emulator, RetroArch, My Boy!, PPSSPP, Dolphin, melonDS and others brought back the first game, while Ryzer showed the new title. Every emulator now starts fresh with the game you picked. "Open with another app" works the same way.

## 3.0.0: the Blades redesign

A new look for the whole app: bold, slanted and built for handhelds.

- **New Home: Blades.** Four tabs (Continue, Systems, Collections, Tools), switched with L / R. Each item is a tall slanted card with its box art, and the row glides to keep your pick in the middle. A system's card shows the cover of your most-played game on it. Continue holds your last 5 games and your pinned games; Tools has Search, Stats, Wrapped, Notifications, Profile, Themes and Settings.
- **Hero card on the top screen.** The selected item's art blurred behind, a big slanted cover, the title in bold italic and two "power bars": play time and rating for a game, library size and how much you've played for a system. A band at the bottom offers to resume your last game.
- **New style everywhere.** Menus, lists, dialogs, button hints and toasts are slanted, with a glow on the selected row, a new header with a battery meter, and coloured stripes on the Settings sections. Titles use a new bold italic typeface (Titillium Web).
- **Game list and Now Playing** get the same look, with a play-time meter for each game and a session meter while you play.
- **New boot animation: Strike.** Blades slash across, the Ryzer mark lands with a glow and RYZER OS cuts in, in about 2 seconds. Any button skips it.
- **New theme: Ryzer Strike**, the default for new installs. Your current theme stays as it is.
- **Prefer the old look?** *Settings → Look & feel → Interface style: Classic* brings back the rounded 2.x style, and *Home layout* still has 3DS, Ribbon and Grid.

All 21 built-in themes, bonus themes and your own themes colour the new style.

## 2.4.0: 20 new features

#### Library
1. **Multi-disc games show once.** Tracks listed in a `.cue` or `.gdi` file, and discs listed in an `.m3u`, no longer appear as separate games (PS1, Saturn, Dreamcast, Sega CD...).
2. **BIOS files are hidden.** Files like `scph1001.bin`, `gba_bios.bin` and `neogeo.zip` stay out of your game lists.
3. **Game details from your gamelists.** If you use ES-DE (or EmulationStation, Batocera, RetroBat), Ryzer reads its `gamelist.xml` files and shows each game's description, release year, developer, genre and players, in the game list, Game info and the Cover viewer.
4. **Library check-up** (*Settings → Library*): systems without an emulator, files Ryzer doesn't recognise, games without pictures, duplicates, empty folders, and what was tidied away.
5. **"Last played 3 days ago"** on every game, and *Last played* sorting now covers your whole history.
6. **Recent searches**: Y shows your last 6 searches.
7. **Export your library** (*Tools*): your games and every play session as CSV spreadsheets.

#### Dual screen and playing
8. **Choose the screen for each game** (game options → *Opens on*), on top of the per-system choice.
9. **Now Playing auto-dim**: the second screen goes dark after 30 s to 5 min without a touch. Tap to wake it.
10. **Battery time left**: an estimate on the Now Playing screen, worked out from how fast the battery is draining.
11. **Unplug reminder**: a notice when charging reaches 80, 85 or 90%, which helps the battery last longer.
12. **Cover viewer**: the box art full screen, with the game's details on the top screen.

#### Motivation
13. **Ryzer Wrapped** (*Tools*): your month or year in games, with total time, days played, best streak, top 5 games, favourite system, biggest day and longest session.
14. **Daily play goal**: a ring next to your name on the top screen fills up as you play, with a notice when you reach it. It also shows on the Now Playing screen.
15. **Weekly report**: every Monday, a notice with last week's play time and your most-played game.
16. **Streak reminder**: in the evening, if you have a streak going and haven't played yet.
17. **6 new milestones**: Night Owl, Early Bird, Explorer, Completionist, Centurion and Weekend Warrior. The Ryzer Legend bonus theme now needs all 20.
18. **Game Roulette filters**: spin through all games, never played, backlog, favorites or top rated (L / R).

#### Look
19. **Wallpaper slideshow**: cycles through `RyzerOS/wallpapers` every 1 to 60 minutes.
20. **High-contrast mode**: pure white (or black) text and strong outlines on any theme.

Plus: the *Goals & reminders* menu in Settings, and Play history now keeps your last 500 sessions.

## 2.3.1: smoother game launches on dual screens

Opening a single-screen game (GBA, SNES, PSP, PS1, N64, GameCube...) on a dual-screen handheld no longer stutters or flashes:

- **No more blank flash on the second screen.** Ryzer's top screen now stays up until the Now Playing panel has drawn behind it, then the two swap in the same moment the game starts.
- **No more hitch as the game starts.** Home used to rebuild all of its tiles at the exact moment the emulator was loading. It now waits until you come back. Looking games up is also much faster, which helps big libraries everywhere.
- **Faster GameCube, PS2, Wii and Vita launches.** Freeing memory used to happen *before* the game started, which could take a few seconds. It now happens while the emulator loads.
- **Artwork downloads pause while you play**, so they never compete with the emulator.
- Play data is saved in the background, and the launch animation is shorter and also shows on the top screen.

## 2.3.0: swap screens mid-game and automatic updates

### Swap screens while you play

On dual-screen handhelds, GBA, SNES, PSP, PS1, N64, GameCube and other single-screen games open on one screen with the Now Playing panel on the other. Now you can **swap them at any time without stopping the game**:

- Tap **⇅ Swap screens** at the top of the Now Playing panel, or **swipe up or down** on it.
- The game keeps running and keeps your controller. Only the screens trade places.
- Ryzer **remembers your choice for each system**, so if you move a GBA game to the top screen, GBA games open there from then on. Turn this off, or reset it, in *Settings → Display & dual screen*.
- Needs Android 10 or newer (the RG DS, AYN Thor, AYANEO Pocket DS and Retroid Dual all qualify).

### Automatic updates

- Ryzer checks for new versions once a day on Wi-Fi, downloads them in the background and asks before installing. Android checks that every update is signed with the same key as the Ryzer you have, so only genuine builds can install.
- The first update asks once for permission to install. On Android 12 and newer, later updates install without the extra system prompt.
- After updating, a *What's new* screen shows once. Your settings, themes and play history are kept.
- *Settings → Updates*: check now, turn automatic checks or downloads off, or skip a version.

## 2.2.0: automatic artwork

Ryzer now finds pictures for your games by itself.

- **Reads your ROMs to identify each game.** The CRC32 checksum (instant for `.zip` files) is looked up in the libretro database of No-Intro, Redump and FBNeo game lists. Even a file called `the_legend_of_zelda_minish_cap.gba` gets the right cover. Discs and large files are matched by name, with fuzzy matching and your region preferred.
- **Downloads the artwork** from the free libretro thumbnail library: no account and no API key. Pick **box art**, **screenshots** or **title screens**.
- **Automatic**: after each library scan, new games get their pictures in the background (Wi-Fi only by default). A notification says how many were found.
- **Or on demand**: *Settings → Library → Artwork → Download missing artwork*, *Get artwork for this list* in any game list's options, or *Find artwork online* for one game.
- A live progress screen shows each cover as it's found, with the newest one on the top screen.
- Pictures are saved small (about 30 KB each) in `RyzerOS/covers`. **Your ROM folders are never changed**, and art you already have (next to your ROMs, or from ES-DE) always wins.
- Works for 26 systems, from NES and Game Boy to PS2, GameCube, Wii, 3DS, Dreamcast and arcade (FBNeo).

## 2.1.1: no more duplicate games

- Fixed games showing up two or three times. Android's shared storage ignores letter case, so `ROMs`, `Roms` and `roms` were all scanned as separate folders.
- Home now starts on its first tile (Continue) instead of jumping to Favorites when the library finishes loading.
- New screenshots everywhere, a [website](https://nyteryzer.github.io/RyzerOS/) and a nicer releases page.

## 2.1.0: 30 new features

**Play**
1. **Snake**, a mini-game with saved high scores (Tools).
2. **2048**, the other mini-game, also with high scores.
3. **Game Roulette**: a slot-machine reel spins through your games and you play whichever it lands on.
4. **Launch animation**: the box art zooms in before the game starts.
5. **"Continue playing?"** at startup offers your last game, along with your notes for it.

**Library**
6. **For You**: recommendations from the systems you play most and the games you rate highest.
7. **Smart collections** that fill themselves: Now Playing, Backlog, Top Rated, Never Played and New This Week.
8. **NEW badges** on games added in the last 7 days.
9. **Search everything**: Y finds games, Android apps and Ryzer screens in one place.
10. **ROM check (CRC32)** in any game's options, to spot a damaged file.
11. **Per-system backgrounds**: `RyzerOS/backgrounds/gba.jpg` shows behind your GBA list.

**Look**
12. **Home tile editor**: choose which Home tiles appear.
13. **Icon shapes** for the 3DS layout: rounded, circle, square or hexagon.
14. **Neon mode**: glowing outlines on every panel.
15. **Screen transitions**: screens slide in as they open.
16. **Binary clock**, a new top-screen clock style.
17. **Word clock** ("quarter past seven"), another new clock style.
18. **4 new live wallpapers**: fireflies, leaves, hearts and matrix.
19. **Seasonal effects**: snow in winter, petals in spring, fireflies in summer, leaves in autumn and hearts on Valentine's Day.
20. **Photo-frame screensaver**, using your pictures in `RyzerOS/photos`.
21. **Custom boot message**.
22. **5 unlockable bonus themes** (Bronze, Silver, Gold, Platinum, Ryzer Legend) that you earn with milestones.

**Tools** (a new Home tile, toolbar button and Settings entry)
23. **Play calendar**: a month view of the days you played, shaded by how long.
24. **Share my stats**: makes a picture card of your stats and opens the share menu.
25. **Screenshots** of Ryzer, from the Tools or Quick menu.
26. **Stopwatch and timer**, with laps; the timer sends a notification when it finishes.
27. **Controller test**: every button, stick and trigger, live.
28. **Battery info**: charge, temperature, voltage, current and health.
29. **System brightness** control and a **bedtime reminder**.
30. **What's New** and **Help & tips** screens.

## 2.0.0: the 3DS-style redesign

- **New 3DS-style Home** (default): the top screen shows a big floating banner for the selected item, with your profile, the clock, the date and notifications. The bottom screen has a toolbar (Settings, Theme Studio, Notifications, Stats, Search, Swap, Quick menu, Profile) above a sideways-scrolling grid of icons. Ryzer's glow, colour bands and themes are all still there. The Ribbon and Grid layouts are one setting away (Personalize → Look & feel → Home layout).
- **Theme Studio**, a full designer:
  - all 12 colours, picked from a palette or fine-tuned by hue, saturation and brightness
  - 10 background patterns, plus the theme's own live wallpaper, picture, picture dimming and font
  - panel opacity (glass), tile style, corner roundness, text size and particles
  - a readability check with one-press auto-fix, random palettes, and copying another theme as a starting point
  - share codes that friends can import
- **Notification centre**: your Android notifications in Ryzer, with slide-down banners, an unread badge, open, dismiss, clear all and do not disturb. They also appear on the Now Playing screen while you play. Switch it on once under Settings → Notifications → START → Allow notification access.
- **Screen swap button**: L3 or R3 swaps the two screens instantly. You can also set any other button (Settings → Display & dual screen → Swap button) or use the toolbar or quick menu.
- **Live wallpapers**: aurora, starfield, bubbles, rain, snow and waves, tinted by your theme, with adjustable speed.
- **Profile**: your name and picture on the top screen and toolbar.
- **More menus**: Personalize, Notifications, Profile and Notification settings, plus swap and do not disturb in the quick menu.

## 1.2.0: dual-screen play and photo themes

### Now Playing on the second screen

On dual-screen handhelds (RG DS, AYN Thor, AYANEO Pocket DS, Retroid Dual), **single-screen systems** such as GBA, SNES, PSP, PS1, N64 and GameCube open the game on one screen. The other screen becomes a **Now Playing** touch panel showing:
- box art, title, system and emulator
- a live session timer, total play time and time left under your daily limit
- the clock and battery
- touch controls: volume, mute, favorite, rating, status, emulator controls, your notes, break reminder, screen off, and back to Ryzer

DS and 3DS games still get both screens. If games open on the wrong screen, switch **Settings → Display & dual screen → Single-screen games open on**.

### 20 more features

1. **Photo themes**: pick any picture from your gallery and Ryzer builds a full theme from its colours, with the photo as the background (Themes → START, or Look & feel)
2. **Glass panels**: see-through panels over wallpapers and photo themes
3. **Box-art colours**: panels take on the colours of the selected game's art
4. **System colours**: the accent colour matches the system you're on
5. **RGB mode**: slowly cycling rainbow accents
6. **Night light**: a warm filter for night-time play
7. **Custom system tiles**: your own picture for any system (`RyzerOS/tiles/gba.png`)
8. **Grid Home layout** as an alternative to the console ribbon
9. **Menu music** from your own songs in `RyzerOS/music`, paused during games
10. **Sound packs**: Classic, Chiptune or Soft
11. **Greeting with your name** on the top screen
12. **Game of the Day** tile, favouring games you haven't played
13. **Pin games to Home**
14. **Session history**: your last 100 sessions in Stats
15. **Game notes** (codes, where you left off), also shown on Now Playing
16. **Break reminder** on the Now Playing screen
17. **Daily play limit**, enforced in kid mode
18. **Emulator controls cheat sheets** (how to open each emulator's menu and save states; editable in `RyzerOS/hotkeys.json`)
19. **Swipe gestures** on the touch screens
20. **Boot animation styles**: Classic, Glitch or Minimal

Also: a **recently played shelf** on the top screen.

## 1.1.1: games launch again

- Fixed "*emulator* refused to launch" when opening games in PPSSPP, DraStic, Azahar and others. Ryzer now hands ROMs to emulators the way each one expects, tries several methods, and saves the reason to `RyzerOS/crash.txt` if all of them fail.
- New setting: **Settings → Emulators → How games are opened**.

## 1.1.0: crash fix and stable downloads

- Fixed a crash on start on some devices (including the RG DS).
- Added a crash reporter: if Ryzer closes, the error is shown on the next start and saved to `RyzerOS/crash.txt`.
- Releases now always have the same file names, so `releases/latest/download/RyzerOS.apk` always gets the newest version.

## 1.0.0: first release

The Android edition for stock-OS handhelds, with Android 6+ support. It included:

**Library**
1. **Collections**: make your own lists (e.g. "Couch co-op"), each with its own Home tile
2. **Hide games** you don't want to see, plus a "Show hidden games" switch
3. **Per-game emulator**: pick a different emulator for one game
4. **Sort** by name, last played, most played, rating, file size or recently added
5. **Filter** by favorites, never played, or completion status
6. **Rename games** (a display name only; the file is untouched)
7. **Star ratings** from 1 to 5
8. **Completion status**: Backlog, Playing, Beaten or Completed
9. **Most Played** list and Home tile
10. **Recently Added** list and Home tile
11. **Random pick** from any list (a system, a collection or favorites)
12. **Grid view** with box art (press SELECT in any game list)
13. **Duplicate finder** for the same game found more than once
14. **Storage by system**: how much space each system's games use
15. **Delete ROM** from the game's options, with a confirmation

**Stats**
16. **Play stats**: total time, launches and your top games
17. **7-day activity chart**
18. **Day streak** counter
19. **14 milestones** to unlock (e.g. "Marathon": 3 hours in one day)
20. **Session summary** after each game ("You played Kirby for 42m")

**Look & feel**
21. **Screensaver**: drifting box art and a clock, with the screen dimmed
22. **Wallpapers**: put images in `RyzerOS/wallpapers`
23. **Theme of the day** or a **random theme** on every start
24. **Day / night themes** that switch automatically
25. **5 fonts** and **3 interface sizes**
26. **Home layout**: order systems (A-Z, most games, recently played) and hide the ones you don't use

**Device**
27. **Quick menu (L + R)** from anywhere: volume, mute, brightness, Wi-Fi, Bluetooth, free memory
28. **Vibration** on button presses
29. **Battery saver**: lighter menus below 20%, with warnings at 15% and 5%
30. **Kid mode**: hides settings, Apps and file actions behind a PIN

Also included: settings **backup and restore**, an **analog clock** style for the top screen, and **store links** for missing emulators.

The Linux edition (ROCKNIX, Knulli, muOS, ArkOS) shipped alongside it. See [docs/LINUX.md](docs/LINUX.md).
