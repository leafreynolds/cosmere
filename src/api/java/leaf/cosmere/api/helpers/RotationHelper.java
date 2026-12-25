/*
 * File updated ~ 12 - 12 - 2026 ~ Mune
 */

package leaf.cosmere.api.helpers;

import java.util.Optional;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import dev.munebase.gravity_api.RotationAnimation;
import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.QuaternionUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public class RotationHelper
{
	// Client only: the animation reaches into Minecraft.getInstance()
	public static Quaternionf bodyRotation(Entity entity, float partial)
	{
		Optional<RotationAnimation> animation = GravityChangerAPI.getGravityAnimation(entity);
		if (animation.isEmpty())
		{
			return new Quaternionf();
		}
		Direction gravity = GravityChangerAPI.getGravityDirection(entity);
		long timeMs = entity.level().getGameTime() * 50 + (long) (partial * 50);
		return QuaternionUtil.inversed(animation.get().getCurrentGravityRotation(gravity, timeMs));
	}

	public static Vec3 bodyPoint(Vec3 feet, Quaternionf body, double x, double y, double z)
	{
		Vector3f vector = new Vector3f((float) x, (float) y, (float) z);
		body.transform(vector);
		return feet.add(vector.x, vector.y, vector.z);
	}
}
