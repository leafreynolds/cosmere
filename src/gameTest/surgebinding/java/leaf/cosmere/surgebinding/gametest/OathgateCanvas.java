/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.surgebinding.common.worldgen.oathgate.BlockCanvas;
import leaf.cosmere.api.IHasGemType;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.surgebinding.common.blocks.OathgateLampBlock;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

//captures oathgate drawing for tests
final class OathgateCanvas implements BlockCanvas
{
	//renders only with -Proshar_previews
	public static final boolean PREVIEWS = Boolean.getBoolean("cosmere.rosharPreviews");
	//terrain sample grid, columns between interpolate
	private static final int STEP = 4;
	private final BoundingBox area;
	//grid heights, cols by rows
	private final int[] grid;
	private final int cols;
	private final int sea;
	private final boolean cognitive;
	public final Map<Long, BlockState> blocks = new HashMap<>();

	public OathgateCanvas(BoundingBox area, ChunkGenerator gen, LevelHeightAccessor heights, RandomState random,
	               boolean cognitive)
	{
		this.area = area;
		this.sea = gen.getSeaLevel();
		this.cognitive = cognitive;
		this.cols = (area.getXSpan() - 1) / STEP + 2;
		int rows = (area.getZSpan() - 1) / STEP + 2;
		this.grid = new int[cols * rows];
		//full column noise is the cost
		IntStream.range(0, cols * rows).parallel().forEach(i ->
				grid[i] = gen.getBaseHeight(area.minX() + i % cols * STEP, area.minZ() + i / cols * STEP,
						Heightmap.Types.OCEAN_FLOOR_WG, heights, random));
	}

	private int groundAt(int x, int z)
	{
		if (!covers(x, z))
		{
			return sea;
		}
		int lx = x - area.minX();
		int lz = z - area.minZ();
		int gx = lx / STEP;
		int gz = lz / STEP;
		double fx = (lx % STEP) / (double) STEP;
		double fz = (lz % STEP) / (double) STEP;
		double top = grid[gz * cols + gx] * (1 - fx) + grid[gz * cols + gx + 1] * fx;
		double bottom = grid[(gz + 1) * cols + gx] * (1 - fx) + grid[(gz + 1) * cols + gx + 1] * fx;
		return (int) Math.round(top * (1 - fz) + bottom * fz);
	}

	public BlockState placed(int x, int y, int z)
	{
		return blocks.get(BlockPos.asLong(x, y, z));
	}

	@Override
	public void set(int x, int y, int z, BlockState state)
	{
		if (covers(x, z))
		{
			blocks.put(BlockPos.asLong(x, y, z), state);
		}
	}

	@Override
	public void clear(int x, int y, int z)
	{
		if (covers(x, z) && (blocks.containsKey(BlockPos.asLong(x, y, z)) || y < groundAt(x, z) || y < sea))
		{
			blocks.put(BlockPos.asLong(x, y, z), Blocks.AIR.defaultBlockState());
		}
	}

	@Override
	public boolean solid(int x, int y, int z)
	{
		BlockState s = placed(x, y, z);
		if (s != null)
		{
			return !s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced();
		}
		return y < groundAt(x, z);
	}

	@Override
	public boolean wet(int x, int y, int z)
	{
		BlockState s = placed(x, y, z);
		if (s != null)
		{
			return !s.getFluidState().isEmpty();
		}
		return y >= groundAt(x, z) && y < sea;
	}

	@Override
	public int minX()
	{
		return area.minX();
	}

	@Override
	public int maxX()
	{
		return area.maxX();
	}

	@Override
	public int minZ()
	{
		return area.minZ();
	}

	@Override
	public int maxZ()
	{
		return area.maxZ();
	}

	@Override
	public int minY()
	{
		return -64;
	}

	public long count(Block block)
	{
		return blocks.values().stream().filter(s -> s.is(block)).count();
	}

	private List<BlockPos> positions(Block block)
	{
		List<BlockPos> out = new ArrayList<>();
		blocks.forEach((k, s) ->
		{
			if (s.is(block))
			{
				out.add(BlockPos.of(k));
			}
		});
		return out;
	}

