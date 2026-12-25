/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.surgebinding.common.registries.SurgebindingWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

public class OathgateStructure extends Structure
{
	public static final MapCodec<OathgateStructure> CODEC =
			RecordCodecBuilder.mapCodec(i -> i.group(
					settingsCodec(i),
					OathgateKind.CODEC.fieldOf("kind").forGetter(s -> s.kind)
			).apply(i, OathgateStructure::new));

	//the tail start covers the far half
	public static final int MAX_BRIDGE = 264;
	private static final int NEAR_STEP = 3;
	private static final int FAR_STEP = 6;
	private static final int BRIDGE_DIRECTIONS = 32;
	//one search per site per world
	private static final Map<RandomState, Map<String, OathgateLayout>> SHORES =
			Collections.synchronizedMap(new WeakHashMap<>());
	private static final int RAMP_SAMPLES = 4;

	private final OathgateKind kind;

	public OathgateStructure(StructureSettings settings, OathgateKind kind)
	{
		super(settings);
		this.kind = kind;
	}

	public OathgateKind kind()
	{
		return kind;
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context)
	{
		var site = OathgateSites.at(kind, context.chunkPos().x, context.chunkPos().z);
		if (site.isEmpty() && kind == OathgateKind.SHADESMAR_URITHIRU
				&& NohadonsStairways.isTowerChunk(context.chunkPos().x, context.chunkPos().z))
		{
			OathgateLayout tower = NohadonsStairways.layout(
					context.chunkGenerator().getSeaLevel() + OathgateLayout.SHADESMAR_URITHIRU_LIFT);
			return Optional.of(new GenerationStub(new BlockPos(tower.x(), tower.top(), tower.z()),
					builder -> builder.addPiece(new OathgatePiece(tower, OathgateLayout.Part.TOWER))));
		}
		if (site.isEmpty() && kind == OathgateKind.SHADESMAR_CITY)
		{
			return bridgeTail(context);
		}
		if (site.isEmpty() && kind == OathgateKind.SHADESMAR_URITHIRU)
		{
			return walkwayTail(context);
		}
		if (site.isEmpty())
		{
			return Optional.empty();
		}
		var layout = withTemplate(layout(kind, site.get(), context.chunkGenerator(), context.heightAccessor(),
				context.randomState()), context.structureTemplateManager());
		if (layout.isEmpty())
		{
			CosmereAPI.logger.error("oathgate {} has no template at {}", site.get().name(),
					OathgateTemplates.id(kind, site.get().name()));
			return Optional.empty();
		}
		OathgateLayout gate = layout.get();
		return Optional.of(new GenerationStub(new BlockPos(gate.x(), gate.ground(), gate.z()), builder ->
		{
			builder.addPiece(new OathgatePiece(gate, OathgateLayout.Part.PLATFORM));
			if (gate.hasApproach())
			{
				builder.addPiece(new OathgatePiece(gate, OathgateLayout.Part.APPROACH));
			}
		}));
	}

	public static boolean isTailCandidate(int chunkX, int chunkZ)
	{
		return TailChunks.CHUNKS.containsKey(ChunkPos.asLong(chunkX, chunkZ));
	}

	public static ChunkPos tailChunk(OathgateLayout g)
	{
		return tailChunk(g.x(), g.z(), g.angle());
	}

	private static ChunkPos tailChunk(int x, int z, double angle)
	{
		int tx = x + (int) Math.round(Math.cos(angle) * OathgateLayout.BRIDGE_TAIL_AT);
		int tz = z + (int) Math.round(Math.sin(angle) * OathgateLayout.BRIDGE_TAIL_AT);
		return new ChunkPos(new BlockPos(tx, 0, tz));
	}

	private static final class TailChunks
	{
		private static final Map<Long, List<OathgateSites.Site>> CHUNKS = build();

		private static Map<Long, List<OathgateSites.Site>> build()
		{
			Map<Long, List<OathgateSites.Site>> out = new HashMap<>();
			for (OathgateSites.Site s : OathgateSites.cities())
			{
				for (int i = 0; i < BRIDGE_DIRECTIONS; i++)
				{
					ChunkPos c = tailChunk(s.x(), s.z(), i * Math.PI * 2 / BRIDGE_DIRECTIONS);
					List<OathgateSites.Site> list = out.computeIfAbsent(c.toLong(), k -> new ArrayList<>());
					if (!list.contains(s))
					{
						list.add(s);
					}
				}
			}
			return out;
		}
	}

