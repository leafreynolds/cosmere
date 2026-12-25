package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.worldgen.CremBands;
import leaf.cosmere.surgebinding.common.worldgen.CremCrustFeature;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

//gate frame, x east, z south
public final class OathgatePlatform
{
	public static final int RADIUS = 47;
	public static final int CITY_HEIGHT = 9;
	//about ten feet high
	public static final int URITHIRU_HEIGHT = 3;
	public static final int RAMP_HALF = 4;
	public static final int ROOM_CLEARANCE = 24;
	private static final int HEADROOM = 8;
	private static final int SKIRT = 14;
	//hills above the platform are cut back this high
	private static final int CUT = 64;

	private static final Map<String, Map<Long, BlockState>> FEATURES = new ConcurrentHashMap<>();

	private OathgatePlatform()
	{
	}

	private record Style(Block base, Block face, Block fill, BlockState pilaster, Block trim, Block rim, Block paveA,
	             Block paveB, Block inlay, Block parapet, BlockState post, Block curb, Block slab, Block stair)
	{
	}

	private static BlockState pillar(Block block)
	{
		return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
	}

	private static Style style(OathgateLayout g)
	{
		if (g.kind() == OathgateKind.URITHIRU)
		{
			return new Style(Blocks.POLISHED_ANDESITE, Blocks.CALCITE, Blocks.ANDESITE,
					Blocks.POLISHED_DIORITE.defaultBlockState(), Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE,
					Blocks.SMOOTH_STONE, Blocks.POLISHED_DIORITE, Blocks.QUARTZ_BRICKS, Blocks.ANDESITE_WALL,
					Blocks.POLISHED_DIORITE.defaultBlockState(), Blocks.ANDESITE_WALL, Blocks.SMOOTH_STONE_SLAB,
					Blocks.POLISHED_ANDESITE_STAIRS);
		}
		return switch (g.site())
		{
			case "kholinar" -> new Style(Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_BRICKS, Blocks.COBBLED_DEEPSLATE,
					Blocks.DEEPSLATE_TILES.defaultBlockState(), Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE,
					Blocks.POLISHED_ANDESITE, Blocks.DEEPSLATE_TILES, Blocks.LAPIS_BLOCK, Blocks.DEEPSLATE_BRICK_WALL,
					Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Blocks.DEEPSLATE_BRICK_WALL,
					Blocks.POLISHED_DEEPSLATE_SLAB, Blocks.POLISHED_DEEPSLATE_STAIRS);
			case "thaylen_city" -> new Style(Blocks.POLISHED_DIORITE, Blocks.CALCITE, Blocks.DIORITE,
					pillar(Blocks.QUARTZ_PILLAR), Blocks.SMOOTH_QUARTZ, Blocks.SMOOTH_QUARTZ, Blocks.POLISHED_DIORITE,
					Blocks.CALCITE, Blocks.LIGHT_BLUE_TERRACOTTA, Blocks.DIORITE_WALL, pillar(Blocks.QUARTZ_PILLAR),
					Blocks.DIORITE_WALL, Blocks.POLISHED_DIORITE_SLAB, Blocks.POLISHED_DIORITE_STAIRS);
			case "vedenar" -> new Style(Blocks.POLISHED_GRANITE, Blocks.GRANITE, Blocks.GRANITE,
					Blocks.BRICKS.defaultBlockState(), Blocks.POLISHED_GRANITE, Blocks.POLISHED_GRANITE,
					Blocks.SMOOTH_STONE, Blocks.POLISHED_GRANITE, Blocks.RED_TERRACOTTA, Blocks.BRICK_WALL,
					Blocks.BRICKS.defaultBlockState(), Blocks.GRANITE_WALL, Blocks.POLISHED_GRANITE_SLAB,
					Blocks.POLISHED_GRANITE_STAIRS);
			case "azimir" -> new Style(Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE,
					Blocks.CHISELED_SANDSTONE.defaultBlockState(), Blocks.CUT_SANDSTONE, Blocks.CUT_SANDSTONE,
					Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.ORANGE_TERRACOTTA, Blocks.SANDSTONE_WALL,
					Blocks.CHISELED_SANDSTONE.defaultBlockState(), Blocks.SANDSTONE_WALL,
					Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.SMOOTH_SANDSTONE_STAIRS);
			//too cold for moss on aimia
			case "akinah" -> new Style(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE,
					Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), Blocks.STONE_BRICKS, Blocks.STONE_BRICKS,
					Blocks.STONE, Blocks.CRACKED_STONE_BRICKS, Blocks.CYAN_TERRACOTTA, Blocks.STONE_BRICK_WALL,
					Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), Blocks.STONE_BRICK_WALL,
					Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_STAIRS);
			case "rall_elorim" -> new Style(Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_BRICKS, Blocks.SMOOTH_STONE,
					pillar(Blocks.QUARTZ_PILLAR), Blocks.GOLD_BLOCK, Blocks.SMOOTH_QUARTZ, Blocks.SMOOTH_QUARTZ,
					Blocks.QUARTZ_BRICKS, Blocks.YELLOW_TERRACOTTA, Blocks.DIORITE_WALL, pillar(Blocks.QUARTZ_PILLAR),
					Blocks.DIORITE_WALL, Blocks.SMOOTH_QUARTZ_SLAB, Blocks.SMOOTH_QUARTZ_STAIRS);
			case "kurth" -> new Style(Blocks.DARK_PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.STONE,
					Blocks.DARK_PRISMARINE.defaultBlockState(), Blocks.DARK_PRISMARINE, Blocks.PRISMARINE_BRICKS,
					Blocks.SMOOTH_STONE, Blocks.PRISMARINE_BRICKS, Blocks.LIME_TERRACOTTA, Blocks.PRISMARINE_WALL,
					Blocks.DARK_PRISMARINE.defaultBlockState(), Blocks.PRISMARINE_WALL,
					Blocks.PRISMARINE_BRICK_SLAB, Blocks.PRISMARINE_BRICK_STAIRS);
			case "panatham" -> new Style(Blocks.PACKED_MUD, Blocks.MUD_BRICKS, Blocks.PACKED_MUD,
					pillar(Blocks.MANGROVE_LOG), Blocks.PACKED_MUD, Blocks.MUD_BRICKS, Blocks.TERRACOTTA,
					Blocks.MUD_BRICKS, Blocks.MAGENTA_TERRACOTTA, Blocks.MUD_BRICK_WALL, pillar(Blocks.MANGROVE_LOG),
					Blocks.MUD_BRICK_WALL, Blocks.MUD_BRICK_SLAB, Blocks.MUD_BRICK_STAIRS);
			//shin turf top
			case "shin_kak_nish" -> new Style(Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE,
					Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Blocks.STONE, Blocks.MOSS_BLOCK,
					Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.GREEN_TERRACOTTA, Blocks.MOSSY_COBBLESTONE_WALL,
					pillar(Blocks.SPRUCE_LOG), Blocks.MOSSY_COBBLESTONE_WALL, Blocks.MUD_BRICK_SLAB,
					Blocks.MUD_BRICK_STAIRS);
			//narak, buried in crem
			default -> new Style(crem(), crem(), crem(),
					crem().defaultBlockState(), crem(), crem(), crem(), crem(), crem(),
					crem(), Blocks.STONE_BRICKS.defaultBlockState(), Blocks.COBBLESTONE_WALL,
					Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_STAIRS);
		};
	}

	private static Block crem()
	{
		return SurgebindingBlocks.PACKED_CREM.getBlock();
	}

	//narak's ramp was rebuilt after the battle
	private static final Style NARAK_RAMP = new Style(Blocks.COBBLESTONE, Blocks.STONE_BRICKS,
			Blocks.COBBLESTONE, Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Blocks.STONE,
			Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.STONE, Blocks.POLISHED_DIORITE, Blocks.STONE_BRICK_WALL,
			Blocks.STONE_BRICKS.defaultBlockState(), Blocks.COBBLESTONE_WALL, Blocks.STONE_BRICK_SLAB,
			Blocks.STONE_BRICK_STAIRS);

	public static int height(OathgateKind kind)
	{
		return kind == OathgateKind.CITY ? CITY_HEIGHT : URITHIRU_HEIGHT;
	}

	public static int rampLength(OathgateKind kind)
	{
		return 2 * height(kind);
	}

	private static boolean city(OathgateLayout g, String site)
	{
		return g.kind() == OathgateKind.CITY && g.site().equals(site);
	}

	private static boolean hasRamp(OathgateLayout g)
	{
		return !city(g, "akinah");
	}

	public static int footprint(OathgateLayout g)
	{
		if (city(g, "akinah"))
		{
			return RADIUS + 6;
		}
		return RADIUS + 2;
	}

	public static int boxReach(OathgateLayout g)
	{
		return reach(g);
	}

	public static int reach(OathgateLayout g)
	{
		return Math.max(RADIUS + rampLength(g.kind()) + 3, footprint(g) + 1) + SKIRT;
	}

	public static int above(OathgateLayout g, int roomHeight)
	{
		if (city(g, "azimir"))
		{
			return domeTop(roomHeight) + 2;
		}
		if (city(g, "akinah"))
		{
			return moundTop(roomHeight) + 8;
		}
		return Math.max(HEADROOM, roomHeight) + 2;
	}

	private static int domeTop(int roomHeight)
	{
		return Math.max(30, roomHeight + 8);
	}

	private static int moundTop(int roomHeight)
	{
		return roomHeight + 4;
	}

	private static int hash(int x, int y, int z, int salt)
	{
		int h = x * 73856093 ^ y * 19349663 ^ z * 83492791 ^ salt * 2654435;
		h ^= h >>> 13;
		h *= 0x5bd1e995;
		return (h ^ (h >>> 15)) & 0x7fffffff;
	}

	private static double angle(int lx, int lz)
	{
		return Math.toDegrees(Math.atan2(lz, lx));
	}

	private static double angleDiff(double a, double b)
	{
		return Math.abs(Mth.wrapDegrees(a - b));
	}

	private static int[] local(Rotation r, int wx, int wz)
	{
		return switch (r)
		{
			case CLOCKWISE_90 -> new int[]{wz, -wx};
			case CLOCKWISE_180 -> new int[]{-wx, -wz};
			case COUNTERCLOCKWISE_90 -> new int[]{-wz, wx};
			default -> new int[]{wx, wz};
		};
	}

	public static void draw(OathgateLayout g, BlockCanvas c, int roomHeight)
	{
		Rotation rotation = OathgateTemplates.rotation(g.angle());
		Style s = style(g);
		Map<Long, BlockState> features = FEATURES.computeIfAbsent(g.kind() + "/" + g.site(),
				k -> features(g, s));
		int reach = reach(g);
		int ground = g.ground();
		int top = g.top();
		c.columns(g.x() - reach, g.z() - reach, g.x() + reach, g.z() + reach, (x, z) ->
		{
			int[] l = local(rotation, x - g.x(), z - g.z());
			Column col = new Column(c, x, z, rotation);
			column(g, s, col, l[0], l[1], ground, top, roomHeight);
			for (int y = ground - 6; y <= top + above(g, roomHeight); y++)
			{
				BlockState f = features.get(key(l[0], y - top, l[1]));
				if (f != null && f.isAir())
				{
					col.clear(y);
				}
				else if (f != null && f.is(crem()))
				{
					col.set(y, crem());
				}
				else if (f != null)
				{
					col.set(y, f);
				}
			}
		});
	}

	private record Column(BlockCanvas c, int x, int z, Rotation rotation)
	{
		public void set(int y, BlockState state)
		{
			c.set(x, y, z, state.rotate(rotation));
		}

		public void set(int y, Block block)
		{
			c.set(x, y, z, banded(block, x, y, z));
		}

		//crem keeps its bands
		public void fillDown(int y, Block block)
		{
			if (block != crem())
			{
				c.fillDown(x, y, z, block.defaultBlockState(), 160);
				return;
			}
			int floor = Math.max(c.minY(), y - 160);
			for (int yy = y; yy >= floor && !c.solid(x, yy, z); yy--)
			{
				c.set(x, yy, z, CremBands.at(x, yy, z));
			}
		}

		public void clear(int y)
		{
			c.clear(x, y, z);
		}
	}

	private static BlockState banded(Block block, int x, int y, int z)
	{
		return block == crem() ? CremBands.at(x, y, z) : block.defaultBlockState();
	}

	private static long key(int lx, int dy, int lz)
	{
		return ((long) (lx + 512) << 40) | ((long) (dy + 512) << 20) | (lz + 512);
	}

	private static void column(OathgateLayout g, Style s, Column col, int lx, int lz, int ground, int top,
	                           int roomHeight)
	{
		double d = Math.hypot(lx, lz);
		double a = angle(lx, lz);
		boolean rampSide = lz > 0 && Math.abs(lx) <= RAMP_HALF + 1 && hasRamp(g);
		double out = outside(g, lx, lz, d);
		if (out > 0)
		{
			earthwork(col, out, ground);
			return;
		}
		if (d < RADIUS + 1.5)
		{
			col.set(ground, s.base());
			col.fillDown(ground - 1, s.base());
			col.set(ground + 1, s.base());
		}
		if (d < RADIUS + 0.5)
		{
			for (int y = ground + 2; y < top; y++)
			{
				col.set(y, d > RADIUS - 1 ? s.face() : s.fill());
			}
			if (g.kind() == OathgateKind.URITHIRU && d > RADIUS - 1)
			{
				col.set(ground + 2, Blocks.DIORITE);
			}
			col.set(top, paving(g, s, lx, lz, d, a));
			for (int y = top + 1; y <= top + CUT; y++)
			{
				col.clear(y);
			}
		}
		else if (d < RADIUS + 1.5)
		{
			col.set(top - 1, s.trim());
			if (top - 1 > ground + 2)
			{
				col.set(ground + 2, s.trim());
			}
		}
		if (d >= RADIUS - 0.5 && d < RADIUS + 0.5 && !rampSide && !city(g, "akinah"))
		{
			col.set(top + 1, s.parapet());
		}
		if (hasRamp(g) && lz > RADIUS && lz <= RADIUS + rampLength(g.kind()) && Math.abs(lx) <= RAMP_HALF + 1)
		{
			ramp(g, city(g, "narak") ? NARAK_RAMP : s, col, lx, lz - RADIUS - 1, ground, top);
		}
		dress(g, s, col, lx, lz, d, a, ground, top, roomHeight);
	}

	private static Block paving(OathgateLayout g, Style s, int lx, int lz, double d, double a)
	{
		if (d > RADIUS - 1)
		{
			return s.rim();
		}
		if (spoke(d, a))
		{
			return s.inlay();
		}
		if (((int) d) % 6 == 0)
		{
			return s.paveB();
		}
		Block pave = s.paveA();
		if (city(g, "narak"))
		{
			//old paving shows where the crem broke
			int roll = hash(lx, 0, lz, 7) % 20;
			return roll < 2 ? SurgebindingBlocks.CREM_COBBLE.getBlock()
			                : roll < 3 ? Blocks.CRACKED_STONE_BRICKS : pave;
		}
		if (city(g, "panatham") && d > ROOM_CLEARANCE && hash(lx, 0, lz, 11) % 10 < 3)
		{
			return Blocks.MOSS_BLOCK;
		}
		if (city(g, "vedenar") && d > ROOM_CLEARANCE + 2 && d < RADIUS - 3 && angleDiff(a, 90) > 8)
		{
			return Blocks.MOSS_BLOCK;
		}
		return pave;
	}

	//ten lines of light
	private static boolean spoke(double d, double a)
	{
		if (d <= ROOM_CLEARANCE + 1)
		{
			return false;
		}
		for (int k = 0; k < 10; k++)
		{
			if (Math.toRadians(angleDiff(a, -90 + 18 + k * 36)) * d < 0.6)
			{
				return true;
			}
		}
		return false;
	}

	private static void ramp(OathgateLayout g, Style s, Column col, int lx, int j, int ground, int top)
	{
		int h = top - ground;
		double w = h - (j + 1) / 2.0;
		int surface = ground + (int) Math.floor(w);
		boolean edge = Math.abs(lx) == RAMP_HALF + 1;
		boolean half = w != Math.floor(w);
		for (int y = ground; y <= surface; y++)
		{
			col.set(y, edge ? s.face() : s.fill());
		}
		col.fillDown(ground - 1, s.fill());
		if (edge)
		{
			col.set(surface + 1, s.curb());
			if (j % 4 == 0)
			{
				col.set(surface + 2, Blocks.LANTERN);
			}
		}
		else if (half)
		{
			boolean stairs = (city(g, "vedenar") || city(g, "thaylen_city")) && Math.abs(lx) <= 1;
			col.set(surface + 1, stairs
			                     ? s.stair().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH)
					                     .setValue(StairBlock.HALF, Half.BOTTOM)
			                     : s.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
		}
		else
		{
			col.set(surface, Math.abs(lx) <= 1 ? s.paveB() : s.paveA());
		}
		for (int y = surface + (half || edge ? 2 : 1); y <= surface + CUT; y++)
		{
			if (!(edge && j % 4 == 0 && y == surface + 2))
			{
				col.clear(y);
			}
		}
	}

	//the earthwork round the build is open ground
	public static boolean covers(OathgateLayout g, int x, int z)
	{
		int[] l = local(OathgateTemplates.rotation(g.angle()), x - g.x(), z - g.z());
		return outside(g, l[0], l[1], Math.hypot(l[0], l[1])) <= 0;
	}

	private static double outside(OathgateLayout g, int lx, int lz, double d)
	{
		double plinth = d - (city(g, "akinah") ? RADIUS + 6 : RADIUS + 1.5);
		if (!hasRamp(g))
		{
			return plinth;
		}
		double ox = Math.max(0, Math.abs(lx) - (RAMP_HALF + 1));
		double oz = Math.max(0, lz - (RADIUS + rampLength(g.kind()))) + Math.max(0, RADIUS - lz);
		return Math.min(plinth, Math.hypot(ox, oz));
	}

	//slope back to the land, never a flat square
	private static void earthwork(Column col, double out, int ground)
	{
		if (out > SKIRT)
		{
			return;
		}
		BlockCanvas c = col.c();
		int surface = Integer.MIN_VALUE;
		for (int y = ground + CUT; y > ground - SKIRT - 8; y--)
		{
			if (c.solid(col.x(), y, col.z()))
			{
				surface = y;
				break;
			}
		}
		BlockState skin = surface == Integer.MIN_VALUE ? null : c.get(col.x(), surface, col.z());
		//leave the sea and bare canvases alone
		if (skin == null || c.wet(col.x(), surface + 1, col.z()))
		{
			return;
		}
		BlockState under = c.get(col.x(), surface - 1, col.z());
		if (under == null || !c.solid(col.x(), surface - 1, col.z()))
		{
			under = skin;
		}
		int rise = (int) Math.round(out);
		int high = ground + 1 + rise;
		if (surface > high)
		{
			for (int y = high + 1; y <= surface; y++)
			{
				col.clear(y);
			}
			c.set(col.x(), high, col.z(), skin);
		}
		int low = ground - rise;
		if (surface < low)
		{
			for (int y = surface; y < low; y++)
			{
				c.set(col.x(), y, col.z(), under);
			}
			c.set(col.x(), low, col.z(), skin);
		}
	}

	private static void dress(OathgateLayout g, Style s, Column col, int lx, int lz, double d, double a, int ground,
	                          int top, int roomHeight)
	{
		if (g.kind() != OathgateKind.CITY)
		{
			return;
		}
		switch (g.site())
		{
			case "azimir" ->
			{
				//bronze dome over the market
				int r = RADIUS + 1;
				int drum = 6;
				int domeH = domeTop(roomHeight) - drum;
				boolean door = lz > 0 && Math.abs(lx) <= RAMP_HALF;
				if (d >= r - 1 && d < r)
				{
					for (int y = top + 1; y <= top + drum; y++)
					{
						if (!(door && y <= top + 5))
						{
							col.set(y, (y - top) % 3 == 0 ? Blocks.CUT_SANDSTONE : Blocks.WAXED_CUT_COPPER);
						}
					}
					if (door)
					{
						col.set(top + 6, Blocks.CHISELED_SANDSTONE);
					}
				}
				for (int y = top + drum + 1; y <= top + drum + domeH; y++)
				{
					double t = (y - top - drum) / (double) domeH;
					double rr = r * Math.sqrt(Math.max(0, 1 - t * t));
					if (d < rr && d >= rr - 1.4 && d > 2)
					{
						col.set(y, (y + (int) (a / 18)) % 5 == 0 ? Blocks.WAXED_COPPER_GRATE : Blocks.WAXED_CUT_COPPER);
					}
					else if (d < rr - 1.4)
					{
						col.clear(y);
					}
				}
			}
			case "akinah" ->
			{
				//buried in crem
				int mound = RADIUS + 6;
				if (d < mound)
				{
					int peak = top + moundTop(roomHeight);
					double h = peak - (d / mound) * (d / mound) * (peak - ground);
					int from = d < RADIUS + 0.5 ? top + 1 : ground;
					for (int y = from; y <= (int) h; y++)
					{
						BlockState patch = y == (int) h ? CremCrustFeature.surfacePatch(col.x(), col.z()) : null;
						col.set(y, patch != null ? patch : CremBands.at(col.x(), y, col.z()));
					}
					int rise = Math.max(0, lz - ROOM_CLEARANCE - 4);
					if (lz >= ROOM_CLEARANCE - 2 && Math.abs(lx) <= 2 && top + rise + 1 < h)
					{
						int floor = top + rise;
						for (int y = top + 1; y < floor; y++)
						{
							col.set(y, Blocks.COBBLESTONE);
						}
						if (Math.abs(lx) == 2)
						{
							for (int y = floor; y <= floor + 3; y++)
							{
								col.set(y, Blocks.STONE_BRICKS);
							}
						}
						else
						{
							col.set(floor, rise > 0
							               ? Blocks.STONE_BRICK_STAIRS.defaultBlockState()
									               .setValue(StairBlock.FACING, Direction.NORTH)
							               : Blocks.STONE.defaultBlockState());
							for (int y = floor + 1; y <= floor + 3; y++)
							{
								col.clear(y);
							}
						}
					}
				}
			}
			case "vedenar" ->
			{
				//fire blackened the dais
				for (int y = ground + 2; y < top; y++)
				{
					int roll = hash(lx, y, lz, 20) % 100;
					if (d > RADIUS - 1 && d < RADIUS + 0.5 && roll < 10)
					{
						col.set(y, roll < 4 ? Blocks.BLACKSTONE : Blocks.CRACKED_STONE_BRICKS);
					}
				}
			}
			case "narak" ->
			{
				for (int y = ground; y < top; y++)
				{
					if (d >= RADIUS - 1 && d < RADIUS + 1.5 && hash(lx, y, lz, 5) % 100 < 6)
					{
						col.set(y, Blocks.CRACKED_STONE_BRICKS);
					}
				}
				if (d >= RADIUS - 0.5 && d < RADIUS + 0.5 && hash(lx, 0, lz, 9) % 10 < 3)
				{
					col.clear(top + 1);
				}
			}
			default ->
			{
			}
		}
	}

	private static Map<Long, BlockState> features(OathgateLayout g, Style s)
	{
		Map<Long, BlockState> m = new HashMap<>();
		for (int k = 0; k < 48; k++)
		{
			double a = Math.toRadians(k * 7.5);
			int x = (int) Math.round(Math.cos(a) * (RADIUS + 1));
			int z = (int) Math.round(Math.sin(a) * (RADIUS + 1));
			boolean overRamp = z > 0 && Math.abs(x) <= RAMP_HALF + 1 && hasRamp(g);
			if (overRamp)
			{
				continue;
			}
			int height = height(g.kind());
			for (int dy = -height + 2; dy <= 0; dy++)
			{
				m.put(key(x, dy, z), s.pilaster());
			}
			if (!city(g, "akinah"))
			{
				m.put(key(x, 1, z), s.post());
				m.put(key(x, 2, z), Blocks.LANTERN.defaultBlockState());
			}
		}
		return m;
	}
}
