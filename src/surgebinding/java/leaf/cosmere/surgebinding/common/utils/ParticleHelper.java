package leaf.cosmere.surgebinding.common.utils;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Random;

public class ParticleHelper
{
	public static void spawnLeakEffect(ServerLevel level, int num, LivingEntity entity)
	{
		ParticleOptions particleOptions = ParticleTypes.EFFECT;
		Direction gravity = GravityChangerAPI.getGravityDirection(entity);
		Random rand = new Random();
		for (int i = 0; i < num; i++)
		{
			Vec3 at = entity.position().add(RotationUtil.vecPlayerToWorld(rand.nextDouble(-0.5, 0.5), 1.5D, rand.nextDouble(-0.5, 0.5), gravity));
			level.sendParticles(particleOptions, at.x, at.y, at.z, 0, 0.5, 0, 0, 0);
		}
	}

	public static void spawnBurstEffect(ServerLevel level, LivingEntity entity)
	{
		ParticleOptions particleOptions = new DustParticleOptions(new Vector3f(149F / 255F,
				242F / 255F,
				252F / 255F),
				1.0F);
		Direction gravity = GravityChangerAPI.getGravityDirection(entity);
		for (int i = 0; i < 72; i++)
		{
			double rad = Math.toRadians(i * 5);
			Vec3 at = entity.position().add(RotationUtil.vecPlayerToWorld(2D * Math.cos(rad), 0, 2D * Math.sin(rad), gravity));
			Vec3 speed = RotationUtil.vecPlayerToWorld(Math.cos(rad) * 0.75D, 0.2D, Math.sin(rad) * 0.75D, gravity);
			level.sendParticles(particleOptions, at.x, at.y, at.z, 0, speed.x, speed.y, speed.z, 1D);
		}
	}

}

