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

import com.farmhand.farming.CropState;
import com.farmhand.farming.FarmingPatch;
import com.farmhand.farming.PatchImplementation;
import com.farmhand.farming.PatchPrediction;
import com.farmhand.farming.Produce;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;

/** Walks you through a trip one patch at a time, and moves on once each patch is planted. */
@Singleton
public class RouteGuide
{
	@Value
	public static class Stop
	{
		FarmingPatch patch;
		/** The teleport to use, or null if there isn't one to suggest. */
		@Nullable
		Travel travel;
		PatchJob job;
		/** It's a short walk from the stop before, so no teleport is needed. */
		boolean close;

		public String getPlace()
		{
			return patch.getRegion().getName();
		}
	}

	private static final int STRONGHOLD = 9781;
	private static final int GNOME_VILLAGE = 9777;
	/** Tiles between two patches worth walking rather than teleporting. Falador Park to Taverley is 68. */
	private static final int SHORT_WALK = 70;
	/** A smaller harvest than this isn't worth a word. */
	static final int WORTH_NOTING = 3;

	private volatile List<Stop> stops = Collections.emptyList();
	private final Set<Stop> done = Collections.synchronizedSet(new HashSet<>());
	/** Finished stops where nothing was planted. */
	private final Set<Stop> harvestedOnly = Collections.synchronizedSet(new HashSet<>());
	private final Set<Stop> skipped = Collections.synchronizedSet(new HashSet<>());
	@Getter
	@Nullable
	private volatile Stop current;

	@Inject
	RouteGuide()
	{
	}

	public boolean isActive()
	{
		return current != null;
	}

	public List<Stop> getStops()
	{
		return stops;
	}

	public boolean isDone(Stop stop)
	{
		return done.contains(stop);
	}

	public boolean isSkipped(Stop stop)
	{
		return skipped.contains(stop);
	}

	/** Which stop this is, counting from 1. */
	public int numberOf(Stop stop)
	{
		return stops.indexOf(stop) + 1;
	}

	/**
	 * The order to visit patches: where you're standing first, then the shortest walk from a teleport you own.
	 * Patches in the same place stay together, and one that's a short walk from another comes straight after it.
	 */
	static List<Stop> plan(Map<FarmingPatch, PatchJob> jobs, Set<Integer> regionsHere, Map<Integer, String> travelChoices, Holdings holdings)
	{
		List<FarmingPatch> left = Travel.quickest(new ArrayList<>(jobs.keySet()), jobs.size(), travelChoices, holdings);
		left = new ArrayList<>(left);
		left.sort(Comparator.comparing(p -> !regionsHere.contains(p.getRegion().getRegionID())));
		List<Stop> plan = new ArrayList<>();
		FarmingPatch previous = null;
		while (!left.isEmpty())
		{
			FarmingPatch next = left.get(0);
			boolean close = false;
			if (previous != null)
			{
				for (FarmingPatch patch : left)
				{
					if (isClose(previous, patch))
					{
						next = patch;
						close = true;
						break;
					}
				}
				// The Gnome Stronghold has a spirit tree to Tree Gnome Village, which has no teleport of its own
				if (!close && previous.getRegion().getRegionID() == STRONGHOLD)
				{
					next = left.stream().filter(p -> p.getRegion().getRegionID() == GNOME_VILLAGE).findFirst().orElse(next);
				}
			}
			left.remove(next);
			plan.add(new Stop(next, Travel.pick(next, travelChoices.get(next.getRegion().getRegionID()), holdings), jobs.get(next), close));
			previous = next;
		}
		return plan;
	}

	private static boolean isClose(FarmingPatch from, FarmingPatch to)
	{
		if (from.getRegion().getName().equals(to.getRegion().getName()))
		{
			return true;
		}
		WorldPoint a = PatchPlaces.builtIn(from);
		WorldPoint b = PatchPlaces.builtIn(to);
		return a != null && b != null && a.distanceTo2D(b) <= SHORT_WALK;
	}

	void start(List<Stop> plan)
	{
		done.clear();
		harvestedOnly.clear();
		skipped.clear();
		stops = new ArrayList<>(plan);
		current = plan.isEmpty() ? null : plan.get(0);
	}

	void stop()
	{
		current = null;
		stops = Collections.emptyList();
	}

	void goTo(Stop stop)
	{
		if (isActive() && stops.contains(stop))
		{
			skipped.remove(stop);
			done.remove(stop);
			current = stop;
		}
	}

	/** Leaves the current stop out and moves on. Returns false if that was the last one. */
	boolean skip()
	{
		Stop now = current;
		if (now != null)
		{
			skipped.add(now);
			current = next();
		}
		return current != null;
	}

