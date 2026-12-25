/*
 * File updated ~ 10 - 8 - 2024 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.manifestation;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.math.VectorHelper;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class MasteryLaunch extends SandmasteryManifestation
{
	public static final int ACTION_TICKS = 10;

	public MasteryLaunch(Taldain.Mastery mastery)
	{
		super(mastery);
	}

	@Override
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		return now - submodule.getActionTick(mastery) < ACTION_TICKS
				|| (submodule.isHotkeyDown(SandmasteryConstants.LAUNCH_HOTKEY_FLAG) && submodule.launchReady());
	}

	@Override
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		if (!submodule.isHotkeyDown(SandmasteryConstants.LAUNCH_HOTKEY_FLAG) || !submodule.launchReady())
		{
			return;
		}
		LivingEntity living = data.getLiving();
		//each ribbon gives one launch before touching the ground again
		boolean airborne = MiscHelper.distanceFromGround(living) > 2;
		if (airborne && submodule.getLaunches() >= n)
		{
			return;
		}
		float force = 2f * (float) Math.sqrt(n); // todo: tune
		if (!submodule.spend(data, force))
		{
			return;
		}
		submodule.setLaunchCooldown(ACTION_TICKS);
		if (airborne)
		{
			submodule.addLaunch();
		}
		else
		{
			submodule.resetLaunches();
		}

		Vec3 look = living.getLookAngle();
		//the look is in world space and so is the launch; velocity is stored relative to the master's gravity, so go through world velocity
		GravityChangerAPI.setWorldVelocity(living, VectorHelper.ClampMagnitude(GravityChangerAPI.getWorldVelocity(living).add(look.scale(force)), 10));
		living.hurtMarked = true; // Allow the game to move the player
		submodule.markAction(mastery, now, living.position().subtract(look.scale(3)));
	}
}
