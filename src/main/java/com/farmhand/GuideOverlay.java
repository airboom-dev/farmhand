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
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** The current stop: where it is, how to get there and what to do. */
@Singleton
class GuideOverlay extends OverlayPanel
{
	private final RouteGuide guide;
	/** What to do now: how to travel, or the job at the patch once you're there. */
	private volatile String instruction = "";
	private volatile boolean there;

	@Inject
	GuideOverlay(RouteGuide guide)
	{
		this.guide = guide;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	String getInstruction()
	{
		return instruction;
	}

	void show(String text, boolean arrived)
	{
		instruction = text;
		there = arrived;
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		RouteGuide.Stop stop = guide.getCurrent();
		if (stop == null)
		{
			return null;
		}
		panelComponent.setPreferredSize(new Dimension(190, 0));
		panelComponent.getChildren().add(TitleComponent.builder()
			.text(guide.numberOf(stop) + " of " + guide.getStops().size() + ": " + RunPlanner.patchName(stop.getPatch()))
			.color(PatchStatus.READY.getColor()).build());
		panelComponent.getChildren().add(LineComponent.builder().left(instruction).leftColor(there ? Color.WHITE : PatchStatus.DISEASED.getColor()).build());
		RouteGuide.Stop next = guide.next();
		if (next != null)
		{
			panelComponent.getChildren().add(LineComponent.builder().left("Then: " + RunPlanner.patchName(next.getPatch())).leftColor(Color.LIGHT_GRAY).build());
		}
		return super.render(g);
	}
}
