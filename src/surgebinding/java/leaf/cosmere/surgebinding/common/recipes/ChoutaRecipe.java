package leaf.cosmere.surgebinding.common.recipes;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.registries.SurgebindingRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.jetbrains.annotations.NotNull;

//more chouta based on ingredient
public class ChoutaRecipe extends ShapelessRecipe
{
	public static final int HUNGER_PER_CHOUTA = 4;

	public ChoutaRecipe(ShapelessRecipe recipe)
	{
		super(recipe.getGroup(), recipe.category(), recipe.getResultItem(null), recipe.getIngredients());
	}

	@Override
	public @NotNull ItemStack assemble(@NotNull CraftingInput input, @NotNull HolderLookup.Provider registries)
	{
		final ItemStack result = super.assemble(input, registries);
		result.setCount(result.getCount() * wraps(input));
		return result;
	}

	public static int wraps(CraftingInput input)
	{
		int hunger = 0;
		for (ItemStack stack : input.items())
		{
			final FoodProperties food = stack.get(DataComponents.FOOD);
			if (food != null)
			{
				hunger = Math.max(hunger, food.nutrition());
			}
		}
		return Math.max(1, hunger / HUNGER_PER_CHOUTA);
	}

	@Override
	public @NotNull RecipeSerializer<?> getSerializer()
	{
		return SurgebindingRecipes.CHOUTA.get();
	}

	public static class Serializer implements RecipeSerializer<ChoutaRecipe>
	{
		private static final MapCodec<ChoutaRecipe> CODEC = RecipeSerializer.SHAPELESS_RECIPE.codec()
				.xmap(ChoutaRecipe::new, recipe -> recipe);
		private static final StreamCodec<RegistryFriendlyByteBuf, ChoutaRecipe> STREAM_CODEC =
				RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(ChoutaRecipe::new, recipe -> recipe);

		@Override
		public @NotNull MapCodec<ChoutaRecipe> codec()
		{
			return CODEC;
		}

		@Override
		public @NotNull StreamCodec<RegistryFriendlyByteBuf, ChoutaRecipe> streamCodec()
		{
			return STREAM_CODEC;
		}
	}
}
