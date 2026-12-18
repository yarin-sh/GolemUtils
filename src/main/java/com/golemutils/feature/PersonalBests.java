package com.golemutils.feature;

import com.golemutils.config.Settings;
import com.golemutils.data.GolemData;
import com.golemutils.util.Chat;
import com.golemutils.util.TextUtil;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleFunction;
import java.util.function.Predicate;

/**
 * Personal bests: highest damage, highest DPS, fastest fight, best leaderboard position and highest
 * loot quality. Saved in the loot tracker data; a new best is announced in chat with a sound.
 */
public final class PersonalBests {
	private PersonalBests() {}

	/**
	 * One kind of personal best.
	 *
	 * @param key          key in the saved data
	 * @param label        name shown in chat and on the HUD
	 * @param higherBetter true if a bigger value is better (damage), false if smaller is (fight time)
	 * @param format       turns a value into display text
	 * @param shown        whether its loot tracker HUD line is turned on
	 */
	public record Kind(String key, String label, boolean higherBetter, DoubleFunction<String> format,
			Predicate<Settings> shown) {
		/**
		 * @param candidate new value
		 * @param best      current best
		 * @return true if the candidate beats the best
		 */
		boolean beats(double candidate, double best) {
			return higherBetter ? candidate > best : candidate < best;
		}
	}

	/** Damage key. */
	public static final String DAMAGE = "damage";
	/** DPS key. */
	public static final String DPS = "dps";
	/** Fight time key. */
	public static final String FIGHT = "fight";
	/** Leaderboard position key. */
	public static final String POSITION = "position";
	/** Loot quality key. */
	public static final String QUALITY = "quality";

	/** All kinds, in display order. */
	public static final List<Kind> KINDS = List.of(
			new Kind(DAMAGE, "Highest Damage", true, v -> TextUtil.commas(Math.round(v)), s -> s.pblinedamage),
			new Kind(DPS, "Highest DPS", true, v -> TextUtil.commas(Math.round(v)), s -> s.pblinedps),
			new Kind(FIGHT, "Fastest Fight", false, v -> TextUtil.fixed(v, 1) + "s", s -> s.pblinefight),
			new Kind(POSITION, "Best Position", false, v -> "#" + Math.round(v), s -> s.pblineposition),
			new Kind(QUALITY, "Highest Loot Quality", true, v -> TextUtil.commas(Math.round(v)), s -> s.pblinequality));

	/**
	 * @return the saved personal bests
	 */
	private static Map<String, GolemData.PersonalBest> saved() {
		return GolemData.INSTANCE.lootTracker.personalBests;
	}

	/**
	 * Finds a kind by key or label (case-insensitive, spaces ignored).
	 *
	 * @param name key or label, e.g. "dps" or "Fastest Fight"
	 * @return the kind, or null
	 */
	public static Kind find(String name) {
		String n = name.replace(" ", "").toLowerCase();
		for (Kind k : KINDS) {
			if (k.key().equals(n) || k.label().replace(" ", "").toLowerCase().equals(n)) return k;
		}
		return null;
	}

	/**
	 * Records a new result; if it beats the saved best it is saved and (when there was an earlier
	 * best) announced in chat with the personal best sound. The first result ever is saved quietly.
	 *
	 * @param key   kind key, e.g. {@link #DAMAGE}
	 * @param value the result (must be positive to count)
	 */
	public static void submit(String key, double value) {
		Kind kind = find(key);
		if (kind == null || !(value > 0)) return;
		GolemData.PersonalBest old = saved().get(key);
		if (old != null && !kind.beats(value, old.value)) return;
		saved().put(key, new GolemData.PersonalBest(value, System.currentTimeMillis()));
		GolemData.save();
		HudRenderer.updateLootTrackerText();
		if (old == null || !Settings.INSTANCE.overall) return;
		// Held back until Hypixel's "END STONE PROTECTOR DOWN!" message has finished, so it isn't cut in two.
		pending.add(Settings.INSTANCE.pbannounce
				? "&u&lNEW PERSONAL BEST! &p" + kind.label() + ": &v" + kind.format().apply(value)
						+ " &7(was " + kind.format().apply(old.value) + ")"
				: null);
		holdAnnouncements();
	}

