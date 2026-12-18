package com.golemutils.config;

import com.golemutils.GolemUtils;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * All user settings with their names, categories and defaults.
 * Stored as {@code config/golemutils/settings.json}.
 *
 * <p>Field declaration order defines the order on the settings screen.
 */
public final class Settings {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("golemutils").resolve("settings.json");

	/** The live settings instance. */
	public static Settings INSTANCE = new Settings();

	/** Old default text color, replaced by {@link #TEXT} for settings saved before version 2. */
	private static final int GREEN = 0xFF00FF00;
	/** Default HUD text color (light brand purple). */
	public static final int TEXT = 0xFFB48EDB;
	/** Default loot tracker ("Golem Stats") text color: the darker brand purple (#6a329f). */
	public static final int LOOT_TEXT = 0xFF6A329F;
	/** Default color of the Golem Stats table names (the GolemUtils accent purple). */
	public static final int LABEL = 0xFF9B6BD1;
	/** Default HUD border color (the GolemUtils accent purple). */
	public static final int BORDER = 0xFF9B6BD1;
	/** Default color for values in HUD texts (pale lavender). */
	public static final int VALUE = 0xFFE2D1F7;
	/** Settings file format; see {@link #migrate()}. */
	private static final int CURRENT_VERSION = 4;

	/** Version of the saved settings (0 = saved before versions existed). */
	public int settingsversion = 0;
	private static final String[] ALIGN = {"Left", "Right", "Center"};

	// ---------------- General ----------------
	@Opt(name = "Overall", category = "General", sub = "Overall", desc = "Toggle the whole Module")
	public boolean overall = true;
	@Opt(name = "Location & Stage scan everywhere in End", category = "General", sub = "Scanning method",
			desc = "Faster but uses a bit more performance (recommended)")
	public boolean scaninend = true;
	@Opt(name = "Change scanning speed", category = "General", sub = "Scanning method",
			desc = "How many times per second the Golem statue is scanned",
			options = {"1 (pre 2.2.0 default)", "3 (new default)", "5 (recommended)", "10 (fast)", "15 (fastest)"})
	public int scanningrate = 1;

	// ---------------- HUD ----------------
	@Opt(name = "Text shadow", category = "HUD", sub = "Style for all texts", desc = "Draws a shadow behind every HUD text (texts with Own style use their own switch)")
	public boolean hudshadow = true;
	@Opt(name = "Shadow color", category = "HUD", sub = "Style for all texts", desc = "Color of the text shadow for texts that have Text shadow on", color = true, more = true)
	public int hudshadowc = 0xFF000000;
	@Opt(name = "Shadow opacity", category = "HUD", sub = "Style for all texts", desc = "How dark the text shadow is", min = 0, max = 100, suffix = "%", more = true)
	public int hudshadowopacity = 80;
	@Opt(name = "Shadow offset", category = "HUD", sub = "Style for all texts", desc = "How far the shadow is moved down and right, in pixels (0 = right behind the text, good with blur for a glow)", min = 0, max = 3, suffix = "px", more = true)
	public int hudshadowoffset = 1;
	@Opt(name = "Shadow blur", category = "HUD", sub = "Style for all texts", desc = "How far the shadow spreads out, in pixels (0 = sharp)", min = 0, max = 3, suffix = "px", more = true)
	public int hudshadowblur = 0;
	@Opt(name = "Background box", category = "HUD", sub = "Style for all texts", desc = "Draws a dark box behind every HUD text (texts with Own style use their own switch)")
	public boolean hudbg = false;
	@Opt(name = "Background opacity", category = "HUD", sub = "Style for all texts", desc = "How dark the background box is for texts that have one (default 40)", min = 0, max = 100, suffix = "%", more = true)
	public int hudbgopacity = 40;
	@Opt(name = "Border", category = "HUD", sub = "Style for all texts", desc = "Draws an outline around every HUD text (texts with Own style use their own switch)")
	public boolean hudborder = false;
	@Opt(name = "Border color", category = "HUD", sub = "Style for all texts", desc = "Color of the outline for texts that have Border on", color = true, more = true)
	public int hudborderc = BORDER;
	@Opt(name = "Text opacity", category = "HUD", sub = "Style for all texts", desc = "How see-through every HUD text is (100 = solid)", min = 10, max = 100, suffix = "%")
	public int hudtextopacity = 100;
	@Opt(name = "Same color for all texts", category = "HUD", sub = "Style for all texts", desc = "Gives every HUD text the color set under its arrow")
	public boolean colorforalltoggle = false;
	@Opt(name = "Color", category = "HUD", sub = "Style for all texts", desc = "The color every HUD text uses", color = true, more = true, parent = "colorforalltoggle")
	public int colorforalltext = TEXT;
	@Opt(name = "Highlight values", category = "HUD", sub = "Style for all texts", desc = "Draws the part after the colon (numbers, times, names) in the Value color")
	public boolean hudvalues = true;
	@Opt(name = "Value color", category = "HUD", sub = "Style for all texts", desc = "Color for the values when Highlight values is on", color = true, more = true)
	public int hudvaluec = VALUE;

	@Opt(name = "Golem Location", category = "HUD", sub = "Texts", desc = "Shows Golem location onscreen")
	public boolean glocation = true;
	@Opt(name = "Golem Location Alignment", category = "HUD", sub = "Texts", desc = "Alignment for Golem Location", options = {"Left", "Right", "Center"}, hidden = true)
	public int locationa = 0;
	@Opt(name = "Text size for Location", category = "HUD", sub = "Texts", desc = "Pick a Size (default 10)", min = 3, max = 50, hidden = true)
	public int locations = 10;
	@Opt(name = "Color for Location Text", category = "HUD", sub = "Texts", desc = "Pick a color!", color = true, more = true)
	public int locationc = TEXT;
	@Opt(name = "Own style", category = "HUD", sub = "Texts", desc = "Use its own shadow, box and border instead of the shared HUD style", more = true)
	public boolean locationownstyle = false;
	@Opt(name = "Text shadow", category = "HUD", sub = "Texts", desc = "Draws a shadow behind the Location text", more = true, parent = "locationownstyle")
	public boolean locationshadow = true;
	@Opt(name = "Background box", category = "HUD", sub = "Texts", desc = "Draws a dark box behind the Location text", more = true, parent = "locationownstyle")
	public boolean locationbg = false;
	@Opt(name = "Border", category = "HUD", sub = "Texts", desc = "Draws an outline (Border color) around the Location text", more = true, parent = "locationownstyle")
	public boolean locationborder = false;

