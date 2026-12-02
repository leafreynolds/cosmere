/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.helpers;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.CosmereTags;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

import java.lang.reflect.Method;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

// Thanks to ProjectE's EMC mapper for inspiration on how to handle this

/**
 * Adds items to tags like {@link CosmereTags.Items#CONTAINS_METAL} when they are crafted (at any depth) from something
 * already in the tag. Runs on the server after every data load; the result is bound into the real tags, so clients
 * receive it with the normal tag sync and {@code stack.is(tag)} works everywhere.
 * <p>
 * Recipes are read through {@link Recipe#getIngredients()}. If your recipe type stores its inputs elsewhere,
 * register a reader during mod construction:
 * <pre>{@code DerivedItemTags.registerIngredientReader(MyRecipe.class, r -> r.inputs());}</pre>
 */
public final class DerivedItemTags
{
	// excluded: datapack tag of items never derived into this tag, even when crafted from something in it
	private record TrackedTag(TagKey<Item> items, TagKey<Block> blocks, TagKey<Item> excluded)
	{
	}

	// figure out what recipe caused this and from what mod
	private record Conversion(Item result, List<Set<Item>> slots, String source)
	{
	}

	private static final List<TrackedTag> TRACKED = List.of(
			new TrackedTag(CosmereTags.Items.CONTAINS_METAL, CosmereTags.Blocks.CONTAINS_METAL, CosmereTags.Items.CONTAINS_METAL_EXCLUSIONS),
			new TrackedTag(CosmereTags.Items.CONTAINS_ALUMINUM, CosmereTags.Blocks.CONTAINS_ALUMINUM, CosmereTags.Items.CONTAINS_ALUMINUM_EXCLUSIONS));

	private static final Map<Class<?>, Function<Recipe<?>, List<Ingredient>>> READERS = new LinkedHashMap<>();

	private static final Method BIND_HOLDER_TAGS = ObfuscationReflectionHelper.findMethod(
			Holder.Reference.class, "bindTags", Collection.class);

	static
	{
		// smithing recipes report no ingredients and keep them in package-private fields, so rebuild them from the public predicates
		registerIngredientReader(SmithingTransformRecipe.class, r -> List.of(
				ingredientMatching(r::isTemplateIngredient),
				ingredientMatching(r::isBaseIngredient),
				ingredientMatching(r::isAdditionIngredient)));
	}

	private DerivedItemTags()
	{
	}

	@SuppressWarnings("unchecked")
	public static synchronized <R extends Recipe<?>> void registerIngredientReader(Class<R> type, Function<R, List<Ingredient>> reader)
	{
		READERS.put(type, recipe -> reader.apply((R) recipe));
	}

	/**
	 * Called after tags are bound on a server data load (world start, /reload).
	 */
	public static synchronized void inject(RecipeManager recipeManager, RegistryAccess registryAccess)
	{
		final List<Conversion> conversions = readRecipes(recipeManager, registryAccess);

		Map<TagKey<Item>, Collection<? extends Holder<Item>>> itemAdditions = new HashMap<>();
		Map<TagKey<Block>, Collection<? extends Holder<Block>>> blockAdditions = new HashMap<>();
		for (TrackedTag tracked : TRACKED)
		{
			final Set<Item> found = propagate(tracked, conversions);
			itemAdditions.put(tracked.items(), found.stream().map(BuiltInRegistries.ITEM::wrapAsHolder).toList());
			//by item, not BlockItem.getBlock
			blockAdditions.put(tracked.blocks(), BuiltInRegistries.BLOCK.holders()
					.filter(holder -> found.contains(holder.value().asItem()))
					.toList());
		}

		addToTags(BuiltInRegistries.ITEM, itemAdditions);
		addToTags(BuiltInRegistries.BLOCK, blockAdditions);
	}

