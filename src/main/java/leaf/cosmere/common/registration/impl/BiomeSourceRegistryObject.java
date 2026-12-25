package leaf.cosmere.common.registration.impl;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.common.registration.WrappedRegistryObject;
import net.minecraft.world.level.biome.BiomeSource;
import net.neoforged.neoforge.registries.DeferredHolder;

public class BiomeSourceRegistryObject<SOURCE extends BiomeSource> extends WrappedRegistryObject<MapCodec<SOURCE>>
{
	public BiomeSourceRegistryObject(DeferredHolder<MapCodec<? extends BiomeSource>, MapCodec<SOURCE>> registryObject)
	{
		super(registryObject);
	}
}
