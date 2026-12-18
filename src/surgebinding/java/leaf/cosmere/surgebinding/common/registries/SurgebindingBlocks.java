/*
 * File updated ~ 9 - 10 - 2024 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.api.Constants;
import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.common.registration.impl.BlockDeferredRegister;
import leaf.cosmere.common.registration.impl.BlockRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.*;
import leaf.cosmere.surgebinding.common.blocks.plants.*;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public class SurgebindingBlocks
{
	public static final BlockDeferredRegister BLOCKS = new BlockDeferredRegister(Surgebinding.MODID);

	private static final DyeColor[] SHALEBARK_COLOURS = {DyeColor.ORANGE, DyeColor.RED, DyeColor.YELLOW, DyeColor.BLUE};
	private static final DyeColor[] FRILLBLOOM_COLOURS = {DyeColor.YELLOW, DyeColor.ORANGE, DyeColor.RED, DyeColor.PURPLE};

	static Roshar.Gemstone[] gemstone = {Roshar.Gemstone.SAPPHIRE, Roshar.Gemstone.SMOKESTONE, Roshar.Gemstone.RUBY, Roshar.Gemstone.DIAMOND, Roshar.Gemstone.GARNET, Roshar.Gemstone.ZIRCON, Roshar.Gemstone.AMETHYST, Roshar.Gemstone.TOPAZ, Roshar.Gemstone.HELIODOR};
	public static final Map<Roshar.Gemstone, BlockRegistryObject<GemBlock, BlockItem>> GEM_BLOCKS =
			Arrays.stream(gemstone)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							gemstone -> BLOCKS.registerWithRarity(
									gemstone == Roshar.Gemstone.DIAMOND ? "rosharan_diamond_block"
									                                    : gemstone.getName() + Constants.RegNameStubs.BLOCK,
									() -> new GemBlock(gemstone),
									Rarity.UNCOMMON)));

	public static final BlockRegistryObject<Block, BlockItem> BLOCK_OF_SAPPHIRE = BLOCKS.register("block_of_sapphire",
			() -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK).sound(SoundType.AMETHYST)));

	public static final BlockRegistryObject<BuddingSapphireBlock, BlockItem> BUDDING_SAPPHIRE = BLOCKS.register("budding_sapphire",
			() -> new BuddingSapphireBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BUDDING_AMETHYST)));

	public static final BlockRegistryObject<SapphireClusterBlock, BlockItem> SMALL_SAPPHIRE_BUD = BLOCKS.register("small_sapphire_bud",
			() -> new SapphireClusterBlock(3, 4, BlockBehaviour.Properties.ofFullCopy(Blocks.SMALL_AMETHYST_BUD)));

	public static final BlockRegistryObject<SapphireClusterBlock, BlockItem> MEDIUM_SAPPHIRE_BUD = BLOCKS.register("medium_sapphire_bud",
			() -> new SapphireClusterBlock(4, 3, BlockBehaviour.Properties.ofFullCopy(Blocks.MEDIUM_AMETHYST_BUD)));

	public static final BlockRegistryObject<SapphireClusterBlock, BlockItem> LARGE_SAPPHIRE_BUD = BLOCKS.register("large_sapphire_bud",
			() -> new SapphireClusterBlock(5, 3, BlockBehaviour.Properties.ofFullCopy(Blocks.LARGE_AMETHYST_BUD)));

	public static final BlockRegistryObject<SapphireClusterBlock, BlockItem> SAPPHIRE_CLUSTER = BLOCKS.register("sapphire_cluster",
			() -> new SapphireClusterBlock(7, 3, BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER)));

	public static final Map<Roshar.Gemstone, BlockRegistryObject<GemOreBlock, BlockItem>> GEM_ORE =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES_ORE)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							gemstone -> BLOCKS.registerWithRarity(
									gemstone == Roshar.Gemstone.DIAMOND ? "rosharan_diamond_ore"
									                                    : gemstone.getName() + Constants.RegNameStubs.ORE,
									() -> new GemOreBlock(gemstone),
									Rarity.UNCOMMON)));

	public static final Map<Roshar.Gemstone, BlockRegistryObject<GemOreBlock, BlockItem>> GEM_ORE_DEEPSLATE =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES_ORE)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							gemstone -> BLOCKS.registerWithRarity(
									gemstone == Roshar.Gemstone.DIAMOND ? "deepslate_rosharan_diamond_ore"
									                                    : Constants.RegNameStubs.DEEPSLATE + gemstone.getName() + Constants.RegNameStubs.ORE,
									() -> new GemOreBlock(gemstone),
									Rarity.UNCOMMON)));

	public static final BlockRegistryObject<GemCuttingStationBlock, BlockItem> GEM_CUTTING_STATION = BLOCKS.register("gem_cutting_station",
			() -> new GemCuttingStationBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONECUTTER)));

	public static final BlockRegistryObject<OathgateKeyholeBlock, BlockItem> OATHGATE_KEYHOLE =
			BLOCKS.register("oathgate_keyhole", () -> new OathgateKeyholeBlock(
					BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_POLISHED_BLACKSTONE)
							.strength(-1f, 3600000f)
							.pushReaction(PushReaction.BLOCK)));

	public static final BlockRegistryObject<OathgateLampBlock, BlockItem> OATHGATE_LAMP =
			BLOCKS.register("oathgate_lamp", () -> new OathgateLampBlock(
					BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BARS)
							.noOcclusion()
							.pushReaction(PushReaction.BLOCK)));

	public static final BlockRegistryObject<HighstormBasketBlock, BlockItem> HIGHSTORM_BASKET =
			BLOCKS.register("highstorm_basket", () -> new HighstormBasketBlock(
					BlockBehaviour.Properties.ofFullCopy(Blocks.BAMBOO_PLANKS).strength(0.4f).noOcclusion()));

	public static final BlockRegistryObject<CremLayerBlock, BlockItem> CREM =
			BLOCKS.register("crem", () -> new CremLayerBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.TERRACOTTA_BROWN)
					.replaceable()
					.forceSolidOff()
					.randomTicks()
					.strength(0.1f)
					.requiresCorrectToolForDrops()
					.sound(SoundType.MUD)
					.pushReaction(PushReaction.DESTROY)));

	public static final BlockRegistryObject<Block, BlockItem> PACKED_CREM =
			BLOCKS.register("packed_crem", () -> new Block(BlockBehaviour.Properties.of()
					.mapColor(MapColor.TERRACOTTA_BROWN)
					.instrument(NoteBlockInstrument.BASEDRUM)
					.requiresCorrectToolForDrops()
					.strength(1.5f, 6f)
					.sound(SoundType.MUD_BRICKS)));

	public static final BlockRegistryObject<Block, BlockItem> PALE_PACKED_CREM =
			BLOCKS.register("pale_packed_crem", () -> new Block(BlockBehaviour.Properties.of()
					.mapColor(MapColor.TERRACOTTA_WHITE)
					.instrument(NoteBlockInstrument.BASEDRUM)
					.requiresCorrectToolForDrops()
					.strength(1.5f, 6f)
					.sound(SoundType.MUD_BRICKS)));

	public static final BlockRegistryObject<Block, BlockItem> DARK_PACKED_CREM =
			BLOCKS.register("dark_packed_crem", () -> new Block(BlockBehaviour.Properties.of()
					.mapColor(MapColor.TERRACOTTA_GRAY)
					.instrument(NoteBlockInstrument.BASEDRUM)
					.requiresCorrectToolForDrops()
					.strength(1.5f, 6f)
					.sound(SoundType.MUD_BRICKS)));

	public static final BlockRegistryObject<Block, BlockItem> CREM_COBBLE =
			BLOCKS.register("crem_cobble", () -> new Block(BlockBehaviour.Properties.of()
					.mapColor(MapColor.TERRACOTTA_BROWN)
					.instrument(NoteBlockInstrument.BASEDRUM)
					.requiresCorrectToolForDrops()
					.strength(2f, 6f)
					.sound(SoundType.MUD_BRICKS)));

	public static final BlockRegistryObject<HardenedCremBlock, BlockItem> HARDENED_CREM =
			BLOCKS.register("hardened_crem", () -> new HardenedCremBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.TERRACOTTA_BROWN)
					.instrument(NoteBlockInstrument.BASEDRUM)
					.requiresCorrectToolForDrops()
					.strength(1.5f, 6f)
					.sound(SoundType.MUD_BRICKS)));

	public static final BlockRegistryObject<Block, BlockItem> CHASMFIEND_CHRYSALIS =
			BLOCKS.register("chasmfiend_chrysalis", () -> new Block(BlockBehaviour.Properties.of()
					.mapColor(MapColor.TERRACOTTA_GRAY)
					.instrument(NoteBlockInstrument.BASEDRUM)
					.strength(3f, 9f)
					.sound(SoundType.BASALT)));

	public static final BlockRegistryObject<ChrysalisCoreBlock, BlockItem> CHASMFIEND_CHRYSALIS_CORE =
			BLOCKS.register("chasmfiend_chrysalis_core", () -> new ChrysalisCoreBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_PURPLE)
					.strength(2f, 6f)
					.sound(SoundType.HONEY_BLOCK)));

	public static final BlockRegistryObject<RockbudBlock, BlockItem> ROCKBUD =
			BLOCKS.register("rockbud", () -> new RockbudBlock(shell(MapColor.STONE, SoundType.STONE)
					.strength(0.5f)));

	public static final BlockRegistryObject<VinebudBlock, BlockItem> VINEBUD =
			BLOCKS.register("vinebud", () -> new VinebudBlock(shell(MapColor.PLANT, SoundType.GRASS)
					.strength(0.3f)));

	public static final BlockRegistryObject<RosharanGrassBlock, BlockItem> ROSHARAN_GRASS =
			BLOCKS.register("rosharan_grass", () -> new RosharanGrassBlock(plant(MapColor.PLANT, SoundType.GRASS)
					.replaceable()
					.offsetType(BlockBehaviour.OffsetType.XZ)));

	public static final BlockRegistryObject<PrickletacBlock, BlockItem> PRICKLETAC =
			BLOCKS.register("prickletac", () -> new PrickletacBlock(plant(MapColor.STONE, SoundType.TUFF)
					.strength(0.6f)));

	public static final BlockRegistryObject<LavisPolypBlock, BlockItem> LAVIS_POLYP =
			BLOCKS.register("lavis_polyp", () -> new LavisPolypBlock(plant(MapColor.DIRT, SoundType.ROOTED_DIRT)
					.randomTicks()));

	public static final BlockRegistryObject<KnobweedBlock, BlockItem> KNOBWEED =
			BLOCKS.register("knobweed", () -> new KnobweedBlock(plant(MapColor.SAND, SoundType.GRASS)));

	public static final BlockRegistryObject<FingermossBlock, BlockItem> FINGERMOSS =
			BLOCKS.register("fingermoss", () -> new FingermossBlock(plant(MapColor.COLOR_MAGENTA, SoundType.MOSS_CARPET)));

	public static final BlockRegistryObject<SnarlbrushBlock, BlockItem> SNARLBRUSH =
			BLOCKS.register("snarlbrush", () -> new SnarlbrushBlock(plant(MapColor.COLOR_BROWN, SoundType.AZALEA)));

	public static final Map<DyeColor, BlockRegistryObject<ShalebarkBlock, BlockItem>> SHALEBARK =
			Arrays.stream(SHALEBARK_COLOURS)
					.collect(EnumUtils.toEnumMap(
							DyeColor.class,
							colour -> BLOCKS.register(colour.getName() + "_shalebark", () -> new ShalebarkBlock(colour,
									BlockBehaviour.Properties.of()
											.mapColor(colour)
											.strength(1f)
											.sound(SoundType.CORAL_BLOCK)
											.noOcclusion()
											.pushReaction(PushReaction.DESTROY)))));

	public static final Map<DyeColor, BlockRegistryObject<FrillbloomBlock, BlockItem>> FRILLBLOOM =
			Arrays.stream(FRILLBLOOM_COLOURS)
					.collect(EnumUtils.toEnumMap(
							DyeColor.class,
							colour -> BLOCKS.register(colour.getName() + "_frillbloom", () -> new FrillbloomBlock(colour,
									plant(colour.getMapColor(), SoundType.WET_GRASS)))));

	public static final BlockRegistryObject<LargeRockbudBlock, BlockItem> LARGE_ROCKBUD =
			BLOCKS.register("large_rockbud", () -> new LargeRockbudBlock(shell(MapColor.STONE, SoundType.STONE)
					.strength(1f)));

	public static final BlockRegistryObject<FrostRockbudBlock, BlockItem> FROST_ROCKBUD =
			BLOCKS.register("frost_rockbud", () -> new FrostRockbudBlock(shell(MapColor.STONE, SoundType.STONE)
					.strength(0.3f)));

	public static final BlockRegistryObject<BlackbaneBlock, BlockItem> BLACKBANE =
			BLOCKS.register("blackbane", () -> new BlackbaneBlock(plant(MapColor.COLOR_GREEN, SoundType.GRASS)));

	public static final BlockRegistryObject<EmberbloomBlock, BlockItem> EMBERBLOOM =
			BLOCKS.register("emberbloom", () -> new EmberbloomBlock(plant(MapColor.COLOR_ORANGE, SoundType.AZALEA)));

	public static final BlockRegistryObject<PilevineBlock, BlockItem> PILEVINE =
			BLOCKS.register("pilevine", () -> new PilevineBlock(plant(MapColor.COLOR_GREEN, SoundType.VINE)));

	public static final List<BlockRegistryObject<?, BlockItem>> PLANT_BLOCKS = Stream.of(
					Stream.of(ROCKBUD, LARGE_ROCKBUD, VINEBUD, ROSHARAN_GRASS, PRICKLETAC, LAVIS_POLYP, KNOBWEED, FINGERMOSS,
							SNARLBRUSH, FROST_ROCKBUD, BLACKBANE, EMBERBLOOM, PILEVINE),
					SHALEBARK.values().stream(),
					FRILLBLOOM.values().stream())
			.<BlockRegistryObject<?, BlockItem>>flatMap(stream -> stream)
			.toList();

	private static BlockBehaviour.Properties shell(MapColor colour, SoundType sound)
	{
		return BlockBehaviour.Properties.of()
				.mapColor(colour)
				.noOcclusion()
				.sound(sound)
				.pushReaction(PushReaction.DESTROY);
	}

	private static BlockBehaviour.Properties plant(MapColor colour, SoundType sound)
	{
		return BlockBehaviour.Properties.of()
				.mapColor(colour)
				.noCollission()
				.instabreak()
				.sound(sound)
				.pushReaction(PushReaction.DESTROY);
	}

}
