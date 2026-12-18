package leaf.cosmere.sandmastery.common.utils;

import leaf.cosmere.api.Taldain;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class RibbonRules
{
	private RibbonRules()
	{
	}

	//building: blocks the ribbons carry from the offhand, one a second per ribbon, spread evenly over the ticks
	public static int carriedBlocksThisTick(int ribbons, long tick)
	{
		return (int) (ribbons * tick / 20 - ribbons * (tick - 1) / 20);
	}

	//booster: spare reserve ribbons split evenly between the powers in use, the leftover going to the one used last
	public static int boostShare(int pool, int powersInUse, boolean usedMostRecently)
	{
		if (pool <= 0 || powersInUse <= 0)
		{
			return 0;
		}
		return pool / powersInUse + (usedMostRecently ? pool % powersInUse : 0);
	}

	//each ribbon helps less than the last, and a fast enough projectile gets past the master's reflexes
	public static double deflectChance(int fieldRibbons, double projectileSpeed, double maxDeflectSpeed)
	{
		return (1 - Math.pow(0.8, fieldRibbons)) * Mth.clamp(1 - projectileSpeed / maxDeflectSpeed, 0, 1);
	}

	//small hits are mostly soaked, a hard hit forces its way through the sand
	public static float meleeAbsorbed(float damage, int fieldRibbons, double maxAbsorb)
	{
		double cap = maxAbsorb * (1 - Math.pow(0.75, fieldRibbons));
		if (cap <= 0 || damage <= 0)
		{
			return 0;
		}
		return (float) (damage * cap / (cap + damage));
	}

	//head-on clashes fizzle both ribbons, unless one master is far more practiced
	public static double onlyWeakerFizzlesChance(int xpA, int xpB, int xpScale)
	{
		return Mth.clamp(Math.abs(xpA - xpB) / (double) xpScale, 0, 0.9);
	}

	//stair footholds: a full block with one ribbon, half a block more per extra ribbon, up to two blocks
	public static float stairStepHeight(int ribbons)
	{
		return ribbons <= 0 ? 0 : Math.min(2.0F, 1.0F + 0.5F * (ribbons - 1));
	}

	//where a power's ribbons anchor on the body, as an offset from the feet in the body's own frame (+Y up the body, yaw as the body faces).
	//Callers turn it by the master's gravity before adding it to the feet
	public static Vec3 socket(float bodyYaw, float height, Taldain.Mastery mastery)
	{
		final Vec3 feet = Vec3.ZERO;
		final Vec3 forward = Vec3.directionFromRotation(0, bodyYaw);
		final Vec3 right = Vec3.directionFromRotation(0, bodyYaw + 90);
		return switch (mastery)
		{
			case LAUNCH -> feet.add(0, height * 0.7, 0).subtract(forward.scale(0.25));
			case STRIKE -> feet.add(0, height * 0.8, 0).add(right.scale(0.35));
			case PLATFORM -> feet.add(0, height * 0.8, 0).subtract(right.scale(0.35));
			case CUSHION -> feet.add(0, height * 0.5, 0);
			case ELEVATE, STAIR -> feet.add(0, height * 0.25, 0);
			case WALL, DECOY -> feet.add(0, height * 0.5, 0);
			case SHIELD -> feet.add(0, height * 0.7, 0).add(forward.scale(0.3));
			case BUILDING -> feet.add(0, height * 0.8, 0).add(right.scale(0.35));
		};
	}
}
