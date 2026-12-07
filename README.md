# GolemUtils

A client-side Fabric mod for **Hypixel SkyBlock** players who grind the **End Stone Protector** (the "Golem") in The End. It finds which statue the Golem is growing at and what stage it's at, counts down to the spawn, helps you prefire it with arrows, and tracks your fights and drops. It also has a few helpers for Dragon fights.

> Minecraft **26.2** · Fabric Loader **0.20.1+** · Fabric API · Java **25**

---

## Features

### Golem tracking
- **Location and stage scanner.** Checks all six statues (Left, Middle Front, Middle Center, Middle Behind, Right Front, Right Behind) and works out the stage (1–5) from the blocks on each statue. Turns on automatically in The End and in Dragon's Nest. You can choose how often it scans (1–15 times a second).
- **HUD texts:** Golem location, stage, a countdown to the spawn, and a "time since Stage 4" timer.
- **Floating "GOLEM" label** above the active statue, visible through walls. It can grow with distance, and you can set its color, background and offset.
- **Boss bar** for the Golem, with a spawning progress animation and health numbers.
- **Alerts:** a title and sound for Stage 4 and Stage 5, plus an optional alert a set number of seconds before the spawn (chat, title and sound can each be on or off).
- **Restart warning.** Warns you when a lobby is old enough that it might restart before the Golem spawns, and plays a sound for scheduled reboot and game update notices.

### After the fight
- Chat messages with the **fight time**, **your DPS** (hover to see the top 3), and the **spawn delay**.
- **Drop quality:** works out your loot quality from your place, damage and Zealot contribution, and shows which rare drops (Tier Boost Core, Legendary or Epic Golem pet) you could have gotten.
- **Clickable names:** click a player's name in the leaderboard or the final-blow message to `/pv` them.

### Loot tracker
An on-screen panel that tracks kills, last hits, damage and DPS, your placements, fight / delay / since-Stage-4 times, Zealots, Runecrafting XP, Bits, End Stone Roses, Enchanted End Stone, Crystal Fragments, Epic and Legendary Golem pets, and Tier Boost Cores. It shows rates and "time since last" for the rare drops. Every line can be turned on or off, and rare drops show a title on screen.

**Copy drops** *(off by default)*. Turn it on separately for Tier Boost Cores, Legendary Golem pets and Epic Golem pets. When you get that drop, a line like `RNG DROP! Tier Boost Core #3 (2d 3h 4m 5s since the last one)` is copied to your clipboard, ready to paste.

