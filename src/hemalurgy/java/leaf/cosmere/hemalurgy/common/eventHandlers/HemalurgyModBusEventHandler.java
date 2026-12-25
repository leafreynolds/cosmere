/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.hemalurgy.common.eventHandlers;

import leaf.cosmere.api.investiture.IInvestitureBehavior;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.cap.item.DataMapItemCapabilities;
import leaf.cosmere.common.datamaps.CosmereDataMaps;
import leaf.cosmere.common.datamaps.SpikeProperties;
import leaf.cosmere.common.investiture.ItemInvestitureStore;
import leaf.cosmere.hemalurgy.common.Hemalurgy;
import leaf.cosmere.hemalurgy.common.capabilities.HemalurgyItemCapabilities;
import leaf.cosmere.hemalurgy.common.entity.Koloss;
import leaf.cosmere.hemalurgy.common.items.DataMapSpikeBehavior;
import leaf.cosmere.hemalurgy.common.items.IHemalurgicInfo;
import leaf.cosmere.hemalurgy.common.items.SpikeCurio;
import leaf.cosmere.hemalurgy.common.registries.HemalurgyAttributes;
import leaf.cosmere.hemalurgy.common.registries.HemalurgyEntityTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import top.theillusivec4.curios.api.CuriosCapability;
import top.theillusivec4.curios.api.type.capability.ICurioItem;


@EventBusSubscriber(modid = Hemalurgy.MODID)
public class HemalurgyModBusEventHandler
{

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void onEntityAttributeModificationEvent(EntityAttributeModificationEvent event)
	{
		event.add(EntityType.PLAYER, HemalurgyAttributes.SPIRITWEB_INTEGRITY.getHolder());
	}


	@SubscribeEvent
	public static void entityAttributeEvent(EntityAttributeCreationEvent event)
	{
		event.put(HemalurgyEntityTypes.KOLOSS_LARGE.get(), Koloss.largeAttributes().build());
		event.put(HemalurgyEntityTypes.KOLOSS_MEDIUM.get(), Koloss.mediumAttributes().build());
		event.put(HemalurgyEntityTypes.KOLOSS_SMALL.get(), Koloss.smallAttributes().build());
	}

	@SubscribeEvent
	public static void registerDataMaps(RegisterDataMapTypesEvent event)
	{
		event.register(CosmereDataMaps.SPIKE);
	}

	//data map spikes get the spike cap, a store for feruchemical charge, and a curio slot
	public static void addDataMapCapabilities()
	{
		DataMapItemCapabilities.add(
				HemalurgyItemCapabilities.SPIKE,
				item -> true,
				stack ->
				{
					if (stack.getItem() instanceof IHemalurgicInfo spike)
					{
						return spike;
					}
					SpikeProperties properties = HemalurgyItemCapabilities.getSpikeProperties(stack.getItem());
					return properties != null ? new DataMapSpikeBehavior(properties) : null;
				});

		DataMapItemCapabilities.add(
				CosmereItemCapabilities.INVESTITURE_STORE,
				item -> !(item instanceof IInvestitureBehavior),
				stack ->
				{
					SpikeProperties properties = HemalurgyItemCapabilities.getSpikeProperties(stack.getItem());
					return properties != null
					       ? new ItemInvestitureStore(stack, new DataMapSpikeBehavior(properties))
					       : null;
				});

		DataMapItemCapabilities.add(
				CuriosCapability.ITEM,
				item -> !(item instanceof ICurioItem),
				stack ->
				{
					SpikeProperties properties = HemalurgyItemCapabilities.getSpikeProperties(stack.getItem());
					return properties != null
					       ? new SpikeCurio(stack, new DataMapSpikeBehavior(properties))
					       : null;
				});
	}
}
