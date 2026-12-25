package leaf.cosmere.feruchemy.common.items;

import leaf.cosmere.api.Metals;
import leaf.cosmere.common.datamaps.MetalmindProperties;
import net.minecraft.world.item.ItemStack;

//worn in its own single medallion slot
public class MedallionMetalmindItem extends MetalmindItem
{
	public MedallionMetalmindItem(Metals.MetalType metalType)
	{
		super(metalType);
	}

	//crafted from 3 ingots
	@Override
	public int getMetalNuggets(ItemStack stack)
	{
		return MetalmindProperties.NECKLACE_NUGGETS;
	}
}
