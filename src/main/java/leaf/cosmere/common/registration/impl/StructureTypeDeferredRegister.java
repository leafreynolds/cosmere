package leaf.cosmere.common.registration.impl;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.function.Supplier;

public class StructureTypeDeferredRegister extends WrappedDeferredRegister<StructureType<?>>
{
	public StructureTypeDeferredRegister(String modid)
	{
		super(modid, Registries.STRUCTURE_TYPE);
	}

	public <STRUCTURE extends Structure> StructureTypeRegistryObject<STRUCTURE> register(String name,
			Supplier<? extends StructureType<STRUCTURE>> sup)
	{
		return register(name, sup, StructureTypeRegistryObject::new);
	}

	public <STRUCTURE extends Structure> StructureTypeRegistryObject<STRUCTURE> registerCodec(String name,
			Supplier<MapCodec<STRUCTURE>> codec)
	{
		return register(name, () -> () -> codec.get());
	}
}
