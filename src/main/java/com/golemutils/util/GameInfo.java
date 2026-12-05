package com.golemutils.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads the sidebar scoreboard and tab list.
 */
public final class GameInfo {
	private GameInfo() {}

	/**
	 * Returns the sidebar objective title as plain text (Scoreboard.getTitle()).
	 *
	 * @return the title without formatting, or "" if there is no sidebar
	 */
	public static String scoreboardTitle() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return "";
		Objective obj = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
		return obj == null ? "" : TextUtil.strip(TextUtil.toLegacy(obj.getDisplayName()));
	}

	/**
	 * Returns every sidebar line as plain text (Scoreboard.getLines() + removeFormatting).
	 * Lines are built the same way the vanilla sidebar shows them (team prefix + name + suffix).
	 *
	 * @return the lines in no particular order; empty if there is no sidebar
	 */
	public static List<String> scoreboardLines() {
		List<String> lines = new ArrayList<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return lines;
		Scoreboard sb = mc.level.getScoreboard();
		Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (obj == null) return lines;
		for (PlayerScoreEntry entry : sb.listPlayerScores(obj)) {
			if (entry.isHidden()) continue;
			PlayerTeam team = sb.getPlayersTeam(entry.owner());
			Component line = PlayerTeam.formatNameForTeam(team, entry.ownerName());
			lines.add(TextUtil.strip(TextUtil.toLegacy(line)));
		}
		return lines;
	}

	/**
	 * Returns every tab list entry as plain text (TabList.getNames() + removeFormatting).
	 *
	 * @return the entries; empty when not connected
	 */
	public static List<String> tabListNames() {
		List<String> names = new ArrayList<>();
		ClientPacketListener conn = Minecraft.getInstance().getConnection();
		if (conn == null) return names;
		for (PlayerInfo info : conn.getListedOnlinePlayers()) {
			Component display = info.getTabListDisplayName();
			String text = display != null ? TextUtil.toLegacy(display) : info.getProfile().name();
			names.add(TextUtil.strip(text));
		}
		return names;
	}
}
