package leaf.cosmere.allomancy.common.registries;

import leaf.cosmere.allomancy.common.Allomancy;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BannerPattern;

public class AllomancyTags
{
	public static class Blocks
	{

	}

	public static class Items
	{

	}

	public static class BannerPatterns
	{
		public static final TagKey<BannerPattern> PATTERN_ITEM_ALLOMANCY = tag("pattern_item/allomancy");

		private static TagKey<BannerPattern> tag(String name)
		{
			return TagKey.create(Registries.BANNER_PATTERN, new ResourceLocation(Allomancy.MODID, name));
		}
	}
}