	/** A patch counts as finished once it's planted and, where it matters, composted and paid for. Marks those as done, wherever they are on the route. Returns true if you should now go somewhere else (or have finished). */
	boolean update(Function<FarmingPatch, PatchStatus> status, Predicate<FarmingPatch> composted, Predicate<FarmingPatch> isProtected)
	{
		return update(status, composted, isProtected, p -> false, false);
	}

	/**
	 * @param checked whether a patch that needs its health checked has had it
	 * @param noting you're still at the current stop with a harvest to note, so a harvest only stop waits for that
	 */
	boolean update(Function<FarmingPatch, PatchStatus> status, Predicate<FarmingPatch> composted, Predicate<FarmingPatch> isProtected,
		Predicate<FarmingPatch> checked, boolean noting)
	{
		return update(status, composted, isProtected, checked, noting, false);
	}

	/** @param outOfSeeds you've planted your last seed, so patches not planted yet only need harvesting */
	boolean update(Function<FarmingPatch, PatchStatus> status, Predicate<FarmingPatch> composted, Predicate<FarmingPatch> isProtected,
		Predicate<FarmingPatch> checked, boolean noting, boolean outOfSeeds)
	{
		Stop before = current;
		if (before == null)
		{
			return false;
		}
		for (Stop stop : stops)
		{
			PatchStatus now = status.apply(stop.getPatch());
			boolean finished;
			boolean harvestOnly = isHarvestOnly(stop, now, outOfSeeds);
			if (harvestOnly)
			{
				finished = harvested(stop, now, checked) && !(noting && stop == before && now == PatchStatus.EMPTY);
			}
			else
			{
				finished = now == PatchStatus.GROWING && settled(stop, composted.test(stop.getPatch()), isProtected.test(stop.getPatch()));
			}
			if (finished && done.add(stop) && harvestOnly)
			{
				harvestedOnly.add(stop);
			}
		}
		if (done.contains(before))
		{
			current = next();
		}
		return current != before;
	}

	/** The first stop that's still to do, starting after the current one. */
	@Nullable
	Stop next()
	{
		List<Stop> all = stops;
		int from = all.indexOf(current);
		for (int i = 1; i <= all.size(); i++)
		{
			Stop stop = all.get((from + i) % all.size());
			if (stop != current && !done.contains(stop) && !skipped.contains(stop))
			{
				return stop;
			}
		}
		return null;
	}

	int countDone()
	{
		return done.size();
	}

	int countHarvested()
	{
		return harvestedOnly.size();
	}

	/**
	 * Whether a planted patch has had everything it needs. Where compost only guards against disease (trees, fruit
	 * trees, bushes and so on), compost or the gardener's protection will do, whichever was planned.
	 */
	static boolean settled(Stop stop, boolean composted, boolean isProtected)
	{
		PatchJob job = stop.getJob();
		if (!compostAddsYield(stop))
		{
			return isProtected || composted || !job.isCompost() && job.getPayment() == null;
		}
		return (!job.isCompost() || composted) && (job.getPayment() == null || isProtected);
	}

	private static boolean compostAddsYield(Stop stop)
	{
		RunType type = RunType.forImplementation(stop.getPatch().getImplementation());
		return type != null && type.isCompostYield();
	}

	/** Whether there's nothing to plant at a stop: it was planned that way, or your seeds ran out before you planted it. */
	static boolean isHarvestOnly(Stop stop, PatchStatus now, boolean outOfSeeds)
	{
		return stop.getJob().isHarvestOnly() || outOfSeeds && now != PatchStatus.GROWING;
	}

	/** A harvest only stop is finished once it's picked or cleared, or for trees and bushes, once its health is checked. */
	private static boolean harvested(Stop stop, PatchStatus now, Predicate<FarmingPatch> checked)
	{
		return now == PatchStatus.EMPTY || now == PatchStatus.GROWING
			|| now == PatchStatus.READY && stop.getPatch().getImplementation().isHealthCheckRequired() && checked.test(stop.getPatch());
	}

