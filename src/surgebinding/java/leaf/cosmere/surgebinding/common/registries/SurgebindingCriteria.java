package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.common.registration.impl.CriterionTriggerDeferredRegister;
import leaf.cosmere.common.registration.impl.CriterionTriggerRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.advancements.OathgateTravelTrigger;

public class SurgebindingCriteria
{
	public static final CriterionTriggerDeferredRegister TRIGGERS = new CriterionTriggerDeferredRegister(Surgebinding.MODID);

	public static final CriterionTriggerRegistryObject<OathgateTravelTrigger> OATHGATE_TRAVEL =
			TRIGGERS.register("oathgate_travel", OathgateTravelTrigger::new);
}
