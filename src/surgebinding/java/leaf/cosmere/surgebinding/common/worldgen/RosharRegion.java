/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen;

import java.util.Locale;

//one per regions.png colour, vanilla erosion before noise
public enum RosharRegion
{
	OCEAN(0x142878, Water.OCEAN, 0.4f, false),
	RESHI_SEA(0x286EC8, Water.SEA, 0.4f, false),
	PURELAKE(0x50C8E6, Water.LAKE, 0.72f, false),
	//mountains run down to its coast
	SHINOVAR(0x3CAA3C, Water.NONE, 0.2f, true),
	MISTED_MOUNTAINS(0x828282, Water.NONE, -0.95f, true),
	IRI(0x96C85A, Water.NONE, -0.08f, false),
	BABATHARNAM(0x3C9664, Water.NONE, 0.24f, false),
	RESHI_ISLES(0x00783C, Water.NONE, 0.0f, false),
	MAKABAK(0xDC8C3C, Water.NONE, 0.36f, false),
	URITHIRU(0xF0F0FA, Water.NONE, -1.0f, true),
	JAH_KEVED(0x6EAA50, Water.NONE, 0.08f, false),
	HERDAZ(0x82B46E, Water.NONE, 0.0f, false),
	HORNEATER_PEAKS(0x64646E, Water.NONE, -0.95f, true),
	ALETHKAR(0xAAA05A, Water.NONE, 0.28f, false),
	UNCLAIMED_HILLS(0x8C7850, Water.NONE, -0.24f, false),
	SHATTERED_PLAINS(0xBE6E5A, Water.NONE, 0.48f, false),
	FROSTLANDS(0xC8DCDC, Water.NONE, 0.32f, false),
	THAYLENAH(0x5A8C8C, Water.NONE, -0.45f, true),
	AIMIA(0x785A82, Water.NONE, 0.16f, false),
	WARCAMP_FOREST(0x5A6E3C, Water.NONE, -0.1f, false),
	MAKABAK_PEAKS(0xA08C78, Water.NONE, -0.9f, true),
	//not a makabaki desert
	YULAY(0xB4BE6E, Water.NONE, 0.2f, false),
	TU_BAYLA(0x8CA05A, Water.NONE, 0.1f, false),
	SEA_OF_SPEARS(0x3C8CB4, Water.SHALLOWS, 0.4f, false),
	SUNMAKER_MOUNTAINS(0x7A6E5A, Water.NONE, -0.95f, true),
	//city state land, not veden
	KHARBRANTH(0x96B4A0, Water.NONE, -0.15f, false);

	public enum Water
	{
		NONE,
		OCEAN,
		SEA,
		LAKE,
		//shadesmar raises it as land
		SHALLOWS
	}

	private final int rgb;
	private final Water water;
	private final float erosion;
	private final boolean mountain;

	private RosharRegion(int rgb, Water water, float erosion, boolean mountain)
	{
		this.rgb = rgb;
		this.water = water;
		this.erosion = erosion;
		this.mountain = mountain;
	}

	public boolean mountain()
	{
		return mountain;
	}

	public int rgb()
	{
		return rgb;
	}

	public Water water()
	{
		return water;
	}

	public boolean isWater()
	{
		return water != Water.NONE;
	}

	public float erosion()
	{
		return erosion;
	}

	public String getName()
	{
		return name().toLowerCase(Locale.ROOT);
	}

	//tolerates antialiased pixels
	public static RosharRegion nearest(int rgb)
	{
		RosharRegion best = OCEAN;
		int bestDist = Integer.MAX_VALUE;
		for (RosharRegion region : values())
		{
			int dr = ((rgb >> 16) & 0xFF) - ((region.rgb >> 16) & 0xFF);
			int dg = ((rgb >> 8) & 0xFF) - ((region.rgb >> 8) & 0xFF);
			int db = (rgb & 0xFF) - (region.rgb & 0xFF);
			int dist = dr * dr + dg * dg + db * db;
			if (dist < bestDist)
			{
				bestDist = dist;
				best = region;
			}
		}
		return best;
	}
}
