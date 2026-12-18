/*
 * File updated ~ 10 - 8 - 2024 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.manifestation;

import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class MasteryElevate extends SandmasteryManifestation
{
	public MasteryElevate(Taldain.Mastery mastery)
	{
		super(mastery);
	}

	@Override
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		return submodule.isHotkeyDown(SandmasteryConstants.ELEVATE_HOTKEY_FLAG);
	}

	@Override
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		if (!submodule.isInUse(mastery))
		{
			return;
		}
		LivingEntity living = data.getLiving();
		int distFromGround = MiscHelper.distanceFromGround(living);
		int maxLift = n * 4;
		//the ribbons push off the ground, so it has to be within their reach
		if (distFromGround < 0 || distFromGround > maxLift)
		{
			return;
		}
		if (!submodule.spend(data, 0.025 * Math.max(1, distFromGround)))
		{
			return;
		}

		double speed = (maxLift - distFromGround) > 3 ? n * 0.025 + 0.15 : 0.15;
		Vec3 movement = living.getDeltaMovement();
		living.setDeltaMovement(movement.x, speed, movement.z);
		living.hurtMarked = true; // Allow the game to move the player
		living.resetFallDistance();
		submodule.touch(mastery, now);
	}
}