	public static boolean isWalkwayTail(int chunkX, int chunkZ)
	{
		return WalkTails.CHUNKS.containsKey(ChunkPos.asLong(chunkX, chunkZ));
	}

	private record WalkTail(OathgateSites.Site site, OathgateLayout.Part part)
	{
	}

	private static final class WalkTails
	{
		private static final Map<Long, List<WalkTail>> CHUNKS = build();

		private static Map<Long, List<WalkTail>> build()
		{
			Map<Long, List<WalkTail>> out = new HashMap<>();
			List<OathgateSites.Site> sites = OathgateSites.urithiru();
			BlockPos tower = OathgateSites.tower();
			int last = sites.size() - 1;
			for (int i = 0; i <= last; i++)
			{
				OathgateSites.Site s = sites.get(i);
				//the u stays open at the tower
				if (i < last)
				{
					OathgateSites.Site next = sites.get(i + 1);
					add(out, s, OathgateLayout.Part.LINK_TAIL, (s.x() + next.x()) / 2, (s.z() + next.z()) / 2);
				}
				if (i == 0 || i == last)
				{
					add(out, s, OathgateLayout.Part.PILLAR_TAIL, (s.x() + tower.getX()) / 2,
							(s.z() + tower.getZ()) / 2);
				}
			}
			return out;
		}

		private static void add(Map<Long, List<WalkTail>> out, OathgateSites.Site s, OathgateLayout.Part part,
		                        int x, int z)
		{
			long chunk = new ChunkPos(new BlockPos(x, 0, z)).toLong();
			out.computeIfAbsent(chunk, k -> new ArrayList<>()).add(new WalkTail(s, part));
		}
	}

	private Optional<GenerationStub> walkwayTail(GenerationContext context)
	{
		List<WalkTail> tails = WalkTails.CHUNKS.get(context.chunkPos().toLong());
		if (tails == null)
		{
			return Optional.empty();
		}
		for (WalkTail t : tails)
		{
			var full = withTemplate(layout(kind, t.site(), context.chunkGenerator(), context.heightAccessor(),
					context.randomState()), context.structureTemplateManager());
			if (full.isEmpty())
			{
				continue;
			}
			OathgateLayout gate = full.get();
			boolean wanted = t.part() == OathgateLayout.Part.LINK_TAIL ? gate.hasLinkTail() : gate.hasPillarTail();
			if (wanted)
			{
				return Optional.of(new GenerationStub(context.chunkPos().getMiddleBlockPosition(gate.top()),
						builder -> builder.addPiece(new OathgatePiece(gate, t.part()))));
			}
		}
		return Optional.empty();
	}

	private Optional<GenerationStub> bridgeTail(GenerationContext context)
	{
		List<OathgateSites.Site> sites = TailChunks.CHUNKS.get(context.chunkPos().toLong());
		if (sites == null)
		{
			return Optional.empty();
		}
		for (OathgateSites.Site s : sites)
		{
			OathgateLayout g = layout(kind, s, context.chunkGenerator(), context.heightAccessor(),
					context.randomState());
			if (g.hasBridgeTail() && tailChunk(g).equals(context.chunkPos()))
			{
				var full = withTemplate(g, context.structureTemplateManager());
				if (full.isEmpty())
				{
					return Optional.empty();
				}
				OathgateLayout gate = full.get();
				return Optional.of(new GenerationStub(context.chunkPos().getMiddleBlockPosition(gate.top()),
						builder -> builder.addPiece(new OathgatePiece(gate, OathgateLayout.Part.BRIDGE_TAIL))));
			}
		}
		return Optional.empty();
	}

	//bridge keeps its true angle
	public static Optional<OathgateLayout> withTemplate(OathgateLayout layout, StructureTemplateManager templates)
	{
		var template = OathgateTemplates.find(templates, layout.kind(), layout.site());
		if (template.isEmpty())
		{
			return Optional.empty();
		}
		var t = template.get();
		OathgateLayout out = layout.withTemplate(t.half(), t.size().getY(), t.footprint());
		if (!layout.kind().cognitive())
		{
			out = out.withTemplate(t.half(), t.size().getY(), OathgatePlatform.footprint(out));
			float quarter = (float) (Math.PI / 2);
			out = out.withAngle(Math.round(layout.angle() / quarter) * quarter);
		}
		return Optional.of(out);
	}

