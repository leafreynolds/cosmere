package leaf.cosmere.common.registration.impl;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;

import java.util.function.Supplier;

public class BiomeSourceDeferredRegister extends WrappedDeferredRegister<MapCodec<? extends BiomeSource>>
{
	public BiomeSourceDeferredRegister(String modid)
	{
		super(modid, Registries.BIOME_SOURCE);
	}

	public <SOURCE extends BiomeSource> BiomeSourceRegistryObject<SOURCE> register(String name,
			Supplier<? extends MapCodec<SOURCE>> sup)
	{
		return register(name, sup, BiomeSourceRegistryObject::new);
	}
}
