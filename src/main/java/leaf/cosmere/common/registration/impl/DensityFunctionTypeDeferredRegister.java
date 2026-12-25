package leaf.cosmere.common.registration.impl;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.function.Supplier;

public class DensityFunctionTypeDeferredRegister extends WrappedDeferredRegister<MapCodec<? extends DensityFunction>>
{
	public DensityFunctionTypeDeferredRegister(String modid)
	{
		super(modid, Registries.DENSITY_FUNCTION_TYPE);
	}

	public <FUNCTION extends DensityFunction> DensityFunctionTypeRegistryObject<FUNCTION> register(String name,
			Supplier<? extends MapCodec<FUNCTION>> sup)
	{
		return register(name, sup, DensityFunctionTypeRegistryObject::new);
	}
}
