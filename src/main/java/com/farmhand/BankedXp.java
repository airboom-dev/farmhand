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
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.Value;
import net.runelite.api.Experience;

/**
 * The least Farming XP your seeds and saplings will give, if every plant survives. Counts crops you will
 * unlock on the way: if planting your low level seeds gets you to 62, your snapdragons count too.
 */
@Value
public class BankedXp
{
	@Value
	public static class Row
	{
		Crop crop;
		int patches;
		double xp;
		/** Still out of reach, even after planting everything else. */
		boolean locked;
	}

	int level;
	int projectedLevel;
	double totalXp;
	List<Row> rows;
	/** How many full runs of your ticked patches it takes to plant it all. Missing if no patch is ticked. */
	Map<RunType, Integer> runs;

	public static BankedXp of(int xp, Holdings holdings, CompostChoice compostChoice, Map<RunType, Integer> patchesPerRun)
	{
		CompostChoice compost = compostChoice.resolve(holdings);
		Map<Crop, Integer> patches = new EnumMap<>(Crop.class);
		for (Crop crop : Crop.values())
		{
			int n = (holdings.owned(crop.getPlantItem()) + holdings.owned(crop.getUnpotted())) / crop.getSeedsPerPatch();
			if (n > 0)
			{
				patches.put(crop, n);
			}
		}

		int level = Experience.getLevelForXp(xp);
		int projected = level;
		double total;
		while (true)
		{
			total = 0;
			for (Map.Entry<Crop, Integer> e : patches.entrySet())
			{
				if (e.getKey().getLevel() <= projected)
				{
					total += e.getValue() * e.getKey().minXpPerPatch(compost);
				}
			}
			int next = Experience.getLevelForXp((int) Math.min(Experience.MAX_SKILL_XP, xp + total));
			if (next <= projected)
			{
				break;
			}
			projected = next;
		}

		List<Row> rows = new ArrayList<>();
		Map<RunType, Integer> planted = new EnumMap<>(RunType.class);
		for (Map.Entry<Crop, Integer> e : patches.entrySet())
		{
			boolean locked = e.getKey().getLevel() > projected;
			rows.add(new Row(e.getKey(), e.getValue(), e.getValue() * e.getKey().minXpPerPatch(compost), locked));
			if (!locked)
			{
				planted.merge(e.getKey().getRunType(), e.getValue(), Integer::sum);
			}
		}
		rows.sort(Comparator.comparing(Row::isLocked).thenComparing(Comparator.comparingDouble(Row::getXp).reversed()));

		Map<RunType, Integer> runs = new EnumMap<>(RunType.class);
		planted.forEach((type, n) ->
		{
			int perRun = patchesPerRun.getOrDefault(type, 0);
			if (perRun > 0)
			{
				runs.put(type, (n + perRun - 1) / perRun);
			}
		});
		return new BankedXp(level, projected, total, rows, runs);
	}
}
