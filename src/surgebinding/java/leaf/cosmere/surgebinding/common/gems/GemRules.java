/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.gems;

import leaf.cosmere.api.investiture.IInvestitureItem;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import net.minecraft.world.item.ItemStack;

//store rules for items we don't own that a data map made into gems
public final class GemRules implements IInvestitureItem
{
	public static final GemRules INSTANCE = new GemRules();

	private GemRules()
	{
	}

	@Override
	public long getInvestitureCapacity(ItemStack stack)
	{
		GemData data = Gems.get(stack);
		return data == null ? 0L : Gems.capacity(data);
	}

	@Override
	public boolean acceptsInvestiture(ItemStack stack, InvestitureKey key)
	{
		return Stormlight.isRosharan(key);
	}

	@Override
	public long getLeakTicks(ItemStack stack, InvestitureKey key)
	{
		GemData data = Gems.get(stack);
		return data == null ? 0L : Gems.leakTicks(data, stack);
	}
}
