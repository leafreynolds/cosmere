
/*
 * File updated ~ 4 - 1 - 2025 ~ Leaf
 */

package leaf.cosmere.surgebinding;

import leaf.cosmere.BaseRecipeProvider;
import leaf.cosmere.api.CosmereTags;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.recipes.ChoutaRecipe;
import leaf.cosmere.surgebinding.common.recipes.ShardplateChargingRecipe;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.crafting.Ingredient;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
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

		//lavis granola lol
		ShapelessRecipeBuilder
				.shapeless(RecipeCategory.FOOD, SurgebindingItems.LAVIS_RATION)
				.requires(SurgebindingItems.LAVIS_GRAIN, 2)
				.requires(Items.SUGAR)
				.unlockedBy("has_lavis", has(SurgebindingItems.LAVIS_GRAIN))
				.save(output);

		//bigger cuts make more wraps
		ShapelessRecipeBuilder
				.shapeless(RecipeCategory.FOOD, SurgebindingItems.CHOUTA)
				.requires(SurgebindingItems.LAVIS_GRAIN, 2)
				.requires(Tags.Items.FOODS_COOKED_MEAT)
				.unlockedBy("has_lavis", has(SurgebindingItems.LAVIS_GRAIN))
				.save(asChouta(output));

		//rockbud pulp dries into paper
		ShapedRecipeBuilder
				.shaped(RecipeCategory.MISC, Items.PAPER, 3)
				.define('H', SurgebindingItems.ROCKBUD_HUSK)
				.pattern("HHH")
				.unlockedBy("has_husk", has(SurgebindingItems.ROCKBUD_HUSK))
				.save(output, makeRL("paper_from_rockbud_husk"));

		//knobweed to string
		ShapelessRecipeBuilder
				.shapeless(RecipeCategory.MISC, Items.STRING)
				.requires(SurgebindingBlocks.KNOBWEED, 3)
				.unlockedBy("has_knobweed", has(SurgebindingBlocks.KNOBWEED))
				.save(output, makeRL("string_from_knobweed"));

		//roshar arrows
		ShapedRecipeBuilder
				.shaped(RecipeCategory.COMBAT, Items.ARROW, 4)
				.define('F', Items.FLINT)
				.define('S', Items.STICK)
				.define('L', SurgebindingTags.Items.FLETCHING)
				.pattern("F")
				.pattern("S")
				.pattern("L")
				.unlockedBy("has_fletching", has(SurgebindingTags.Items.FLETCHING))
				.save(output, makeRL("arrow_from_shalebark"));

		for (var frillbloom : SurgebindingBlocks.FRILLBLOOM.entrySet())
		{
			ShapelessRecipeBuilder
					.shapeless(RecipeCategory.MISC, DyeItem.byColor(frillbloom.getKey()))
					.requires(frillbloom.getValue())
					.group(frillbloom.getKey().getName() + "_dye")
					.unlockedBy("has_frillbloom", has(frillbloom.getValue()))
					.save(output, makeRL(frillbloom.getKey().getName() + "_dye_from_frillbloom"));
		}

		ShapelessRecipeBuilder
				.shapeless(RecipeCategory.MISC, Items.MAGENTA_DYE)
				.requires(SurgebindingBlocks.FINGERMOSS)
				.group("magenta_dye")
				.unlockedBy("has_fingermoss", has(SurgebindingBlocks.FINGERMOSS))
				.save(output, makeRL("magenta_dye_from_fingermoss"));

		ShapelessRecipeBuilder
				.shapeless(RecipeCategory.MISC, Items.ORANGE_DYE, 2)
				.requires(SurgebindingBlocks.EMBERBLOOM)
				.group("orange_dye")
				.unlockedBy("has_emberbloom", has(SurgebindingBlocks.EMBERBLOOM))
				.save(output, makeRL("orange_dye_from_emberbloom"));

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

		// cook cobble back to packed crem
		SimpleCookingRecipeBuilder
				.smelting(Ingredient.of(SurgebindingBlocks.CREM_COBBLE),
						RecipeCategory.BUILDING_BLOCKS, SurgebindingBlocks.PACKED_CREM, 0.1f, 200)
				.unlockedBy("has_crem_cobble", has(SurgebindingBlocks.CREM_COBBLE))
				.save(output, Surgebinding.rl("packed_crem_from_smelting"));

		//cook packed crem to pale
		SimpleCookingRecipeBuilder
				.smelting(Ingredient.of(SurgebindingBlocks.PACKED_CREM),
						RecipeCategory.BUILDING_BLOCKS, SurgebindingBlocks.PALE_PACKED_CREM, 0.1f, 200)
				.unlockedBy("has_packed_crem", has(SurgebindingBlocks.PACKED_CREM))
				.save(output, Surgebinding.rl("pale_packed_crem_from_smelting"));

		//coal to darken crem
		ShapedRecipeBuilder
				.shaped(RecipeCategory.BUILDING_BLOCKS, SurgebindingBlocks.DARK_PACKED_CREM, 8)
				.define('P', SurgebindingBlocks.PACKED_CREM)
				.define('C', ItemTags.COALS)
				.pattern("PPP")
				.pattern("PCP")
				.pattern("PPP")
				.unlockedBy("has_packed_crem", has(SurgebindingBlocks.PACKED_CREM))
				.save(output);

		ShapedRecipeBuilder
				.shaped(RecipeCategory.DECORATIONS, SurgebindingBlocks.HIGHSTORM_BASKET)
				.define('B', SurgebindingItems.ROCKBUD_HUSK)
				.define('S', Items.STRING)
				.pattern("BSB")
				.pattern("B B")
				.pattern("BBB")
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

		ShapelessRecipeBuilder
				.shapeless(RecipeCategory.MISC, SurgebindingItems.STORMWARDEN_LEDGER)
				.requires(Items.BOOK)
				.requires(Tags.Items.GEMS)
				.unlockedBy("has_gem", has(Tags.Items.GEMS))
				.save(output);

		//Foods and stuff
		RecipeProvider.smeltingResultFromBase(output, SurgebindingItems.COOKED_CHULL_LEG, SurgebindingItems.RAW_CHULL_LEG);
		RecipeProvider.smeltingResultFromBase(output, SurgebindingItems.COOKED_CHULL_MEAT, SurgebindingItems.RAW_CHULL_MEAT);

	}

	//chouta recipe funky
	private static RecipeOutput asChouta(RecipeOutput output)
	{
		return new RecipeOutput()
		{
			@Override
			public Advancement.Builder advancement()
			{
				return output.advancement();
			}

			@Override
			public void accept(ResourceLocation id, Recipe<?> recipe, @Nullable AdvancementHolder advancement,
			                   ICondition... conditions)
			{
				output.accept(id, new ChoutaRecipe((ShapelessRecipe) recipe), advancement, conditions);
			}
		};
	}
}
