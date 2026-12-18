package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.common.registration.impl.FeatureDeferredRegister;
import leaf.cosmere.common.registration.impl.FeatureRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.worldgen.ChrysalisFeature;
import leaf.cosmere.surgebinding.common.worldgen.CremCrustConfiguration;
import leaf.cosmere.surgebinding.common.worldgen.CremCrustFeature;
import leaf.cosmere.surgebinding.common.worldgen.CremWallsFeature;
import leaf.cosmere.surgebinding.common.worldgen.ShadesmarFloraFeature;
import leaf.cosmere.surgebinding.common.worldgen.horneater.HorneaterLakeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class SurgebindingFeatures
{
	public static final FeatureDeferredRegister FEATURES = new FeatureDeferredRegister(Surgebinding.MODID);

	public static final FeatureRegistryObject<CremCrustConfiguration, CremCrustFeature> CREM_CRUST =
			FEATURES.register("crem_crust", CremCrustFeature::new);

	public static final FeatureRegistryObject<NoneFeatureConfiguration, CremWallsFeature> CREM_WALLS =
			FEATURES.register("crem_walls", CremWallsFeature::new);

	public static final FeatureRegistryObject<NoneFeatureConfiguration, ChrysalisFeature> CHASMFIEND_CHRYSALIS =
			FEATURES.register("chasmfiend_chrysalis", ChrysalisFeature::new);

	public static final FeatureRegistryObject<NoneFeatureConfiguration, ShadesmarFloraFeature> SHADESMAR_FLORA =
			FEATURES.register("shadesmar_flora", ShadesmarFloraFeature::new);

	//crater lakes high in the horneater calderas
	public static final FeatureRegistryObject<NoneFeatureConfiguration, HorneaterLakeFeature> HORNEATER_LAKE =
			FEATURES.register("horneater_lake", HorneaterLakeFeature::new);
}
