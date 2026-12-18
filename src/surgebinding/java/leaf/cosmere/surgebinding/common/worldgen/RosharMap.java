/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import leaf.cosmere.api.CosmereAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

//height.png red is solid, green shells, blue rivers
public final class RosharMap
{
	public static final int BLOCKS_PER_PIXEL = 32;
	private static final String PATH = "/data/surgebinding/worldgen/roshar_map/regions.png";
	private static final String HEIGHT_PATH = "/data/surgebinding/worldgen/roshar_map/height.png";
	private static final String SITES_PATH = "/data/surgebinding/worldgen/roshar_map/sites.json";

	private static final float INLAND_PIXELS = 22.5f;
	private static final float MOUNTAIN_INLAND_PIXELS = 7.5f;
	private static final float OCEAN_PIXELS = 12.5f;
	private static final int EROSION_BLUR = 10;
	private static final int SHATTERED_BLUR = 6;
	private static final int LAKE_BLUR = 2;

	private static final float OUTSIDE_CONTINENTS = -1f;
	private static final float OUTSIDE_EROSION = 0.4f;

	private static final float REEF_CONTINENTS = -0.215f;
	//open reef sinks so noise never lifts it dry
	private static final float REEF_SINK = 0.04f;
	private static final float REEF_SHORE = 2f;
	private static final float REEF_FLOOR = -0.35f;
	//shadesmar's flip lifts this to land
	private static final float SHALLOWS_CONTINENTS = -0.25f;
	private static final float THICK_EROSION = 0.28f;

	private static final SimplexNoise WARP_X = new SimplexNoise(new XoroshiroRandomSource(0x524F534841524CL));
	private static final SimplexNoise WARP_Z = new SimplexNoise(new XoroshiroRandomSource(0x55524954484952L));
	private static final double WARP_BROAD = 6.0;
	private static final double WARP_BROAD_PERIOD = 64.0;
	private static final double WARP_FINE = 1.5;
	private static final double WARP_FINE_PERIOD = 12.0;

	private static final float MOUNTAIN_EROSION = -0.55f;
	private static final float MOUNTAIN_RAMP = 0.35f;

	//shinovar's coast is a mountain range
	private static final float SHIN_COAST = 2.0f;
	private static final float SHIN_COAST_PIXELS = 8f;
	private static final int SHIN_COAST_BLUR = 2;

	private static final SimplexNoise ISLES = new SimplexNoise(new XoroshiroRandomSource(0x5245534849L));
	private static final double ISLES_PERIOD = 9;
	private static final double ISLES_FINE_PERIOD = 3;
	private static final double ISLES_FINE = 0.3;
	private static final double ISLES_SEA = -0.05;
	//named places keep their ground
	private static final int ISLES_KEEP = 5;

	private static final RosharRegion[] REGIONS = RosharRegion.values();

	private final int width;
	private final int height;
	private final byte[] regions;
	private final float[] continents;
	private final float[] erosion;
	private final Mask shattered;
	private final Mask lake;
	private final float[] river;
	private final Map<String, BlockPos> physicalSites;
	private final Map<String, BlockPos> cognitiveSites;
	private final BlockPos urithiru;
	private final BlockPos narak;
	//east rim has no craters or crescents
	private final int shatteredRadius;
	private final List<BlockPos> warcamps;

	private static final class Lazy
	{
		private static final RosharMap INSTANCE = load();
	}

	public static RosharMap get()
	{
		return Lazy.INSTANCE;
	}

	private RosharMap(int width, int height, byte[] regions, float[] thickness, boolean[] reef, float[] river,
	                  Map<String, BlockPos> physicalSites, Map<String, BlockPos> cognitiveSites)
	{
		this.width = width;
		this.height = height;
		this.regions = regions;
		this.river = river;
		this.physicalSites = physicalSites;
		this.cognitiveSites = cognitiveSites;
		float[] toWater = distanceTo(waterMask());
		this.continents = buildContinents(reef, toWater);
		this.erosion = buildErosion(thickness, toWater);
		this.urithiru = physicalSites.containsKey("urithiru")
		                ? physicalSites.get("urithiru")
		                : deepestPoint(RosharRegion.URITHIRU);
		this.narak = physicalSites.containsKey("narak")
		             ? physicalSites.get("narak")
		             : deepestPoint(RosharRegion.SHATTERED_PLAINS);
		this.shattered = buildMask(RosharRegion.SHATTERED_PLAINS, SHATTERED_BLUR);
		this.lake = buildMask(RosharRegion.PURELAKE, LAKE_BLUR);
		int east = 0;
		for (int i = 0; i < regions.length; i++)
		{
			if (region(i) == RosharRegion.SHATTERED_PLAINS)
			{
				east = Math.max(east, i % width);
			}
		}
		this.shatteredRadius = Math.max(1, toBlockX(east) - narak.getX());
		this.warcamps = physicalSites.entrySet().stream()
				.filter(e -> e.getKey().startsWith("warcamp_"))
				.map(Map.Entry::getValue)
				.toList();
	}

