package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedRegistryObject;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ParticleTypeRegistryObject<PARTICLE extends ParticleType<?>> extends WrappedRegistryObject<PARTICLE>
{
	public ParticleTypeRegistryObject(DeferredHolder<ParticleType<?>, PARTICLE> registryObject)
	{
		super(registryObject);
	}
}
