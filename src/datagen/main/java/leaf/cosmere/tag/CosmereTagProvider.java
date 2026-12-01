/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.tag;

import leaf.cosmere.api.CosmereTags;
import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.providers.IBlockProvider;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.blocks.MetalBlock;
import leaf.cosmere.common.blocks.MetalOreBlock;
import leaf.cosmere.common.items.GodMetalAlloyNuggetItem;
import leaf.cosmere.common.items.MetalIngotItem;
import leaf.cosmere.common.registration.impl.BlockRegistryObject;
import leaf.cosmere.common.registration.impl.ItemRegistryObject;
import leaf.cosmere.common.registry.BlocksRegistry;
import leaf.cosmere.common.registry.GameEventRegistry;
import leaf.cosmere.common.registry.ItemsRegistry;
import leaf.cosmere.common.resource.ore.OreBlockType;
import leaf.cosmere.common.resource.ore.OreType;
import leaf.cosmere.common.util.CosmereEnumUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

public class CosmereTagProvider extends BaseTagProvider
{
	//modern foundry cast shapes, each comes as a reusable gold cast plus single use sand and red sand casts
	private static final List<String> FOUNDRY_CAST_SHAPES = List.of(
			"adze_head", "arrow", "blank", "boots_plating", "bow_grip", "bow_limb",
			"broad_axe_head", "broad_blade", "chestplate_plating", "gem", "hammer_head",
			"helmet_plating", "ingot", "large_plate", "leggings_plating", "maille",
			"nugget", "pick_head", "plate", "repair_kit", "rod", "small_axe_head",
			"small_blade", "tool_binding", "tool_handle", "tough_binding", "tough_handle");

	//sand holds no metal at all
	private static final List<ResourceLocation> FOUNDRY_SAND_CASTS = FOUNDRY_CAST_SHAPES.stream()
			.flatMap(shape -> Stream.of(shape + "_sand_cast", shape + "_red_sand_cast"))
			.map(path -> ResourceLocation.fromNamespaceAndPath("modernfoundry", path))
			.toList();

	//gold casts are gold, but never aluminum
	private static final List<ResourceLocation> FOUNDRY_GOLD_CASTS = FOUNDRY_CAST_SHAPES.stream()
			.map(shape -> ResourceLocation.fromNamespaceAndPath("modernfoundry", shape + "_cast"))
			.toList();


