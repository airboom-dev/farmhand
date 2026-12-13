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
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;

class FarmhandPanel extends PluginPanel
{
	private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
	private static final DateTimeFormatter LATER = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.ENGLISH);

	private static final String AUTO = "Best for my level";
	private static final String SEVERAL = "Choose several seeds...";
	/** The setup choice for the farming contract. */
	static final String CONTRACT = "Farming contract";

	private final ItemManager itemManager;
	private final RunPlanner planner;
	private final CompostSource compost;
	private final Runnable onChange;
	private final JPanel runsTab = column();
	private final JPanel setupList = column();
	private final JPanel bankedTab = column();
	private final JComboBox<Object> runPicker = new JComboBox<>();
	private MaterialTabGroup tabs;
	private MaterialTab setupTab;
	private final JComboBox<Object> cropPicker = new JComboBox<>();
	private final Set<RunType> expanded = EnumSet.noneOf(RunType.class);
	/** True while the pickers are being filled, so that doesn't count as the user choosing something. */
	private boolean filling;
	/** What the Setup tab shows: a {@link RunType}, a {@link Template}, or {@link #CONTRACT}. */
	private volatile Object setupChoice = RunType.HERB;
	private final JButton templateButton = new JButton();
	private final JButton packButton = new JButton();
	private final JButton guideButton = new JButton();
	private final JCheckBox protectBox = new JCheckBox("Pay gardeners to protect crops");
	private final JCheckBox chopBox = new JCheckBox("Chop old trees for their roots");
	private final JCheckBox harvestBox = new JCheckBox("Harvest only, don't plant");
	private final Actions actions;
	private PanelState last;

	/** The compost set in the settings now. */
	interface CompostSource
	{
		CompostChoice current();
	}

	/** What the panel asks the plugin to do. */
	interface Actions
	{
		void refresh();

		void togglePacking();

		void toggleGuide();

		/** Packs if needed, then guides. Takes a {@link RunType}, a {@link Template} or {@link #CONTRACT}. */
		void startTrip(Object trip);

		void setPayToProtect(boolean pay);

		void setChopTrees(boolean chop);

		void setHarvestOnly(boolean harvestOnly);

		void skipStop();

		void goTo(RouteGuide.Stop stop);

		void saveKit();

		void forgetKit();

		void saveTemplate(Template template);

		void deleteTemplate(Template template);
	}

	FarmhandPanel(ItemManager itemManager, RunPlanner planner, CompostSource compost, Actions actions)
	{
		super(false);
		this.itemManager = itemManager;
		this.planner = planner;
		this.compost = compost;
		this.actions = actions;
		this.onChange = actions::refresh;

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel display = new JPanel(new BorderLayout());
		display.setBackground(ColorScheme.DARK_GRAY_COLOR);
		tabs = new MaterialTabGroup(display);
		tabs.setBorder(new EmptyBorder(8, 8, 8, 8));
		MaterialTab runs = new MaterialTab("Runs", tabs, scroll(runsTab));
		tabs.addTab(runs);
		setupTab = new MaterialTab("Setup", tabs, scroll(setupTab()));
		tabs.addTab(setupTab);
		tabs.addTab(new MaterialTab("Banked XP", tabs, scroll(bankedTab)));
		tabs.select(runs);

		add(tabs, BorderLayout.NORTH);
		add(display, BorderLayout.CENTER);
	}

	/** What the Setup tab shows: a {@link RunType}, a {@link Template}, or {@link #CONTRACT}. */
	Object getSetupChoice()
	{
		return setupChoice;
	}

	/** Shows a trip in the Setup tab. Any thread. */
	void setSetupChoice(Object trip)
	{
		setupChoice = trip;
		SwingUtilities.invokeLater(() ->
		{
			filling = true;
			runPicker.setSelectedItem(trip);
			filling = false;
			fillCrops();
		});
	}

	private void openContractSetup()
	{
		runPicker.setSelectedItem(CONTRACT);
		tabs.select(setupTab);
	}

	static String label(Object choice)
	{
		if (choice instanceof RunType)
		{
			return ((RunType) choice).getDisplayName();
		}
		if (choice instanceof Template)
		{
			return (((Template) choice).isBuiltIn() ? "" : "Template: ") + ((Template) choice).getName();
		}
		if (choice instanceof Crop)
		{
			return ((Crop) choice).getDisplayName() + " (" + ((Crop) choice).getLevel() + ")";
		}
		return String.valueOf(choice);
	}

	private JPanel setupTab()
	{
		DefaultListCellRenderer renderer = new DefaultListCellRenderer()
		{
			@Override
			public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focused)
			{
				return super.getListCellRendererComponent(list, label(value), index, selected, focused);
			}
		};
		runPicker.setRenderer(renderer);
		cropPicker.setRenderer(renderer);
		runPicker.addActionListener(e ->
		{
			if (!filling && runPicker.getSelectedItem() != null)
			{
				setupChoice = runPicker.getSelectedItem();
				fillCrops();
				onChange.run();
			}
		});
		cropPicker.addActionListener(e ->
		{
			if (!filling && setupChoice instanceof RunType)
			{
				RunType run = (RunType) setupChoice;
				Object chosen = cropPicker.getSelectedItem();
				if (chosen instanceof Crop)
				{
					planner.setCrops(run, Collections.singletonList((Crop) chosen));
				}
				else if (AUTO.equals(chosen))
				{
					planner.setCrops(run, Collections.emptyList());
				}
				else if (SEVERAL.equals(chosen))
				{
					// Let the drop-down close before the window opens
					SwingUtilities.invokeLater(() -> chooseSeeds(run));
					return;
				}
				fillCrops();
				onChange.run();
			}
		});
		protectBox.setFont(FontManager.getRunescapeSmallFont());
		protectBox.setOpaque(false);
		protectBox.setToolTipText("Gardeners protect trees, bushes, allotments and hops from disease. Adds their payments to your list and a reminder at each patch.");
		protectBox.addActionListener(e -> actions.setPayToProtect(protectBox.isSelected()));
		chopBox.setFont(FontManager.getRunescapeSmallFont());
		chopBox.setOpaque(false);
		chopBox.setToolTipText("<html>Chop trees and hardwoods down yourself and dig up the stump, instead of paying the gardener.<br>Adds an axe to your list. Fruit trees have no roots, so the gardener still clears those.</html>");
		chopBox.addActionListener(e -> actions.setChopTrees(chopBox.isSelected()));
		harvestBox.setFont(FontManager.getRunescapeSmallFont());
		harvestBox.setOpaque(false);
		harvestBox.setToolTipText("<html>Pick what's ready and clear dead crops, but plant nothing.<br>A run you have no seeds for is harvest only anyway.</html>");
		harvestBox.addActionListener(e -> actions.setHarvestOnly(harvestBox.isSelected()));
		packButton.addActionListener(e -> actions.togglePacking());
		guideButton.addActionListener(e -> actions.toggleGuide());
		showPackButton(false);
		showGuideButton(false);
		templateButton.addActionListener(e ->
		{
			if (setupChoice instanceof Template && !((Template) setupChoice).isBuiltIn())
			{
				deleteTemplate((Template) setupChoice);
			}
			else
			{
				newTemplate();
			}
		});
		showTemplateButton();

		JPanel controls = new JPanel(new GridLayout(0, 1, 0, 4));
		controls.setOpaque(false);
		controls.add(small("1. Where are you going?"));
		controls.add(runPicker);
		controls.add(small("2. Which seeds?"));
		controls.add(cropPicker);
		controls.add(protectBox);
		controls.add(chopBox);
		controls.add(harvestBox);
		controls.add(small("3. Get your items"));
		controls.add(packButton);
		controls.add(small("4. Do the run"));
		controls.add(guideButton);
		controls.add(templateButton);

		JPanel tab = new JPanel(new BorderLayout(0, 8));
		tab.setBackground(ColorScheme.DARK_GRAY_COLOR);
		tab.add(controls, BorderLayout.NORTH);
		tab.add(setupList, BorderLayout.CENTER);
		return tab;
	}

	private void showPackButton(boolean packing)
	{
		packButton.setText(packing ? "Stop packing" : "Pack for this trip");
		packButton.setToolTipText(packing ? "Go back to your normal bank"
			: "Your bank will show only this trip's items, with a list on screen of what's left to get");
	}

	private void showGuideButton(boolean guiding)
	{
		guideButton.setText(guiding ? "Stop the guide" : "Guide me");
		guideButton.setToolTipText(guiding ? "Stop showing the next patch" : "Show each patch in turn: how to get there and what to do. Starts by itself once you're packed.");
	}

	/** Wraps text to fit between a run's icon and its Alert box. */
	private static String narrow(String text)
	{
		return "<html><body style='width: 76px'>" + text + "</body></html>";
	}

	private static JLabel small(String text)
	{
		JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		return label;
	}

	private void showTemplateButton()
	{
		boolean saved = setupChoice instanceof Template && !((Template) setupChoice).isBuiltIn();
		templateButton.setText(saved ? "Delete this template" : "Save as template");
		templateButton.setToolTipText(saved ? "Remove this saved trip" : "Save your ticked patches and crops as a trip you can pick again");
	}

	/** Asks for a name and which runs to include, then saves the patches ticked right now. */
	private void newTemplate()
	{
		if (last == null)
		{
			return;
		}
		JTextField name = new JTextField(setupChoice instanceof RunType ? label(setupChoice) : "");
		JPanel form = new JPanel(new GridLayout(0, 1, 0, 2));
		form.add(new JLabel("Name"));
		form.add(name);
		form.add(new JLabel("Runs on this trip"));
		Map<RunStatus, JCheckBox> boxes = new LinkedHashMap<>();
		for (RunStatus run : last.getRuns())
		{
			if (run.getType() != RunType.COMPOST && run.getWatched() > 0)
			{
				JCheckBox box = new JCheckBox(run.getType().getDisplayName() + " (" + count(run.getWatched(), "patch", "patches") + ")");
				box.setSelected(run.getType() == setupChoice);
				boxes.put(run, box);
				form.add(box);
			}
		}
		if (JOptionPane.showConfirmDialog(this, form, "Save template", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION)
		{
			return;
		}
		List<Template.Part> parts = new ArrayList<>();
		boxes.forEach((run, box) ->
		{
			if (box.isSelected())
			{
				Set<String> patches = run.getPatches().stream().filter(PatchView::isWatched).map(p -> p.getPatch().configKey()).collect(Collectors.toSet());
				parts.add(new Template.Part(run.getType(), planner.getCrops(run.getType()), patches));
			}
		});
		String title = name.getText().trim();
		if (title.isEmpty() || parts.isEmpty())
		{
			JOptionPane.showMessageDialog(this, "Give it a name and tick at least one run.", "Save template", JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		Template template = new Template(title, compost.current(), parts);
		if (template.isBuiltIn() || title.equalsIgnoreCase(Template.EVERYTHING.getName()) || title.equalsIgnoreCase(Template.TREES_AND_FRUIT.getName()))
		{
			JOptionPane.showMessageDialog(this, "That name is already taken. Please choose another.", "Save template", JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		setupChoice = template;
		actions.saveTemplate(template);
	}

	private void deleteTemplate(Template template)
	{
		if (JOptionPane.showConfirmDialog(this, "Delete the template \"" + template.getName() + "\"?", "Delete template",
			JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION)
		{
			setupChoice = template.getParts().get(0).getRun();
			actions.deleteTemplate(template);
		}
	}

	private void fillRuns(PanelState state)
	{
		List<Object> wanted = new ArrayList<>();
		if (state.isContractUnlocked() && state.getContract().needsPlanting())
		{
			wanted.add(CONTRACT);
		}
		wanted.addAll(state.getTemplates());
		state.getRuns().stream().map(RunStatus::getType).filter(type -> type != RunType.COMPOST).forEach(wanted::add);
		wanted.add(Template.TREES_AND_FRUIT);
		wanted.add(Template.EVERYTHING);
		boolean same = wanted.size() == runPicker.getItemCount() && (wanted.isEmpty() || setupChoice.equals(runPicker.getSelectedItem()));
		for (int i = 0; same && i < wanted.size(); i++)
		{
			same = wanted.get(i).equals(runPicker.getItemAt(i));
		}
		if (same)
		{
			return;
		}
		filling = true;
		runPicker.removeAllItems();
		wanted.forEach(runPicker::addItem);
		if (!wanted.isEmpty() && !wanted.contains(setupChoice))
		{
			// The contract is planted, or the run or template is gone: go to the first run instead
			setupChoice = wanted.stream().filter(c -> c instanceof RunType).findFirst().orElse(wanted.get(0));
		}
		runPicker.setSelectedItem(setupChoice);
		filling = false;
		fillCrops();
	}

	private void fillCrops()
	{
		filling = true;
		cropPicker.removeAllItems();
		cropPicker.setEnabled(setupChoice instanceof RunType);
		if (setupChoice instanceof RunType)
		{
			cropPicker.addItem(AUTO);
			for (Crop crop : Crop.values())
			{
				if (crop.getRunType() == setupChoice)
				{
					cropPicker.addItem(crop);
				}
			}
			cropPicker.addItem(SEVERAL);
			List<Crop> picks = planner.getCrops((RunType) setupChoice);
			if (picks.size() > 1)
			{
				String names = PlantingPlan.names(picks);
				cropPicker.insertItemAt(names, 1);
				cropPicker.setSelectedItem(names);
			}
			else
			{
				cropPicker.setSelectedItem(picks.isEmpty() ? AUTO : picks.get(0));
			}
		}
		else
		{
			cropPicker.addItem(setupChoice instanceof Template
				? ((Template) setupChoice).isBuiltIn() ? "Chosen for each run" : "Crops saved in the template" : "Chosen by Jane");
		}
		filling = false;
		showTemplateButton();
	}

	/** Lets you tick the only seeds to use for a run. */
	private void chooseSeeds(RunType run)
	{
		List<Crop> picks = planner.getCrops(run);
		JPanel form = new JPanel(new GridLayout(0, 1, 0, 2));
		Map<Crop, JCheckBox> boxes = new LinkedHashMap<>();
		for (Crop crop : Crop.values())
		{
			if (crop.getRunType() == run)
			{
				int owned = last == null ? 0 : last.getHoldings().owned(crop.getPlantItem());
				JCheckBox box = new JCheckBox(label(crop) + ": you have " + owned);
				box.setSelected(picks.contains(crop));
				boxes.put(crop, box);
				form.add(box);
			}
		}
		if (JOptionPane.showConfirmDialog(this, form, "Seeds for " + run.getDisplayName(), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION)
		{
			planner.setCrops(run, boxes.entrySet().stream().filter(e -> e.getValue().isSelected()).map(Map.Entry::getKey).collect(Collectors.toList()));
			onChange.run();
		}
		fillCrops();
	}

	/** Another account logged in: its crop choices may differ. Call on the Swing thread. */
	void profileChanged()
	{
		fillCrops();
	}

	/** Redraws the panel. Call on the Swing thread. */
	void update(PanelState state)
	{
		last = state;
		runsTab.removeAll();
		if (state.isContractUnlocked() && state.getContract().getStage() != ContractTracker.Stage.UNKNOWN)
		{
			runsTab.add(contractBox(state.getContract(), state.isContractSeedsMissing()));
			runsTab.add(gap());
		}
		if (state.getGuide().isActive())
		{
			runsTab.add(guideBox(state));
			runsTab.add(gap());
		}
		else if (!state.getRuns().isEmpty())
		{
			runsTab.add(startButtons(state));
			runsTab.add(gap());
		}
		if (state.getRuns().isEmpty())
		{
			runsTab.add(note("Turn on some runs in the plugin settings."));
		}
		for (RunStatus run : state.getRuns())
		{
			runsTab.add(runBox(run, state.getSeedWarnings().get(run.getType()), state.getGuide().isActive()));
			runsTab.add(gap());
		}
		runsTab.add(note("Click a run to pick its patches. Patches update when you walk past them."));
		redraw(runsTab);

		fillRuns(state);
		showPackButton(state.isPacking());
		protectBox.setSelected(state.isPayToProtect());
		chopBox.setSelected(state.isChopTrees());
		harvestBox.setSelected(state.isHarvestOnly());
		showGuideButton(state.getGuide().isActive());
		drawSetup(state);
		drawBanked(state);
	}

	/** The route: one line for each stop. Click one to go there next. */
	private void drawRoute(RouteGuide guide)
	{
		RouteGuide.Stop current = guide.getCurrent();
		for (RouteGuide.Stop stop : guide.getStops())
		{
			boolean now = stop.equals(current);
			String state = now ? "Now" : guide.isDone(stop) ? "Done" : guide.isSkipped(stop) ? "Skipped" : "";
			JPanel row = line(guide.numberOf(stop) + ". " + RunPlanner.patchName(stop.getPatch()), state,
				now ? PatchStatus.DISEASED.getColor() : guide.isDone(stop) ? PatchStatus.READY.getColor() : ColorScheme.MEDIUM_GRAY_COLOR);
			row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			row.setToolTipText("Click to go here next");
			row.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent e)
				{
					actions.goTo(stop);
				}
			});
			setupList.add(row);
		}
		JButton skip = new JButton("Skip this stop");
		skip.addActionListener(e -> actions.skipStop());
		JPanel buttons = new JPanel(new GridLayout(0, 1));
		buttons.setOpaque(false);
		buttons.add(skip);
		setupList.add(gap());
		setupList.add(buttons);
	}

	private void drawSetup(PanelState state)
	{
		setupList.removeAll();
		if (state.getGuide().isActive())
		{
			// On the road the route matters more than the packing list
			drawRoute(state.getGuide());
			redraw(setupList);
			return;
		}
		RunSetup setup = state.getSetup();
		// The choice may have changed since this was worked out; the next refresh will have it
		if (setup != null && state.getSetupChoice().equals(setupChoice))
		{
			if (setup.getWarning() != null)
			{
				setupList.add(note(setup.getWarning(), PatchStatus.DISEASED.getColor()));
			}
			setupList.add(note(setup.getSummary()));
			setupList.add(gap());
			for (RunSetup.Entry entry : setup.getEntries())
			{
				setupList.add(setupRow(entry));
			}
			if (!state.isBankKnown())
			{
				setupList.add(note("Open your bank once so I know what you own."));
			}
			if (!state.isVaultKnown())
			{
				setupList.add(note("Keep seeds in the Seed Vault? Open it once too."));
			}
			setupList.add(gap());
			setupList.add(kitButtons(state.getKitSize()));
		}
		redraw(setupList);
	}

	private JPanel kitButtons(int kitSize)
	{
		JButton save = new JButton(kitSize == 0 ? "Save my kit" : "Update my kit");
		save.setToolTipText("Add what you're wearing and carrying to every setup. Seeds, tools and teleports are left out.");
		save.addActionListener(e -> actions.saveKit());
		JPanel buttons = new JPanel(new GridLayout(0, 1, 0, 4));
		buttons.setOpaque(false);
		buttons.add(save);
		if (kitSize > 0)
		{
			JButton forget = new JButton("Forget my kit (" + count(kitSize, "item", "items") + ")");
			forget.addActionListener(e -> actions.forgetKit());
			buttons.add(forget);
		}
		return buttons;
	}

	private JPanel setupRow(RunSetup.Entry entry)
	{
		JPanel row = box();
		row.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
		JLabel icon = new JLabel();
		itemManager.getImage(entry.getItemIds()[0]).addTo(icon);
		row.add(icon, BorderLayout.WEST);

		boolean ready = entry.getMissing() == 0;
		boolean stored = !ready && entry.getOwned() >= entry.getNeeded();
		JLabel name = new JLabel("<html>" + entry.getName() + "</html>");
		name.setFont(FontManager.getRunescapeSmallFont());
		String where = ready ? entry.getCarried() >= entry.getNeeded() ? null : Holdings.Place.LEPRECHAUN.getLabel() : entry.getWhere();
		String below = Stream.of(entry.getNote(), where).filter(Objects::nonNull).collect(Collectors.joining(". "));
		JPanel text = new JPanel(new BorderLayout());
		text.setOpaque(false);
		text.add(name, BorderLayout.NORTH);
		if (!below.isEmpty())
		{
			JLabel detail = new JLabel("<html><body style='width: 92px'>" + below + "</body></html>");
			detail.setFont(FontManager.getRunescapeSmallFont());
			detail.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			text.add(detail, BorderLayout.CENTER);
		}
		row.add(text, BorderLayout.CENTER);

		JLabel have = new JLabel(ready ? "Ready" : amount(entry.getCarried()) + "/" + amount(entry.getNeeded()));
		have.setFont(FontManager.getRunescapeSmallFont());
		have.setForeground(ready ? PatchStatus.READY.getColor() : stored ? PatchStatus.DISEASED.getColor()
			: entry.isOptional() ? ColorScheme.LIGHT_GRAY_COLOR : PatchStatus.DEAD.getColor());
		row.add(have, BorderLayout.EAST);

		if (entry.getTravelTo() != null)
		{
			row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			row.setToolTipText("Click to choose how you get to " + entry.getTravelTo().getRegion().getName());
			row.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mousePressed(MouseEvent e)
				{
					travelMenu(entry.getTravelTo()).show(row, e.getX(), e.getY());
				}
			});
		}
		return row;
	}

	private JPopupMenu travelMenu(FarmingPatch patch)
	{
		JPopupMenu menu = new JPopupMenu();
		menu.add(travelItem("Best one I own", patch, null));
		for (Travel travel : Travel.options(patch))
		{
			menu.add(travelItem(travel.getName(), patch, travel.name()));
		}
		menu.add(travelItem("Don't list one for " + patch.getRegion().getName(), patch, Travel.NOT_LISTED));
		return menu;
	}

	private JMenuItem travelItem(String text, FarmingPatch patch, String choice)
	{
		JMenuItem item = new JMenuItem(text);
		item.addActionListener(e ->
		{
			planner.setTravel(patch, choice);
			onChange.run();
		});
		return item;
	}

	private void drawBanked(PanelState state)
	{
		bankedTab.removeAll();
		BankedXp banked = state.getBanked();
		if (!state.isBankKnown())
		{
			bankedTab.add(note("Open your bank once (and your seed vault, if you use it) to count your seeds."));
		}
		else if (banked.getRows().isEmpty())
		{
			bankedTab.add(note("No seeds or saplings found."));
		}
		else
		{
			JPanel total = box();
			JPanel text = new JPanel(new GridLayout(2, 1));
			text.setOpaque(false);
			JLabel xp = new JLabel("At least " + xp(banked.getTotalXp()) + " XP");
			xp.setFont(FontManager.getRunescapeBoldFont());
			JLabel level = new JLabel("Farming " + banked.getLevel() + " to " + banked.getProjectedLevel());
			level.setFont(FontManager.getRunescapeSmallFont());
			level.setForeground(PatchStatus.READY.getColor());
			text.add(xp);
			text.add(level);
			total.add(text, BorderLayout.CENTER);
			bankedTab.add(total);
			bankedTab.add(gap());
			banked.getRuns().forEach((type, n) -> bankedTab.add(line(type.getDisplayName(), count(n, "run", "runs"), ColorScheme.LIGHT_GRAY_COLOR)));
			bankedTab.add(gap());
			for (BankedXp.Row row : banked.getRows())
			{
				bankedTab.add(bankedRow(row));
			}
			bankedTab.add(note("Counts the smallest harvest, so you'll usually get more. Assumes every plant survives."));
		}
		redraw(bankedTab);
	}

	private JPanel bankedRow(BankedXp.Row row)
	{
		Crop crop = row.getCrop();
		JPanel panel = line(crop.getDisplayName() + " x" + row.getPatches(),
			row.isLocked() ? "Needs " + crop.getLevel() : xp(row.getXp()),
			row.isLocked() ? ColorScheme.MEDIUM_GRAY_COLOR : Color.WHITE);
		JLabel icon = new JLabel();
		itemManager.getImage(crop.getPlantItem()).addTo(icon);
		panel.add(icon, BorderLayout.WEST);
		panel.setToolTipText(count(row.getPatches(), "patch", "patches") + " worth of seeds");
		return panel;
	}

	private static JPanel line(String left, String right, Color color)
	{
		JPanel row = box();
		row.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
		JLabel name = new JLabel(left);
		name.setFont(FontManager.getRunescapeSmallFont());
		JLabel value = new JLabel(right);
		value.setFont(FontManager.getRunescapeSmallFont());
		value.setForeground(color);
		row.add(name, BorderLayout.CENTER);
		row.add(value, BorderLayout.EAST);
		return row;
	}

	/** Short numbers, so they fit the sidebar: 2500 is "2.5k". */
	static String amount(int n)
	{
		return n < 1000 ? String.valueOf(n) : n % 1000 < 100 ? n / 1000 + "k" : n / 1000 + "." + n % 1000 / 100 + "k";
	}

	static String xp(double xp)
	{
		return NumberFormat.getIntegerInstance(Locale.ENGLISH).format((long) xp);
	}

	private static String count(int n, String one, String many)
	{
		return n + " " + (n == 1 ? one : many);
	}

	private static JPanel column()
	{
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setBackground(ColorScheme.DARK_GRAY_COLOR);
		return panel;
	}

	private static JScrollPane scroll(JPanel content)
	{
		JPanel wrap = new FixedWidthPanel();
		wrap.setBackground(ColorScheme.DARK_GRAY_COLOR);
		wrap.setBorder(new EmptyBorder(0, 8, 8, 8));
		wrap.add(content, BorderLayout.NORTH);
		JScrollPane pane = new JScrollPane(wrap, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		pane.setBorder(null);
		pane.getVerticalScrollBar().setUnitIncrement(16);
		return pane;
	}

	private static void redraw(JPanel panel)
	{
		panel.revalidate();
		panel.repaint();
	}

	private JPanel contractBox(ContractTracker.Contract contract, boolean seedsMissing)
	{
		JPanel box = box();
		JLabel name = new JLabel("Farming contract");
		name.setFont(FontManager.getRunescapeSmallFont());
		JLabel state = new JLabel("<html><body style='width: 118px'>" + (seedsMissing
			? "No " + contract.getProduce().getName() + " seeds. Ask Jane for an easier one." : contractText(contract)) + "</body></html>");
		state.setFont(FontManager.getRunescapeSmallFont());
		state.setForeground(contract.getStage() == ContractTracker.Stage.HARVEST || contract.getStage() == ContractTracker.Stage.HAND_IN
			? PatchStatus.READY.getColor() : ColorScheme.LIGHT_GRAY_COLOR);
		if (contract.getProduce() != null)
		{
			JLabel icon = new JLabel();
			itemManager.getImage(contract.getProduce().getItemID()).addTo(icon);
			box.add(icon, BorderLayout.WEST);
		}
		JPanel text = new JPanel(new BorderLayout());
		text.setOpaque(false);
		text.add(name, BorderLayout.NORTH);
		text.add(state, BorderLayout.CENTER);
		box.add(text, BorderLayout.CENTER);
		if (contract.needsPlanting())
		{
			JButton get = new JButton("Get seeds and gear");
			get.setToolTipText("Open a packing list for just this contract");
			get.addActionListener(e -> openContractSetup());
			box.add(get, BorderLayout.SOUTH);
		}
		return box;
	}

	static String contractText(ContractTracker.Contract contract)
	{
		String crop = contract.getProduce() == null ? "" : contract.getProduce().getName();
		switch (contract.getStage())
		{
			case NONE:
				return "None: see Guildmaster Jane";
			case PLANT:
				return "Plant " + crop + " in the guild";
			case REPLANT:
				return "Clear the old " + crop + " and replant: it was checked before the contract";
			case GROWING:
				return crop + " planted. Nothing to do until it's ready: " + when(contract.getReadyAt());
			case HARVEST:
				return contract.getProduce().getPatchImplementation().isHealthCheckRequired()
					? "Go to the guild and check the " + crop + "'s health" : "Go to the guild and harvest the " + crop;
			case HAND_IN:
				return "Done: hand it in to Jane";
			default:
				return "Log in to check";
		}
	}

	/** One button for each common trip. The ones with nothing to do yet say when. */
	private JPanel startButtons(PanelState state)
	{
		JPanel buttons = new JPanel(new GridLayout(0, 1, 0, 4));
		buttons.setOpaque(false);
		int trees = 0;
		int treeRuns = 0;
		int due = 0;
		for (RunStatus run : state.getRuns())
		{
			RunType type = run.getType();
			if (type == RunType.COMPOST)
			{
				continue;
			}
			String seedWarning = state.getSeedWarnings().get(type);
			due += seedWarning != null && seedWarning.startsWith("Out of") ? 0 : run.getDue();
			if (type == RunType.HERB || type == RunType.TREE || type == RunType.FRUIT_TREE)
			{
				buttons.add(startButton("Start " + type.getDisplayName().toLowerCase(Locale.ENGLISH), run.getDue(), type));
				trees += type == RunType.HERB ? 0 : run.getDue();
				treeRuns += type == RunType.HERB ? 0 : 1;
			}
		}
		if (treeRuns == 2)
		{
			buttons.add(startButton("Start trees + fruit trees", trees, Template.TREES_AND_FRUIT));
		}
		buttons.add(startButton("Start everything ready", due, Template.EVERYTHING));
		return buttons;
	}

	private JButton startButton(String text, int due, Object trip)
	{
		JButton button = new JButton(text + " (" + due + ")");
		button.setEnabled(due > 0);
		button.setToolTipText(due > 0 ? count(due, "patch", "patches") + " to do. Packs what you need, then guides you from patch to patch." : "Nothing to do here yet");
		button.addActionListener(e -> actions.startTrip(trip));
		return button;
	}

	/** The current step, at the top of the Runs tab. */
	private JPanel guideBox(PanelState state)
	{
		RouteGuide guide = state.getGuide();
		RouteGuide.Stop stop = guide.getCurrent();
		JPanel box = new JPanel(new BorderLayout(0, 4));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		box.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(PatchStatus.READY.getColor()), new EmptyBorder(6, 6, 6, 6)));
		if (stop != null)
		{
			RouteGuide.Stop next = guide.next();
			box.add(note("<b>" + guide.numberOf(stop) + " of " + guide.getStops().size() + ": " + RunPlanner.patchName(stop.getPatch()) + "</b><br>"
				+ state.getGuideText() + (next == null ? "" : "<br>Then: " + RunPlanner.patchName(next.getPatch())), Color.WHITE), BorderLayout.CENTER);
		}
		JPanel buttons = new JPanel(new GridLayout(1, 2, 4, 0));
		buttons.setOpaque(false);
		JButton skip = new JButton("Skip");
		skip.setToolTipText("Leave this patch out and go to the next one");
		skip.addActionListener(e -> actions.skipStop());
		JButton stopGuide = new JButton("Stop");
		stopGuide.setToolTipText("Stop the guide");
		stopGuide.addActionListener(e -> actions.toggleGuide());
		buttons.add(skip);
		buttons.add(stopGuide);
		box.add(buttons, BorderLayout.SOUTH);
		return box;
	}

	private JPanel runBox(RunStatus run, @Nullable String seedWarning, boolean guiding)
	{
		RunType type = run.getType();
		JPanel outer = new JPanel(new BorderLayout());
		outer.setBackground(ColorScheme.DARKER_GRAY_COLOR);

		JPanel header = box();
		JLabel icon = new JLabel();
		itemManager.getImage(type.getItemId()).addTo(icon);
		JPanel left = new JPanel(new BorderLayout(4, 0));
		left.setOpaque(false);
		left.add(new JLabel(new ArrowIcon(expanded.contains(type))), BorderLayout.WEST);
		left.add(icon, BorderLayout.CENTER);
		header.add(left, BorderLayout.WEST);

		JLabel name = new JLabel(type.getDisplayName());
		name.setFont(FontManager.getRunescapeSmallFont());
		JLabel state = new JLabel(narrow(runText(run)));
		state.setFont(FontManager.getRunescapeSmallFont());
		state.setForeground(run.getState() == RunState.READY ? PatchStatus.READY.getColor() : ColorScheme.LIGHT_GRAY_COLOR);
		JPanel text = new JPanel();
		text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
		text.setOpaque(false);
		text.add(name);
		text.add(state);
		if (seedWarning != null)
		{
			JLabel seeds = new JLabel(narrow(seedWarning));
			seeds.setFont(FontManager.getRunescapeSmallFont());
			seeds.setForeground(PatchStatus.DISEASED.getColor());
			text.add(seeds);
		}
		header.add(text, BorderLayout.CENTER);

		JCheckBox alert = new JCheckBox("Alert");
		alert.setFont(FontManager.getRunescapeSmallFont());
		alert.setOpaque(false);
		alert.setToolTipText("Notify me when this run is ready");
		alert.setSelected(planner.isAlertOn(type));
		alert.addActionListener(e -> planner.setAlertOn(type, alert.isSelected()));
		header.add(alert, BorderLayout.EAST);

		header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		header.setToolTipText("Click to show or hide the patches");
		header.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				if (!expanded.remove(type))
				{
					expanded.add(type);
				}
				onChange.run();
			}
		});
		JPanel top = new JPanel(new BorderLayout());
		top.setOpaque(false);
		top.add(header, BorderLayout.CENTER);
		if (run.getDue() > 0 && run.getState() != RunState.NO_DATA && !guiding && type != RunType.COMPOST
			&& type != RunType.HERB && type != RunType.TREE && type != RunType.FRUIT_TREE && (seedWarning == null || !seedWarning.startsWith("Out of")))
		{
			JButton start = new JButton("Start this run");
			start.setToolTipText("Pack what you need, then follow the guide from patch to patch");
			start.addActionListener(e -> actions.startTrip(type));
			JPanel button = new JPanel(new BorderLayout());
			button.setOpaque(false);
			button.setBorder(new EmptyBorder(0, 6, 6, 6));
			button.add(start, BorderLayout.CENTER);
			top.add(button, BorderLayout.SOUTH);
		}
		outer.add(top, BorderLayout.NORTH);

		if (expanded.contains(type))
		{
			JPanel list = new JPanel();
			list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
			list.setBackground(ColorScheme.DARKER_GRAY_COLOR);
			list.setBorder(new EmptyBorder(0, 6, 6, 6));
			for (PatchView patch : run.getPatches())
			{
				list.add(patchRow(patch, (p, skip) ->
				{
					planner.setSkipped(p.getPatch(), skip);
					onChange.run();
				}));
			}
			outer.add(list, BorderLayout.CENTER);
		}
		return outer;
	}

	private JPanel patchRow(PatchView patch, BiConsumer<PatchView, Boolean> onSkip)
	{
		JPanel row = new JPanel(new BorderLayout());
		row.setOpaque(false);
		JCheckBox include = new JCheckBox(patch.getName());
		include.setFont(FontManager.getRunescapeSmallFont());
		include.setOpaque(false);
		include.setSelected(patch.isWatched());
		include.setEnabled(patch.getLockedBy() == null);
		include.setToolTipText("Untick to skip this patch on your runs");
		include.addActionListener(e -> onSkip.accept(patch, !include.isSelected()));
		row.add(include, BorderLayout.CENTER);

		JLabel status = new JLabel(patch.getLockedBy() == null ? patchText(patch) : "Locked");
		status.setFont(FontManager.getRunescapeSmallFont());
		status.setForeground(patch.isWatched() ? patch.getStatus().getColor() : ColorScheme.MEDIUM_GRAY_COLOR);
		if (patch.getLockedBy() != null)
		{
			status.setToolTipText("Needs " + patch.getLockedBy());
		}
		else if (patch.getProduce() != null)
		{
			status.setToolTipText(patch.getStatus() == PatchStatus.GROWING
				? patch.getProduce() + ": " + when(patch.getReadyAt()) : patch.getProduce());
		}
		row.add(status, BorderLayout.EAST);
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
		return row;
	}

	static String runText(RunStatus run)
	{
		if (run.getWatched() == 0)
		{
			return "None ticked or unlocked";
		}
		String extra = run.getProblems() > 0 ? " (" + run.getProblems() + " need care)" : "";
		switch (run.getState())
		{
			case NO_DATA:
				return "Walk past a patch to start";
			case NOTHING_PLANTED:
				return "Nothing planted";
			case READY:
				return "Ready: " + run.getFinished() + "/" + run.getWatched() + extra;
			case GROWING:
			default:
				return when(run.getReadyAt()) + extra;
		}
	}

	static String patchText(PatchView patch)
	{
		if (patch.getStatus() == PatchStatus.GROWING)
		{
			return timeLeft(patch.getReadyAt());
		}
		return patch.getStatus().getLabel();
	}

	static String when(long epochSeconds)
	{
		String left = timeLeft(epochSeconds);
		if ("Ready".equals(left))
		{
			return left;
		}
		ZonedDateTime at = Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault());
		boolean today = at.toLocalDate().equals(LocalDate.now(ZoneId.systemDefault()));
		return left + " (" + (today ? TODAY : LATER).format(at) + ")";
	}

	static String timeLeft(long epochSeconds)
	{
		long seconds = epochSeconds - Instant.now().getEpochSecond();
		if (seconds <= 0)
		{
			return "Ready";
		}
		long minutes = (seconds + 59) / 60;
		if (minutes >= 24 * 60)
		{
			return (minutes / (24 * 60)) + "d " + (minutes / 60 % 24) + "h";
		}
		return minutes >= 60 ? (minutes / 60) + "h " + (minutes % 60) + "m" : minutes + "m";
	}

	private static JPanel box()
	{
		JPanel box = new JPanel(new BorderLayout(6, 0));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		box.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		return box;
	}

	private static JPanel gap()
	{
		JPanel gap = new JPanel();
		gap.setOpaque(false);
		gap.setPreferredSize(new Dimension(0, 6));
		gap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
		return gap;
	}

	private static JPanel note(String text)
	{
		return note(text, ColorScheme.LIGHT_GRAY_COLOR);
	}

	private static JPanel note(String text, Color color)
	{
		JLabel label = new JLabel("<html><body style='width: 155px'>" + text + "</body></html>");
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		JPanel note = new JPanel(new BorderLayout());
		note.setOpaque(false);
		note.setBorder(new EmptyBorder(4, 2, 0, 2));
		note.add(label, BorderLayout.CENTER);
		return note;
	}

	/** Always as wide as the sidebar, so long names wrap instead of being cut off. */
	private static class FixedWidthPanel extends JPanel implements Scrollable
	{
		FixedWidthPanel()
		{
			super(new BorderLayout());
		}

		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction)
		{
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction)
		{
			return visible.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}
}
