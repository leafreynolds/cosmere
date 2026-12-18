package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.CremLayerBlock;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.CremSettling;
import leaf.cosmere.surgebinding.common.highstorm.HighstormExposure;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
import leaf.cosmere.surgebinding.common.worldgen.CremBands;
import leaf.cosmere.surgebinding.common.worldgen.CremCrustFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import leaf.cosmere.surgebinding.common.worldgen.CremCrustConfiguration;
import leaf.cosmere.surgebinding.common.worldgen.InChunkPlacement;
import leaf.cosmere.surgebinding.common.worldgen.ClearOfOathgatesPlacement;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateKind;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateLayout;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgatePiece;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgatePlatform;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.WorldCanvas;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

//storms leave one layer, it sets, worldgen packs a crust
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class CremGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void noCremInShinovar(GameTestHelper helper)
	{
		helper.assertValueEqual(CremSettling.chance(-26688, 64, -3807, 3.0), 0.0, "shinovar chance");
		//north, middle and south of shinovar
		for (int[] p : new int[][]{{-25584, -9648}, {-27696, -7280}, {-29232, -596}})
		{
			helper.assertValueEqual(CremSettling.chance(p[0], 64, p[1], 3.0), 0.0,
					"shinovar chance at " + p[0] + "," + p[1]);
		}
		//only shinovar is sheltered, western iri past the range still gets crem
		helper.assertTrue(CremSettling.chance(-21000, 64, -9931, 3.0) > 0, "western iri should get crem");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void cremOnlyOnNaturalGround(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.OAK_PLANKS);
		helper.setBlock(new BlockPos(3, 1, 1), Blocks.GLASS);
		helper.setBlock(new BlockPos(5, 1, 1), Blocks.BRICKS);
		helper.setBlock(new BlockPos(1, 1, 3), Blocks.STONE);
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.GRASS_BLOCK);
		helper.setBlock(new BlockPos(5, 1, 3), SurgebindingBlocks.PACKED_CREM.getBlock());

		for (int x : new int[]{1, 3, 5})
		{
			final BlockPos cell = helper.absolutePos(new BlockPos(x, 2, 1));
			helper.assertFalse(CremSettling.addLayer(level, cell), "crem on a build block at x " + x);
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(x, 2, 1));
		}
		for (int x : new int[]{1, 3, 5})
		{
			final BlockPos cell = helper.absolutePos(new BlockPos(x, 2, 3));
			helper.assertTrue(CremSettling.addLayer(level, cell), "no crem on natural ground at x " + x);
			helper.assertBlockPresent(SurgebindingBlocks.CREM.getBlock(), new BlockPos(x, 2, 3));
		}

		//stacks to a full block
		final BlockPos stone = helper.absolutePos(new BlockPos(1, 2, 3));
		for (int layer = 2; layer <= CremSettling.MAX_LAYERS; layer++)
		{
			helper.assertTrue(CremSettling.addLayer(level, stone), "layer " + layer);
		}
		helper.assertFalse(CremSettling.addLayer(level, stone), "past a full block");
		final BlockState capped = level.getBlockState(stone);
		helper.assertValueEqual(capped.getValue(CremLayerBlock.LAYERS), 8, "layers");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void playersStackCremToAFullBlock(GameTestHelper helper)
	{
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
		helper.setBlock(new BlockPos(3, 1, 1), Blocks.STONE);
		final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		//standing clear, a player in the cell blocks the next layer
		final Vec3 clear = helper.absoluteVec(new Vec3(5.5, 2, 5.5));
		player.moveTo(clear.x, clear.y, clear.z);
		final BlockPos soft = new BlockPos(1, 2, 1);
		final BlockPos hard = new BlockPos(3, 2, 1);
		for (int layer = 1; layer <= 8; layer++)
		{
			placeOnTop(helper, player, SurgebindingBlocks.CREM.getBlock(), soft);
			placeOnTop(helper, player, SurgebindingBlocks.HARDENED_CREM.getBlock(), hard);
		}
		helper.assertBlockProperty(soft, CremLayerBlock.LAYERS, 8);
		helper.assertBlockPresent(Blocks.AIR, soft.above());
		//a full soft block that hasn't set takes a fresh layer on top
		placeOnTop(helper, player, SurgebindingBlocks.CREM.getBlock(), soft.above());
		helper.assertBlockProperty(soft.above(), CremLayerBlock.LAYERS, 1);
		//a full hardened stack is packed crem
		helper.assertBlockPresent(SurgebindingBlocks.PACKED_CREM.getBlock(), hard);
		helper.assertBlockPresent(Blocks.AIR, hard.above());
		helper.succeed();
	}

	//stray blocks high over the test area fool the crust's heightmap, tests all sit far below
	//under the five block gap between test boxes
	private static final int CLEAR_MARGIN = 4;

	private static void clearOverhead(ServerLevel level, BlockPos corner, int sizeX, int sizeZ)
	{
		final int margin = CLEAR_MARGIN;
		final int floor = corner.getY() + 8;
		final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = corner.getX() - margin; x < corner.getX() + sizeX + margin; x++)
		{
			for (int z = corner.getZ() - margin; z < corner.getZ() + sizeZ + margin; z++)
			{
				for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y > floor; y--)
				{
					level.setBlock(pos.set(x, y - 1, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	//crust in any band shade, or the loose patch noise puts on that column
	private static void assertCrust(GameTestHelper helper, BlockPos pos)
	{
		final BlockState state = helper.getBlockState(pos);
		helper.assertTrue(state.is(SurgebindingTags.Blocks.PACKED_CREMS) || isPatch(helper, pos, state),
				"expected crust at " + pos + ", got " + state.getBlock());
	}

	//this block, or the patch that covers it where the test happened to land
	private static void assertCrustBlock(GameTestHelper helper, Block block, BlockPos pos)
	{
		final BlockState state = helper.getBlockState(pos);
		helper.assertTrue(state.is(block) || isPatch(helper, pos, state),
				"expected " + block + " at " + pos + ", got " + state.getBlock());
	}

	private static boolean isPatch(GameTestHelper helper, BlockPos pos, BlockState state)
	{
		final BlockPos at = helper.absolutePos(pos);
		return state == CremCrustFeature.surfacePatch(at.getX(), at.getZ());
	}

	//one above the highest solid block in the test's own height
	private static int topWithin(ServerLevel level, BlockPos base, int height)
	{
		for (int y = base.getY() + height; y >= base.getY(); y--)
		{
			if (!level.getBlockState(new BlockPos(base.getX(), y, base.getZ())).isAir())
			{
				return y + 1;
			}
		}
		return base.getY();
	}

	//click the top of cell with block in hand, placeAt clicks one past the pos it is given
	private static void placeOnTop(GameTestHelper helper, Player player, Block block, BlockPos cell)
	{
		final ItemStack stack = new ItemStack(block);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		helper.placeAt(player, stack, cell.below(), Direction.UP);
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void cremShadesTakeStormCrem(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(1, 1, 1), SurgebindingBlocks.PALE_PACKED_CREM.getBlock());
		helper.setBlock(new BlockPos(3, 1, 1), SurgebindingBlocks.DARK_PACKED_CREM.getBlock());
		helper.assertTrue(CremSettling.addLayer(level, helper.absolutePos(new BlockPos(1, 2, 1))), "crem on pale");
		helper.assertTrue(CremSettling.addLayer(level, helper.absolutePos(new BlockPos(3, 2, 1))), "crem on dark");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void cremShadeRecipes(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final ItemStack packed = new ItemStack(SurgebindingBlocks.PACKED_CREM.getBlock());
		final ItemStack baked = level.getRecipeManager()
				.getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(packed), level)
				.map(r -> r.value().getResultItem(level.registryAccess()))
				.orElse(ItemStack.EMPTY);
		helper.assertTrue(baked.is(SurgebindingBlocks.PALE_PACKED_CREM.asItem()), "packed crem smelts to pale, got " + baked);

		for (ItemStack fuel : List.of(new ItemStack(Items.COAL), new ItemStack(Items.CHARCOAL)))
		{
			final List<ItemStack> grid = new java.util.ArrayList<>(java.util.Collections.nCopies(9, packed));
			grid.set(4, fuel);
			final CraftingInput input = CraftingInput.of(3, 3, grid);
			final ItemStack pressed = level.getRecipeManager()
					.getRecipeFor(RecipeType.CRAFTING, input, level)
					.map(r -> r.value().assemble(input, level.registryAccess()))
					.orElse(ItemStack.EMPTY);
			helper.assertTrue(pressed.is(SurgebindingBlocks.DARK_PACKED_CREM.asItem()) && pressed.getCount() == 8,
					"packed crem round " + fuel + " makes 8 dark, got " + pressed);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void bandsAreStableAndStriped(GameTestHelper helper)
	{
		final java.util.Set<Block> seen = new java.util.HashSet<>();
		for (int y = 40; y < 55; y++)
		{
			helper.assertTrue(CremBands.at(123, y, -456) == CremBands.at(123, y, -456), "same spot, same band");
			seen.add(CremBands.at(123, y, -456).getBlock());
		}
		helper.assertTrue(seen.size() == 3, "a 15 block column shows all three shades, got " + seen);
		for (int x = -300; x < 300; x++)
		{
			helper.assertTrue(Math.abs(CremBands.wobble(x + 1, 77) - CremBands.wobble(x, 77)) <= 1,
					"bands step at most one block between neighbours at x " + x);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void crustTreatsShadesAsCrust(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final BlockPos corner = helper.absolutePos(BlockPos.ZERO);
		clearOverhead(level, corner, 7, 7);
		//a shaded crust column already standing is crust, not ground to bury again
		helper.setBlock(new BlockPos(1, 1, 1), SurgebindingBlocks.PALE_PACKED_CREM.getBlock());
		helper.setBlock(new BlockPos(1, 2, 1), SurgebindingBlocks.DARK_PACKED_CREM.getBlock());
		helper.setBlock(new BlockPos(5, 1, 1), SurgebindingBlocks.PACKED_CREM.getBlock());
		helper.setBlock(new BlockPos(5, 2, 1), SurgebindingBlocks.PACKED_CREM.getBlock());
		for (int x : new int[]{1, 5})
		{
			final BlockPos at = helper.absolutePos(new BlockPos(x, 0, 1));
			CremCrustFeature.crustColumn(level, at.getX(), at.getZ(), 2, Integer.MAX_VALUE);
		}
		helper.assertBlockPresent(SurgebindingBlocks.PALE_PACKED_CREM.getBlock(), new BlockPos(1, 1, 1));
		assertCrustBlock(helper, SurgebindingBlocks.DARK_PACKED_CREM.getBlock(), new BlockPos(1, 2, 1));
		helper.assertValueEqual(topWithin(level, helper.absolutePos(new BlockPos(1, 0, 1)), 12),
				topWithin(level, helper.absolutePos(new BlockPos(5, 0, 1)), 12), "shaded crust height");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void cremDriesInStagesNotAtOnce(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
		helper.setBlock(new BlockPos(3, 2, 3), SurgebindingBlocks.CREM.getBlock());
		final BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
		final IRoshar roshar = new RosharCapability(level);
		for (int i = 0; i < 200 && roshar.stormAt(pos).inStorm(); i++)
		{
			roshar.shiftStorm(0.5);
		}
		//every roll lands, so only the stage count stands between fresh crem and set crem
		final RandomSource lucky = new net.minecraft.world.level.levelgen.LegacyRandomSource(1)
		{
			@Override
			public double nextDouble()
			{
				return 0;
			}
		};
		for (int stage = 1; stage < CremLayerBlock.DRY_STAGES; stage++)
		{
			CremSettling.hardenIfDue(level, roshar, pos, lucky);
			helper.assertTrue(CremSettling.isCrem(level.getBlockState(pos)), "set after only " + stage + " rolls");
		}
		CremSettling.hardenIfDue(level, roshar, pos, lucky);
		helper.assertBlockPresent(SurgebindingBlocks.HARDENED_CREM.getBlock(), new BlockPos(3, 2, 3));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void fullCremSetsIntoPackedCrem(GameTestHelper helper)
	{
		helper.assertTrue(CremSettling.hardened(8).is(SurgebindingBlocks.PACKED_CREM.getBlock()), "full stack packs");
		final BlockState seven = CremSettling.hardened(7);
		helper.assertTrue(seven.is(SurgebindingBlocks.HARDENED_CREM.getBlock()), "seven layers harden");
		helper.assertValueEqual(seven.getValue(CremLayerBlock.LAYERS), 7, "hardened layers");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void stormsLeaveOneLayer(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
		final BlockPos cell = helper.absolutePos(new BlockPos(3, 2, 3));

		helper.assertTrue(CremSettling.stormLayer(level, cell), "first storm layer");
		helper.assertFalse(CremSettling.stormLayer(level, cell), "second storm layer");
		helper.assertBlockProperty(new BlockPos(3, 2, 3), CremLayerBlock.LAYERS, 1);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void stormColumnPassLeavesCrem(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		for (int x = 1; x <= 5; x++)
		{
			for (int z = 1; z <= 5; z++)
			{
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		final BlockPos mid = helper.absolutePos(new BlockPos(3, 2, 3));
		//the test's barrier wall would shelter it from the east
		for (int x = 4; x <= 24; x++)
		{
			for (int y = 0; y <= 14; y++)
			{
				for (int z = -1; z <= 7; z++)
				{
					final BlockPos at = mid.offset(x - 3, y - 2, z - 3);
					if (level.getBlockState(at).is(Blocks.BARRIER))
					{
						level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
		}
		final IRoshar roshar = new RosharCapability(level);
		final HighstormSchedule schedule = roshar.schedule();
		final double now = roshar.rosharDay();
		final double arrival = schedule.nextArrival(now + 1, mid.getX()).orElseThrow();
		roshar.shiftStorm(arrival - now + 0.0001);
		roshar.shiftStorm(roshar.stormAt(mid).lap().days() * 0.3);

		final BlockPos cell = CremSettling.cell(level, mid.getX(), mid.getZ());
		helper.assertValueEqual(cell, mid, "column cell");
		helper.assertTrue(roshar.stormAt(cell).inStorm(), "storm over the cell");
		helper.assertFalse(roshar.inCalmTop(cell), "cell in the calm top");
		helper.assertTrue(CremSettling.chance(mid.getX(), mid.getY(), mid.getZ(), 1) > 0, "settle chance");
		helper.assertTrue(HighstormExposure.isExposed(level, Vec3.atCenterOf(cell)), "cell exposed, sky "
				+ level.getBrightness(LightLayer.SKY, cell)
				+ " flat " + firstHit(level, cell, new Vec3(1, 0, 0)) + " rising " + firstHit(level, cell, new Vec3(1, 0.5, 0).normalize()));
		helper.assertTrue(CremSettling.canSettle(level, cell), "cell can settle");

		final RandomSource random = RandomSource.create(11);
		for (int i = 0; i < 2000; i++)
		{
			CremSettling.onColumn(level, roshar, mid.getX() - 2 + random.nextInt(5), mid.getZ() - 2 + random.nextInt(5), random);
		}
		helper.assertBlockPresent(SurgebindingBlocks.CREM.getBlock(), new BlockPos(3, 2, 3));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void hardenedCremTakesNoMore(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
		helper.setBlock(new BlockPos(3, 2, 3), SurgebindingBlocks.HARDENED_CREM.getBlock());

		final BlockPos cell = helper.absolutePos(new BlockPos(3, 2, 3));
		helper.assertFalse(CremSettling.addLayer(level, cell), "layer on hardened crem");
		helper.assertFalse(CremSettling.stormLayer(level, cell), "storm layer on hardened crem");
		helper.assertBlockProperty(new BlockPos(3, 2, 3), CremLayerBlock.LAYERS, 1);
		helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 3, 3));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void cremSetsKeepingItsHeight(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
		helper.setBlock(new BlockPos(3, 2, 3), SurgebindingBlocks.CREM.getBlock().defaultBlockState()
				.setValue(CremLayerBlock.LAYERS, 2));
		final BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));

		//test level stands in for roshar, between storms
		final IRoshar roshar = new RosharCapability(level);
		for (int i = 0; i < 200 && roshar.stormAt(pos).inStorm(); i++)
		{
			roshar.shiftStorm(0.5);
		}
		helper.assertFalse(roshar.stormAt(pos).inStorm(), "no calm found");

		final RandomSource random = RandomSource.create(7);
		for (int i = 0; i < 20000 && CremSettling.isCrem(level.getBlockState(pos)); i++)
		{
			CremSettling.hardenIfDue(level, roshar, pos, random);
		}
		helper.assertBlockPresent(SurgebindingBlocks.HARDENED_CREM.getBlock(), new BlockPos(3, 2, 3));
		helper.assertBlockProperty(new BlockPos(3, 2, 3), CremLayerBlock.LAYERS, 2);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void crustPacksOpenGround(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		for (int y = 1; y <= 3; y++)
		{
			helper.setBlock(new BlockPos(1, y, 1), Blocks.STONE);
			helper.setBlock(new BlockPos(3, y, 1), Blocks.OAK_PLANKS);
			helper.setBlock(new BlockPos(5, y, 1), Blocks.STONE);
		}
		helper.setBlock(new BlockPos(5, 4, 1), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));

		clearOverhead(level, helper.absolutePos(BlockPos.ZERO), 7, 7);
		for (int x : new int[]{1, 3, 5})
		{
			final BlockPos at = helper.absolutePos(new BlockPos(x, 0, 1));
			CremCrustFeature.crustColumn(level, at.getX(), at.getZ(), 2, Integer.MAX_VALUE);
		}
		assertCrust(helper, new BlockPos(1, 3, 1));
		assertCrust(helper, new BlockPos(1, 2, 1));
		helper.assertBlockPresent(Blocks.STONE, new BlockPos(1, 1, 1));
		helper.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(3, 3, 1));
		helper.assertBlockPresent(Blocks.STONE, new BlockPos(5, 3, 1));
		helper.succeed();
	}

	//frostlands snow lies over crem, it doesn't keep it off
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void crustFormsUnderSnow(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		for (int y = 1; y <= 3; y++)
		{
			helper.setBlock(new BlockPos(1, y, 1), Blocks.STONE);
		}
		clearOverhead(level, helper.absolutePos(BlockPos.ZERO), 7, 7);
		helper.setBlock(new BlockPos(1, 4, 1), Blocks.SNOW);
		final BlockPos at = helper.absolutePos(new BlockPos(1, 0, 1));
		CremCrustFeature.crustColumn(level, at.getX(), at.getZ(), 2, Integer.MAX_VALUE);
		assertCrust(helper, new BlockPos(1, 3, 1));
		assertCrust(helper, new BlockPos(1, 2, 1));
		helper.assertBlockPresent(Blocks.SNOW, new BlockPos(1, 4, 1));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void crustBuriesStructures(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		for (int y = 1; y <= 3; y++)
		{
			helper.setBlock(new BlockPos(3, y, 3), Blocks.STONE_BRICKS);
		}
		final List<BoundingBox> builds = List.of(BoundingBox.fromCorners(
				helper.absolutePos(new BlockPos(3, 1, 3)), helper.absolutePos(new BlockPos(3, 3, 3))));
		final BlockPos corner = helper.absolutePos(new BlockPos(1, 0, 1));
		clearOverhead(level, corner, 5, 5);
		CremCrustFeature.buryArea(level, corner.getX(), corner.getZ(), 5, 5, builds, 2, Integer.MAX_VALUE, new boolean[25]);

		//the pillar keeps its blocks under a roof of two
		helper.assertBlockPresent(Blocks.STONE_BRICKS, new BlockPos(3, 3, 3));
		assertCrust(helper, new BlockPos(3, 4, 3));
		assertCrust(helper, new BlockPos(3, 5, 3));
		helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 6, 3));
		//its sides drift full height two blocks out
		assertCrust(helper, new BlockPos(1, 2, 3));
		assertCrust(helper, new BlockPos(1, 5, 3));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void crustFillsRecessesNotRooms(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		for (int x = 2; x <= 6; x++)
		{
			for (int y = 2; y <= 4; y++)
			{
				for (int z = 2; z <= 6; z++)
				{
					helper.setBlock(new BlockPos(x, y, z), Blocks.STONE_BRICKS);
				}
			}
		}
		//a sealed room and a recess under a lintel
		helper.setBlock(new BlockPos(4, 3, 4), Blocks.AIR);
		helper.setBlock(new BlockPos(2, 3, 4), Blocks.AIR);
		final List<BoundingBox> builds = List.of(BoundingBox.fromCorners(
				helper.absolutePos(new BlockPos(2, 2, 2)), helper.absolutePos(new BlockPos(6, 4, 6))));
		final BlockPos corner = helper.absolutePos(new BlockPos(0, 0, 0));
		clearOverhead(level, corner, 9, 9);
		CremCrustFeature.buryArea(level, corner.getX(), corner.getZ(), 9, 9, builds, 2, Integer.MAX_VALUE, new boolean[81]);

		assertCrust(helper, new BlockPos(2, 3, 4));
		helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 3, 4));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void crustLeavesCavesUnderBuilds(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		for (int x = 0; x <= 8; x++)
		{
			for (int z = 0; z <= 8; z++)
			{
				for (int y = 1; y <= 3; y++)
				{
					helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
				}
				if (x >= 2 && x <= 6 && z >= 2 && z <= 6)
				{
					helper.setBlock(new BlockPos(x, 4, z), Blocks.STONE_BRICKS);
				}
			}
		}
		//a cave under the build's edge running out past its box
		helper.setBlock(new BlockPos(6, 2, 4), Blocks.AIR);
		helper.setBlock(new BlockPos(7, 2, 4), Blocks.AIR);
		final List<BoundingBox> builds = List.of(BoundingBox.fromCorners(
				helper.absolutePos(new BlockPos(2, 1, 2)), helper.absolutePos(new BlockPos(6, 4, 6))));
		final BlockPos corner = helper.absolutePos(new BlockPos(0, 0, 0));
		clearOverhead(level, corner, 9, 9);
		CremCrustFeature.buryArea(level, corner.getX(), corner.getZ(), 9, 9, builds, 2, Integer.MAX_VALUE, new boolean[81]);

		helper.assertBlockPresent(Blocks.AIR, new BlockPos(6, 2, 4));
		helper.assertBlockPresent(Blocks.AIR, new BlockPos(7, 2, 4));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void crustDriftsDeeperToWindward(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		//all inside the 7x7 floor, columns past it have no ground
		for (int y = 2; y <= 6; y++)
		{
			helper.setBlock(new BlockPos(3, y, 3), Blocks.STONE_BRICKS);
		}
		final List<BoundingBox> builds = List.of(BoundingBox.fromCorners(
				helper.absolutePos(new BlockPos(3, 2, 3)), helper.absolutePos(new BlockPos(3, 6, 3))));
		final BlockPos corner = helper.absolutePos(new BlockPos(0, 0, 0));
		clearOverhead(level, corner, 7, 7);
		CremCrustFeature.buryArea(level, corner.getX(), corner.getZ(), 7, 7, builds, 2, Integer.MAX_VALUE, new boolean[49]);

		//storms come from the east, so the drift stands taller there than in the lee
		final BlockPos lee = helper.absolutePos(new BlockPos(0, 0, 3));
		final BlockPos wind = helper.absolutePos(new BlockPos(6, 0, 3));
		//other tests build overhead, so the heightmap can't be trusted here
		final int leeTop = topWithin(level, lee, 12);
		final int windTop = topWithin(level, wind, 12);
		if (HighstormSchedule.ramp(wind.getX()) > 0.25)
		{
			helper.assertTrue(windTop > leeTop, "windward " + windTop + " lee " + leeTop);
		}
		else
		{
			helper.assertTrue(windTop >= leeTop, "windward " + windTop + " lee " + leeTop);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void crustLeavesNaturalGroundInStructureBoxes(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		//a natural step inside a structure's box, no building on it
		for (int x = 0; x <= 6; x++)
		{
			for (int z = 0; z <= 6; z++)
			{
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		for (int y = 2; y <= 6; y++)
		{
			helper.setBlock(new BlockPos(3, y, 3), Blocks.STONE);
		}
		final List<BoundingBox> builds = List.of(BoundingBox.fromCorners(
				helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(6, 6, 6))));
		final BlockPos corner = helper.absolutePos(new BlockPos(0, 0, 0));
		clearOverhead(level, corner, 7, 7);
		CremCrustFeature.buryArea(level, corner.getX(), corner.getZ(), 7, 7, builds, 2, Integer.MAX_VALUE, new boolean[49]);

		helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 2, 3));
		helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 7, 3));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void blobsOnlyReplaceCrem(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		for (int x = 1; x <= 5; x++)
		{
			for (int y = 1; y <= 3; y++)
			{
				for (int z = 1; z <= 5; z++)
				{
					helper.setBlock(new BlockPos(x, y, z), x <= 3
					                                       ? SurgebindingBlocks.PACKED_CREM.getBlock()
					                                       : Blocks.STONE_BRICKS);
				}
			}
		}
		final ConfiguredFeature<?, ?> blob = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
				.getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, Surgebinding.rl("crem_cobble_blob")));
		final RandomSource random = RandomSource.create(5);
		for (int i = 0; i < 20; i++)
		{
			blob.place(level, level.getChunkSource().getGenerator(), random, helper.absolutePos(new BlockPos(3, 2, 3)));
		}
		boolean cobble = false;
		for (int x = 1; x <= 5; x++)
		{
			for (int y = 1; y <= 3; y++)
			{
				for (int z = 1; z <= 5; z++)
				{
					final BlockState state = helper.getBlockState(new BlockPos(x, y, z));
					cobble |= state.is(SurgebindingBlocks.CREM_COBBLE.getBlock());
					if (x > 3)
					{
						helper.assertTrue(state.is(Blocks.STONE_BRICKS), "blob touched a build at " + x + " " + y + " " + z);
					}
				}
			}
		}
		helper.assertTrue(cobble, "no crem cobble in the crem");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void crustRunsItsVarietyAfter(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final ConfiguredFeature<?, ?> crust = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
				.getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, Surgebinding.rl("crem_crust")));
		helper.assertTrue(crust.config() instanceof CremCrustConfiguration, "crust config " + crust.config());
		final java.util.Set<String> after = new java.util.HashSet<>();
		((CremCrustConfiguration) crust.config()).after()
				.forEach(h -> h.unwrapKey().ifPresent(k -> after.add(k.location().getPath())));
		for (String name : List.of("crem_cobble_blob", "crem_tuff_blob", "crem_gravel_blob",
				"crem_pale_blob", "crem_dark_blob"))
		{
			helper.assertTrue(after.contains(name), "crust doesn't run " + name + ", runs " + after);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void surfacePatchesClusterAndVary(GameTestHelper helper)
	{
		final int size = 768;
		final int cell = 48;
		int cobble = 0;
		int gravel = 0;
		int bareCells = 0;
		int busyCells = 0;
		final int[] perCell = new int[(size / cell) * (size / cell)];
		for (int x = 0; x < size; x++)
		{
			for (int z = 0; z < size; z++)
			{
				final BlockState patch = CremCrustFeature.surfacePatch(x + 9000, z - 4000);
				helper.assertTrue(patch == CremCrustFeature.surfacePatch(x + 9000, z - 4000), "patch not stable");
				if (patch == null)
				{
					continue;
				}
				perCell[(x / cell) * (size / cell) + z / cell]++;
				if (patch.is(SurgebindingBlocks.CREM_COBBLE.getBlock()))
				{
					cobble++;
				}
				else if (patch.is(Blocks.GRAVEL))
				{
					gravel++;
				}
			}
		}
		for (int count : perCell)
		{
			bareCells += count == 0 ? 1 : 0;
			busyCells += count > cell * cell / 10 ? 1 : 0;
		}
		final double area = size * (double) size;
		helper.assertTrue(cobble / area > 0.02 && cobble / area < 0.15, "cobble share " + cobble / area);
		helper.assertTrue(gravel / area > 0.005 && gravel / area < 0.1, "gravel share " + gravel / area);
		//clustered: plenty of bare stretches and some busy ones, not one patch per chunk
		helper.assertTrue(bareCells > perCell.length / 5, "bare cells " + bareCells + " of " + perCell.length
				+ " busy " + busyCells + " cobble " + cobble / area + " gravel " + gravel / area);
		helper.assertTrue(busyCells > 0, "no busy cells");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void varietyStaysInItsChunk(GameTestHelper helper)
	{
		final InChunkPlacement inset = new InChunkPlacement(5);
		final RandomSource random = RandomSource.create(3);
		final BlockPos corner = new BlockPos(-4096, 70, 8192);
		for (int i = 0; i < 2000; i++)
		{
			final BlockPos at = inset.getPositions(null, random, corner).findFirst().orElseThrow();
			final int dx = at.getX() - corner.getX();
			final int dz = at.getZ() - corner.getZ();
			helper.assertTrue(dx >= 5 && dx <= 10 && dz >= 5 && dz <= 10 && at.getY() == 70,
					"placed at " + dx + " " + dz + " outside the inset");
		}
		//every blob and patch the crust runs keeps clear of the chunk edge
		final ConfiguredFeature<?, ?> crust = helper.getLevel().registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
				.getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, Surgebinding.rl("crem_crust")));
		((CremCrustConfiguration) crust.config()).after().forEach(h -> helper.assertTrue(
				h.value().placement().stream().anyMatch(InChunkPlacement.class::isInstance),
				h.unwrapKey().map(Object::toString).orElse("?") + " can spill into the next chunk"));
		helper.assertTrue(CLEAR_MARGIN < 5, "overhead clearing reaches the next test box");
		helper.succeed();
	}

	//thaylen's calcite and terracotta paving take no crust, nothing places on the platform
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void oathgatePlatformsStaySwept(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final BlockPos corner = helper.absolutePos(BlockPos.ZERO);
		clearOverhead(level, corner, 7, 7);
		final int top = corner.getY() + 1;
		//centre off to the west so the calcite ring at 24 crosses the test floor
		final OathgateLayout gate = new OathgateLayout(OathgateKind.CITY, "thaylen_city", corner.getX() + 3 - 24,
				corner.getZ() + 3, top - OathgateLayout.CITY_HEIGHT, 0, 0, 0, 0, 0, 0);
		//only the slice over the test floor, the rest would land on other tests
		final BoundingBox slice = new BoundingBox(corner.getX(), top, corner.getZ(),
				corner.getX() + 6, top + 2, corner.getZ() + 6);
		OathgatePlatform.draw(gate, new WorldCanvas(level, slice), 0);
		final Map<BlockPos, BlockState> paving = new HashMap<>();
		BlockPos calcite = null;
		for (int dx = 0; dx <= 6; dx++)
		{
			for (int dz = 0; dz <= 6; dz++)
			{
				final BlockPos pos = new BlockPos(corner.getX() + dx, top, corner.getZ() + dz);
				final BlockState state = level.getBlockState(pos);
				paving.put(pos, state);
				if (state.is(Blocks.CALCITE))
				{
					calcite = pos;
				}
			}
		}
		helper.assertTrue(calcite != null, "the platform slice should show calcite paving");

		//register the gate as worldgen would, a start and references in every chunk under the floor
		final Structure oathgate = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
				.getOrThrow(ResourceKey.create(Registries.STRUCTURE, Surgebinding.rl("oathgate")));
		final ChunkPos home = new ChunkPos(corner);
		level.getChunk(home.x, home.z).setStartForStructure(oathgate, new StructureStart(oathgate, home, 0,
				new PiecesContainer(List.of(new OathgatePiece(gate, OathgateLayout.Part.PLATFORM)))));
		final List<ChunkPos> touched = new ArrayList<>();
		for (int cx = corner.getX() >> 4; cx <= (corner.getX() + 6) >> 4; cx++)
		{
			for (int cz = corner.getZ() >> 4; cz <= (corner.getZ() + 6) >> 4; cz++)
			{
				touched.add(new ChunkPos(cx, cz));
			}
		}
		//a reference past the box, the modifier must still read the box
		final BlockPos past = new BlockPos(gate.x() + 120, top, gate.z());
		touched.add(new ChunkPos(past));
		touched.forEach(c -> level.getChunk(c.x, c.z).addReferenceForStructure(oathgate, home.toLong()));
		try
		{
			final List<OathgatePiece> gates = new ArrayList<>();
			CremCrustFeature.structuresNear(level, corner, gates);
			helper.assertTrue(!gates.isEmpty(), "the crust should see the gate");
			final boolean[] skip = new boolean[49];
			CremCrustFeature.markGates(gates, corner.getX(), corner.getZ(), 7, 7, skip);
			for (int dx = 0; dx <= 6; dx++)
			{
				for (int dz = 0; dz <= 6; dz++)
				{
					if (!skip[dx * 7 + dz])
					{
						CremCrustFeature.crustColumn(level, corner.getX() + dx, corner.getZ() + dz, 2, Integer.MAX_VALUE);
					}
				}
			}
			paving.forEach((pos, state) -> helper.assertTrue(level.getBlockState(pos) == state,
					"paving at " + pos + " became " + level.getBlockState(pos).getBlock()));

			final PlacementContext context = new PlacementContext(level, level.getChunkSource().getGenerator(),
					Optional.empty());
			final RandomSource random = RandomSource.create(3);
			helper.assertTrue(ClearOfOathgatesPlacement.INSTANCE.getPositions(context, random, calcite.above())
					.findAny().isEmpty(), "nothing should place on the platform");
			helper.assertTrue(ClearOfOathgatesPlacement.INSTANCE.getPositions(context, random, past)
					.findAny().isPresent(), "placement past the gate's box should go ahead");

			//unmasked, the same column would have crusted
			CremCrustFeature.crustColumn(level, calcite.getX(), calcite.getZ(), 2, Integer.MAX_VALUE);
			helper.assertTrue(!level.getBlockState(calcite).is(Blocks.CALCITE), "calcite should crust without the mask");
		}
		finally
		{
			touched.forEach(c -> level.getChunk(c.x, c.z).getReferencesForStructure(oathgate).remove(home.toLong()));
			level.getChunk(home.x, home.z).setStartForStructure(oathgate, StructureStart.INVALID_START);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void packedCremBreaksToCobble(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(2, 1, 2), SurgebindingBlocks.PACKED_CREM.getBlock());
		final BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
		final List<ItemStack> drops = Block.getDrops(level.getBlockState(pos), level, pos, null,
				null, new ItemStack(Items.IRON_PICKAXE));
		helper.assertTrue(drops.size() == 1 && drops.get(0).is(SurgebindingBlocks.CREM_COBBLE.asItem()),
				"packed crem drops " + drops);
		helper.succeed();
	}
	private static String firstHit(ServerLevel level, BlockPos cell, Vec3 ray)
	{
		final Vec3 from = Vec3.atCenterOf(cell);
		for (double d = 0.5; d <= 16; d += 0.5)
		{
			final BlockPos pos = BlockPos.containing(from.add(ray.scale(d)));
			if (!pos.equals(cell) && !level.getBlockState(pos).isAir())
			{
				return level.getBlockState(pos) + " at " + pos.subtract(cell) + " loaded " + level.isLoaded(pos);
			}
		}
		return "clear";
	}
}
