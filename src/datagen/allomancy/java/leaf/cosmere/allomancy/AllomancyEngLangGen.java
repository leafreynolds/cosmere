/*
 * File updated ~ 20 - 11 - 2024 ~ Leaf
 */

package leaf.cosmere.allomancy;

import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.ConfigLangHelper;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.manifestation.AllomancyManifestation;
import leaf.cosmere.allomancy.common.registries.AllomancyEffects;
import leaf.cosmere.allomancy.common.registries.AllomancyEntityTypes;
import leaf.cosmere.allomancy.common.registries.AllomancyManifestations;
import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.helpers.RegistryHelper;
import leaf.cosmere.api.providers.ICosmereEffectProvider;
import leaf.cosmere.api.providers.IEntityTypeProvider;
import leaf.cosmere.api.providers.IMobEffectProvider;
import leaf.cosmere.api.text.StringHelper;
import leaf.cosmere.common.registration.impl.ManifestationRegistryObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.data.LanguageProvider;

import java.util.Arrays;
import java.util.Locale;

import static leaf.cosmere.allomancy.common.registries.AllomancyAttributes.ALLOMANCY_ATTRIBUTES;
import static leaf.cosmere.api.Constants.Strings.*;

public class AllomancyEngLangGen extends LanguageProvider
{
	final String advancementTitleFormat = "advancements.allomancy.%s.title";
	final String advancementDescriptionFormat = "advancements.allomancy.%s.description";

	public AllomancyEngLangGen(PackOutput output)
	{
		super(output, Allomancy.MODID, "en_us");
	}

	@Override
	protected void addTranslations()
	{
		addItemsAndBlocks();
		addEntities();
		addAdvancements();
		addManifestations();
		addAttributes();
		addPatchouli();
		addTooltips();
		addCreativeTabs();
		addDamageSources();
		addMobEffects();
		addCurioIdentifiers();
		addConfigs();
		addCommands();
		addKeybindings();
		addStats();

	}


	private void addItemsAndBlocks()
	{
		//Items and Blocks
		for (Item item : BuiltInRegistries.ITEM)
		{
			final ResourceLocation registryName = RegistryHelper.get(item);
			if (registryName.getNamespace().contentEquals(Allomancy.MODID))
			{
				String localisedString = StringHelper.fixCapitalisation(registryName.getPath());

				add(item.getDescriptionId(), localisedString);
			}
		}
	}

	private void addEntities()
	{
		//Entities
		for (IEntityTypeProvider type : AllomancyEntityTypes.ENTITY_TYPES.getAllEntityTypes())
		{
			final ResourceLocation id = type.getRegistryName();
			add(type.getEntityType().getDescriptionId(), StringHelper.fixCapitalisation(id.getPath()));
		}
	}

	private void addAdvancements()
	{
		//innate
		Manifestations.ManifestationTypes value = Manifestations.ManifestationTypes.ALLOMANCY;
		{
			add(String.format(advancementTitleFormat, value.getName()), StringHelper.fixCapitalisation(value.getName()));
			add(String.format(advancementDescriptionFormat, value.getName()), "Test description: " + StringHelper.fixCapitalisation(value.getName()));
		}
	}

