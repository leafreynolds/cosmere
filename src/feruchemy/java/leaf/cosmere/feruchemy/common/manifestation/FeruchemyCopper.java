/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.common.manifestation;

import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.math.XPHelper;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.investiture.FeruchemyCharge;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public class FeruchemyCopper extends FeruchemyManifestation
{
	public FeruchemyCopper(Metals.MetalType metalType)
	{
		super(metalType);
	}

	@Override
	public int modeMin(ISpiritweb data)
	{
		return -1;
	}

	@Override
	public int modeMax(ISpiritweb data)
	{
		return 1;
	}

	@Override
	public boolean tick(ISpiritweb data)
	{
		//don't check every tick.
		LivingEntity livingEntity = data.getLiving();

		if (!(livingEntity instanceof Player playerEntity) || !isActiveTick(data))
		{
			return false;
		}

		int mode = getMode(data);

		//can't store or tap any more
		if (mode == 0)
		{
			//remove active effects.
			//let the current effect run out.
			return false;
		}

		performXPAdjustment(data, playerEntity);

		//copper doesn't trigger sculk
		return false;
	}


	//copper counts in experience points
	public static final int XP_PER_BEU = 39;

	private void performXPAdjustment(ISpiritweb data, Player playerEntity)
	{
		float experiencePoints;// = playerEntity.isCreative() ? 10 : mode;

		final boolean storing = isStoring(data);
		final boolean tapping = isTapping(data);

		if (storing) // active storage
		{
			//store xp progress, if any.
			experiencePoints = playerEntity.experienceProgress * playerEntity.getXpNeededForNextLevel();

			if (experiencePoints < 1)
			{
				//else store a level's worth of xp points.
				experiencePoints = XPHelper.getXpNeededForNextLevel(playerEntity.experienceLevel - 1);
			}
		}
		else if (tapping) // tapping storage
		{
			experiencePoints = XPHelper.getXpNeededForNextLevel(playerEntity.experienceLevel);
		}
		else
		{
			return;
		}


		//mode < 0 means we are tapping eg. removing from metalmind
		//mode > 0 means we are storing eg. adding to the metalmind


		//successfully added xp to metalmind
		final int xp = Mth.floor(experiencePoints);


		if ((storing && xp <= playerEntity.totalExperience) || tapping)
		{
			final long units = InvestitureUnits.fromBeu((double) xp / XP_PER_BEU);
			if (FeruchemyCharge.adjust(playerEntity, metalType, storing ? units : -units, true))
			{
				//adjust player xp
				XPHelper.giveExperiencePoints(playerEntity, storing ? -xp : xp);
			}
		}
	}
}