	public CosmereTagProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper)
	{
		super(packOutput, lookupProvider, Cosmere.MODID, existingFileHelper);
	}

	@Override
	protected List<IBlockProvider> getAllBlocks()
	{
		return BlocksRegistry.BLOCKS.getAllBlocks();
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
		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{

			//if (metalType.hasMaterialItem())
			{
				// copper only needs nugget, don't tag ingot
				//if (metalType != Metals.MetalType.COPPER)
				{
					final ItemRegistryObject<MetalIngotItem> ingotRegObj = ItemsRegistry.METAL_INGOTS.get(metalType);
					if (ingotRegObj != null)
					{
						MetalIngotItem ingotItem = ingotRegObj.asItem();

						//don't need to tell the tag what each individual item is if they're tagged correctly
						//add(Tags.Items.INGOTS, ingotItem);

						// tell our ingots what their tags are.
						final TagKey<Item> metalIngotTag = metalType.getMetalIngotTag();
						addToTag(metalIngotTag, ingotItem);

						//tell the ingots that our ingot tags are part of them
						getItemBuilder(Tags.Items.INGOTS).add(metalIngotTag);
					}
				}

				//tell the nuggets that our nugget tags are part of them
				final TagKey<Item> metalNuggetTag = metalType.getMetalNuggetTag();
				getItemBuilder(Tags.Items.NUGGETS).add(metalNuggetTag);

				ItemRegistryObject<Item> nugRegObj = ItemsRegistry.METAL_NUGGETS.get(metalType);
				if (nugRegObj == null)
				{
					nugRegObj = ItemsRegistry.GOD_METAL_NUGGETS.get(metalType);
				}

				if (nugRegObj != null)
				{// tell the Nugget that our Nuggets are related
					Item nuggetItem = nugRegObj.asItem();

					//don't need to tell the tag what each individual item is if they're tagged correctly
					//add(Tags.Items.NUGGETS, nuggetItem);

					// tell our nuggets what their tags are.
					addToTag(metalNuggetTag, nuggetItem);
				}

				// Add the metal alloy nugget to the nugget tags
				if (!metalType.isGodMetal() && metalType.hasAssociatedManifestation())
				{
					for (Metals.MetalType godMetalType : new Metals.MetalType[]{Metals.MetalType.LERASIUM, Metals.MetalType.LERASATIUM})
					{
						final TagKey<Item> godMetalAlloyNuggetTag = godMetalType.getGodMetalAlloyNuggetTag(metalType);
						getItemBuilder(Tags.Items.NUGGETS).add(godMetalAlloyNuggetTag);

						ItemRegistryObject<GodMetalAlloyNuggetItem> alloyNugRegObj = ItemsRegistry.GOD_METAL_ALLOY_NUGGETS.get(godMetalType).get(metalType);
						if (alloyNugRegObj != null)
						{
							Item nuggetItem = alloyNugRegObj.asItem();
							addToTag(godMetalAlloyNuggetTag, nuggetItem);
						}
					}
				}
			}

			if (metalType.hasOre())
			{
				Item item = ItemsRegistry.METAL_RAW_ORE.get(metalType).asItem();
				final TagKey<Item> metalRawTag = metalType.getMetalRawTag();
				addToTag(metalRawTag, item);
			}

			if (metalType.isAlloy())
			{
				Item item = ItemsRegistry.METAL_RAW_BLEND.get(metalType).asItem();
				final TagKey<Item> metalBlendTag = metalType.getMetalBlendTag();
				addToTag(metalBlendTag, item);
			}
		}
	}

	private void addBlocks()
	{
		addToTag(BlockTags.NEEDS_STONE_TOOL, BlocksRegistry.METALWORKING_TABLE);
		addToHarvestTag(BlockTags.MINEABLE_WITH_AXE, BlocksRegistry.METALWORKING_TABLE);
		addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE,
				BlocksRegistry.COBBLED_SANDSTONE,
				BlocksRegistry.BRICKED_SANDSTONE,
				BlocksRegistry.COBBLED_RED_SANDSTONE,
				BlocksRegistry.BRICKED_RED_SANDSTONE);

		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			if (!metalType.hasMaterialItem() || metalType == Metals.MetalType.COPPER)
			{
				continue;
			}

			//put metal type tag on block
			final BlockRegistryObject<MetalBlock, BlockItem> metalBlock = BlocksRegistry.METAL_BLOCKS.get(metalType);

			final TagKey<Block> metalBlockTag = CosmereTags.Blocks.METAL_BLOCK_TAGS.get(metalType);
			addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, metalBlock);
			addToTag(BlockTags.NEEDS_IRON_TOOL, metalBlock);

			//put beacon tag on block
			getBlockBuilder(BlockTags.BEACON_BASE_BLOCKS).add(metalBlockTag);
		}

		for (OreType oreType : CosmereEnumUtils.ORE_TYPES)
		{
			final Metals.MetalType metalType = oreType.getMetalType();
			final OreBlockType oreBlockType = BlocksRegistry.METAL_ORE.get(oreType);

			final TagKey<Block> oreBlockTag = CosmereTags.Blocks.METAL_ORE_BLOCK_TAGS.get(metalType);
			final TagKey<Item> oreItemTag = CosmereTags.Items.METAL_ORE_TAGS.get(metalType);
			final BlockRegistryObject<MetalOreBlock, BlockItem> stone = oreBlockType.stone();
			final BlockRegistryObject<MetalOreBlock, BlockItem> deepslate = oreBlockType.deepslate();
			addToTags(oreItemTag, oreBlockTag, stone, deepslate);

			//parent c:ores lists each c:ores/<type> child tag, as NeoForge does
			getBlockBuilder(Tags.Blocks.ORES).add(oreBlockTag);
			getItemBuilder(Tags.Items.ORES).add(oreItemTag);

			//createOreDrop yields exactly one raw ore without fortune
			addToTags(Tags.Items.ORE_RATES_SINGULAR, Tags.Blocks.ORE_RATES_SINGULAR, stone, deepslate);
			addToTags(Tags.Items.ORES_IN_GROUND_STONE, Tags.Blocks.ORES_IN_GROUND_STONE, stone);
			addToTags(Tags.Items.ORES_IN_GROUND_DEEPSLATE, Tags.Blocks.ORES_IN_GROUND_DEEPSLATE, deepslate);

			hasHarvestData(stone.getBlock());
			hasHarvestData(deepslate.getBlock());

			addToTag(BlockTags.NEEDS_STONE_TOOL, stone);
			addToTag(BlockTags.NEEDS_IRON_TOOL, deepslate);

			addToHarvestTag(BlockTags.MINEABLE_WITH_PICKAXE, stone, deepslate);
		}
	}

	private void addEntityTypes()
	{
		//getEntityTypeBuilder(CosmereTags.EntityTypes.CONTAINS_METAL).add(EntityType.IRON_GOLEM);
	}

	private void addGameEvents()
	{
		addToTag(GameEventTags.VIBRATIONS, GameEventRegistry.KINETIC_INVESTITURE);
		addToTag(GameEventTags.WARDEN_CAN_LISTEN, GameEventRegistry.KINETIC_INVESTITURE);
	}

	private void addBiomes()
	{
		getBiomeBuilder(CosmereTags.Biomes.SPAWN_ORES).add(BiomeTags.IS_OVERWORLD);
	}

	private void addStorageBlocks()
	{
		final IntrinsicCosmereTagBuilder<Item> itemBuilder = getItemBuilder(Tags.Items.STORAGE_BLOCKS);
		final IntrinsicCosmereTagBuilder<Block> blockBuilder = getBlockBuilder(Tags.Blocks.STORAGE_BLOCKS);

		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			if (!metalType.hasMaterialItem() || metalType == Metals.MetalType.COPPER)
			{
				continue;
			}

			final TagKey<Item> storageBlockItemTag = CosmereTags.Items.METAL_BLOCK_ITEM_TAGS.get(metalType);
			final TagKey<Block> storageBlockTag = CosmereTags.Blocks.METAL_BLOCK_TAGS.get(metalType);
			final BlockRegistryObject<MetalBlock, BlockItem> blockRegistryObject = BlocksRegistry.METAL_BLOCKS.get(metalType);

			addToTags(storageBlockItemTag, storageBlockTag, blockRegistryObject);

			itemBuilder.add(storageBlockItemTag);
			blockBuilder.add(storageBlockTag);
		}
	}

	private void addContainsMetal()
	{
		final IntrinsicCosmereTagBuilder<Item> metalItemTagBuilder = getItemBuilder(CosmereTags.Items.CONTAINS_METAL);
		final IntrinsicCosmereTagBuilder<Block> metalBlockTagBuilder = getBlockBuilder(CosmereTags.Blocks.CONTAINS_METAL);
		final IntrinsicCosmereTagBuilder<EntityType<?>> entityTagBuilder = getEntityTypeBuilder(CosmereTags.EntityTypes.CONTAINS_METAL);
		final IntrinsicCosmereTagBuilder<Item> aluminumItemTagBuilder = getItemBuilder(CosmereTags.Items.CONTAINS_ALUMINUM);
		final IntrinsicCosmereTagBuilder<Block> aluminumBlockTagBuilder = getBlockBuilder(CosmereTags.Blocks.CONTAINS_ALUMINUM);

		metalItemTagBuilder.addOptionalTag(CosmereTags.Items.METAL_SPIKE);

		//Our metals
		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			final boolean isAluminum = metalType == Metals.MetalType.ALUMINUM;
			final IntrinsicCosmereTagBuilder<Item> itemTagBuilder =
					isAluminum
					? aluminumItemTagBuilder
					: metalItemTagBuilder;

			final IntrinsicCosmereTagBuilder<Block> blockTagBuilder =
					isAluminum
					? aluminumBlockTagBuilder
					: metalBlockTagBuilder;

			//Items
			final TagKey<Item> metalRawTag = CosmereTags.Items.METAL_RAW_TAGS.get(metalType);
			final TagKey<Item> metalBlendTag = CosmereTags.Items.METAL_DUST_TAGS.get(metalType);
			final TagKey<Item> metalNuggetTag = CosmereTags.Items.METAL_NUGGET_TAGS.get(metalType);
			final TagKey<Item> metalIngotTag = CosmereTags.Items.METAL_INGOT_TAGS.get(metalType);
			final TagKey<Item> storageItemBlockTag = CosmereTags.Items.METAL_BLOCK_ITEM_TAGS.get(metalType);
			//Blocks
			final TagKey<Block> oreBlockTag = CosmereTags.Blocks.METAL_ORE_BLOCK_TAGS.get(metalType);
			final TagKey<Block> storageBlockTag = CosmereTags.Blocks.METAL_BLOCK_TAGS.get(metalType);

			if (metalType.hasOre()
					|| metalType == Metals.MetalType.IRON
					|| metalType == Metals.MetalType.COPPER
					|| metalType == Metals.MetalType.GOLD)
			{
				itemTagBuilder.add(metalRawTag);
				itemTagBuilder.add(CosmereTags.Items.METAL_ORE_TAGS.get(metalType));
				blockTagBuilder.add(oreBlockTag);
			}

			if (metalType.isAlloy())
			{
				itemTagBuilder.add(metalBlendTag);
			}

			//all else is guaranteed to have stuff in it
			itemTagBuilder.add(metalNuggetTag);
			itemTagBuilder.add(metalIngotTag);
			itemTagBuilder.add(storageItemBlockTag);
			blockTagBuilder.add(storageBlockTag);
		}

		// copper oxidation/waxing variants are derived at runtime from NeoForge data maps, see DerivedItemTags

		//vanilla metal things with no recipe
		metalItemTagBuilder
				.add(Items.CHAINMAIL_HELMET,
						Items.CHAINMAIL_CHESTPLATE,
						Items.CHAINMAIL_LEGGINGS,
						Items.CHAINMAIL_BOOTS,
						Items.IRON_HORSE_ARMOR,
						Items.GOLDEN_HORSE_ARMOR,
						Items.BELL,
						Items.CHIPPED_ANVIL,
						Items.DAMAGED_ANVIL,
						Items.TRIAL_KEY,
						Items.OMINOUS_TRIAL_KEY,
						Items.ENCHANTED_GOLDEN_APPLE,
						Items.GILDED_BLACKSTONE,
						Items.COMMAND_BLOCK_MINECART,
						Items.WATER_BUCKET,
						Items.LAVA_BUCKET,
						Items.MILK_BUCKET,
						Items.POWDER_SNOW_BUCKET,
						Items.AXOLOTL_BUCKET,
						Items.COD_BUCKET,
						Items.PUFFERFISH_BUCKET,
						Items.SALMON_BUCKET,
						Items.TADPOLE_BUCKET,
						Items.TROPICAL_FISH_BUCKET);

		//create can make one from a contraption cart with no metal in the recipe
		metalItemTagBuilder.add(Items.FURNACE_MINECART);

		metalBlockTagBuilder
				.add(Blocks.BELL,
						Blocks.CHIPPED_ANVIL,
						Blocks.DAMAGED_ANVIL,
						Blocks.GILDED_BLACKSTONE,
						Blocks.WATER_CAULDRON,
						Blocks.LAVA_CAULDRON,
						Blocks.POWDER_SNOW_CAULDRON);

		//never derived from recipes, even when crafted from metal
		getItemBuilder(CosmereTags.Items.CONTAINS_METAL_EXCLUSIONS)
				.add(Items.GRASS_BLOCK, Items.FARMLAND, Items.GLASS, Items.GLASS_PANE, Items.TORCH, Items.SHULKER_BOX,
						Items.ICE, Items.BLUE_ICE, Items.PACKED_ICE, Items.DIAMOND, Items.EMERALD, Items.MAP)
				.add(ItemTags.BEDS)
				.addOptional(ResourceLocation.fromNamespaceAndPath("projecte", "philosophers_stone"))//problem child
				.addOptional(FOUNDRY_SAND_CASTS.toArray(ResourceLocation[]::new))
				//crushing a casing gives wood chips, which then become chip wood planks
				.addOptional(ResourceLocation.fromNamespaceAndPath("createdieselgenerators", "wood_chip"));

		//casts are molded around any ingot or nugget,
		//so one aluminum option tagged them and everything poured into them
		//we can exclude them without a dependency here
		getItemBuilder(CosmereTags.Items.CONTAINS_ALUMINUM_EXCLUSIONS)
				.addOptional(FOUNDRY_SAND_CASTS.toArray(ResourceLocation[]::new))
				.addOptional(FOUNDRY_GOLD_CASTS.toArray(ResourceLocation[]::new));

		// TODO: Decide if duralumin can be pushed/pulled on or not. For now, I assume the answer is that it contains aluminum so it acts like aluminum outside of burning/storing/tapping
		// getItemBuilder(CosmereTags.Items.CONTAINS_ALUMINUM_EXCLUSIONS)
		// 		.add(CosmereTags.Items.CONTAINS_METAL_EXCLUSIONS)
		// 		.add(CosmereTags.Items.METAL_DUST_TAGS.get(Metals.MetalType.DURALUMIN),
		// 				CosmereTags.Items.METAL_NUGGET_TAGS.get(Metals.MetalType.DURALUMIN),
		// 				CosmereTags.Items.METAL_INGOT_TAGS.get(Metals.MetalType.DURALUMIN),
		// 				CosmereTags.Items.METAL_BLOCK_ITEM_TAGS.get(Metals.MetalType.DURALUMIN));

		//entities
		entityTagBuilder.add(EntityType.IRON_GOLEM);
		entityTagBuilder.add(EntityType.MINECART);
		entityTagBuilder.add(EntityType.CHEST_MINECART);
		entityTagBuilder.add(EntityType.FURNACE_MINECART);
		entityTagBuilder.add(EntityType.HOPPER_MINECART);
		entityTagBuilder.add(EntityType.TNT_MINECART);
	}
}