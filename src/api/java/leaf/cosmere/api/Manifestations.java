/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api;

import leaf.cosmere.api.investiture.Planet;
import leaf.cosmere.api.manifestation.Manifestation;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public class Manifestations
{
	public final static int ALLOMANCY_ID = 1;
	public final static int FERUCHEMY_ID = 2;
	public final static int HEMALURGY_ID = 7;//yes I know. Didn't add this till way later and now I'm too afraid to change it... todo: change it
	public final static int SURGEBINDING_ID = 3;
	public final static int AONDOR_ID = 4;
	public final static int AWAKENING_ID = 5;
	public final static int SANDMASTERY_ID = 6;
	public final static int AVIAR_ID = 8;

	public enum ManifestationTypes
	{
		NONE(0, null),
		//Allomancy Section
		ALLOMANCY(ALLOMANCY_ID, Planet.SCADRIAL),

		//Feruchemy Section
		FERUCHEMY(FERUCHEMY_ID, Planet.SCADRIAL),

		//Hemalurgy Section
		//is technically scadrial, but we know it can work everywhere?
		//marking this as scadrial doesn't actually stop people using it
		HEMALURGY(HEMALURGY_ID, Planet.SCADRIAL),

		//Knight Radiant Section
		SURGEBINDING(SURGEBINDING_ID, Planet.ROSHAR),

		// AonDor
		AON_DOR(AONDOR_ID, Planet.SEL),

		// AonDor
		AWAKENING(AWAKENING_ID, Planet.NALTHIS),

		// Taldain's Sand Mastery
		SANDMASTERY(SANDMASTERY_ID, Planet.TALDAIN),

		// Aviar
		AVIAR(AVIAR_ID, Planet.FIRST_OF_THE_SUN);


		ManifestationTypes(int id, @Nullable Planet planet)
		{
			this.id = id;
			this.planet = planet;
		}

		final int id;

		//the planet these powers draw from, null for NONE
		@Nullable
		final Planet planet;

		@Nullable
		public Planet getPlanet()
		{
			return planet;
		}

		public int getID()
		{
			return id;
		}


		public static Optional<ManifestationTypes> valueOf(int value)
		{
			return Arrays.stream(values())
					.filter(powerTypes -> powerTypes.id == value)
					.findFirst();
		}


		public String getName()
		{
			return this.name().toLowerCase(Locale.ROOT);
		}

		public Manifestation getManifestation(int powerID)
		{
			switch (this)
			{
				case ALLOMANCY:
				case FERUCHEMY:
					Optional<Metals.MetalType> metalType = Metals.MetalType.valueOf(powerID);
					if (metalType.isPresent())
					{
						return CosmereAPI.manifestationRegistry().get(ResourceLocation.fromNamespaceAndPath(this.getName(), metalType.get().getName()));
					}
					break;
				case SURGEBINDING:
					Optional<Roshar.Surges> value = Roshar.Surges.valueOf(powerID);
					if (value.isPresent())
					{
						return CosmereAPI.manifestationRegistry().get(ResourceLocation.fromNamespaceAndPath(this.getName(), value.get().getName()));
					}
					break;
				case AON_DOR:
					break;
				case AWAKENING:
					break;
				case SANDMASTERY:
					Optional<Taldain.Mastery> masteryStyle = Taldain.Mastery.valueOf(powerID);
					if (masteryStyle.isPresent())
					{
						return CosmereAPI.manifestationRegistry().get(ResourceLocation.fromNamespaceAndPath(this.getName(), masteryStyle.get().getName()));
					}
					break;
			}
			return CosmereAPI.manifestationRegistry().get(ResourceLocation.fromNamespaceAndPath("cosmere", "none"));
		}

		public int getNumberOfManifestations()
		{
			switch (this)
			{
				case ALLOMANCY:
				case FERUCHEMY:
					return 17;
				case SURGEBINDING:
					return 10;
				case AON_DOR:
				case AWAKENING:
					break;
				case SANDMASTERY:
					return 5;
			}
			return 0;
		}
	}

}
