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

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;

/**
 * What farming items you own. The bank, seed vault and seed box can only be read while open, so the last
 * look at each is saved per account. Only farming items are saved.
 */
@Singleton
public class Stock
{
	private static final String KEY = "stock.";
	/** Everything setups add by themselves: seeds, compost, payments, tools and teleports. */
	static final Set<Integer> SUPPLIES = supplies();
	/** Not a real container: what the tool leprechaun is holding. */
	private static final int LEPRECHAUN = -2;

	private final ConfigManager configManager;
	private final ItemManager itemManager;
	private final Client client;
	private final Kit kit;
	/** Container id to item counts. Values are never modified after being put in. */
	private volatile Map<Integer, Map<Integer, Integer>> containers = Collections.emptyMap();
	private volatile int spellbook = -1;
	private volatile Set<Integer> unlocked;

	@Inject
	Stock(Client client, ConfigManager configManager, ItemManager itemManager, Kit kit)
	{
		this.client = client;
		this.kit = kit;
		this.configManager = configManager;
		this.itemManager = itemManager;
	}

	private static Set<Integer> supplies()
	{
		Set<Integer> ids = new HashSet<>();
		for (Crop crop : Crop.values())
		{
			ids.add(crop.getPlantItem());
			for (int id : crop.getUnpotted())
			{
				ids.add(id);
			}
			for (int i = 0; i < crop.getPayment().length; i += 2)
			{
				ids.add(crop.getPayment()[i]);
			}
		}
		for (CompostChoice compost : CompostChoice.values())
		{
			ids.add(compost.getItemId());
		}
		for (Travel travel : Travel.values())
		{
			for (int[] group : travel.getItems())
			{
				for (int id : group)
				{
					ids.add(id);
				}
			}
		}
		Collections.addAll(ids, ItemID.SPADE, ItemID.RAKE, ItemID.DIBBER, ItemID.FAIRY_ENCHANTED_SECATEURS,
			ItemID.DRAMEN_STAFF, ItemID.LUNAR_MOONCLAN_LIMINAL_STAFF);
		for (int axe : RunSetup.AXES)
		{
			ids.add(axe);
		}
		ids.remove(-1);
		return ids;
	}

	private static boolean isSaved(int containerId)
	{
		return containerId == InventoryID.BANK || containerId == InventoryID.SEED_VAULT || containerId == InventoryID.SEED_BOX
			|| containerId == LEPRECHAUN;
	}

