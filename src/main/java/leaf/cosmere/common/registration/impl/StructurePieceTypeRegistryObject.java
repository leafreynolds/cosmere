package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedRegistryObject;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;

public class StructurePieceTypeRegistryObject extends WrappedRegistryObject<StructurePieceType>
{
	public StructurePieceTypeRegistryObject(DeferredHolder<StructurePieceType, StructurePieceType> registryObject)
	{
		super(registryObject);
	}
}
