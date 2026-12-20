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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import lombok.Getter;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

/**
 * Ways to reach a patch. Each place lists its options in order of preference, and the first one you own is
 * suggested unless you choose another. Many pairings follow Quest Helper's farm run helpers (see NOTICE.md).
 */
@Getter
public enum Travel
{
	ARDOUGNE_CLOAK(5, "Ardougne cloak 2+", "choose Ardougne Farm", any(ItemID.ARDY_CAPE_MEDIUM, ItemID.ARDY_CAPE_HARD, ItemID.ARDY_CAPE_ELITE, ItemID.SKILLCAPE_MAX_ARDY)),
	CATHERBY(14, "Catherby teleport", null, any(ItemID.LUNAR_TABLET_CATHERBY_TELEPORT)),
	SAILORS_AMULET(80, "Sailors' amulet", "choose Deepfin Point, then take the charter ship to Catherby", any(ItemID.SAILORS_AMULET), any(ItemID.COINS)),
	EXPLORERS_RING(20, "Explorer's ring 2+", null, any(ItemID.LUMBRIDGE_RING_MEDIUM, ItemID.LUMBRIDGE_RING_HARD, ItemID.LUMBRIDGE_RING_ELITE)),
	XERICS_TALISMAN(16, "Xeric's talisman", "choose Xeric's Glade", any(ItemID.XERIC_TALISMAN)),
	SKILLS_NECKLACE(10, "Skills necklace", "choose Farming Guild", any(ItemID.JEWL_NECKLACE_OF_SKILLS_1, ItemID.JEWL_NECKLACE_OF_SKILLS_2, ItemID.JEWL_NECKLACE_OF_SKILLS_3,
		ItemID.JEWL_NECKLACE_OF_SKILLS_4, ItemID.JEWL_NECKLACE_OF_SKILLS_5, ItemID.JEWL_NECKLACE_OF_SKILLS_6)),
	HARMONY(29, "Harmony island teleport", null, any(ItemID.TELETAB_HARMONY)),
	ECTOPHIAL(55, "Ectophial", null, any(ItemID.ECTOPHIAL)),
	GHOMMALS_HILT(73, "Ghommal's hilt 3+", "choose Trollheim, then walk west to the Stronghold", any(ItemID.CA_OFFHAND_HARD, ItemID.CA_OFFHAND_ELITE, ItemID.CA_OFFHAND_MASTER,
		ItemID.CA_OFFHAND_GRANDMASTER, ItemID.INFERNAL_DEFENDER_GHOMMAL_5, ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER,
		ItemID.INFERNAL_DEFENDER_GHOMMAL_6, ItemID.INFERNAL_DEFENDER_GHOMMAL_6_TROUVER)),
	STONY_BASALT(19, "Stony basalt", null, any(ItemID.STRONGHOLD_TELEPORT_BASALT)),
	ICY_BASALT(4, "Icy basalt", null, any(ItemID.WEISS_TELEPORT_BASALT)),
	QUETZAL_WHISTLE(41, "Quetzal whistle", "choose Hunter Guild", any(ItemID.HG_QUETZALWHISTLE_BASIC, ItemID.HG_QUETZALWHISTLE_ENHANCED, ItemID.HG_QUETZALWHISTLE_PERFECTED,
		ItemID.HG_QUETZALWHISTLE_PERFECTED_INFINITE)),
	QUEST_CAPE(95, "Quest cape", "then fairy ring AJP and walk north-west", any(ItemID.SKILLCAPE_QP, ItemID.SKILLCAPE_QP_TRIMMED)),
	LUMBRIDGE(30, "Lumbridge teleport", null, any(ItemID.POH_TABLET_LUMBRIDGETELEPORT)),
	VARROCK_SPELL(35, "Varrock teleport spell", null, any(ItemID.LAWRUNE), any(ItemID.AIRRUNE), any(ItemID.FIRERUNE)),
	WEALTH_EXCHANGE(66, "Ring of wealth", "choose Grand Exchange, then walk east to the palace", Ids.WEALTH),
	LUMBRIDGE_SPELL(30, "Lumbridge teleport spell", null, any(ItemID.LAWRUNE), any(ItemID.AIRRUNE), any(ItemID.EARTHRUNE)),
	LUMBRIDGE_HOME(30, "Home teleport", "from the standard spellbook"),
	GLORY_DRAYNOR(88, "Amulet of glory", "choose Draynor Village, then walk east to Lumbridge", any(ItemID.AMULET_OF_GLORY_1, ItemID.AMULET_OF_GLORY_2,
		ItemID.AMULET_OF_GLORY_3, ItemID.AMULET_OF_GLORY_4, ItemID.AMULET_OF_GLORY_5, ItemID.AMULET_OF_GLORY_6, ItemID.TRAIL_AMULET_OF_GLORY_1,
		ItemID.TRAIL_AMULET_OF_GLORY_2, ItemID.TRAIL_AMULET_OF_GLORY_3, ItemID.TRAIL_AMULET_OF_GLORY_4, ItemID.TRAIL_AMULET_OF_GLORY_5,
		ItemID.TRAIL_AMULET_OF_GLORY_6, ItemID.AMULET_OF_GLORY_INF)),
	TAVERLEY(43, "Taverley teleport", null, any(ItemID.NZONE_TELETAB_TAVERLEY)),
	WEALTH_TAVERLEY(63, "Ring of wealth", "choose Falador Park, then walk north-west to Taverley", Ids.WEALTH),
	SLAYER_RING(20, "Slayer ring", "choose Stronghold Slayer Cave", any(ItemID.SLAYER_RING_1, ItemID.SLAYER_RING_2, ItemID.SLAYER_RING_3, ItemID.SLAYER_RING_4,
		ItemID.SLAYER_RING_5, ItemID.SLAYER_RING_6, ItemID.SLAYER_RING_7, ItemID.SLAYER_RING_8, ItemID.SLAYER_RING_ETERNAL)),
	ROYAL_SEED_POD(50, "Royal seed pod", "lands at the Grand Tree", any(ItemID.MM2_ROYAL_SEED_POD)),
	SPIRIT_TREE_STRONGHOLD(25, "Spirit tree", "at the Grand Exchange or Tree Gnome Village: choose Gnome Stronghold"),
	SPIRIT_TREE_VILLAGE(60, "Spirit tree", "at the Grand Tree in the Gnome Stronghold or at the Grand Exchange: choose Tree Gnome Village, then ask Elkoy to lead you out of the maze"),
	BRIMHAVEN(35, "Brimhaven teleport", null, any(ItemID.NZONE_TELETAB_BRIMHAVEN)),
	CHARTER_BRIMHAVEN(70, "Charter ship", "to Brimhaven, from Catherby or any other port", any(ItemID.COINS)),
	VARROCK(35, "Varrock teleport", null, any(ItemID.POH_TABLET_VARROCKTELEPORT)),
	RING_OF_WEALTH(9, "Ring of wealth", "choose Falador Park", Ids.WEALTH),
	TELEPORT_CRYSTAL(17, "Teleport crystal", "choose Lletya", any(ItemID.MOURNING_TELEPORT_CRYSTAL_1, ItemID.MOURNING_TELEPORT_CRYSTAL_2, ItemID.MOURNING_TELEPORT_CRYSTAL_3,
		ItemID.MOURNING_TELEPORT_CRYSTAL_4, ItemID.MOURNING_TELEPORT_CRYSTAL_5, ItemID.PRIF_TELEPORT_CRYSTAL)),
	DIGSITE_PENDANT(55, "Digsite pendant", "choose Fossil Island", any(ItemID.NECKLACE_OF_DIGSITE_1, ItemID.NECKLACE_OF_DIGSITE_2, ItemID.NECKLACE_OF_DIGSITE_3,
		ItemID.NECKLACE_OF_DIGSITE_4, ItemID.NECKLACE_OF_DIGSITE_5)),
	ATES_AUBURNVALE(45, "Pendant of ates", "choose Nemus Retreat, then walk north", any(ItemID.PENDANT_OF_ATES)),
	FAIRY_RING_AUBURNVALE(62, "Fairy ring", "code AIS, then walk west"),
	ATES_KASTORI(29, "Pendant of ates", "choose Kastori", any(ItemID.PENDANT_OF_ATES)),
	QUEST_CAPE_AVIUM(25, "Quest cape", "then fairy ring AJP, and walk south-east into the oasis", any(ItemID.SKILLCAPE_QP, ItemID.SKILLCAPE_QP_TRIMMED)),
	FAIRY_RING_AVIUM(25, "Fairy ring", "code AJP, then walk south-east into the oasis"),
	QUETZAL_AVIUM(110, "Quetzal whistle", "choose Colossal Wyrm Remains or Outer Fortis if you built their landing sites, otherwise Hunter Guild; then walk to the oasis",
		any(ItemID.HG_QUETZALWHISTLE_BASIC, ItemID.HG_QUETZALWHISTLE_ENHANCED, ItemID.HG_QUETZALWHISTLE_PERFECTED, ItemID.HG_QUETZALWHISTLE_PERFECTED_INFINITE)),
	HUNTER_CAPE_AVIUM(120, "Hunter cape", "lands in the Hunter Guild; walk south-east to the oasis", any(ItemID.SKILLCAPE_HUNTING, ItemID.SKILLCAPE_HUNTING_TRIMMED)),
	MYTHICAL_CAPE_ANGLERS(90, "Mythical cape", "lands at the Myths' Guild; walk east to Corsair Cove, then take the rowboat south-west of it to the island (or sail there)",
		any(ItemID.MYTHICAL_CAPE, ItemID.SKILLCAPE_MAX_MYTHICAL)),
	HUNTER_CAPE_ANGLERS(95, "Hunter cape", "lands in the Feldip Hunter area; walk south to Corsair Cove, then take the rowboat south-west of it to the island",
		any(ItemID.SKILLCAPE_HUNTING, ItemID.SKILLCAPE_HUNTING_TRIMMED)),
	SPIRIT_TREE_ANGLERS(95, "Spirit tree", "choose Feldip Hills; walk to Corsair Cove, then take the rowboat south-west of it to the island (or sail there)"),
	BOAT_ANGLERS(100, "Your boat", "sail to Anglers' Retreat and moor (51 Sailing); a boat with an inoculation station gets through the fetid water");

