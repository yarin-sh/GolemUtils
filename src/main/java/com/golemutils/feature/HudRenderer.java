package com.golemutils.feature;

import com.golemutils.config.Settings;
import com.golemutils.data.GolemData;
import com.golemutils.util.Chat;
import com.golemutils.util.TextUtil;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the on-screen texts (location, stage, countdowns, loot tracker) and the Golem boss bar.
 */
public final class HudRenderer {
	private HudRenderer() {}

	private static final int BLACK = 0xFF000000;
	private static final int GRAY = 0xFFAAAAAA;
	private static final int GOLD = 0xFFFFAA00;

	/** A loot tracker line that draws a thin divider between groups of rows. */
	public static final String DIVIDER = "\u0001";

	/** Color codes removed from the shadow copy of a text (formatting codes such as bold stay). */
	private static final java.util.regex.Pattern SHADOW_COLORS = java.util.regex.Pattern.compile("§[0-9a-fA-F]");

	/** Starts a line that is always centered in its block (the Golem Stats title). */
	public static final String CENTER = "\u0002";

	/** Inside a table value: switches back to the Value color (or the base color) after dimmed text. */
	public static final String VALUE_COLOR = "\u0003";

	/** Dim color for drop rates and "last ... ago" lines. */
	private static final String DIM = "&#8c7aa3";

	/** Gap in font pixels between the label and value columns of a table. */
	private static final int COLUMN_GAP = 10;

	/** Height in font pixels of a divider row. */
	private static final int DIVIDER_HEIGHT = 5;

	/** Cached loot tracker text, refreshed 5 times per second. */
	private static List<String> lootTrackerText = List.of("&lGolem Stats", "Loading...");

