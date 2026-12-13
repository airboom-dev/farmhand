/*
 * Copyright (c) 2026, Nishchal Gaba
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.farmhand;

import com.farmhand.farming.FarmingPatch;
import com.farmhand.farming.FarmingRegion;
import com.farmhand.farming.FarmingWorld;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.Stroke;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/**
 * Outlines nearby patches that need something. A patch object reads the same varbit as the patch data,
 * so every patch is recognised without a list of object ids.
 */
@Singleton
class PatchOverlay extends Overlay
{
	private static final Color EMPTY = new Color(240, 220, 120);
	private static final Stroke CURRENT = new BasicStroke(3);

	private final Client client;
	private final FarmingWorld world;
	private final FarmhandConfig config;
	private final PatchPlaces places;
	private final RouteGuide guide;
	/** Only touched on the client thread. */
	private final Map<GameObject, FarmingPatch> objects = new HashMap<>();
	private volatile Map<FarmingPatch, PatchStatus> statuses = Collections.emptyMap();

	@Inject
	PatchOverlay(Client client, FarmingWorld world, FarmhandConfig config, PatchPlaces places, RouteGuide guide)
	{
		this.guide = guide;
		this.places = places;
		this.client = client;
		this.world = world;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	void setRuns(List<RunStatus> runs)
	{
		Map<FarmingPatch, PatchStatus> next = new HashMap<>();
		for (RunStatus run : runs)
		{
			for (PatchView view : run.getPatches())
			{
				if (view.isWatched())
				{
					next.put(view.getPatch(), view.getStatus());
				}
			}
		}
		statuses = next;
	}

	void add(GameObject object)
	{
		FarmingPatch patch = patchOf(object);
		if (patch != null)
		{
			objects.put(object, patch);
			places.learn(patch, object.getWorldLocation());
		}
	}

	void remove(GameObject object)
	{
		objects.remove(object);
	}

	void clear()
	{
		objects.clear();
	}

	/** One look through the loaded scene, for when the plugin is switched on while logged in. */
	void scanScene()
	{
		Scene scene = client.getTopLevelWorldView().getScene();
		for (Tile[][] plane : scene.getTiles())
		{
			for (Tile[] row : plane)
			{
				for (Tile tile : row)
				{
					if (tile == null)
					{
						continue;
					}
					for (GameObject object : tile.getGameObjects())
					{
						if (object != null)
						{
							add(object);
						}
					}
				}
			}
		}
	}

	@Nullable
	private FarmingPatch patchOf(GameObject object)
	{
		ObjectComposition composition = client.getObjectDefinition(object.getId());
		int varbit = composition == null ? -1 : composition.getVarbitId();
		if (varbit == -1)
		{
			return null;
		}
		for (FarmingRegion region : world.getRegionsForLocation(object.getWorldLocation()))
		{
			for (FarmingPatch patch : region.getPatches())
			{
				if (patch.getVarbit() == varbit)
				{
					return patch;
				}
			}
		}
		return null;
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		if (!config.highlightPatches() || objects.isEmpty())
		{
			return null;
		}
		Map<FarmingPatch, PatchStatus> current = statuses;
		int plane = client.getTopLevelWorldView().getPlane();
		RouteGuide.Stop stop = guide.getCurrent();
		for (Map.Entry<GameObject, FarmingPatch> e : objects.entrySet())
		{
			PatchStatus status = current.get(e.getValue());
			if (status == null || status == PatchStatus.GROWING || status == PatchStatus.UNKNOWN || e.getKey().getPlane() != plane)
			{
				continue;
			}
			Shape hull = e.getKey().getConvexHull();
			if (hull != null)
			{
				Color color = status == PatchStatus.EMPTY ? EMPTY : status.getColor();
				if (stop != null && stop.getPatch() == e.getValue())
				{
					// The patch the guide is at stands out from the grass around it
					OverlayUtil.renderPolygon(g, hull, color, new Color(color.getRed(), color.getGreen(), color.getBlue(), 60), CURRENT);
				}
				else
				{
					OverlayUtil.renderPolygon(g, hull, color);
				}
			}
		}
		return null;
	}
}
