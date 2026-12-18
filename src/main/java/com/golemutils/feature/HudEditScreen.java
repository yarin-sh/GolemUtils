package com.golemutils.feature;

import com.golemutils.config.Settings;
import com.golemutils.data.GolemData;
import com.golemutils.util.Palette;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Edit HUD screen ({@code /golemutils move}): shows every movable HUD text at once so you can drag
 * them around, resize them (drag the corner handle or scroll over one) and hide or show each one with
 * the eye button at its top-right corner. The button next to the eye switches the alignment.
 *
 * <p>Size and alignment are only changed here (the Settings screen no longer has sliders for them);
 * the eye changes the same show switch as the Settings screen. Save (or ESC) keeps the changes; Discard puts everything back the way it was
 * when the screen was opened.
 */
public class HudEditScreen extends Screen {
	private static final int PANEL = 0xE0121218;
	private static final int TEXT = 0xFFEDEDF2;
	private static final int OUTLINE = 0x80FFFFFF;
	private static final int EYE_OFF = 0xFF6A6A76;
	private static final int SLASH = 0xFFFF5555;
	/** Size of the eye button. */
	private static final int EYE_BW = 13, EYE_BH = 9;
	/** Distance (GUI pixels) at which an element snaps to the screen's middle line. */
	private static final int SNAP = 4;
	/** Save / Discard button size. */
	private static final int BTN_W = 56, BTN_H = 14;

	// Key and mouse button codes, from Minecraft (the raw numbers changed in 26.3).
	private static final int KEY_RIGHT = InputConstants.KEY_RIGHT, KEY_LEFT = InputConstants.KEY_LEFT,
			KEY_DOWN = InputConstants.KEY_DOWN, KEY_UP = InputConstants.KEY_UP;
	private static final int LEFT_CLICK = InputConstants.MOUSE_BUTTON_LEFT, RIGHT_CLICK = InputConstants.MOUSE_BUTTON_RIGHT;

	/**
	 * An element's state when the screen was opened, for Discard.
	 *
	 * @param x       position x
	 * @param y       position y
	 * @param size    text size
	 * @param align   alignment (0 Left, 1 Right, 2 Center)
	 * @param visible show setting
	 */
	private record Snapshot(int x, int y, int size, int align, boolean visible) {}

	private final Screen parent;
	/** One snapshot per element, same order as {@link HudRenderer#ELEMENTS}. */
	private final List<Snapshot> original = new ArrayList<>();
	/** Element being dragged, or null. */
	private HudRenderer.Element dragging;
	/** Element being resized with the corner handle, or null. */
	private HudRenderer.Element resizing;
	/** Last element clicked (arrow keys nudge it). */
	private HudRenderer.Element selected;
	/** Mouse offset from the element anchor when the drag started. */
	private double grabDx, grabDy;
	/** Unscaled height of the element being resized (its height at size 10). */
	private float baseHeight;
	/** True while the dragged element is snapped to the vertical middle line. */
	private boolean snappedX;

	/**
	 * Opens the editor and remembers the current HUD layout for Discard.
	 *
	 * @param parent screen to return to on close (may be null)
	 */
	public HudEditScreen(Screen parent) {
		super(Component.literal("Edit GolemUtils HUD"));
		this.parent = parent;
		Settings s = Settings.INSTANCE;
		HudRenderer.placeCrosshairTexts();
		for (HudRenderer.Element e : HudRenderer.ELEMENTS) {
			GolemData.Pos p = e.pos().get();
			original.add(new Snapshot(p.x, p.y, e.size().get(s), e.align().get(s), e.visible().get(s)));
		}
	}

	/**
	 * Works out where an element's text is drawn (sample text if it isn't showing right now).
	 *
	 * @param e element
	 * @return {left, top, right, bottom} of the element text, from {@link HudRenderer#bounds}
	 */
	private float[] box(HudRenderer.Element e) {
		Settings s = Settings.INSTANCE;
		return HudRenderer.bounds(font, e.textFor(true), e.pos().get(), e.align().get(s), e.size().get(s));
	}

	/**
	 * Where the eye button of an element goes: above its top-right corner, or below it when the
	 * element is at the top of the screen.
	 *
	 * @param b box from {@link #box}
	 * @return {left, top, right, bottom} of the eye button
	 */
	private int[] eyeButton(float[] b) {
		int x = Math.round(b[2]) + 1 - EYE_BW;
		int y = b[1] >= EYE_BH + 2 ? Math.round(b[1]) - 1 - EYE_BH : Math.round(b[3]) + 1;
		x = Math.max(0, Math.min(x, width - EYE_BW));
		return new int[]{x, y, x + EYE_BW, y + EYE_BH};
	}