	//voxel colour in renders
	private int colour(BlockState s)
	{
		if (s.getBlock() instanceof OathgateLampBlock)
		{
			return Roshar.Gemstone.valueOf(s.getValue(OathgateLampBlock.GEM))
					.map(g -> g.getColor().getRGB() & 0xFFFFFF)
					.orElse(0xC0C0C0);
		}
		if (s.is(SurgebindingBlocks.OATHGATE_KEYHOLE.getBlock()))
		{
			return 0xF0C030;
		}
		if (s.is(Blocks.EMERALD_BLOCK))
		{
			return 0x20C860;
		}
		if (s.getBlock() instanceof IHasGemType gem)
		{
			return switch (gem.getGemType())
			{
				case SAPPHIRE -> 0x2A5BE8;
				case SMOKESTONE -> 0x6E6E78;
				case RUBY -> 0xD8202A;
				case DIAMOND -> 0xE8F4FF;
				case EMERALD -> 0x20C860;
				case GARNET -> 0x8A1838;
				case ZIRCON -> 0x40D0E8;
				case AMETHYST -> 0x9A48D8;
				case TOPAZ -> 0xF09030;
				case HELIODOR -> 0xF0D830;
			};
		}
		if (s.is(Blocks.SEA_LANTERN) || s.is(Blocks.PEARLESCENT_FROGLIGHT) || s.is(Blocks.END_ROD))
		{
			return s.is(Blocks.PEARLESCENT_FROGLIGHT) ? 0xF4D8F0 : 0xC8F4F0;
		}
		if (s.is(Blocks.LANTERN))
		{
			return 0xF8C060;
		}
		int c = s.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
		return c == 0 ? 0x808080 : c;
	}

	private int terrainColour(int y, boolean top)
	{
		if (cognitive)
		{
			return top ? 0x2E2640 : 0x221C30;
		}
		if (!top)
		{
			return 0x7A7468;
		}
		return y > 230 ? 0xE6E8EC : 0x8A9A58;
	}

