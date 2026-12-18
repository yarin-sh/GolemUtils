# Next update (not released yet)

- **Minecraft 26.3** support (this version only runs on 26.3).
- **Ceiling check for prefire spots:** the arrow arc now keeps a safety margin free around it (above, below and to the sides), so suggested and auto spots avoid ceilings and wall edges the arrow could clip. Change it with **Combat → Prefire spots → Arc safety margin** (default 0.3 blocks).
- If your saved prefire spot's arc hits a block, its label turns red and says **arc blocked!**
- If the arc from where you stand hits a block, it turns red, the spot it hits is marked, and the aim hint says **Arc blocked!**
- **Prefire spot range** (Combat → Prefire spots): the prefire box only shows while you are within this many blocks of it (default 30). Your saved spot used to show from any distance.
- **Aim lock range** (Combat → Aim lock): the lock only engages while you stand within this many blocks of the Golem spawn point (default 15, up to 20). It used to engage anywhere, e.g. while shooting the Dragon.
- **Sliders:** scroll over a slider to change it by one step, or click its number to type a value.
- Setting descriptions now show on top of everything instead of being cut by the rows behind them.
- **NEW PERSONAL BEST!** messages no longer cut Hypixel's "END STONE PROTECTOR DOWN!" message in two: they now come right after it, with one sound.

# GolemUtils 1.1.1

- **Loot Tracker → Golem Stats lines** is shorter: only the main lines show (kills, since last kill, last hit %, avg DPS, Runecrafting XP, the four rare drops, highest damage and DPS). The other 28 sit behind a **▸ more** chip, which also says how many of them are on.
- Shorter line names, e.g. "Since last kill", "Last hit %", "Core: last drop", "Epic pet %". Fixed the "Enstone Rose" typo.
- **Aim lock status** ("Aim lock armed" / "AIM LOCKED") is a normal HUD text now: move it with `/gu move`, or hide it with **Combat → Aim lock → Show aim lock status**. It starts under the crosshair like before.
- **Aim hint** ("Aim ↑ ↓ → ←" and "Arrow flight") is a movable HUD text too: move it with `/gu move`, hide it with **Combat → Aim helper → Show aim hint**, or hide only the flight time with **Show arrow flight time**.

# GolemUtils 1.1.0

## Cleaner settings
- 8 categories instead of 13: **General**, **HUD**, **Loot Tracker** (now with the Golem Stats lines), **Sounds and Alerts** (drop sounds and alerts), **Combat** (prefire spots, aim helper, aim lock), **Statue and Boss Bar**, **Dragon** and **Utilities**.
- Every option is one line. Its description shows when you rest the mouse on it.
- Extra options fold out under the **▸** arrow of the option above them, and only while that option is on. Options of features that are off stay hidden.
- Golem Stats lines, drop titles and copy drops are small toggle chips instead of long lists.
- Each sound switch has its sound and a **Test** button in the same row; volume and pitch are under its arrow.
- Text size and alignment moved to **Edit HUD** (drag the corner or scroll to resize, click the new **≡** button next to the eye to switch Left / Center / Right). The separate **Move** buttons are gone; use **Edit HUD** at the top.
- Your settings carry over. Texts whose shadow, box or border were different from the new shared style keep theirs as their **Own style**.

## Drop sounds
- New **Drop sounds** (in **Sounds and Alerts**): a separate sound for each drop (Tier Boost Core, Legendary Golem Pet, Epic Golem Pet, Crystal Fragment, Enchanted End Stone, End Stone Rose).
- Each one has an on/off switch, a choice of 19 sounds, volume, pitch and a **Test** button. The rare drops are on by default, the common ones off.

## Protection VII Book
- Hypixel added a Protection VII Book to the Golem loot table, so the loot tracker now tracks it like the other rare drops: count, time since the last one and drop rate (**Loot Tracker → Golem Stats lines**).
- It gets a title, a chat message, a drop sound (on by default) and an optional **Copy Drops** switch, like the other rare drops.
- `/gu loottracker` history, add, set and reset work with `protectionbook`.
- It's shown in animated **chroma** text (a soft rainbow that flows along the name) in the loot tracker, and in rainbow colors in its title and chat message.

