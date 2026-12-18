/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

/*
 * File created ~ 22 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.common.items;

import leaf.cosmere.api.Metals;
import leaf.cosmere.common.items.MetalCurioStoreItem;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurio;

//ICurio for data-map metalminds.
//gold makes piglins neutral
//nicrosil strips powers on unequip
public class MetalmindCurio implements ICurio
{
	private final ItemStack stack;
	private final DataMapMetalmindBehavior metalmind;

	public MetalmindCurio(ItemStack stack, DataMapMetalmindBehavior metalmind)
	{
		this.stack = stack;
		this.metalmind = metalmind;
	}

	@Override
	public ItemStack getStack()
	{
		return stack;
	}

	@Override
	public boolean makesPiglinsNeutral(SlotContext slotContext)
	{
		return metalmind.getMetalType() == Metals.MetalType.GOLD;
	}

	@Override
	public void onUnequip(SlotContext slotContext, ItemStack newStack)
	{
		ICurio.super.onUnequip(slotContext, newStack);

		//Clear any nicrosil feruchemy based powers
		if (metalmind.getMetalType() == Metals.MetalType.NICROSIL)
		{
			MetalCurioStoreItem.clearNicrosilPowers(slotContext.entity());
		}
	}
}
