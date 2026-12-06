package com.valetotemslogtracker;

import com.google.inject.Provides;
import com.valetotemslogtracker.model.FletchStatus;
import com.valetotemslogtracker.model.LogTier;
import com.valetotemslogtracker.model.TotemSiteState;
import com.valetotemslogtracker.overlay.ReservedLogItemOverlay;
import com.valetotemslogtracker.overlay.ValeTotemsPanelOverlay;
import com.valetotemslogtracker.service.AuburnvaleRegion;
import com.valetotemslogtracker.service.LogBasketTracker;
import com.valetotemslogtracker.service.RunTrackerService;
import java.awt.Color;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.CommandExecuted;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Vale Totems Log Tracker",
	description = "Tracks totems remaining vs. logs remaining in Vale Totems and alerts or prevents over-fletching reserved logs",
	tags = {"vale", "totems", "fletching", "logs", "tracker", "auburnvale", "varlamore", "minigame"}
)
public class ValeTotemsLogTrackerPlugin extends Plugin
{
	private static final Color WARNING_RED = new Color(228, 95, 95);

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ValeTotemsLogTrackerConfig config;

	@Inject
	private RunTrackerService runTrackerService;

	@Inject
	private LogBasketTracker logBasketTracker;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ValeTotemsPanelOverlay panelOverlay;

	@Inject
	private ReservedLogItemOverlay reservedLogItemOverlay;

	@Inject
	private Notifier notifier;

	@Inject
	private ChatMessageManager chatMessageManager;

	private boolean pendingVarbitInit = false;
	private volatile boolean cachedInValeArea = false;

	@Override
	protected void startUp()
	{
		overlayManager.add(panelOverlay);
		overlayManager.add(reservedLogItemOverlay);
		clientThread.invokeLater(() ->
		{
			logBasketTracker.loadSavedState();
			runTrackerService.recalculateStatus();
			syncInitialStateFromClient();
		});
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(panelOverlay);
		overlayManager.remove(reservedLogItemOverlay);
		runTrackerService.markVarbitsUninitialized();
		logBasketTracker.resetSessionSnapshots();
		pendingVarbitInit = false;
		cachedInValeArea = false;
	}

