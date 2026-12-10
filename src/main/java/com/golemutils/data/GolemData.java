package com.golemutils.data;

import com.golemutils.GolemUtils;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.SerializedName;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persistent module data (HUD positions and the loot tracker), stored as
 * {@code config/golemutils/data.json}. The JSON field names must stay stable so saved data keeps loading.
 */
public final class GolemData {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("golemutils").resolve("data.json");

	/** The loaded data instance. */
	public static GolemData INSTANCE = new GolemData();

	/** Module bookkeeping (first start / last version). */
	public static final class Info {
		public boolean started = false;
		public String version = GolemUtils.VERSION;
	}

	/** A movable on-screen element's position in scaled GUI pixels. */
	public static class Pos {
		public int x;
		public int y;

		public Pos() {}

		public Pos(int x, int y) {
			this.x = x;
			this.y = y;
		}
	}

	/** A personal best value and when it was set. */
	public static final class PersonalBest {
		/** The best value. */
		@SerializedName("Value") public double value;
		/** When it was set (epoch milliseconds), 0 if unknown (filled in from older history). */
		@SerializedName("Time") public long time;

		public PersonalBest() {}

		/**
		 * @param value the best value
		 * @param time  when it was set (epoch ms), 0 if unknown
		 */
		public PersonalBest(double value, long time) {
			this.value = value;
			this.time = time;
		}
	}

	/** Loot tracker counters and histories. Lists are newest-first. */
	public static final class LootTracker extends Pos {
		@SerializedName("Kills") public long kills = 0;
		@SerializedName("Since_Last_Kill") public long sinceLastKill = 0;
		@SerializedName("Last_Hits") public long lastHits = 0;
		@SerializedName("Since_Last_Hits") public long sinceLastHits = 0;
		@SerializedName("Damage") public List<Long> damage = new ArrayList<>();
		@SerializedName("DPS") public List<Long> dps = new ArrayList<>();
		@SerializedName("Position") public int position = 0;
		/** Index i holds how often you finished in position i+1. May contain nulls (unused positions). */
		@SerializedName("Position_History") public List<Integer> positionHistory = new ArrayList<>();
		@SerializedName("Since_S4_Time") public List<Double> sinceS4Time = new ArrayList<>();
		@SerializedName("Delay_Time") public List<Double> delayTime = new ArrayList<>();
		@SerializedName("Fight_Time") public List<Double> fightTime = new ArrayList<>();
		@SerializedName("Zealots") public long zealots = 0;
		@SerializedName("RunecraftingXP") public long runecraftingXp = 0;
		@SerializedName("Bits") public long bits = 0;
		@SerializedName("Endstone_Rose") public long endstoneRose = 0;
		@SerializedName("Enchanted_End_Stone") public long enchantedEndStone = 0;
		@SerializedName("Crystal_Fragment") public long crystalFragment = 0;
		@SerializedName("Epic_Golem_Pet") public long epicGolemPet = 0;
		/** Alternating [count, timestamp, count, timestamp, ...], newest first. */
		@SerializedName("Epic_Golem_Pet_History") public List<Long> epicGolemPetHistory = new ArrayList<>();
		@SerializedName("Legendary_Golem_Pet") public long legendaryGolemPet = 0;
		@SerializedName("Legendary_Golem_Pet_History") public List<Long> legendaryGolemPetHistory = new ArrayList<>();
		@SerializedName("Tier_Boost_Core") public long tierBoostCore = 0;
		@SerializedName("Tier_Boost_Core_History") public List<Long> tierBoostCoreHistory = new ArrayList<>();
		@SerializedName("Protection_Book") public long protectionBook = 0;
		@SerializedName("Protection_Book_History") public List<Long> protectionBookHistory = new ArrayList<>();
		/** Color code ("&amp;x") of the book's name tag the last time one dropped; "&amp;9" until then. */
		/** No longer used (the book is shown in chroma); kept so old data files still load the same. */
		@SerializedName("Protection_Book_Color") public String protectionBookColor = "&9";
		/** Personal bests by key (see {@code PersonalBests.KINDS}). */
		@SerializedName("Personal_Bests") public Map<String, PersonalBest> personalBests = new LinkedHashMap<>();

		public LootTracker() {
			super(150, 60);
		}
	}

