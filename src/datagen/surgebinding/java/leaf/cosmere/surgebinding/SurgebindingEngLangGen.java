/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding;

import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.ConfigLangHelper;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.helpers.RegistryHelper;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.providers.IEntityTypeProvider;
import leaf.cosmere.api.text.StringHelper;
import leaf.cosmere.common.registration.impl.ManifestationRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.neoforged.neoforge.common.data.LanguageProvider;

import java.util.List;

import static leaf.cosmere.api.Constants.Strings.*;
import static leaf.cosmere.surgebinding.common.registries.SurgebindingAttributes.SURGEBINDING_ATTRIBUTES;

public class SurgebindingEngLangGen extends LanguageProvider
{
	final String advancementTitleFormat = "advancements.surgebinding.%s.title";
	final String advancementDescriptionFormat = "advancements.surgebinding.%s.description";

	public SurgebindingEngLangGen(PackOutput output)
	{
		super(output, Surgebinding.MODID, "en_us");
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
		addCreativeTabs();
		addTooltips();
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
		List<Item> customNames = List.of(SurgebindingItems.RADIANT_ORDER_BANNER_PATTER.get(), SurgebindingItems.SURGE_BANNER_PATTERN.get());
		for (Item item : BuiltInRegistries.ITEM)
		{
			final ResourceLocation registryName = RegistryHelper.get(item);
			if (registryName.getNamespace().contentEquals(Surgebinding.MODID))
			{
				String localisedString = StringHelper.fixCapitalisation(registryName.getPath());
				if (!customNames.contains(item))
				{
					add(item.getDescriptionId(), localisedString);
				}
			}
		}
		add("item.surgebinding.surge_banner_pattern", "Banner Pattern");
		add("item.surgebinding.radiant_order_banner_pattern", "Banner Pattern");
		add("item.surgebinding.surge_banner_pattern.desc", "Surge");
		add("item.surgebinding.radiant_order_banner_pattern.desc", "Radiant Order");

		addBannerPatterns();
	}

	private void addBannerPatterns()
	{
		for (ResourceKey<BannerPattern> key : SurgebindingBannerPatterns.ALL)
		{
			final String name = key.location().getPath();
			final String patternKey = "block.minecraft.banner." + name + "." + Surgebinding.MODID;
			final String patternName = StringHelper.fixCapitalisation(name);
			add(patternKey, patternName);

			//1.21 tooltips add the dye colour
			for (DyeColor color : DyeColor.values())
			{
				add(patternKey + "." + color.getName(),
						StringHelper.fixCapitalisation(color.getName()) + " " + patternName);
			}
		}
	}

	private void addEntities()
	{
		for (IEntityTypeProvider type : SurgebindingEntityTypes.ENTITY_TYPES.getAllEntityTypes())
		{
			final ResourceLocation id = type.getRegistryName();
			add(type.getEntityType().getDescriptionId(), StringHelper.fixCapitalisation(id.getPath()));
		}
	}

	private void addAdvancements()
	{
		Manifestations.ManifestationTypes value = Manifestations.ManifestationTypes.SURGEBINDING;
		{
			add(String.format(advancementTitleFormat, value.getName()), StringHelper.fixCapitalisation(value.getName()));
			add(String.format(advancementDescriptionFormat, value.getName()), "Test description: " + StringHelper.fixCapitalisation(value.getName()));
		}
	}

	private void addManifestations()
	{
		for (ManifestationRegistryObject<Manifestation> manifestationRegistryObject : SurgebindingManifestations.SURGEBINDING_POWERS.values())
		{
			Manifestation manifestation = manifestationRegistryObject.getManifestation();

			//power type
			String key = manifestation.getTranslationKey();
			String name = manifestation.getName();

			//description
			String description = "Needs description";

			String tabName = manifestation.getManifestationType().getName();

			add(String.format(advancementTitleFormat, tabName + "." + name), StringHelper.fixCapitalisation(name));
			add(String.format(advancementDescriptionFormat, tabName + "." + name), "Test description: " + StringHelper.fixCapitalisation(name));

			//Name
			add(key, StringHelper.fixCapitalisation(name));

			//todo decide about manifestation descriptions?
			final ResourceLocation regName = manifestation.getRegistryName();
			add("manifestation." + regName.getNamespace() + "." + regName.getPath() + ".description", description);
		}

	}

