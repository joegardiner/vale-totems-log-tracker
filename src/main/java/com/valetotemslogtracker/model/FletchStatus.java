package com.valetotemslogtracker.model;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class FletchStatus
{
	int totemsUsed;
	int targetTotems;
	int totemsRemaining;

	boolean basketCarried;
	int inventoryLogs;
	int basketLogs;
	int totalLogs;

	/**
	 * Number of logs in the player's inventory reserved for remaining totems,
	 * and a 28-bit bitmask of their inventory slot indices (the last N logs).
	 */
	int reservedInventoryLogs;
	int reservedSlotMask;

	public boolean isRunComplete()
	{
		return targetTotems > 0 && totemsRemaining <= 0;
	}

	/**
	 * Core rule: if there are X totems remaining, you need at least X logs remaining.
	 * If totalLogs <= totemsRemaining, do not fletch any more logs.
	 */
	public boolean isAtOrBelowLogLimit()
	{
		return totemsRemaining > 0 && totalLogs <= totemsRemaining;
	}

	public boolean isSlotReserved(int slotIndex)
	{
		if (slotIndex < 0 || slotIndex >= 28)
		{
			return false;
		}
		return (reservedSlotMask & (1 << slotIndex)) != 0;
	}
}
