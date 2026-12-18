package com.golemutils.feature;

import com.golemutils.GolemUtils;
import com.golemutils.config.Settings;
import com.golemutils.data.GolemData;
import com.golemutils.util.Chat;
import com.golemutils.util.GameInfo;
import com.golemutils.util.Scheduler;
import com.golemutils.util.TextUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Core mod logic: Golem statue scanning, stage tracking, chat message handling (countdowns,
 * fight timers, DPS, drop quality, loot tracker), sounds and titles.
 *
 * <p>All state is static and only touched from the client thread.
 */
public final class GolemTracker {
	private GolemTracker() {}

	// ------------------------------------------------------------------ constants
	/** Stage value while the stage has not been determined yet. */
	public static final int STAGE_SCANNING = -1;
	/** Stage value once the Golem has spawned. */
	public static final int STAGE_SPAWNED = 6;

	/** The six statue locations: name, scan x, scan z, text x, text z. */
	private record StatueSpot(String name, int x, int z, double textX, double textZ) {}

	/** Command ids for the statue locations, same order as {@link #SPOTS}. */
	public static final String[] SPOT_IDS = {"left", "middlefront", "middlecenter", "middlebehind", "rightfront", "rightbehind"};

	private static final StatueSpot[] SPOTS = {
			new StatueSpot("Left", -649, -219, -648.5, -218.5),
			new StatueSpot("Middle Front", -644, -269, -643.5, -268.5),
			new StatueSpot("Middle Center", -689, -273, -688.5, -272.5),
			new StatueSpot("Middle Behind", -727, -284, -726.5, -283.5),
			new StatueSpot("Right Front", -639, -328, -638.5, -327.5),
			new StatueSpot("Right Behind", -678, -332, -677.5, -331.5),
	};

	// Chat patterns, matched against the message with all formatting removed.
	private static final Pattern BEWARE = Pattern.compile("^\\s*BEWARE - An End Stone Protector has risen!");
	private static final Pattern TREMOR = Pattern.compile("^\\s*You feel a tremor from beneath the earth!");
	private static final Pattern RISING = Pattern.compile("^\\s*The ground begins to shake as an End Stone Protector rises from below!");
	private static final Pattern GOLEM_DOWN = Pattern.compile("^\\s+END STONE PROTECTOR DOWN!");
	private static final Pattern FINAL_BLOW = Pattern.compile("^\\s*(.+?) dealt the final blow\\.");
	/** Leaderboard line "1st Damager - [RANK] Name - 1,234,567". */
	private static final Pattern LEADERBOARD = Pattern.compile("^\\s*(.+?) - (.+?) - ([\\d,]+)\\s*$");
	private static final Pattern YOUR_DAMAGE = Pattern.compile("Your Damage: ([\\d,]+)");
	private static final Pattern POSITION = Pattern.compile("\\(Position #(\\d+)\\)");
	private static final Pattern ZEALOTS = Pattern.compile("Zealots Contributed: (\\d+)/100");
	private static final Pattern RUNECRAFTING = Pattern.compile("Runecrafting: \\+([\\d,]+) XP");
	private static final Pattern LAST_NUMBER = Pattern.compile("(\\d+)(?!.*\\d)");
	private static final Pattern DRAGON_EGG = Pattern.compile("^\\s*☬ The Dragon Egg has spawned!");
	private static final Pattern REBOOT = Pattern.compile("^\\[Important] This server will restart soon: Scheduled Reboot");
	private static final Pattern UPDATE = Pattern.compile("^\\[Important] This server will restart soon: (For a game update|Game Update)");
	private static final Pattern RANK = Pattern.compile("\\[[\\w+\\-]+] ");
	private static final Pattern GOLEM_HP = Pattern.compile("End Stone Protector (\\S+?)/(\\S+?)❤");
	private static final Pattern EMOJIS = Pattern.compile("[🐍👹🌠🎂🎉🎁🏀⚽🍭👾🔮👽💣🍫]");

	// ------------------------------------------------------------------ location state
	public static boolean inEnd;
	public static boolean inDragonNest;
	public static String loc = "Scanning...";
	public static int stage = STAGE_SCANNING;
	/** Last statue location name seen in {@link #loc} (kept after the Golem spawns). Null if none this lobby. */
	public static String lastSpotLoc;
	/** Time (ms) Stage 5 started ("The ground begins to shake"), 0 if unknown. The Golem spawns ~20s later. */
	public static long stage5Start;
	private static boolean gloc;
	private static boolean golemDied;
	private static final boolean[] scanned = new boolean[SPOTS.length];

	// world text
	public static boolean statueTextToggle;
	public static Double statueTextX;
	public static Double statueTextZ;

	// bossbar
	public static boolean bossInRange;
	public static boolean displayBar;
	public static boolean bossbarLoading;
	public static int bossbarLoadingNumber = 1;
	public static boolean bossbarOffsetObjective;
	public static boolean bossbarOffsetDragon;
	public static long currentHpInt = 5_000_000;
	public static String currentHp = "5M";
	public static long maxHpInt = 5_000_000;
	public static String maxHp = "5M";

	// fight timers (epoch millis; null = unknown)
	private static Long gTime;
	/** Whether the "x seconds before spawn" alert already fired for this Stage 5. */
	private static boolean spawnAlertFired;
	/** Time (ms) the 8th summoning eye was placed, 0 if not seen. Used for the dragon fight time fallback. */
	private static long eightEyesAt;
	private static double gFight;
	private static Long dTime;
	private static double dFight;

	// DPS
	private static boolean gDamage;
	private static boolean dDamage;
	private static final List<String> gDamageArray = new ArrayList<>();
	private static final List<String> dDamageArray = new ArrayList<>();
	private static long gYourDamageDps;
	private static long dYourDamageDps;

	// drop quality
	private static String gFirstPlaceDamage;
	private static boolean gFirstPlaceDamageToggle;
	private static String gYourDamage;
	private static boolean gYourDamageToggle;
	private static String golemPlace;
	private static boolean golemPlaceToggle;
	private static boolean gZealotKillsToggle;
	private static boolean gDropsGetting;

	// loot tracker
	private static boolean gHasLastHit;
	private static boolean gOver0DmgCheck;
	private static boolean gOver0Dmg;
	private static boolean gScanLoot;
	private static long gScanLootUntil;
	private static boolean gEndStoneRose;
	private static boolean gEnchantedEndStone;
	private static boolean gCrystalFragment;
	private static boolean g4thDrop;
	/** True once this fight's Protection VII Book was counted. */
	private static boolean gProtBook;

	// countdowns
	public static boolean gCountdownToggle;
	public static long gCountdownStart = System.currentTimeMillis();
	public static boolean dCountdownToggle;
	public static long dCountdownStart = System.currentTimeMillis();
	public static long timeSinceS4Start = System.currentTimeMillis();

