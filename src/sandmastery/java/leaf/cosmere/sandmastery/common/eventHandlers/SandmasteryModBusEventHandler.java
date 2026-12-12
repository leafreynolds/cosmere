package leaf.cosmere.sandmastery.common.eventHandlers;

import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.blocks.entities.SandSpreaderBE;
import leaf.cosmere.sandmastery.common.datamaps.SandmasteryDataMaps;
import leaf.cosmere.sandmastery.common.investiture.SandPouchInvestitureStore;
import leaf.cosmere.sandmastery.common.items.sandpouch.SandpouchItemHandler;
import leaf.cosmere.sandmastery.common.registries.SandmasteryAttributes;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlockEntitiesRegistry;
import leaf.cosmere.sandmastery.common.registries.SandmasteryItems;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import leaf.cosmere.sandmastery.common.entities.SandDecoyEntity;
import leaf.cosmere.sandmastery.common.registries.SandmasteryEntityTypes;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

@EventBusSubscriber(modid = Sandmastery.MODID)
public class SandmasteryModBusEventHandler
{
	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void onEntityAttributeModificationEvent(EntityAttributeModificationEvent event)
	{
		event.add(EntityType.PLAYER, SandmasteryAttributes.RIBBONS.getHolder());
	}

	@SubscribeEvent
	public static void registerEntityAttributes(EntityAttributeCreationEvent event)
	{
		event.put(SandmasteryEntityTypes.SAND_DECOY.get(), SandDecoyEntity.createAttributes().build());
	}

	@SubscribeEvent
	public static void registerDataMaps(RegisterDataMapTypesEvent event)
	{
		event.register(SandmasteryDataMaps.HYDRATION);
	}

	@SubscribeEvent
	public static void registerCapabilities(RegisterCapabilitiesEvent event)
	{
		event.registerBlockEntity(
				Capabilities.ItemHandler.BLOCK,
				SandmasteryBlockEntitiesRegistry.SAND_SPREADER_BE.get(),
				(SandSpreaderBE blockEntity, Direction side) -> blockEntity.getItemHandler());

		event.registerItem(
				Capabilities.ItemHandler.ITEM,
				(stack, context) -> new SandpouchItemHandler(stack),
				SandmasteryItems.SAND_POUCH_ITEM.get());

		//the pouch keeps its charge in layer counts rather than main's component, so it brings its own store
		event.registerItem(
				CosmereItemCapabilities.INVESTITURE_STORE,
				(stack, context) -> new SandPouchInvestitureStore(stack),
				SandmasteryItems.SAND_POUCH_ITEM.get());
	}
}
