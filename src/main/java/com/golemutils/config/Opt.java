package com.golemutils.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Describes one setting in {@link Settings}. The settings screen is generated from these
 * annotations: {@code boolean} fields become switches, {@code int} fields sliders (or a selector
 * with {@link #options()}, or a color with {@link #color()}), and {@code List<String>} fields an
 * editable list.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Opt {
	/** Display name. */
	String name();

	/** Category in the sidebar, e.g. "HUD". */
	String category();

	/** Group (collapsible section) inside the category, e.g. "Location". */
	String sub();

	/** Description shown under the name. */
	String desc() default "";

	/** Minimum value for integer sliders. */
	int min() default 0;

	/** Maximum value for integer sliders. */
	int max() default 100;

	/** Unit shown after a slider value, e.g. "s" or "%". */
	String suffix() default "";

	/** If true, the stored int is in tenths and the slider shows it with one decimal (15 → "1.5"). */
	boolean tenths() default false;

	/** If non-empty, the int field is a selector index into these labels. */
	String[] options() default {};

	/** If true, the int field is an ARGB color. */
	boolean color() default false;

	/**
	 * An extra option: hidden until the arrow of the option above it (the nearest one without
	 * {@code more}) is opened, and only while that option is on when it is a switch.
	 *
	 * @return true for an extra option
	 */
	boolean more() default false;

	/**
	 * Never shown in the settings screen (changed elsewhere, e.g. size and alignment in Edit HUD,
	 * or drawn inside another row via {@link #inline()}).
	 *
	 * @return true to hide it
	 */
	boolean hidden() default false;

	/**
	 * Name of a boolean setting that must be on for this one to show (search still finds it).
	 *
	 * @return the switch's field name, or "" for none
	 */
	String parent() default "";

	/**
	 * Shows this switch as a small toggle chip; neighbouring chips share one row that wraps.
	 *
	 * @return true for a chip
	 */
	boolean chip() default false;

	/**
	 * Name of an int setting with {@link #options()} drawn as a selector inside this switch's row.
	 *
	 * @return the field name, or "" for none
	 */
	String inline() default "";
}