	// tick bookkeeping
	private static long tickCounter;
	private static int scanTickAccumulator;
	private static ClientLevel lastLevel;

	private static Settings s() {
		return Settings.INSTANCE;
	}

	private static GolemData.LootTracker data() {
		return GolemData.INSTANCE.lootTracker;
	}

	/**
	 * Whether the player is in a place where the Golem features are active.
	 *
	 * @return true in The End / Dragon's Nest
	 */
	public static boolean active() {
		return inEnd || inDragonNest;
	}

	/**
	 * Maps a command id like "middlefront" to the location name "Middle Front".
	 *
	 * @param id command id (case-insensitive)
	 * @return the location name, or null if unknown
	 */
	public static String spotNameForId(String id) {
		for (int i = 0; i < SPOT_IDS.length; i++) {
			if (SPOT_IDS[i].equalsIgnoreCase(id)) return SPOTS[i].name;
		}
		return null;
	}

	/**
	 * Lists the six statue location names in order.
	 *
	 * @return location names
	 */
	public static List<String> spotNames() {
		List<String> out = new ArrayList<>();
		for (StatueSpot s : SPOTS) out.add(s.name);
		return out;
	}

	/**
	 * The point where the Golem appears for a statue location (same point as the "GOLEM" label).
	 *
	 * @param name location name, e.g. "Middle Front"
	 * @return the point, or null for an unknown name
	 */
	public static net.minecraft.world.phys.Vec3 golemPoint(String name) {
		for (StatueSpot s : SPOTS) {
			if (s.name.equals(name)) return new net.minecraft.world.phys.Vec3(s.textX, 7.5, s.textZ);
		}
		return null;
	}

	/**
	 * Whether a location name is one of the six statue spots.
	 *
	 * @param name location name
	 * @return true for a statue spot
	 */
	public static boolean isSpotName(String name) {
		for (StatueSpot s : SPOTS) if (s.name.equals(name)) return true;
		return false;
	}

	/**
	 * Human-readable stage for the HUD.
	 *
	 * @return "Scanning...", "Spawned" or the stage number
	 */
	public static String stageText() {
		if (stage == STAGE_SCANNING) return "Scanning...";
		if (stage == STAGE_SPAWNED) return "Spawned";
		return Integer.toString(stage);
	}

	// ================================================================== ticking

	/**
	 * Called every client tick (20/s). Runs the periodic checks at their rates and detects world changes.
	 *
	 * @param mc the client
	 */
	public static void tick(Minecraft mc) {
		Scheduler.tick();
		PersonalBests.tick();

		if (mc.level != lastLevel) {
			if (lastLevel != null || mc.level != null) onWorldChange();
			lastLevel = mc.level;
		}
		if (mc.level == null || mc.player == null) return;

		tickCounter++;
		// every tick
		golemEntityCheck();
		fightTimeFallback(mc);
		spawnAlertCheck();
		if (isSpotName(loc)) lastSpotLoc = loc;
		SpawnRecorder.tick();
		statueTextCoords();
		PrefireRenderer.tick();
		scanForLoot();
		// 10 times per second
		if (tickCounter % 2 == 0) bossbarNumber();
		// 5 times per second
		if (tickCounter % 4 == 0) {
			if (tickCounter % 20 == 0) endCheck(); // tab list / sidebar: once a second is enough
			if (bossInRange && s().gshowbossbar) updateBossbarOffsets();
			HudRenderer.updateLootTrackerText();
			getGolemHealth();
		}
		// every 2 seconds
		if (tickCounter % 40 == 0) golemInScoreboard();
		// every second
		if (tickCounter % 20 == 0) inSkyblockCheck();

		// statue scanner, at the configured scanning rate
		int[] rates = {1, 3, 5, 10, 15};
		int fps = rates[Math.max(0, Math.min(rates.length - 1, s().scanningrate))];
		scanTickAccumulator += fps;
		if (scanTickAccumulator >= 20) {
			scanTickAccumulator -= 20;
			scanStatue();
		}
	}

	/** Resets all per-lobby state when the world changes. */
	private static void onWorldChange() {
		PrefireRenderer.clearSuggestion();
		PrefireRenderer.releaseAimLock();
		SpawnRecorder.reset();
		lastSpotLoc = null;
		stage5Start = 0;
		gloc = false;
		inEnd = false;
		inDragonNest = false;
		java.util.Arrays.fill(scanned, false);
		loc = "Scanning...";
		stage = STAGE_SCANNING;
		golemDied = false;

		statueTextToggle = false;
		statueTextX = null;
		statueTextZ = null;

		currentHpInt = 5_000_000;
		currentHp = "5M";
		maxHpInt = 5_000_000;
		maxHp = "5M";
		displayBar = false;
		bossbarLoading = false;
		bossbarOffsetObjective = false;
		bossbarOffsetDragon = false;

		gCountdownToggle = false;
		gCountdownStart = System.currentTimeMillis();
		dCountdownToggle = false;
		dCountdownStart = System.currentTimeMillis();
		timeSinceS4Start = System.currentTimeMillis();

		gFight = 0;
		gTime = null;
		eightEyesAt = 0;
		dFight = 0;
		dTime = null;

		gDamage = false;
		dDamage = false;
		gDamageArray.clear();
		dDamageArray.clear();

		gHasLastHit = false;
		gOver0DmgCheck = false;
		gOver0Dmg = false;
		gScanLoot = false;
		gEndStoneRose = false;
		gEnchantedEndStone = false;
		gCrystalFragment = false;
		g4thDrop = false;
		gProtBook = false;
	}

	/** Shows the welcome / update message once you are in SkyBlock. */
	private static void inSkyblockCheck() {
		if (!GameInfo.scoreboardTitle().toLowerCase().contains("skyblock")) return;
		GolemData d = GolemData.INSTANCE;
		if (!d.info.started) {
			d.info.started = true;
			Scheduler.runLater(5000, () -> {
				GolemData.save();
				String name = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getName().getString() : "";
				Chat.send(Chat.join(Chat.START_SEPARATOR + "\n &pWelcome to &u&lGolemUtils " + name + "&p!\n &pThis Mod is made for people who grind the End Stone Protector a lot. It has many different features and also contains some stuff for Dragons, go explore them!\n",
						Chat.suggest("   &u[Help Menu]\n", "/golemutils help", "&pClick to type command"),
						Chat.END_SEPARATOR));
			});
		}
		if (!GolemUtils.VERSION.equals(d.info.version)) {
			d.info.version = GolemUtils.VERSION;
			Scheduler.runLater(5000, () -> {
				GolemData.save();
				Chat.send(Chat.PREFIX + " GolemUtils updated to " + GolemUtils.VERSION + "!");
			});
		}
	}

