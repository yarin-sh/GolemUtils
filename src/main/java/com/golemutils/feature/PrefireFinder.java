package com.golemutils.feature;

import com.golemutils.config.Settings;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Suggests prefire spots around a recorded Golem spawn point. A candidate is a block you can stand
 * in (solid floor, two free blocks), a few blocks away from the spawn so it isn't in the crowd, from
 * which a steep arrow arc ({@link ArrowSolver}) reaches the spawn point without hitting blocks.
 * Candidates are ranked by how close they are to the preferred distance setting, then by height
 * difference and by how much floor surrounds them.
 *
 * <p>With "Aim for all 3 Terminator arrows" on, spots are also ranked by whether the two side
 * arrows (turned by the side arrow angle) land inside the Golem's hitbox, and their arcs must be
 * clear too. The hitbox is assumed to be an iron golem's (1.4 blocks wide); that is not confirmed.
 *
 * <p>This only looks at blocks the client has loaded; it knows nothing about other players.
 */
public final class PrefireFinder {
	private PrefireFinder() {}

	/** Player eye height when standing. */
	private static final double EYE = 1.62;
	/** How many suggestions to return at most. */
	private static final int MAX_RESULTS = 5;
	/** Suggestions must be at least this far apart (blocks). */
	private static final double MIN_SEPARATION = 3.0;
	/** Never suggest closer than this to the spawn point (horizontal blocks). */
	private static final double MIN_DISTANCE = 3.0;
	/** Blocks this close to the spawn point (the statue) don't block arrows in the check. */
	public static final double IGNORE_RADIUS = 2.5;
	/** Assumed Golem hitbox half width (iron golem: 1.4 / 2) minus a small safety margin. */
	public static final double SIDE_HIT_MAX = 0.6;
	/** Score penalty per block the side arrows land outside {@link #SIDE_HIT_MAX}. */
	private static final double SIDE_MISS_PENALTY = 6.0;

	/**
	 * One suggested spot.
	 *
	 * @param feet     the block the player's feet would be in
	 * @param distance horizontal distance to the spawn point
	 * @param score    ranking score (lower is better)
	 * @param aim      where to look from there
	 * @param allThree true if the side arrows should hit too (only when 3-arrow mode is on)
	 */
	public record Candidate(BlockPos feet, double distance, double score, ArrowSolver.Aim aim, boolean allThree) {}

	/**
	 * The furthest horizontal distance from which the side arrows still land inside the hitbox.
	 *
	 * @return distance in blocks (very large if the side angle is 0)
	 */
	public static double allThreeRange() {
		double sin = Math.sin(Math.toRadians(ArrowSolver.spreadDegrees()));
		return sin <= 1.0E-6 ? 1000 : SIDE_HIT_MAX / sin;
	}

	/**
	 * Finds the best prefire spots around a Golem spawn point.
	 *
	 * @param level  the loaded world
	 * @param target the Golem spawn point
	 * @return up to {@value #MAX_RESULTS} candidates, best first (empty if none were found)
	 */
	public static List<Candidate> find(ClientLevel level, Vec3 target) {
		return find(level, target, MAX_RESULTS);
	}

	/**
	 * A standable block with its ranking score, before the (expensive) arrow check.
	 *
	 * @param feet     feet block
	 * @param distance horizontal distance to the spawn point
	 * @param score    ranking score (lower is better)
	 */
	private record Spot(BlockPos feet, double distance, double score) {}

	/** Upper bound of arrow checks per search, so a search with few valid spots stays short. */
	private static final int MAX_CHECKS = 600;

