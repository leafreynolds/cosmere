package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//the pool's emerald is a real liquid you swim in, and it stays where the lake put it
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class EmeraldPoolGameTests
{
	private static final BlockPos POOL = new BlockPos(3, 2, 3);

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void emeraldPoolIsSwumAndStaysStill(GameTestHelper helper)
	{
		final FluidType type = SurgebindingFluids.EMERALD_POOL.getType();
		helper.assertTrue(type.canSwim(null) && type.canDrownIn(null), "the emerald should be swum and held breath in");
		for (int x = 1; x <= 5; x++)
		{
			for (int z = 1; z <= 5; z++)
			{
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		helper.setBlock(POOL, SurgebindingFluids.EMERALD_POOL.getBlock());
		helper.setBlock(POOL.above(), Blocks.WATER);
		helper.runAfterDelay(60, () ->
		{
			helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(POOL)).is(SurgebindingFluids.EMERALD_POOL.getSource()),
					"water above should never wash the emerald out");
			for (Direction d : Direction.Plane.HORIZONTAL)
			{
				helper.assertTrue(!helper.getLevel().getFluidState(helper.absolutePos(POOL.relative(d)))
								.is(SurgebindingFluids.EMERALD_POOL.getFlowing()),
						"the emerald should never spread " + d);
			}
			helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(POOL.above())).is(Fluids.WATER),
					"the water should sit on top of it");
			//no gap of air drawn between the emerald and the water on it
			helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(POOL)).getOwnHeight() == 1f,
					"the emerald should fill its block to meet the water");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void emeraldPoolCannotBeBucketed(GameTestHelper helper)
	{
		helper.setBlock(POOL, SurgebindingFluids.EMERALD_POOL.getBlock());
		BlockPos at = helper.absolutePos(POOL);
		helper.assertTrue(SurgebindingFluids.EMERALD_POOL.getSource().getBucket() == Items.AIR,
				"the emerald should have no bucket");
		//buckets, dispensers and pumps all take a source through pickupBlock
		var block = SurgebindingFluids.EMERALD_POOL.getBlock();
		helper.assertTrue(block.pickupBlock(null, helper.getLevel(), at, helper.getLevel().getBlockState(at)).isEmpty(),
				"picking the emerald up should yield nothing");
		//tanks and modded pumps go through neoforge's fluid helper
		var picked = FluidUtil.tryPickUpFluid(new ItemStack(Items.BUCKET), null, helper.getLevel(), at, Direction.UP);
		helper.assertFalse(picked.isSuccess(), "an empty bucket should not take the emerald");
		helper.assertTrue(helper.getLevel().getFluidState(at).is(SurgebindingFluids.EMERALD_POOL.getSource()),
				"the emerald should still be there");
		helper.succeed();
	}
}
