package com.farmhand;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.farmhand.farming.CropState;
import com.farmhand.farming.FarmingPatch;
import com.farmhand.farming.FarmingWorld;
import com.farmhand.farming.PatchImplementation;
import com.farmhand.farming.PatchPrediction;
import com.farmhand.farming.PatchState;
import com.farmhand.farming.Produce;
import com.google.gson.Gson;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;

public class PlanningTest
{
	private static final RunSetup.Options ALL = options().build();
	private static final Holdings NOTHING = new Holdings();

	private static RunSetup.Options.OptionsBuilder options()
	{
		return RunSetup.Options.builder().compost(CompostChoice.ULTRACOMPOST).payForProtection(true).payToClear(true).bringTools(true)
			.needsRake(true).needsDibber(true).travel(true);
	}

	private static Holdings in(Holdings.Place place, int... idsAndCounts)
	{
		Map<Integer, Integer> counts = new HashMap<>();
		for (int i = 0; i < idsAndCounts.length; i += 2)
		{
			counts.put(idsAndCounts[i], idsAndCounts[i + 1]);
		}
		return new Holdings().put(place, counts);
	}

	private static FarmingPatch patch(PatchImplementation type, int region)
	{
		return patches(type).stream().filter(p -> p.getRegion().getRegionID() == region).findFirst().orElseThrow(AssertionError::new);
	}

	private static List<FarmingPatch> patches(PatchImplementation type)
	{
		return new FarmingWorld().getTabs().values().stream().flatMap(s -> s.stream())
			.filter(p -> p.getImplementation() == type).collect(Collectors.toList());
	}

	private static RunSetup.Entry entry(RunSetup setup, int itemId)
	{
		return setup.getEntries().stream().filter(e -> e.getItemIds()[0] == itemId).findFirst().orElse(null);
	}

	@Test
	public void everyCropBelongsToARunAndGivesXp()
	{
		for (Crop crop : Crop.values())
		{
			assertNotNull(crop.name(), crop.getRunType());
			assertTrue(crop.name(), crop.minXpPerPatch(CompostChoice.NONE) > 0);
			assertTrue(crop.name(), crop.getLevel() >= 1 && crop.getLevel() <= 99);
			assertEquals(crop.name(), 0, crop.getPayment().length % 2);
			for (int i = 0; i < crop.getPayment().length; i += 2)
			{
				assertFalse(crop.name(), Crop.paymentName(crop.getPayment()[i]).equals("Protection payment"));
			}
		}
	}

	@Test
	public void everyRunExceptCompostHasACropAndAPatch()
	{
		for (RunType type : RunType.values())
		{
			boolean crop = Arrays.stream(Crop.values()).anyMatch(c -> c.getRunType() == type);
			assertEquals(type.name(), type != RunType.COMPOST, crop);
			assertFalse(type.name(), type.getImplementations().stream().allMatch(i -> patches(i).isEmpty()));
		}
	}

	@Test
	public void compostRaisesTheSmallestHerbHarvest()
	{
		// Ranarr: 26.5 to plant, 30.5 a herb, three herbs at least and three more with ultracompost
		assertEquals(26.5 + 3 * 30.5, Crop.RANARR.minXpPerPatch(CompostChoice.NONE), 0.001);
		assertEquals(26.5 + 6 * 30.5, Crop.RANARR.minXpPerPatch(CompostChoice.ULTRACOMPOST), 0.001);
		// Trees don't give more for compost
		assertEquals(Crop.YEW.minXpPerPatch(CompostChoice.NONE), Crop.YEW.minXpPerPatch(CompostChoice.ULTRACOMPOST), 0.001);
	}

	@Test
	public void bankedXpCountsSeedsSaplingsAndSeedlings()
	{
		Map<Integer, Integer> stock = new HashMap<>();
		stock.put(ItemID.MAGIC_TREE_SEED, 2);
		stock.put(ItemID.PLANTPOT_MAGIC_TREE_SAPLING, 3);
		stock.put(ItemID.WATERMELON_SEED, 7); // two patches, one seed left over
		BankedXp banked = BankedXp.of(Experience.getXpForLevel(80), new Holdings().put(Holdings.Place.SEED_VAULT, stock), CompostChoice.NONE, Collections.singletonMap(RunType.TREE, 2));
		assertEquals(5 * (145.5 + 13768.3) + 2 * (48.5 + 3 * 54.5), banked.getTotalXp(), 0.01);
		assertEquals("5 trees at 2 a run", Integer.valueOf(3), banked.getRuns().get(RunType.TREE));
		assertNull("no allotments ticked", banked.getRuns().get(RunType.ALLOTMENT));
	}

	@Test
	public void bankedXpUnlocksCropsOnTheWay()
	{
		Map<Integer, Integer> stock = new HashMap<>();
		stock.put(ItemID.PLANTPOT_WILLOW_SAPLING, 100);
		stock.put(ItemID.PLANTPOT_MAPLE_SAPLING, 1);
		stock.put(ItemID.PLANTPOT_REDWOOD_TREE_SAPLING, 1);
		BankedXp banked = BankedXp.of(Experience.getXpForLevel(30), new Holdings().put(Holdings.Place.BANK, stock), CompostChoice.NONE, Collections.emptyMap());
		assertTrue(banked.getProjectedLevel() >= 45);
		for (BankedXp.Row row : banked.getRows())
		{
			assertEquals(row.getCrop().name(), row.getCrop() == Crop.REDWOOD, row.isLocked());
		}
	}

	@Test
	public void treeSetupPacksSaplingsPaymentsAndTeleports()
	{
		List<FarmingPatch> trees = patches(PatchImplementation.TREE);
		Holdings carried = in(Holdings.Place.CARRIED, ItemID.PLANTPOT_YEW_SAPLING, 2);
		RunSetup setup = RunSetup.of(RunType.TREE, trees, trees.size(), PlantingPlan.single(Crop.YEW, trees.size()), ALL, carried);
		assertEquals(trees.size(), entry(setup, ItemID.PLANTPOT_YEW_SAPLING).getNeeded());
		assertEquals(trees.size() - 2, entry(setup, ItemID.PLANTPOT_YEW_SAPLING).getMissing());
		assertEquals("ten cactus spines for each gardener", 10 * trees.size(), entry(setup, ItemID.CACTUS_SPINE).getNeeded());
		assertEquals(trees.size(), entry(setup, ItemID.BUCKET_ULTRACOMPOST).getNeeded());
		assertNotNull(entry(setup, ItemID.POH_TABLET_VARROCKTELEPORT));
		assertNull("saplings don't need a dibber", entry(setup, ItemID.DIBBER));
	}

	@Test
	public void allotmentSetupNeedsThreeSeedsAPatch()
	{
		List<FarmingPatch> two = patches(PatchImplementation.ALLOTMENT).subList(0, 2);
		RunSetup setup = RunSetup.of(RunType.ALLOTMENT, two, two.size(), PlantingPlan.single(Crop.SNAPE_GRASS, two.size()), ALL, NOTHING);
		assertEquals(6, entry(setup, ItemID.SNAPE_GRASS_SEED).getNeeded());
		assertNotNull(entry(setup, ItemID.DIBBER));
	}

	private static Map<Crop, Integer> plan(RunType type, List<Crop> picks, int level, int patches, Holdings holdings)
	{
		return PlantingPlan.of(type, picks, level, patches, holdings).getCrops();
	}

