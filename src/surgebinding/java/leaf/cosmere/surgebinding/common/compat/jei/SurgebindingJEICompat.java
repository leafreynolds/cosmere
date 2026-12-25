package leaf.cosmere.surgebinding.common.compat.jei;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.gems.Sphere;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.List;

@JeiPlugin
public class SurgebindingJEICompat implements IModPlugin
{
	@Override
	public ResourceLocation getPluginUid()
	{
		return Surgebinding.rl("jei");
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration)
	{
		var guiHelper = registration.getJeiHelpers().getGuiHelper();
		registration.addRecipeCategories(new GemCuttingCategory(guiHelper));
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration)
	{
		registration.addRecipes(GemCuttingCategory.TYPE, GemCuttingRecipe.all());

		//spheres and cut gems have no crafting recipe, so say where they come from
		List<ItemStack> spheres = Arrays.stream(Sphere.values())
				.flatMap(sphere -> SurgebindingItems.spheres(sphere).values().stream())
				.map(item -> item.asItem().getDefaultInstance())
				.toList();
		registration.addItemStackInfo(spheres,
				Component.translatable("jei.surgebinding.info.spheres"));

		List<ItemStack> cuts = Arrays.stream(Roshar.GemSize.values())
				.flatMap(size -> SurgebindingItems.cuts(size).values().stream())
				.map(item -> item.asItem().getDefaultInstance())
				.toList();
		registration.addItemStackInfo(cuts,
				Component.translatable("jei.surgebinding.info.cut_gems"));

		registration.addIngredientInfo(SurgebindingBlocks.GEM_CUTTING_STATION,
				Component.translatable("jei.surgebinding.info.gem_cutting_station"));
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration)
	{
		registration.addRecipeCatalysts(GemCuttingCategory.TYPE, SurgebindingBlocks.GEM_CUTTING_STATION);
	}
}
