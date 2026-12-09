package leaf.cosmere.allomancy.client.mists;

import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.mists.Openness;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;

import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

//mist pass textures
//3d boxes are rings, uv is (pos - origin + ring) / size
@EventBusSubscriber(modid = Allomancy.MODID, value = Dist.CLIENT)
public final class MistVolumes implements AutoCloseable
{
	public static final int SKY_SIZE = 128;
	public static final int OPEN_X = 96;
	public static final int OPEN_Y = 64;
	public static final int OPEN_Z = 96;
	public static final int LIGHT_X = 64;
	public static final int LIGHT_Y = 32;
	public static final int LIGHT_Z = 64;
	public static final int NOISE_SIZE = MistVolumeFills.NOISE_SIZE;
	//far ground, one heightmap sample per cell
	public static final int FAR_CELL = 8;
	public static final int FAR_SIZE = 128;
	public static final int FAR_SPAN = FAR_CELL * FAR_SIZE;

	//clear of vanilla units 0 to 2
	public static final int UNIT_OPEN_SKY = 4;
	public static final int UNIT_REGIONAL = 5;
	public static final int UNIT_OPENNESS = 6;
	public static final int UNIT_BLOCK_LIGHT = 7;
	public static final int UNIT_NOISE = 8;
	public static final int UNIT_FAR = 9;

	private static final long NOISE_SEED = 0x6D697374L;

	private static final int MARGIN = MistVolumeFills.REGION_MARGIN;
	private static final int RAW = SKY_SIZE + MARGIN * 2;

	private static final int SEC = 16;
	private static final int SEC_X = OPEN_X / SEC;
	private static final int SEC_Y = OPEN_Y / SEC;
	private static final int SEC_Z = OPEN_Z / SEC;
	private static final int SECTIONS = SEC_X * SEC_Y * SEC_Z;
	private static final byte CLEAN = 0;
	private static final byte STALE = 1;
	private static final byte URGENT = 2;

	//per frame budgets
	private static final int SECTIONS_PER_FRAME = 4;
	private static final int CHUNKS_PER_FRAME = 8;
	private static final int FAR_ROWS_PER_FRAME = 8;
	//new edge cells after a shift
	private static final int SKY_SCANS_PER_FRAME = 512;
	private static final int FAR_SCANS_PER_FRAME = 256;
	//regional blur, 5 cells is 40 blocks
	private static final int FAR_RADIUS = 2;
	//holes up to 128 blocks fill in
	private static final int FAR_FILL_REACH = 16;
	//origin snaps to 64
	private static final int FAR_SNAP = 64;

	//nearest sections fill first
	private static final int[] SECTION_ORDER = IntStream.range(0, SECTIONS)
			.boxed()
			.sorted(Comparator.comparingInt(MistVolumes::distanceFromCentre))
			.mapToInt(Integer::intValue)
			.toArray();

	private static final List<MistVolumes> LIVE = new ArrayList<>();

	private WeakReference<ClientLevel> level = new WeakReference<>(null);

	private final int[] rawSky = new int[RAW * RAW];
	private final int[] rawScratch = new int[RAW * RAW];
	private final float[] regional = new float[SKY_SIZE * SKY_SIZE];
	private final long[] regionRowSum = new long[SKY_SIZE * RAW];
	private final int[] regionRowCount = new int[SKY_SIZE * RAW];
	private final float[] skyTexels = new float[SKY_SIZE * SKY_SIZE];
	private final LongOpenHashSet dirtyChunks = new LongOpenHashSet();
	private int skyX;
	private int skyZ;
	private boolean skyValid;
	private boolean skyChanged;
	private boolean skyUpload;
	private int skyRow;
	private final IntArrayFIFOQueue skyPending = new IntArrayFIFOQueue();

	private final int[] farRaw = new int[FAR_SIZE * FAR_SIZE];
	private final int[] farScratch = new int[FAR_SIZE * FAR_SIZE];
	private final float[] farTexels = new float[FAR_SIZE * FAR_SIZE * 3];
	private final float[] farRowSum = new float[FAR_SIZE * FAR_SIZE];
	private final int[] farRowCount = new int[FAR_SIZE * FAR_SIZE];
	private int farX;
	private int farZ;
	private boolean farValid;
	private boolean farChanged;
	private boolean farUpload;
	private int farRow;
	private final IntArrayFIFOQueue farPending = new IntArrayFIFOQueue();

