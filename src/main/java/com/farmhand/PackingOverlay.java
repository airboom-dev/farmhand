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
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.Collections;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** While you're packing, lists what's still to get and where it is. */
@Singleton
class PackingOverlay extends OverlayPanel
{
	private static final int MAX_LINES = 10;

	private volatile List<RunSetup.Entry> toFetch = Collections.emptyList();

	@Inject
	PackingOverlay()
	{
		setPosition(OverlayPosition.TOP_LEFT);
	}

	List<RunSetup.Entry> getToFetch()
	{
		return toFetch;
	}

	void setToFetch(List<RunSetup.Entry> entries)
	{
		toFetch = entries;
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		List<RunSetup.Entry> entries = toFetch;
		if (entries.isEmpty())
		{
			return null;
		}
		panelComponent.setPreferredSize(new Dimension(190, 0));
		panelComponent.getChildren().add(TitleComponent.builder().text("Still to get").color(PatchStatus.DISEASED.getColor()).build());
		for (RunSetup.Entry entry : entries.subList(0, Math.min(MAX_LINES, entries.size())))
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left((entry.getFetchable() > 1 ? entry.getFetchable() + " " : "") + entry.getName())
				.right(entry.getShortPlace())
				.rightColor(Color.LIGHT_GRAY)
				.build());
		}
		if (entries.size() > MAX_LINES)
		{
			panelComponent.getChildren().add(LineComponent.builder().left("and " + (entries.size() - MAX_LINES) + " more").build());
		}
		return super.render(g);
	}
}
