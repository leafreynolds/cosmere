/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.common.eventHandlers;

import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.IInvestitureBehavior;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.cap.item.DataMapItemCapabilities;
import leaf.cosmere.common.datamaps.CosmereDataMaps;
import leaf.cosmere.common.datamaps.MetalmindProperties;
import leaf.cosmere.common.eventHandlers.ModBusEventHandler;
import leaf.cosmere.common.investiture.ItemInvestitureStore;
import leaf.cosmere.feruchemy.common.Feruchemy;
import leaf.cosmere.feruchemy.common.items.DataMapMetalmindBehavior;
import leaf.cosmere.feruchemy.common.items.MetalmindCurio;
import leaf.cosmere.feruchemy.common.registries.FeruchemyAttributes;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import top.theillusivec4.curios.api.CuriosCapability;
import top.theillusivec4.curios.api.type.capability.ICurioItem;


@EventBusSubscriber(modid = Feruchemy.MODID)
public class FeruchemyModBusEventHandler
{


	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void onEntityAttributeModificationEvent(EntityAttributeModificationEvent event)
	{
		for (EntityType entityType : ModBusEventHandler.ENTITIES_THAT_CAN_HAVE_POWERS)
		{
			for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
			{
				if (metalType.hasAssociatedManifestation() && FeruchemyAttributes.FERUCHEMY_ATTRIBUTES.containsKey(metalType))
				{
					event.add(entityType, FeruchemyAttributes.FERUCHEMY_ATTRIBUTES.get(metalType).getHolder());
				}
			}

		}
	}

	@SubscribeEvent
	public static void registerDataMaps(RegisterDataMapTypesEvent event)
	{
		event.register(CosmereDataMaps.METALMIND);
	}

	//data map metalminds get a store and a curio slot, our own items handle both themselves
	public static void addDataMapCapabilities()
	{
		DataMapItemCapabilities.add(
				CosmereItemCapabilities.INVESTITURE_STORE,
				item -> !(item instanceof IInvestitureBehavior),
				stack ->
				{
					MetalmindProperties properties = CosmereDataMaps.getMetalmindProperties(stack.getItem());
					return properties != null
					       ? new ItemInvestitureStore(stack, new DataMapMetalmindBehavior(properties))
					       : null;
				});

		DataMapItemCapabilities.add(
				CuriosCapability.ITEM,
				item -> !(item instanceof ICurioItem),
				stack ->
				{
					MetalmindProperties properties = CosmereDataMaps.getMetalmindProperties(stack.getItem());
					return properties != null
					       ? new MetalmindCurio(stack, new DataMapMetalmindBehavior(properties))
					       : null;
				});
	}
}