	/** Personal best messages waiting to be sent (null = sound only, when announcing is off). */
	private static final List<String> pending = new ArrayList<>();
	/** When the waiting messages may be sent (epoch ms). */
	private static long sendAt;
	/** How long after the last chat line the waiting messages are sent. */
	private static final long QUIET_MS = 400;
	/** Send them at the latest this long after the first one, even if chat keeps coming. */
	private static final long MAX_WAIT_MS = 3000;
	/** When the oldest waiting message was added (epoch ms). */
	private static long firstPendingAt;

	/**
	 * Pushes the waiting personal best messages back a little. Called for every incoming chat
	 * message, so they are sent once the Golem's death message has stopped arriving.
	 */
	public static void holdAnnouncements() {
		if (pending.isEmpty()) return;
		long now = System.currentTimeMillis();
		if (pending.size() == 1 && sendAt == 0) firstPendingAt = now;
		sendAt = Math.min(now + QUIET_MS, firstPendingAt + MAX_WAIT_MS);
	}

	/** Sends the waiting personal best messages (with one sound) once chat has been quiet. Call every tick. */
	public static void tick() {
		if (pending.isEmpty() || System.currentTimeMillis() < sendAt) return;
		for (String message : pending) {
			if (message != null) Chat.prefixed(message);
		}
		pending.clear();
		sendAt = 0;
		DropSounds.personalBest();
	}

	/**
	 * Fills in bests that aren't saved yet from the existing loot tracker history (for data from
	 * before personal bests existed). Times of these are unknown.
	 */
	public static void backfill() {
		GolemData.LootTracker t = GolemData.INSTANCE.lootTracker;
		boolean changed = false;
		changed |= fill(DAMAGE, t.damage.stream().mapToDouble(Long::doubleValue).max().orElse(0));
		changed |= fill(DPS, t.dps.stream().mapToDouble(Long::doubleValue).max().orElse(0));
		changed |= fill(FIGHT, t.fightTime.stream().filter(v -> v != null && v > 0).mapToDouble(Double::doubleValue).min().orElse(0));
		for (int i = 0; i < t.positionHistory.size(); i++) {
			Integer n = t.positionHistory.get(i);
			if (n != null && n > 0) {
				changed |= fill(POSITION, i + 1);
				break;
			}
		}
		if (changed) GolemData.save();
	}

	/**
	 * Saves a value as a best if there is none yet.
	 *
	 * @param key   kind key
	 * @param value value from history (0 = none)
	 * @return true if it was saved
	 */
	private static boolean fill(String key, double value) {
		if (value <= 0 || saved().containsKey(key)) return false;
		saved().put(key, new GolemData.PersonalBest(value, 0));
		return true;
	}

	/**
	 * Loot tracker lines for the bests that are turned on (or all of them for the chat stats).
	 *
	 * @param all true to include every kind
	 * @return lines like "Highest DPS: 2,991,365"
	 */
	public static List<String> lines(boolean all) {
		List<String> out = new ArrayList<>();
		for (Kind k : KINDS) {
			if (!all && !k.shown().test(Settings.INSTANCE)) continue;
			GolemData.PersonalBest b = saved().get(k.key());
			out.add(k.label() + ": " + (b == null ? "Unknown" : k.format().apply(b.value)));
		}
		return out;
	}

	/** Prints every personal best with the date it was set ({@code /golemutils pb}). */
	public static void print() {
		SimpleDateFormat date = new SimpleDateFormat("yyyy-MM-dd");
		StringBuilder sb = new StringBuilder(Chat.START_SEPARATOR + "\n     &u&lPersonal Bests");
		for (Kind k : KINDS) {
			GolemData.PersonalBest b = saved().get(k.key());
			sb.append("\n &u• &p").append(k.label()).append(": ");
			if (b == null) {
				sb.append("&7none yet");
			} else {
				sb.append("&v").append(k.format().apply(b.value));
				sb.append(b.time > 0 ? " &7(" + date.format(new Date(b.time)) + ")" : " &7(from history)");
			}
		}
		sb.append("\n").append(Chat.END_SEPARATOR);
		Chat.send(sb.toString());
	}

	/**
	 * Clears one personal best, or all of them.
	 *
	 * @param name key or label, or "all"
	 * @return true if something matched
	 */
	public static boolean reset(String name) {
		if (name.equalsIgnoreCase("all")) {
			saved().clear();
		} else {
			Kind k = find(name);
			if (k == null) return false;
			saved().remove(k.key());
		}
		GolemData.save();
		HudRenderer.updateLootTrackerText();
		return true;
	}
}
