package com.valetotemslogtracker;

import com.valetotemslogtracker.model.FletchStatus;
import com.valetotemslogtracker.model.LogTier;
import com.valetotemslogtracker.service.AuburnvaleRegion;
import com.valetotemslogtracker.service.LogBasketTracker;
import com.valetotemslogtracker.service.RunTrackerService;
import java.util.ArrayList;
import java.util.List;
import net.runelite.api.Item;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.FlashNotification;
import net.runelite.client.config.Notification;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class RunTrackerAndBasketTest
{
	private StubConfig config;
	private LogBasketTracker basketTracker;
	private RunTrackerService runTracker;

	@Before
	public void setUp()
	{
		config = new StubConfig();
		basketTracker = new LogBasketTracker(null);
		runTracker = new RunTrackerService(config, basketTracker);
		runTracker.initializeSiteVarbits(new int[8]);
	}

	@Test
	public void testOneToOneTotemToLogRule_8Totems8Logs_4Totems4Logs()
	{
		// 8 totems left, 9 logs -> safe to fletch 1 more
		runTracker.updateInventoryItems(buildInventory(
			new Item(ItemID.FLETCHING_KNIFE, 1),
			new Item(ItemID.YEW_LOGS, 9),
			new Item(ItemID.UNSTRUNG_YEW_LONGBOW, 18)
		), 1);

		assertEquals(8, runTracker.getCurrentStatus().getTotemsRemaining());
		assertEquals(9, runTracker.getCurrentStatus().getTotalLogs());
		assertFalse(runTracker.shouldBlockFletching());

		// Fletch 1 more bow -> 8 totems left, 8 logs left -> BLOCK / ALERT!
		boolean fletched = runTracker.updateInventoryItems(buildInventory(
			new Item(ItemID.FLETCHING_KNIFE, 1),
			new Item(ItemID.YEW_LOGS, 8),
			new Item(ItemID.UNSTRUNG_YEW_LONGBOW, 19)
		), 2);
		assertTrue(fletched);
		assertTrue(runTracker.shouldBlockFletching());

		// Build 4 totem bases -> 4 totems used, 4 totems left
		runTracker.onVarbitChanged(VarbitID.ENT_TOTEMS_SITE_1_BASE, 5);
		runTracker.onVarbitChanged(VarbitID.ENT_TOTEMS_SITE_2_BASE, 5);
		runTracker.onVarbitChanged(VarbitID.ENT_TOTEMS_SITE_3_BASE, 5);
		runTracker.onVarbitChanged(VarbitID.ENT_TOTEMS_SITE_4_BASE, 5);

		assertEquals(4, runTracker.getCurrentStatus().getTotemsUsed());
		assertEquals(4, runTracker.getCurrentStatus().getTotemsRemaining());

		// 4 totems left, 5 logs (slot 0 = knife, slots 1..5 = 5 logs):
		// Slot 1 is NOT outlined; the last 4 logs (slots 2, 3, 4, 5) ARE outlined
		runTracker.updateInventoryItems(buildInventory(
			new Item(ItemID.FLETCHING_KNIFE, 1),
			new Item(ItemID.YEW_LOGS, 5)
		), 3);
		FletchStatus fiveLogsStatus = runTracker.getCurrentStatus();
		assertFalse(runTracker.shouldBlockFletching());
		assertEquals(4, fiveLogsStatus.getReservedInventoryLogs());
		assertFalse(fiveLogsStatus.isSlotReserved(1));
		assertTrue(fiveLogsStatus.isSlotReserved(2));
		assertTrue(fiveLogsStatus.isSlotReserved(3));
		assertTrue(fiveLogsStatus.isSlotReserved(4));
		assertTrue(fiveLogsStatus.isSlotReserved(5));

		// 4 totems left, 4 logs (slot 0 = knife, slots 1..4 = 4 logs):
		// All 4 logs ARE outlined AND fletching is blocked
		runTracker.updateInventoryItems(buildInventory(
			new Item(ItemID.FLETCHING_KNIFE, 1),
			new Item(ItemID.YEW_LOGS, 4)
		), 4);
		FletchStatus fourLogsStatus = runTracker.getCurrentStatus();
		assertTrue(runTracker.shouldBlockFletching());
		assertEquals(4, fourLogsStatus.getReservedInventoryLogs());
		assertTrue(fourLogsStatus.isSlotReserved(1));
		assertTrue(fourLogsStatus.isSlotReserved(2));
		assertTrue(fourLogsStatus.isSlotReserved(3));
		assertTrue(fourLogsStatus.isSlotReserved(4));
	}

	@Test
	public void testBuildingTotemBaseAndFletchingNeverMisattributeToPendingBasketFill()
	{
		runTracker.updateInventoryItems(buildInventory(
			new Item(ItemID.LOG_BASKET_CLOSED, 1),
			new Item(ItemID.YEW_LOGS, 8)
		), 1);

		// Simulate clicking Fill on an already-full basket, then immediately fletching a log on the next tick
		basketTracker.markPendingTransfer(LogBasketTracker.TransferDirection.INTO_BASKET, 2);
		boolean fletched = runTracker.updateInventoryItems(buildInventory(
			new Item(ItemID.LOG_BASKET_CLOSED, 1),
			new Item(ItemID.YEW_LOGS, 7),
			new Item(ItemID.UNSTRUNG_YEW_LONGBOW, 1)
		), 2);

		assertTrue(fletched);
		assertEquals(0, basketTracker.getTotalLogs());

		// Building a totem consumes 1 log without creating a fletched item
		runTracker.onVarbitChanged(VarbitID.ENT_TOTEMS_SITE_1_BASE, 5);
		boolean builtFletchFlag = runTracker.updateInventoryItems(buildInventory(
			new Item(ItemID.LOG_BASKET_CLOSED, 1),
			new Item(ItemID.YEW_LOGS, 6),
			new Item(ItemID.UNSTRUNG_YEW_LONGBOW, 1)
		), 5);

		assertFalse(builtFletchFlag);
		assertEquals(7, runTracker.getCurrentStatus().getTotemsRemaining());
		assertEquals(6, runTracker.getCurrentStatus().getTotalLogs());
		assertTrue(runTracker.shouldBlockFletching());
	}

	@Test
	public void testLogBasketCountsTowardTotalLogsAndOutlinesRemainingInventoryNeeded()
	{
		// Case 1: 4 totems left, 4 logs in basket (with <br> formatting like MESBOX), 5 logs in inventory
		// -> 0 logs outlined in inventory
		runTracker.adjustTotemsUsed(4);
		basketTracker.onChatMessage("The basket contains:<br>4 x Magic logs.", false);
		runTracker.updateInventoryItems(buildInventory(
			new Item(ItemID.LOG_BASKET_CLOSED, 1),
			new Item(ItemID.MAGIC_LOGS, 5)
		), 1);

		FletchStatus enoughInBasket = runTracker.getCurrentStatus();
		assertEquals(4, enoughInBasket.getTotemsRemaining());
		assertEquals(4, enoughInBasket.getBasketLogs());
		assertEquals(0, enoughInBasket.getReservedInventoryLogs());
		assertEquals(0, enoughInBasket.getReservedSlotMask());
		assertFalse(runTracker.shouldBlockFletching());

		// Case 2: 8 totems left, 6 logs in basket, 3 logs in inventory (slots 1, 2, 3)
		// -> Only the last 2 logs in inventory (slots 2 & 3) are outlined
		runTracker.resetRun();
		basketTracker.onChatMessage("The basket contains: 6 x Magic logs.", false);
		runTracker.updateInventoryItems(buildInventory(
			new Item(ItemID.LOG_BASKET_CLOSED, 1),
			new Item(ItemID.MAGIC_LOGS, 3)
		), 2);

		FletchStatus status = runTracker.getCurrentStatus();
		assertEquals(8, status.getTotemsRemaining());
		assertEquals(9, status.getTotalLogs());
		assertEquals(6, basketTracker.getCount(LogTier.MAGIC));
		assertEquals(2, status.getReservedInventoryLogs());
		assertFalse(status.isSlotReserved(1));
		assertTrue(status.isSlotReserved(2));
		assertTrue(status.isSlotReserved(3));
		assertFalse(runTracker.shouldBlockFletching());
	}

	@Test
	public void testLoginSnapshotAndBankReset()
	{
		RunTrackerService fresh = new RunTrackerService(config, basketTracker);
		fresh.initializeSiteVarbits(new int[]{5, 5, 5, 0, 0, 0, 0, 0});
		assertEquals(0, fresh.getTotemsUsed());

		fresh.onVarbitChanged(-1, 0); // Varp-only events (-1) are ignored
		assertEquals(0, fresh.getTotemsUsed());

		fresh.onVarbitChanged(VarbitID.ENT_TOTEMS_SITE_4_BASE, 5);
		assertEquals(1, fresh.getTotemsUsed());

		fresh.onBankOpened();
		assertEquals(0, fresh.getTotemsUsed());

		assertTrue(AuburnvaleRegion.isInsideValeTotemsArea(new WorldPoint(1393, 3306, 0)));
	}

	@Test
	public void testOverfletchNotificationDefaultIsFullyInitializedForPanelAndFlash()
	{
		Notification notification = config.overfletchNotification();
		assertTrue(notification.isEnabled());
		assertTrue(notification.isInitialized());
		assertTrue(notification.isOverride());
		assertTrue(notification.isSendWhenFocused());
		assertNotNull(notification.getRequestFocus());
		assertNotNull(notification.getTrayIconType());
		assertNotNull(notification.getSound());
		assertEquals(FlashNotification.FLASH_TWO_SECONDS, notification.getFlash());
		assertNotNull(notification.getFlashColor());
	}

	private static Item[] buildInventory(Item... items)
	{
		List<Item> expanded = new ArrayList<>();
		for (Item item : items)
		{
			if (item.getId() == ItemID.ARROW_SHAFT || item.getId() == ItemID.JAVELIN_SHAFT)
			{
				expanded.add(item);
			}
			else
			{
				for (int i = 0; i < item.getQuantity(); i++)
				{
					expanded.add(new Item(item.getId(), 1));
				}
			}
		}
		return expanded.toArray(new Item[0]);
	}

	private static class StubConfig implements ValeTotemsLogTrackerConfig
	{
		int targetTotems = 8;
		boolean autoResetOnBank = true;
		boolean trackLogBasket = true;

		@Override
		public int targetTotems()
		{
			return targetTotems;
		}

		@Override
		public boolean autoResetOnBank()
		{
			return autoResetOnBank;
		}

		@Override
		public boolean trackLogBasket()
		{
			return trackLogBasket;
		}
	}
}
