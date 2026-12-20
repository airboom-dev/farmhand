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
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import lombok.Builder;
import lombok.Value;
import net.runelite.api.gameval.ItemID;

/** The packing list for one trip. */
@Value
public class RunSetup
{
	/** Patches where compost does nothing or can't be used. */
	static final Set<RunType> NO_COMPOST = EnumSet.of(RunType.HESPORI, RunType.GRAPES, RunType.CRYSTAL_TREE, RunType.ANIMA, RunType.COMPOST);

	@Value
	@Builder(toBuilder = true)
	public static class Entry
	{
		String name;
		/** Extra help under the name, such as where a teleport leads. */
		@Nullable
		String note;
		/** Any of these will do. The first is the one to show. */
		int[] itemIds;
		int needed;
		int carried;
		/** Waiting at the tool leprechaun, so there's no need to pack it. */
		int leprechaun;
		int owned;
		/** Where to fetch it from. */
		String where;
		/** Saves time, but the run works without it. */
		boolean optional;
		/** Needed once however many runs are on the trip. */
		boolean once;
		/** For a teleport: the patch it's for, so you can choose another way there. */
		@Nullable
		FarmingPatch travelTo;

		/** How many you could fetch right now from somewhere you've stored them. */
		public int getFetchable()
		{
			return Math.max(0, Math.min(getMissing(), owned - carried - leprechaun));
		}

		/** "9 Lantadyme seed (seed vault)" */
		public String describe()
		{
			return getFetchable() + " " + name + " (" + getShortPlace() + ")";
		}

		public String getShortPlace()
		{
			return where.replace("In your bank", "bank").replace("In the seed vault", "seed vault").replace("At the leprechaun", "leprechaun");
		}

		/** How many you still have to fetch. */
		public int getMissing()
		{
			return Math.max(0, needed - carried - leprechaun);
		}
	}

	@Value
	@Builder
	public static class Options
	{
		CompostChoice compost;
		boolean payForProtection;
		/** Pay gardeners to remove old trees instead of chopping them. */
		boolean payToClear;
		/** Chop trees and hardwoods down yourself, for the roots and logs. */
		boolean chopTrees;
		/** Pick what's ready and clear what died, but plant nothing. */
		boolean harvestOnly;
		boolean bringTools;
		boolean needsRake;
		boolean needsDibber;
		boolean travel;
		/** Fairy rings need a dramen or lunar staff until the Lumbridge elite diary is done. */
		boolean needsFairyStaff;
		/** Saved teleport choices, by region id. */
		@Builder.Default
		Map<Integer, String> travelChoices = Collections.emptyMap();
		@Builder.Default
		List<Kit.KitItem> kit = Collections.emptyList();
	}

	static final int[] AXES = {ItemID.RUNE_AXE, ItemID.DRAGON_AXE, ItemID.INFERNAL_AXE, ItemID.INFERNAL_AXE_EMPTY, ItemID.CRYSTAL_AXE, ItemID._3A_AXE,
		ItemID.TRAIL_GILDED_AXE, ItemID.ADAMANT_AXE, ItemID.MITHRIL_AXE, ItemID.BLACK_AXE, ItemID.STEEL_AXE, ItemID.IRON_AXE, ItemID.BRONZE_AXE};

	/** What the trip is, e.g. "Lantadyme for 9 patches", or why there's nothing to pack. */
	String summary;
	/** Set when your chosen seeds don't cover the trip. */
	@Nullable
	String warning;
	List<Entry> entries;
	/** The patches to visit, with what to do there. */
	Map<FarmingPatch, PatchJob> patches;

	/** You're carrying something to plant on this trip, so you can set off. */
	boolean hasSeedsOnYou()
	{
		return entries.stream().anyMatch(e -> e.getCarried() > 0 && Crop.isPlantItem(e.getItemIds()[0]));
	}

	/** You're carrying seeds or saplings, and there are no more to collect, so the guide can start. */
	boolean isReadyToGo()
	{
		if (isHarvestOnly())
		{
			return toFetch().stream().allMatch(Entry::isOptional);
		}
		return hasSeedsOnYou() && toFetch().stream().noneMatch(e -> Crop.isPlantItem(e.getItemIds()[0]));
	}

	/** Nothing to plant anywhere on this trip. */
	boolean isHarvestOnly()
	{
		return !patches.isEmpty() && patches.values().stream().allMatch(PatchJob::isHarvestOnly);
	}

	/** Tools waiting at the tool leprechaun. Packing can't fetch them, so you take them out at your first patch. */
	List<Entry> atLeprechaun()
	{
		return entries.stream().filter(e -> e.isOnce() && e.getLeprechaun() > 0 && e.getCarried() < e.getNeeded()).collect(Collectors.toList());
	}

