/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.eventHandlers;

import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.investiture.IInvestitureBehavior;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.cap.item.DataMapItemCapabilities;
import leaf.cosmere.common.investiture.ItemInvestitureStore;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.datamaps.SurgebindingDataMaps;
import leaf.cosmere.surgebinding.common.entity.Chull;
import leaf.cosmere.surgebinding.common.entity.spren.Cryptic;
import leaf.cosmere.surgebinding.common.entity.spren.Honorspren;
import leaf.cosmere.surgebinding.common.gems.GemRules;
import leaf.cosmere.surgebinding.common.gems.Gems;
import leaf.cosmere.surgebinding.common.registries.SurgebindingAttributes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEntityTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

@EventBusSubscriber(modid = Surgebinding.MODID)
public class SurgebindingModEventHandler
{

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void onEntityAttributeModificationEvent(EntityAttributeModificationEvent event)
	{
		for (Roshar.Surges surge : EnumUtils.SURGES)
		{
			event.add(EntityType.PLAYER, SurgebindingAttributes.SURGEBINDING_ATTRIBUTES.get(surge).getHolder());
		}

	}

	@SubscribeEvent
	public static void entityAttributeEvent(EntityAttributeCreationEvent event)
	{
		event.put(SurgebindingEntityTypes.CHULL.get(), Chull.createAttributes().build());
		event.put(SurgebindingEntityTypes.CRYPTIC.get(), Cryptic.createAttributes().build());
		event.put(SurgebindingEntityTypes.HONORSPREN.get(), Honorspren.createAttributes().build());
	}

	//chulls spawn in roshar biomes
	@SubscribeEvent
	public static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event)
	{
		event.register(
				SurgebindingEntityTypes.CHULL.get(),
				SpawnPlacementTypes.ON_GROUND,
				Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				Mob::checkMobSpawnRules,
				RegisterSpawnPlacementsEvent.Operation.REPLACE);

	}

	@SubscribeEvent
	public static void registerDataMaps(RegisterDataMapTypesEvent event)
	{
		event.register(SurgebindingDataMaps.GEM);
	}

	//any item can be made a gem by data pack
	public static void addDataMapCapabilities()
	{
		DataMapItemCapabilities.add(
				CosmereItemCapabilities.INVESTITURE_STORE,
				item -> !(item instanceof IInvestitureBehavior),
				stack -> Gems.fromDataMap(stack) != null
				         ? new ItemInvestitureStore(stack, GemRules.INSTANCE)
				         : null);
	}
}