	private void addManifestations()
	{
		for (ManifestationRegistryObject<AllomancyManifestation> manifestationRegistryObject : AllomancyManifestations.ALLOMANCY_POWERS.values())
		{
			AllomancyManifestation manifestation = manifestationRegistryObject.getManifestation();

			//power type
			String key = manifestation.getTranslationKey();

			//description
			String name;
			String description;


			String tabName = manifestation.getManifestationType().getName();
			String metalName = Metals.MetalType.valueOf(manifestation.getPowerID()).get().toString().toLowerCase(Locale.ROOT);

			name = "Allomantic " + metalName;
			description = "Users can burn " + metalName;
			add(String.format(advancementTitleFormat, tabName + "." + metalName), StringHelper.fixCapitalisation(name));
			add(String.format(advancementDescriptionFormat, tabName + "." + metalName), "Test description: " + StringHelper.fixCapitalisation(name));

			//Name
			add(key, StringHelper.fixCapitalisation(name));

			//todo decide about manifestation descriptions?
			final ResourceLocation regName = manifestation.getRegistryName();
			add("manifestation." + regName.getNamespace() + "." + regName.getPath() + ".description", description);
		}


		//work through each metal and generate localisation for related things.
		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			if (metalType.hasAssociatedManifestation())
			{
				final String mistingName = metalType.getMistingName();
				add("allomancy." + mistingName, StringHelper.fixCapitalisation(mistingName));
			}
		}
	}

	private void addAttributes()
	{
		//Attributes
		ALLOMANCY_ATTRIBUTES.forEach((metalType, registryObject) ->
		{
			final String descriptionId = registryObject.getAttribute().getDescriptionId();

			String name = "Allomantic " + metalType.getName();
			// Attributes are the powers themselves, they need their own names.
			add(descriptionId, StringHelper.fixCapitalisation(name));
		});
	}

	private void addPatchouli()
	{
		//work through each metal and generate localisation for related things.
		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			final String name = metalType.getName();
			final String mistingName = metalType.getMistingName();
			String a = name + " - " + mistingName;
			String aKey = metalType.getName();
			String allomancyGuide = "entry." + aKey;
			add(allomancyGuide, StringHelper.fixCapitalisation(a));
		}
	}

	private void addTooltips()
	{
		add("tooltip.cosmere.metals.contained", "Contained Metals:");
	}

	private void addCreativeTabs()
	{
		//ItemGroups/Tabs
		add("tabs.allomancy.items", "Allomancy");
	}

	private void addDamageSources()
	{
		//Damage Sources
		add("death.attack.allomancy.pewter_delayed_damage", "%1$s stopped burning pewter and succumbed to their wounds");
		add("death.attack.allomancy.pewter_delayed_damage.player", "%1$s stopped burning pewter while fighting %2$s and succumbed to their wounds");
	}

	private void addMobEffects()
	{
		//
		for (ICosmereEffectProvider effect : AllomancyEffects.EFFECTS.getEffectsInRegistry())
		{
			add(effect.getEffect().getTranslationKey(), StringHelper.fixCapitalisation(effect.getRegistryName().getPath()));
		}

		for (IMobEffectProvider effect : AllomancyEffects.MOB_EFFECTS.getAllMobEffects())
		{
			add(effect.getMobEffect().getDescriptionId(), StringHelper.fixCapitalisation(effect.getRegistryName().getPath()));
		}
	}

	private void addCurioIdentifiers()
	{

	}

	private void addConfigs()
	{
		ConfigLangHelper.addConfigs(this, Allomancy.MODID, AllomancyConfigs.SERVER, AllomancyConfigs.CLIENT);
		add("config.jade.plugin_allomancy.bronze_seeker_tooltip", "Seeker Tooltip");
	}

	private void addCommands()
	{
		add("command.allomancy.mists.unavailable", "Mists are only on Scadrial and need the overworld");
		add("command.allomancy.mists.set.on", "Mists forced on");
		add("command.allomancy.mists.set.off", "Mists forced off");
		add("command.allomancy.mists.set.none", "Mist override cleared");
		add("command.allomancy.mists.state.true", "enabled");
		add("command.allomancy.mists.state.false", "disabled in config");
		add("command.allomancy.mists.status.enabled", "Mists: %s");
		add("command.allomancy.mists.status.now", "Tonight strength %s, sight %s blocks");
		add("command.allomancy.mists.status.current", "Strength right now %s");
		add("command.allomancy.mists.status.override", "Override: %s");
		add("command.allomancy.mists.status.night", "Misty night in %s days, strength %s");
		add("command.allomancy.mists.status.none", "No misty nights found ahead");
	}

	private void addKeybindings()
	{
		//KeyBindings
		add(KEY_ALLOMANCY_STEEL_PUSH, "Push");
		add(KEY_ALLOMANCY_IRON_PULL, "Pull");
		add(KEY_ALLOMANCY_RIOT, "Riot");
		add(KEY_ALLOMANCY_SOOTHE, "Soothe");
	}

	private void addStats()
	{
		//stats
		Arrays.stream(EnumUtils.METAL_TYPES)
				.filter(Metals.MetalType::hasAssociatedManifestation).forEach(metalType ->
						add(
								"stat.minecraft.time_since_started_burning_" + metalType.getName(),
								"Time since started burning " + metalType.getName()
						));
	}
}
