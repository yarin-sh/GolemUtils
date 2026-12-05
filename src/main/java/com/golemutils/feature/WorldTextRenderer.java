package com.golemutils.feature;

import com.golemutils.config.Settings;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Draws the floating "GOLEM" label above the statue. Visible through walls.
 */
public final class WorldTextRenderer {
	private WorldTextRenderer() {}

	/** Vanilla name tag background (25% black). */
	private static final int BACKGROUND = 0x40000000;

	/**
	 * Level render callback (Fabric LevelRenderEvents.COLLECT_SUBMITS).
	 *
	 * @param ctx render context with the pose stack, camera state and submit collector
	 */
	public static void render(LevelRenderContext ctx) {
		PrefireRenderer.renderLabel(ctx);
		Settings s = Settings.INSTANCE;
		if (!s.overall || !s.golemstatuetext) return;
		if (GolemTracker.statueTextX == null || GolemTracker.statueTextZ == null) return;
		int stage = GolemTracker.stage;
		String loc = GolemTracker.loc;
		if (stage == 0 || stage == GolemTracker.STAGE_SPAWNED || loc.equals("Scanning...") || loc.equals("No Golem")) return;
		if (s.golemstatuetexthide && stage != 4 && stage != 5) return;

		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		int color = s.golemstatuetextcall ? s.colorforalltext : s.golemstatuetextc;
		if ((color >>> 24) == 0) color |= 0xFF000000;

		double x = GolemTracker.statueTextX + s.golemstatuetextoffx;
		double y = 7.5 + s.golemstatuetextoffy;
		double z = GolemTracker.statueTextZ + s.golemstatuetextoffz;

		Vec3 cam = ctx.levelState().cameraRenderState.pos;
		Quaternionf rotation = ctx.levelState().cameraRenderState.orientation;
		double distance = Math.sqrt(cam.distanceToSqr(x, y, z));

		// Sizing: size * 0.09 (/10 when not scaling); when scaling with distance: size * 0.09 * 0.45 * distance / 120.
		// Result is world units per font pixel (tune with the size slider).
		float scale = s.golemstatuetextscale
				? (float) (0.09 * s.golemstatuetexts * 0.45 * distance / 120.0)
				: (float) (0.09 * s.golemstatuetexts / 10.0);

		FormattedCharSequence text = Component.literal("GOLEM").getVisualOrderText();
		PoseStack pose = ctx.poseStack();
		pose.pushPose();
		pose.translate(x - cam.x, y - cam.y, z - cam.z);
		pose.mulPose(rotation);
		pose.scale(scale, -scale, scale);
		ctx.submitNodeCollector().submitText(pose, -font.width(text) / 2f, -font.lineHeight / 2f, text, false,
				Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT, color,
				s.golemstatuetextbackground ? BACKGROUND : 0, 0);
		pose.popPose();
	}
}
