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

import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import lombok.Value;

/** Everything the panel draws, worked out off the Swing thread. */
@Value
class PanelState
{
	List<RunStatus> runs;
	ContractTracker.Contract contract;
	boolean contractUnlocked;
	/** The contract needs planting and you own no seeds for it. */
	boolean contractSeedsMissing;
	/** What {@link #setup} is for: a {@link RunType}, a {@link Template}, or {@link FarmhandPanel#CONTRACT}. */
	Object setupChoice;
	@Nullable
	RunSetup setup;
	List<Template> templates;
	int kitSize;
	BankedXp banked;
	/** Runs whose seeds won't cover every patch, with a short warning. */
	Map<RunType, String> seedWarnings;
	Holdings holdings;
	boolean packing;
	boolean payToProtect;
	boolean chopTrees;
	boolean harvestOnly;
	RouteGuide guide;
	/** The current step of the guide. */
	String guideText;
	boolean bankKnown;
	boolean vaultKnown;
}
