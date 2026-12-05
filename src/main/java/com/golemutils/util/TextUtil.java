package com.golemutils.util;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * String helpers: '&amp;' color codes, stripping
 * formatting, converting modern chat components back to legacy '§' strings, and number formatting.
 */
public final class TextUtil {
	private static final Pattern AMP_CODE = Pattern.compile("&([0-9a-fk-orA-FK-OR])");
	private static final Pattern SECTION_CODE = Pattern.compile("§[0-9a-fk-orA-FK-OR]");
	private static final Pattern THOUSANDS = Pattern.compile("\\B(?=(\\d{3})+(?!\\d))");

	private TextUtil() {}

	/**
	 * Converts '&amp;x' color codes to Minecraft '§x' codes.
	 *
	 * @param s text using '&amp;' codes
	 * @return text using '§' codes
	 */
	public static String color(String s) {
		if (s == null) return null;
		String cached = COLOR_CACHE.get(s);
		if (cached != null) return cached;
		String out = colorUncached(s);
		if (COLOR_CACHE.size() > 512) COLOR_CACHE.clear();
		COLOR_CACHE.put(s, out);
		return out;
	}

	/** Cache for {@link #color(String)}; the HUD converts the same texts every frame. */
	private static final java.util.Map<String, String> COLOR_CACHE = new java.util.HashMap<>();

	/**
	 * Uncached version of {@link #color(String)}.
	 *
	 * @param s text with '&amp;' codes
	 * @return text with '§' codes
	 */
	private static String colorUncached(String s) {
		return AMP_CODE.matcher(s).replaceAll("§$1");
	}

	/**
	 * Removes all '§' formatting codes.
	 *
	 * @param s formatted text
	 * @return plain text
	 */
	public static String strip(String s) {
		return SECTION_CODE.matcher(s).replaceAll("");
	}

	/**
	 * Adds thousands separators, e.g. 1234567 -&gt; "1,234,567".
	 *
	 * @param n number
	 * @return formatted number
	 */
	public static String commas(long n) {
		return THOUSANDS.matcher(Long.toString(n)).replaceAll(",");
	}

	/**
	 * Converts a chat component to a legacy '§'-formatted string, so item and pet names can be matched
	 * by their rarity color (e.g. "§5Golem" vs "§6Golem").
	 *
	 * @param component the component (may be null)
	 * @return legacy-formatted text, or "" for null
	 */
	public static String toLegacy(Component component) {
		if (component == null) return "";
		StringBuilder sb = new StringBuilder();
		component.visit((Style style, String text) -> {
			if (text.isEmpty()) return Optional.empty();
			sb.append("§r");
			TextColor c = style.getColor();
			if (c != null) {
				char code = legacyColor(c);
				if (code != 0) sb.append('§').append(code);
			}
			if (style.isObfuscated()) sb.append("§k");
			if (style.isBold()) sb.append("§l");
			if (style.isStrikethrough()) sb.append("§m");
			if (style.isUnderlined()) sb.append("§n");
			if (style.isItalic()) sb.append("§o");
			sb.append(text);
			return Optional.empty();
		}, Style.EMPTY);
		return sb.toString();
	}

	/** The 16 legacy colors in code order 0-9, a-f. */
	private static final TextColor[] LEGACY_COLORS = {
			TextColor.BLACK, TextColor.DARK_BLUE, TextColor.DARK_GREEN, TextColor.DARK_AQUA,
			TextColor.DARK_RED, TextColor.DARK_PURPLE, TextColor.GOLD, TextColor.GRAY,
			TextColor.DARK_GRAY, TextColor.BLUE, TextColor.GREEN, TextColor.AQUA,
			TextColor.RED, TextColor.LIGHT_PURPLE, TextColor.YELLOW, TextColor.WHITE};
	private static final String LEGACY_CODES = "0123456789abcdef";

	/**
	 * Finds the legacy color code whose RGB matches a text color.
	 *
	 * @param color the text color
	 * @return the code character ('0'-'f'), or 0 for custom RGB colors
	 */
	private static char legacyColor(TextColor color) {
		int rgb = color.getValue() & 0xFFFFFF;
		for (int i = 0; i < LEGACY_COLORS.length; i++) {
			if ((LEGACY_COLORS[i].getValue() & 0xFFFFFF) == rgb) return LEGACY_CODES.charAt(i);
		}
		return 0;
	}

	/**
	 * Formats a non-negative double with a fixed number of decimals (rounding half-up).
	 *
	 * @param v        value
	 * @param decimals number of decimals
	 * @return formatted value using '.' as decimal separator
	 */
	public static String fixed(double v, int decimals) {
		return new java.math.BigDecimal(Double.toString(v))
				.setScale(decimals, java.math.RoundingMode.HALF_UP).toPlainString();
	}

	/**
	 * Formats a number without a trailing ".0".
	 *
	 * @param v value
	 * @return "12" for 12.0, "12.5" for 12.5
	 */
	public static String num(double v) {
		if (v == Math.rint(v) && !Double.isInfinite(v)) return Long.toString((long) v);
		return Double.toString(v);
	}
}
