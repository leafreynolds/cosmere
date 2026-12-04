/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.common.items;

import leaf.cosmere.api.Metals;
import leaf.cosmere.common.datamaps.MetalmindProperties;
import net.minecraft.world.item.ItemStack;

public class BraceletMetalmindItem extends MetalmindItem
{
	public BraceletMetalmindItem(Metals.MetalType metalType)
	{
		super(metalType);
	}

	//crafted from 6 ingots
	@Override
	public int getMetalNuggets(ItemStack stack)
	{
		return MetalmindProperties.BRACELET_NUGGETS;
	}
}
