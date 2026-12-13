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
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.banktags.BankTagsService;
import net.runelite.client.plugins.banktags.TagManager;

/** Knows what the current setup still needs from the bank, and can filter the bank down to the whole setup. */
@Singleton
public class BankHelper
{
	private static final String TAG = "farmhand setup";

	/** True from opening our view until it's closed or the bank is. */
	private boolean viewOpen;

	private final Client client;
	private final ItemManager itemManager;
	private final BankTagsService bankTags;
	private final TagManager tagManager;

	/** Every item in the setup. */
	private volatile Set<Integer> setupItems = Collections.emptySet();
	/** Item id to how many are still missing from your inventory. */
	private volatile Map<Integer, Integer> missing = Collections.emptyMap();

	@Inject
	BankHelper(Client client, ItemManager itemManager, BankTagsService bankTags, TagManager tagManager)
	{
		this.client = client;
		this.itemManager = itemManager;
		this.bankTags = bankTags;
		this.tagManager = tagManager;
	}

	public void register()
	{
		tagManager.registerTag(TAG, id -> setupItems.contains(itemManager.canonicalize(id)));
	}

	/** Call on the client thread. */
	public void unregister()
	{
		closeView();
		tagManager.unregisterTag(TAG);
		setSetup(null);
	}

	public void setSetup(@Nullable RunSetup setup)
	{
		Set<Integer> all = new HashSet<>();
		Map<Integer, Integer> need = new HashMap<>();
		if (setup != null)
		{
			for (RunSetup.Entry entry : setup.getEntries())
			{
				for (int id : entry.getItemIds())
				{
					all.add(id);
					if (entry.getMissing() > 0)
					{
						need.merge(id, entry.getMissing(), Integer::sum);
					}
				}
			}
		}
		setupItems = all;
		missing = need;
	}

	public int missing(int itemId)
	{
		return missing.getOrDefault(itemManager.canonicalize(itemId), 0);
	}

	/** Shows only the setup's items. Does nothing if the bank isn't open or the view is already up. Client thread. */
	public void openView()
	{
		Widget bank = client.getWidget(InterfaceID.Bankmain.ITEMS);
		if (bank != null && !bank.isHidden() && !viewOpen)
		{
			viewOpen = true;
			bankTags.openBankTag(TAG, BankTagsService.OPTION_NO_LAYOUT);
		}
	}

	/**
	 * Goes back to the normal bank. Bank Tags can remember the last tab, so this also runs when the bank closes:
	 * otherwise our view would come back the next time you opened it. Client thread.
	 */
	public void closeView()
	{
		if (viewOpen)
		{
			viewOpen = false;
			bankTags.closeBankTag();
		}
	}
}
