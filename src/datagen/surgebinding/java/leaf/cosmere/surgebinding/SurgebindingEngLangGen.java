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
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.neoforged.neoforge.common.data.LanguageProvider;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
		addBiomes();
		addOathgate();
		addHighstorm();
		addStormLedger();
	}

	private void addHighstorm()
	{
		String subtitles = "subtitles.surgebinding.highstorm.";
		add(subtitles + "roar", "Highstorm rumbles");
		add(subtitles + "wind", "Wind howls");
		add(subtitles + "distant_thunder", "Distant thunder rolls");

		String command = "command.surgebinding.storm.";
		add(command + "info", "Year %s, day %s, %s. Here: %s, intensity %s");
		add(command + "arrival", "Storm reaches you on day %s, in %s days, lasting %s hours");
		add(command + "now", "The next highstorm reaches you in thirty seconds");
		add(command + "middle", "You are in the middle of the next highstorm");
		add(command + "after", "After the highstorm");
		add(command + "shift", "Moved the highstorm schedule by %s days");
		add(command + "none", "No highstorm is coming");
		add(command + "not_roshar", "Only Roshar has Highstorms");
	}

	private void addStormLedger()
	{
		add(SurgebindingItems.STORMWARDEN_LEDGER.get().getDescriptionId(), "Stormwarden's Ledger");
		String gui = "gui.surgebinding.storm_ledger.";
		add(gui + "date", "Year %s, day %s");
		add(gui + "season.quickening", "Quickening toward Midpeace");
		add(gui + "season.midpeace", "Midpeace, the storms hold off");
		add(gui + "season.slowing", "Slowing toward the Weeping");
		add(gui + "season.weeping", "The Weeping, no storms until it ends");
		add(gui + "no_calendar", "The Rosharan calendar can't be read here");
		add(gui + "gaps", "Days between logged storms");
		add(gui + "logged", "%s storms logged");
		add(gui + "not_enough", "Not enough storms logged to guess the next one");
		add(gui + "window", "Next storm here between day %s and day %s");
		add(gui + "window_last", "Next storm at the last logged place between day %s and day %s");
		add(gui + "storm_logged", "Storm logged");
		add(gui + "already_logged", "This storm is already in the ledger");
		add(gui + "no_storm", "No storm in sight to log");
		add(gui + "how_to_log", "Sneak and use to log a storm");
	}

	private void addOathgate()
	{
		String key = "message.surgebinding.oathgate.";
		add(key + "dead_blade", "The lock will not turn.");
		add(key + "no_blade", "Something is missing.");
		add(key + "no_room", "This oathgate appears to be missing it's lamps");
		add(key + "no_pair", "This Oathgate leads nowhere");
		add(key + "no_shadesmar", "There is no Shadesmar to reach from here");
		add(key + "not_lit", "All ten lamps must be lit before the gate will turn");
		add(key + "not_enough_light", "Not enough investiture to transport everything.");
		add(key + "locked", "This fabrial appears to be locked.");
		add(key + "unlocked", "Oathgate unlocked: %s");

		String gui = "gui.surgebinding.oathgate.";
		add(gui + "title", "%s Oathgate");
		add(gui + "hand_built", "Hand-built");
		add(gui + "urithiru_platform", "Urithiru, %s platform");
		add(gui + "shadesmar", "Shadesmar");
		add(gui + "physical", "Physical Realm");
		add(gui + "locked", "Locked");
		add(gui + "travel", "Travel");
		add(gui + "hold", "(hold)");
		add(gui + "drain", "The lamps give %s BEU");
		add(gui + "cost", "You pay %s BEU of %s BEU at hand");
		add(gui + "short", "Not enough Stormlight");
		//oathgate advancements
		advancement(SurgebindingAdvancementGen.ROOT,
				"Roshar",
				"Reach Roshar or Shadesmar");
		advancement(SurgebindingAdvancementGen.FIND_OATHGATE,
				"The Ancient Gates",
				"Find one of the Oathgates");
		advancement(SurgebindingAdvancementGen.USE_OATHGATE,
				"Turn the Key",
				"Travel through an Oathgate");
		advancement(SurgebindingAdvancementGen.OATHGATE_SHADESMAR,
				"Beyond the Physical",
				"Cross into Shadesmar through an Oathgate");
		advancement(SurgebindingAdvancementGen.URITHIRU,
				"The Tower",
				"Stand on one of the Oathgate platforms at Urithiru");

		for (String location : OathgateSites.LOCATIONS)
		{
			add(gui + "site." + location, StringHelper.fixCapitalisation(location));
		}
	}

	private void advancement(ResourceLocation id, String title, String description)
	{
		add(SurgebindingAdvancementGen.titleKey(id), title);
		add(SurgebindingAdvancementGen.descriptionKey(id), description);
	}

	private void addBiomes()
	{
		for (ResourceKey<Biome> biome : Stream.concat(SurgebindingBiomes.ROSHAR_MAP_BIOMES.stream(),
				SurgebindingBiomes.SHADESMAR_BIOMES.stream()).toList())
		{
			String path = biome.location().getPath();
			String name = Arrays.stream(path.split("_"))
					.map(word -> word.equals("of")
					             ? word
					              : Character.toUpperCase(word.charAt(0)) + word.substring(1))
					.collect(Collectors.joining(" "));
			add("biome." + Surgebinding.MODID + "." + path, name);
		}
	}


	private void addItemsAndBlocks()
	{
		//Items and Blocks
		List<Item> customNames = List.of(
				SurgebindingItems.RADIANT_ORDER_BANNER_PATTER.get(),
				SurgebindingItems.SURGE_BANNER_PATTERN.get(),
				SurgebindingItems.STORMWARDEN_LEDGER.get());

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
		add("item.surgebinding.knobweed_sap.fill", "%s of %s reeds milked");
		add("container.surgebinding.highstorm_basket", "Highstorm Basket");
		add(SurgebindingFluids.BEADS.getBlock().getDescriptionId(), "Shadesmar Beads");
		add(SurgebindingFluids.EMERALD_POOL.getBlock().getDescriptionId(), "Emerald Pool");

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
		add("death.attack.surgebinding.highstorm", "%1$s was dashed against the stones by the highstorm");
		add("death.attack.surgebinding.blackbane", "%1$s was poisoned with blackbane");
		add("death.attack.surgebinding.blackbane.player", "%1$s was poisoned with blackbane by %2$s");
		add(SurgebindingEffects.BLACKBANE.get().getDescriptionId(), "Blackbane");
		add("item.minecraft.potion.effect.blackbane", "Potion of Blackbane");
		add("item.minecraft.splash_potion.effect.blackbane", "Splash Potion of Blackbane");
		add("item.minecraft.lingering_potion.effect.blackbane", "Lingering Potion of Blackbane");
		add("item.minecraft.tipped_arrow.effect.blackbane", "Arrow of Blackbane");
		add("death.attack.surgebinding.highstorm.player", "%1$s was dashed against the stones by the highstorm while fighting %2$s");
	}

	private void addMobEffects()
	{

	}

	private void addCurioIdentifiers()
	{

	}

	private void addConfigs()
	{
		ConfigLangHelper.addConfigs(this, Surgebinding.MODID, SurgebindingConfigs.SERVER, SurgebindingConfigs.CLIENT);

	}

	private void addCommands()
	{
		add("command.surgebinding.test.kit", "Gave the %s kit to %s");
		add("command.surgebinding.test.location", "Sent %s to %s in %s");
		add("command.surgebinding.test.location.unknown", "No roshar site called %s");

		String structure = "command.surgebinding.structure.";
		add(structure + "no_keyhole", "There is no Oathgate keyhole");
		add(structure + "far_keyhole", "The keyhole is more than 16 blocks from the centre");
		add(structure + "lamps", "The keyhole needs ten gemstone lamps within 16 blocks of the centre");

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