	private final RingVolume open = new RingVolume(OPEN_X, OPEN_Y, OPEN_Z);
	private final byte[] sectionBytes = new byte[SEC * SEC * SEC];
	//state per slot section
	private final byte[] openDirty = new byte[SECTIONS];
	private final boolean[] openUpload = new boolean[SECTIONS];
	private boolean openUploadAll;
	private int openCursor;

	private final RingVolume light = new RingVolume(LIGHT_X, LIGHT_Y, LIGHT_Z);
	//gained boxes, six ints each
	private final IntArrayList lightGained = new IntArrayList();
	private boolean lightUploadAll;
	private int lightSlice;
	private int lightSliceUpload = -1;

	private final FloatBuffer skyBuffer = BufferUtils.createFloatBuffer(SKY_SIZE * SKY_SIZE);
	private final ByteBuffer openBuffer = BufferUtils.createByteBuffer(OPEN_X * OPEN_Y * OPEN_Z);
	private final ByteBuffer lightBuffer = BufferUtils.createByteBuffer(LIGHT_X * LIGHT_Y * LIGHT_Z);
	private final FloatBuffer farBuffer = BufferUtils.createFloatBuffer(FAR_SIZE * FAR_SIZE * 3);

	private int openSkyTex;
	private int regionalTex;
	private int opennessTex;
	private int blockLightTex;
	private int noiseTex;
	private int farTex;

	public MistVolumes()
	{
		LIVE.add(this);
	}

	//once per frame before binding
	public void update(ClientLevel level, Vec3 camera)
	{
		RenderSystem.assertOnRenderThread();
		if (level != this.level.get())
		{
			reset(level);
		}
		createTextures();
		long t = MistProfiler.start();
		updateOpenSky(level, camera);
		MistProfiler.cpu(MistProfiler.Cpu.SKY, t);
		t = MistProfiler.start();
		updateFar(level, camera);
		MistProfiler.cpu(MistProfiler.Cpu.FAR, t);
		t = MistProfiler.start();
		updateOpenness(level, camera);
		MistProfiler.cpu(MistProfiler.Cpu.OPENNESS, t);
		t = MistProfiler.start();
		updateBlockLight(level, camera);
		MistProfiler.cpu(MistProfiler.Cpu.LIGHT, t);
		t = MistProfiler.start();
		upload();
		MistProfiler.cpu(MistProfiler.Cpu.UPLOAD, t);
	}

	public int openSky()
	{
		return openSkyTex;
	}

	public int regionalGround()
	{
		return regionalTex;
	}

	public int openness()
	{
		return opennessTex;
	}

	public int blockLight()
	{
		return blockLightTex;
	}

	public int noise()
	{
		return noiseTex;
	}

	//xz of texel 0
	public int openSkyOriginX()
	{
		return skyX;
	}

	public int openSkyOriginZ()
	{
		return skyZ;
	}

	//regional ground, clamped to map
	public float regionalGroundAt(double x, double z)
	{
		int tx = Mth.clamp(Mth.floor(x) - skyX, 0, SKY_SIZE - 1);
		int tz = Mth.clamp(Mth.floor(z) - skyZ, 0, SKY_SIZE - 1);
		return regional[tz * SKY_SIZE + tx];
	}

	//xz of far texel 0
	public int farOriginX()
	{
		return farX;
	}

	public int farOriginZ()
	{
		return farZ;
	}

	public BlockPos opennessOrigin()
	{
		return new BlockPos(open.originX(), open.originY(), open.originZ());
	}

	//slot of the origin
	public BlockPos opennessRing()
	{
		return new BlockPos(open.ringX(), open.ringY(), open.ringZ());
	}

	public BlockPos blockLightOrigin()
	{
		return new BlockPos(light.originX(), light.originY(), light.originZ());
	}

	public BlockPos blockLightRing()
	{
		return new BlockPos(light.ringX(), light.ringY(), light.ringZ());
	}