### Prefire tools
- **Prefire spots.** Save the block you stand on for each statue and it gets highlighted, with a `PREFIRE` label.
- **Spawn point recording.** The mod records where the Golem actually appears for each statue, either automatically the first time you see it spawn, or by hand with `mark`.
- **Spot suggestions.** Finds places to stand a set distance from the spawn, where an arrow arc reaches the spawn point without hitting blocks. It can prefer spots where **all three Terminator arrows** hit.
- **Auto prefire spot.** Shows the best spot (or your saved one) whenever you're within 30 blocks of the active statue.
- **Aim helper.** A marker in the sky shows where to look, along with the predicted arrow arc (and the side arrows' arcs). Under your crosshair it shows how far to turn (`Aim ↑0.8° →0.3°`) and the arrow's flight time.
- **Stage 5 shoot timer:** "Ragnarock in Xs", then "RAGNAROCK – shoot in Xs", then "SHOOT!", with a warning when arrows would land too early.
- **Measured defaults.** The arrow speed (3.0) and the Terminator side arrow angle (5.5°) were measured with real arrows on Hypixel, so the aim works without any setup.
- **Aim lock** *(off by default)*. Holds your mouse on the prefire angle while you hold one of your chosen items. Left and right click still work.

> ⚠️ **Aim lock changes your mouse input.** Hypixel's rules restrict mods that aim or move for you. Using it is at your own risk.

### Dragon
- A countdown to the Dragon spawn, with a delay message.
- The Dragon fight time and your DPS (top 3 on hover), sent in chat.

### Settings and HUD editor
- **`/golemutils`** opens the settings screen. It has a category sidebar, collapsible groups, search (Ctrl+F or just start typing), switches, sliders, color fields, and **Test** buttons for sounds. Changes apply right away and are saved when you close the screen.
- **`/golemutils move`** opens the **Edit HUD** screen. Drag texts to move them, drag the corner or scroll to resize, and click the eye icon to hide or show one. It snaps to the middle of the screen, and the arrow keys nudge the selected text by a pixel. **Save** keeps your changes and **Discard** undoes them.
- If **Mod Menu** is installed, its "Configure" button opens the same settings screen.

---

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/) for Minecraft **26.2**.
2. Put **Fabric API** in your `mods` folder.
3. Download the latest `golemutils-<version>.jar` from [Releases](https://github.com/yarin-sh/GolemUtils/releases/latest) and put it in your `mods` folder. (Or [build it yourself](#building).)
4. *(Optional)* Add **Mod Menu** to get a settings button in the mod list.
5. Start the game, join SkyBlock, and run `/golemutils`.

---

## Commands

`/gu` works the same as `/golemutils`. Tab completion works for every argument.

| Command | What it does |
|---|---|
| `/golemutils` | Opens the settings |
| `/golemutils move` | Opens the Edit HUD screen |
| `/golemutils help` | Shows the help menu |
| `/golemutils lootcalc <place> <yourDamage> <firstPlaceDamage> <contribution>` | Works out your loot quality |

**Loot tracker**

| Command | What it does |
|---|---|
| `/golemutils loottracker stats` | Prints all stats in chat |
| `/golemutils loottracker history <item> [page]` | History for damage, dps, position, sinces4time, delaytime, fighttime or a pet / core |
| `/golemutils loottracker add\|set <item> <count>` | Changes a counter by hand |
| `/golemutils loottracker reset <all\|item>` | Resets one stat, or all of them |

**Prefire.** `[spot]` is one of `left`, `middlefront`, `middlecenter`, `middlebehind`, `rightfront`, `rightbehind`. If you leave it out, the statue the Golem is at right now is used.

| Command | What it does |
|---|---|
| `/golemutils prefire set [spot]` | Saves the block you're standing on as the prefire spot |
| `/golemutils prefire clear [spot]` / `clearall` | Removes one spot / all spots |
| `/golemutils prefire list` | Lists your saved spots |
| `/golemutils prefire mark [spot]` / `unmark [spot]` | Saves / removes the Golem spawn point (the point you're looking at) |
| `/golemutils prefire suggest [spot]` | Finds spots to stand with a clear arrow arc |
| `/golemutils prefire next` / `accept` / `cancel` | Shows the next suggestion / saves it / removes the suggestions |
| `/golemutils prefire auto` | Turns the auto prefire spot on or off |
| `/golemutils prefire lock` | Turns the aim lock on or off |
| `/golemutils prefire lock add [id]` / `remove <id>` / `list` | Edits the lock items (`add` with no ID adds the item you're holding) |

**Sound tests:** `/cstage4test`, `/cstage5test`, `/creboottest`, `/cupdatetest`

---

## Where your data is saved

Everything is saved in `.minecraft/config/golemutils/`:

- `settings.json` holds all your settings.
- `data.json` holds HUD positions, loot tracker stats and history, prefire spots and recorded Golem spawn points.

---

## Building

You'll need **JDK 25**.

```bash
# Windows
gradlew.bat build
# macOS / Linux
./gradlew build
```

The mod jar ends up in `build/libs/`.

The project uses Fabric Loom with Gradle 9.8. Mod Menu is only needed to compile. Versions are set in `gradle.properties`.

---

## Notes

- This is a client-only mod. It only reads what your client already shows you (blocks, entities, chat, scoreboard, tab list) and doesn't send anything to the server. The one exception is aim lock, which blocks your mouse movement while it's active.
- The prefire aim uses Minecraft 1.8.9 arrow physics, so it's an estimate. The defaults were measured on Hypixel; use the arrow speed setting to fine-tune it if your arrows land short or long.
- The Golem's hitbox is assumed to be the same size as an iron golem's, but that hasn't been confirmed.
- See [`PATCHNOTES.md`](PATCHNOTES.md) for what changed in each version.

## License

[MIT](LICENSE) © 2026 Yarin Shmuely | j4cy