	/**
	 * Finds the best prefire spots around a Golem spawn point. Standable blocks are ranked first
	 * (cheap), then arrow arcs are checked best-first until enough spots are found, so usually only a
	 * handful of arcs are simulated.
	 *
	 * @param level      the loaded world
	 * @param target     the Golem spawn point
	 * @param maxResults how many spots to return at most
	 * @return up to maxResults candidates, best first (empty if none were found)
	 */
	public static List<Candidate> find(ClientLevel level, Vec3 target, int maxResults) {
		boolean three = Settings.INSTANCE.prefirethreearrows;
		double sideRange = allThreeRange();
		int preferred = Settings.INSTANCE.prefiresuggestdistance;
		// Don't aim for a distance the side arrows can't hit from.
		if (three) preferred = (int) Math.max(MIN_DISTANCE, Math.min(preferred, Math.floor(sideRange)));
		double minDist = Math.max(MIN_DISTANCE, preferred - 4);
		int radius = preferred + 6;
		int cx = (int) Math.floor(target.x), cz = (int) Math.floor(target.z);
		int ty = (int) Math.floor(target.y);
		int minY = Math.max(level.getMinY() + 1, ty - 15), maxY = ty + 15;

		List<Spot> all = new ArrayList<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int x = cx + dx, z = cz + dz;
				double horizontal = Math.hypot(x + 0.5 - target.x, z + 0.5 - target.z);
				if (horizontal < minDist || horizontal > radius) continue;
				if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
				for (int y = minY; y <= maxY; y++) {
					pos.set(x, y, z);
					if (!standable(level, pos)) continue;
					double heightDiff = Math.abs(y + EYE - target.y);
					double score = Math.abs(horizontal - preferred)
							+ heightDiff * 0.3
							+ (4 - floorNeighbours(level, pos)) * 1.5;
						if (three) score += Math.max(0, ArrowSolver.sideOffset(horizontal) - SIDE_HIT_MAX) * SIDE_MISS_PENALTY;
					all.add(new Spot(pos.immutable(), horizontal, score));
				}
			}
		}

		all.sort(Comparator.comparingDouble(Spot::score));
		List<Candidate> picked = new ArrayList<>();
		int checks = 0;
		for (Spot c : all) {
			if (picked.size() >= maxResults || checks >= MAX_CHECKS) break;
			boolean tooClose = false;
			for (Candidate p : picked) {
				if (c.feet().distSqr(p.feet()) < MIN_SEPARATION * MIN_SEPARATION) {
					tooClose = true;
					break;
				}
			}
			if (tooClose) continue;
			checks++;
			Vec3 eye = new Vec3(c.feet().getX() + 0.5, c.feet().getY() + EYE, c.feet().getZ() + 0.5);
			ArrowSolver.Aim aim = ArrowSolver.solve(eye, target);
			if (aim == null || !ArrowSolver.pathClear(level, aim.path(), target, IGNORE_RADIUS)) continue;
			boolean allThree = false;
			if (three) {
				double side = ArrowSolver.spreadDegrees();
				// A blocked side arc is skipped only while the side arrows would hit; otherwise it doesn't matter.
				boolean sidesHit = ArrowSolver.sideOffset(c.distance()) <= SIDE_HIT_MAX;
				boolean sidesClear = ArrowSolver.pathClear(level, ArrowSolver.sidePath(aim.path(), side), target, IGNORE_RADIUS)
						&& ArrowSolver.pathClear(level, ArrowSolver.sidePath(aim.path(), -side), target, IGNORE_RADIUS);
				if (sidesHit && !sidesClear) continue;
				allThree = sidesHit;
			}
			picked.add(new Candidate(c.feet(), c.distance(), c.score(), aim, allThree));
		}
		return picked;
	}

	/**
	 * Whether a player can stand with their feet in this block.
	 *
	 * @param level the world
	 * @param feet  feet block
	 * @return true if the floor is solid and feet + head are free
	 */
	private static boolean standable(ClientLevel level, BlockPos feet) {
		if (!solid(level, feet.below())) return false;
		return free(level, feet) && free(level, feet.above());
	}

	/**
	 * Counts the standable blocks next to this one (N/E/S/W), to avoid edges.
	 *
	 * @param level the world
	 * @param feet  feet block
	 * @return 0..4
	 */
	private static int floorNeighbours(ClientLevel level, BlockPos feet) {
		int n = 0;
		BlockPos below = feet.below();
		if (solid(level, below.north()) && free(level, feet.north())) n++;
		if (solid(level, below.south()) && free(level, feet.south())) n++;
		if (solid(level, below.east()) && free(level, feet.east())) n++;
		if (solid(level, below.west()) && free(level, feet.west())) n++;
		return n;
	}

	private static boolean solid(ClientLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return !state.getCollisionShape(level, pos).isEmpty();
	}

	private static boolean free(ClientLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
	}
}
