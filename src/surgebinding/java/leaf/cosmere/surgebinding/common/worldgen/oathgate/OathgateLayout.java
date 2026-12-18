/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Locale;
import java.util.Set;

//gate placement shared across chunks
public record OathgateLayout(OathgateKind kind, String site, int x, int z, int ground, float angle,
                             int bridge, int bridgeY, int templateHalf, int templateHeight, int footprint)
{
	public static final int CITY_RADIUS = OathgatePlatform.RADIUS;
	public static final int CITY_HEIGHT = OathgatePlatform.CITY_HEIGHT;
	public static final int URITHIRU_RADIUS = OathgatePlatform.RADIUS;
	public static final int URITHIRU_HEIGHT = OathgatePlatform.URITHIRU_HEIGHT;
	//template decks reach 11.4
	public static final int SHADESMAR_CITY_RADIUS = 11;
	public static final int SHADESMAR_URITHIRU_RADIUS = 11;
	public static final int SHADESMAR_CITY_LIFT = 2;
	//urithiru stands high
	public static final int SHADESMAR_URITHIRU_LIFT = 20;
	//pieces past 8 chunks from their start never place
	public static final int BRIDGE_SEAM = 108;
	public static final int BRIDGE_TAIL_AT = 168;
	//akinah's gate is buried
	private static final Set<String> NO_RAMP = Set.of("akinah");

	public enum Part
	{
		PLATFORM,
		APPROACH,
		//nohadon's stairways
		TOWER,
		BRIDGE_TAIL,
		//far half of a long urithiru walkway
		LINK_TAIL,
		PILLAR_TAIL
	}

	public OathgateLayout withTemplate(int half, int height, int base)
	{
		return new OathgateLayout(kind, site, x, z, ground, angle, bridge, bridgeY, half, height, base);
	}

	public OathgateLayout withAngle(float a)
	{
		return new OathgateLayout(kind, site, x, z, ground, a, bridge, bridgeY, templateHalf, templateHeight,
				footprint);
	}

	public int radius()
	{
		return switch (kind)
		{
			case CITY -> CITY_RADIUS;
			case URITHIRU -> URITHIRU_RADIUS;
			case SHADESMAR_CITY -> SHADESMAR_CITY_RADIUS;
			case SHADESMAR_URITHIRU -> SHADESMAR_URITHIRU_RADIUS;
		};
	}

	//roshar only
	public int height()
	{
		return OathgatePlatform.height(kind);
	}

	public int top()
	{
		return kind.cognitive() ? ground : ground + height();
	}

	public boolean hasApproach()
	{
		return switch (kind)
		{
			case CITY -> !NO_RAMP.contains(site);
			case URITHIRU, SHADESMAR_URITHIRU -> true;
			case SHADESMAR_CITY -> bridge > 0;
		};
	}

	public boolean hasBridgeTail()
	{
		return kind == OathgateKind.SHADESMAR_CITY && bridge > BRIDGE_SEAM;
	}

	public double dirX()
	{
		return Math.cos(angle);
	}

	public double dirZ()
	{
		return Math.sin(angle);
	}

	public BoundingBox box(Part part)
	{
		return switch (part)
		{
			case PLATFORM -> platformBox();
			case APPROACH -> approachBox();
			case TOWER -> NohadonsStairways.box(this);
			case BRIDGE_TAIL -> segmentBox(BRIDGE_SEAM - 4, bridge + 6, 4, ground - 96, ground + 12);
			case LINK_TAIL, PILLAR_TAIL -> approachBox();
		};
	}

	private BoundingBox platformBox()
	{
		if (!kind.cognitive())
		{
			int e = Math.max(OathgatePlatform.boxReach(this), templateHalf + 1);
			return new BoundingBox(x - e, ground - 96, z - e, x + e,
					top() + OathgatePlatform.above(this, templateHeight), z + e);
		}
		int base = OathgateTemplates.baseY(this);
		int e = templateHalf + 1;
		return new BoundingBox(x - e, base - 96, z - e, x + e, base + templateHeight, z + e);
	}

	private BoundingBox approachBox()
	{
		int r = radius();
		return switch (kind)
		{
			case CITY, URITHIRU -> segmentBox(r - 3, r + 2 * height() + 4, rampHalf() + 3, ground - 24, top() + 6);
			case SHADESMAR_CITY -> segmentBox(r - 2, bridge > BRIDGE_SEAM ? BRIDGE_SEAM + 4 : bridge + 6, 4,
					ground - 96, ground + 12);
			case SHADESMAR_URITHIRU ->
			{
				int e = 6;
				BoundingBox box = new BoundingBox(x - e, ground - 96, z - e, x + e, ground + 16, z + e);
				if (hasLink())
				{
					OathgateSites.Site next = nextUrithiru();
					box.encapsulate(new BoundingBox(next.x() - e, ground - 96, next.z() - e,
							next.x() + e, ground + 16, next.z() + e));
				}
				if (leadsToPillar())
				{
					var tower = OathgateSites.tower();
					box.encapsulate(new BoundingBox(tower.getX() - e, ground - 96, tower.getZ() - e,
							tower.getX() + e, ground + 16, tower.getZ() + e));
				}
				yield box;
			}
		};
	}

	public int rampHalf()
	{
		return OathgatePlatform.RAMP_HALF;
	}

	private BoundingBox segmentBox(int t0, int t1, int half, int y0, int y1)
	{
		double dx = dirX();
		double dz = dirZ();
		double px = -dz;
		double pz = dx;
		int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
		for (int t : new int[]{t0, t1})
		{
			for (int s : new int[]{-half, half})
			{
				int cx = x + (int) Math.floor(dx * t + px * s);
				int cz = z + (int) Math.floor(dz * t + pz * s);
				minX = Math.min(minX, cx - 1);
				maxX = Math.max(maxX, cx + 1);
				minZ = Math.min(minZ, cz - 1);
				maxZ = Math.max(maxZ, cz + 1);
			}
		}
		return new BoundingBox(minX, y0, minZ, maxX, y1, maxZ);
	}

	public BoundingBox beardBox(Part part)
	{
		int r = radius();
		if (part == Part.TOWER || part == Part.BRIDGE_TAIL || part == Part.LINK_TAIL || part == Part.PILLAR_TAIL)
		{
			return box(part);
		}
		if (part == Part.PLATFORM)
		{
			int e = Math.max(r + 1, footprint);
			return new BoundingBox(x - e, ground, z - e, x + e, top(), z + e);
		}
		BoundingBox ramp = segmentBox(r, r + 2 * height(), rampHalf() + 1, ground, top());
		return new BoundingBox(ramp.minX(), ground, ramp.minZ(), ramp.maxX(), top(), ramp.maxZ());
	}

	public int urithiruIndex()
	{
		var sites = OathgateSites.urithiru();
		for (int i = 0; i < sites.size(); i++)
		{
			if (sites.get(i).name().equals(site))
			{
				return i;
			}
		}
		return -1;
	}

	public OathgateSites.Site nextUrithiru()
	{
		var sites = OathgateSites.urithiru();
		return sites.get((urithiruIndex() + 1) % sites.size());
	}

	public OathgateLayout nextUrithiruLayout()
	{
		OathgateSites.Site next = nextUrithiru();
		return new OathgateLayout(kind, next.name(), next.x(), next.z(), ground, OathgateSites.outward(next),
				0, 0, 0, 0, 0);
	}

	//the u stays open at the tower
	public boolean hasLink()
	{
		return kind == OathgateKind.SHADESMAR_URITHIRU && urithiruIndex() < OathgateSites.urithiru().size() - 1;
	}

	//both open ends walk to the pillar
	public boolean leadsToPillar()
	{
		int i = urithiruIndex();
		return kind == OathgateKind.SHADESMAR_URITHIRU && (i == 0 || i == OathgateSites.urithiru().size() - 1);
	}

	public double linkEnd()
	{
		OathgateSites.Site next = nextUrithiru();
		return Math.hypot(next.x() - x, next.z() - z) - radius() - 0.5;
	}

	public double pillarEnd()
	{
		BlockPos tower = OathgateSites.tower();
		return Math.hypot(tower.getX() - x, tower.getZ() - z) - OathgateSites.TOWER_CLEARANCE;
	}

	public boolean hasLinkTail()
	{
		return hasLink() && linkEnd() > BRIDGE_SEAM;
	}

	public boolean hasPillarTail()
	{
		return leadsToPillar() && pillarEnd() > BRIDGE_SEAM;
	}

	public void save(CompoundTag tag)
	{
		tag.putString("kind", kind.getSerializedName());
		tag.putString("site", site);
		tag.putInt("x", x);
		tag.putInt("z", z);
		tag.putInt("ground", ground);
		tag.putFloat("angle", angle);
		tag.putInt("bridge", bridge);
		tag.putInt("bridge_y", bridgeY);
		tag.putInt("template_half", templateHalf);
		tag.putInt("template_height", templateHeight);
		tag.putInt("footprint", footprint);
	}

	public static OathgateLayout load(CompoundTag tag)
	{
		return new OathgateLayout(OathgateKind.valueOf(tag.getString("kind").toUpperCase(Locale.ROOT)),
				tag.getString("site"), tag.getInt("x"), tag.getInt("z"), tag.getInt("ground"),
				tag.getFloat("angle"), tag.getInt("bridge"), tag.getInt("bridge_y"),
				tag.getInt("template_half"), tag.getInt("template_height"), tag.getInt("footprint"));
	}
}
