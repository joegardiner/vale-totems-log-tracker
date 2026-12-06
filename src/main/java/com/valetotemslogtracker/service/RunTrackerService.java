package com.valetotemslogtracker.service;

import com.valetotemslogtracker.ValeTotemsLogTrackerConfig;
import com.valetotemslogtracker.model.FletchStatus;
import com.valetotemslogtracker.model.LogTier;
import com.valetotemslogtracker.model.TotemSiteState;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Item;
import net.runelite.api.gameval.VarbitID;

@Slf4j
@Singleton
public class RunTrackerService
{
	private static final int INVENTORY_SLOTS = 28;

	private final ValeTotemsLogTrackerConfig config;
	private final LogBasketTracker logBasketTracker;

	@Getter
	private final List<TotemSiteState> totemSites;

	@Getter
	private int totemsUsed = 0;

	@Getter
	private boolean varbitsInitialized = false;

	private final EnumMap<LogTier, Integer> inventoryLogsByTier = new EnumMap<>(LogTier.class);
	private final List<Integer> inventoryLogSlots = new ArrayList<>(INVENTORY_SLOTS);
	private int inventoryLogCount = 0;
	private int lastFletchProductCount = 0;
	private boolean inventoryInitialized = false;

	private boolean basketInInventory = false;
	private boolean basketEquipped = false;
	private boolean openBasketInInventory = false;
	private boolean openBasketEquipped = false;

	@Getter
	private volatile FletchStatus currentStatus;

	@Inject
	public RunTrackerService(ValeTotemsLogTrackerConfig config, LogBasketTracker logBasketTracker)
	{
		this.config = config;
		this.logBasketTracker = logBasketTracker;
		this.totemSites = List.of(
			new TotemSiteState(1, VarbitID.ENT_TOTEMS_SITE_1_BASE),
			new TotemSiteState(2, VarbitID.ENT_TOTEMS_SITE_2_BASE),
			new TotemSiteState(3, VarbitID.ENT_TOTEMS_SITE_3_BASE),
			new TotemSiteState(4, VarbitID.ENT_TOTEMS_SITE_4_BASE),
			new TotemSiteState(5, VarbitID.ENT_TOTEMS_SITE_5_BASE),
			new TotemSiteState(6, VarbitID.ENT_TOTEMS_SITE_6_BASE),
			new TotemSiteState(7, VarbitID.ENT_TOTEMS_SITE_7_BASE),
			new TotemSiteState(8, VarbitID.ENT_TOTEMS_SITE_8_BASE)
		);
		recalculateStatus();
	}

	public void markVarbitsUninitialized()
	{
		this.varbitsInitialized = false;
		this.inventoryInitialized = false;
	}

	public void initializeSiteVarbits(int[] baseValues)
	{
		for (int i = 0; i < totemSites.size(); i++)
		{
			totemSites.get(i).setBaseValue(baseValues[i]);
		}
		this.varbitsInitialized = true;
		recalculateStatus();
	}

	public boolean onVarbitChanged(int varbitId, int newValue)
	{
		if (varbitId < 0)
		{
			return false;
		}

		for (TotemSiteState site : totemSites)
		{
			if (site.getBaseVarbitId() == varbitId)
			{
				int previousBase = site.getBaseValue();
				site.setBaseValue(newValue);

				if (varbitsInitialized && previousBase == 0 && newValue > 0)
				{
					// Building a totem base consumes 1 log, so totemsUsed increments immediately (1:1 with logs needed)
					if (totemsUsed >= config.targetTotems())
					{
						totemsUsed = 1;
					}
					else
					{
						totemsUsed++;
					}
					log.debug("Totem site {} base built: totemsUsed={}/{}", site.getSiteId(), totemsUsed, config.targetTotems());
					recalculateStatus();
				}
				return true;
			}
		}
		return false;
	}

	public void resetRun()
	{
		totemsUsed = 0;
		recalculateStatus();
	}

	public void onBankOpened()
	{
		if (config.autoResetOnBank() && totemsUsed > 0)
		{
			resetRun();
		}
	}

	public void adjustTotemsUsed(int delta)
	{
		totemsUsed = Math.max(0, Math.min(config.targetTotems(), totemsUsed + delta));
		recalculateStatus();
	}