	@SerializedName("Info") public Info info = new Info();
	@SerializedName("GolemLocation") public Pos golemLocation = new Pos(150, 10);
	@SerializedName("GolemStage") public Pos golemStage = new Pos(150, 20);
	@SerializedName("GolemCountdown") public Pos golemCountdown = new Pos(150, 30);
	@SerializedName("GolemSinceS4") public Pos golemSinceS4 = new Pos(150, 40);
	@SerializedName("DragonCountdown") public Pos dragonCountdown = new Pos(150, 50);
	/** Aim lock status text. A negative x means "not placed yet": it is then put under the crosshair. */
	@SerializedName("AimLock") public Pos aimLock = new Pos(-1, -1);
	/** Aim hint text ("Aim ↑ ↓", arrow flight). A negative x means "not placed yet", like {@link #aimLock}. */
	@SerializedName("AimHint") public Pos aimHint = new Pos(-1, -1);
	@SerializedName("GolemLootTracker") public LootTracker lootTracker = new LootTracker();
	/** Saved prefire block per statue location name (e.g. "Middle Front") as [x, y, z]. */
	@SerializedName("PrefireSpots") public Map<String, int[]> prefireSpots = new LinkedHashMap<>();
	/** Recorded Golem spawn (aim) point per statue location name as [x, y, z]. */
	@SerializedName("GolemSpawns") public Map<String, double[]> golemSpawns = new LinkedHashMap<>();

	/**
	 * Loads the data file. If it does not exist yet, starts with defaults.
	 * Always writes the result back to disk.
	 */
	public static void load() {
		if (Files.exists(FILE)) {
			try (Reader r = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
				GolemData loaded = GSON.fromJson(r, GolemData.class);
				if (loaded != null) INSTANCE = loaded;
			} catch (Exception e) {
				GolemUtils.LOGGER.error("GolemUtils: failed to read {}", FILE, e);
			}
		}
		INSTANCE.fixNulls();
		save();
	}

	/** Writes the current data to {@code config/golemutils/data.json}. */
	public static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer w = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
				GSON.toJson(INSTANCE, w);
			}
		} catch (IOException e) {
			GolemUtils.LOGGER.error("GolemUtils: failed to save {}", FILE, e);
		}
	}

	/** Replaces any missing (null) objects/lists from an older or partial file with defaults. */
	private void fixNulls() {
		if (info == null) info = new Info();
		if (golemLocation == null) golemLocation = new Pos(150, 10);
		if (golemStage == null) golemStage = new Pos(150, 20);
		if (golemCountdown == null) golemCountdown = new Pos(150, 30);
		if (golemSinceS4 == null) golemSinceS4 = new Pos(150, 40);
		if (dragonCountdown == null) dragonCountdown = new Pos(150, 50);
		if (aimLock == null) aimLock = new Pos(-1, -1);
		if (aimHint == null) aimHint = new Pos(-1, -1);
		if (lootTracker == null) lootTracker = new LootTracker();
		if (prefireSpots == null) prefireSpots = new LinkedHashMap<>();
		if (golemSpawns == null) golemSpawns = new LinkedHashMap<>();
		LootTracker t = lootTracker;
		if (t.damage == null) t.damage = new ArrayList<>();
		if (t.dps == null) t.dps = new ArrayList<>();
		if (t.positionHistory == null) t.positionHistory = new ArrayList<>();
		if (t.sinceS4Time == null) t.sinceS4Time = new ArrayList<>();
		if (t.delayTime == null) t.delayTime = new ArrayList<>();
		if (t.fightTime == null) t.fightTime = new ArrayList<>();
		if (t.epicGolemPetHistory == null) t.epicGolemPetHistory = new ArrayList<>();
		if (t.legendaryGolemPetHistory == null) t.legendaryGolemPetHistory = new ArrayList<>();
		if (t.tierBoostCoreHistory == null) t.tierBoostCoreHistory = new ArrayList<>();
		if (t.personalBests == null) t.personalBests = new LinkedHashMap<>();
		if (t.protectionBookHistory == null) t.protectionBookHistory = new ArrayList<>();
		if (t.protectionBookColor == null || !t.protectionBookColor.matches("&[0-9a-f]")) t.protectionBookColor = "&9";
	}

	/**
	 * Inserts a value at the front of a history list and trims it to the configured history size.
	 *
	 * @param list    the history list (newest first)
	 * @param value   the new value
	 * @param maxSize maximum number of entries to keep
	 * @param <T>     element type
	 */
	public static <T> void pushHistory(List<T> list, T value, int maxSize) {
		list.addFirst(value);
		while (list.size() > maxSize) list.removeLast();
	}
}
