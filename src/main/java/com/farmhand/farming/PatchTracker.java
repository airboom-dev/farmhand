/*
 * Copyright (c) 2018 Abex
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
package com.farmhand.farming;

import com.farmhand.FarmhandConfig;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.WidgetNode;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.WidgetModalMode;
import net.runelite.client.config.ConfigManager;

/**
 * Records patch states as you walk past them and predicts when they finish growing.
 * Adapted from RuneLite's Time Tracking FarmingTracker (BSD-2, Abex), but it stores its data in
 * this plugin's own config group. When enabled, it can also READ (never write) the data that the
 * Time Tracking plugin saved, and uses whichever reading is newer.
 */
@Slf4j
@Singleton
public class PatchTracker
{
	/** Config group used by RuneLite's Time Tracking plugin. Read-only for us. */
	private static final String CORE_GROUP = "timetracking";
	private static final String AUTOWEED = "autoweed";
	private static final String FARM_TICK_OFFSET = "farmTickOffset";
	private static final String FARM_TICK_OFFSET_PRECISION = "farmTickOffsetPrecision";

	private final Client client;
	private final ConfigManager configManager;
	private final FarmhandConfig config;
	private final FarmingWorld farmingWorld;

	private boolean newRegionLoaded;
	private Collection<FarmingRegion> lastRegions;

	@Inject
	PatchTracker(Client client, ConfigManager configManager, FarmhandConfig config, FarmingWorld farmingWorld)
	{
		this.client = client;
		this.configManager = configManager;
		this.config = config;
		this.farmingWorld = farmingWorld;
	}

	public FarmingWorld getWorld()
	{
		return farmingWorld;
	}

	public void reset()
	{
		lastRegions = null;
	}

