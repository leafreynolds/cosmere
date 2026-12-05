package leaf.cosmere.surgebinding.common.compat.jei;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.gems.GemCut;
import leaf.cosmere.surgebinding.common.gems.GemCutting;
import leaf.cosmere.surgebinding.common.gems.Gems;
import leaf.cosmere.surgebinding.common.gems.Sphere;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDataComponents;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.List;

public class GemCuttingCategory extends AbstractRecipeCategory<GemCuttingRecipe>
{
	public static final RecipeType<GemCuttingRecipe> TYPE =
			RecipeType.create(Surgebinding.MODID, "gem_cutting", GemCuttingRecipe.class);

	//wide enough for the crouch hint
	private static final int WIDTH = 150;
	private static final int HEIGHT = 32;
	private static final int SLOT_Y = 14;
	private static final int OUTPUT_X = 60;
	//biggest first, the order the station cuts them in
	private static final List<Sphere> SPHERES = List.of(Sphere.BROAM, Sphere.MARK, Sphere.CHIP);

	public GemCuttingCategory(IGuiHelper guiHelper)
	{
		super(TYPE,
				Component.translatable("jei.surgebinding.gem_cutting"),
				guiHelper.createDrawableItemLike(SurgebindingBlocks.GEM_CUTTING_STATION),
				WIDTH,
				HEIGHT);
	}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, GemCuttingRecipe recipe, IFocusGroup focuses)
	{
		builder.addInputSlot(1, SLOT_Y)
				.setStandardSlotBackground()
				.addItemStack(recipe.input().getDefaultInstance());

		if (recipe.spheres())
		{
			addSphereSlots(builder, recipe);
		}
		else
		{
			addCutSlot(builder, recipe);
		}
	}

	//the slot cycles through each cut with its odds
	private static void addCutSlot(IRecipeLayoutBuilder builder, GemCuttingRecipe recipe)
	{
		var cutItem = SurgebindingItems.cut(Gems.sizeOf(recipe.data().volume()), recipe.data().gem());
		List<ItemStack> cuts = Arrays.stream(GemCut.values()).map(cut ->
		{
			ItemStack stack = new ItemStack(cutItem.get());
			stack.set(SurgebindingDataComponents.GEM_CUT.get(), cut);
			return stack;
		}).toList();

		builder.addOutputSlot(OUTPUT_X, SLOT_Y)
				.setOutputSlotBackground()
				.addItemStacks(cuts)
				.addRichTooltipCallback((view, tooltip) ->
						view.getDisplayedItemStack().ifPresent(stack ->
						{
							int chance = GemCutting.chanceOf(Gems.cutOf(stack));
							tooltip.add(Component.translatable("jei.surgebinding.gem_cutting.chance", chance));
						}));
	}

	private static void addSphereSlots(IRecipeLayoutBuilder builder, GemCuttingRecipe recipe)
	{
		int x = OUTPUT_X;
		for (Sphere sphere : SPHERES)
		{
			int max = GemCutting.maxSpheres(recipe.data(), sphere);
			if (max <= 0)
			{
				continue;
			}
			builder.addOutputSlot(x, SLOT_Y)
					.setOutputSlotBackground()
					.addRichTooltipCallback((view, tooltip) ->
							tooltip.add(Component.translatable("jei.surgebinding.gem_cutting.up_to", max)))
					.addItemLike(SurgebindingItems.sphere(sphere, recipe.data().gem()));
			x += 18;
		}
	}

	@Override
	public void createRecipeExtras(IRecipeExtrasBuilder builder, GemCuttingRecipe recipe, IFocusGroup focuses)
	{
		builder.addRecipeArrow().setPosition(26, SLOT_Y + 1);
		String how = recipe.spheres() ? "spheres" : "whole";
		builder.addText(Component.translatable("jei.surgebinding.gem_cutting." + how), WIDTH, 10)
				.setPosition(0, 0)
				.setColor(0xFF404040);
	}
}