	/** What to do at a patch, in plain words. */
	static String task(Stop stop, @Nullable PatchPrediction now, PatchStatus status, boolean stump, boolean composted, boolean isProtected, int toNote)
	{
		PatchJob job = stop.getJob();
		if (job.isHarvestOnly())
		{
			return harvestOnly(stop, now, status, toNote);
		}
		boolean needsCompost = job.isCompost() && !composted;
		switch (status)
		{
			case EMPTY:
				// Weeds count down as you rake: the last stage is a clear patch
				boolean weeds = now != null && now.getProduce() == Produce.WEEDS && now.getStage() > 0;
				if (toNote >= WORTH_NOTING)
				{
					return "Use your harvest on the tool leprechaun to note it (" + toNote + " items)";
				}
				return weeds ? "Rake the weeds" : needsCompost ? "Add compost, then plant " + job.getCrops() : "Plant " + job.getCrops();
			case DEAD:
				return "Clear the dead crop";
			case DISEASED:
				return "Cure it, or clear it and replant";
			case READY:
				return stump ? digUp(stop) : harvest(stop, now);
			case UNKNOWN:
				return "Check the patch, then plant " + job.getCrops();
			default:
				if (settled(stop, composted, isProtected))
				{
					return "Growing";
				}
				// Pay for what's actually growing there: you may have planted a different crop than the plan picked
				Crop planted = now == null || now.getProduce() == null ? null : Crop.of(now.getProduce());
				String payment = planted != null && planted.paymentText() != null ? planted.paymentText() : job.getPayment();
				boolean gardener = stop.getPatch().getFarmer() != -1;
				if (!compostAddsYield(stop))
				{
					if (job.getPayment() != null && gardener)
					{
						return "Planted. Now pay the gardener " + payment + " to protect it, or add compost";
					}
					return "Planted. Now add compost" + (gardener ? ", or pay the gardener " + (payment == null ? "" : payment + " ") + "to protect it" : "");
				}
				if (needsCompost)
				{
					return "Planted. Now add compost";
				}
				return job.getPayment() != null && !isProtected ? "Planted. Now pay the gardener " + payment + " to protect it" : "Growing";
		}
	}

	/** What to do where there's nothing to plant. */
	private static String harvestOnly(Stop stop, @Nullable PatchPrediction now, PatchStatus status, int toNote)
	{
		switch (status)
		{
			case READY:
				if (stop.getPatch().getImplementation().isHealthCheckRequired())
				{
					return stop.getPatch().getImplementation() == PatchImplementation.FRUIT_TREE ? "Check its health, and pick the fruit" : "Check its health";
				}
				return harvest(stop, now);
			case DEAD:
				return "Clear the dead crop with your spade";
			case DISEASED:
				return "Cure it with plant cure, or leave it";
			case EMPTY:
				return toNote >= WORTH_NOTING ? "Use your harvest on the tool leprechaun to note it (" + toNote + " items)" : "Done here, nothing to plant";
			case GROWING:
				return "Growing";
			default:
				return "Check the patch";
		}
	}

	private static String harvest(Stop stop, @Nullable PatchPrediction now)
	{
		PatchImplementation type = stop.getPatch().getImplementation();
		boolean unchecked = type.isHealthCheckRequired() && (now == null || now.getCropState() != CropState.HARVESTABLE);
		if (unchecked)
		{
			return "Check its health";
		}
		boolean pay = stop.getJob().isPayToClear();
		switch (type)
		{
			case HERB:
				return "Pick the herbs";
			case TREE:
			case HARDWOOD_TREE:
			case REDWOOD:
				return pay ? "Pay the gardener to clear the old tree" : "Chop the old tree down";
			case FRUIT_TREE:
				return "Pick any fruit, then " + (pay ? "pay the gardener to clear it" : "chop it down");
			case CELASTRUS:
				return "Pick the bark, then chop it down";
			case BUSH:
			case CACTUS:
			case CALQUAT:
				return "Pick what's on it, then clear it";
			default:
				return "Harvest it";
		}
	}

	/** Whether the next thing to do at a patch, or the one after checking its health, is paying the gardener. */
	static boolean needsGardener(Stop stop, PatchStatus status, boolean stump, boolean composted, boolean isProtected)
	{
		PatchJob job = stop.getJob();
		if (status == PatchStatus.READY)
		{
			return job.isPayToClear() && !stump;
		}
		if (status != PatchStatus.GROWING || isProtected || stop.getPatch().getFarmer() == -1)
		{
			return false;
		}
		if (!compostAddsYield(stop))
		{
			// Trees, calquats and the like: the step offers paying the gardener until it's composted or protected,
			// even when the plan didn't count on it (you may have the payment on you anyway)
			return !settled(stop, composted, isProtected);
		}
		// Herbs and the like get their compost first
		return job.getPayment() != null && (!job.isCompost() || composted);
	}

	private static String digUp(Stop stop)
	{
		// A stump left alone grows back into a tree
		return "Dig up the stump" + (stop.getPatch().getImplementation() == PatchImplementation.TREE ? " for the roots" : "") + ", before it grows back";
	}

	/** Whether a patch's varbit value means a chopped tree's stump. These are the stumps listed in {@link PatchImplementation}. */
	static boolean isStump(PatchImplementation type, int value)
	{
		switch (type)
		{
			case TREE:
				return value == 14 || value == 23 || value == 34 || value == 47 || value == 62;
			case FRUIT_TREE:
				return value == 33 || value == 60 || value == 97 || value == 124 || value == 161 || value == 188 || value == 225 || value == 252;
			case HARDWOOD_TREE:
				return value == 17 || value == 40 || value == 65 || value == 90 || value == 116;
			case CELASTRUS:
				return value == 28;
			default:
				return false;
		}
	}
}
