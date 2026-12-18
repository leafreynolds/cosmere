/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.investiture;

import leaf.cosmere.api.investiture.InvestitureUnits;

//metal storage goes up in size classes, not by how much metal there is
// https://wob.coppermind.net/events/2-jordancon-2016/#e105
//kept in code not config, creative tabs read capacity before any server config loads
public final class MetalStorage
{
	public static final int NUGGETS_PER_INGOT = 9;

	//smallest nugget count for each class, and what that class holds in BEU
	private static final int[] CLASS_MIN_NUGGETS = {1, 8, 27, 54, 81};
	private static final double[] CLASS_BEU = {4, 12, 36, 80, 150};

	private MetalStorage()
	{
	}

	public static long capacityForNuggets(int nuggets)
	{
		double beu = 0;
		for (int i = 0; i < CLASS_MIN_NUGGETS.length && nuggets >= CLASS_MIN_NUGGETS[i]; i++)
		{
			beu = CLASS_BEU[i];
		}
		return InvestitureUnits.fromBeu(beu);
	}
}
