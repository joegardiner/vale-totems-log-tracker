package com.valetotemslogtracker;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class ValeTotemsLogTrackerPluginTest
{
	@SuppressWarnings("unchecked")
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(ValeTotemsLogTrackerPlugin.class);
		RuneLite.main(args);
	}
}
