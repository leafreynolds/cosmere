package leaf.cosmere.sandmastery.common.utils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

//the Building power's guide: outline shapes the master builds along, and the scaffold that holds blocks onto them
public final class BuildGuide
{
	private BuildGuide()
	{
	}

	public enum Shape
	{
		CIRCLE(true), SPHERE(false), DOME(false), LINE(true), RECTANGLE(true), BOX(false), CYLINDER(false), POLYGON(true);

		private final boolean flat;

		Shape(boolean flat)
		{
			this.flat = flat;
		}

		//flat shapes can lie level or stand upright
		public boolean isFlat()
		{
			return flat;
		}
	}

	public enum Mode
	{
		SCAFFOLD, OFFHAND
	}

	// a is the radius, length or width, b the second radius or the depth, c the height. Unplaced parts have no anchor
	public record Part(Shape shape, int a, int b, int c, int sides, int rotation, boolean upright, @Nullable BlockPos anchor, Direction facing)
	{
		public static final Part DEFAULT = new Part(Shape.CIRCLE, 3, 3, 3, 6, 0, false, null, Direction.NORTH);

		public boolean placed()
		{
			return anchor != null;
		}

		public Part withShape(Shape shape)
		{
			return new Part(shape, a, b, c, sides, rotation, upright, anchor, facing);
		}

		public Part withSizes(int a, int b, int c, int sides, int rotation)
		{
			return new Part(shape, a, b, c, sides, rotation, upright, anchor, facing);
		}

		public Part withUpright(boolean upright)
		{
			return new Part(shape, a, b, c, sides, rotation, upright, anchor, facing);
		}

		public Part placedAt(@Nullable BlockPos anchor, Direction facing)
		{
			return new Part(shape, a, b, c, sides, rotation, upright, anchor, facing);
		}

		public CompoundTag save()
		{
			final CompoundTag tag = new CompoundTag();
			tag.putString("shape", shape.name());
			tag.putIntArray("sizes", new int[]{a, b, c, sides, rotation});
			tag.putBoolean("upright", upright);
			tag.putInt("facing", facing.get2DDataValue());
			if (anchor != null)
			{
				tag.put("anchor", NbtUtils.writeBlockPos(anchor));
			}
			return tag;
		}

		public static Part load(CompoundTag tag)
		{
			Shape shape;
			try
			{
				shape = Shape.valueOf(tag.getString("shape"));
			}
			catch (IllegalArgumentException e)
			{
				shape = Shape.CIRCLE;
			}
			final int[] sizes = tag.getIntArray("sizes");
			final int[] s = sizes.length == 5 ? sizes : new int[]{3, 3, 3, 6, 0};
			final BlockPos anchor = NbtUtils.readBlockPos(tag, "anchor").orElse(null);
			return new Part(shape, s[0], s[1], s[2], s[3], s[4], tag.getBoolean("upright"), anchor, Direction.from2DDataValue(tag.getInt("facing")));
		}
	}

	// the guide is bound to the dimension its parts were placed in
	public record Guide(List<Part> parts, int selected, Mode mode, @Nullable ResourceLocation dimension)
	{
		public static final Guide EMPTY = new Guide(List.of(), 0, Mode.SCAFFOLD, null);

		public boolean anyPlaced()
		{
			return parts.stream().anyMatch(Part::placed);
		}

		@Nullable
		public Part selectedPart()
		{
			return selected >= 0 && selected < parts.size() ? parts.get(selected) : null;
		}

		public Guide withParts(List<Part> parts, int selected)
		{
			return new Guide(List.copyOf(parts), selected, mode, dimension);
		}

		public Guide withMode(Mode mode)
		{
			return new Guide(parts, selected, mode, dimension);
		}

		public Guide withDimension(@Nullable ResourceLocation dimension)
		{
			return new Guide(parts, selected, mode, dimension);
		}