	@Test
	public void automaticCropsUseWhatYouOwn()
	{
		List<Crop> any = Collections.emptyList();
		assertEquals("nothing owned: show the best to aim for", Collections.singletonMap(Crop.TORSTOL, 9), plan(RunType.HERB, any, 99, 9, NOTHING));
		assertEquals(Collections.singletonMap(Crop.RANARR, 9), plan(RunType.HERB, any, 37, 9, NOTHING));
		Holdings enough = in(Holdings.Place.BANK, ItemID.RANARR_SEED, 50, ItemID.TORSTOL_SEED, 1);
		assertEquals("one crop for the whole run beats a mix", Collections.singletonMap(Crop.RANARR, 9), plan(RunType.HERB, any, 99, 9, enough));
		assertNull("too low for any hardwood", PlantingPlan.of(RunType.HARDWOOD, any, 20, 3, NOTHING));
		Map<Crop, Integer> mixed = new HashMap<>();
		mixed.put(Crop.PALM, 4);
		mixed.put(Crop.PAPAYA, 2);
		assertEquals(mixed, plan(RunType.FRUIT_TREE, any, 78, 6, in(Holdings.Place.SEED_VAULT, ItemID.PLANTPOT_PALM_SAPLING, 4, ItemID.PLANTPOT_PAPAYA_SAPLING, 4)));
	}

	@Test
	public void chosenSeedsAreTheOnlyOnesUsed()
	{
		List<Crop> picks = Arrays.asList(Crop.RANARR, Crop.TOADFLAX, Crop.SNAPDRAGON);
		Holdings stock = in(Holdings.Place.BANK, ItemID.TOADFLAX_SEED, 3, ItemID.RANARR_SEED, 1, ItemID.LANTADYME_SEED, 25);
		PlantingPlan plan = PlantingPlan.of(RunType.HERB, picks, 78, 9, stock);
		Map<Crop, Integer> expected = new HashMap<>();
		expected.put(Crop.TOADFLAX, 3);
		expected.put(Crop.RANARR, 1);
		assertEquals(expected, plan.getCrops());
		assertEquals(5, plan.getUncovered());
		assertEquals(4, PlantingPlan.coverage(RunType.HERB, picks, 78, 9, stock));
		assertEquals("Only 4 of 9 seeds", PlantingPlan.warning(RunType.HERB, 4, 9));
		assertEquals("Out of seeds", PlantingPlan.warning(RunType.HERB, 0, 9));
		assertEquals("Out of saplings", PlantingPlan.warning(RunType.TREE, 0, 9));
		assertNull(PlantingPlan.warning(RunType.HERB, 9, 9));
		assertEquals("the lantadyme don't count", 0, PlantingPlan.coverage(RunType.HERB, picks, 78, 9, in(Holdings.Place.BANK, ItemID.LANTADYME_SEED, 25)));
	}

	@Test
	public void shortRunsGoWhereTheWalkIsShortest()
	{
		Holdings teleports = in(Holdings.Place.BANK, ItemID.WEISS_TELEPORT_BASALT, 69, ItemID.ARDY_CAPE_HARD, 1, ItemID.JEWL_NECKLACE_OF_SKILLS_6, 20,
			ItemID.XERIC_TALISMAN, 1, ItemID.ECTOPHIAL, 1, ItemID.SKILLCAPE_QP, 1);
		List<Integer> regions = Travel.quickest(patches(PatchImplementation.HERB), 4, Collections.emptyMap(), teleports).stream()
			.map(p -> p.getRegion().getRegionID()).collect(Collectors.toList());
		assertEquals("Weiss, Ardougne, Farming Guild, Hosidius", Arrays.asList(11325, 10548, 4922, 6967), regions);
		List<FarmingPatch> all = Travel.quickest(patches(PatchImplementation.HERB), 99, Collections.emptyMap(), teleports);
		assertEquals(patches(PatchImplementation.HERB).size(), all.size());
	}

	@Test
	public void saplingWarningsKnowAboutSeedsToPot()
	{
		Holdings seeds = in(Holdings.Place.SEED_VAULT, ItemID.MAGIC_TREE_SEED, 8);
		List<Crop> any = Collections.emptyList();
		assertNotNull(PlantingPlan.potTip(RunType.TREE, any, 78, PlantingPlan.of(RunType.TREE, any, 78, 6, seeds), seeds));
		List<Crop> yew = Collections.singletonList(Crop.YEW);
		assertNull("only the crops you chose", PlantingPlan.potTip(RunType.TREE, yew, 78, PlantingPlan.of(RunType.TREE, yew, 78, 6, seeds), seeds));
		assertNull("not high enough yet", PlantingPlan.potTip(RunType.TREE, any, 70, PlantingPlan.of(RunType.TREE, any, 70, 6, seeds), seeds));
	}

	@Test
	public void paidTreesDontWaitForCompost()
	{
		FarmingPatch fruit = patches(PatchImplementation.FRUIT_TREE).get(0);
		// Not enough payment for every patch, so compost was planned instead
		RouteGuide.Stop compostInstead = new RouteGuide.Stop(fruit, null, new PatchJob("Palm", true, null, true), false);
		assertTrue("paid the gardener instead of composting", RouteGuide.settled(compostInstead, false, true));
		assertTrue("composted", RouteGuide.settled(compostInstead, true, false));
		assertFalse("neither yet", RouteGuide.settled(compostInstead, false, false));
		assertEquals("Planted. Now add compost, or pay the gardener to protect it",
			RouteGuide.task(compostInstead, null, PatchStatus.GROWING, false, false, false, 0));

		RouteGuide.Stop pay = new RouteGuide.Stop(fruit, null, new PatchJob("Palm", false, "15 Papaya fruit", true), false);
		assertTrue(RouteGuide.settled(pay, false, true));
		assertTrue("couldn't pay, composted instead", RouteGuide.settled(pay, true, false));
		assertFalse(RouteGuide.settled(pay, false, false));

		RouteGuide guide = new RouteGuide();
		guide.start(Collections.singletonList(compostInstead));
		guide.update(p -> PatchStatus.GROWING, p -> false, p -> true);
		assertFalse("moved on once paid", guide.isActive());

		// Herbs still want their compost: it's what makes the harvest bigger
		FarmingPatch herb = patches(PatchImplementation.HERB).get(0);
		RouteGuide.Stop herbs = new RouteGuide.Stop(herb, null, new PatchJob("Ranarr", true, null, false), false);
		assertFalse(RouteGuide.settled(herbs, false, true));
		assertTrue(RouteGuide.settled(herbs, true, false));
	}

	@Test
	public void magicSaplingsGoInBeforeYew()
	{
		List<Crop> any = Collections.emptyList();
		Holdings carried = in(Holdings.Place.CARRIED, ItemID.PLANTPOT_MAGIC_TREE_SAPLING, 4, ItemID.PLANTPOT_YEW_SAPLING, 3)
			.put(Holdings.Place.SEED_VAULT, Collections.singletonMap(ItemID.PLANTPOT_YEW_SAPLING, 2));
		Map<Crop, Integer> expected = new HashMap<>();
		expected.put(Crop.MAGIC, 4);
		expected.put(Crop.YEW, 3);
		assertEquals(expected, plan(RunType.TREE, any, 78, 7, carried));

		// The gardener wants payment for what's growing, whatever the plan said
		FarmingPatch varrock = patch(PatchImplementation.TREE, 12854);
		RouteGuide.Stop stop = new RouteGuide.Stop(varrock, null, new PatchJob("Magic or Yew", false, "10 Cactus spine", true), false);
		PatchPrediction magic = new PatchPrediction(Produce.MAGIC, CropState.GROWING, 0, 0, 13);
		assertEquals("Planted. Now pay the gardener 25 Coconut to protect it, or add compost",
			RouteGuide.task(stop, magic, PatchStatus.GROWING, false, false, false, 0));
		assertEquals("Growing", RouteGuide.task(stop, magic, PatchStatus.GROWING, false, true, false, 0));
	}

