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
import com.farmhand.farming.PatchImplementation;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.config.ConfigManager;

/**
 * Where each patch is. Common patches are built in (from Quest Helper's farm run helpers, see NOTICE.md), and the
 * others are remembered the first time you walk past them.
 */
@Singleton
public class PatchPlaces
{
	private static final String KEY = "place.";
	private static final Map<String, WorldPoint> KNOWN = new HashMap<>();

	static
	{
		put(10548, PatchImplementation.HERB, "", 2670, 3374);
		put(11062, PatchImplementation.HERB, "", 2813, 3463);
		put(12083, PatchImplementation.HERB, "", 3058, 3311);
		put(6967, PatchImplementation.HERB, "", 1738, 3550);
		put(4922, PatchImplementation.HERB, "", 1238, 3726);
		put(15148, PatchImplementation.HERB, "", 3789, 2837);
		put(14391, PatchImplementation.HERB, "", 3605, 3529);
		put(11321, PatchImplementation.HERB, "", 2826, 3694);
		put(11325, PatchImplementation.HERB, "", 2848, 3934);
		put(6192, PatchImplementation.HERB, "", 1582, 3094);
		put(12594, PatchImplementation.TREE, "", 3193, 3231);
		put(11828, PatchImplementation.TREE, "", 3004, 3373);
		put(11573, PatchImplementation.TREE, "", 2936, 3438);
		put(12854, PatchImplementation.TREE, "", 3229, 3459);
		put(9781, PatchImplementation.TREE, "", 2436, 3415);
		put(4922, PatchImplementation.TREE, "", 1232, 3736);
		put(5427, PatchImplementation.TREE, "", 1367, 3322);
		put(9781, PatchImplementation.FRUIT_TREE, "", 2476, 3446);
		put(9777, PatchImplementation.FRUIT_TREE, "", 2490, 3180);
		put(11058, PatchImplementation.FRUIT_TREE, "", 2765, 3213);
		put(11317, PatchImplementation.FRUIT_TREE, "", 2860, 3433);
		put(9265, PatchImplementation.FRUIT_TREE, "", 2347, 3162);
		put(4922, PatchImplementation.FRUIT_TREE, "", 1242, 3758);
		put(5423, PatchImplementation.FRUIT_TREE, "", 1350, 3057);
		put(14651, PatchImplementation.HARDWOOD_TREE, "East", 3715, 3835);
		put(14651, PatchImplementation.HARDWOOD_TREE, "Middle", 3708, 3833);
		put(14651, PatchImplementation.HARDWOOD_TREE, "West", 3702, 3837);
		put(6702, PatchImplementation.HARDWOOD_TREE, "", 1687, 2972);
		put(9770, PatchImplementation.HARDWOOD_TREE, "", 2470, 2704);
		put(11056, PatchImplementation.CALQUAT, "", 2795, 3102);
		put(5423, PatchImplementation.CALQUAT, "", 1366, 3033);
		put(12581, PatchImplementation.CALQUAT, "", 3129, 2406);
	}

	private final ConfigManager configManager;

	@Inject
	PatchPlaces(ConfigManager configManager)
	{
		this.configManager = configManager;
	}

	private static void put(int region, PatchImplementation type, String name, int x, int y)
	{
		KNOWN.put(region + "." + type + "." + name, new WorldPoint(x, y, 0));
	}

	private static String key(FarmingPatch patch)
	{
		return patch.getRegion().getRegionID() + "." + patch.getImplementation() + "." + patch.getName();
	}

	@Nullable
	static WorldPoint builtIn(FarmingPatch patch)
	{
		return KNOWN.get(key(patch));
	}

	/** Where the patch is, or null if nobody has walked past it yet. */
	@Nullable
	public WorldPoint find(FarmingPatch patch)
	{
		WorldPoint known = builtIn(patch);
		if (known != null)
		{
			return known;
		}
		String saved = configManager.getConfiguration(FarmhandConfig.GROUP, KEY + patch.configKey());
		if (saved != null)
		{
			String[] xyz = saved.split(",");
			try
			{
				return new WorldPoint(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
			}
			catch (NumberFormatException | ArrayIndexOutOfBoundsException e)
			{
				// unreadable: learn it again
			}
		}
		return null;
	}

	/** Remembers a patch you're standing near, if it isn't known already. */
	void learn(FarmingPatch patch, WorldPoint at)
	{
		if (find(patch) == null)
		{
			configManager.setConfiguration(FarmhandConfig.GROUP, KEY + patch.configKey(), at.getX() + "," + at.getY() + "," + at.getPlane());
		}
	}
}
