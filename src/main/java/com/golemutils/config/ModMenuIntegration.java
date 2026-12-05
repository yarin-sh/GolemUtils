package com.golemutils.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Optional Mod Menu integration: adds a "Configure" button that opens the GolemUtils settings.
 * Only loaded by Mod Menu when it is installed.
 */
public final class ModMenuIntegration implements ModMenuApi {
	/**
	 * Provides the settings screen factory to Mod Menu.
	 *
	 * @return factory creating the settings screen with Mod Menu's screen as parent
	 */
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return ConfigScreen::create;
	}
}
