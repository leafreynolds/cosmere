package leaf.cosmere.api.helpers;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

public final class LashPose
{
	public static final String SELF_LASH_SOURCE = "cosmere:self_lashing";

	private static final float BLEND_PER_TICK = 0.2F;
	private static final float MAX_ROLL = (float) Math.toRadians(45);
	private static final double MIN_SPEED = 0.08;

	//per player: how far into the pose, and which way they're flying (world space), each [last tick, this tick]
	private static final class State
	{
		float lastAmount;
		float amount;
		Vec3 lastHeading;
		Vec3 heading;
	}

	private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();

	private LashPose()
	{
	}

	public static boolean hasSelfLashing(LivingEntity entity)
	{
		return GravityChangerAPI.getGravityList(entity).stream().anyMatch(gravity -> SELF_LASH_SOURCE.equals(gravity.source()));
	}

	private static boolean wantsPose(LivingEntity entity)
	{
		return !entity.onGround() && !entity.isFallFlying() && !entity.isPassenger() && !entity.isSleeping()
				&& !entity.isVisuallySwimming() && !entity.isSpectator() && hasSelfLashing(entity);
	}

	//this tick's movement, from positions rather than velocity, which other players' entities don't carry reliably
	private static Vec3 moved(LivingEntity entity)
	{
		return new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
	}

	public static void tick(LivingEntity entity)
	{
		Vec3 moved = moved(entity);
		boolean moving = moved.lengthSqr() > MIN_SPEED * MIN_SPEED;
		boolean wanted = moving && wantsPose(entity);
		State state = STATES.get(entity);
		if (state == null)
		{
			if (!wanted)
			{
				return;
			}
			state = new State();
			STATES.put(entity, state);
		}
		state.lastAmount = state.amount;
		state.amount = Mth.clamp(state.amount + (wanted ? BLEND_PER_TICK : -BLEND_PER_TICK), 0, 1);
		//keep the last heading while slowing, so easing out doesn't swing the body round
		Vec3 heading = moving ? moved.normalize() : state.heading;
		state.lastHeading = state.heading == null ? heading : state.heading;
		state.heading = heading;
		if (state.lastAmount == 0 && state.amount == 0)
		{
			STATES.remove(entity);
		}
	}

	public static float amount(LivingEntity entity, float partial)
	{
		State state = STATES.get(entity);
		return state == null ? 0 : Mth.lerp(partial, state.lastAmount, state.amount);
	}

	/**
	 * The pose in the renderer's frame once the body yaw is applied (+Y up the body, -Z forward), turning about the
	 * feet. Null when not posed. {@link #pivotHeight} is where to turn it about instead, so the model keeps to its box.
	 */
	public static Quaternionf modelRotation(LivingEntity entity, float partial, float bodyYaw)
	{
		State state = STATES.get(entity);
		float amount = amount(entity, partial);
		if (state == null || state.heading == null || amount <= 0)
		{
			return null;
		}
		Vec3 heading = state.lastHeading.lerp(state.heading, partial);
		if (heading.lengthSqr() < 1.0E-6)
		{
			//turned right round within a tick
			heading = state.heading;
		}

		//the heading in the body-yaw frame: into the gravity frame, then undo the body's yaw
		Vec3 local = RotationUtil.viewWorldToPlayer(heading.normalize(), entity);
		Vector3f inBody = new Quaternionf().rotationY((float) Math.toRadians(180 - bodyYaw)).conjugate()
				.transform(new Vector3f((float) local.x, (float) local.y, (float) local.z));

		//face along the travel, then tip over so the head leads, like an elytra glide aimed at the heading.
		//straight up or down has no facing of its own, so the body keeps the one it has
		float facing = inBody.x * inBody.x + inBody.z * inBody.z < 1.0E-6F ? 0 : (float) Math.atan2(inBody.x, -inBody.z);
		float tip = (float) Math.asin(Mth.clamp(-inBody.y, -1, 1));
		Quaternionf full = new Quaternionf()
				.rotationY(-facing)
				.rotateX((float) Math.toRadians(-90) - tip)
				.rotateY(roll(entity, entity.getViewYRot(partial), entity.getViewXRot(partial)));
		return new Quaternionf().slerp(full, amount);
	}

	//the vanilla elytra lean, from how the look differs from the travel, kept to a lean rather than a spin
	private static float roll(LivingEntity entity, float headYaw, float pitch)
	{
		Vec3 velocity = RotationUtil.viewWorldToPlayer(moved(entity), entity);
		Vec3 look = Vec3.directionFromRotation(pitch, headYaw);
		double velocitySq = velocity.x * velocity.x + velocity.z * velocity.z;
		double lookSq = look.x * look.x + look.z * look.z;
		if (velocitySq < 1.0E-4 || lookSq < 1.0E-4)
		{
			return 0;
		}
		double cos = Mth.clamp((velocity.x * look.x + velocity.z * look.z) / Math.sqrt(velocitySq * lookSq), -1, 1);
		double cross = velocity.x * look.z - velocity.z * look.x;
		return Mth.clamp((float) (Math.signum(cross) * Math.acos(cos)), -MAX_ROLL, MAX_ROLL);
	}

	//in model units, so divide out the entity's scale the renderer has already applied
	public static float pivotHeight(LivingEntity entity)
	{
		return entity.getBbHeight() / entity.getScale() / 2;
	}

	/**
	 * A point on the body, as an offset from the feet in the entity's gravity frame, moved to where the posed model has it.
	 * Our own body in first person is left alone: the camera stays at the real eyes, so effects stay put around it.
	 */
	public static Vec3 posed(LivingEntity entity, float partial, Vec3 offset)
	{
		Minecraft minecraft = Minecraft.getInstance();
		if (entity == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson())
		{
			return offset;
		}
		float bodyYaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
		Quaternionf pose = modelRotation(entity, partial, bodyYaw);
		if (pose == null)
		{
			return offset;
		}
		//the model rotation lives in the body-yaw frame, so carry it into the gravity frame
		Quaternionf yaw = new Quaternionf().rotationY((float) Math.toRadians(180 - bodyYaw));
		Quaternionf inGravityFrame = new Quaternionf(yaw).mul(pose).mul(yaw.conjugate());
		float pivot = entity.getBbHeight() / 2;
		Vector3f point = new Vector3f((float) offset.x, (float) offset.y - pivot, (float) offset.z);
		inGravityFrame.transform(point);
		return new Vec3(point.x, point.y + pivot, point.z);
	}
}