	/** Detects whether you are in The End / Dragon's Nest via tab list and sidebar. */
	private static void endCheck() {
		if (!s().overall) return;
		if (s().scaninend && !inEnd) {
			for (String name : GameInfo.tabListNames()) {
				if (name.trim().equals("Area: The End")) {
					inEnd = true;
					break;
				}
			}
		}
		if (!inDragonNest) {
			for (String line : GameInfo.scoreboardLines()) {
				if (EMOJIS.matcher(line).replaceAll("").trim().equals("⏣ Dragon's Nest")) {
					inDragonNest = true;
					break;
				}
			}
		}
	}

	// ================================================================== statue scanning

	/** Scans the six statue spots for the Golem head/terracotta to find location and stage. */
	private static void scanStatue() {
		Settings st = s();
		if (!st.overall) return;
		if (!active()) return;
		if (gloc) return;
		if (!(st.glocation || st.gstage || st.stage4sound || st.stage5sound || st.stage4title || st.stage5title
				|| st.gcountdown || st.timesinces4 || st.ddps || st.golemstatuetext)) return;

		for (int i = 0; i < SPOTS.length; i++) {
			if (!scanned[i]) scanSpot(i);
		}
		boolean all = true;
		for (boolean b : scanned) all &= b;
		if (all && stage != 0) {
			gloc = true;
			stage = 0;
			loc = "No Golem";
		}
	}

	/**
	 * Checks one statue spot. A Golem piece sits at y=5 (stage 1) up to y=9 (stage 5).
	 *
	 * @param i index into {@link #SPOTS}
	 */
	private static void scanSpot(int i) {
		StatueSpot spot = SPOTS[i];
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return;
		// Chunk not loaded yet.
		BlockPos base = new BlockPos(spot.x, 1, spot.z);
		if (!level.hasChunkAt(base) || level.getBlockState(base).isAir()) return;

		for (int st = 1; st <= 5; st++) {
			if (isGolemPiece(level, spot.x, 4 + st, spot.z)) {
				gloc = true;
				loc = spot.name;
				if (st == 4) {
					stage = 4;
					stage4Alert();
					stage4Title();
					serverDayCheck();
				} else if (st == 5) {
					if (stage != 5) {
						stage5Alert();
						stage5Title();
					}
					stage = 5;
				} else {
					stage = st;
				}
				return;
			}
		}
		scanned[i] = true;
	}

	/**
	 * Whether the block is a skull or (stained) terracotta sitting on end stone.
	 *
	 * @param level the world
	 * @param x     block x
	 * @param y     block y
	 * @param z     block z
	 * @return true if this is part of the Golem statue
	 */
	private static boolean isGolemPiece(ClientLevel level, int x, int y, int z) {
		BlockState state = level.getBlockState(new BlockPos(x, y, z));
		Block block = state.getBlock();
		boolean piece = block instanceof AbstractSkullBlock
				|| BuiltInRegistries.BLOCK.getKey(block).getPath().endsWith("terracotta");
		return piece && level.getBlockState(new BlockPos(x, y - 1, z)).is(Blocks.END_STONE);
	}

	/** Detects a spawned Golem via the "Protector HP" sidebar line. */
	private static void golemInScoreboard() {
		Settings st = s();
		if (!st.overall || !active()) return;
		if (!(st.glocation || st.gstage)) return;
		if (golemDied || stage == STAGE_SPAWNED) return;
		if (stage == STAGE_SCANNING || stage == 0) {
			for (String line : GameInfo.scoreboardLines()) {
				if (line.contains("Protector HP: ")) {
					markSpawned();
					break;
				}
			}
		}
	}

