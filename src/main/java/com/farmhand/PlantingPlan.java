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

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import lombok.Value;

/** Which crop goes in how many patches. */
@Value
public class PlantingPlan
{
	/** Crop to number of patches, in the order to plant them. */
	Map<Crop, Integer> crops;
	/** Patches left over because none of the chosen seeds are left. */
	int uncovered;

	static PlantingPlan single(Crop crop, int patches)
	{
		return new PlantingPlan(Collections.singletonMap(crop, patches), 0);
	}

	/** The seeds a run may use: your picks, or every crop if you haven't picked any. */
	private static List<Crop> allowed(RunType type, List<Crop> picks)
	{
		return picks.isEmpty()
			? Arrays.stream(Crop.values()).filter(c -> c.getRunType() == type && c != Crop.GOUTWEED).collect(Collectors.toList()) : picks;
	}

	/**
	 * Fills the patches with what you own. One crop that covers every patch is best; otherwise it mixes the allowed
	 * crops, highest level first. If you own none at all, it plans the highest level one so you can see what to get.
	 * Null if you can't plant any of them yet.
	 */
	@Nullable
	static PlantingPlan of(RunType type, List<Crop> picks, int level, int patches, Holdings holdings)
	{
		List<Crop> order = allowed(type, picks).stream().filter(c -> c.getLevel() <= level)
			.sorted(Comparator.comparingInt(Crop::getLevel).reversed()).collect(Collectors.toList());
		if (order.isEmpty())
		{
			return null;
		}
		if (picks.isEmpty())
		{
			for (Crop crop : order)
			{
				if (holdings.owned(crop.getPlantItem()) / crop.getSeedsPerPatch() >= patches)
				{
					return single(crop, patches);
				}
			}
		}
		Map<Crop, Integer> crops = new LinkedHashMap<>();
		int left = patches;
		for (Crop crop : order)
		{
			int n = Math.min(left, holdings.owned(crop.getPlantItem()) / crop.getSeedsPerPatch());
			if (n > 0)
			{
				crops.put(crop, n);
				left -= n;
			}
		}
		return crops.isEmpty() ? single(order.get(0), patches) : new PlantingPlan(crops, left);
	}

	/** How many of the patches your chosen seeds can fill. No choice means any seed you can plant will do. */
	static int coverage(RunType type, List<Crop> picks, int level, int patches, Holdings holdings)
	{
		int covered = 0;
		for (Crop crop : allowed(type, picks))
		{
			if (crop.getLevel() <= level)
			{
				covered += holdings.owned(crop.getPlantItem()) / crop.getSeedsPerPatch();
			}
		}
		return Math.min(patches, covered);
	}

	/** "Ranarr, Toadflax, Snapdragon" */
	static String names(List<Crop> crops)
	{
		return crops.stream().map(Crop::getDisplayName).collect(Collectors.joining(", "));
	}

	/** "seeds", or "saplings" for trees. */
	static String word(RunType type)
	{
		return Arrays.stream(Crop.values()).anyMatch(c -> c.getRunType() == type && c.getUnpotted().length > 0) ? "saplings" : "seeds";
	}

	/** True if you own tree seeds or seedlings that would become more saplings for this run. */
	static boolean canPotMore(RunType type, List<Crop> picks, int level, Holdings holdings)
	{
		return allowed(type, picks).stream().anyMatch(c -> c.getLevel() <= level && holdings.owned(c.getUnpotted()) > 0);
	}

	/** A short warning when the seeds don't cover the patches, or null when they do. */
	static String warning(RunType type, int covered, int patches)
	{
		if (covered >= patches)
		{
			return null;
		}
		return covered == 0 ? "Out of " + word(type) : "Only " + covered + " of " + patches + " " + word(type);
	}
}
