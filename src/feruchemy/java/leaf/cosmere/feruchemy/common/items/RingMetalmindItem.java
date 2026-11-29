/*
 * File updated ~ 10 - 8 - 2024 ~ Leaf
 */

package leaf.cosmere.feruchemy.common.items;

import leaf.cosmere.api.Metals;
import leaf.cosmere.common.datamaps.MetalmindProperties;
import net.minecraft.world.item.ItemStack;

public class RingMetalmindItem extends MetalmindItem
{
	public RingMetalmindItem(Metals.MetalType metalType)
	{
		super(metalType);
	}

	//crafted from 8 nuggets
	@Override
	public int getMetalNuggets(ItemStack stack)
	{
		return MetalmindProperties.RING_NUGGETS;
	}
}
