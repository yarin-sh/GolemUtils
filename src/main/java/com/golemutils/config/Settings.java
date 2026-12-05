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

	// ---------------- On Screen ----------------
	@Opt(name = "Give all texts the same Color", category = "On Screen", sub = "Color", desc = "Choose Color below")
	public boolean colorforalltoggle = false;
	@Opt(name = "Color for all Texts", category = "On Screen", sub = "Color", desc = "Pick a color!", color = true)
	public int colorforalltext = GREEN;

	@Opt(name = "Golem Location", category = "On Screen", sub = "Location", desc = "Shows Golem location onscreen")
	public boolean glocation = true;
	@Opt(name = "Golem Location Alignment", category = "On Screen", sub = "Location", desc = "Alignment for Golem Location", options = {"Left", "Right", "Center"})
	public int locationa = 0;
	@Opt(name = "Text size for Location", category = "On Screen", sub = "Location", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int locations = 10;
	@Opt(name = "Color for Location Text", category = "On Screen", sub = "Location", desc = "Pick a color!", color = true)
	public int locationc = GREEN;

	@Opt(name = "Golem Stage", category = "On Screen", sub = "Stage", desc = "Shows Golem Stage onscreen")
	public boolean gstage = true;
	@Opt(name = "Golem Stage Alignment", category = "On Screen", sub = "Stage", desc = "Alignment for Golem Stage", options = {"Left", "Right", "Center"})
	public int stagea = 0;
	@Opt(name = "Text size for Stage", category = "On Screen", sub = "Stage", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int stages = 10;
	@Opt(name = "Color for Stage Text", category = "On Screen", sub = "Stage", desc = "Pick a color!", color = true)
	public int stagec = GREEN;

	@Opt(name = "Golem Countdown", category = "On Screen", sub = "Countdown", desc = "Shows Golem Countdown to spawn")
	public boolean gcountdown = true;
	@Opt(name = "Golem Countdown delay message", category = "On Screen", sub = "Countdown", desc = "Sends message in chat for how long the Golem got delayed")
	public boolean gcountdowndelay = true;
	@Opt(name = "Golem Countdown Alignment", category = "On Screen", sub = "Countdown", desc = "Alignment for Golem Countdown", options = {"Left", "Right", "Center"})
	public int gcountdowna = 0;
	@Opt(name = "Text size for Golem Countdown", category = "On Screen", sub = "Countdown", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int gcountdowns = 10;
	@Opt(name = "Color for Golem Countdown Text", category = "On Screen", sub = "Countdown", desc = "Pick a color!", color = true)
	public int gcountdownc = GREEN;

	@Opt(name = "Since Stage 4 timer", category = "On Screen", sub = "Time Since Stage 4", desc = "Displays Time Since Stage 4")
	public boolean timesinces4 = true;
	@Opt(name = "Send Since Stage 4 Time in chat", category = "On Screen", sub = "Time Since Stage 4", desc = "sends the time in chat")
	public boolean timesinces4chat = true;
	@Opt(name = "Since Stage 4 Alignment", category = "On Screen", sub = "Time Since Stage 4", desc = "Alignment for Since Stage 4", options = {"Left", "Right", "Center"})
	public int timesinces4a = 0;
	@Opt(name = "Text size for Since Stage 4", category = "On Screen", sub = "Time Since Stage 4", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int timesinces4s = 10;
	@Opt(name = "Color for Since Stage 4 Text", category = "On Screen", sub = "Time Since Stage 4", desc = "Pick a color!", color = true)
	public int timesinces4c = GREEN;

	// ---------------- World ----------------
	@Opt(name = "Show text next to the Golem", category = "World", sub = "Text", desc = "Used to locate him easier")
	public boolean golemstatuetext = true;
	@Opt(name = "Only show when Stage 4 or 5", category = "World", sub = "Text", desc = "Hides the text when its not Stage 4 or 5")
	public boolean golemstatuetexthide = false;
	@Opt(name = "Text size for statue text", category = "World", sub = "Text", desc = "Pick a Size (default 15)", min = 3, max = 50)
	public int golemstatuetexts = 15;
	@Opt(name = "Scale the text on distance", category = "World", sub = "Text", desc = "Makes the text larger when being further away")
	public boolean golemstatuetextscale = true;
	@Opt(name = "Color for statue text", category = "World", sub = "Text", desc = "Pick a color!", color = true)
	public int golemstatuetextc = GREEN;
	@Opt(name = "Take color from On Screen category for Statue text", category = "World", sub = "Text", desc = "ignores the above")
	public boolean golemstatuetextcall = false;
	@Opt(name = "Grey background", category = "World", sub = "Text", desc = "give the text a grey background")
	public boolean golemstatuetextbackground = true;
	@Opt(name = "X Offset for statue text", category = "World", sub = "Text", desc = "X coordinate (default 0)", min = -10, max = 10)
	public int golemstatuetextoffx = 0;
	@Opt(name = "Y Offset for statue text", category = "World", sub = "Text", desc = "Y coordinate (default 0)", min = -10, max = 10)
	public int golemstatuetextoffy = 0;
	@Opt(name = "Z Offset for statue text", category = "World", sub = "Text", desc = "Z coordinate (default 0)", min = -10, max = 10)
	public int golemstatuetextoffz = 0;

	@Opt(name = "Show prefire spot", category = "World", sub = "Prefire", desc = "Marks your saved prefire block for the current Golem location (/golemutils prefire set)")
	public boolean prefirespot = true;
	@Opt(name = "Only show prefire spot when Stage 4 or 5", category = "World", sub = "Prefire", desc = "Hides the prefire marker before Stage 4")
	public boolean prefirehide = false;
	@Opt(name = "Show \"PREFIRE\" label", category = "World", sub = "Prefire", desc = "Shows a label above the prefire block")
	public boolean prefirelabel = true;
	@Opt(name = "Prefire distance from spawn", category = "World", sub = "Prefire", desc = "Preferred horizontal distance (blocks) between your prefire spot and the Golem spawn, for /golemutils prefire suggest", min = 3, max = 30)
	public int prefiresuggestdistance = 8;
	@Opt(name = "Auto prefire spot", category = "World", sub = "Prefire", desc = "Within 30 blocks of the statue the Golem is currently at, always show its prefire spot (any stage). Uses your saved spot, or picks the best one automatically if none is saved (needs the Golem spawn point recorded)")
	public boolean prefireauto = false;
	@Opt(name = "Show aim pointer", category = "World", sub = "Prefire", desc = "Shows where to look so arrows land on the Golem spawn point, plus an aim helper under the crosshair")
	public boolean prefireaim = true;
	@Opt(name = "Show arrow arc", category = "World", sub = "Prefire", desc = "Draws the predicted arrow path from you to the Golem spawn point")
	public boolean prefirearc = true;
	@Opt(name = "Prefire shoot timer", category = "World", sub = "Prefire", desc = "Shows Ragnarock / SHOOT cues during Stage 5")
	public boolean prefiretimer = true;
	@Opt(name = "Start shooting (seconds before spawn)", category = "World", sub = "Prefire", desc = "When the SHOOT cue starts (default 7). Ragnarock cue comes 3s earlier", min = 1, max = 20)
	public int prefireshoottime = 7;
	@Opt(name = "Arrow speed (x0.1 blocks/tick)", category = "World", sub = "Prefire", desc = "Arrow launch speed used for aiming. 30 = full charge bow (Minecraft 1.8.9 arrow physics). Raise if arrows land short, lower if long", min = 15, max = 50)
	public int prefirearrowspeed = 30;
	@Opt(name = "Auto record Golem spawn point", category = "World", sub = "Prefire", desc = "Saves where the Golem appears for each statue the first time you see it spawn")
	public boolean prefireautorecord = true;
	@Opt(name = "Color for prefire spot", category = "World", sub = "Prefire", desc = "Pick a color!", color = true)
	public int prefirec = 0xFFFF5555;

	// ---------------- Bossbar ----------------
	@Opt(name = "Show Golem Bossbar", category = "Bossbar", sub = "Bossbar", desc = "Shows a Bossbar for the Endstone Protector")
	public boolean gshowbossbar = true;
	@Opt(name = "Show spawning progress", category = "Bossbar", sub = "Bossbar", desc = "Just like when the Wither is spawning")
	public boolean gshowbossbarloading = true;
	@Opt(name = "Show health Number", category = "Bossbar", sub = "Bossbar", desc = "Shows maximum and current health")
	public boolean gshowbossbarhealthnumber = true;
	@Opt(name = "Say \"Golem\" above the Bossbar", category = "Bossbar", sub = "Bossbar", desc = "Adds a Title to it")
	public boolean gshowbossbarname = true;

	// ---------------- Loot Tracker ----------------
	@Opt(name = "Tier Boost Core Title", category = "Loot Tracker", sub = "Title", desc = "Display a Title when dropping a Core")
	public boolean gtierboostcoretitle = true;
	@Opt(name = "Legendary Golem Pet Title", category = "Loot Tracker", sub = "Title", desc = "Display a Title when dropping a Legendary Golem")
	public boolean glegendarygolempettitle = true;
	@Opt(name = "Epic Golem Pet Title", category = "Loot Tracker", sub = "Title", desc = "Display a Title when dropping a Epic Golem")
	public boolean gepicgolempettitle = true;

	@Opt(name = "Golem Loot Tracker Toggle", category = "Loot Tracker", sub = "Settings", desc = "Shows your Golem drops")
	public boolean gloottracker = true;
	@Opt(name = "Loot Tracker History amount", category = "Loot Tracker", sub = "Settings", desc = "How many values GolemUtils should save (default 50)", min = 10, max = 250)
	public int gloottrackerhistory = 50;
	@Opt(name = "Golem Loot Tracker Alignment", category = "Loot Tracker", sub = "Settings", desc = "Alignment for Golem Loot Tracker", options = {"Left", "Right", "Center"})
	public int gloottrackera = 0;
	@Opt(name = "Text size for Golem Loot Tracker", category = "Loot Tracker", sub = "Settings", desc = "Pick a Size (default 10)", min = 3, max = 50)
	public int gloottrackers = 10;
	@Opt(name = "Color the items as original in the Golem Loot Tracker", category = "Loot Tracker", sub = "Settings", desc = "for example Tier Boost Core is Gold then")
	public boolean gloottrackerrare = true;
	@Opt(name = "Color for Golem Loot Tracker Text", category = "Loot Tracker", sub = "Settings", desc = "Pick a color!", color = true)
	public int gloottrackerc = GREEN;
	@Opt(name = "Take color from On Screen category for Golem Loot Tracker", category = "Loot Tracker", sub = "Settings", desc = "ignores the above")
	public boolean gloottrackercall = false;

	@Opt(name = "Golem Loot Tracker Kills", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your amount of Kills in the Loot Tracker")
	public boolean gloottrackerkills = true;
	@Opt(name = "Golem Loot Tracker time since last Kill", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows you time since last Kill in the Loot Tracker")
	public boolean gloottrackersincelastkill = true;
	@Opt(name = "Golem Loot Tracker Last Hits", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your amount of Last Hits in the Loot Tracker")
	public boolean gloottrackerlasthits = false;
	@Opt(name = "Golem Loot Tracker time since last hit", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows you time since last hit in the Loot Tracker")
	public boolean gloottrackersincelasthit = false;
	@Opt(name = "Golem Loot Tracker last hit percentage", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your last hit average in the Loot Tracker")
	public boolean gloottrackerlasthitavg = true;
	@Opt(name = "Golem Loot Tracker last damage", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your last damage in the Loot Tracker")
	public boolean gloottrackerlastdamage = false;
	@Opt(name = "Golem Loot Tracker avg damage", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your avg damage (last 10) in the Loot Tracker")
	public boolean gloottrackeravgdamage = false;
	@Opt(name = "Golem Loot Tracker last dps", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your last dps in the Loot Tracker")
	public boolean gloottrackerlastdps = false;
	@Opt(name = "Golem Loot Tracker avg dps", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your avg dps (last 10) in the Loot Tracker")
	public boolean gloottrackeravgdps = true;
	@Opt(name = "Golem Loot Tracker last Since S4 Time", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your last Since S4 Time in the Loot Tracker")
	public boolean gloottrackerlastsinces4time = false;
	@Opt(name = "Golem Loot Tracker avg Since S4 Time", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your avg Since S4 Time (last 10) in the Loot Tracker")
	public boolean gloottrackeravgsinces4time = true;
	@Opt(name = "Golem Loot Tracker last Delay Time", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your last Delay Time in the Loot Tracker")
	public boolean gloottrackerlastdelaytime = false;
	@Opt(name = "Golem Loot Tracker avg Delay Time", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your avg Delay Time (last 10) in the Loot Tracker")
	public boolean gloottrackeravgdelaytime = false;
	@Opt(name = "Golem Loot Tracker last Fight Time", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your last Fight Time in the Loot Tracker")
	public boolean gloottrackerlastfighttime = false;
	@Opt(name = "Golem Loot Tracker avg Fight Time", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your avg Fight Time (last 10) in the Loot Tracker")
	public boolean gloottrackeravgfighttime = true;
	@Opt(name = "Golem Loot Tracker last position", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your last position in the Loot Tracker")
	public boolean gloottrackerlastposition = false;
	@Opt(name = "Golem Loot Tracker Zealot kills", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your total Zealot kills in the Loot Tracker")
	public boolean gloottrackerzealots = false;
	@Opt(name = "Golem Loot Tracker Runecrafting XP", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your total earned Runecrafting XP in the Loot Tracker")
	public boolean gloottrackerrunecraftingxp = true;
	@Opt(name = "Golem Loot Tracker Bits", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your total earned Bits in the Loot Tracker")
	public boolean gloottrackerbits = false;
	@Opt(name = "Golem Loot Tracker Enstone Rose", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your amount of Endstone Rose in the Loot Tracker")
	public boolean gloottrackerendstonerose = false;
	@Opt(name = "Golem Loot Tracker Enchanted End Stone", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your amount of Enchanted End Stone in the Loot Tracker")
	public boolean gloottrackerenchantedendstone = false;
	@Opt(name = "Golem Loot Tracker Crystal Fragments", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your amount of Crystal Fragments in the Loot Tracker")
	public boolean gloottrackercrystalfragments = false;
	@Opt(name = "Golem Loot Tracker Epic Golem Pets", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your amount of Epic Golem Pets in the Loot Tracker")
	public boolean gloottrackerepicgolempets = true;
	@Opt(name = "Golem Loot Tracker time since last Epic Golem Pet", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows you time since last Epic Golem Pet in the Loot Tracker")
	public boolean gloottrackersinceepicgolempet = false;
	@Opt(name = "Golem Loot Tracker Epic Golem Pet percentage", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your Epic Golem Pet average in the Loot Tracker")
	public boolean gloottrackerepicgolempetavg = true;
	@Opt(name = "Golem Loot Tracker Legendary Golem Pets", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your amount of Legendary Golem Pets in the Loot Tracker")
	public boolean gloottrackerlegendarygolempets = true;
	@Opt(name = "Golem Loot Tracker time since last Legendary Golem Pet", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows you time since last Legendary Golem Pet in the Loot Tracker")
	public boolean gloottrackersincelegendarygolempet = false;
	@Opt(name = "Golem Loot Tracker Legendary Golem Pet percentage", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your Legendary Golem Pet average in the Loot Tracker")
	public boolean gloottrackerlegendarygolempetavg = true;
	@Opt(name = "Golem Loot Tracker Tier Boost Cores", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your amount of Tier Boost Cores in the Loot Tracker")
	public boolean gloottrackertierboostcore = true;
	@Opt(name = "Golem Loot Tracker time since last Tier Boost Core", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows you time since last Tier Boost Core in the Loot Tracker")
	public boolean gloottrackersincetierboostcore = true;
	@Opt(name = "Golem Loot Tracker Tier Boost Core percentage", category = "Loot Tracker", sub = "Text - Tracker", desc = "Shows your Tier Boost Core average in the Loot Tracker")
	public boolean gloottrackertierboostcoreavg = true;

	// ---------------- Sound & Titles ----------------
	@Opt(name = "Stage 4 Title", category = "Sound & Titles", sub = "Stage 4", desc = "Shows a Title when Stage 4 is found")
	public boolean stage4title = true;
	@Opt(name = "Stage 4 Sound", category = "Sound & Titles", sub = "Stage 4", desc = "Plays sound when Stage 4 is found")
	public boolean stage4sound = true;
	@Opt(name = "Stage 4 Sound volume", category = "Sound & Titles", sub = "Stage 4", desc = "Could be very loud (default 50)", min = 0, max = 100)
	public int stage4volume = 50;
	@Opt(name = "Stage 5 Title", category = "Sound & Titles", sub = "Stage 5", desc = "Shows a Title when Stage 5 is found")
	public boolean stage5title = true;
	@Opt(name = "Stage 5 Sound", category = "Sound & Titles", sub = "Stage 5", desc = "Plays sound when Stage 5 is found")
	public boolean stage5sound = true;
	@Opt(name = "Stage 5 Sound volume", category = "Sound & Titles", sub = "Stage 5", desc = "Could be very loud (default 50)", min = 0, max = 100)
	public int stage5volume = 50;
	@Opt(name = "Golem spawn alert", category = "Sound & Titles", sub = "Before Spawn", desc = "Alerts you a set time before the Golem spawns (during Stage 5)")
	public boolean spawnalert = false;
	@Opt(name = "Seconds before spawn", category = "Sound & Titles", sub = "Before Spawn", desc = "When the alert fires (default 10)", min = 1, max = 19)
	public int spawnalerttime = 10;
	@Opt(name = "Spawn alert chat message", category = "Sound & Titles", sub = "Before Spawn", desc = "Sends a chat message")
	public boolean spawnalertchat = true;
	@Opt(name = "Spawn alert title", category = "Sound & Titles", sub = "Before Spawn", desc = "Shows a title on screen")
	public boolean spawnalerttitle = true;
	@Opt(name = "Spawn alert sound", category = "Sound & Titles", sub = "Before Spawn", desc = "Plays a sound")
	public boolean spawnalertsound = true;
	@Opt(name = "Spawn alert sound volume", category = "Sound & Titles", sub = "Before Spawn", desc = "Could be very loud (default 50)", min = 0, max = 100)
	public int spawnalertvolume = 50;
	@Opt(name = "Reboot Sound", category = "Sound & Titles", sub = "Scheduled Update", desc = "Toggle Sound for Scheduled Reboot")
	public boolean sreboots = true;
	@Opt(name = "Reboot Volume", category = "Sound & Titles", sub = "Scheduled Update", desc = "Could be very loud (default 50)", min = 0, max = 100)
	public int srebootvolume = 50;
	@Opt(name = "Update Sound", category = "Sound & Titles", sub = "Game Update", desc = "Toggle Sound for Update Reboot")
	public boolean ureboots = true;
	@Opt(name = "Update Volume", category = "Sound & Titles", sub = "Game Update", desc = "Could be very loud (default 50)", min = 0, max = 100)
	public int urebootvolume = 50;

	// ---------------- Other ----------------
	@Opt(name = "Golem fight timer", category = "Other", sub = "Utilities", desc = "Sends message in chat with fight time")
	public boolean gfight = true;
	@Opt(name = "Golem DPS", category = "Other", sub = "Utilities", desc = "Sends message in chat with your Golem DPS (also Top 3)")
	public boolean gdps = true;
	@Opt(name = "Drop Quality", category = "Other", sub = "Utilities", desc = "Gives information about your possible drops")
	public boolean gdrops = true;
	@Opt(name = "Restart checker", category = "Other", sub = "Utilities", desc = "Usually server restart after day 31")
	public boolean serverday = true;
	@Opt(name = "Click playernames to pv", category = "Other", sub = "Utilities", desc = "Click playername in Leaderboard to /pv them")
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
	@Opt(name = "Take color from On Screen category for Dragon Countdown", category = "Dragon", sub = "Countdown", desc = "ignores the above")
	public boolean dcountdowncall = false;
	@Opt(name = "Dragon fight timer", category = "Dragon", sub = "Dragon Utilities", desc = "Sends message in chat with fight time")
	public boolean dfight = true;
	@Opt(name = "Dragon DPS", category = "Dragon", sub = "Dragon Utilities", desc = "Sends message in chat with your Dragon DPS (also Top 3)")
	public boolean ddps = true;

	/** Category display order on the settings screen. */
	public static final List<String> CATEGORIES = List.of(
			"General", "On Screen", "World", "Bossbar", "Loot Tracker", "Sound & Titles", "Other", "Dragon");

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
