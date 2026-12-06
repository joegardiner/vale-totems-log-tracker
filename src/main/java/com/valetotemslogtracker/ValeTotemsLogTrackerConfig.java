package com.valetotemslogtracker;

import java.awt.Color;
import java.awt.TrayIcon;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.FlashNotification;
import net.runelite.client.config.Notification;
import net.runelite.client.config.NotificationSound;
import net.runelite.client.config.Range;
import net.runelite.client.config.RequestFocusType;

@ConfigGroup(ValeTotemsLogTrackerConfig.CONFIG_GROUP)
public interface ValeTotemsLogTrackerConfig extends Config
{
	String CONFIG_GROUP = "valetotemslogtracker";
	String STATE_KEY_BASKET = "basketState";

	@ConfigItem(
		keyName = "targetTotems",
		name = "Totems Per Run",
		description = "Total number of totems per run (e.g. 8 for full loop, 5 for short loop)",
		position = 0
	)
	@Range(min = 1, max = 20)
	default int targetTotems()
	{
		return 8;
	}

	@ConfigItem(
		keyName = "autoResetOnBank",
		name = "Auto-Reset at Bank",
		description = "Reset totems used back to 0 when opening a bank or deposit box",
		position = 1
	)
	default boolean autoResetOnBank()
	{
		return true;
	}

	@ConfigItem(
		keyName = "trackLogBasket",
		name = "Include Log Basket",
		description = "Include logs inside your Log Basket / Forestry Basket in your total log count",
		position = 2
	)
	default boolean trackLogBasket()
	{
		return true;
	}

	@ConfigItem(
		keyName = "onlyInValeArea",
		name = "Only Active in Vale Area",
		description = "Only enforce log protection and show overlays while in Auburnvale / Nemus Retreat",
		position = 3
	)
	default boolean onlyInValeArea()
	{
		return true;
	}

	@ConfigItem(
		keyName = "blockOverfletching",
		name = "Block Knife on Log",
		description = "Block using a knife on logs when logs remaining <= totems remaining",
		position = 4
	)
	default boolean blockOverfletching()
	{
		return true;
	}

	@ConfigItem(
		keyName = "overfletchNotification",
		name = "Stop Fletching Alert",
		description = "Notification triggered mid-fletch as soon as logs remaining reaches totems remaining",
		position = 5
	)
	default Notification overfletchNotification()
	{
		return Notification.ON
			.withInitialized(true)
			.withOverride(true)
			.withTray(false)
			.withTrayIconType(TrayIcon.MessageType.NONE)
			.withRequestFocus(RequestFocusType.OFF)
			.withSound(NotificationSound.NATIVE)
			.withVolume(100)
			.withTimeout(10000)
			.withGameMessage(true)
			.withFlash(FlashNotification.FLASH_TWO_SECONDS)
			.withFlashColor(new Color(255, 0, 0, 70))
			.withSendWhenFocused(true);
	}

	@ConfigItem(
		keyName = "sendBlockedChatMessage",
		name = "Chat Warning When Blocked",
		description = "Show a chat message when using a knife on logs is blocked",
		position = 6
	)
	default boolean sendBlockedChatMessage()
	{
		return true;
	}

	@ConfigItem(
		keyName = "highlightReservedLogs",
		name = "Outline Reserved Logs",
		description = "Outline the last N logs in your inventory needed for remaining totems",
		position = 7
	)
	default boolean highlightReservedLogs()
	{
		return true;
	}

	@Alpha
	@ConfigItem(
		keyName = "outlineColor",
		name = "Reserved Log Outline Color",
		description = "Outline color drawn on the logs reserved for remaining totems",
		position = 8
	)
	default Color outlineColor()
	{
		return new Color(228, 95, 95, 220);
	}

	@ConfigItem(
		keyName = "showPanelOverlay",
		name = "Show Overlay Panel",
		description = "Show the Totems Used / Totems Left / Logs Left overlay panel",
		position = 9
	)
	default boolean showPanelOverlay()
	{
		return true;
	}
}
