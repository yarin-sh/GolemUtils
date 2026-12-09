package com.golemutils.config;

import com.golemutils.util.Palette;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * A small color picker popup for the settings screen: a saturation / brightness square, a hue bar
 * and a row of preset colors. Every change is passed on right away; the alpha of the starting
 * color is kept.
 */
final class ColorPicker {
	private static final int PAD = 6, SWATCH = 10, SWATCH_GAP = 2, HUE_W = 12, SQUARE_H = 64;
	/** Preset colors: the brand purples, then a few common Minecraft colors. */
	private static final int[] PRESETS = {Palette.PRIMARY, Palette.SECONDARY, Palette.DARK, Palette.LIGHT, 0xFFE2D1F7,
			0xFFFFFFFF, 0xFFFFAA00, 0xFF55FF55, 0xFF55FFFF, 0xFFFF5555};
	private static final int W = PAD * 2 + PRESETS.length * (SWATCH + SWATCH_GAP) - SWATCH_GAP;
	private static final int H = PAD + SQUARE_H + PAD + SWATCH + PAD + 10 + 4;

	private final IntConsumer onChange;
	private final int alpha;
	private final int x, y;
	private float hue, sat, val;
	/** 0 = not dragging, 1 = dragging in the square, 2 = dragging on the hue bar. */
	private int drag;

	/**
	 * Opens a picker below (or above, if there is no room) a point.
	 *
	 * @param argb     starting color
	 * @param anchorX  right edge the popup lines up with
	 * @param anchorY  y just below the color swatch
	 * @param screenW  screen width
	 * @param screenH  screen height
	 * @param onChange gets every new ARGB color
	 */
	ColorPicker(int argb, int anchorX, int anchorY, int screenW, int screenH, IntConsumer onChange) {
		this.onChange = onChange;
		this.alpha = (argb >>> 24) == 0 ? 0xFF : argb >>> 24;
		float[] hsv = toHsv(argb);
		hue = hsv[0];
		sat = hsv[1];
		val = hsv[2];
		int px = Math.max(2, Math.min(anchorX - W, screenW - W - 2));
		int py = anchorY + 2;
		if (py + H > screenH - 2) py = Math.max(2, anchorY - 20 - H);
		x = px;
		y = py;
	}

	private int squareX() { return x + PAD; }

	private int squareY() { return y + PAD; }

	private int squareW() { return W - PAD * 3 - HUE_W; }

	private int hueX() { return squareX() + squareW() + PAD; }

	private int presetY() { return squareY() + SQUARE_H + PAD; }

	/**
	 * @param mx mouse x
	 * @param my mouse y
	 * @return true if the point is on the popup
	 */
	boolean contains(double mx, double my) {
		return mx >= x && mx < x + W && my >= y && my < y + H;
	}

	/** @return true while the square or hue bar is being dragged */
	boolean dragging() {
		return drag != 0;
	}

	/**
	 * Draws the popup.
	 *
	 * @param g    graphics
	 * @param font font
	 * @param mx   mouse x
	 * @param my   mouse y
	 */
	void render(GuiGraphicsExtractor g, Font font, int mx, int my) {
		g.fill(x - 1, y - 1, x + W + 1, y + H + 1, Palette.PRIMARY);
		g.fill(x, y, x + W, y + H, 0xFF121218);

		// Saturation (left to right) and brightness (top to bottom) square for the current hue.
		int sx = squareX(), sy = squareY(), sw = squareW();
		for (int i = 0; i < sw; i++) {
			int top = 0xFF000000 | hsvToRgb(hue, i / (float) (sw - 1), 1f);
			g.fillGradient(sx + i, sy, sx + i + 1, sy + SQUARE_H, top, 0xFF000000);
		}
		int cx = sx + Math.round(sat * (sw - 1)), cy = sy + Math.round((1 - val) * (SQUARE_H - 1));
		ring(g, cx, cy, val > 0.6f ? 0xFF000000 : 0xFFFFFFFF);

		// Hue bar.
		int hx = hueX();
		for (int j = 0; j < SQUARE_H; j++) {
			g.fill(hx, sy + j, hx + HUE_W, sy + j + 1, 0xFF000000 | hsvToRgb(j / (float) (SQUARE_H - 1), 1f, 1f));
		}
		int hy = sy + Math.round(hue * (SQUARE_H - 1));
		g.fill(hx - 1, hy - 1, hx + HUE_W + 1, hy, 0xFFFFFFFF);
		g.fill(hx - 1, hy + 1, hx + HUE_W + 1, hy + 2, 0xFFFFFFFF);

		// Presets.
		int py = presetY();
		for (int i = 0; i < PRESETS.length; i++) {
			int px = x + PAD + i * (SWATCH + SWATCH_GAP);
			boolean hover = mx >= px && mx < px + SWATCH && my >= py && my < py + SWATCH;
			g.fill(px - 1, py - 1, px + SWATCH + 1, py + SWATCH + 1, hover ? 0xFFFFFFFF : 0xFF2C2C38);
			g.fill(px, py, px + SWATCH, py + SWATCH, PRESETS[i]);
		}

		// Current color and its hex code.
		int ty = py + SWATCH + PAD;
		g.fill(x + PAD, ty, x + PAD + 16, ty + 8, color());
		g.text(font, String.format(Locale.ROOT, "#%06X", color() & 0xFFFFFF), x + PAD + 21, ty, 0xFFEDEDF2, false);
	}