	@Test
	public void palmSeedsBeatPineappleSaplings()
	{
		Holdings stock = new Holdings()
			.put(Holdings.Place.SEED_VAULT, Collections.singletonMap(ItemID.PALM_TREE_SEED, 5))
			.put(Holdings.Place.BANK, map(ItemID.PLANTPOT_PALM_SAPLING, 1, ItemID.PLANTPOT_PINEAPPLE_SAPLING, 10));
		List<Crop> any = Collections.emptyList();
		PlantingPlan plan = PlantingPlan.of(RunType.FRUIT_TREE, any, 78, 6, stock);
		assertEquals("best sapling first", Integer.valueOf(1), plan.getCrops().get(Crop.PALM));
		String tip = PlantingPlan.potTip(RunType.FRUIT_TREE, any, 78, plan, stock);
		assertNotNull(tip);
		assertTrue(tip, tip.startsWith("Pot your palm seeds first"));
		assertTrue(tip, tip.endsWith("That's palm in all 6 patches instead of pineapple."));
		assertEquals(Integer.valueOf(5), plan.getCrops().get(Crop.PINEAPPLE));

		Holdings plenty = new Holdings().put(Holdings.Place.BANK, map(ItemID.PLANTPOT_PALM_SAPLING, 6, ItemID.PALM_TREE_SEED, 5));
		assertNull("enough palm saplings already", PlantingPlan.potTip(RunType.FRUIT_TREE, any, 78, PlantingPlan.of(RunType.FRUIT_TREE, any, 78, 6, plenty), plenty));

		Holdings onlySeeds = in(Holdings.Place.SEED_VAULT, ItemID.PALM_TREE_SEED, 2);
		String fill = PlantingPlan.potTip(RunType.FRUIT_TREE, any, 78, PlantingPlan.of(RunType.FRUIT_TREE, any, 78, 6, onlySeeds), onlySeeds);
		assertTrue(fill, fill.endsWith("That's palm in 2 of the 6 patches."));
	}

	private static Map<Integer, Integer> map(int... idsAndCounts)
	{
		Map<Integer, Integer> counts = new HashMap<>();
		for (int i = 0; i < idsAndCounts.length; i += 2)
		{
			counts.put(idsAndCounts[i], idsAndCounts[i + 1]);
		}
		return counts;
	}

	@Test
	public void guildPatchesNeedTheirTier()
	{
		for (FarmingPatch patch : new FarmingWorld().getFarmingGuildRegion().getPatches())
		{
			int level = PatchAccess.requiredLevel(patch);
			switch (patch.getImplementation())
			{
				case ALLOTMENT:
				case FLOWER:
				case BUSH:
				case BIG_COMPOST:
					assertEquals(45, level);
					break;
				case HERB:
				case TREE:
					assertEquals(65, level);
					break;
				case FRUIT_TREE:
					assertEquals(85, level);
					break;
				case REDWOOD:
					assertEquals(90, level);
					break;
				default:
			}
		}
	}

	@Test
	public void savedStockSurvivesARoundTrip()
	{
		Map<Integer, Integer> counts = new HashMap<>();
		counts.put(ItemID.RANARR_SEED, 120);
		counts.put(ItemID.SPADE, 1);
		assertEquals(counts, Stock.decode(Stock.encode(counts)));
		assertTrue(Stock.decode("").isEmpty());
		assertTrue(Stock.decode("junk,1:x").isEmpty());
	}

	@Test
	public void everyContractCropCanBePacked()
	{
		for (int varbit = 1; varbit <= 51; varbit++)
		{
			Produce produce = Produce.getByContractVarbitValue(varbit);
			assertNotNull("contract " + varbit, produce);
			assertNotNull(produce.name(), Crop.of(produce));
			assertTrue(produce.name() + " grows in the guild", Arrays.stream(new FarmingWorld().getFarmingGuildRegion().getPatches())
				.anyMatch(p -> p.getImplementation() == produce.getPatchImplementation()));
		}
	}

	@Test
	public void teleportsDefaultToTheOneYouOwn()
	{
		FarmingPatch troll = patch(PatchImplementation.HERB, 11321);
		FarmingPatch civitas = patch(PatchImplementation.HERB, 6192);
		FarmingPatch catherby = patch(PatchImplementation.HERB, 11062);
		assertEquals(Travel.STONY_BASALT, Travel.pick(troll, null, in(Holdings.Place.BANK, ItemID.STRONGHOLD_TELEPORT_BASALT, 7)));
		assertEquals("unlimited beats basalt", Travel.GHOMMALS_HILT,
			Travel.pick(troll, null, in(Holdings.Place.BANK, ItemID.STRONGHOLD_TELEPORT_BASALT, 7, ItemID.CA_OFFHAND_HARD, 1)));
		assertEquals(Travel.QUEST_CAPE, Travel.pick(civitas, null, in(Holdings.Place.CARRIED, ItemID.SKILLCAPE_QP, 1)));
		assertEquals("the amulet is no use without coins", Travel.CATHERBY, Travel.pick(catherby, null, in(Holdings.Place.CARRIED, ItemID.SAILORS_AMULET, 1)));
		assertEquals(Travel.SAILORS_AMULET, Travel.pick(catherby, null, in(Holdings.Place.CARRIED, ItemID.SAILORS_AMULET, 1, ItemID.COINS, 5000)));
		assertEquals("your choice wins", Travel.STONY_BASALT, Travel.pick(troll, "STONY_BASALT", in(Holdings.Place.BANK, ItemID.CA_OFFHAND_HARD, 1)));
		assertNull(Travel.pick(troll, Travel.NOT_LISTED, NOTHING));
	}

	@Test
	public void fairyRingsOnlyNeedAStaffBeforeTheDiary()
	{
		List<FarmingPatch> civitas = Collections.singletonList(patch(PatchImplementation.HERB, 6192));
		Holdings cape = in(Holdings.Place.CARRIED, ItemID.SKILLCAPE_QP, 1);
		assertNotNull(entry(RunSetup.of(RunType.HERB, civitas, civitas.size(), PlantingPlan.single(Crop.IRIT, civitas.size()), options().needsFairyStaff(true).build(), cape), ItemID.DRAMEN_STAFF));
		assertNull(entry(RunSetup.of(RunType.HERB, civitas, civitas.size(), PlantingPlan.single(Crop.IRIT, civitas.size()), ALL, cape), ItemID.DRAMEN_STAFF));
	}

	@Test
	public void toolsAtTheLeprechaunAreReady()
	{
		Holdings stored = in(Holdings.Place.LEPRECHAUN, ItemID.SPADE, 1, ItemID.BOTTOMLESS_COMPOST_BUCKET_FILLED, 1).put(Holdings.Place.BANK,
			Collections.singletonMap(ItemID.RAKE, 12));
		RunSetup setup = RunSetup.of(RunType.HERB, patches(PatchImplementation.HERB), 9, PlantingPlan.single(Crop.IRIT, patches(PatchImplementation.HERB).size()), options().compost(CompostChoice.AUTO).build(), stored);
		assertEquals(0, entry(setup, ItemID.SPADE).getMissing());
		assertEquals(1, entry(setup, ItemID.RAKE).getMissing());
		assertEquals("In your bank", entry(setup, ItemID.RAKE).getWhere());
		assertEquals("best compost owned", 0, entry(setup, ItemID.BOTTOMLESS_COMPOST_BUCKET_FILLED).getMissing());
		assertNull(entry(setup, ItemID.BUCKET_ULTRACOMPOST));
	}

