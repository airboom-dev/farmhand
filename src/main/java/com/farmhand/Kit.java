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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemVariationMapping;

/** The gear you bring on every run, saved per account from what you're wearing and carrying. */
@Singleton
public class Kit
{
	private static final String KEY = "kit";

	@Value
	public static class KitItem
	{
		String name;
		int quantity;
		/** The exact item first, then its other versions (such as other charges). */
		int[] itemIds;
	}

	private final Client client;
	private final ConfigManager configManager;
	private final ItemManager itemManager;
	private volatile List<KitItem> items = Collections.emptyList();

	@Inject
	Kit(Client client, ConfigManager configManager, ItemManager itemManager)
	{
		this.client = client;
		this.configManager = configManager;
		this.itemManager = itemManager;
	}

	public List<KitItem> getItems()
	{
		return items;
	}

	Set<Integer> itemIds()
	{
		Set<Integer> ids = new HashSet<>();
		for (KitItem item : items)
		{
			for (int id : item.getItemIds())
			{
				ids.add(id);
			}
		}
		return ids;
	}

	public void load()
	{
		items = decode(configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY));
	}

	/** Saves your gear, leaving out seeds, supplies, tools and teleports, which setups add themselves. Client thread. Returns how many items. */
	public int saveFromPlayer()
	{
		Map<Integer, Integer> counts = new LinkedHashMap<>();
		for (int container : new int[]{InventoryID.WORN, InventoryID.INV})
		{
			ItemContainer held = client.getItemContainer(container);
			if (held == null)
			{
				continue;
			}
			for (Item item : held.getItems())
			{
				int id = item.getId() <= 0 ? -1 : itemManager.canonicalize(item.getId());
				if (id > 0 && item.getQuantity() > 0 && !Stock.SUPPLIES.contains(id))
				{
					counts.merge(id, itemManager.getItemComposition(id).isStackable() ? 0 : 1, Integer::sum);
				}
			}
		}
		StringBuilder saved = new StringBuilder();
		counts.forEach((id, n) -> saved.append(id).append(':').append(Math.max(1, n)).append(':')
			.append(itemManager.getItemComposition(id).getName()).append('|'));
		configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, KEY, saved.toString());
		load();
		return items.size();
	}

	public void forget()
	{
		configManager.unsetRSProfileConfiguration(FarmhandConfig.GROUP, KEY);
		load();
	}

	static List<KitItem> decode(String saved)
	{
		List<KitItem> list = new ArrayList<>();
		if (saved == null)
		{
			return list;
		}
		for (String part : saved.split("\\|"))
		{
			String[] f = part.split(":", 3);
			if (f.length != 3)
			{
				continue;
			}
			try
			{
				int id = Integer.parseInt(f[0]);
				Set<Integer> ids = new LinkedHashSet<>();
				ids.add(id);
				ids.addAll(ItemVariationMapping.getVariations(ItemVariationMapping.map(id)));
				list.add(new KitItem(f[2], Integer.parseInt(f[1]), ids.stream().mapToInt(Integer::intValue).toArray()));
			}
			catch (NumberFormatException e)
			{
				// skip bad entries
			}
		}
		return list;
	}
}
