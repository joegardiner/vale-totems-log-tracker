package com.valetotemslogtracker.service;

import com.valetotemslogtracker.ValeTotemsLogTrackerConfig;
import com.valetotemslogtracker.model.LogTier;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.util.Text;

@Slf4j
@Singleton
public class LogBasketTracker
{
	public static final int MAX_BASKET_CAPACITY = 28;
	private static final int MAX_TRANSFER_TICK_DELTA = 2;

	private static final Pattern BR_TAG_PATTERN =
		Pattern.compile("<br\\s*/?>", Pattern.CASE_INSENSITIVE);
	private static final Pattern BASKET_CONTAINS_ITEM_PATTERN =
		Pattern.compile("(\\d+)\\s*x\\s*([^,.]+)");
	private static final Pattern CHOPPED_LOG_PATTERN =
		Pattern.compile("^You get (some .+?)\\.$");

	public enum TransferDirection
	{
		NONE,
		INTO_BASKET,
		FROM_BASKET
	}

	private final ConfigManager configManager;
	private final EnumMap<LogTier, Integer> basketCounts = new EnumMap<>(LogTier.class);
	private final EnumMap<LogTier, Integer> previousInventoryLogs = new EnumMap<>(LogTier.class);

	private boolean inventorySnapshotInitialized = false;
	private TransferDirection pendingDirection = TransferDirection.NONE;
	private int pendingTransferTick = -100;
	private LogTier lastChoppedTier = null;

	@Inject
	public LogBasketTracker(ConfigManager configManager)
	{
		this.configManager = configManager;
	}

	public void loadSavedState()
	{
		basketCounts.clear();
		if (configManager == null)
		{
			return;
		}
		String raw = configManager.getConfiguration(
			ValeTotemsLogTrackerConfig.CONFIG_GROUP,
			ValeTotemsLogTrackerConfig.STATE_KEY_BASKET
		);
		if (raw == null || raw.isEmpty())
		{
			return;
		}
		for (String entry : raw.split(","))
		{
			String[] parts = entry.split(":");
			if (parts.length == 2)
			{
				try
				{
					LogTier tier = LogTier.valueOf(parts[0].trim());
					int count = Integer.parseInt(parts[1].trim());
					if (count > 0)
					{
						basketCounts.put(tier, Math.min(MAX_BASKET_CAPACITY, count));
					}
				}
				catch (IllegalArgumentException ignored)
				{
					// Ignore malformed saved state entries
				}
			}
		}
	}

	private void persistState()
	{
		if (configManager == null)
		{
			return;
		}
		StringBuilder sb = new StringBuilder();
		for (Map.Entry<LogTier, Integer> entry : basketCounts.entrySet())
		{
			if (entry.getValue() != null && entry.getValue() > 0)
			{
				if (sb.length() > 0)
				{
					sb.append(',');
				}
				sb.append(entry.getKey().name()).append(':').append(entry.getValue());
			}
		}
		configManager.setConfiguration(
			ValeTotemsLogTrackerConfig.CONFIG_GROUP,
			ValeTotemsLogTrackerConfig.STATE_KEY_BASKET,
			sb.toString()
		);
	}

	public void resetSessionSnapshots()
	{
		inventorySnapshotInitialized = false;
		previousInventoryLogs.clear();
		pendingDirection = TransferDirection.NONE;
	}

	public void clearBasket()
	{
		if (!basketCounts.isEmpty())
		{
			log.debug("Clearing tracked Log Basket contents");
			basketCounts.clear();
			persistState();
		}
		pendingDirection = TransferDirection.NONE;
	}

	public void markPendingTransfer(TransferDirection direction, int currentTick)
	{
		this.pendingDirection = direction;
		this.pendingTransferTick = currentTick;
	}