	//binds each texture to its UNIT_ using raw GL so GlStateManager/Iris caches stay untouched
	public void bind()
	{
		int previous = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
		bind2d(UNIT_OPEN_SKY, openSkyTex);
		bind2d(UNIT_REGIONAL, regionalTex);
		bind2d(UNIT_FAR, farTex);
		bind3d(UNIT_OPENNESS, opennessTex);
		bind3d(UNIT_BLOCK_LIGHT, blockLightTex);
		bind3d(UNIT_NOISE, noiseTex);
		GL13.glActiveTexture(previous);
	}

	//3d units cleared by hand
	public void unbind()
	{
		int previous = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
		bind3d(UNIT_OPENNESS, 0);
		bind3d(UNIT_BLOCK_LIGHT, 0);
		bind3d(UNIT_NOISE, 0);
		GL13.glActiveTexture(previous);
	}

	private static void bind2d(int unit, int id)
	{
		GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
	}

	private static void bind3d(int unit, int id)
	{
		GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
		GL11.glBindTexture(GL12.GL_TEXTURE_3D, id);
	}

	@Override
	public void close()
	{
		RenderSystem.assertOnRenderThread();
		LIVE.remove(this);
		for (int id : new int[]{openSkyTex, regionalTex, opennessTex, blockLightTex, noiseTex, farTex})
		{
			if (id != 0)
			{
				GL11.glDeleteTextures(id);
			}
		}
		openSkyTex = regionalTex = opennessTex = blockLightTex = noiseTex = farTex = 0;
	}

	private void reset(ClientLevel level)
	{
		this.level = new WeakReference<>(level);
		dirtyChunks.clear();
		skyPending.clear();
		farPending.clear();
		skyValid = false;
		farValid = false;
		open.forget();
		light.forget();
		lightGained.clear();
	}

	//open-sky map and regional ground