	private static class Ids
	{
		static final int[] WEALTH = {ItemID.RING_OF_WEALTH_1, ItemID.RING_OF_WEALTH_2, ItemID.RING_OF_WEALTH_3, ItemID.RING_OF_WEALTH_4, ItemID.RING_OF_WEALTH_5,
			ItemID.RING_OF_WEALTH_I1, ItemID.RING_OF_WEALTH_I2, ItemID.RING_OF_WEALTH_I3, ItemID.RING_OF_WEALTH_I4, ItemID.RING_OF_WEALTH_I5};
	}

	/** Saved instead of a name when you don't want a teleport listed for a place. */
	static final String NOT_LISTED = "NONE";
	/** Enough for any charter ship to Catherby. */
	static final int CHARTER_FARE = 2500;
	static final int[] FAIRY_RING_STAFF = {ItemID.DRAMEN_STAFF, ItemID.LUNAR_MOONCLAN_LIMINAL_STAFF};

	/** Roughly how many tiles there are left to walk to the patch. */
	private final int walk;
	private final String name;
	/** What to do after the teleport, or null if it lands close enough. */
	@Nullable
	private final String note;
	/** Everything you need for it. Any one id from each group will do. */
	private final int[][] items;

	Travel(int walk, String name, @Nullable String note, int[]... items)
	{
		this.walk = walk;
		this.name = name;
		this.note = note;
		this.items = items;
	}