		public CompoundTag save()
		{
			final CompoundTag tag = new CompoundTag();
			final ListTag list = new ListTag();
			parts.forEach(part -> list.add(part.save()));
			tag.put("parts", list);
			tag.putInt("selected", selected);
			tag.putString("mode", mode.name());
			if (dimension != null)
			{
				tag.putString("dimension", dimension.toString());
			}
			return tag;
		}

		public static Guide load(CompoundTag tag)
		{
			final List<Part> parts = new ArrayList<>();
			for (Tag part : tag.getList("parts", Tag.TAG_COMPOUND))
			{
				parts.add(Part.load((CompoundTag) part));
			}
			final Mode mode = "OFFHAND".equals(tag.getString("mode")) ? Mode.OFFHAND : Mode.SCAFFOLD;
			final ResourceLocation dimension = tag.contains("dimension") ? ResourceLocation.tryParse(tag.getString("dimension")) : null;
			return new Guide(List.copyOf(parts), tag.getInt("selected"), mode, dimension);
		}
	}

	// ---- what ribbons allow ----

	public static int maxParts(int ribbons)
	{
		return Math.max(1, ribbons + 1);
	}

	public static int maxSize(int ribbons)
	{
		return 4 + 4 * Math.max(0, ribbons);
	}

	public static int maxCells(int ribbons)
	{
		return 1024 + 512 * Math.max(0, ribbons);
	}

	//the guide cut down to what these ribbons allow: part count, sizes, and parts shrunk until the cells fit
	public static Guide clamp(Guide guide, int ribbons)
	{
		final int max = maxSize(ribbons);
		final List<Part> parts = new ArrayList<>();
		int cellsLeft = maxCells(ribbons);
		for (Part part : guide.parts())
		{
			if (parts.size() >= maxParts(ribbons))
			{
				break;
			}
			Part clamped = new Part(part.shape(), Mth.clamp(part.a(), 1, max), Mth.clamp(part.b(), 1, max), Mth.clamp(part.c(), 1, max),
					Mth.clamp(part.sides(), 3, 12), Math.floorMod(part.rotation(), 360), part.upright(), part.anchor(),
					part.facing().getAxis().isHorizontal() ? part.facing() : Direction.NORTH);
			int count = cells(clamped.placedAt(BlockPos.ZERO, clamped.facing())).size();
			while (count > cellsLeft && Math.max(clamped.a(), Math.max(clamped.b(), clamped.c())) > 1)
			{
				clamped = clamped.withSizes(Math.max(1, clamped.a() - 1), Math.max(1, clamped.b() - 1), Math.max(1, clamped.c() - 1), clamped.sides(), clamped.rotation());
				count = cells(clamped.placedAt(BlockPos.ZERO, clamped.facing())).size();
			}
			if (count > cellsLeft)
			{
				break;
			}
			cellsLeft -= count;
			parts.add(clamped);
		}
		return new Guide(List.copyOf(parts), Mth.clamp(guide.selected(), 0, Math.max(0, parts.size() - 1)), guide.mode(), guide.dimension());
	}

	// ---- cells ----

	//every placed part's outline cells together
	public static Set<BlockPos> cells(List<Part> parts)
	{
		final Set<BlockPos> all = new LinkedHashSet<>();
		parts.forEach(part -> all.addAll(cells(part)));
		return all;
	}