	/** What's still in storage and should come along. */
	List<Entry> toFetch()
	{
		return entries.stream().filter(e -> e.getFetchable() > 0).collect(Collectors.toList());
	}

	/** The patches this trip is for: every one that isn't still growing, or all of them if they all are. */
	static List<PatchView> due(List<PatchView> views)
	{
		List<PatchView> due = views.stream().filter(v -> v.getStatus() != PatchStatus.GROWING).collect(Collectors.toList());
		return due.isEmpty() ? views : due;
	}

	/** Whether any of the patches has something to do now. */
	static boolean hasDue(List<PatchView> views)
	{
		return views.stream().anyMatch(v -> v.getStatus() != PatchStatus.GROWING);
	}

	/** Whether a gardener removes what's in the patch. Only they can clear a redwood, and fruit trees have no roots to save. */
	private static boolean paysToClear(RunType type, Options options)
	{
		switch (type)
		{
			case REDWOOD:
				return true;
			case TREE:
			case HARDWOOD:
				return options.isPayToClear() && !options.isChopTrees();
			case FRUIT_TREE:
				return options.isPayToClear();
			default:
				return false;
		}
	}

	/** Trees that only come down with an axe, unless a gardener does it. */
	private static boolean needsAxe(RunType type)
	{
		return type == RunType.TREE || type == RunType.HARDWOOD || type == RunType.FRUIT_TREE || type == RunType.CELASTRUS || type == RunType.CRYSTAL_TREE;
	}

	/** What a gardener charges to remove an old tree, or 0 where they don't. */
	private static int clearingFee(RunType type)
	{
		switch (type)
		{
			case TREE:
			case FRUIT_TREE:
			case HARDWOOD:
				return 200;
			case REDWOOD:
				return 2000;
			default:
				return 0;
		}
	}

	/** @param toClear how many of the patches still have something in them */
	public static RunSetup of(RunType type, List<FarmingPatch> patches, int toClear, @Nullable PlantingPlan plan, Options options, Holdings holdings)
	{
		return of(type, patches, toClear, plan, null, options, holdings);
	}

	public static RunSetup of(RunType type, List<FarmingPatch> patches, int toClear, @Nullable PlantingPlan plan, @Nullable String warning,
		Options options, Holdings holdings)
	{
		if (patches.isEmpty())
		{
			return new RunSetup(type.getDisplayName() + ": no patches ticked or unlocked", null, Collections.emptyList(), Collections.emptyMap());
		}
		if (plan == null)
		{
			return new RunSetup(type.getDisplayName() + ": your Farming level is too low", null, Collections.emptyList(), Collections.emptyMap());
		}
		int n = patches.size();
		ListBuilder list = new ListBuilder(holdings);
		boolean sapling = false;
		for (Map.Entry<Crop, Integer> e : plan.getCrops().entrySet())
		{
			Crop crop = e.getKey();
			sapling = crop.getUnpotted().length > 0;
			list.add(crop.getDisplayName() + (sapling ? " sapling" : " seed"), e.getValue() * crop.getSeedsPerPatch(), crop.getPlantItem());
		}

		// Paying a gardener removes all risk of disease, and only these crops give more for compost
		String payment = options.isPayForProtection() ? payment(plan, holdings) : null;
		// Crops whose payment you own enough of. The others get compost instead
		Set<Crop> payable = new HashSet<>();
		if (options.isPayForProtection())
		{
			for (Map.Entry<Crop, Integer> e : plan.getCrops().entrySet())
			{
				if (canPay(e.getKey(), e.getValue(), holdings))
				{
					payable.add(e.getKey());
				}
			}
		}
		String somePayment = payable.isEmpty() ? null : payable.stream().map(Crop::paymentText).collect(Collectors.joining(", or "));
		boolean yields = type.isCompostYield();
		CompostChoice compost = options.getCompost().resolve(holdings);
		boolean composts = compost != CompostChoice.NONE && !NO_COMPOST.contains(type);
		Map<FarmingPatch, PatchJob> jobs = new LinkedHashMap<>();
		String crops = plan.getCrops().keySet().stream().map(Crop::getDisplayName).collect(Collectors.joining(" or "));
		for (FarmingPatch patch : patches)
		{
			String pay = patch.getFarmer() == -1 ? null : payment != null ? payment : somePayment;
			jobs.put(patch, new PatchJob(crops, composts && (yields || patch.getFarmer() == -1 || payment == null), pay, paysToClear(type, options)));
		}
		int planted = plan.getCrops().values().stream().mapToInt(Integer::intValue).sum();
		int toCompost = (int) Math.min(planted, jobs.values().stream().filter(PatchJob::isCompost).count());
		if (toCompost > 0)
		{
			if (compost == CompostChoice.BOTTOMLESS)
			{
				list.add(list.entry(compost.getName(), 1, compost.getItemId()).once(true).note("Or bring buckets of compost"));
			}
			else
			{
				list.add(compost.getName(), toCompost, compost.getItemId());
			}
		}
		if (options.isPayForProtection())
		{
			int gardeners = (int) patches.stream().filter(p -> p.getFarmer() != -1).count();
			for (Map.Entry<Crop, Integer> e : plan.getCrops().entrySet())
			{
				int paid = Math.min(gardeners, e.getValue());
				int[] wants = e.getKey().getPayment();
				for (int i = 0; paid > 0 && i < wants.length; i += 2)
				{
					// Only worth chasing if you own enough; otherwise it's a nice to have
					list.add(list.entry(Crop.paymentName(wants[i]), wants[i + 1] * paid, wants[i]).optional(!payable.contains(e.getKey()))
						.note("For the gardener (" + e.getKey().getDisplayName() + "), take it as notes"));
				}
				gardeners -= paid;
			}
		}
		if (paysToClear(type, options) && toClear > 0)
		{
			list.add(list.entry("Coins", clearingFee(type) * toClear, ItemID.COINS).note("To clear " + toClear + (toClear == 1 ? " old tree" : " old trees")));
		}
		if (options.isBringTools())
		{
			list.add(list.entry("Spade", 1, ItemID.SPADE).once(true));
			if (toClear > 0 && needsAxe(type) && !paysToClear(type, options))
			{
				list.add(list.entry("Axe", 1, AXES).once(true).note("To chop the old trees. Any you can use"));
			}
			if (options.isNeedsRake())
			{
				list.add(list.entry("Rake", 1, ItemID.RAKE).once(true));
			}
			if (options.isNeedsDibber() && !sapling)
			{
				list.add(list.entry("Seed dibber", 1, ItemID.DIBBER).once(true));
			}
			addSecateurs(list, type);
		}
		if (options.isTravel())
		{
			addTravel(list, patches, options, holdings);
		}
		for (Kit.KitItem item : options.getKit())
		{
			list.add(list.entry(item.getName(), item.getQuantity(), item.getItemIds()).once(true).note("My kit"));
		}
		String summary = plan.getCrops().entrySet().stream()
			.map(e -> e.getKey().getDisplayName() + " for " + e.getValue() + (e.getValue() == 1 ? " patch" : " patches")).collect(Collectors.joining("<br>"));
		return new RunSetup(summary, warning, merge(list.entries), jobs);
	}

