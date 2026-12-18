package com.golemutils.feature;

import com.golemutils.config.Settings;
import com.golemutils.data.GolemData;
import com.golemutils.util.TextUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Prefire visuals:
 * <ul>
 *   <li>the saved prefire block for the Golem's current statue location (red),</li>
 *   <li>suggestions from {@code /golemutils prefire suggest} with their arrow arc (yellow),</li>
 *   <li>a live aim pointer: a marker in the sky where to look from where you stand so arrows fall on
 *       the recorded Golem spawn point, the predicted arc, and an aim helper under the crosshair,</li>
 *   <li>a Stage 5 timer: Ragnarock cue, then SHOOT cue {@code prefireshoottime} seconds before spawn.</li>
 * </ul>
 * Shapes are vanilla gizmos (added each client tick, always on top); labels use name-tag text.
 */
public final class PrefireRenderer {
	private PrefireRenderer() {}

	/** Vanilla name tag background (25% black). */
	private static final int BACKGROUND = 0x40000000;
	private static final int SUGGEST_COLOR = 0xFFFFFF55;
	private static final int AIM_COLOR = 0xFF55FFFF;
	private static final int SPAWN_COLOR = 0xFFFF55FF;
	private static final int GOOD = 0xFF55FF55;
	private static final int WARN = 0xFFFFAA00;
	private static final int BAD = 0xFFFF5555;
	private static final int GRAY = 0xFFAAAAAA;
	/** Seconds from Stage 5 to the Golem spawn. */
	private static final double SPAWN_DELAY = 20.0;
	/** Ragnarock cast time in seconds. */
	private static final double RAGNAROCK_CAST = 3.0;
	/** Distance of the aim marker from your eyes. */
	private static final double POINTER_DISTANCE = 8.0;
	/** Live aim is only computed within this horizontal distance of the spawn point. */
	private static final double LIVE_RANGE = 50.0;
	/** Aim counts as on target within this many degrees. */
	private static final double ON_TARGET_DEG = 0.3;

	// Suggestion state.
	private static String suggestLoc;
	private static List<PrefireFinder.Candidate> suggestions = List.of();
	private static int suggestIndex;

	/** Ticks to wait before searching again when no spot was found. */
	private static final int AUTO_RETRY_TICKS = 100;

	/**
	 * A prefire spot being shown.
	 *
	 * @param location statue location name
	 * @param pos      block to stand in
	 * @param auto     true if picked automatically (not saved)
	 */
	public record Shown(String location, BlockPos pos, boolean auto) {}

	// Auto prefire spot state: per-location results of automatic searches (null = none found).
	private static final java.util.Map<String, BlockPos> autoCache = new java.util.HashMap<>();
	private static final java.util.Map<String, Long> autoRetryAt = new java.util.HashMap<>();
	private static long ticks;
	private static Shown shown;
	/** Location near the player with no recorded spawn point (auto mode), for the HUD hint. */
	private static String autoMissingSpawn;

	// Live aim from the player's current eyes, refreshed every tick.
	private static ArrowSolver.Aim liveAim;
	private static Vec3 liveEye;
	private static boolean liveOutOfRange;
	/** Where the live arc hits a block (null = clear), and the aim it was checked for. */
	private static Vec3 liveBlocked;
	private static ArrowSolver.Aim liveCheckedFor;
	private static long liveCheckedAt;

	// Blocked check of the shown prefire spot (from its block, not where you stand), refreshed now and then.
	private static BlockPos spotCheckedPos;
	private static Vec3 spotCheckedTarget;
	private static long spotCheckedAt;
	private static boolean spotBlocked;
	/** How often (ticks) the blocked checks are redone even if nothing moved, in case blocks changed. */
	private static final int RECHECK_TICKS = 40;

	/**
	 * Stores a new set of suggestions for a statue location and shows the first one.
	 *
	 * @param location   statue location name
	 * @param candidates ranked candidates (not empty)
	 */
	public static void setSuggestions(String location, List<PrefireFinder.Candidate> candidates) {
		suggestLoc = location;
		suggestions = List.copyOf(candidates);
		suggestIndex = 0;
	}