	private static Map<String, BlockPos> readSites(JsonObject root, String realm)
	{
		Map<String, BlockPos> out = new LinkedHashMap<>();
		JsonElement table = root.get(realm);
		if (table == null)
		{
			return Map.of();
		}
		for (Map.Entry<String, JsonElement> e : table.getAsJsonObject().entrySet())
		{
			JsonObject p = e.getValue().getAsJsonObject();
			out.put(e.getKey(), new BlockPos(p.get("x").getAsInt(), 0, p.get("z").getAsInt()));
		}
		return Collections.unmodifiableMap(out);
	}

	private static JsonObject readJson(String path) throws IOException
	{
		try (InputStream in = RosharMap.class.getResourceAsStream(path))
		{
			if (in == null)
			{
				throw new IllegalStateException("missing roshar map " + path);
			}
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	private static BufferedImage read(String path) throws IOException
	{
		try (InputStream in = RosharMap.class.getResourceAsStream(path))
		{
			if (in == null)
			{
				throw new IllegalStateException("missing roshar map " + path);
			}
			return ImageIO.read(in);
		}
	}

	private static RosharMap load()
	{
		try
		{
			BufferedImage img = read(PATH);
			BufferedImage heights = read(HEIGHT_PATH);
			int w = img.getWidth();
			int h = img.getHeight();
			if (heights.getWidth() != w || heights.getHeight() != h)
			{
				throw new IllegalStateException("roshar height map does not match the region map");
			}
			byte[] regions = new byte[w * h];
			float[] thickness = new float[w * h];
			boolean[] reef = new boolean[w * h];
			float[] river = new float[w * h];
			Map<Integer, RosharRegion> cache = new HashMap<>();
			int[] row = new int[w];
			int[] hrow = new int[w];
			for (int z = 0; z < h; z++)
			{
				img.getRGB(0, z, w, 1, row, 0, w);
				heights.getRGB(0, z, w, 1, hrow, 0, w);
				for (int x = 0; x < w; x++)
				{
					int i = z * w + x;
					RosharRegion region = cache.computeIfAbsent(row[x] & 0xFFFFFF, RosharRegion::nearest);
					regions[i] = (byte) region.ordinal();
					thickness[i] = ((hrow[x] >> 16) & 0xFF) / 255f;
					reef[i] = ((hrow[x] >> 8) & 0xFF) > 127;
					river[i] = (hrow[x] & 0xFF) / 255f;
				}
			}
			JsonObject sites = readJson(SITES_PATH);
			Map<String, BlockPos> physical = readSites(sites, "physical");
			breakIsles(regions, w, h, physical.values());
			RosharMap map = new RosharMap(w, h, regions, thickness, reef, river,
					physical, readSites(sites, "cognitive"));
			CosmereAPI.logger.info("Loaded roshar map {}x{}, urithiru at {}, narak at {}", w, h, map.urithiru, map.narak);
			return map;
		}
		catch (IOException e)
		{
			throw new IllegalStateException("failed to read roshar map", e);
		}
	}

	private static void breakIsles(byte[] regions, int w, int h, Collection<BlockPos> sites)
	{
		byte isles = (byte) RosharRegion.RESHI_ISLES.ordinal();
		byte sea = (byte) RosharRegion.RESHI_SEA.ordinal();
		List<int[]> keep = sites.stream()
				.map(p -> new int[]{p.getX() / BLOCKS_PER_PIXEL + w / 2, p.getZ() / BLOCKS_PER_PIXEL + h / 2})
				.toList();
		for (int i = 0; i < regions.length; i++)
		{
			if (regions[i] != isles)
			{
				continue;
			}
			int x = i % w;
			int z = i / w;
			double v = (1 - ISLES_FINE) * ISLES.getValue(x / ISLES_PERIOD, z / ISLES_PERIOD)
					+ ISLES_FINE * ISLES.getValue(x / ISLES_FINE_PERIOD + 40, z / ISLES_FINE_PERIOD);
			if (v < ISLES_SEA && keep.stream().noneMatch(k ->
					Math.abs(k[0] - x) <= ISLES_KEEP && Math.abs(k[1] - z) <= ISLES_KEEP))
			{
				regions[i] = sea;
			}
		}
	}

	public int width()
	{
		return width;
	}

	public int height()
	{
		return height;
	}

	//y unset
	public Map<String, BlockPos> physicalSites()
	{
		return physicalSites;
	}

	//y unset
	public Map<String, BlockPos> cognitiveSites()
	{
		return cognitiveSites;
	}

	//y unset
	public BlockPos urithiruSite()
	{
		return urithiru;
	}

	//y unset
	public BlockPos narakSite()
	{
		return narak;
	}

	public BlockPos narakGateSite()
	{
		return physicalSites.getOrDefault("narak_oathgate", narak);
	}

	//null when sites.json leaves it out
	public BlockPos towerSite()
	{
		return physicalSites.get("the_tower");
	}

	//1 on a river, 0 further out
	public double river(int blockX, int blockZ)
	{
		return sample(river, blockX, blockZ, 0f);
	}

	public int shatteredRadius()
	{
		return shatteredRadius;
	}

	//north to south, y unset
	public List<BlockPos> warcamps()
	{
		return warcamps;
	}

	public double shattered(int blockX, int blockZ)
	{
		return shattered.sample(blockX, blockZ);
	}

	public double lake(int blockX, int blockZ)
	{
		return lake.sample(blockX, blockZ);
	}

	private RosharRegion region(int i)
	{
		return REGIONS[regions[i]];
	}

	private static double warp(SimplexNoise noise, double px, double pz)
	{
		return WARP_BROAD * noise.getValue(px / WARP_BROAD_PERIOD, pz / WARP_BROAD_PERIOD)
				+ WARP_FINE * noise.getValue(px / WARP_FINE_PERIOD + 31.7, pz / WARP_FINE_PERIOD - 17.3);
	}

	private double warpedX(double px, double pz)
	{
		return px + warp(WARP_X, px, pz);
	}

	private double warpedZ(double px, double pz)
	{
		return pz + warp(WARP_Z, px, pz);
	}

	public RosharRegion regionAt(int blockX, int blockZ)
	{
		double fx = toPixelX(blockX);
		double fz = toPixelZ(blockZ);
		int px = Mth.floor(warpedX(fx, fz) + 0.5);
		int pz = Mth.floor(warpedZ(fx, fz) + 0.5);
		if (px < 0 || pz < 0 || px >= width || pz >= height)
		{
			return RosharRegion.OCEAN;
		}
		return region(pz * width + px);
	}

	//min x, min z, max x, max z unwarped, null when absent
	public int[] blockBounds(RosharRegion region)
	{
		byte want = (byte) region.ordinal();
		int minX = Integer.MAX_VALUE;
		int minZ = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int maxZ = Integer.MIN_VALUE;
		for (int i = 0; i < regions.length; i++)
		{
			if (regions[i] == want)
			{
				minX = Math.min(minX, i % width);
				maxX = Math.max(maxX, i % width);
				minZ = Math.min(minZ, i / width);
				maxZ = Math.max(maxZ, i / width);
			}
		}
		if (minX > maxX)
		{
			return null;
		}
		return new int[]{toBlockX(minX), toBlockZ(minZ), toBlockX(maxX), toBlockZ(maxZ)};
	}

	public double continents(int blockX, int blockZ)
	{
		return sample(continents, blockX, blockZ, OUTSIDE_CONTINENTS);
	}

	public double erosion(int blockX, int blockZ)
	{
		return sample(erosion, blockX, blockZ, OUTSIDE_EROSION);
	}

	public double mountain(int blockX, int blockZ)
	{
		return Mth.clamp((MOUNTAIN_EROSION - erosion(blockX, blockZ)) / MOUNTAIN_RAMP, 0, 1);
	}

	public int toBlockX(int pixelX)
	{
		return (pixelX - width / 2) * BLOCKS_PER_PIXEL;
	}

	public int toBlockZ(int pixelZ)
	{
		return (pixelZ - height / 2) * BLOCKS_PER_PIXEL;
	}

	private double toPixelX(int blockX)
	{
		return blockX / (double) BLOCKS_PER_PIXEL + width / 2.0 - 0.5;
	}

	private double toPixelZ(int blockZ)
	{
		return blockZ / (double) BLOCKS_PER_PIXEL + height / 2.0 - 0.5;
	}

	private double sample(float[] field, int blockX, int blockZ, float outside)
	{
		double rx = toPixelX(blockX);
		double rz = toPixelZ(blockZ);
		double fx = warpedX(rx, rz);
		double fz = warpedZ(rx, rz);
		int x0 = Mth.floor(fx);
		int z0 = Mth.floor(fz);
		double tx = fx - x0;
		double tz = fz - z0;
		return Mth.lerp2(tx, tz,
				at(field, x0, z0, outside),
				at(field, x0 + 1, z0, outside),
				at(field, x0, z0 + 1, outside),
				at(field, x0 + 1, z0 + 1, outside));
	}

	private float at(float[] field, int x, int z, float outside)
	{
		if (x < 0 || z < 0 || x >= width || z >= height)
		{
			return outside;
		}
		return field[z * width + x];
	}

	private boolean[] waterMask()
	{
		boolean[] water = new boolean[regions.length];
		for (int i = 0; i < regions.length; i++)
		{
			water[i] = region(i).isWater();
		}
		return water;
	}

	private float[] buildContinents(boolean[] reef, float[] toWater)
	{
		boolean[] land = new boolean[regions.length];
		for (int i = 0; i < regions.length; i++)
		{
			land[i] = !region(i).isWater();
		}
		float[] toLand = distanceTo(land);

		float[] out = new float[regions.length];
		for (int i = 0; i < regions.length; i++)
		{
			RosharRegion region = region(i);
			out[i] = switch (region.water())
			{
				case NONE ->
				{
					float inland = region.mountain() ? MOUNTAIN_INLAND_PIXELS : INLAND_PIXELS;
					float t = Math.min(toWater[i] / inland, 1f);
					yield -0.16f + 0.7f * (1f - (1f - t) * (1f - t));
				}
				case OCEAN -> reef[i]
				              ? reefDepth(toLand[i])
				              : -0.2f - 0.8f * Math.min(toLand[i] / OCEAN_PIXELS, 1f);
				case SEA -> reef[i]
				            ? reefDepth(toLand[i])
				            : -0.2f - 0.3f * Math.min(toLand[i] / OCEAN_PIXELS, 1f);
				//only picks biomes, RosharRivers sets the lake bed
				case LAKE -> -0.175f;
				case SHALLOWS -> SHALLOWS_CONTINENTS;
			};
		}
		return boxBlur(out, 1, 1);
	}

	private static float reefDepth(float toLand)
	{
		return Math.max(REEF_FLOOR, REEF_CONTINENTS - REEF_SINK * Math.max(0f, toLand - REEF_SHORE));
	}

	private float[] buildErosion(float[] thickness, float[] toWater)
	{
		float[] out = new float[regions.length];
		float[] ridge = new float[regions.length];
		for (int i = 0; i < regions.length; i++)
		{
			out[i] = region(i).erosion() - THICK_EROSION * thickness[i];
			if (region(i) == RosharRegion.SHINOVAR)
			{
				ridge[i] = Math.max(0f, 1f - toWater[i] / SHIN_COAST_PIXELS);
			}
		}
		out = boxBlur(out, EROSION_BLUR, 2);
		//after the wide blur so it isn't flattened
		ridge = boxBlur(ridge, SHIN_COAST_BLUR, 2);
		for (int i = 0; i < out.length; i++)
		{
			out[i] -= SHIN_COAST * ridge[i];
		}
		return out;
	}

	private Mask buildMask(RosharRegion target, int blur)
	{
		float[] inside = new float[regions.length];
		for (int i = 0; i < regions.length; i++)
		{
			inside[i] = region(i) == target ? 1f : 0f;
		}
		float[] blurred = boxBlur(inside, blur, 2);
		byte[] out = new byte[regions.length];
		int minX = width;
		int maxX = -1;
		int minZ = height;
		int maxZ = -1;
		for (int i = 0; i < regions.length; i++)
		{
			out[i] = (byte) Math.round(Mth.clamp(blurred[i], 0f, 1f) * 255);
			if (out[i] != 0)
			{
				minX = Math.min(minX, i % width);
				maxX = Math.max(maxX, i % width);
				minZ = Math.min(minZ, i / width);
				maxZ = Math.max(maxZ, i / width);
			}
		}
		//simplex overshoots 1 a little
		double reach = WARP_BROAD + WARP_FINE + 2;
		return new Mask(out, minX - reach, maxX + 1 + reach, minZ - reach, maxZ + 1 + reach);
	}

	//far columns skip the warp
	private final class Mask
	{
		private final byte[] data;
		private final double minX;
		private final double maxX;
		private final double minZ;
		private final double maxZ;

		private Mask(byte[] data, double minX, double maxX, double minZ, double maxZ)
		{
			this.data = data;
			this.minX = minX;
			this.maxX = maxX;
			this.minZ = minZ;
			this.maxZ = maxZ;
		}

		private double sample(int blockX, int blockZ)
		{
			double rx = toPixelX(blockX);
			double rz = toPixelZ(blockZ);
			if (rx < minX || rx > maxX || rz < minZ || rz > maxZ)
			{
				return 0;
			}
			double fx = warpedX(rx, rz);
			double fz = warpedZ(rx, rz);
			int x0 = Mth.floor(fx);
			int z0 = Mth.floor(fz);
			return Mth.lerp2(fx - x0, fz - z0, at(x0, z0), at(x0 + 1, z0), at(x0, z0 + 1), at(x0 + 1, z0 + 1));
		}

		private double at(int x, int z)
		{
			if (x < 0 || z < 0 || x >= width || z >= height)
			{
				return 0;
			}
			return (data[z * width + x] & 0xFF) / 255.0;
		}
	}

	private BlockPos deepestPoint(RosharRegion target)
	{
		boolean[] outside = new boolean[regions.length];
		for (int i = 0; i < regions.length; i++)
		{
			outside[i] = region(i) != target;
		}
		float[] depth = distanceTo(outside);
		int best = 0;
		for (int i = 1; i < depth.length; i++)
		{
			if (depth[i] > depth[best])
			{
				best = i;
			}
		}
		return new BlockPos(toBlockX(best % width), 0, toBlockZ(best / width));
	}

	//two pass chamfer distance
	private float[] distanceTo(boolean[] target)
	{
		final int far = 1 << 28;
		int[] d = new int[target.length];
		for (int i = 0; i < d.length; i++)
		{
			d[i] = target[i] ? 0 : far;
		}
		for (int z = 0; z < height; z++)
		{
			for (int x = 0; x < width; x++)
			{
				int i = z * width + x;
				int v = d[i];
				if (x > 0)
				{
					v = Math.min(v, d[i - 1] + 3);
				}
				if (z > 0)
				{
					v = Math.min(v, d[i - width] + 3);
					if (x > 0)
					{
						v = Math.min(v, d[i - width - 1] + 4);
					}
					if (x < width - 1)
					{
						v = Math.min(v, d[i - width + 1] + 4);
					}
				}
				d[i] = v;
			}
		}
		for (int z = height - 1; z >= 0; z--)
		{
			for (int x = width - 1; x >= 0; x--)
			{
				int i = z * width + x;
				int v = d[i];
				if (x < width - 1)
				{
					v = Math.min(v, d[i + 1] + 3);
				}
				if (z < height - 1)
				{
					v = Math.min(v, d[i + width] + 3);
					if (x < width - 1)
					{
						v = Math.min(v, d[i + width + 1] + 4);
					}
					if (x > 0)
					{
						v = Math.min(v, d[i + width - 1] + 4);
					}
				}
				d[i] = v;
			}
		}
		float[] out = new float[d.length];
		for (int i = 0; i < d.length; i++)
		{
			out[i] = d[i] / 3f;
		}
		return out;
	}

	private float[] boxBlur(float[] src, int radius, int passes)
	{
		float[] a = src.clone();
		float[] b = new float[a.length];
		for (int p = 0; p < passes; p++)
		{
			blurAxis(a, b, radius, true);
			blurAxis(b, a, radius, false);
		}
		return a;
	}

	private void blurAxis(float[] src, float[] dst, int radius, boolean horizontal)
	{
		int lines = horizontal ? height : width;
		int len = horizontal ? width : height;
		int stride = horizontal ? 1 : width;
		float count = 2 * radius + 1;
		for (int line = 0; line < lines; line++)
		{
			int base = horizontal ? line * width : line;
			float sum = 0;
			for (int k = -radius; k <= radius; k++)
			{
				sum += src[base + Mth.clamp(k, 0, len - 1) * stride];
			}
			for (int i = 0; i < len; i++)
			{
				dst[base + i * stride] = sum / count;
				int out = Mth.clamp(i - radius, 0, len - 1);
				int in = Mth.clamp(i + radius + 1, 0, len - 1);
				sum += src[base + in * stride] - src[base + out * stride];
			}
		}
	}
}
