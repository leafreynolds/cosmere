package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.plants.FingermossBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.KnobweedBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.LavisPolypBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.PrickletacBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.PilevineBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.RetractingPlantBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.ShalebarkBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.SnarlbrushBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.VinebudBlock;
import leaf.cosmere.surgebinding.common.items.KnobweedSapItem;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEntityTypes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
import leaf.cosmere.surgebinding.common.worldgen.ClearOfOathgatesPlacement;
import leaf.cosmere.surgebinding.common.worldgen.RosharPlantFeatures;
import net.minecraft.core.BlockPos;
import leaf.cosmere.surgebinding.common.registries.SurgebindingPotions;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEffects;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.Map;

@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class RosharPlantGameTests
{
	static final BlockPos PLANT = new BlockPos(3, 2, 3);

	static BlockState plantOnStone(GameTestHelper helper, Block block)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		helper.setBlock(PLANT, block);
		return helper.getBlockState(PLANT);
	}

	//worldgen water never flows, so a plant in a dry pocket of a lake would stay in its pocket
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void plantPatchesKeepOutOfLakePockets(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		for (int x = 0; x <= 6; x++)
		{
			for (int z = 0; z <= 6; z++)
			{
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
				helper.setBlock(new BlockPos(x, 2, z), x <= 2 ? Blocks.WATER : Blocks.AIR);
				helper.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
			}
		}
		final List<BlockPos> pockets = List.of(new BlockPos(1, 2, 1), new BlockPos(1, 2, 3), new BlockPos(1, 2, 5));
		pockets.forEach(pocket -> helper.setBlock(pocket, Blocks.AIR));
		final var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
				.getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, Surgebinding.rl("patch_rosharan_grass")));
		final RandomSource random = RandomSource.create(7);
		for (int i = 0; i < 40; i++)
		{
			feature.place(level, level.getChunkSource().getGenerator(), random, helper.absolutePos(new BlockPos(3, 2, 3)));
		}
		final Block grass = SurgebindingBlocks.ROSHARAN_GRASS.getBlock();
		pockets.forEach(pocket -> helper.assertBlockNotPresent(grass, pocket));
		for (int z = 0; z <= 6; z++)
		{
			helper.assertBlockNotPresent(grass, new BlockPos(3, 2, z));
		}
		int dry = 0;
		for (int x = 4; x <= 6; x++)
		{
			for (int z = 0; z <= 6; z++)
			{
				dry += helper.getBlockState(new BlockPos(x, 2, z)).is(grass) ? 1 : 0;
			}
		}
		helper.assertTrue(dry > 0, "grass should still grow on the dry side");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 400)
	public static void rockbudPullsInWhenTouchedAndOpensAgain(GameTestHelper helper)
	{
		plantOnStone(helper, SurgebindingBlocks.ROCKBUD.getBlock());
		final Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, PLANT);
		helper.runAfterDelay(5, () ->
		{
			helper.assertBlockProperty(PLANT, RetractingPlantBlock.RETRACTED, true);
			pig.discard();
			//nobody left close by, so it creeps back out
			helper.succeedWhen(() -> helper.assertBlockProperty(PLANT, RetractingPlantBlock.RETRACTED, false));
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void aFootstepStartlesPlantsButNotFingermoss(GameTestHelper helper)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		helper.setBlock(PLANT.below().east(), Blocks.STONE);
		helper.setBlock(PLANT, SurgebindingBlocks.FRILLBLOOM.get(DyeColor.RED).getBlock());
		helper.setBlock(PLANT.east(), SurgebindingBlocks.FINGERMOSS.getBlock());
		final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		final Vec3 step = helper.absoluteVec(PLANT.north().getBottomCenter());
		player.setPos(step);

		//the event a footstep sends, the same one sculk hears
		helper.getLevel().gameEvent(GameEvent.STEP, step, GameEvent.Context.of(player));
		helper.assertBlockProperty(PLANT, RetractingPlantBlock.RETRACTED, true);
		helper.assertBlockProperty(PLANT.east(), RetractingPlantBlock.RETRACTED, false);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void rockbudsAndVinebudsAreSteppedUpOnAndShut(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final BlockPos at = helper.absolutePos(PLANT);
		for (Block block : List.of(SurgebindingBlocks.ROCKBUD.getBlock(), SurgebindingBlocks.VINEBUD.getBlock()))
		{
			final BlockState state = plantOnStone(helper, block);
			final double top = state.getCollisionShape(level, at).max(Direction.Axis.Y);
			helper.assertTrue(top > 0 && top <= 0.6, block + " should be low enough to step up onto");
			final Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, PLANT.above());
			block.stepOn(level, at, state, pig);
			helper.assertBlockProperty(PLANT, RetractingPlantBlock.RETRACTED, true);
			pig.discard();
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void fingermossFlinchesWhenItsRockIsStruck(GameTestHelper helper)
	{
		plantOnStone(helper, SurgebindingBlocks.FINGERMOSS.getBlock());
		FingermossBlock.strike(helper.getLevel(), helper.absolutePos(PLANT.below()));
		helper.assertBlockProperty(PLANT, RetractingPlantBlock.RETRACTED, true);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void prickletacPricksThenPullsItsSpinesIn(GameTestHelper helper)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		helper.setBlock(PLANT, SurgebindingBlocks.PRICKLETAC.getBlock().defaultBlockState()
				.setValue(PrickletacBlock.AGE, PrickletacBlock.MAX_AGE));
		final Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, PLANT);
		final float health = pig.getHealth();
		helper.succeedWhen(() ->
		{
			helper.assertTrue(pig.getHealth() < health, "the pig wasn't pricked");
			helper.assertBlockProperty(PLANT, RetractingPlantBlock.RETRACTED, true);
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void plantsNeedSolidGround(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final BlockPos at = helper.absolutePos(PLANT);
		helper.setBlock(PLANT.below(), Blocks.STONE);
		for (var plant : SurgebindingBlocks.PLANT_BLOCKS)
		{
			helper.assertTrue(plant.getBlock().defaultBlockState().canSurvive(level, at),
					plant.getRegistryName() + " should hold onto bare stone");
		}
		helper.setBlock(PLANT.below(), Blocks.AIR);
		for (var plant : SurgebindingBlocks.PLANT_BLOCKS)
		{
			helper.assertFalse(plant.getBlock().defaultBlockState().canSurvive(level, at),
					plant.getRegistryName() + " shouldn't float on air");
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void wormedLavisStopsGrowingUntilSugarDrawsTheWormOut(GameTestHelper helper)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		helper.setBlock(PLANT, SurgebindingBlocks.LAVIS_POLYP.getBlock().defaultBlockState()
				.setValue(LavisPolypBlock.AGE, 1)
				.setValue(LavisPolypBlock.WORMED, true));
		final ServerLevel level = helper.getLevel();
		final BlockPos at = helper.absolutePos(PLANT);
		for (int i = 0; i < 200; i++)
		{
			level.getBlockState(at).randomTick(level, at, level.random);
		}
		helper.assertBlockProperty(PLANT, LavisPolypBlock.AGE, 1);

		final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SUGAR, 2));
		helper.useBlock(PLANT, player);
		helper.assertBlockProperty(PLANT, LavisPolypBlock.WORMED, false);
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "drawing the worm out should use one sugar");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void onlyRipeCleanLavisGivesGrain(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final BlockPos at = helper.absolutePos(PLANT);
		final BlockState ripe = SurgebindingBlocks.LAVIS_POLYP.getBlock().defaultBlockState()
				.setValue(LavisPolypBlock.AGE, LavisPolypBlock.MAX_AGE);
		helper.assertTrue(grain(Block.getDrops(ripe, level, at, null)) >= 2, "a ripe polyp should be full of grain");
		helper.assertTrue(grain(Block.getDrops(ripe.setValue(LavisPolypBlock.AGE, 2), level, at, null)) == 0,
				"an unripe polyp shouldn't give grain");
		helper.assertTrue(grain(Block.getDrops(ripe.setValue(LavisPolypBlock.WORMED, true), level, at, null)) == 0,
				"a wormed polyp shouldn't give grain");
		helper.succeed();
	}

	static int grain(List<ItemStack> drops)
	{
		return drops.stream()
				.filter(stack -> stack.is(SurgebindingItems.LAVIS_GRAIN.get()))
				.mapToInt(ItemStack::getCount)
				.sum();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void knobweedSapTakesAStandOfReedsPerBottle(GameTestHelper helper)
	{
		plantOnStone(helper, SurgebindingBlocks.KNOBWEED.getBlock());
		final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
		helper.useBlock(PLANT, player);
		helper.assertTrue(player.getMainHandItem().is(SurgebindingItems.KNOBWEED_SAP.get()), "the bottle should hold sap");
		helper.assertBlockProperty(PLANT, KnobweedBlock.AGE, KnobweedBlock.STUMP);
		helper.assertValueEqual(KnobweedSapItem.fill(player.getMainHandItem()), 1, "one reed only wets the bottle");
		helper.assertFalse(player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND)
				.getResult().consumesAction(), "a part filled bottle is too little to drink");
		helper.useBlock(PLANT, player);
		helper.assertValueEqual(KnobweedSapItem.fill(player.getMainHandItem()), 1, "a squeezed stump has nothing left to give");
		for (int reed = 2; reed <= KnobweedSapItem.REEDS_PER_BOTTLE; reed++)
		{
			helper.setBlock(PLANT, helper.getBlockState(PLANT).setValue(KnobweedBlock.AGE, KnobweedBlock.GROWN));
			helper.useBlock(PLANT, player);
			helper.assertValueEqual(KnobweedSapItem.fill(player.getMainHandItem()), reed, "each reed tops the bottle up");
		}
		helper.assertTrue(KnobweedSapItem.isFull(player.getMainHandItem()), "a stand of reeds fills the bottle");
		helper.assertTrue(ItemStack.isSameItemSameComponents(player.getMainHandItem(), new ItemStack(SurgebindingItems.KNOBWEED_SAP.get())),
				"a full bottle stacks with any other sap");
		helper.setBlock(PLANT, helper.getBlockState(PLANT).setValue(KnobweedBlock.AGE, KnobweedBlock.GROWN));
		helper.useBlock(PLANT, player);
		helper.assertBlockProperty(PLANT, KnobweedBlock.AGE, KnobweedBlock.GROWN);
		helper.succeed();
	}

	//every plant takes on the water it's planted into and stays dry in air
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void plantsWaterlogWhenPlantedInWater(GameTestHelper helper)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		final BlockPos ground = helper.absolutePos(PLANT.below());
		for (var plant : SurgebindingBlocks.PLANT_BLOCKS)
		{
			final Block block = plant.getBlock();
			final BlockPlaceContext place = new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND,
					new ItemStack(block), new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false));
			helper.setBlock(PLANT, Blocks.AIR);
			final BlockState dry = block.getStateForPlacement(place);
			helper.assertTrue(dry != null && !dry.getValue(BlockStateProperties.WATERLOGGED),
					plant.getRegistryName() + " shouldn't waterlog in air");
			helper.setBlock(PLANT, Blocks.WATER);
			final BlockState wet = block.getStateForPlacement(place);
			helper.assertTrue(wet != null && wet.getValue(BlockStateProperties.WATERLOGGED),
					plant.getRegistryName() + " should waterlog in water");
			helper.setBlock(PLANT, wet);
			helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(PLANT)).is(Fluids.WATER),
					plant.getRegistryName() + " should hold its water");
		}
		helper.succeed();
	}

	//bonemeal used to rebuild the crop state and drain the pool
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void lavisKeepsItsWaterWhenGrown(GameTestHelper helper)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		helper.setBlock(PLANT, SurgebindingBlocks.LAVIS_POLYP.getBlock().defaultBlockState()
				.setValue(BlockStateProperties.WATERLOGGED, true));
		final BlockPos at = helper.absolutePos(PLANT);
		final var lavis = (LavisPolypBlock) SurgebindingBlocks.LAVIS_POLYP.getBlock();
		lavis.growCrops(helper.getLevel(), at, helper.getLevel().getBlockState(at));
		helper.assertBlockProperty(PLANT, BlockStateProperties.WATERLOGGED, true);
		helper.assertTrue(helper.getLevel().getBlockState(at).getValue(LavisPolypBlock.AGE) > 0, "bonemeal should still grow it");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void replantedKnobweedHasToRefill(GameTestHelper helper)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		final BlockPos ground = helper.absolutePos(PLANT.below());
		final BlockPlaceContext place = new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND,
				new ItemStack(SurgebindingBlocks.KNOBWEED.getBlock()),
				new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false));
		final BlockState placed = SurgebindingBlocks.KNOBWEED.getBlock().getStateForPlacement(place);
		helper.assertTrue(placed != null && placed.getValue(KnobweedBlock.AGE) < KnobweedBlock.GROWN,
				"a replanted reed should grow its frond back before it has milk");
		helper.assertValueEqual(SurgebindingBlocks.KNOBWEED.getBlock().defaultBlockState().getValue(KnobweedBlock.AGE),
				KnobweedBlock.GROWN, "wild knobweed should start full grown");
		helper.succeed();
	}

	//squeezing spends a stem
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void squeezedKnobweedRegrowsInStages(GameTestHelper helper)
	{
		plantOnStone(helper, SurgebindingBlocks.KNOBWEED.getBlock());
		final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
		helper.useBlock(PLANT, player);
		helper.assertBlockProperty(PLANT, KnobweedBlock.AGE, KnobweedBlock.STUMP);
		final BlockPos at = helper.absolutePos(PLANT);
		final var knobweed = (KnobweedBlock) SurgebindingBlocks.KNOBWEED.getBlock();
		for (int age = KnobweedBlock.STUMP + 1; age <= KnobweedBlock.GROWN; age++)
		{
			final BlockState now = helper.getLevel().getBlockState(at);
			helper.assertTrue(knobweed.isValidBonemealTarget(helper.getLevel(), at, now), "a stump should take bonemeal");
			knobweed.performBonemeal(helper.getLevel(), helper.getLevel().random, at, now);
			helper.assertBlockProperty(PLANT, KnobweedBlock.AGE, age);
		}
		helper.assertFalse(knobweed.isValidBonemealTarget(helper.getLevel(), at, helper.getLevel().getBlockState(at)),
				"a full reed has nothing left to grow");
		//a young stem has no milk to give
		helper.setBlock(PLANT, helper.getBlockState(PLANT).setValue(KnobweedBlock.AGE, KnobweedBlock.STUMP + 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
		helper.useBlock(PLANT, player);
		helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "a young stem should leave the bottle empty");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void snarlbrushGreensWhenWaterTouchesIt(GameTestHelper helper)
	{
		plantOnStone(helper, SurgebindingBlocks.SNARLBRUSH.getBlock());
		helper.assertBlockProperty(PLANT, SnarlbrushBlock.WET, 0);
		helper.setBlock(PLANT.east().below(), Blocks.STONE);
		helper.setBlock(PLANT.east(), Blocks.WATER);
		helper.assertBlockProperty(PLANT, SnarlbrushBlock.WET, SnarlbrushBlock.MAX_WET);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void choutaTakesAnyCookedMeat(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		//big cuts make two wraps
		final Map<Item, Integer> yields = Map.of(
				Items.COOKED_CHICKEN, 1,
				Items.COOKED_BEEF, 2,
				SurgebindingItems.COOKED_CHULL_MEAT.get(), 2,
				SurgebindingItems.COOKED_CHULL_LEG.get(), 2);
		for (Map.Entry<Item, Integer> meat : yields.entrySet())
		{
			final CraftingInput input = CraftingInput.of(3, 1, List.of(
					new ItemStack(SurgebindingItems.LAVIS_GRAIN.get()), new ItemStack(SurgebindingItems.LAVIS_GRAIN.get()),
					new ItemStack(meat.getKey())));
			final ItemStack made = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
					.map(recipe -> recipe.value().assemble(input, level.registryAccess()))
					.orElse(ItemStack.EMPTY);
			helper.assertTrue(made.is(SurgebindingItems.CHOUTA.get()), "chouta should take " + meat.getKey());
			helper.assertTrue(made.getCount() == meat.getValue(),
					meat.getKey() + " should make " + meat.getValue() + " chouta, made " + made.getCount());
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void tameVinebudsNeverPullIn(GameTestHelper helper)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		helper.setBlock(PLANT, SurgebindingBlocks.VINEBUD.getBlock().defaultBlockState().setValue(VinebudBlock.TAME, true));
		final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		final Vec3 step = helper.absoluteVec(PLANT.north().getBottomCenter());
		helper.getLevel().gameEvent(GameEvent.STEP, step, GameEvent.Context.of(player));
		helper.assertBlockProperty(PLANT, RetractingPlantBlock.RETRACTED, false);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void comparatorsReadFingermossAndSnarlbrush(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final BlockPos at = helper.absolutePos(PLANT);
		final BlockState moss = plantOnStone(helper, SurgebindingBlocks.FINGERMOSS.getBlock());
		helper.assertTrue(moss.getAnalogOutputSignal(level, at) == 0, "calm fingermoss should read 0");
		FingermossBlock.strike(level, at.below());
		helper.assertTrue(helper.getBlockState(PLANT).getAnalogOutputSignal(level, at) == 15, "flinched fingermoss should read 15");
		final BlockState brush = SurgebindingBlocks.SNARLBRUSH.getBlock().defaultBlockState()
				.setValue(SnarlbrushBlock.WET, SnarlbrushBlock.MAX_WET);
		helper.assertTrue(brush.getAnalogOutputSignal(level, at) == 15, "soaked snarlbrush should read 15");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void largeRockbudsGiveHusksAndABud(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final List<ItemStack> drops = Block.getDrops(SurgebindingBlocks.LARGE_ROCKBUD.getBlock().defaultBlockState(),
				level, helper.absolutePos(PLANT), null);
		helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(SurgebindingItems.ROCKBUD_HUSK.get()) && stack.getCount() >= 2),
				"a large rockbud should give husks");
		helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(SurgebindingBlocks.ROCKBUD.asItem())),
				"a large rockbud should give a bud to plant");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void prickletacNeedsRoomToStandTall(GameTestHelper helper)
	{
		helper.setBlock(PLANT.below(), Blocks.STONE);
		helper.setBlock(PLANT, SurgebindingBlocks.PRICKLETAC.getBlock().defaultBlockState()
				.setValue(PrickletacBlock.AGE, PrickletacBlock.MAX_AGE));
		helper.setBlock(PLANT.above(), Blocks.STONE);
		helper.assertBlockProperty(PLANT, PrickletacBlock.AGE, PrickletacBlock.MAX_AGE - 1);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void chullsEatRosharanPlants(GameTestHelper helper)
	{
		final var chull = helper.spawnWithNoFreeWill(SurgebindingEntityTypes.CHULL.getEntityType(), PLANT);
		for (ItemStack food : List.of(new ItemStack(SurgebindingBlocks.ROCKBUD.asItem()),
				new ItemStack(SurgebindingItems.LAVIS_GRAIN.get()), new ItemStack(SurgebindingBlocks.ROSHARAN_GRASS.asItem())))
		{
			helper.assertTrue(chull.isFood(food), "chulls should eat " + food.getItem());
		}
		helper.assertFalse(chull.isFood(new ItemStack(Items.WHEAT)), "chulls don't eat wheat");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void chullRidersSitInTheShellNotOnTop(GameTestHelper helper)
	{
		final var chull = helper.spawnWithNoFreeWill(SurgebindingEntityTypes.CHULL.getEntityType(), PLANT);
		final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.startRiding(chull, true);
		chull.positionRider(player);
		final double feet = player.getY() - chull.getY();
		helper.assertTrue(feet > 1 && feet < 2, "a chull rider's feet should be about 1.5 up, were " + feet);
		player.stopRiding();
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void everyPlantIsTaggedForTheCremCrust(GameTestHelper helper)
	{
		for (var plant : SurgebindingBlocks.PLANT_BLOCKS)
		{
			helper.assertTrue(plant.getBlock().defaultBlockState().is(SurgebindingTags.Blocks.ROSHAR_PLANTS),
					plant.getRegistryName() + " is missing from roshar_plants");
		}
		helper.succeed();
	}

	//the region audit's flora fixes, kept in place
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void regionFloraFollowsTheBooks(GameTestHelper helper)
	{
		final var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
		final java.util.function.BiPredicate<String, TagKey<Biome>> in = (biome, tag) -> biomes.getTag(tag)
				.map(set -> set.stream().anyMatch(holder -> holder.is(Surgebinding.rl(biome)))).orElse(false);
		helper.assertFalse(in.test("aimia", SurgebindingTags.Biomes.HAS_ROSHARAN_GRASS), "aimia is barren");
		helper.assertFalse(in.test("aimia", SurgebindingTags.Biomes.HAS_ROCKBUD), "aimia is barren");
		helper.assertTrue(in.test("unclaimed_hills", SurgebindingTags.Biomes.HAS_BLACKBANE), "blackbane is native to the hills");
		helper.assertFalse(in.test("frostlands", SurgebindingTags.Biomes.HAS_ROCKBUD), "frostlands rockbuds stay small");
		helper.assertTrue(in.test("frostlands", SurgebindingTags.Biomes.HAS_COLD_ROCKBUD), "frostlands rockbuds stay small");
		helper.assertTrue(in.test("jah_keved", SurgebindingTags.Biomes.HAS_SHALEBARK), "shalebark grows on nearly everything in jah keved");
		helper.assertTrue(in.test("jah_keved", SurgebindingTags.Biomes.HAS_EMBERBLOOM), "emberblooms grow in jah keved");
		helper.assertTrue(in.test("makabak_scrub", SurgebindingTags.Biomes.HAS_PILEVINE), "pilevines flourish in the drunmu basin");
		helper.assertTrue(in.test("reshi_isles", SurgebindingTags.Biomes.HAS_ROCKBUD), "rockbuds grow on the reshi isles");
		helper.assertTrue(in.test("reshi_isles", SurgebindingTags.Biomes.HAS_VINEBUD), "vinebuds grow on the reshi isles");
		helper.assertTrue(in.test("makabak_scrub", SurgebindingTags.Biomes.HAS_ROSHARAN_GRASS), "emul, tashikk and tukar are grassland");
		helper.assertFalse(in.test("makabak_scrub", SurgebindingTags.Biomes.HAS_SPARSE_ROSHARAN_GRASS), "grassland isn't sparse");
		helper.assertTrue(in.test("misted_mountains", SurgebindingTags.Biomes.HAS_ROCKBUD), "rockbuds on the misted mountains");
		helper.succeed();
	}

	//nothing grows on an oathgate platform, every block a patch puts down is checked, not just where it starts
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void plantsKeepOffOathgates(GameTestHelper helper)
	{
		final var access = helper.getLevel().registryAccess();
		final var placed = access.registryOrThrow(Registries.PLACED_FEATURE);
		final java.util.List<ResourceKey<net.minecraft.world.level.levelgen.placement.PlacedFeature>> keys = new java.util.ArrayList<>();
		RosharPlantFeatures.PATCHES.forEach(patch -> keys.add(patch.placedKey()));
		for (String extra : List.of("forest_rock", "patch_waterlily"))
		{
			keys.add(ResourceKey.create(Registries.PLACED_FEATURE, Surgebinding.rl(extra)));
		}
		for (var key : keys)
		{
			final var feature = placed.getOrThrow(key);
			helper.assertTrue(feature.placement().contains(ClearOfOathgatesPlacement.INSTANCE), key.location() + " can grow on an oathgate");
			if (feature.feature().value().config() instanceof net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration patch)
			{
				helper.assertTrue(patch.feature().value().placement().contains(ClearOfOathgatesPlacement.INSTANCE),
						key.location() + " patch can spill onto an oathgate");
			}
		}
		//biomes outside shinovar only reach vanilla surface features through wrapped ones
		final var vanilla = java.util.Set.of("forest_rock", "patch_waterlily");
		for (var biome : access.registryOrThrow(Registries.BIOME).holders().toList())
		{
			if (!biome.key().location().getNamespace().equals(Surgebinding.MODID) || isShinovar(biome))
			{
				continue;
			}
			for (var step : biome.value().getGenerationSettings().features())
			{
				for (var feature : step)
				{
					final var id = feature.unwrapKey().map(ResourceKey::location).orElse(null);
					helper.assertFalse(id != null && id.getNamespace().equals("minecraft")
									&& (vanilla.contains(id.getPath()) || id.getPath().startsWith("trees_")),
							biome.key().location() + " still places vanilla " + id);
				}
			}
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shalebarkStacksIntoHeaps(GameTestHelper helper)
	{
		final BlockPos at = new BlockPos(3, 2, 3);
		final BlockState shalebark = SurgebindingBlocks.SHALEBARK.get(DyeColor.ORANGE).getBlock().defaultBlockState();
		helper.setBlock(at.below(), Blocks.STONE);
		helper.setBlock(at, shalebark);
		helper.setBlock(at.above(), shalebark);
		helper.assertTrue(shalebark.canSurvive(helper.getLevel(), helper.absolutePos(at.above())),
				"shalebark should sit on shalebark");
		helper.assertTrue(helper.getBlockState(at).getValue(ShalebarkBlock.UP), "a shelf with one on top grows up into it");
		helper.assertFalse(helper.getBlockState(at.above()).getValue(ShalebarkBlock.UP), "the top shelf has nothing above");
		helper.setBlock(at.above(2), shalebark);
		helper.assertFalse(shalebark.canSurvive(helper.getLevel(), helper.absolutePos(at.above(3))),
				"heaps stop at three");
		helper.setBlock(at, Blocks.AIR);
		helper.assertBlockNotPresent(shalebark.getBlock(), at.above());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void pilevinesPileUpToFourHigh(GameTestHelper helper)
	{
		final BlockState vine = SurgebindingBlocks.PILEVINE.getBlock().defaultBlockState();
		final BlockPos at = new BlockPos(3, 2, 3);
		helper.setBlock(at.below(), Blocks.STONE);
		for (int y = 0; y < PilevineBlock.MAX_PILE; y++)
		{
			helper.assertTrue(vine.canSurvive(helper.getLevel(), helper.absolutePos(at.above(y))), "pilevine should pile to " + (y + 1));
			helper.setBlock(at.above(y), vine);
		}
		helper.assertFalse(vine.canSurvive(helper.getLevel(), helper.absolutePos(at.above(PilevineBlock.MAX_PILE))), "piles stop at four");
		helper.assertBlockProperty(at, PilevineBlock.TOP, false);
		helper.assertBlockProperty(at.above(PilevineBlock.MAX_PILE - 1), PilevineBlock.TOP, true);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void pilevineFruitIsPickedAndRegrows(GameTestHelper helper)
	{
		final BlockPos at = new BlockPos(3, 2, 3);
		helper.setBlock(at.below(), Blocks.STONE);
		helper.setBlock(at, SurgebindingBlocks.PILEVINE.getBlock());
		helper.assertBlockProperty(at, PilevineBlock.FRUIT, true);
		helper.useBlock(at);
		helper.assertBlockProperty(at, PilevineBlock.FRUIT, false);
		helper.assertItemEntityPresent(SurgebindingItems.PILEVINE_FRUIT.get(), at, 2);
		final ServerLevel level = helper.getLevel();
		final RandomSource random = RandomSource.create(3);
		for (int i = 0; i < 400 && !helper.getBlockState(at).getValue(PilevineBlock.FRUIT); i++)
		{
			helper.getBlockState(at).randomTick(level, helper.absolutePos(at), random);
		}
		helper.assertBlockProperty(at, PilevineBlock.FRUIT, true);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void emberbloomMakesOrangeDye(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final CraftingInput input = CraftingInput.of(1, 1, List.of(new ItemStack(SurgebindingBlocks.EMBERBLOOM.asItem())));
		final ItemStack made = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
				.map(recipe -> recipe.value().assemble(input, level.registryAccess()))
				.orElse(ItemStack.EMPTY);
		helper.assertTrue(made.is(Items.ORANGE_DYE) && made.getCount() == 2, "an emberbloom should give two orange dye, got " + made);
		helper.succeed();
	}

	//blackbane brews into a poison that, unlike vanilla's, kills
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 400)
	public static void blackbaneBrewsIntoADeadlyPoison(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		final ItemStack brewed = level.potionBrewing().mix(new ItemStack(SurgebindingBlocks.BLACKBANE.asItem()),
				PotionContents.createItemStack(Items.POTION, Potions.AWKWARD));
		final PotionContents contents = brewed.get(DataComponents.POTION_CONTENTS);
		helper.assertTrue(contents != null && contents.is(SurgebindingPotions.BLACKBANE.holder()), "blackbane should brew from an awkward potion");
		final Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, PLANT);
		pig.addEffect(new MobEffectInstance(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(SurgebindingEffects.BLACKBANE.get()), 600, 2));
		helper.succeedWhen(() -> helper.assertTrue(pig.isDeadOrDying(), "the pig should die of blackbane"));
	}

	//every shinovar biome, the plains, orchards and highlands as well
	static final List<String> SHINOVAR = List.of("shinovar", "shinovar_plains", "shinovar_orchards", "shinovar_highlands");

	static boolean isShinovar(net.minecraft.core.Holder<Biome> biome)
	{
		return SHINOVAR.stream().anyMatch(name -> biome.is(Surgebinding.rl(name)));
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shinovarBiomesAllExist(GameTestHelper helper)
	{
		final var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
		for (String name : SHINOVAR)
		{
			helper.assertTrue(biomes.containsKey(Surgebinding.rl(name)), name + " is missing, the shinovar checks would pass for nothing");
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void everyPlantPatchIsAddedToRosharBiomes(GameTestHelper helper)
	{
		final var access = helper.getLevel().registryAccess();
		final var biomes = access.registryOrThrow(Registries.BIOME);
		for (RosharPlantFeatures.Patch patch : RosharPlantFeatures.PATCHES)
		{
			helper.assertTrue(access.registryOrThrow(Registries.PLACED_FEATURE).containsKey(patch.placedKey()),
					patch.name() + " has no placed feature");
			helper.assertTrue(access.registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS).containsKey(patch.modifierKey()),
					patch.name() + " has no biome modifier");
			final var tagged = biomes.getTag(patch.biomes());
			helper.assertTrue(tagged.isPresent() && tagged.get().size() > 0, patch.name() + " grows in no biome");
			helper.assertFalse(tagged.get().stream().anyMatch(RosharPlantGameTests::isShinovar),
					patch.name() + " grows in shinovar, which has no rockbuds or rosharan plants");
		}
		helper.succeed();
	}
}
