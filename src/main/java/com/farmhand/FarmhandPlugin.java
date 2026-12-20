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

import com.farmhand.farming.CropState;
import com.farmhand.farming.FarmingPatch;
import com.farmhand.farming.FarmingRegion;
import com.farmhand.farming.PatchPrediction;
import com.farmhand.farming.PatchTracker;
import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetModalMode;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.banktags.BankTagsPlugin;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;

@Slf4j
@PluginDependency(BankTagsPlugin.class)
@PluginDescriptor(
	name = "Farmhand",
	description = "Farm runs from start to finish: timers, alerts, packing lists, bank view, patch highlights, farming contracts and banked XP",
	tags = {"farming", "farm run", "herb run", "tree run", "patches", "timer", "contract", "banked xp", "bank", "seeds"}
)
public class FarmhandPlugin extends Plugin
{
	private static final int CONTRACT_LEVEL = 45;
	/** What fruit trees give. */
	private static final Set<Integer> FRUIT = Set.of(ItemID.COOKING_APPLE, ItemID.BANANA, ItemID.ORANGE, ItemID.CURRY_LEAF, ItemID.PINEAPPLE,
		ItemID.PAPAYA, ItemID.COCONUT, ItemID.DRAGONFRUIT);
	private static final String KEY_FARMING_LEVEL = "farmingLevel";
	private static final String KEY_FARMING_XP = "farmingXp";
	private static final String KEY_NO_RAKE = "noRake";
	private static final String KEY_NO_DIBBER = "noDibber";
	private static final String KEY_NO_FAIRY_STAFF = "noFairyStaff";
	/** Ticks to wait after login before reading the contract, so the varbits have arrived. */
	private static final int LOGIN_SETTLE_TICKS = 5;
	/** Seconds a run must be short of seeds before the alert. */
	private static final int SEED_ALERT_DELAY = 8;
	/** Seconds with nothing left to fetch before packing is finished. */
	private static final int PACKED_DELAY = 2;
	/** Tiles from a patch at which you count as being there. */
	private static final int NEARBY = 15;
	/** Tiles from a patch at which the arrow appears. Far enough that a teleport to the wrong end of town still shows the way. */
	private static final int ARROW_RANGE = 400;

	@Inject
	private Client client;

	@Inject
	private FarmhandConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ItemManager itemManager;

	@Inject
	private Notifier notifier;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private PatchTracker tracker;

	@Inject
	private RunPlanner planner;

	@Inject
	private ContractTracker contractTracker;

	@Inject
	private Stock stock;

	@Inject
	private Kit kit;

	@Inject
	private Templates templates;

	@Inject
	private PatchAccess access;

	@Inject
	private BankHelper bankHelper;

	@Inject
	private BankOverlay bankOverlay;

	@Inject
	private PatchOverlay patchOverlay;

	@Inject
	private TimersOverlay timersOverlay;

	@Inject
	private PackingOverlay packingOverlay;

	@Inject
	private RouteGuide guide;

	@Inject
	private GuideOverlay guideOverlay;

	@Inject
	private TravelItemOverlay travelItemOverlay;

	@Inject
	private GardenerHighlight gardenerHighlight;

	@Inject
	private PatchPlaces places;

	@Inject
	private CompostLog compostLog;

	@Inject
	private WorldMapPointManager worldMapPointManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ClientThread clientThread;

	/** Getting items together for the trip in the Setup tab. */
	private volatile boolean packing;
	private long nothingToFetchSince;
	/** Where the map pin is, and the pin itself. */
	private WorldPoint pinned;
	private WorldMapPoint mapPin;
	private boolean arrowShown;
	/** How to reach each stop of the guide now, with your latest teleport choices and spellbook. */
	private volatile Map<FarmingPatch, Travel> ways = Collections.emptyMap();
	private volatile Holdings owned = new Holdings();
	/** The setup last shown in the panel. */
	private volatile RunSetup lastSetup;
	/** Tools for the current guide that were left with the tool leprechaun. */
	private volatile List<RunSetup.Entry> leprechaunTools = Collections.emptyList();
	/** Whether the optional tools at the leprechaun have been mentioned on this guide. */
	private boolean toolTipSaid;
	/** You're at a harvest only stop with a harvest worth noting. */
	private volatile boolean noting;
	/** The seeds and saplings packed for the current guide. */
	private volatile int[] guideSeeds = new int[0];
	/** When the guide's seeds were first seen gone, or 0. */
	private volatile long noSeedsSince;
	/** You've planted your last seed: what's left of the guide is harvest only. */
	private volatile boolean outOfSeeds;
	/** You're standing at the current stop's patch. */
	private volatile boolean atStop;
	private static final long SEEDS_GONE_MS = 1800;
	private FarmhandPanel panel;
	private NavigationButton navButton;
	private ScheduledFuture<?> refreshFuture;

	private final Map<RunType, Boolean> lastReady = new EnumMap<>(RunType.class);
	/** Runs that have had enough seeds since the last low seed alert. */
	private final Set<RunType> seedsWereOk = EnumSet.noneOf(RunType.class);
	/** When each run first looked short of seeds, in epoch seconds. */
	private final Map<RunType, Long> shortSince = new EnumMap<>(RunType.class);
	private ContractTracker.Stage lastContractStage;
	private WorldPoint lastTickLocation;
	private boolean lastTickPostLogin;
	private int lastModalCloseTick;
	private int ticksSinceLogin = -1;

	@Provides
	FarmhandConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(FarmhandConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = new FarmhandPanel(itemManager, planner, config::compost, new PanelActions());
		BufferedImage icon = ImageUtil.loadImageResource(getClass(), "icon.png");
		navButton = NavigationButton.builder()
			.tooltip("Farmhand")
			.icon(icon)
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);