	/**
	 * Draws the small square marker in the saturation / brightness square.
	 *
	 * @param g     graphics
	 * @param cx    center x
	 * @param cy    center y
	 * @param color marker color
	 */
	private static void ring(GuiGraphicsExtractor g, int cx, int cy, int color) {
		g.fill(cx - 2, cy - 2, cx + 3, cy - 1, color);
		g.fill(cx - 2, cy + 2, cx + 3, cy + 3, color);
		g.fill(cx - 2, cy - 1, cx - 1, cy + 2, color);
		g.fill(cx + 2, cy - 1, cx + 3, cy + 2, color);
	}

	/**
	 * Handles a click on the popup: starts dragging the square or hue bar, or picks a preset.
	 *
	 * @param mx mouse x
	 * @param my mouse y
	 */
	void click(double mx, double my) {
		int sy = squareY();
		if (my >= sy && my < sy + SQUARE_H) {
			if (mx >= squareX() && mx < squareX() + squareW()) drag = 1;
			else if (mx >= hueX() && mx < hueX() + HUE_W) drag = 2;
			drag(mx, my);
			return;
		}
		int py = presetY();
		for (int i = 0; i < PRESETS.length; i++) {
			int px = x + PAD + i * (SWATCH + SWATCH_GAP);
			if (mx >= px && mx < px + SWATCH && my >= py && my < py + SWATCH) {
				float[] hsv = toHsv(PRESETS[i]);
				hue = hsv[0];
				sat = hsv[1];
				val = hsv[2];
				onChange.accept(color());
				return;
			}
		}
	}

	/**
	 * Updates the color while dragging.
	 *
	 * @param mx mouse x
	 * @param my mouse y
	 */
	void drag(double mx, double my) {
		float fy = clamp((float) (my - squareY()) / (SQUARE_H - 1));
		if (drag == 1) {
			sat = clamp((float) (mx - squareX()) / (squareW() - 1));
			val = 1 - fy;
		} else if (drag == 2) {
			hue = fy;
		} else {
			return;
		}
		onChange.accept(color());
	}

	/** Stops dragging. */
	void release() {
		drag = 0;
	}

	/** @return the picked color as ARGB */
	private int color() {
		return (alpha << 24) | hsvToRgb(hue, sat, val);
	}

	private static float clamp(float v) {
		return Math.max(0f, Math.min(1f, v));
	}

	/**
	 * Converts HSV to RGB.
	 *
	 * @param h hue 0..1
	 * @param s saturation 0..1
	 * @param v brightness 0..1
	 * @return 0xRRGGBB
	 */
	static int hsvToRgb(float h, float s, float v) {
		float hh = (h % 1f) * 6f;
		int i = (int) Math.floor(hh);
		float f = hh - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
		float r, g, b;
		switch (i) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
	}

	/**
	 * Converts RGB to HSV.
	 *
	 * @param argb color (alpha ignored)
	 * @return {hue, saturation, brightness}, each 0..1
	 */
	static float[] toHsv(int argb) {
		float r = (argb >> 16 & 0xFF) / 255f, g = (argb >> 8 & 0xFF) / 255f, b = (argb & 0xFF) / 255f;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
		float h;
		if (d == 0) h = 0;
		else if (max == r) h = ((g - b) / d) / 6f;
		else if (max == g) h = ((b - r) / d + 2) / 6f;
		else h = ((r - g) / d + 4) / 6f;
		if (h < 0) h += 1;
		return new float[]{h, max == 0 ? 0 : d / max, max};
	}
}