	/** A trip with nothing to plant: pick what's ready and clear what died. Still needs the spade, and the secateurs pay off. */
	static RunSetup harvest(RunType type, List<FarmingPatch> patches, @Nullable String warning, Options options, Holdings holdings)
	{
		ListBuilder list = new ListBuilder(holdings);
		Map<FarmingPatch, PatchJob> jobs = new LinkedHashMap<>();
		patches.forEach(p -> jobs.put(p, PatchJob.harvest()));
		if (options.isBringTools())
		{
			list.add(list.entry("Spade", 1, ItemID.SPADE).once(true).note("To clear dead crops"));
			addSecateurs(list, type);
		}
		if (options.isTravel())
		{
			addTravel(list, patches, options, holdings);
		}
		for (Kit.KitItem item : options.getKit())
		{
			list.add(list.entry(item.getName(), item.getQuantity(), item.getItemIds()).once(true).note("My kit"));
		}
		int n = patches.size();
		return new RunSetup("Harvest only: " + n + (n == 1 ? " patch" : " patches") + ", nothing to plant", warning, merge(list.entries), jobs);
	}

	/** Magic secateurs give more herbs, allotment crops and hops. They work worn, which saves an inventory slot. */
	private static void addSecateurs(ListBuilder list, RunType type)
	{
		if (type == RunType.HERB || type == RunType.ALLOTMENT || type == RunType.HOPS)
		{
			list.add(list.entry("Magic secateurs", 1, ItemID.FAIRY_ENCHANTED_SECATEURS).once(true).optional(true).note("Wear them: they work equipped and free a slot"));
		}
	}

	/** What the gardener wants for each patch, e.g. "25 Coconut", or null if the crop can't be protected or you don't own enough for all of them. */
	@Nullable
	private static boolean canPay(Crop crop, int patches, Holdings holdings)
	{
		int[] payment = crop.getPayment();
		if (payment.length == 0)
		{
			return false;
		}
		for (int i = 0; i < payment.length; i += 2)
		{
			if (holdings.owned(payment[i]) < payment[i + 1] * patches)
			{
				return false;
			}
		}
		return true;
	}

	/** Adds tree seeds to pot to the list, so you see them while packing. */
	static RunSetup withPotting(RunSetup setup, Crop crop, int seeds, Holdings holdings)
	{
		ListBuilder list = new ListBuilder(holdings);
		list.add(list.entry(crop.getDisplayName() + " seeds to pot", seeds, crop.getUnpotted()).optional(true)
			.note("Pot them in filled plant pots (gardening trowel), water them, and they're saplings in a few minutes"));
		List<Entry> entries = new ArrayList<>(list.entries);
		entries.addAll(setup.getEntries());
		return new RunSetup(setup.getSummary(), setup.getWarning(), entries, setup.getPatches());
	}

