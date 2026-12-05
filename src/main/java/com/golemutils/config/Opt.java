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
}
