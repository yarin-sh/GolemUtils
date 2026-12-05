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
	public static final String PREFIX = "&7[&6GolemUtils&7]&6";
	public static final String START_SEPARATOR = "&b&m------------------------&r  &6GolemUtils  &b&m------------------------&r";
	public static final String END_SEPARATOR = "&b&m-------------------------------------------------------------&r";

	private Chat() {}

	/**
	 * Creates a plain text component from '&amp;'-coded text.
	 *
	 * @param text text with '&amp;' codes
	 * @return the component
	 */
	public static MutableComponent text(String text) {
		return Component.literal(TextUtil.color(text));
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
