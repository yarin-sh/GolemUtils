package com.golemutils.command;

import com.golemutils.config.ConfigScreen;
import com.golemutils.config.Settings;
import com.golemutils.data.GolemData;
import com.golemutils.feature.ArrowCalibrator;
import com.golemutils.feature.GolemTracker;
import com.golemutils.feature.HudRenderer;
import com.golemutils.feature.HudEditScreen;
import com.golemutils.feature.PrefireFinder;
import com.golemutils.feature.PrefireRenderer;
import com.golemutils.feature.SpawnRecorder;
import com.golemutils.util.Chat;
import com.golemutils.util.Scheduler;
import com.golemutils.util.TextUtil;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

/**
 * Client commands: {@code /golemutils ...} plus the sound test commands.
 * Arguments are parsed from one free-form argument string with custom tab completion.
 */
public final class Commands {
	private Commands() {}

	/** Splits command arguments on whitespace. */
	private static final String SPACES = "\\s+";

	private static final List<String> HELP = List.of("move", "lootcalc", "loottracker", "prefire", "settings", "help");
	private static final List<String> PREFIRE = List.of("set", "clear", "clearall", "list", "suggest", "next", "accept", "cancel", "mark", "unmark", "auto", "lock", "calibrate");
	private static final List<String> LOOTTRACKER = List.of("stats", "history", "add", "set", "reset", "help");
	private static final List<String> HISTORY = List.of("damage", "dps", "position", "sinces4time", "delaytime", "fighttime", "epicgolempet", "legendarygolempet", "tierboostcore");
	private static final List<String> ADDSET = List.of("kills", "lasthits", "position", "zealots", "runecraftingxp", "bits", "endstonerose", "enchantedendstone", "crystalfragment", "epicgolempet", "legendarygolempet", "tierboostcore");
	private static final List<String> RESET = List.of("all", "kills", "sincekill", "lasthits", "sincelasthit", "damage", "dps", "position", "positionhistory", "sinces4time", "delaytime", "fighttime", "zealots", "runecraftingxp", "bits", "endstonerose", "enchantedendstone", "crystalfragment", "epicgolempet", "epicgolempethistory", "legendarygolempet", "legendarygolempethistory", "tierboostcore", "tierboostcorehistory");

	/**
	 * Registers all client commands.
	 *
	 * @param dispatcher the client command dispatcher
	 */
	public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		SuggestionProvider<FabricClientCommandSource> suggestions = (ctx, builder) -> {
			String input = builder.getRemaining();
			String[] args = input.split(" ", -1);
			String last = args[args.length - 1];
			List<String> options = completions(args);
			int start = builder.getStart() + input.length() - last.length();
			var b = builder.createOffset(start);
			for (String o : options) if (o.toLowerCase().startsWith(last.toLowerCase())) b.suggest(o);
			return b.buildFuture();
		};

		// "/gu" is a short alias with the same arguments.
		for (String name : List.of("golemutils", "gu")) {
			dispatcher.register(literal(name)
					.executes(ctx -> {
						run(new String[0]);
						return 1;
					})
					.then(argument("args", StringArgumentType.greedyString())
							.suggests(suggestions)
							.executes(ctx -> {
								run(StringArgumentType.getString(ctx, "args").trim().split(SPACES));
								return 1;
							})));
		}

