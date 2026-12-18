package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.function.DoubleToIntFunction;

//bridges and urithiru walkways
final class ShadesmarPaths
{
	private static final int ARCH = 4;

	private static final BlockState QUARTZ_BRICKS = Blocks.QUARTZ_BRICKS.defaultBlockState();
	private static final BlockState SMOOTH_QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
	private static final BlockState QUARTZ_PILLAR = Blocks.QUARTZ_PILLAR.defaultBlockState();
	private static final BlockState END_ROD = Blocks.END_ROD.defaultBlockState();
	private static final BlockState GLOW = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
	private static final BlockState SMOOTH_QUARTZ_SLAB =
			Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
	private static final BlockState QUARTZ_SLAB =
			Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);

	private ShadesmarPaths()
	{
	}

	public static void draw(OathgateLayout g, OathgateLayout.Part part, BlockCanvas c)
	{
		if (g.kind() == OathgateKind.SHADESMAR_CITY)
		{
			bridge(g, part, c);
		}
		else
		{
			walkways(g, part, c);
		}
	}

	//long bridges split into two starts at the seam
	private static void bridge(OathgateLayout g, OathgateLayout.Part part, BlockCanvas c)
	{
		int p = g.radius();
		int top = g.top();
		int land = g.bridge();
		DoubleToIntFunction walk2 = t ->
		{
			double f = Math.max(0, Math.min(1, (t - p) / Math.max(1.0, land - p)));
			return (int) Math.round(2 * ((top + 1) + (g.bridgeY() - (top + 1)) * f));
		};
		boolean split = land > OathgateLayout.BRIDGE_SEAM;
		double from = part == OathgateLayout.Part.BRIDGE_TAIL ? OathgateLayout.BRIDGE_SEAM : p - 1;
		double to = part == OathgateLayout.Part.APPROACH && split ? OathgateLayout.BRIDGE_SEAM : land + 3;
		deck(g, c, g.x(), g.z(), g.dirX(), g.dirZ(), from, to, walk2, false);
	}

	private static void walkways(OathgateLayout g, OathgateLayout.Part part, BlockCanvas c)
	{
		int p = g.radius();
		int top = g.top();
		if (g.hasLink())
		{
			OathgateSites.Site next = g.nextUrithiru();
			double vx = next.x() - g.x();
			double vz = next.z() - g.z();
			double len = Math.sqrt(vx * vx + vz * vz);
			double span = len - 2 * p;
			DoubleToIntFunction arch = t ->
			{
				double f = Math.max(0, Math.min(1, (t - p) / span));
				return 2 * (top + 1) + (int) Math.round(2 * ARCH * Math.sin(Math.PI * f));
			};
			double[] link = share(part, OathgateLayout.Part.LINK_TAIL, p - 1, g.linkEnd());
			if (link != null)
			{
				deck(g, c, g.x(), g.z(), vx / len, vz / len, link[0], link[1], arch, true);
			}
		}
		if (g.leadsToPillar())
		{
			BlockPos tower = OathgateSites.tower();
			double tx = tower.getX() - g.x();
			double tz = tower.getZ() - g.z();
			double dist = Math.sqrt(tx * tx + tz * tz);
			double end = g.pillarEnd();
			DoubleToIntFunction ramp = t ->
			{
				double f = Math.max(0, Math.min(1, (t - p) / Math.max(1, end - p)));
				return 2 * (top + 1) + (int) Math.round(12 * f);
			};
			double[] pillar = share(part, OathgateLayout.Part.PILLAR_TAIL, p - 1, end);
			if (pillar != null)
			{
				deck(g, c, g.x(), g.z(), tx / dist, tz / dist, pillar[0], pillar[1], ramp, true);
			}
		}
	}

	//past the seam it belongs to the tail
	private static double[] share(OathgateLayout.Part part, OathgateLayout.Part tail, double t0, double t1)
	{
		if (t1 <= OathgateLayout.BRIDGE_SEAM)
		{
			return part == OathgateLayout.Part.APPROACH ? new double[]{t0, t1} : null;
		}
		if (part == OathgateLayout.Part.APPROACH)
		{
			return new double[]{t0, OathgateLayout.BRIDGE_SEAM};
		}
		return part == tail ? new double[]{OathgateLayout.BRIDGE_SEAM, t1} : null;
	}

	private static void deck(OathgateLayout g, BlockCanvas c, int ox, int oz, double ux, double uz,
	                         double t0, double t1, DoubleToIntFunction walk2, boolean glowing)
	{
		int p = g.radius();
		int minX = (int) Math.floor(Math.min(ox + ux * t0, ox + ux * t1)) - 4;
		int maxX = (int) Math.ceil(Math.max(ox + ux * t0, ox + ux * t1)) + 4;
		int minZ = (int) Math.floor(Math.min(oz + uz * t0, oz + uz * t1)) - 4;
		int maxZ = (int) Math.ceil(Math.max(oz + uz * t0, oz + uz * t1)) + 4;
		c.columns(minX, minZ, maxX, maxZ, (x, z) ->
		{
			double rx = x - ox;
			double rz = z - oz;
			double t = rx * ux + rz * uz;
			double s = -rx * uz + rz * ux;
			double as = Math.abs(s);
			if (as > 2.5 || t < t0 || t > t1 || Math.hypot(x - g.x(), z - g.z()) <= p + 0.5)
			{
				return;
			}
			int w2 = walk2.applyAsInt(t);
			boolean rail = as > 1.5;
			int solidTop = rail ? (w2 + 1) / 2 : w2 / 2;
			boolean slab = !rail && (w2 & 1) == 1;
			int it = (int) Math.floor(t);
			c.set(x, solidTop - 2, z, QUARTZ_BRICKS);
			BlockState surface = glowing && as <= 0.5 ? GLOW : SMOOTH_QUARTZ;
			c.set(x, solidTop - 1, z, rail ? QUARTZ_BRICKS : surface);
			if (slab)
			{
				c.set(x, solidTop, z, SMOOTH_QUARTZ_SLAB);
			}
			int above = slab ? solidTop + 1 : solidTop;
			if (rail)
			{
				boolean post = Math.floorMod(it, glowing ? 5 : 8) == 0;
				if (post)
				{
					c.set(x, solidTop, z, QUARTZ_PILLAR);
					c.set(x, solidTop + 1, z, END_ROD);
					above = solidTop + 2;
				}
				else
				{
					c.set(x, solidTop, z, QUARTZ_SLAB);
					above = solidTop + 1;
				}
			}
			if (!rail && Math.floorMod(it, 10) == 5)
			{
				c.fillDown(x, solidTop - 3, z, QUARTZ_PILLAR, 160);
			}
			for (int y = above; y <= above + 4; y++)
			{
				c.clear(x, y, z);
			}
		});
	}
}
