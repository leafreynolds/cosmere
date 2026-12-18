package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.alchemy.Potion;

import java.util.function.Supplier;

public class PotionDeferredRegister extends WrappedDeferredRegister<Potion>
{
	public PotionDeferredRegister(String modid)
	{
		super(modid, Registries.POTION);
	}

	public PotionRegistryObject register(String name, Supplier<? extends Potion> sup)
	{
		return register(name, sup, PotionRegistryObject::new);
	}
}
