package leaf.cosmere.surgebinding.common.gems;

import leaf.cosmere.api.investiture.IInvestitureBehavior;
import leaf.cosmere.api.investiture.InvestitureKey;
import net.minecraft.world.item.ItemStack;

//gems hold light for days, then go dun fast
public interface IGemLeak extends IInvestitureBehavior
{
	@Override
	default long leakRemaining(ItemStack stack, InvestitureKey key, long amount, long capacity, long elapsed)
	{
		return Gems.dunRemaining(amount, capacity, getLeakTicks(stack, key), elapsed);
	}
}
