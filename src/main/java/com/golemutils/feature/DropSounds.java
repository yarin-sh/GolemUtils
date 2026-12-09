package com.golemutils.feature;

import com.golemutils.config.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.List;
import java.util.function.Supplier;

/**
 * Plays the configurable drop sounds (one per Golem drop) and the personal best sound.
 * The sound choices match the "Sound" selector options in {@link Settings}.
 */
public final class DropSounds {
	private DropSounds() {}

	/** Sound choices, in the same order as the selector options in the settings. */
	private static final List<Supplier<SoundEvent>> SOUNDS = List.of(
			() -> SoundEvents.PLAYER_LEVELUP,
			() -> SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
			() -> SoundEvents.TOTEM_USE,
			() -> SoundEvents.NOTE_BLOCK_PLING.value(),
			() -> SoundEvents.NOTE_BLOCK_BELL.value(),
			() -> SoundEvents.NOTE_BLOCK_CHIME.value(),
			() -> SoundEvents.NOTE_BLOCK_HARP.value(),
			() -> SoundEvents.NOTE_BLOCK_XYLOPHONE.value(),
			() -> SoundEvents.NOTE_BLOCK_BIT.value(),
			() -> SoundEvents.AMETHYST_BLOCK_CHIME,
			() -> SoundEvents.BELL_BLOCK,
			() -> SoundEvents.BEACON_ACTIVATE,
			() -> SoundEvents.EXPERIENCE_ORB_PICKUP,
			() -> SoundEvents.ITEM_PICKUP,
			() -> SoundEvents.ANVIL_LAND,
			() -> SoundEvents.FIREWORK_ROCKET_TWINKLE,
			() -> SoundEvents.ENDER_DRAGON_GROWL,
			() -> SoundEvents.WITHER_SPAWN,
			() -> SoundEvents.ENDERMAN_TELEPORT);

	/** The drops that can have a sound. */
	public enum Drop { TIER_BOOST_CORE, LEGENDARY_PET, EPIC_PET, CRYSTAL_FRAGMENT, ENCHANTED_END_STONE, END_STONE_ROSE, PROTECTION_BOOK }

	/**
	 * One drop's sound settings.
	 *
	 * @param on     whether the sound is enabled
	 * @param type   index into the sound choices
	 * @param volume volume in percent
	 * @param pitch  pitch in tenths (10 = normal)
	 */
	private record Config(boolean on, int type, int volume, int pitch) {}

	/**
	 * Reads a drop's sound settings.
	 *
	 * @param d the drop
	 * @return its settings
	 */
	private static Config config(Drop d) {
		Settings s = Settings.INSTANCE;
		return switch (d) {
			case TIER_BOOST_CORE -> new Config(s.dstbc, s.dstbctype, s.dstbcvolume, s.dstbcpitch);
			case LEGENDARY_PET -> new Config(s.dslegpet, s.dslegpettype, s.dslegpetvolume, s.dslegpetpitch);
			case EPIC_PET -> new Config(s.dsepicpet, s.dsepicpettype, s.dsepicpetvolume, s.dsepicpetpitch);
			case CRYSTAL_FRAGMENT -> new Config(s.dscrystal, s.dscrystaltype, s.dscrystalvolume, s.dscrystalpitch);
			case ENCHANTED_END_STONE -> new Config(s.dsees, s.dseestype, s.dseesvolume, s.dseespitch);
			case END_STONE_ROSE -> new Config(s.dsrose, s.dsrosetype, s.dsrosevolume, s.dsrosepitch);
			case PROTECTION_BOOK -> new Config(s.dsprot, s.dsprottype, s.dsprotvolume, s.dsprotpitch);
		};
	}

	/**
	 * Called when a drop is seen: plays its sound if it is turned on.
	 *
	 * @param d the drop
	 */
	public static void onDrop(Drop d) {
		Config c = config(d);
		if (Settings.INSTANCE.overall && c.on()) play(c.type(), c.volume(), c.pitch());
	}

	/**
	 * Plays a drop's sound even if it is turned off (the settings "Test" button).
	 *
	 * @param d the drop
	 */
	public static void test(Drop d) {
		Config c = config(d);
		play(c.type(), c.volume(), c.pitch());
	}

	/** Plays the personal best sound if it is turned on. */
	public static void personalBest() {
		Settings s = Settings.INSTANCE;
		if (s.pbsound) play(s.pbsoundtype, s.pbsoundvolume, 10);
	}

	/** Plays the personal best sound even if it is turned off (the settings "Test" button). */
	public static void testPersonalBest() {
		Settings s = Settings.INSTANCE;
		play(s.pbsoundtype, s.pbsoundvolume, 10);
	}

	/**
	 * Plays one of the sound choices as a UI sound (same loudness wherever you stand).
	 *
	 * @param type   index into the sound choices (out of range = the first one)
	 * @param volume volume in percent (0 plays nothing)
	 * @param pitch  pitch in tenths (10 = normal)
	 */
	public static void play(int type, int volume, int pitch) {
		if (volume <= 0) return;
		SoundEvent sound = SOUNDS.get(type >= 0 && type < SOUNDS.size() ? type : 0).get();
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch / 10f, volume / 100f));
	}
}