	@Test
	public void combinedTripsAddSuppliesButNotTools()
	{
		List<FarmingPatch> trees = patches(PatchImplementation.TREE);
		List<FarmingPatch> fruit = patches(PatchImplementation.FRUIT_TREE);
		RunSetup both = RunSetup.combine(Arrays.asList(RunSetup.of(RunType.TREE, trees, trees.size(), PlantingPlan.single(Crop.MAGIC, trees.size()), ALL, NOTHING),
			RunSetup.of(RunType.FRUIT_TREE, fruit, fruit.size(), PlantingPlan.single(Crop.PALM, fruit.size()), ALL, NOTHING)));
		assertEquals(1, entry(both, ItemID.SPADE).getNeeded());
		assertEquals(trees.size() + fruit.size(), entry(both, ItemID.BUCKET_ULTRACOMPOST).getNeeded());
		assertEquals(25 * trees.size(), entry(both, ItemID.COCONUT).getNeeded());
		assertEquals(15 * fruit.size(), entry(both, ItemID.PAPAYA).getNeeded());
		assertEquals("one necklace for both guild patches", 1, both.getEntries().stream()
			.filter(e -> e.getName().equals("Skills necklace")).mapToInt(RunSetup.Entry::getNeeded).sum());
	}

	@Test
	public void kitIsPackedAndKeepsItsNames()
	{
		List<Kit.KitItem> kit = Kit.decode("13136:1:Desert amulet 4|3691:1:Enchanted lyre(1)|broken|");
		assertEquals(2, kit.size());
		assertEquals("Desert amulet 4", kit.get(0).getName());
		assertEquals("the exact item comes first", 13136, kit.get(0).getItemIds()[0]);
		RunSetup setup = RunSetup.of(RunType.HERB, patches(PatchImplementation.HERB), 9, PlantingPlan.single(Crop.IRIT, patches(PatchImplementation.HERB).size()), options().kit(kit).build(),
			in(Holdings.Place.CARRIED, ItemID.MAGIC_STRUNG_LYRE_5, 1));
		assertEquals("any charge of the lyre counts", 0, entry(setup, 3691).getMissing());
		assertEquals(1, entry(setup, 13136).getMissing());
	}

	@Test
	public void templatesSurviveSaving()
	{
		Gson gson = new Gson();
		Template trees = new Template("Trees + fruit", CompostChoice.AUTO, Arrays.asList(
			new Template.Part(RunType.TREE, Collections.singletonList(Crop.MAGIC), Collections.singleton("12854.4771")),
			new Template.Part(RunType.FRUIT_TREE, Collections.emptyList(), Collections.singleton("11317.4771"))));
		List<Template> read = Templates.decode(gson, gson.toJson(Collections.singletonList(trees)));
		assertEquals(Collections.singletonList(trees), read);
		assertTrue(Templates.decode(gson, "not json").isEmpty());
		assertTrue(Templates.decode(gson, "[{\"name\":\"old\"}]").isEmpty());
		assertTrue(Templates.decode(gson, null).isEmpty());
	}

	@Test
	public void coinsClearOnlyTheTreesStillStanding()
	{
		List<FarmingPatch> trees = patches(PatchImplementation.TREE);
		List<FarmingPatch> fruit = patches(PatchImplementation.FRUIT_TREE);
		RunSetup tree = RunSetup.of(RunType.TREE, trees, 5, PlantingPlan.single(Crop.MAGIC, trees.size()), ALL, NOTHING);
		assertEquals(1000, entry(tree, ItemID.COINS).getNeeded());
		assertNull("nothing to clear", entry(RunSetup.of(RunType.TREE, trees, 0, PlantingPlan.single(Crop.MAGIC, trees.size()), ALL, NOTHING), ItemID.COINS));
		assertNull("herbs aren't cleared by a gardener", entry(RunSetup.of(RunType.BUSH, patches(PatchImplementation.BUSH), 3, PlantingPlan.single(Crop.POISON_IVY, patches(PatchImplementation.BUSH).size()), ALL, NOTHING), ItemID.COINS));
		RunSetup both = RunSetup.combine(Arrays.asList(tree, RunSetup.of(RunType.FRUIT_TREE, fruit, 4, PlantingPlan.single(Crop.PALM, fruit.size()), ALL, NOTHING)));
		assertEquals(1800, entry(both, ItemID.COINS).getNeeded());
		assertEquals("To clear old trees", entry(both, ItemID.COINS).getNote());
	}

	@Test
	public void packingListsOnlyWhatYouCanFetch()
	{
		Holdings h = in(Holdings.Place.SEED_VAULT, ItemID.IRIT_SEED, 25).put(Holdings.Place.CARRIED, Collections.singletonMap(ItemID.IRIT_SEED, 2))
			.put(Holdings.Place.LEPRECHAUN, Collections.singletonMap(ItemID.SPADE, 1));
		List<FarmingPatch> herbs = patches(PatchImplementation.HERB);
		RunSetup setup = RunSetup.of(RunType.HERB, herbs, 0, PlantingPlan.single(Crop.IRIT, herbs.size()), options().compost(CompostChoice.NONE).build(), h);
		assertEquals("the rake isn't owned and the spade is waiting at the patch", 1, setup.toFetch().size());
		assertEquals((herbs.size() - 2) + " Irit seed (seed vault)", setup.toFetch().get(0).describe());
		assertEquals("only three left to take", 3, entry(RunSetup.of(RunType.HERB, herbs, 0, PlantingPlan.single(Crop.IRIT, herbs.size()), ALL,
			in(Holdings.Place.BANK, ItemID.IRIT_SEED, 3)), ItemID.IRIT_SEED).getFetchable());
	}

	@Test
	public void bigNumbersStayShort()
	{
		assertEquals("175", FarmhandPanel.amount(175));
		assertEquals("2k", FarmhandPanel.amount(2000));
		assertEquals("2.5k", FarmhandPanel.amount(2500));
	}

	private static final PatchJob HERB_JOB = new PatchJob("Toadflax", true, null, false);
	private static final Holdings HOST = in(Holdings.Place.CARRIED, ItemID.WEISS_TELEPORT_BASALT, 1, ItemID.ARDY_CAPE_HARD, 1, ItemID.XERIC_TALISMAN, 1,
		ItemID.LUMBRIDGE_RING_ELITE, 1, ItemID.ECTOPHIAL, 1, ItemID.CA_OFFHAND_HARD, 1, ItemID.SAILORS_AMULET, 1, ItemID.COINS, 5000, ItemID.SKILLCAPE_QP, 1);

	private static List<RouteGuide.Stop> route(Set<Integer> here, PatchImplementation... types)
	{
		Map<FarmingPatch, PatchJob> visits = new LinkedHashMap<>();
		for (PatchImplementation type : types)
		{
			patches(type).stream().filter(p -> p.getRegion().getRegionID() != 15148).forEach(p -> visits.put(p, HERB_JOB));
		}
		return RouteGuide.plan(visits, here, Collections.emptyMap(), HOST);
	}

	@Test
	public void routeStartsWhereYouAreThenTakesTheShortestWalks()
	{
		List<Integer> regions = route(Collections.singleton(4922), PatchImplementation.HERB).stream()
			.map(s -> s.getPatch().getRegion().getRegionID()).collect(Collectors.toList());
		assertEquals("guild, Weiss, Ardougne, Hosidius, Falador, Morytania, Troll Stronghold, Catherby, Civitas",
			Arrays.asList(4922, 11325, 10548, 6967, 12083, 14391, 11321, 11062, 6192), regions);
	}

	@Test
	public void patchesInOnePlaceStayTogether()
	{
		List<String> places = route(Collections.emptySet(), PatchImplementation.HERB, PatchImplementation.FLOWER, PatchImplementation.TREE).stream()
			.map(RouteGuide.Stop::getPlace).collect(Collectors.toList());
		Set<String> finished = new HashSet<>();
		for (int i = 0; i < places.size(); i++)
		{
			if (i > 0 && !places.get(i).equals(places.get(i - 1)))
			{
				assertTrue("came back to " + places.get(i), finished.add(places.get(i - 1)));
			}
			assertFalse("came back to " + places.get(i), finished.contains(places.get(i)));
		}
	}

