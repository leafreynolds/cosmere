/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

/*
 * File created ~ 22 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.hemalurgy.common.items;

import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.IInvestitureBehavior;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.common.datamaps.SpikeProperties;
import leaf.cosmere.common.investiture.MetalStorage;
import net.minecraft.world.item.ItemStack;

//spike behaviour for items declared via the hemalurgy:spike data map
public class DataMapSpikeBehavior implements IHemalurgicInfo, IInvestitureBehavior
{
	private final SpikeProperties properties;

	public DataMapSpikeBehavior(SpikeProperties properties)
	{
		this.properties = properties;
	}

	@Override
	public Metals.MetalType getSpikeMetalType(ItemStack stack)
	{
		return properties.metal();
	}

	@Override
	public long getSpikeInvestitureCapacity(ItemStack stack)
	{
		return MetalStorage.capacityForNuggets(properties.nuggets());
	}

	//unkeyed and keyed charge can sit side by side
	@Override
	public int getMaxInvestitureKinds(ItemStack stack)
	{
		return 2;
	}

	@Override
	public long getInvestitureCapacity(ItemStack stack)
	{
		return getFeruchemicalCapacity(stack);
	}

	@Override
	public boolean acceptsInvestiture(ItemStack stack, InvestitureKey key)
	{
		return acceptsFeruchemicalCharge(stack, key);
	}
}
