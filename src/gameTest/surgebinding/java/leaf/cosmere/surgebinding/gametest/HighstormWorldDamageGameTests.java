package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.highstorm.HighstormWorldDamage;
import leaf.cosmere.surgebinding.common.highstorm.WorldDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//each world damage level strips only its share
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class HighstormWorldDamageGameTests
{
	//own batch for clear rays
	private static final String BATCH = "highstorm_world_damage";
	private static final BlockPos GROUND = new BlockPos(3, 1, 3);
	private static final BlockPos TOP = GROUND.above();

	private static void clear(GameTestHelper helper)
	{
		for (int x = 0; x <= 24; x++)
		{
			for (int z = 0; z <= 6; z++)
			{
				for (int y = 1; y <= 8; y++)
				{
					helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
				}
			}
		}
	}

	private static void column(GameTestHelper helper, BlockState ground, BlockState top)
	{
		clear(helper);
		helper.setBlock(GROUND, ground);
		helper.setBlock(TOP, top);
	}

	private static boolean hit(GameTestHelper helper, WorldDamage mode)
	{
		return HighstormWorldDamage.apply(helper.getLevel(), helper.absolutePos(TOP), 1.0, mode, 0);
	}

	private static void expect(GameTestHelper helper, BlockPos pos, Block block, String name)
	{
		helper.assertValueEqual(helper.getBlockState(pos).getBlock(), block, name);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, batch = BATCH)
	public static void eachLevelStripsItsShare(GameTestHelper helper)
	{
		final BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
		final BlockState stone = Blocks.STONE.defaultBlockState();
		final BlockState torch = Blocks.TORCH.defaultBlockState();
		final BlockState placedLeaves = Blocks.OAK_LEAVES.defaultBlockState()
				.setValue(LeavesBlock.PERSISTENT, true);
		final BlockState naturalLeaves = Blocks.OAK_LEAVES.defaultBlockState()
				.setValue(LeavesBlock.PERSISTENT, false)
				.setValue(LeavesBlock.DISTANCE, 1);

		//off changes nothing
		column(helper, grass, Blocks.SHORT_GRASS.defaultBlockState());
		helper.assertFalse(hit(helper, WorldDamage.OFF), "off broke a plant");
		expect(helper, TOP, Blocks.SHORT_GRASS, "off plant");

		//light strips plants
		helper.assertTrue(hit(helper, WorldDamage.LIGHT), "light kept a plant");
		expect(helper, TOP, Blocks.AIR, "light plant");

		//light puts out fire
		column(helper, Blocks.NETHERRACK.defaultBlockState(), Blocks.FIRE.defaultBlockState());
		helper.assertTrue(hit(helper, WorldDamage.LIGHT), "light kept a fire");
		expect(helper, TOP, Blocks.AIR, "light fire");

		//light spares placed leaves
		column(helper, placedLeaves, Blocks.AIR.defaultBlockState());
		helper.assertFalse(hit(helper, WorldDamage.LIGHT), "light broke placed leaves");
		expect(helper, GROUND, Blocks.OAK_LEAVES, "placed leaves");

		//light strips natural leaves
		column(helper, naturalLeaves, Blocks.AIR.defaultBlockState());
		helper.assertTrue(hit(helper, WorldDamage.LIGHT), "light kept natural leaves");
		expect(helper, GROUND, Blocks.AIR, "natural leaves");

		//light leaves torches alone
		column(helper, stone, torch);
		helper.assertFalse(hit(helper, WorldDamage.LIGHT), "light broke a torch");
		expect(helper, TOP, Blocks.TORCH, "light torch");

		//full knocks off exposed torches
		helper.assertTrue(hit(helper, WorldDamage.FULL), "full kept a torch");
		expect(helper, TOP, Blocks.AIR, "full torch");

		//full spares a torch behind an east wall
		column(helper, stone, torch);
		for (int z = 0; z <= 6; z++)
		{
			for (int y = 1; y <= 6; y++)
			{
				helper.setBlock(new BlockPos(5, y, z), stone);
			}
		}
		helper.assertFalse(hit(helper, WorldDamage.FULL), "full broke a sheltered torch");
		expect(helper, TOP, Blocks.TORCH, "sheltered torch");

		//full tears a loose block off a pillar
		column(helper, stone, Blocks.AIR.defaultBlockState());
		helper.setBlock(TOP, Blocks.DIRT);
		final boolean torn = HighstormWorldDamage.apply(helper.getLevel(),
				helper.absolutePos(TOP.above()), 1.0, WorldDamage.FULL, 0);
		helper.assertTrue(torn, "full kept a loose block");
		expect(helper, TOP, Blocks.AIR, "loose block");

		//light leaves loose blocks alone
		helper.setBlock(TOP, Blocks.DIRT);
		final boolean kept = HighstormWorldDamage.apply(helper.getLevel(),
				helper.absolutePos(TOP.above()), 1.0, WorldDamage.LIGHT, 0);
		helper.assertFalse(kept, "light broke a loose block");
		expect(helper, TOP, Blocks.DIRT, "light loose block");

		clear(helper);
		helper.succeed();
	}
}
