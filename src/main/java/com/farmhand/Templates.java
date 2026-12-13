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

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;

/** Your saved templates, kept per account. */
@Singleton
public class Templates
{
	private static final String KEY = "templates";

	private final ConfigManager configManager;
	private final Gson gson;
	private volatile List<Template> all = Collections.emptyList();

	@Inject
	Templates(ConfigManager configManager, Gson gson)
	{
		this.configManager = configManager;
		this.gson = gson;
	}

	public List<Template> all()
	{
		return all;
	}

	public void load()
	{
		all = decode(gson, configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY));
	}

	/** Saves a template, replacing any with the same name. */
	public void save(Template template)
	{
		List<Template> next = new ArrayList<>(all);
		next.removeIf(t -> t.getName().equalsIgnoreCase(template.getName()));
		next.add(template);
		next.sort(Comparator.comparing(Template::getName, String.CASE_INSENSITIVE_ORDER));
		store(next);
	}

	public void delete(Template template)
	{
		List<Template> next = new ArrayList<>(all);
		next.remove(template);
		store(next);
	}

	private void store(List<Template> next)
	{
		all = next;
		configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, KEY, gson.toJson(next));
	}

	static List<Template> decode(Gson gson, String saved)
	{
		List<Template> list = new ArrayList<>();
		if (saved != null && !saved.isEmpty())
		{
			try
			{
				Template[] read = gson.fromJson(saved, Template[].class);
				if (read != null)
				{
					// Leave out anything another version saved that this one can't read
					Arrays.stream(read)
						.filter(t -> t != null && t.getName() != null && t.getCompost() != null && t.getParts() != null
							&& t.getParts().stream().allMatch(p -> p != null && p.getRun() != null && p.getPatches() != null && p.getCrops() != null && !p.getCrops().contains(null)))
						.forEach(list::add);
				}
			}
			catch (JsonSyntaxException e)
			{
				// unreadable: start fresh
			}
		}
		return list;
	}
}
