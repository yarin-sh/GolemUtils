# GolemUtils 1.0.0 — First Release

The first release of GolemUtils, a mod for players who grind the End Stone Protector in Hypixel SkyBlock. Made for Minecraft 26.2 (Fabric).

## Golem tracking
- Finds which of the six statues the Golem is at, and its stage, as soon as you're in The End.
- HUD texts for the Golem location, stage, the countdown to spawn and the time since Stage 4.
- A "GOLEM" label above the active statue, visible through walls.
- A boss bar with a spawning animation and health numbers.
- Titles and sounds for Stage 4 and Stage 5.
- **Golem spawn alert** (**Alerts → Before Spawn**): an alert a set number of seconds before the Golem spawns (default 10). The chat message, title and sound can each be turned on or off. The sound has its own volume and a test button.
- A warning when the lobby is old enough that it might restart before the Golem spawns.

## After the fight
- Chat messages with the fight time, your DPS (hover for the top 3) and the spawn delay.
- Drop quality: shows which rare drops your placement, damage and Zealot contribution allow.
- Click a player's name in the leaderboard to `/pv` them.
- The fight timer still works if the spawn message is missed: it starts when the Golem's name tag appears. If you join a lobby mid-fight, it says "unknown" instead of showing a wrong time.

## Loot tracker
- An on-screen tracker for kills, last hits, damage, DPS, placements, fight times, Zealots, Runecrafting XP, Bits, End Stone Roses, Enchanted End Stone, Crystal Fragments, Epic and Legendary Golem pets, and Tier Boost Cores.
- Drop rates and "time since last" for the rare drops, plus a title on screen when you get one.
- `/golemutils loottracker` shows your stats and history, and lets you edit or reset any value.

## Settings
- `/golemutils` (or the Mod Menu button) opens the settings screen.
  - A dark panel with a category sidebar: General, HUD, Statue Text, Prefire Spots, Aim Helper, Aim Lock, Boss Bar, Loot Tracker, Tracker Lines, Alerts, Utilities, Dragon.
  - Click a group's header to collapse it. Every setting shows a description.
  - A search box at the top (Ctrl+F, or just start typing) searches every category.
  - Switches, sliders, selectors (left click for next, right click for back), hex color fields, and Move / Test buttons.
  - Changes apply right away and are saved when you close the screen with ESC.
