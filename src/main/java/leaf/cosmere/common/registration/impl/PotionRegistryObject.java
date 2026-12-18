package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedRegistryObject;
import net.minecraft.core.Holder;
import net.minecraft.world.item.alchemy.Potion;
import net.neoforged.neoforge.registries.DeferredHolder;

public class PotionRegistryObject extends WrappedRegistryObject<Potion>
{
	private final DeferredHolder<Potion, Potion> holder;

	public PotionRegistryObject(DeferredHolder<Potion, Potion> registryObject)
	{
		super(registryObject);
		this.holder = registryObject;
	}

	//vanilla wants a holder for these
	public Holder<Potion> holder()
	{
		return holder;
	}
}