	/**
	 * Starts the fight timers from the world when the spawn chat message was missed, so the fight
	 * time is not shown as "spawn time unknown". The Golem timer
	 * starts when its "End Stone Protector" name tag appears within 40 s of Stage 5; the Dragon timer
	 * when an Ender Dragon appears within 60 s of the 8th eye. Only fresh spawns count, so joining a
	 * lobby mid-fight still says "unknown" instead of a wrong time.
	 *
	 * @param mc the client
	 */
	private static void fightTimeFallback(Minecraft mc) {
		if (!s().overall || mc.level == null) return;
		long now = System.currentTimeMillis();
		if (gTime == null && !golemDied && stage5Start > 0 && now - stage5Start < 40_000) {
			if (golemStand() != null) gTime = now;
		}
		if (dTime == null && eightEyesAt > 0 && now - eightEyesAt < 60_000) {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
					dTime = now;
					break;
				}
			}
		}
	}

	/** Detects a spawned Golem via its name tag armor stand. */
	private static void golemEntityCheck() {
		Settings st = s();
		if (!st.overall) return;
		if (!(st.glocation || st.gstage)) return;
		if (!active() || golemDied) return;
		if (stage == STAGE_SCANNING || stage == 0) {
			if (golemStand() != null) markSpawned();
		}
	}

	/** Sets location/stage to "Spawned" and plays the stage 5 alert. */
	private static void markSpawned() {
		loc = "Spawned";
		stage = STAGE_SPAWNED;
		stage5Alert();
		stage5Title();
	}

	/**
	 * Advances the stage after a tremor message and restarts scanning when needed.
	 */
	private static void locRescan() {
		if (stage == 0 || stage == STAGE_SPAWNED) {
			loc = "Scanning...";
			java.util.Arrays.fill(scanned, false);
			gloc = false;
			statueTextToggle = false;
		}
		if (stage >= 0 && stage <= 3) {
			stage++;
		}
		if (stage == 4 && active()) {
			stage4Alert();
			stage4Title();
			serverDayCheck();
		}
	}

	/** Warns when the lobby is old enough that it may restart before the Golem spawns. */
	private static void serverDayCheck() {
		if (!s().overall || !s().serverday || !active()) return;
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return;
		double serverDay = level.getGameTime() / 20.0 / 60.0 / 20.0;
		if (serverDay >= 32 && serverDay <= 40) {
			Scheduler.runLater(100, () -> Chat.prefixed("This lobby might &crestart &pbefore the Golem spawns (Day: " + TextUtil.fixed(serverDay, 2) + ")."));
		}
	}

	/** Remembers where to draw the floating "GOLEM" text. */
	private static void statueTextCoords() {
		if (!s().overall || !s().golemstatuetext) return;
		if (statueTextToggle) return;
		if (stage == 0 || stage == STAGE_SPAWNED || loc.equals("Scanning...") || loc.equals("No Golem")) return;
		for (StatueSpot spot : SPOTS) {
			if (spot.name.equals(loc)) {
				statueTextToggle = true;
				statueTextX = spot.textX;
				statueTextZ = spot.textZ;
				return;
			}
		}
	}

	// ================================================================== bossbar

	/** Reads the Golem's health from its name tag. */
	private static void getGolemHealth() {
		if (!s().overall || !s().gshowbossbar || !active()) return;
		bossInRange = false;
		ArmorStand stand = golemStand();
		if (stand != null) {
			bossInRange = true;
			Matcher m = GOLEM_HP.matcher(plainName(stand));
			if (!m.find()) return;
			currentHp = m.group(1);
			maxHp = m.group(2);
			displayBar = true;
			Long cur = parseHp(currentHp);
			if (cur != null) currentHpInt = cur;
			Long max = parseHp(maxHp);
			if (max != null) maxHpInt = max;
		}
	}

	/**
	 * Parses Hypixel's short health format ("4.5M", "300k", "0").
	 *
	 * @param s the health text
	 * @return the value, or null if it cannot be parsed
	 */
	private static Long parseHp(String s) {
		try {
			if (s.endsWith("k")) return Math.round(Double.parseDouble(s.substring(0, s.length() - 1)) * 1000);
			if (s.endsWith("M")) return Math.round(Double.parseDouble(s.substring(0, s.length() - 1)) * 1_000_000);
			return Math.round(Double.parseDouble(s.replace(",", "")));
		} catch (NumberFormatException e) {
			return null;
		}
	}

	/** Advances the spawning progress bar. */
	private static void bossbarNumber() {
		if (!s().overall || !s().gshowbossbar || !bossbarLoading) return;
		if (bossbarLoadingNumber <= 199) bossbarLoadingNumber++;
	}

	/** Updates the "Objective"/"Dragon HP" offset flags from the sidebar. */
	public static void updateBossbarOffsets() {
		for (String line : GameInfo.scoreboardLines()) {
			String l = EMOJIS.matcher(line).replaceAll("").trim();
			if (l.contains("Objective")) bossbarOffsetObjective = true;
			if (l.contains("Dragon HP:")) bossbarOffsetDragon = true;
		}
	}

	// ================================================================== sounds & titles

	/**
	 * Plays a sound 20 times at once to make it louder.
	 *
	 * @param sound  the sound
	 * @param volume volume 0..1
	 * @param pitch  pitch (Minecraft clamps to 0.5..2)
	 */
	private static void playLoud(SoundEvent sound, float volume, float pitch) {
		Minecraft mc = Minecraft.getInstance();
		for (int c = 0; c < 20; c++) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
		}
	}

	/** Stage 4 sound. */
	public static void stage4Sound() {
		playLoud(SoundEvents.IRON_GOLEM_HURT, s().stage4volume / 100f, 1f);
	}

	/** Spawn alert sound. */
	public static void spawnAlertSound() {
		playLoud(SoundEvents.PLAYER_LEVELUP, s().spawnalertvolume / 100f, 1f);
	}

	/**
	 * Fires the "Golem spawns in x seconds" alert once per Stage 5, x being the "Seconds before spawn"
	 * setting. Timed from the Stage 5 chat message; the Golem spawns about 20 s after it (it can be
	 * delayed, which the alert can't know about).
	 */
	private static void spawnAlertCheck() {
		Settings st = s();
		if (spawnAlertFired || !st.overall || !st.spawnalert || !active() || stage != 5 || stage5Start == 0) return;
		double left = 20.0 - (System.currentTimeMillis() - stage5Start) / 1000.0;
		if (left > st.spawnalerttime) return;
		spawnAlertFired = true;
		if (left <= 0) return; // too late (e.g. setting changed mid-countdown)
		String text = "Golem spawns in " + st.spawnalerttime + "s!";
		if (st.spawnalertchat) Chat.prefixed("&c&l" + text);
		if (st.spawnalerttitle) showTitle("&c" + text, "", 5, 30, 5);
		if (st.spawnalertsound) spawnAlertSound();
	}

	/** Stage 5 sound. */
	public static void stage5Sound() {
		playLoud(SoundEvents.ANVIL_LAND, s().stage5volume / 100f, 1f);
	}

	/** Scheduled reboot sound. */
	public static void rebootSound() {
		playLoud(SoundEvents.IRON_GOLEM_DEATH, s().srebootvolume / 100f, 0f);
	}

	/** Game update sound. */
	public static void updateSound() {
		playLoud(SoundEvents.IRON_GOLEM_DEATH, s().urebootvolume / 100f, 0f);
	}

	private static void stage4Alert() {
		if (s().stage4sound) stage4Sound();
	}

	private static void stage5Alert() {
		if (s().stage5sound) stage5Sound();
	}

	private static void stage4Title() {
		if (s().stage4title) showTitle("&cGolem Stage 4", "", 5, 40, 5);
	}

	private static void stage5Title() {
		if (s().stage5title) showTitle("&cGolem Stage 5", "", 5, 40, 5);
	}

	/**
	 * Shows a title on screen (Client.showTitle()).
	 *
	 * @param title    title text with '&amp;' codes
	 * @param subtitle subtitle text with '&amp;' codes
	 * @param fadeIn   fade-in ticks
	 * @param stay     stay ticks
	 * @param fadeOut  fade-out ticks
	 */
	public static void showTitle(String title, String subtitle, int fadeIn, int stay, int fadeOut) {
		Minecraft mc = Minecraft.getInstance();
		mc.gui.hud.setTimes(fadeIn, stay, fadeOut);
		mc.gui.hud.setSubtitle(Chat.text(subtitle));
		mc.gui.hud.setTitle(Chat.text(title));
	}

	// ================================================================== entity helpers

	/**
	 * Lists all armor stands in the loaded world.
	 *
	 * @return armor stands (possibly empty)
	 */
	static List<ArmorStand> armorStands() {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return List.of();
		// Built once per tick and shared by all checks (the End has hundreds of entities).
		if (standsTick == tickCounter && standsLevel == level) return stands;
		List<ArmorStand> out = new ArrayList<>();
		for (Entity e : level.entitiesForRendering()) {
			if (e instanceof ArmorStand a && a.hasCustomName()) out.add(a);
		}
		stands = out;
		standsTick = tickCounter;
		standsLevel = level;
		golemStandTick = -1;
		return out;
	}

	// Per-tick caches for armorStands() / golemStand().
	private static List<ArmorStand> stands = List.of();
	private static long standsTick = -1;
	private static ClientLevel standsLevel;
	private static ArmorStand golemStand;
	private static long golemStandTick = -1;

	/**
	 * Finds the Golem's "End Stone Protector" name tag (cached for the tick).
	 *
	 * @return the name tag armor stand, or null if none is loaded
	 */
	static ArmorStand golemStand() {
		List<ArmorStand> all = armorStands();
		if (golemStandTick == tickCounter) return golemStand;
		golemStand = null;
		for (ArmorStand a : all) {
			if (plainName(a).contains("End Stone Protector")) {
				golemStand = a;
				break;
			}
		}
		golemStandTick = tickCounter;
		return golemStand;
	}

	/**
	 * An entity's name as plain text (no colors). Cheaper than {@link #nameOf(Entity)}.
	 *
	 * @param e the entity
	 * @return plain name
	 */
	static String plainName(Entity e) {
		Component name = e.getCustomName();
		return TextUtil.strip((name != null ? name : e.getName()).getString());
	}

	/**
	 * Returns an entity's display name with legacy '§' formatting codes.
	 *
	 * @param e the entity
	 * @return formatted name
	 */
	static String nameOf(Entity e) {
		Component name = e.getCustomName();
		return TextUtil.toLegacy(name != null ? name : e.getName());
	}

	// ================================================================== chat

	/**
	 * Optionally rewrites an incoming message. Implements "Click playernames to pv": the final blow and
	 * top-3 leaderboard lines become clickable and run /pv for that player.
	 *
	 * @param message the incoming message
	 * @return the message to display
	 */
	public static Component modifyMessage(Component message) {
		if (!s().overall || !s().pvleaderboard) return message;
		String plain = TextUtil.strip(TextUtil.toLegacy(message));
		if (plain.contains(":")) return message;
		String ign = null;
		Matcher fb = FINAL_BLOW.matcher(plain);
		Matcher lb = LEADERBOARD.matcher(plain);
		if (fb.find()) ign = fb.group(1);
		else if (lb.find()) ign = lb.group(2);
		if (ign == null) return message;
		String player = stripRank(ign).trim();
		if (player.isEmpty() || player.contains(" ")) return message;
		Component hoverText = Chat.text("&v" + Chat.PREFIX + " Click to pv " + player + ".");
		return message.copy().withStyle(st -> st
				.withClickEvent(new ClickEvent.RunCommand("/pv " + player))
				.withHoverEvent(new HoverEvent.ShowText(hoverText)));
	}

	/**
	 * Handles one incoming (non action bar) game message. Handlers run in a fixed order.
	 *
	 * @param message the incoming message
	 */
	public static void onChat(Component message) {
		PersonalBests.holdAnnouncements(); // personal bests wait until the Golem's death message is done
		String plain = TextUtil.strip(TextUtil.toLegacy(message));
		// Hypixel can send several lines (or a line wrapped in blank lines) as one message: handle each line.
		for (String line : plain.split("\\R")) {
			if (!line.isBlank()) onChatLine(line);
		}
	}

	/**
	 * Handles one line of an incoming game message.
	 *
	 * @param plain the line without formatting codes
	 */
	private static void onChatLine(String plain) {
		boolean hasColon = plain.contains(":");
		boolean indented = plain.startsWith("   ");

		if (!hasColon && BEWARE.matcher(plain).find()) onBeware();
		if (TREMOR.matcher(plain).find()) onTremor();
		if (!hasColon && RISING.matcher(plain).find()) onRising();
		if (GOLEM_DOWN.matcher(plain).find()) onGolemDown();
		if (!hasColon && plain.contains("DRAGON DOWN!")) onDragonDown();
		if (!hasColon && plain.contains("Dragon has spawned!")) onDragonSpawned();
		if (DRAGON_EGG.matcher(plain).find() && s().overall) bossbarOffsetDragon = false;
		if (!hasColon && plain.contains("☬") && plain.contains("(8/8)")) onEightEyes();
		if (REBOOT.matcher(plain).find() && s().overall && s().sreboots) rebootSound();
		if (UPDATE.matcher(plain).find() && s().overall && s().ureboots) updateSound();

		if (!hasColon) {
			Matcher lb = LEADERBOARD.matcher(plain);
			if (lb.find()) onLeaderboardDamage(lb.group(3));
			Matcher fb = FINAL_BLOW.matcher(plain);
			if (fb.find()) onFinalBlow(fb.group(1));
		}

		if (indented) {
			Matcher yd = YOUR_DAMAGE.matcher(plain);
			if (yd.find()) {
				Matcher pos = POSITION.matcher(plain);
				onYourDamage(yd.group(1), pos.find() ? pos.group(1) : null);
			}
			Matcher z = ZEALOTS.matcher(plain);
			if (z.find()) onZealots(Integer.parseInt(z.group(1)));
			Matcher rc = RUNECRAFTING.matcher(plain);
			if (rc.find()) onRunecrafting(rc.group(1).replace(",", ""), plain);
		}
	}

	/** "BEWARE - An End Stone Protector has risen!" — the Golem spawned. */
	private static void onBeware() {
		Settings st = s();
		// location
		if (st.overall && active() && (st.glocation || st.gstage) && (stage == STAGE_SCANNING || stage == 0)) {
			markSpawned();
		}
		// bossbar
		if (st.overall && st.gshowbossbar) {
			bossbarLoading = false;
			displayBar = true;
		}
		// fight timer (keep an earlier fallback start if the name tag was seen first)
		if (st.overall && (gTime == null || System.currentTimeMillis() - gTime > 5_000)) gTime = System.currentTimeMillis();
		// countdown delay message
		if (st.overall && st.gcountdown && st.gcountdowndelay) {
			Scheduler.runLater(1, () -> {
				if (gCountdownToggle) {
					gCountdownToggle = false;
					double time = Double.parseDouble(TextUtil.fixed((gCountdownStart - System.currentTimeMillis()) / 1000.0 + 20, 2));
					if (time == 0) {
						Chat.prefixed("Golem had &v&ono &pspawn delay.");
					} else if (time < 0) {
						Chat.prefixed("Golem spawned &v&o" + TextUtil.num(-time) + "s &pdelayed.");
					} else {
						Chat.prefixed("Golem spawned &v&o" + TextUtil.num(time) + "s &pearlier.");
					}
					GolemData.pushHistory(data().delayTime, time, s().gloottrackerhistory);
					GolemData.save();
				} else {
					Chat.prefixed("Golem spawn starttime unknown (countdown).");
				}
			});
		}
	}

	/** "You feel a tremor from beneath the earth!" — the statue grew a stage. */
	private static void onTremor() {
		// rescan the statue for the new stage
		if (stage == 0 || stage == STAGE_SCANNING) {
			Scheduler.runLater(2000, GolemTracker::locRescan);
		} else {
			golemDied = false;
			locRescan();
		}
		// start the time-since-Stage-4 timer
		if (s().overall) timeSinceS4Start = System.currentTimeMillis();
	}

	/** "The ground begins to shake..." — stage 5, Golem spawns in ~20s. */
	private static void onRising() {
		Settings st = s();
		// stage 5 alert and title
		stage5Alert();
		stage5Title();
		stage = 5;
		stage5Start = System.currentTimeMillis();
		spawnAlertFired = false;
		// bossbar loading
		if (st.overall && st.gshowbossbar) {
			bossbarLoading = true;
			bossbarLoadingNumber = 1;
		}
		// countdown
		if (st.overall && st.gcountdown) {
			gCountdownToggle = true;
			gCountdownStart = System.currentTimeMillis();
		}
		// since S4 chat
		if (st.overall && st.timesinces4chat) {
			Scheduler.runLater(99, () -> {
				double diff = (System.currentTimeMillis() - timeSinceS4Start) / 1000.0;
				Chat.prefixed("Time Since S4: &v&o" + Math.round(diff / 60 % 60) + "m " + Math.round(diff % 60) + "s&p.");
				GolemData.pushHistory(data().sinceS4Time, Double.parseDouble(TextUtil.fixed(diff, 1)), s().gloottrackerhistory);
				GolemData.save();
			});
		}
	}

	/** "END STONE PROTECTOR DOWN!" — the fight ended. */
	private static void onGolemDown() {
		Settings st = s();
		// reset location and stage
		golemDied = true;
		stage5Start = 0;
		SpawnRecorder.reset();
		gloc = true;
		stage = 0;
		loc = "No Golem";
		// bossbar
		if (st.overall && st.gshowbossbar) {
			bossbarLoadingNumber = 1;
			Scheduler.runLater(5000, () -> displayBar = false);
		}
		// fight timer
		if (st.overall) {
			if (gTime != null) {
				gFight = (System.currentTimeMillis() - gTime) / 1000.0;
				GolemData.pushHistory(data().fightTime, Double.parseDouble(TextUtil.fixed(gFight, 1)), st.gloottrackerhistory);
				PersonalBests.submit(PersonalBests.FIGHT, Double.parseDouble(TextUtil.fixed(gFight, 1)));
				GolemData.save();
			}
			if (st.gfight) {
				Scheduler.runLater(200, () -> {
					if (gTime == null) Chat.prefixed("Golem spawn time unknown (Fight Time).");
					else Chat.prefixed("Golem Fight took &v&o" + TextUtil.fixed(gFight, 1) + "s&p.");
				});
			}
			Scheduler.runLater(2000, () -> gTime = null);
		}
		// DPS
		if (st.overall && st.gdps) {
			if (gTime == null) Scheduler.runLater(201, () -> Chat.prefixed("Golem spawn time unknown (DPS)."));
			else gDamage = true;
		}
		// drop quality reset
		gFirstPlaceDamage = null;
		gFirstPlaceDamageToggle = true;
		gYourDamage = null;
		gYourDamageToggle = true;
		golemPlace = null;
		golemPlaceToggle = true;
		gZealotKillsToggle = true;
		gDropsGetting = true;
		// loot tracker
		gHasLastHit = true;
		gOver0DmgCheck = true;
		gOver0Dmg = false;
	}

	/** "DRAGON DOWN!" */
	private static void onDragonDown() {
		Settings st = s();
		// rescan the statue
		if (st.overall && stage == 5) locRescan();
		eightEyesAt = 0;
		// fight timer
		if (st.overall) {
			if (dTime != null) dFight = (System.currentTimeMillis() - dTime) / 1000.0;
			if (st.dfight) {
				Scheduler.runLater(200, () -> {
					if (dTime == null) Chat.prefixed("Dragon spawn time unknown (Fight Time).");
					else Chat.prefixed("Dragon Fight took &v&o" + TextUtil.fixed(dFight, 1) + "s&p.");
				});
			}
			Scheduler.runLater(2000, () -> dTime = null);
		}
		// DPS
		if (st.overall && st.ddps) {
			if (dTime == null) Scheduler.runLater(201, () -> Chat.prefixed("Dragon spawn time unknown (DPS)."));
			else dDamage = true;
		}
	}

	/** "... Dragon has spawned!" */
	private static void onDragonSpawned() {
		Settings st = s();
		if (!st.overall) return;
		// bossbar offset
		bossbarOffsetObjective = false;
		// fight timer (keep an earlier fallback start if the dragon entity was seen first)
		if (dTime == null || System.currentTimeMillis() - dTime > 5_000) dTime = System.currentTimeMillis();
		// countdown delay
		if (st.dcountdown && st.dcountdowndelay) {
			Scheduler.runLater(1, () -> {
				if (dCountdownToggle) {
					dCountdownToggle = false;
					double time = Double.parseDouble(TextUtil.fixed((dCountdownStart - System.currentTimeMillis()) / 1000.0 + 9, 2));
					if (time == 0) Chat.prefixed("Dragon had &v&ono &pspawn delay.");
					else if (time < 0) Chat.prefixed("Dragon spawned &v&o" + TextUtil.num(-time) + "s &pdelayed.");
					else Chat.prefixed("Dragon spawned &v&o" + TextUtil.num(time) + "s &pearlier.");
				} else {
					Chat.prefixed("Dragon spawn starttime unknown (countdown).");
				}
			});
		}
	}

	/** Eighth summoning eye placed. */
	private static void onEightEyes() {
		eightEyesAt = System.currentTimeMillis();
		if (!s().overall || !s().dcountdown) return;
		dCountdownToggle = true;
		dCountdownStart = System.currentTimeMillis();
	}

	/**
	 * A top-3 leaderboard line "Nth Damager - Name - damage".
	 *
	 * @param damageText the damage number text
	 */
	private static void onLeaderboardDamage(String damageText) {
		Settings st = s();
		if (!st.overall) return;
		long damage = formatDamage(damageText);
		// DPS top 3
		if ((gDamage || dDamage) && (gTime != null || dTime != null)) {
			if (gDamage) {
				gDamageArray.add("&v" + (gDamageArray.size() + 1) + ". " + Math.round(damage / 1000.0 / gFight) + "k");
			} else {
				dDamageArray.add("&v" + (dDamageArray.size() + 1) + ". " + Math.round(damage / 1000.0 / dFight) + "k");
			}
		}
		// first place damage for drop quality
		if (st.gdrops && gDropsGetting && gFirstPlaceDamageToggle) {
			gFirstPlaceDamageToggle = false;
			gFirstPlaceDamage = damageText.replace(",", "");
		}
	}

	/**
	 * "[RANK] Name dealt the final blow." — counts your last hits.
	 *
	 * @param ign the (ranked) player name
	 */
	private static void onFinalBlow(String ign) {
		if (!gHasLastHit) return;
		gHasLastHit = false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && stripRank(ign).trim().equals(mc.player.getName().getString())) {
			data().lastHits++;
			data().sinceLastHits = System.currentTimeMillis();
			GolemData.save();
		}
	}

	/**
	 * "Your Damage: X (Position #N)" line.
	 *
	 * @param damageText your damage text
	 * @param pos        your position text, or null if missing
	 */
	private static void onYourDamage(String damageText, String pos) {
		Settings st = s();
		long damage = formatDamage(damageText);

		// your DPS
		if (st.overall && (gDamage || dDamage)) {
			if (gDamage) {
				gDamage = false;
				gYourDamageDps = damage;
				Scheduler.runLater(201, () -> {
					if (gTime == null) return;
					String top = String.join("\n", gDamageArray);
					if (gYourDamageDps == 0) {
						Chat.send(Chat.join(Chat.PREFIX + " You did no dmg to the Golem. ", Chat.hover("&u[HOVER]", "&u&lTOP 3 Golem DPS\n" + top)));
					} else {
						long dps = Math.round(gYourDamageDps / 1000.0 / gFight);
						Chat.send(Chat.join(Chat.PREFIX + " You did &v&o" + dps + "k &pdps to the Golem. ",
								Chat.hover("&u[HOVER]", "&u&lTOP 3 Golem DPS\n" + top + "\n\n&vYour DPS: " + dps + "k")));
						GolemData.pushHistory(data().dps, Math.round(gYourDamageDps / gFight), s().gloottrackerhistory);
						PersonalBests.submit(PersonalBests.DPS, gYourDamageDps / gFight);
						GolemData.save();
					}
					gDamageArray.clear();
				});
			} else {
				dDamage = false;
				dYourDamageDps = damage;
				Scheduler.runLater(201, () -> {
					if (dTime == null) return;
					String top = String.join("\n", dDamageArray);
					if (dYourDamageDps == 0) {
						Chat.send(Chat.join(Chat.PREFIX + " You did no dmg to the Dragon. ", Chat.hover("&u[HOVER]", "&u&lTOP 3 Dragon DPS\n" + top)));
					} else {
						long dps = Math.round(dYourDamageDps / 1000.0 / dFight);
						Chat.send(Chat.join(Chat.PREFIX + " You did &v&o" + dps + "k &pdps to the Dragon. ",
								Chat.hover("&u[HOVER]", "&u&lTOP 3 Dragon DPS\n" + top + "\n\n&vYour DPS: " + dps + "k")));
					}
					dDamageArray.clear();
				});
			}
		}

		// drop quality: your damage
		if (st.overall && st.gdrops && gDropsGetting && gYourDamageToggle) {
			gYourDamageToggle = false;
			gYourDamage = Long.toString(damage);
		}
		// drop quality: position
		if (pos != null && st.overall && st.gdrops && gDropsGetting && golemPlaceToggle) {
			golemPlaceToggle = false;
			golemPlace = pos;
		}

		// loot tracker
		if (pos != null && gOver0DmgCheck) {
			gOver0DmgCheck = false;
			gOver0Dmg = true;
			if (damage > 0) {
				gEndStoneRose = false;
				gEnchantedEndStone = false;
				gCrystalFragment = false;
				g4thDrop = false;
				gProtBook = false;
				gScanLoot = true;
				gScanLootUntil = System.currentTimeMillis() + 5000;

				GolemData.LootTracker t = data();
				GolemData.pushHistory(t.damage, damage, st.gloottrackerhistory);
				int p = Integer.parseInt(pos);
				t.position = p;
				PersonalBests.submit(PersonalBests.DAMAGE, damage);
				PersonalBests.submit(PersonalBests.POSITION, p);
				while (t.positionHistory.size() < p) t.positionHistory.add(null);
				Integer prev = t.positionHistory.get(p - 1);
				t.positionHistory.set(p - 1, prev == null ? 1 : prev + 1);
				t.kills++;
				t.sinceLastKill = System.currentTimeMillis();
				GolemData.save();
			}
		}
	}

	/**
	 * "Zealots Contributed: N/100" line.
	 *
	 * @param zealots zealot count
	 */
	private static void onZealots(int zealots) {
		Settings st = s();
		// drop quality
		if (st.overall && st.gdrops && gDropsGetting && gZealotKillsToggle) {
			gZealotKillsToggle = false;
			gDropsGetting = false;
			int zk = Math.min(zealots, 100);
			int place = golemPlace == null ? 0 : Integer.parseInt(golemPlace);
			double yourDmg = gYourDamage == null ? 0 : Double.parseDouble(gYourDamage);
			double firstDmg = gFirstPlaceDamage == null ? 0 : Double.parseDouble(gFirstPlaceDamage);
			int base = baseQuality(place, yourDmg);
			long total = Math.round(base + (50 * (yourDmg / firstDmg)) + zk);
			PersonalBests.submit(PersonalBests.QUALITY, total);
			String hover = lootHover(total);
			Scheduler.runLater(202, () -> Chat.send(Chat.join(Chat.PREFIX + " You have &v&o" + total + " &ploot Quality. ", Chat.hover("&u[HOVER]", hover))));
		}
		// loot tracker
		if (st.overall && gOver0Dmg && zealots > 0) {
			data().zealots += zealots;
			GolemData.save();
		}
	}

	/**
	 * "Runecrafting: +X XP" line, optionally followed by "Bits: N".
	 *
	 * @param xpText the XP number
	 * @param plain  the whole plain message
	 */
	private static void onRunecrafting(String xpText, String plain) {
		if (!s().overall || !gOver0Dmg) return;
		long xp = Long.parseLong(xpText);
		if (xp > 0) data().runecraftingXp += xp;
		if (plain.contains("Bits: ")) {
			Matcher m = LAST_NUMBER.matcher(plain);
			if (m.find()) data().bits += Long.parseLong(m.group(1));
		}
		GolemData.save();
	}

	/**
	 * Base loot quality for a leaderboard position.
	 *
	 * @param place      position (1 = best)
	 * @param yourDamage your damage (used for positions 13+)
	 * @return base quality
	 */
	public static int baseQuality(int place, double yourDamage) {
		if (place == 1) return 200;
		if (place == 2) return 175;
		if (place == 3) return 150;
		if (place == 4) return 125;
		if (place == 5) return 110;
		if (place >= 6 && place <= 8) return 100;
		if (place == 9 || place == 10) return 90;
		if (place == 11 || place == 12) return 80;
		if (place >= 13) return yourDamage >= 1 ? 70 : 10;
		return 0;
	}

	/**
	 * Hover text listing which rare drops a loot quality allows.
	 *
	 * @param quality total loot quality
	 * @return hover text with '&amp;' codes
	 */
	public static String lootHover(long quality) {
		String core = quality >= 250 ? "&a✔" : "&c✖";
		String leg = quality >= 235 ? "&a✔" : "&c✖";
		String epic = quality >= 220 ? "&a✔" : "&c✖";
		return "&u&lPossible Golem Loot\n&vTier Boost Core " + core + " (250)\n&vLegendary Golem Pet " + leg + " (235)\n&vEpic Golem Pet " + epic + " (220)";
	}

	/** Scans dropped item name tags after a kill to count drops. */
	private static void scanForLoot() {
		if (!gScanLoot) return;
		if (System.currentTimeMillis() > gScanLootUntil) {
			gScanLoot = false;
			return;
		}
		GolemData.LootTracker t = data();
		String player = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getName().getString() : "";
		var level = Minecraft.getInstance().level;
		if (level == null) return;
		// Any named entity (Hypixel uses armor stands for drop name tags; item entities are checked too).
		for (Entity e : level.entitiesForRendering()) {
			if (!e.hasCustomName() || e instanceof net.minecraft.world.entity.player.Player) continue;
			// toLegacy puts "§r" before every colored piece; drop it so multi-color names like
			// "§7[Lvl 1] §5Golem" match.
			String name = nameOf(e).replace("§r", "");
			if (!gProtBook && protectionBook(name, t)) continue;
			if (!gEndStoneRose && name.contains("§9End Stone Rose")) {
				gEndStoneRose = true;
				t.endstoneRose++;
				DropSounds.onDrop(DropSounds.Drop.END_STONE_ROSE);
				GolemData.save();
			} else if (!gEnchantedEndStone && name.contains("§aEnchanted End Stone")) {
				gEnchantedEndStone = true;
				t.enchantedEndStone += stackSize(name);
				DropSounds.onDrop(DropSounds.Drop.ENCHANTED_END_STONE);
				GolemData.save();
			} else if (!gCrystalFragment && name.contains("§5Crystal Fragment")) {
				gCrystalFragment = true;
				t.crystalFragment += stackSize(name);
				DropSounds.onDrop(DropSounds.Drop.CRYSTAL_FRAGMENT);
				GolemData.save();
			} else if (!g4thDrop && name.contains("§7[Lvl 1] §5Golem")) {
				g4thDrop = true;
				if (s().gepicgolempetcopy) copyDrop("Epic Golem Pet", t.epicGolemPet + 1, t.epicGolemPetHistory);
				t.epicGolemPet++;
				DropSounds.onDrop(DropSounds.Drop.EPIC_PET);
				t.epicGolemPetHistory.add(0, System.currentTimeMillis());
				t.epicGolemPetHistory.add(0, t.epicGolemPet);
				GolemData.save();
				if (s().gepicgolempettitle) showTitle("§7[Lvl 1] §5Golem", "&e#" + t.epicGolemPet, 5, 40, 5);
				Chat.prefixed(player + " &phas obtained &7[Lvl 1] &5Golem&p!");
			} else if (!g4thDrop && name.contains("§7[Lvl 1] §6Golem")) {
				g4thDrop = true;
				if (s().glegendarygolempetcopy) copyDrop("Legendary Golem Pet", t.legendaryGolemPet + 1, t.legendaryGolemPetHistory);
				t.legendaryGolemPet++;
				DropSounds.onDrop(DropSounds.Drop.LEGENDARY_PET);
				t.legendaryGolemPetHistory.add(0, System.currentTimeMillis());
				t.legendaryGolemPetHistory.add(0, t.legendaryGolemPet);
				GolemData.save();
				if (s().glegendarygolempettitle) showTitle("§7[Lvl 1] §6Golem", "&e#" + t.legendaryGolemPet, 5, 50, 10);
				Chat.prefixed(player + " &phas obtained &7[Lvl 1] &6Golem&p!");
			} else if (!g4thDrop && name.contains("§6Tier Boost Core")) {
				g4thDrop = true;
				if (s().gtierboostcorecopy) copyDrop("Tier Boost Core", t.tierBoostCore + 1, t.tierBoostCoreHistory);
				t.tierBoostCore++;
				DropSounds.onDrop(DropSounds.Drop.TIER_BOOST_CORE);
				t.tierBoostCoreHistory.add(0, System.currentTimeMillis());
				t.tierBoostCoreHistory.add(0, t.tierBoostCore);
				GolemData.save();
				if (s().gtierboostcoretitle) showTitle("§6Tier Boost Core", "&e#" + t.tierBoostCore, 5, 80, 15);
				Chat.prefixed(player + " &phas obtained &6Tier Boost Core&p!");
			}
		}
		if (gEndStoneRose && gEnchantedEndStone && gCrystalFragment && g4thDrop) gScanLoot = false;
	}

	/**
	 * Counts a Protection VII Book drop (added to the Golem loot table in a Hypixel update). Matches a
	 * name tag containing "Protection VII" or "Enchanted Book" (the Golem drops no other books). It is
	 * shown in chroma (rainbow) text.
	 *
	 * @param name name tag with '§' codes ("§r" already removed)
	 * @param t    the loot tracker
	 * @return true if it was the book
	 */
	private static boolean protectionBook(String name, GolemData.LootTracker t) {
		String plain = TextUtil.strip(name);
		if (!plain.contains("Protection VII") && !plain.contains("Enchanted Book")) return false;
		gProtBook = true;
		if (s().gprotbookcopy) copyDrop("Protection VII Book", t.protectionBook + 1, t.protectionBookHistory);
		t.protectionBook++;
		DropSounds.onDrop(DropSounds.Drop.PROTECTION_BOOK);
		t.protectionBookHistory.add(0, System.currentTimeMillis());
		t.protectionBookHistory.add(0, t.protectionBook);
		GolemData.save();
		if (s().gprotbooktitle) showTitle("&zProtection VII", "&e#" + t.protectionBook, 5, 60, 10);
		String player = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getName().getString() : "";
		Chat.prefixed(player + " &phas obtained &zProtection VII Book&p!");
		return true;
	}

	/**
	 * Copies a plain-text drop message to the clipboard, e.g.
	 * "RNG DROP! Tier Boost Core #3 (2d 3h 4m 5s since the last one)", and says so in chat.
	 * Call it before the new drop is added to the history, so the history still holds the previous drop.
	 *
	 * @param item    drop name as it should appear in the message
	 * @param number  this drop's number (count including this drop)
	 * @param history the drop's history ([count, timestamp, ...], newest first), without this drop yet
	 */
	private static void copyDrop(String item, long number, List<Long> history) {
		boolean known = history.size() >= 2 && history.get(0) != null && history.get(0) != 0 && history.get(1) != null;
		String text = "RNG DROP! " + item + " #" + number + (known ? " (" + HudRenderer.since(history.get(1)) + " since the last one)" : "");
		Minecraft.getInstance().keyboardHandler.setClipboard(text);
		Chat.prefixed("Copied &v" + text + "&p to your clipboard.");
	}

	/**
	 * Reads a stack size from a dropped item's name tag like "Enchanted End Stone x3".
	 *
	 * @param formattedName the name tag
	 * @return the stack size, or 1 if no "x" amount is shown
	 */
	private static long stackSize(String formattedName) {
		if (!formattedName.contains("x")) return 1;
		String digits = TextUtil.strip(formattedName).replaceAll("\\D+", "");
		try {
			return digits.isEmpty() ? 1 : Long.parseLong(digits);
		} catch (NumberFormatException e) {
			return 1;
		}
	}

	// ================================================================== misc helpers

	/**
	 * Removes a Hypixel rank prefix like "[MVP+] ".
	 *
	 * @param rankedPlayer name with optional rank
	 * @return name without rank
	 */
	public static String stripRank(String rankedPlayer) {
		return RANK.matcher(rankedPlayer).replaceFirst("");
	}

	/**
	 * Parses a damage number like "1,234,567 (NEW RECORD!)".
	 *
	 * @param damage damage text
	 * @return the damage, or 0 if it cannot be parsed
	 */
	private static long formatDamage(String damage) {
		String s = TextUtil.strip(damage).replace(",", "").replace("(NEW RECORD!)", "").trim();
		try {
			return Long.parseLong(s);
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
