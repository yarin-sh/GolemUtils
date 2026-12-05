package com.golemutils.util;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Minimal delayed-task scheduler. Tasks are queued with a delay in milliseconds and executed on the client thread from the tick loop
 * (so the effective resolution is one client tick, ~50 ms). Tasks that become due in the same tick run
 * in the order they were due, and ties keep their scheduling order.
 */
public final class Scheduler {
	/** A queued task. */
	private record Task(long dueAt, long seq, Runnable action) {}

	private static final List<Task> TASKS = new ArrayList<>();
	private static long seqCounter = 0;

	private Scheduler() {}

	/**
	 * Schedules an action to run after a delay.
	 *
	 * @param delayMs delay in milliseconds (0 or less runs on the next tick)
	 * @param action  the code to run on the client thread
	 */
	public static void runLater(long delayMs, Runnable action) {
		TASKS.add(new Task(System.currentTimeMillis() + delayMs, seqCounter++, action));
	}

	/**
	 * Runs all tasks whose due time has passed. Called once per client tick.
	 * Tasks scheduled while running are kept for a later tick.
	 */
	public static void tick() {
		if (TASKS.isEmpty()) return;
		long now = System.currentTimeMillis();
		List<Task> due = new ArrayList<>();
		for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) {
			Task t = it.next();
			if (t.dueAt <= now) {
				due.add(t);
				it.remove();
			}
		}
		due.sort((a, b) -> a.dueAt != b.dueAt ? Long.compare(a.dueAt, b.dueAt) : Long.compare(a.seq, b.seq));
		for (Task t : due) {
			try {
				t.action.run();
			} catch (Exception e) {
				com.golemutils.GolemUtils.LOGGER.error("GolemUtils scheduled task failed", e);
			}
		}
	}
}
