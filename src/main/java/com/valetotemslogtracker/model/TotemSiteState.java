package com.valetotemslogtracker.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TotemSiteState
{
	private final int siteId;
	private final int baseVarbitId;
	private int baseValue;

	public TotemSiteState(int siteId, int baseVarbitId)
	{
		this.siteId = siteId;
		this.baseVarbitId = baseVarbitId;
	}
}