		dispatcher.register(literal("cstage4test").executes(ctx -> { GolemTracker.stage4Sound(); return 1; }));
		dispatcher.register(literal("cstage5test").executes(ctx -> { GolemTracker.stage5Sound(); return 1; }));
		dispatcher.register(literal("creboottest").executes(ctx -> { GolemTracker.rebootSound(); return 1; }));
		dispatcher.register(literal("cupdatetest").executes(ctx -> { GolemTracker.updateSound(); return 1; }));
	}

	/**
	 * Tab completion options for the given (partial) argument list.
	 *
	 * @param args arguments typed so far; the last one is being completed
	 * @return possible values for the last argument
	 */
	private static List<String> completions(String[] args) {
		if (args.length == 1) return HELP;
		String a0 = args[0].toLowerCase();
		if (args.length == 2) {
			return switch (a0) {
				case "lootcalc" -> List.of("help");
				case "loottracker" -> LOOTTRACKER;
				case "prefire" -> PREFIRE;
				default -> List.of();
			};
		}
		if (args.length == 3 && a0.equals("prefire") && List.of("set", "clear", "suggest", "mark", "unmark").contains(args[1].toLowerCase())) {
			return List.of(GolemTracker.SPOT_IDS);
		}
		if (args.length == 3 && a0.equals("prefire") && args[1].equalsIgnoreCase("calibrate")) {
			return List.of("apply", "reset", "status");
		}
		if (args.length == 3 && a0.equals("prefire") && args[1].equalsIgnoreCase("lock")) {
			return List.of("add", "remove", "list");
		}
		if (args.length == 4 && a0.equals("prefire") && args[1].equalsIgnoreCase("lock") && args[2].equalsIgnoreCase("remove")) {
			return List.copyOf(Settings.INSTANCE.aimlockitems);
		}
		if (args.length == 3 && a0.equals("loottracker")) {
			return switch (args[1].toLowerCase()) {
				case "history" -> HISTORY;
				case "add", "set" -> ADDSET;
				case "reset" -> RESET;
				default -> List.of();
			};
		}
		return List.of();
	}

	/**
	 * Opens a screen on the next tick (the chat screen closes right after a command runs).
	 *
	 * @param screen supplier creating the screen
	 */
	public static void openScreen(Supplier<Screen> screen) {
		Scheduler.runLater(0, () -> Minecraft.getInstance().gui.setScreen(screen.get()));
	}

	/**
	 * Executes {@code /golemutils} with the given arguments.
	 *
	 * @param args the arguments (may be empty)
	 */
	private static void run(String[] args) {
		String a0 = args.length > 0 ? args[0].toLowerCase() : "";
		String a1 = args.length > 1 ? args[1].toLowerCase() : null;
		String a2 = args.length > 2 ? args[2].toLowerCase() : null;
		String a3 = args.length > 3 ? args[3] : null;

		if (a0.isEmpty() || a0.equals("settings")) {
			openScreen(() -> ConfigScreen.create(null));
			return;
		}
		if (a0.equals("move")) {
			openScreen(() -> new HudEditScreen(null));
			return;
		}
		if (!Settings.INSTANCE.overall) {
			Chat.send(Chat.join(Chat.PREFIX + " You disabled GolemUtils, turn it on in the Settings (turn on Overall) ",
					Chat.runCommand("&6[Settings]", "/golemutils", "&eClick to run command")));
			return;
		}
		switch (a0) {
			case "lootcalc" -> lootCalc(args);
			case "loottracker" -> lootTracker(a1, a2, a3);
			case "prefire" -> prefire(a1, a2, a3);
			default -> defaultHelp();
		}
	}

	// ------------------------------------------------------------------ prefire

	/**
	 * {@code /golemutils prefire set|clear [spot] | clearall | list}: saves your current block as the
	 * prefire spot for a statue location (the Golem's current one, or the given spot id).
	 *
	 * @param a1 sub command or null
	 * @param a2 optional spot id (left, middlefront, middlecenter, middlebehind, rightfront, rightbehind),
	 *           or for {@code lock}: add / remove / list
	 * @param a3 for {@code lock add/remove}: the item ID as typed (case kept), or null
	 */
	private static void prefire(String a1, String a2, String a3) {
		var spots = GolemData.INSTANCE.prefireSpots;
		if (a1 == null || !PREFIRE.contains(a1)) {
			prefireHelp();
			return;
		}
		switch (a1) {
			case "list" -> {
				StringBuilder sb = new StringBuilder(Chat.START_SEPARATOR + "\n     &6&lPrefire Spots");
				for (int i = 0; i < GolemTracker.SPOT_IDS.length; i++) {
					String name = GolemTracker.spotNames().get(i);
					int[] p = spots.get(name);
					sb.append("\n  &c• &e").append(name).append(" &7(").append(GolemTracker.SPOT_IDS[i]).append(")&e: ")
							.append(p == null ? "&7not set" : p[0] + ", " + p[1] + ", " + p[2]);
				}
				Chat.send(sb.append("\n").append(Chat.END_SEPARATOR).toString());
			}
			case "clearall" -> {
				spots.clear();
				GolemData.save();
				Chat.prefixed("Cleared all prefire spots.");
			}
			case "suggest" -> {
				String name = resolveSpot(a1, a2);
				if (name == null) return;
				suggest(name);
			}
			case "mark", "unmark" -> {
				String name = resolveSpot(a1, a2);
				if (name == null) return;
				if (a1.equals("unmark")) {
					GolemData.INSTANCE.golemSpawns.remove(name);
					GolemData.save();
					PrefireRenderer.clearAuto();
					Chat.prefixed("Removed the Golem spawn point for &e" + name + "&6.");
					return;
				}
				var p = SpawnRecorder.mark(name);
				if (p != null) Chat.prefixed("Saved the Golem spawn point for &e" + name + "&6 at &e" + SpawnRecorder.fmt(p)
						+ "&6 (the point you are looking at, or your eyes if you look at nothing).");
			}
			case "next" -> {
				PrefireFinder.Candidate c = PrefireRenderer.nextSuggestion();
				if (c == null) Chat.prefixed("No suggestions. Run &e/golemutils prefire suggest&6 first.");
				else announceSuggestion();
			}
			case "accept" -> {
				PrefireFinder.Candidate c = PrefireRenderer.currentSuggestion();
				String name = PrefireRenderer.suggestionLocation();
				if (c == null || name == null) {
					Chat.prefixed("No suggestion to save. Run &e/golemutils prefire suggest&6 first.");
					return;
				}
				var p = c.feet();
				spots.put(name, new int[]{p.getX(), p.getY(), p.getZ()});
				GolemData.save();
				PrefireRenderer.clearSuggestion();
				Chat.prefixed("Saved prefire spot for &e" + name + "&6 at &e" + p.getX() + ", " + p.getY() + ", " + p.getZ() + "&6.");
			}
			case "lock" -> {
				if (a2 != null) {
					lockItems(a2, a3);
					return;
				}
				if (PrefireRenderer.toggleAimLock()) {
					Settings st = Settings.INSTANCE;
					Chat.prefixed("Aim lock &aarmed&6. Hold a lock item and aim at the prefire angle (\"Aim OK\") to lock your mouse; "
							+ "clicks still work. Releases " + TextUtil.fixed(st.aimlockrelease / 10.0, 1) + "s before the Golem spawns. Run again to disarm.");
					if (st.aimlockitems.isEmpty()) {
						Chat.prefixed("&cNo lock items yet.&6 Hold your bow and run &e/golemutils prefire lock add&6.");
					}
				} else {
					Chat.prefixed("Aim lock &cdisarmed&6.");
				}
			}
			case "calibrate" -> calibrate(a2);
			case "auto" -> {
				Settings st = Settings.INSTANCE;
				st.prefireauto = !st.prefireauto;
				Settings.save();
				Chat.prefixed("Auto prefire spot " + (st.prefireauto ? "&aenabled" : "&cdisabled") + "&6.");
			}
			case "cancel" -> {
				PrefireRenderer.clearSuggestion();
				Chat.prefixed("Cleared prefire suggestions.");
			}
			case "set", "clear" -> {
				String name = resolveSpot(a1, a2);
				if (name == null) return;
				if (a1.equals("clear")) {
					spots.remove(name);
					GolemData.save();
					Chat.prefixed("Cleared prefire spot for &e" + name + "&6.");
					return;
				}
				var player = Minecraft.getInstance().player;
				if (player == null) return;
				var pos = player.blockPosition();
				spots.put(name, new int[]{pos.getX(), pos.getY(), pos.getZ()});
				GolemData.save();
				Chat.prefixed("Saved prefire spot for &e" + name + "&6 at &e" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "&6.");
			}
			default -> prefireHelp();
		}
	}

	/**
	 * {@code /golemutils prefire calibrate [apply|reset|status]}: starts/stops recording your arrows,
	 * applies the suggested arrow speed, clears the measurements or shows them.
	 *
	 * @param action null to start/stop, else apply / reset / status (lowercase)
	 */
	private static void calibrate(String action) {
		if (action == null) {
			if (ArrowCalibrator.toggle()) {
				Chat.prefixed("Arrow calibration &astarted&6. Stand still and shoot high arcs at open, flat ground "
						+ "(5+ shots, let the arrows land and rest). Run &e/golemutils prefire calibrate&6 again to stop and see the results.");
			}
			return;
		}
		switch (action) {
			case "apply" -> {
				int v = ArrowCalibrator.apply();
				if (v < 0) Chat.prefixed("Nothing recorded yet. Run &e/golemutils prefire calibrate&6 first.");
				else Chat.prefixed("Arrow speed set to &e" + TextUtil.fixed(v / 10.0, 1) + "&6.");
			}
			case "reset" -> {
				ArrowCalibrator.reset();
				Chat.prefixed("Cleared the arrow calibration shots.");
			}
			case "status" -> ArrowCalibrator.summary();
			default -> possibleArgs(List.of("apply", "reset", "status"));
		}
	}

	/**
	 * {@code /golemutils prefire lock add [id] | remove <id> | list}: edits the items that allow the
	 * aim lock. {@code add} without an ID adds the held item's SkyBlock ID (or its Minecraft ID if it
	 * has none).
	 *
	 * @param action add, remove or list (lowercase)
	 * @param id     item ID as typed, or null
	 */
	private static void lockItems(String action, String id) {
		Settings st = Settings.INSTANCE;
		List<String> items = st.aimlockitems;
		switch (action) {
			case "list" -> {
				if (items.isEmpty()) {
					Chat.prefixed("No lock items. Hold an item and run &e/golemutils prefire lock add&6.");
					return;
				}
				StringBuilder sb = new StringBuilder(Chat.START_SEPARATOR + "\n     &6&lAim Lock Items");
				for (String i : items) sb.append("\n  &c• &e").append(i);
				Chat.send(sb.append("\n").append(Chat.END_SEPARATOR).toString());
			}
			case "add" -> {
				if (id == null) {
					var player = Minecraft.getInstance().player;
					var stack = player == null ? null : player.getMainHandItem();
					id = PrefireRenderer.skyblockId(stack);
					if (id == null) id = PrefireRenderer.minecraftId(stack);
					if (id == null) {
						Chat.prefixed("Hold the item you want to add, or type its ID: &e/golemutils prefire lock add <id>");
						return;
					}
				}
				for (String i : items) {
					if (i.equalsIgnoreCase(id)) {
						Chat.prefixed("&e" + id + "&6 is already a lock item.");
						return;
					}
				}
				items.add(id);
				Settings.save();
				Chat.prefixed("Added &e" + id + "&6 to the aim lock items.");
			}
			case "remove" -> {
				if (id == null) {
					Chat.prefixed("Usage: &e/golemutils prefire lock remove <id>&6 (tab completes).");
					return;
				}
				String target = id;
				if (items.removeIf(i -> i.equalsIgnoreCase(target))) {
					Settings.save();
					Chat.prefixed("Removed &e" + id + "&6 from the aim lock items.");
				} else {
					Chat.prefixed("&e" + id + "&6 is not a lock item.");
				}
			}
			default -> possibleArgs(List.of("add", "remove", "list"));
		}
	}

	/**
	 * Resolves which statue location a prefire sub command is about. Prints an error when it can't.
	 *
	 * @param a1 the sub command (for the error message)
	 * @param a2 optional spot id
	 * @return the location name, or null if unknown / invalid
	 */
	private static String resolveSpot(String a1, String a2) {
		if (a2 != null) {
			String name = GolemTracker.spotNameForId(a2);
			if (name == null) possibleArgs(List.of(GolemTracker.SPOT_IDS));
			return name;
		}
		if (GolemTracker.isSpotName(GolemTracker.loc)) return GolemTracker.loc;
		Chat.prefixed("Golem location unknown right now (" + GolemTracker.loc + "). Name the spot: &e/golemutils prefire "
				+ a1 + " [" + String.join("/", GolemTracker.SPOT_IDS) + "]");
		return null;
	}

	/**
	 * Searches the loaded terrain for prefire spots around a statue location and shows the best one.
	 *
	 * @param name statue location name
	 */
	private static void suggest(String name) {
		var level = Minecraft.getInstance().level;
		var target = SpawnRecorder.spawnPoint(name);
		if (level == null) return;
		if (target == null) {
			Chat.prefixed("No Golem spawn point saved for &e" + name + "&6 yet. It is recorded automatically the next time you see "
					+ "the Golem spawn there, or look at the spawn spot and use &e/golemutils prefire mark&6.");
			return;
		}
		List<PrefireFinder.Candidate> found = PrefireFinder.find(level, target);
		if (found.isEmpty()) {
			PrefireRenderer.clearSuggestion();
			Chat.prefixed("No spot with a clear arrow arc to &e" + name + "&6 found. Stand near the statue so the terrain is loaded, "
					+ "or change the prefire distance in the settings.");
			return;
		}
		PrefireRenderer.setSuggestions(name, found);
		Chat.prefixed("Found &e" + found.size() + "&6 possible prefire spot" + (found.size() == 1 ? "" : "s") + " for &e" + name
				+ "&6 (yellow box + arc). Aiming uses Minecraft 1.8.9 arrow physics, so test it and adjust the arrow speed setting if needed.");
		announceSuggestion();
	}

	/** Prints the shown suggestion with [Save] [Next] [Cancel] buttons. */
	private static void announceSuggestion() {
		PrefireFinder.Candidate c = PrefireRenderer.currentSuggestion();
		if (c == null) return;
		var p = c.feet();
		Chat.send(Chat.join(Chat.PREFIX + " &eSuggestion " + PrefireRenderer.suggestionCounter() + "&6: &e"
						+ p.getX() + ", " + p.getY() + ", " + p.getZ() + " &7(" + TextUtil.fixed(c.distance(), 1) + " blocks from spawn, look at yaw "
						+ TextUtil.fixed(c.aim().yaw(), 1) + " pitch " + TextUtil.fixed(c.aim().pitch(), 1) + ", flight "
						+ TextUtil.fixed(c.aim().seconds(), 1) + "s"
						+ (Settings.INSTANCE.prefirethreearrows ? (c.allThree() ? ", all 3 arrows hit" : ", side arrows miss") : "") + ") ",
				Chat.runCommand("&a[Save] ", "/golemutils prefire accept", "&eSave this as the prefire spot"),
				Chat.runCommand("&e[Next] ", "/golemutils prefire next", "&eShow the next suggestion"),
				Chat.runCommand("&c[Cancel]", "/golemutils prefire cancel", "&eRemove the suggestions")));
	}

	/** Prints the prefire help menu. */
	private static void prefireHelp() {
		Chat.send(Chat.join(Chat.START_SEPARATOR + "\n",
				Chat.suggest(" &c• &e/golemutils prefire set [spot]\n   &7&o- Save where you stand as the prefire spot (current Golem location if no spot given).\n", "/golemutils prefire set", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire clear [spot]\n   &7&o- Remove a prefire spot.\n", "/golemutils prefire clear", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire clearall\n   &7&o- Remove all prefire spots.\n", "/golemutils prefire clearall", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire list\n   &7&o- Show all saved prefire spots.\n", "/golemutils prefire list", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire lock\n   &7&o- Arm the mouse lock: locks while holding a lock item on the prefire angle.\n", "/golemutils prefire lock", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire lock add [id] | remove <id> | list\n   &7&o- Edit the lock items (add with no ID = held item).\n", "/golemutils prefire lock add", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire calibrate [apply|reset|status]\n   &7&o- Measure your real arrows and tune the arrow speed.\n", "/golemutils prefire calibrate", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire auto\n   &7&o- Toggle the Auto prefire spot setting.\n", "/golemutils prefire auto", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire suggest [spot]\n   &7&o- Find prefire spots near the Golem spawn point (stand near the statue).\n", "/golemutils prefire suggest", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire mark [spot]\n   &7&o- Save the point you look at as the Golem spawn point (unmark removes it).\n", "/golemutils prefire mark", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire next | accept | cancel\n   &7&o- Cycle, save or remove the suggestions.\n", "/golemutils prefire next", "&eClick to copy into chat."),
				"  &a✯ &eUse tab for autocomplete &a✯\n",
				Chat.END_SEPARATOR));
	}

	// ------------------------------------------------------------------ lootcalc

	/**
	 * {@code /golemutils lootcalc [Place] [YourDamage] [FirstPlaceDamage] [Contribution]}.
	 *
	 * @param args all command arguments
	 */
	private static void lootCalc(String[] args) {
		if (args.length < 5) {
			Chat.send(Chat.suggest(Chat.PREFIX + " &e/golemutils lootcalc [Place] [YourDamage] [FirstPlaceDamage] [Contribution] &7&o- Calculate possible Golem Loot.",
					"/golemutils lootcalc [Place] [YourDamage] [FirstPlaceDamage] [Contribution]", "&eClick to copy into chat."));
			return;
		}
		long place, yourDamage, firstDamage, contribution;
		try {
			place = Long.parseLong(args[1]);
			yourDamage = Long.parseLong(args[2].replace(",", ""));
			firstDamage = Long.parseLong(args[3].replace(",", ""));
			contribution = Long.parseLong(args[4]);
		} catch (NumberFormatException e) {
			integerHelp();
			return;
		}
		int base = GolemTracker.baseQuality((int) place, 1);
		if (contribution > 100) contribution = 100;
		if (yourDamage > firstDamage) {
			Chat.prefixed("[YourDamage] is higher then [FirstPlaceDamage].");
			return;
		}
		long quality = Math.round(base + (50 * ((double) yourDamage / firstDamage)) + contribution);
		String hover = GolemTracker.lootHover(quality) + "\n\n&6You Insered:\n&ePlace: " + base
				+ "\n&eYour Damage: " + TextUtil.commas(yourDamage)
				+ "\n&eFirst Place Damage: " + TextUtil.commas(firstDamage)
				+ "\n&eContribution: " + contribution;
		Chat.send(Chat.join(Chat.PREFIX + " That would be &6&o" + quality + " &6loot Quality. ", Chat.hover("&6[HOVER]", hover)));
	}

	// ------------------------------------------------------------------ loottracker

	/**
	 * {@code /golemutils loottracker ...} sub commands.
	 *
	 * @param a1 sub command (stats/history/add/set/reset/help) or null
	 * @param a2 item name or null
	 * @param a3 value / page or null
	 */
	private static void lootTracker(String a1, String a2, String a3) {
		GolemData.LootTracker t = GolemData.INSTANCE.lootTracker;
		if (a1 == null) {
			trackerHelp();
			return;
		}
		switch (a1) {
			case "stats" -> Chat.send(String.join("\n&e", HudRenderer.lootTrackerLines(true)));
			case "history" -> {
				if (a2 == null || !HISTORY.contains(a2)) {
					possibleArgs(HISTORY);
					return;
				}
				switch (a2) {
					case "damage" -> history(a3, t.damage, a2, "Damage", false);
					case "dps" -> history(a3, t.dps, a2, "DPS", false);
					case "position" -> history(a3, t.positionHistory, a2, "Position History", false);
					case "sinces4time" -> history(a3, t.sinceS4Time, a2, "Since S4 Time", false);
					case "delaytime" -> history(a3, t.delayTime, a2, "Delay Time", false);
					case "fighttime" -> history(a3, t.fightTime, a2, "Fight Time", false);
					case "epicgolempet" -> history(a3, t.epicGolemPetHistory, a2, "Epic Golem Pets", true);
					case "legendarygolempet" -> history(a3, t.legendaryGolemPetHistory, a2, "Legendary Golem Pets", true);
					case "tierboostcore" -> history(a3, t.tierBoostCoreHistory, a2, "Tier Boost Cores", true);
					default -> { }
				}
			}
			case "add", "set" -> {
				if (a2 == null || !ADDSET.contains(a2)) {
					possibleArgs(ADDSET);
					return;
				}
				Long value = parseLong(a3);
				if (value == null) {
					integerHelp();
					return;
				}
				boolean add = a1.equals("add");
				switch (a2) {
					case "kills" -> t.kills = modify(add, value, t.kills, "Kills");
					case "lasthits" -> t.lastHits = modify(add, value, t.lastHits, "Last Hits");
					case "position" -> t.position = (int) modify(add, value, t.position, "Position");
					case "zealots" -> t.zealots = modify(add, value, t.zealots, "Zealots");
					case "runecraftingxp" -> t.runecraftingXp = modify(add, value, t.runecraftingXp, "Runecrafting XP");
					case "bits" -> t.bits = modify(add, value, t.bits, "Bits");
					case "endstonerose" -> t.endstoneRose = modify(add, value, t.endstoneRose, "Endstone Roses");
					case "enchantedendstone" -> t.enchantedEndStone = modify(add, value, t.enchantedEndStone, "Enchanted End Stone");
					case "crystalfragment" -> t.crystalFragment = modify(add, value, t.crystalFragment, "Crystal Fragments");
					case "epicgolempet" -> t.epicGolemPet = modify(add, value, t.epicGolemPet, "Epic Golem Pets");
					case "legendarygolempet" -> t.legendaryGolemPet = modify(add, value, t.legendaryGolemPet, "Legendary Golem Pets");
					case "tierboostcore" -> t.tierBoostCore = modify(add, value, t.tierBoostCore, "Tier Boost Cores");
					default -> { }
				}
				GolemData.save();
			}
			case "reset" -> {
				reset(t, a2);
				GolemData.save();
			}
			default -> trackerHelp();
		}
	}

	/**
	 * Resets one loot tracker value (or all of them).
	 *
	 * @param t    the tracker
	 * @param item item id from {@link #RESET}, or null
	 */
	private static void reset(GolemData.LootTracker t, String item) {
		if (item == null || !RESET.contains(item)) {
			possibleArgs(RESET);
			return;
		}
		if (item.equals("all")) {
			GolemData.LootTracker fresh = new GolemData.LootTracker();
			fresh.x = t.x;
			fresh.y = t.y;
			GolemData.INSTANCE.lootTracker = fresh;
			Chat.prefixed("Reset all stats!");
			return;
		}
		record R(Runnable action, String message) {}
		R r = switch (item) {
			case "kills" -> new R(() -> t.kills = 0, "Reset Golem Kill count.");
			case "sincekill" -> new R(() -> t.sinceLastKill = 0, "Reset Golem Since Last Kill.");
			case "lasthits" -> new R(() -> t.lastHits = 0, "Reset Golem Last Hits count.");
			case "sincelasthit" -> new R(() -> t.sinceLastHits = 0, "Reset Golem Since Last Hit.");
			case "damage" -> new R(t.damage::clear, "Reset Golem Damage History.");
			case "dps" -> new R(t.dps::clear, "Reset Golem DPS History.");
			case "position" -> new R(() -> t.position = 0, "Reset Last Golem Position.");
			case "positionhistory" -> new R(t.positionHistory::clear, "Reset Golem Position History.");
			case "sinces4time" -> new R(t.sinceS4Time::clear, "Reset Golem Since S4 Time History.");
			case "delaytime" -> new R(t.delayTime::clear, "Reset Golem Delay Time History.");
			case "fighttime" -> new R(t.fightTime::clear, "Reset Golem Fight Time History.");
			case "zealots" -> new R(() -> t.zealots = 0, "Reset Zealot count.");
			case "runecraftingxp" -> new R(() -> t.runecraftingXp = 0, "Reset Runecrafting XP.");
			case "bits" -> new R(() -> t.bits = 0, "Reset Bits.");
			case "endstonerose" -> new R(() -> t.endstoneRose = 0, "Reset Endstone Rose count.");
			case "enchantedendstone" -> new R(() -> t.enchantedEndStone = 0, "Reset Enchanted End Stone count.");
			case "crystalfragment" -> new R(() -> t.crystalFragment = 0, "Reset Crystal Fragment count.");
			case "epicgolempet" -> new R(() -> t.epicGolemPet = 0, "Reset Epic Golem Pet count.");
			case "epicgolempethistory" -> new R(t.epicGolemPetHistory::clear, "Reset Epic Golem Pet History.");
			case "legendarygolempet" -> new R(() -> t.legendaryGolemPet = 0, "Reset Legendary Golem Pet count.");
			case "legendarygolempethistory" -> new R(t.legendaryGolemPetHistory::clear, "Reset Legendary Golem Pet History.");
			case "tierboostcore" -> new R(() -> t.tierBoostCore = 0, "Reset Tier Boost Core count.");
			case "tierboostcorehistory" -> new R(t.tierBoostCoreHistory::clear, "Reset Tier Boost Core History.");
			default -> null;
		};
		if (r != null) {
			r.action.run();
			Chat.prefixed(r.message);
		}
	}

	/**
	 * Applies an add/set to a counter and reports it.
	 *
	 * @param add     true to add, false to set
	 * @param value   the amount
	 * @param current current value
	 * @param name    display name
	 * @return the new value
	 */
	private static long modify(boolean add, long value, long current, String name) {
		if (add) {
			Chat.prefixed("Added " + value + " to " + name + ".");
			return current + value;
		}
		Chat.prefixed("Set " + name + " to " + value + ".");
		return value;
	}

	/**
	 * Prints one page of a history list with clickable page arrows.
	 *
	 * @param pageIn      requested page text (1-based) or null
	 * @param list        history list
	 * @param cmd         history id
	 * @param displayName title
	 * @param pairs       true for [count, timestamp] pair lists (pets / cores)
	 */
	private static void history(String pageIn, List<? extends Number> list, String cmd, String displayName, boolean pairs) {
		int perPage = pairs ? 20 : 10;
		int pages = (int) Math.ceil(list.size() / (double) perPage);
		Long parsed = parseLong(pageIn);
		int p = parsed == null || parsed <= 0 ? 1 : (int) Math.min(parsed, Math.max(pages, 1));

		List<String> lines = new ArrayList<>();
		lines.add(Chat.START_SEPARATOR);
		lines.add("     &6&l" + displayName + " History");
		if (list.isEmpty()) {
			lines.add("  &c• No Data");
			Chat.send(String.join("\n", lines));
			Chat.send(Chat.END_SEPARATOR);
			return;
		}
		if (cmd.equals("position")) {
			StringBuilder sb = new StringBuilder(String.join("\n", lines));
			int c = 0;
			for (int i = 0; i < list.size(); i++) {
				Number n = list.get(i);
				if (n != null && n.longValue() > 0) {
					if (c % 5 == 0) sb.append("\n  ");
					c++;
					sb.append("  &e#").append(i + 1).append(" - ").append(n.longValue()).append("x;  ");
				}
			}
			Chat.send(sb.toString());
			Chat.send(Chat.END_SEPARATOR);
			return;
		}
		for (int i = 0; i < list.size(); i++) {
			Number n = list.get(i);
			if (n == null) continue;
			if (pairs) {
				if (i % 2 == 0 && i >= (p - 1) * perPage && i < p * perPage && i + 1 < list.size()) {
					lines.add("  &e#" + n.longValue() + " &c• &e" + timestamp(list.get(i + 1).longValue()));
				}
			} else if (i >= (p - 1) * perPage && i < p * perPage) {
				int number = list.size() - i;
				String value = switch (cmd) {
					case "damage", "dps" -> TextUtil.commas(n.longValue());
					case "sinces4time" -> Math.round(n.doubleValue() / 60 % 60) + "m " + Math.round(n.doubleValue() % 60) + "s";
					default -> TextUtil.num(n.doubleValue()) + "s";
				};
				lines.add("  &e#" + number + " &c• &e" + value);
			}
		}
		Chat.send(String.join("\n", lines));
		Chat.send(Chat.join("     ",
				Chat.runCommand("&a&l<< ", "/golemutils loottracker history " + cmd + " " + (p - 1), "&eClick to view previous page"),
				"&a" + displayName + " (Page &2" + p + " &aof &2" + pages + "&a) ",
				Chat.runCommand("&a&l>>", "/golemutils loottracker history " + cmd + " " + (p + 1), "&eClick to view next page")));
		Chat.send(Chat.END_SEPARATOR);
	}

	/**
	 * Formats an epoch-millis timestamp as dd.MM.yyyy, HH:mm:ss.
	 *
	 * @param millis epoch milliseconds
	 * @return formatted '&amp;'-coded text
	 */
	private static String timestamp(long millis) {
		DateTimeFormatter date = DateTimeFormatter.ofPattern("dd.MM.yyyy");
		DateTimeFormatter time = DateTimeFormatter.ofPattern("HH:mm:ss");
		var dt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault());
		return "&eDate: " + date.format(dt) + ", Time: " + time.format(dt);
	}

	// ------------------------------------------------------------------ help messages

	/** Prints the main help menu. */
	private static void defaultHelp() {
		Chat.send(Chat.join(Chat.START_SEPARATOR + "\n",
				Chat.suggest(" &c• &e/golemutils\n   &7&o- Open the Settings menu.\n", "/golemutils", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils move\n   &7&o- Move, resize and hide the HUD texts.\n", "/golemutils move", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils lootcalc [Place] [YourDamage] [FirstPlaceDamage] [Contribution]\n   &7&o- Calculate possible Golem Loot.\n", "/golemutils lootcalc [Place] [YourDamage] [FirstPlaceDamage] [Contribution]", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils loottracker help\n   &7&o- Gives you the loottracker help menu.\n", "/golemutils loottracker help", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils prefire\n   &7&o- Save and show prefire spots.\n", "/golemutils prefire", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils help\n   &7&o- Sends this help message.\n", "/golemutils help", "&eClick to copy into chat."),
				"  &a✯ &eUse tab for autocomplete &a✯\n",
				Chat.END_SEPARATOR));
	}

	/** Prints the loot tracker help menu. */
	private static void trackerHelp() {
		Chat.send(Chat.join(Chat.START_SEPARATOR + "\n",
				Chat.suggest(" &c• &e/golemutils loottracker stats\n   &7&o- Gives you all stats.\n", "/golemutils loottracker stats", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils loottracker history [item]\n   &7&o- Gives you a History of the given item.\n", "/golemutils loottracker history ", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils loottracker [add/set] [item] [count]\n   &7&o- Add or Set the given item to your given value.\n", "/golemutils loottracker add ", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils loottracker reset [all/item]\n   &7&o- Reset all or the value of the given item.\n", "/golemutils loottracker reset ", "&eClick to copy into chat."),
				Chat.suggest(" &c• &e/golemutils loottracker help\n   &7&o- Gives you this menu.\n", "/golemutils loottracker help", "&eClick to copy into chat."),
				"  &a✯ &eUse tab for autocomplete &a✯\n",
				Chat.END_SEPARATOR));
	}

	private static void integerHelp() {
		Chat.prefixed("You need to input integer numbers!");
	}

	/**
	 * Lists valid inputs for a sub command.
	 *
	 * @param options valid values
	 */
	private static void possibleArgs(List<String> options) {
		Chat.prefixed("Possible Inputs: " + String.join(", ", options));
	}

	/**
	 * Parses a long, returning null instead of throwing.
	 *
	 * @param s text or null
	 * @return the number or null
	 */
	private static Long parseLong(String s) {
		if (s == null) return null;
		try {
			return Long.parseLong(s.replace(",", ""));
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
