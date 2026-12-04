/*
 * File updated ~ 10 - 8 - 2024 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.registries;

import leaf.cosmere.api.CosmereAPI;
import com.mojang.serialization.MapCodec;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.worldgen.ChargedSandFeature;
import leaf.cosmere.sandmastery.common.worldgen.DunesDensityFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class SandmasteryDimensions
{
	public static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY_FUNCTION_TYPES =
			DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, Sandmastery.MODID);

	public static final DeferredHolder<MapCodec<? extends DensityFunction>, MapCodec<DunesDensityFunction>> DUNES =
			DENSITY_FUNCTION_TYPES.register("dunes", () -> DunesDensityFunction.CODEC);

	public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Sandmastery.MODID);

	public static final DeferredHolder<Feature<?>, ChargedSandFeature> CHARGED_SAND = FEATURES.register("charged_sand", ChargedSandFeature::new);

	public static final ResourceKey<Level> DAYSIDE_TALDAIN_DIM_KEY =
			ResourceKey.create(
					Registries.DIMENSION,
					Sandmastery.rl("dayside")
			);

	public static void register()
	{
		CosmereAPI.logger.info("Registering sandmastery dimensions");
	}
}