	private static int shade(int rgb, double f)
	{
		int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * f));
		int g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * f));
		int b = Math.min(255, (int) ((rgb & 0xFF) * f));
		return (r << 16) | (g << 8) | b;
	}

	private record Voxel(int x, int y, int z, int rgb, boolean water)
	{
	}

	//the gate and nearby terrain as voxels
	private Map<Long, Voxel> voxels()
	{
		Map<Long, Voxel> out = new HashMap<>();
		for (int x = area.minX(); x <= area.maxX(); x++)
		{
			for (int z = area.minZ(); z <= area.maxZ(); z++)
			{
				int g = groundAt(x, z);
				for (int y = g - 3; y < g; y++)
				{
					BlockState p = placed(x, y, z);
					if (p == null)
					{
						out.put(BlockPos.asLong(x, y, z), new Voxel(x, y, z, terrainColour(y, y == g - 1), false));
					}
				}
				for (int y = g; y < sea; y++)
				{
					if (placed(x, y, z) == null)
					{
						out.put(BlockPos.asLong(x, y, z), new Voxel(x, y, z, cognitive ? 0x7A5FD8 : 0x3060C0, true));
					}
				}
			}
		}
		blocks.forEach((k, s) ->
		{
			if (s.isAir() || s.is(Blocks.LIGHT))
			{
				return;
			}
			BlockPos p = BlockPos.of(k);
			boolean water = s.is(Blocks.WATER);
			out.put(k, new Voxel(p.getX(), p.getY(), p.getZ(), water ? 0x3870D8 : colour(s), water));
		});
		return out;
	}

	//isometric render from the south east
	public BufferedImage iso(int a, String label)
	{
		if (!PREVIEWS)
		{
			return null;
		}
		return iso(a, label, voxels());
	}

	//control room without roof or front walls
	public BufferedImage cutaway(int a, String label, int cx, int cz, int r, int floorY, int lampY)
	{
		if (!PREVIEWS)
		{
			return null;
		}
		Map<Long, Voxel> vox = new HashMap<>();
		blocks.forEach((k, s) ->
		{
			BlockPos p = BlockPos.of(k);
			int dx = p.getX() - cx;
			int dz = p.getZ() - cz;
			if (s.isAir() || s.is(Blocks.LIGHT) || Math.abs(dx) > r || Math.abs(dz) > r || p.getY() < floorY)
			{
				return;
			}
			boolean device = s.getBlock() instanceof OathgateLampBlock
					|| s.is(SurgebindingBlocks.OATHGATE_KEYHOLE.getBlock()) || s.is(Blocks.IRON_BLOCK);
			boolean backWall = dx + dz < 0 && p.getY() <= lampY + 1;
			if (p.getY() == floorY || device || backWall)
			{
				vox.put(k, new Voxel(p.getX(), p.getY(), p.getZ(), colour(s), false));
			}
		});
		return iso(a, label, vox);
	}

	private BufferedImage iso(int a, String label, Map<Long, Voxel> vox)
	{
		List<Voxel> visible = new ArrayList<>();
		int minSx = Integer.MAX_VALUE, maxSx = Integer.MIN_VALUE, minSy = Integer.MAX_VALUE, maxSy = Integer.MIN_VALUE;
		for (Voxel v : vox.values())
		{
			//hide occluded voxels
			boolean hidden = vox.containsKey(BlockPos.asLong(v.x + 1, v.y, v.z))
					&& vox.containsKey(BlockPos.asLong(v.x, v.y, v.z + 1))
					&& vox.containsKey(BlockPos.asLong(v.x, v.y + 1, v.z));
			if (hidden && !v.water)
			{
				continue;
			}
			if (v.water && vox.containsKey(BlockPos.asLong(v.x, v.y + 1, v.z)))
			{
				continue;
			}
			visible.add(v);
			int sx = (v.x - v.z) * a;
			int sy = (v.x + v.z) * a / 2 - v.y * a;
			minSx = Math.min(minSx, sx - a);
			maxSx = Math.max(maxSx, sx + a);
			minSy = Math.min(minSy, sy - 2 * a);
			maxSy = Math.max(maxSy, sy + 2 * a);
		}
		visible.sort((p, q) -> Integer.compare(p.x + p.y + p.z, q.x + q.y + q.z));
		int pad = 24;
		int w = maxSx - minSx + 2 * pad;
		int h = maxSy - minSy + 2 * pad + 20;
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		Graphics2D gfx = img.createGraphics();
		gfx.setColor(new Color(cognitive ? 0x0E0A18 : 0x9CC4E4));
		gfx.fillRect(0, 0, w, h);
		int ox = pad - minSx;
		int oy = pad - minSy + 20;
		for (Voxel v : visible)
		{
			int sx = (v.x - v.z) * a + ox;
			int sy = (v.x + v.z) * a / 2 - v.y * a + oy;
			//top face then the two near faces
			Polygon top = new Polygon(new int[]{sx, sx + a, sx, sx - a},
					new int[]{sy - a, sy - a / 2, sy, sy - a / 2}, 4);
			Polygon east = new Polygon(new int[]{sx, sx + a, sx + a, sx},
					new int[]{sy, sy - a / 2, sy + a / 2, sy + a}, 4);
			Polygon south = new Polygon(new int[]{sx - a, sx, sx, sx - a},
					new int[]{sy - a / 2, sy, sy + a, sy + a / 2}, 4);
			gfx.setColor(new Color(shade(v.rgb, 0.62)));
			gfx.fillPolygon(south);
			gfx.setColor(new Color(shade(v.rgb, 0.8)));
			gfx.fillPolygon(east);
			gfx.setColor(new Color(shade(v.rgb, 1.0)));
			gfx.fillPolygon(top);
		}
		gfx.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		gfx.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
		gfx.setColor(cognitive ? Color.WHITE : Color.BLACK);
		gfx.drawString(label, 8, 20);
		gfx.dispose();
		return img;
	}

	//top down height shaded render
	public BufferedImage topDown(int scale, String label)
	{
		if (!PREVIEWS)
		{
			return null;
		}
		Map<Long, Voxel> vox = voxels();
		Map<Long, Voxel> tops = new HashMap<>();
		for (Voxel v : vox.values())
		{
			long k = (((long) v.x) << 32) ^ (v.z & 0xFFFFFFFFL);
			Voxel cur = tops.get(k);
			if (cur == null || v.y > cur.y)
			{
				tops.put(k, v);
			}
		}
		int w = area.getXSpan() * scale;
		int h = area.getZSpan() * scale + 24;
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		Graphics2D gfx = img.createGraphics();
		gfx.setColor(Color.BLACK);
		gfx.fillRect(0, 0, w, h);
		for (Voxel v : tops.values())
		{
			double f = 0.75 + Math.max(-0.25, Math.min(0.4, (v.y - sea - 8) / 120.0));
			gfx.setColor(new Color(shade(v.rgb, f)));
			gfx.fillRect((v.x - area.minX()) * scale, (v.z - area.minZ()) * scale + 24, scale, scale);
		}
		gfx.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
		gfx.setColor(Color.WHITE);
		gfx.drawString(label, 8, 18);
		gfx.dispose();
		return img;
	}

	public static void write(BufferedImage img, String name)
	{
		if (!PREVIEWS)
		{
			return;
		}
		try
		{
			File out = new File("debug/" + name + ".png");
			out.getParentFile().mkdirs();
			ImageIO.write(img, "png", out);
		}
		catch (IOException e)
		{
			throw new IllegalStateException("could not write " + name, e);
		}
	}

	//tile renders into one sheet
	public static BufferedImage sheet(List<BufferedImage> images, int cols, boolean dark)
	{
		if (!PREVIEWS)
		{
			return null;
		}
		int cw = images.stream().mapToInt(BufferedImage::getWidth).max().orElse(1);
		int ch = images.stream().mapToInt(BufferedImage::getHeight).max().orElse(1);
		int rows = (images.size() + cols - 1) / cols;
		BufferedImage out = new BufferedImage(cw * cols, ch * rows, BufferedImage.TYPE_INT_RGB);
		Graphics2D gfx = out.createGraphics();
		gfx.setColor(new Color(dark ? 0x0E0A18 : 0x9CC4E4));
		gfx.fillRect(0, 0, out.getWidth(), out.getHeight());
		for (int i = 0; i < images.size(); i++)
		{
			BufferedImage img = images.get(i);
			gfx.drawImage(img, (i % cols) * cw + (cw - img.getWidth()) / 2, (i / cols) * ch, null);
		}
		gfx.dispose();
		return out;
	}
}