	/** Loads the saved storage for the current account. */
	public void load()
	{
		spellbook = -1;
		unlocked = null;
		Map<Integer, Map<Integer, Integer>> next = new HashMap<>();
		for (int id : new int[]{InventoryID.BANK, InventoryID.SEED_VAULT, InventoryID.SEED_BOX, LEPRECHAUN})
		{
			String saved = configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY + id);
			if (saved != null)
			{
				next.put(id, decode(saved));
			}
		}
		containers = next;
	}

	/** Records a container. Call on the client thread. Returns true if farming items in it changed. */
	public boolean update(int containerId, ItemContainer container)
	{
		if (!isSaved(containerId) && containerId != InventoryID.INV && containerId != InventoryID.WORN)
		{
			return false;
		}
		Map<Integer, Integer> counts = new HashMap<>();
		Set<Integer> gear = kit.itemIds();
		for (Item item : container.getItems())
		{
			if (item.getId() <= 0 || item.getQuantity() <= 0
				|| itemManager.getItemComposition(item.getId()).getPlaceholderTemplateId() != -1)
			{
				continue;
			}
			int id = itemManager.canonicalize(item.getId());
			if (SUPPLIES.contains(id) || gear.contains(id))
			{
				counts.merge(id, item.getQuantity(), Integer::sum);
			}
		}
		return put(containerId, counts);
	}

	private boolean put(int containerId, Map<Integer, Integer> counts)
	{
		if (counts.equals(containers.get(containerId)))
		{
			return false;
		}
		Map<Integer, Map<Integer, Integer>> next = new HashMap<>(containers);
		next.put(containerId, counts);
		containers = next;
		if (isSaved(containerId))
		{
			configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, KEY + containerId, encode(counts));
		}
		return true;
	}

	/** False until the bank has been opened once on this account. */
	public boolean isBankKnown()
	{
		return containers.containsKey(InventoryID.BANK);
	}

	/** Reads what the tool leprechaun is holding. Client thread. Returns true if it changed. */
	public boolean updateLeprechaun()
	{
		Map<Integer, Integer> held = new HashMap<>();
		hold(held, ItemID.SPADE, client.getVarbitValue(VarbitID.FARMING_TOOLS_SPADE) + 2 * client.getVarbitValue(VarbitID.FARMING_TOOLS_EXTRASPADES));
		hold(held, ItemID.RAKE, client.getVarbitValue(VarbitID.FARMING_TOOLS_RAKE) + 2 * client.getVarbitValue(VarbitID.FARMING_TOOLS_EXTRARAKES));
		hold(held, ItemID.DIBBER, client.getVarbitValue(VarbitID.FARMING_TOOLS_DIBBER) + 2 * client.getVarbitValue(VarbitID.FARMING_TOOLS_EXTRADIBBERS));
		if (client.getVarbitValue(VarbitID.FARMING_TOOLS_FAIRYSECATEURS) == 1)
		{
			hold(held, ItemID.FAIRY_ENCHANTED_SECATEURS,
				client.getVarbitValue(VarbitID.FARMING_TOOLS_SECATEURS) + 2 * client.getVarbitValue(VarbitID.FARMING_TOOLS_EXTRASECATEURS));
		}
		hold(held, ItemID.BUCKET_COMPOST, client.getVarbitValue(VarbitID.FARMING_TOOLS_COMPOST) + 256 * client.getVarbitValue(VarbitID.FARMING_TOOLS_EXTRACOMPOST));
		hold(held, ItemID.BUCKET_SUPERCOMPOST,
			client.getVarbitValue(VarbitID.FARMING_TOOLS_SUPERCOMPOST) + 256 * client.getVarbitValue(VarbitID.FARMING_TOOLS_EXTRASUPERCOMPOST));
		hold(held, ItemID.BUCKET_ULTRACOMPOST, client.getVarbitValue(VarbitID.FARMING_TOOLS_ULTRACOMPOST));
		// 0 is no bucket and 1 an empty one; anything higher is the kind of compost inside
		hold(held, ItemID.BOTTOMLESS_COMPOST_BUCKET_FILLED, client.getVarbitValue(VarbitID.FARMING_TOOLS_BOTTOMLESS_BUCKET_TYPE) > 1 ? 1 : 0);
		return put(LEPRECHAUN, held);
	}

	private static void hold(Map<Integer, Integer> held, int itemId, int count)
	{
		if (count > 0)
		{
			held.put(itemId, count);
		}
	}

	/** Reads which spellbook you're on and which teleport destinations you've unlocked, as some teleports depend on them. Client thread. Returns true if it changed. */
	public boolean updateSpellbook()
	{
		int now = client.getVarbitValue(VarbitID.SPELLBOOK);
		Set<Integer> found = new HashSet<>();
		for (int varbit : Travel.UNLOCKS)
		{
			if (client.getVarbitValue(varbit) == 1)
			{
				found.add(varbit);
			}
		}
		boolean changed = now != spellbook || !found.equals(unlocked);
		spellbook = now;
		unlocked = found;
		return changed;
	}

	/** False until the Seed Vault has been opened once on this account. */
	public boolean isVaultKnown()
	{
		return containers.containsKey(InventoryID.SEED_VAULT);
	}

	public Holdings snapshot()
	{
		Map<Integer, Map<Integer, Integer>> now = containers;
		Map<Integer, Integer> none = Collections.emptyMap();
		return new Holdings()
			.put(Holdings.Place.CARRIED, now.getOrDefault(InventoryID.INV, none))
			.put(Holdings.Place.CARRIED, now.getOrDefault(InventoryID.WORN, none))
			.put(Holdings.Place.CARRIED, now.getOrDefault(InventoryID.SEED_BOX, none))
			.put(Holdings.Place.LEPRECHAUN, now.getOrDefault(LEPRECHAUN, none))
			.put(Holdings.Place.BANK, now.getOrDefault(InventoryID.BANK, none))
			.put(Holdings.Place.SEED_VAULT, now.getOrDefault(InventoryID.SEED_VAULT, none))
			.spellbook(spellbook)
			.unlocked(unlocked);
	}

	static String encode(Map<Integer, Integer> counts)
	{
		return counts.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining(","));
	}

	static Map<Integer, Integer> decode(String saved)
	{
		Map<Integer, Integer> counts = new HashMap<>();
		for (String part : saved.split(","))
		{
			String[] kv = part.split(":");
			if (kv.length == 2)
			{
				try
				{
					counts.put(Integer.parseInt(kv[0]), Integer.parseInt(kv[1]));
				}
				catch (NumberFormatException e)
				{
					// skip bad entries
				}
			}
		}
		return counts;
	}
}