- A purple look across the settings screen, the Edit HUD screen and chat messages (#6a329f, #601f9e, #522081).
- `/gu` is a short alias for `/golemutils`, e.g. `/gu prefire suggest`.

## Edit HUD
- Open it with `/golemutils move`, the **Edit HUD** button at the top of the settings, or any **Move** button in the settings.
- Shows every HUD text at once, with example text for ones that aren't showing right now.
- Drag to move. Drag the corner handle or scroll over a text to resize it. Right-click resets the size.
- Click the eye button at a text's top-right corner to hide or show it. Hidden texts stay greyed out in the editor.
- Snaps to the middle of the screen, and the arrow keys nudge the last clicked text by one pixel.
- **Save** (or ESC) keeps your changes. **Discard** puts everything back the way it was when you opened the editor.

## Prefire
Everything is under `/golemutils prefire`, and the settings are in **Prefire Spots** and **Aim Helper**.

### Prefire spots
- `/golemutils prefire set [spot]` saves the block you're standing on as the prefire spot for a statue. If you don't give a spot name, it uses the statue the Golem is at right now.
- `clear [spot]` removes one spot, `clearall` removes all of them, and `list` shows every saved spot.
- The block you need to stand on is highlighted, with a "PREFIRE" label above it. You can change the color and choose to only show it at Stage 4 or 5 in the settings.

### Golem spawn point
- The mod records where the Golem appears for each statue, automatically, the first time you see it spawn.
- `/golemutils prefire mark [spot]` saves the point you're looking at instead. `unmark [spot]` removes it.

### Suggested spots
- `/golemutils prefire suggest [spot]` finds spots a few blocks away from the spawn (away from the crowd) where an arrow arc can reach the spawn without hitting blocks.
- Click **[Save]**, **[Next]** or **[Cancel]** in chat, or use `accept`, `next` or `cancel`.
- **Prefire distance from spawn** sets how far away the suggestions should be (default 8).
- Fast enough to run right next to the statue without a lag spike.

### Auto prefire spot
- Turn it on with `/golemutils prefire auto` or in the settings.
- Within 30 blocks of the statue the Golem is at, its prefire spot shows at any stage. Your saved spot is used if you have one. If you don't, the best spot is picked automatically and labelled "PREFIRE (auto)".

### Aiming help
- A cyan **AIM** cube in the sky shows where to look so your arrows fall on the Golem spawn. It updates from wherever you stand.
- The predicted **arrow arc** is drawn from you to the spawn point.
- A **HUD aim helper** under the crosshair shows how far to turn (e.g. `Aim ↑0.8° →0.3°`) and turns green at "Aim OK". The arrow's flight time shows below it.
- **Arrow speed** setting: the aim uses Minecraft 1.8.9 arrow physics. Raise it if arrows land short, and lower it if they land long.

### Stage 5 shoot timer
- Shows "Ragnarock in Xs", then "RAGNAROCK – shoot in Xs", then "SHOOT!".
- **Start shooting** sets when the SHOOT cue starts (default 7s before spawn). The Ragnarock cue comes 3s earlier.
- "(lands early)" warns you when arrows fired now would land before the Golem spawns.

### Aim lock
- Turn it on in **Aim Lock** or with `/golemutils prefire lock`. It only locks your mouse while you're holding one of your **lock items** and aiming at the prefire angle. Left and right click still work.
- There are no lock items by default, so you add your own:
  - In the settings: **Aim Lock → Items**. Type an ID and press Add, or click **Add held** while holding the item.
  - Or with commands: `/golemutils prefire lock add [id]` (no ID = the item you're holding), `lock remove <id>`, `lock list`.
  - IDs can be a SkyBlock ID (e.g. `TERMINATOR`) or a Minecraft ID (e.g. `minecraft:bow`). Case doesn't matter.
- **Unlock before spawn** sets how long before the Golem spawns the lock lets go, so you can move (0–10s, default 1.0s).
- It also lets go when you switch items or your aim drifts more than 1°. Whether it's on is remembered between restarts.
- ⚠ It changes your mouse input. Use it at your own risk.

### Arrow calibration
- `/golemutils prefire calibrate` starts recording your own arrows. Stand still and shoot high arcs at open, flat ground, and let the arrows land and come to rest.
- After each shot, chat shows the launch speed, each arrow's angle compared to your aim (the Terminator's 3-arrow spread), and how far it landed from the prediction.
- Run it again to stop and see a summary with an **[Apply]** button that sets the arrow speed for you. With 3 or more landings it uses where the arrows actually landed (more reliable). Otherwise it uses the launch speed.
- **[Apply]** also sets the **Side arrow angle** when shots with 3 arrows were measured.
- `calibrate status` shows the summary again, `calibrate apply` applies it, and `calibrate reset` clears the shots.
- Read-only: it only watches arrows your client already sees.

### All 3 Terminator arrows
- Settings in **Prefire Spots → Finding Spots**: **Aim for all 3 Terminator arrows** (on by default) and **Side arrow angle** (default 5.5°, measured).
- The side arrows land further to the side the further you stand from the spawn. With this setting on, suggested and auto spots favour distances where all 3 arrows land inside the Golem's hitbox (about 6 blocks or closer at 5.5°), and the side arcs must be clear of blocks too.
- Suggestions in chat say "all 3 arrows hit" or "side arrows miss".
- The two side arcs are drawn next to the main arc, slightly dimmer.
- The Golem's hitbox is assumed to be the same as an iron golem's (1.4 blocks wide). That hasn't been confirmed.

## Dragon
- A countdown to the Dragon spawn, with a delay message.
- The Dragon fight time and your DPS (top 3 on hover) in chat. Like the Golem timer, it still starts if the spawn message is missed.

## Built to be light
- Entities are scanned once per tick and shared by every feature.
- The boss bar, End detection and HUD colors are cached, so they don't cost anything per frame.
