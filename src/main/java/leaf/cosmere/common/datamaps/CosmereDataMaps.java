/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

/*
 * File created ~ 22 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.common.datamaps;

import com.mojang.serialization.Codec;
import leaf.cosmere.api.investiture.Planet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.DimensionType;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

import javax.annotation.Nullable;

//hemalurgy registers SPIKE, feruchemy METALMIND. a missing module's files are ignored
public final class CosmereDataMaps
{
	public static final DataMapType<Item, SpikeProperties> SPIKE =
			DataMapType.builder(ResourceLocation.fromNamespaceAndPath("hemalurgy", "spike"), Registries.ITEM, SpikeProperties.CODEC)
					.synced(SpikeProperties.CODEC, false)
					.build();

	public static final DataMapType<Item, MetalmindProperties> METALMIND =
			DataMapType.builder(ResourceLocation.fromNamespaceAndPath("feruchemy", "metalmind"), Registries.ITEM, MetalmindProperties.CODEC)
					.synced(MetalmindProperties.CODEC, false)
					.build();

	//which planet a dimension belongs to, so devices know what investiture is native there
	public static final DataMapType<DimensionType, Planet> DIMENSION_PLANET =
			DataMapType.builder(ResourceLocation.fromNamespaceAndPath("cosmere", "planet"), Registries.DIMENSION_TYPE, Planet.CODEC)
					.synced(Planet.CODEC, false)
					.build();

	//how well a device block uses investiture, missing means 1
	public static final DataMapType<Block, Double> DEVICE_EFFICIENCY =
			DataMapType.builder(ResourceLocation.fromNamespaceAndPath("cosmere", "device_efficiency"), Registries.BLOCK, Codec.doubleRange(0.01, 100))
					.synced(Codec.doubleRange(0.01, 100), false)
					.build();

	private CosmereDataMaps()
	{
	}

	@Nullable
	public static SpikeProperties getSpikeProperties(Item item)
	{
		return item.builtInRegistryHolder().getData(SPIKE);
	}

	@Nullable
	public static MetalmindProperties getMetalmindProperties(Item item)
	{
		return item.builtInRegistryHolder().getData(METALMIND);
	}

	public static double getDeviceEfficiency(Block block)
	{
		Double efficiency = block.builtInRegistryHolder().getData(DEVICE_EFFICIENCY);
		return efficiency != null ? efficiency : 1;
	}

	//null when no datapack names the planet
	@Nullable
	public static Planet getPlanet(Level level)
	{
		return level.dimensionTypeRegistration().getData(DIMENSION_PLANET);
	}
}