	@Test
	public void guideMovesOnWhenAPatchIsPlanted()
	{
		RouteGuide guide = new RouteGuide();
		List<RouteGuide.Stop> stops = route(Collections.singleton(4922), PatchImplementation.HERB);
		guide.start(stops);
		Map<FarmingPatch, PatchStatus> now = new HashMap<>();
		stops.forEach(s -> now.put(s.getPatch(), PatchStatus.READY));
		assertFalse("nothing planted yet", guide.update(now::get, p -> true, p -> true));
		now.put(stops.get(0).getPatch(), PatchStatus.EMPTY);
		assertFalse("picked, not planted", guide.update(now::get, p -> true, p -> true));
		now.put(stops.get(0).getPatch(), PatchStatus.GROWING);
		assertTrue(guide.update(now::get, p -> true, p -> true));
		assertEquals(stops.get(1), guide.getCurrent());

		assertTrue(guide.skip());
		assertEquals(stops.get(2), guide.getCurrent());
		guide.goTo(stops.get(5));
		assertEquals(stops.get(5), guide.getCurrent());
		now.put(stops.get(5).getPatch(), PatchStatus.GROWING);
		guide.update(now::get, p -> true, p -> true);
		assertEquals(stops.get(6), guide.getCurrent());

		// Out of order planting still counts, and stops passed over are picked up at the end
		for (int i : new int[]{6, 7, 8})
		{
			now.put(stops.get(i).getPatch(), PatchStatus.GROWING);
		}
		guide.update(now::get, p -> true, p -> true);
		assertEquals(stops.get(2), guide.getCurrent());
		for (RouteGuide.Stop stop : stops)
		{
			now.put(stop.getPatch(), PatchStatus.GROWING);
		}
		assertTrue(guide.update(now::get, p -> true, p -> true));
		assertFalse("all done", guide.isActive());
	}

	@Test
	public void guideSaysWhatToDo()
	{
		FarmingPatch herb = patch(PatchImplementation.HERB, 11325);
		FarmingPatch tree = patch(PatchImplementation.TREE, 12854);
		assertEquals("Pick the herbs", task(herb, 0 + 4, "Toadflax"));
		assertEquals("Rake the weeds", task(herb, 0, "Toadflax"));
		assertEquals("Add compost, then plant Toadflax", task(herb, 3, "Toadflax"));
		assertEquals("a checked magic tree", "Pay the gardener to clear the old tree", task(tree, 61, "Magic"));
		assertEquals("a grown magic tree", "Check its health", task(tree, 60, "Magic"));
	}

	@Test
	public void harvestRunNeedsASpadeButNoSeeds()
	{
		List<FarmingPatch> herbs = patches(PatchImplementation.HERB);
		RunSetup setup = RunSetup.harvest(RunType.HERB, herbs, null, ALL, in(Holdings.Place.LEPRECHAUN, ItemID.SPADE, 1, ItemID.RAKE, 1));
		List<String> names = setup.getEntries().stream().map(RunSetup.Entry::getName).collect(Collectors.toList());
		assertTrue(names.contains("Spade"));
		assertTrue(names.contains("Magic secateurs"));
		assertFalse("nothing to plant", names.stream().anyMatch(n -> n.endsWith(" seed") || n.equals("Rake") || n.equals("Seed dibber")));
		assertTrue(setup.isHarvestOnly());
		assertTrue("the spade waits at the leprechaun", setup.isReadyToGo());
		assertEquals("Spade", setup.atLeprechaun().get(0).getName());
		assertTrue(setup.getEntries().stream().filter(e -> e.getName().equals("Magic secateurs")).findFirst().get().getNote().startsWith("Wear them"));
	}

	@Test
	public void harvestStopsFinishOnceCleared()
	{
		Map<FarmingPatch, PatchJob> visits = new LinkedHashMap<>();
		patches(PatchImplementation.HERB).stream().filter(p -> p.getRegion().getRegionID() != 15148).forEach(p -> visits.put(p, PatchJob.harvest()));
		List<RouteGuide.Stop> stops = RouteGuide.plan(visits, Collections.singleton(4922), Collections.emptyMap(), HOST);
		RouteGuide guide = new RouteGuide();
		guide.start(stops);
		Map<FarmingPatch, PatchStatus> now = new HashMap<>();
		stops.forEach(s -> now.put(s.getPatch(), PatchStatus.READY));
		assertFalse(guide.update(now::get, p -> true, p -> true, p -> false, false));
		now.put(stops.get(0).getPatch(), PatchStatus.EMPTY);
		assertFalse("still noting the herbs", guide.update(now::get, p -> true, p -> true, p -> false, true));
		assertTrue("picked: nothing to plant, so move on", guide.update(now::get, p -> true, p -> true, p -> false, false));
		assertEquals(stops.get(1), guide.getCurrent());
		assertEquals(1, guide.countHarvested());

		RouteGuide.Stop stop = stops.get(1);
		assertEquals("Clear the dead crop with your spade", RouteGuide.task(stop, null, PatchStatus.DEAD, false, false, false, 0));
		assertEquals("Done here, nothing to plant", RouteGuide.task(stop, null, PatchStatus.EMPTY, false, false, false, 0));
	}

	@Test
	public void lastSeedPlantedMakesTheRestHarvestOnly()
	{
		RouteGuide guide = new RouteGuide();
		List<RouteGuide.Stop> stops = route(Collections.singleton(4922), PatchImplementation.HERB);
		guide.start(stops);
		Map<FarmingPatch, PatchStatus> now = new HashMap<>();
		stops.forEach(s -> now.put(s.getPatch(), PatchStatus.READY));
		now.put(stops.get(0).getPatch(), PatchStatus.GROWING);
		now.put(stops.get(1).getPatch(), PatchStatus.GROWING);
		assertTrue(guide.update(now::get, p -> true, p -> true, p -> false, false, false));
		assertEquals(stops.get(2), guide.getCurrent());
		now.put(stops.get(2).getPatch(), PatchStatus.EMPTY);
		assertFalse("seeds left: plant it", guide.update(now::get, p -> true, p -> true, p -> false, false, false));
		assertTrue("no seeds: picked is enough", guide.update(now::get, p -> true, p -> true, p -> false, false, true));
		assertEquals(stops.get(3), guide.getCurrent());
		assertEquals(1, guide.countHarvested());
		assertEquals(3, guide.countDone());
	}

	@Test
	public void checkedTreeWithNothingToPlantIsDone()
	{
		FarmingPatch tree = patch(PatchImplementation.TREE, 12854);
		RouteGuide guide = new RouteGuide();
		guide.start(Collections.singletonList(new RouteGuide.Stop(tree, null, PatchJob.harvest(), false)));
		assertFalse(guide.update(p -> PatchStatus.READY, p -> true, p -> true, p -> false, false));
		assertTrue(guide.update(p -> PatchStatus.READY, p -> true, p -> true, p -> true, false));
		assertFalse(guide.isActive());
	}

	private static String task(FarmingPatch patch, int varbit, String crops)
	{
		PatchState state = patch.getImplementation().forVarbitValue(varbit);
		boolean grown = state.getCropState() == CropState.HARVESTABLE || state.getProduce() == Produce.WEEDS;
		PatchPrediction now = new PatchPrediction(state.getProduce(), state.getCropState(), grown ? 0 : 1, state.getStage(), state.getStages());
		return RouteGuide.task(new RouteGuide.Stop(patch, null, new PatchJob(crops, true, null, true), false), now, RunPlanner.statusOf(now, 100), false, false, false, 0);
	}

