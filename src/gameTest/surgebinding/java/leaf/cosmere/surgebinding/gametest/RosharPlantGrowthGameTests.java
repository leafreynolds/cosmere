package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.TestPlayers;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.plants.LavisPolypBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.PrickletacBlock;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class RosharPlantGrowthGameTests
{
	private static final BlockPos PLANT = new BlockPos(1, 1, 1);
	private static final BlockPos STAND = new BlockPos(1, 1, 3);

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void boneMealStepsLavisOneStageAtATime(GameTestHelper helper)
	{
		stepsEveryAge(helper, SurgebindingBlocks.LAVIS_POLYP.getBlock().defaultBlockState(),
				LavisPolypBlock.AGE, LavisPolypBlock.MAX_AGE);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void boneMealStepsPrickletacOneAgeAtATime(GameTestHelper helper)
	{
		stepsEveryAge(helper, SurgebindingBlocks.PRICKLETAC.getBlock().defaultBlockState(),
				PrickletacBlock.AGE, PrickletacBlock.MAX_AGE);
		helper.succeed();
	}

	//roof blocks the last age
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void roofedPrickletacStopsShortOfItsLastAge(GameTestHelper helper)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		helper.setBlock(PLANT, SurgebindingBlocks.PRICKLETAC.getBlock().defaultBlockState()
				.setValue(PrickletacBlock.AGE, PrickletacBlock.MAX_AGE - 1));
		helper.setBlock(PLANT.above(), Blocks.STONE);
		final ServerLevel level = helper.getLevel();
		final BlockPos at = helper.absolutePos(PLANT);
		final BlockState state = level.getBlockState(at);
		helper.assertFalse(((BonemealableBlock) state.getBlock()).isValidBonemealTarget(level, at, state),
				"a roofed prickletac took bone meal");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void exhaledStormlightGrowsALookedAtPlant(GameTestHelper helper)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		helper.setBlock(PLANT, SurgebindingBlocks.LAVIS_POLYP.getBlock().defaultBlockState());
		//clear line of sight
		for (BlockPos open : BlockPos.betweenClosed(PLANT.south(), STAND.above(2)))
		{
			helper.setBlock(open, Blocks.AIR);
		}
		final FakePlayer radiant = TestPlayers.standingAt(helper, STAND);
		//seedlings are short, aim low
		radiant.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(Vec3.atBottomCenterOf(PLANT).add(0, 0.1, 0)));
		final SurgebindingSpiritwebSubmodule light = radiant(radiant);
		light.setStormlight(light.maxStormlight());
		final long before = light.getStormlight();
		helper.assertTrue(before > 0, "the test radiant holds no light");

		final HitResult hit = radiant.pick(radiant.blockInteractionRange(), 1, false);
		final String seen = hit instanceof BlockHitResult block
		                    ? block.getBlockPos() + " " + helper.getLevel().getBlockState(block.getBlockPos())
		                    : hit.getType().toString();
		helper.assertTrue(light.growLookedAtPlant(radiant), "exhaling at the polyp didn't grow it, looking at "
				+ seen + " for " + helper.absolutePos(PLANT));
		helper.assertBlockProperty(PLANT, LavisPolypBlock.AGE, 1);
		helper.assertTrue(light.getStormlight() < before && light.getStormlight() > 0,
				"one stage should cost some light and keep the rest held, holds " + light.getStormlight()
						+ " of " + before);

		//grown plants take nothing
		helper.setBlock(PLANT, SurgebindingBlocks.LAVIS_POLYP.getBlock().defaultBlockState()
				.setValue(LavisPolypBlock.AGE, LavisPolypBlock.MAX_AGE));
		final long held = light.getStormlight();
		helper.assertFalse(light.growLookedAtPlant(radiant), "a grown polyp took light");
		helper.assertTrue(light.getStormlight() == held, "light was spent on a grown polyp");
		helper.succeed();
	}

	private static void stepsEveryAge(GameTestHelper helper, BlockState seedling, IntegerProperty age, int maxAge)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		helper.setBlock(PLANT, seedling);
		final ServerLevel level = helper.getLevel();
		final BlockPos at = helper.absolutePos(PLANT);
		for (int expected = 1; expected <= maxAge; expected++)
		{
			final BlockState state = level.getBlockState(at);
			final BonemealableBlock plant = (BonemealableBlock) state.getBlock();
			helper.assertTrue(plant.isValidBonemealTarget(level, at, state), "won't take bone meal at age "
					+ (expected - 1));
			plant.performBonemeal(level, level.random, at, state);
			helper.assertBlockProperty(PLANT, age, expected);
		}
		final BlockState grown = level.getBlockState(at);
		helper.assertFalse(((BonemealableBlock) grown.getBlock()).isValidBonemealTarget(level, at, grown),
				"still takes bone meal fully grown");
	}

	private static SurgebindingSpiritwebSubmodule radiant(FakePlayer player)
	{
		final ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		final SurgebindingSpiritwebSubmodule submodule = SurgebindingSpiritwebSubmodule.getSubmodule(spiritweb);
		submodule.tickServer(spiritweb);
		spiritweb.giveManifestation(SurgebindingManifestations.SURGEBINDING_POWERS
				.get(Roshar.Surges.PROGRESSION).getManifestation(), 1);
		return submodule;
	}
}
