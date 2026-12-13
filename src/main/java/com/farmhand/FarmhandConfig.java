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

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(FarmhandConfig.GROUP)
public interface FarmhandConfig extends Config
{
	String GROUP = "farmhand";

	@ConfigSection(
		name = "Runs to show",
		description = "Which runs appear in the panel. Skip single patches with the tick boxes in the panel.",
		position = 0
	)
	String runsSection = "runs";

	@ConfigSection(
		name = "Alerts",
		description = "When to be told a run is ready. Turn alerts on per run with the bell in the panel.",
		position = 1
	)
	String alertsSection = "alerts";

	@ConfigSection(
		name = "Farming contract",
		description = "Reminders for Guildmaster Jane's farming contracts (needs Farming 45).",
		position = 2
	)
	String contractSection = "contract";

	@ConfigSection(
		name = "Run setup",
		description = "What goes on your packing list",
		position = 3
	)
	String setupSection = "setup";

	@ConfigSection(
		name = "On screen",
		description = "Highlights and timers in the game window",
		position = 4
	)
	String screenSection = "screen";

	@ConfigItem(keyName = "compostType", name = "Compost", description = "The compost you use. Also sets the smallest harvest used for banked XP.", section = setupSection, position = 0)
	default CompostChoice compost()
	{
		return CompostChoice.AUTO;
	}

	@ConfigItem(keyName = "payToProtect", name = "Pay to protect", description = "Pay gardeners so crops can't get diseased: adds the payments to your packing list, and a step to the guide", section = setupSection, position = 1)
	default boolean payForProtection()
	{
		return false;
	}

	@ConfigItem(keyName = "bringTools", name = "Bring tools", description = "Include spade, rake, seed dibber and secateurs. Ones the tool leprechaun is holding show as ready.", section = setupSection, position = 2)
	default boolean bringTools()
	{
		return true;
	}

	@ConfigItem(keyName = "travel", name = "Suggest teleports", description = "Include a teleport item for the places that have a handy one", section = setupSection, position = 3)
	default boolean travel()
	{
		return true;
	}

	@ConfigItem(keyName = "payToClear", name = "Pay to clear trees", description = "Bring 200 coins for each old tree, so the gardener removes it. Turn off to chop them all yourself. Redwoods can only be cleared by paying (2,000)", section = setupSection, position = 6)
	default boolean payToClear()
	{
		return true;
	}

	@ConfigItem(keyName = "chopTrees", name = "Chop trees for roots", description = "Chop trees and hardwoods down yourself and dig up the stump, instead of paying. Adds an axe to your list. Fruit trees have no roots, so those still follow Pay to clear trees", section = setupSection, position = 7)
	default boolean chopTrees()
	{
		return false;
	}

	@ConfigItem(keyName = "harvestOnly", name = "Harvest only", description = "Pick what's ready and clear dead crops, but plant nothing. A run you have no seeds for is harvest only anyway", section = setupSection, position = 8)
	default boolean harvestOnly()
	{
		return false;
	}

	@ConfigItem(keyName = "includeKit", name = "Include my kit", description = "Add the gear you saved with Save my kit to every setup", section = setupSection, position = 5)
	default boolean includeKit()
	{
		return true;
	}

	@ConfigItem(keyName = "hideLocked", name = "Ignore locked patches", description = "Leave out patches your account can't use yet because of a level or quest", section = setupSection, position = 4)
	default boolean hideLocked()
	{
		return true;
	}

	@ConfigItem(keyName = "highlightPatches", name = "Highlight patches", description = "Outline nearby patches that need something: ready, empty, diseased or dead", section = screenSection, position = 0)
	default boolean highlightPatches()
	{
		return true;
	}

	@ConfigItem(keyName = "highlightBank", name = "Highlight bank and vault", description = "In your bank and the Seed Vault, mark what you still need for the trip open in the Setup tab", section = screenSection, position = 1)
	default boolean highlightBank()
	{
		return true;
	}

	@ConfigItem(keyName = "autoGuide", name = "Start the guide for me", description = "Start the patch by patch guide when you're packed, or when you log in carrying seeds for a run that's ready", section = screenSection, position = 3)
	default boolean autoGuide()
	{
		return true;
	}

