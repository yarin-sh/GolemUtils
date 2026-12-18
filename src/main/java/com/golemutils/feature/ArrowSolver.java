package com.golemutils.feature;

import com.golemutils.config.Settings;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out where to look so a high, falling arrow lands on a point (the Golem spawn).
 *
 * <p>Uses Minecraft 1.8.9 arrow physics (Hypixel's mechanics are based on 1.8): every tick the arrow moves
 * by its velocity, then the velocity is multiplied by 0.99 and 0.05 is subtracted from the vertical
 * speed. The launch speed comes from the "Arrow speed" setting (3.0 = full-charge bow). The defaults were
 * measured with a Terminator on Hypixel (launch 3.00, landings matched 3.04), and the setting can still correct it.
 * Always picks the steep (high) arc, which keeps arrows in the air the longest.
 */
public final class ArrowSolver {
	private ArrowSolver() {}

	private static final double DRAG = 0.99;
	private static final double GRAVITY = 0.05;
	/** Minecraft 1.8.9 arrow physics spawn arrows 0.1 below the eyes. */
	public static final double ARROW_Y_OFFSET = -0.1;
	/** Steepest angle we use (straight up would make the yaw meaningless). */
	private static final double MAX_ANGLE = 89.5;
	/** Give up after this many ticks (30 s). */
	private static final int MAX_TICKS = 600;

	/**
	 * A solution.
	 *
	 * @param yaw    Minecraft yaw in degrees (as F3 shows it)
	 * @param pitch  Minecraft pitch in degrees (negative = looking up)
	 * @param ticks  flight time in ticks until the arrow reaches the target
	 * @param path   predicted arrow positions, one per tick, from launch to the target
	 */
	public record Aim(float yaw, float pitch, double ticks, List<Vec3> path) {
		/**
		 * @return the direction to look in as a unit vector
		 */
		public Vec3 direction() {
			return Vec3.directionFromRotation(pitch, yaw);
		}

		/**
		 * @return flight time in seconds
		 */
		public double seconds() {
			return ticks / 20.0;
		}
	}

	/**
	 * @return the launch speed in blocks per tick from the settings
	 */
	public static double speed() {
		return Settings.INSTANCE.prefirearrowspeed / 10.0;
	}

	/**
	 * Solves the steep arc from an eye position to a target.
	 *
	 * @param eye    shooter eye position
	 * @param target point the arrow should fall onto
	 * @return the aim, or null if the target is out of range
	 */
	public static Aim solve(Vec3 eye, Vec3 target) {
		double speed = speed();
		// Same question as last time (e.g. HUD and aim lock in one tick): reuse the answer.
		if (eye.equals(lastEye) && target.equals(lastTarget) && speed == lastSpeed) return lastAim;
		Aim aim = solveUncached(eye, target, speed);
		lastEye = eye;
		lastTarget = target;
		lastSpeed = speed;
		lastAim = aim;
		return aim;
	}

	// Last solve, for reuse.
	private static Vec3 lastEye, lastTarget;
	private static double lastSpeed;
	private static Aim lastAim;
	// Longest-reach angle for the last (height difference, speed); it doesn't depend on distance.
	private static double peakDy = Double.NaN, peakSpeed, peakAngle, peakRange;

	/**
	 * Solves without the last-result cache.
	 *
	 * @param eye    shooter eye position
	 * @param target point the arrow should fall onto
	 * @param speed  launch speed (blocks/tick)
	 * @return the aim, or null if the target is out of range
	 */
	private static Aim solveUncached(Vec3 eye, Vec3 target, double speed) {
		Vec3 start = eye.add(0, ARROW_Y_OFFSET, 0);
		double dx = target.x - start.x, dz = target.z - start.z;
		double h = Math.sqrt(dx * dx + dz * dz);
		double dy = target.y - start.y;

		// Find the angle with the longest reach; above it, reach shrinks as the angle grows.
		// Keyed by height difference rounded to 1 cm, so many spots at one height share it.
		double dyKey = Math.round(dy * 100) / 100.0;
		if (dyKey != peakDy || speed != peakSpeed) {
			double angleMax = MAX_ANGLE, rangeMax = -1;
			for (double a = 15; a <= MAX_ANGLE; a += 0.5) {
				double r = range(a, speed, dyKey)[0];
				if (r > rangeMax) {
					rangeMax = r;
					angleMax = a;
				}
			}
			peakDy = dyKey;
			peakSpeed = speed;
			peakAngle = angleMax;
			peakRange = rangeMax;
		}
		double bestAngle = peakAngle, bestRange = peakRange;
		if (bestRange < h) return null;

		double angle;
		if (range(MAX_ANGLE, speed, dy)[0] >= h) {
			angle = MAX_ANGLE; // target (almost) straight above/below: as steep as we go
		} else {
			double lo = bestAngle, hi = MAX_ANGLE; // range(lo) >= h > range(hi)
			for (int i = 0; i < 40; i++) {
				double mid = (lo + hi) / 2;
				if (range(mid, speed, dy)[0] >= h) lo = mid;
				else hi = mid;
			}
			angle = lo;
		}

		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -angle;
		Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
		List<Vec3> path = simulate(start, dir.scale(speed), target.y, h);
		double ticks = range(angle, speed, dy)[1];
		return new Aim(yaw, pitch, ticks, path);
	}

	/**
	 * Simulates a shot in the vertical plane and measures where it falls through a height.
	 *
	 * @param angle degrees above horizontal
	 * @param speed launch speed (blocks/tick)
	 * @param dy    target height relative to the launch point
	 * @return {horizontal distance, ticks} at the moment the falling arrow passes dy; {-1, -1} if it never does
	 */
	private static double[] range(double angle, double speed, double dy) {
		double rad = Math.toRadians(angle);
		double x = 0, y = 0, vx = speed * Math.cos(rad), vy = speed * Math.sin(rad);
		for (int t = 1; t <= MAX_TICKS; t++) {
			double px = x, py = y;
			x += vx;
			y += vy;
			vx *= DRAG;
			vy *= DRAG;
			vy -= GRAVITY;
			if (y <= dy && py > dy && y < py) {
				double f = (py - dy) / (py - y);
				return new double[]{px + (x - px) * f, t - 1 + f};
			}
		}
		return new double[]{-1, -1};
	}

	/**
	 * Predicts the arrow positions tick by tick until it falls to the target height.
	 *
	 * @param start    launch position
	 * @param velocity launch velocity
	 * @param targetY  target height
	 * @param maxDist  stop once this horizontal distance is passed (safety)
	 * @return positions including the start
	 */
	private static List<Vec3> simulate(Vec3 start, Vec3 velocity, double targetY, double maxDist) {
		List<Vec3> path = new ArrayList<>();
		Vec3 p = start, v = velocity;
		path.add(p);
		for (int t = 0; t < MAX_TICKS; t++) {
			Vec3 next = p.add(v);
			v = v.scale(DRAG).subtract(0, GRAVITY, 0);
			if (next.y <= targetY && next.y < p.y) {
				double f = (p.y - targetY) / (p.y - next.y);
				path.add(p.add(next.subtract(p).scale(f)));
				break;
			}
			path.add(next);
			p = next;
			if (Math.hypot(p.x - start.x, p.z - start.z) > maxDist + 5) break;
		}
		return path;
	}

	/**
	 * @return the side arrow angle from the settings, in degrees
	 */
	public static double spreadDegrees() {
		return Settings.INSTANCE.prefirespread / 10.0;
	}

	/**
	 * Predicts a side arrow's path: the same arc turned around the vertical line through the launch
	 * point (a side arrow has the same pitch and speed, only a different yaw).
	 *
	 * @param path    the middle arrow's path (first point = launch point)
	 * @param degrees yaw offset of the side arrow
	 * @return the side arrow's path
	 */
	public static List<Vec3> sidePath(List<Vec3> path, double degrees) {
		if (path.isEmpty()) return path;
		Vec3 o = path.get(0);
		double rad = Math.toRadians(degrees), cos = Math.cos(rad), sin = Math.sin(rad);
		List<Vec3> out = new ArrayList<>(path.size());
		for (Vec3 p : path) {
			double dx = p.x - o.x, dz = p.z - o.z;
			out.add(new Vec3(o.x + dx * cos - dz * sin, p.y, o.z + dx * sin + dz * cos));
		}
		return out;
	}

	/**
	 * How far sideways the side arrows land from the middle one at a horizontal distance.
	 *
	 * @param horizontal horizontal distance from launch to target
	 * @return sideways offset in blocks
	 */
	public static double sideOffset(double horizontal) {
		return horizontal * Math.sin(Math.toRadians(spreadDegrees()));
	}

	/**
	 * @return the safety margin around the arc from the settings, in blocks
	 */
	public static double margin() {
		return Settings.INSTANCE.prefireclearance / 10.0;
	}

	/**
	 * Checks that no block is in the way of the predicted path, keeping the margin setting free
	 * around it (above, below and to both sides), so a slightly-off shot doesn't clip a ceiling.
	 * Blocks within {@code ignoreRadius} of the target (e.g. the statue the Golem rises from) don't count.
	 *
	 * @param level        the world
	 * @param path         predicted arrow positions
	 * @param target       the target point
	 * @param ignoreRadius radius around the target where hits are ignored
	 * @return true if the path is clear
	 */
	public static boolean pathClear(Level level, List<Vec3> path, Vec3 target, double ignoreRadius) {
		return blockedAt(level, path, target, ignoreRadius) == null;
	}

	/**
	 * Finds the first block in the way of the predicted path (see {@link #pathClear}). The exact arc
	 * is checked first; the margin lines are only checked when it is clear. Margin hits within 1.5
	 * blocks of the launch point are ignored, since they are just the walls around where you stand.
	 *
	 * @param level        the world
	 * @param path         predicted arrow positions
	 * @param target       the target point
	 * @param ignoreRadius radius around the target where hits are ignored
	 * @return where the arrow would hit a block, or null if the path is clear
	 */
	public static Vec3 blockedAt(Level level, List<Vec3> path, Vec3 target, double ignoreRadius) {
		if (path.size() < 2) return null;
		Vec3 hit = firstHit(level, path, Vec3.ZERO, target, ignoreRadius, null, 0);
		if (hit != null) return hit;
		double m = margin();
		if (m <= 0) return null;
		Vec3 start = path.get(0), end = path.get(path.size() - 1);
		double hx = end.x - start.x, hz = end.z - start.z, len = Math.hypot(hx, hz);
		// Sideways = horizontal and at right angles to the shot (any horizontal direction if it goes straight up).
		Vec3 side = len < 1.0E-6 ? new Vec3(m, 0, 0) : new Vec3(-hz / len * m, 0, hx / len * m);
		for (Vec3 offset : new Vec3[]{new Vec3(0, m, 0), new Vec3(0, -m, 0), side, side.scale(-1)}) {
			hit = firstHit(level, path, offset, target, ignoreRadius, start, 1.5);
			if (hit != null) return hit;
		}
		return null;
	}

	/**
	 * Follows the path moved by an offset and returns the first block hit.
	 *
	 * @param level        the world
	 * @param path         predicted arrow positions
	 * @param offset       how far to move every point
	 * @param target       the target point
	 * @param ignoreRadius radius around the target where hits are ignored
	 * @param start        launch point, or null to not ignore hits near it
	 * @param startRadius  radius around the launch point where hits are ignored
	 * @return the hit position, or null if nothing is hit
	 */
	private static Vec3 firstHit(Level level, List<Vec3> path, Vec3 offset, Vec3 target, double ignoreRadius,
			Vec3 start, double startRadius) {
		for (int i = 1; i < path.size(); i++) {
			Vec3 a = path.get(i - 1).add(offset), b = path.get(i).add(offset);
			BlockHitResult hit = level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER,
					ClipContext.Fluid.NONE, CollisionContext.empty()));
			if (hit.getType() == HitResult.Type.MISS) continue;
			Vec3 at = hit.getLocation();
			if (at.distanceTo(target) <= ignoreRadius) continue;
			if (start != null && at.distanceTo(start) <= startRadius) continue;
			return at;
		}
		return null;
	}
}
