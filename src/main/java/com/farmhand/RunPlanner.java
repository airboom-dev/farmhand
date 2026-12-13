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
import com.farmhand.farming.PatchPrediction;
import com.farmhand.farming.PatchTracker;
import com.farmhand.farming.Produce;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;

/**
 * Turns patch predictions into per-run summaries, honouring the skip list and the alert mode.
 */
@Singleton
public class RunPlanner
{
	static final String SKIP_PREFIX = "skip.";
	static final String NOTIFY_PREFIX = "notify.";
	static final String CROP_PREFIX = "crop.";
	static final String TRAVEL_PREFIX = "travel.";

	private final PatchTracker tracker;
	private final ConfigManager configManager;
	private final FarmhandConfig config;
	private final PatchAccess access;
	private final Map<RunType, List<FarmingPatch>> patchesByRun = new EnumMap<>(RunType.class);

	@Inject
	RunPlanner(PatchTracker tracker, ConfigManager configManager, FarmhandConfig config, PatchAccess access)
	{
		this.tracker = tracker;
		this.configManager = configManager;
		this.config = config;
		this.access = access;
		for (Set<FarmingPatch> patches : tracker.getWorld().getTabs().values())
		{
			for (FarmingPatch patch : patches)
			{
				RunType type = RunType.forImplementation(patch.getImplementation());
				if (type != null)
				{
					patchesByRun.computeIfAbsent(type, k -> new ArrayList<>()).add(patch);
				}
			}
		}
		for (List<FarmingPatch> list : patchesByRun.values())
		{
			list.sort(Comparator.comparing(RunPlanner::patchName));
		}
	}

	public static String patchName(FarmingPatch patch)
	{
		String region = patch.getRegion().getName();
		return patch.getName().isEmpty() ? region : region + " (" + patch.getName() + ")";
	}