	private static List<Conversion> readRecipes(RecipeManager recipeManager, RegistryAccess registryAccess)
	{
		List<Conversion> conversions = new ArrayList<>();
		Map<String, Integer> unreadable = new TreeMap<>();
		Set<Item> catalysts = new HashSet<>();
		BuiltInRegistries.ITEM.getTagOrEmpty(CosmereTags.Items.RECIPE_CATALYSTS)
				.forEach(holder -> catalysts.add(holder.value()));

		for (RecipeHolder<?> holder : recipeManager.getRecipes())
		{
			try
			{
				// no isSpecial() skip: Create marks every processing recipe special just to hide it from the recipe book.
				// Truly dynamic recipes (vanilla/cosmere CustomRecipe) report no result and no ingredients, so they drop out below anyway.
				final Recipe<?> recipe = holder.value();
				final ItemStack resultStack = recipe.getResultItem(registryAccess);
				// we have one confirmed bug report that the result _can_ be null https://github.com/leafreynolds/cosmere/issues/58
				if (resultStack == null || resultStack.isEmpty())
				{
					continue;
				}

				final List<Ingredient> ingredients = ingredientsOf(recipe);
				if (ingredients.isEmpty())
				{
					unreadable.merge(String.valueOf(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())), 1, Integer::sum);
					continue;
				}

				// a tool only goes into a result that is itself a tool, like a netherite upgrade
				// otherwise it's held and kept, like create scraping copper with any axe
				final boolean resultIsTool = resultStack.isDamageableItem();
				//crafting uses up every input, machines keep or burn their molds
				final boolean keepsCatalysts = !(recipe instanceof CraftingRecipe);
				List<Set<Item>> slots = new ArrayList<>();
				for (Ingredient ingredient : ingredients)
				{
					Set<Item> options = new HashSet<>();
					for (ItemStack option : ingredient.getItems())
					{
						// a returned container or crafting tool isn't consumed into the result
						if (!option.hasCraftingRemainingItem()
							&& (resultIsTool || !option.isDamageableItem())
							&& !(keepsCatalysts && catalysts.contains(option.getItem())))
						{
							options.add(option.getItem());
						}
					}
					slots.add(options);
				}
				final String source = "recipe " + holder.id()
						+ " (type " + BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()) + ")";
				conversions.add(new Conversion(resultStack.getItem(), slots, source));
			}
			catch (Exception e)
			{
				// a broken modded recipe or ingredient must not take down world load or /reload
				CosmereAPI.logger.error("[DerivedTags] Skipping recipe {}, it crashed while reading its ingredients. Please report this to {}.", holder.id(), holder.id().getNamespace(), e);
			}
		}

		// in-world conversions with no recipe: copper weathers and is scraped back, waxing and unwaxing (the wax is never metal)
		BuiltInRegistries.BLOCK.getDataMap(NeoForgeDataMaps.OXIDIZABLES).forEach((key, oxidizable) ->
				addTwoWay(conversions, BuiltInRegistries.BLOCK.get(key), oxidizable.nextOxidationStage(),
						"data map " + NeoForgeDataMaps.OXIDIZABLES.id()));
		BuiltInRegistries.BLOCK.getDataMap(NeoForgeDataMaps.WAXABLES).forEach((key, waxable) ->
				addTwoWay(conversions, BuiltInRegistries.BLOCK.get(key), waxable.waxed(),
						"data map " + NeoForgeDataMaps.WAXABLES.id()));

		if (!unreadable.isEmpty())
		{
			CosmereAPI.logger.info("[DerivedTags] Recipes skipped because no ingredients could be read (register a reader with DerivedItemTags.registerIngredientReader): {}", unreadable);
		}
		return conversions;
	}

	// an item is in the tag if any recipe for it has any ingredient option already in the tag; repeat until nothing new is found
	private static Set<Item> propagate(TrackedTag tracked, List<Conversion> conversions)
	{
		final TagKey<Item> tag = tracked.items();
		Set<Item> excluded = new HashSet<>();
		BuiltInRegistries.ITEM.getTagOrEmpty(tracked.excluded()).forEach(holder -> excluded.add(holder.value()));

		Set<Item> base = new HashSet<>();
		BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(holder -> base.add(holder.value()));
		Set<Item> found = new HashSet<>(base);

		boolean grew;
		do
		{
			grew = false;
			for (Conversion conversion : conversions)
			{
				if (found.contains(conversion.result()) || excluded.contains(conversion.result()))
				{
					continue;
				}
				final Optional<Item> via = conversion.slots().stream().flatMap(Set::stream).filter(found::contains).findFirst();
				if (via.isPresent())
				{
					found.add(conversion.result());
					grew = true;
					CosmereAPI.logger.info("[DerivedTags] {}: {} added, thanks to {} in {}",
							tag.location(),
							BuiltInRegistries.ITEM.getKey(conversion.result()),
							BuiltInRegistries.ITEM.getKey(via.get()),
							conversion.source());
				}
			}
		}
		while (grew);

		prune(tag, base, found, conversions);
		return found;
	}

	//ignore silly recipes trying to taint non-metal things with metal
	private static void prune(TagKey<Item> tag, Set<Item> base, Set<Item> found, List<Conversion> conversions)
	{
		//a recipe straight from tagged metal is never silly, like a minecart from iron ingots
		//only metal picked up second hand from other derived items gets pruned
		Set<Item> direct = new HashSet<>();
		for (Conversion conversion : conversions)
		{
			if (conversion.slots().stream().flatMap(Set::stream).anyMatch(base::contains))
			{
				direct.add(conversion.result());
			}
		}

		boolean shrank;
		do
		{
			shrank = false;
			for (Conversion conversion : conversions)
			{
				final Item result = conversion.result();
				if (base.contains(result)
						|| direct.contains(result)
						|| !found.contains(result)
						|| !madeWithout(found, conversion))
				{
					continue;
				}
				found.remove(result);
				shrank = true;
				CosmereAPI.logger.info("[DerivedTags] {}: {} removed, {} makes it without any",
						tag.location(),
						BuiltInRegistries.ITEM.getKey(result),
						conversion.source());
			}
		}
		while (shrank);
	}

	// true when the recipe has inputs we can see and none of them can be in the tag
	private static boolean madeWithout(Set<Item> found, Conversion conversion)
	{
		boolean anyInput = false;
		for (Set<Item> slot : conversion.slots())
		{
			for (Item option : slot)
			{
				anyInput = true;
				if (found.contains(option))
				{
					return false;
				}
			}
		}
		return anyInput;
	}

	private static List<Ingredient> ingredientsOf(Recipe<?> recipe)
	{
		final List<Ingredient> ingredients = READERS.entrySet().stream()
				.filter(entry -> entry.getKey().isInstance(recipe))
				.map(Map.Entry::getValue)
				.findFirst()
				.orElse(Recipe::getIngredients)
				.apply(recipe);

		// create item application can hand the held item back, so it never goes into the result
		// held item is slot 1, see create's ItemApplicationRecipe.getRequiredHeldItem
		if (ingredients.size() >= 2 && keepsHeldItem(recipe))
		{
			List<Ingredient> consumed = new ArrayList<>(ingredients);
			consumed.remove(1);
			return consumed;
		}
		return ingredients;
	}

	private static final Map<Class<?>, Optional<Method>> KEEP_HELD_ITEM = new HashMap<>();

	// looked up by name so we don't need create at compile time
	private static boolean keepsHeldItem(Recipe<?> recipe)
	{
		final Optional<Method> method = KEEP_HELD_ITEM.computeIfAbsent(recipe.getClass(), type ->
		{
			try
			{
				final Method found = type.getMethod("shouldKeepHeldItem");
				return found.getReturnType() == boolean.class ? Optional.of(found) : Optional.empty();
			}
			catch (NoSuchMethodException e)
			{
				return Optional.empty();
			}
		});
		try
		{
			return method.isPresent() && (boolean) method.get().invoke(recipe);
		}
		catch (ReflectiveOperationException e)
		{
			return false;
		}
	}

	private static Ingredient ingredientMatching(Predicate<ItemStack> predicate)
	{
		return Ingredient.of(BuiltInRegistries.ITEM.stream()
				.map(Item::getDefaultInstance)
				.filter(stack -> !stack.isEmpty() && predicate.test(stack)));
	}

	// same call vanilla makes when it loads tags, with our holders appended
	private static <T> void addToTags(Registry<T> registry, Map<TagKey<T>, Collection<? extends Holder<T>>> additions)
	{
		Map<TagKey<T>, List<Holder<T>>> tags = new HashMap<>();
		Map<Holder<T>, Set<TagKey<T>>> listed = new HashMap<>();
		registry.getTags().forEach(pair ->
		{
			tags.put(pair.getFirst(), pair.getSecond().stream().toList());
			pair.getSecond().forEach(holder ->
					listed.computeIfAbsent(holder, h -> new HashSet<>()).add(pair.getFirst()));
		});

		//tags bound outside the tag map
		Map<Holder.Reference<T>, Set<TagKey<T>>> unlisted = new HashMap<>();
		registry.holders().forEach(holder ->
		{
			Set<TagKey<T>> mapped = listed.getOrDefault(holder, Set.of());
			Set<TagKey<T>> own = new HashSet<>();
			holder.tags().filter(tag -> !mapped.contains(tag)).forEach(own::add);
			if (!own.isEmpty())
			{
				unlisted.put(holder, own);
			}
		});

		additions.forEach((tag, holders) ->
		{
			Set<Holder<T>> merged = new LinkedHashSet<>(tags.getOrDefault(tag, List.of()));
			for (Holder<T> holder : holders)
			{
				//kept off the synced list
				Set<TagKey<T>> own = unlisted.get(holder);
				if (own != null)
				{
					own.add(tag);
				}
				else
				{
					merged.add(holder);
				}
			}
			tags.put(tag, List.copyOf(merged));
		});
		registry.bindTags(tags);

		unlisted.forEach((holder, own) ->
		{
			holder.tags().forEach(own::add);
			bindHolderTags(holder, own);
		});
	}

	private static <T> void bindHolderTags(Holder.Reference<T> holder, Set<TagKey<T>> tags)
	{
		try
		{
			BIND_HOLDER_TAGS.invoke(holder, tags);
		}
		catch (ReflectiveOperationException e)
		{
			CosmereAPI.logger.error("[DerivedTags] Couldn't restore tags on {}", holder.key(), e);
		}
	}

	private static void addTwoWay(List<Conversion> conversions, Block a, Block b, String source)
	{
		if (a.asItem() == Items.AIR || b.asItem() == Items.AIR)
		{
			return;
		}
		conversions.add(new Conversion(b.asItem(), List.of(Set.of(a.asItem())), source));
		conversions.add(new Conversion(a.asItem(), List.of(Set.of(b.asItem())), source));
	}
}