	public static Set<BlockPos> cells(Part part)
	{
		final Set<BlockPos> out = new LinkedHashSet<>();
		if (!part.placed())
		{
			return out;
		}
		final BlockPos origin = part.anchor();
		final Direction forward = part.facing();
		final Direction right = forward.getClockWise();

		if (part.shape().isFlat())
		{
			//flat shapes are drawn on their own two axes, then lie level or stand upright on the anchor
			final List<int[]> flat = flatCells(part);
			final int lowest = flat.stream().mapToInt(uv -> uv[1]).min().orElse(0);
			for (int[] uv : flat)
			{
				final BlockPos across = origin.relative(right, uv[0]);
				out.add(part.upright() ? across.above(uv[1] - lowest) : across.relative(forward, uv[1]));
			}
			return out;
		}

		switch (part.shape())
		{
			case SPHERE, DOME ->
			{
				final int r = part.a();
				final boolean dome = part.shape() == Shape.DOME;
				for (int x = -r; x <= r; x++)
				{
					for (int y = dome ? 0 : -r; y <= r; y++)
					{
						for (int z = -r; z <= r; z++)
						{
							if (onSphereShell(x, y, z, r))
							{
								//a sphere sits on the anchor, a dome's base is at it
								out.add(origin.offset(x, dome ? y : y + r, z));
							}
						}
					}
				}
			}
			case BOX ->
			{
				final int w = part.a(), d = part.b(), h = part.c();
				for (int i = 0; i < w; i++)
				{
					for (int j = 0; j < h; j++)
					{
						for (int k = 0; k < d; k++)
						{
							if (i == 0 || i == w - 1 || j == 0 || j == h - 1 || k == 0 || k == d - 1)
							{
								out.add(origin.relative(right, i - w / 2).above(j).relative(forward, k - d / 2));
							}
						}
					}
				}
			}
			case CYLINDER ->
			{
				final List<int[]> ring = ellipseOutline(part.a(), part.a());
				for (int y = 0; y < part.c(); y++)
				{
					for (int[] uv : ring)
					{
						out.add(origin.relative(right, uv[0]).relative(forward, uv[1]).above(y));
					}
				}
			}
			default ->
			{
			}
		}
		return out;
	}

	private static List<int[]> flatCells(Part part)
	{
		return switch (part.shape())
		{
			case CIRCLE -> ellipseOutline(part.a(), part.b());
			case LINE ->
			{
				final List<int[]> line = new ArrayList<>();
				for (int v = 0; v < part.a(); v++)
				{
					line.add(new int[]{0, v});
				}
				yield line;
			}
			case RECTANGLE ->
			{
				final List<int[]> rect = new ArrayList<>();
				final int w = part.a(), d = part.b();
				for (int i = 0; i < w; i++)
				{
					for (int k = 0; k < d; k++)
					{
						if (i == 0 || i == w - 1 || k == 0 || k == d - 1)
						{
							rect.add(new int[]{i - w / 2, k - d / 2});
						}
					}
				}
				yield rect;
			}
			case POLYGON -> polygonOutline(part.sides(), part.a(), part.rotation());
			default -> List.of();
		};
	}

	private static boolean insideEllipse(int u, int v, int ru, int rv)
	{
		final double a = u / (ru + 0.5);
		final double b = v / (rv + 0.5);
		return a * a + b * b <= 1;
	}

	//the cells inside the ellipse that touch its outside, which gives a ring with no gaps
	private static List<int[]> ellipseOutline(int ru, int rv)
	{
		final List<int[]> ring = new ArrayList<>();
		for (int u = -ru; u <= ru; u++)
		{
			for (int v = -rv; v <= rv; v++)
			{
				if (insideEllipse(u, v, ru, rv) && (!insideEllipse(u + 1, v, ru, rv) || !insideEllipse(u - 1, v, ru, rv) || !insideEllipse(u, v + 1, ru, rv) || !insideEllipse(u, v - 1, ru, rv)))
				{
					ring.add(new int[]{u, v});
				}
			}
		}
		return ring;
	}

	private static boolean insideSphere(int x, int y, int z, int r)
	{
		return x * x + y * y + z * z <= (r + 0.5) * (r + 0.5);
	}

	private static boolean onSphereShell(int x, int y, int z, int r)
	{
		return insideSphere(x, y, z, r)
				&& (!insideSphere(x + 1, y, z, r) || !insideSphere(x - 1, y, z, r) || !insideSphere(x, y + 1, z, r)
				|| !insideSphere(x, y - 1, z, r) || !insideSphere(x, y, z + 1, r) || !insideSphere(x, y, z - 1, r));
	}

