package com.golemutils.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Describes one setting in {@link Settings}. The settings screen is generated from these
 * annotations.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Opt {
	/** Display name shown on the settings screen. */
	String name();

	/** Category tab, e.g. "On Screen". */
	String category();

	/** Group inside the category, e.g. "Location". */
	String sub();

	/** Tooltip text. */
	String desc() default "";

	/** Minimum value for integer sliders. */
	int min() default 0;

	/** Maximum value for integer sliders. */
	int max() default 100;

	/** If non-empty, the int field is a selector index into these labels. */
	String[] options() default {};

	/** If true, the int field is an ARGB color. */
	boolean color() default false;
}
