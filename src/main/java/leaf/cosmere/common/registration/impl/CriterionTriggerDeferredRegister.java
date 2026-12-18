package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;

import java.util.function.Supplier;

public class CriterionTriggerDeferredRegister extends WrappedDeferredRegister<CriterionTrigger<?>>
{
	public CriterionTriggerDeferredRegister(String modid)
	{
		super(modid, Registries.TRIGGER_TYPE);
	}

	public <TRIGGER extends CriterionTrigger<?>> CriterionTriggerRegistryObject<TRIGGER> register(String name,
			Supplier<? extends TRIGGER> sup)
	{
		return register(name, sup, CriterionTriggerRegistryObject::new);
	}
}