	/**
	 * Where the alignment button goes: just left of the eye button.
	 *
	 * @param b box from {@link #box}
	 * @return {left, top, right, bottom} of the alignment button
	 */
	private int[] alignButton(float[] b) {
		int[] eye = eyeButton(b);
		int x = Math.max(0, eye[0] - 1 - EYE_BW);
		return new int[]{x, eye[1], x + EYE_BW, eye[3]};
	}

	/**
	 * Switches an element to the next alignment (Left, Center, Right) without moving its text.
	 *
	 * @param e the element
	 */
	private void cycleAlign(HudRenderer.Element e) {
		Settings s = Settings.INSTANCE;
		float before = box(e)[0];
		int a = e.align().get(s);
		e.setAlign().set(s, a == 0 ? 2 : a == 2 ? 1 : 0);
		e.pos().get().x += Math.round(before - box(e)[0]);
	}

	/**
	 * Draws a small alignment icon (9 x 5): three lines lined up left, centered or right.
	 *
	 * @param g     graphics
	 * @param x     left
	 * @param y     top
	 * @param align 0 Left, 1 Right, 2 Center
	 */
	private static void alignIcon(GuiGraphicsExtractor g, int x, int y, int align) {
		int[] widths = {9, 5, 7};
		for (int i = 0; i < 3; i++) {
			int w = widths[i];
			int lx = align == 1 ? x + 9 - w : align == 2 ? x + (9 - w) / 2 : x;
			g.fill(lx, y + i * 2, lx + w, y + i * 2 + 1, Palette.LIGHT);
		}
	}

	/**
	 * @param b box from {@link #box}
	 * @return {left, top, right, bottom} of the resize handle at the bottom-right corner
	 */
	private static int[] handle(float[] b) {
		int x = Math.round(b[2]), y = Math.round(b[3]);
		return new int[]{x - 2, y - 2, x + 3, y + 3};
	}

	/** @return {left, top, right, bottom} of the Save button */
	private int[] saveButton() {
		int y = height - 36;
		return new int[]{width / 2 - BTN_W - 3, y, width / 2 - 3, y + BTN_H};
	}

	/** @return {left, top, right, bottom} of the Discard button */
	private int[] discardButton() {
		int y = height - 36;
		return new int[]{width / 2 + 3, y, width / 2 + 3 + BTN_W, y + BTN_H};
	}

	/**
	 * @param r rectangle {left, top, right, bottom}
	 * @param x mouse x
	 * @param y mouse y
	 * @return true if the point is inside
	 */
	private static boolean in(float[] r, double x, double y) {
		return x >= r[0] && x < r[2] && y >= r[1] && y < r[3];
	}

	/** Integer version of {@link #in(float[], double, double)}. */
	private static boolean in(int[] r, double x, double y) {
		return x >= r[0] && x < r[2] && y >= r[1] && y < r[3];
	}

	/**
	 * Finds the element under the mouse (text, eye button or handle); later elements are drawn on top
	 * and win.
	 *
	 * @param x mouse x
	 * @param y mouse y
	 * @return the element, or null
	 */
	private HudRenderer.Element at(double x, double y) {
		var list = HudRenderer.ELEMENTS;
		for (int i = list.size() - 1; i >= 0; i--) {
			HudRenderer.Element e = list.get(i);
			float[] b = box(e);
			float[] grown = {b[0] - 2, b[1] - 2, b[2] + 2, b[3] + 2};
			if (in(grown, x, y) || in(eyeButton(b), x, y) || in(alignButton(b), x, y) || in(handle(b), x, y)) return e;
		}
		return null;
	}

	/** A faint dim so the outlines stand out but the world stays visible. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, width, height, 0x30000000);
	}

	/** Draws every element with its outline, eye button and resize handle, plus the buttons and help line. */
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Settings s = Settings.INSTANCE;
		HudRenderer.Element hover = dragging != null ? dragging : resizing != null ? resizing : at(mouseX, mouseY);

		if (dragging != null && snappedX) g.fill(width / 2, 0, width / 2 + 1, height, Palette.GUIDE);

