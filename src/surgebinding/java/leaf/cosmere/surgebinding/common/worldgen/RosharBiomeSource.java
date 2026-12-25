/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.surgebinding.common.worldgen.horneater.HorneaterCalderas;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

//coasts follow the real terrain
public class RosharBiomeSource extends BiomeSource
{
	//vanilla continentalness bands
	private static final double SUBMERGED = -0.19;
	private static final double COAST = -0.11;
	private static final double RIVER_BED = RosharRivers.CHANNEL;
	private static final double LAKE_RIM = RosharRivers.LAKE_EDGE;

	private static final Codec<Map<String, Holder<Biome>>> OVERRIDES =
			Codec.unboundedMap(Codec.STRING, Biome.CODEC);

	public static final MapCodec<RosharBiomeSource> CODEC =
			RecordCodecBuilder.mapCodec(i -> i.group(
					Codec.unboundedMap(Codec.STRING, Climate.ParameterList.codec(Biome.CODEC.fieldOf("biome")))
							.fieldOf("regions").forGetter(s -> s.regions),
					Biome.CODEC.fieldOf("ocean").forGetter(s -> s.ocean),
					Biome.CODEC.fieldOf("shore").forGetter(s -> s.shore),
					Biome.CODEC.optionalFieldOf("chasm").forGetter(s -> s.chasm),
					Biome.CODEC.optionalFieldOf("river").forGetter(s -> s.river),
					OVERRIDES.optionalFieldOf("oceans", Map.of()).forGetter(s -> s.oceans),
					OVERRIDES.optionalFieldOf("shores", Map.of()).forGetter(s -> s.shores),
					OVERRIDES.optionalFieldOf("rivers", Map.of()).forGetter(s -> s.rivers),
					Biome.CODEC.optionalFieldOf("horneater_ocean").forGetter(s -> s.horneaterOcean)
			).apply(i, RosharBiomeSource::new));

	private final Map<String, Climate.ParameterList<Holder<Biome>>> regions;
	private final Holder<Biome> ocean;
	private final Holder<Biome> shore;
	private final Optional<Holder<Biome>> chasm;
	private final Optional<Holder<Biome>> river;
	private final Map<String, Holder<Biome>> oceans;
	private final Map<String, Holder<Biome>> shores;
	private final Map<String, Holder<Biome>> rivers;
	//the warm caldera floors, not the lakes
	private final Optional<Holder<Biome>> horneaterOcean;
	private final Climate.ParameterList<Holder<Biome>>[] byRegion;
	private final Holder<Biome>[] oceanBy;
	private final Holder<Biome>[] shoreBy;
	//null where a country has no river
	private final Holder<Biome>[] riverBy;

	@SuppressWarnings("unchecked")
	public RosharBiomeSource(Map<String, Climate.ParameterList<Holder<Biome>>> regions,
	                         Holder<Biome> ocean, Holder<Biome> shore, Optional<Holder<Biome>> chasm,
	                         Optional<Holder<Biome>> river, Map<String, Holder<Biome>> oceans,
	                         Map<String, Holder<Biome>> shores, Map<String, Holder<Biome>> rivers,
	                         Optional<Holder<Biome>> horneaterOcean)
	{
		this.regions = regions;
		this.ocean = ocean;
		this.shore = shore;
		this.chasm = chasm;
		this.river = river;
		this.oceans = oceans;
		this.shores = shores;
		this.rivers = rivers;
		this.horneaterOcean = horneaterOcean;

		Climate.ParameterList<Holder<Biome>> fallback =
				new Climate.ParameterList<>(List.of(Pair.of(Climate.parameters(0, 0, 0, 0, 0, 0, 0), ocean)));
		RosharRegion[] values = RosharRegion.values();
		byRegion = new Climate.ParameterList[values.length];
		oceanBy = new Holder[values.length];
		shoreBy = new Holder[values.length];
		riverBy = new Holder[values.length];
		for (RosharRegion region : values)
		{
			int i = region.ordinal();
			String name = region.getName();
			byRegion[i] = regions.getOrDefault(name, fallback);
			oceanBy[i] = oceans.getOrDefault(name, ocean);
			shoreBy[i] = shores.getOrDefault(name, shore);
			riverBy[i] = rivers.containsKey(name) ? rivers.get(name) : river.orElse(null);
		}
	}