	@Test
	public void everyHerbAndTreePatchHasAPlace()
	{
		for (PatchImplementation type : new PatchImplementation[]{PatchImplementation.HERB, PatchImplementation.TREE, PatchImplementation.FRUIT_TREE,
			PatchImplementation.HARDWOOD_TREE, PatchImplementation.CALQUAT})
		{
			for (FarmingPatch patch : patches(type))
			{
				assertNotNull(RunPlanner.patchName(patch) + " " + type, PatchPlaces.builtIn(patch));
			}
		}
	}

	@Test
	public void youCanSetOffOnceYouCarrySeeds()
	{
		List<FarmingPatch> herbs = patches(PatchImplementation.HERB);
		PlantingPlan plan = PlantingPlan.single(Crop.TOADFLAX, herbs.size());
		assertTrue(RunSetup.of(RunType.HERB, herbs, 0, plan, ALL, in(Holdings.Place.CARRIED, ItemID.TOADFLAX_SEED, 8)).hasSeedsOnYou());
		assertFalse("still in the bank", RunSetup.of(RunType.HERB, herbs, 0, plan, ALL, in(Holdings.Place.BANK, ItemID.TOADFLAX_SEED, 8)).hasSeedsOnYou());
		assertFalse("a spade isn't a seed", RunSetup.of(RunType.HERB, herbs, 0, plan, ALL, in(Holdings.Place.CARRIED, ItemID.SPADE, 1)).hasSeedsOnYou());
	}

	@Test
	public void aStopIsntDoneWithoutCompost()
	{
		FarmingPatch guild = patch(PatchImplementation.HERB, 4922);
		FarmingPatch weiss = patch(PatchImplementation.HERB, 11325);
		Map<FarmingPatch, PatchJob> visits = new LinkedHashMap<>();
		visits.put(guild, HERB_JOB);
		visits.put(weiss, HERB_JOB);
		RouteGuide guide = new RouteGuide();
		guide.start(RouteGuide.plan(visits, Collections.singleton(4922), Collections.emptyMap(), HOST));
		Map<FarmingPatch, PatchStatus> now = new HashMap<>();
		now.put(guild, PatchStatus.GROWING);
		now.put(weiss, PatchStatus.READY);
		assertFalse("planted but not composted", guide.update(now::get, p -> false, p -> true));
		assertEquals(guild, guide.getCurrent().getPatch());
		assertEquals("Planted. Now add compost", RouteGuide.task(guide.getCurrent(), null, PatchStatus.GROWING, false, false, false, 0));
		assertTrue(guide.update(now::get, p -> p == guild, p -> true));
		assertEquals(weiss, guide.getCurrent().getPatch());

		assertTrue(CompostLog.isTreated("You treat the herb patch with ultracompost."));
		assertTrue(CompostLog.isTreated("You treat the tree patch with compost."));
		assertTrue(CompostLog.isTreated("This herb patch has already been treated with ultracompost."));
		assertFalse(CompostLog.isTreated("You plant a toadflax seed in the herb patch."));
		assertTrue(RunSetup.of(RunType.HESPORI, patches(PatchImplementation.HESPORI), 0, PlantingPlan.single(Crop.HESPORI, 1), ALL, NOTHING)
			.getPatches().values().stream().noneMatch(PatchJob::isCompost));
	}

	@Test
	public void itemsWithSeveralDestinationsSayWhichToChoose()
	{
		for (Travel travel : new Travel[]{Travel.ARDOUGNE_CLOAK, Travel.XERICS_TALISMAN, Travel.SKILLS_NECKLACE, Travel.RING_OF_WEALTH, Travel.DIGSITE_PENDANT,
			Travel.GHOMMALS_HILT, Travel.SAILORS_AMULET, Travel.QUETZAL_WHISTLE, Travel.ATES_AUBURNVALE, Travel.ATES_KASTORI, Travel.TELEPORT_CRYSTAL})
		{
			assertTrue(travel.name(), travel.getNote() != null && travel.getNote().startsWith("choose "));
		}
	}

	@Test
	public void herbsAreNotedBeforePlanting()
	{
		RouteGuide.Stop stop = new RouteGuide.Stop(patch(PatchImplementation.HERB, 11062), null, HERB_JOB, false);
		assertEquals("Use your harvest on the tool leprechaun to note it (8 items)", RouteGuide.task(stop, null, PatchStatus.EMPTY, false, false, false, 8));
		assertEquals("Add compost, then plant Toadflax", RouteGuide.task(stop, null, PatchStatus.EMPTY, false, false, false, 0));
		assertEquals("too few to bother", "Add compost, then plant Toadflax", RouteGuide.task(stop, null, PatchStatus.EMPTY, false, false, false, 2));
		assertEquals("pick them all first", "Pick the herbs", RouteGuide.task(stop, null, PatchStatus.READY, false, false, false, 8));
	}

	@Test
	public void payingForTreesReplacesCompost()
	{
		List<FarmingPatch> trees = patches(PatchImplementation.TREE);
		PlantingPlan magic = PlantingPlan.single(Crop.MAGIC, trees.size());
		RunSetup paid = RunSetup.of(RunType.TREE, trees, 5, magic, ALL, in(Holdings.Place.BANK, ItemID.COCONUT, 588));
		PatchJob job = paid.getPatches().get(trees.get(0));
		assertEquals("25 Coconut", job.getPayment());
		assertFalse(job.isCompost());
		assertNull("no compost to pack", entry(paid, ItemID.BUCKET_ULTRACOMPOST));
		assertFalse("you own enough, so pack them", entry(paid, ItemID.COCONUT).isOptional());

		RunSetup short_ = RunSetup.of(RunType.TREE, trees, 5, magic, ALL, in(Holdings.Place.BANK, ItemID.COCONUT, 30));
		assertNull("not enough for every tree", short_.getPatches().get(trees.get(0)).getPayment());
		assertTrue("so compost instead", short_.getPatches().get(trees.get(0)).isCompost());

		List<FarmingPatch> allotments = patches(PatchImplementation.ALLOTMENT).subList(0, 2);
		RunSetup melons = RunSetup.of(RunType.ALLOTMENT, allotments, 0, PlantingPlan.single(Crop.POTATO, 2), ALL, in(Holdings.Place.BANK, ItemID.BUCKET_COMPOST, 99));
		assertTrue("compost still means a bigger harvest", melons.getPatches().get(allotments.get(0)).isCompost());
	}

	@Test
	public void treeStopsGoStepByStep()
	{
		FarmingPatch varrock = patch(PatchImplementation.TREE, 12854);
		RouteGuide.Stop stop = new RouteGuide.Stop(varrock, null, new PatchJob("Magic", false, "25 Coconut", true), false);
		assertEquals("Plant Magic", RouteGuide.task(stop, null, PatchStatus.EMPTY, false, false, false, 0));
		assertEquals("Planted. Now pay the gardener 25 Coconut to protect it, or add compost", RouteGuide.task(stop, null, PatchStatus.GROWING, false, false, false, 0));
		RouteGuide guide = new RouteGuide();
		guide.start(Collections.singletonList(stop));
		assertFalse("planted but not paid for", guide.update(p -> PatchStatus.GROWING, p -> false, p -> false));
		assertTrue(guide.update(p -> PatchStatus.GROWING, p -> false, p -> true));
		assertFalse(guide.isActive());
	}