	/** The item to click for this teleport. Empty for spells with no item, spirit trees and ships. */
	public int[] getMainItem()
	{
		return items.length == 0 || items[0][0] == ItemID.COINS ? new int[0] : items[0];
	}

	private static int[] any(int... ids)
	{
		return ids;
	}

	public boolean isFairyRing()
	{
		return this == QUEST_CAPE || this == FAIRY_RING_AUBURNVALE || this == QUEST_CAPE_AVIUM || this == FAIRY_RING_AVIUM;
	}

	/** The options for a patch, best first. Empty if there's no handy item for it. */
	public static List<Travel> options(FarmingPatch patch)
	{
		switch (patch.getRegion().getRegionID())
		{
			case 10548: // Ardougne farm
				return Collections.singletonList(ARDOUGNE_CLOAK);
			case 11062: // Catherby farm
			case 11317: // Catherby fruit tree
				return Arrays.asList(CATHERBY, SAILORS_AMULET);
			case 12083: // Falador farm
				return Collections.singletonList(EXPLORERS_RING);
			case 11828: // Falador Park tree
				return Collections.singletonList(RING_OF_WEALTH);
			case 6967: // Hosidius
				return Collections.singletonList(XERICS_TALISMAN);
			case 4922: // Farming Guild
			case 5021: // Farming Guild, Hespori
				return Collections.singletonList(SKILLS_NECKLACE);
			case 15148: // Harmony Island
				return Collections.singletonList(HARMONY);
			case 14391: // west of Port Phasmatys
				return Collections.singletonList(ECTOPHIAL);
			case 11321: // Troll Stronghold
				return Arrays.asList(GHOMMALS_HILT, STONY_BASALT);
			case 11325: // Weiss
				return Collections.singletonList(ICY_BASALT);
			case 6192: // Civitas illa Fortis
				return Arrays.asList(QUETZAL_WHISTLE, QUEST_CAPE);
			case 12594: // Lumbridge tree
				return Arrays.asList(LUMBRIDGE, LUMBRIDGE_HOME, LUMBRIDGE_SPELL, GLORY_DRAYNOR);
			case 12854: // Varrock tree
				return Arrays.asList(VARROCK, WEALTH_EXCHANGE, VARROCK_SPELL);
			case 11573: // Taverley tree
				return Arrays.asList(TAVERLEY, WEALTH_TAVERLEY);
			case 9781: // Gnome Stronghold, tree and fruit tree
				return Arrays.asList(SLAYER_RING, ROYAL_SEED_POD, SPIRIT_TREE_STRONGHOLD);
			case 9777: // Tree Gnome Village fruit tree
				return Collections.singletonList(SPIRIT_TREE_VILLAGE);
			case 11058: // Brimhaven fruit tree
				return Arrays.asList(BRIMHAVEN, CHARTER_BRIMHAVEN);
			case 9265: // Lletya
				return Collections.singletonList(TELEPORT_CRYSTAL);
			case 14651: // Fossil Island
			case 15008: // Fossil Island, underwater
				return Collections.singletonList(DIGSITE_PENDANT);
			case 5427: // Auburnvale
				return Arrays.asList(ATES_AUBURNVALE, FAIRY_RING_AUBURNVALE);
			case 5423: // Kastori
				return Collections.singletonList(ATES_KASTORI);
			case 6702: // Avium Savannah hardwood, in the Locus Oasis
				return Arrays.asList(QUEST_CAPE_AVIUM, FAIRY_RING_AVIUM, QUETZAL_AVIUM, HUNTER_CAPE_AVIUM);
			case 9770: // Anglers' Retreat hardwood
				return Arrays.asList(MYTHICAL_CAPE_ANGLERS, HUNTER_CAPE_ANGLERS, SPIRIT_TREE_ANGLERS, BOAT_ANGLERS);
			default:
				return Collections.emptyList();
		}
	}

