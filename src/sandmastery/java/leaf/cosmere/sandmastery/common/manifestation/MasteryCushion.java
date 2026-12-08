/*
 * File updated ~ 10 - 8 - 2024 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.manifestation;

import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MasteryCushion extends SandmasteryManifestation
{
	public MasteryCushion(Taldain.Mastery mastery)
	{
		super(mastery);
	}

	private static final double LANDING_SPEED = 0.15;

	public static int reach(int ribbons)
	{
		return 2 + ribbons * 2;
	}

	public static double cushionBrake(double vy, double height, double landingSpeed)
	{
		if (vy >= -landingSpeed || height <= 0)
		{
			return vy;
		}
		final double deceleration = (vy * vy - landingSpeed * landingSpeed) / (2 * height);
		final double nextSpeed = Math.min(-landingSpeed, vy + deceleration);
		return Math.min(0, nextSpeed / 0.98 + 0.08);
	}

	@Override
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		LivingEntity living = data.getLiving();
		if (living.onGround())
		{
			return false;
		}
		int distFromGround = MiscHelper.distanceFromGround(living);
		int reach = reach(submodule.getAllocated(mastery));
		//once a catch starts the ribbon stays up until landing, braking only drops the speed below the start threshold
		if (submodule.isInUse(mastery))
		{
			return distFromGround >= 0 && distFromGround <= reach;
		}
		return living.getDeltaMovement().y < -0.1 && distFromGround > 1 && distFromGround <= reach;
	}

	@Override
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		if (!submodule.isInUse(mastery))
		{
			return;
		}
		LivingEntity living = data.getLiving();
		Vec3 movement = living.getDeltaMovement();
		double braked = cushionBrake(movement.y, heightAboveGround(living), LANDING_SPEED);
		if (braked > movement.y)
		{
			//pays for the speed the ribbon takes away, holding the master up against gravity included. Out of sand, the fall goes on
			if (!submodule.spend(data, 2 * (braked - movement.y)))
			{
				return;
			}
			living.setDeltaMovement(movement.x, braked, movement.z);
			living.hurtMarked = true;
		}
		living.resetFallDistance();
		submodule.touch(mastery, now);
	}

	//from the feet to the top of whatever is below, slabs and sand layers included
	private static double heightAboveGround(LivingEntity living)
	{
		BlockPos ground = MiscHelper.blockPosAtGround(living);
		VoxelShape shape = living.level().getBlockState(ground).getCollisionShape(living.level(), ground);
		return living.getY() - (ground.getY() + (shape.isEmpty() ? 1 : shape.max(Direction.Axis.Y)));
	}
}
