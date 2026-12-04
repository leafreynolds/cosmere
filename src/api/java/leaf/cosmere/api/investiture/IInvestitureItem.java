/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import net.minecraft.world.item.ItemStack;

//items that hold investiture implement this, and main gives them a store capability
public interface IInvestitureItem
{
	//in InvestitureUnits
	long getInvestitureCapacity(ItemStack stack);

	boolean acceptsInvestiture(ItemStack stack, InvestitureKey key);

	//a gem holds only one, some form of light
	//a spike can hold both hemalurgic and feruchemical charge
	//technically, metalminds can hold both keyed and unkeyed attribute at the same time
	default int getMaxInvestitureKinds(ItemStack stack)
	{
		return 1;
	}

	//game ticks for a full item of this kind to leak empty, 0 for never
	default long getLeakTicks(ItemStack stack, InvestitureKey key)
	{
		return 0L;
	}
}
