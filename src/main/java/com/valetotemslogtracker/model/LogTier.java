package com.valetotemslogtracker.model;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import net.runelite.api.gameval.ItemID;

@Getter
public enum LogTier
{
	REGULAR("Logs", ItemID.LOGS, Set.of("logs", "some logs", "regular logs")),
	OAK("Oak", ItemID.OAK_LOGS, Set.of("oak logs", "some oak logs")),
	WILLOW("Willow", ItemID.WILLOW_LOGS, Set.of("willow logs", "some willow logs")),
	MAPLE("Maple", ItemID.MAPLE_LOGS, Set.of("maple logs", "some maple logs")),
	YEW("Yew", ItemID.YEW_LOGS, Set.of("yew logs", "some yew logs")),
	MAGIC("Magic", ItemID.MAGIC_LOGS, Set.of("magic logs", "some magic logs")),
	REDWOOD("Redwood", ItemID.REDWOOD_LOGS, Set.of("redwood logs", "some redwood logs"));

	private static final Set<Integer> KNIFE_ITEM_IDS = Set.of(
		ItemID.KNIFE,
		ItemID.FLETCHING_KNIFE,
		ItemID.VMQ4_KNIFE,
		ItemID.CASTLE_DRAKAN_ORNATE_KNIFE,
		ItemID.CASTLE_DRAKAN_SHARP_KNIFE
	);

	private static final Set<Integer> BASKET_ITEM_IDS = Set.of(
		ItemID.LOG_BASKET_CLOSED,
		ItemID.LOG_BASKET_OPEN,
		ItemID.FORESTRY_BASKET_CLOSED,
		ItemID.FORESTRY_BASKET_OPEN
	);

	private static final Set<Integer> OPEN_BASKET_ITEM_IDS = Set.of(
		ItemID.LOG_BASKET_OPEN,
		ItemID.FORESTRY_BASKET_OPEN
	);

	/**
	 * Used purely to detect when a raw log in inventory was just fletched into a product
	 * (as opposed to being dropped, banked, or used to build a totem base).
	 */
	private static final Set<Integer> LOG_FLETCH_PRODUCTS = Set.of(
		ItemID.ARROW_SHAFT,
		ItemID.JAVELIN_SHAFT,
		ItemID.UNSTRUNG_SHORTBOW,
		ItemID.UNSTRUNG_LONGBOW,
		ItemID.XBOWS_CROSSBOW_STOCK_WOOD,
		ItemID.WOODEN_SHIELD,
		ItemID.UNSTRUNG_OAK_SHORTBOW,
		ItemID.UNSTRUNG_OAK_LONGBOW,
		ItemID.XBOWS_CROSSBOW_STOCK_OAK,
		ItemID.OAK_SHIELD,
		ItemID.UNSTRUNG_WILLOW_SHORTBOW,
		ItemID.UNSTRUNG_WILLOW_LONGBOW,
		ItemID.XBOWS_CROSSBOW_STOCK_WILLOW,
		ItemID.WILLOW_SHIELD,
		ItemID.UNSTRUNG_MAPLE_SHORTBOW,
		ItemID.UNSTRUNG_MAPLE_LONGBOW,
		ItemID.XBOWS_CROSSBOW_STOCK_MAPLE,
		ItemID.MAPLE_SHIELD,
		ItemID.UNSTRUNG_YEW_SHORTBOW,
		ItemID.UNSTRUNG_YEW_LONGBOW,
		ItemID.XBOWS_CROSSBOW_STOCK_YEW,
		ItemID.YEW_SHIELD,
		ItemID.UNSTRUNG_MAGIC_SHORTBOW,
		ItemID.UNSTRUNG_MAGIC_LONGBOW,
		ItemID.XBOWS_CROSSBOW_STOCK_MAGIC,
		ItemID.MAGIC_SHIELD,
		ItemID.REDWOOD_HIKING_STAFF,
		ItemID.REDWOOD_SHIELD
	);

	private static final Map<Integer, LogTier> BY_LOG_ID;
	private static final Map<String, LogTier> BY_CHECK_NAME;

	static
	{
		Map<Integer, LogTier> byLog = new HashMap<>();
		Map<String, LogTier> byName = new HashMap<>();

		for (LogTier tier : values())
		{
			byLog.put(tier.logItemId, tier);
			for (String name : tier.checkNames)
			{
				byName.put(name.toLowerCase(Locale.ROOT), tier);
			}
		}

		BY_LOG_ID = Collections.unmodifiableMap(byLog);
		BY_CHECK_NAME = Collections.unmodifiableMap(byName);
	}

	private final String displayName;
	private final int logItemId;
	private final Set<String> checkNames;

	LogTier(String displayName, int logItemId, Set<String> checkNames)
	{
		this.displayName = displayName;
		this.logItemId = logItemId;
		this.checkNames = checkNames;
	}

	public static LogTier fromLogItemId(int itemId)
	{
		return BY_LOG_ID.get(itemId);
	}

	public static boolean isValeLog(int itemId)
	{
		return BY_LOG_ID.containsKey(itemId);
	}

	public static boolean isFletchProduct(int itemId)
	{
		return LOG_FLETCH_PRODUCTS.contains(itemId);
	}

	public static LogTier fromCheckName(String rawName)
	{
		if (rawName == null)
		{
			return null;
		}
		String normalized = rawName.trim().toLowerCase(Locale.ROOT);
		if (normalized.endsWith("."))
		{
			normalized = normalized.substring(0, normalized.length() - 1).trim();
		}
		return BY_CHECK_NAME.get(normalized);
	}

	public static boolean isKnife(int itemId)
	{
		return KNIFE_ITEM_IDS.contains(itemId);
	}

	public static boolean isLogBasket(int itemId)
	{
		return BASKET_ITEM_IDS.contains(itemId);
	}

	public static boolean isOpenLogBasket(int itemId)
	{
		return OPEN_BASKET_ITEM_IDS.contains(itemId);
	}
}
