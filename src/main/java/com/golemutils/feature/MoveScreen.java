package com.golemutils.feature;

import com.golemutils.data.GolemData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Transparent screen used to move one HUD element: click or drag anywhere to place it, ESC to exit.
 * While it is open the element is always drawn by {@link HudRenderer} so you can see where it goes.
 */
public class MoveScreen extends Screen {
	private final String element;
	private final Screen parent;

	/**
	 * @param element element id: location, stage, golemcountdown, sinces4, golemloottracker, dragoncountdown
	 * @param parent  screen to return to on close (may be null)
	 */
	public MoveScreen(String element, Screen parent) {
		super(Component.literal("Move GolemUtils element"));
		this.element = element;
		this.parent = parent;
	}

	/**
	 * @return the id of the element being moved
	 */
	public String element() {
		return element;
	}

	/**
	 * Returns the saved position object for this screen's element.
	 *
	 * @return the position to modify
	 */
	private GolemData.Pos pos() {
		GolemData d = GolemData.INSTANCE;
		return switch (element) {
			case "location" -> d.golemLocation;
			case "stage" -> d.golemStage;
			case "golemcountdown" -> d.golemCountdown;
			case "sinces4" -> d.golemSinceS4;
			case "golemloottracker" -> d.lootTracker;
			default -> d.dragonCountdown;
		};
	}

	/**
	 * Moves the element to the mouse position and saves it.
	 *
	 * @param x mouse x in GUI pixels
	 * @param y mouse y in GUI pixels
	 */
	private void moveTo(double x, double y) {
		GolemData.Pos p = pos();
		p.x = (int) Math.round(x);
		p.y = (int) Math.round(y);
		GolemData.save();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		moveTo(event.x(), event.y());
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		moveTo(event.x(), event.y());
		return true;
	}

	/** Draws nothing behind the HUD so the element stays visible (no blur / darkening). */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		g.centeredText(font, Component.literal("§6Click or drag to move. §7ESC to exit."), width / 2, height - 20, 0xFFFFFFFF);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