	public List<Holder<Biome>> biomesIn(String region)
	{
		Climate.ParameterList<Holder<Biome>> list = regions.get(region);
		Stream<Holder<Biome>> listed = list == null ? Stream.empty() : list.values().stream().map(Pair::getSecond);
		Stream<Holder<Biome>> chasms = region.equals(RosharRegion.SHATTERED_PLAINS.getName())
		                               ? chasm.stream()
		                               : Stream.empty();
		Optional<RosharRegion> land = Stream.of(RosharRegion.values())
				.filter(r -> r.getName().equals(region) && !r.isWater() && r != RosharRegion.SHATTERED_PLAINS)
				.findFirst();
		Stream<Holder<Biome>> riverBiomes = land.map(r -> riverBy[r.ordinal()]).stream();
		return Stream.of(listed, chasms, riverBiomes).flatMap(b -> b).distinct().toList();
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec()
	{
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes()
	{
		return Stream.of(Stream.of(ocean, shore), chasm.stream(), river.stream(), horneaterOcean.stream(),
						oceans.values().stream(), shores.values().stream(), rivers.values().stream(),
						regions.values().stream().flatMap(l -> l.values().stream().map(Pair::getSecond)))
				.flatMap(s -> s).distinct();
	}

	//reused up the column
	private static final ThreadLocal<QuartColumn[]> COLUMNS = ThreadLocal.withInitial(() ->
	{
		QuartColumn[] table = new QuartColumn[16];
		for (int i = 0; i < table.length; i++)
		{
			table[i] = new QuartColumn();
		}
		return table;
	});

	private static final class QuartColumn
	{
		private RosharBiomeSource owner;
		private int qx;
		private int qz;
		public RosharRegion region;
		private boolean chasm;
		public boolean river;
		public boolean lake;
		private boolean warm;
	}

	private QuartColumn column(int quartX, int quartZ)
	{
		QuartColumn c = COLUMNS.get()[(quartX & 3) | (quartZ & 3) << 2];
		if (c.owner == this && c.qx == quartX && c.qz == quartZ)
		{
			return c;
		}
		c.owner = this;
		int x = QuartPos.toBlock(quartX);
		int z = QuartPos.toBlock(quartZ);
		c.qx = quartX;
		c.qz = quartZ;
		c.region = RosharMap.get().regionAt(x, z);
		//warped borders would let the frostlands in
		if (ShatteredPattern.fromCrater(x, z) < ShatteredPattern.CRATER_OUTER + ShatteredPattern.CRATER_BLEND)
		{
			c.region = RosharRegion.SHATTERED_PLAINS;
		}
		c.chasm = c.region == RosharRegion.SHATTERED_PLAINS && chasm.isPresent() && ShatteredPattern.inChasm(x, z);
		c.river = riverBy[c.region.ordinal()] != null && c.region != RosharRegion.SHATTERED_PLAINS
				&& RosharMap.get().river(x, z) > RIVER_BED;
		c.lake = !c.region.isWater() && RosharMap.get().lake(x, z) > LAKE_RIM;
		//no region test so the border can't chill a floor
		c.warm = horneaterOcean.isPresent() && HorneaterCalderas.warm(x, z);
		return c;
	}

	@Override
	public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler)
	{
		int x = QuartPos.toBlock(quartX);
		int y = QuartPos.toBlock(quartY);
		int z = QuartPos.toBlock(quartZ);

		QuartColumn column = column(quartX, quartZ);
		RosharRegion region = column.region;
		Climate.ParameterList<Holder<Biome>> list = byRegion[region.ordinal()];
		if (!region.isWater())
		{
			if (column.lake)
			{
				list = byRegion[RosharRegion.PURELAKE.ordinal()];
				return list.findValue(sampler.sample(quartX, quartY, quartZ));
			}
			double continents = sampler.continentalness().compute(new DensityFunction.SinglePointContext(x, y, z));
			if (continents < SUBMERGED)
			{
				return oceanBy[region.ordinal()];
			}
			if (continents < COAST)
			{
				return shoreBy[region.ordinal()];
			}
			if (column.warm)
			{
				return horneaterOcean.get();
			}
			if (column.chasm)
			{
				return chasm.get();
			}
			if (column.river)
			{
				return riverBy[region.ordinal()];
			}
		}
		return list.findValue(sampler.sample(quartX, quartY, quartZ));
	}
}
