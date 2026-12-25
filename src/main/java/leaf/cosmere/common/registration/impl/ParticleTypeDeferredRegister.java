package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;

import java.util.function.Supplier;

public class ParticleTypeDeferredRegister extends WrappedDeferredRegister<ParticleType<?>>
{
	public ParticleTypeDeferredRegister(String modid)
	{
		super(modid, Registries.PARTICLE_TYPE);
	}

	public <PARTICLE extends ParticleType<?>> ParticleTypeRegistryObject<PARTICLE> register(String name,
			Supplier<? extends PARTICLE> sup)
	{
		return register(name, sup, ParticleTypeRegistryObject::new);
	}

	public ParticleTypeRegistryObject<SimpleParticleType> registerSimple(String name, boolean overrideLimiter)
	{
		return register(name, () -> new SimpleParticleType(overrideLimiter));
	}
}
