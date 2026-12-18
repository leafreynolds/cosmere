package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.HashSet;
import java.util.Set;

//urithiru pillars get a stem and a spiral ramp
final class ShadesmarDressing
{
	private static final double STEM = 4.5;
	private static final int RAMP_WIDTH = 3;
	private static final double RAMP_TURN = 6.7;
	private static final int PIER = 18;

	private static final BlockState QUARTZ_BRICKS = Blocks.QUARTZ_BRICKS.defaultBlockState();
	private static final BlockState SMOOTH_QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
	private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
	private static final BlockState QUARTZ_PILLAR = Blocks.QUARTZ_PILLAR.defaultBlockState();
	private static final BlockState END_ROD = Blocks.END_ROD.defaultBlockState();
	private static final BlockState GLOW = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
	private static final BlockState SMOOTH_QUARTZ_SLAB =
			Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
	private static final BlockState QUARTZ_SLAB =
			Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);

	private ShadesmarDressing()
	{
	}

	public static void draw(OathgateLayout g, OathgateTemplates.Template t, BlockCanvas c)
	{
		if (g.kind() == OathgateKind.SHADESMAR_URITHIRU)
		{
			stem(g, c);
			ramp(g, t, c);
			if (g.urithiruIndex() == 0)
			{
				dock(g, c);
			}
		}
	}

	//paths must not cut through the dressing
	public static Set<Long> occupied(OathgateLayout g, OathgateTemplates.Template t)
	{
		Recorder r = new Recorder();
		draw(g, t, r);
		return r.out;
	}

	private static int sea(OathgateLayout g)
	{
		return g.top() - OathgateLayout.SHADESMAR_URITHIRU_LIFT;
	}

	private static void stem(OathgateLayout g, BlockCanvas c)
	{
		int from = OathgateTemplates.baseY(g) - 1;
		int r = (int) Math.ceil(STEM);
		c.columns(g.x() - r, g.z() - r, g.x() + r, g.z() + r, (x, z) ->
		{
			if (Math.hypot(x - g.x(), z - g.z()) > STEM)
			{
				return;
			}
			int floor = Math.max(c.minY(), from - 160);
			for (int y = from; y >= floor && !c.solid(x, y, z); y--)
			{
				c.set(x, y, z, Math.floorMod(y, 6) == 0 ? CALCITE : QUARTZ_BRICKS);
			}
		});
	}

	private static void ramp(OathgateLayout g, OathgateTemplates.Template t, BlockCanvas c)
	{
		int top = g.top();
		int drop = top - sea(g);
		int base = OathgateTemplates.baseY(g);
		double start = g.angle();
		int far = (int) Math.ceil(maxRadius(t) + RAMP_WIDTH + 2);
		c.columns(g.x() - far, g.z() - far, g.x() + far, g.z() + far, (x, z) ->
		{
			double rx = x - g.x();
			double rz = z - g.z();
			double rho = Math.hypot(rx, rz);
			if (rho < STEM + 1 || rho > far)
			{
				return;
			}
			double delta = Math.atan2(rz, rx) - start;
			delta -= Math.floor(delta / (2 * Math.PI)) * 2 * Math.PI;
			for (int k = 0; k <= 1; k++)
			{
				double theta = delta + 2 * Math.PI * k;
				if (theta > RAMP_TURN)
				{
					break;
				}
				int w2 = (int) Math.round(2 * (top + 1) - 2 * drop * theta / RAMP_TURN);
				int solidTop = w2 / 2;
				double in = inner(t, base, solidTop - 1);
				if (rho < in || rho >= in + RAMP_WIDTH)
				{
					continue;
				}
				boolean rail = rho >= in + RAMP_WIDTH - 1;
				c.set(x, solidTop - 2, z, QUARTZ_BRICKS);
				c.set(x, solidTop - 1, z, rail ? QUARTZ_BRICKS : SMOOTH_QUARTZ);
				if (rail)
				{
					c.set(x, solidTop, z, QUARTZ_SLAB);
				}
				else if ((w2 & 1) == 1)
				{
					c.set(x, solidTop, z, SMOOTH_QUARTZ_SLAB);
				}
			}
		});
	}

	private static double maxRadius(OathgateTemplates.Template t)
	{
		double r = 0;
		for (double l : t.layerRadius())
		{
			r = Math.max(r, l);
		}
		return r;
	}

	//leaves headroom under the rim
	private static double inner(OathgateTemplates.Template t, int base, int surface)
	{
		double r = STEM;
		for (int y = surface - 1; y <= surface + 3; y++)
		{
			r = Math.max(r, t.radiusAt(y - base));
		}
		return r + 1;
	}

	private static void dock(OathgateLayout g, BlockCanvas c)
	{
		int sea = sea(g);
		double end = g.angle() + RAMP_TURN;
		double ux = Math.cos(end);
		double uz = Math.sin(end);
		c.columns(g.x() - PIER - 2, g.z() - PIER - 2, g.x() + PIER + 2, g.z() + PIER + 2, (x, z) ->
		{
			double rx = x - g.x();
			double rz = z - g.z();
			int s = (int) Math.round(rx * ux + rz * uz);
			int w = (int) Math.round(-rx * uz + rz * ux);
			if (s >= STEM + 1 && s <= PIER && Math.abs(w) <= 1)
			{
				c.set(x, sea - 1, z, QUARTZ_BRICKS);
				c.set(x, sea, z, Math.abs(w) == 1 ? QUARTZ_BRICKS : SMOOTH_QUARTZ);
				if (Math.abs(w) == 1 && s % 4 == 0)
				{
					c.fillDown(x, sea - 2, z, QUARTZ_PILLAR, 160);
					c.set(x, sea + 1, z, QUARTZ_PILLAR);
					c.set(x, sea + 2, z, END_ROD);
				}
			}
			if (s >= 10 && s <= 14 && w >= 2 && w <= 6)
			{
				boolean wall = s == 10 || s == 14 || w == 2 || w == 6;
				boolean door = w == 2 && s == 12;
				c.set(x, sea, z, SMOOTH_QUARTZ);
				if ((s == 10 || s == 14) && (w == 2 || w == 6))
				{
					c.fillDown(x, sea - 1, z, QUARTZ_PILLAR, 160);
				}
				for (int y = sea + 1; y <= sea + 3 && wall; y++)
				{
					if (!(door && y <= sea + 2))
					{
						c.set(x, y, z, y == sea + 2 && !door && (s + w) % 2 == 0 ? GLOW : QUARTZ_BRICKS);
					}
				}
				c.set(x, sea + 4, z, SMOOTH_QUARTZ_SLAB);
			}
		});
	}

	private static final class Recorder implements BlockCanvas
	{
		private final Set<Long> out = new HashSet<>();

		@Override
		public void set(int x, int y, int z, BlockState state)
		{
			out.add(BlockPos.asLong(x, y, z));
		}

		@Override
		public void clear(int x, int y, int z)
		{
		}

		//so stems and piers record nothing
		@Override
		public boolean solid(int x, int y, int z)
		{
			return true;
		}

		@Override
		public boolean wet(int x, int y, int z)
		{
			return false;
		}

		@Override
		public int minX()
		{
			return Integer.MIN_VALUE / 2;
		}

		@Override
		public int maxX()
		{
			return Integer.MAX_VALUE / 2;
		}

		@Override
		public int minZ()
		{
			return Integer.MIN_VALUE / 2;
		}

		@Override
		public int maxZ()
		{
			return Integer.MAX_VALUE / 2;
		}

		@Override
		public int minY()
		{
			return Integer.MIN_VALUE / 2;
		}
	}
}