	@Test
	public void treeRouteWalksBetweenNeighbours()
	{
		Map<FarmingPatch, PatchJob> visits = new LinkedHashMap<>();
		for (PatchImplementation type : new PatchImplementation[]{PatchImplementation.TREE, PatchImplementation.FRUIT_TREE})
		{
			patches(type).forEach(p -> visits.put(p, new PatchJob("Magic", false, null, true)));
		}
		Holdings rings = in(Holdings.Place.CARRIED, ItemID.RING_OF_WEALTH_5, 1, ItemID.JEWL_NECKLACE_OF_SKILLS_6, 1, ItemID.PENDANT_OF_ATES, 1, ItemID.COINS, 9000,
			ItemID.SAILORS_AMULET, 1, ItemID.MOURNING_TELEPORT_CRYSTAL_2, 1);
		List<RouteGuide.Stop> route = RouteGuide.plan(visits, Collections.emptySet(), Collections.emptyMap(), rings);
		assertEquals(visits.size(), route.size());
		for (int i = 0; i < route.size(); i++)
		{
			RouteGuide.Stop stop = route.get(i);
			assertNotNull("every tree spot has a way there: " + stop.getPlace(), stop.getTravel());
			if (stop.getPatch().getRegion().getRegionID() == 11573)
			{
				assertEquals("Taverley comes straight after Falador", "Falador", route.get(i - 1).getPlace());
				assertTrue(stop.isClose());
			}
		}
		assertEquals(Travel.WEALTH_EXCHANGE, Travel.pick(patch(PatchImplementation.TREE, 12854), null, rings));
		assertEquals(Travel.LUMBRIDGE_HOME, Travel.pick(patch(PatchImplementation.TREE, 12594), null, rings));
		assertEquals(Travel.CHARTER_BRIMHAVEN, Travel.pick(patch(PatchImplementation.FRUIT_TREE, 11058), null, rings));
		assertEquals(0, Travel.SPIRIT_TREE_STRONGHOLD.getMainItem().length);
	}

	@Test
	public void notPayingMeansCompostAndNoPayments()
	{
		List<FarmingPatch> trees = patches(PatchImplementation.TREE);
		RunSetup setup = RunSetup.of(RunType.TREE, trees, 5, PlantingPlan.single(Crop.MAGIC, trees.size()), options().payForProtection(false).build(),
			in(Holdings.Place.BANK, ItemID.COCONUT, 588));
		assertNull("nothing to pay", entry(setup, ItemID.COCONUT));
		assertNotNull("compost lowers the risk instead", entry(setup, ItemID.BUCKET_ULTRACOMPOST));
		PatchJob job = setup.getPatches().get(trees.get(0));
		assertNull(job.getPayment());
		assertTrue(job.isCompost());
		RouteGuide.Stop stop = new RouteGuide.Stop(trees.get(0), null, job, false);
		assertEquals("no payment reminder", "Growing", RouteGuide.task(stop, null, PatchStatus.GROWING, false, true, false, 0));
	}

	@Test
	public void builtInTripsAreNeverSaved()
	{
		assertTrue(Template.TREES_AND_FRUIT.isBuiltIn());
		assertTrue(Template.EVERYTHING.isBuiltIn());
		assertFalse(new Template("Mine", CompostChoice.AUTO, Collections.emptyList()).isBuiltIn());
		Gson gson = new Gson();
		assertTrue(Templates.decode(gson, gson.toJson(Collections.singletonList(Template.TREES_AND_FRUIT))).isEmpty());
	}

	@Test
	public void choppingForRootsBringsAnAxeInsteadOfCoins()
	{
		RunSetup.Options chop = options().chopTrees(true).build();
		List<FarmingPatch> trees = patches(PatchImplementation.TREE);
		PlantingPlan magic = PlantingPlan.single(Crop.MAGIC, trees.size());
		RunSetup setup = RunSetup.of(RunType.TREE, trees, 5, magic, chop, in(Holdings.Place.BANK, ItemID.DRAGON_AXE, 1));
		assertNull("no coins", entry(setup, ItemID.COINS));
		RunSetup.Entry axe = entry(setup, ItemID.RUNE_AXE);
		assertEquals("any axe will do", 1, axe.getFetchable());
		assertFalse(setup.getPatches().get(trees.get(0)).isPayToClear());
		assertNull("nothing to chop", entry(RunSetup.of(RunType.TREE, trees, 0, magic, chop, NOTHING), ItemID.RUNE_AXE));
		assertNull("paying needs no axe", entry(RunSetup.of(RunType.TREE, trees, 5, magic, ALL, NOTHING), ItemID.RUNE_AXE));

		List<FarmingPatch> fruit = patches(PatchImplementation.FRUIT_TREE);
		RunSetup palms = RunSetup.of(RunType.FRUIT_TREE, fruit, 2, PlantingPlan.single(Crop.PALM, fruit.size()), chop, NOTHING);
		assertEquals("no roots in a fruit tree, so still pay", 400, entry(palms, ItemID.COINS).getNeeded());
		assertTrue(palms.getPatches().get(fruit.get(0)).isPayToClear());

		List<FarmingPatch> redwood = patches(PatchImplementation.REDWOOD);
		RunSetup red = RunSetup.of(RunType.REDWOOD, redwood, 1, PlantingPlan.single(Crop.REDWOOD, 1), options().payToClear(false).chopTrees(true).build(), NOTHING);
		assertEquals("a redwood can only be cleared by paying", 2000, entry(red, ItemID.COINS).getNeeded());
	}

	@Test
	public void choppingGoesStepByStep()
	{
		FarmingPatch varrock = patch(PatchImplementation.TREE, 12854);
		RouteGuide.Stop stop = new RouteGuide.Stop(varrock, null, new PatchJob("Magic", true, null, false), false);
		PatchPrediction checked = new PatchPrediction(Produce.MAGIC, CropState.HARVESTABLE, 0, 0, 1);
		assertEquals("Chop the old tree down", RouteGuide.task(stop, checked, PatchStatus.READY, false, false, false, 0));
		assertEquals("Dig up the stump for the roots, before it grows back", RouteGuide.task(stop, checked, PatchStatus.READY, true, false, false, 0));
		assertTrue(RouteGuide.isStump(PatchImplementation.TREE, 62));
		assertFalse("still standing", RouteGuide.isStump(PatchImplementation.TREE, 61));
		for (PatchImplementation type : new PatchImplementation[]{PatchImplementation.TREE, PatchImplementation.FRUIT_TREE, PatchImplementation.HARDWOOD_TREE, PatchImplementation.CELASTRUS})
		{
			for (int value = 0; value < 256; value++)
			{
				if (RouteGuide.isStump(type, value))
				{
					assertEquals(type + " " + value, CropState.HARVESTABLE, type.forVarbitValue(value).getCropState());
				}
			}
		}
	}

	@Test
	public void compostGoesToThePatchNamedInTheMessage()
	{
		RouteGuide.Stop herb = new RouteGuide.Stop(patch(PatchImplementation.HERB, 4922), null, HERB_JOB, false);
		RouteGuide.Stop tree = new RouteGuide.Stop(patch(PatchImplementation.TREE, 4922), null, HERB_JOB, false);
		RouteGuide.Stop fruit = new RouteGuide.Stop(patch(PatchImplementation.FRUIT_TREE, 4922), null, HERB_JOB, false);
		RouteGuide.Stop elsewhere = new RouteGuide.Stop(patch(PatchImplementation.FRUIT_TREE, 9265), null, HERB_JOB, false);
		List<RouteGuide.Stop> stops = Arrays.asList(elsewhere, herb, tree, fruit);
		assertEquals(tree, CompostLog.treatedStop("You treat the tree patch with ultracompost.", herb, stops, p -> false));
		assertEquals(fruit, CompostLog.treatedStop("You treat the fruit tree patch with ultracompost.", herb, stops, p -> false));
		assertEquals(herb, CompostLog.treatedStop("You treat the herb patch with ultracompost.", herb, stops, p -> false));
		assertEquals("not a patch on this trip", herb, CompostLog.treatedStop("You treat the hops patch with compost.", herb, stops, p -> false));
	}