	@Opt(name = "Golem Stage", category = "HUD", sub = "Texts", desc = "Shows Golem Stage onscreen")
	public boolean gstage = true;
	@Opt(name = "Golem Stage Alignment", category = "HUD", sub = "Texts", desc = "Alignment for Golem Stage", options = {"Left", "Right", "Center"}, hidden = true)
	public int stagea = 0;
	@Opt(name = "Text size for Stage", category = "HUD", sub = "Texts", desc = "Pick a Size (default 10)", min = 3, max = 50, hidden = true)
	public int stages = 10;
	@Opt(name = "Color for Stage Text", category = "HUD", sub = "Texts", desc = "Pick a color!", color = true, more = true)
	public int stagec = TEXT;
	@Opt(name = "Own style", category = "HUD", sub = "Texts", desc = "Use its own shadow, box and border instead of the shared HUD style", more = true)
	public boolean stageownstyle = false;
	@Opt(name = "Text shadow", category = "HUD", sub = "Texts", desc = "Draws a shadow behind the Stage text", more = true, parent = "stageownstyle")
	public boolean stageshadow = true;
	@Opt(name = "Background box", category = "HUD", sub = "Texts", desc = "Draws a dark box behind the Stage text", more = true, parent = "stageownstyle")
	public boolean stagebg = false;
	@Opt(name = "Border", category = "HUD", sub = "Texts", desc = "Draws an outline (Border color) around the Stage text", more = true, parent = "stageownstyle")
	public boolean stageborder = false;

	@Opt(name = "Golem Countdown", category = "HUD", sub = "Texts", desc = "Shows Golem Countdown to spawn")
	public boolean gcountdown = true;
	@Opt(name = "Golem Countdown delay message", category = "HUD", sub = "Texts", desc = "Sends message in chat for how long the Golem got delayed", more = true)
	public boolean gcountdowndelay = true;
	@Opt(name = "Golem Countdown Alignment", category = "HUD", sub = "Texts", desc = "Alignment for Golem Countdown", options = {"Left", "Right", "Center"}, hidden = true)
	public int gcountdowna = 0;
	@Opt(name = "Text size for Golem Countdown", category = "HUD", sub = "Texts", desc = "Pick a Size (default 10)", min = 3, max = 50, hidden = true)
	public int gcountdowns = 10;
	@Opt(name = "Color for Golem Countdown Text", category = "HUD", sub = "Texts", desc = "Pick a color!", color = true, more = true)
	public int gcountdownc = TEXT;
	@Opt(name = "Own style", category = "HUD", sub = "Texts", desc = "Use its own shadow, box and border instead of the shared HUD style", more = true)
	public boolean gcountdownownstyle = false;
	@Opt(name = "Text shadow", category = "HUD", sub = "Texts", desc = "Draws a shadow behind the Golem Countdown", more = true, parent = "gcountdownownstyle")
	public boolean gcountdownshadow = true;
	@Opt(name = "Background box", category = "HUD", sub = "Texts", desc = "Draws a dark box behind the Golem Countdown", more = true, parent = "gcountdownownstyle")
	public boolean gcountdownbg = false;
	@Opt(name = "Border", category = "HUD", sub = "Texts", desc = "Draws an outline (Border color) around the Golem Countdown", more = true, parent = "gcountdownownstyle")
	public boolean gcountdownborder = false;

	@Opt(name = "Since Stage 4 timer", category = "HUD", sub = "Texts", desc = "Displays Time Since Stage 4")
	public boolean timesinces4 = true;
	@Opt(name = "Send Since Stage 4 Time in chat", category = "HUD", sub = "Texts", desc = "sends the time in chat", more = true)
	public boolean timesinces4chat = true;
	@Opt(name = "Since Stage 4 Alignment", category = "HUD", sub = "Texts", desc = "Alignment for Since Stage 4", options = {"Left", "Right", "Center"}, hidden = true)
	public int timesinces4a = 0;
	@Opt(name = "Text size for Since Stage 4", category = "HUD", sub = "Texts", desc = "Pick a Size (default 10)", min = 3, max = 50, hidden = true)
	public int timesinces4s = 10;
	@Opt(name = "Color for Since Stage 4 Text", category = "HUD", sub = "Texts", desc = "Pick a color!", color = true, more = true)
	public int timesinces4c = TEXT;
	@Opt(name = "Own style", category = "HUD", sub = "Texts", desc = "Use its own shadow, box and border instead of the shared HUD style", more = true)
	public boolean timesinces4ownstyle = false;
	@Opt(name = "Text shadow", category = "HUD", sub = "Texts", desc = "Draws a shadow behind the Since Stage 4 timer", more = true, parent = "timesinces4ownstyle")
	public boolean timesinces4shadow = true;
	@Opt(name = "Background box", category = "HUD", sub = "Texts", desc = "Draws a dark box behind the Since Stage 4 timer", more = true, parent = "timesinces4ownstyle")
	public boolean timesinces4bg = false;
	@Opt(name = "Border", category = "HUD", sub = "Texts", desc = "Draws an outline (Border color) around the Since Stage 4 timer", more = true, parent = "timesinces4ownstyle")
	public boolean timesinces4border = false;

	// ---------------- Statue Text / Prefire / Aim Helper ----------------
	@Opt(name = "Show text next to the Golem", category = "Statue and Boss Bar", sub = "Statue text", desc = "Used to locate him easier")
	public boolean golemstatuetext = true;
	@Opt(name = "Only show when Stage 4 or 5", category = "Statue and Boss Bar", sub = "Statue text", desc = "Hides the text when its not Stage 4 or 5", more = true)
	public boolean golemstatuetexthide = false;
	@Opt(name = "Text size for statue text", category = "Statue and Boss Bar", sub = "Statue text", desc = "Pick a Size (default 15)", min = 3, max = 50, more = true)
	public int golemstatuetexts = 15;
	@Opt(name = "Scale the text on distance", category = "Statue and Boss Bar", sub = "Statue text", desc = "Makes the text larger when being further away", more = true)
	public boolean golemstatuetextscale = true;
	@Opt(name = "Color for statue text", category = "Statue and Boss Bar", sub = "Statue text", desc = "Pick a color!", color = true, more = true)
	public int golemstatuetextc = TEXT;
	@Opt(name = "Take color from HUD category for Statue text", category = "Statue and Boss Bar", sub = "Statue text", desc = "ignores the above", more = true)
	public boolean golemstatuetextcall = false;
	@Opt(name = "Grey background", category = "Statue and Boss Bar", sub = "Statue text", desc = "give the text a grey background", more = true)
	public boolean golemstatuetextbackground = true;
	@Opt(name = "X Offset for statue text", category = "Statue and Boss Bar", sub = "Statue text", desc = "X coordinate (default 0)", min = -10, max = 10, more = true)
	public int golemstatuetextoffx = 0;
	@Opt(name = "Y Offset for statue text", category = "Statue and Boss Bar", sub = "Statue text", desc = "Y coordinate (default 0)", min = -10, max = 10, more = true)
	public int golemstatuetextoffy = 0;
	@Opt(name = "Z Offset for statue text", category = "Statue and Boss Bar", sub = "Statue text", desc = "Z coordinate (default 0)", min = -10, max = 10, more = true)
	public int golemstatuetextoffz = 0;