	/**
	 * Updates raw log count and slot positions from inventory, returning true if a log was just fletched.
	 */
	public boolean updateInventoryItems(Item[] items, int currentTick)
	{
		int prevLogs = this.inventoryLogCount;
		int prevProducts = this.lastFletchProductCount;
		boolean wasInitialized = this.inventoryInitialized;

		inventoryLogsByTier.clear();
		inventoryLogSlots.clear();
		int newLogCount = 0;
		int newProductCount = 0;
		basketInInventory = false;
		openBasketInInventory = false;

		if (items != null)
		{
			for (int slot = 0; slot < items.length; slot++)
			{
				Item item = items[slot];
				if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
				{
					continue;
				}
				int id = item.getId();
				int qty = item.getQuantity();

				if (LogTier.isLogBasket(id))
				{
					basketInInventory = true;
					if (LogTier.isOpenLogBasket(id))
					{
						openBasketInInventory = true;
					}
					continue;
				}

				LogTier tier = LogTier.fromLogItemId(id);
				if (tier != null)
				{
					inventoryLogsByTier.merge(tier, qty, Integer::sum);
					newLogCount += qty;
					if (slot < INVENTORY_SLOTS)
					{
						inventoryLogSlots.add(slot);
					}
					continue;
				}

				if (LogTier.isFletchProduct(id))
				{
					newProductCount += qty;
				}
			}
		}

		this.inventoryLogCount = newLogCount;
		this.lastFletchProductCount = newProductCount;
		this.inventoryInitialized = true;

		boolean fletchedFromLog = wasInitialized && newLogCount < prevLogs && newProductCount > prevProducts;
		logBasketTracker.onInventoryLogsUpdated(inventoryLogsByTier, currentTick, fletchedFromLog);
		recalculateStatus();

		return fletchedFromLog;
	}

	public void updateEquipmentItems(Item[] items)
	{
		basketEquipped = false;
		openBasketEquipped = false;
		if (items != null)
		{
			for (Item item : items)
			{
				if (item != null && item.getId() > 0 && item.getQuantity() > 0 && LogTier.isLogBasket(item.getId()))
				{
					basketEquipped = true;
					if (LogTier.isOpenLogBasket(item.getId()))
					{
						openBasketEquipped = true;
					}
				}
			}
		}
		recalculateStatus();
	}

	public boolean isBasketCarried()
	{
		return basketInInventory || basketEquipped;
	}

	public boolean hasOpenBasketCarried()
	{
		return openBasketInInventory || openBasketEquipped;
	}

	public void recalculateStatus()
	{
		int target = Math.max(1, config.targetTotems());
		int remaining = Math.max(0, target - totemsUsed);

		boolean basketCarried = isBasketCarried();
		int basketLogs = (config.trackLogBasket() && basketCarried) ? logBasketTracker.getTotalLogs() : 0;
		int totalLogs = inventoryLogCount + basketLogs;

		// If the Log Basket already holds >= remaining totems, 0 inventory logs need outlining;
		// otherwise outline only the last (remaining - basketLogs) logs in the inventory.
		int reservedInInventory = (basketLogs >= remaining) ? 0 : (remaining - basketLogs);
		int slotCount = inventoryLogSlots.size();
		int toOutline = Math.min(slotCount, reservedInInventory);
		int reservedSlotMask = 0;
		for (int i = slotCount - toOutline; i < slotCount; i++)
		{
			int slot = inventoryLogSlots.get(i);
			reservedSlotMask |= (1 << slot);
		}

		this.currentStatus = FletchStatus.builder()
			.totemsUsed(totemsUsed)
			.targetTotems(target)
			.totemsRemaining(remaining)
			.basketCarried(basketCarried)
			.inventoryLogs(inventoryLogCount)
			.basketLogs(basketLogs)
			.totalLogs(totalLogs)
			.reservedInventoryLogs(toOutline)
			.reservedSlotMask(reservedSlotMask)
			.build();
	}

	public boolean shouldBlockFletching()
	{
		FletchStatus status = currentStatus;
		return status != null && status.isAtOrBelowLogLimit();
	}
}
