package com.golemutils.util;

/**
 * GolemUtils brand colors (ARGB), used by the settings screen, the Edit HUD screen and chat.
 *
 * <p>The brand palette is #6a329f, #601f9e and #522081. Those are dark, so text on the dark panels
 * uses {@link #LIGHT}, a lighter tint of the same purple, to stay readable.
 */
public final class Palette {
	private Palette() {}

	/** Main brand color (#6a329f): accents, filled buttons, switches. */
	public static final int PRIMARY = 0xFF6A329F;
	/** Second brand color (#601f9e): hover / pressed state of brand buttons. */
	public static final int SECONDARY = 0xFF601F9E;
	/** Darkest brand color (#522081): selected backgrounds. */
	public static final int DARK = 0xFF522081;
	/** Light tint of the brand purple for text and thin lines on dark backgrounds. */
	public static final int LIGHT = 0xFFB48EDB;
	/** Slightly brighter tint, for hovered accent text. */
	public static final int LIGHT_HOVER = 0xFFCDB0EA;
	/** See-through brand color for guide lines. */
	public static final int GUIDE = 0x996A329F;

	/** Chat code for {@link #PRIMARY} (see {@link Chat#text}). */
	public static final String CHAT_PRIMARY = "&#6a329f";
	/** Chat code for {@link #DARK}. */
	public static final String CHAT_DARK = "&#522081";
	/** Chat code for {@link #LIGHT}: the body text of chat messages. */
	public static final String CHAT_LIGHT = "&#b48edb";
	/** Chat code for values in chat messages (numbers, names, commands): a pale lavender that stands out from the body. */
	public static final String CHAT_VALUE = "&#e2d1f7";
	/** Chat code for accents in chat messages (bullets, titles, [HOVER]-style buttons): readable on the dark chat background. */
	public static final String CHAT_ACCENT = "&#9b6bd1";
}