	/**
	 * Moves to the next suggestion (wraps around).
	 *
	 * @return the newly shown candidate, or null if there are no suggestions
	 */
	public static PrefireFinder.Candidate nextSuggestion() {
		if (suggestions.isEmpty()) return null;
		suggestIndex = (suggestIndex + 1) % suggestions.size();
		return suggestions.get(suggestIndex);
	}

	/**
	 * @return the shown suggestion, or null if none
	 */
	public static PrefireFinder.Candidate currentSuggestion() {
		return suggestions.isEmpty() ? null : suggestions.get(suggestIndex);
	}

	/**
	 * @return the statue location the suggestions belong to, or null
	 */
	public static String suggestionLocation() {
		return suggestLoc;
	}

	/**
	 * @return 1-based index of the shown suggestion and the total, e.g. "2/5"
	 */
	public static String suggestionCounter() {
		return (suggestIndex + 1) + "/" + suggestions.size();
	}

	/** Removes the current suggestions and the automatic spots (called on world change). */
	public static void clearSuggestion() {
		clearAuto();
		suggestLoc = null;
		suggestions = List.of();
		suggestIndex = 0;
	}

	/** Forgets automatically picked spots (new lobby, or a spawn point changed). */
	public static void clearAuto() {
		autoCache.clear();
		autoRetryAt.clear();
	}

	/**
	 * Works out which prefire spot to show this tick: the saved one for the Golem's current location
	 * during its stages, else (auto mode) the spot of the statue the Golem is currently at, at any stage.
	 * Either is only shown while you are within the "Prefire spot range" setting of it.
	 *
	 * @return the spot, or null
	 */
	private static Shown computeShown() {
		autoMissingSpawn = null;
		Settings s = Settings.INSTANCE;
		var mc = Minecraft.getInstance();
		BlockPos saved = currentSpot();
		if (saved != null) {
			return mc.player != null && horizontal(mc.player.position(), Vec3.atBottomCenterOf(saved)) <= s.prefirerange
					? new Shown(GolemTracker.loc, saved, false) : null;
		}
		if (!s.overall || !s.prefireauto || !GolemTracker.active() || mc.player == null || mc.level == null) return null;

		// Only the statue the Golem is currently at (any stage), and only within range of it.
		String nearest = GolemTracker.loc;
		if (!GolemTracker.isSpotName(nearest)) return null;
		Vec3 center = SpawnRecorder.spawnPoint(nearest);
		if (center == null) center = GolemTracker.golemPoint(nearest);
		if (horizontal(mc.player.position(), center) > s.prefirerange) return null;
		int[] p = GolemData.INSTANCE.prefireSpots.get(nearest);
		if (p != null && p.length == 3) return new Shown(nearest, new BlockPos(p[0], p[1], p[2]), false);

		Vec3 spawn = SpawnRecorder.spawnPoint(nearest);
		if (spawn == null) {
			autoMissingSpawn = nearest;
			return null;
		}
		if (!autoCache.containsKey(nearest) || (autoCache.get(nearest) == null && ticks >= autoRetryAt.getOrDefault(nearest, 0L))) {
			List<PrefireFinder.Candidate> found = PrefireFinder.find(mc.level, spawn, 1);
			autoCache.put(nearest, found.isEmpty() ? null : found.get(0).feet());
			if (found.isEmpty()) autoRetryAt.put(nearest, ticks + AUTO_RETRY_TICKS);
		}
		BlockPos auto = autoCache.get(nearest);
		return auto == null ? null : new Shown(nearest, auto, true);
	}

	/**
	 * @return the prefire spot shown this tick, or null
	 */
	public static Shown shown() {
		return shown;
	}

