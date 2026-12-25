/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.recipes;

import leaf.cosmere.api.CosmereTags;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.StoredInvestiture;
import leaf.cosmere.surgebinding.common.gems.Gems;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.items.HeatrialItem;
import leaf.cosmere.surgebinding.common.items.ShardplateCurioItem;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDataComponents;
import leaf.cosmere.surgebinding.common.registries.SurgebindingRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;

public class ShardplateChargingRecipe extends CustomRecipe
{
	private static final Ingredient SHARDPLATE = Ingredient.of(CosmereTags.Items.CURIO_SHARDPLATE);

	public ShardplateChargingRecipe(CraftingBookCategory pCategory)
	{
		super(pCategory);
	}

	@Override
	public boolean matches(CraftingInput inv, @Nonnull Level world)
	{
		boolean hasGem = false;
		ItemStack shardplate = null;

		for (int i = 0; i < inv.size(); i++)
		{
			ItemStack stack = inv.getItem(i);
			if (stack.isEmpty())
			{
				continue;
			}

			if (isChargeTarget(stack))
			{
				//only one allowed
				if (shardplate != null)
				{
					return false;
				}

				shardplate = stack;
			}
			else if (Gems.isGem(stack))
			{
				if (stack.getCount() == 1)
				{
					//but multiple gems allowed
					hasGem = true;
				}
				else
				{
					return false;
				}
			}
			else if (stack.isEmpty())
			{
				//ignore empty slots
			}
			else
			{
				//if its not a vial, bottle, or nugget, then its not a valid recipe
				return false;
			}
		}

		if (shardplate == null)
		{
			//no shardplate, no service
			return false;
		}
		//Returns true if there is a gem AND if there is space to charge
		return hasGem && Stormlight.space(shardplate) > 0;
	}


	//shardplate, or a fabrial like a heatrial that holds light
	private static boolean isChargeTarget(ItemStack stack)
	{
		return SHARDPLATE.test(stack) || stack.getItem() instanceof HeatrialItem;
	}

	@Override
	public ItemStack assemble(CraftingInput inv, HolderLookup.Provider pRegistryAccess)
	{
		for (ItemStack item : inv.items())
		{
			if (item.getItem() instanceof HeatrialItem)
			{
				ItemStack heatrial = item.copyWithCount(1);
				IInvestitureStore store = Stormlight.store(heatrial);
				if (store != null)
				{
					store.insert(Stormlight.KEY, transferAmount(inv), false);
				}
				return heatrial;
			}
		}

		//Determine what kind of plate it is
		ShardplateCurioItem shardplateItem = null;
		CompoundTag dataTag = null;
		CustomData owner = null;
		IInvestitureStore plate = null;
		for (ItemStack item : inv.items())
		{
			if (item.is(CosmereTags.Items.CURIO_SHARDPLATE))
			{
				shardplateItem = (ShardplateCurioItem) item.getItem();
				dataTag = item.get(SurgebindingDataComponents.SHARD_DATA.get());
				//the owning radiant lives in custom data, same as the plate's attuned player
				owner = item.get(DataComponents.CUSTOM_DATA);
				plate = Stormlight.store(item);
			}
		}

		ItemStack itemstack = new ItemStack(shardplateItem);
		if (owner != null)
		{
			itemstack.set(DataComponents.CUSTOM_DATA, owner);
		}
		if (dataTag != null && !dataTag.isEmpty())
		{
			//copy so the result doesn't share the input's tag
			itemstack.set(SurgebindingDataComponents.SHARD_DATA.get(), dataTag.copy());
		}

		IInvestitureStore result = Stormlight.store(itemstack);

		if (result != null && plate != null)
		{
			//keep what the plate already held, then top it up from the gems
			for (StoredInvestiture stored : plate.contents())
			{
				result.insert(stored.key(), stored.amount(), false);
			}
			result.insert(Stormlight.KEY, transferAmount(inv), false);
		}

		return itemstack;
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput inv)
	{
		NonNullList<ItemStack> remaining = NonNullList.withSize(inv.size(), ItemStack.EMPTY);

		List<ItemStack> gemstones = new ArrayList<>();
		List<Integer> gemstoneIndices = new ArrayList<>();
		List<Long> gemstoneCharges = new ArrayList<>();

		for (int i = 0; i < inv.size(); i++)
		{
			ItemStack stack = inv.getItem(i);
			if (Gems.isGem(stack))
			{
				IInvestitureStore store = Stormlight.store(stack);
				gemstones.add(stack.copy());
				gemstoneIndices.add(i);
				gemstoneCharges.add(store == null ? 0L : store.amountOf(Stormlight.KEY));
			}
		}

		long toTransfer = transferAmount(inv);
		long totalAvailable = gemstoneCharges.stream().mapToLong(Long::longValue).sum();


		long transferred = 0;
		for (int j = 0; j < gemstones.size(); j++)
		{
			long available = gemstoneCharges.get(j);
			long amountToDrain = 0;
			if (j == gemstones.size() - 1)
			{
				amountToDrain = toTransfer - transferred;
			}
			else if (totalAvailable > 0)
			{
				amountToDrain = (long) Math.floor(toTransfer * ((double) available / totalAvailable));
			}

			ItemStack gem = gemstones.get(j);
			IInvestitureStore store = Stormlight.store(gem);
			if (store != null && amountToDrain > 0)
			{
				transferred += store.extract(Stormlight.KEY, Math.min(available, amountToDrain), false);
			}
			remaining.set(gemstoneIndices.get(j), gem);
		}

		return remaining;
	}


	private static long transferAmount(CraftingInput inv)
	{
		long space = 0;
		long available = 0;
		for (ItemStack stack : inv.items())
		{
			IInvestitureStore store = Stormlight.store(stack);
			if (store == null)
			{
				continue;
			}
			if (isChargeTarget(stack))
			{
				space = store.insert(Stormlight.KEY, Long.MAX_VALUE / 2, true);
			}
			else if (Gems.isGem(stack))
			{
				available += store.amountOf(Stormlight.KEY);
			}
		}
		return Math.min(space, available);
	}

	@Override
	public boolean canCraftInDimensions(int width, int height)
	{
		//if you can fit 2 items, the bottle and a metal, you can combine
		return width * height > 1;
	}

	@Override
	public @Nonnull RecipeSerializer<?> getSerializer()
	{
		return SurgebindingRecipes.PLATE_CHARGE.get();
	}
}
