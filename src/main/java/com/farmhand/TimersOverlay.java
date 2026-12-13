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
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;

/** A small on-screen list of the runs you've turned alerts on for. */
@Singleton
class TimersOverlay extends OverlayPanel
{
	private final FarmhandConfig config;
	private volatile List<RunStatus> runs = Collections.emptyList();

	@Inject
	TimersOverlay(FarmhandConfig config)
	{
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	void setRuns(List<RunStatus> all, RunPlanner planner)
	{
		runs = all.stream()
			.filter(run -> planner.isAlertOn(run.getType()) && run.getState() != RunState.NO_DATA)
			.collect(Collectors.toList());
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		if (!config.showTimers() || runs.isEmpty())
		{
			return null;
		}
		for (RunStatus run : runs)
		{
			boolean ready = run.getState() == RunState.READY;
			panelComponent.getChildren().add(LineComponent.builder()
				.left(run.getType().getDisplayName())
				.right(ready ? "Ready" : run.getState() == RunState.GROWING ? FarmhandPanel.timeLeft(run.getReadyAt()) : "Empty")
				.rightColor(ready ? PatchStatus.READY.getColor() : Color.WHITE)
				.build());
		}
		return super.render(g);
	}
}
