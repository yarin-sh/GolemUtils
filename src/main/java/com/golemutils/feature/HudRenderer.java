package com.golemutils.feature;

import com.golemutils.config.Settings;
import com.golemutils.data.GolemData;
import com.golemutils.util.Chat;
import com.golemutils.util.TextUtil;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
		renderBossbar(g, mc);
		renderTexts(g, mc);
		PrefireRenderer.renderHud(g, mc);
	}

	/**
	 * Whether a HUD element is currently being moved (it is then always shown).
	 *
	 * @param element element id
	 * @return true if the move screen for this element is open
	 */
	private static boolean moving(String element) {
		return Minecraft.getInstance().gui.screen() instanceof MoveScreen m && m.element().equals(element);
	}

	/** Draws the six movable texts. */
	private static void renderTexts(GuiGraphicsExtractor g, Minecraft mc) {
		Settings s = Settings.INSTANCE;
		GolemData d = GolemData.INSTANCE;
		boolean on = s.overall && GolemTracker.active();
		int stage = GolemTracker.stage;
		long now = System.currentTimeMillis();

		// Location
		if (moving("location") || (on && s.glocation)) {
			draw(g, mc.font, "Loc: " + GolemTracker.loc, d.golemLocation, s.locationa, s.locations,
					color(s.colorforalltoggle, s.locationc));
		}
		// Stage
		if (moving("stage") || (on && s.gstage)) {
			draw(g, mc.font, "Stage: " + GolemTracker.stageText(), d.golemStage, s.stagea, s.stages,
					color(s.colorforalltoggle, s.stagec));
		}
		// Since stage 4 (only shown during stage 4)
		if (moving("sinces4") || (on && s.timesinces4 && stage == 4)) {
			double diff = (now - GolemTracker.timeSinceS4Start) / 1000.0;
			draw(g, mc.font, "Since S4: " + (long) Math.floor(diff / 60 % 60) + "m " + (long) Math.floor(diff % 60) + "s",
					d.golemSinceS4, s.timesinces4a, s.timesinces4s, color(s.colorforalltoggle, s.timesinces4c));
		}
		// Golem countdown (only during stage 5)
		if (moving("golemcountdown") || (on && s.gcountdown && GolemTracker.gCountdownToggle && stage == 5)) {
			double time = (GolemTracker.gCountdownStart - now) / 1000.0 + 20;
			draw(g, mc.font, "Golem: " + countdown(time) + "s", d.golemCountdown, s.gcountdowna, s.gcountdowns,
					color(s.colorforalltoggle, s.gcountdownc));
		}
		// Loot tracker
		if (moving("golemloottracker") || (on && s.gloottracker)) {
			draw(g, mc.font, String.join("\n", lootTrackerText), d.lootTracker, s.gloottrackera, s.gloottrackers,
					color(s.gloottrackercall, s.gloottrackerc));
		}
		// Dragon countdown
		if (moving("dragoncountdown") || (on && s.dcountdown && GolemTracker.dCountdownToggle)) {
			double time = (GolemTracker.dCountdownStart - now) / 1000.0 + 9;
			draw(g, mc.font, "Dragon: " + countdown(time) + "s", d.dragonCountdown, s.dcountdowna, s.dcountdowns,
					color(s.dcountdowncall, s.dcountdownc));
		}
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

	/**
	 * Draws (multi-line) text: position is unscaled, text is scaled,
	 * alignment is relative to x, with shadow.
	 *
	 * @param g       draw context
	 * @param font    font
	 * @param text    text with '&amp;' codes and '\n' line breaks
	 * @param pos     saved position
	 * @param align   0 Left, 1 Right, 2 Center
	 * @param size    size setting (10 = normal)
	 * @param argb    base color
	 */
	public static void draw(GuiGraphicsExtractor g, Font font, String text, GolemData.Pos pos, int align, int size, int argb) {
		float scale = size / 10f;
		if ((argb >>> 24) == 0) argb |= 0xFF000000;
		String[] lines = TextUtil.color(text).split("\n");
		Matrix3x2fStack pose = g.pose();
		for (int i = 0; i < lines.length; i++) {
			float w = font.width(lines[i]) * scale;
			float x = switch (align) {
				case 1 -> pos.x - w;
				case 2 -> pos.x - w / 2f;
				default -> pos.x;
			};
			pose.pushMatrix();
			pose.translate(x, pos.y + i * font.lineHeight * scale);
			pose.scale(scale, scale);
			g.text(font, lines[i], 0, 0, argb, true);
			pose.popMatrix();
		}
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
		lootTrackerText = lootTrackerLines(false);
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
			out.add("&lGolem Stats");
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

		addRareDrop(out, cmd, rare, s.gloottrackerepicgolempets, s.gloottrackersinceepicgolempet, s.gloottrackerepicgolempetavg,
				"&5", "Epic Golem Pets", "Epic Pet", "Epic Golem Pet%", t.epicGolemPet, t.epicGolemPetHistory, t.kills);
		addRareDrop(out, cmd, rare, s.gloottrackerlegendarygolempets, s.gloottrackersincelegendarygolempet, s.gloottrackerlegendarygolempetavg,
				"&6", "Legendary Golem Pets", "Legendary Pet", "Legendary Golem Pet%", t.legendaryGolemPet, t.legendaryGolemPetHistory, t.kills);
		addRareDrop(out, cmd, rare, s.gloottrackertierboostcore, s.gloottrackersincetierboostcore, s.gloottrackertierboostcoreavg,
				"&6", "Tier Boost Cores", "Tier Boost Core", "Tier Boost Core%", t.tierBoostCore, t.tierBoostCoreHistory, t.kills);

		if (cmd) out.add(Chat.END_SEPARATOR);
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
	private static void addRareDrop(List<String> out, boolean cmd, boolean rare, boolean showCount, boolean showSince,
			boolean showAvg, String colorCode, String countName, String sinceName, String pctName,
			long count, List<Long> history, long kills) {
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