	/**
	 * Returns the saved prefire block for the Golem's current location while its stages run, if any.
	 *
	 * @return the block position, or null when nothing should be shown
	 */
	public static BlockPos currentSpot() {
		Settings s = Settings.INSTANCE;
		if (!s.overall || !s.prefirespot || !GolemTracker.active()) return null;
		int stage = GolemTracker.stage;
		if (stage < 1 || stage > 5) return null;
		if (s.prefirehide && stage < 4) return null;
		int[] p = GolemData.INSTANCE.prefireSpots.get(GolemTracker.loc);
		if (p == null || p.length != 3) return null;
		return new BlockPos(p[0], p[1], p[2]);
	}

	/** Whether mouse look is currently locked (lock on + on the angle + holding a lock item). */
	private static boolean aimLocked;
	/** Once locked, unlock if the angle drifts this far (e.g. you got pushed), so you can re-aim. */
	private static final double LOCK_DRIFT_DEG = 1.0;

	/**
	 * @return true while mouse look is locked to the prefire angle
	 */
	public static boolean isAimLocked() {
		return aimLocked;
	}

	/**
	 * @return true while the aim lock setting is on (armed)
	 */
	public static boolean isAimLockArmed() {
		return Settings.INSTANCE.aimlock;
	}

	/**
	 * Turns the aim lock setting on or off and saves it. Arming never moves your view: the lock only
	 * engages once you aim at the prefire angle yourself while holding one of the lock items.
	 *
	 * @return true if the lock is now armed
	 */
	public static boolean toggleAimLock() {
		Settings.INSTANCE.aimlock = !Settings.INSTANCE.aimlock;
		Settings.save();
		aimLocked = false;
		return Settings.INSTANCE.aimlock;
	}

	/** Releases the current lock without changing the setting (world change). */
	public static void releaseAimLock() {
		aimLocked = false;
	}

	/**
	 * Reads the SkyBlock item ID (the "id" in the item's custom data), e.g. "TERMINATOR".
	 *
	 * @param stack the item
	 * @return the ID, or null if the item has none
	 */
	public static String skyblockId(net.minecraft.world.item.ItemStack stack) {
		if (stack == null || stack.isEmpty()) return null;
		var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		if (data == null) return null;
		String id = data.copyTag().getStringOr("id", "");
		return id.isEmpty() ? null : id;
	}

	/**
	 * Reads the Minecraft item ID, e.g. "minecraft:bow".
	 *
	 * @param stack the item
	 * @return the ID, or null for an empty stack
	 */
	public static String minecraftId(net.minecraft.world.item.ItemStack stack) {
		if (stack == null || stack.isEmpty()) return null;
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
	}

	/**
	 * Whether the main-hand item is in the "Lock items" list. Matches the SkyBlock ID or the
	 * Minecraft ID ("bow" also matches "minecraft:bow"), ignoring case. Nothing is built in: an
	 * empty list never matches.
	 *
	 * @param player the player
	 * @return true when holding a lock item
	 */
	private static boolean holdingLockItem(net.minecraft.world.entity.player.Player player) {
		List<String> items = Settings.INSTANCE.aimlockitems;
		if (items == null || items.isEmpty()) return false;
		var stack = player.getMainHandItem();
		String sb = skyblockId(stack), mc = minecraftId(stack);
		if (mc == null) return false;
		for (String raw : items) {
			if (raw == null) continue;
			String id = raw.trim();
			if (id.isEmpty()) continue;
			if (sb != null && sb.equalsIgnoreCase(id)) return true;
			if (mc.equalsIgnoreCase(id) || mc.equalsIgnoreCase("minecraft:" + id)) return true;
		}
		return false;
	}

	/**
	 * Angle errors between the player's view and an aim.
	 *
	 * @param player the player
	 * @param aim    target aim
	 * @return {pitch error, yaw error scaled by cos(pitch)} in degrees
	 */
	private static double[] aimError(net.minecraft.world.entity.player.Player player, ArrowSolver.Aim aim) {
		double dPitch = aim.pitch() - player.getXRot();
		double dYaw = Mth.wrapDegrees(aim.yaw() - player.getYRot()) * Math.cos(Math.toRadians(aim.pitch()));
		return new double[]{dPitch, dYaw};
	}

