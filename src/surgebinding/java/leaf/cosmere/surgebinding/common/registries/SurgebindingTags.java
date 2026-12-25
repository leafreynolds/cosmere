package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BannerPattern;


public class SurgebindingTags
{
	public static class Blocks
	{
		public static final TagKey<Block> CREM_SETTLES_ON = tag("crem_settles_on");
		public static final TagKey<Block> PACKED_CREMS = tag("packed_crems");
		public static final TagKey<Block> ROSHAR_PLANTS = tag("roshar_plants");

		private static TagKey<Block> tag(String name)
		{
			return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Surgebinding.MODID, name));
		}
	}

	public static class Biomes
	{
		public static final TagKey<Biome> HAS_ROCKBUD = tag("has_rockbud");
		public static final TagKey<Biome> HAS_VINEBUD = tag("has_vinebud");
		public static final TagKey<Biome> HAS_ROSHARAN_GRASS = tag("has_rosharan_grass");
		public static final TagKey<Biome> HAS_SPARSE_ROSHARAN_GRASS = tag("has_sparse_rosharan_grass");
		public static final TagKey<Biome> HAS_PRICKLETAC = tag("has_prickletac");
		public static final TagKey<Biome> HAS_LAVIS = tag("has_lavis");
		public static final TagKey<Biome> HAS_KNOBWEED = tag("has_knobweed");
		public static final TagKey<Biome> HAS_FINGERMOSS = tag("has_fingermoss");
		public static final TagKey<Biome> HAS_SNARLBRUSH = tag("has_snarlbrush");
		public static final TagKey<Biome> HAS_SHALEBARK = tag("has_shalebark");
		public static final TagKey<Biome> HAS_FRILLBLOOM = tag("has_frillbloom");
		public static final TagKey<Biome> HAS_CHASM_FRILLBLOOM = tag("has_chasm_frillbloom");
		public static final TagKey<Biome> HAS_LARGE_ROCKBUD = tag("has_large_rockbud");
		public static final TagKey<Biome> HAS_SHALEBARK_MOUNDS = tag("has_shalebark_mounds");
		public static final TagKey<Biome> HAS_COLD_ROCKBUD = tag("has_cold_rockbud");
		public static final TagKey<Biome> HAS_BLACKBANE = tag("has_blackbane");
		public static final TagKey<Biome> HAS_EMBERBLOOM = tag("has_emberbloom");
		public static final TagKey<Biome> HAS_PILEVINE = tag("has_pilevine");

		private static TagKey<Biome> tag(String name)
		{
			return TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Surgebinding.MODID, name));
		}
	}

	public static class Items
	{
		public static final TagKey<Item> CHULL_FOOD = tag("chull_food");
		public static final TagKey<Item> FLETCHING = tag("fletching");

		private static TagKey<Item> tag(String name)
		{
			return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Surgebinding.MODID, name));
		}
	}

	public static class EntityTypes
	{
		public static final TagKey<EntityType<?>> HIGHSTORM_IMMUNE = tag("highstorm_immune");

		private static TagKey<EntityType<?>> tag(String name)
		{
			return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Surgebinding.MODID, name));
		}
	}

	public static class BannerPatterns
	{
		public static final TagKey<BannerPattern> PATTERN_ITEM_SURGE = tag("pattern_item/surge");
		public static final TagKey<BannerPattern> PATTERN_ITEM_RADIANT_ORDER = tag("pattern_item/radiant_order");

		private static TagKey<BannerPattern> tag(String name)
		{
			return TagKey.create(Registries.BANNER_PATTERN, ResourceLocation.fromNamespaceAndPath(Surgebinding.MODID, name));
		}
	}
}