		for (HudRenderer.Element e : HudRenderer.ELEMENTS) {
			boolean shown = e.visible().get(s);
			boolean hot = e == hover;
			float[] b = box(e);
			int l = Math.round(b[0]) - 1, t = Math.round(b[1]) - 1, r = Math.round(b[2]) + 1, bt = Math.round(b[3]) + 1;

			g.fill(l, t, r, bt, hot ? 0x40000000 : 0x20000000);
			HudRenderer.draw(g, font, e, e.textFor(true));
			if (!shown) g.fill(l, t, r, bt, 0xA0000000); // hidden: greyed out
			outline(g, l, t, r, bt, hot ? Palette.LIGHT : shown ? OUTLINE : 0x50FFFFFF);

			int[] eb = eyeButton(b);
			boolean eyeHover = in(eb, mouseX, mouseY);
			g.fill(eb[0], eb[1], eb[2], eb[3], eyeHover ? Palette.DARK : PANEL);
			eye(g, eb[0] + 2, eb[1] + 2, shown);
			int[] ab = alignButton(b);
			g.fill(ab[0], ab[1], ab[2], ab[3], in(ab, mouseX, mouseY) ? Palette.DARK : PANEL);
			alignIcon(g, ab[0] + 2, ab[1] + 2, e.align().get(s));

			if (hot) {
				int[] h = handle(b);
				g.fill(h[0], h[1], h[2], h[3], Palette.LIGHT);
				String tip = e.label() + " · Size " + e.size().get(s) + " · " + new String[]{"Left", "Right", "Center"}[Math.max(0, Math.min(2, e.align().get(s)))];
				int tx = Math.max(2, Math.min(l, width - font.width(tip) - 2));
				int ty = bt + 2 + (eb[1] > t ? EYE_BH + 1 : 0);
				if (ty + 9 > height - 38) ty = t - 11 - (eb[1] < t ? EYE_BH + 1 : 0);
				g.text(font, tip, tx, ty, Palette.LIGHT, true);
			}
		}

		button(g, saveButton(), "Save", Palette.PRIMARY, Palette.SECONDARY, mouseX, mouseY);
		button(g, discardButton(), "Discard", 0xFF2A2A34, 0xFF383845, mouseX, mouseY);

