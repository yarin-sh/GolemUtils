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

	private static final int GREEN = 0xFF00FF00;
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
	@Opt(name = "Give all texts the same Color", category = "HUD", sub = "Color", desc = "Choose Color below")
	public boolean colorforalltoggle = false;
	@Opt(name = "Color for all Texts", category = "HUD", sub = "Color", desc = "Pick a color!", color = true)
	public int colorforalltext = GREEN;

	@Opt(name = "Golem Location", category = "HUD", sub = "Location", desc = "Shows Golem location onscreen")
	public boolean glocation = true;
	@Opt(name = "Golem Location Alignment", category = "HUD", sub = "Location", desc = "Alignment for Golem Location", options = {"Left", "Right", "Center"})
	public int locationa = 0;
	@Opt(name = "Text size for Location", category = "HUD", sub = "Location", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int locations = 10;
	@Opt(name = "Color for Location Text", category = "HUD", sub = "Location", desc = "Pick a color!", color = true)
	public int locationc = GREEN;

	@Opt(name = "Golem Stage", category = "HUD", sub = "Stage", desc = "Shows Golem Stage onscreen")
	public boolean gstage = true;
	@Opt(name = "Golem Stage Alignment", category = "HUD", sub = "Stage", desc = "Alignment for Golem Stage", options = {"Left", "Right", "Center"})
	public int stagea = 0;
	@Opt(name = "Text size for Stage", category = "HUD", sub = "Stage", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int stages = 10;
	@Opt(name = "Color for Stage Text", category = "HUD", sub = "Stage", desc = "Pick a color!", color = true)
	public int stagec = GREEN;

	@Opt(name = "Golem Countdown", category = "HUD", sub = "Countdown", desc = "Shows Golem Countdown to spawn")
	public boolean gcountdown = true;
	@Opt(name = "Golem Countdown delay message", category = "HUD", sub = "Countdown", desc = "Sends message in chat for how long the Golem got delayed")
	public boolean gcountdowndelay = true;
	@Opt(name = "Golem Countdown Alignment", category = "HUD", sub = "Countdown", desc = "Alignment for Golem Countdown", options = {"Left", "Right", "Center"})
	public int gcountdowna = 0;
	@Opt(name = "Text size for Golem Countdown", category = "HUD", sub = "Countdown", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int gcountdowns = 10;
	@Opt(name = "Color for Golem Countdown Text", category = "HUD", sub = "Countdown", desc = "Pick a color!", color = true)
	public int gcountdownc = GREEN;

	@Opt(name = "Since Stage 4 timer", category = "HUD", sub = "Time Since Stage 4", desc = "Displays Time Since Stage 4")
	public boolean timesinces4 = true;
	@Opt(name = "Send Since Stage 4 Time in chat", category = "HUD", sub = "Time Since Stage 4", desc = "sends the time in chat")
	public boolean timesinces4chat = true;
	@Opt(name = "Since Stage 4 Alignment", category = "HUD", sub = "Time Since Stage 4", desc = "Alignment for Since Stage 4", options = {"Left", "Right", "Center"})
	public int timesinces4a = 0;
	@Opt(name = "Text size for Since Stage 4", category = "HUD", sub = "Time Since Stage 4", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int timesinces4s = 10;
	@Opt(name = "Color for Since Stage 4 Text", category = "HUD", sub = "Time Since Stage 4", desc = "Pick a color!", color = true)
	public int timesinces4c = GREEN;

	// ---------------- Statue Text / Prefire / Aim Helper ----------------
	@Opt(name = "Show text next to the Golem", category = "Statue Text", sub = "Display", desc = "Used to locate him easier")
	public boolean golemstatuetext = true;
	@Opt(name = "Only show when Stage 4 or 5", category = "Statue Text", sub = "Display", desc = "Hides the text when its not Stage 4 or 5")
	public boolean golemstatuetexthide = false;
	@Opt(name = "Text size for statue text", category = "Statue Text", sub = "Style", desc = "Pick a Size (default 15)", min = 3, max = 50)
	public int golemstatuetexts = 15;
	@Opt(name = "Scale the text on distance", category = "Statue Text", sub = "Style", desc = "Makes the text larger when being further away")
	public boolean golemstatuetextscale = true;
	@Opt(name = "Color for statue text", category = "Statue Text", sub = "Style", desc = "Pick a color!", color = true)
	public int golemstatuetextc = GREEN;
	@Opt(name = "Take color from HUD category for Statue text", category = "Statue Text", sub = "Style", desc = "ignores the above")
	public boolean golemstatuetextcall = false;
	@Opt(name = "Grey background", category = "Statue Text", sub = "Style", desc = "give the text a grey background")
	public boolean golemstatuetextbackground = true;
	@Opt(name = "X Offset for statue text", category = "Statue Text", sub = "Offset", desc = "X coordinate (default 0)", min = -10, max = 10)
	public int golemstatuetextoffx = 0;
	@Opt(name = "Y Offset for statue text", category = "Statue Text", sub = "Offset", desc = "Y coordinate (default 0)", min = -10, max = 10)
	public int golemstatuetextoffy = 0;
	@Opt(name = "Z Offset for statue text", category = "Statue Text", sub = "Offset", desc = "Z coordinate (default 0)", min = -10, max = 10)
	public int golemstatuetextoffz = 0;

	@Opt(name = "Show prefire spot", category = "Prefire Spots", sub = "Marker", desc = "Marks your saved prefire block for the current Golem location (/golemutils prefire set)")
	public boolean prefirespot = true;
	@Opt(name = "Only show prefire spot when Stage 4 or 5", category = "Prefire Spots", sub = "Marker", desc = "Hides the prefire marker before Stage 4")
	public boolean prefirehide = false;
	@Opt(name = "Show \"PREFIRE\" label", category = "Prefire Spots", sub = "Marker", desc = "Shows a label above the prefire block")
	public boolean prefirelabel = true;
	@Opt(name = "Prefire distance from spawn", category = "Prefire Spots", sub = "Finding Spots", desc = "Preferred horizontal distance (blocks) between your prefire spot and the Golem spawn, for /golemutils prefire suggest", min = 3, max = 30)
	public int prefiresuggestdistance = 8;
	@Opt(name = "Auto prefire spot", category = "Prefire Spots", sub = "Finding Spots", desc = "Within 30 blocks of the statue the Golem is currently at, always show its prefire spot (any stage). Uses your saved spot, or picks the best one automatically if none is saved (needs the Golem spawn point recorded)")
	public boolean prefireauto = false;
	@Opt(name = "Show aim pointer", category = "Aim Helper", sub = "Aim", desc = "Shows where to look so arrows land on the Golem spawn point, plus an aim helper under the crosshair")
	public boolean prefireaim = true;
	@Opt(name = "Show arrow arc", category = "Aim Helper", sub = "Aim", desc = "Draws the predicted arrow path from you to the Golem spawn point")
	public boolean prefirearc = true;
	@Opt(name = "Prefire shoot timer", category = "Aim Helper", sub = "Shoot Timer", desc = "Shows Ragnarock / SHOOT cues during Stage 5")
	public boolean prefiretimer = true;
	@Opt(name = "Start shooting (seconds before spawn)", category = "Aim Helper", sub = "Shoot Timer", desc = "When the SHOOT cue starts (default 7). Ragnarock cue comes 3s earlier", min = 1, max = 20)
	public int prefireshoottime = 7;
	@Opt(name = "Arrow speed (x0.1 blocks/tick)", category = "Aim Helper", sub = "Aim", desc = "Arrow launch speed used for aiming. 30 = full charge Terminator (measured on Hypixel). Raise if arrows land short, lower if long", min = 15, max = 50)
	public int prefirearrowspeed = 30;
	@Opt(name = "Auto record Golem spawn point", category = "Prefire Spots", sub = "Finding Spots", desc = "Saves where the Golem appears for each statue the first time you see it spawn")
	public boolean prefireautorecord = true;
	@Opt(name = "Aim for all 3 Terminator arrows", category = "Prefire Spots", sub = "Finding Spots",
			desc = "Prefers spots close enough that the two side arrows also hit the Golem, and checks their arcs for blocks too. Also draws the side arrows' arcs")
	public boolean prefirethreearrows = true;
	@Opt(name = "Side arrow angle", category = "Prefire Spots", sub = "Finding Spots",
			desc = "Angle of the side arrows from your aim (default 5.5°, measured from a Terminator on Hypixel)",
			min = 0, max = 150, tenths = true, suffix = "°")
	public int prefirespread = 55;
	@Opt(name = "Color for prefire spot", category = "Prefire Spots", sub = "Marker", desc = "Pick a color!", color = true)
	public int prefirec = 0xFFFF5555;

	// ---------------- Aim Lock ----------------
	@Opt(name = "Aim lock", category = "Aim Lock", sub = "Lock",
			desc = "Locks your mouse while you hold one of the items below and aim at the prefire angle. Clicks still work. Also toggled with /golemutils prefire lock. Use at your own risk")
	public boolean aimlock = false;
	@Opt(name = "Unlock before spawn", category = "Aim Lock", sub = "Lock",
			desc = "How long before the Golem spawns the lock lets go, so you can move again (default 1.0s)",
			min = 0, max = 100, tenths = true, suffix = "s")
	public int aimlockrelease = 10;
	@Opt(name = "Lock items", category = "Aim Lock", sub = "Items",
			desc = "Items that allow the lock, by ID: the SkyBlock ID (e.g. the one shown with /golemutils prefire lock add while holding it) or a Minecraft ID like minecraft:bow. Empty list = the lock never engages")
	public List<String> aimlockitems = new ArrayList<>();


	// ---------------- Boss Bar ----------------
	@Opt(name = "Show Golem Bossbar", category = "Boss Bar", sub = "Boss Bar", desc = "Shows a Bossbar for the Endstone Protector")
	public boolean gshowbossbar = true;
	@Opt(name = "Show spawning progress", category = "Boss Bar", sub = "Boss Bar", desc = "Just like when the Wither is spawning")
	public boolean gshowbossbarloading = true;
	@Opt(name = "Show health Number", category = "Boss Bar", sub = "Boss Bar", desc = "Shows maximum and current health")
	public boolean gshowbossbarhealthnumber = true;
	@Opt(name = "Say \"Golem\" above the Bossbar", category = "Boss Bar", sub = "Boss Bar", desc = "Adds a Title to it")
	public boolean gshowbossbarname = true;

	// ---------------- Loot Tracker ----------------
	@Opt(name = "Tier Boost Core Title", category = "Loot Tracker", sub = "Drop Titles", desc = "Display a Title when dropping a Core")
	public boolean gtierboostcoretitle = true;
	@Opt(name = "Legendary Golem Pet Title", category = "Loot Tracker", sub = "Drop Titles", desc = "Display a Title when dropping a Legendary Golem")
	public boolean glegendarygolempettitle = true;
	@Opt(name = "Epic Golem Pet Title", category = "Loot Tracker", sub = "Drop Titles", desc = "Display a Title when dropping a Epic Golem")
	public boolean gepicgolempettitle = true;
	@Opt(name = "Copy Tier Boost Core drops", category = "Loot Tracker", sub = "Copy Drops", desc = "Copies a drop message (with the drop number and time since the last one) to your clipboard when you drop a Core")
	public boolean gtierboostcorecopy = false;
	@Opt(name = "Copy Legendary Golem Pet drops", category = "Loot Tracker", sub = "Copy Drops", desc = "Copies a drop message (with the drop number and time since the last one) to your clipboard when you drop a Legendary Golem")
	public boolean glegendarygolempetcopy = false;
	@Opt(name = "Copy Epic Golem Pet drops", category = "Loot Tracker", sub = "Copy Drops", desc = "Copies a drop message (with the drop number and time since the last one) to your clipboard when you drop an Epic Golem")
	public boolean gepicgolempetcopy = false;

	@Opt(name = "Golem Loot Tracker Toggle", category = "Loot Tracker", sub = "Display", desc = "Shows your Golem drops")
	public boolean gloottracker = true;
	@Opt(name = "Loot Tracker History amount", category = "Loot Tracker", sub = "Display", desc = "How many values GolemUtils should save (default 50)", min = 10, max = 250)
	public int gloottrackerhistory = 50;
	@Opt(name = "Golem Loot Tracker Alignment", category = "Loot Tracker", sub = "Display", desc = "Alignment for Golem Loot Tracker", options = {"Left", "Right", "Center"})
	public int gloottrackera = 0;
	@Opt(name = "Text size for Golem Loot Tracker", category = "Loot Tracker", sub = "Display", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int gloottrackers = 10;
	@Opt(name = "Color the items as original in the Golem Loot Tracker", category = "Loot Tracker", sub = "Display", desc = "for example Tier Boost Core is Gold then")
	public boolean gloottrackerrare = true;
	@Opt(name = "Color for Golem Loot Tracker Text", category = "Loot Tracker", sub = "Display", desc = "Pick a color!", color = true)
	public int gloottrackerc = GREEN;
	@Opt(name = "Take color from HUD category for Golem Loot Tracker", category = "Loot Tracker", sub = "Display", desc = "ignores the above")
	public boolean gloottrackercall = false;

	@Opt(name = "Kills", category = "Tracker Lines", sub = "Kills & Hits", desc = "Shows amount of Kills")
	public boolean gloottrackerkills = true;
	@Opt(name = "Time since last Kill", category = "Tracker Lines", sub = "Kills & Hits", desc = "Shows time since last Kill")
	public boolean gloottrackersincelastkill = true;
	@Opt(name = "Last Hits", category = "Tracker Lines", sub = "Kills & Hits", desc = "Shows amount of Last Hits")
	public boolean gloottrackerlasthits = false;
	@Opt(name = "Time since last hit", category = "Tracker Lines", sub = "Kills & Hits", desc = "Shows time since last hit")
	public boolean gloottrackersincelasthit = false;
	@Opt(name = "Last hit percentage", category = "Tracker Lines", sub = "Kills & Hits", desc = "Shows last hit average")
	public boolean gloottrackerlasthitavg = true;
	@Opt(name = "Last damage", category = "Tracker Lines", sub = "Damage & DPS", desc = "Shows last damage")
	public boolean gloottrackerlastdamage = false;
	@Opt(name = "Avg damage", category = "Tracker Lines", sub = "Damage & DPS", desc = "Shows avg damage (last 10)")
	public boolean gloottrackeravgdamage = false;
	@Opt(name = "Last dps", category = "Tracker Lines", sub = "Damage & DPS", desc = "Shows last dps")
	public boolean gloottrackerlastdps = false;
	@Opt(name = "Avg dps", category = "Tracker Lines", sub = "Damage & DPS", desc = "Shows avg dps (last 10)")
	public boolean gloottrackeravgdps = true;
	@Opt(name = "Last Since S4 Time", category = "Tracker Lines", sub = "Times", desc = "Shows last Since S4 Time")
	public boolean gloottrackerlastsinces4time = false;
	@Opt(name = "Avg Since S4 Time", category = "Tracker Lines", sub = "Times", desc = "Shows avg Since S4 Time (last 10)")
	public boolean gloottrackeravgsinces4time = true;
	@Opt(name = "Last Delay Time", category = "Tracker Lines", sub = "Times", desc = "Shows last Delay Time")
	public boolean gloottrackerlastdelaytime = false;
	@Opt(name = "Avg Delay Time", category = "Tracker Lines", sub = "Times", desc = "Shows avg Delay Time (last 10)")
	public boolean gloottrackeravgdelaytime = false;
	@Opt(name = "Last Fight Time", category = "Tracker Lines", sub = "Times", desc = "Shows last Fight Time")
	public boolean gloottrackerlastfighttime = false;
	@Opt(name = "Avg Fight Time", category = "Tracker Lines", sub = "Times", desc = "Shows avg Fight Time (last 10)")
	public boolean gloottrackeravgfighttime = true;
	@Opt(name = "Last position", category = "Tracker Lines", sub = "Kills & Hits", desc = "Shows last position")
	public boolean gloottrackerlastposition = false;
	@Opt(name = "Zealot kills", category = "Tracker Lines", sub = "Other Drops", desc = "Shows total Zealot kills")
	public boolean gloottrackerzealots = false;
	@Opt(name = "Runecrafting XP", category = "Tracker Lines", sub = "Other Drops", desc = "Shows total earned Runecrafting XP")
	public boolean gloottrackerrunecraftingxp = true;
	@Opt(name = "Bits", category = "Tracker Lines", sub = "Other Drops", desc = "Shows total earned Bits")
	public boolean gloottrackerbits = false;
	@Opt(name = "Enstone Rose", category = "Tracker Lines", sub = "Other Drops", desc = "Shows amount of Endstone Rose")
	public boolean gloottrackerendstonerose = false;
	@Opt(name = "Enchanted End Stone", category = "Tracker Lines", sub = "Other Drops", desc = "Shows amount of Enchanted End Stone")
	public boolean gloottrackerenchantedendstone = false;
	@Opt(name = "Crystal Fragments", category = "Tracker Lines", sub = "Other Drops", desc = "Shows amount of Crystal Fragments")
	public boolean gloottrackercrystalfragments = false;
	@Opt(name = "Epic Golem Pets", category = "Tracker Lines", sub = "Pets & Cores", desc = "Shows amount of Epic Golem Pets")
	public boolean gloottrackerepicgolempets = true;
	@Opt(name = "Time since last Epic Golem Pet", category = "Tracker Lines", sub = "Pets & Cores", desc = "Shows time since last Epic Golem Pet")
	public boolean gloottrackersinceepicgolempet = false;
	@Opt(name = "Epic Golem Pet percentage", category = "Tracker Lines", sub = "Pets & Cores", desc = "Shows Epic Golem Pet average")
	public boolean gloottrackerepicgolempetavg = true;
	@Opt(name = "Legendary Golem Pets", category = "Tracker Lines", sub = "Pets & Cores", desc = "Shows amount of Legendary Golem Pets")
	public boolean gloottrackerlegendarygolempets = true;
	@Opt(name = "Time since last Legendary Golem Pet", category = "Tracker Lines", sub = "Pets & Cores", desc = "Shows time since last Legendary Golem Pet")
	public boolean gloottrackersincelegendarygolempet = false;
	@Opt(name = "Legendary Golem Pet percentage", category = "Tracker Lines", sub = "Pets & Cores", desc = "Shows Legendary Golem Pet average")
	public boolean gloottrackerlegendarygolempetavg = true;
	@Opt(name = "Tier Boost Cores", category = "Tracker Lines", sub = "Pets & Cores", desc = "Shows amount of Tier Boost Cores")
	public boolean gloottrackertierboostcore = true;
	@Opt(name = "Time since last Tier Boost Core", category = "Tracker Lines", sub = "Pets & Cores", desc = "Shows time since last Tier Boost Core")
	public boolean gloottrackersincetierboostcore = true;
	@Opt(name = "Tier Boost Core percentage", category = "Tracker Lines", sub = "Pets & Cores", desc = "Shows Tier Boost Core average")
	public boolean gloottrackertierboostcoreavg = true;

	// ---------------- Alerts ----------------
	@Opt(name = "Stage 4 Title", category = "Alerts", sub = "Stage 4", desc = "Shows a Title when Stage 4 is found")
	public boolean stage4title = true;
	@Opt(name = "Stage 4 Sound", category = "Alerts", sub = "Stage 4", desc = "Plays sound when Stage 4 is found")
	public boolean stage4sound = true;
	@Opt(name = "Stage 4 Sound volume", category = "Alerts", sub = "Stage 4", desc = "Could be very loud (default 50)", min = 0, max = 100)
	public int stage4volume = 50;
	@Opt(name = "Stage 5 Title", category = "Alerts", sub = "Stage 5", desc = "Shows a Title when Stage 5 is found")
	public boolean stage5title = true;
	@Opt(name = "Stage 5 Sound", category = "Alerts", sub = "Stage 5", desc = "Plays sound when Stage 5 is found")
	public boolean stage5sound = true;
	@Opt(name = "Stage 5 Sound volume", category = "Alerts", sub = "Stage 5", desc = "Could be very loud (default 50)", min = 0, max = 100)
	public int stage5volume = 50;
	@Opt(name = "Golem spawn alert", category = "Alerts", sub = "Before Spawn", desc = "Alerts you a set time before the Golem spawns (during Stage 5)")
	public boolean spawnalert = false;
	@Opt(name = "Seconds before spawn", category = "Alerts", sub = "Before Spawn", desc = "When the alert fires (default 10)", min = 1, max = 19)
	public int spawnalerttime = 10;
	@Opt(name = "Spawn alert chat message", category = "Alerts", sub = "Before Spawn", desc = "Sends a chat message")
	public boolean spawnalertchat = true;
	@Opt(name = "Spawn alert title", category = "Alerts", sub = "Before Spawn", desc = "Shows a title on screen")
	public boolean spawnalerttitle = true;
	@Opt(name = "Spawn alert sound", category = "Alerts", sub = "Before Spawn", desc = "Plays a sound")
	public boolean spawnalertsound = true;
	@Opt(name = "Spawn alert sound volume", category = "Alerts", sub = "Before Spawn", desc = "Could be very loud (default 50)", min = 0, max = 100)
	public int spawnalertvolume = 50;
	@Opt(name = "Reboot Sound", category = "Alerts", sub = "Scheduled Update", desc = "Toggle Sound for Scheduled Reboot")
	public boolean sreboots = true;
	@Opt(name = "Reboot Volume", category = "Alerts", sub = "Scheduled Update", desc = "Could be very loud (default 50)", min = 0, max = 100)
	public int srebootvolume = 50;
	@Opt(name = "Update Sound", category = "Alerts", sub = "Game Update", desc = "Toggle Sound for Update Reboot")
	public boolean ureboots = true;
	@Opt(name = "Update Volume", category = "Alerts", sub = "Game Update", desc = "Could be very loud (default 50)", min = 0, max = 100)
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
	@Opt(name = "Dragon Countdown delay message", category = "Dragon", sub = "Countdown", desc = "Sends message in chat for how long the Dragon got delayed")
	public boolean dcountdowndelay = true;
	@Opt(name = "Dragon Countdown Alignment", category = "Dragon", sub = "Countdown", desc = "Alignment for Dragon Countdown", options = {"Left", "Right", "Center"})
	public int dcountdowna = 0;
	@Opt(name = "Text size for Dragon Countdown", category = "Dragon", sub = "Countdown", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int dcountdowns = 10;
	@Opt(name = "Color for Dragon Countdown Text", category = "Dragon", sub = "Countdown", desc = "Pick a color!", color = true)
	public int dcountdownc = GREEN;
	@Opt(name = "Take color from HUD category for Dragon Countdown", category = "Dragon", sub = "Countdown", desc = "ignores the above")
	public boolean dcountdowncall = false;
	@Opt(name = "Dragon fight timer", category = "Dragon", sub = "Dragon Utilities", desc = "Sends message in chat with fight time")
	public boolean dfight = true;
	@Opt(name = "Dragon DPS", category = "Dragon", sub = "Dragon Utilities", desc = "Sends message in chat with your Dragon DPS (also Top 3)")
	public boolean ddps = true;

	/** Category display order on the settings screen. */
	public static final List<String> CATEGORIES = List.of(
			"General", "HUD", "Statue Text", "Prefire Spots", "Aim Helper", "Aim Lock", "Boss Bar",
			"Loot Tracker", "Tracker Lines", "Alerts", "Utilities", "Dragon");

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
		save();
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