	@Opt(name = "Show prefire spot", category = "Combat", sub = "Prefire spots", desc = "Marks your saved prefire block for the current Golem location (/golemutils prefire set)")
	public boolean prefirespot = true;
	@Opt(name = "Prefire spot range", category = "Combat", sub = "Prefire spots",
			desc = "The prefire box (saved or auto) only shows while you are within this many blocks of it (default 30)",
			min = 5, max = 100, suffix = " blocks")
	public int prefirerange = 30;
	@Opt(name = "Only show prefire spot when Stage 4 or 5", category = "Combat", sub = "Prefire spots", desc = "Hides the prefire marker before Stage 4", more = true)
	public boolean prefirehide = false;
	@Opt(name = "Show \"PREFIRE\" label", category = "Combat", sub = "Prefire spots", desc = "Shows a label above the prefire block")
	public boolean prefirelabel = true;
	@Opt(name = "Prefire distance from spawn", category = "Combat", sub = "Prefire spots", desc = "Preferred horizontal distance (blocks) between your prefire spot and the Golem spawn, for /golemutils prefire suggest", min = 3, max = 30)
	public int prefiresuggestdistance = 8;
	@Opt(name = "Arc safety margin", category = "Combat", sub = "Prefire spots",
			desc = "Room kept free around the arrow's path, so a slightly-off shot doesn't hit a ceiling or wall edge (default 0.3 blocks). Used for suggested spots and the blocked-arc warning",
			min = 0, max = 10, tenths = true, suffix = " blocks", more = true)
	public int prefireclearance = 3;
	@Opt(name = "Auto prefire spot", category = "Combat", sub = "Prefire spots", desc = "Within the prefire spot range of the statue the Golem is currently at, always show its prefire spot (any stage). Uses your saved spot, or picks the best one automatically if none is saved (needs the Golem spawn point recorded)")
	public boolean prefireauto = false;
	@Opt(name = "Show aim pointer", category = "Combat", sub = "Aim helper", desc = "Shows where to look so arrows land on the Golem spawn point, plus an aim helper under the crosshair")
	public boolean prefireaim = true;
	@Opt(name = "Show arrow arc", category = "Combat", sub = "Aim helper", desc = "Draws the predicted arrow path from you to the Golem spawn point")
	public boolean prefirearc = true;
	@Opt(name = "Show aim hint", category = "Combat", sub = "Aim helper",
			desc = "Shows \"Aim ↑ ↓ → ←\" (or \"Aim OK\") on the HUD, telling you how far to turn. Move it with /golemutils move")
	public boolean aimhinthud = true;
	@Opt(name = "Show arrow flight time", category = "Combat", sub = "Aim helper", desc = "Adds \"Arrow flight 1.2s\" under the aim hint", more = true)
	public boolean aimhintflight = true;
	@Opt(name = "Aim hint Alignment", category = "Combat", sub = "Aim helper", desc = "Alignment for the aim hint", options = {"Left", "Right", "Center"}, hidden = true)
	public int aimhinta = 2;
	@Opt(name = "Text size for aim hint", category = "Combat", sub = "Aim helper", desc = "Pick a Size (default 10)", min = 3, max = 50, hidden = true)
	public int aimhints = 10;
	@Opt(name = "Color for arrow flight time", category = "Combat", sub = "Aim helper", desc = "Color of \"Arrow flight\" (the aim line stays cyan, green when on target)", color = true, more = true)
	public int aimhintc = 0xFFAAAAAA;
	@Opt(name = "Own style", category = "Combat", sub = "Aim helper", desc = "Use its own shadow, box and border instead of the shared HUD style", more = true)
	public boolean aimhintownstyle = false;
	@Opt(name = "Text shadow", category = "Combat", sub = "Aim helper", desc = "Draws a shadow behind the aim hint", more = true, parent = "aimhintownstyle")
	public boolean aimhintshadow = true;
	@Opt(name = "Background box", category = "Combat", sub = "Aim helper", desc = "Draws a dark box behind the aim hint", more = true, parent = "aimhintownstyle")
	public boolean aimhintbg = false;
	@Opt(name = "Border", category = "Combat", sub = "Aim helper", desc = "Draws an outline (Border color) around the aim hint", more = true, parent = "aimhintownstyle")
	public boolean aimhintborder = false;
	@Opt(name = "Prefire shoot timer", category = "Combat", sub = "Aim helper", desc = "Shows Ragnarock / SHOOT cues during Stage 5")
	public boolean prefiretimer = true;
	@Opt(name = "Start shooting (seconds before spawn)", category = "Combat", sub = "Aim helper", desc = "When the SHOOT cue starts (default 7). Ragnarock cue comes 3s earlier", min = 1, max = 20, more = true)
	public int prefireshoottime = 7;
	@Opt(name = "Arrow speed (x0.1 blocks/tick)", category = "Combat", sub = "Aim helper", desc = "Arrow launch speed used for aiming. 30 = full charge Terminator (measured on Hypixel). Raise if arrows land short, lower if long", min = 15, max = 50)
	public int prefirearrowspeed = 30;
	@Opt(name = "Auto record Golem spawn point", category = "Combat", sub = "Prefire spots", desc = "Saves where the Golem appears for each statue the first time you see it spawn")
	public boolean prefireautorecord = true;
	@Opt(name = "Aim for all 3 Terminator arrows", category = "Combat", sub = "Prefire spots",
			desc = "Prefers spots close enough that the two side arrows also hit the Golem, and checks their arcs for blocks too. Also draws the side arrows' arcs")
	public boolean prefirethreearrows = true;
	@Opt(name = "Side arrow angle", category = "Combat", sub = "Prefire spots",
			desc = "Angle of the side arrows from your aim (default 5.5°, measured from a Terminator on Hypixel)",
			min = 0, max = 150, tenths = true, suffix = "°")
	public int prefirespread = 55;
	@Opt(name = "Color for prefire spot", category = "Combat", sub = "Prefire spots", desc = "Pick a color!", color = true)
	public int prefirec = 0xFFFF5555;