		String help = "§7Drag to move · Drag corner / scroll to resize · Right-click resets size"
				+ " · ≡ aligns · Eye hides · Arrows nudge";
		int hw = font.width(help);
		g.fill(width / 2 - hw / 2 - 5, height - 18, width / 2 + hw / 2 + 5, height - 5, PANEL);
		g.centeredText(font, Component.literal(help), width / 2, height - 15, 0xFFFFFFFF);
	}

	/**
	 * Draws a flat button.
	 *
	 * @param g      graphics
	 * @param r      rectangle {left, top, right, bottom}
	 * @param label  text
	 * @param color  background
	 * @param hover  background while the mouse is over it
	 * @param mx     mouse x
	 * @param my     mouse y
	 */
	private void button(GuiGraphicsExtractor g, int[] r, String label, int color, int hover, int mx, int my) {
		g.fill(r[0], r[1], r[2], r[3], in(r, mx, my) ? hover : color);
		g.centeredText(font, label, (r[0] + r[2]) / 2, r[1] + 3, TEXT);
	}

	/**
	 * Draws a 1-pixel rectangle outline.
	 *
	 * @param g     graphics
	 * @param l     left
	 * @param t     top
	 * @param r     right (exclusive)
	 * @param b     bottom (exclusive)
	 * @param color ARGB color
	 */
	private static void outline(GuiGraphicsExtractor g, int l, int t, int r, int b, int color) {
		g.fill(l, t, r, t + 1, color);
		g.fill(l, b - 1, r, b, color);
		g.fill(l, t + 1, l + 1, b - 1, color);
		g.fill(r - 1, t + 1, r, b - 1, color);
	}

	/**
	 * Draws a small pixel eye (9 x 5); grey and crossed out when the element is hidden.
	 *
	 * @param g    graphics
	 * @param x    left
	 * @param y    top
	 * @param open true if the element is shown
	 */
	private static void eye(GuiGraphicsExtractor g, int x, int y, boolean open) {
		int c = open ? Palette.LIGHT : EYE_OFF;
		g.fill(x + 2, y, x + 7, y + 1, c);         // top lid
		g.fill(x + 1, y + 1, x + 2, y + 2, c);
		g.fill(x + 7, y + 1, x + 8, y + 2, c);
		g.fill(x, y + 2, x + 1, y + 3, c);         // corners
		g.fill(x + 8, y + 2, x + 9, y + 3, c);
		g.fill(x + 1, y + 3, x + 2, y + 4, c);
		g.fill(x + 7, y + 3, x + 8, y + 4, c);
		g.fill(x + 2, y + 4, x + 7, y + 5, c);     // bottom lid
		g.fill(x + 3, y + 1, x + 6, y + 4, c);     // iris
		g.fill(x + 4, y + 2, x + 5, y + 3, 0xFF101016); // pupil
		if (!open) {
			for (int i = 0; i < 7; i++) g.fill(x + 1 + i, y + 5 - i, x + 2 + i, y + 6 - i, SLASH);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double x = event.x(), y = event.y();
		if (event.button() == LEFT_CLICK && in(saveButton(), x, y)) {
			onClose();
			return true;
		}
		if (event.button() == LEFT_CLICK && in(discardButton(), x, y)) {
			discard();
			return true;
		}
		HudRenderer.Element e = at(x, y);
		if (e == null) {
			selected = null;
			return true;
		}
		selected = e;
		Settings s = Settings.INSTANCE;
		float[] b = box(e);
		if (event.button() == RIGHT_CLICK) { // right-click: back to normal size
			e.setSize().set(s, 10);
			return true;
		}
		if (event.button() != LEFT_CLICK) return true;
		if (in(alignButton(b), x, y)) {
			cycleAlign(e);
			return true;
		}
		if (in(eyeButton(b), x, y)) {
			e.setVisible().set(s, !e.visible().get(s));
			return true;
		}
		if (in(handle(b), x, y)) {
			resizing = e;
			baseHeight = (b[3] - b[1]) * 10f / e.size().get(s);
			return true;
		}
		dragging = e;
		GolemData.Pos p = e.pos().get();
		grabDx = x - p.x;
		grabDy = y - p.y;
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		double x = event.x(), y = event.y();
		if (dragging != null) {
			GolemData.Pos p = dragging.pos().get();
			p.x = (int) Math.round(x - grabDx);
			p.y = (int) Math.round(y - grabDy);
			// Keep it on screen, then snap its middle to the screen's middle when close.
			float[] b = box(dragging);
			if (b[0] < 0) p.x -= Math.round(b[0]);
			if (b[2] > width) p.x -= Math.round(b[2] - width);
			if (b[1] < 0) p.y -= Math.round(b[1]);
			if (b[3] > height) p.y -= Math.round(b[3] - height);
			b = box(dragging);
			float mid = (b[0] + b[2]) / 2f;
			snappedX = Math.abs(mid - width / 2f) < SNAP;
			if (snappedX) p.x += Math.round(width / 2f - mid);
			return true;
		}
		if (resizing != null && baseHeight > 0) {
			float top = box(resizing)[1];
			setSize(resizing, Math.round(10f * (float) (y - top) / baseHeight));
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = null;
		resizing = null;
		snappedX = false;
		return true;
	}

	/** Scrolling over an element changes its size by one step. */
	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		HudRenderer.Element e = at(x, y);
		if (e != null && vertical != 0) setSize(e, e.size().get(Settings.INSTANCE) + (vertical > 0 ? 1 : -1));
		return true;
	}

	/**
	 * Sets an element's text size, kept inside the slider range.
	 *
	 * @param e    element
	 * @param size new size (10 = normal)
	 */
	private static void setSize(HudRenderer.Element e, int size) {
		e.setSize().set(Settings.INSTANCE, Math.max(HudRenderer.Element.MIN_SIZE, Math.min(HudRenderer.Element.MAX_SIZE, size)));
	}

	/** Arrow keys move the last clicked element by one pixel; ESC saves and closes (handled by Screen). */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (selected != null) {
			GolemData.Pos p = selected.pos().get();
			switch (event.key()) {
				case KEY_LEFT -> p.x--;
				case KEY_RIGHT -> p.x++;
				case KEY_UP -> p.y--;
				case KEY_DOWN -> p.y++;
				default -> {
					return super.keyPressed(event);
				}
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Puts every element back the way it was when the screen was opened, then closes. */
	private void discard() {
		Settings s = Settings.INSTANCE;
		var list = HudRenderer.ELEMENTS;
		for (int i = 0; i < list.size(); i++) {
			HudRenderer.Element e = list.get(i);
			Snapshot o = original.get(i);
			GolemData.Pos p = e.pos().get();
			p.x = o.x();
			p.y = o.y();
			e.setSize().set(s, o.size());
			e.setAlign().set(s, o.align());
			e.setVisible().set(s, o.visible());
		}
		onClose();
	}

	/** Saves positions and settings and returns to the previous screen. */
	@Override
	public void onClose() {
		GolemData.save();
		Settings.save();
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
