# GolemUtils 3.1.6-fabric — Patch Notes

GolemUtils for Minecraft 26.2 (Fabric).

## General
- New settings screen: `/golemutils` (or Mod Menu) opens it.
  - Dark panel with a category sidebar: General, HUD, Statue Text, Prefire Spots, Aim Helper, Aim Lock, Boss Bar, Loot Tracker, Tracker Lines, Alerts, Utilities, Dragon.
  - Groups can be collapsed by clicking their header. Every setting shows its description.
  - Search box at the top (Ctrl+F, or just start typing) searches every category.
  - Switches, sliders, selectors (left click next, right click back), hex color fields and Move / Test buttons.
  - Changes apply right away and are saved when you close it with ESC.
  - YACL is no longer needed. Your old settings carry over.

## New: Prefire
Everything is under `/golemutils prefire`, and the settings are in **Prefire Spots** and **Aim Helper**.

### Prefire spots
- `/golemutils prefire set [spot]` saves the block you stand on as the prefire spot for a statue. Without a spot name it uses the Golem's current location.
- `clear [spot]` removes one spot, `clearall` removes all of them, and `list` shows every saved spot.
- The floor block you need to stand on is highlighted, with a "PREFIRE" label above it. Color and the "only show at Stage 4/5" option are in settings.

### Golem spawn point
- The mod records where the Golem appears for each statue, automatically, the first time you see it spawn.
- `/golemutils prefire mark [spot]` saves the point you're looking at instead. `unmark [spot]` removes it.

### Suggested spots
- `/golemutils prefire suggest [spot]` finds spots a few blocks away from the spawn (away from the crowd), where an arrow arc can reach the spawn without hitting blocks.
- Click **[Save]**, **[Next]** or **[Cancel]** in chat, or use `accept`, `next` or `cancel`.
- **Prefire distance from spawn** sets how far away the suggestions should be (default 8).

### Auto prefire spot
- Turn it on with `/golemutils prefire auto` or in settings.
- Within 30 blocks of the statue the Golem is currently at, its prefire spot shows at any stage. Your saved spot is used if you have one; otherwise the best spot is picked automatically, labelled "PREFIRE (auto)".

### Aiming help
- A cyan **AIM** cube in the sky shows where to look so your arrows fall on the Golem spawn. It's recalculated from wherever you stand.
- The predicted **arrow arc** is drawn from you to the spawn point.
- A **HUD aim helper** under the crosshair shows how far to turn (e.g. `Aim ↑0.8° →0.3°`) and turns green at "Aim OK". The arrow flight time shows below it.
- **Arrow speed** setting: the aim uses Minecraft 1.8.9 arrow physics. Raise it if arrows land short, lower it if they land long.

### Stage 5 shoot timer
- Shows "Ragnarock in Xs", then "RAGNAROCK – shoot in Xs", then "SHOOT!".
- **Start shooting** sets when SHOOT begins (default 7s before spawn). The Ragnarock cue comes 3s earlier.
- "(lands early)" warns when arrows fired now would land before the Golem spawns.

### Aim lock
- Turn it on in **Aim Lock** or with `/golemutils prefire lock`. It locks your mouse only once you're holding one of your **lock items** and aiming at the prefire angle. Left and right click still work.
- No item is built in, you add them yourself:
  - In the settings: **Aim Lock → Items**. Type an ID and press Add, or click **Add held** while holding the item.
  - Or with commands: `/golemutils prefire lock add [id]` (no ID = the item you're holding), `lock remove <id>`, `lock list`.
  - IDs are the SkyBlock ID (e.g. `TERMINATOR`) or a Minecraft ID (e.g. `minecraft:bow`). Case doesn't matter.
- **Unlock before spawn** sets how long before the Golem spawns the lock lets go so you can move (0–10s, default 1.0s).
- It also releases when you switch items or your angle drifts more than 1°. The on/off setting is now saved between restarts.
- ⚠ It changes your mouse input. Use it at your own risk.

## New: Golem spawn alert
- **Alerts → Before Spawn**: an alert a set number of seconds before the Golem spawns (default 10).
- The chat message, title and sound can each be turned on or off. The sound has its own volume and a test button.

## Fixes
- **Epic and Legendary Golem pet drops** weren't counted in the loot tracker. Fixed.
- **Golem and Dragon fight time / DPS** saying "spawn time unknown":
  - Chat messages sent as several lines at once are now read correctly.
  - If the spawn message is still missed, the timer starts when the Golem's name tag or the Dragon appears. This only applies to fresh spawns, so joining a lobby mid-fight still says unknown instead of showing a wrong time.

## Performance
- Entities are scanned once per tick and shared by every feature, and only named armor stands are checked.
- The prefire spot search simulates far fewer arrow arcs, which removes most of the lag spike near the statue.
- The bossbar no longer reads the sidebar every frame.
- End / Dragon's Nest detection runs once per second instead of 5 times.
- HUD color formatting is cached instead of redone every frame.
