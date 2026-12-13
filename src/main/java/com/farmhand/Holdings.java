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

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.StringJoiner;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** A snapshot of the items you own and where they are. */
public class Holdings
{
	@Getter
	@RequiredArgsConstructor
	public enum Place
	{
		CARRIED("On you"),
		LEPRECHAUN("At the leprechaun"),
		BANK("In your bank"),
		SEED_VAULT("In the seed vault");

		private final String label;
	}

	private final Map<Place, Map<Integer, Integer>> places = new EnumMap<>(Place.class);

	public Holdings put(Place place, Map<Integer, Integer> counts)
	{
		Map<Integer, Integer> all = places.computeIfAbsent(place, k -> new HashMap<>());
		counts.forEach((id, n) -> all.merge(id, n, Integer::sum));
		return this;
	}

	public int at(Place place, int... ids)
	{
		Map<Integer, Integer> counts = places.get(place);
		int total = 0;
		if (counts != null)
		{
			for (int id : ids)
			{
				total += counts.getOrDefault(id, 0);
			}
		}
		return total;
	}

	public int owned(int... ids)
	{
		int total = 0;
		for (Place place : Place.values())
		{
			total += at(place, ids);
		}
		return total;
	}

	/** Where to fetch the items from, e.g. "In your bank", or "You have none". Ignores what you already carry. */
	public String where(int... ids)
	{
		StringJoiner found = new StringJoiner(", ");
		for (Place place : Place.values())
		{
			if (place != Place.CARRIED && at(place, ids) > 0)
			{
				found.add(place.getLabel());
			}
		}
		return found.length() == 0 ? "You have none" : found.toString();
	}
}
