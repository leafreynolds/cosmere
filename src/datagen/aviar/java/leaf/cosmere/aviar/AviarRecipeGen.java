/*
 * File updated ~ 4 - 1 - 2025 ~ Leaf
 */

package leaf.cosmere.aviar;

import leaf.cosmere.BaseRecipeProvider;
import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.registries.AviarBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.conditions.IConditionBuilder;

import java.util.concurrent.CompletableFuture;

public class AviarRecipeGen extends BaseRecipeProvider implements IConditionBuilder
{
	public AviarRecipeGen(PackOutput output, CompletableFuture<HolderLookup.Provider> registries)
	{
		super(output, registries, Aviar.MODID);
	}

	@Override
	protected ResourceLocation makeRL(String path)
	{
		return Aviar.rl(path);
	}

	@Override
	protected void addRecipes(RecipeOutput output)
	{
		addPerchRecipes(output);
	}

	//a stick crossbar and post over a slab of the same wood
	private void addPerchRecipes(RecipeOutput output)
	{
		AviarBlocks.PERCHES.forEach((wood, perch) ->
		{
			final Item slab = BuiltInRegistries.ITEM.get(
					ResourceLocation.withDefaultNamespace(wood.name() + "_slab"));
			ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, perch)
					.pattern("SSS")
					.pattern(" S ")
					.pattern(" W ")
					.define('S', Tags.Items.RODS_WOODEN)
					.define('W', slab)
					.unlockedBy("has_slab", has(slab))
					.save(output);
		});
	}

}