	// ---------------- Aim Lock ----------------
	@Opt(name = "Aim lock", category = "Combat", sub = "Aim lock",
			desc = "Locks your mouse while you hold one of the items below and aim at the prefire angle. Clicks still work. Also toggled with /golemutils prefire lock. Use at your own risk")
	public boolean aimlock = false;
	@Opt(name = "Unlock before spawn", category = "Combat", sub = "Aim lock",
			desc = "How long before the Golem spawns the lock lets go, so you can move again (default 1.0s)",
			min = 0, max = 100, tenths = true, suffix = "s")
	public int aimlockrelease = 10;
	@Opt(name = "Aim lock range", category = "Combat", sub = "Aim lock",
			desc = "The lock only engages while you stand within this many blocks of the Golem spawn point, so it never grabs your mouse elsewhere, e.g. at the Dragon (default 15)",
			min = 1, max = 20, suffix = " blocks")
	public int aimlockrange = 15;
	@Opt(name = "Lock items", category = "Combat", sub = "Aim lock",
			desc = "Items that allow the lock, by ID: the SkyBlock ID (e.g. the one shown with /golemutils prefire lock add while holding it) or a Minecraft ID like minecraft:bow. Empty list = the lock never engages")
	public List<String> aimlockitems = new ArrayList<>();
	@Opt(name = "Show aim lock status", category = "Combat", sub = "Aim lock",
			desc = "Shows \"Aim lock armed\" / \"AIM LOCKED\" on the HUD while the lock is on. Move it with /golemutils move")
	public boolean aimlockhud = true;
	@Opt(name = "Aim lock status Alignment", category = "Combat", sub = "Aim lock", desc = "Alignment for the aim lock status", options = {"Left", "Right", "Center"}, hidden = true)
	public int aimlocka = 2;
	@Opt(name = "Text size for aim lock status", category = "Combat", sub = "Aim lock", desc = "Pick a Size (default 10)", min = 3, max = 50, hidden = true)
	public int aimlocks = 10;
	@Opt(name = "Color for aim lock status", category = "Combat", sub = "Aim lock", desc = "Color of \"Aim lock armed\" (\"AIM LOCKED\" stays orange)", color = true, more = true)
	public int aimlockc = 0xFFAAAAAA;
	@Opt(name = "Own style", category = "Combat", sub = "Aim lock", desc = "Use its own shadow, box and border instead of the shared HUD style", more = true)
	public boolean aimlockownstyle = false;
	@Opt(name = "Text shadow", category = "Combat", sub = "Aim lock", desc = "Draws a shadow behind the aim lock status", more = true, parent = "aimlockownstyle")
	public boolean aimlockshadow = true;
	@Opt(name = "Background box", category = "Combat", sub = "Aim lock", desc = "Draws a dark box behind the aim lock status", more = true, parent = "aimlockownstyle")
	public boolean aimlockbg = false;
	@Opt(name = "Border", category = "Combat", sub = "Aim lock", desc = "Draws an outline (Border color) around the aim lock status", more = true, parent = "aimlockownstyle")
	public boolean aimlockborder = false;

	// ---------------- Boss Bar ----------------
	@Opt(name = "Show Golem Bossbar", category = "Statue and Boss Bar", sub = "Boss bar", desc = "Shows a Bossbar for the Endstone Protector")
	public boolean gshowbossbar = true;
	@Opt(name = "Show spawning progress", category = "Statue and Boss Bar", sub = "Boss bar", desc = "Just like when the Wither is spawning", more = true)
	public boolean gshowbossbarloading = true;
	@Opt(name = "Show health Number", category = "Statue and Boss Bar", sub = "Boss bar", desc = "Shows maximum and current health", more = true)
	public boolean gshowbossbarhealthnumber = true;
	@Opt(name = "Say \"Golem\" above the Bossbar", category = "Statue and Boss Bar", sub = "Boss bar", desc = "Adds a Title to it")
	public boolean gshowbossbarname = true;

	// ---------------- Loot Tracker ----------------
	@Opt(name = "Tier Boost Core Title", category = "Loot Tracker", sub = "Drop titles", desc = "Display a Title when dropping a Core", chip = true)
	public boolean gtierboostcoretitle = true;
	@Opt(name = "Protection VII Book Title", category = "Loot Tracker", sub = "Drop titles", desc = "Display a Title when dropping a Protection VII Book", chip = true)
	public boolean gprotbooktitle = true;
	@Opt(name = "Legendary Golem Pet Title", category = "Loot Tracker", sub = "Drop titles", desc = "Display a Title when dropping a Legendary Golem", chip = true)
	public boolean glegendarygolempettitle = true;
	@Opt(name = "Epic Golem Pet Title", category = "Loot Tracker", sub = "Drop titles", desc = "Display a Title when dropping a Epic Golem", chip = true)
	public boolean gepicgolempettitle = true;
	@Opt(name = "Copy Tier Boost Core drops", category = "Loot Tracker", sub = "Copy drops", desc = "Copies a drop message (with the drop number and time since the last one) to your clipboard when you drop a Core", chip = true)
	public boolean gtierboostcorecopy = false;
	@Opt(name = "Copy Protection VII Book drops", category = "Loot Tracker", sub = "Copy drops", desc = "Copies a drop message (with the drop number and time since the last one) to your clipboard when you drop a Protection VII Book", chip = true)
	public boolean gprotbookcopy = false;
	@Opt(name = "Copy Legendary Golem Pet drops", category = "Loot Tracker", sub = "Copy drops", desc = "Copies a drop message (with the drop number and time since the last one) to your clipboard when you drop a Legendary Golem", chip = true)
	public boolean glegendarygolempetcopy = false;
	@Opt(name = "Copy Epic Golem Pet drops", category = "Loot Tracker", sub = "Copy drops", desc = "Copies a drop message (with the drop number and time since the last one) to your clipboard when you drop an Epic Golem", chip = true)
	public boolean gepicgolempetcopy = false;