	/**
	 * Updates the aim lock once per tick. Engages when the lock is on, you hold a lock item and aim
	 * within {@value #ON_TARGET_DEG}° of the prefire angle; releases when you switch items, the angle
	 * drifts more than {@value #LOCK_DRIFT_DEG}°, the "Unlock before spawn" time is reached, or there
	 * is no target. Never changes your view itself; clicking still works while locked.
	 */
	private static void updateAimLock() {
		var player = Minecraft.getInstance().player;
		boolean wasLocked = aimLocked;
		aimLocked = false;
		Settings s = Settings.INSTANCE;
		if (!s.aimlock || player == null) return;
		double release = s.aimlockrelease / 10.0;
		if (GolemTracker.stage == 5 && GolemTracker.stage5Start > 0
				&& SPAWN_DELAY - (System.currentTimeMillis() - GolemTracker.stage5Start) / 1000.0 <= release) {
			if (wasLocked) com.golemutils.util.Chat.prefixed("Aim lock released (Golem spawns in " + TextUtil.fixed(release, 1) + "s).");
			return;
		}
		if (GolemTracker.stage == 0 || GolemTracker.stage == GolemTracker.STAGE_SPAWNED || !holdingLockItem(player)) return;
		Vec3 target = liveTarget();
		if (target == null || horizontal(player.position(), target) > s.aimlockrange) return;
		ArrowSolver.Aim aim = ArrowSolver.solve(player.getEyePosition(), target);
		if (aim == null) return;
		double[] err = aimError(player, aim);
		double limit = wasLocked ? LOCK_DRIFT_DEG : ON_TARGET_DEG;
		aimLocked = Math.abs(err[0]) < limit && Math.abs(err[1]) < limit;
	}

