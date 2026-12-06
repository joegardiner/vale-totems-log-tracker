package com.valetotemslogtracker.service;

import java.awt.Polygon;
import net.runelite.api.coords.WorldPoint;

public final class AuburnvaleRegion
{
	private static final Polygon VALE_POLYGON = new Polygon();

	static
	{
		// Covers Auburnvale, Auburn Valley, and Nemus Retreat (all 8 totem sites and local banks)
		VALE_POLYGON.addPoint(1344, 3297);
		VALE_POLYGON.addPoint(1333, 3312);
		VALE_POLYGON.addPoint(1333, 3322);
		VALE_POLYGON.addPoint(1325, 3330);
		VALE_POLYGON.addPoint(1325, 3333);
		VALE_POLYGON.addPoint(1330, 3338);
		VALE_POLYGON.addPoint(1330, 3348);
		VALE_POLYGON.addPoint(1340, 3348);
		VALE_POLYGON.addPoint(1348, 3356);
		VALE_POLYGON.addPoint(1348, 3385);
		VALE_POLYGON.addPoint(1380, 3408);
		VALE_POLYGON.addPoint(1415, 3408);
		VALE_POLYGON.addPoint(1430, 3398);
		VALE_POLYGON.addPoint(1480, 3364);
		VALE_POLYGON.addPoint(1504, 3364);
		VALE_POLYGON.addPoint(1504, 3312);
		VALE_POLYGON.addPoint(1484, 3312);
		VALE_POLYGON.addPoint(1468, 3304);
		VALE_POLYGON.addPoint(1460, 3296);
		VALE_POLYGON.addPoint(1460, 3292);
		VALE_POLYGON.addPoint(1448, 3286);
		VALE_POLYGON.addPoint(1421, 3286);
		VALE_POLYGON.addPoint(1421, 3275);
		VALE_POLYGON.addPoint(1411, 3270);
		VALE_POLYGON.addPoint(1402, 3270);
		VALE_POLYGON.addPoint(1400, 3259);
		VALE_POLYGON.addPoint(1365, 3259);
	}

	private AuburnvaleRegion()
	{
	}

	public static boolean isInsideValeTotemsArea(WorldPoint worldPoint)
	{
		if (worldPoint == null)
		{
			return false;
		}
		return VALE_POLYGON.contains(worldPoint.getX(), worldPoint.getY());
	}
}
