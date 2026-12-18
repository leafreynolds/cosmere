package leaf.cosmere.surgebinding.common.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

//runs after the crust so nothing gets buried
public record CremCrustConfiguration(HolderSet<PlacedFeature> after) implements FeatureConfiguration
{
	public static final Codec<CremCrustConfiguration> CODEC = RecordCodecBuilder.create(instance -> instance
			.group(PlacedFeature.LIST_CODEC.fieldOf("after").forGetter(CremCrustConfiguration::after))
			.apply(instance, CremCrustConfiguration::new));
}
