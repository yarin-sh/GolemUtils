package com.golemutils.feature;

import com.golemutils.config.Settings;
import com.golemutils.data.GolemData;
import com.golemutils.util.Chat;
import com.golemutils.util.TextUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Records where the Golem appears for each statue location. This is the
 * point prefire arrows are aimed at.
 *
 * <p>Automatic: when the "End Stone Protector" name tag shows up shortly after Stage 5, the mob under
 * it is located and the center of its hitbox is saved, once per statue (only if nothing is saved
 * yet). Manual: {@link #mark(String)} saves the point you are looking at.
 *
 * <p>Only reads what the client already sees; nothing is sent to the server.
 */
public final class SpawnRecorder {
	private SpawnRecorder() {}

	/** Only trust a sighting this soon after Stage 5 started (spawn is ~20 s after). */
	private static final long MAX_AFTER_STAGE5_MS = 30_000;

	/** Whether this spawn was already handled. */
	private static boolean handled;

	/** Forgets the current spawn (new lobby or the Golem died). */
	public static void reset() {
		handled = false;
	}

	/** Called every client tick; records the spawn point when the Golem appears. */
	public static void tick() {
		Settings s = Settings.INSTANCE;
		if (handled || !s.overall || !s.prefireautorecord || !GolemTracker.active()) return;
		String name = GolemTracker.lastSpotLoc;
		if (name == null || GolemData.INSTANCE.golemSpawns.containsKey(name)) return;
		long since = System.currentTimeMillis() - GolemTracker.stage5Start;
		if (GolemTracker.stage5Start == 0 || since > MAX_AFTER_STAGE5_MS) return;

		ArmorStand stand = GolemTracker.golemStand();
		if (stand != null) {
			handled = true;
			Entity mob = mobUnder(stand);
			Vec3 point;
			String how;
			if (mob != null) {
				AABB box = mob.getBoundingBox();
				point = box.getCenter();
				how = "center of the " + mob.getType().getDescription().getString() + " hitbox";
			} else {
				point = stand.position().add(0, -1.0, 0);
				how = "1 block under its name tag (no mob found under it)";
			}
			save(name, point);
			Chat.prefixed("Recorded the Golem spawn point for &e" + name + "&6 at &e" + fmt(point) + "&6 (" + how
					+ "). Use &e/golemutils prefire mark&6 to correct it.");
			return;
		}
	}

	/**
	 * Finds the Golem mob under its name tag: an iron golem if there is one, otherwise the largest
	 * other living entity close below the name tag.
	 *
	 * @param stand the name tag armor stand
	 * @return the mob, or null if none was found
	 */
	private static Entity mobUnder(ArmorStand stand) {
		var level = Minecraft.getInstance().level;
		if (level == null) return null;
		AABB area = new AABB(stand.getX() - 3, stand.getY() - 8, stand.getZ() - 3,
				stand.getX() + 3, stand.getY() + 1, stand.getZ() + 3);
		Entity best = null;
		double bestSize = 0;
		for (Entity e : level.getEntities(stand, area)) {
			if (e instanceof IronGolem) return e;
			if (!(e instanceof LivingEntity) || e instanceof ArmorStand || e instanceof Player) continue;
			double size = e.getBbHeight() * e.getBbWidth();
			if (size > bestSize) {
				bestSize = size;
				best = e;
			}
		}
		return best;
	}

	/**
	 * Saves the point you are looking at (or your eye position if you look at nothing) as the Golem
	 * spawn point for a location.
	 *
	 * @param name statue location name
	 * @return the saved point, or null if there is no player
	 */
	public static Vec3 mark(String name) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return null;
		HitResult hit = mc.hitResult;
		Vec3 point = hit instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK
				? b.getLocation()
				: mc.player.getEyePosition();
		save(name, point);
		return point;
	}

	/**
	 * Stores a spawn point and writes the data file.
	 *
	 * @param name  statue location name
	 * @param point spawn point
	 */
	private static void save(String name, Vec3 point) {
		GolemData.INSTANCE.golemSpawns.put(name, new double[]{round(point.x), round(point.y), round(point.z)});
		GolemData.save();
		PrefireRenderer.clearAuto();
	}

	/**
	 * Returns the saved spawn point for a location.
	 *
	 * @param name statue location name
	 * @return the point, or null if none is saved
	 */
	public static Vec3 spawnPoint(String name) {
		if (name == null) return null;
		double[] p = GolemData.INSTANCE.golemSpawns.get(name);
		return p == null || p.length != 3 ? null : new Vec3(p[0], p[1], p[2]);
	}

	/**
	 * Formats a point as "x, y, z" with one decimal.
	 *
	 * @param p the point
	 * @return text
	 */
	public static String fmt(Vec3 p) {
		return TextUtil.fixed(p.x, 1) + ", " + TextUtil.fixed(p.y, 1) + ", " + TextUtil.fixed(p.z, 1);
	}

	private static double round(double v) {
		return Math.round(v * 100) / 100.0;
	}
}
