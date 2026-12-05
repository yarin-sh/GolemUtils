package com.golemutils.config;

import com.golemutils.feature.GolemTracker;
import com.golemutils.feature.MoveScreen;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.ColorControllerBuilder;
import dev.isxander.yacl3.api.controller.CyclingListControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/**
 * Builds the settings screen with YetAnotherConfigLib.
 * Options are generated from the {@link Opt} annotations in {@link Settings}; the
 * "Move ..." and "Sound Test" buttons are added to their groups.
 */
public final class ConfigScreen {
	private ConfigScreen() {}

	/** An action button shown in a settings group, keyed by "Category/Group". */
	private record Button(String name, String desc, Consumer<Screen> action) {}

	/**
	 * Creates the buttons for each group.
	 *
	 * @return map of "Category/Group" to its buttons
	 */
	private static Map<String, List<Button>> buttons() {
		Map<String, List<Button>> map = new LinkedHashMap<>();
		addButton(map, "On Screen/Location", "Move Location Text", "Press to move the location", s -> move("location", s));
		addButton(map, "On Screen/Stage", "Move Stage Text", "Press to move the location", s -> move("stage", s));
		addButton(map, "On Screen/Countdown", "Move Golem Countdown Text", "Press to move the location", s -> move("golemcountdown", s));
		addButton(map, "On Screen/Time Since Stage 4", "Move Since Stage 4 Text", "Press to move the location", s -> move("sinces4", s));
		addButton(map, "Loot Tracker/Settings", "Move Golem Loot Tracker Text", "Press to move the location", s -> move("golemloottracker", s));
		addButton(map, "Sound & Titles/Stage 4", "Stage 4 Sound Test", "To test sound (uses the saved volume)", s -> GolemTracker.stage4Sound());
		addButton(map, "Sound & Titles/Stage 5", "Stage 5 Sound Test", "To test sound (uses the saved volume)", s -> GolemTracker.stage5Sound());
		addButton(map, "Sound & Titles/Before Spawn", "Spawn Alert Sound Test", "To test sound (uses the saved volume)", s -> GolemTracker.spawnAlertSound());
		addButton(map, "Sound & Titles/Scheduled Update", "Reboot Sound Test", "To test sound (uses the saved volume)", s -> GolemTracker.rebootSound());
		addButton(map, "Sound & Titles/Game Update", "Update Sound Test", "To test sound (uses the saved volume)", s -> GolemTracker.updateSound());
		addButton(map, "Dragon/Countdown", "Move Dragon Countdown Text", "Press to move the location", s -> move("dragoncountdown", s));
		return map;
	}

	private static void addButton(Map<String, List<Button>> map, String key, String name, String desc, Consumer<Screen> action) {
		map.computeIfAbsent(key, k -> new ArrayList<>()).add(new Button(name, desc, action));
	}

	/**
	 * Opens the HUD move screen from the settings screen and returns to it afterwards.
	 *
	 * @param element HUD element id
	 * @param parent  the settings screen
	 */
	private static void move(String element, Screen parent) {
		Minecraft.getInstance().gui.setScreen(new MoveScreen(element, parent));
	}

	/**
	 * Builds the settings screen.
	 *
	 * @param parent screen to return to when closed (may be null)
	 * @return the settings screen
	 */
	public static Screen create(Screen parent) {
		Settings defaults = new Settings();
		Map<String, Map<String, List<Option<?>>>> tree = new LinkedHashMap<>();
		for (String cat : Settings.CATEGORIES) tree.put(cat, new LinkedHashMap<>());

		for (Field f : Settings.optionFields()) {
			Opt opt = f.getAnnotation(Opt.class);
			tree.computeIfAbsent(opt.category(), k -> new LinkedHashMap<>())
					.computeIfAbsent(opt.sub(), k -> new ArrayList<>())
					.add(buildOption(f, opt, defaults));
		}

		Map<String, List<Button>> buttons = buttons();
		YetAnotherConfigLib.Builder builder = YetAnotherConfigLib.createBuilder()
				.title(Component.literal("§6§lGolemUtils"))
				.save(Settings::save);

		for (var cat : tree.entrySet()) {
			ConfigCategory.Builder cb = ConfigCategory.createBuilder()
					.name(Component.literal(cat.getKey()));
			for (var group : cat.getValue().entrySet()) {
				OptionGroup.Builder gb = OptionGroup.createBuilder()
						.name(Component.literal("§e" + group.getKey()));
				for (Option<?> o : group.getValue()) gb.option(o);
				for (Button b : buttons.getOrDefault(cat.getKey() + "/" + group.getKey(), List.of())) {
					gb.option(ButtonOption.createBuilder()
							.name(Component.literal(b.name))
							.description(OptionDescription.of(Component.literal(b.desc)))
							.action((screen, option) -> b.action.accept(screen))
							.build());
				}
				cb.group(gb.build());
			}
			builder.category(cb.build());
		}
		return builder.build().generateScreen(parent);
	}

	/**
	 * Creates a YACL option bound to a settings field.
	 *
	 * @param f        the field
	 * @param opt      its annotation
	 * @param defaults a default Settings instance (for "reset to default")
	 * @return the option
	 */
	private static Option<?> buildOption(Field f, Opt opt, Settings defaults) {
		Component name = Component.literal(opt.name());
		OptionDescription desc = OptionDescription.of(Component.literal(opt.desc()));

		if (f.getType() == boolean.class) {
			return Option.<Boolean>createBuilder()
					.name(name).description(desc)
					.binding(getBool(f, defaults), () -> getBool(f, Settings.INSTANCE), v -> set(f, v))
					.controller(TickBoxControllerBuilder::create)
					.build();
		}
		if (opt.color()) {
			return Option.<Color>createBuilder()
					.name(name).description(desc)
					.binding(new Color(getInt(f, defaults), true),
							() -> new Color(getInt(f, Settings.INSTANCE), true),
							v -> set(f, v.getRGB()))
					.controller(o -> ColorControllerBuilder.create(o).allowAlpha(true))
					.build();
		}
		if (opt.options().length > 0) {
			String[] labels = opt.options();
			List<Integer> values = IntStream.range(0, labels.length).boxed().toList();
			return Option.<Integer>createBuilder()
					.name(name).description(desc)
					.binding(getInt(f, defaults), () -> getInt(f, Settings.INSTANCE), v -> set(f, v))
					.controller(o -> CyclingListControllerBuilder.create(o)
							.values(values)
							.formatValue(i -> Component.literal(labels[Math.max(0, Math.min(labels.length - 1, i))])))
					.build();
		}
		return Option.<Integer>createBuilder()
				.name(name).description(desc)
				.binding(getInt(f, defaults), () -> getInt(f, Settings.INSTANCE), v -> set(f, v))
				.controller(o -> IntegerSliderControllerBuilder.create(o).range(opt.min(), opt.max()).step(1))
				.build();
	}

	private static boolean getBool(Field f, Settings s) {
		try {
			return f.getBoolean(s);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	private static int getInt(Field f, Settings s) {
		try {
			return f.getInt(s);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void set(Field f, Object value) {
		try {
			f.set(Settings.INSTANCE, value);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}
}
