package com.valetotemslogtracker.overlay;

import com.valetotemslogtracker.ValeTotemsLogTrackerConfig;
import com.valetotemslogtracker.ValeTotemsLogTrackerPlugin;
import com.valetotemslogtracker.model.FletchStatus;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.api.MenuAction;
import net.runelite.client.ui.overlay.OverlayMenuEntry;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.ComponentConstants;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

public class ValeTotemsPanelOverlay extends OverlayPanel
{
	public static final String MENU_RESET_RUN = "Reset Run";
	public static final String MENU_INCREMENT_TOTEM = "+1 Totem Used";
	public static final String MENU_DECREMENT_TOTEM = "-1 Totem Used";
	public static final String MENU_CLEAR_BASKET = "Clear Basket";

	private static final Color SAFE_GREEN = new Color(156, 245, 117);
	private static final Color ALERT_RED = new Color(228, 95, 95);
	private static final Color ALERT_BG = new Color(110, 20, 20, 190);

	private final ValeTotemsLogTrackerPlugin plugin;
	private final ValeTotemsLogTrackerConfig config;

	@Inject
	public ValeTotemsPanelOverlay(ValeTotemsLogTrackerPlugin plugin, ValeTotemsLogTrackerConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);

		getMenuEntries().add(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY, MENU_RESET_RUN, "Vale Totems Log Tracker"));
		getMenuEntries().add(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY, MENU_INCREMENT_TOTEM, "Vale Totems Log Tracker"));
		getMenuEntries().add(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY, MENU_DECREMENT_TOTEM, "Vale Totems Log Tracker"));
		getMenuEntries().add(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY, MENU_CLEAR_BASKET, "Vale Totems Log Tracker"));
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showPanelOverlay() || !plugin.isInActiveArea())
		{
			return null;
		}

		FletchStatus status = plugin.getCurrentStatus();
		if (status == null)
		{
			return null;
		}

		boolean showStopAlert = status.isAtOrBelowLogLimit() && status.getTotalLogs() > 0;

		if (showStopAlert)
		{
			panelComponent.setBackgroundColor(ALERT_BG);
			panelComponent.getChildren().add(
				TitleComponent.builder()
					.text("STOP FLETCHING!")
					.color(ALERT_RED)
					.build()
			);
		}
		else
		{
			panelComponent.setBackgroundColor(ComponentConstants.STANDARD_BACKGROUND_COLOR);
			panelComponent.getChildren().add(
				TitleComponent.builder()
					.text("Vale Totems")
					.color(Color.WHITE)
					.build()
			);
		}

		panelComponent.getChildren().add(
			LineComponent.builder()
				.left("Totems Used:")
				.right(status.getTotemsUsed() + " / " + status.getTargetTotems())
				.rightColor(status.isRunComplete() ? SAFE_GREEN : Color.WHITE)
				.build()
		);

		panelComponent.getChildren().add(
			LineComponent.builder()
				.left("Totems Left:")
				.right(String.valueOf(status.getTotemsRemaining()))
				.rightColor(status.isRunComplete() ? SAFE_GREEN : Color.WHITE)
				.build()
		);

		String logsDisplay = (status.isBasketCarried() && config.trackLogBasket() && status.getBasketLogs() > 0)
			? status.getTotalLogs() + " (" + status.getInventoryLogs() + "+" + status.getBasketLogs() + ")"
			: String.valueOf(status.getTotalLogs());

		panelComponent.getChildren().add(
			LineComponent.builder()
				.left("Logs Left:")
				.right(logsDisplay)
				.rightColor(status.isAtOrBelowLogLimit() ? ALERT_RED : SAFE_GREEN)
				.build()
		);

		return super.render(graphics);
	}
}
