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
import com.farmhand.farming.Produce;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;

/**
 * Every crop you can plant, with its level, XP, seeds per patch and protection payment.
 * Constant names match {@link Produce}. Numbers are from the OSRS Wiki's farming tables (see NOTICE.md).
 */
@Getter
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public enum Crop
{
	POTATO(1, 3, 8, 0, 9, 3, ItemID.POTATO_SEED, items(), items(ItemID.BUCKET_COMPOST, 2)),
	ONION(5, 3, 9.5, 0, 10.5, 3, ItemID.ONION_SEED, items(), items(ItemID.SACK_POTATO_10, 1)),
	CABBAGE(7, 3, 10, 0, 11.5, 3, ItemID.CABBAGE_SEED, items(), items(ItemID.SACK_ONION_10, 1)),
	TOMATO(12, 3, 12.5, 0, 14, 3, ItemID.TOMATO_SEED, items(), items(ItemID.SACK_CABBAGE_10, 2)),
	SWEETCORN(20, 3, 17, 0, 19, 3, ItemID.SWEETCORN_SEED, items(), items(ItemID.JUTE_FIBRE, 10)),
	STRAWBERRY(31, 3, 26, 0, 29, 3, ItemID.STRAWBERRY_SEED, items(), items(ItemID.BASKET_APPLE_5, 1)),
	WATERMELON(47, 3, 48.5, 0, 54.5, 3, ItemID.WATERMELON_SEED, items(), items(ItemID.CURRY_LEAF, 10)),
	SNAPE_GRASS(61, 3, 82, 0, 82, 3, ItemID.SNAPE_GRASS_SEED, items(), items(ItemID.JANGERBERRIES, 5)),
	MARIGOLD(2, 1, 8.5, 0, 47, 1, ItemID.MARIGOLD_SEED, items(), items()),
	ROSEMARY(11, 1, 12, 0, 66.5, 1, ItemID.ROSEMARY_SEED, items(), items()),
	NASTURTIUM(24, 1, 19.5, 0, 111, 1, ItemID.NASTURTIUM_SEED, items(), items()),
	WOAD(25, 1, 20.5, 0, 115.5, 1, ItemID.WOAD_SEED, items(), items()),
	LIMPWURT(26, 1, 21.5, 0, 120, 1, ItemID.LIMPWURT_SEED, items(), items()),
	WHITE_LILY(58, 1, 42, 0, 250, 1, ItemID.WHITE_LILY_SEED, items(), items()),
	REDBERRIES(10, 1, 11.5, 64, 4.5, 4, ItemID.REDBERRY_BUSH_SEED, items(), items(ItemID.SACK_CABBAGE_10, 4)),
	CADAVABERRIES(22, 1, 18, 102.5, 7, 4, ItemID.CADAVABERRY_BUSH_SEED, items(), items(ItemID.BASKET_TOMATO_5, 3)),
	DWELLBERRIES(36, 1, 31.5, 177.5, 12, 4, ItemID.DWELLBERRY_BUSH_SEED, items(), items(ItemID.BASKET_STRAWBERRY_5, 3)),
	JANGERBERRIES(48, 1, 50.5, 284.5, 19, 4, ItemID.JANGERBERRY_BUSH_SEED, items(), items(ItemID.WATERMELON, 6)),
	WHITEBERRIES(59, 1, 78, 437.5, 29, 4, ItemID.WHITEBERRY_BUSH_SEED, items(), items(ItemID.BITTERCAP_MUSHROOM, 8)),
	POISON_IVY(70, 1, 120, 675, 45, 4, ItemID.POISONIVY_BUSH_SEED, items(), items()),
	BARLEY(3, 4, 8.5, 0, 9.5, 3, ItemID.BARLEY_SEED, items(), items(ItemID.BUCKET_COMPOST, 3)),
	HAMMERSTONE(4, 4, 9, 0, 10, 3, ItemID.HAMMERSTONE_HOP_SEED, items(), items(ItemID.MARIGOLD, 1)),
	ASGARNIAN(8, 4, 10.9, 0, 12, 3, ItemID.ASGARNIAN_HOP_SEED, items(), items(ItemID.SACK_ONION_10, 1)),
	JUTE(13, 3, 13, 0, 14.5, 3, ItemID.JUTE_SEED, items(), items(ItemID.BARLEY_MALT, 6)),
	YANILLIAN(16, 4, 14.5, 0, 16, 3, ItemID.YANILLIAN_HOP_SEED, items(), items(ItemID.BASKET_TOMATO_5, 1)),
	FLAX(18, 3, 16, 0, 17.5, 3, ItemID.FLAX_SEED, items(), items(ItemID.GRAIN, 6)),
	KRANDORIAN(21, 4, 17.5, 0, 19.5, 3, ItemID.KRANDORIAN_HOP_SEED, items(), items(ItemID.SACK_CABBAGE_10, 3)),
	WILDBLOOD(28, 4, 23, 0, 26, 3, ItemID.WILDBLOOD_HOP_SEED, items(), items(ItemID.NASTURTIUM, 1)),
	HEMP(37, 3, 33, 0, 37, 3, ItemID.HEMP_SEED, items(), items(ItemID.FLAX, 6)),
	COTTON(71, 3, 72, 0, 82, 3, ItemID.COTTON_SEED, items(), items(ItemID.HEMP, 6)),
	GUAM(9, 1, 11, 0, 12.5, 3, ItemID.GUAM_SEED, items(), items()),
	MARRENTILL(14, 1, 13.5, 0, 15, 3, ItemID.MARRENTILL_SEED, items(), items()),
	TARROMIN(19, 1, 16, 0, 18, 3, ItemID.TARROMIN_SEED, items(), items()),
	HARRALANDER(26, 1, 21.5, 0, 24, 3, ItemID.HARRALANDER_SEED, items(), items()),
	RANARR(32, 1, 26.5, 0, 30.5, 3, ItemID.RANARR_SEED, items(), items()),
	TOADFLAX(38, 1, 34, 0, 38.5, 3, ItemID.TOADFLAX_SEED, items(), items()),
	IRIT(44, 1, 43, 0, 48.5, 3, ItemID.IRIT_SEED, items(), items()),
	AVANTOE(50, 1, 54.5, 0, 61.5, 3, ItemID.AVANTOE_SEED, items(), items()),
	KWUARM(56, 1, 69, 0, 78, 3, ItemID.KWUARM_SEED, items(), items()),
	HUASCA(65, 1, 86.5, 0, 110, 3, ItemID.HUASCA_SEED, items(), items()),
	SNAPDRAGON(62, 1, 87.5, 0, 98.5, 3, ItemID.SNAPDRAGON_SEED, items(), items()),
	CADANTINE(67, 1, 106.5, 0, 120, 3, ItemID.CADANTINE_SEED, items(), items()),
	LANTADYME(73, 1, 134.5, 0, 151.5, 3, ItemID.LANTADYME_SEED, items(), items()),
	DWARF_WEED(79, 1, 170.5, 0, 192, 3, ItemID.DWARF_WEED_SEED, items(), items()),
	TORSTOL(85, 1, 199.5, 0, 224.5, 3, ItemID.TORSTOL_SEED, items(), items()),
	GOUTWEED(29, 1, 105, 0, 45, 3, ItemID.VILLAGE_RARE_TUBER, items(), items()),
	OAK(15, 1, 14, 467.3, 0, 0, ItemID.PLANTPOT_OAK_SAPLING, items(ItemID.ACORN, ItemID.PLANTPOT_ACORN, ItemID.PLANTPOT_ACORN_WATERED), items(ItemID.BASKET_TOMATO_5, 1)),
	WILLOW(30, 1, 25, 1456.5, 0, 0, ItemID.PLANTPOT_WILLOW_SAPLING, items(ItemID.WILLOW_SEED, ItemID.PLANTPOT_WILLOW_SEED, ItemID.PLANTPOT_WILLOW_SEED_WATERED), items(ItemID.BASKET_APPLE_5, 1)),
	MAPLE(45, 1, 45, 3403.4, 0, 0, ItemID.PLANTPOT_MAPLE_SAPLING, items(ItemID.MAPLE_SEED, ItemID.PLANTPOT_MAPLE_SEED, ItemID.PLANTPOT_MAPLE_SEED_WATERED), items(ItemID.BASKET_ORANGE_5, 1)),
	YEW(60, 1, 81, 7069.9, 0, 0, ItemID.PLANTPOT_YEW_SAPLING, items(ItemID.YEW_SEED, ItemID.PLANTPOT_YEW_SEED, ItemID.PLANTPOT_YEW_SEED_WATERED), items(ItemID.CACTUS_SPINE, 10)),
	MAGIC(75, 1, 145.5, 13768.3, 0, 0, ItemID.PLANTPOT_MAGIC_TREE_SAPLING, items(ItemID.MAGIC_TREE_SEED, ItemID.PLANTPOT_MAGIC_TREE_SEED, ItemID.PLANTPOT_MAGIC_TREE_SEED_WATERED), items(ItemID.COCONUT, 25)),
	APPLE(27, 1, 22, 1199.5, 8.5, 6, ItemID.PLANTPOT_APPLE_SAPLING, items(ItemID.APPLE_TREE_SEED, ItemID.PLANTPOT_APPLE_SEED, ItemID.PLANTPOT_APPLE_SEED_WATERED), items(ItemID.SWEETCORN, 9)),
	BANANA(33, 1, 28, 1750.5, 10.5, 6, ItemID.PLANTPOT_BANANA_SAPLING, items(ItemID.BANANA_TREE_SEED, ItemID.PLANTPOT_BANANA_SEED, ItemID.PLANTPOT_BANANA_SEED_WATERED), items(ItemID.BASKET_APPLE_5, 4)),
	ORANGE(39, 1, 35.5, 2470.2, 13.5, 6, ItemID.PLANTPOT_ORANGE_SAPLING, items(ItemID.ORANGE_TREE_SEED, ItemID.PLANTPOT_ORANGE_SEED, ItemID.PLANTPOT_ORANGE_SEED_WATERED), items(ItemID.BASKET_STRAWBERRY_5, 3)),
	CURRY(42, 1, 40, 2906.9, 15, 6, ItemID.PLANTPOT_CURRY_SAPLING, items(ItemID.CURRY_TREE_SEED, ItemID.PLANTPOT_CURRY_SEED, ItemID.PLANTPOT_CURRY_SEED_WATERED), items(ItemID.BASKET_BANANA_5, 5)),
	PINEAPPLE(51, 1, 57, 4605, 21.5, 6, ItemID.PLANTPOT_PINEAPPLE_SAPLING, items(ItemID.PINEAPPLE_TREE_SEED, ItemID.PLANTPOT_PINEAPPLE_SEED, ItemID.PLANTPOT_PINEAPPLE_SEED_WATERED), items(ItemID.WATERMELON, 10)),
	PAPAYA(57, 1, 72, 6146.6, 27, 6, ItemID.PLANTPOT_PAPAYA_SAPLING, items(ItemID.PAPAYA_TREE_SEED, ItemID.PLANTPOT_PAPAYA_SEED, ItemID.PLANTPOT_PAPAYA_SEED_WATERED), items(ItemID.PINEAPPLE, 10)),
	PALM(68, 1, 110.5, 10150.1, 41.5, 6, ItemID.PLANTPOT_PALM_SAPLING, items(ItemID.PALM_TREE_SEED, ItemID.PLANTPOT_PALM_SEED, ItemID.PLANTPOT_PALM_SEED_WATERED), items(ItemID.PAPAYA, 15)),
	DRAGONFRUIT(81, 1, 140, 17335, 70, 6, ItemID.PLANTPOT_DRAGONFRUIT_SAPLING, items(ItemID.DRAGONFRUIT_TREE_SEED, ItemID.PLANTPOT_DRAGONFRUIT_SEED, ItemID.PLANTPOT_DRAGONFRUIT_SEED_WATERED), items(ItemID.COCONUT, 15)),
	CACTUS(55, 1, 66.5, 374, 25, 3, ItemID.CACTUS_SEED, items(), items(ItemID.CADAVABERRIES, 6)),
	POTATO_CACTUS(64, 1, 68, 230, 68, 6, ItemID.POTATO_CACTUS_SEED, items(), items(ItemID.SNAPE_GRASS, 8)),
	TEAK(35, 1, 35, 7290, 0, 0, ItemID.PLANTPOT_TEAK_SAPLING, items(ItemID.TEAK_SEED, ItemID.PLANTPOT_TEAK_SEED, ItemID.PLANTPOT_TEAK_SEED_WATERED), items(ItemID.LIMPWURT_ROOT, 15)),
	MAHOGANY(55, 1, 63, 15720, 0, 0, ItemID.PLANTPOT_MAHOGANY_SAPLING, items(ItemID.MAHOGANY_SEED, ItemID.PLANTPOT_MAHOGANY_SEED, ItemID.PLANTPOT_MAHOGANY_SEED_WATERED), items(ItemID.YANILLIAN_HOPS, 25)),
	CAMPHOR(66, 1, 88, 17840, 0, 0, ItemID.PLANTPOT_CAMPHOR_SAPLING, items(ItemID.CAMPHOR_SEED, ItemID.PLANTPOT_CAMPHOR_SEED, ItemID.PLANTPOT_CAMPHOR_SEED_WATERED), items(ItemID.WHITE_BERRIES, 10)),
	IRONWOOD(80, 1, 145, 20380, 0, 0, ItemID.PLANTPOT_IRONWOOD_SAPLING, items(ItemID.IRONWOOD_SEED, ItemID.PLANTPOT_IRONWOOD_SEED, ItemID.PLANTPOT_IRONWOOD_SEED_WATERED), items(ItemID.CURRY_LEAF, 10)),
	ROSEWOOD(92, 1, 252, 23100, 0, 0, ItemID.PLANTPOT_ROSEWOOD_SAPLING, items(ItemID.ROSEWOOD_SEED, ItemID.PLANTPOT_ROSEWOOD_SEED, ItemID.PLANTPOT_ROSEWOOD_SEED_WATERED), items(ItemID.DRAGONFRUIT, 8)),
	ATTAS(76, 1, 100, 0, 0, 0, ItemID.ATTAS_SEED, items(), items()),
	IASOR(76, 1, 100, 0, 0, 0, ItemID.IASOR_SEED, items(), items()),
	KRONOS(76, 1, 100, 0, 0, 0, ItemID.KRONOS_SEED, items(), items()),
	ELKHORN_CORAL(28, 1, 20.5, 0, 24, 6, ItemID.CORAL_ELKHORN_FRAG, items(), items(ItemID.GIANT_SEAWEED, 5)),
	PILLAR_CORAL(52, 1, 52, 0, 60, 6, ItemID.CORAL_PILLAR_FRAG, items(), items(ItemID.CORAL_ELKHORN, 5)),
	UMBRAL_CORAL(77, 1, 136, 0, 159, 6, ItemID.CORAL_UMBRAL_FRAG, items(), items(ItemID.CORAL_PILLAR, 5)),
	SEAWEED(23, 1, 19, 0, 21, 3, ItemID.SEAWEED_SEED, items(), items(ItemID.FOSSIL_NUMULITE, 200)),
	GRAPE(36, 1, 31.5, 625, 40, 5, ItemID.GRAPE_SEED, items(), items()),
	MUSHROOM(53, 1, 61.5, 0, 57.7, 6, ItemID.MUSHROOM_SEED, items(), items()),
	BELLADONNA(63, 1, 91, 0, 512, 1, ItemID.BELLADONNA_SEED, items(), items()),
	CALQUAT(72, 1, 129.5, 12096, 48.5, 6, ItemID.PLANTPOT_CALQUAT_SAPLING, items(ItemID.CALQUAT_TREE_SEED, ItemID.PLANTPOT_CALQUAT_SEED, ItemID.PLANTPOT_CALQUAT_SEED_WATERED), items(ItemID.POISONIVY_BERRIES, 8)),
	SPIRIT_TREE(83, 1, 199.5, 19301, 0, 0, ItemID.PLANTPOT_SPIRIT_TREE_SAPLING, items(ItemID.SPIRIT_TREE_SEED, ItemID.PLANTPOT_SPIRIT_TREE_SEED, ItemID.PLANTPOT_SPIRIT_TREE_SEED_WATERED), items(ItemID.MM_MONKEY_NUTS, 5, ItemID.MM_MONKEY_BAR, 1, ItemID.LUNAR_GROUNDTOOTH, 1)),
	CELASTRUS(85, 1, 200, 14130, 23.5, 3, ItemID.PLANTPOT_CELASTRUS_TREE_SAPLING, items(ItemID.CELASTRUS_TREE_SEED, ItemID.PLANTPOT_CELASTRUS_TREE_SEED, ItemID.PLANTPOT_CELASTRUS_TREE_SEED_WATERED), items(ItemID.CACTUS_POTATO, 8)),
	REDWOOD(90, 1, 230, 22450, 0, 0, ItemID.PLANTPOT_REDWOOD_TREE_SAPLING, items(ItemID.REDWOOD_TREE_SEED, ItemID.PLANTPOT_REDWOOD_TREE_SEED, ItemID.PLANTPOT_REDWOOD_TREE_SEED_WATERED), items(ItemID.DRAGONFRUIT, 6)),
	HESPORI(65, 1, 62, 0, 12600, 1, ItemID.HESPORI_SEED, items(), items()),
	CRYSTAL_TREE(74, 1, 126, 13240, 0, 0, ItemID.PLANTPOT_CRYSTAL_TREE_SAPLING, items(ItemID.CRYSTAL_TREE_SEED, ItemID.PLANTPOT_CRYSTAL_TREE_SEED, ItemID.PLANTPOT_CRYSTAL_TREE_SEED_WATERED), items());

	private final int level;
	private final int seedsPerPatch;
	private final double plantXp;
	private final double checkXp;
	/** XP for each item harvested (or for the whole harvest, where the game gives it once). */
	private final double harvestXp;
	/** The fewest times you get {@link #harvestXp} from one patch, without compost. */
	private final int minHarvest;
	/** The item you plant: a seed, or a sapling for trees. */
	private final int plantItem;
	/** Items that still need turning into {@link #plantItem}: tree seeds and seedlings. */
	private final int[] unpotted;
	/** Gardener's payment as item id, quantity pairs. Empty if the crop can't be protected. */
	private final int[] payment;

	private static int[] items(int... ids)
	{
		return ids;
	}

	/** What to call a protection payment item. */
	/** "25 Coconut", or null if the gardener can't protect this crop. */
	@Nullable
	String paymentText()
	{
		if (payment.length == 0)
		{
			return null;
		}
		List<String> items = new ArrayList<>();
		for (int i = 0; i < payment.length; i += 2)
		{
			items.add(payment[i + 1] + " " + paymentName(payment[i]));
		}
		return String.join(" and ", items);
	}

	static String paymentName(int itemId)
	{
		switch (itemId)
		{
			case ItemID.BARLEY_MALT:
				return "Barley malt";
			case ItemID.BASKET_APPLE_5:
				return "Apples (basket of 5)";
			case ItemID.BASKET_BANANA_5:
				return "Bananas (basket of 5)";
			case ItemID.BASKET_ORANGE_5:
				return "Oranges (basket of 5)";
			case ItemID.BASKET_STRAWBERRY_5:
				return "Strawberries (basket of 5)";
			case ItemID.BASKET_TOMATO_5:
				return "Tomatoes (basket of 5)";
			case ItemID.BITTERCAP_MUSHROOM:
				return "Mushroom";
			case ItemID.BUCKET_COMPOST:
				return "Compost";
			case ItemID.CACTUS_POTATO:
				return "Potato cactus";
			case ItemID.CACTUS_SPINE:
				return "Cactus spine";
			case ItemID.CADAVABERRIES:
				return "Cadava berries";
			case ItemID.COCONUT:
				return "Coconut";
			case ItemID.CORAL_ELKHORN:
				return "Elkhorn coral";
			case ItemID.CORAL_PILLAR:
				return "Pillar coral";
			case ItemID.CURRY_LEAF:
				return "Curry leaf";
			case ItemID.DRAGONFRUIT:
				return "Dragonfruit";
			case ItemID.FLAX:
				return "Flax";
			case ItemID.FOSSIL_NUMULITE:
				return "Numulite";
			case ItemID.GIANT_SEAWEED:
				return "Giant seaweed";
			case ItemID.GRAIN:
				return "Grain";
			case ItemID.HEMP:
				return "Hemp";
			case ItemID.JANGERBERRIES:
				return "Jangerberries";
			case ItemID.JUTE_FIBRE:
				return "Jute fibre";
			case ItemID.LIMPWURT_ROOT:
				return "Limpwurt root";
			case ItemID.LUNAR_GROUNDTOOTH:
				return "Ground tooth";
			case ItemID.MARIGOLD:
				return "Marigolds";
			case ItemID.MM_MONKEY_BAR:
				return "Monkey bar";
			case ItemID.MM_MONKEY_NUTS:
				return "Monkey nuts";
			case ItemID.NASTURTIUM:
				return "Nasturtiums";
			case ItemID.PAPAYA:
				return "Papaya fruit";
			case ItemID.PINEAPPLE:
				return "Pineapple";
			case ItemID.POISONIVY_BERRIES:
				return "Poison ivy berries";
			case ItemID.SACK_CABBAGE_10:
				return "Cabbages (sack of 10)";
			case ItemID.SACK_ONION_10:
				return "Onions (sack of 10)";
			case ItemID.SACK_POTATO_10:
				return "Potatoes (sack of 10)";
			case ItemID.SNAPE_GRASS:
				return "Snape grass";
			case ItemID.SWEETCORN:
				return "Sweetcorn";
			case ItemID.WATERMELON:
				return "Watermelon";
			case ItemID.WHITE_BERRIES:
				return "White berries";
			case ItemID.YANILLIAN_HOPS:
				return "Yanillian hops";
			default:
				return "Protection payment";
		}
	}

	static boolean isPlantItem(int itemId)
	{
		for (Crop crop : values())
		{
			if (crop.plantItem == itemId)
			{
				return true;
			}
		}
		return false;
	}

	/** The crop that grows this, or null if it isn't something you plant. */
	@Nullable
	public static Crop of(Produce produce)
	{
		for (Crop crop : values())
		{
			if (crop.name().equals(produce.name()))
			{
				return crop;
			}
		}
		return null;
	}

	public Produce getProduce()
	{
		return Produce.valueOf(name());
	}

	public String getDisplayName()
	{
		return getProduce().getName();
	}

	public RunType getRunType()
	{
		return RunType.forImplementation(getProduce().getPatchImplementation());
	}

	/** Compost adds to the smallest possible harvest for these patch types. */
	private boolean isCompostYield()
	{
		PatchImplementation type = getProduce().getPatchImplementation();
		return type == PatchImplementation.HERB || type == PatchImplementation.ALLOTMENT || type == PatchImplementation.HOPS;
	}

	/** The least XP one patch of this crop gives if it survives: planting, health check and the smallest harvest. */
	public double minXpPerPatch(CompostChoice compost)
	{
		int harvest = minHarvest + (isCompostYield() ? compost.getExtraHarvest() : 0);
		return plantXp + checkXp + harvestXp * harvest;
	}
}