	/** The seeds chosen for a run. Empty means "best for my level". */
	public List<Crop> getCrops(RunType type)
	{
		String saved = configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, CROP_PREFIX + type.name());
		List<Crop> crops = new ArrayList<>();
		if (saved != null)
		{
			List<String> names = Arrays.asList(saved.split(","));
			for (Crop crop : Crop.values())
			{
				if (crop.getRunType() == type && names.contains(crop.name()))
				{
					crops.add(crop);
				}
			}
		}
		return crops;
	}

	public void setCrops(RunType type, List<Crop> crops)
	{
		if (crops.isEmpty())
		{
			configManager.unsetRSProfileConfiguration(FarmhandConfig.GROUP, CROP_PREFIX + type.name());
		}
		else
		{
			configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, CROP_PREFIX + type.name(),
				crops.stream().map(Crop::name).collect(Collectors.joining(",")));
		}
	}

	/** Saves how to reach a patch's region: a {@link Travel} name, {@link Travel#NOT_LISTED}, or null for automatic. */
	void setTravel(FarmingPatch patch, @Nullable String choice)
	{
		String key = TRAVEL_PREFIX + patch.getRegion().getRegionID();
		if (choice == null)
		{
			configManager.unsetRSProfileConfiguration(FarmhandConfig.GROUP, key);
		}
		else
		{
			configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, key, choice);
		}
	}

	/** Every saved teleport choice, by region id. */
	Map<Integer, String> travelChoices()
	{
		Map<Integer, String> choices = new HashMap<>();
		for (List<FarmingPatch> patches : patchesByRun.values())
		{
			for (FarmingPatch patch : patches)
			{
				int region = patch.getRegion().getRegionID();
				String choice = configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, TRAVEL_PREFIX + region);
				if (choice != null)
				{
					choices.put(region, choice);
				}
			}
		}
		return choices;
	}

	public boolean isSkipped(FarmingPatch patch)
	{
		return Boolean.parseBoolean(configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, SKIP_PREFIX + patch.configKey()));
	}

	public void setSkipped(FarmingPatch patch, boolean skipped)
	{
		if (skipped)
		{
			configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, SKIP_PREFIX + patch.configKey(), true);
		}
		else
		{
			configManager.unsetRSProfileConfiguration(FarmhandConfig.GROUP, SKIP_PREFIX + patch.configKey());
		}
	}

	public boolean isAlertOn(RunType type)
	{
		return Boolean.parseBoolean(configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, NOTIFY_PREFIX + type.name()));
	}

	public void setAlertOn(RunType type, boolean on)
	{
		configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, NOTIFY_PREFIX + type.name(), on);
	}

	public List<RunStatus> statuses()
	{
		List<RunStatus> out = new ArrayList<>();
		for (RunType type : RunType.values())
		{
			if (FarmhandConfig.showRun(config, type))
			{
				out.add(status(type));
			}
		}
		return out;
	}

	public RunStatus status(RunType type)
	{
		long now = Instant.now().getEpochSecond();
		boolean firstReady = config.alertMode() == AlertMode.FIRST_READY;
		List<PatchView> views = new ArrayList<>();
		int watched = 0;
		int finished = 0;
		int growing = 0;
		int problems = 0;
		int empty = 0;
		int unknown = 0;
		long latest = 0;
		long soonest = Long.MAX_VALUE;

		for (FarmingPatch patch : patchesByRun.getOrDefault(type, Collections.emptyList()))
		{
			PatchPrediction prediction = tracker.predictPatch(patch);
			PatchStatus status = statusOf(prediction, now);
			boolean skipped = isSkipped(patch);
			Produce produce = prediction == null ? null : prediction.getProduce();
			boolean planted = produce != null && produce != Produce.WEEDS && produce != Produce.SCARECROW && produce.getItemID() >= 0;
			long readyAt = status == PatchStatus.GROWING ? prediction.getDoneEstimate() : 0;
			PatchView view = new PatchView(patch, patchName(patch), status, planted ? produce.getName() : null,
				planted ? produce.getItemID() : -1, readyAt, skipped, config.hideLocked() ? access.lockedBy(patch) : null);
			views.add(view);

			if (!view.isWatched())
			{
				continue;
			}
			watched++;
			switch (status)
			{
				case UNKNOWN:
					unknown++;
					break;
				case EMPTY:
					empty++;
					break;
				case GROWING:
					growing++;
					latest = Math.max(latest, readyAt);
					soonest = Math.min(soonest, readyAt);
					break;
				default:
					finished++;
					if (status != PatchStatus.READY)
					{
						problems++;
					}
			}
		}

		RunState state;
		long readyAt = 0;
		if (unknown == watched)
		{
			state = RunState.NO_DATA;
		}
		else if (growing == 0 && finished == 0)
		{
			state = RunState.NOTHING_PLANTED;
		}
		else if (firstReady ? finished > 0 : growing == 0)
		{
			state = RunState.READY;
		}
		else
		{
			state = RunState.GROWING;
			readyAt = firstReady ? soonest : latest;
		}
		return new RunStatus(type, state, readyAt, watched, finished, growing, problems, empty, unknown, views);
	}

	static PatchStatus statusOf(PatchPrediction prediction, long now)
	{
		if (prediction == null || prediction.getProduce() == null || prediction.getProduce().getItemID() < 0)
		{
			return PatchStatus.UNKNOWN;
		}
		Produce produce = prediction.getProduce();
		CropState crop = prediction.getCropState();
		if (produce == Produce.WEEDS || produce == Produce.SCARECROW || crop == CropState.EMPTY || crop == CropState.FILLING)
		{
			return PatchStatus.EMPTY;
		}
		switch (crop)
		{
			case HARVESTABLE:
				return PatchStatus.READY;
			case DISEASED:
				return PatchStatus.DISEASED;
			case DEAD:
				return PatchStatus.DEAD;
			case GROWING:
			default:
				return prediction.getDoneEstimate() <= now ? PatchStatus.READY : PatchStatus.GROWING;
		}
	}
}