	/** Destinations that only work once you've activated their statue of ates. */
	static final int[] UNLOCKS = {VarbitID.PENDANT_OF_ATES_AUBURN_FOUND, VarbitID.PENDANT_OF_ATES_TLATI_FOUND};

	private int unlockVarbit()
	{
		switch (this)
		{
			case ATES_AUBURNVALE:
				return VarbitID.PENDANT_OF_ATES_AUBURN_FOUND;
			case ATES_KASTORI:
				return VarbitID.PENDANT_OF_ATES_TLATI_FOUND;
			default:
				return -1;
		}
	}

	/** Spells from the standard spellbook, which can't be cast from the others. */
	private boolean needsStandardSpellbook()
	{
		return this == VARROCK_SPELL || this == LUMBRIDGE_SPELL || this == LUMBRIDGE_HOME;
	}

	/** You have everything it needs, and can cast it if it's a spell. */
	boolean isOwned(Holdings holdings)
	{
		if (needsStandardSpellbook() && holdings.getSpellbook() > Holdings.STANDARD_SPELLBOOK)
		{
			return false;
		}
		int unlock = unlockVarbit();
		if (unlock != -1 && !holdings.isUnlocked(unlock))
		{
			return false;
		}
		return Arrays.stream(items).allMatch(ids -> holdings.owned(ids) >= (ids[0] == ItemID.COINS ? CHARTER_FARE : 1));
	}

	/** The patches that are quickest to reach with the teleports you own, quickest first. Places you have no teleport for come last. */
	static List<FarmingPatch> quickest(List<FarmingPatch> patches, int count, Map<Integer, String> choices, Holdings holdings)
	{
		List<FarmingPatch> order = new ArrayList<>(patches);
		order.sort(Comparator.comparingInt(patch ->
		{
			Travel travel = pick(patch, choices.get(patch.getRegion().getRegionID()), holdings);
			return travel == null ? Integer.MAX_VALUE : travel.isOwned(holdings) ? travel.walk : Integer.MAX_VALUE - 1;
		}));
		return order.subList(0, Math.min(count, order.size()));
	}

	/** Your saved choice for the patch; otherwise the first option you own, or simply the first. Null for no teleport. */
	@Nullable
	static Travel pick(FarmingPatch patch, @Nullable String choice, Holdings holdings)
	{
		List<Travel> options = options(patch);
		if (options.isEmpty() || NOT_LISTED.equals(choice))
		{
			return null;
		}
		for (Travel travel : options)
		{
			if (travel.name().equals(choice))
			{
				return travel;
			}
		}
		for (Travel travel : options)
		{
			if (travel.isOwned(holdings))
			{
				return travel;
			}
		}
		return options.get(0);
	}
}
