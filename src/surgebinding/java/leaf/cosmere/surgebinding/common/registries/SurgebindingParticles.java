package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.common.registration.impl.ParticleTypeDeferredRegister;
import leaf.cosmere.common.registration.impl.ParticleTypeRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.core.particles.SimpleParticleType;

public class SurgebindingParticles
{
	public static final ParticleTypeDeferredRegister PARTICLE_TYPES = new ParticleTypeDeferredRegister(Surgebinding.MODID);

	public static final ParticleTypeRegistryObject<SimpleParticleType> STORM_DEBRIS =
			PARTICLE_TYPES.registerSimple("storm_debris", false);
	public static final ParticleTypeRegistryObject<SimpleParticleType> STORM_CHUNK =
			PARTICLE_TYPES.registerSimple("storm_chunk", true);
}
