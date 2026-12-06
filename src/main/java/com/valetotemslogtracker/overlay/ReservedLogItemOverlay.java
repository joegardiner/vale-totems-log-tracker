package com.valetotemslogtracker.overlay;

import com.valetotemslogtracker.ValeTotemsLogTrackerConfig;
import com.valetotemslogtracker.ValeTotemsLogTrackerPlugin;
import com.valetotemslogtracker.model.FletchStatus;
import com.valetotemslogtracker.model.LogTier;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

public class ReservedLogItemOverlay extends WidgetItemOverlay
{
	private final ValeTotemsLogTrackerPlugin plugin;
	private final ValeTotemsLogTrackerConfig config;
	private final ItemManager itemManager;

	@Inject
	public ReservedLogItemOverlay(
		ValeTotemsLogTrackerPlugin plugin,
		ValeTotemsLogTrackerConfig config,
		ItemManager itemManager)
	{
		this.plugin = plugin;
		this.config = config;
		this.itemManager = itemManager;
		showOnInterfaces(InterfaceID.INVENTORY, InterfaceID.BANKSIDE);
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem widgetItem)
	{
		if (!config.highlightReservedLogs() || !plugin.isInActiveArea() || !LogTier.isValeLog(itemId))
		{
			return;
		}

		FletchStatus status = plugin.getCurrentStatus();
		if (status == null || status.getReservedInventoryLogs() <= 0)
		{
			return;
		}

		Widget widget = widgetItem.getWidget();
		int slotIndex = widget != null ? widget.getIndex() : -1;
		if (!status.isSlotReserved(slotIndex))
		{
			return;
		}

		Rectangle bounds = widgetItem.getCanvasBounds();
		if (bounds == null)
		{
			return;
		}

		BufferedImage outline = itemManager.getItemOutline(itemId, widgetItem.getQuantity(), config.outlineColor());
		if (outline != null)
		{
			graphics.drawImage(outline, bounds.x, bounds.y, null);
		}
	}
}
