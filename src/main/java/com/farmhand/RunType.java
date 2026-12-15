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

import com.farmhand.farming.PatchImplementation;
import java.util.EnumSet;
import java.util.Set;
import lombok.Getter;
import net.runelite.api.gameval.ItemID;

/**
 * A "run": a group of patches you usually visit together. Each run gets one status line,
 * one "ready" alert and its own skip list.
 */
@Getter
public enum RunType
{
	HERB("Herb run", ItemID.UNIDENTIFIED_RANARR, EnumSet.of(PatchImplementation.HERB)),
	TREE("Tree run", ItemID.YEW_LOGS, EnumSet.of(PatchImplementation.TREE)),
	FRUIT_TREE("Fruit tree run", ItemID.PINEAPPLE, EnumSet.of(PatchImplementation.FRUIT_TREE)),
	HARDWOOD("Hardwood trees", ItemID.MAHOGANY_LOGS, EnumSet.of(PatchImplementation.HARDWOOD_TREE)),
	ALLOTMENT("Allotments", ItemID.CABBAGE, EnumSet.of(PatchImplementation.ALLOTMENT)),
	FLOWER("Flowers", ItemID.FLOWERS_WATERFALL_QUEST_RED, EnumSet.of(PatchImplementation.FLOWER)),
	HOPS("Hops", ItemID.BARLEY, EnumSet.of(PatchImplementation.HOPS)),
	BUSH("Bushes", ItemID.POISONIVY_BERRIES, EnumSet.of(PatchImplementation.BUSH)),
	CACTUS("Cactus", ItemID.CACTUS_SPINE, EnumSet.of(PatchImplementation.CACTUS)),
	SEAWEED("Seaweed", ItemID.GIANT_SEAWEED, EnumSet.of(PatchImplementation.SEAWEED)),
	CALQUAT("Calquat", ItemID.CALQUAT_FRUIT, EnumSet.of(PatchImplementation.CALQUAT)),
	CELASTRUS("Celastrus", ItemID.BATTLESTAFF, EnumSet.of(PatchImplementation.CELASTRUS)),
	REDWOOD("Redwood", ItemID.REDWOOD_LOGS, EnumSet.of(PatchImplementation.REDWOOD)),
	SPIRIT_TREE("Spirit trees", ItemID.SPIRIT_TREE_DUMMY, EnumSet.of(PatchImplementation.SPIRIT_TREE)),
	CRYSTAL_TREE("Crystal tree", ItemID.GAUNTLET_CRYSTAL_SHARD, EnumSet.of(PatchImplementation.CRYSTAL_TREE)),
	MUSHROOM("Mushroom", ItemID.BITTERCAP_MUSHROOM, EnumSet.of(PatchImplementation.MUSHROOM)),
	BELLADONNA("Belladonna", ItemID.NIGHTSHADE, EnumSet.of(PatchImplementation.BELLADONNA)),
	HESPORI("Hespori", ItemID.HESPORI, EnumSet.of(PatchImplementation.HESPORI)),
	ANIMA("Anima", ItemID.ANIMA_KRONOS, EnumSet.of(PatchImplementation.ANIMA)),
	GRAPES("Grapes", ItemID.GRAPES, EnumSet.of(PatchImplementation.GRAPES)),
	CORAL("Coral", ItemID.CORAL_ELKHORN, EnumSet.of(PatchImplementation.CORAL)),
	COMPOST("Compost bins", ItemID.BUCKET_COMPOST, EnumSet.of(PatchImplementation.COMPOST, PatchImplementation.BIG_COMPOST));

	private final String displayName;
	private final int itemId;
	private final Set<PatchImplementation> implementations;

	RunType(String displayName, int itemId, Set<PatchImplementation> implementations)
	{
		this.displayName = displayName;
		this.itemId = itemId;
		this.implementations = implementations;
	}

	/** Compost gives these a bigger harvest. Anywhere else it only cuts the risk of disease, which paying the gardener does better. */
	public boolean isCompostYield()
	{
		return this == HERB || this == ALLOTMENT || this == HOPS || this == SEAWEED || this == CORAL;
	}

	public static RunType forImplementation(PatchImplementation implementation)
	{
		for (RunType type : values())
		{
			if (type.implementations.contains(implementation))
			{
				return type;
			}
		}
		return null;
	}
}
