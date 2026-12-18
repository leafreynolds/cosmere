package leaf.cosmere.common.registration.impl;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.common.registration.WrappedRegistryObject;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.neoforge.registries.DeferredHolder;

public class StructureTypeRegistryObject<STRUCTURE extends Structure> extends WrappedRegistryObject<StructureType<STRUCTURE>>
{
	public StructureTypeRegistryObject(DeferredHolder<StructureType<?>, StructureType<STRUCTURE>> registryObject)
	{
		super(registryObject);
	}
}