	//corners on a circle of the given radius, joined by straight lines
	public static List<int[]> polygonCorners(int sides, int radius, int rotationDegrees)
	{
		final List<int[]> corners = new ArrayList<>();
		for (int k = 0; k < sides; k++)
		{
			final double angle = Math.toRadians(rotationDegrees + 360.0 * k / sides);
			corners.add(new int[]{(int) Math.round(radius * Math.cos(angle)), (int) Math.round(radius * Math.sin(angle))});
		}
		return corners;
	}

	private static List<int[]> polygonOutline(int sides, int radius, int rotationDegrees)
	{
		final List<int[]> corners = polygonCorners(sides, radius, rotationDegrees);
		final Set<Long> seen = new LinkedHashSet<>();
		final List<int[]> outline = new ArrayList<>();
		for (int k = 0; k < corners.size(); k++)
		{
			final int[] from = corners.get(k);
			final int[] to = corners.get((k + 1) % corners.size());
			//Bresenham between neighbouring corners
			int u = from[0], v = from[1];
			final int du = Math.abs(to[0] - u), dv = -Math.abs(to[1] - v);
			final int su = u < to[0] ? 1 : -1, sv = v < to[1] ? 1 : -1;
			int error = du + dv;
			while (true)
			{
				if (seen.add(((long) u << 32) | (v & 0xFFFFFFFFL)))
				{
					outline.add(new int[]{u, v});
				}
				if (u == to[0] && v == to[1])
				{
					break;
				}
				final int doubled = 2 * error;
				if (doubled >= dv)
				{
					error += dv;
					u += su;
				}
				if (doubled <= du)
				{
					error += du;
					v += sv;
				}
			}
		}
		return outline;
	}

	// ---- scaffold ----

	// temporary sand beside the guide, never in it, so a block placed against the scaffold lands on the outline.
	// under each cell where that's free, otherwise a step toward the cell's own part centre, otherwise any free side
	public static Set<BlockPos> scaffold(List<Part> parts)
	{
		final Set<BlockPos> guide = cells(parts);
		final Set<BlockPos> scaffold = new LinkedHashSet<>();
		for (Part part : parts)
		{
			final Set<BlockPos> own = cells(part);
			if (own.isEmpty())
			{
				continue;
			}
			final double cx = own.stream().mapToInt(BlockPos::getX).average().orElse(0);
			final double cy = own.stream().mapToInt(BlockPos::getY).average().orElse(0);
			final double cz = own.stream().mapToInt(BlockPos::getZ).average().orElse(0);
			for (BlockPos cell : own)
			{
				BlockPos spot = cell.below();
				if (guide.contains(spot))
				{
					spot = towardCentre(cell, cx, cy, cz);
				}
				if (guide.contains(spot))
				{
					spot = null;
					for (Direction side : Direction.values())
					{
						if (!guide.contains(cell.relative(side)))
						{
							spot = cell.relative(side);
							break;
						}
					}
				}
				if (spot != null)
				{
					scaffold.add(spot);
				}
			}
		}
		return scaffold;
	}

	private static BlockPos towardCentre(BlockPos cell, double cx, double cy, double cz)
	{
		final double dx = cx - cell.getX(), dy = cy - cell.getY(), dz = cz - cell.getZ();
		if (Math.abs(dx) >= Math.abs(dz) && Math.abs(dx) >= Math.abs(dy))
		{
			return cell.offset((int) Math.signum(dx), 0, 0);
		}
		if (Math.abs(dz) >= Math.abs(dy))
		{
			return cell.offset(0, 0, (int) Math.signum(dz));
		}
		return cell.offset(0, (int) Math.signum(dy), 0);
	}
}
