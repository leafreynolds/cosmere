/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.gems;

import java.util.Locale;

//the gem inside a sphere marble, counted in chips,
//a broam's gem fills most of the marble
public enum Sphere
{
	CHIP(1),
	MARK(5),
	BROAM(20);

	private final int volume;

	Sphere(int volume)
	{
		this.volume = volume;
	}

	public int volume()
	{
		return volume;
	}

	public String getName()
	{
		return name().toLowerCase(Locale.ROOT);
	}
}
