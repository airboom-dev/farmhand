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
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;

/**
 * Follows Guildmaster Jane's farming contract. The contract varbits are only readable while logged in,
 * so the last known contract is saved per account and the guild patch is predicted from patch data.
 */
@Singleton
public class ContractTracker
{
	private static final String KEY_CONTRACT = "contract";
	private static final String KEY_COMPLETE = "contractComplete";

	public enum Stage
	{
		/** Never logged in with the plugin on. */
		UNKNOWN,
		/** No contract: go and see Guildmaster Jane. */
		NONE,
		/** Contract taken, crop not planted in the guild yet. */
		PLANT,
		/** The right crop is there, but its health was checked before the contract, so it must be cleared and replanted. */
		REPLANT,
		GROWING,
		/** Contract crop is ready: harvest it. */
		HARVEST,
		/** Crop harvested: hand the contract in to Jane. */
		HAND_IN
	}

	@Value
	public static class Contract
	{
		Stage stage;
		Produce produce;
		long readyAt;

		/** You still need to put the crop in the ground. */
		boolean needsPlanting()
		{
			return stage == Stage.PLANT || stage == Stage.REPLANT;
		}
	}

	private final Client client;
	private final ConfigManager configManager;
	private final PatchTracker tracker;

	@Inject
	ContractTracker(Client client, ConfigManager configManager, PatchTracker tracker)
	{
		this.client = client;
		this.configManager = configManager;
		this.tracker = tracker;
	}

	/** Reads the contract varbits. Call on the client thread while logged in. */
	public void updateFromVarbits()
	{
		boolean complete = client.getVarbitValue(VarbitID.FARMGUILD_CONTRACT_COMPLETE) > 0;
		int type = client.getVarbitValue(VarbitID.FARMGUILD_CONTRACT_TYPE);
		Produce produce = Produce.getByContractVarbitValue(type);
		if (type != 0 && produce == null && !complete)
		{
			// A contract type this plugin doesn't know yet: leave the stored state alone
			return;
		}
		String contract = complete || produce == null ? "" : produce.name();
		if (!contract.equals(configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY_CONTRACT)))
		{
			configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, KEY_CONTRACT, contract);
		}
		String completeValue = Boolean.toString(complete);
		if (!completeValue.equals(configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY_COMPLETE)))
		{
			configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, KEY_COMPLETE, completeValue);
		}
	}

	public Contract current()
	{
		String stored = configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY_CONTRACT);
		if (stored == null)
		{
			return new Contract(Stage.UNKNOWN, null, 0);
		}
		if (Boolean.parseBoolean(configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY_COMPLETE)))
		{
			return new Contract(Stage.HAND_IN, null, 0);
		}
		if (stored.isEmpty())
		{
			return new Contract(Stage.NONE, null, 0);
		}
		Produce produce;
		try
		{
			produce = Produce.valueOf(stored);
		}
		catch (IllegalArgumentException e)
		{
			return new Contract(Stage.UNKNOWN, null, 0);
		}

		long now = Instant.now().getEpochSecond();
		Stage best = Stage.PLANT;
		long readyAt = 0;
		for (FarmingPatch patch : tracker.getWorld().getFarmingGuildRegion().getPatches())
		{
			if (patch.getImplementation() != produce.getPatchImplementation())
			{
				continue;
			}
			PatchPrediction prediction = tracker.predictPatch(patch);
			if (prediction == null || prediction.getProduce() != produce)
			{
				continue;
			}
			if (produce.getPatchImplementation().isHealthCheckRequired() && prediction.getCropState() == CropState.HARVESTABLE)
			{
				if (best == Stage.PLANT)
				{
					best = Stage.REPLANT;
				}
				continue;
			}
			PatchStatus status = RunPlanner.statusOf(prediction, now);
			if (status == PatchStatus.READY)
			{
				return new Contract(Stage.HARVEST, produce, 0);
			}
			if (status == PatchStatus.GROWING)
			{
				best = Stage.GROWING;
				readyAt = readyAt == 0 ? prediction.getDoneEstimate() : Math.min(readyAt, prediction.getDoneEstimate());
			}
		}
		return new Contract(best, produce, readyAt);
	}
}
