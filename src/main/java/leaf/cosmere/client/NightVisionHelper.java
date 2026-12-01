package leaf.cosmere.client;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.InterpolatedValue;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.math.MathHelper;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.registration.impl.AttributeRegistryObject;
import leaf.cosmere.common.registry.AttributesRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

//pack night vision, smoothed per tick
public final class NightVisionHelper
{
	private static final ResourceLocation TIN_RL =
			ResourceLocation.fromNamespaceAndPath(
					"allomancy",
					Metals.MetalType.TIN.getName());

	private static final InterpolatedValue NIGHT_VISION =
			new InterpolatedValue(0);

	private NightVisionHelper()
	{
	}

	public static void tick()
	{
		if (!(Minecraft.getInstance().getCameraEntity()
				instanceof Player clientPlayer))
		{
			return;
		}

		final Optional<ISpiritweb> spiritwebOpt =
				SpiritwebCapability.get(clientPlayer);
		float tinAlloVal = 0;

		if (spiritwebOpt.isPresent())
		{
			ISpiritweb spiritweb = spiritwebOpt.get();
			final Manifestation tinAllomancy = CosmereAPI.manifestationRegistry()
					.getOptional(TIN_RL)
					.orElse(null);
			if (spiritweb instanceof SpiritwebCapability data
					&& tinAllomancy != null
					&& tinAllomancy.isActive(spiritweb))
			{
				//burning or flaring strength
				float currentBurnStrength = (float) (
						tinAllomancy.getStrength(data, false)
								* data.getMode(tinAllomancy));
				final RangedAttribute attribute =
						(RangedAttribute) tinAllomancy.getAttribute().value();
				float maxTinFlareStrengthPossible =
						(float) (attribute.getMaxValue() * 2);

				//tin takes actual strength into account, as compared to total possible strength including flaring.
				//todo - move the min/max night vision to config, ideally server side that gets synced to client
				tinAlloVal = Mth.lerp(
						MathHelper.clamp01(
								currentBurnStrength / maxTinFlareStrengthPossible),
						0.0f,
						0.95f);
			}
		}

		final AttributeRegistryObject<Attribute> attributeRegistryObject =
				AttributesRegistry.NIGHT_VISION_ATTRIBUTE;
		AttributeInstance attribute =
				clientPlayer.getAttribute(attributeRegistryObject.getHolder());
		final float v = attribute != null ? (float) attribute.getValue() : 0;
		final float total = v + tinAlloVal;

		//I know I shouldn't be changing the default value, but it's just so gosh darned convenient
		NIGHT_VISION.setDefaultValue(MathHelper.clamp01(total));
		NIGHT_VISION.interpolate();
	}

	public static float value(float partialTick)
	{
		//non player spectate gets none
		if (!(Minecraft.getInstance().getCameraEntity() instanceof Player))
		{
			return 0;
		}
		return NIGHT_VISION.get(partialTick);
	}
}