	/**
	 * Updates stored data for the patches around the player. Returns true if anything changed.
	 */
	public boolean updateData(WorldPoint location, int timeSinceModalClose)
	{
		boolean changed = false;

		// Varbits don't get sent when a modal widget is open
		for (WidgetNode widgetNode : client.getComponentTable())
		{
			if (widgetNode.getModalMode() != WidgetModalMode.NON_MODAL)
			{
				return false;
			}
		}

		String autoweed = Integer.toString(client.getVarbitValue(VarbitID.FARMING_BLOCKWEEDS));
		if (!autoweed.equals(configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, AUTOWEED)))
		{
			configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, AUTOWEED, autoweed);
			changed = true;
		}

		Collection<FarmingRegion> newRegions = farmingWorld.getRegionsForLocation(location);
		if (!newRegions.equals(lastRegions))
		{
			newRegionLoaded = true;
		}

		long unixNow = Instant.now().getEpochSecond();
		for (FarmingRegion region : newRegions)
		{
			for (FarmingPatch patch : region.getPatches())
			{
				int varbit = patch.getVarbit();
				String key = patch.configKey();
				int varbitValue = client.getVarbitValue(varbit);
				String strVarbit = Integer.toString(varbitValue);
				String storedValue = configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, key);

				PatchState currentPatchState = patch.getImplementation().forVarbitValue(varbitValue);
				if (currentPatchState == null)
				{
					continue;
				}

				if (storedValue != null)
				{
					String[] parts = storedValue.split(":");
					if (parts.length == 2)
					{
						if (parts[0].equals(strVarbit))
						{
							long unixTime = parseLong(parts[1]);
							// Rewrite only if the reading is more than 5 minutes old
							if (unixTime + (5 * 60) > unixNow && unixNow + 30 > unixTime)
							{
								continue;
							}
						}
						else if (!newRegionLoaded && timeSinceModalClose > 1)
						{
							PatchState previousPatchState = patch.getImplementation().forVarbitValue(parseInt(parts[0]));
							if (previousPatchState != null && isObservedGrowthTick(previousPatchState, currentPatchState))
							{
								saveTickOffset(previousPatchState.getTickRate());
							}
						}
					}
				}

				configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, key, strVarbit + ":" + unixNow);
				changed = true;
			}
		}

		// One scan after a new region loads before trusting growth ticks
		newRegionLoaded = false;
		lastRegions = newRegions;
		return changed;
	}

	private void saveTickOffset(int patchTickRate)
	{
		if (isLeaguesWorld())
		{
			patchTickRate = patchTickRate / 5;
		}
		if (patchTickRate <= 0)
		{
			return;
		}
		Integer storedPrecision = configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, FARM_TICK_OFFSET_PRECISION, int.class);
		int offsetMins = (int) Math.abs(((Instant.now().getEpochSecond() / 60) % patchTickRate) - patchTickRate);
		if (storedPrecision == null || patchTickRate >= storedPrecision)
		{
			log.debug("Saving farm tick offset {} from a {} minute tick", offsetMins, patchTickRate);
			configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, FARM_TICK_OFFSET_PRECISION, patchTickRate);
			configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, FARM_TICK_OFFSET, offsetMins);
		}
	}

	private boolean isObservedGrowthTick(PatchState previous, PatchState current)
	{
		int patchTickRate = previous.getTickRate();
		CropState previousCropState = previous.getCropState();
		CropState currentCropState = current.getCropState();
		Produce previousProduce = previous.getProduce();

		if (isLeaguesWorld())
		{
			patchTickRate = patchTickRate / 5;
		}

		// Ignore weeds growing or being cleared
		if (previousProduce == Produce.WEEDS || current.getProduce() == Produce.WEEDS
			|| current.getProduce() != previousProduce
			|| patchTickRate <= 0)
		{
			return false;
		}

		if (previousCropState == CropState.GROWING)
		{
			if ((currentCropState == CropState.GROWING && current.getStage() - previous.getStage() == 1)
				|| currentCropState == CropState.DISEASED)
			{
				return true;
			}

			if (currentCropState == CropState.HARVESTABLE && !previousProduce.getPatchImplementation().isHealthCheckRequired())
			{
				return true;
			}
		}

		return previousCropState == CropState.DISEASED && currentCropState == CropState.DEAD;
	}

	/**
	 * The newest stored reading for a patch on the current account: this plugin's, or (if allowed)
	 * the one saved by the Time Tracking plugin. Format "varbitValue:epochSeconds".
	 */
	@Nullable
	private String reading(String profile, String key)
	{
		String ours = configManager.getConfiguration(FarmhandConfig.GROUP, profile, key);
		if (!config.readCoreTimeTracking())
		{
			return ours;
		}
		String core = configManager.getConfiguration(CORE_GROUP, profile, key);
		if (ours == null)
		{
			return core;
		}
		if (core == null)
		{
			return ours;
		}
		return timeOf(core) > timeOf(ours) ? core : ours;
	}

	@Nullable
	private Integer offsetSetting(String profile, String key)
	{
		Integer ours = configManager.getConfiguration(FarmhandConfig.GROUP, profile, key, int.class);
		if (ours != null || !config.readCoreTimeTracking())
		{
			return ours;
		}
		return configManager.getConfiguration(CORE_GROUP, profile, key, int.class);
	}

	/** The last varbit value seen for a patch, or -1 if it hasn't been seen. */
	public int lastValue(FarmingPatch patch)
	{
		String profile = configManager.getRSProfileKey();
		String stored = profile == null ? null : reading(profile, patch.configKey());
		return stored == null ? -1 : parseInt(stored.split(":")[0]);
	}

	@Nullable
	public PatchPrediction predictPatch(FarmingPatch patch)
	{
		String profile = configManager.getRSProfileKey();
		if (profile == null)
		{
			return null;
		}
		return predictPatch(patch, profile);
	}

	@Nullable
	public PatchPrediction predictPatch(FarmingPatch patch, String profile)
	{
		long unixNow = Instant.now().getEpochSecond();

		String autoweedValue = configManager.getConfiguration(FarmhandConfig.GROUP, profile, AUTOWEED);
		if (autoweedValue == null && config.readCoreTimeTracking())
		{
			autoweedValue = configManager.getConfiguration(CORE_GROUP, profile, AUTOWEED);
		}
		boolean autoweed = Integer.toString(Autoweed.ON.ordinal()).equals(autoweedValue);

		String storedValue = reading(profile, patch.configKey());
		if (storedValue == null)
		{
			return null;
		}

		String[] parts = storedValue.split(":");
		if (parts.length != 2)
		{
			return null;
		}
		int value = parseInt(parts[0]);
		long unixTime = parseLong(parts[1]);
		if (unixTime <= 0)
		{
			return null;
		}

		PatchState state = patch.getImplementation().forVarbitValue(value);
		if (state == null)
		{
			return null;
		}

		int stage = state.getStage();
		int stages = state.getStages();
		int tickrate = state.getTickRate();

		if (isLeaguesWorld())
		{
			tickrate = tickrate / 5;
		}

		if (autoweed && state.getProduce() == Produce.WEEDS)
		{
			stage = 0;
			stages = 1;
			tickrate = 0;
		}

		long doneEstimate = 0;
		if (tickrate > 0)
		{
			long tickNow = getTickTime(tickrate, 0, unixNow, profile);
			long tickTime = getTickTime(tickrate, 0, unixTime, profile);
			int delta = (int) (tickNow - tickTime) / (tickrate * 60);

			doneEstimate = getTickTime(tickrate, stages - 1 - stage, tickTime, profile);

			stage += delta;
			if (stage >= stages)
			{
				stage = stages - 1;
			}
		}

		return new PatchPrediction(state.getProduce(), state.getCropState(), doneEstimate, stage, stages);
	}

	private long getTickTime(int tickRate, int ticks, long requestedTime, String profile)
	{
		Integer offsetPrecisionMins = offsetSetting(profile, FARM_TICK_OFFSET_PRECISION);
		Integer offsetTimeMins = offsetSetting(profile, FARM_TICK_OFFSET);

		// All offsets are negative but are stored as positive
		long calculatedOffsetTime = 0L;
		if (offsetPrecisionMins != null && offsetTimeMins != null && (offsetPrecisionMins >= tickRate || offsetPrecisionMins >= 40))
		{
			calculatedOffsetTime = (offsetTimeMins % tickRate) * 60;
		}

		long unixNow = requestedTime + calculatedOffsetTime;
		long timeOfCurrentTick = (unixNow - (unixNow % (tickRate * 60)));
		long timeOfGoalTick = timeOfCurrentTick + ((long) ticks * tickRate * 60);
		return timeOfGoalTick - calculatedOffsetTime;
	}

	private boolean isLeaguesWorld()
	{
		final EnumSet<WorldType> worldTypes = client.getWorldType();
		return worldTypes.contains(WorldType.SEASONAL) && !worldTypes.contains(WorldType.DEADMAN);
	}

	private static long timeOf(String reading)
	{
		String[] parts = reading.split(":");
		return parts.length == 2 ? parseLong(parts[1]) : 0;
	}

	private static int parseInt(String s)
	{
		try
		{
			return Integer.parseInt(s);
		}
		catch (NumberFormatException e)
		{
			return -1;
		}
	}

	private static long parseLong(String s)
	{
		try
		{
			return Long.parseLong(s);
		}
		catch (NumberFormatException e)
		{
			return 0;
		}
	}
}