	/**
	 * HUD callback registered with Fabric's HudElementRegistry.
	 *
	 * @param g     the GUI draw context
	 * @param delta frame timing (unused)
	 */
	public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden()) return;
		placeCrosshairTexts();
		renderBossbar(g, mc);
		renderTexts(g, mc);
		PrefireRenderer.renderHud(g, mc);
	}

	/**
	 * Whether the HUD texts are being edited (it is then always drawn / updated).
	 *
	 * @param element element id
	 * @return true if the Edit HUD screen is open
	 */
	private static boolean moving(String element) {
		return Minecraft.getInstance().gui.screen() instanceof HudEditScreen;
	}

	/** Reads a boolean setting. */
	@FunctionalInterface
	public interface BoolGet { boolean get(Settings s); }

	/** Writes a boolean setting. */
	@FunctionalInterface
	public interface BoolSet { void set(Settings s, boolean v); }

	/** Reads an int setting. */
	@FunctionalInterface
	public interface IntGet { int get(Settings s); }

	/** Writes an int setting. */
	@FunctionalInterface
	public interface IntSet { void set(Settings s, int v); }

	/**
	 * A movable HUD text and the settings that control it.
	 *
	 * @param id         element id (same ids as {@code /golemutils move})
	 * @param label      display name
	 * @param pos        returns the saved position (from {@link GolemData})
	 * @param visible    reads the "show" setting
	 * @param setVisible writes the "show" setting
	 * @param size       reads the text size (10 = normal)
	 * @param setSize    writes the text size
	 * @param align      reads the alignment (0 Left, 1 Right, 2 Center)
	 * @param setAlign   writes the alignment
	 * @param color      reads the text color (shared color already applied)
	 * @param shadow     whether it draws a shadow (its Own style, else the shared HUD style)
	 * @param background whether it draws a background box (Own style, else shared)
	 * @param border     whether it draws a border (Own style, else shared)
	 * @param live       true when the element would show right now (besides its "show" setting)
	 * @param text       the current text
	 * @param sample     example text for the editor when the element isn't live
	 */
	public record Element(String id, String label, java.util.function.Supplier<GolemData.Pos> pos,
			BoolGet visible, BoolSet setVisible, IntGet size, IntSet setSize, IntGet align, IntSet setAlign, IntGet color,
			BoolGet shadow, BoolGet background, BoolGet border, java.util.function.BooleanSupplier live, java.util.function.Supplier<String> text, String sample) {
		/** Smallest and largest text size (same range as the settings sliders). */
		public static final int MIN_SIZE = 3, MAX_SIZE = 50;

		/**
		 * @param preview true in the editor: use the sample text when the element isn't live
		 * @return the text to draw
		 */
		public String textFor(boolean preview) {
			return preview && !live.getAsBoolean() ? sample : text.get();
		}
	}

	/** All movable HUD texts, in drawing order. */
	public static final List<Element> ELEMENTS = List.of(
			new Element("location", "Location", () -> GolemData.INSTANCE.golemLocation,
					s -> s.glocation, (s, v) -> s.glocation = v, s -> s.locations, (s, v) -> s.locations = v,
					s -> s.locationa, (s, v) -> s.locationa = v, s -> color(s.colorforalltoggle, s.locationc), s -> s.locationownstyle ? s.locationshadow : s.hudshadow, s -> s.locationownstyle ? s.locationbg : s.hudbg, s -> s.locationownstyle ? s.locationborder : s.hudborder,
					() -> true, () -> "Loc: " + GolemTracker.loc, "Loc: Location"),
			new Element("stage", "Stage", () -> GolemData.INSTANCE.golemStage,
					s -> s.gstage, (s, v) -> s.gstage = v, s -> s.stages, (s, v) -> s.stages = v,
					s -> s.stagea, (s, v) -> s.stagea = v, s -> color(s.colorforalltoggle, s.stagec), s -> s.stageownstyle ? s.stageshadow : s.hudshadow, s -> s.stageownstyle ? s.stagebg : s.hudbg, s -> s.stageownstyle ? s.stageborder : s.hudborder,
					() -> true, () -> "Stage: " + GolemTracker.stageText(), "Stage: 4"),
			new Element("sinces4", "Since Stage 4", () -> GolemData.INSTANCE.golemSinceS4,
					s -> s.timesinces4, (s, v) -> s.timesinces4 = v, s -> s.timesinces4s, (s, v) -> s.timesinces4s = v,
					s -> s.timesinces4a, (s, v) -> s.timesinces4a = v, s -> color(s.colorforalltoggle, s.timesinces4c), s -> s.timesinces4ownstyle ? s.timesinces4shadow : s.hudshadow, s -> s.timesinces4ownstyle ? s.timesinces4bg : s.hudbg, s -> s.timesinces4ownstyle ? s.timesinces4border : s.hudborder,
					() -> GolemTracker.stage == 4, HudRenderer::sinceS4Text, "Since S4: 2m 30s"),
			new Element("golemcountdown", "Golem Countdown", () -> GolemData.INSTANCE.golemCountdown,
					s -> s.gcountdown, (s, v) -> s.gcountdown = v, s -> s.gcountdowns, (s, v) -> s.gcountdowns = v,
					s -> s.gcountdowna, (s, v) -> s.gcountdowna = v, s -> color(s.colorforalltoggle, s.gcountdownc), s -> s.gcountdownownstyle ? s.gcountdownshadow : s.hudshadow, s -> s.gcountdownownstyle ? s.gcountdownbg : s.hudbg, s -> s.gcountdownownstyle ? s.gcountdownborder : s.hudborder,
					() -> GolemTracker.gCountdownToggle && GolemTracker.stage == 5,
					() -> "Golem: " + countdown((GolemTracker.gCountdownStart - System.currentTimeMillis()) / 1000.0 + 20) + "s",
					"Golem: 12.5s"),
			new Element("golemloottracker", "Loot Tracker", () -> GolemData.INSTANCE.lootTracker,
					s -> s.gloottracker, (s, v) -> s.gloottracker = v, s -> s.gloottrackers, (s, v) -> s.gloottrackers = v,
					s -> s.gloottrackera, (s, v) -> s.gloottrackera = v, s -> color(s.gloottrackercall, s.gloottrackerc), s -> s.gloottrackerownstyle ? s.gloottrackershadow : s.hudshadow, s -> s.gloottrackerownstyle ? s.gloottrackerbg : s.hudbg, s -> s.gloottrackerownstyle ? s.gloottrackerborder : s.hudborder,
					() -> true, () -> String.join("\n", lootTrackerText), "&lGolem Stats"),
			new Element("dragoncountdown", "Dragon Countdown", () -> GolemData.INSTANCE.dragonCountdown,
					s -> s.dcountdown, (s, v) -> s.dcountdown = v, s -> s.dcountdowns, (s, v) -> s.dcountdowns = v,
					s -> s.dcountdowna, (s, v) -> s.dcountdowna = v, s -> color(s.dcountdowncall, s.dcountdownc), s -> s.dcountdownownstyle ? s.dcountdownshadow : s.hudshadow, s -> s.dcountdownownstyle ? s.dcountdownbg : s.hudbg, s -> s.dcountdownownstyle ? s.dcountdownborder : s.hudborder,
					() -> GolemTracker.dCountdownToggle,
					() -> "Dragon: " + countdown((GolemTracker.dCountdownStart - System.currentTimeMillis()) / 1000.0 + 9) + "s",
					"Dragon: 7.0s"),
			new Element("aimlock", "Aim Lock", () -> GolemData.INSTANCE.aimLock,
					s -> s.aimlockhud, (s, v) -> s.aimlockhud = v, s -> s.aimlocks, (s, v) -> s.aimlocks = v,
					s -> s.aimlocka, (s, v) -> s.aimlocka = v, s -> color(s.colorforalltoggle, s.aimlockc), s -> s.aimlockownstyle ? s.aimlockshadow : s.hudshadow, s -> s.aimlockownstyle ? s.aimlockbg : s.hudbg, s -> s.aimlockownstyle ? s.aimlockborder : s.hudborder,
					() -> Settings.INSTANCE.aimlock,
					() -> PrefireRenderer.isAimLocked() ? "&#ffaa00AIM LOCKED" : "Aim lock armed", "Aim lock armed"),
			new Element("aimhint", "Aim Hint", () -> GolemData.INSTANCE.aimHint,
					s -> s.aimhinthud, (s, v) -> s.aimhinthud = v, s -> s.aimhints, (s, v) -> s.aimhints = v,
					s -> s.aimhinta, (s, v) -> s.aimhinta = v, s -> color(s.colorforalltoggle, s.aimhintc), s -> s.aimhintownstyle ? s.aimhintshadow : s.hudshadow, s -> s.aimhintownstyle ? s.aimhintbg : s.hudbg, s -> s.aimhintownstyle ? s.aimhintborder : s.hudborder,
					() -> PrefireRenderer.aimHintText() != null,
					() -> { String t = PrefireRenderer.aimHintText(); return t == null ? "" : t; },
					"&#55ffffAim ↑1.2° →0.4°\nArrow flight 1.1s"));

	/**
	 * Finds a HUD element by id.
	 *
	 * @param id element id
	 * @return the element
	 */
	public static Element element(String id) {
		for (Element e : ELEMENTS) if (e.id().equals(id)) return e;
		throw new IllegalArgumentException(id);
	}

	/**
	 * Whether an element is drawn right now (on, and showing), outside the Edit HUD screen.
	 *
	 * @param e element
	 * @return true if it is on screen
	 */
	public static boolean showing(Element e) {
		Settings s = Settings.INSTANCE;
		return s.overall && GolemTracker.active() && e.visible().get(s) && e.live().getAsBoolean();
	}

	/**
	 * Height an element takes on screen right now.
	 *
	 * @param font font
	 * @param e    element
	 * @return height in GUI pixels
	 */
	public static float height(Font font, Element e) {
		Settings s = Settings.INSTANCE;
		float[] b = bounds(font, e.text().get(), e.pos().get(), e.align().get(s), e.size().get(s));
		return b[3] - b[1];
	}

	/**
	 * Puts the aim lock status and the aim hint under the crosshair (where they used to be fixed) the
	 * first time they are drawn, since the screen size isn't known before that. Does nothing to a text
	 * that already has a position.
	 */
	public static void placeCrosshairTexts() {
		var window = Minecraft.getInstance().getWindow();
		int x = window.getGuiScaledWidth() / 2, y = window.getGuiScaledHeight() / 2;
		place(GolemData.INSTANCE.aimLock, x, y + 12);
		place(GolemData.INSTANCE.aimHint, x, y + 22);
	}

	/**
	 * Sets a position if it hasn't been placed yet (negative x).
	 *
	 * @param p position
	 * @param x default x
	 * @param y default y
	 */
	private static void place(GolemData.Pos p, int x, int y) {
		if (p.x >= 0) return;
		p.x = x;
		p.y = y;
	}

	/**
	 * @return the "Since S4" timer text
	 */
	private static String sinceS4Text() {
		double diff = (System.currentTimeMillis() - GolemTracker.timeSinceS4Start) / 1000.0;
		return "Since S4: " + (long) Math.floor(diff / 60 % 60) + "m " + (long) Math.floor(diff % 60) + "s";
	}

	/** Draws the movable texts (the Edit HUD screen draws them itself while it is open). */
	private static void renderTexts(GuiGraphicsExtractor g, Minecraft mc) {
		if (mc.gui.screen() instanceof HudEditScreen) return;
		Settings s = Settings.INSTANCE;
		boolean on = s.overall && GolemTracker.active();
		for (Element e : ELEMENTS) {
			if (moving(e.id()) || (on && e.visible().get(s) && e.live().getAsBoolean())) {
				draw(g, mc.font, e, e.text().get());
			}
		}
	}

	/**
	 * One laid-out line of HUD text.
	 *
	 * @param label   the text, or the left column of a table row
	 * @param value   the right column of a table row (right-aligned), or null for a plain line
	 * @param divider true for a thin divider line (label and value are then null)
	 * @param center  true to center a plain line in its block whatever the alignment
	 * @param y       top of the row in font pixels
	 */
	private record Row(Component label, Component value, boolean divider, boolean center, int y) {}

	/**
	 * Laid-out HUD text in font pixels (before the size setting is applied).
	 *
	 * @param rows   the rows
	 * @param width  width of the widest row (a table counts as label column + gap + value column)
	 * @param height total height
	 */
	private record Layout(List<Row> rows, int width, int height) {}

	/**
	 * Lays out HUD text. A line containing a tab becomes a table row: the part before the tab in a
	 * left column, the part after it right-aligned in a right column. {@link #DIVIDER} lines become
	 * thin divider lines. Other lines are plain. With "Highlight values" on, values (the right column,
	 * or the part after the first ": " of a plain line) use the Value color; rarity colors are kept.
	 *
	 * @param font font
	 * @param text text with '&amp;' codes (also "&amp;#rrggbb" and "&amp;z") and '\n' line breaks
	 * @return the layout
	 */
	private static Layout layout(Font font, String text) {
		Settings s = Settings.INSTANCE;
		String value = s.hudvalues ? String.format("&#%06x", s.hudvaluec & 0xFFFFFF) : "";
		List<Row> rows = new ArrayList<>();
		int y = 0, plainW = 0, labelW = 0, valueW = 0;
		boolean table = false;
		for (String line : text.split("\n", -1)) {
			if (line.equals(DIVIDER)) {
				rows.add(new Row(null, null, true, false, y));
				y += DIVIDER_HEIGHT;
				continue;
			}
			int tab = line.indexOf('\t');
			if (tab >= 0) {
				String label = String.format("&#%06x", s.hudlabelc & 0xFFFFFF) + line.substring(0, tab);
				String v0 = line.substring(tab + 1).replace(VALUE_COLOR, value.isEmpty() ? "&r" : value);
				Component l = Chat.text(label);
				Component v = Chat.text(value + v0);
				labelW = Math.max(labelW, font.width(l));
				valueW = Math.max(valueW, font.width(v));
				table = true;
				rows.add(new Row(l, v, false, false, y));
			} else {
				boolean center = line.startsWith(CENTER);
				if (center) line = line.substring(CENTER.length());
				int colon = line.indexOf(": ");
				if (!value.isEmpty() && colon >= 0) line = line.substring(0, colon + 2) + value + line.substring(colon + 2);
				Component l = Chat.text(line);
				plainW = Math.max(plainW, font.width(l));
				rows.add(new Row(l, null, false, center, y));
			}
			y += font.lineHeight;
		}
		int width = Math.max(plainW, table ? labelW + COLUMN_GAP + valueW : 0);
		return new Layout(rows, width, y);
	}

	/**
	 * Left edge of a block of the given width, from the saved position and alignment.
	 *
	 * @param pos   saved position
	 * @param align 0 Left, 1 Right, 2 Center
	 * @param width scaled width
	 * @return left edge in GUI pixels
	 */
	private static float left(GolemData.Pos pos, int align, float width) {
		return switch (align) {
			case 1 -> pos.x - width;
			case 2 -> pos.x - width / 2f;
			default -> pos.x;
		};
	}

	/**
	 * Measures a HUD text as {@link #draw} would draw it (without its background box).
	 *
	 * @param font  font
	 * @param text  text with '&amp;' codes and '\n' line breaks
	 * @param pos   saved position
	 * @param align 0 Left, 1 Right, 2 Center
	 * @param size  size setting (10 = normal)
	 * @return {left, top, right, bottom} in GUI pixels
	 */
	public static float[] bounds(Font font, String text, GolemData.Pos pos, int align, int size) {
		float scale = size / 10f;
		Layout l = layout(font, text);
		float x = left(pos, align, l.width() * scale);
		return new float[]{x, pos.y, x + l.width() * scale, pos.y + l.height() * scale};
	}

	/**
	 * Draws a HUD element with its own position, size, alignment, color, shadow and background.
	 *
	 * @param g    draw context
	 * @param font font
	 * @param e    the element
	 * @param text the text to draw
	 */
	public static void draw(GuiGraphicsExtractor g, Font font, Element e, String text) {
		Settings s = Settings.INSTANCE;
		draw(g, font, text, e.pos().get(), e.align().get(s), e.size().get(s), e.color().get(s),
				e.shadow().get(s), e.background().get(s), e.border().get(s));
	}

	/**
	 * Draws (multi-line) text: position is unscaled, text is scaled, alignment is relative to x.
	 * Plain lines are aligned inside the block; table rows fill its width (see {@link #layout}).
	 *
	 * @param g          draw context
	 * @param font       font
	 * @param text       text with '&amp;' codes and '\n' line breaks
	 * @param pos        saved position
	 * @param align      0 Left, 1 Right, 2 Center
	 * @param size       size setting (10 = normal)
	 * @param argb       base color
	 * @param shadow     draw a text shadow
	 * @param background draw a dark box behind the text ("Background opacity" setting)
	 * @param border     draw a 1 pixel outline around the text ("Border color" setting)
	 */
	public static void draw(GuiGraphicsExtractor g, Font font, String text, GolemData.Pos pos, int align, int size,
			int argb, boolean shadow, boolean background, boolean border) {
		float scale = size / 10f;
		argb = (argb & 0xFFFFFF) | (Math.round(Settings.INSTANCE.hudtextopacity * 2.55f) << 24);
		Layout l = layout(font, text);
		float x0 = left(pos, align, l.width() * scale);
		if (background) {
			int alpha = Math.round(Settings.INSTANCE.hudbgopacity * 2.55f);
			g.fill(Math.round(x0) - 2, pos.y - 2, Math.round(x0 + l.width() * scale) + 2,
					Math.round(pos.y + l.height() * scale) + 1, alpha << 24);
		}
		if (border) {
			int c = Settings.INSTANCE.hudborderc;
			if ((c >>> 24) == 0) c |= 0xFF000000;
			int x1 = Math.round(x0) - 3, y1 = pos.y - 3;
			int x2 = Math.round(x0 + l.width() * scale) + 3, y2 = Math.round(pos.y + l.height() * scale) + 2;
			g.fill(x1, y1, x2, y1 + 1, c);
			g.fill(x1, y2 - 1, x2, y2, c);
			g.fill(x1, y1 + 1, x1 + 1, y2 - 1, c);
			g.fill(x2 - 1, y1 + 1, x2, y2 - 1, c);
		}
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x0, pos.y);
		pose.scale(scale, scale);
		for (Row r : l.rows()) {
			if (r.divider()) {
				int mid = r.y() + DIVIDER_HEIGHT / 2;
				g.fill(0, mid - 1, l.width(), mid, (argb & 0xFFFFFF) | 0x80000000);
			} else if (r.value() != null) {
				text(g, font, r.label(), 0, r.y(), argb, shadow);
				text(g, font, r.value(), l.width() - font.width(r.value()), r.y(), argb, shadow);
			} else {
				int w = font.width(r.label());
				int x = r.center() ? (l.width() - w) / 2 : switch (align) {
					case 1 -> l.width() - w;
					case 2 -> (l.width() - w) / 2;
					default -> 0;
				};
				text(g, font, r.label(), x, r.y(), argb, shadow);
			}
		}
		pose.popMatrix();
	}

	/**
	 * Draws one line of HUD text with the GolemUtils shadow from the HUD -&gt; Shadow settings
	 * (color, opacity, offset and blur) instead of Minecraft's own shadow, which is only a darker
	 * copy of the text and is almost invisible behind dark text. The shadow is the text without its
	 * colors drawn behind it; blur draws several faint copies around that spot.
	 *
	 * @param g      draw context
	 * @param font   font
	 * @param c      the text
	 * @param x      left, in font pixels
	 * @param y      top, in font pixels
	 * @param argb   base color (its alpha is the text opacity)
	 * @param shadow draw the shadow
	 */
	private static void text(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int argb, boolean shadow) {
		Settings s = Settings.INSTANCE;
		if (shadow && s.hudshadowopacity > 0) {
			// Drop only color codes, so bold text keeps a bold (same width) shadow.
			String plain = SHADOW_COLORS.matcher(c.getString()).replaceAll("");
			float opacity = s.hudshadowopacity / 100f * ((argb >>> 24) / 255f);
			int blur = Math.max(0, s.hudshadowblur), off = Math.max(0, s.hudshadowoffset);
			int copies = 0;
			for (int dx = -blur; dx <= blur; dx++)
				for (int dy = -blur; dy <= blur; dy++) if (dx * dx + dy * dy <= blur * blur + blur) copies++;
			// One copy at full strength when sharp; spread copies are faint so they add up to a soft shadow.
			float each = blur == 0 ? opacity : Math.min(1f, opacity * 2.2f / copies);
			int color = (s.hudshadowc & 0xFFFFFF) | (Math.max(1, Math.round(each * 255)) << 24);
			for (int dx = -blur; dx <= blur; dx++)
				for (int dy = -blur; dy <= blur; dy++)
					if (dx * dx + dy * dy <= blur * blur + blur) g.text(font, plain, x + off + dx, y + off + dy, color, false);
		}
		g.text(font, c, x, y, argb, false);
	}

	/**
	 * Formats a countdown with one decimal; overdue times are shown as "+x".
	 *
	 * @param seconds remaining seconds (negative when overdue)
	 * @return formatted value
	 */
	private static String countdown(double seconds) {
		String fixed = TextUtil.fixed(Math.abs(seconds), 1);
		return seconds < 0 ? "+" + fixed : fixed;
	}

	/**
	 * Picks the element color or the shared "all texts" color.
	 *
	 * @param useAll  whether the shared color is enabled for this element
	 * @param ownArgb the element's own color
	 * @return ARGB color
	 */
	private static int color(boolean useAll, int ownArgb) {
		return useAll ? Settings.INSTANCE.colorforalltext : ownArgb;
	}

	/** Draws the Golem boss bar (spawn progress or health). */
	private static void renderBossbar(GuiGraphicsExtractor g, Minecraft mc) {
		Settings s = Settings.INSTANCE;
		if (!s.overall || !GolemTracker.active() || !s.gshowbossbar) return;
		if (!GolemTracker.bossInRange) return;
		if (!(GolemTracker.displayBar || GolemTracker.bossbarLoading)) return;

		Font font = mc.font;
		int screenW = g.guiWidth();
		float width = screenW / 4f;
		int y = (GolemTracker.bossbarOffsetObjective || GolemTracker.bossbarOffsetDragon) ? 35 : 20;

		int left = Math.round(width * 1.5f);
		int right = Math.round(width * 2.5f);
		g.fill(left, y - 5, right, y + 5, BLACK);
		g.fill(left + 1, y - 4, right - 1, y + 4, GRAY);

		if (s.gshowbossbarname) {
			g.text(font, TextUtil.color("&6&lGolem"), screenW / 2 - font.width("Golem") / 2 - 5, y - 14, 0xFFFFFFFF, true);
		}

		if (GolemTracker.displayBar && GolemTracker.maxHpInt > 0) {
			float rightX = width * 1.5f + (width - 1) * GolemTracker.currentHpInt / (float) GolemTracker.maxHpInt;
			if (rightX > width * 1.5f) g.fill(left + 1, y - 4, Math.round(rightX), y + 4, GOLD);
		}

		int textY = y == 35 ? 38 : y;
		if (GolemTracker.bossbarLoading && s.gshowbossbarloading) {
			float rightX = width * 1.5f + (width - 1) * GolemTracker.bossbarLoadingNumber * 0.005f;
			g.fill(left + 1, y - 4, Math.round(rightX), y + 4, GOLD);
			if (s.gshowbossbarhealthnumber) {
				scaledCenter(g, font, Math.round(100 * (GolemTracker.bossbarLoadingNumber * 0.005f)) + "%", screenW, textY);
			}
		}
		if (GolemTracker.displayBar && s.gshowbossbarhealthnumber) {
			scaledCenter(g, font, GolemTracker.currentHp + "/" + GolemTracker.maxHp, screenW, textY);
		}
	}

	/**
	 * Draws black text at 0.85 scale, centered horizontally (used for the health number).
	 *
	 * @param g       draw context
	 * @param font    font
	 * @param text    plain text
	 * @param screenW GUI width
	 * @param y       unscaled y (multiplied by 0.85 when drawn)
	 */
	private static void scaledCenter(GuiGraphicsExtractor g, Font font, String text, int screenW, int y) {
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.scale(0.85f, 0.85f);
		g.text(font, text, Math.round((screenW / 2f - font.width(text) / 2f) / 0.85f), y, BLACK, false);
		pose.popMatrix();
	}

	// ================================================================== loot tracker text

	/** Rebuilds the cached HUD loot tracker text. */
	public static void updateLootTrackerText() {
		Settings s = Settings.INSTANCE;
		if (!moving("golemloottracker") && !(s.overall && s.gloottracker && GolemTracker.active())) return;
		List<String> table = new ArrayList<>();
		for (String line : lootTrackerLines(false)) table.add(line.replaceFirst(": ", "\t"));
		lootTrackerText = table;
	}

	/**
	 * Builds the loot tracker lines.
	 *
	 * @param cmd true for the {@code /golemutils loottracker stats} chat output (shows every stat with
	 *            separators), false for the HUD (only enabled stats)
	 * @return lines with '&amp;' codes
	 */
	public static List<String> lootTrackerLines(boolean cmd) {
		Settings s = Settings.INSTANCE;
		GolemData.LootTracker t = GolemData.INSTANCE.lootTracker;
		boolean rare = s.gloottrackerrare && !cmd;
		List<String> out = new ArrayList<>();
		if (cmd) {
			out.add(Chat.START_SEPARATOR);
			out.add("&lEnd Stone Protector Stats");
		} else {
			out.add(CENTER + "&lGolem Stats");
			out.add(DIVIDER);
		}

		if (s.gloottrackerkills || cmd) out.add("Kills: " + TextUtil.commas(t.kills));
		if (s.gloottrackersincelastkill || cmd)
			out.add("Since Last Kill: " + (t.sinceLastKill == 0 ? "Unknown" : since(t.sinceLastKill)));
		if (s.gloottrackerlasthits || cmd) out.add("Last Hits: " + TextUtil.commas(t.lastHits));
		if (s.gloottrackersincelasthit || cmd)
			out.add("Since Last Hit: " + (t.sinceLastHits == 0 ? "Unknown" : since(t.sinceLastHits)));
		if (s.gloottrackerlasthitavg || cmd)
			out.add("Last Hit%: " + (t.kills == 0 ? "Unknown" : TextUtil.fixed(t.lastHits * 100.0 / t.kills, 1) + "%"));
		if (s.gloottrackerlastdamage || cmd)
			out.add("Last Damage: " + (t.damage.isEmpty() ? "Unknown" : TextUtil.commas(t.damage.getFirst())));
		if (s.gloottrackeravgdamage || cmd)
			out.add("AVG Damage: " + (t.damage.isEmpty() ? "Unknown" : TextUtil.commas(Math.round(avg10(t.damage)))));
		if (s.gloottrackerlastdps || cmd)
			out.add("Last DPS: " + (t.dps.isEmpty() ? "Unknown" : TextUtil.commas(t.dps.getFirst())));
		if (s.gloottrackeravgdps || cmd)
			out.add("AVG DPS: " + (t.dps.isEmpty() ? "Unknown" : TextUtil.commas(Math.round(avg10(t.dps)))));
		if (s.gloottrackerlastsinces4time || cmd)
			out.add("Last Since S4 Time: " + (t.sinceS4Time.isEmpty() ? "Unknown" : TextUtil.num(t.sinceS4Time.getFirst()) + "s"));
		if (s.gloottrackeravgsinces4time || cmd) {
			if (t.sinceS4Time.isEmpty()) out.add("AVG Since S4 Time: Unknown");
			else {
				double a = avg10(t.sinceS4Time);
				out.add("AVG Since S4 Time: " + Math.round(a / 60 % 60) + "m " + Math.round(a % 60) + "s");
			}
		}
		if (s.gloottrackerlastdelaytime || cmd) {
			if (t.delayTime.isEmpty()) out.add("Last Delay Time: Unknown");
			else {
				double v = t.delayTime.getFirst();
				out.add("Last Delay Time: " + (v < 0 ? "+" + TextUtil.num(-v) : TextUtil.num(v)) + "s");
			}
		}
		if (s.gloottrackeravgdelaytime || cmd) {
			if (t.delayTime.isEmpty()) out.add("AVG Delay Time: Unknown");
			else {
				double a = avg10(t.delayTime);
				out.add("AVG Delay Time: " + (a < 0 ? "+" + TextUtil.fixed(-a, 2) : TextUtil.fixed(a, 2)) + "s");
			}
		}
		if (s.gloottrackerlastfighttime || cmd)
			out.add("Last Fight Time: " + (t.fightTime.isEmpty() ? "Unknown" : TextUtil.num(t.fightTime.getFirst()) + "s"));
		if (s.gloottrackeravgfighttime || cmd)
			out.add("AVG Fight Time: " + (t.fightTime.isEmpty() ? "Unknown" : TextUtil.fixed(avg10(t.fightTime), 1) + "s"));
		if (s.gloottrackerlastposition || cmd)
			out.add("Last Position: " + (t.position == 0 ? "Unknown" : "#" + t.position));
		if (s.gloottrackerzealots || cmd) out.add("Zealots: " + TextUtil.commas(t.zealots));
		if (s.gloottrackerrunecraftingxp || cmd) out.add("Runecrafting XP: " + TextUtil.commas(t.runecraftingXp));
		if (s.gloottrackerbits || cmd) out.add("Bits: " + TextUtil.commas(t.bits));
		if (s.gloottrackerendstonerose || cmd)
			out.add((rare ? "&9End Stone Roses&r" : "End Stone Roses") + ": " + TextUtil.commas(t.endstoneRose));
		if (s.gloottrackerenchantedendstone || cmd)
			out.add((rare ? "&aEnchanted End Stone&r" : "Enchanted End Stone") + ": " + TextUtil.commas(t.enchantedEndStone));
		if (s.gloottrackercrystalfragments || cmd)
			out.add((rare ? "&5Crystal Fragments&r" : "Crystal Fragments") + ": " + TextUtil.commas(t.crystalFragment));

		if (!cmd) divider(out);
		addRareDrop(out, cmd, rare, s.gloottrackerepicgolempets, s.gloottrackersinceepicgolempet, s.gloottrackerepicgolempetavg,
				"&5", "Epic Golem Pets", "Epic Pet", "Epic Golem Pet%", t.epicGolemPet, t.epicGolemPetHistory, t.kills);
		addRareDrop(out, cmd, rare, s.gloottrackerlegendarygolempets, s.gloottrackersincelegendarygolempet, s.gloottrackerlegendarygolempetavg,
				"&6", "Legendary Golem Pets", "Legendary Pet", "Legendary Golem Pet%", t.legendaryGolemPet, t.legendaryGolemPetHistory, t.kills);
		addRareDrop(out, cmd, rare, s.gloottrackertierboostcore, s.gloottrackersincetierboostcore, s.gloottrackertierboostcoreavg,
				"&6", "Tier Boost Cores", "Tier Boost Core", "Tier Boost Core%", t.tierBoostCore, t.tierBoostCoreHistory, t.kills);
		addRareDrop(out, cmd, rare, s.gloottrackerprotbook, s.gloottrackersinceprotbook, s.gloottrackerprotbookavg,
				"&z", "Protection VII Books", "Protection VII Book", "Protection VII Book%",
				t.protectionBook, t.protectionBookHistory, t.kills);

		if (!cmd) divider(out);
		out.addAll(PersonalBests.lines(cmd));
		if (cmd) out.add(Chat.END_SEPARATOR);
		else if (out.getLast().equals(DIVIDER) && out.size() > 2) out.removeLast();
		return out;
	}

	/**
	 * Adds the count / time since / percentage lines of a rare drop.
	 *
	 * @param out        output lines
	 * @param cmd        chat stats mode
	 * @param rare       color names by rarity
	 * @param showCount  setting: show count
	 * @param showSince  setting: show time since last drop
	 * @param showAvg    setting: show drop percentage
	 * @param colorCode  rarity color code
	 * @param countName  label for the count line
	 * @param sinceName  label for the "Since" line
	 * @param pctName    label for the percentage line
	 * @param count      number of drops
	 * @param history    [count, timestamp, ...] newest first
	 * @param kills      total kills
	 */
	/**
	 * Adds a group divider to the HUD loot tracker, unless the previous line is already a divider
	 * (so empty groups leave no gaps).
	 *
	 * @param out lines so far
	 */
	private static void divider(List<String> out) {
		if (!out.getLast().equals(DIVIDER)) out.add(DIVIDER);
	}

	/**
	 * Adds a rare drop to the HUD loot tracker: the name, and in the value column the dimmed drop
	 * rate followed by the count (e.g. "0.6%  7"). Below it, an indented dim line with the time since
	 * the last one in its two largest units (e.g. "last 4d 2h ago"), when that is known.
	 *
	 * @param out       lines to add to
	 * @param rare      use the rarity color for the name
	 * @param showCount show the count
	 * @param showSince show the time since the last one
	 * @param showAvg   show the drop rate
	 * @param colorCode rarity color code ("&amp;z" for chroma)
	 * @param name      display name (plural)
	 * @param count     how many dropped
	 * @param history   drop history (number and time pairs, newest first)
	 * @param kills     total Golem kills
	 */
	private static void hudRareDrop(List<String> out, boolean rare, boolean showCount, boolean showSince,
			boolean showAvg, String colorCode, String name, long count, List<Long> history, long kills) {
		String label = rare ? colorCode + name + "&r" : name;
		String rate = showAvg && kills > 0 ? TextUtil.fixed(count * 100.0 / kills, 1) + "%" : null;
		boolean known = history.size() >= 2 && history.getFirst() != null && history.getFirst() != 0;
		if (showCount || rate != null) {
			String v = rate == null ? "" : DIM + rate + (showCount ? "  " : "");
			if (showCount) v += VALUE_COLOR + TextUtil.commas(count);
			out.add(label + ": " + v);
		}
		if (showSince && known) {
			String last = "  " + DIM + "last " + shortSince(history.get(1)) + " ago";
			if (showCount || rate != null) out.add(last);
			else out.add(label + ": " + DIM + shortSince(history.get(1)) + " ago");
		}
	}

	/**
	 * Time since a moment in its two largest units, e.g. "4d 2h", "53m 13s" or "12s".
	 *
	 * @param millis the moment (epoch milliseconds)
	 * @return the short time
	 */
	private static String shortSince(long millis) {
		long s = Math.max(0, (System.currentTimeMillis() - millis) / 1000);
		long d = s / 86400, h = s / 3600 % 24, m = s / 60 % 60, sec = s % 60;
		if (d > 0) return d + "d " + h + "h";
		if (h > 0) return h + "h " + m + "m";
		if (m > 0) return m + "m " + sec + "s";
		return sec + "s";
	}

	private static void addRareDrop(List<String> out, boolean cmd, boolean rare, boolean showCount, boolean showSince,
			boolean showAvg, String colorCode, String countName, String sinceName, String pctName,
			long count, List<Long> history, long kills) {
		if (!cmd) {
			hudRareDrop(out, rare, showCount, showSince, showAvg, colorCode, countName, count, history, kills);
			return;
		}
		if (showCount || cmd) out.add((rare ? colorCode + countName + "&r" : countName) + ": " + TextUtil.commas(count));
		if (showSince || cmd) {
			String label = "Since " + (rare ? colorCode + sinceName + "&r" : sinceName) + ": ";
			boolean unknown = history.isEmpty() || history.getFirst() == null || history.getFirst() == 0 || history.size() < 2;
			out.add(label + (unknown ? "Unknown" : since(history.get(1))));
		}
		if (showAvg || cmd) {
			String label = (rare ? colorCode + pctName + "&r" : pctName) + ": ";
			if (kills == 0) out.add(label + (rare ? "Unknown" : "0%"));
			else out.add(label + TextUtil.fixed(count * 100.0 / kills, 1) + "%");
		}
	}

	/**
	 * Average of the newest (up to) 10 values.
	 *
	 * @param list values, newest first
	 * @return the average (0 for an empty list)
	 */
	private static double avg10(List<? extends Number> list) {
		int n = Math.min(10, list.size());
		if (n == 0) return 0;
		double sum = 0;
		for (int i = 0; i < n; i++) sum += list.get(i).doubleValue();
		return sum / n;
	}

	/**
	 * Formats the time elapsed since a timestamp, e.g. "2d 3h 4m 5s".
	 *
	 * @param millis epoch milliseconds of the event
	 * @return elapsed time text
	 */
	public static String since(long millis) {
		long diff = System.currentTimeMillis() - millis;
		long days = diff / 1000 / 60 / 60 / 24;
		long hours = diff / 1000 / 60 / 60 % 24;
		long minutes = diff / 1000 / 60 % 60;
		long seconds = diff / 1000 % 60;
		StringBuilder sb = new StringBuilder();
		if (days > 0) sb.append(days).append("d");
		if (hours > 0 || days > 0) sb.append(sb.isEmpty() ? "" : " ").append(hours).append("h");
		if (minutes > 0 || hours > 0 || days > 0) sb.append(sb.isEmpty() ? "" : " ").append(minutes).append("m");
		if (seconds > 0 || minutes > 0 || hours > 0 || days == 0) sb.append(sb.isEmpty() ? "" : " ").append(seconds).append("s");
		return sb.isEmpty() ? "Just now!" : sb.toString();
	}
}