		overlayManager.add(bankOverlay);
		overlayManager.add(patchOverlay);
		overlayManager.add(timersOverlay);
		overlayManager.add(packingOverlay);
		overlayManager.add(guideOverlay);
		overlayManager.add(travelItemOverlay);
		gardenerHighlight.register();
		bankHelper.register();
		clientThread.invokeLater(gardenerHighlight::register);
		loadAccount();
		resetAlertState();
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				ticksSinceLogin = 0;
				patchOverlay.scanScene();
				readContainer(InventoryID.INV);
				readContainer(InventoryID.WORN);
			}
		});
		refreshFuture = executor.scheduleAtFixedRate(this::refresh, 2, 10, TimeUnit.SECONDS);
	}

	@Override
	protected void shutDown()
	{
		if (refreshFuture != null)
		{
			refreshFuture.cancel(false);
			refreshFuture = null;
		}
		overlayManager.remove(bankOverlay);
		overlayManager.remove(patchOverlay);
		overlayManager.remove(timersOverlay);
		overlayManager.remove(packingOverlay);
		overlayManager.remove(guideOverlay);
		overlayManager.remove(travelItemOverlay);
		guide.stop();
		packing = false;
		packingOverlay.setToFetch(Collections.emptyList());
		clientThread.invokeLater(() ->
		{
			bankHelper.unregister();
			gardenerHighlight.unregister();
			pointTo(null);
			patchOverlay.clear();
		});
		access.clear();
		clientToolbar.removeNavigation(navButton);
		navButton = null;
		panel = null;
		tracker.reset();
		lastTickLocation = null;
		ticksSinceLogin = -1;
	}

	/** Loads what's saved for the current account. */
	private void loadAccount()
	{
		kit.load();
		templates.load();
		stock.load();
	}

	private class PanelActions implements FarmhandPanel.Actions
	{
		@Override
		public void refresh()
		{
			executor.execute(FarmhandPlugin.this::refresh);
		}

		@Override
		public void toggleGuide()
		{
			executor.execute(() ->
			{
				if (guide.isActive())
				{
					guide.stop();
					clientThread.invokeLater(FarmhandPlugin.this::showStop);
					FarmhandPlugin.this.refresh();
				}
				else if (lastSetup != null && !lastSetup.getPatches().isEmpty())
				{
					if (packing)
					{
						stopPacking();
					}
					startGuide(lastSetup);
				}
			});
		}

		@Override
		public void startTrip(Object trip)
		{
			executor.execute(() -> FarmhandPlugin.this.startTrip(trip));
		}

		@Override
		public void setPayToProtect(boolean pay)
		{
			configManager.setConfiguration(FarmhandConfig.GROUP, "payToProtect", pay);
		}

		@Override
		public void setChopTrees(boolean chop)
		{
			configManager.setConfiguration(FarmhandConfig.GROUP, "chopTrees", chop);
		}

		@Override
		public void setHarvestOnly(boolean harvestOnly)
		{
			configManager.setConfiguration(FarmhandConfig.GROUP, "harvestOnly", harvestOnly);
		}

		@Override
		public void skipStop()
		{
			executor.execute(() ->
			{
				if (guide.isActive() && !guide.skip())
				{
					finishGuide();
				}
				clientThread.invokeLater(() ->
				{
					showStop();
					sayStop();
				});
				FarmhandPlugin.this.refresh();
			});
		}

		@Override
		public void goTo(RouteGuide.Stop stop)
		{
			executor.execute(() ->
			{
				guide.goTo(stop);
				clientThread.invokeLater(() ->
				{
					showStop();
					sayStop();
				});
				FarmhandPlugin.this.refresh();
			});
		}

		@Override
		public void togglePacking()
		{
			FarmhandPlugin.this.togglePacking();
		}

		@Override
		public void saveKit()
		{
			clientThread.invokeLater(() ->
			{
				if (client.getGameState() != GameState.LOGGED_IN)
				{
					return;
				}
				int saved = kit.saveFromPlayer();
				// Count the new gear wherever it can be read now
				readContainer(InventoryID.INV);
				readContainer(InventoryID.WORN);
				readContainer(InventoryID.BANK);
				chat("Saved " + saved + (saved == 1 ? " item" : " items") + " as your kit.");
				refresh();
			});
		}

		@Override
		public void forgetKit()
		{
			executor.execute(() ->
			{
				kit.forget();
				FarmhandPlugin.this.refresh();
			});
		}

		@Override
		public void saveTemplate(Template template)
		{
			executor.execute(() ->
			{
				templates.save(template);
				FarmhandPlugin.this.refresh();
			});
		}

		@Override
		public void deleteTemplate(Template template)
		{
			executor.execute(() ->
			{
				templates.delete(template);
				FarmhandPlugin.this.refresh();
			});
		}
	}

	private void readContainer(int id)
	{
		ItemContainer container = client.getItemContainer(id);
		if (container != null)
		{
			stock.update(id, container);
		}
	}

	/** Starts or stops packing for what's chosen in the Setup tab. */
	private void togglePacking()
	{
		executor.execute(() ->
		{
			if (packing)
			{
				stopPacking();
				refresh();
				return;
			}
			packing = true;
			nothingToFetchSince = 0;
			refresh();
			if (packing && client.getGameState() == GameState.LOGGED_IN)
			{
				clientThread.invokeLater(() ->
				{
					if (client.getWidget(InterfaceID.Bankmain.ITEMS) == null)
					{
						chat("Open your bank. It will show only what you need for this trip.");
					}
				});
			}
		});
	}

	/** Plans the route for a trip and shows the first stop. */
	private void startGuide(RunSetup setup)
	{
		Map<Integer, String> choices = planner.travelChoices();
		Holdings holdings = stock.snapshot();
		clientThread.invokeLater(() ->
		{
			Player player = client.getLocalPlayer();
			if (player == null)
			{
				return;
			}
			Set<Integer> here = tracker.getWorld().getRegionsForLocation(player.getWorldLocation()).stream()
				.map(FarmingRegion::getRegionID).collect(Collectors.toSet());
			long now = Instant.now().getEpochSecond();
			if (setup.getPatches().keySet().stream().allMatch(p -> RunPlanner.statusOf(tracker.predictPatch(p), now) == PatchStatus.GROWING))
			{
				chat("Everything on this trip is still growing, so there's nothing to do yet.");
				return;
			}
			compostLog.clear();
			leprechaunTools = setup.atLeprechaun();
			toolTipSaid = false;
			guideSeeds = plantable(setup);
			noSeedsSince = 0;
			outOfSeeds = false;
			guide.start(RouteGuide.plan(setup.getPatches(), here, choices, holdings));
			log.debug("Guide started with {} stops", guide.getStops().size());
			showStop();
			sayStop();
			if (!leprechaunTools.isEmpty())
			{
				chat("Your " + names(leprechaunTools) + " " + (leprechaunTools.size() == 1 ? "is" : "are") + " with the tool leprechaun. Take "
					+ (leprechaunTools.size() == 1 ? "it" : "them") + " out at your first patch.");
			}
			executor.execute(this::refresh);
		});
	}

	/**
	 * Every seed or sapling that could go in this trip's patches. You may carry a different crop than the plan picked
	 * (magic saplings when it planned yew), and that still counts as having something to plant.
	 */
	private static int[] plantable(RunSetup setup)
	{
		Set<RunType> types = setup.getPatches().keySet().stream().map(p -> RunType.forImplementation(p.getImplementation()))
			.filter(Objects::nonNull).collect(Collectors.toSet());
		return Arrays.stream(Crop.values()).filter(c -> types.contains(c.getRunType())).mapToInt(Crop::getPlantItem).distinct().toArray();
	}

	/** "spade, rake and seed dibber", in lower case. */
	private static String names(List<RunSetup.Entry> entries)
	{
		List<String> names = entries.stream().map(e -> e.getName().toLowerCase(Locale.ENGLISH)).collect(Collectors.toList());
		return names.size() == 1 ? names.get(0) : String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
	}

	/** Tools from {@link #leprechaunTools} you aren't carrying or wearing yet. Client thread. */
	private List<RunSetup.Entry> toolsToTake(boolean optional)
	{
		List<RunSetup.Entry> left = new ArrayList<>();
		for (RunSetup.Entry tool : leprechaunTools)
		{
			// The bottomless bucket is a nice to have: buckets of compost do the same job
			boolean extra = tool.isOptional() || tool.getItemIds()[0] == ItemID.BOTTOMLESS_COMPOST_BUCKET_FILLED;
			if (extra == optional && !carrying(tool.getItemIds()))
			{
				left.add(tool);
			}
		}
		return left;
	}

	private boolean carrying(int[] ids)
	{
		for (int container : new int[]{InventoryID.INV, InventoryID.WORN})
		{
			ItemContainer items = client.getItemContainer(container);
			if (items != null)
			{
				for (int id : ids)
				{
					if (items.contains(id))
					{
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Says the current stop in chat, so you always know what's next. Client thread. */
	private void sayStop()
	{
		RouteGuide.Stop stop = guide.getCurrent();
		if (stop != null)
		{
			chat("Stop " + guide.numberOf(stop) + " of " + guide.getStops().size() + ", " + RunPlanner.patchName(stop.getPatch()) + ". "
				+ guideOverlay.getInstruction() + ".");
		}
	}

	/** Gets a run going: the guide if you're carrying the seeds, or packing if you aren't. */
	private void startTrip(Object trip)
	{
		showTrip(trip);
		RunSetup setup = setupFor(trip);
		if (setup.getPatches().isEmpty())
		{
			chat(setup.getSummary() + ".");
		}
		else if (setup.isReadyToGo())
		{
			if (packing)
			{
				stopPacking();
			}
			startGuide(setup);
			if (setup.getWarning() != null)
			{
				chat(setup.getWarning().replace("<br>", " "));
			}
		}
		else
		{
			if (!packing)
			{
				togglePacking();
			}
			chat("Let's pack for: " + FarmhandPanel.label(trip).toLowerCase(Locale.ENGLISH) + ". The guide starts when you have everything.");
			if (setup.getWarning() != null)
			{
				// Short of seeds, or seeds to pot first: worth saying before you leave the bank
				chat(setup.getWarning().replace("<br>", " "));
			}
		}
	}

	private RunSetup setupFor(Object trip)
	{
		Integer level = configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY_FARMING_LEVEL, int.class);
		return buildSetup(trip, contractTracker.current(), level == null ? 1 : level, stock.snapshot());
	}

	private void showTrip(Object trip)
	{
		final FarmhandPanel currentPanel = panel;
		if (currentPanel != null)
		{
			currentPanel.setSetupChoice(trip);
		}
	}

	/** You logged in carrying seeds for a run that's ready: pick up where you left off. */
	private void resumeRun()
	{
		if (!config.autoGuide() || guide.isActive() || packing)
		{
			return;
		}
		for (RunStatus run : planner.statuses())
		{
			if (run.getType() != RunType.COMPOST && run.getState() == RunState.READY)
			{
				RunSetup setup = setupFor(run.getType());
				if (setup.hasSeedsOnYou())
				{
					showTrip(run.getType());
					chat("You're carrying seeds for your " + run.getType().getDisplayName().toLowerCase(Locale.ENGLISH)
						+ " and it's ready, so here's the guide. Press Stop the guide if you don't want it.");
					startGuide(setup);
					return;
				}
			}
		}
	}

	/** Moves the guide on when a patch has been planted. Runs off the client thread. */
	private void updateGuide()
	{
		if (!guide.isActive())
		{
			return;
		}
		long now = Instant.now().getEpochSecond();
		boolean moved = guide.update(patch -> RunPlanner.statusOf(tracker.predictPatch(patch), now), compostLog::isComposted, compostLog::isProtected,
			patch ->
			{
				PatchPrediction prediction = tracker.predictPatch(patch);
				return prediction != null && prediction.getCropState() == CropState.HARVESTABLE;
			}, noting, outOfSeeds);
		if (moved && !guide.isActive())
		{
			finishGuide();
		}
		clientThread.invokeLater(() ->
		{
			showStop();
			if (moved)
			{
				sayStop();
			}
		});
	}

	private void finishGuide()
	{
		int harvested = guide.countHarvested();
		int planted = guide.countDone() - harvested;
		guide.stop();
		List<String> parts = new ArrayList<>();
		if (planted > 0 || harvested == 0)
		{
			parts.add(planted + (planted == 1 ? " patch" : " patches") + " planted");
		}
		if (harvested > 0)
		{
			parts.add(harvested + (harvested == 1 ? " patch" : " patches") + " harvested");
		}
		alert("Run finished: " + String.join(", ", parts) + ". Nice work!");
	}

	/** Shows how to reach the current stop, or what to do once you're there. Client thread. */
	private void showStop()
	{
		RouteGuide.Stop stop = guide.getCurrent();
		Player player = client.getLocalPlayer();
		if (stop == null || player == null)
		{
			atStop = false;
			travelItemOverlay.setItems(Collections.emptySet());
			gardenerHighlight.show(GardenerHighlight.NOBODY);
			pointTo(null);
			return;
		}
		FarmingPatch patch = stop.getPatch();
		WorldPoint at = player.getWorldLocation();
		WorldPoint place = places.find(patch);
		boolean there = tracker.getWorld().getRegionsForLocation(at).contains(patch.getRegion()) || place != null && place.distanceTo2D(at) < NEARBY;
		atStop = there;
		if (there)
		{
			PatchPrediction now = tracker.predictPatch(patch);
			PatchStatus status = RunPlanner.statusOf(now, Instant.now().getEpochSecond());
			boolean stump = RouteGuide.isStump(patch.getImplementation(), tracker.lastValue(patch));
			boolean composted = compostLog.isComposted(patch);
			boolean isProtected = compostLog.isProtected(patch);
			int toNote = harvestToNote();
			if (!stop.getJob().isHarvestOnly() && RouteGuide.isHarvestOnly(stop, status, outOfSeeds))
			{
				stop = new RouteGuide.Stop(patch, stop.getTravel(), PatchJob.harvest(), stop.isClose());
			}
			setNoting(stop.getJob().isHarvestOnly() && toNote >= RouteGuide.WORTH_NOTING);
			List<RunSetup.Entry> needed = toolsToTake(false);
			List<RunSetup.Entry> extras = toolsToTake(true);
			if (!needed.isEmpty())
			{
				guideOverlay.show("First take your " + names(needed) + " from the tool leprechaun"
					+ (extras.isEmpty() ? "" : ". Also there: " + names(extras)), true);
			}
			else
			{
				if (!extras.isEmpty() && !toolTipSaid)
				{
					toolTipSaid = true;
					chat("Also with the tool leprechaun: your " + names(extras) + "."
						+ (extras.stream().anyMatch(e -> e.getItemIds()[0] == ItemID.FAIRY_ENCHANTED_SECATEURS) ? " Wear the secateurs: they still work, and save a slot." : ""));
				}
				guideOverlay.show(RouteGuide.task(stop, now, status, stump, composted, isProtected, toNote), true);
			}
			gardenerHighlight.show(config.highlightGardener() && RouteGuide.needsGardener(stop, status, stump, composted, isProtected)
				? patch.getFarmer() : GardenerHighlight.NOBODY);
			travelItemOverlay.setItems(Collections.emptySet());
		}
		else
		{
			Map<FarmingPatch, Travel> now = ways;
			Travel travel = now.containsKey(patch) ? now.get(patch) : stop.getTravel();
			String way;
			if (travel == null)
			{
				way = "Go to " + stop.getPlace() + " your usual way";
			}
			else if (!travel.isOwned(owned))
			{
				way = "Go to " + stop.getPlace() + " your usual way. Quickest: " + travel.getName();
			}
			else
			{
				way = "Use: " + travel.getName() + (travel.getNote() == null ? "" : ", " + travel.getNote());
			}
			setNoting(false);
			guideOverlay.show(stop.isClose() ? "It's close: walk, and follow the arrow" : way, false);
			Set<Integer> items = new HashSet<>();
			if (travel != null && !stop.isClose())
			{
				for (int id : travel.getMainItem())
				{
					items.add(id);
				}
			}
			travelItemOverlay.setItems(items);
			gardenerHighlight.show(GardenerHighlight.NOBODY);
		}
		pointTo(place);
	}

	/**
	 * Notices when you've planted your last seed, so the rest of the run is harvest only. Waits a moment first: the seed
	 * can leave your inventory a tick before the patch shows it planted.
	 */
	private void checkSeeds(Holdings holdings)
	{
		if (guideSeeds.length == 0)
		{
			return;
		}
		if (holdings.at(Holdings.Place.CARRIED, guideSeeds) > 0)
		{
			// Something to plant again (or it only looked gone while you banked): back to planting
			noSeedsSince = 0;
			outOfSeeds = false;
			return;
		}
		// Only a patch you're standing at tells you you're out; at the bank items come and go
		if (outOfSeeds || !atStop)
		{
			noSeedsSince = 0;
			return;
		}
		long now = System.currentTimeMillis();
		if (noSeedsSince == 0)
		{
			noSeedsSince = now;
			executor.schedule(this::refresh, SEEDS_GONE_MS + 200, TimeUnit.MILLISECONDS);
		}
		else if (now - noSeedsSince >= SEEDS_GONE_MS)
		{
			outOfSeeds = true;
			if (guide.getCurrent() != null)
			{
				chat("That was your last seed. The rest of the run is harvest only.");
			}
		}
	}

	/** Once you've noted your harvest, or walked off without it, a finished harvest only stop can move on. */
	private void setNoting(boolean now)
	{
		boolean was = noting;
		noting = now;
		if (was && !now)
		{
			executor.execute(this::refresh);
		}
	}

	/** How many loose grimy herbs and fruit you're carrying. Client thread. */
	private int harvestToNote()
	{
		ItemContainer inventory = config.noteHerbs() ? client.getItemContainer(InventoryID.INV) : null;
		int harvest = 0;
		if (inventory != null)
		{
			for (Item item : inventory.getItems())
			{
				if (item.getId() > 0)
				{
					ItemComposition composition = itemManager.getItemComposition(item.getId());
					if (composition.getNote() == -1 && (FRUIT.contains(item.getId()) || composition.getName().startsWith("Grimy ")))
					{
						harvest += item.getQuantity();
					}
				}
			}
		}
		return harvest;
	}

	/** Puts the arrow and map pin on a place, or takes them away. Client thread. */
	private void pointTo(@Nullable WorldPoint place)
	{
		WorldPoint wanted = config.guideArrow() ? place : null;
		if (!Objects.equals(wanted, pinned))
		{
			worldMapPointManager.removeIf(p -> p == mapPin);
			mapPin = null;
			if (wanted != null)
			{
				mapPin = WorldMapPoint.builder().worldPoint(wanted).image(ImageUtil.loadImageResource(FarmhandPlugin.class, "icon.png"))
					.snapToEdge(true).jumpOnClick(true).name("Farmhand: next patch").build();
				worldMapPointManager.add(mapPin);
			}
		}
		Player player = client.getLocalPlayer();
		boolean close = wanted != null && player != null && player.getWorldLocation().distanceTo2D(wanted) < ARROW_RANGE;
		if (close)
		{
			client.setHintArrow(wanted);
			arrowShown = true;
		}
		else if (arrowShown)
		{
			// Only ever remove an arrow we put there
			client.clearHintArrow();
			arrowShown = false;
		}
		pinned = wanted;
	}

	private void stopPacking()
	{
		packing = false;
		packingOverlay.setToFetch(Collections.emptyList());
		clientThread.invokeLater(bankHelper::closeView);
	}

	/** Keeps the packing list up to date, and finishes once there's nothing left to fetch. */
	private void updatePacking(@Nullable RunSetup setup)
	{
		if (!packing)
		{
			return;
		}
		List<RunSetup.Entry> toFetch = setup == null ? Collections.emptyList() : setup.toFetch();
		packingOverlay.setToFetch(toFetch);
		if (!toFetch.isEmpty())
		{
			nothingToFetchSince = 0;
			return;
		}
		// Items can look gone for a moment while they move to your inventory, so check again before finishing
		long now = Instant.now().getEpochSecond();
		if (nothingToFetchSince == 0)
		{
			nothingToFetchSince = now;
			executor.schedule(this::refresh, PACKED_DELAY, TimeUnit.SECONDS);
		}
		else if (now - nothingToFetchSince >= PACKED_DELAY)
		{
			stopPacking();
			String lacking = setup == null ? "" : setup.getEntries().stream().filter(e -> !e.isOptional() && e.getMissing() > 0)
				.map(e -> e.getMissing() + " " + e.getName()).collect(Collectors.joining(", "));
			List<RunSetup.Entry> stored = setup == null ? Collections.emptyList() : setup.atLeprechaun();
			alert((lacking.isEmpty() ? "You're packed." : "That's everything you own. Still missing: " + lacking + ".")
				+ (stored.isEmpty() ? (lacking.isEmpty() ? " Good luck!" : "") : " Take your " + names(stored) + " from the tool leprechaun at your first patch."));
			if (config.autoGuide() && setup != null)
			{
				startGuide(setup);
			}
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getModalMode() != WidgetModalMode.NON_MODAL)
		{
			lastModalCloseTick = client.getTickCount();
		}
		if (event.getGroupId() == InterfaceID.BANKMAIN)
		{
			clientThread.invokeLater(bankHelper::closeView);
		}
		if (packing && (event.getGroupId() == InterfaceID.BANKMAIN || event.getGroupId() == InterfaceID.SEED_VAULT))
		{
			executor.schedule(this::remindToPack, 1, TimeUnit.SECONDS);
		}
	}

	/** You closed the bank or vault: say what's still in storage. */
	private void remindToPack()
	{
		refresh();
		List<RunSetup.Entry> left = packingOverlay.getToFetch();
		if (packing && !left.isEmpty())
		{
			alert("Still to get: " + left.stream().limit(4).map(RunSetup.Entry::describe).collect(Collectors.joining(", "))
				+ (left.size() > 4 ? " and " + (left.size() - 4) + " more." : "."));
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (stock.update(event.getContainerId(), event.getItemContainer()))
		{
			executor.execute(this::refresh);
		}
		else if (packing && event.getContainerId() == InventoryID.BANK)
		{
			clientThread.invokeLater(bankHelper::openView);
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if ((event.getType() == ChatMessageType.SPAM || event.getType() == ChatMessageType.GAMEMESSAGE)
			&& CompostLog.isTreated(Text.removeTags(event.getMessage())))
		{
			RouteGuide.Stop stop = guide.getCurrent();
			Player player = client.getLocalPlayer();
			if (stop != null && player != null
				&& tracker.getWorld().getRegionsForLocation(player.getWorldLocation()).contains(stop.getPatch().getRegion()))
			{
				compostLog.add(CompostLog.treatedStop(Text.removeTags(event.getMessage()), stop, guide.getStops(), compostLog::isComposted).getPatch());
				executor.execute(this::refresh);
			}
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		// Ignore the burst of stats sent while logging in: they are read once it settles
		if (event.getSkill() == Skill.FARMING && ticksSinceLogin >= LOGIN_SETTLE_TICKS)
		{
			saveFarming();
		}
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		patchOverlay.add(event.getGameObject());
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		patchOverlay.remove(event.getGameObject());
	}

	/** Saves level, XP and unlocks, so the panel still works when logged out. Client thread. */
	private int saveFarming()
	{
		int level = client.getRealSkillLevel(Skill.FARMING);
		Integer before = configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY_FARMING_LEVEL, int.class);
		configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, KEY_FARMING_XP, client.getSkillExperience(Skill.FARMING));
		if (before == null || before != level)
		{
			configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, KEY_FARMING_LEVEL, level);
			access.update();
		}
		return level;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOADING)
		{
			patchOverlay.clear();
		}
		if (event.getGameState() == GameState.LOGGED_IN && ticksSinceLogin < 0)
		{
			ticksSinceLogin = 0;
		}
		else if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			ticksSinceLogin = event.getGameState() == GameState.HOPPING ? ticksSinceLogin : -1;
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		// Patch data is only reliable after the post-login welcome screen is gone
		Widget motd = client.getWidget(InterfaceID.WelcomeScreen.MOTW);
		if (motd != null && !motd.isHidden())
		{
			lastTickPostLogin = true;
			return;
		}
		if (lastTickPostLogin)
		{
			lastTickPostLogin = false;
			return;
		}

		if (ticksSinceLogin >= 0 && ticksSinceLogin <= LOGIN_SETTLE_TICKS)
		{
			ticksSinceLogin++;
			if (ticksSinceLogin == LOGIN_SETTLE_TICKS)
			{
				onLoginSettled();
			}
		}

		WorldPoint loc = lastTickLocation;
		Player player = client.getLocalPlayer();
		lastTickLocation = player == null ? null : player.getWorldLocation();
		if (loc == null || lastTickLocation == null || loc.getRegionID() != lastTickLocation.getRegionID())
		{
			return;
		}

		boolean changed = tracker.updateData(loc, client.getTickCount() - lastModalCloseTick);
		if (ticksSinceLogin >= LOGIN_SETTLE_TICKS)
		{
			contractTracker.updateFromVarbits();
			changed |= stock.updateLeprechaun();
			changed |= stock.updateSpellbook();
		}
		if (changed)
		{
			executor.execute(this::refresh);
		}
		if (guide.isActive())
		{
			showStop();
		}
	}

	private void onLoginSettled()
	{
		int level = saveFarming();
		access.update();
		executor.schedule(this::resumeRun, 3, TimeUnit.SECONDS);
		configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, KEY_NO_RAKE, client.getVarbitValue(VarbitID.FARMING_BLOCKWEEDS) == 2);
		configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, KEY_NO_DIBBER, client.getVarbitValue(VarbitID.BRUT_FARMING_PLANTING) == 3);
		configManager.setRSProfileConfiguration(FarmhandConfig.GROUP, KEY_NO_FAIRY_STAFF, client.getVarbitValue(VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE) == 1);
		contractTracker.updateFromVarbits();
		if (level < CONTRACT_LEVEL)
		{
			executor.execute(this::refresh);
			return;
		}
		executor.execute(() ->
		{
			ContractTracker.Contract contract = contractTracker.current();
			lastContractStage = contract.getStage();
			switch (contract.getStage())
			{
				case HAND_IN:
					if (config.contractReminders())
					{
						alert("Your farming contract is done: hand it in to Guildmaster Jane.");
					}
					break;
				case HARVEST:
					if (config.contractReminders())
					{
						alert("Your farming contract (" + contract.getProduce().getName() + ") is ready to harvest.");
					}
					break;
				case NONE:
					if (config.noContractReminder())
					{
						alert("You have no farming contract. Guildmaster Jane has one waiting for you.");
					}
					break;
				default:
			}
			refresh();
		});
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		tracker.reset();
		access.clear();
		final FarmhandPanel currentPanel = panel;
		SwingUtilities.invokeLater(() ->
		{
			if (currentPanel != null)
			{
				currentPanel.profileChanged();
			}
		});
		executor.execute(() ->
		{
			resetAlertState();
			stopPacking();
			guide.stop();
			loadAccount();
			refresh();
		});
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (FarmhandConfig.GROUP.equals(event.getGroup()) && event.getProfile() == null)
		{
			executor.execute(this::refresh);
		}
	}

	private void resetAlertState()
	{
		lastReady.clear();
		seedsWereOk.clear();
		shortSince.clear();
		lastContractStage = null;
	}

	/** Recomputes every run, sends alerts for runs that just became ready, and redraws the panel. Runs off the client thread. */
	private void refresh()
	{
		final FarmhandPanel currentPanel = panel;
		if (currentPanel == null || configManager.getRSProfileKey() == null)
		{
			return;
		}
		try
		{
			List<RunStatus> statuses = planner.statuses();
			Integer level = configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY_FARMING_LEVEL, int.class);
			Holdings holdings = stock.snapshot();
			Map<RunType, String> seedWarnings = seedWarnings(statuses, level == null ? 1 : level, holdings);
			for (RunStatus run : statuses)
			{
				String seeds = seedWarnings.get(run.getType());
				boolean alerts = planner.isAlertOn(run.getType());
				boolean ready = run.getState() == RunState.READY;
				Boolean before = lastReady.put(run.getType(), ready);
				if (before != null && !before && ready && alerts)
				{
					alert(run.getType().getDisplayName() + " is ready: " + run.getFinished() + " of " + run.getWatched() + " patches"
						+ (run.getProblems() > 0 ? " (" + run.getProblems() + " need care)." : ".") + (seeds == null ? "" : " " + seeds + "."));
				}
				if (seeds == null)
				{
					seedsWereOk.add(run.getType());
					shortSince.remove(run.getType());
				}
				else
				{
					// Seeds look missing for a moment while they move between containers, so wait before saying so
					long now = Instant.now().getEpochSecond();
					Long since = shortSince.putIfAbsent(run.getType(), now);
					if (since != null && now - since >= SEED_ALERT_DELAY && seedsWereOk.remove(run.getType()) && alerts)
					{
						List<Crop> picks = planner.getCrops(run.getType());
						alert(run.getType().getDisplayName() + ": " + seeds.toLowerCase(Locale.ENGLISH) + " for the next run"
							+ (picks.isEmpty() ? "." : " (" + PlantingPlan.names(picks) + ")."));
					}
				}
			}

			boolean contractUnlocked = level != null && level >= CONTRACT_LEVEL;
			ContractTracker.Contract contract = contractTracker.current();
			if (contractUnlocked && config.contractReminders()
				&& contract.getStage() == ContractTracker.Stage.HARVEST
				&& lastContractStage != null && lastContractStage != ContractTracker.Stage.HARVEST)
			{
				alert("Your farming contract (" + contract.getProduce().getName() + ") is ready to harvest.");
			}
			if (lastContractStage != null || contract.getStage() != ContractTracker.Stage.UNKNOWN)
			{
				lastContractStage = contract.getStage();
			}

			Integer savedXp = configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, KEY_FARMING_XP, int.class);
			Map<RunType, Integer> patchesPerRun = new EnumMap<>(RunType.class);
			statuses.forEach(run -> patchesPerRun.put(run.getType(), run.getWatched()));
			BankedXp banked = BankedXp.of(savedXp == null ? 0 : savedXp, holdings, config.compost(), patchesPerRun);
			Object choice = currentPanel.getSetupChoice();
			RunSetup setup = buildSetup(choice, contract, level == null ? 1 : level, holdings);
			Crop wanted = contract.needsPlanting() ? Crop.of(contract.getProduce()) : null;
			boolean seedsMissing = wanted != null && stock.isBankKnown() && stock.isVaultKnown()
				&& holdings.owned(wanted.getPlantItem()) + holdings.owned(wanted.getUnpotted()) < wanted.getSeedsPerPatch();

			lastSetup = setup;
			if (guide.isActive())
			{
				Map<Integer, String> choices = planner.travelChoices();
				Map<FarmingPatch, Travel> next = new HashMap<>();
				guide.getStops().forEach(s -> next.put(s.getPatch(), Travel.pick(s.getPatch(), choices.get(s.getPatch().getRegion().getRegionID()), holdings)));
				ways = next;
				owned = holdings;
				checkSeeds(holdings);
			}
			bankHelper.setSetup(setup);
			updatePacking(setup);
			updateGuide();
			if (packing)
			{
				clientThread.invokeLater(bankHelper::openView);
			}
			patchOverlay.setRuns(statuses);
			timersOverlay.setRuns(statuses, planner);
			PanelState state = new PanelState(statuses, contract, contractUnlocked, seedsMissing, choice, setup, templates.all(),
				kit.getItems().size(), banked, seedWarnings, holdings, packing, config.payForProtection(), config.chopTrees(), config.harvestOnly(), guide, guideOverlay.getInstruction(), stock.isBankKnown(), stock.isVaultKnown());
			SwingUtilities.invokeLater(() -> currentPanel.update(state));
		}
		catch (RuntimeException e)
		{
			log.debug("Farmhand refresh failed", e);
		}
	}

	/** Runs whose chosen seeds won't fill every patch that's due. Empty until the bank and Seed Vault have both been seen. */
	private Map<RunType, String> seedWarnings(List<RunStatus> runs, int level, Holdings holdings)
	{
		Map<RunType, String> warnings = new EnumMap<>(RunType.class);
		if (!stock.isBankKnown() || !stock.isVaultKnown())
		{
			return warnings;
		}
		for (RunStatus run : runs)
		{
			int due = RunSetup.due(run.getPatches().stream().filter(PatchView::isWatched).collect(Collectors.toList())).size();
			if (run.getType() != RunType.COMPOST && due > 0)
			{
				String warning = PlantingPlan.warning(run.getType(),
					PlantingPlan.coverage(run.getType(), planner.getCrops(run.getType()), level, due, holdings), due);
				if (warning != null)
				{
					warnings.put(run.getType(), warning);
				}
			}
		}
		return warnings;
	}

	/** The packing list for what's chosen in the Setup tab. */
	@Nullable
	private RunSetup buildSetup(Object choice, ContractTracker.Contract contract, int level, Holdings holdings)
	{
		if (choice instanceof RunType)
		{
			RunType type = (RunType) choice;
			List<PatchView> views = planner.status(type).getPatches().stream().filter(PatchView::isWatched).collect(Collectors.toList());
			return setupFor(type, RunSetup.due(views), planner.getCrops(type), config.compost(), level, holdings, contract);
		}
		if (choice instanceof Template)
		{
			Template template = (Template) choice;
			Map<Template.Part, List<PatchView>> views = new LinkedHashMap<>();
			for (Template.Part part : template.equals(Template.EVERYTHING) ? readyRuns(level, holdings) : template.getParts())
			{
				views.put(part, planner.status(part.getRun()).getPatches().stream()
					.filter(v -> part.getPatches() == null ? v.isWatched() : v.getLockedBy() == null && part.getPatches().contains(v.getPatch().configKey()))
					.collect(Collectors.toList()));
			}
			// Only go where there's something to do, unless the whole trip is still growing
			if (views.values().stream().anyMatch(RunSetup::hasDue))
			{
				views.values().removeIf(v -> !RunSetup.hasDue(v));
			}
			List<RunSetup> parts = new ArrayList<>();
			views.forEach((part, patches) -> parts.add(setupFor(part.getRun(), RunSetup.due(patches),
				part.getPatches() == null ? planner.getCrops(part.getRun()) : part.getCrops(),
				template.isBuiltIn() ? config.compost() : template.getCompost(), level, holdings, contract)));
			return parts.isEmpty() ? new RunSetup("Nothing is ready yet", null, Collections.emptyList(), Collections.emptyMap()) : RunSetup.combine(parts);
		}
		return buildContractSetup(contract, holdings);
	}

	/** The shown runs with something to do now and something to plant. */
	private List<Template.Part> readyRuns(int level, Holdings holdings)
	{
		List<Template.Part> parts = new ArrayList<>();
		for (RunStatus run : planner.statuses())
		{
			if (run.getType() != RunType.COMPOST && run.getDue() > 0
				&& (config.harvestOnly() || PlantingPlan.coverage(run.getType(), planner.getCrops(run.getType()), level, run.getDue(), holdings) > 0))
			{
				parts.add(new Template.Part(run.getType(), Collections.emptyList(), null));
			}
		}
		return parts;
	}

	/** A run, with your contract's crop in its own patch in the guild if you still need to plant it. */
	private RunSetup setupFor(RunType type, List<PatchView> due, List<Crop> picks, CompostChoice compost, int level, Holdings holdings,
		ContractTracker.Contract contract)
	{
		Crop wanted = contract.needsPlanting() ? Crop.of(contract.getProduce()) : null;
		if (wanted != null && wanted.getRunType() == type && holdings.owned(wanted.getPlantItem()) >= wanted.getSeedsPerPatch())
		{
			for (PatchView view : due)
			{
				FarmingPatch patch = view.getPatch();
				if (patch.getRegion() == tracker.getWorld().getFarmingGuildRegion() && view.getStatus() != PatchStatus.GROWING
					&& patch.getImplementation() == contract.getProduce().getPatchImplementation())
				{
					RunSetup forContract = RunSetup.of(type, Collections.singletonList(patch), view.getStatus() == PatchStatus.EMPTY ? 0 : 1,
						PlantingPlan.single(wanted, 1), setupOptions(compost), holdings).forContract();
					List<PatchView> others = due.stream().filter(v -> v != view).collect(Collectors.toList());
					return others.isEmpty() ? forContract
						: RunSetup.combine(Arrays.asList(forContract, setupFor(type, others, picks, compost, level, holdings)));
				}
			}
		}
		return setupFor(type, due, picks, compost, level, holdings);
	}

	private RunSetup setupFor(RunType type, List<PatchView> due, List<Crop> picks, CompostChoice compost, int level, Holdings holdings)
	{
		List<FarmingPatch> patches = due.stream().map(PatchView::getPatch).collect(Collectors.toList());
		RunSetup.Options options = setupOptions(compost);
		PlantingPlan plan = PlantingPlan.of(type, picks, level, patches.size(), holdings);
		int covered = PlantingPlan.coverage(type, picks, level, patches.size(), holdings);
		// Patches with something to pick or clear, for when there's nothing (or not enough) to plant in them
		List<FarmingPatch> ripe = due.stream().filter(v -> v.getStatus() == PatchStatus.READY || v.getStatus() == PatchStatus.DEAD)
			.map(PatchView::getPatch).collect(Collectors.toList());
		String potTip = stock.isBankKnown() ? PlantingPlan.potTip(type, picks, level, plan, holdings) : null;
		if (!ripe.isEmpty() && (options.isHarvestOnly() || stock.isBankKnown() && covered == 0))
		{
			RunSetup harvest = RunSetup.harvest(type, ripe, options.isHarvestOnly() ? null : PlantingPlan.warning(type, 0, patches.size()) + ", so this is a harvest run."
				+ (potTip == null ? "" : " " + potTip), options, holdings);
			Map.Entry<Crop, Integer> toPot = potTip == null || options.isHarvestOnly() ? null : PlantingPlan.toPot(type, picks, level, plan, holdings);
			return toPot == null ? harvest : RunSetup.withPotting(harvest, toPot.getKey(), toPot.getValue(), holdings);
		}
		String warning = null;
		if (plan != null && stock.isBankKnown() && covered < patches.size())
		{
			warning = PlantingPlan.warning(type, covered, patches.size()) + ".";
			if (covered > 0)
			{
				// Not enough for everywhere: the quickest empty patches, and everything with a harvest. Seeds go in the first patches you reach
				List<FarmingPatch> quickest = Travel.quickest(patches, covered, options.getTravelChoices(), holdings);
				patches = patches.stream().filter(p -> quickest.contains(p) || ripe.contains(p)).collect(Collectors.toList());
				warning += ripe.size() > covered ? " Plants the first " + covered + " on the way, then it's harvest only."
					: " Quickest to reach: " + patches.stream().map(p -> p.getRegion().getName()).distinct().collect(Collectors.joining(", ")) + ".";
			}
			else if (picks.size() > 1)
			{
				warning += " None of " + PlantingPlan.names(picks) + " left.";
			}
		}
		if (potTip != null)
		{
			warning = warning == null ? potTip : warning + " " + potTip;
		}
		Set<FarmingPatch> going = new HashSet<>(patches);
		int toClear = (int) due.stream().filter(v -> going.contains(v.getPatch()) && v.getStatus() != PatchStatus.EMPTY).count();
		if (covered > 0 && stock.isBankKnown())
		{
			// Only the patches you replant need clearing
			toClear = Math.min(toClear, covered);
		}
		RunSetup setup = RunSetup.of(type, patches, toClear, plan, warning, options, holdings);
		Map.Entry<Crop, Integer> toPot = potTip == null ? null : PlantingPlan.toPot(type, picks, level, plan, holdings);
		return toPot == null ? setup : RunSetup.withPotting(setup, toPot.getKey(), toPot.getValue(), holdings);
	}

	/** The contract's crop, for one patch in the Farming Guild. */
	@Nullable
	private RunSetup buildContractSetup(ContractTracker.Contract contract, Holdings holdings)
	{
		Crop crop = contract.needsPlanting() ? Crop.of(contract.getProduce()) : null;
		if (crop == null)
		{
			return null;
		}
		for (FarmingPatch patch : tracker.getWorld().getFarmingGuildRegion().getPatches())
		{
			if (patch.getImplementation() == contract.getProduce().getPatchImplementation())
			{
				return RunSetup.of(crop.getRunType(), Collections.singletonList(patch), isEmpty(patch) ? 0 : 1, PlantingPlan.single(crop, 1), setupOptions(config.compost()), holdings);
			}
		}
		return null;
	}

	private boolean isEmpty(FarmingPatch patch)
	{
		return RunPlanner.statusOf(tracker.predictPatch(patch), Instant.now().getEpochSecond()) == PatchStatus.EMPTY;
	}

	private RunSetup.Options setupOptions(CompostChoice compost)
	{
		return RunSetup.Options.builder()
			.compost(compost)
			.payForProtection(config.payForProtection())
			.payToClear(config.payToClear())
			.chopTrees(config.chopTrees())
			.harvestOnly(config.harvestOnly())
			.bringTools(config.bringTools())
			.needsRake(!flag(KEY_NO_RAKE))
			.needsDibber(!flag(KEY_NO_DIBBER))
			.travel(config.travel())
			.needsFairyStaff(!flag(KEY_NO_FAIRY_STAFF))
			.travelChoices(planner.travelChoices())
			.kit(config.includeKit() ? kit.getItems() : Collections.emptyList())
			.build();
	}

	private boolean flag(String key)
	{
		return Boolean.parseBoolean(configManager.getRSProfileConfiguration(FarmhandConfig.GROUP, key));
	}

	private void alert(String message)
	{
		notifier.notify(message);
		if (config.chatAlerts() && client.getGameState() == GameState.LOGGED_IN)
		{
			chat(message);
		}
	}

	private void chat(String message)
	{
		String text = new ChatMessageBuilder()
			.append(ChatColorType.HIGHLIGHT)
			.append("[Farmhand] ")
			.append(ChatColorType.NORMAL)
			.append(message)
			.build();
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.CONSOLE)
			.runeLiteFormattedMessage(text)
			.build());
	}
}
