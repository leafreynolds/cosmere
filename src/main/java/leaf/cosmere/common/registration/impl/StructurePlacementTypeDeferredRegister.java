package leaf.cosmere.common.registration.impl;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

import java.util.function.Supplier;

public class StructurePlacementTypeDeferredRegister extends WrappedDeferredRegister<StructurePlacementType<?>>
{
	public StructurePlacementTypeDeferredRegister(String modid)
	{
		super(modid, Registries.STRUCTURE_PLACEMENT);
	}

	public <PLACEMENT extends StructurePlacement> StructurePlacementTypeRegistryObject<PLACEMENT> register(String name,
			Supplier<? extends StructurePlacementType<PLACEMENT>> sup)
	{
		return register(name, sup, StructurePlacementTypeRegistryObject::new);
	}

	public <PLACEMENT extends StructurePlacement> StructurePlacementTypeRegistryObject<PLACEMENT> registerCodec(String name,
			Supplier<MapCodec<PLACEMENT>> codec)
	{
		return register(name, () -> () -> codec.get());
	}
}
