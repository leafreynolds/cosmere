package leaf.cosmere.feruchemy.common.registries;

import leaf.cosmere.feruchemy.common.Feruchemy;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BannerPattern;

public class FeruchemyTags
{
	public static class Blocks
	{

	}

	public static class Items
	{

	}

	public static class BannerPatterns
	{
		public static final TagKey<BannerPattern> PATTERN_ITEM_FERUCHEMY = tag("pattern_item/feruchemy");

		private static TagKey<BannerPattern> tag(String name)
		{
			return TagKey.create(Registries.BANNER_PATTERN, new ResourceLocation(Feruchemy.MODID, name));
		}
	}
}
