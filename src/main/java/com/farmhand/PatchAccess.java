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
import com.farmhand.farming.FarmingWorld;
import com.farmhand.farming.PatchImplementation;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarbitID;

/** Works out which patches this account can't use yet, and why. */
@Singleton
public class PatchAccess
{
	private final Client client;
	private final FarmingWorld world;
	private volatile Map<String, String> locked = Collections.emptyMap();

	@Inject
	PatchAccess(Client client, FarmingWorld world)
	{
		this.client = client;
		this.world = world;
	}

	/** Why the patch can't be used yet (e.g. "65 Farming"), or null if it can. */
	@Nullable
	public String lockedBy(FarmingPatch patch)
	{
		return locked.get(patch.configKey());
	}

	public void clear()
	{
		locked = Collections.emptyMap();
	}

	/** Re-checks levels and quests. Call on the client thread while logged in. */
	public void update()
	{
		int farming = client.getRealSkillLevel(Skill.FARMING);
		Map<String, String> next = new HashMap<>();
		for (Set<FarmingPatch> patches : world.getTabs().values())
		{
			for (FarmingPatch patch : patches)
			{
				int level = requiredLevel(patch);
				String reason = farming < level ? level + " Farming" : questLock(patch);
				if (reason != null)
				{
					next.put(patch.configKey(), reason);
				}
			}
		}
		locked = next;
	}

	/** Farming level needed to use the patch at all: its cheapest crop, or the Farming Guild tier. */
	static int requiredLevel(FarmingPatch patch)
	{
		int level = 1;
		RunType type = RunType.forImplementation(patch.getImplementation());
		int cheapest = Integer.MAX_VALUE;
		for (Crop crop : Crop.values())
		{
			if (crop.getRunType() == type)
			{
				cheapest = Math.min(cheapest, crop.getLevel());
			}
		}
		if (cheapest != Integer.MAX_VALUE)
		{
			level = cheapest;
		}
		int region = patch.getRegion().getRegionID();
		if (region == 4922 || region == 5021)
		{
			level = Math.max(level, guildTier(patch.getImplementation()));
		}
		return level;
	}

	private static int guildTier(PatchImplementation type)
	{
		switch (type)
		{
			case HERB:
			case TREE:
			case HESPORI:
			case ANIMA:
				return 65;
			case FRUIT_TREE:
			case SPIRIT_TREE:
			case CELASTRUS:
			case REDWOOD:
				return 85;
			default:
				return 45;
		}
	}

	@Nullable
	private String questLock(FarmingPatch patch)
	{
		switch (patch.getRegion().getRegionID())
		{
			case 11321:
				return unfinished(Quest.MY_ARMS_BIG_ADVENTURE);
			case 11325:
				return unfinished(Quest.MAKING_FRIENDS_WITH_MY_ARM);
			case 15148:
				if (patch.getImplementation() == PatchImplementation.HERB)
				{
					return client.getVarbitValue(VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE) == 1 ? null : "Morytania elite diary";
				}
				return unfinished(Quest.THE_GREAT_BRAIN_ROBBERY);
			case 14391:
			case 13622:
				return unfinished(Quest.PRIEST_IN_PERIL);
			case 6192:
			case 5423:
			case 5427:
			case 5421:
				return unfinished(Quest.CHILDREN_OF_THE_SUN);
			case 6702:
				return unfinished(Quest.THE_RIBBITING_TALE_OF_A_LILY_PAD_LABOUR_DISPUTE);
			case 9265:
				return unfinished(Quest.MOURNINGS_END_PART_I);
			case 14651:
			case 15008:
				return unfinished(Quest.BONE_VOYAGE);
			case 13151:
				return unfinished(Quest.SONG_OF_THE_ELVES);
			case 10300:
				return unfinished(Quest.THE_FREMENNIK_TRIALS);
			case 12581:
				// Part of the island opens during the quest, so only hide it before the quest is started
				return Quest.TROUBLED_TORTUGANS.getState(client) == QuestState.NOT_STARTED ? Quest.TROUBLED_TORTUGANS.getName() : null;
			case 9770:
				return client.getRealSkillLevel(Skill.SAILING) < 51 ? "51 Sailing" : null;
			default:
				return null;
		}
	}

	@Nullable
	private String unfinished(Quest quest)
	{
		return quest.getState(client) == QuestState.FINISHED ? null : quest.getName();
	}
}
