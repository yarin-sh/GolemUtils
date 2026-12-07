package com.golemutils.util;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.net.URI;

/**
 * Client-side chat helpers for building and showing local chat messages.
 * All text arguments accept '&amp;' color codes.
 */
public final class Chat {
	/** Chat prefix for GolemUtils messages. */
	public static final String PREFIX = "&7[" + Palette.CHAT_PRIMARY + "&lGolemUtils&7]" + Palette.CHAT_LIGHT;
	/** Line at the top of multi-line messages. */
	public static final String START_SEPARATOR = Palette.CHAT_DARK + "&m------------------------&r  "
			+ Palette.CHAT_PRIMARY + "&lGolemUtils  " + Palette.CHAT_DARK + "&m------------------------&r";
	/** Line at the bottom of multi-line messages. */
	public static final String END_SEPARATOR = Palette.CHAT_DARK + "&m-------------------------------------------------------------&r";

	/** A hex color code in chat text: "&amp;#rrggbb". */
	private static final java.util.regex.Pattern HEX = java.util.regex.Pattern.compile("&#([0-9a-fA-F]{6})");

	private Chat() {}

	/**
	 * Expands the GolemUtils purple shorthand codes into their hex codes:
	 * "&amp;p" = {@link Palette#CHAT_LIGHT} (body), "&amp;v" = {@link Palette#CHAT_VALUE} (values),
	 * "&amp;u" = {@link Palette#CHAT_ACCENT} (accents). These letters are not Minecraft codes.
	 *
	 * @param text text with '&amp;' codes
	 * @return the text with the shorthand codes replaced
	 */
	private static String expandPurple(String text) {
		if (!text.contains("&p") && !text.contains("&v") && !text.contains("&u")) return text;
		return text.replace("&p", Palette.CHAT_LIGHT).replace("&v", Palette.CHAT_VALUE).replace("&u", Palette.CHAT_ACCENT);
	}

	/**
	 * Creates a text component from '&amp;'-coded text. Besides the normal codes it understands
	 * "&amp;#rrggbb" hex colors: the text after one is drawn in that color until the next hex code
	 * (a normal color code in between still wins), and the purple shorthand codes "&amp;p", "&amp;v"
	 * and "&amp;u" (see {@link #expandPurple}).
	 *
	 * @param text text with '&amp;' codes
	 * @return the component
	 */
	public static MutableComponent text(String text) {
		text = expandPurple(text);
		if (!text.contains("&#")) return Component.literal(TextUtil.color(text));
		MutableComponent root = Component.empty();
		var m = HEX.matcher(text);
		int last = 0;
		Integer color = null;
		while (m.find()) {
			appendPart(root, text.substring(last, m.start()), color);
			color = Integer.parseInt(m.group(1), 16);
			last = m.end();
		}
		appendPart(root, text.substring(last), color);
		return root;
	}

	/**
	 * Adds one piece of {@link #text} output.
	 *
	 * @param root  component to add to
	 * @param part  '&amp;'-coded text without hex codes
	 * @param color RGB color for the piece, or null for the default
	 */
	private static void appendPart(MutableComponent root, String part, Integer color) {
		if (part.isEmpty()) return;
		MutableComponent c = Component.literal(TextUtil.color(part));
		if (color != null) c = c.withStyle(s -> s.withColor(color));
		root.append(c);
	}

	/**
	 * Creates a component with hover text (like TextComponent.setHoverValue).
	 *
	 * @param text  text with '&amp;' codes
	 * @param hover hover text with '&amp;' codes
	 * @return the component
	 */
	public static MutableComponent hover(String text, String hover) {
		return text(text).withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(text(hover))));
	}

	/**
	 * Creates a component that runs a command when clicked.
	 *
	 * @param text    text with '&amp;' codes
	 * @param command command including the leading '/'
	 * @param hover   hover text with '&amp;' codes
	 * @return the component
	 */
	public static MutableComponent runCommand(String text, String command, String hover) {
		return hover(text, hover).withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand(command)));
	}

	/**
	 * Creates a component that puts a command into the chat box when clicked.
	 *
	 * @param text    text with '&amp;' codes
	 * @param command command to suggest
	 * @param hover   hover text with '&amp;' codes
	 * @return the component
	 */
	public static MutableComponent suggest(String text, String command, String hover) {
		return hover(text, hover).withStyle(s -> s.withClickEvent(new ClickEvent.SuggestCommand(command)));
	}

	/**
	 * Creates a component that opens a URL when clicked.
	 *
	 * @param text  text with '&amp;' codes
	 * @param url   the URL
	 * @param hover hover text with '&amp;' codes
	 * @return the component
	 */
	public static MutableComponent url(String text, String url, String hover) {
		return hover(text, hover).withStyle(s -> s.withClickEvent(new ClickEvent.OpenUrl(URI.create(url))));
	}

	/**
	 * Joins several parts into one message.
	 * Each part may be a String ('&amp;' codes) or a Component.
	 *
	 * @param parts message parts
	 * @return the combined component
	 */
	public static MutableComponent join(Object... parts) {
		MutableComponent root = Component.empty();
		for (Object p : parts) {
			root.append(p instanceof Component c ? c : text(String.valueOf(p)));
		}
		return root;
	}

	/**
	 * Shows a message in the local chat only (not sent to the server).
	 *
	 * @param message the message
	 */
	public static void send(Component message) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui != null) mc.gui.hud.getChat().addClientSystemMessage(message);
	}

	/**
	 * Shows an '&amp;'-coded text in the local chat.
	 *
	 * @param text text with '&amp;' codes
	 */
	public static void send(String text) {
		send(text(text));
	}

	/**
	 * Shows an '&amp;'-coded text prefixed with the GolemUtils prefix.
	 *
	 * @param text text with '&amp;' codes
	 */
	public static void prefixed(String text) {
		send(PREFIX + " " + text);
	}
}