	private static String payment(PlantingPlan plan, Holdings holdings)
	{
		Set<String> wants = new LinkedHashSet<>();
		for (Map.Entry<Crop, Integer> e : plan.getCrops().entrySet())
		{
			int[] payment = e.getKey().getPayment();
			if (payment.length == 0)
			{
				return null;
			}
			List<String> items = new ArrayList<>();
			for (int i = 0; i < payment.length; i += 2)
			{
				if (holdings.owned(payment[i]) < payment[i + 1] * e.getValue())
				{
					return null;
				}
				items.add(payment[i + 1] + " " + Crop.paymentName(payment[i]));
			}
			wants.add(String.join(" and ", items));
		}
		return String.join(", or ", wants);
	}

	private static void addTravel(ListBuilder list, List<FarmingPatch> patches, Options options, Holdings holdings)
	{
		for (FarmingPatch patch : patches)
		{
			Travel travel = Travel.pick(patch, options.getTravelChoices().get(patch.getRegion().getRegionID()), holdings);
			if (travel == null)
			{
				continue;
			}
			String place = patch.getRegion().getName();
			for (int[] ids : travel.getItems())
			{
				boolean coins = ids[0] == ItemID.COINS;
				list.add(list.entry(coins ? "Coins" : travel.getName(), coins ? Travel.CHARTER_FARE : 1, ids).once(true).optional(true)
					.note(coins ? "Charter ship" : travel.getNote() == null ? place : place + ": " + travel.getNote()).travelTo(patch));
			}
			if (travel.isFairyRing() && options.isNeedsFairyStaff())
			{
				list.add(list.entry("Dramen or lunar staff", 1, Travel.FAIRY_RING_STAFF).once(true).optional(true).note("For the fairy ring"));
			}
		}
	}

	/** Says in the summary that this is for your farming contract. */
	RunSetup forContract()
	{
		return new RunSetup(summary + " (your contract)", warning, entries, patches);
	}

	/** Puts several runs on one list: seeds and payments add up, tools and teleports appear once. */
	static RunSetup combine(List<RunSetup> setups)
	{
		List<Entry> all = setups.stream().flatMap(s -> s.getEntries().stream()).collect(Collectors.toList());
		Map<FarmingPatch, PatchJob> visits = new LinkedHashMap<>();
		setups.forEach(s -> visits.putAll(s.getPatches()));
		String warnings = setups.stream().map(RunSetup::getWarning).filter(Objects::nonNull).collect(Collectors.joining("<br>"));
		return new RunSetup(setups.stream().map(RunSetup::getSummary).collect(Collectors.joining("<br>")), warnings.isEmpty() ? null : warnings, merge(all), visits);
	}

	private static List<Entry> merge(List<Entry> entries)
	{
		List<Entry> merged = new ArrayList<>();
		for (Entry entry : entries)
		{
			int at = -1;
			for (int i = 0; i < merged.size() && at == -1; i++)
			{
				Entry other = merged.get(i);
				if (other.getItemIds()[0] == entry.getItemIds()[0] && other.isOnce() == entry.isOnce())
				{
					at = i;
				}
			}
			if (at == -1)
			{
				merged.add(entry);
			}
			else if (!entry.isOnce())
			{
				Entry other = merged.get(at);
				merged.set(at, other.toBuilder().needed(other.getNeeded() + entry.getNeeded())
					.note(entry.getItemIds()[0] == ItemID.COINS ? "To clear old trees" : other.getNote()).build());
			}
		}
		// Seeds and supplies first, then tools and gear, then payments, teleports and extras
		merged.sort(Comparator.comparingInt(e -> e.isOptional() ? 2 : e.isOnce() ? 1 : 0));
		return merged;
	}

	private static class ListBuilder
	{
		private final Holdings holdings;
		private final List<Entry> entries = new ArrayList<>();

		ListBuilder(Holdings holdings)
		{
			this.holdings = holdings;
		}

		void add(String name, int needed, int... ids)
		{
			add(entry(name, needed, ids));
		}

		void add(Entry.EntryBuilder entry)
		{
			entries.add(entry.build());
		}

		Entry.EntryBuilder entry(String name, int needed, int... ids)
		{
			return Entry.builder().name(name).needed(needed).itemIds(ids)
				.carried(holdings.at(Holdings.Place.CARRIED, ids))
				.leprechaun(holdings.at(Holdings.Place.LEPRECHAUN, ids))
				.owned(holdings.owned(ids))
				.where(holdings.where(ids));
		}
	}
}