	@Provides
	ValeTotemsLogTrackerConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ValeTotemsLogTrackerConfig.class);
	}

	private void syncInitialStateFromClient()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		snapshotAllTotemVarbits();

		ItemContainer inv = client.getItemContainer(InventoryID.INV);
		if (inv != null)
		{
			runTrackerService.updateInventoryItems(inv.getItems(), client.getTickCount());
		}

		ItemContainer worn = client.getItemContainer(InventoryID.WORN);
		if (worn != null)
		{
			runTrackerService.updateEquipmentItems(worn.getItems());
		}

		updateCachedArea();
	}

	private void snapshotAllTotemVarbits()
	{
		List<TotemSiteState> sites = runTrackerService.getTotemSites();
		int[] bases = new int[sites.size()];
		for (int i = 0; i < sites.size(); i++)
		{
			bases[i] = client.getVarbitValue(sites.get(i).getBaseVarbitId());
		}
		runTrackerService.initializeSiteVarbits(bases);
		pendingVarbitInit = false;
	}

	private void updateCachedArea()
	{
		Player localPlayer = client.getLocalPlayer();
		cachedInValeArea = localPlayer != null && AuburnvaleRegion.isInsideValeTotemsArea(localPlayer.getWorldLocation());
	}

	public boolean isInActiveArea()
	{
		if (!config.onlyInValeArea())
		{
			return true;
		}
		return cachedInValeArea;
	}

	public FletchStatus getCurrentStatus()
	{
		return runTrackerService.getCurrentStatus();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		GameState state = event.getGameState();
		if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING)
		{
			runTrackerService.markVarbitsUninitialized();
			logBasketTracker.resetSessionSnapshots();
			pendingVarbitInit = false;
			cachedInValeArea = false;
		}
		else if (state == GameState.LOGGED_IN)
		{
			pendingVarbitInit = true;
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (pendingVarbitInit)
		{
			snapshotAllTotemVarbits();
		}
		updateCachedArea();
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getVarbitId() < 0)
		{
			return;
		}
		runTrackerService.onVarbitChanged(event.getVarbitId(), event.getValue());
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		int groupId = event.getGroupId();
		if (groupId == InterfaceID.BANKMAIN
			|| groupId == InterfaceID.BANK_DEPOSITBOX
			|| groupId == InterfaceID.SHARED_BANK)
		{
			runTrackerService.onBankOpened();
		}
		else if (groupId == InterfaceID.MESSAGEBOX || groupId == InterfaceID.OBJECTBOX)
		{
			clientThread.invokeLater(this::inspectDialogForBasketCheck);
		}
	}

	private void inspectDialogForBasketCheck()
	{
		Widget msgText = client.getWidget(InterfaceID.Messagebox.TEXT);
		if (msgText != null && msgText.getText() != null)
		{
			if (logBasketTracker.onChatMessage(msgText.getText(), runTrackerService.hasOpenBasketCarried()))
			{
				runTrackerService.recalculateStatus();
				return;
			}
		}

		Widget objText = client.getWidget(InterfaceID.Objectbox.TEXT);
		if (objText != null && objText.getText() != null)
		{
			if (logBasketTracker.onChatMessage(objText.getText(), runTrackerService.hasOpenBasketCarried()))
			{
				runTrackerService.recalculateStatus();
			}
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		int containerId = event.getContainerId();
		ItemContainer container = event.getItemContainer();
		if (container == null)
		{
			return;
		}

		if (containerId == InventoryID.WORN)
		{
			runTrackerService.updateEquipmentItems(container.getItems());
			return;
		}

		if (containerId == InventoryID.INV)
		{
			updateCachedArea();
			boolean fletchedFromLog = runTrackerService.updateInventoryItems(container.getItems(), client.getTickCount());
			FletchStatus after = runTrackerService.getCurrentStatus();

			if (fletchedFromLog && isInActiveArea() && after != null && after.isAtOrBelowLogLimit())
			{
				String msg = String.format(
					"Stop fletching! %d %s left for %d remaining %s.",
					after.getTotalLogs(),
					after.getTotalLogs() == 1 ? "log" : "logs",
					after.getTotemsRemaining(),
					after.getTotemsRemaining() == 1 ? "totem" : "totems"
				);
				notifier.notify(config.overfletchNotification(), msg);
			}
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		ChatMessageType type = event.getType();
		if (type != ChatMessageType.GAMEMESSAGE
			&& type != ChatMessageType.SPAM
			&& type != ChatMessageType.MESBOX
			&& type != ChatMessageType.DIALOG)
		{
			return;
		}

		if (logBasketTracker.onChatMessage(event.getMessage(), runTrackerService.hasOpenBasketCarried()))
		{
			runTrackerService.recalculateStatus();
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		MenuAction action = event.getMenuAction();

		// Fast-exit on world/walk/NPC/object clicks with zero string allocations
		if (action == MenuAction.WIDGET_CONTINUE)
		{
			if (runTrackerService.isBasketCarried())
			{
				logBasketTracker.markPendingTransfer(LogBasketTracker.TransferDirection.FROM_BASKET, client.getTickCount());
			}
			return;
		}

		if (action == MenuAction.WIDGET_TARGET_ON_WIDGET)
		{
			handleWidgetTargetOnWidget(event);
			return;
		}

		if (action != MenuAction.CC_OP && action != MenuAction.CC_OP_LOW_PRIORITY)
		{
			return;
		}

		// Track Log Basket / Forestry Basket Fill & Empty (works in Inventory, Bankside, and Worn Cape slot)
		String rawOption = event.getMenuOption();
		if (rawOption == null || rawOption.isEmpty())
		{
			return;
		}

		String cleanOption = rawOption.indexOf('<') >= 0 ? Text.removeTags(rawOption).trim() : rawOption.trim();
		boolean isFill = cleanOption.startsWith("Fill");
		boolean isEmpty = !isFill && cleanOption.startsWith("Empty");
		if (!isFill && !isEmpty)
		{
			return;
		}

		int clickedItemId = resolveClickedItemId(event);
		if (!isBasketClick(event, clickedItemId))
		{
			return;
		}

		int currentTick = client.getTickCount();
		if (isFill)
		{
			logBasketTracker.markPendingTransfer(LogBasketTracker.TransferDirection.INTO_BASKET, currentTick);
		}
		else if (isBankOrDepositOpen())
		{
			logBasketTracker.clearBasket();
			runTrackerService.recalculateStatus();
		}
		else
		{
			logBasketTracker.markPendingTransfer(LogBasketTracker.TransferDirection.FROM_BASKET, currentTick);
		}
	}

	private void handleWidgetTargetOnWidget(MenuOptionClicked event)
	{
		int clickedItemId = resolveClickedItemId(event);
		Widget selectedWidget = client.getSelectedWidget();
		int selectedItemId = selectedWidget != null ? selectedWidget.getItemId() : -1;

		if ((LogTier.isLogBasket(selectedItemId) && LogTier.isValeLog(clickedItemId))
			|| (LogTier.isLogBasket(clickedItemId) && LogTier.isValeLog(selectedItemId)))
		{
			logBasketTracker.markPendingTransfer(LogBasketTracker.TransferDirection.INTO_BASKET, client.getTickCount());
			return;
		}

		if (isKnifeAndLog(selectedItemId, clickedItemId)
			&& isInActiveArea()
			&& runTrackerService.shouldBlockFletching())
		{
			FletchStatus status = runTrackerService.getCurrentStatus();
			if (status == null)
			{
				return;
			}

			String message = String.format(
				"%d %s left for %d remaining %s!",
				status.getTotalLogs(),
				status.getTotalLogs() == 1 ? "log" : "logs",
				status.getTotemsRemaining(),
				status.getTotemsRemaining() == 1 ? "totem" : "totems"
			);

			if (config.blockOverfletching())
			{
				event.consume();
				if (config.sendBlockedChatMessage())
				{
					sendColoredChatMessage("[Vale Totems] Blocked: " + message, WARNING_RED);
				}
			}
			else
			{
				notifier.notify(config.overfletchNotification(), "Stop fletching! " + message);
				if (config.sendBlockedChatMessage())
				{
					sendColoredChatMessage("[Vale Totems] Warning: " + message, WARNING_RED);
				}
			}
		}
	}

	@Subscribe
	public void onOverlayMenuClicked(OverlayMenuClicked event)
	{
		if (event.getOverlay() != panelOverlay)
		{
			return;
		}

		switch (event.getEntry().getOption())
		{
			case ValeTotemsPanelOverlay.MENU_RESET_RUN:
				runTrackerService.resetRun();
				sendColoredChatMessage("[Vale Totems] Run counter reset to 0 / " + config.targetTotems() + ".", Color.CYAN);
				break;
			case ValeTotemsPanelOverlay.MENU_INCREMENT_TOTEM:
				runTrackerService.adjustTotemsUsed(1);
				break;
			case ValeTotemsPanelOverlay.MENU_DECREMENT_TOTEM:
				runTrackerService.adjustTotemsUsed(-1);
				break;
			case ValeTotemsPanelOverlay.MENU_CLEAR_BASKET:
				logBasketTracker.clearBasket();
				runTrackerService.recalculateStatus();
				sendColoredChatMessage("[Vale Totems] Cleared tracked Log Basket count.", Color.CYAN);
				break;
		}
	}

	@Subscribe
	public void onCommandExecuted(CommandExecuted event)
	{
		if ("totemreset".equalsIgnoreCase(event.getCommand()))
		{
			runTrackerService.resetRun();
			sendColoredChatMessage("[Vale Totems] Run counter reset to 0 / " + config.targetTotems() + ".", Color.CYAN);
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (ValeTotemsLogTrackerConfig.CONFIG_GROUP.equals(event.getGroup())
			&& !ValeTotemsLogTrackerConfig.STATE_KEY_BASKET.equals(event.getKey()))
		{
			clientThread.invokeLater(runTrackerService::recalculateStatus);
		}
	}

	private static boolean isBasketClick(MenuOptionClicked event, int clickedItemId)
	{
		if (LogTier.isLogBasket(clickedItemId))
		{
			return true;
		}
		String rawTarget = event.getMenuTarget();
		if (rawTarget == null || rawTarget.isEmpty())
		{
			return false;
		}
		String cleanTarget = Text.removeTags(rawTarget).trim().toLowerCase(Locale.ROOT);
		return cleanTarget.equals("log basket")
			|| cleanTarget.equals("open log basket")
			|| cleanTarget.equals("forestry basket")
			|| cleanTarget.equals("open forestry basket");
	}

	private static boolean isKnifeAndLog(int itemA, int itemB)
	{
		return (LogTier.isKnife(itemA) && LogTier.isValeLog(itemB))
			|| (LogTier.isKnife(itemB) && LogTier.isValeLog(itemA));
	}

	private static int resolveClickedItemId(MenuOptionClicked event)
	{
		int id = event.getItemId();
		if (id > 0)
		{
			return id;
		}
		Widget widget = event.getWidget();
		if (widget != null && widget.getItemId() > 0)
		{
			return widget.getItemId();
		}
		return -1;
	}

	private boolean isBankOrDepositOpen()
	{
		Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		if (bank != null && !bank.isHidden())
		{
			return true;
		}
		Widget deposit = client.getWidget(InterfaceID.BankDepositbox.UNIVERSE);
		return deposit != null && !deposit.isHidden();
	}

	private void sendColoredChatMessage(String text, Color color)
	{
		String formatted = ColorUtil.wrapWithColorTag(text, color);
		chatMessageManager.queue(
			QueuedMessage.builder()
				.type(ChatMessageType.CONSOLE)
				.runeLiteFormattedMessage(formatted)
				.build()
		);
	}
}
