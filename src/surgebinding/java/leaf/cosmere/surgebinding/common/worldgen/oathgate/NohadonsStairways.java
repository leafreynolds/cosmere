package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

//its own start, the ring's are too far off
public final class NohadonsStairways
{
	public static final String SITE = "nohadons_stairways";
	public static final int BASE_RADIUS = OathgateSites.TOWER_CLEARANCE + 3;
	public static final int TIERS = 10;
	private static final int TIER_STEP = 4;
	private static final int TIER_HEIGHT = 8;
	//matches the walkway ramp
	private static final int LANDING_RISE = 6;
	private static final int SPIRE = 12;

	private static final BlockState[] GLASS = {Blocks.WHITE_STAINED_GLASS.defaultBlockState(),
			Blocks.PINK_STAINED_GLASS.defaultBlockState(), Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState()};
	private static final BlockState GLOW = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
	private static final BlockState SMOOTH_QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
	private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
	private static final BlockState END_ROD = Blocks.END_ROD.defaultBlockState();

	private NohadonsStairways()
	{
	}

	public static boolean isTowerChunk(int chunkX, int chunkZ)
	{
		ChunkPos c = new ChunkPos(OathgateSites.tower());
		return c.x == chunkX && c.z == chunkZ;
	}

	public static OathgateLayout layout(int top)
	{
		BlockPos tower = OathgateSites.tower();
		return new OathgateLayout(OathgateKind.SHADESMAR_URITHIRU, SITE, tower.getX(), tower.getZ(), top, 0,
				0, 0, 0, 0, 0);
	}

	public static int landing(OathgateLayout g)
	{
		return g.top() + LANDING_RISE;
	}

	public static int radius(int tier)
	{
		return BASE_RADIUS - TIER_STEP * tier;
	}

	public static int tierTop(OathgateLayout g, int tier)
	{
		return landing(g) + TIER_HEIGHT * tier;
	}

	public static BoundingBox box(OathgateLayout g)
	{
		int r = BASE_RADIUS + 1;
		return new BoundingBox(g.x() - r, g.top() - 96, g.z() - r, g.x() + r,
				tierTop(g, TIERS - 1) + SPIRE + 2, g.z() + r);
	}

	public static void draw(OathgateLayout g, BlockCanvas c)
	{
		int r = BASE_RADIUS;
		//a door for each open end of the u
		var sites = OathgateSites.urithiru();
		OathgateSites.Site first = sites.get(0);
		OathgateSites.Site last = sites.get(sites.size() - 1);
		double door = Math.atan2(first.z() - g.z(), first.x() - g.x());
		double door2 = Math.atan2(last.z() - g.z(), last.x() - g.x());
		c.columns(g.x() - r, g.z() - r, g.x() + r, g.z() + r, (x, z) ->
		{
			double rx = x - g.x();
			double rz = z - g.z();
			double d = Math.hypot(rx, rz);
			if (d >= r)
			{
				return;
			}
			double a = Math.atan2(rz, rx);
			BlockState glass = GLASS[Math.floorMod((int) Math.floor(Math.toDegrees(a) / 6), GLASS.length)];
			int tier = 0;
			while (tier + 1 < TIERS && d < radius(tier + 1))
			{
				tier++;
			}
			int wallTop = tierTop(g, tier);
			int wallFrom = tier == 0 ? landing(g) : tierTop(g, tier - 1);
			boolean wall = d >= radius(tier) - 1;
			if (wall)
			{
				boolean opening = tier == 1 && Math.min(angleGap(a, door), angleGap(a, door2)) * d < 2;
				for (int y = wallFrom; y <= wallTop; y++)
				{
					if (opening && y > wallFrom && y <= wallFrom + 4)
					{
						continue;
					}
					c.set(x, y, z, (y - landing(g)) % 4 == 0 ? GLOW : glass);
				}
				if (tier == 0)
				{
					int floor = Math.max(c.minY(), wallFrom - 200);
					for (int y = wallFrom - 1; y >= floor && !c.solid(x, y, z); y--)
					{
						c.set(x, y, z, y % 4 == 0 ? GLOW : CALCITE);
					}
				}
				c.set(x, wallTop, z, SMOOTH_QUARTZ);
				if (Math.floorMod((int) Math.round(Math.toDegrees(a) * d / 57.3), 5) == 0)
				{
					c.set(x, wallTop + 1, z, END_ROD);
				}
			}
			else
			{
				c.set(x, wallTop, z, tier == TIERS - 1 && d < 2 ? GLOW : SMOOTH_QUARTZ);
			}
			if (tier == TIERS - 1 && d < 1.5)
			{
				for (int y = wallTop + 1; y <= wallTop + SPIRE; y++)
				{
					c.set(x, y, z, d < 0.5 ? (y % 3 == 0 ? GLOW : CALCITE) : END_ROD);
				}
			}
		});
	}

	private static double angleGap(double a, double b)
	{
		double diff = Math.abs(a - b) % (2 * Math.PI);
		return diff > Math.PI ? 2 * Math.PI - diff : diff;
	}
}