	@Test
	public void guideWaitsUntilYouHaveAllTheSeeds()
	{
		List<FarmingPatch> herbs = patches(PatchImplementation.HERB).subList(0, 4);
		PlantingPlan plan = PlantingPlan.single(Crop.TOADFLAX, 4);
		Holdings some = in(Holdings.Place.CARRIED, ItemID.TOADFLAX_SEED, 1).put(Holdings.Place.BANK, Collections.singletonMap(ItemID.TOADFLAX_SEED, 9));
		assertFalse("more in the bank", RunSetup.of(RunType.HERB, herbs, 0, plan, ALL, some).isReadyToGo());
		assertTrue("that's all you own", RunSetup.of(RunType.HERB, herbs, 0, plan, ALL, in(Holdings.Place.CARRIED, ItemID.TOADFLAX_SEED, 1)).isReadyToGo());
	}

	@Test
	public void gardenerStandsOutOnlyWhenYouNeedToPay()
	{
		FarmingPatch varrock = patch(PatchImplementation.TREE, 12854);
		RouteGuide.Stop paying = new RouteGuide.Stop(varrock, null, new PatchJob("Magic", true, "25 Coconut", true), false);
		assertTrue("to clear the old tree", RouteGuide.needsGardener(paying, PatchStatus.READY, false, false, false));
		assertFalse("nothing to pay for yet", RouteGuide.needsGardener(paying, PatchStatus.EMPTY, false, false, false));
		assertTrue("to protect the new one", RouteGuide.needsGardener(paying, PatchStatus.GROWING, false, false, false));
		assertFalse("composted instead", RouteGuide.needsGardener(paying, PatchStatus.GROWING, false, true, false));
		assertFalse("already paid", RouteGuide.needsGardener(paying, PatchStatus.GROWING, false, false, true));

		RouteGuide.Stop chopping = new RouteGuide.Stop(varrock, null, new PatchJob("Magic", true, null, false), false);
		assertFalse("you're chopping it yourself", RouteGuide.needsGardener(chopping, PatchStatus.READY, false, false, false));
		assertFalse("not paying to protect it", RouteGuide.needsGardener(chopping, PatchStatus.GROWING, false, true, false));

		// Tai Bwo Wannai: no poison ivy berries counted in the plan, but the step still offers paying Imiago
		FarmingPatch calquat = patch(PatchImplementation.CALQUAT, 11056);
		RouteGuide.Stop unpaid = new RouteGuide.Stop(calquat, null, new PatchJob("Calquat", true, null, false), false);
		assertTrue("compost or pay, the gardener shows", RouteGuide.needsGardener(unpaid, PatchStatus.GROWING, false, false, false));
		assertFalse("composted", RouteGuide.needsGardener(unpaid, PatchStatus.GROWING, false, true, false));
		assertFalse("paid", RouteGuide.needsGardener(unpaid, PatchStatus.GROWING, false, false, true));
		assertNotEquals(-1, calquat.getFarmer());
		for (PatchImplementation type : new PatchImplementation[]{PatchImplementation.TREE, PatchImplementation.FRUIT_TREE, PatchImplementation.HARDWOOD_TREE, PatchImplementation.REDWOOD, PatchImplementation.CALQUAT})
		{
			patches(type).forEach(p -> assertNotEquals(p + " has a gardener", -1, p.getFarmer()));
		}
	}

	@Test
	public void otherSpellbooksGetATeleportTheyCanUse()
	{
		FarmingPatch lumbridge = patch(PatchImplementation.TREE, 12594);
		FarmingPatch varrock = patch(PatchImplementation.TREE, 12854);
		Holdings standard = in(Holdings.Place.BANK, ItemID.AMULET_OF_GLORY_4, 1, ItemID.RING_OF_WEALTH_5, 1).spellbook(Holdings.STANDARD_SPELLBOOK);
		assertEquals(Travel.LUMBRIDGE_HOME, Travel.pick(lumbridge, null, standard));
		Holdings arceuus = in(Holdings.Place.BANK, ItemID.AMULET_OF_GLORY_4, 1, ItemID.RING_OF_WEALTH_5, 1, ItemID.LAWRUNE, 50, ItemID.AIRRUNE, 500,
			ItemID.FIRERUNE, 500, ItemID.EARTHRUNE, 500).spellbook(3);
		assertEquals(Travel.GLORY_DRAYNOR, Travel.pick(lumbridge, null, arceuus));
		assertEquals("runes are no use on Arceuus", Travel.WEALTH_EXCHANGE, Travel.pick(varrock, null, arceuus));
		assertEquals("not known yet, so assume it works", Travel.LUMBRIDGE_HOME, Travel.pick(lumbridge, null, new Holdings()));
	}

	@Test
	public void auburnvaleHasAFairyRingToo()
	{
		FarmingPatch auburnvale = patch(PatchImplementation.TREE, 5427);
		assertEquals(Travel.ATES_AUBURNVALE, Travel.pick(auburnvale, null, in(Holdings.Place.BANK, ItemID.PENDANT_OF_ATES, 1)));
		assertEquals("no pendant", Travel.FAIRY_RING_AUBURNVALE, Travel.pick(auburnvale, null, NOTHING));
		assertEquals("chosen in Setup", Travel.FAIRY_RING_AUBURNVALE, Travel.pick(auburnvale, "FAIRY_RING_AUBURNVALE", in(Holdings.Place.BANK, ItemID.PENDANT_OF_ATES, 1)));
		assertTrue(Travel.FAIRY_RING_AUBURNVALE.isFairyRing());
	}

	@Test
	public void lockedAtesStatuesAreSkipped()
	{
		FarmingPatch auburnvale = patch(PatchImplementation.TREE, 5427);
		Holdings pendant = in(Holdings.Place.BANK, ItemID.PENDANT_OF_ATES, 1);
		assertEquals(Travel.FAIRY_RING_AUBURNVALE, Travel.pick(auburnvale, null, pendant.unlocked(Collections.emptySet())));
		Holdings activated = in(Holdings.Place.BANK, ItemID.PENDANT_OF_ATES, 1).unlocked(Collections.singleton(VarbitID.PENDANT_OF_ATES_AUBURN_FOUND));
		assertEquals(Travel.ATES_AUBURNVALE, Travel.pick(auburnvale, null, activated));
	}

	@Test
	public void treeGnomeVillageComesAfterTheStronghold()
	{
		Map<FarmingPatch, PatchJob> visits = new LinkedHashMap<>();
		patches(PatchImplementation.FRUIT_TREE).forEach(p -> visits.put(p, new PatchJob("Palm", true, null, true)));
		Holdings ways = in(Holdings.Place.BANK, ItemID.SLAYER_RING_8, 1, ItemID.MOURNING_TELEPORT_CRYSTAL_2, 1, ItemID.SAILORS_AMULET, 1, ItemID.COINS, 9000, ItemID.PENDANT_OF_ATES, 1);
		List<RouteGuide.Stop> route = RouteGuide.plan(visits, Collections.emptySet(), Collections.emptyMap(), ways);
		for (int i = 0; i < route.size(); i++)
		{
			if (route.get(i).getPatch().getRegion().getRegionID() == 9777)
			{
				assertEquals("the spirit tree is next to the Stronghold patch", 9781, route.get(i - 1).getPatch().getRegion().getRegionID());
			}
		}
		assertTrue(Travel.SPIRIT_TREE_VILLAGE.getNote().contains("Grand Tree"));
	}
}
