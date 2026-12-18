package leaf.cosmere.common.registration.impl;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.common.registration.WrappedRegistryObject;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.neoforge.registries.DeferredHolder;

public class StructurePlacementTypeRegistryObject<PLACEMENT extends StructurePlacement> extends WrappedRegistryObject<StructurePlacementType<PLACEMENT>>
{
	public StructurePlacementTypeRegistryObject(DeferredHolder<StructurePlacementType<?>, StructurePlacementType<PLACEMENT>> registryObject)
	{
		super(registryObject);
	}
}
