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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
		// For seeds, one crop for the whole run is simplest. For trees, a better sapling is worth far more, so best first
		boolean saplings = order.get(0).getUnpotted().length > 0;
		if (picks.isEmpty() && !saplings)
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

	/**
	 * A tip to pot the tree seeds you own when they'd beat what the plan plants, or null. Say palm seeds sit in the
	 * Seed Vault with one palm sapling: rather than pineapple in the other patches, pot the palm seeds first.
	 */
	@Nullable
	static String potTip(RunType type, List<Crop> picks, int level, @Nullable PlantingPlan plan, Holdings holdings)
	{
		return potTip(type, picks, level, plan, holdings, null);
	}

	/** The tree seeds worth potting for this run, and how many, or null if none are. */
	@Nullable
	static Map.Entry<Crop, Integer> toPot(RunType type, List<Crop> picks, int level, @Nullable PlantingPlan plan, Holdings holdings)
	{
		Map<Crop, Integer> potting = new LinkedHashMap<>();
		potTip(type, picks, level, plan, holdings, potting);
		return potting.isEmpty() ? null : potting.entrySet().iterator().next();
	}

	@Nullable
	private static String potTip(RunType type, List<Crop> picks, int level, @Nullable PlantingPlan plan, Holdings holdings,
		@Nullable Map<Crop, Integer> potting)
	{
		if (plan == null)
		{
			return null;
		}
		int patches = plan.getUncovered() + plan.getCrops().values().stream().mapToInt(Integer::intValue).sum();
		List<Crop> better = allowed(type, picks).stream().filter(c -> c.getLevel() <= level && c.getUnpotted().length > 0)
			.sorted(Comparator.comparingInt(Crop::getLevel).reversed()).collect(Collectors.toList());
		for (Crop crop : better)
		{
			int pots = holdings.owned(crop.getUnpotted()) / crop.getSeedsPerPatch();
			if (pots == 0)
			{
				continue;
			}
			// Patches the plan fills with saplings you own: better ones stay, worse ones make way
			int higher = 0;
			int now = 0;
			List<Crop> worse = new ArrayList<>();
			for (Map.Entry<Crop, Integer> e : plan.getCrops().entrySet())
			{
				int owned = Math.min(e.getValue(), holdings.owned(e.getKey().getPlantItem()) / e.getKey().getSeedsPerPatch());
				if (e.getKey() == crop)
				{
					now = owned;
				}
				else if (e.getKey().getLevel() > crop.getLevel())
				{
					higher += owned;
				}
				else if (owned > 0)
				{
					worse.add(e.getKey());
				}
			}
			int after = Math.min(patches - higher, holdings.owned(crop.getPlantItem()) / crop.getSeedsPerPatch() + pots);
			if (after <= now)
			{
				return null;
			}
			if (potting != null)
			{
				potting.put(crop, Math.min(holdings.owned(crop.getUnpotted()), (after - now) * crop.getSeedsPerPatch()));
				return null;
			}
			String name = crop.getDisplayName().toLowerCase(Locale.ENGLISH);
			String where = after < patches ? after + " of the " + patches + " patches" : patches == 1 ? "the patch" : "all " + patches + " patches";
			String instead = worse.isEmpty() ? "" : " instead of " + worse.stream().map(c -> c.getDisplayName().toLowerCase(Locale.ENGLISH))
				.collect(Collectors.joining(" and "));
			return "Pot your " + name + " seeds first: put each in a filled plant pot (you need a gardening trowel), water it, and it grows"
				+ " into a sapling in a few minutes. That's " + name + " in " + where + instead + ".";
		}
		return null;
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
