/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

//BEU is the standard unit now, but I don't wanna lose small amounts to floats rounding
//so behind the scenes, 10,000 investiture units are equal to one BEU
public final class InvestitureUnits
{
	public static final long PER_BEU = 10_000L;

	private InvestitureUnits()
	{
	}

	public static long fromBeu(double beu)
	{
		return Math.round(beu * PER_BEU);
	}

	public static double toBeu(long units)
	{
		return (double) units / PER_BEU;
	}

	//for tooltips, whole BEU only, rounded down so a full store reads full and nothing else does
	//a sliver under one BEU still shows as something
	public static String format(long units)
	{
		if (units > 0 && units < PER_BEU)
		{
			return "<1";
		}
		return Long.toString(units / PER_BEU);
	}
}