	private void updateOpenSky(ClientLevel level, Vec3 camera)
	{
		//origin snaps to 16
		int x = ((Mth.floor(camera.x) >> 4) - SKY_SIZE / 32) << 4;
		int z = ((Mth.floor(camera.z) >> 4) - SKY_SIZE / 32) << 4;
		if (!skyValid)
		{
			skyX = x;
			skyZ = z;
			MistVolumeFills.fillOpenSky(level, x - MARGIN, z - MARGIN, RAW, RAW, rawSky);
			skyValid = true;
			skyChanged = true;
		}
		else if (x != skyX || z != skyZ)
		{
			MistVolumeFills.shift(rawSky, rawScratch, RAW, RAW, x - skyX, z - skyZ, Openness.UNLOADED);
			skyX = x;
			skyZ = z;
			queueUnloaded(rawSky, skyPending);
			skyChanged = true;
		}
		//new edge scanned over a few frames
		for (int n = 0; n < SKY_SCANS_PER_FRAME && !skyPending.isEmpty(); n++)
		{
			rescanColumn(level, skyPending.dequeueInt());
		}

		int chunks = 0;
		LongIterator it = dirtyChunks.iterator();
		while (it.hasNext() && chunks < CHUNKS_PER_FRAME)
		{
			long chunk = it.nextLong();
			it.remove();
			chunks++;
			rescanChunk(level, ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
		}

		//one row per frame
		for (int rx = 0; rx < RAW; rx++)
		{
			rescanColumn(level, skyRow * RAW + rx);
		}
		skyRow = (skyRow + 1) % RAW;

		if (skyChanged)
		{
			skyChanged = false;
			MistVolumeFills.fillRegionalGround(
					rawSky, RAW, RAW, level.getMinBuildHeight(), regional,
					regionRowSum, regionRowCount);
			for (int tz = 0; tz < SKY_SIZE; tz++)
			{
				for (int tx = 0; tx < SKY_SIZE; tx++)
				{
					int h = rawSky[(tz + MARGIN) * RAW + tx + MARGIN];
					int i = tz * SKY_SIZE + tx;
					//unloaded columns use regional ground
					skyTexels[i] = h == Openness.UNLOADED ? regional[i] : h;
				}
			}
			skyUpload = true;
		}
	}

	//far ground map

	private void updateFar(ClientLevel level, Vec3 camera)
	{
		int half = FAR_SPAN / 2 / FAR_SNAP;
		int x = (Mth.floorDiv(Mth.floor(camera.x), FAR_SNAP) - half) * FAR_SNAP;
		int z = (Mth.floorDiv(Mth.floor(camera.z), FAR_SNAP) - half) * FAR_SNAP;
		if (!farValid)
		{
			farX = x;
			farZ = z;
			MistVolumeFills.fillFar(level, x, z, FAR_CELL, FAR_SIZE, farRaw);
			farValid = true;
			farChanged = true;
		}
		else if (x != farX || z != farZ)
		{
			MistVolumeFills.shift(farRaw, farScratch, FAR_SIZE, FAR_SIZE,
					(x - farX) / FAR_CELL, (z - farZ) / FAR_CELL, Openness.UNLOADED);
			farX = x;
			farZ = z;
			queueUnloaded(farRaw, farPending);
			farChanged = true;
		}
		//new edge scanned over a few frames
		for (int n = 0; n < FAR_SCANS_PER_FRAME && !farPending.isEmpty(); n++)
		{
			int i = farPending.dequeueInt();
			int h = MistVolumeFills.farCell(level, farX, farZ, FAR_CELL, FAR_SIZE, i);
			if (h != farRaw[i])
			{
				farRaw[i] = h;
				farChanged = true;
			}
		}

		//round robin rows catch chunk loads and edits
		for (int r = 0; r < FAR_ROWS_PER_FRAME; r++)
		{
			for (int c = 0; c < FAR_SIZE; c++)
			{
				int i = farRow * FAR_SIZE + c;
				int h = MistVolumeFills.farCell(level, farX, farZ, FAR_CELL, FAR_SIZE, i);
				if (h != farRaw[i])
				{
					farRaw[i] = h;
					farChanged = true;
				}
			}
			farRow = (farRow + 1) % FAR_SIZE;
		}

		if (farChanged)
		{
			farChanged = false;
			float fallback = skyValid ? regionalGroundAt(camera.x, camera.z) : (float) camera.y;
			MistVolumeFills.fillFarGround(farRaw, FAR_SIZE, FAR_RADIUS, fallback,
					farTexels, farRowSum, farRowCount);
			MistVolumeFills.fillFarHoles(farRaw, FAR_SIZE, FAR_FILL_REACH, farTexels);
			farUpload = true;
		}
	}

	//indices shifted, so requeue every unknown cell
	private static void queueUnloaded(int[] cells, IntArrayFIFOQueue queue)
	{
		queue.clear();
		for (int i = 0; i < cells.length; i++)
		{
			if (cells[i] == Openness.UNLOADED)
			{
				queue.enqueue(i);
			}
		}
	}

	private int rawWorldX(int i)
	{
		return skyX - MARGIN + i % RAW;
	}

	private int rawWorldZ(int i)
	{
		return skyZ - MARGIN + i / RAW;
	}

	private void rescanChunk(ClientLevel level, int cx, int cz)
	{
		int x0 = Math.max((cx << 4) - (skyX - MARGIN), 0);
		int z0 = Math.max((cz << 4) - (skyZ - MARGIN), 0);
		int x1 = Math.min((cx << 4) + 16 - (skyX - MARGIN), RAW);
		int z1 = Math.min((cz << 4) + 16 - (skyZ - MARGIN), RAW);
		for (int rz = z0; rz < z1; rz++)
		{
			for (int rx = x0; rx < x1; rx++)
			{
				rescanColumn(level, rz * RAW + rx);
			}
		}
	}

	private void rescanColumn(ClientLevel level, int i)
	{
		int wx = rawWorldX(i);
		int wz = rawWorldZ(i);
		int h = MistVolumeFills.columnSky(level, wx, wz);
		if (h != rawSky[i])
		{
			rawSky[i] = h;
			skyChanged = true;
			//sky test reaches REACH columns
			markColumnsStale(wx - Openness.REACH, wz - Openness.REACH, wx + Openness.REACH, wz + Openness.REACH);
		}
	}

	private int skyAt(ClientLevel level, int x, int z)
	{
		int rx = x - (skyX - MARGIN);
		int rz = z - (skyZ - MARGIN);
		if (rx >= 0 && rz >= 0 && rx < RAW && rz < RAW)
		{
			return rawSky[rz * RAW + rx];
		}
		return MistVolumeFills.columnSky(level, x, z);
	}

	//openness volume

	private void updateOpenness(ClientLevel level, Vec3 camera)
	{
		//camera section at index 3 2 3
		//stays put while camera is in the middle two
		int x = openAxis(camera.x, open.originX(), SEC_X);
		int y = openAxis(camera.y, open.originY(), SEC_Y);
		int z = openAxis(camera.z, open.originZ(), SEC_Z);
		Openness.SkyHeight sky = (wx, wz) -> skyAt(level, wx, wz);
		if (!open.placed())
		{
			Arrays.fill(open.data, (byte) 0);
			Arrays.fill(openDirty, STALE);
			open.moveTo(x, y, z, (x0, y0, z0, x1, y1, z1) -> {});
			openUploadAll = true;
		}
		else if (x != open.originX() || y != open.originY() || z != open.originZ())
		{
			open.moveTo(x, y, z, (x0, y0, z0, x1, y1, z1) -> seedSections(sky, x0, y0, z0, x1, y1, z1));
		}

		int budget = SECTIONS_PER_FRAME;
		budget = fillDirty(level, sky, URGENT, budget);
		budget = fillDirty(level, sky, STALE, budget);
		if (budget > 0)
		{
			fillSection(level, sky, SECTION_ORDER[openCursor]);
			openCursor = (openCursor + 1) % SECTIONS;
		}
	}

	//gained sections start from the sky line
	private void seedSections(Openness.SkyHeight sky, int x0, int y0, int z0, int x1, int y1, int z1)
	{
		for (int z = z0; z < z1; z += SEC)
		{
			for (int y = y0; y < y1; y += SEC)
			{
				for (int x = x0; x < x1; x += SEC)
				{
					MistVolumeFills.fillOpenSeed(sky, new BlockPos(x, y, z),
							SEC, SEC, SEC, 0, 0, 0, SEC, SEC, SEC, sectionBytes);
					openDirty[storeSection(x, y, z)] = STALE;
				}
			}
		}
	}

	//origin for one axis, recentres only past the middle sections
	private int openAxis(double camera, int origin, int sections)
	{
		int sec = Mth.floor(camera) >> 4;
		int rel = sec - (origin >> 4);
		if (open.placed() && rel >= sections / 2 - 1 && rel <= sections / 2)
		{
			return origin;
		}
		return (sec - sections / 2) << 4;
	}

	private int fillDirty(ClientLevel level, Openness.SkyHeight sky, byte state, int budget)
	{
		for (int k = 0; k < SECTIONS && budget > 0; k++)
		{
			int s = SECTION_ORDER[k];
			if (openDirty[slotOfRelative(s)] == state)
			{
				fillSection(level, sky, s);
				budget--;
			}
		}
		return budget;
	}

	//s is relative to the box corner
	private void fillSection(ClientLevel level, Openness.SkyHeight sky, int s)
	{
		int x = open.originX() + s % SEC_X * SEC;
		int y = open.originY() + s / SEC_X % SEC_Y * SEC;
		int z = open.originZ() + s / (SEC_X * SEC_Y) * SEC;
		MistVolumeFills.fillOpenness(level, sky, new BlockPos(x, y, z), SEC, SEC, SEC, sectionBytes);
		openDirty[storeSection(x, y, z)] = CLEAN;
	}

	//sectionBytes into ring, returns slot
	private int storeSection(int x, int y, int z)
	{
		for (int dz = 0; dz < SEC; dz++)
		{
			for (int dy = 0; dy < SEC; dy++)
			{
				System.arraycopy(
						sectionBytes, Openness.index(0, dy, dz, SEC, SEC),
						open.data, open.index(x, y + dy, z + dz),
						SEC);
			}
		}
		int slot = slotOf(x >> 4, y >> 4, z >> 4);
		openUpload[slot] = true;
		return slot;
	}

	//world section to its slot
	private static int slotOf(int sx, int sy, int sz)
	{
		return sectionIndex(Math.floorMod(sx, SEC_X), Math.floorMod(sy, SEC_Y), Math.floorMod(sz, SEC_Z));
	}

	private int slotOfRelative(int s)
	{
		return slotOf(
				(open.originX() >> 4) + s % SEC_X,
				(open.originY() >> 4) + s / SEC_X % SEC_Y,
				(open.originZ() >> 4) + s / (SEC_X * SEC_Y));
	}

	private static int sectionIndex(int sx, int sy, int sz)
	{
		return (sz * SEC_Y + sy) * SEC_X + sx;
	}

	private static int distanceFromCentre(int s)
	{
		int dx = s % SEC_X - SEC_X / 2;
		int dy = s / SEC_X % SEC_Y - SEC_Y / 2;
		int dz = s / (SEC_X * SEC_Y) - SEC_Z / 2;
		return dx * dx + dy * dy + dz * dz;
	}

	private void markSection(SectionPos pos, byte state)
	{
		if (!open.contains(pos.minBlockX(), pos.minBlockY(), pos.minBlockZ()))
		{
			return;
		}
		int s = slotOf(pos.x(), pos.y(), pos.z());
		if (openDirty[s] < state)
		{
			openDirty[s] = state;
		}
	}

	private void markColumnsStale(int x0, int z0, int x1, int z1)
	{
		if (!open.placed())
		{
			return;
		}
		for (int sz = z0 >> 4; sz <= z1 >> 4; sz++)
		{
			for (int sx = x0 >> 4; sx <= x1 >> 4; sx++)
			{
				for (int sy = 0; sy < SEC_Y; sy++)
				{
					markSection(SectionPos.of(sx, (open.originY() >> 4) + sy, sz), STALE);
				}
			}
		}
	}

	//block light volume

	private void updateBlockLight(ClientLevel level, Vec3 camera)
	{
		//origin snaps to 8
		int x = (Mth.floor(camera.x) >> 3 << 3) - LIGHT_X / 2;
		int y = (Mth.floor(camera.y) >> 3 << 3) - LIGHT_Y / 2;
		int z = (Mth.floor(camera.z) >> 3 << 3) - LIGHT_Z / 2;
		if (!light.placed())
		{
			light.moveTo(x, y, z, (x0, y0, z0, x1, y1, z1) -> fillLight(level, x0, y0, z0, x1, y1, z1));
			lightUploadAll = true;
		}
		else if (x != light.originX() || y != light.originY() || z != light.originZ())
		{
			//read and upload only the gained slabs
			light.moveTo(x, y, z, (x0, y0, z0, x1, y1, z1) ->
			{
				fillLight(level, x0, y0, z0, x1, y1, z1);
				lightGained.add(x0);
				lightGained.add(y0);
				lightGained.add(z0);
				lightGained.add(x1);
				lightGained.add(y1);
				lightGained.add(z1);
			});
		}

		//one slot slice per frame
		int wy = light.originY() + Math.floorMod(lightSlice - light.originY(), LIGHT_Y);
		fillLight(level, light.originX(), wy, light.originZ(),
				light.originX() + LIGHT_X, wy + 1, light.originZ() + LIGHT_Z);
		lightSliceUpload = lightSlice;
		lightSlice = (lightSlice + 1) % LIGHT_Y;
	}

	//world box, max exclusive
	private void fillLight(ClientLevel level, int x0, int y0, int z0, int x1, int y1, int z1)
	{
		MistVolumeFills.fillBlockLight(level.getLightEngine(), light, x0, y0, z0, x1, y1, z1);
	}

	//gl

	private void createTextures()
	{
		if (openSkyTex != 0)
		{
			return;
		}
		UnpackState state = UnpackState.enter();
		try
		{
			openSkyTex = create2d();
			regionalTex = create2d();
			farTex = create2dRgb(FAR_SIZE);
			//ring volumes wrap
			opennessTex = create3d(OPEN_X, OPEN_Y, OPEN_Z, GL11.GL_REPEAT);
			blockLightTex = create3d(LIGHT_X, LIGHT_Y, LIGHT_Z, GL11.GL_REPEAT);
			//noise repeats
			noiseTex = create3d(NOISE_SIZE, NOISE_SIZE, NOISE_SIZE, GL11.GL_REPEAT);

			byte[] lattice = new byte[NOISE_SIZE * NOISE_SIZE * NOISE_SIZE];
			MistVolumeFills.fillNoise(NOISE_SEED, lattice);
			ByteBuffer noiseBuffer = BufferUtils.createByteBuffer(lattice.length);
			noiseBuffer.put(lattice).flip();
			GL11.glBindTexture(GL12.GL_TEXTURE_3D, noiseTex);
			GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, 0, 0, 0,
					NOISE_SIZE, NOISE_SIZE, NOISE_SIZE, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, noiseBuffer);
		}
		finally
		{
			state.restore();
		}
	}