## Personal bests
- Tracks your **highest damage**, **highest DPS**, **fastest fight**, **best leaderboard position** and **highest loot quality** (loot quality needs Drop Quality on).
- Beating one says `NEW PERSONAL BEST!` in chat with the old value, and plays a sound. Both can be turned off, and the sound is configurable (**Loot Tracker → Personal bests**). Your very first result is saved without an announcement.
- Bests are filled in from your existing loot tracker history the first time you start this version.
- `/gu pb` lists them with the date each was set. `/gu pb reset <kind/all>` clears them, or use the **Reset personal bests** button in **Loot Tracker → Personal bests** (click it twice to confirm).
- Each can be shown in the loot tracker (**Loot Tracker → Golem Stats lines**). Highest Damage and Highest DPS are on by default.
- `/gu loottracker reset all` also clears personal bests.

## HUD styles
- **HUD → Style for all texts** has **Text shadow** (on by default), **Background box** and **Border** (both off) for every HUD text at once. A text can use its own instead: open its arrow and turn on **Own style**.
- **Text shadow** is now drawn by GolemUtils instead of Minecraft (whose shadow is just a darker copy of the text, so it was almost invisible on dark purple text). The arrow next to **Text shadow** has its **color**, **opacity**, **offset** and **blur** (blur spreads it into a soft shadow; offset 0 with blur makes a glow).
- **Text opacity** (in **HUD → Style for all texts**) makes every HUD text see-through (100% = solid).
- **Border** draws a thin outline around the text; its arrow has the **Border color** (accent purple by default). The arrow next to **Background box** has the **Background opacity**.
- **Color picker**: click any color swatch in the settings to open it. Saturation / brightness square, hue bar, and presets (the GolemUtils purples plus a few common colors). The hex field still works.

## New Golem Stats layout
- The loot tracker is now a table: names on the left, values lined up in a right-hand column, and a centered title.
- Thin lines split it into three parts: your stats, rare drops, and personal bests.
- Each rare drop shows its drop rate (dimmed) next to its count, e.g. `0.6%  7`, with a short line below for the time since the last one (`last 4d 2h ago`). The **Tracker Lines** switches still choose what shows.
- Names in the table use the new **Label color** (under the Golem Stats arrow) (accent purple by default). Rarity colors are kept.
- `/gu loottracker stats` in chat keeps the old list format.

## Purple HUD by default
- HUD texts and the statue text now default to light purple (#b48edb). The loot tracker (Golem Stats) defaults to the darker purple (#6a329f).
- **Highlight values** (on by default): the part after the colon (numbers, times, names) is drawn in pale lavender (#e2d1f7). Its color is under the arrow next to it.
- Rare drop names keep their in-game rarity colors.
- If your text colors were still on the old default green (or the loot tracker on the light purple default), they switch to the new defaults once. Colors you picked yourself stay as they are.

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
- **Copy drops** (**Loot Tracker → Copy Drops**): one switch each for Tier Boost Core, Legendary Golem Pet and Epic Golem Pet (all off by default). When you get that drop, a line like `RNG DROP! Tier Boost Core #3 (2d 3h 4m 5s since the last one)` is copied to your clipboard, ready to paste. Chat tells you what was copied. The "since the last one" part is left out when there's no earlier drop on record.
- `/golemutils loottracker` shows your stats and history, and lets you edit or reset any value.

## Settings
- `/golemutils` (or the Mod Menu button) opens the settings screen.
  - A dark panel with a category sidebar: General, HUD, Statue Text, Prefire Spots, Aim Helper, Aim Lock, Boss Bar, Loot Tracker, Tracker Lines, Alerts, Utilities, Dragon.
  - Click a group's header to collapse it. Every setting shows a description.
  - A search box at the top (Ctrl+F, or just start typing) searches every category.
  - Switches, sliders, selectors (left click for next, right click for back), hex color fields, and Move / Test buttons.
  - Changes apply right away and are saved when you close the screen with ESC.
- A purple look across the settings screen, the Edit HUD screen and chat (#6a329f, #601f9e, #522081). Every chat message and chat hover uses shades of purple: light purple for text, pale lavender for values and a brighter purple for titles and buttons. Green and red still mark on/off, and rare drops keep their rarity colors.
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
- **Arrow speed** setting: the aim uses Minecraft 1.8.9 arrow physics. The default (3.0) and the side arrow angle (5.5°) were measured with a Terminator on Hypixel, so no setup is needed. Raise it if arrows land short, and lower it if they land long.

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

### All 3 Terminator arrows
- Settings in **Prefire Spots → Finding Spots**: **Aim for all 3 Terminator arrows** (on by default) and **Side arrow angle** (default 5.5°, measured on Hypixel).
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