	@Opt(name = "Golem Loot Tracker Toggle", category = "Loot Tracker", sub = "Golem Stats", desc = "Shows your Golem drops")
	public boolean gloottracker = true;
	@Opt(name = "Loot Tracker History amount", category = "Loot Tracker", sub = "Golem Stats", desc = "How many values GolemUtils should save (default 50)", min = 10, max = 250, more = true)
	public int gloottrackerhistory = 50;
	@Opt(name = "Golem Loot Tracker Alignment", category = "Loot Tracker", sub = "Golem Stats", desc = "Alignment for Golem Loot Tracker", options = {"Left", "Right", "Center"}, hidden = true)
	public int gloottrackera = 0;
	@Opt(name = "Text size for Golem Loot Tracker", category = "Loot Tracker", sub = "Golem Stats", desc = "Pick a Size (default 10)", min = 3, max = 50, hidden = true)
	public int gloottrackers = 10;
	@Opt(name = "Color the items as original in the Golem Loot Tracker", category = "Loot Tracker", sub = "Golem Stats", desc = "for example Tier Boost Core is Gold then", more = true)
	public boolean gloottrackerrare = true;
	@Opt(name = "Color for Golem Loot Tracker Text", category = "Loot Tracker", sub = "Golem Stats", desc = "Pick a color!", color = true, more = true)
	public int gloottrackerc = LOOT_TEXT;
	@Opt(name = "Take color from HUD category for Golem Loot Tracker", category = "Loot Tracker", sub = "Golem Stats", desc = "ignores the above", more = true)
	public boolean gloottrackercall = false;
	@Opt(name = "Label color", category = "Loot Tracker", sub = "Golem Stats", desc = "Color for the names in the Golem Stats table (rarity colors are kept)", color = true, more = true)
	public int hudlabelc = LABEL;
	@Opt(name = "Own style", category = "Loot Tracker", sub = "Golem Stats", desc = "Use its own shadow, box and border instead of the shared HUD style", more = true)
	public boolean gloottrackerownstyle = false;
	@Opt(name = "Text shadow", category = "Loot Tracker", sub = "Golem Stats", desc = "Draws a shadow behind the Loot Tracker", more = true, parent = "gloottrackerownstyle")
	public boolean gloottrackershadow = true;
	@Opt(name = "Background box", category = "Loot Tracker", sub = "Golem Stats", desc = "Draws a dark box behind the Loot Tracker", more = true, parent = "gloottrackerownstyle")
	public boolean gloottrackerbg = false;
	@Opt(name = "Border", category = "Loot Tracker", sub = "Golem Stats", desc = "Draws an outline (Border color) around the Loot Tracker", more = true, parent = "gloottrackerownstyle")
	public boolean gloottrackerborder = false;

