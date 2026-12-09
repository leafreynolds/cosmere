package leaf.cosmere.allomancy.client.mists;

import leaf.cosmere.allomancy.common.mists.Openness;

//byte box that follows the camera
//blocks keep their slot as it moves
public final class RingVolume
{
	@FunctionalInterface
	public interface Box
	{
		void accept(int x0, int y0, int z0, int x1, int y1, int z1);
	}

	@FunctionalInterface
	public interface Cell
	{
		byte at(int x, int y, int z);
	}

	public final int sx;
	public final int sy;
	public final int sz;
	public final byte[] data;

	private int ox;
	private int oy;
	private int oz;
	private boolean placed;

	public RingVolume(int sx, int sy, int sz)
	{
		this.sx = sx;
		this.sy = sy;
		this.sz = sz;
		data = new byte[sx * sy * sz];
	}

	public int originX()
	{
		return ox;
	}

	public int originY()
	{
		return oy;
	}

	public int originZ()
	{
		return oz;
	}

	public boolean placed()
	{
		return placed;
	}

	public void forget()
	{
		placed = false;
	}

	//slot of the origin
	public int ringX()
	{
		return Math.floorMod(ox, sx);
	}

	public int ringY()
	{
		return Math.floorMod(oy, sy);
	}

	public int ringZ()
	{
		return Math.floorMod(oz, sz);
	}

	public boolean contains(int x, int y, int z)
	{
		return x >= ox && y >= oy && z >= oz && x < ox + sx && y < oy + sy && z < oz + sz;
	}

	//world position to slot
	public int index(int x, int y, int z)
	{
		return Openness.index(Math.floorMod(x, sx), Math.floorMod(y, sy), Math.floorMod(z, sz), sx, sy);
	}

	public byte get(int x, int y, int z)
	{
		return data[index(x, y, z)];
	}

	public void set(int x, int y, int z, byte v)
	{
		data[index(x, y, z)] = v;
	}

	//world box, max exclusive
	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Cell cell)
	{
		for (int z = z0; z < z1; z++)
		{
			for (int y = y0; y < y1; y++)
			{
				for (int x = x0; x < x1; x++)
				{
					data[index(x, y, z)] = cell.at(x, y, z);
				}
			}
		}
	}

	//first place gains the whole box
	//moves gain a slab per axis
	public void moveTo(int x, int y, int z, Box gained)
	{
		if (!placed)
		{
			ox = x;
			oy = y;
			oz = z;
			placed = true;
			gained.accept(x, y, z, x + sx, y + sy, z + sz);
			return;
		}
		int px = ox;
		int py = oy;
		int pz = oz;
		ox = x;
		oy = y;
		oz = z;
		int[] d = {x - px, y - py, z - pz};
		int[] size = {sx, sy, sz};
		int[] min = {x, y, z};
		for (int axis = 0; axis < 3; axis++)
		{
			if (d[axis] == 0)
			{
				continue;
			}
			int[] lo = min.clone();
			int[] hi = {x + sx, y + sy, z + sz};
			int span = Math.min(Math.abs(d[axis]), size[axis]);
			if (d[axis] > 0)
			{
				lo[axis] = hi[axis] - span;
			}
			else
			{
				hi[axis] = lo[axis] + span;
			}
			gained.accept(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
		}
	}

	//world box to unwrapped slot boxes
	public void slotBoxes(int x0, int y0, int z0, int x1, int y1, int z1, Box slots)
	{
		int[] xs = segments(x0, x1, sx);
		int[] ys = segments(y0, y1, sy);
		int[] zs = segments(z0, z1, sz);
		for (int k = 0; k < zs.length; k += 2)
		{
			for (int j = 0; j < ys.length; j += 2)
			{
				for (int i = 0; i < xs.length; i += 2)
				{
					slots.accept(xs[i], ys[j], zs[k], xs[i + 1], ys[j + 1], zs[k + 1]);
				}
			}
		}
	}

	//one or two slot ranges
	private static int[] segments(int w0, int w1, int size)
	{
		int len = Math.min(w1 - w0, size);
		if (len >= size)
		{
			return new int[]{0, size};
		}
		int s = Math.floorMod(w0, size);
		if (s + len <= size)
		{
			return new int[]{s, s + len};
		}
		return new int[]{s, size, 0, s + len - size};
	}
}
