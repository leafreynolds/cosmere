package leaf.cosmere.feruchemy.common.items;

import leaf.cosmere.api.Metals;
import leaf.cosmere.common.items.PowerMetalCurioItem;

public class NicrosilMedallionMetalmindItem extends PowerMetalCurioItem
{
	public NicrosilMedallionMetalmindItem(Metals.MetalType metalType)
	{
		super(metalType);
	}

	//same metal as a necklace
	@Override
	public int getMaxCapacity()
	{
		return 3;
	}
}