	/**
	 * @param a a point
	 * @param b another point
	 * @return the horizontal distance between them
	 */
	private static double horizontal(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	/**
	 * The spawn point live aiming is for: the suggestions' location, else the current Golem location
	 * while its prefire spot is shown.
	 *
	 * @return the spawn point, or null
	 */
	private static Vec3 liveTarget() {
		if (suggestLoc != null) return SpawnRecorder.spawnPoint(suggestLoc);
		if (shown != null) return SpawnRecorder.spawnPoint(shown.location());
		return null;
	}

	/**
	 * Adds the shapes for this tick and refreshes the live aim. Must be called during the client tick,
	 * where vanilla collects per-tick gizmos.
	 */
	public static void tick() {
		Settings s = Settings.INSTANCE;
		ticks++;
		shown = computeShown();
		updateAimLock();
		if (shown != null) {
			outline(shown.pos().below(), s.prefirec); // highlight the block you stand on
			spotBlocked(shown);
		}

		PrefireFinder.Candidate c = currentSuggestion();
		if (c != null) {
			outline(c.feet().below(), SUGGEST_COLOR);
			if (s.prefirearc) drawArcs(c.aim().path(), SUGGEST_COLOR);
		}

		liveAim = null;
		liveEye = null;
		liveOutOfRange = false;
		Vec3 target = liveTarget();
		var player = Minecraft.getInstance().player;
		if (target == null || player == null || !s.prefireaim) return;
		cube(target, 0.5, SPAWN_COLOR);
		Vec3 eye = player.getEyePosition();
		if (Math.hypot(eye.x - target.x, eye.z - target.z) > LIVE_RANGE) return;
		liveEye = eye;
		liveAim = ArrowSolver.solve(eye, target);
		if (liveAim == null) {
			liveOutOfRange = true;
			return;
		}
		// The solver returns the same object while you don't move, so only re-check when it changes.
		if (liveAim != liveCheckedFor || ticks - liveCheckedAt >= RECHECK_TICKS) {
			liveBlocked = blockedArc(liveAim.path(), target);
			liveCheckedFor = liveAim;
			liveCheckedAt = ticks;
		}
		cube(eye.add(liveAim.direction().scale(POINTER_DISTANCE)), 0.3, AIM_COLOR);
		if (s.prefirearc) drawArcs(liveAim.path(), liveBlocked != null ? BAD : AIM_COLOR);
		if (liveBlocked != null) cube(liveBlocked, 0.4, BAD);
	}

	/**
	 * Checks an arc (and the side arrows' arcs when "Aim for all 3 Terminator arrows" is on) for blocks.
	 *
	 * @param path   the middle arrow's path
	 * @param target the Golem spawn point
	 * @return where it hits a block, or null if all arcs are clear
	 */
	private static Vec3 blockedArc(List<Vec3> path, Vec3 target) {
		var level = Minecraft.getInstance().level;
		if (level == null) return null;
		Vec3 hit = ArrowSolver.blockedAt(level, path, target, PrefireFinder.IGNORE_RADIUS);
		if (hit != null || !Settings.INSTANCE.prefirethreearrows || Settings.INSTANCE.prefirespread == 0) return hit;
		double deg = ArrowSolver.spreadDegrees();
		hit = ArrowSolver.blockedAt(level, ArrowSolver.sidePath(path, deg), target, PrefireFinder.IGNORE_RADIUS);
		return hit != null ? hit : ArrowSolver.blockedAt(level, ArrowSolver.sidePath(path, -deg), target, PrefireFinder.IGNORE_RADIUS);
	}

	/**
	 * Whether the arrow arc from the shown prefire spot hits a block, checked from that block (as if
	 * you stood on it). Cached; redone when the spot or spawn point changes or every few seconds.
	 *
	 * @param sh the shown spot
	 * @return true if the arc from there is blocked
	 */
	private static boolean spotBlocked(Shown sh) {
		Vec3 target = SpawnRecorder.spawnPoint(sh.location());
		if (target == null) return false;
		if (sh.pos().equals(spotCheckedPos) && target.equals(spotCheckedTarget) && ticks - spotCheckedAt < RECHECK_TICKS) {
			return spotBlocked;
		}
		Vec3 eye = new Vec3(sh.pos().getX() + 0.5, sh.pos().getY() + PrefireFinder.EYE, sh.pos().getZ() + 0.5);
		ArrowSolver.Aim aim = ArrowSolver.solve(eye, target);
		spotBlocked = aim != null && blockedArc(aim.path(), target) != null;
		spotCheckedPos = sh.pos();
		spotCheckedTarget = target;
		spotCheckedAt = ticks;
		return spotBlocked;
	}

	/**
	 * Draws the middle arrow's arc, plus the two side arrows' arcs (dimmer) when "Aim for all 3
	 * Terminator arrows" is on.
	 *
	 * @param path the middle arrow's predicted path
	 * @param argb color of the middle arc
	 */
	private static void drawArcs(List<Vec3> path, int argb) {
		drawPath(path, argb);
		if (!Settings.INSTANCE.prefirethreearrows || Settings.INSTANCE.prefirespread == 0) return;
		int side = (argb & 0x00FFFFFF) | 0x80000000;
		double deg = ArrowSolver.spreadDegrees();
		drawPath(ArrowSolver.sidePath(path, deg), side);
		drawPath(ArrowSolver.sidePath(path, -deg), side);
	}

	/**
	 * Draws an outlined, lightly filled block.
	 *
	 * @param pos  block
	 * @param argb outline color
	 */
	private static void outline(BlockPos pos, int argb) {
		if ((argb >>> 24) == 0) argb |= 0xFF000000;
		Gizmos.cuboid(pos, GizmoStyle.strokeAndFill(argb, 3f, fill(argb))).setAlwaysOnTop();
	}

	/**
	 * Draws a small filled cube around a point.
	 *
	 * @param center center
	 * @param size   edge length
	 * @param argb   color
	 */
	private static void cube(Vec3 center, double size, int argb) {
		double r = size / 2;
		Gizmos.cuboid(new AABB(center.x - r, center.y - r, center.z - r, center.x + r, center.y + r, center.z + r),
				GizmoStyle.strokeAndFill(argb, 2f, fill(argb))).setAlwaysOnTop();
	}

	private static int fill(int argb) {
		return (argb & 0x00FFFFFF) | 0x40000000;
	}

	/**
	 * Draws a predicted arrow path as connected lines (every second tick, to keep it light).
	 *
	 * @param path positions
	 * @param argb color
	 */
	private static void drawPath(List<Vec3> path, int argb) {
		for (int i = 2; i < path.size(); i += 2) {
			Gizmos.line(path.get(i - 2), path.get(i), argb, 2f).setAlwaysOnTop();
		}
		if (path.size() > 1 && path.size() % 2 == 0) {
			Gizmos.line(path.get(path.size() - 2), path.get(path.size() - 1), argb, 2f).setAlwaysOnTop();
		}
	}

	/**
	 * Draws the "PREFIRE" / "SUGGESTED" / "AIM" labels (called from the level render callback).
	 *
	 * @param ctx level render context
	 */
	public static void renderLabel(LevelRenderContext ctx) {
		Shown sh = shown;
		if (sh != null && Settings.INSTANCE.prefirelabel) {
			boolean blocked = spotBlocked && sh.pos().equals(spotCheckedPos);
			String text = (sh.auto() ? "PREFIRE (auto)" : "PREFIRE") + (blocked ? " - arc blocked!" : "");
			label(ctx, Vec3.atBottomCenterOf(sh.pos()).add(0, 1.3, 0), text, blocked ? BAD : Settings.INSTANCE.prefirec, true);
		}
		PrefireFinder.Candidate c = currentSuggestion();
		if (c != null) {
			label(ctx, Vec3.atBottomCenterOf(c.feet()).add(0, 1.3, 0), "SUGGESTED " + suggestionCounter(), SUGGEST_COLOR, true);
		}
		if (liveAim != null && liveEye != null) {
			label(ctx, liveEye.add(liveAim.direction().scale(POINTER_DISTANCE)).add(0, 0.45, 0), "AIM", AIM_COLOR, false);
		}
	}

	/**
	 * Draws a billboard label, visible through walls.
	 *
	 * @param ctx     level render context
	 * @param at      label position
	 * @param text    label text
	 * @param argb    text color
	 * @param scaling grow with distance so it stays readable far away
	 */
	private static void label(LevelRenderContext ctx, Vec3 at, String text, int argb, boolean scaling) {
		if ((argb >>> 24) == 0) argb |= 0xFF000000;
		Vec3 cam = ctx.levelState().cameraRenderState.pos;
		double distance = cam.distanceTo(at);
		float scale = (float) (scaling ? 0.025 * Math.max(1.0, distance / 8.0) : 0.02);

		Font font = Minecraft.getInstance().font;
		FormattedCharSequence seq = Component.literal(text).getVisualOrderText();
		PoseStack pose = ctx.poseStack();
		pose.pushPose();
		pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		pose.rotate(ctx.levelState().cameraRenderState.orientation);
		pose.scale(scale, -scale, scale);
		ctx.submitNodeCollector().submitText(pose, -font.width(seq) / 2f, -font.lineHeight / 2f, seq, false,
				Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT, argb, BACKGROUND, 0);
		pose.popPose();
	}

	/**
	 * Draws the aim helper and the Stage 5 timer under the crosshair (called from the HUD callback).
	 *
	 * @param g  GUI draw context
	 * @param mc the client
	 */
	public static void renderHud(GuiGraphicsExtractor g, Minecraft mc) {
		Settings s = Settings.INSTANCE;
		if (!s.overall || mc.player == null) return;
		Font font = mc.font;
		int x = g.guiWidth() / 2;
		int y = g.guiHeight() / 2 + 12;

		// The aim lock status and aim hint are movable HUD texts now (HudRenderer "aimlock", "aimhint").
		// Lines below start under them while they are still at their default spot, so nothing overlaps.
		for (String id : new String[]{"aimlock", "aimhint"}) {
			HudRenderer.Element e = HudRenderer.element(id);
			GolemData.Pos p = e.pos().get();
			if (HudRenderer.showing(e) && p.x == x && Math.abs(p.y - y) <= 10) {
				y = (int) Math.ceil(p.y + HudRenderer.height(font, e)) + 1;
			}
		}
		if (autoMissingSpawn != null) {
			centered(g, font, "No Golem spawn point for " + autoMissingSpawn + " yet (/golemutils prefire mark)", x, y, GRAY);
			y += 10;
		}

		if (s.prefiretimer && GolemTracker.stage == 5 && GolemTracker.stage5Start > 0 && shown != null) {
			double left = SPAWN_DELAY - (System.currentTimeMillis() - GolemTracker.stage5Start) / 1000.0;
			double shoot = s.prefireshoottime;
			if (left > shoot + RAGNAROCK_CAST) {
				centered(g, font, "Ragnarock in " + TextUtil.fixed(left - shoot - RAGNAROCK_CAST, 1) + "s", x, y, GRAY);
			} else if (left > shoot) {
				centered(g, font, "RAGNAROCK - shoot in " + TextUtil.fixed(left - shoot, 1) + "s", x, y, WARN);
			} else if (left > 0) {
				String extra = liveAim != null && left > liveAim.seconds() + 0.2 ? " (lands early)" : "";
				centered(g, font, "SHOOT! " + TextUtil.fixed(left, 1) + "s" + extra, x, y, BAD);
			}
		}
	}

	/**
	 * Builds the aim hint HUD text: how far to turn ("Aim ↑ ↓ → ←", or "Aim OK" in green), then the
	 * arrow flight time if that is on, or a red "Too far" line when the spawn can't be reached.
	 *
	 * @return the text with color codes, or null when there is nothing to show
	 */
	public static String aimHintText() {
		Settings s = Settings.INSTANCE;
		var player = Minecraft.getInstance().player;
		if (!s.prefireaim || player == null) return null;
		if (liveOutOfRange) return hex(BAD) + "Too far to reach the Golem spawn";
		ArrowSolver.Aim aim = liveAim;
		if (aim == null) return null;
		double dPitch = aim.pitch() - player.getXRot(); // negative = look further up
		double dYaw = Mth.wrapDegrees(aim.yaw() - player.getYRot()); // positive = turn right
		// Yaw matters less the steeper you look.
		double dYawEff = dYaw * Math.cos(Math.toRadians(aim.pitch()));
		boolean onTarget = Math.abs(dPitch) < ON_TARGET_DEG && Math.abs(dYawEff) < ON_TARGET_DEG;
		String text = onTarget ? hex(GOOD) + "Aim OK"
				: hex(AIM_COLOR) + "Aim " + (dPitch < 0 ? "↑" : "↓") + TextUtil.fixed(Math.abs(dPitch), 1) + "° "
						+ (dYaw > 0 ? "→" : "←") + TextUtil.fixed(Math.abs(dYawEff), 1) + "°";
		if (liveBlocked != null && aim == liveCheckedFor) text += "\n" + hex(BAD) + "Arc blocked! Move a bit or pick another spot";
		if (s.aimhintflight) text += "\nArrow flight " + TextUtil.fixed(aim.seconds(), 1) + "s";
		return text;
	}

	/**
	 * @param argb a color
	 * @return its "&amp;#rrggbb" code
	 */
	private static String hex(int argb) {
		return String.format("&#%06x", argb & 0xFFFFFF);
	}

	private static void centered(GuiGraphicsExtractor g, Font font, String text, int x, int y, int argb) {
		g.text(font, text, x - font.width(text) / 2, y, argb, true);
	}
}