	public static OathgateLayout layout(OathgateKind kind, OathgateSites.Site site, ChunkGenerator gen,
	                                    LevelHeightAccessor heights, RandomState random)
	{
		int sea = gen.getSeaLevel();
		int x = site.x();
		int z = site.z();
		return switch (kind)
		{
			case CITY ->
			{
				int ground = Math.max(sea + 1, medianGround(gen, heights, random, x, z,
						OathgateLayout.CITY_RADIUS, 6));
				float angle = rampAngle(gen, heights, random, x, z, ground, sea,
						OathgateLayout.CITY_RADIUS + 2 * OathgateLayout.CITY_HEIGHT + 2);
				yield new OathgateLayout(kind, site.name(), x, z, ground, angle, 0, 0, 0, 0, 0);
			}
			case URITHIRU ->
			{
				int ground = Math.max(sea + 1, medianGround(gen, heights, random, x, z,
						OathgateLayout.URITHIRU_RADIUS, 6));
				BlockPos centre = OathgateSites.plaza();
				float angle = (float) Math.atan2(centre.getZ() - z, centre.getX() - x);
				yield new OathgateLayout(kind, site.name(), x, z, ground, angle, 0, 0, 0, 0, 0);
			}
			case SHADESMAR_CITY ->
			{
				int top = sea + OathgateLayout.SHADESMAR_CITY_LIFT;
				Map<String, OathgateLayout> shores = SHORES.computeIfAbsent(random,
						r -> new ConcurrentHashMap<>());
				yield shores.computeIfAbsent(site.name(),
						n -> shoreward(kind, site, gen, heights, random, top, sea));
			}
			case SHADESMAR_URITHIRU ->
			{
				int top = sea + OathgateLayout.SHADESMAR_URITHIRU_LIFT;
				float angle = OathgateSites.outward(site);
				yield new OathgateLayout(kind, site.name(), x, z, top, angle, 0, 0, 0, 0, 0);
			}
		};
	}

	private static int medianGround(ChunkGenerator gen, LevelHeightAccessor heights, RandomState random,
	                                int x, int z, int radius, int step)
	{
		List<Integer> ys = new ArrayList<>();
		for (int dx = -radius; dx <= radius; dx += step)
		{
			for (int dz = -radius; dz <= radius; dz += step)
			{
				if (dx * dx + dz * dz <= radius * radius)
				{
					ys.add(gen.getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, heights, random));
				}
			}
		}
		Collections.sort(ys);
		return ys.get(ys.size() / 2);
	}

	private static float rampAngle(ChunkGenerator gen, LevelHeightAccessor heights, RandomState random,
	                               int x, int z, int ground, int sea, int reach)
	{
		float best = 0;
		int bestCost = Integer.MAX_VALUE;
		for (int i = 0; i < RAMP_SAMPLES; i++)
		{
			float a = (float) (i * Math.PI * 2 / RAMP_SAMPLES);
			int fx = x + (int) Math.round(Math.cos(a) * reach);
			int fz = z + (int) Math.round(Math.sin(a) * reach);
			int floor = gen.getBaseHeight(fx, fz, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
			int cost = Math.abs(floor - ground) + (floor < sea ? 50 : 0);
			if (cost < bestCost)
			{
				bestCost = cost;
				best = a;
			}
		}
		return best;
	}

	private static OathgateLayout shoreward(OathgateKind kind, OathgateSites.Site site, ChunkGenerator gen,
	                                        LevelHeightAccessor heights, RandomState random, int top, int sea)
	{
		int p = OathgateLayout.SHADESMAR_CITY_RADIUS;
		int directions = BRIDGE_DIRECTIONS;
		for (int t = p + 3; t <= MAX_BRIDGE; t += t < OathgateLayout.BRIDGE_SEAM ? NEAR_STEP : FAR_STEP)
		{
			for (int i = 0; i < directions; i++)
			{
				double a = i * Math.PI * 2 / directions;
				int fx = site.x() + (int) Math.round(Math.cos(a) * t);
				int fz = site.z() + (int) Math.round(Math.sin(a) * t);
				int floor = gen.getBaseHeight(fx, fz, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
				//river strips count as land
				if (floor >= sea)
				{
					return new OathgateLayout(kind, site.name(), site.x(), site.z(), top, (float) a,
							t + 1, floor, 0, 0, 0);
				}
			}
		}
		return new OathgateLayout(kind, site.name(), site.x(), site.z(), top, 0, 0, 0, 0, 0, 0);
	}

	@Override
	public StructureType<?> type()
	{
		return SurgebindingWorldgen.OATHGATE.get();
	}
}