	@ConfigItem(keyName = "noteHerbs", name = "Remind me to note harvest", description = "After you pick herbs or fruit, remind you to have the tool leprechaun note them", section = screenSection, position = 5)
	default boolean noteHerbs()
	{
		return true;
	}

	@ConfigItem(keyName = "guideArrow", name = "Arrow and map pin", description = "While you're being guided, point an arrow at the patch and pin it on the world map", section = screenSection, position = 4)
	default boolean guideArrow()
	{
		return true;
	}

	@ConfigItem(keyName = "highlightGardener", name = "Highlight the gardener", description = "While you're being guided, outline the gardener in blue and name them on the minimap when you need to pay them", section = screenSection, position = 6)
	default boolean highlightGardener()
	{
		return true;
	}

	@ConfigItem(keyName = "showTimers", name = "Show run timers", description = "Show a small on-screen timer for every run with its alert on", section = screenSection, position = 2)
	default boolean showTimers()
	{
		return false;
	}

	// ---- Runs to show ----
	@ConfigItem(keyName = "showHERB", name = "Herb run", description = "Show herb patches", section = runsSection, position = 0)
	default boolean showHerb()
	{
		return true;
	}

	@ConfigItem(keyName = "showTREE", name = "Tree run", description = "Show tree patches", section = runsSection, position = 1)
	default boolean showTree()
	{
		return true;
	}

	@ConfigItem(keyName = "showFRUIT_TREE", name = "Fruit tree run", description = "Show fruit tree patches", section = runsSection, position = 2)
	default boolean showFruitTree()
	{
		return true;
	}

	@ConfigItem(keyName = "showHARDWOOD", name = "Hardwood trees", description = "Show hardwood tree patches", section = runsSection, position = 3)
	default boolean showHardwood()
	{
		return true;
	}

	@ConfigItem(keyName = "showALLOTMENT", name = "Allotments", description = "Show allotment patches", section = runsSection, position = 4)
	default boolean showAllotment()
	{
		return false;
	}

	@ConfigItem(keyName = "showFLOWER", name = "Flowers", description = "Show flower patches", section = runsSection, position = 5)
	default boolean showFlower()
	{
		return false;
	}

	@ConfigItem(keyName = "showHOPS", name = "Hops", description = "Show hops patches", section = runsSection, position = 6)
	default boolean showHops()
	{
		return false;
	}

	@ConfigItem(keyName = "showBUSH", name = "Bushes", description = "Show bush patches", section = runsSection, position = 7)
	default boolean showBush()
	{
		return false;
	}

	@ConfigItem(keyName = "showCACTUS", name = "Cactus", description = "Show cactus patches", section = runsSection, position = 8)
	default boolean showCactus()
	{
		return false;
	}

	@ConfigItem(keyName = "showSEAWEED", name = "Seaweed", description = "Show seaweed patches", section = runsSection, position = 9)
	default boolean showSeaweed()
	{
		return false;
	}

	@ConfigItem(keyName = "showCALQUAT", name = "Calquat", description = "Show the calquat patch", section = runsSection, position = 10)
	default boolean showCalquat()
	{
		return true;
	}

	@ConfigItem(keyName = "showCELASTRUS", name = "Celastrus", description = "Show the celastrus patch", section = runsSection, position = 11)
	default boolean showCelastrus()
	{
		return true;
	}

	@ConfigItem(keyName = "showREDWOOD", name = "Redwood", description = "Show the redwood patch", section = runsSection, position = 12)
	default boolean showRedwood()
	{
		return true;
	}

	@ConfigItem(keyName = "showSPIRIT_TREE", name = "Spirit trees", description = "Show spirit tree patches", section = runsSection, position = 13)
	default boolean showSpiritTree()
	{
		return false;
	}

	@ConfigItem(keyName = "showCRYSTAL_TREE", name = "Crystal tree", description = "Show the crystal tree patch", section = runsSection, position = 14)
	default boolean showCrystalTree()
	{
		return false;
	}

