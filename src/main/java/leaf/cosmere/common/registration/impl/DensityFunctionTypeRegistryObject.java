package leaf.cosmere.common.registration.impl;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.common.registration.WrappedRegistryObject;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.neoforge.registries.DeferredHolder;

public class DensityFunctionTypeRegistryObject<FUNCTION extends DensityFunction> extends WrappedRegistryObject<MapCodec<FUNCTION>>
{
	public DensityFunctionTypeRegistryObject(DeferredHolder<MapCodec<? extends DensityFunction>, MapCodec<FUNCTION>> registryObject)
	{
		super(registryObject);
	}
}
