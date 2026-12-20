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

import java.awt.Color;
import java.util.function.Function;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.client.game.npcoverlay.HighlightedNpc;
import net.runelite.client.game.npcoverlay.NpcOverlayService;

/** Outlines the gardener you need to pay, and names them on the minimap. */
@Singleton
class GardenerHighlight
{
	static final int NOBODY = -1;
	private static final Color BLUE = new Color(0, 170, 255);

	private final Client client;
	private final NpcOverlayService npcOverlayService;
	private final Function<NPC, HighlightedNpc> highlighter = this::highlight;
	private int gardener = NOBODY;
	@Nullable
	private String gardenerName;

	@Inject
	GardenerHighlight(Client client, NpcOverlayService npcOverlayService)
	{
		this.client = client;
		this.npcOverlayService = npcOverlayService;
	}

	void register()
	{
		npcOverlayService.registerHighlighter(highlighter);
	}

	void unregister()
	{
		gardener = NOBODY;
		gardenerName = null;
		npcOverlayService.unregisterHighlighter(highlighter);
	}

	/** Chooses who to highlight, by NPC id. Client thread. */
	void show(int npcId)
	{
		if (gardener != npcId)
		{
			gardener = npcId;
			NPCComposition definition = npcId == NOBODY ? null : client.getNpcDefinition(npcId);
			gardenerName = definition == null ? null : definition.getName();
			npcOverlayService.rebuild();
		}
	}

	@Nullable
	private HighlightedNpc highlight(NPC npc)
	{
		if (gardener == NOBODY || !isGardener(npc))
		{
			return null;
		}
		return HighlightedNpc.builder().npc(npc).highlightColor(BLUE).outline(true).tile(true).nameOnMinimap(true).build();
	}

	private boolean isGardener(NPC npc)
	{
		// Some gardeners only take on their own id once the game has worked out which version you see
		NPCComposition shown = npc.getTransformedComposition();
		return npc.getId() == gardener || shown != null && shown.getId() == gardener
			|| gardenerName != null && !"null".equals(gardenerName) && gardenerName.equals(npc.getName());
	}
}
