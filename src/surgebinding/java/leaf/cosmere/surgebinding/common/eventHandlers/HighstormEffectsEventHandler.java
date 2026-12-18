package leaf.cosmere.surgebinding.common.eventHandlers;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = Surgebinding.MODID)
public class HighstormEffectsEventHandler
{
	@SubscribeEvent
	public static void onEntityTick(EntityTickEvent.Post event)
	{
		if (!(event.getEntity() instanceof LivingEntity living)
				|| living.level().isClientSide()
				|| !living.isAlive()
				|| !HighstormEffects.checkTick(living))
		{
			return;
		}
		RosharCapability.get(living.level()).ifPresent(roshar ->
				HighstormEffects.apply(living, roshar, HighstormEffects.debrisTick(living)));
	}
}
