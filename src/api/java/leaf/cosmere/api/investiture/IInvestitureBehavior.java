/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import net.minecraft.world.item.ItemStack;

public interface IInvestitureBehavior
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

	//what an item holding amount has left after time
	default long leakRemaining(ItemStack stack, InvestitureKey key, long amount, long capacity, long elapsed)
	{
		long leakTicks = getLeakTicks(stack, key);
		if (amount <= 0 || capacity <= 0 || leakTicks <= 0 || elapsed <= 0)
		{
			return Math.max(0L, amount);
		}
		if (elapsed >= leakTicks)
		{
			return 0L;
		}

		long leaked = capacity / leakTicks * elapsed + capacity % leakTicks * elapsed / leakTicks;
		return Math.max(0L, amount - leaked);
	}
}
