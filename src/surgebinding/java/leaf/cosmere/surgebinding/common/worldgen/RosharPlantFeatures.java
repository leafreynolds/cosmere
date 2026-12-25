package leaf.cosmere.surgebinding.common.worldgen;

import leaf.cosmere.surgebinding.common.blocks.plants.PilevineBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.ShalebarkBlock;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.plants.FrillbloomBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.LavisPolypBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.PrickletacBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.RetractingPlantBlock;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
import net.minecraft.world.level.levelgen.placement.BlockPredicateFilter;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.BlockColumnConfiguration;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.WeightedListInt;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.stateproviders.NoiseProvider;
import net.minecraft.world.level.levelgen.feature.stateproviders.WeightedStateProvider;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

public final class RosharPlantFeatures
{
	public record Patch(String name, TagKey<Biome> biomes, String configured, PlacementModifier frequency)
	{
		public ResourceKey<ConfiguredFeature<?, ?>> configuredKey()
		{
			return ResourceKey.create(Registries.CONFIGURED_FEATURE, Surgebinding.rl("patch_" + configured));
		}

		public ResourceKey<PlacedFeature> placedKey()
		{
			return ResourceKey.create(Registries.PLACED_FEATURE, Surgebinding.rl(name + "_patch"));
		}

		public ResourceKey<BiomeModifier> modifierKey()
		{
			return ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, Surgebinding.rl("add_" + name));
		}
	}

	public static final List<Patch> PATCHES = List.of(
			new Patch("rosharan_grass", SurgebindingTags.Biomes.HAS_ROSHARAN_GRASS, "rosharan_grass",
					CountPlacement.of(4)),
			new Patch("sparse_rosharan_grass", SurgebindingTags.Biomes.HAS_SPARSE_ROSHARAN_GRASS, "rosharan_grass",
					RarityFilter.onAverageOnceEvery(2)),
			//rockbuds catch the eye
			new Patch("rockbud", SurgebindingTags.Biomes.HAS_ROCKBUD, "rockbud",
					CountPlacement.of(1)),
			new Patch("vinebud", SurgebindingTags.Biomes.HAS_VINEBUD, "vinebud",
					RarityFilter.onAverageOnceEvery(5)),
			new Patch("prickletac", SurgebindingTags.Biomes.HAS_PRICKLETAC, "prickletac",
					RarityFilter.onAverageOnceEvery(3)),
			new Patch("lavis", SurgebindingTags.Biomes.HAS_LAVIS, "lavis",
					RarityFilter.onAverageOnceEvery(8)),
			new Patch("knobweed", SurgebindingTags.Biomes.HAS_KNOBWEED, "knobweed",
					RarityFilter.onAverageOnceEvery(3)),
			new Patch("fingermoss", SurgebindingTags.Biomes.HAS_FINGERMOSS, "fingermoss",
					RarityFilter.onAverageOnceEvery(3)),
			new Patch("snarlbrush", SurgebindingTags.Biomes.HAS_SNARLBRUSH, "snarlbrush",
					RarityFilter.onAverageOnceEvery(3)),
			new Patch("shalebark", SurgebindingTags.Biomes.HAS_SHALEBARK, "shalebark",
					CountPlacement.of(1)),
			new Patch("frillbloom", SurgebindingTags.Biomes.HAS_FRILLBLOOM, "frillbloom",
					RarityFilter.onAverageOnceEvery(2)),
			new Patch("chasm_frillbloom", SurgebindingTags.Biomes.HAS_CHASM_FRILLBLOOM, "tall_frillbloom",
					CountPlacement.of(4)),
			new Patch("large_rockbud", SurgebindingTags.Biomes.HAS_LARGE_ROCKBUD, "large_rockbud",
					RarityFilter.onAverageOnceEvery(3)),
			new Patch("shalebark_mound", SurgebindingTags.Biomes.HAS_SHALEBARK_MOUNDS, "shalebark_mound",
					RarityFilter.onAverageOnceEvery(4)),
			new Patch("cold_rockbud", SurgebindingTags.Biomes.HAS_COLD_ROCKBUD, "cold_rockbud",
					CountPlacement.of(1)),
			new Patch("blackbane", SurgebindingTags.Biomes.HAS_BLACKBANE, "blackbane",
					RarityFilter.onAverageOnceEvery(6)),
			new Patch("emberbloom", SurgebindingTags.Biomes.HAS_EMBERBLOOM, "emberbloom",
					RarityFilter.onAverageOnceEvery(4)),
			new Patch("pilevine", SurgebindingTags.Biomes.HAS_PILEVINE, "pilevine",
					RarityFilter.onAverageOnceEvery(2))
	);

	//worldgen water never flows into the gap
	private static final BlockPredicate DRY = BlockPredicate.not(BlockPredicate.anyOf(
			Stream.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP)
					.map(d -> BlockPredicate.matchesFluids(d.getNormal(), Fluids.WATER, Fluids.FLOWING_WATER))
					.toList()));

	private RosharPlantFeatures()
	{
	}

	public static void bootstrapConfigured(BootstrapContext<ConfiguredFeature<?, ?>> context)
	{
		patch(context, "rosharan_grass", BlockStateProvider.simple(SurgebindingBlocks.ROSHARAN_GRASS.getBlock()), 48, 7);
		patch(context, "rockbud", weighted(SurgebindingBlocks.ROCKBUD.getBlock().defaultBlockState(),
				state -> Stream.of(state, state.setValue(RetractingPlantBlock.RETRACTED, true)), 3, 1), 10, 6);
		patch(context, "vinebud", BlockStateProvider.simple(SurgebindingBlocks.VINEBUD.getBlock()), 8, 5);
		patch(context, "prickletac", weighted(SurgebindingBlocks.PRICKLETAC.getBlock().defaultBlockState(),
				state -> Stream.of(0, 1, 2, 3).map(age -> state.setValue(PrickletacBlock.AGE, age)), 1, 2, 3, 2), 6, 5);
		patch(context, "lavis", weighted(SurgebindingBlocks.LAVIS_POLYP.getBlock().defaultBlockState(),
				state -> Stream.of(1, 2, 3).map(age -> state.setValue(LavisPolypBlock.AGE, age)), 1, 2, 3), 10, 4);
		patch(context, "knobweed", BlockStateProvider.simple(SurgebindingBlocks.KNOBWEED.getBlock()), 10, 5);
		patch(context, "fingermoss", BlockStateProvider.simple(SurgebindingBlocks.FINGERMOSS.getBlock()), 12, 4);
		patch(context, "snarlbrush", BlockStateProvider.simple(SurgebindingBlocks.SNARLBRUSH.getBlock()), 10, 5);
		patch(context, "shalebark", colourDrifts(SurgebindingBlocks.SHALEBARK.values().stream()
				.map(block -> block.getBlock().defaultBlockState()).toList()), 16, 5);
		patch(context, "frillbloom", colourDrifts(SurgebindingBlocks.FRILLBLOOM.values().stream()
				.map(block -> block.getBlock().defaultBlockState()).toList()), 16, 5);
		patch(context, "tall_frillbloom", colourDrifts(SurgebindingBlocks.FRILLBLOOM.values().stream()
				.map(block -> block.getBlock().defaultBlockState().setValue(FrillbloomBlock.TALL, true)).toList()), 16, 5);
		patch(context, "large_rockbud", BlockStateProvider.simple(SurgebindingBlocks.LARGE_ROCKBUD.getBlock()), 4, 4);
		patch(context, "cold_rockbud", weighted(SurgebindingBlocks.FROST_ROCKBUD.getBlock().defaultBlockState(),
				state -> Stream.of(state, state.setValue(RetractingPlantBlock.RETRACTED, true)), 1, 3), 8, 6);
		patch(context, "blackbane", BlockStateProvider.simple(SurgebindingBlocks.BLACKBANE.getBlock()), 4, 4);
		patch(context, "emberbloom", BlockStateProvider.simple(SurgebindingBlocks.EMBERBLOOM.getBlock()), 5, 4);
		context.register(ResourceKey.create(Registries.CONFIGURED_FEATURE, Surgebinding.rl("patch_pilevine")),
				new ConfiguredFeature<>(Feature.RANDOM_PATCH, new RandomPatchConfiguration(10, 4, 1,
						offOathgates(Feature.BLOCK_COLUMN,
								new BlockColumnConfiguration(List.of(
										BlockColumnConfiguration.layer(UniformInt.of(1, 3),
												BlockStateProvider.simple(SurgebindingBlocks.PILEVINE.getBlock().defaultBlockState()
														.setValue(PilevineBlock.TOP, false))),
										BlockColumnConfiguration.layer(ConstantInt.of(1),
												BlockStateProvider.simple(SurgebindingBlocks.PILEVINE.getBlock()))),
										Direction.UP, BlockPredicate.ONLY_IN_AIR_PREDICATE, true),
								BlockPredicate.allOf(BlockPredicate.matchesBlocks(Blocks.AIR), DRY,
										BlockPredicate.wouldSurvive(SurgebindingBlocks.PILEVINE.getBlock().defaultBlockState(),
												BlockPos.ZERO))))));
		final BlockStateProvider shalebark = colourDrifts(SurgebindingBlocks.SHALEBARK.values().stream()
				.map(block -> block.getBlock().defaultBlockState()).toList());
		final BlockStateProvider underShelf = colourDrifts(SurgebindingBlocks.SHALEBARK.values().stream()
				.map(block -> block.getBlock().defaultBlockState().setValue(ShalebarkBlock.UP, true)).toList());
		context.register(
				ResourceKey.create(Registries.CONFIGURED_FEATURE, Surgebinding.rl("patch_shalebark_mound")),
				new ConfiguredFeature<>(Feature.RANDOM_PATCH, new RandomPatchConfiguration(28, 3, 1,
						offOathgates(Feature.BLOCK_COLUMN,
								new BlockColumnConfiguration(List.of(
										BlockColumnConfiguration.layer(new WeightedListInt(SimpleWeightedRandomList.<IntProvider>builder()
												.add(ConstantInt.of(0), 3)
												.add(ConstantInt.of(1), 2)
												.add(ConstantInt.of(2), 1)
												.build()), underShelf),
										BlockColumnConfiguration.layer(ConstantInt.of(1), shalebark)),
										Direction.UP, BlockPredicate.ONLY_IN_AIR_PREDICATE, true),
								BlockPredicate.allOf(BlockPredicate.matchesBlocks(Blocks.AIR), DRY,
										BlockPredicate.wouldSurvive(shalebark.getState(RandomSource.create(0), BlockPos.ZERO),
												BlockPos.ZERO))))));
	}

	public static void bootstrapPlaced(BootstrapContext<PlacedFeature> context)
	{
		final HolderGetter<ConfiguredFeature<?, ?>> configured = context.lookup(Registries.CONFIGURED_FEATURE);
		for (Patch patch : PATCHES)
		{
			context.register(patch.placedKey(), new PlacedFeature(configured.getOrThrow(patch.configuredKey()), List.of(
					patch.frequency(),
					InSquarePlacement.spread(),
					//bare terrain, never on trees or other patches
					HeightmapPlacement.onHeightmap(Heightmap.Types.WORLD_SURFACE_WG),
					BiomeFilter.biome(),
					ClearOfOathgatesPlacement.INSTANCE)));
		}
	}

	public static void bootstrapModifiers(BootstrapContext<BiomeModifier> context)
	{
		final HolderGetter<PlacedFeature> placed = context.lookup(Registries.PLACED_FEATURE);
		final HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
		for (Patch patch : PATCHES)
		{
			context.register(patch.modifierKey(), new BiomeModifiers.AddFeaturesBiomeModifier(
					biomes.getOrThrow(patch.biomes()),
					HolderSet.direct(placed.getOrThrow(patch.placedKey())),
					GenerationStep.Decoration.VEGETAL_DECORATION));
		}
	}

	private static void patch(BootstrapContext<ConfiguredFeature<?, ?>> context, String name,
	                          BlockStateProvider states, int tries, int spread)
	{
		final BlockState sample = states.getState(RandomSource.create(0), BlockPos.ZERO);
		final BlockPredicate fits = BlockPredicate.allOf(
				BlockPredicate.matchesBlocks(Blocks.AIR), DRY,
				BlockPredicate.wouldSurvive(sample, BlockPos.ZERO));
		context.register(
				ResourceKey.create(Registries.CONFIGURED_FEATURE, Surgebinding.rl("patch_" + name)),
				new ConfiguredFeature<>(Feature.RANDOM_PATCH, new RandomPatchConfiguration(tries, spread, 2,
						offOathgates(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(states), fits))));
	}

	//a patch spills several blocks from its start
	public static <FC extends FeatureConfiguration, F extends Feature<FC>> Holder<PlacedFeature> offOathgates(
			F feature, FC config, BlockPredicate fits)
	{
		return PlacementUtils.inlinePlaced(feature, config, BlockPredicateFilter.forPredicate(fits),
				ClearOfOathgatesPlacement.INSTANCE);
	}

	private static BlockStateProvider weighted(BlockState base, Function<BlockState, Stream<BlockState>> states, int... weights)
	{
		final SimpleWeightedRandomList.Builder<BlockState> list = SimpleWeightedRandomList.builder();
		final List<BlockState> all = states.apply(base).toList();
		for (int i = 0; i < all.size(); i++)
		{
			list.add(all.get(i), weights[i]);
		}
		return new WeightedStateProvider(list);
	}

	private static BlockStateProvider colourDrifts(List<BlockState> states)
	{
		return new NoiseProvider(2345L, new NormalNoise.NoiseParameters(0, 1.0), 0.02f, states);
	}
}