	@Opt(name = "Kills", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows amount of Kills", parent = "gloottracker", chip = true)
	public boolean gloottrackerkills = true;
	@Opt(name = "Since last kill", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows time since last Kill", parent = "gloottracker", chip = true)
	public boolean gloottrackersincelastkill = true;
	@Opt(name = "Last hits", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows amount of Last Hits", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerlasthits = false;
	@Opt(name = "Since last hit", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows time since last hit", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackersincelasthit = false;
	@Opt(name = "Last hit %", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows last hit average", parent = "gloottracker", chip = true)
	public boolean gloottrackerlasthitavg = true;
	@Opt(name = "Last damage", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows last damage", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerlastdamage = false;
	@Opt(name = "Avg damage", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows avg damage (last 10)", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackeravgdamage = false;
	@Opt(name = "Last DPS", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows last dps", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerlastdps = false;
	@Opt(name = "Avg DPS", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows avg dps (last 10)", parent = "gloottracker", chip = true)
	public boolean gloottrackeravgdps = true;
	@Opt(name = "Last since S4", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows last Since S4 Time", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerlastsinces4time = false;
	@Opt(name = "Avg since S4", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows avg Since S4 Time (last 10)", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackeravgsinces4time = true;
	@Opt(name = "Last delay", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows last Delay Time", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerlastdelaytime = false;
	@Opt(name = "Avg delay", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows avg Delay Time (last 10)", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackeravgdelaytime = false;
	@Opt(name = "Last fight time", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows last Fight Time", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerlastfighttime = false;
	@Opt(name = "Avg fight time", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows avg Fight Time (last 10)", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackeravgfighttime = true;
	@Opt(name = "Last position", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows last position", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerlastposition = false;
	@Opt(name = "Zealot kills", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows total Zealot kills", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerzealots = false;
	@Opt(name = "Runecrafting XP", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows total earned Runecrafting XP", parent = "gloottracker", chip = true)
	public boolean gloottrackerrunecraftingxp = true;
	@Opt(name = "Bits", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows total earned Bits", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerbits = false;
	@Opt(name = "End Stone Roses", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows amount of Endstone Rose", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerendstonerose = false;
	@Opt(name = "Enchanted End Stone", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows amount of Enchanted End Stone", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerenchantedendstone = false;
	@Opt(name = "Crystal Fragments", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows amount of Crystal Fragments", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackercrystalfragments = false;
	@Opt(name = "Epic Golem Pets", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows amount of Epic Golem Pets", parent = "gloottracker", chip = true)
	public boolean gloottrackerepicgolempets = true;
	@Opt(name = "Epic pet: last drop", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows time since last Epic Golem Pet", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackersinceepicgolempet = false;
	@Opt(name = "Epic pet %", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows Epic Golem Pet average", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerepicgolempetavg = true;
	@Opt(name = "Legendary Golem Pets", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows amount of Legendary Golem Pets", parent = "gloottracker", chip = true)
	public boolean gloottrackerlegendarygolempets = true;
	@Opt(name = "Legendary pet: last drop", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows time since last Legendary Golem Pet", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackersincelegendarygolempet = false;
	@Opt(name = "Legendary pet %", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows Legendary Golem Pet average", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerlegendarygolempetavg = true;
	@Opt(name = "Tier Boost Cores", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows amount of Tier Boost Cores", parent = "gloottracker", chip = true)
	public boolean gloottrackertierboostcore = true;
	@Opt(name = "Core: last drop", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows time since last Tier Boost Core", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackersincetierboostcore = true;
	@Opt(name = "Core %", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows Tier Boost Core average", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackertierboostcoreavg = true;
	@Opt(name = "Protection VII Books", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows amount of Protection VII Books", parent = "gloottracker", chip = true)
	public boolean gloottrackerprotbook = true;
	@Opt(name = "Protection VII: last drop", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows time since last Protection VII Book", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackersinceprotbook = false;
	@Opt(name = "Protection VII %", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows Protection VII Book average", parent = "gloottracker", chip = true, more = true)
	public boolean gloottrackerprotbookavg = true;
	@Opt(name = "Highest Damage", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows your highest damage on one Golem", parent = "gloottracker", chip = true)
	public boolean pblinedamage = true;
	@Opt(name = "Highest DPS", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows your highest DPS on one Golem", parent = "gloottracker", chip = true)
	public boolean pblinedps = true;
	@Opt(name = "Fastest Fight", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows the shortest Golem fight you were in", parent = "gloottracker", chip = true, more = true)
	public boolean pblinefight = false;
	@Opt(name = "Best Position", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows your best damage leaderboard position", parent = "gloottracker", chip = true, more = true)
	public boolean pblineposition = false;
	@Opt(name = "Highest Loot Quality", category = "Loot Tracker", sub = "Golem Stats lines", desc = "Shows your highest loot quality (needs Drop Quality on)", parent = "gloottracker", chip = true, more = true)
	public boolean pblinequality = false;

	// ---------------- Personal Bests ----------------
	@Opt(name = "Announce new personal bests", category = "Loot Tracker", sub = "Personal bests", desc = "Says in chat when you beat a personal best (/gu pb lists them)")
	public boolean pbannounce = true;
	@Opt(name = "Personal best sound", category = "Loot Tracker", sub = "Personal bests", desc = "Plays a sound when you beat a personal best", inline = "pbsoundtype")
	public boolean pbsound = true;
	@Opt(name = "Sound", category = "Loot Tracker", sub = "Personal bests", desc = "Which sound to play (left / right click)", options = {"Level Up", "Challenge Complete", "Totem", "Note Pling", "Note Bell", "Note Chime", "Note Harp", "Note Xylophone", "Note Bit", "Amethyst Chime", "Bell", "Beacon Activate", "Experience Orb", "Item Pickup", "Anvil Land", "Firework Twinkle", "Ender Dragon Growl", "Wither Spawn", "Enderman Teleport"}, hidden = true)
	public int pbsoundtype = 0;
	@Opt(name = "Volume", category = "Loot Tracker", sub = "Personal bests", desc = "Volume (default 60)", min = 0, max = 100, suffix = "%", more = true)
	public int pbsoundvolume = 60;

	// ---------------- Drop Sounds ----------------
	@Opt(name = "Tier Boost Core", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Plays a sound when a Tier Boost Core drops", inline = "dstbctype")
	public boolean dstbc = true;
	@Opt(name = "Sound", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Which sound to play (left / right click)", options = {"Level Up", "Challenge Complete", "Totem", "Note Pling", "Note Bell", "Note Chime", "Note Harp", "Note Xylophone", "Note Bit", "Amethyst Chime", "Bell", "Beacon Activate", "Experience Orb", "Item Pickup", "Anvil Land", "Firework Twinkle", "Ender Dragon Growl", "Wither Spawn", "Enderman Teleport"}, hidden = true)
	public int dstbctype = 1;
	@Opt(name = "Volume", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Volume (default 70)", min = 0, max = 100, suffix = "%", more = true)
	public int dstbcvolume = 70;
	@Opt(name = "Pitch", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Higher or lower (default 1.0)", min = 5, max = 20, tenths = true, more = true)
	public int dstbcpitch = 10;
	@Opt(name = "Legendary Golem Pet", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Plays a sound when a Legendary Golem Pet drops", inline = "dslegpettype")
	public boolean dslegpet = true;
	@Opt(name = "Sound", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Which sound to play (left / right click)", options = {"Level Up", "Challenge Complete", "Totem", "Note Pling", "Note Bell", "Note Chime", "Note Harp", "Note Xylophone", "Note Bit", "Amethyst Chime", "Bell", "Beacon Activate", "Experience Orb", "Item Pickup", "Anvil Land", "Firework Twinkle", "Ender Dragon Growl", "Wither Spawn", "Enderman Teleport"}, hidden = true)
	public int dslegpettype = 2;
	@Opt(name = "Volume", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Volume (default 50)", min = 0, max = 100, suffix = "%", more = true)
	public int dslegpetvolume = 50;
	@Opt(name = "Pitch", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Higher or lower (default 1.2)", min = 5, max = 20, tenths = true, more = true)
	public int dslegpetpitch = 12;
	@Opt(name = "Epic Golem Pet", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Plays a sound when a Epic Golem Pet drops", inline = "dsepicpettype")
	public boolean dsepicpet = true;
	@Opt(name = "Sound", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Which sound to play (left / right click)", options = {"Level Up", "Challenge Complete", "Totem", "Note Pling", "Note Bell", "Note Chime", "Note Harp", "Note Xylophone", "Note Bit", "Amethyst Chime", "Bell", "Beacon Activate", "Experience Orb", "Item Pickup", "Anvil Land", "Firework Twinkle", "Ender Dragon Growl", "Wither Spawn", "Enderman Teleport"}, hidden = true)
	public int dsepicpettype = 0;
	@Opt(name = "Volume", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Volume (default 60)", min = 0, max = 100, suffix = "%", more = true)
	public int dsepicpetvolume = 60;
	@Opt(name = "Pitch", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Higher or lower (default 1.2)", min = 5, max = 20, tenths = true, more = true)
	public int dsepicpetpitch = 12;
	@Opt(name = "Crystal Fragment", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Plays a sound when a Crystal Fragment drops", inline = "dscrystaltype")
	public boolean dscrystal = false;
	@Opt(name = "Sound", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Which sound to play (left / right click)", options = {"Level Up", "Challenge Complete", "Totem", "Note Pling", "Note Bell", "Note Chime", "Note Harp", "Note Xylophone", "Note Bit", "Amethyst Chime", "Bell", "Beacon Activate", "Experience Orb", "Item Pickup", "Anvil Land", "Firework Twinkle", "Ender Dragon Growl", "Wither Spawn", "Enderman Teleport"}, hidden = true)
	public int dscrystaltype = 12;
	@Opt(name = "Volume", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Volume (default 50)", min = 0, max = 100, suffix = "%", more = true)
	public int dscrystalvolume = 50;
	@Opt(name = "Pitch", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Higher or lower (default 1.5)", min = 5, max = 20, tenths = true, more = true)
	public int dscrystalpitch = 15;
	@Opt(name = "Enchanted End Stone", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Plays a sound when a Enchanted End Stone drops", inline = "dseestype")
	public boolean dsees = false;
	@Opt(name = "Sound", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Which sound to play (left / right click)", options = {"Level Up", "Challenge Complete", "Totem", "Note Pling", "Note Bell", "Note Chime", "Note Harp", "Note Xylophone", "Note Bit", "Amethyst Chime", "Bell", "Beacon Activate", "Experience Orb", "Item Pickup", "Anvil Land", "Firework Twinkle", "Ender Dragon Growl", "Wither Spawn", "Enderman Teleport"}, hidden = true)
	public int dseestype = 13;
	@Opt(name = "Volume", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Volume (default 50)", min = 0, max = 100, suffix = "%", more = true)
	public int dseesvolume = 50;
	@Opt(name = "Pitch", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Higher or lower (default 1.0)", min = 5, max = 20, tenths = true, more = true)
	public int dseespitch = 10;
	@Opt(name = "End Stone Rose", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Plays a sound when a End Stone Rose drops", inline = "dsrosetype")
	public boolean dsrose = false;
	@Opt(name = "Sound", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Which sound to play (left / right click)", options = {"Level Up", "Challenge Complete", "Totem", "Note Pling", "Note Bell", "Note Chime", "Note Harp", "Note Xylophone", "Note Bit", "Amethyst Chime", "Bell", "Beacon Activate", "Experience Orb", "Item Pickup", "Anvil Land", "Firework Twinkle", "Ender Dragon Growl", "Wither Spawn", "Enderman Teleport"}, hidden = true)
	public int dsrosetype = 12;
	@Opt(name = "Volume", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Volume (default 50)", min = 0, max = 100, suffix = "%", more = true)
	public int dsrosevolume = 50;
	@Opt(name = "Pitch", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Higher or lower (default 1.0)", min = 5, max = 20, tenths = true, more = true)
	public int dsrosepitch = 10;
	@Opt(name = "Protection VII Book", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Plays a sound when a Protection VII Book drops", inline = "dsprottype")
	public boolean dsprot = true;
	@Opt(name = "Sound", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Which sound to play (left / right click)", options = {"Level Up", "Challenge Complete", "Totem", "Note Pling", "Note Bell", "Note Chime", "Note Harp", "Note Xylophone", "Note Bit", "Amethyst Chime", "Bell", "Beacon Activate", "Experience Orb", "Item Pickup", "Anvil Land", "Firework Twinkle", "Ender Dragon Growl", "Wither Spawn", "Enderman Teleport"}, hidden = true)
	public int dsprottype = 9;
	@Opt(name = "Volume", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Volume (default 60)", min = 0, max = 100, suffix = "%", more = true)
	public int dsprotvolume = 60;
	@Opt(name = "Pitch", category = "Sounds and Alerts", sub = "Drop sounds", desc = "Higher or lower (default 1.0)", min = 5, max = 20, tenths = true, more = true)
	public int dsprotpitch = 10;

	// ---------------- Alerts ----------------
	@Opt(name = "Stage 4 Title", category = "Sounds and Alerts", sub = "Stage 4", desc = "Shows a Title when Stage 4 is found")
	public boolean stage4title = true;
	@Opt(name = "Stage 4 Sound", category = "Sounds and Alerts", sub = "Stage 4", desc = "Plays sound when Stage 4 is found")
	public boolean stage4sound = true;
	@Opt(name = "Stage 4 Sound volume", category = "Sounds and Alerts", sub = "Stage 4", desc = "Could be very loud (default 50)", min = 0, max = 100, more = true)
	public int stage4volume = 50;
	@Opt(name = "Stage 5 Title", category = "Sounds and Alerts", sub = "Stage 5", desc = "Shows a Title when Stage 5 is found")
	public boolean stage5title = true;
	@Opt(name = "Stage 5 Sound", category = "Sounds and Alerts", sub = "Stage 5", desc = "Plays sound when Stage 5 is found")
	public boolean stage5sound = true;
	@Opt(name = "Stage 5 Sound volume", category = "Sounds and Alerts", sub = "Stage 5", desc = "Could be very loud (default 50)", min = 0, max = 100, more = true)
	public int stage5volume = 50;
	@Opt(name = "Golem spawn alert", category = "Sounds and Alerts", sub = "Before Spawn", desc = "Alerts you a set time before the Golem spawns (during Stage 5)")
	public boolean spawnalert = false;
	@Opt(name = "Seconds before spawn", category = "Sounds and Alerts", sub = "Before Spawn", desc = "When the alert fires (default 10)", min = 1, max = 19, more = true)
	public int spawnalerttime = 10;
	@Opt(name = "Spawn alert chat message", category = "Sounds and Alerts", sub = "Before Spawn", desc = "Sends a chat message", more = true)
	public boolean spawnalertchat = true;
	@Opt(name = "Spawn alert title", category = "Sounds and Alerts", sub = "Before Spawn", desc = "Shows a title on screen", more = true)
	public boolean spawnalerttitle = true;
	@Opt(name = "Spawn alert sound", category = "Sounds and Alerts", sub = "Before Spawn", desc = "Plays a sound", more = true)
	public boolean spawnalertsound = true;
	@Opt(name = "Spawn alert sound volume", category = "Sounds and Alerts", sub = "Before Spawn", desc = "Could be very loud (default 50)", min = 0, max = 100, more = true)
	public int spawnalertvolume = 50;
	@Opt(name = "Reboot Sound", category = "Sounds and Alerts", sub = "Scheduled Update", desc = "Toggle Sound for Scheduled Reboot")
	public boolean sreboots = true;
	@Opt(name = "Reboot Volume", category = "Sounds and Alerts", sub = "Scheduled Update", desc = "Could be very loud (default 50)", min = 0, max = 100, more = true)
	public int srebootvolume = 50;
	@Opt(name = "Update Sound", category = "Sounds and Alerts", sub = "Game Update", desc = "Toggle Sound for Update Reboot")
	public boolean ureboots = true;
	@Opt(name = "Update Volume", category = "Sounds and Alerts", sub = "Game Update", desc = "Could be very loud (default 50)", min = 0, max = 100, more = true)
	public int urebootvolume = 50;

	// ---------------- Utilities ----------------
	@Opt(name = "Golem fight timer", category = "Utilities", sub = "Golem", desc = "Sends message in chat with fight time")
	public boolean gfight = true;
	@Opt(name = "Golem DPS", category = "Utilities", sub = "Golem", desc = "Sends message in chat with your Golem DPS (also Top 3)")
	public boolean gdps = true;
	@Opt(name = "Drop Quality", category = "Utilities", sub = "Golem", desc = "Gives information about your possible drops")
	public boolean gdrops = true;
	@Opt(name = "Restart checker", category = "Utilities", sub = "Golem", desc = "Usually server restart after day 31")
	public boolean serverday = true;
	@Opt(name = "Click playernames to pv", category = "Utilities", sub = "Golem", desc = "Click playername in Leaderboard to /pv them")
	public boolean pvleaderboard = true;

	// ---------------- Dragon ----------------
	@Opt(name = "Dragon Countdown", category = "Dragon", sub = "Countdown", desc = "Shows Dragon Countdown to spawn")
	public boolean dcountdown = true;
	@Opt(name = "Dragon Countdown delay message", category = "Dragon", sub = "Countdown", desc = "Sends message in chat for how long the Dragon got delayed", more = true)
	public boolean dcountdowndelay = true;
	@Opt(name = "Dragon Countdown Alignment", category = "Dragon", sub = "Countdown", desc = "Alignment for Dragon Countdown", options = {"Left", "Right", "Center"}, hidden = true)
	public int dcountdowna = 0;
	@Opt(name = "Text size for Dragon Countdown", category = "Dragon", sub = "Countdown", desc = "Pick a Size (default 10)", min = 3, max = 50, hidden = true)
	public int dcountdowns = 10;
	@Opt(name = "Color for Dragon Countdown Text", category = "Dragon", sub = "Countdown", desc = "Pick a color!", color = true, more = true)
	public int dcountdownc = TEXT;
	@Opt(name = "Take color from HUD category for Dragon Countdown", category = "Dragon", sub = "Countdown", desc = "ignores the above", more = true)
	public boolean dcountdowncall = false;
	@Opt(name = "Own style", category = "Dragon", sub = "Countdown", desc = "Use its own shadow, box and border instead of the shared HUD style", more = true)
	public boolean dcountdownownstyle = false;
	@Opt(name = "Text shadow", category = "Dragon", sub = "Countdown", desc = "Draws a shadow behind the Dragon Countdown", more = true, parent = "dcountdownownstyle")
	public boolean dcountdownshadow = true;
	@Opt(name = "Background box", category = "Dragon", sub = "Countdown", desc = "Draws a dark box behind the Dragon Countdown", more = true, parent = "dcountdownownstyle")
	public boolean dcountdownbg = false;
	@Opt(name = "Border", category = "Dragon", sub = "Countdown", desc = "Draws an outline (Border color) around the Dragon Countdown", more = true, parent = "dcountdownownstyle")
	public boolean dcountdownborder = false;
	@Opt(name = "Dragon fight timer", category = "Dragon", sub = "Dragon Utilities", desc = "Sends message in chat with fight time")
	public boolean dfight = true;
	@Opt(name = "Dragon DPS", category = "Dragon", sub = "Dragon Utilities", desc = "Sends message in chat with your Dragon DPS (also Top 3)")
	public boolean ddps = true;

	/** Category display order on the settings screen. */
	public static final List<String> CATEGORIES = List.of(
			"General", "HUD", "Loot Tracker", "Sounds and Alerts", "Combat", "Statue and Boss Bar", "Dragon", "Utilities");

	/** Groups that come first in their category, in this order ("Category/Group"). */
	public static final List<String> GROUP_ORDER = List.of(
			"HUD/Style for all texts", "HUD/Texts", "Loot Tracker/Golem Stats", "Loot Tracker/Golem Stats lines",
			"Sounds and Alerts/Drop sounds");

	/**
	 * Returns every annotated setting field in declaration order.
	 *
	 * @return list of fields carrying {@link Opt}
	 */
	public static List<Field> optionFields() {
		List<Field> out = new ArrayList<>();
		for (Field f : Settings.class.getDeclaredFields()) {
			if (!Modifier.isStatic(f.getModifiers()) && f.isAnnotationPresent(Opt.class)) out.add(f);
		}
		return out;
	}

	/**
	 * Converts an alignment selector index (0 Left, 1 Right, 2 Center) to its label.
	 *
	 * @param index selector value
	 * @return "Left", "Right" or "Center"
	 */
	public static String alignment(int index) {
		return index >= 0 && index < ALIGN.length ? ALIGN[index] : "Left";
	}

	/**
	 * Loads settings from disk; if the file does not exist yet, the defaults are used.
	 * Always writes the result back to disk.
	 */
	public static void load() {
		if (Files.exists(FILE)) {
			try (Reader r = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
				Settings s = GSON.fromJson(r, Settings.class);
				if (s != null) INSTANCE = s;
			} catch (Exception e) {
				GolemUtils.LOGGER.error("GolemUtils: failed to read {}", FILE, e);
			}
		}
		INSTANCE.migrate();
		save();
	}

	/**
	 * Updates settings saved by older versions (colors you picked yourself are kept). Version 2: text
	 * colors still on the old green default switch to the purple default. Version 3: the loot tracker
	 * switches from the light purple default to the darker one.
	 */
	private void migrate() {
		if (settingsversion < 2) {
			try {
				for (Field f : optionFields()) {
					Opt o = f.getAnnotation(Opt.class);
					if (o.color() && f.getInt(this) == GREEN) f.setInt(this, TEXT);
				}
			} catch (IllegalAccessException e) {
				GolemUtils.LOGGER.error("GolemUtils: settings migration failed", e);
			}
		}
		// Version 3: the loot tracker moved from the light purple to the darker purple default.
		if (settingsversion < 3 && gloottrackerc == TEXT) gloottrackerc = LOOT_TEXT;
		if (settingsversion < 4) {
			// Before version 4 every text had its own shadow / box / border. Texts that differ from the new
			// shared style (shadow on, no box, no border) keep theirs as their Own style.
			locationownstyle = !locationshadow || locationbg || locationborder;
			stageownstyle = !stageshadow || stagebg || stageborder;
			gcountdownownstyle = !gcountdownshadow || gcountdownbg || gcountdownborder;
			timesinces4ownstyle = !timesinces4shadow || timesinces4bg || timesinces4border;
			gloottrackerownstyle = !gloottrackershadow || gloottrackerbg || gloottrackerborder;
			dcountdownownstyle = !dcountdownshadow || dcountdownbg || dcountdownborder;
		}
		settingsversion = CURRENT_VERSION;
	}

	/** Writes the current settings to {@code config/golemutils/settings.json}. */
	public static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer w = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
				GSON.toJson(INSTANCE, w);
			}
		} catch (Exception e) {
			GolemUtils.LOGGER.error("GolemUtils: failed to save {}", FILE, e);
		}
	}
}