	private void addAttributes()
	{
		//Attributes
		SURGEBINDING_ATTRIBUTES.forEach((surgeType, registryObject) ->
		{
			final String descriptionId = registryObject.getAttribute().getDescriptionId();

			String name = "Surge of " + StringHelper.fixCapitalisation(surgeType.getName());
			// Attributes are the powers themselves, they need their own names.
			add(descriptionId, name);
		});
	}

	private void addPatchouli()
	{
		//todo surgebinding patchouli localisation
	}


	private void addCreativeTabs()
	{
		//ItemGroups/Tabs
		add("tabs.surgebinding.items", "Surgebinding");
		add("tabs.surgebinding.gems", "Gems");
		add("tooltip.surgebinding.gem_cut.flawed", "Flawed cut");
		add("tooltip.surgebinding.gem_cut.fine", "Fine cut");
		add("tooltip.surgebinding.gem_cut.perfect", "Perfect cut");
		add("tooltip.surgebinding.gem_stormlight", "Stormlight: %s/%s BEU");

	}

	private void addTooltips()
	{
		add("jei.surgebinding.gem_cutting", "Gem Cutting");
		add("jei.surgebinding.gem_cutting.whole", "Use on the station");
		add("jei.surgebinding.gem_cutting.spheres", "Crouch and use on the station");
		add("jei.surgebinding.gem_cutting.chance", "%s%% chance");
		add("jei.surgebinding.gem_cutting.up_to", "Random amount, up to %s");
		add("jei.surgebinding.info.spheres",
				"Spheres are cut from uncut gems. Crouch and use an uncut gem on a Gem Cutting Station "
						+ "and it breaks into broams, marks and chips of that gem, set in glass. "
						+ "Some of the stone is lost in the cutting, and bigger stones give more spheres.");
		add("jei.surgebinding.info.cut_gems",
				"Use an uncut gem on a Gem Cutting Station to cut it whole. "
						+ "The cut gem keeps the stone's size, and luck decides whether the cut is flawed, fine or perfect. "
						+ "Cut gems hold more Stormlight than uncut ones, and better cuts leak it slower.");
		add("jei.surgebinding.info.gem_cutting_station",
				"Use an uncut gem on the station to cut it into one whole gem. "
						+ "Crouch while using it to cut the gem into spheres instead.");
	}

	private void addDamageSources()
	{
	}

	private void addMobEffects()
	{

	}

	private void addCurioIdentifiers()
	{

	}

	private void addConfigs()
	{
		ConfigLangHelper.addConfigs(this, Surgebinding.MODID, SurgebindingConfigs.SERVER);

	}

	private void addCommands()
	{
		add("command.surgebinding.test.kit", "Gave the %s kit to %s");

	}

	private void addKeybindings()
	{
		add(KEY_SHARDBLADE, "Summon/Dismiss Shardblade");
		add(KEY_REQUEST_STORMLIGHT, "Request Stormlight");
		add(KEY_DISPATCH_STORMLIGHT, "Dispatch Stormlight");
		add(KEY_LASH, "Lash Self");
		add(KEY_UNLASH, "Release Lashing");
		add(KEY_REDIRECT_MODIFIER, "Redirect Modifier (Lash replaces all Lashings)");
		add(KEY_LASH_MODIFIER, "Lashing Modifier (Half / Release All)");
		add(KEYS_SURGEBINDING_CATEGORY, "Surgebinding");
	}

	private void addStats()
	{

	}
}
