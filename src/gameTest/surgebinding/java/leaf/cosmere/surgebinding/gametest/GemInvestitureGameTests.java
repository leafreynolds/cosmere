/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.investiture.*;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.investiture.InvestitureClock;
import leaf.cosmere.common.investiture.InvestiturePayments;
import leaf.cosmere.common.investiture.PlayerSpender;
import leaf.cosmere.common.registration.impl.ItemRegistryObject;
import leaf.cosmere.common.registry.CosmereDataComponents;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.GemCuttingStationBlock;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.config.SurgebindingServerConfig;
import leaf.cosmere.surgebinding.common.gems.*;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.items.GemstoneItem;
import leaf.cosmere.surgebinding.common.items.HeatrialItem;
import leaf.cosmere.surgebinding.common.items.ShardplateCurioItem;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDataComponents;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.EnumMap;
import java.util.Map;

@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class GemInvestitureGameTests
{
	private static final InvestitureKey TOWERLIGHT = InvestitureKey.of(ShardSet.of(Shard.HONOR, Shard.CULTIVATION), Planet.ROSHAR);
	private static final InvestitureKey LIFELIGHT = InvestitureKey.of(ShardSet.of(Shard.CULTIVATION), Planet.ROSHAR);
	private static final InvestitureKey VOIDLIGHT = InvestitureKey.of(ShardSet.of(Shard.ODIUM), Planet.ROSHAR);
	private static final InvestitureKey PRESERVATION = InvestitureKey.of(ShardSet.of(Shard.PRESERVATION), Planet.SCADRIAL);

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void uncutGemHoldsLessAndLeaksFast(GameTestHelper helper)
	{
		ItemStack uncut = new ItemStack(SurgebindingItems.uncut(Roshar.GemSize.SMALL, Roshar.Gemstone.RUBY));
		IInvestitureStore store = store(helper, uncut);
		helper.assertTrue(store.capacity() == InvestitureUnits.fromBeu(360), "a small uncut gem should hold 360 BEU, holds " + InvestitureUnits.toBeu(store.capacity()));
		store.insert(Stormlight.KEY, store.capacity(), false);

		long now = InvestitureClock.now();
		uncut.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), now - 12000);
		helper.assertTrue(Math.abs(store.totalAmount() - store.capacity() * 31 / 32) <= 2, "half a day should leave most of an uncut gem's light");
		uncut.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), now - 24000);
		helper.assertTrue(store.totalAmount() == 0, "an uncut gem should be dun after a day");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void idealSetsHowWellARadiantUsesStormlight(GameTestHelper helper)
	{
		//from the efficiencyByIdeal server config
		helper.assertTrue(SurgebindingServerConfig.byIdeal(SurgebindingConfigs.SERVER.EFFICIENCY_BY_IDEAL, 1) == 0.5, "first ideal should be 0.5, is " + SurgebindingServerConfig.byIdeal(SurgebindingConfigs.SERVER.EFFICIENCY_BY_IDEAL, 1));
		helper.assertTrue(SurgebindingServerConfig.byIdeal(SurgebindingConfigs.SERVER.EFFICIENCY_BY_IDEAL, 5) == 0.9, "fifth ideal should be 0.9, is " + SurgebindingServerConfig.byIdeal(SurgebindingConfigs.SERVER.EFFICIENCY_BY_IDEAL, 5));
		helper.assertTrue(SurgebindingServerConfig.byIdeal(SurgebindingConfigs.SERVER.EFFICIENCY_BY_IDEAL, 0) == 0.5 && SurgebindingServerConfig.byIdeal(SurgebindingConfigs.SERVER.EFFICIENCY_BY_IDEAL, 9) == 0.9, "ideals outside 1 to 5 should clamp");

		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		SpiritwebCapability.get(player).ifPresent(spiritweb ->
		{
			SurgebindingSpiritwebSubmodule submodule = SurgebindingSpiritwebSubmodule.getSubmodule(spiritweb);
			submodule.setStormlight(InvestitureUnits.fromBeu(100));
			helper.assertTrue(submodule.effectiveStormlight() == InvestitureUnits.fromBeu(50), "100 BEU at half efficiency should be worth 50");
			helper.assertTrue(submodule.spendStormlight(InvestitureUnits.fromBeu(30), true), "couldn't spend 30 BEU from 100");
			helper.assertTrue(submodule.getStormlight() == InvestitureUnits.fromBeu(40), "a cost of 30 BEU at half efficiency should take 60, left " + InvestitureUnits.format(submodule.getStormlight()));
			helper.assertFalse(submodule.spendStormlight(InvestitureUnits.fromBeu(30), true), "spent 60 BEU from 40");
			helper.assertTrue(submodule.getStormlight() == InvestitureUnits.fromBeu(40), "a failed spend took stormlight");
		});
		helper.succeed();
	}

	//a mock player has sworn no ideal, so it counts as the first
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void heldLightSetsToughnessAndHealing(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		SpiritwebCapability.get(player).ifPresent(spiritweb ->
		{
			SurgebindingSpiritwebSubmodule submodule = SurgebindingSpiritwebSubmodule.getSubmodule(spiritweb);
			helper.assertTrue(submodule.maxStormlight() == InvestitureUnits.fromBeu(1000), "a first ideal radiant should hold 1000 BEU, holds " + InvestitureUnits.format(submodule.maxStormlight()));

			submodule.setStormlight(InvestitureUnits.fromBeu(5000));
			helper.assertTrue(submodule.getStormlight() == InvestitureUnits.fromBeu(1000), "held more than the maximum");

			submodule.setStormlight(InvestitureUnits.fromBeu(999));
			helper.assertTrue(submodule.damageResistance() == 0, "below 1000 BEU should give no toughness");
			helper.assertTrue(submodule.healLevel() == 3 && submodule.healInterval() == 38, "below 1000 BEU should heal at level 3, every 38 ticks, heals at level " + submodule.healLevel() + " every " + submodule.healInterval());
			submodule.setStormlight(InvestitureUnits.fromBeu(1000));
			helper.assertTrue(Math.abs(submodule.damageResistance() - 0.05) < 1e-9, "1000 BEU should resist 5%, resists " + submodule.damageResistance());
			helper.assertTrue(submodule.healLevel() == 5 && submodule.healInterval() == 17, "1000 BEU should heal at level 5, every 17 ticks, heals at level " + submodule.healLevel() + " every " + submodule.healInterval());

			submodule.setStormlight(InvestitureUnits.fromBeu(200));
			helper.assertTrue(submodule.healBeuPerHalfHeart() == 2, "healing should cost 2 BEU a half heart, costs " + submodule.healBeuPerHalfHeart());

			submodule.setStormlight(InvestitureUnits.fromBeu(50));
			helper.assertTrue(submodule.healBeuPerHalfHeart() == 4, "below a tenth of the maximum healing should cost double, costs " + submodule.healBeuPerHalfHeart());
		});
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 400)
	public static void heatrialRunsAFurnaceOnLight(GameTestHelper helper)
	{
		helper.assertTrue(HeatrialItem.CAPACITY == InvestitureUnits.fromBeu(360), "a heatrial should hold what its small uncut ruby holds, holds " + InvestitureUnits.format(HeatrialItem.CAPACITY));
		helper.assertTrue(HeatrialItem.BURN_COST == InvestitureUnits.fromBeu(4), "a burn should cost 4 BEU, costs " + InvestitureUnits.format(HeatrialItem.BURN_COST));
		ItemStack empty = new ItemStack(SurgebindingItems.HEATRIAL.get());
		helper.assertFalse(AbstractFurnaceBlockEntity.isFuel(empty), "an empty heatrial counts as fuel");

		ItemStack heatrial = new ItemStack(SurgebindingItems.HEATRIAL.get());
		store(helper, heatrial).insert(Stormlight.KEY, HeatrialItem.CAPACITY, false);
		helper.assertTrue(AbstractFurnaceBlockEntity.isFuel(heatrial), "a charged heatrial isn't fuel");

		BlockPos pos = new BlockPos(3, 2, 3);
		helper.setBlock(pos, Blocks.FURNACE);
		FurnaceBlockEntity furnace = helper.getBlockEntity(pos);
		furnace.setItem(0, new ItemStack(Items.RAW_IRON));
		furnace.setItem(1, heatrial);

		helper.succeedWhen(() ->
		{
			helper.assertTrue(furnace.getItem(2).is(Items.IRON_INGOT), "furnace hasn't smelted yet");
			ItemStack fuel = furnace.getItem(1);
			helper.assertTrue(fuel.getItem() instanceof HeatrialItem, "the heatrial was used up");
			long left = store(helper, fuel).totalAmount();
			long expected = HeatrialItem.CAPACITY - HeatrialItem.BURN_COST;
			//the ruby leaks a little while it burns
			helper.assertTrue(left <= expected && left >= expected - HeatrialItem.CAPACITY / 100, "heatrial should have paid one burn, holds " + left + " of " + HeatrialItem.CAPACITY);
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sphereGoesDunInFiveDays(GameTestHelper helper)
	{
		ItemStack gem = sphere(Sphere.CHIP);
		IInvestitureStore store = store(helper, gem);
		long full = store.capacity();
		store.insert(Stormlight.KEY, full, false);
		long now = InvestitureClock.now();

		//half way, still nearly full
		gem.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), now - 5 * 24000L / 2);
		helper.assertTrue(Math.abs(store.totalAmount() - full * 31 / 32) <= 2, "a gem should be nearly full after two and a half days, holds " + store.totalAmount() + " of " + full);

		//a leaked gem gives up only what's left
		helper.assertTrue(store.extract(Stormlight.KEY, full, true) < full, "drew more than the gem had left");

		//most goes at the end
		gem.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), now - 5 * 24000L * 9 / 10);
		helper.assertTrue(store.totalAmount() < full / 2 && store.totalAmount() > 0, "a gem should fade fast near the end, holds " + store.totalAmount() + " of " + full);

		gem.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), now - 5 * 24000L);
		helper.assertTrue(store.totalAmount() == 0, "a gem should be dun after five days");
		helper.assertTrue(gem.getMaxStackSize() == 16, "spheres should stack to 16");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void gemSizesHoldTheirCapacity(GameTestHelper helper)
	{
		assertCapacity(helper, SurgebindingItems.SPHERE_CHIP, 4);
		assertCapacity(helper, SurgebindingItems.SPHERE_MARK, 20);
		assertCapacity(helper, SurgebindingItems.SPHERE_BROAM, 80);
		//a whole stone holds far more than any sphere, and twice as much once cut
		assertCapacity(helper, SurgebindingItems.UNCUT_SMALL, 360);
		assertCapacity(helper, SurgebindingItems.UNCUT_MEDIUM, 5_000);
		assertCapacity(helper, SurgebindingItems.UNCUT_LARGE, 100_000);
		assertCapacity(helper, SurgebindingItems.CUT_SMALL, 720);
		assertCapacity(helper, SurgebindingItems.CUT_MEDIUM, 10_000);
		assertCapacity(helper, SurgebindingItems.CUT_LARGE, 200_000);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void gemHoldsOneKind(GameTestHelper helper)
	{
		ItemStack gem = sphere(Sphere.BROAM);
		IInvestitureStore store = store(helper, gem);

		helper.assertTrue(store.insert(Stormlight.KEY, InvestitureUnits.fromBeu(10), false) > 0, "gem refused stormlight");
		helper.assertTrue(store.insert(VOIDLIGHT, InvestitureUnits.fromBeu(10), false) == 0, "gem holding stormlight took voidlight");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void gemAcceptsTowerlight(GameTestHelper helper)
	{
		IInvestitureStore store = store(helper, sphere(Sphere.MARK));
		long amount = InvestitureUnits.fromBeu(1);
		helper.assertTrue(store.insert(TOWERLIGHT, amount, false) == amount, "gem refused towerlight");

		helper.assertTrue(store(helper, sphere(Sphere.CHIP)).insert(PRESERVATION, amount, true) == 0, "gem took investiture from off roshar");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shardplateAcceptsAnyRosharInvestiture(GameTestHelper helper)
	{
		long amount = InvestitureUnits.fromBeu(4);
		for (InvestitureKey key : new InvestitureKey[]{Stormlight.KEY, TOWERLIGHT, LIFELIGHT, VOIDLIGHT})
		{
			IInvestitureStore plate = store(helper, new ItemStack(SurgebindingItems.SHARDPLATE.asItem()));
			helper.assertTrue(plate.insert(key, amount, false) == amount, "shardplate refused " + key);
		}

		IInvestitureStore plate = store(helper, new ItemStack(SurgebindingItems.SHARDPLATE.asItem()));
		helper.assertTrue(plate.insert(PRESERVATION, amount, true) == 0, "shardplate took investiture from off roshar");
		helper.assertTrue(ShardplateCurioItem.CAPACITY_BEU == 2500, "shardplate should hold 2500 BEU, holds " + ShardplateCurioItem.CAPACITY_BEU);
		helper.assertTrue(plate.capacity() == InvestitureUnits.fromBeu(2500), "shardplate capacity was " + InvestitureUnits.format(plate.capacity()));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void playerPaysStormlightFromGem(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack gem = sphere(Sphere.BROAM);
		store(helper, gem).insert(Stormlight.KEY, InvestitureUnits.fromBeu(50), false);
		player.getInventory().setItem(0, gem);

		//no connection to roshar yet, so the gem can't be reached
		PlayerSpender spender = new PlayerSpender(player);
		long cost = InvestitureUnits.fromBeu(6);
		helper.assertFalse(InvestiturePayments.pay(spender, cost, Stormlight.KEY::equals), "paid stormlight with no connection to roshar");

		SpiritwebCapability.get(player).ifPresent(spiritweb ->
		{
			spiritweb.giveManifestation(SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.ADHESION).getManifestation(), 1);
			SurgebindingSpiritwebSubmodule.getSubmodule(spiritweb).tickServer(spiritweb);
		});
		helper.assertTrue(InvestiturePayments.pay(spender, cost, Stormlight.KEY::equals), "surgebinder couldn't pay stormlight from a gem");
		long left = InvestitureUnits.fromBeu(50) - (long) Math.ceil(cost / SurgebindingConfigs.SERVER.HONORBLADE_EFFICIENCY.get());
		helper.assertTrue(Stormlight.stored(gem) == left, "an honorblade bearer should pay at the honorblade rate, gem has " + InvestitureUnits.format(Stormlight.stored(gem)));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void vanillaGemsAreSmallUncutStones(GameTestHelper helper)
	{
		//from the surgebinding:gem data map
		for (Item item : new Item[]{Items.EMERALD, Items.AMETHYST_SHARD, Items.DIAMOND})
		{
			ItemStack stack = new ItemStack(item);
			IInvestitureStore store = store(helper, stack);
			helper.assertTrue(store.capacity() == InvestitureUnits.fromBeu(360), item + " should hold 360 BEU like a small uncut gem, holds " + InvestitureUnits.toBeu(store.capacity()));
			store.insert(Stormlight.KEY, store.capacity(), false);
			stack.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), InvestitureClock.now() - 24000);
			helper.assertTrue(store.totalAmount() == 0, item + " should leak like an uncut gem");
		}
		helper.assertTrue(CosmereItemCapabilities.getInvestitureStore(new ItemStack(Items.LAPIS_LAZULI)) == null, "an unmapped item got a gem store");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void highstormFillsAGemAlmostAtOnce(GameTestHelper helper)
	{
		ItemStack[] stacks = {
				sphere(Sphere.CHIP),
				new ItemStack(SurgebindingItems.cut(Roshar.GemSize.LARGE, Roshar.Gemstone.RUBY).get()),
				new ItemStack(Items.EMERALD),
				new ItemStack(SurgebindingItems.HEATRIAL.get())};
		for (ItemStack stack : stacks)
		{
			helper.assertTrue(Stormlight.chargesInHighstorm(stack), stack.getItem() + " doesn't charge in a highstorm");
			IInvestitureStore store = store(helper, stack);
			for (int tick = 0; tick < 20; tick++)
			{
				Stormlight.fillInHighstorm(stack);
			}
			helper.assertTrue(store.totalAmount() >= store.capacity() - 20, stack.getItem() + " wasn't full after a second of highstorm");
		}
		helper.assertFalse(Stormlight.chargesInHighstorm(new ItemStack(Items.LAPIS_LAZULI)), "lapis charges in a highstorm");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void wholeCutGemsLeakByCut(GameTestHelper helper)
	{
		long now = InvestitureClock.now();
		ItemStack fine = new ItemStack(SurgebindingItems.cut(Roshar.GemSize.LARGE, Roshar.Gemstone.RUBY).get());
		IInvestitureStore fineStore = store(helper, fine);
		fineStore.insert(Stormlight.KEY, fineStore.capacity(), false);
		fine.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), now - 15 * 24000L);
		helper.assertTrue(Math.abs(fineStore.totalAmount() - fineStore.capacity() * 31 / 32) <= 2, "a large fine cut gem should still be bright after fifteen days");

		ItemStack perfect = new ItemStack(SurgebindingItems.cut(Roshar.GemSize.LARGE, Roshar.Gemstone.RUBY).get());
		perfect.set(SurgebindingDataComponents.GEM_CUT.get(), GemCut.PERFECT);
		IInvestitureStore perfectStore = store(helper, perfect);
		perfectStore.insert(Stormlight.KEY, perfectStore.capacity(), false);
		perfect.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), now - 1000 * 24000L);
		helper.assertTrue(perfectStore.totalAmount() == perfectStore.capacity(), "a perfect cut gem leaked");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void cuttingKeepsTheGemAndWastesSome(GameTestHelper helper)
	{
		RandomSource random = RandomSource.create(42);
		GemData smallRuby = new GemData(Roshar.Gemstone.RUBY, GemForm.UNCUT, Gems.SMALL_VOLUME);

		ItemStack whole = GemCutting.cutWhole(smallRuby, random);
		helper.assertTrue(whole.is(SurgebindingItems.cut(Roshar.GemSize.SMALL, Roshar.Gemstone.RUBY).get()), "a small ruby should cut into a small cut ruby, got " + whole);

		for (int attempt = 0; attempt < 50; attempt++)
		{
			int volume = 0;
			int broams = 0;
			for (ItemStack sphere : GemCutting.cutIntoSpheres(smallRuby, random))
			{
				GemData data = Gems.get(sphere);
				helper.assertTrue(data != null && data.form() == GemForm.SPHERE && data.gem() == Roshar.Gemstone.RUBY, "cutting a ruby gave " + sphere);
				volume += data.volume() * sphere.getCount();
				if (data.volume() == Sphere.BROAM.volume())
				{
					broams += sphere.getCount();
				}
			}
			helper.assertTrue(volume > 0 && volume <= Gems.SMALL_VOLUME * 0.6, "spheres from a small gem held " + volume + " chips of gem");
			helper.assertTrue(broams >= 1, "a small gem should give at least one broam");
		}
		helper.succeed();
	}

	//jei shows these as the odds, so they have to match the station
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void cuttingOddsMatchWhatJeiShows(GameTestHelper helper)
	{
		int total = 0;
		for (GemCut cut : GemCut.values())
		{
			total += GemCutting.chanceOf(cut);
		}
		helper.assertTrue(total == 100, "cut chances add to " + total);

		RandomSource random = RandomSource.create(7);
		for (Roshar.GemSize size : Roshar.GemSize.values())
		{
			GemData data = new GemData(Roshar.Gemstone.SAPPHIRE, GemForm.UNCUT, Gems.volumeOf(size));
			for (int attempt = 0; attempt < 50; attempt++)
			{
				Map<Sphere, Integer> counts = new EnumMap<>(Sphere.class);
				for (ItemStack stack : GemCutting.cutIntoSpheres(data, random))
				{
					Sphere sphere = sphereOf(Gems.get(stack).volume());
					counts.merge(sphere, stack.getCount(), Integer::sum);
				}
				for (Sphere sphere : Sphere.values())
				{
					int got = counts.getOrDefault(sphere, 0);
					int max = GemCutting.maxSpheres(data, sphere);
					helper.assertTrue(got <= max, size + " gem gave " + got + " " + sphere + ", jei says up to " + max);
				}
			}
		}
		helper.succeed();
	}

	private static Sphere sphereOf(int volume)
	{
		for (Sphere sphere : Sphere.values())
		{
			if (sphere.volume() == volume)
			{
				return sphere;
			}
		}
		throw new IllegalArgumentException("no sphere holds " + volume);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void cuttingStationCutsAndBreaksAsOne(GameTestHelper helper)
	{
		BlockPos saw = new BlockPos(3, 2, 3);
		BlockState sawState = SurgebindingBlocks.GEM_CUTTING_STATION.getBlock().defaultBlockState().setValue(GemCuttingStationBlock.FACING, Direction.SOUTH);
		//south facing puts the bench to the east
		BlockPos bench = saw.east();
		helper.setBlock(saw, sawState);
		helper.setBlock(bench, sawState.setValue(GemCuttingStationBlock.PART, GemCuttingStationBlock.Part.BENCH));

		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack ruby = new ItemStack(SurgebindingItems.uncut(Roshar.GemSize.SMALL, Roshar.Gemstone.RUBY), 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, ruby);
		BlockPos absolute = helper.absolutePos(saw);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
		helper.getLevel().getBlockState(absolute).useItemOn(ruby, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
		helper.assertTrue(ruby.getCount() == 1, "the station didn't take the ruby");
		helper.assertItemEntityPresent(SurgebindingItems.cut(Roshar.GemSize.SMALL, Roshar.Gemstone.RUBY).get(), saw, 2);

		helper.setBlock(bench, Blocks.AIR);
		helper.assertBlockNotPresent(SurgebindingBlocks.GEM_CUTTING_STATION.getBlock(), saw);
		helper.succeed();
	}

	private static void assertCapacity(GameTestHelper helper, Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> gems, int beu)
	{
		for (var entry : gems.entrySet())
		{
			ItemStack stack = new ItemStack(entry.getValue().asItem());
			IInvestitureStore store = store(helper, stack);
			long expected = InvestitureUnits.fromBeu(beu);
			helper.assertTrue(store.capacity() == expected, entry.getKey() + " capacity was " + store.capacity() + ", expected " + expected);
			helper.assertTrue(store.insert(Stormlight.KEY, expected * 2, false) == expected, entry.getKey() + " didn't fill to exactly its capacity");
			helper.assertTrue(((GemstoneItem) stack.getItem()).getCapacity(stack) == expected, entry.getKey() + " item capacity was wrong");
		}
	}

	private static ItemStack sphere(Sphere sphere)
	{
		return new ItemStack(SurgebindingItems.sphere(sphere, Roshar.Gemstone.DIAMOND).asItem());
	}

	private static IInvestitureStore store(GameTestHelper helper, ItemStack stack)
	{
		IInvestitureStore store = CosmereItemCapabilities.getInvestitureStore(stack);
		if (store == null)
		{
			helper.fail(stack.getItem() + " has no investiture store");
		}
		return store;
	}
}
