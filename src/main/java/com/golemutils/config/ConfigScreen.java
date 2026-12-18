package com.golemutils.config;

import com.golemutils.feature.DropSounds;
import com.golemutils.feature.GolemTracker;
import com.golemutils.feature.HudEditScreen;
import com.golemutils.feature.PersonalBests;
import com.golemutils.util.Chat;
import com.golemutils.feature.PrefireRenderer;
import com.golemutils.util.Palette;
import com.golemutils.util.TextUtil;
import net.fabricmc.loader.api.FabricLoader;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The GolemUtils settings screen: a dark panel with a category sidebar, a search box and a
 * scrollable list of collapsible groups. Everything is generated from the {@link Opt} annotations in
 * {@link Settings}: switches for booleans, sliders / selectors / color fields for ints and an
 * editable list for {@code List<String>}.
 *
 * <p>To keep it calm: every row is one line (its description shows when you hover it), extra
 * options ({@link Opt#more()}) fold out under an arrow on the option above them and only while that
 * option is on, switches marked {@link Opt#chip()} are small toggle chips, sound switches carry
 * their sound selector ({@link Opt#inline()}) and a Test button in the same row, and options whose
 * {@link Opt#parent()} switch is off are hidden. Searching shows every match as a plain row.
 *
 * <p>Changes apply immediately and are saved to disk when the screen closes.
 */
public final class ConfigScreen extends Screen {
	// Palette (ARGB).
	private static final int DIM_BG = 0xA0000000;
	private static final int PANEL = 0xF5121218;
	private static final int HEADER = 0xFF1A1A22;
	private static final int SIDEBAR = 0xFF15151B;
	private static final int ROW = 0xFF1C1C24;
	private static final int ROW_HOVER = 0xFF23232D;
	/** Background of fold-out (extra) option rows. */
	private static final int CHILD_ROW = 0xFF18181F;
	/** Background of a chip that is on. */
	private static final int CHIP_ON = 0xFF3A1F5C;
	private static final int BORDER = 0xFF2C2C38;
	/** Brand color for fills (bars, buttons, focus borders). */
	private static final int ACCENT = Palette.PRIMARY;
	/** Brand tint for text on the dark panel (the brand color itself is too dark to read there). */
	private static final int ACCENT_TEXT = Palette.LIGHT;
	private static final int TEXT = 0xFFEDEDF2;
	private static final int DIM = 0xFF8C8C99;
	private static final int ON = Palette.PRIMARY;
	private static final int OFF = 0xFF3C3C48;
	private static final int FIELD = 0xFF0E0E13;
	private static final int BUTTON = 0xFF2A2A34;
	private static final int BUTTON_HOVER = 0xFF383845;
	private static final int DANGER = 0xFFFF5555;
	private static final int WHITE = 0xFFFFFFFF;

	// Layout sizes (GUI pixels).
	private static final int HEADER_H = 26;
	private static final int SIDEBAR_W = 116;
	private static final int CAT_H = 18;
	private static final int CONTROL_W = 112;
	private static final int GROUP_H = 20;
	private static final int GAP = 3;
	/** Height of a one-line row (without the gap). */
	private static final int ROW_H = 20;
	/** Chip height and line spacing. */
	private static final int CHIP_H = 14, CHIP_LINE = 17;
	/** Width of the sound selector inside a row. */
	private static final int INLINE_W = 96;
	/** Width of a Test button inside a row. */
	private static final int TEST_W = 32;
	/** How long (ms) the mouse must rest on a row before its description shows. */
	private static final long TIP_DELAY = 450;

	// Key codes, from Minecraft (the raw numbers changed in 26.3).
	private static final int KEY_ESCAPE = InputConstants.KEY_ESCAPE;
	private static final int KEY_ENTER = InputConstants.KEY_RETURN;
	private static final int KEY_KP_ENTER = InputConstants.KEY_NUMPADENTER;
	private static final int KEY_BACKSPACE = InputConstants.KEY_BACKSPACE;
	private static final int KEY_F = InputConstants.KEY_F;
	private static final int KEY_V = InputConstants.KEY_V;

	/**
	 * A button shown as a row in a group.
	 *
	 * @param name  row name
	 * @param desc  row description
	 * @param label text on the button (can change, e.g. "Confirm?")
	 * @param run   what clicking does; gets this screen
	 */
	private record Action(String name, String desc, java.util.function.Supplier<String> label, Consumer<Screen> run) {}

	/**
	 * One row: either a setting ({@code field} + {@code opt}) or an {@link Action}.
	 *
	 * @param category sidebar category
	 * @param group    group inside the category
	 * @param field    settings field, or null for an action
	 * @param opt      the field's annotation, or null
	 * @param action   the action, or null for a setting
	 */
	private record Item(String category, String group, Field field, Opt opt, Action action) {
		/** @return the display name */
		String name() {
			return field != null ? opt.name() : action.name();
		}

		/** @return the description (may be empty) */
		String desc() {
			return field != null ? opt.desc() : action.desc();
		}

		/** @return true if this is an editable string list */
		boolean isList() {
			return field != null && List.class.isAssignableFrom(field.getType());
		}
	}

	/**
	 * A line in the content list: a group header ({@code header != null}), a row of chips
	 * ({@code chips != null}) or one item.
	 *
	 * @param header header text (headers only)
	 * @param key    "Category/Group" used for collapsing, or null if the header can't collapse
	 * @param item   the item (item rows only)
	 * @param chips  the chip switches (chip rows only)
	 * @param extras extra chips ({@link Opt#more()}), shown after a "more" chip when opened (chip rows only)
	 * @param child  true for a fold-out (extra) option, drawn indented
	 */
	private record Entry(String header, String key, Item item, List<Item> chips, List<Item> extras, boolean child) {
		/** @return a group header */
		static Entry header(String text, String key) {
			return new Entry(text, key, null, null, null, false);
		}

		/** @return an item row */
		static Entry row(Item item, boolean child) {
			return new Entry(null, null, item, null, null, child);
		}
	}

	/**
	 * A clickable area recorded while drawing; clicks are matched against last frame's hotspots.
	 *
	 * @param x1    left
	 * @param y1    top
	 * @param x2    right (exclusive)
	 * @param y2    bottom (exclusive)
	 * @param click called with the mouse button (0 left, 1 right)
	 */
	private record Hotspot(int x1, int y1, int x2, int y2, IntConsumer click) {
		/**
		 * @param x mouse x
		 * @param y mouse y
		 * @return true if the point is inside
		 */
		boolean contains(double x, double y) {
			return x >= x1 && x < x2 && y >= y1 && y < y2;
		}
	}

	/**
	 * The slider being dragged.
	 *
	 * @param field  the int field
	 * @param opt    its annotation (range)
	 * @param trackX left edge of the track
	 * @param trackW track width
	 */
	private record SliderDrag(Field field, Opt opt, int trackX, int trackW) {}

	/** Options whose extra options are folded out (field names); kept while the game runs. */
	private static final Set<String> EXPANDED = new HashSet<>();
	/** Collapsed groups ("Category/Group"); kept while the game runs. */
	private static final Set<String> COLLAPSED = new HashSet<>();
	/** Last selected category index; kept while the game runs. */
	private static int selected;
	/** Until when the "Reset personal bests" button waits for its confirming second click. */
	private static long pbResetArmedUntil;

	private final Screen parent;
	private final Map<String, Map<String, List<Item>>> tree = new LinkedHashMap<>();
	/** Extra ({@link Opt#more()}) options of each option, in display order. */
	private final Map<Item, List<Item>> children = new HashMap<>();
	/** Row the mouse is over this frame, the one it was over before, and since when. */
	private Item hoverNow, hoverLast;
	private long hoverSince;
	private final List<String> categories = new ArrayList<>();
	private final List<Hotspot> hotspots = new ArrayList<>();
	private final Map<Field, TextField> colorFields = new HashMap<>();
	private final Map<Field, TextField> listFields = new HashMap<>();
	private final Map<Field, TextField> sliderFields = new HashMap<>();
	/**
	 * A slider drawn this frame, for scrolling over it.
	 *
	 * @param field the setting
	 * @param opt   its annotation (range)
	 * @param x1    left (value text)
	 * @param y1    top
	 * @param x2    right (end of the track)
	 * @param y2    bottom
	 */
	private record SliderArea(Field field, Opt opt, int x1, int y1, int x2, int y2) {}
	private final List<SliderArea> sliders = new ArrayList<>();
	/** Description to draw on top of everything at the end of the frame, or null. */
	private String tipText;
	private final TextField search = new TextField(40, "Search settings...");
	private final String version;
	private TextField focused;
	private SliderDrag dragging;
	/** Open color picker popup, or null. */
	private ColorPicker picker;
	private double scroll, smoothScroll, sideScroll;
	private String lastQuery = "";
	/** X of the click being handled (for starting a slider drag). */
	private double lastClickX;

	// Panel geometry, updated every frame.
	private int px, py, pw, ph, cx, cy, cw, ch;

	/**
	 * Creates the settings screen.
	 *
	 * @param parent screen to return to when closed (may be null)
	 * @return the settings screen
	 */
	public static Screen create(Screen parent) {
		return new ConfigScreen(parent);
	}

	/**
	 * Builds the category / group / item tree from the settings annotations.
	 *
	 * @param parent screen to return to when closed (may be null)
	 */
	private ConfigScreen(Screen parent) {
		super(Component.literal("GolemUtils"));
		this.parent = parent;
		this.version = FabricLoader.getInstance().getModContainer("golemutils")
				.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");
		for (String cat : Settings.CATEGORIES) tree.put(cat, new LinkedHashMap<>());
		for (String key : Settings.GROUP_ORDER) {
			String[] k = key.split("/", 2);
			tree.computeIfAbsent(k[0], c -> new LinkedHashMap<>()).put(k[1], new ArrayList<>());
		}
		for (Field f : Settings.optionFields()) {
			Opt opt = f.getAnnotation(Opt.class);
			if (opt.hidden()) continue;
			tree.computeIfAbsent(opt.category(), k -> new LinkedHashMap<>())
					.computeIfAbsent(opt.sub(), k -> new ArrayList<>())
					.add(new Item(opt.category(), opt.sub(), f, opt, null));
		}
		for (var e : actions().entrySet()) {
			String[] key = e.getKey().split("/", 2);
			var groups = tree.get(key[0]);
			if (groups == null || !groups.containsKey(key[1])) continue;
			for (Action a : e.getValue()) groups.get(key[1]).add(new Item(key[0], key[1], null, null, a));
		}
		for (var groups : tree.values()) {
			groups.values().removeIf(List::isEmpty);
			for (List<Item> items : groups.values()) {
				Item owner = null;
				for (Item it : items) {
					if (it.opt != null && it.opt.more() && owner != null) children.computeIfAbsent(owner, k -> new ArrayList<>()).add(it);
					else owner = it;
				}
			}
		}
		tree.values().removeIf(Map::isEmpty);
		categories.addAll(tree.keySet());
		if (selected >= categories.size()) selected = 0;
		search.onChange = () -> scroll = 0;
	}

	/**
	 * Buttons shown as rows in a group.
	 *
	 * @return map of "Category/Group" to its buttons
	 */
	private static Map<String, List<Action>> actions() {
		Map<String, List<Action>> map = new LinkedHashMap<>();
		map.computeIfAbsent("Loot Tracker/Personal bests", k -> new ArrayList<>()).add(new Action("Reset personal bests",
				"Clears all your personal bests (click twice). /gu pb reset <kind> clears just one",
				() -> System.currentTimeMillis() < pbResetArmedUntil ? "Confirm?" : "Reset", s -> {
					if (System.currentTimeMillis() < pbResetArmedUntil) {
						pbResetArmedUntil = 0;
						PersonalBests.reset("all");
						Chat.prefixed("Reset all personal bests.");
					} else {
						pbResetArmedUntil = System.currentTimeMillis() + 3000;
					}
				}));
		return map;
	}

	/** Test buttons drawn inside a sound switch's row, by the switch's field name. */
	private static final Map<String, Runnable> TESTS = Map.ofEntries(
			Map.entry("stage4sound", GolemTracker::stage4Sound),
			Map.entry("stage5sound", GolemTracker::stage5Sound),
			Map.entry("spawnalertsound", GolemTracker::spawnAlertSound),
			Map.entry("sreboots", GolemTracker::rebootSound),
			Map.entry("ureboots", GolemTracker::updateSound),
			Map.entry("pbsound", DropSounds::testPersonalBest),
			Map.entry("dstbc", () -> DropSounds.test(DropSounds.Drop.TIER_BOOST_CORE)),
			Map.entry("dslegpet", () -> DropSounds.test(DropSounds.Drop.LEGENDARY_PET)),
			Map.entry("dsepicpet", () -> DropSounds.test(DropSounds.Drop.EPIC_PET)),
			Map.entry("dscrystal", () -> DropSounds.test(DropSounds.Drop.CRYSTAL_FRAGMENT)),
			Map.entry("dsees", () -> DropSounds.test(DropSounds.Drop.ENCHANTED_END_STONE)),
			Map.entry("dsrose", () -> DropSounds.test(DropSounds.Drop.END_STONE_ROSE)),
			Map.entry("dsprot", () -> DropSounds.test(DropSounds.Drop.PROTECTION_BOOK)));

	// ------------------------------------------------------------------ drawing

	/** Dims the world behind the panel (no blur). */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, width, height, DIM_BG);
	}

	/** Draws the whole screen and records this frame's clickable areas. */
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		hotspots.clear();
		sliders.clear();
		tipText = null;
		pw = Math.min(width - 20, 620);
		ph = Math.min(height - 20, 380);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		cx = px + SIDEBAR_W + 6;
		cy = py + HEADER_H + 4;
		cw = pw - SIDEBAR_W - 10;
		ch = ph - HEADER_H - 8;

		if (!search.text.equals(lastQuery)) {
			lastQuery = search.text;
			scroll = 0;
			smoothScroll = 0;
		}

		g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, BORDER);
		g.fill(px, py, px + pw, py + ph, PANEL);
		drawHeader(g, mouseX, mouseY);
		drawSidebar(g, mouseX, mouseY);
		drawContent(g, mouseX, mouseY);
		if (picker != null) picker.render(g, font, mouseX, mouseY);
		if (tipText != null) {
			g.nextStratum(); // above all rows, lines and the scrollbar (text would otherwise draw over the box)
			drawTip(g, tipText, mouseX, mouseY);
		}
	}

	/**
	 * Draws the title bar and the search box.
	 *
	 * @param g  graphics
	 * @param mx mouse x
	 * @param my mouse y
	 */
	private void drawHeader(GuiGraphicsExtractor g, int mx, int my) {
		g.fill(px, py, px + pw, py + HEADER_H, HEADER);
		g.fill(px, py + HEADER_H - 1, px + pw, py + HEADER_H, BORDER);
		g.fill(px, py, px + pw, py + 1, ACCENT);
		g.text(font, "GolemUtils", px + 10, py + 9, ACCENT_TEXT, false);
		g.text(font, version, px + 10 + font.width("GolemUtils") + 6, py + 9, DIM, false);
		int sw = Math.min(160, pw / 3);
		search.setBounds(px + pw - 8 - sw, py + 6, sw, 14);
		search.render(g, mx, my, search == focused);
		addHot(search.x, search.y, search.x + search.w, search.y + search.h, false, b -> {
			if (b == InputConstants.MOUSE_BUTTON_RIGHT) search.set("");
			focus(search);
		});

		// "Edit HUD" button left of the search box.
		String label = "Edit HUD";
		int bw = font.width(label) + 14, bx2 = search.x - 6, bx1 = bx2 - bw, by1 = py + 6, by2 = py + 20;
		boolean h = inside(mx, my, bx1, by1, bx2, by2);
		roundRect(g, bx1, by1, bx2, by2, h ? Palette.SECONDARY : ACCENT);
		g.centeredText(font, label, (bx1 + bx2) / 2, by1 + 3, WHITE);
		addHot(bx1, by1, bx2, by2, false, b -> {
			focus(null);
			Settings.save();
			Minecraft.getInstance().gui.setScreen(new HudEditScreen(this));
		});
	}

	/**
	 * Draws the category list.
	 *
	 * @param g  graphics
	 * @param mx mouse x
	 * @param my mouse y
	 */
	private void drawSidebar(GuiGraphicsExtractor g, int mx, int my) {
		int top = py + HEADER_H, bottom = py + ph - 16;
		g.fill(px, top, px + SIDEBAR_W, py + ph, SIDEBAR);
		g.fill(px + SIDEBAR_W - 1, top, px + SIDEBAR_W, py + ph, BORDER);

		int listH = categories.size() * CAT_H + 8;
		sideScroll = clamp(sideScroll, 0, Math.max(0, listH - (bottom - top)));
		boolean searching = !search.text.isBlank();
		g.enableScissor(px, top, px + SIDEBAR_W - 1, bottom);
		for (int i = 0; i < categories.size(); i++) {
			int y = top + 4 + i * CAT_H - (int) sideScroll;
			if (y + CAT_H < top || y > bottom) continue;
			boolean sel = !searching && i == selected;
			boolean hover = mx >= px && mx < px + SIDEBAR_W - 1 && my >= y && my < y + CAT_H && my >= top && my < bottom;
			if (sel) {
				g.fill(px + 4, y, px + SIDEBAR_W - 5, y + CAT_H - 2, 0x80522081);
				g.fill(px + 4, y, px + 6, y + CAT_H - 2, ACCENT_TEXT);
			} else if (hover) {
				g.fill(px + 4, y, px + SIDEBAR_W - 5, y + CAT_H - 2, ROW);
			}
			g.text(font, categories.get(i), px + 12, y + 4, sel ? WHITE : hover ? TEXT : DIM, false);
			int index = i;
			addHot(px, Math.max(y, top), px + SIDEBAR_W - 1, Math.min(y + CAT_H, bottom), false, b -> {
				selected = index;
				search.set("");
				focus(null);
				scroll = 0;
				smoothScroll = 0;
			});
		}
		g.disableScissor();
		g.text(font, "ESC: save & close", px + 8, py + ph - 12, 0xFF5A5A66, false);
	}

	/**
	 * Draws the groups and settings of the selected category (or the search results).
	 *
	 * @param g  graphics
	 * @param mx mouse x
	 * @param my mouse y
	 */
	private void drawContent(GuiGraphicsExtractor g, int mx, int my) {
		List<Entry> entries = entries();
		int total = 0;
		for (Entry e : entries) total += height(e);
		scroll = clamp(scroll, 0, Math.max(0, total - ch + 4));
		smoothScroll += (scroll - smoothScroll) * 0.45;
		if (Math.abs(scroll - smoothScroll) < 0.5) smoothScroll = scroll;

		g.enableScissor(cx, cy, cx + cw, cy + ch);
		if (entries.isEmpty()) {
			g.centeredText(font, "No settings match \"" + search.text + "\"", cx + cw / 2, cy + 20, DIM);
		}
		int y = cy - (int) Math.round(smoothScroll);
		hoverNow = null;
		for (Entry e : entries) {
			int h = height(e);
			if (y + h > cy && y < cy + ch) {
				if (e.header != null) drawGroup(g, e, y, mx, my);
				else if (e.chips != null) drawChips(g, e, y, mx, my);
				else drawItem(g, e, y, h, mx, my);
			}
			y += h;
		}
		g.disableScissor();
		if (hoverNow != hoverLast) {
			hoverLast = hoverNow;
			hoverSince = System.currentTimeMillis();
		}
		if (hoverNow != null && picker == null && dragging == null && System.currentTimeMillis() - hoverSince > TIP_DELAY) {
			tipText = hoverNow.desc(); // drawn last, on top (see extractRenderState)
		}

		if (total > ch) {
			int barX = cx + cw - 3;
			int thumb = Math.max(20, ch * ch / total);
			int thumbY = cy + (int) ((ch - thumb) * (smoothScroll / Math.max(1, total - ch + 4)));
			g.fill(barX, cy, barX + 2, cy + ch, 0xFF1E1E26);
			g.fill(barX, thumbY, barX + 2, thumbY + thumb, 0xFF55556A);
		}
	}

	/**
	 * Draws a group header; in a category it toggles collapsing.
	 *
	 * @param g  graphics
	 * @param e  the header entry
	 * @param y  top
	 * @param mx mouse x
	 * @param my mouse y
	 */
	private void drawGroup(GuiGraphicsExtractor g, Entry e, int y, int mx, int my) {
		boolean collapsible = e.key != null;
		boolean collapsed = collapsible && COLLAPSED.contains(e.key);
		boolean hover = collapsible && inside(mx, my, cx, y, cx + cw, y + GROUP_H) && my >= cy && my < cy + ch;
		String label = (collapsible ? (collapsed ? "▸ " : "▾ ") : "") + e.header;
		int color = hover ? Palette.LIGHT_HOVER : ACCENT_TEXT;
		g.text(font, label, cx + 4, y + 8, color, false);
		int lineX = cx + 4 + font.width(label) + 6;
		g.fill(lineX, y + 12, cx + cw - 8, y + 13, BORDER);
		if (collapsible) {
			addHot(cx, y, cx + cw, y + GROUP_H, true, b -> {
				if (!COLLAPSED.remove(e.key)) COLLAPSED.add(e.key);
			});
		}
	}

	/**
	 * Draws one setting or button as a one-line row with its control on the right. Rows with extra
	 * options get a fold-out arrow on the left; sound switches get their selector and Test button.
	 *
	 * @param g  graphics
	 * @param e  the row
	 * @param y  top
	 * @param h  height including the gap below
	 * @param mx mouse x
	 * @param my mouse y
	 */
	private void drawItem(GuiGraphicsExtractor g, Entry e, int y, int h, int mx, int my) {
		Item it = e.item;
		int x1 = cx + 2 + (e.child ? 12 : 0), x2 = cx + cw - 6, y2 = y + h - GAP;
		boolean hover = inside(mx, my, x1, y, x2, y2) && my >= cy && my < cy + ch;
		if (hover) hoverNow = it;
		roundRect(g, x1, y, x2, y2, hover ? ROW_HOVER : e.child ? CHILD_ROW : ROW);
		int ccy = y + ROW_H / 2;
		int right = x2 - 8;

		boolean canOpen = !searching() && children.containsKey(it) && ownerOn(it);
		boolean open = canOpen && EXPANDED.contains(key(it));
		int nameX = x1 + 8;
		if (canOpen) nameX += 9;
		int nameW = Math.max(30, right - controlWidth(it) - 8 - nameX);
		g.text(font, font.plainSubstrByWidth(it.name(), nameW), nameX, ccy - 4, e.child ? 0xFFC8C8D2 : TEXT, false);

		if (it.action != null) {
			int bx1 = right - 56;
			button(g, bx1, ccy - 7, right, ccy + 7, it.action.label.get(), mx, my);
			addHot(bx1, ccy - 7, right, ccy + 7, true, b -> it.action.run.accept(this));
			drawArrow(g, it, canOpen, open, x1, y, y2, mx, my);
			return;
		}
		Field f = it.field;
		Opt o = it.opt;
		if (f.getType() == boolean.class) {
			addHot(x1, y, x2, y2, true, b -> set(f, !getBool(f)));
			boolean v = getBool(f);
			int sx2 = right, sx1 = right - 26;
			roundRect(g, sx1, ccy - 6, sx2, ccy + 6, v ? ON : OFF);
			int kx = v ? sx2 - 11 : sx1 + 1;
			roundRect(g, kx, ccy - 5, kx + 10, ccy + 5, WHITE);
			int left = sx1 - 6;
			Field sel = o.inline().isEmpty() ? null : field(o.inline());
			if (sel != null) {
				drawSelector(g, sel, left - INLINE_W, left, ccy, mx, my);
				left -= INLINE_W + 4;
			}
			Runnable test = TESTS.get(f.getName());
			if (test != null) {
				button(g, left - TEST_W, ccy - 7, left, ccy + 7, "Test", mx, my);
				addHot(left - TEST_W, ccy - 7, left, ccy + 7, true, b -> test.run());
			}
		} else if (it.isList()) {
			drawList(g, it, y + 15, mx, my);
		} else if (o.color()) {
			int v = getInt(f);
			int sw1 = right - 14;
			g.fill(sw1 - 1, ccy - 8, right + 1, ccy + 8, BORDER);
			g.fill(sw1, ccy - 7, right, ccy + 7, 0xFF000000 | v);
			int anchorY = ccy + 8;
			addHot(sw1 - 1, ccy - 8, right + 1, ccy + 8, true, b ->
					picker = new ColorPicker(getInt(f), right, anchorY, width, height, c -> set(f, c)));
			TextField t = colorField(f);
			if (t != focused) t.text = String.format(Locale.ROOT, "%08X", v);
			t.setBounds(sw1 - 6 - 74, ccy - 7, 74, 14);
			t.render(g, mx, my, t == focused);
			addHot(t.x, t.y, t.x + t.w, t.y + t.h, true, b -> focus(t));
		} else if (o.options().length > 0) {
			drawSelector(g, f, right - CONTROL_W, right, ccy, mx, my);
		} else {
			int v = getInt(f);
			int trackW = 76, trackX = right - trackW;
			double frac = o.max() == o.min() ? 0 : (v - o.min()) / (double) (o.max() - o.min());
			int fillX = trackX + (int) Math.round(frac * trackW);
			g.fill(trackX, ccy - 1, right, ccy + 2, OFF);
			g.fill(trackX, ccy - 1, fillX, ccy + 2, ACCENT);
			boolean active = dragging != null && dragging.field == f;
			boolean sh = active || inside(mx, my, trackX - 3, ccy - 7, right + 3, ccy + 7);
			roundRect(g, fillX - 2, ccy - 5, fillX + 3, ccy + 6, sh ? WHITE : 0xFFD0D0D8);
			String number = sliderText(o, v);
			String value = number + o.suffix();
			TextField t = sliderField(f, o);
			int valueX;
			if (t == focused) {
				int fw = Math.max(34, font.width(t.text) + 12);
				t.setBounds(trackX - 8 - fw, ccy - 7, fw, 14);
				t.render(g, mx, my, true);
				valueX = t.x;
			} else {
				valueX = trackX - 8 - font.width(value);
				boolean vh = inside(mx, my, valueX - 2, ccy - 7, trackX - 4, ccy + 7);
				g.text(font, value, valueX, ccy - 4, active || vh ? ACCENT_TEXT : TEXT, false);
				if (vh) g.fill(valueX, ccy + 5, valueX + font.width(number), ccy + 6, ACCENT_TEXT); // looks clickable
			}
			addHot(valueX - 2, ccy - 7, trackX - 4, ccy + 7, true, b -> {
				t.set(sliderText(o, getInt(f)));
				focus(t);
			});
			addHot(trackX - 3, ccy - 7, right + 3, ccy + 7, true, b -> {
				dragging = new SliderDrag(f, o, trackX, trackW);
				applySlider(lastClickX);
			});
			sliders.add(new SliderArea(f, o, valueX - 2, ccy - 8, right + 3, ccy + 8));
		}
		drawArrow(g, it, canOpen, open, x1, y, y2, mx, my);
	}

	/**
	 * Draws the fold-out arrow of a row that has extra options, and makes it clickable.
	 *
	 * @param g       graphics
	 * @param it      the row's item
	 * @param canOpen whether the row shows an arrow
	 * @param open    whether its extra options are showing
	 * @param x1      row left
	 * @param y       row top
	 * @param y2      row bottom
	 * @param mx      mouse x
	 * @param my      mouse y
	 */
	private void drawArrow(GuiGraphicsExtractor g, Item it, boolean canOpen, boolean open, int x1, int y, int y2, int mx, int my) {
		if (!canOpen) return;
		boolean h = inside(mx, my, x1, y, x1 + 16, y2);
		g.text(font, open ? "▾" : "▸", x1 + 6, y + ROW_H / 2 - 4, h ? WHITE : ACCENT_TEXT, false);
		addHot(x1, y, x1 + 16, y2, true, b -> {
			if (!EXPANDED.remove(key(it))) EXPANDED.add(key(it));
		});
	}

	/**
	 * Draws a ‹ value › selector for an int setting with options; left click goes forward, right
	 * click back.
	 *
	 * @param g   graphics
	 * @param f   the int field (its {@link Opt#options()} are the choices)
	 * @param bx1 left
	 * @param bx2 right
	 * @param ccy vertical center
	 * @param mx  mouse x
	 * @param my  mouse y
	 */
	private void drawSelector(GuiGraphicsExtractor g, Field f, int bx1, int bx2, int ccy, int mx, int my) {
		String[] labels = f.getAnnotation(Opt.class).options();
		int v = Math.max(0, Math.min(labels.length - 1, getInt(f)));
		boolean bh = inside(mx, my, bx1, ccy - 7, bx2, ccy + 7);
		roundRect(g, bx1, ccy - 7, bx2, ccy + 7, bh ? BUTTON_HOVER : BUTTON);
		g.text(font, "‹", bx1 + 5, ccy - 4, DIM, false);
		g.text(font, "›", bx2 - 9, ccy - 4, DIM, false);
		String label = font.plainSubstrByWidth(labels[v], bx2 - bx1 - 24);
		g.centeredText(font, label, (bx1 + bx2) / 2, ccy - 4, TEXT);
		addHot(bx1, ccy - 7, bx2, ccy + 7, true, b -> {
			int n = labels.length;
			set(f, ((getInt(f) + (b == InputConstants.MOUSE_BUTTON_RIGHT ? -1 : 1)) % n + n) % n);
		});
	}

	/**
	 * Draws a row of toggle chips (small switches that wrap onto more lines). When there are extra
	 * chips, a "more" chip follows the main ones and opens or closes them; it also says how many of
	 * the hidden ones are on.
	 *
	 * @param g  graphics
	 * @param e  the chip row
	 * @param y  top
	 * @param mx mouse x
	 * @param my mouse y
	 */
	private void drawChips(GuiGraphicsExtractor g, Entry e, int y, int mx, int my) {
		List<String> labels = chipLabels(e);
		List<int[]> pos = toggleLayout(labels, cx + 2, y, cw - 8);
		List<Item> shown = shownChips(e);
		for (int i = 0; i < labels.size(); i++) {
			int[] p = pos.get(i);
			boolean h = inside(mx, my, p[0], p[1], p[0] + p[2], p[1] + CHIP_H) && my >= cy && my < cy + ch;
			if (i == e.chips.size() && !e.extras.isEmpty()) { // the "more" chip
				roundRect(g, p[0], p[1], p[0] + p[2], p[1] + CHIP_H, h ? BUTTON_HOVER : BUTTON);
				g.text(font, labels.get(i), p[0] + 5, p[1] + 3, ACCENT_TEXT, false);
				addHot(p[0], p[1], p[0] + p[2], p[1] + CHIP_H, true, b -> {
					String k = "chips:" + e.key;
					if (!EXPANDED.remove(k)) EXPANDED.add(k);
				});
				continue;
			}
			Item it = shown.get(i < e.chips.size() ? i : i - 1);
			boolean on = getBool(it.field);
			if (h) hoverNow = it;
			roundRect(g, p[0], p[1], p[0] + p[2], p[1] + CHIP_H, on ? (h ? Palette.DARK : CHIP_ON) : (h ? ROW_HOVER : ROW));
			g.text(font, labels.get(i), p[0] + 5, p[1] + 3, on ? Settings.VALUE : DIM, false);
			addHot(p[0], p[1], p[0] + p[2], p[1] + CHIP_H, true, b -> set(it.field, !getBool(it.field)));
		}
	}

	/**
	 * @param e a chip row
	 * @return the main chips, followed by the extra chips while they are opened
	 */
	private static List<Item> shownChips(Entry e) {
		List<Item> out = new ArrayList<>(e.chips);
		if (EXPANDED.contains("chips:" + e.key)) out.addAll(e.extras);
		return out;
	}

	/**
	 * Labels of a chip row in drawing order: the main chips, the "more" chip (when there are extras)
	 * and the extra chips while opened.
	 *
	 * @param e a chip row
	 * @return the labels
	 */
	private List<String> chipLabels(Entry e) {
		List<String> out = new ArrayList<>();
		for (Item it : e.chips) out.add(it.name());
		if (e.extras.isEmpty()) return out;
		boolean open = EXPANDED.contains("chips:" + e.key);
		int on = 0;
		for (Item it : e.extras) if (getBool(it.field)) on++;
		out.add(open ? "▾ Fewer" : "▸ " + e.extras.size() + " more" + (on > 0 ? " (" + on + " on)" : ""));
		if (open) for (Item it : e.extras) out.add(it.name());
		return out;
	}

	/**
	 * Positions chips left to right, wrapping into new lines.
	 *
	 * @param labels the chip labels
	 * @param startX left edge
	 * @param startY top edge
	 * @param maxW   available width
	 * @return one {x, y, width} per chip
	 */
	private List<int[]> toggleLayout(List<String> labels, int startX, int startY, int maxW) {
		List<int[]> out = new ArrayList<>();
		int x = startX, y = startY;
		for (String label : labels) {
			int w = Math.min(maxW, font.width(label) + 10);
			if (x + w > startX + maxW && x > startX) {
				x = startX;
				y += CHIP_LINE;
			}
			out.add(new int[]{x, y, w});
			x += w + 4;
		}
		return out;
	}

	/**
	 * Draws a description box next to the mouse.
	 *
	 * @param g    graphics
	 * @param text the description (nothing is drawn when empty)
	 * @param mx   mouse x
	 * @param my   mouse y
	 */
	private void drawTip(GuiGraphicsExtractor g, String text, int mx, int my) {
		if (text == null || text.isEmpty()) return;
		List<FormattedCharSequence> lines = font.split(FormattedText.of(text), 200);
		int w = 0;
		for (FormattedCharSequence l : lines) w = Math.max(w, font.width(l));
		int h = lines.size() * 10 + 6;
		int x = Math.min(mx + 10, width - w - 10), y = my + 12;
		if (y + h > height - 4) y = my - h - 4;
		g.fill(x - 1, y - 1, x + w + 9, y + h + 1, ACCENT);
		g.fill(x, y, x + w + 8, y + h, 0xF0101016);
		for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), x + 4, y + 4 + i * 10, TEXT, false);
	}

	/**
	 * @param it a row
	 * @return width of its control (and inline selector / Test button), for trimming the name
	 */
	private int controlWidth(Item it) {
		if (it.action != null) return 56;
		Field f = it.field;
		Opt o = it.opt;
		if (f.getType() == boolean.class) {
			int w = 26;
			if (!o.inline().isEmpty()) w += 6 + INLINE_W;
			if (TESTS.containsKey(f.getName())) w += 6 + TEST_W;
			return w;
		}
		if (it.isList()) return 0;
		if (o.color()) return 100;
		if (o.options().length > 0) return CONTROL_W;
		return 130;
	}

	/**
	 * Draws a string-list editor: removable chips, a text field and Add / Add held buttons.
	 *
	 * @param g       graphics
	 * @param it      the list item
	 * @param textEnd y where the name and description end
	 * @param mx      mouse x
	 * @param my      mouse y
	 */
	private void drawList(GuiGraphicsExtractor g, Item it, int textEnd, int mx, int my) {
		Field f = it.field;
		List<String> items = getList(f);
		int startX = cx + 10, maxW = listWidth();
		int chipsY = textEnd + 5;
		if (items.isEmpty()) {
			g.text(font, "No items yet", startX, chipsY + 2, 0xFF5A5A66, false);
		}
		List<int[]> chips = chipLayout(items, startX, chipsY, maxW);
		for (int i = 0; i < chips.size(); i++) {
			int[] c = chips.get(i);
			String id = items.get(i);
			roundRect(g, c[0], c[1], c[0] + c[2], c[1] + 12, BUTTON);
			g.text(font, id, c[0] + 4, c[1] + 2, TEXT, false);
			int xx = c[0] + c[2] - 10;
			boolean xh = inside(mx, my, xx - 2, c[1], c[0] + c[2], c[1] + 12);
			g.text(font, "×", xx, c[1] + 2, xh ? DANGER : DIM, false);
			addHot(xx - 2, c[1], c[0] + c[2], c[1] + 12, true, b -> {
				getList(f).removeIf(s -> s.equals(id));
				Settings.save();
			});
		}
		int inputY = chipsY + chipsHeight(items) + 5;
		int heldW = 58, addW = 36;
		int fieldW = maxW - heldW - addW - 8;
		TextField t = listField(f);
		t.setBounds(startX, inputY, fieldW, 14);
		t.render(g, mx, my, t == focused);
		addHot(t.x, t.y, t.x + t.w, t.y + t.h, true, b -> focus(t));
		int ax = startX + fieldW + 4;
		button(g, ax, inputY, ax + addW, inputY + 14, "Add", mx, my);
		addHot(ax, inputY, ax + addW, inputY + 14, true, b -> addToList(f, t.text));
		int hx = ax + addW + 4;
		button(g, hx, inputY, hx + heldW, inputY + 14, "Add held", mx, my);
		addHot(hx, inputY, hx + heldW, inputY + 14, true, b -> addToList(f, heldItemId()));
	}

	/**
	 * Draws a small button.
	 *
	 * @param g     graphics
	 * @param x1    left
	 * @param y1    top
	 * @param x2    right
	 * @param y2    bottom
	 * @param label text
	 * @param mx    mouse x
	 * @param my    mouse y
	 */
	private void button(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, String label, int mx, int my) {
		boolean h = inside(mx, my, x1, y1, x2, y2) && my >= cy && my < cy + ch;
		roundRect(g, x1, y1, x2, y2, h ? BUTTON_HOVER : BUTTON);
		g.centeredText(font, label, (x1 + x2) / 2, y1 + (y2 - y1 - 8) / 2, h ? WHITE : TEXT);
	}

	/**
	 * Fills a rectangle with its four corner pixels cut off, so it looks slightly rounded.
	 *
	 * @param g     graphics
	 * @param x1    left
	 * @param y1    top
	 * @param x2    right
	 * @param y2    bottom
	 * @param color ARGB color
	 */
	private static void roundRect(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int color) {
		if (x2 - x1 < 3 || y2 - y1 < 3) {
			g.fill(x1, y1, x2, y2, color);
			return;
		}
		g.fill(x1 + 1, y1, x2 - 1, y2, color);
		g.fill(x1, y1 + 1, x1 + 1, y2 - 1, color);
		g.fill(x2 - 1, y1 + 1, x2, y2 - 1, color);
	}

	// ------------------------------------------------------------------ layout

	/** @return true while the search box has text */
	private boolean searching() {
		return !search.text.isBlank();
	}

	/**
	 * @param it a row
	 * @return the key its fold-out state is kept under
	 */
	private static String key(Item it) {
		return it.field != null ? it.field.getName() : it.action.name();
	}

	/**
	 * @param it a row with extra options
	 * @return false if it is a switch that is off (its extra options then do nothing and stay hidden)
	 */
	private static boolean ownerOn(Item it) {
		return it.field == null || it.field.getType() != boolean.class || getBool(it.field);
	}

	/**
	 * @param it a row
	 * @return false if its {@link Opt#parent()} switch is off
	 */
	private static boolean parentOn(Item it) {
		if (it.opt == null || it.opt.parent().isEmpty()) return true;
		Field p = field(it.opt.parent());
		return p == null || getBool(p);
	}

	/**
	 * Looks up a settings field by name.
	 *
	 * @param name field name
	 * @return the field, or null if there is none
	 */
	private static Field field(String name) {
		try {
			return Settings.class.getField(name);
		} catch (NoSuchFieldException e) {
			return null;
		}
	}

	/**
	 * The lines to show: the selected category's groups, or every match when searching.
	 *
	 * @return headers, chip rows and item rows in display order
	 */
	private List<Entry> entries() {
		List<Entry> out = new ArrayList<>();
		String q = search.text.trim().toLowerCase(Locale.ROOT);
		if (q.isEmpty()) {
			if (categories.isEmpty()) return out;
			String cat = categories.get(selected);
			for (var group : tree.get(cat).entrySet()) {
				String key = cat + "/" + group.getKey();
				int start = out.size();
				out.add(Entry.header(group.getKey(), key));
				if (COLLAPSED.contains(key)) continue;
				List<Item> chips = null;
				for (Item it : group.getValue()) {
					if (!parentOn(it)) continue;
					if (it.opt != null && it.opt.chip()) {
						if (chips == null) {
							chips = new ArrayList<>();
							out.add(new Entry(null, key, null, chips, new ArrayList<>(), false));
						}
						if (it.opt.more()) out.getLast().extras().add(it);
						else chips.add(it);
						continue;
					}
					if (it.opt != null && it.opt.more()) continue; // shown under its owner
					chips = null;
					out.add(Entry.row(it, false));
					if (EXPANDED.contains(key(it)) && ownerOn(it)) {
						for (Item c : children.getOrDefault(it, List.of())) if (parentOn(c)) out.add(Entry.row(c, true));
					}
				}
				if (out.size() == start + 1) out.remove(start); // every option hidden: drop the header too
			}
			return out;
		}
		for (var cat : tree.entrySet()) {
			for (var group : cat.getValue().entrySet()) {
				List<Item> hits = new ArrayList<>();
				for (Item it : group.getValue()) {
					String hay = (it.name() + " " + it.desc() + " " + cat.getKey() + " " + group.getKey()).toLowerCase(Locale.ROOT);
					if (hay.contains(q)) hits.add(it);
				}
				if (hits.isEmpty()) continue;
				out.add(Entry.header(cat.getKey() + " › " + group.getKey(), null));
				for (Item it : hits) out.add(Entry.row(it, false));
			}
		}
		return out;
	}

	/**
	 * @param e a header, chip row or item row
	 * @return its height in pixels, including the gap below
	 */
	private int height(Entry e) {
		if (e.header != null) return GROUP_H;
		if (e.chips != null) {
			List<int[]> pos = toggleLayout(chipLabels(e), 0, 0, cw - 8);
			return pos.get(pos.size() - 1)[1] + CHIP_H + GAP + 1;
		}
		Item it = e.item;
		if (it.isList()) return 15 + 5 + chipsHeight(getList(it.field)) + 5 + 14 + 7 + GAP;
		return ROW_H + GAP;
	}

	/** @return width available for list chips and the list input row */
	private int listWidth() {
		return cw - 6 - 20;
	}

	/**
	 * Positions list chips left to right, wrapping into new lines.
	 *
	 * @param items  the strings
	 * @param startX left edge
	 * @param startY top edge
	 * @param maxW   available width
	 * @return one {x, y, width} per item
	 */
	private List<int[]> chipLayout(List<String> items, int startX, int startY, int maxW) {
		List<int[]> out = new ArrayList<>();
		int x = startX, y = startY;
		for (String s : items) {
			int w = Math.min(maxW, font.width(s) + 18);
			if (x + w > startX + maxW && x > startX) {
				x = startX;
				y += 15;
			}
			out.add(new int[]{x, y, w});
			x += w + 4;
		}
		return out;
	}

	/**
	 * @param items list contents
	 * @return height of the chip area (one line when empty)
	 */
	private int chipsHeight(List<String> items) {
		if (items.isEmpty()) return 12;
		List<int[]> chips = chipLayout(items, 0, 0, listWidth());
		return chips.get(chips.size() - 1)[1] + 12;
	}

	/**
	 * Records a clickable area for this frame.
	 *
	 * @param x1    left
	 * @param y1    top
	 * @param x2    right
	 * @param y2    bottom
	 * @param clip  true to clip it to the scrolling content area
	 * @param click action, gets the mouse button
	 */
	private void addHot(int x1, int y1, int x2, int y2, boolean clip, IntConsumer click) {
		if (clip) {
			y1 = Math.max(y1, cy);
			y2 = Math.min(y2, cy + ch);
			if (y2 <= y1) return;
		}
		hotspots.add(new Hotspot(x1, y1, x2, y2, click));
	}

	// ------------------------------------------------------------------ input

	/**
	 * Turns on typed characters while this screen is open. Minecraft 26.3 only sends them after a text
	 * field asks for them, and the fields here are drawn by this screen instead of being widgets.
	 */
	@Override
	protected void init() {
		super.init();
		Minecraft.getInstance().textInputManager().startTextInput(this);
	}

	/**
	 * Tells Minecraft that keys are for typing here, so its Friends hotkey doesn't fire in the search box.
	 *
	 * @return always true, since typing anywhere starts a search
	 */
	@Override
	public boolean isInputCaptured() {
		return true;
	}

	/** Turns typed characters off again when the screen closes or another one opens. */
	@Override
	public void removed() {
		Minecraft.getInstance().textInputManager().stopTextInput(this);
		super.removed();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double x = event.x(), y = event.y();
		lastClickX = x;
		// While the color picker is open, clicks go to it; clicking elsewhere closes it.
		if (picker != null) {
			if (picker.contains(x, y)) picker.click(x, y);
			else picker = null;
			return true;
		}
		// Any click takes the focus away (committing the field); clicking a field focuses it again.
		focus(null);
		for (int i = hotspots.size() - 1; i >= 0; i--) {
			Hotspot h = hotspots.get(i);
			if (h.contains(x, y)) {
				h.click.accept(event.button());
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (picker != null && picker.dragging()) {
			picker.release();
			return true;
		}
		if (dragging != null) {
			dragging = null;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (picker != null && picker.dragging()) {
			picker.drag(event.x(), event.y());
			return true;
		}
		if (dragging != null) {
			applySlider(event.x());
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		picker = null; // the swatch it belongs to moves away
		// Over a slider: change its value by one step instead of scrolling the list.
		if (vertical != 0 && x >= cx && x < cx + cw && y >= cy && y < cy + ch) {
			for (SliderArea a : sliders) {
				if (x >= a.x1() && x < a.x2() && y >= a.y1() && y < a.y2()) {
					int v = getInt(a.field()) + (vertical > 0 ? 1 : -1);
					set(a.field(), Math.max(a.opt().min(), Math.min(a.opt().max(), v)));
					TextField t = sliderFields.get(a.field());
					if (t != null && t == focused) t.set(sliderText(a.opt(), getInt(a.field())));
					return true;
				}
			}
		}
		if (x < px + SIDEBAR_W) sideScroll -= vertical * 18;
		else scroll -= vertical * 30;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (picker != null && key == KEY_ESCAPE) {
			picker = null;
			return true;
		}
		if (focused != null) {
			if (key == KEY_ESCAPE) {
				focus(null);
				return true;
			}
			focused.key(event);
			return true;
		}
		if (key == KEY_F && event.hasControlDown()) {
			focus(search);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (focused != null) {
			focused.type(event);
			return true;
		}
		// Typing anywhere starts a search.
		if (event.isAllowedChatCharacter() && !event.codepointAsString().isBlank()) {
			focus(search);
			search.type(event);
			return true;
		}
		return super.charTyped(event);
	}

	/**
	 * Moves keyboard focus to a text field (or nowhere), committing the field that loses it.
	 *
	 * @param t the field to focus, or null
	 */
	private void focus(TextField t) {
		if (focused == t) return;
		TextField old = focused;
		focused = t;
		if (old != null && old.onBlur != null) old.onBlur.run();
	}

	/**
	 * Sets the dragged slider from a mouse x position.
	 *
	 * @param mouseX mouse x in GUI pixels
	 */
	private void applySlider(double mouseX) {
		if (dragging == null) return;
		Opt o = dragging.opt;
		double frac = clamp((mouseX - dragging.trackX) / dragging.trackW, 0, 1);
		set(dragging.field, (int) Math.round(o.min() + frac * (o.max() - o.min())));
	}

	/** Saves the settings and returns to the previous screen. */
	@Override
	public void onClose() {
		focus(null);
		Settings.save();
		Minecraft.getInstance().gui.setScreen(parent);
	}

	// ------------------------------------------------------------------ fields

	/**
	 * Returns (creating once) the hex text field of a color setting. Enter or clicking away applies
	 * it; 6 digits (RRGGBB) get full opacity, 8 digits are AARRGGBB.
	 *
	 * @param f the color field
	 * @return the text field
	 */
	private TextField colorField(Field f) {
		return colorFields.computeIfAbsent(f, k -> {
			TextField t = new TextField(9, "");
			t.allowed = "0123456789abcdefABCDEF#";
			Runnable commit = () -> {
				String s = t.text.trim().replace("#", "");
				if (s.length() == 6) s = "FF" + s;
				if (s.length() == 8) {
					try {
						set(f, (int) Long.parseLong(s, 16));
					} catch (NumberFormatException ignored) {
						// keep the old color
					}
				}
			};
			t.onBlur = commit;
			t.onEnter = () -> focus(null);
			return t;
		});
	}

	/**
	 * Formats a slider value as typed in its input box (no suffix).
	 *
	 * @param o the setting's annotation
	 * @param v stored value (tenths settings store 10x the shown value)
	 * @return e.g. "12" or "1.5"
	 */
	private static String sliderText(Opt o, int v) {
		return o.tenths() ? TextUtil.fixed(v / 10.0, 1) : String.valueOf(v);
	}

	/**
	 * Returns (creating once) the input box of a slider setting, opened by clicking its number.
	 * Enter or clicking away applies it, kept inside the slider's range; anything that isn't a number
	 * keeps the old value.
	 *
	 * @param f the slider field
	 * @param o its annotation (range, tenths)
	 * @return the text field
	 */
	private TextField sliderField(Field f, Opt o) {
		return sliderFields.computeIfAbsent(f, k -> {
			TextField t = new TextField(8, "");
			t.allowed = o.tenths() ? "0123456789.,-" : "0123456789-";
			t.onBlur = () -> {
				try {
					double d = Double.parseDouble(t.text.trim().replace(',', '.'));
					int v = (int) Math.round(o.tenths() ? d * 10 : d);
					set(f, Math.max(o.min(), Math.min(o.max(), v)));
				} catch (NumberFormatException ignored) {
					// keep the old value
				}
			};
			t.onEnter = () -> focus(null);
			return t;
		});
	}

	/**
	 * Returns (creating once) the input field of a list setting; Enter adds its text.
	 *
	 * @param f the list field
	 * @return the text field
	 */
	private TextField listField(Field f) {
		return listFields.computeIfAbsent(f, k -> {
			TextField t = new TextField(64, "Item ID, e.g. TERMINATOR");
			t.onEnter = () -> addToList(f, t.text);
			return t;
		});
	}

	/**
	 * Adds an entry to a list setting (ignoring blanks and case-insensitive duplicates) and clears
	 * the input field.
	 *
	 * @param f     the list field
	 * @param value the entry, may be null
	 */
	private void addToList(Field f, String value) {
		if (value == null) return;
		String v = value.trim();
		if (v.isEmpty()) return;
		List<String> list = getList(f);
		for (String s : list) if (s.equalsIgnoreCase(v)) return;
		list.add(v);
		listField(f).set("");
		Settings.save();
	}

	/**
	 * @return the held item's SkyBlock ID, else its Minecraft ID, else null
	 */
	private static String heldItemId() {
		var player = Minecraft.getInstance().player;
		if (player == null) return null;
		var stack = player.getMainHandItem();
		String id = PrefireRenderer.skyblockId(stack);
		return id != null ? id : PrefireRenderer.minecraftId(stack);
	}

	/**
	 * @param f a boolean settings field
	 * @return its value
	 */
	private static boolean getBool(Field f) {
		try {
			return f.getBoolean(Settings.INSTANCE);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	private static int getInt(Field f) {
		try {
			return f.getInt(Settings.INSTANCE);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Returns a list setting, replacing a missing (null) list with an empty one.
	 *
	 * @param f the list field
	 * @return the live list
	 */
	@SuppressWarnings("unchecked")
	private static List<String> getList(Field f) {
		try {
			Object v = f.get(Settings.INSTANCE);
			if (v == null) {
				v = new ArrayList<String>();
				f.set(Settings.INSTANCE, v);
			}
			return (List<String>) v;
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

	private static boolean inside(double mx, double my, int x1, int y1, int x2, int y2) {
		return mx >= x1 && mx < x2 && my >= y1 && my < y2;
	}

	private static double clamp(double v, double lo, double hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	// ------------------------------------------------------------------ text field

	/**
	 * A minimal single-line text input: typing, Backspace (Ctrl+Backspace clears), Ctrl+V paste and
	 * Enter. The text is shown from the end when it is too long.
	 */
	private final class TextField {
		private final int maxLength;
		private final String placeholder;
		/** Allowed characters, or null for any chat character. */
		private String allowed;
		/** Called on Enter. */
		private Runnable onEnter;
		/** Called when the field loses focus. */
		private Runnable onBlur;
		/** Called whenever the text changes. */
		private Runnable onChange;
		private String text = "";
		private int x, y, w, h;

		/**
		 * @param maxLength   maximum number of characters
		 * @param placeholder grey hint shown while empty
		 */
		private TextField(int maxLength, String placeholder) {
			this.maxLength = maxLength;
			this.placeholder = placeholder;
		}

		/**
		 * Sets where the field is drawn (and clicked).
		 *
		 * @param x left
		 * @param y top
		 * @param w width
		 * @param h height
		 */
		private void setBounds(int x, int y, int w, int h) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
		}

		/**
		 * Replaces the text.
		 *
		 * @param s new text
		 */
		private void set(String s) {
			if (s.equals(text)) return;
			text = s;
			if (onChange != null) onChange.run();
		}

		/**
		 * Draws the field.
		 *
		 * @param g       graphics
		 * @param mx      mouse x
		 * @param my      mouse y
		 * @param focus   whether it has keyboard focus
		 */
		private void render(GuiGraphicsExtractor g, int mx, int my, boolean focus) {
			boolean hover = inside(mx, my, x, y, x + w, y + h);
			roundRect(g, x, y, x + w, y + h, focus ? ACCENT : hover ? 0xFF44445A : BORDER);
			g.fill(x + 1, y + 1, x + w - 1, y + h - 1, FIELD);
			int ty = y + (h - 8) / 2;
			if (text.isEmpty() && !focus) {
				g.text(font, font.plainSubstrByWidth(placeholder, w - 8), x + 4, ty, 0xFF5A5A66, false);
				return;
			}
			String shown = font.plainSubstrByWidth(text, w - 10, true);
			g.text(font, shown, x + 4, ty, TEXT, false);
			if (focus && (System.currentTimeMillis() / 500) % 2 == 0) {
				int caret = x + 4 + font.width(shown);
				g.fill(caret, ty - 1, caret + 1, ty + 9, ACCENT_TEXT);
			}
		}

		/**
		 * Inserts a typed character if allowed.
		 *
		 * @param e the character event
		 */
		private void type(CharacterEvent e) {
			if (!e.isAllowedChatCharacter()) return;
			insert(e.codepointAsString());
		}

		/**
		 * Appends text, keeping only allowed characters and the length limit.
		 *
		 * @param s text to add
		 */
		private void insert(String s) {
			StringBuilder sb = new StringBuilder(text);
			for (char c : s.toCharArray()) {
				if (sb.length() >= maxLength) break;
				if (c < ' ' || c == 127) continue;
				if (allowed != null && allowed.indexOf(c) < 0) continue;
				sb.append(c);
			}
			set(sb.toString());
		}

		/**
		 * Handles editing keys.
		 *
		 * @param e the key event
		 */
		private void key(KeyEvent e) {
			int k = e.key();
			if (k == KEY_BACKSPACE) {
				if (e.hasControlDown()) set("");
				else if (!text.isEmpty()) set(text.substring(0, text.offsetByCodePoints(text.length(), -1)));
			} else if (k == KEY_ENTER || k == KEY_KP_ENTER) {
				if (onEnter != null) onEnter.run();
			} else if (k == KEY_V && e.hasControlDown()) {
				String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
				if (clip != null) insert(clip.replace('\n', ' ').replace('\r', ' '));
			}
		}
	}
}
