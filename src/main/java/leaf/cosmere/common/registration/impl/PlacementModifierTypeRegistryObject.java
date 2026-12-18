package leaf.cosmere.common.registration.impl;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.common.registration.WrappedRegistryObject;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.neoforge.registries.DeferredHolder;

public class PlacementModifierTypeRegistryObject<PLACEMENT extends PlacementModifier> extends WrappedRegistryObject<PlacementModifierType<PLACEMENT>>
{
	public PlacementModifierTypeRegistryObject(DeferredHolder<PlacementModifierType<?>, PlacementModifierType<PLACEMENT>> registryObject)
	{
		super(registryObject);
	}
}
