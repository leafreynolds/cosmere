package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedRegistryObject;
import net.minecraft.advancements.CriterionTrigger;
import net.neoforged.neoforge.registries.DeferredHolder;

public class CriterionTriggerRegistryObject<TRIGGER extends CriterionTrigger<?>> extends WrappedRegistryObject<TRIGGER>
{
	public CriterionTriggerRegistryObject(DeferredHolder<CriterionTrigger<?>, TRIGGER> registryObject)
	{
		super(registryObject);
	}
}
