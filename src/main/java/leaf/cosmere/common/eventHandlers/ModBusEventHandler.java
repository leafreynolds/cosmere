/*
 * File updated ~ 22 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.common.eventHandlers;

import leaf.cosmere.api.investiture.IInvestitureBehavior;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.cap.item.DataMapItemCapabilities;
import leaf.cosmere.common.datamaps.CosmereDataMaps;
import leaf.cosmere.common.investiture.ItemInvestitureStore;
import leaf.cosmere.common.registry.AttributesRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;


@EventBusSubscriber(modid = Cosmere.MODID)
public class ModBusEventHandler
{
	//one place that multiple sub mods can reference?
	public final static EntityType[] ENTITIES_THAT_CAN_HAVE_POWERS = {
			EntityType.PLAYER,

			EntityType.VILLAGER,
			EntityType.ZOMBIE_VILLAGER,
			EntityType.WANDERING_TRADER,

			EntityType.EVOKER,
			EntityType.ILLUSIONER,
			EntityType.PILLAGER,
			EntityType.VINDICATOR,
			EntityType.WITCH,

			EntityType.PIGLIN,
			EntityType.PIGLIN_BRUTE,

			EntityType.CAT,
			EntityType.LLAMA,
			EntityType.TRADER_LLAMA,
	};


	@SubscribeEvent
	public static void registerDataMaps(RegisterDataMapTypesEvent event)
	{
		event.register(CosmereDataMaps.DIMENSION_PLANET);
		event.register(CosmereDataMaps.DEVICE_EFFICIENCY);
	}

	@SubscribeEvent
	public static void registerCapabilities(RegisterCapabilitiesEvent event)
	{
		for (Item item : BuiltInRegistries.ITEM)
		{
			if (item instanceof IInvestitureBehavior investitureItem)
			{
				event.registerItem(
						CosmereItemCapabilities.INVESTITURE_STORE,
						(stack, context) -> new ItemInvestitureStore(stack, investitureItem),
						item);
			}
		}
		DataMapItemCapabilities.register(event);
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void onEntityAttributeModificationEvent(EntityAttributeModificationEvent event)
	{
		event.add(EntityType.PLAYER, AttributesRegistry.XP_RATE_ATTRIBUTE.getHolder());
		event.add(EntityType.PLAYER, AttributesRegistry.NIGHT_VISION_ATTRIBUTE.getHolder());
		event.add(EntityType.PLAYER, AttributesRegistry.SIZE_ATTRIBUTE.getHolder());

		for (EntityType entityType : ModBusEventHandler.ENTITIES_THAT_CAN_HAVE_POWERS)
		{
			event.add(entityType, AttributesRegistry.COGNITIVE_CONCEALMENT.getHolder());
			event.add(entityType, AttributesRegistry.CONNECTION.getHolder());
			event.add(entityType, AttributesRegistry.COSMERE_FORTUNE.getHolder());
			event.add(entityType, AttributesRegistry.IDENTITY.getHolder());
			event.add(entityType, AttributesRegistry.DETERMINATION.getHolder());
			event.add(entityType, AttributesRegistry.WARMTH.getHolder());
			event.add(entityType, AttributesRegistry.HEALING_STRENGTH.getHolder());
		}
	}
}
