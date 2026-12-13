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

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import lombok.Value;

/** A saved trip: one or more runs with their patches and crops, and the compost to use. */
@Value
public class Template
{
	@Value
	public static class Part
	{
		RunType run;
		/** The seeds to use. Empty for "best for my level". */
		List<Crop> crops;
		/** Config keys of the patches to visit. Null for whatever is ticked in the Runs tab. */
		@Nullable
		Set<String> patches;
	}

	/** Trees and fruit trees in one trip, with the patches and seeds chosen for each run. */
	static final Template TREES_AND_FRUIT = new Template("Trees + fruit trees", CompostChoice.AUTO, Arrays.asList(
		new Part(RunType.TREE, Collections.emptyList(), null), new Part(RunType.FRUIT_TREE, Collections.emptyList(), null)));
	/** Every run that's ready now. Its runs are worked out when it's used. */
	static final Template EVERYTHING = new Template("Everything that's ready", CompostChoice.AUTO, Collections.emptyList());

	boolean isBuiltIn()
	{
		return equals(TREES_AND_FRUIT) || equals(EVERYTHING);
	}

	String name;
	CompostChoice compost;
	List<Part> parts;
}
