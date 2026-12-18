package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

import java.util.function.Supplier;

public class StructurePieceTypeDeferredRegister extends WrappedDeferredRegister<StructurePieceType>
{
	public StructurePieceTypeDeferredRegister(String modid)
	{
		super(modid, Registries.STRUCTURE_PIECE);
	}

	public StructurePieceTypeRegistryObject register(String name, Supplier<? extends StructurePieceType> sup)
	{
		return register(name, sup, StructurePieceTypeRegistryObject::new);
	}
}
