package com.golemutils.feature;

import com.golemutils.config.Settings;
import com.golemutils.util.Chat;
import com.golemutils.util.TextUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Measures your real arrows so the prefire aim can use real numbers instead of guesses.
 *
 * <p>While it is on ({@code /golemutils prefire calibrate}) it watches arrows you shoot and records:
 * <ul>
 *   <li>launch speed, from the arrow's starting velocity (sent by the server when it spawns);</li>
 *   <li>the angle of each arrow compared to where you looked (the Terminator's 3-arrow spread);</li>
 *   <li>how high the arrow starts compared to your eyes;</li>
 *   <li>where it landed compared to the 1.8.9 physics prediction, and which speed would explain the
 *       real landing point.</li>
 * </ul>
 *
 * <p>Read-only: it only looks at arrow entities your client already has and never sends anything.
 * Client positions of flying arrows are partly the client's own simulation, so a landing point is
 * only trusted after the arrow has rested for a while (the server corrects its position by then).
 */
public final class ArrowCalibrator {
	private ArrowCalibrator() {}

	private static final double DRAG = 0.99;
	private static final double GRAVITY = 0.05;
	/** Arrows older than this (ticks) when first seen are not new shots. */
	private static final int MAX_AGE_WHEN_SEEN = 5;
	/** Without a known owner, a new arrow's worked-back launch point must be this close to your eyes. */
	private static final double OWN_RADIUS = 2.5;
	/** A new shot must leave at least this fast (blocks/tick); a full-power bow is about 3. */
	private static final double MIN_SHOT_SPEED = 1.5;
	/** A new shot must fly within this many degrees of where you look (side arrows are ~5.5°). */
	private static final double MAX_SHOT_ANGLE = 20.0;
	/** How many ticks back to search for the launch (the client sees arrows a few ticks late). */
	private static final int MAX_BACK_STEPS = 10;
	/** Arrows launched within this many ticks and this close together belong to the same shot. */
	private static final int VOLLEY_TICKS = 1;
	private static final double VOLLEY_DISTANCE = 1.5;
	/** Two arrows of one shot closer than this in direction (degrees) and speed are the same arrow seen twice. */
	private static final double DUPLICATE_DEG = 0.5;
	private static final double DUPLICATE_SPEED = 0.1;
	/** An arrow that hasn't moved for this many ticks has landed. */
	private static final int REST_TICKS = 30;
	/** Stop following an arrow after this many ticks. */
	private static final int MAX_TRACK_TICKS = 600;
	/** Landing points from shorter flights are too close to judge speed. */
	private static final int MIN_FLIGHT_TICKS = 15;

	/**
	 * One arrow being followed.
	 */
	private static final class Track {
		/** Volley number (arrows shot in the same tick share it). */
		int volley;
		/** Launch point and velocity, worked back to the moment it was shot. */
		Vec3 start, velocity;
		/** Your eye position and view angles when it was first seen. */
		Vec3 eye;
		float yaw, pitch;
		/** Last position and the client's velocity for the arrow last tick. */
		Vec3 last, vel;
		/** Ticks followed, ticks without moving, ticks spent moving. */
		int age, still, moving;
		/** Whether the arrow was falling the last time it moved. */
		boolean falling;
		/** How far the launch point worked back from the arrow is from where arrows should start. */
		double launchMiss;
		/** Why there is no landing point (for the chat line), or null. */
		String noLanding;
		/** While lost: where 1.8.9 physics says it is now, its velocity, and when it vanished. */
		Vec3 simPos, simVel;
		long lostAt;
	}

	/**
	 * A measured arrow.
	 *
	 * @param volley     volley number
	 * @param speed      launch speed (blocks/tick)
	 * @param dYaw       arrow direction minus your yaw, degrees (positive = right)
	 * @param dPitch     arrow pitch minus your pitch, degrees (negative = higher)
	 * @param launchMiss distance between the worked-back launch point and where arrows should start
	 *                   (0.1 below your eyes), blocks; small means the launch speed is trustworthy
	 * @param rangeError real landing distance minus the predicted one (blocks, positive = long), or NaN
	 * @param fitSpeed   speed that makes the prediction match the landing point, or NaN
	 * @param noLanding  why there is no landing point, or null
	 */
	private record Shot(int volley, double speed, double dYaw, double dPitch, double launchMiss, double rangeError,
			double fitSpeed, String noLanding) {}

	/**
	 * A shot: arrows launched at (almost) the same tick from (almost) the same point.
	 *
	 * @param id         volley number
	 * @param launchTick tick the arrows were launched (worked back)
	 * @param launchPos  launch point of the first arrow
	 * @param velocities launch velocities of its arrows so far, to spot duplicates
	 */
	private record Volley(int id, long launchTick, Vec3 launchPos, List<Vec3> velocities) {}

	private static boolean active;
	private static int volleys;
	private static long tickNo;
	/** Recent shots, newest last, for grouping arrows into shots. */
	private static final List<Volley> recentVolleys = new ArrayList<>();
	private static final Map<Integer, Track> tracks = new HashMap<>();
	/**
	 * Arrows that vanished mid-air. Very high arrows can leave the area the server shows you and get
	 * sent again later as a new entity, so they are kept for a while and matched up when they return.
	 */
	private static final List<Track> lost = new ArrayList<>();
	/** How long a vanished arrow is kept waiting to come back (ticks). */
	private static final int LOST_TICKS = 120;
	/** A returning arrow must be this close to where the lost one should be (blocks). */
	private static final double RESUME_RADIUS = 3.0;
	private static final Set<Integer> seen = new HashSet<>();
	private static final List<Shot> shots = new ArrayList<>();
	/** Finished arrows per volley, kept until the whole volley is done. */
	private static final Map<Integer, List<Shot>> pending = new HashMap<>();

	/**
	 * @return true while calibration is recording
	 */
	public static boolean active() {
		return active;
	}

	/**
	 * @return number of volleys recorded so far
	 */
	public static int volleys() {
		return (int) shots.stream().mapToInt(Shot::volley).distinct().count();
	}

	/**
	 * Starts or stops recording. Stopping prints the summary.
	 *
	 * @return true if recording is now on
	 */
	public static boolean toggle() {
		active = !active;
		tracks.clear();
		lost.clear();
		seen.clear();
		pending.clear();
		recentVolleys.clear();
		if (!active) summary();
		return active;
	}

	/** Forgets all measurements. */
	public static void reset() {
		shots.clear();
		pending.clear();
		tracks.clear();
		lost.clear();
		seen.clear();
		recentVolleys.clear();
		volleys = 0;
	}

	/** Stops following arrows (world change); measurements are kept. */
	public static void clearTracks() {
		tracks.clear();
		lost.clear();
		seen.clear();
		pending.clear();
	}

	/** Called every client tick: picks up new arrows you shot and follows them until they land. */
	public static void tick() {
		if (!active) return;
		Minecraft mc = Minecraft.getInstance();
		var level = mc.level;
		Player player = mc.player;
		if (level == null || player == null) return;
		tickNo++;
		advanceLost(level);

		Set<Integer> present = new HashSet<>();
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof AbstractArrow arrow)) continue;
			int id = arrow.getId();
			present.add(id);
			Track t = tracks.get(id);
			if (t == null) {
				if (seen.add(id) && !resume(arrow)) startTrack(arrow, player);
				continue;
			}
			follow(t, arrow.position(), arrow.getDeltaMovement());
			if (t.still >= REST_TICKS || t.age >= MAX_TRACK_TICKS) finish(id, t, true);
		}
		// Arrows that disappeared (Hypixel often removes them when they land): it landed if it had
		// stopped, or if it was falling with a block right in front of it.
		for (var it = tracks.entrySet().iterator(); it.hasNext(); ) {
			var en = it.next();
			if (present.contains(en.getKey())) continue;
			it.remove();
			Track t = en.getValue();
			boolean landed = t.still >= 1 || hitGroundAhead(level, t);
			if (landed) {
				record(t, true);
			} else {
				// Maybe it only left your view; wait for it to come back.
				t.simPos = t.last;
				t.simVel = t.vel;
				t.lostAt = tickNo;
				lost.add(t);
			}
		}
		seen.retainAll(present);
	}

	/**
	 * Starts following an arrow if it is a new one of yours.
	 *
	 * @param arrow  the arrow
	 * @param player you
	 */
	private static void startTrack(AbstractArrow arrow, Player player) {
		if (arrow.tickCount > MAX_AGE_WHEN_SEEN) return;
		// The client sees an arrow a few ticks after the server shot it, and its own tick counter
		// doesn't say how many. So step the arrow backwards (reverse 1.8.9 physics: undo gravity,
		// undo drag, undo the move) and take the step that comes closest to where arrows start.
		Vec3 eye = player.getEyePosition();
		Vec3 launchRef = eye.add(0, ArrowSolver.ARROW_Y_OFFSET, 0);
		Vec3 v = arrow.getDeltaMovement();
		Vec3 p = arrow.position();
		Vec3 bestV = v, bestP = p;
		int bestSteps = 0;
		double best = p.distanceTo(launchRef);
		for (int i = 1; i <= MAX_BACK_STEPS; i++) {
			v = new Vec3(v.x / DRAG, (v.y + GRAVITY) / DRAG, v.z / DRAG);
			p = p.subtract(v);
			double d = p.distanceTo(launchRef);
			if (d < best) {
				best = d;
				bestV = v;
				bestP = p;
				bestSteps = i;
			}
		}
		v = bestV;
		p = bestP;
		Entity owner = arrow.getOwner();
		// Must start at your eyes even when the owner is known: an arrow sent again mid-flight
		// (see lost) also has you as owner but can't be traced back to you.
		boolean mine = best < OWN_RADIUS && (owner == player || owner == null);
		if (!mine || v.length() < MIN_SHOT_SPEED) return;
		// A real shot flies roughly where you look. Arrows falling back down past your head (steep
		// shots land near you) can also trace back to your eyes, but they point the wrong way.
		double cos = v.normalize().dot(player.getLookAngle());
		if (Math.toDegrees(Math.acos(Mth.clamp(cos, -1, 1))) > MAX_SHOT_ANGLE) return;

		Volley volley = volleyFor(tickNo - bestSteps, p, v);
		if (volley == null) return; // the same arrow seen a second time (e.g. sent again by the server)

		Track t = new Track();
		t.volley = volley.id();
		t.start = p;
		t.velocity = v;
		t.eye = eye;
		t.yaw = player.getYRot();
		t.pitch = player.getXRot();
		t.launchMiss = best;
		t.last = arrow.position();
		t.vel = arrow.getDeltaMovement();
		tracks.put(arrow.getId(), t);
	}

	/**
	 * Moves every lost arrow one tick along its predicted path, and gives up on the ones that have
	 * been gone too long or fell out of the world.
	 *
	 * @param level the world
	 */
	private static void advanceLost(net.minecraft.world.level.Level level) {
		for (var it = lost.iterator(); it.hasNext(); ) {
			Track t = it.next();
			t.simPos = t.simPos.add(t.simVel);
			t.simVel = new Vec3(t.simVel.x * DRAG, t.simVel.y * DRAG - GRAVITY, t.simVel.z * DRAG);
			if (tickNo - t.lostAt > LOST_TICKS || t.simPos.y < level.getMinY()) {
				it.remove();
				t.noLanding = "vanished in the air (hit a mob, or left your view and didn't come back)";
				record(t, false);
			}
		}
	}

	/**
	 * If a new arrow is a lost one coming back (it is where the lost arrow should be by now),
	 * continues following it under its new entity id.
	 *
	 * @param arrow the new arrow
	 * @return true if it was matched to a lost arrow
	 */
	private static boolean resume(AbstractArrow arrow) {
		Vec3 pos = arrow.position();
		Track best = null;
		double bestDist = RESUME_RADIUS;
		for (Track t : lost) {
			double d = t.simPos.distanceTo(pos);
			if (d < bestDist) {
				bestDist = d;
				best = t;
			}
		}
		if (best == null) return false;
		lost.remove(best);
		best.last = pos;
		best.vel = arrow.getDeltaMovement();
		best.still = 0;
		tracks.put(arrow.getId(), best);
		return true;
	}

	/**
	 * Finds the shot an arrow belongs to (same launch tick and point), or starts a new one.
	 *
	 * @param launchTick worked-back launch tick
	 * @param launchPos  worked-back launch point
	 * @param velocity   launch velocity
	 * @return the shot, or null if this arrow duplicates one already in it
	 */
	private static Volley volleyFor(long launchTick, Vec3 launchPos, Vec3 velocity) {
		for (Volley vl : recentVolleys) {
			if (Math.abs(vl.launchTick() - launchTick) > VOLLEY_TICKS || vl.launchPos().distanceTo(launchPos) > VOLLEY_DISTANCE) continue;
			for (Vec3 o : vl.velocities()) {
				double cos = o.normalize().dot(velocity.normalize());
				double deg = Math.toDegrees(Math.acos(Mth.clamp(cos, -1, 1)));
				if (deg < DUPLICATE_DEG && Math.abs(o.length() - velocity.length()) < DUPLICATE_SPEED) return null;
			}
			vl.velocities().add(velocity);
			return vl;
		}
		Volley vl = new Volley(++volleys, launchTick, launchPos, new ArrayList<>(List.of(velocity)));
		recentVolleys.add(vl);
		if (recentVolleys.size() > 10) recentVolleys.remove(0);
		return vl;
	}

	/**
	 * Updates an arrow's movement state.
	 *
	 * @param t   the track
	 * @param pos its position this tick
	 * @param vel the client's velocity for it this tick
	 */
	private static void follow(Track t, Vec3 pos, Vec3 vel) {
		t.age++;
		Vec3 d = pos.subtract(t.last);
		if (d.lengthSqr() < 1.0E-6) {
			t.still++;
		} else {
			// Moving again after resting means the server corrected it; wait for it to settle.
			t.still = 0;
			t.moving++;
			t.falling = d.y < 0;
		}
		t.last = pos;
		t.vel = vel;
	}

	/**
	 * Checks whether a vanished arrow was about to hit a block; if so its landing point is set to
	 * where it would have hit.
	 *
	 * @param level the world
	 * @param t     the track
	 * @return true if a block was right in front of the falling arrow
	 */
	private static boolean hitGroundAhead(net.minecraft.world.level.Level level, Track t) {
		if (!t.falling || t.vel == null) return false;
		Vec3 from = t.last, to = t.last.add(t.vel.scale(2.0));
		var hit = level.clip(new net.minecraft.world.level.ClipContext(from, to,
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
				net.minecraft.world.phys.shapes.CollisionContext.empty()));
		if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return false;
		t.last = hit.getLocation();
		return true;
	}

	/**
	 * Stops following an arrow and records it.
	 *
	 * @param id     entity id
	 * @param t      the track
	 * @param landed whether its final position is a real landing point
	 */
	private static void finish(int id, Track t, boolean landed) {
		tracks.remove(id);
		record(t, landed && t.still >= REST_TICKS);
	}

	/**
	 * Turns a finished track into a {@link Shot}, and prints the volley once all its arrows are done.
	 *
	 * @param t      the track
	 * @param landed whether its final position is a real landing point
	 */
	private static void record(Track t, boolean landed) {
		Vec3 v = t.velocity;
		double speed = v.length();
		double yaw = Math.toDegrees(Math.atan2(-v.x, v.z));
		double pitch = -Math.toDegrees(Math.asin(Mth.clamp(v.y / speed, -1, 1)));
		double rangeError = Double.NaN, fitSpeed = Double.NaN;
		if (landed && !(t.falling && t.moving >= MIN_FLIGHT_TICKS)) t.noLanding = "flight too short";
		if (landed && t.falling && t.moving >= MIN_FLIGHT_TICKS) {
			Vec3 land = t.last;
			double dy = land.y - t.start.y;
			double actual = Math.hypot(land.x - t.start.x, land.z - t.start.z);
			double angle = Math.toDegrees(Math.atan2(v.y, Math.hypot(v.x, v.z)));
			double predicted = range(angle, speed, dy);
			if (predicted > 0) {
				rangeError = actual - predicted;
				fitSpeed = fitSpeed(angle, dy, actual);
			} else {
				t.noLanding = "landing doesn't fit the model";
			}
		}
		Shot s = new Shot(t.volley, speed, Mth.wrapDegrees(yaw - t.yaw), pitch - t.pitch, t.launchMiss, rangeError, fitSpeed,
				t.noLanding);
		shots.add(s);
		pending.computeIfAbsent(t.volley, k -> new ArrayList<>()).add(s);
		boolean volleyDone = tracks.values().stream().noneMatch(o -> o.volley == t.volley)
				&& lost.stream().noneMatch(o -> o.volley == t.volley);
		if (volleyDone) announce(pending.remove(t.volley));
	}

	/**
	 * Prints one volley's measurements.
	 *
	 * @param list the volley's arrows
	 */
	private static void announce(List<Shot> list) {
		if (list == null || list.isEmpty()) return;
		list.sort((a, b) -> Double.compare(a.dYaw, b.dYaw));
		StringBuilder sb = new StringBuilder("&eShot " + volleys() + "&6 (" + list.size() + " arrow" + (list.size() == 1 ? "" : "s") + "): speed &e");
		sb.append(TextUtil.fixed(median(list.stream().mapToDouble(Shot::speed).toArray()), 2)).append("&6, angles &e");
		List<String> angles = new ArrayList<>();
		for (Shot s : list) angles.add(signed(s.dYaw, 1) + "°");
		sb.append(String.join(" / ", angles));
		double[] errs = list.stream().mapToDouble(Shot::rangeError).filter(d -> !Double.isNaN(d)).toArray();
		if (errs.length > 0) {
			double e = median(errs);
			sb.append("&6, landed &e").append(TextUtil.fixed(Math.abs(e), 2)).append(e >= 0 ? " long" : " short");
		} else {
			String why = list.stream().map(Shot::noLanding).filter(java.util.Objects::nonNull).findFirst().orElse("unknown");
			sb.append("&7 (no landing point: ").append(why).append(")");
		}

		Chat.prefixed(sb.toString());
	}

	/** Prints the averages of everything recorded, with an [Apply] button for the arrow speed. */
	public static void summary() {
		if (shots.isEmpty()) {
			Chat.prefixed("No shots recorded. Run &e/golemutils prefire calibrate&6, stand still and shoot high arcs at open ground.");
			return;
		}
		double launch = median(shots.stream().mapToDouble(Shot::speed).toArray());
		double[] fits = shots.stream().mapToDouble(Shot::fitSpeed).filter(d -> !Double.isNaN(d)).toArray();
		double[] errs = shots.stream().mapToDouble(Shot::rangeError).filter(d -> !Double.isNaN(d)).toArray();
		double launchMiss = median(shots.stream().mapToDouble(Shot::launchMiss).toArray());
		Map<String, Integer> reasons = new HashMap<>();
		for (Shot sh : shots) if (sh.noLanding() != null) reasons.merge(sh.noLanding(), 1, Integer::sum);

		List<String> lines = new ArrayList<>();
		lines.add(Chat.START_SEPARATOR);
		lines.add("     &6&lArrow Calibration &7(" + volleys() + " shots, " + shots.size() + " arrows)");
		lines.add("  &c• &eLaunch speed: &f" + TextUtil.fixed(launch, 2) + " &7blocks/tick");
		if (fits.length > 0) {
			lines.add("  &c• &eSpeed that matches where arrows landed: &f" + TextUtil.fixed(median(fits), 2)
					+ " &7(" + fits.length + " landings, median miss " + signed(median(errs), 2) + " blocks)");
		} else {
			lines.add("  &c• &7No usable landings yet (shoot high arcs at open, flat ground).");
		}
		if (!reasons.isEmpty()) {
			List<String> parts = new ArrayList<>();
			reasons.forEach((k, n) -> parts.add(n + "x " + k));
			lines.add("  &c• &eNo landing: &7" + String.join(", ", parts));
		}
		lines.add("  &c• &eLaunch point match: &f" + TextUtil.fixed(launchMiss, 2) + " &7blocks (small = launch speed is reliable)");
		double side = sideAngle();
		if (!Double.isNaN(side)) lines.add("  &c• &eSide arrow angle: &f" + TextUtil.fixed(side, 1) + "° &7(setting: "
				+ TextUtil.fixed(Settings.INSTANCE.prefirespread / 10.0, 1) + "°)");
		String spread = spreadText();
		if (spread != null) lines.add("  &c• &eArrow angles vs your aim: &f" + spread);
		lines.add("  &c• &eCurrent arrow speed setting: &f" + TextUtil.fixed(Settings.INSTANCE.prefirearrowspeed / 10.0, 1));
		Chat.send(String.join("\n", lines));

		int suggested = suggestedSetting();
		Chat.send(Chat.join(Chat.PREFIX + " Suggested arrow speed: &e" + TextUtil.fixed(suggested / 10.0, 1)
						+ (fits.length >= 3 ? " &7(from landings) " : " &7(from launch speed; landings are more reliable) "),
				Chat.runCommand("&a[Apply]", "/golemutils prefire calibrate apply", "&eSet the arrow speed (and side arrow angle, if measured) to these values")));
		Chat.send(Chat.END_SEPARATOR);
	}

	/**
	 * The typical angle of the outer arrows from the middle one, from shots with 3 or more arrows:
	 * the median of (rightmost - leftmost) / 2.
	 *
	 * @return degrees, or NaN if no such shot was recorded
	 */
	private static double sideAngle() {
		Map<Integer, List<Shot>> byVolley = new HashMap<>();
		for (Shot s : shots) byVolley.computeIfAbsent(s.volley(), k -> new ArrayList<>()).add(s);
		List<Double> halves = new ArrayList<>();
		for (List<Shot> l : byVolley.values()) {
			if (l.size() < 3) continue;
			double min = l.stream().mapToDouble(Shot::dYaw).min().orElse(0);
			double max = l.stream().mapToDouble(Shot::dYaw).max().orElse(0);
			halves.add((max - min) / 2);
		}
		return median(halves.stream().mapToDouble(Double::doubleValue).toArray());
	}

	/**
	 * Sets the arrow speed (and side arrow angle, if measured) settings to the measured values.
	 *
	 * @return the new setting (tenths of blocks/tick), or -1 if nothing was recorded
	 */
	public static int apply() {
		if (shots.isEmpty()) return -1;
		Settings.INSTANCE.prefirearrowspeed = suggestedSetting();
		double side = sideAngle();
		if (!Double.isNaN(side)) Settings.INSTANCE.prefirespread = (int) Mth.clamp(Math.round(side * 10), 0, 150);
		Settings.save();
		return Settings.INSTANCE.prefirearrowspeed;
	}

	/**
	 * The arrow speed setting the measurements point to: the landing fit when there are at least
	 * 3 landings, otherwise the launch speed.
	 *
	 * @return setting value in tenths of blocks/tick, clamped to the setting's 15–50 range
	 */
	private static int suggestedSetting() {
		double[] fits = shots.stream().mapToDouble(Shot::fitSpeed).filter(d -> !Double.isNaN(d)).toArray();
		double speed = fits.length >= 3 ? median(fits) : median(shots.stream().mapToDouble(Shot::speed).toArray());
		return (int) Mth.clamp(Math.round(speed * 10), 15, 50);
	}

	/**
	 * Describes the typical arrow angles of a volley, e.g. "-5.0° / +0.1° / +5.0°" (median per position).
	 *
	 * @return the text, or null if nothing was recorded
	 */
	private static String spreadText() {
		Map<Integer, List<Shot>> byVolley = new HashMap<>();
		for (Shot s : shots) byVolley.computeIfAbsent(s.volley, k -> new ArrayList<>()).add(s);
		// Use the most common arrow count per volley (3 for a Terminator).
		Map<Integer, Integer> counts = new HashMap<>();
		for (var l : byVolley.values()) counts.merge(l.size(), 1, Integer::sum);
		int n = counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(0);
		if (n == 0) return null;
		List<List<Double>> cols = new ArrayList<>();
		for (int i = 0; i < n; i++) cols.add(new ArrayList<>());
		for (var l : byVolley.values()) {
			if (l.size() != n) continue;
			List<Shot> sorted = new ArrayList<>(l);
			sorted.sort((a, b) -> Double.compare(a.dYaw, b.dYaw));
			for (int i = 0; i < n; i++) cols.get(i).add(sorted.get(i).dYaw);
		}
		List<String> parts = new ArrayList<>();
		for (List<Double> c : cols) parts.add(signed(median(c.stream().mapToDouble(Double::doubleValue).toArray()), 1) + "°");
		return String.join(" / ", parts) + " &7(left to right, " + n + " per shot)";
	}

	/**
	 * Horizontal distance where a 1.8.9 arrow falls through a height (same model as {@link ArrowSolver}).
	 *
	 * @param angle degrees above horizontal
	 * @param speed launch speed (blocks/tick)
	 * @param dy    height relative to the launch point
	 * @return the distance, or -1 if it never falls through that height
	 */
	private static double range(double angle, double speed, double dy) {
		double rad = Math.toRadians(angle);
		double x = 0, y = 0, vx = speed * Math.cos(rad), vy = speed * Math.sin(rad);
		for (int t = 0; t < MAX_TRACK_TICKS; t++) {
			double px = x, py = y;
			x += vx;
			y += vy;
			vx *= DRAG;
			vy *= DRAG;
			vy -= GRAVITY;
			if (y <= dy && py > dy && y < py) return px + (x - px) * (py - dy) / (py - y);
		}
		return -1;
	}

	/**
	 * Finds the launch speed for which the model's landing distance equals the real one.
	 *
	 * @param angle  launch angle, degrees above horizontal
	 * @param dy     landing height relative to the launch point
	 * @param actual real horizontal landing distance
	 * @return the speed, or NaN if no speed between 0.5 and 8 blocks/tick fits
	 */
	private static double fitSpeed(double angle, double dy, double actual) {
		double lo = 0.5, hi = 8.0;
		if (range(angle, hi, dy) < actual) return Double.NaN;
		for (int i = 0; i < 40; i++) {
			double mid = (lo + hi) / 2;
			if (range(angle, mid, dy) >= actual) hi = mid;
			else lo = mid;
		}
		double r = range(angle, hi, dy);
		return r < 0 ? Double.NaN : hi;
	}

	/**
	 * @param values numbers (not empty)
	 * @return the median
	 */
	private static double median(double[] values) {
		if (values.length == 0) return Double.NaN;
		double[] v = values.clone();
		java.util.Arrays.sort(v);
		int m = v.length / 2;
		return v.length % 2 == 1 ? v[m] : (v[m - 1] + v[m]) / 2;
	}

	/**
	 * Formats a number with a sign, e.g. "+0.30" or "-5.0".
	 *
	 * @param v        the number
	 * @param decimals decimal places
	 * @return text
	 */
	private static String signed(double v, int decimals) {
		return (v >= 0 ? "+" : "-") + TextUtil.fixed(Math.abs(v), decimals);
	}
}