	private static int create2d()
	{
		int id = GL11.glGenTextures();
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R16F, SKY_SIZE, SKY_SIZE, 0,
				GL11.GL_RED, GL11.GL_FLOAT, (FloatBuffer) null);
		return id;
	}

	private static int create2dRgb(int size)
	{
		int id = GL11.glGenTextures();
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGB16F, size, size, 0,
				GL11.GL_RGB, GL11.GL_FLOAT, (FloatBuffer) null);
		return id;
	}

	private static int create3d(int sx, int sy, int sz, int wrap)
	{
		int id = GL11.glGenTextures();
		GL11.glBindTexture(GL12.GL_TEXTURE_3D, id);
		GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_S, wrap);
		GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_T, wrap);
		GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_WRAP_R, wrap);
		GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL30.GL_R8, sx, sy, sz, 0,
				GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
		return id;
	}

	//uploads changed fills
	public void upload()
	{
		RenderSystem.assertOnRenderThread();
		if (openSkyTex == 0)
		{
			return;
		}
		UnpackState state = UnpackState.enter();
		try
		{
			if (skyUpload)
			{
				skyUpload = false;
				upload2d(openSkyTex, skyTexels);
				upload2d(regionalTex, regional);
			}

			if (farUpload)
			{
				farUpload = false;
				farBuffer.clear();
				farBuffer.put(farTexels).flip();
				GL11.glBindTexture(GL11.GL_TEXTURE_2D, farTex);
				GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, FAR_SIZE, FAR_SIZE,
						GL11.GL_RGB, GL11.GL_FLOAT, farBuffer);
			}

			GL11.glBindTexture(GL12.GL_TEXTURE_3D, opennessTex);
			if (openUploadAll)
			{
				openUploadAll = false;
				Arrays.fill(openUpload, false);
				openBuffer.clear();
				openBuffer.put(open.data).flip();
				GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, 0, 0, 0,
						OPEN_X, OPEN_Y, OPEN_Z, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, openBuffer);
			}
			else
			{
				for (int s = 0; s < SECTIONS; s++)
				{
					if (openUpload[s])
					{
						openUpload[s] = false;
						uploadSection(s);
					}
				}
			}

			GL11.glBindTexture(GL12.GL_TEXTURE_3D, blockLightTex);
			if (lightUploadAll)
			{
				lightUploadAll = false;
				lightGained.clear();
				lightBuffer.clear();
				lightBuffer.put(light.data).flip();
				GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, 0, 0, 0,
						LIGHT_X, LIGHT_Y, LIGHT_Z, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, lightBuffer);
			}
			else
			{
				for (int i = 0; i < lightGained.size(); i += 6)
				{
					light.slotBoxes(lightGained.getInt(i), lightGained.getInt(i + 1), lightGained.getInt(i + 2),
							lightGained.getInt(i + 3), lightGained.getInt(i + 4), lightGained.getInt(i + 5),
							this::uploadLightBox);
				}
				lightGained.clear();
				if (lightSliceUpload >= 0)
				{
					uploadLightBox(0, lightSliceUpload, 0, LIGHT_X, lightSliceUpload + 1, LIGHT_Z);
				}
			}
			lightSliceUpload = -1;
		}
		finally
		{
			state.restore();
		}
	}

	private void upload2d(int id, float[] data)
	{
		skyBuffer.clear();
		skyBuffer.put(data).flip();
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
		GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, SKY_SIZE, SKY_SIZE,
				GL11.GL_RED, GL11.GL_FLOAT, skyBuffer);
	}

	//slot box, max exclusive, texture bound
	private void uploadLightBox(int x0, int y0, int z0, int x1, int y1, int z1)
	{
		lightBuffer.clear();
		for (int z = z0; z < z1; z++)
		{
			for (int y = y0; y < y1; y++)
			{
				lightBuffer.put(light.data, Openness.index(x0, y, z, LIGHT_X, LIGHT_Y), x1 - x0);
			}
		}
		lightBuffer.flip();
		GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, x0, y0, z0,
				x1 - x0, y1 - y0, z1 - z0, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, lightBuffer);
	}

	private void uploadSection(int s)
	{
		int sx = s % SEC_X;
		int sy = s / SEC_X % SEC_Y;
		int sz = s / (SEC_X * SEC_Y);
		openBuffer.clear();
		for (int z = 0; z < SEC; z++)
		{
			for (int y = 0; y < SEC; y++)
			{
				openBuffer.put(open.data, Openness.index(sx * SEC, sy * SEC + y, sz * SEC + z, OPEN_X, OPEN_Y), SEC);
			}
		}
		openBuffer.flip();
		GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, sx * SEC, sy * SEC, sz * SEC,
				SEC, SEC, SEC, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, openBuffer);
	}

	//preserves pixel unpack state, PBO binding, and active texture bindings around raw uploads
	private record UnpackState(
			int activeTexture, int bound2d, int bound3d, int unpackPbo,
			int rowLength, int skipRows, int skipPixels, int alignment, int imageHeight, int skipImages)
	{
		static UnpackState enter()
		{
			UnpackState s = new UnpackState(
					GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE),
					GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D),
					GL11.glGetInteger(GL12.GL_TEXTURE_BINDING_3D),
					GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING),
					GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH),
					GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS),
					GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS),
					GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT),
					GL11.glGetInteger(GL12.GL_UNPACK_IMAGE_HEIGHT),
					GL11.glGetInteger(GL12.GL_UNPACK_SKIP_IMAGES));
			GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
			GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
			GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
			GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
			GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
			GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, 0);
			GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_IMAGES, 0);
			return s;
		}

		void restore()
		{
			GL13.glActiveTexture(activeTexture);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, bound2d);
			GL11.glBindTexture(GL12.GL_TEXTURE_3D, bound3d);
			GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, unpackPbo);
			GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, rowLength);
			GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, skipRows);
			GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, skipPixels);
			GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, alignment);
			GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, imageHeight);
			GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_IMAGES, skipImages);
		}
	}

	//invalidation

	private boolean sameLevel(LevelAccessor level)
	{
		return level != null && level == this.level.get();
	}

	//skip chunks outside the sky area
	private boolean inRawArea(int cx, int cz)
	{
		int rx = (cx << 4) - (skyX - MARGIN);
		int rz = (cz << 4) - (skyZ - MARGIN);
		return skyValid && rx > -16 && rz > -16 && rx < RAW && rz < RAW;
	}

	private void queueChunk(int cx, int cz)
	{
		if (inRawArea(cx, cz))
		{
			dirtyChunks.add(ChunkPos.asLong(cx, cz));
		}
	}

	private void sectionChanged(SectionPos pos)
	{
		queueChunk(pos.x(), pos.z());
		if (!open.placed())
		{
			return;
		}
		//all 26 neighbours go stale
		for (int dz = -1; dz <= 1; dz++)
		{
			for (int dy = -1; dy <= 1; dy++)
			{
				for (int dx = -1; dx <= 1; dx++)
				{
					markSection(pos.offset(dx, dy, dz), STALE);
				}
			}
		}
		markSection(pos, URGENT);
	}

	private void chunkLoaded(ChunkPos pos)
	{
		queueChunk(pos.x, pos.z);
		markColumnsStale(pos.getMinBlockX(), pos.getMinBlockZ(), pos.getMaxBlockX(), pos.getMaxBlockZ());
	}

	//render section rebuild queued
	@SubscribeEvent
	public static void onSectionRebuild(AddSectionGeometryEvent event)
	{
		if (LIVE.isEmpty())
		{
			return;
		}
		SectionPos pos = SectionPos.of(event.getSectionOrigin());
		for (MistVolumes volumes : LIVE)
		{
			if (volumes.sameLevel(event.getLevel()))
			{
				volumes.sectionChanged(pos);
			}
		}
	}

	//chunk resent by the server
	//integrated server fires this too
	@SubscribeEvent
	public static void onChunkLoad(ChunkEvent.Load event)
	{
		if (!event.getLevel().isClientSide() || LIVE.isEmpty())
		{
			return;
		}
		ChunkPos pos = event.getChunk().getPos();
		for (MistVolumes volumes : LIVE)
		{
			if (volumes.sameLevel(event.getLevel()))
			{
				volumes.chunkLoaded(pos);
			}
		}
	}
}
