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

import com.farmhand.farming.FarmingPatch;
import com.farmhand.farming.PatchImplementation;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;

/**
 * Which patches have been composted and paid for on this trip. The game only says so in chat, so this listens for that.
 * If RuneLite's Time Tracking plugin noted it, that counts too (its data is only read, never changed).
 */
@Singleton
public class CompostLog
{
	/** The messages RuneLite's own compost tracker looks for. */
	private static final Pattern TREATED = Pattern.compile(
		"^(You treat the .+ with (ultra|super|)compost\\."
			+ "|The .+ has been treated with (ultra|super|)compost.*"
			+ "|This .+ has already been (treated|fertilised) with (ultra|super|)compost.*"
			+ "|This is an? .+\\. The soil has been treated with (ultra|super|)compost\\..*)");

	private final ConfigManager configManager;
	private final Set<FarmingPatch> treated = Collections.synchronizedSet(new HashSet<>());

	@Inject
	CompostLog(ConfigManager configManager)
	{
		this.configManager = configManager;
	}

	static boolean isTreated(String message)
	{
		return TREATED.matcher(message).matches();
	}

	/**
	 * Which stop the message is about. Some places have several patches, so this goes by the patch named in the
	 * message, and by the current stop when that doesn't settle it.
	 */
	static RouteGuide.Stop treatedStop(String message, RouteGuide.Stop current, List<RouteGuide.Stop> stops, Predicate<FarmingPatch> composted)
	{
		String text = message.toLowerCase(Locale.ENGLISH);
		RouteGuide.Stop match = null;
		for (RouteGuide.Stop stop : stops)
		{
			if (stop.getPatch().getRegion().getRegionID() == current.getPatch().getRegion().getRegionID() && names(text, stop.getPatch().getImplementation()))
			{
				if (stop.equals(current))
				{
					return current;
				}
				if (match == null && !composted.test(stop.getPatch()))
				{
					match = stop;
				}
			}
		}
		return match == null ? current : match;
	}

	/** Whether the message names this kind of patch, e.g. "You treat the fruit tree patch with compost." That isn't a "tree patch". */
	private static boolean names(String text, PatchImplementation type)
	{
		String word = type.name().toLowerCase(Locale.ENGLISH).replace('_', ' ');
		return text.contains("the " + word) || text.contains("this " + word) || text.contains("is a " + word) || text.contains("is an " + word);
	}

	void add(FarmingPatch patch)
	{
		treated.add(patch);
	}

	void clear()
	{
		treated.clear();
	}

	/** Only Time Tracking notices payments, so without it we take your word for it. */
	boolean isProtected(FarmingPatch patch)
	{
		return "false".equals(configManager.getConfiguration("runelite", "timetrackingplugin"))
			|| Boolean.parseBoolean(configManager.getRSProfileConfiguration("timetracking", patch.configKey() + ".protected"));
	}

	boolean isComposted(FarmingPatch patch)
	{
		return treated.contains(patch) || configManager.getRSProfileConfiguration("timetracking", patch.configKey() + ".compost") != null;
	}
}
