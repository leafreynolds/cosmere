/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import leaf.cosmere.surgebinding.common.worldgen.RosharMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

//shared by both realms
public final class OathgateSites
{
	//tower's flat face looks stormward
	public static final int RING_OFFSET = 265;
	//urithiru gates make a u open to the tower
	public static final int GATE_PITCH = 100;
	//from shallan's plan
	public static final int TOWER_FRONT = 260;
	//in pitches
	private static final double COLUMN = 1.625;
	//ramp tips reach the last row's edge
	private static final double FAR_ROW = 4.0;
	private static final double FAR_SIDE = 0.53;
	//down the left column, back up the right
	public static final List<String> U_ORDER = List.of("panatham", "rall_elorim", "shin_kak_nish", "akinah",
			"azimir", "thaylen_city", "narak", "kholinar", "vedenar", "kurth");
	public static final int TOWER_CLEARANCE = 44;
	private static final double FRONT = 0;
	public static final List<String> CITIES = List.of("kholinar", "narak", "thaylen_city", "vedenar", "azimir",
			"akinah", "rall_elorim", "kurth", "panatham", "shin_kak_nish");
	public static final String URITHIRU = "urithiru";
	//canon order round the control room wall
	public static final List<String> LOCATIONS = List.of("kholinar", "narak", "thaylen_city", "vedenar",
			"azimir", "akinah", "rall_elorim", "kurth", "panatham", "shin_kak_nish", URITHIRU);

	public record Site(String name, int x, int z)
	{
		public ChunkPos chunk()
		{
			return new ChunkPos(new BlockPos(x, 0, z));
		}
	}

	private static final class Lazy
	{
		private static final List<Site> CITIES = buildCities();
		private static final List<Site> URITHIRU = buildUrithiru();
		private static final Map<Long, Site> CITY_CHUNKS = byChunk(CITIES);
		private static final Map<Long, Site> URITHIRU_CHUNKS = byChunk(URITHIRU);
	}

	private OathgateSites()
	{
	}

	public static List<Site> cities()
	{
		return Lazy.CITIES;
	}

	public static List<Site> urithiru()
	{
		return Lazy.URITHIRU;
	}

	public static List<Site> sites(OathgateKind kind)
	{
		return kind.urithiru() ? urithiru() : cities();
	}

	public static Optional<Site> at(OathgateKind kind, int chunkX, int chunkZ)
	{
		Map<Long, Site> chunks = kind.urithiru() ? Lazy.URITHIRU_CHUNKS : Lazy.CITY_CHUNKS;
		return Optional.ofNullable(chunks.get(ChunkPos.asLong(chunkX, chunkZ)));
	}

	public static BlockPos tower()
	{
		return RosharMap.get().urithiruSite();
	}

	public static BlockPos ringCentre()
	{
		BlockPos tower = tower();
		return new BlockPos(tower.getX() + (int) Math.round(Math.cos(FRONT) * RING_OFFSET), 0,
				tower.getZ() + (int) Math.round(Math.sin(FRONT) * RING_OFFSET));
	}

	public static Optional<Site> near(int x, int z, int within)
	{
		Site best = null;
		long bestDist = (long) within * within;
		for (List<Site> list : List.of(cities(), urithiru()))
		{
			for (Site s : list)
			{
				long dx = s.x() - x;
				long dz = s.z() - z;
				long d = dx * dx + dz * dz;
				if (d <= bestDist)
				{
					bestDist = d;
					best = s;
				}
			}
		}
		return Optional.ofNullable(best);
	}

	public static boolean isUrithiru(Site site)
	{
		return site.name().startsWith("urithiru_");
	}

	public static Site pairOf(Site site)
	{
		if (isUrithiru(site))
		{
			String city = site.name().substring("urithiru_".length());
			return cities().stream().filter(s -> s.name().equals(city)).findFirst().orElseThrow();
		}
		String platform = "urithiru_" + site.name();
		return urithiru().stream().filter(s -> s.name().equals(platform)).findFirst().orElseThrow();
	}

	//urithiru counts as one location
	public static String location(Site site)
	{
		return isUrithiru(site) ? URITHIRU : site.name();
	}

	public static Optional<Site> destination(Site from, String target)
	{
		if (target.equals(URITHIRU))
		{
			return isUrithiru(from) ? Optional.empty() : Optional.of(pairOf(from));
		}
		return cities().stream().filter(s -> s.name().equals(target)).findFirst();
	}

	public static float outward(Site site)
	{
		BlockPos centre = plaza();
		return (float) Math.atan2(site.z() - centre.getZ(), site.x() - centre.getX());
	}

	private static double firstRow()
	{
		double side = COLUMN * GATE_PITCH;
		double reach = TOWER_FRONT + OathgatePlatform.RADIUS;
		return Math.sqrt(reach * reach - side * side);
	}

	public static BlockPos plaza()
	{
		return fromTower(firstRow() + 1.5 * GATE_PITCH, 0);
	}

	private static BlockPos fromTower(double out, double left)
	{
		BlockPos tower = tower();
		double x = Math.cos(FRONT) * out - Math.sin(FRONT) * left;
		double z = Math.sin(FRONT) * out + Math.cos(FRONT) * left;
		return new BlockPos(tower.getX() + (int) Math.round(x), 0, tower.getZ() + (int) Math.round(z));
	}

	private static List<Site> buildCities()
	{
		Map<String, BlockPos> physical = RosharMap.get().physicalSites();
		List<Site> out = new ArrayList<>();
		for (String city : CITIES)
		{
			//narak's gate has its own plateau
			BlockPos p = city.equals("narak") ? RosharMap.get().narakGateSite() : physical.get(city);
			if (p == null)
			{
				throw new IllegalStateException("roshar map has no site for the " + city + " oathgate");
			}
			out.add(new Site(city, p.getX(), p.getZ()));
		}
		return Collections.unmodifiableList(out);
	}

	private static List<Site> buildUrithiru()
	{
		double[][] slots = {{0, COLUMN}, {1, COLUMN}, {2, COLUMN}, {3, COLUMN}, {FAR_ROW, FAR_SIDE},
				{FAR_ROW, -FAR_SIDE}, {3, -COLUMN}, {2, -COLUMN}, {1, -COLUMN}, {0, -COLUMN}};
		double first = firstRow();
		List<Site> out = new ArrayList<>();
		for (int i = 0; i < slots.length; i++)
		{
			BlockPos p = fromTower(first + slots[i][0] * GATE_PITCH, slots[i][1] * GATE_PITCH);
			out.add(new Site("urithiru_" + U_ORDER.get(i), p.getX(), p.getZ()));
		}
		return Collections.unmodifiableList(out);
	}

	private static Map<Long, Site> byChunk(List<Site> sites)
	{
		Map<Long, Site> out = new HashMap<>();
		for (Site s : sites)
		{
			if (out.put(s.chunk().toLong(), s) != null)
			{
				throw new IllegalStateException("two oathgates share chunk " + s.chunk());
			}
		}
		return Collections.unmodifiableMap(out);
	}
}
