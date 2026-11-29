/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.investiture;

import leaf.cosmere.api.investiture.*;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;

//taldain's investiture lives on the sand, so charged sand is what a sandmaster pays with
public final class SandCharge
{
	public static final InvestitureKey KEY = InvestitureKey.of(ShardSet.of(Shard.AUTONOMY), Planet.TALDAIN);

	public static final long UNITS_PER_LAYER = InvestitureUnits.fromBeu(0.05);

	//charged sand turns black two days after it was charged
	public static final long LEAK_TICKS = 2 * 24000L;

	private SandCharge()
	{
	}

	public static boolean isSandCharge(InvestitureKey key)
	{
		return KEY.equals(key);
	}

	//practice xp and trial budgets count sand in tenths of a layer
	public static int toLayerTenths(long units)
	{
		return (int) Math.min(Integer.MAX_VALUE, units * SandmasteryConstants.CHARGE_PER_SAND_LAYER / UNITS_PER_LAYER);
	}
}
