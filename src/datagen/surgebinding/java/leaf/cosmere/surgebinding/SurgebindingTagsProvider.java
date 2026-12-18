
/*
 * File updated ~ 20 - 11 - 2024 ~ Leaf
 */

package leaf.cosmere.surgebinding;

import net.minecraft.tags.ItemTags;
import com.google.common.collect.ImmutableList;
import leaf.cosmere.api.CosmereTags;
import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.providers.IBlockProvider;
import leaf.cosmere.common.registration.impl.BlockRegistryObject;
import leaf.cosmere.common.registration.impl.ItemRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.GemBlock;
import leaf.cosmere.surgebinding.common.blocks.GemOreBlock;
import leaf.cosmere.surgebinding.common.items.ShardplateCurioItem;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBiomes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEntityTypes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
import leaf.cosmere.tag.BaseTagProvider;
import leaf.cosmere.tag.IntrinsicCosmereTagBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import javax.annotation.Nullable;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class SurgebindingTagsProvider extends BaseTagProvider
{
	public SurgebindingTagsProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper)
	{
		super(packOutput, lookupProvider, Surgebinding.MODID, existingFileHelper);
	}

	@Override
	protected List<IBlockProvider> getAllBlocks()
	{
		return SurgebindingBlocks.BLOCKS.getAllBlocks();
	}

	@Override
	protected void registerTags(HolderLookup.Provider registries)
	{
		addItems();
		addBlocks();
		addStorageBlocks();
		addEntityTypes();
		addGameEvents();
		addBiomes();

		addContainsMetal();
	}

	private void addItems()
	{
		for (var gems : List.of(SurgebindingItems.SPHERE_CHIP, SurgebindingItems.SPHERE_MARK, SurgebindingItems.SPHERE_BROAM,
				SurgebindingItems.UNCUT_SMALL, SurgebindingItems.UNCUT_MEDIUM, SurgebindingItems.UNCUT_LARGE,
				SurgebindingItems.CUT_SMALL, SurgebindingItems.CUT_MEDIUM, SurgebindingItems.CUT_LARGE))
		{
			gems.values().forEach(item -> addToTag(Tags.Items.GEMS, item));
		}
		addToTag(Tags.Items.GEMS, Items.AMETHYST_SHARD);
		addToTag(Tags.Items.GEMS, Items.EMERALD);
		for (Roshar.Gemstone gemstone : EnumUtils.GEMSTONE_TYPES)
		{
			addToTag(CosmereTags.Items.GEM_TAGS.get(gemstone), SurgebindingItems.UNCUT_SMALL.get(gemstone));
		}

		final ItemRegistryObject<ShardplateCurioItem> shardplateItem = SurgebindingItems.SHARDPLATE;

		addToTag(SurgebindingTags.Items.CHULL_FOOD,
				SurgebindingBlocks.ROSHARAN_GRASS.asItem(),
				SurgebindingBlocks.ROCKBUD.asItem(),
				SurgebindingItems.LAVIS_GRAIN.asItem());

		for (var shalebark : SurgebindingBlocks.SHALEBARK.values())
		{
			addToTag(SurgebindingTags.Items.FLETCHING, shalebark.asItem());
		}

		addToTag(Tags.Items.FOODS_RAW_MEAT, SurgebindingItems.RAW_CHULL_MEAT, SurgebindingItems.RAW_CHULL_LEG);
		addToTag(Tags.Items.FOODS_COOKED_MEAT, SurgebindingItems.COOKED_CHULL_MEAT, SurgebindingItems.COOKED_CHULL_LEG);

		addToTag(Tags.Items.ARMORS, shardplateItem);
		addToTag(CosmereTags.Items.CURIO_SHARDPLATE, shardplateItem);

	}

	//natural ground, builds of it included
	private void addCremSettlesOn()
	{
		getBlockBuilder(SurgebindingTags.Blocks.PACKED_CREMS)
				.add(SurgebindingBlocks.PACKED_CREM.getBlock(),
						SurgebindingBlocks.PALE_PACKED_CREM.getBlock(),
						SurgebindingBlocks.DARK_PACKED_CREM.getBlock());

		getBlockBuilder(SurgebindingTags.Blocks.CREM_SETTLES_ON)
				.add(SurgebindingTags.Blocks.PACKED_CREMS)
				.add(BlockTags.BASE_STONE_OVERWORLD, BlockTags.DIRT, BlockTags.SAND, BlockTags.TERRACOTTA)
				.add(Blocks.GRAVEL, Blocks.CLAY, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE,
						Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.DIRT_PATH,
						Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE,
						Blocks.CUT_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.BLACKSTONE,
						SurgebindingBlocks.PACKED_CREM.getBlock(),
						SurgebindingBlocks.CREM_COBBLE.getBlock(),
						Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK, Blocks.COBBLED_DEEPSLATE,
						Blocks.SNOW_BLOCK);
	}

	private void addBlocks()
	{
		Roshar.Gemstone[] gemstoneList = {Roshar.Gemstone.SMOKESTONE, Roshar.Gemstone.RUBY, Roshar.Gemstone.DIAMOND, Roshar.Gemstone.GARNET, Roshar.Gemstone.ZIRCON, Roshar.Gemstone.TOPAZ, Roshar.Gemstone.HELIODOR};
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.GEM_BLOCKS.get(Roshar.Gemstone.SAPPHIRE));
		addToTag(BlockTags.NEEDS_STONE_TOOL, SurgebindingBlocks.GEM_BLOCKS.get(Roshar.Gemstone.SAPPHIRE));
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.BLOCK_OF_SAPPHIRE);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.GEM_BLOCKS.get(Roshar.Gemstone.AMETHYST));
		addToTag(BlockTags.NEEDS_STONE_TOOL, SurgebindingBlocks.GEM_BLOCKS.get(Roshar.Gemstone.AMETHYST));
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.LARGE_SAPPHIRE_BUD);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.MEDIUM_SAPPHIRE_BUD);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.SMALL_SAPPHIRE_BUD);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.SAPPHIRE_CLUSTER);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.BUDDING_SAPPHIRE);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.GEM_CUTTING_STATION);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.OATHGATE_KEYHOLE);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.OATHGATE_LAMP);

		TagKey<Block> carryOnBlacklist = BlockTags.create(
				ResourceLocation.fromNamespaceAndPath("carryon",
				"block_blacklist")
		);

		for (TagKey<Block> tag : List.of(Tags.Blocks.RELOCATION_NOT_SUPPORTED, carryOnBlacklist))
		{
			addToTag(tag, SurgebindingBlocks.OATHGATE_KEYHOLE);
			addToTag(tag, SurgebindingBlocks.OATHGATE_LAMP);
		}

		addToTag(BlockTags.WITHER_IMMUNE, SurgebindingBlocks.OATHGATE_KEYHOLE);
		addToTag(BlockTags.DRAGON_IMMUNE, SurgebindingBlocks.OATHGATE_KEYHOLE);

		addToHarvestTag(BlockTags.MINEABLE_WITH_AXE, SurgebindingBlocks.HIGHSTORM_BASKET);
		addToHarvestTag(BlockTags.MINEABLE_WITH_SHOVEL, SurgebindingBlocks.CREM);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.HARDENED_CREM);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.PACKED_CREM);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.PALE_PACKED_CREM);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.DARK_PACKED_CREM);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.CREM_COBBLE);

		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.CHASMFIEND_CHRYSALIS);
		addToHarvestTag(BlockTags.MINEABLE_WITH_AXE, SurgebindingBlocks.CHASMFIEND_CHRYSALIS_CORE);

		addCremSettlesOn();

		for (Roshar.Gemstone gemstone : gemstoneList)
		{
			BlockRegistryObject<GemBlock, BlockItem> gemBlock = SurgebindingBlocks.GEM_BLOCKS.get(gemstone);
			BlockRegistryObject<GemOreBlock, BlockItem> gemOre = SurgebindingBlocks.GEM_ORE.get(gemstone);
			BlockRegistryObject<GemOreBlock, BlockItem> gemOreDeepslate = SurgebindingBlocks.GEM_ORE_DEEPSLATE.get(gemstone);
			if (gemBlock == null)
			{
				gemBlock = SurgebindingBlocks.GEM_BLOCKS.get(Roshar.Gemstone.TOPAZ);
			}
			if (gemOre == null)
			{
				gemOre = SurgebindingBlocks.GEM_ORE.get(Roshar.Gemstone.TOPAZ);
			}
			if (gemOreDeepslate == null)
			{
				gemOreDeepslate = SurgebindingBlocks.GEM_ORE_DEEPSLATE.get(Roshar.Gemstone.TOPAZ);
			}

			var list = ImmutableList.of(gemBlock, gemOre, gemOreDeepslate);

			addToTag(BlockTags.NEEDS_STONE_TOOL, gemBlock);
			addToTag(BlockTags.NEEDS_IRON_TOOL, gemOre, gemOreDeepslate);

			for (var block : list)
			{
				addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, block);
				addToTag(CosmereTags.Blocks.DRAGON_PROOF, block);
			}

			addToTag(BlockTags.BEACON_BASE_BLOCKS, gemBlock);
			final TagKey<Block> oreBlockTag = CosmereTags.Blocks.GEM_ORE_BLOCK_TAGS.get(gemstone);
			final TagKey<Item> oreItemTag = CosmereTags.Items.GEM_ORE_ITEM_TAGS.get(gemstone);
			addToTags(oreItemTag, oreBlockTag, gemOre, gemOreDeepslate);

			//parent c:ores lists each c:ores/<type> child tag, as NeoForge does
			getBlockBuilder(Tags.Blocks.ORES).add(oreBlockTag);
			getItemBuilder(Tags.Items.ORES).add(oreItemTag);

			//createOreDrop yields exactly one gem without fortune
			addToTags(Tags.Items.ORE_RATES_SINGULAR, Tags.Blocks.ORE_RATES_SINGULAR, gemOre, gemOreDeepslate);
			addToTags(Tags.Items.ORES_IN_GROUND_STONE, Tags.Blocks.ORES_IN_GROUND_STONE, gemOre);
			addToTags(Tags.Items.ORES_IN_GROUND_DEEPSLATE, Tags.Blocks.ORES_IN_GROUND_DEEPSLATE, gemOreDeepslate);
		}

		for (BlockRegistryObject<?, BlockItem> plantBlock : SurgebindingBlocks.PLANT_BLOCKS)
		{
			addToTag(SurgebindingTags.Blocks.ROSHAR_PLANTS, plantBlock);
		}

		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, SurgebindingBlocks.PRICKLETAC, SurgebindingBlocks.ROCKBUD);

		for (BlockRegistryObject<?, BlockItem> shalebark : SurgebindingBlocks.SHALEBARK.values())
		{
			addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, shalebark);
		}

		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE,
				SurgebindingBlocks.LARGE_ROCKBUD,
				SurgebindingBlocks.FROST_ROCKBUD);

		addToTag(BlockTags.SWORD_EFFICIENT,
				SurgebindingBlocks.ROSHARAN_GRASS,
				SurgebindingBlocks.SNARLBRUSH,
				SurgebindingBlocks.KNOBWEED,
				SurgebindingBlocks.VINEBUD,
				SurgebindingBlocks.FINGERMOSS);
	}

	private void addStorageBlocks()
	{
		final IntrinsicCosmereTagBuilder<Item> itemBuilder = getItemBuilder(Tags.Items.STORAGE_BLOCKS);
		final IntrinsicCosmereTagBuilder<Block> blockBuilder = getBlockBuilder(Tags.Blocks.STORAGE_BLOCKS);
		Roshar.Gemstone[] gemstoneList = {Roshar.Gemstone.SAPPHIRE, Roshar.Gemstone.SMOKESTONE, Roshar.Gemstone.RUBY, Roshar.Gemstone.DIAMOND, Roshar.Gemstone.GARNET, Roshar.Gemstone.ZIRCON, Roshar.Gemstone.AMETHYST, Roshar.Gemstone.TOPAZ, Roshar.Gemstone.HELIODOR};
		for (Roshar.Gemstone gemstone : gemstoneList)
		{
			final TagKey<Item> storageBlockItemTag = CosmereTags.Items.GEM_BLOCK_ITEM_TAGS.get(gemstone);
			final TagKey<Block> storageBlockTag = CosmereTags.Blocks.GEM_BLOCK_TAGS.get(gemstone);
			final BlockRegistryObject<GemBlock, BlockItem> blockRegistryObject = SurgebindingBlocks.GEM_BLOCKS.get(gemstone);

			addToTags(storageBlockItemTag, storageBlockTag, blockRegistryObject);

			itemBuilder.add(storageBlockItemTag);
			blockBuilder.add(storageBlockTag);
		}
	}

	private void addEntityTypes()
	{
		//getEntityTypeBuilder(CosmereTags.EntityTypes.CONTAINS_METAL).add(EntityType.IRON_GOLEM);
		//roshar natives and spren
		addToTag(SurgebindingTags.EntityTypes.HIGHSTORM_IMMUNE,
				SurgebindingEntityTypes.CHULL,
				SurgebindingEntityTypes.CRYPTIC,
				SurgebindingEntityTypes.HONORSPREN);
	}

	private void addGameEvents()
	{

	}

	private void addBiomes()
	{
		getBiomeBuilder(CosmereTags.Biomes.SPAWN_ORES).add(CosmereTags.Biomes.IS_ROSHAR);

		getBiomeBuilder(CosmereTags.Biomes.IS_ROSHAR).add(SurgebindingBiomes.ROSHAR_BIOME_KEY);
		SurgebindingBiomes.ROSHAR_MAP_BIOMES.forEach(getBiomeBuilder(CosmereTags.Biomes.IS_ROSHAR)::add);
		SurgebindingBiomes.SHADESMAR_BIOMES.forEach(getBiomeBuilder(CosmereTags.Biomes.IS_SHADESMAR)::add);
	}


	private void addContainsMetal()
	{

	}
}
