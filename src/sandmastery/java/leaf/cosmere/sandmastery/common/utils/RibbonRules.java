package leaf.cosmere.sandmastery.common.utils;

import leaf.cosmere.api.Taldain;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class RibbonRules
{
	private RibbonRules()
	{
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

	//where a power's ribbons anchor on the body, from the feet position and body yaw
	public static Vec3 socket(Vec3 feet, float bodyYaw, float height, Taldain.Mastery mastery)
	{
		final Vec3 forward = Vec3.directionFromRotation(0, bodyYaw);
		final Vec3 right = Vec3.directionFromRotation(0, bodyYaw + 90);
		return switch (mastery)
		{
			case LAUNCH -> feet.add(0, height * 0.7, 0).subtract(forward.scale(0.25));
			case STRIKE -> feet.add(0, height * 0.8, 0).add(right.scale(0.35));
			case PLATFORM -> feet.add(0, height * 0.8, 0).subtract(right.scale(0.35));
			case CUSHION -> feet.add(0, height * 0.5, 0);
			case ELEVATE -> feet.add(0, height * 0.25, 0);
		};
	}
}
