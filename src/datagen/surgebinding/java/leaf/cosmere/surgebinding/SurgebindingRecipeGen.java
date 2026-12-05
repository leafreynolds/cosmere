
/*
 * File updated ~ 4 - 1 - 2025 ~ Leaf
 */

package leaf.cosmere.surgebinding;

import leaf.cosmere.BaseRecipeProvider;
import leaf.cosmere.api.CosmereTags;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.recipes.ShardplateChargingRecipe;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.SpecialRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.conditions.IConditionBuilder;

import java.util.concurrent.CompletableFuture;

public class SurgebindingRecipeGen extends BaseRecipeProvider implements IConditionBuilder
{
	public SurgebindingRecipeGen(PackOutput output, CompletableFuture<HolderLookup.Provider> registries)
	{
		super(output, registries, Surgebinding.MODID);
	}

	@Override
	protected ResourceLocation makeRL(String path)
	{
		return Surgebinding.rl(path);
	}

	@Override
	protected void addRecipes(RecipeOutput output)
	{
		//Gemstone Blocks
		Roshar.Gemstone[] gemstonesList = {Roshar.Gemstone.SAPPHIRE, Roshar.Gemstone.SMOKESTONE, Roshar.Gemstone.RUBY, Roshar.Gemstone.DIAMOND, Roshar.Gemstone.GARNET, Roshar.Gemstone.ZIRCON, Roshar.Gemstone.TOPAZ, Roshar.Gemstone.HELIODOR};
		for (Roshar.Gemstone gemstone : gemstonesList)
		{
			compressRecipe(SurgebindingBlocks.GEM_BLOCKS.get(gemstone).getBlock(), CosmereTags.Items.GEM_TAGS.get(gemstone)).save(output);
			decompressRecipe(output, SurgebindingItems.uncut(Roshar.GemSize.SMALL, gemstone), SurgebindingBlocks.GEM_BLOCKS.get(gemstone), gemstone.getName() + "_block_deconstruct");
		}
		compressRecipe(SurgebindingBlocks.GEM_BLOCKS.get(Roshar.Gemstone.AMETHYST).getBlock(), CosmereTags.Items.GEM_TAGS.get(Roshar.Gemstone.AMETHYST)).save(output);
		decompressRecipe(output, Items.AMETHYST_SHARD, SurgebindingBlocks.GEM_BLOCKS.get(Roshar.Gemstone.AMETHYST), "amethyst_block_deconstruct");

		SpecialRecipeBuilder
				.special(ShardplateChargingRecipe::new)
				.save(output, Surgebinding.rl("plate_charging").toString());

		//gems are cut at the new station
		ShapedRecipeBuilder
				.shaped(RecipeCategory.DECORATIONS, SurgebindingBlocks.GEM_CUTTING_STATION)
				.define('I', Tags.Items.INGOTS_IRON)
				.define('S', Items.STONECUTTER)
				.define('T', Items.CRAFTING_TABLE)
				.pattern("II")
				.pattern("ST")
				.unlockedBy("has_gem", has(Tags.Items.GEMS))
				.save(output);

		//a flamespren in an uncut ruby, framed in pewter because pewter makes augmenters
		ShapedRecipeBuilder
				.shaped(RecipeCategory.MISC, SurgebindingItems.HEATRIAL)
				.define('P', CosmereTags.Items.METAL_INGOT_TAGS.get(Metals.MetalType.PEWTER))
				.define('R', SurgebindingItems.uncut(Roshar.GemSize.SMALL, Roshar.Gemstone.RUBY))
				.pattern(" P ")
				.pattern("PRP")
				.pattern(" P ")
				.unlockedBy("has_ruby", has(SurgebindingItems.uncut(Roshar.GemSize.SMALL, Roshar.Gemstone.RUBY)))
				.save(output);

		//log spine, sticks for the carrying bars
		ShapedRecipeBuilder
				.shaped(RecipeCategory.TRANSPORTATION, SurgebindingItems.BRIDGE)
				.define('L', ItemTags.LOGS)
				.define('S', Tags.Items.RODS_WOODEN)
				.pattern("SLS")
				.pattern("SLS")
				.pattern("SLS")
				.unlockedBy("has_logs", has(ItemTags.LOGS))
				.save(output);

		//Foods and stuff
		RecipeProvider.smeltingResultFromBase(output, SurgebindingItems.COOKED_CHULL_LEG, SurgebindingItems.RAW_CHULL_LEG);
		RecipeProvider.smeltingResultFromBase(output, SurgebindingItems.COOKED_CHULL_MEAT, SurgebindingItems.RAW_CHULL_MEAT);

	}
}