	public void onInventoryLogsUpdated(
		Map<LogTier, Integer> currentInventoryLogs,
		int currentTick,
		boolean fletchedFromLog)
	{
		if (fletchedFromLog && pendingDirection == TransferDirection.INTO_BASKET)
		{
			pendingDirection = TransferDirection.NONE;
		}

		if (inventorySnapshotInitialized
			&& pendingDirection != TransferDirection.NONE
			&& (currentTick - pendingTransferTick) <= MAX_TRANSFER_TICK_DELTA)
		{
			boolean changed = false;
			if (pendingDirection == TransferDirection.INTO_BASKET)
			{
				for (LogTier tier : LogTier.values())
				{
					int before = previousInventoryLogs.getOrDefault(tier, 0);
					int after = currentInventoryLogs.getOrDefault(tier, 0);
					int movedIntoBasket = before - after;
					if (movedIntoBasket > 0)
					{
						int roomLeft = Math.max(0, MAX_BASKET_CAPACITY - getTotalLogs());
						int added = Math.min(roomLeft, movedIntoBasket);
						if (added > 0)
						{
							basketCounts.merge(tier, added, Integer::sum);
							changed = true;
						}
					}
				}
			}
			else if (pendingDirection == TransferDirection.FROM_BASKET)
			{
				for (LogTier tier : LogTier.values())
				{
					int before = previousInventoryLogs.getOrDefault(tier, 0);
					int after = currentInventoryLogs.getOrDefault(tier, 0);
					int movedToInventory = after - before;
					if (movedToInventory > 0)
					{
						int existing = basketCounts.getOrDefault(tier, 0);
						int next = Math.max(0, existing - movedToInventory);
						if (next == 0)
						{
							basketCounts.remove(tier);
						}
						else
						{
							basketCounts.put(tier, next);
						}
						changed = true;
					}
				}
			}

			pendingDirection = TransferDirection.NONE;
			if (changed)
			{
				log.debug("Updated Log Basket counts from inventory delta: {}", basketCounts);
				persistState();
			}
		}

		previousInventoryLogs.clear();
		previousInventoryLogs.putAll(currentInventoryLogs);
		inventorySnapshotInitialized = true;
	}

	public boolean onChatMessage(String rawMessage, boolean hasOpenBasketEquippedOrInInventory)
	{
		if (rawMessage == null || rawMessage.isEmpty())
		{
			return false;
		}

		// Fast-path filter before running regexes or tag stripping on unrelated game/spam messages
		boolean mentionsBasket = rawMessage.contains("basket");
		if (!mentionsBasket
			&& (!hasOpenBasketEquippedOrInInventory
				|| (!rawMessage.contains("You get some ") && !rawMessage.contains("nature offerings"))))
		{
			return false;
		}

		String withBreaks = rawMessage.indexOf('<') >= 0
			? BR_TAG_PATTERN.matcher(rawMessage).replaceAll(", ")
			: rawMessage;
		String clean = Text.removeTags(withBreaks).trim();

		if (mentionsBasket)
		{
			if (clean.contains("Your basket is empty.")
				|| clean.contains("The basket is empty.")
				|| clean.contains("You empty your basket.")
				|| clean.contains("You empty your basket into the bank."))
			{
				boolean hadLogs = !basketCounts.isEmpty();
				clearBasket();
				return hadLogs;
			}

			if (clean.contains("Your basket is full")
				|| clean.contains("basket is already full"))
			{
				pendingDirection = TransferDirection.NONE;
				return false;
			}

			int containsIdx = clean.indexOf("The basket contains:");
			if (containsIdx >= 0)
			{
				basketCounts.clear();
				String payload = clean.substring(containsIdx + "The basket contains:".length());
				Matcher matcher = BASKET_CONTAINS_ITEM_PATTERN.matcher(payload);
				while (matcher.find())
				{
					int qty = Integer.parseInt(matcher.group(1));
					LogTier tier = LogTier.fromCheckName(matcher.group(2));
					if (tier != null && qty > 0)
					{
						int roomLeft = Math.max(0, MAX_BASKET_CAPACITY - getTotalLogs());
						int clamped = Math.min(roomLeft, qty);
						if (clamped > 0)
						{
							basketCounts.merge(tier, clamped, Integer::sum);
						}
					}
				}
				pendingDirection = TransferDirection.NONE;
				log.debug("Synced Log Basket from Check message: {}", basketCounts);
				persistState();
				return true;
			}
		}

		if (hasOpenBasketEquippedOrInInventory)
		{
			Matcher chopMatcher = CHOPPED_LOG_PATTERN.matcher(clean);
			if (chopMatcher.matches())
			{
				LogTier choppedTier = LogTier.fromCheckName(chopMatcher.group(1));
				if (choppedTier != null)
				{
					lastChoppedTier = choppedTier;
					if (getTotalLogs() < MAX_BASKET_CAPACITY)
					{
						basketCounts.merge(choppedTier, 1, Integer::sum);
						persistState();
						return true;
					}
				}
			}
			else if (clean.equals("The nature offerings enabled you to chop an extra log.")
				&& lastChoppedTier != null
				&& getTotalLogs() < MAX_BASKET_CAPACITY)
			{
				basketCounts.merge(lastChoppedTier, 1, Integer::sum);
				persistState();
				return true;
			}
		}

		return false;
	}

	public int getCount(LogTier tier)
	{
		if (tier == null)
		{
			return 0;
		}
		return basketCounts.getOrDefault(tier, 0);
	}

	public int getTotalLogs()
	{
		int sum = 0;
		for (int count : basketCounts.values())
		{
			sum += count;
		}
		return sum;
	}

	public Map<LogTier, Integer> getBasketCounts()
	{
		return Collections.unmodifiableMap(basketCounts);
	}
}
