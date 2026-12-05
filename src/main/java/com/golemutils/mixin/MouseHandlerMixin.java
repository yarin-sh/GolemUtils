package com.golemutils.mixin;

import com.golemutils.feature.PrefireRenderer;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ignores mouse look while the prefire aim lock is on ({@code /golemutils prefire lock}), so the view
 * stays on the prefire angle that {@link PrefireRenderer} sets every tick.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	/**
	 * Cancels turning the player while the aim lock is active.
	 *
	 * @param partialTick frame time passed to the vanilla method (unused)
	 * @param ci          mixin callback, cancelled to skip the turn
	 */
	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void golemutils$lockAim(double partialTick, CallbackInfo ci) {
		if (PrefireRenderer.isAimLocked()) ci.cancel();
	}
}