	@ConfigItem(keyName = "showMUSHROOM", name = "Mushroom", description = "Show the mushroom patch", section = runsSection, position = 15)
	default boolean showMushroom()
	{
		return false;
	}

	@ConfigItem(keyName = "showBELLADONNA", name = "Belladonna", description = "Show the belladonna patch", section = runsSection, position = 16)
	default boolean showBelladonna()
	{
		return false;
	}

	@ConfigItem(keyName = "showHESPORI", name = "Hespori", description = "Show the Hespori patch", section = runsSection, position = 17)
	default boolean showHespori()
	{
		return true;
	}

	@ConfigItem(keyName = "showANIMA", name = "Anima", description = "Show the anima patch", section = runsSection, position = 18)
	default boolean showAnima()
	{
		return false;
	}

	@ConfigItem(keyName = "showGRAPES", name = "Grapes", description = "Show grape patches", section = runsSection, position = 19)
	default boolean showGrapes()
	{
		return false;
	}

	@ConfigItem(keyName = "showCORAL", name = "Coral", description = "Show coral patches", section = runsSection, position = 20)
	default boolean showCoral()
	{
		return false;
	}

	@ConfigItem(keyName = "showCOMPOST", name = "Compost bins", description = "Show compost bins", section = runsSection, position = 21)
	default boolean showCompost()
	{
		return false;
	}

	// ---- Alerts ----
	@ConfigItem(
		keyName = "alertMode",
		name = "Alert when",
		description = "All ready: alert once every patch you haven't skipped has finished growing. First ready: alert as soon as one has.",
		section = alertsSection,
		position = 0
	)
	default AlertMode alertMode()
	{
		return AlertMode.ALL_READY;
	}

	@ConfigItem(
		keyName = "chatAlerts",
		name = "Chat message too",
		description = "Also post the alert in your game chat (only while logged in)",
		section = alertsSection,
		position = 1
	)
	default boolean chatAlerts()
	{
		return true;
	}

	// ---- Contract ----
	@ConfigItem(
		keyName = "contractReminders",
		name = "Contract reminders",
		description = "Alert when your contract crop is ready to harvest, and when a finished contract is waiting to be handed in",
		section = contractSection,
		position = 0
	)
	default boolean contractReminders()
	{
		return true;
	}

	@ConfigItem(
		keyName = "noContractReminder",
		name = "Remind me when I have none",
		description = "On login, remind you to pick up a new contract if you don't have one",
		section = contractSection,
		position = 1
	)
	default boolean noContractReminder()
	{
		return true;
	}

	@ConfigItem(
		keyName = "readCoreTimeTracking",
		name = "Use Time Tracking data",
		description = "Also read (never change) the patch data saved by RuneLite's Time Tracking plugin, so patches you saw before installing this plugin show up straight away",
		position = 3
	)
	default boolean readCoreTimeTracking()
	{
		return true;
	}

	static boolean showRun(FarmhandConfig c, RunType type)
	{
		switch (type)
		{
			case HERB:
				return c.showHerb();
			case TREE:
				return c.showTree();
			case FRUIT_TREE:
				return c.showFruitTree();
			case HARDWOOD:
				return c.showHardwood();
			case ALLOTMENT:
				return c.showAllotment();
			case FLOWER:
				return c.showFlower();
			case HOPS:
				return c.showHops();
			case BUSH:
				return c.showBush();
			case CACTUS:
				return c.showCactus();
			case SEAWEED:
				return c.showSeaweed();
			case CALQUAT:
				return c.showCalquat();
			case CELASTRUS:
				return c.showCelastrus();
			case REDWOOD:
				return c.showRedwood();
			case SPIRIT_TREE:
				return c.showSpiritTree();
			case CRYSTAL_TREE:
				return c.showCrystalTree();
			case MUSHROOM:
				return c.showMushroom();
			case BELLADONNA:
				return c.showBelladonna();
			case HESPORI:
				return c.showHespori();
			case ANIMA:
				return c.showAnima();
			case GRAPES:
				return c.showGrapes();
			case CORAL:
				return c.showCoral();
			case COMPOST:
				return c.showCompost();
			default:
				return false;
		}
	}
}
