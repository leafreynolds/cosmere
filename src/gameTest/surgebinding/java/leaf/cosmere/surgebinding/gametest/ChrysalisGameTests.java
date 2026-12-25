package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import leaf.cosmere.surgebinding.common.worldgen.ChrysalisFeature;
import leaf.cosmere.surgebinding.common.worldgen.RosharMap;
import leaf.cosmere.surgebinding.common.worldgen.ShatteredPattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

//the chrysalis a chasmfiend leaves on the plateaus, and the gemheart inside
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class ChrysalisGameTests
{
	private static boolean isLargeGemheart(ItemStack stack)
	{
		return SurgebindingItems.uncuts(Roshar.GemSize.LARGE).values().stream()
				.anyMatch(gem -> stack.is(gem.get()));
	}

	//high over the test grid so a full size shell can't crush a neighbour's test
	private static final int SKY = 80;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void chrysalisesFavourTheTower(GameTestHelper helper)
	{
		final BlockPos tower = RosharMap.get().towerSite();
		helper.assertTrue(tower != null, "roshar sites should name the tower");
		helper.assertTrue(ShatteredPattern.towerEdge(tower.getX(), tower.getZ()) < 0,
				"the tower site should sit inside the tower outline");
		final RosharMap map = RosharMap.get();
		final BlockPos narak = map.narakSite();
		final double onTower = ChrysalisFeature.chance(tower.getX(), tower.getZ());
		final double centre = ChrysalisFeature.chance(narak.getX() + 200, narak.getZ() + 200);
		helper.assertTrue(onTower > centre * 3,
				"the tower should draw pupating fiends, " + onTower + " against " + centre);
		helper.assertTrue(centre == 1.0 / ChrysalisFeature.PLATEAU_ODDS,
				"central plateaus should keep their rarity, " + centre);
		//only near the centre, never out by the warcamps or the plains' rim
		final int rim = (int) (map.shatteredRadius() * 0.9);
		helper.assertTrue(ChrysalisFeature.chance(narak.getX() + rim, narak.getZ()) == 0,
				"the plains' rim should grow none");
		for (BlockPos camp : map.warcamps())
		{
			helper.assertTrue(ChrysalisFeature.chance(camp.getX(), camp.getZ()) == 0,
					"the warcamps should grow none, found one at " + camp);
		}
		//one or two across the whole tower top, not a field of them
		double expected = 0;
		for (int x = tower.getX() - 480; x <= tower.getX() + 480; x += 16)
		{
			for (int z = tower.getZ() - 480; z <= tower.getZ() + 480; z += 16)
			{
				if (ShatteredPattern.towerEdge(x, z) < 0)
				{
					expected += ChrysalisFeature.chance(x, z);
				}
			}
		}
		helper.assertTrue(expected > 0.5 && expected < 4, "the tower should hold one or two chrysalises, " + expected);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void chrysalisHoldsAGemheart(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final BlockPos base = helper.absolutePos(new BlockPos(3, SKY, 3));
		level.setBlockAndUpdate(base.below(), Blocks.STONE.defaultBlockState());
		ChrysalisFeature.build(level, base);
		final Block shell = SurgebindingBlocks.CHASMFIEND_CHRYSALIS.getBlock();
		helper.assertTrue(level.getBlockState(base.above()).is(SurgebindingBlocks.CHASMFIEND_CHRYSALIS_CORE.getBlock()),
				"the pupa should sit inside");
		//sealed in shell on every side
		for (BlockPos side : new BlockPos[]{base, base.above(2), base.above().east(), base.above().west(),
				base.above().north(), base.above().south()})
		{
			helper.assertTrue(level.getBlockState(side).is(shell), "shell should wrap the pupa at " + side);
		}
		//a big standing egg, its bottom set into the rock
		final int sink = ChrysalisFeature.SINK;
		final int up = ChrysalisFeature.TALL - sink - 1;
		final int across = (int) Math.floor(ChrysalisFeature.WIDE) - 1;
		final BlockPos belly = base.above(ChrysalisFeature.TALL / 2 - sink);
		helper.assertTrue(level.getBlockState(base.below(sink)).is(shell), "the egg's bottom should sit in the rock");
		helper.assertTrue(level.getBlockState(belly.east(across)).is(shell)
				&& level.getBlockState(belly.west(across)).is(shell)
				&& level.getBlockState(belly.south(across)).is(shell)
				&& level.getBlockState(belly.north(across)).is(shell), "should be about 14 blocks across");
		helper.assertTrue(level.getBlockState(base.above(up)).is(shell)
				&& level.getBlockState(base.above(up + 1)).isAir(), "should stand about 16 blocks over the ground");
		helper.assertTrue(level.getBlockState(base.east(across + 2)).isAir(), "should narrow toward its bottom");
		final BlockPos core = base.above();
		final List<ItemStack> drops = Block.getDrops(level.getBlockState(core), level, core, null);
		helper.assertTrue(drops.size() == 1 && isLargeGemheart(drops.get(0)),
				"the pupa should be cut out for one large gemheart, got " + drops);
		clear(level, base);
		helper.succeed();
	}

	//the place command skips the plateau odds and biome, so it always builds on solid ground
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void chrysalisPlacesByCommand(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final ConfiguredFeature<?, ?> feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
				.getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, Surgebinding.rl("chasmfiend_chrysalis")));
		final BlockPos base = helper.absolutePos(new BlockPos(3, SKY, 3));
		level.setBlockAndUpdate(base.below(), Blocks.STONE.defaultBlockState());
		for (int i = 0; i < 4; i++)
		{
			helper.assertTrue(feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), base),
					"the place command should build a chrysalis every time");
		}
		helper.assertTrue(level.getBlockState(base.above()).is(SurgebindingBlocks.CHASMFIEND_CHRYSALIS_CORE.getBlock()),
				"the command build should hold a pupa");
		helper.assertFalse(feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(),
				base.above(30)), "a chrysalis shouldn't build in the air");
		clear(level, base);
		helper.succeed();
	}

	private static void clear(ServerLevel level, BlockPos base)
	{
		final int reach = (int) Math.ceil(ChrysalisFeature.WIDE * 1.2) + 1;
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-reach, -ChrysalisFeature.SINK - 2, -reach),
				base.offset(reach, ChrysalisFeature.TALL + 2, reach)))
		{
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
	}
}
