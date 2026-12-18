package leaf.cosmere.feruchemy.common.items;

import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.IInvestitureBehavior;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.common.datamaps.MetalmindProperties;
import leaf.cosmere.common.investiture.FeruchemyCharge;
import leaf.cosmere.common.investiture.MetalStorage;
import net.minecraft.world.item.ItemStack;

//metalmind behaviour for items declared via the feruchemy:metalmind data map
public class DataMapMetalmindBehavior implements IInvestitureBehavior
{
	private final MetalmindProperties properties;

	public DataMapMetalmindBehavior(MetalmindProperties properties)
	{
		this.properties = properties;
	}

	public Metals.MetalType getMetalType()
	{
		return properties.metal();
	}

	//unkeyed charge and charge keyed to someone can sit side by side
	@Override
	public int getMaxInvestitureKinds(ItemStack stack)
	{
		return 2;
	}

	@Override
	public long getInvestitureCapacity(ItemStack stack)
	{
		return MetalStorage.capacityForNuggets(properties.nuggets());
	}

	@Override
	public boolean acceptsInvestiture(ItemStack stack, InvestitureKey key)
	{
		return FeruchemyCharge.isChargeFor(key, properties.metal());
	}
}
