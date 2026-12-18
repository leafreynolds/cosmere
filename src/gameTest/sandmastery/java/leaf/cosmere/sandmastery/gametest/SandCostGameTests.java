/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.gametest;

import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.TestPlayers;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.config.SandmasteryConfigs;
import leaf.cosmere.sandmastery.common.investiture.SandCharge;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.registries.SandmasteryDataComponents;
import leaf.cosmere.sandmastery.common.registries.SandmasteryItems;
import leaf.cosmere.sandmastery.common.utils.RibbonSand;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Sandmastery.MODID)
@PrefixGameTestTemplate(false)
public class SandCostGameTests
{
	private static final long LAYER = SandCharge.UNITS_PER_LAYER;

	//the floor is at y 1, so standing at y 2 is on it
	static FakePlayer master(GameTestHelper helper, int ribbons)
	{
		FakePlayer player = TestPlayers.standingAt(helper, new BlockPos(3, 2, 3));
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		spiritweb.giveManifestation(SandmasterySpiritwebSubmodule.power(Taldain.Mastery.STRIKE), ribbons);
		return player;
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void allocationClampsToRibbons(GameTestHelper helper)
	{
		FakePlayer player = master(helper, 3);
		SandmasterySpiritwebSubmodule ribbons = SandmasterySpiritwebSubmodule.get(SpiritwebCapability.get(player).orElseThrow());
		int elevate = Taldain.Mastery.ELEVATE.ordinal();

		ribbons.allocate(SandmasterySpiritwebSubmodule.RESERVE, 5, 3);
		helper.assertTrue(ribbons.getReserve() == 3, "reserve should stop at the 3 ribbons there are, has " + ribbons.getReserve());
		ribbons.allocate(elevate, 1, 3);
		helper.assertTrue(ribbons.getAllocated(Taldain.Mastery.ELEVATE) == 0, "allocated a ribbon with none dormant");

		ribbons.allocate(SandmasterySpiritwebSubmodule.RESERVE, -1, 3);
		ribbons.allocate(elevate, 2, 3);
		helper.assertTrue(ribbons.getAllocated(Taldain.Mastery.ELEVATE) == 1, "only the one dormant ribbon should move to elevate");
		ribbons.allocate(elevate, -5, 3);
		helper.assertTrue(ribbons.getAllocated(Taldain.Mastery.ELEVATE) == 0, "returning ribbons went below zero");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void chargedGroundTurnsBlack(GameTestHelper helper)
	{
		FakePlayer player = master(helper, 2);
		BlockPos sandPos = new BlockPos(4, 2, 3);
		helper.setBlock(sandPos, SandmasteryBlocks.TALDAIN_WHITE_SAND_LAYER.getBlock().defaultBlockState().setValue(BlockStateProperties.LAYERS, 4));

		long drawn = RibbonSand.draw(player);
		helper.assertTrue(drawn == 4 * LAYER, "drawing a 4 layer patch should give 4 layers, gave " + InvestitureUnits.format(drawn));
		BlockState after = helper.getBlockState(sandPos);
		helper.assertTrue(after.is(SandmasteryBlocks.TALDAIN_BLACK_SAND_LAYER.getBlock()) && after.getValue(BlockStateProperties.LAYERS) == 4, "drawn sand should go black and keep its layers");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void nearestGroundSandFirst(GameTestHelper helper)
	{
		FakePlayer player = master(helper, 2);
		BlockPos far = new BlockPos(6, 2, 6);
		BlockPos underfoot = new BlockPos(3, 1, 3);
		helper.setBlock(far, SandmasteryBlocks.TALDAIN_WHITE_SAND.getBlock());
		helper.setBlock(underfoot, SandmasteryBlocks.TALDAIN_WHITE_SAND.getBlock());

		RibbonSand.draw(player);
		helper.assertTrue(helper.getBlockState(underfoot).is(SandmasteryBlocks.TALDAIN_BLACK_SAND.getBlock()), "the sand underfoot should be drawn first");
		helper.assertTrue(helper.getBlockState(far).is(SandmasteryBlocks.TALDAIN_WHITE_SAND.getBlock()), "the far sand was drawn before the nearer sand");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void pouchWhenNoGroundSand(GameTestHelper helper)
	{
		FakePlayer player = master(helper, 2);
		ItemStack pouch = new ItemStack(SandmasteryItems.SAND_POUCH_ITEM.get());
		pouch.set(SandmasteryDataComponents.SAND_LAYERS.get(), 8);
		pouch.set(SandmasteryDataComponents.CHARGED_SAND_LAYERS.get(), 8);
		player.getInventory().setItem(0, pouch);

		ItemStack held = player.getInventory().getItem(0);
		helper.assertTrue(RibbonSand.draw(player) == LAYER, "with no charged ground a draw should take one layer from the pouch");
		helper.assertTrue(held.get(SandmasteryDataComponents.CHARGED_SAND_LAYERS.get()) == 7, "the pouch should have 7 charged layers left");
		helper.assertTrue(held.get(SandmasteryDataComponents.SAND_LAYERS.get()) == 8, "the spent layer should stay in the pouch as black sand");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void onlyActiveRibbonsCostWater(GameTestHelper helper)
	{
		FakePlayer player = master(helper, 3);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		SandmasterySpiritwebSubmodule ribbons = SandmasterySpiritwebSubmodule.get(spiritweb);
		int start = ribbons.getHydrationLevel();

		//upkeep is paid on tick 1 out of 20
		player.tickCount = 1;
		ribbons.tickServer(spiritweb);
		helper.assertTrue(ribbons.getHydrationLevel() == start, "dormant ribbons cost water");

		ribbons.allocate(SandmasterySpiritwebSubmodule.RESERVE, 2, 3);
		player.tickCount = 21;
		ribbons.tickServer(spiritweb);
		int expected = start - 2 * SandmasteryConfigs.SERVER.RIBBON_UPKEEP.get();
		helper.assertTrue(ribbons.getHydrationLevel() == expected, "two ribbons in reserve should cost " + (start - expected) + " water, cost " + (start - ribbons.getHydrationLevel()));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void actionsCostSandAndWater(GameTestHelper helper)
	{
		FakePlayer player = master(helper, 2);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		SandmasterySpiritwebSubmodule ribbons = SandmasterySpiritwebSubmodule.get(spiritweb);
		ribbons.setRibbonCharge(LAYER);
		int water = ribbons.getHydrationLevel();

		long sand = Math.round(2 * InvestitureUnits.fromBeu(SandmasteryConfigs.SERVER.SAND_PER_EFFORT.get()));
		helper.assertTrue(ribbons.spend(spiritweb, 2), "couldn't pay for 2 effort with a layer of charge");
		helper.assertTrue(ribbons.getRibbonCharge() == LAYER - sand, "2 effort should cost " + InvestitureUnits.format(sand));
		int waterCost = (int) (sand * SandmasteryConstants.CHARGE_PER_SAND_LAYER / (double) LAYER * SandmasteryConfigs.SERVER.HYDRATION_COST_MULTIPLIER.get());
		helper.assertTrue(water - ribbons.getHydrationLevel() == waterCost, "water should follow the sand, expected " + waterCost + " used " + (water - ribbons.getHydrationLevel()));

		long left = ribbons.getRibbonCharge();
		helper.assertFalse(ribbons.spend(spiritweb, 1000), "paid for more effort than the ribbons hold");
		helper.assertTrue(ribbons.getRibbonCharge() == left, "a failed action took charge");
		helper.succeed();
	}
}
