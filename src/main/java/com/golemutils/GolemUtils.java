package com.golemutils;

import com.golemutils.command.Commands;
import com.golemutils.config.Settings;
import com.golemutils.data.GolemData;
import com.golemutils.feature.PersonalBests;
import com.golemutils.feature.GolemTracker;
import com.golemutils.feature.HudRenderer;
import com.golemutils.feature.WorldTextRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entrypoint of GolemUtils. Loads settings/data and wires every feature to the
 * matching Fabric event (ticks, chat, HUD, world rendering, commands).
 */
public final class GolemUtils implements ClientModInitializer {
	/** Mod id. */
	public static final String MOD_ID = "golemutils";
	/** Mod version (also used for the "updated" message). */
	public static final String VERSION = "1.1.0";
	/** Shared logger. */
	public static final Logger LOGGER = LoggerFactory.getLogger("GolemUtils");

	/** Registers all event handlers. Called once by Fabric on client start. */
	@Override
	public void onInitializeClient() {
		Settings.load();
		GolemData.load();
		PersonalBests.backfill();

		ClientTickEvents.END_CLIENT_TICK.register(GolemTracker::tick);

		ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) ->
				overlay ? message : GolemTracker.modifyMessage(message));
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			try {
				GolemTracker.onChat(message);
			} catch (Exception e) {
				LOGGER.error("GolemUtils: error while handling chat message", e);
			}
		});

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "hud"), HudRenderer::render);
		LevelRenderEvents.COLLECT_SUBMITS.register(WorldTextRenderer::render);

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> Commands.register(dispatcher));

		LOGGER.info("GolemUtils initialized");
	}
}
