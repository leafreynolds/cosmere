
/*
 * File updated ~ 28 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.common.properties.PropTypes;
import leaf.cosmere.common.registration.impl.ItemDeferredRegister;
import leaf.cosmere.common.registration.impl.ItemRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.gems.GemData;
import leaf.cosmere.surgebinding.common.gems.GemForm;
import leaf.cosmere.surgebinding.common.gems.Gems;
import leaf.cosmere.surgebinding.common.gems.Sphere;
import leaf.cosmere.surgebinding.common.items.*;
import leaf.cosmere.surgebinding.common.items.tiers.ShardbladeItemTier;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BannerPatternItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;

import java.util.Arrays;
import java.util.Map;

public class SurgebindingItems
{
	private SurgebindingItems()
	{
	}

	public static final ItemDeferredRegister ITEMS = new ItemDeferredRegister(Surgebinding.MODID);


	public static final ShardbladeItemTier SHARDBLADE_ITEM_TIER = new ShardbladeItemTier(10);

	public static final ItemRegistryObject<NightbloodItem> NIGHTBLOOD = ITEMS.register("nightblood", () -> new NightbloodItem(SHARDBLADE_ITEM_TIER, 24, -2.4F, PropTypes.Items.SHARDBLADE.get()));
	public static final ItemRegistryObject<ShardbladeItem> TEST_BLADE = ITEMS.register("test_blade", () -> new ShardbladeItem(SHARDBLADE_ITEM_TIER, 10, -2.4F, PropTypes.Items.SHARDBLADE.get()));
	public static final ItemRegistryObject<ShardbladeItem> SHARDBLADE = ITEMS.register("shardblade", () -> new ShardbladeDynamicItem(SHARDBLADE_ITEM_TIER, 24, -2.4F, PropTypes.Items.SHARDBLADE.get()));
	public static final ItemRegistryObject<ShardbladeItem> MASTER_SWORD = ITEMS.register("master_sword", () -> new ShardbladeItem(SHARDBLADE_ITEM_TIER, 10, -2.4F, PropTypes.Items.SHARDBLADE.get()));

	public static final ItemRegistryObject<ShardplateCurioItem> SHARDPLATE = ITEMS.register("shardplate", () -> new ShardplateCurioItem(PropTypes.Items.SHARDPLATE.get()));

	public static final ItemRegistryObject<BridgeItem> BRIDGE = ITEMS.register("bridge", BridgeItem::new);

	public static final ItemRegistryObject<HeatrialItem> HEATRIAL = ITEMS.register("heatrial", HeatrialItem::new);

	public static final ItemRegistryObject<StormLedgerItem> STORMWARDEN_LEDGER =
			ITEMS.register("stormwarden_ledger", StormLedgerItem::new);

	public static final ItemRegistryObject<BannerPatternItem> SURGE_BANNER_PATTERN = ITEMS.register("surge_banner_pattern", () -> new BannerPatternItem(SurgebindingTags.BannerPatterns.PATTERN_ITEM_SURGE, new Item.Properties().stacksTo(1)));
	public static final ItemRegistryObject<BannerPatternItem> RADIANT_ORDER_BANNER_PATTER = ITEMS.register("radiant_order_banner_pattern", () -> new BannerPatternItem(SurgebindingTags.BannerPatterns.PATTERN_ITEM_RADIANT_ORDER, new Item.Properties().stacksTo(1)));

	public static final Map<Roshar.RadiantOrder, ItemRegistryObject<HonorbladeItem>> HONORBLADES =
			Arrays.stream(EnumUtils.RADIANT_ORDERS)
					.collect(EnumUtils.toEnumMap(
							Roshar.RadiantOrder.class,
							type -> ITEMS.register(
									type.getName() + "_honorblade",
									() -> new HonorbladeItem(type, SHARDBLADE_ITEM_TIER, 24, -2.4F, PropTypes.Items.SHARDBLADE.get())
							)));

	//spheres, a chip, mark or broam of gem in a glass marble
	public static final Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> SPHERE_CHIP =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							type -> ITEMS.register(type.getName() + "_chip",
									() -> gem(type, GemForm.SPHERE, Sphere.CHIP.volume(), 16))
					));

	public static final Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> SPHERE_MARK =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							type -> ITEMS.register(type.getName() + "_mark",
									() -> gem(type, GemForm.SPHERE, Sphere.MARK.volume(), 16))
					));

	public static final Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> SPHERE_BROAM =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							type -> ITEMS.register(type.getName() + "_broam",
									() -> gem(type, GemForm.SPHERE, Sphere.BROAM.volume(), 16))
					));

	//whole stones from ores and gemhearts
	public static final Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> UNCUT_SMALL =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							type -> ITEMS.register(smallUncutName(type),
									() -> gem(type, GemForm.UNCUT, Gems.SMALL_VOLUME, 64))
					));

	public static final Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> UNCUT_MEDIUM =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							type -> ITEMS.register("uncut_" + type.getName() + "_medium",
									() -> gem(type, GemForm.UNCUT, Gems.MEDIUM_VOLUME, 16))
					));

	public static final Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> UNCUT_LARGE =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							type -> ITEMS.register("uncut_" + type.getName() + "_large",
									() -> gem(type, GemForm.UNCUT, Gems.LARGE_VOLUME, 4))
					));

	//whole stones cut at the gem cutting station, these are not spheres
	public static final Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> CUT_SMALL =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							type -> ITEMS.register("cut_" + type.getName() + "_small",
									() -> gem(type, GemForm.CUT, Gems.SMALL_VOLUME, 16))
					));

	public static final Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> CUT_MEDIUM =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							type -> ITEMS.register("cut_" + type.getName() + "_medium",
									() -> gem(type, GemForm.CUT, Gems.MEDIUM_VOLUME, 8))
					));

	public static final Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> CUT_LARGE =
			Arrays.stream(EnumUtils.GEMSTONE_TYPES)
					.collect(EnumUtils.toEnumMap(
							Roshar.Gemstone.class,
							type -> ITEMS.register("cut_" + type.getName() + "_large",
									() -> gem(type, GemForm.CUT, Gems.LARGE_VOLUME, 1))
					));

	public static ItemRegistryObject<GemstoneItem> sphere(Sphere sphere, Roshar.Gemstone gem)
	{
		return spheres(sphere).get(gem);
	}

	public static Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> spheres(Sphere sphere)
	{
		return switch (sphere)
		{
			case CHIP -> SPHERE_CHIP;
			case MARK -> SPHERE_MARK;
			case BROAM -> SPHERE_BROAM;
		};
	}

	public static ItemRegistryObject<GemstoneItem> cut(Roshar.GemSize size, Roshar.Gemstone gem)
	{
		return cuts(size).get(gem);
	}

	public static Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> cuts(Roshar.GemSize size)
	{
		return switch (size)
		{
			case SMALL -> CUT_SMALL;
			case MEDIUM -> CUT_MEDIUM;
			case LARGE -> CUT_LARGE;
		};
	}

	public static Map<Roshar.Gemstone, ItemRegistryObject<GemstoneItem>> uncuts(Roshar.GemSize size)
	{
		return switch (size)
		{
			case SMALL -> UNCUT_SMALL;
			case MEDIUM -> UNCUT_MEDIUM;
			case LARGE -> UNCUT_LARGE;
		};
	}

	public static ItemRegistryObject<GemstoneItem> uncut(Roshar.GemSize size, Roshar.Gemstone gem)
	{
		return uncuts(size).get(gem);
	}

	//vanilla already has diamond, emerald and amethyst items, so ours say rosharan
	private static String smallUncutName(Roshar.Gemstone type)
	{
		return switch (type)
		{
			case DIAMOND, EMERALD, AMETHYST -> "rosharan_" + type.getName();
			default -> type.getName();
		};
	}

	private static GemstoneItem gem(Roshar.Gemstone type, GemForm form, int volume, int stackSize)
	{
		Item.Properties properties = new Item.Properties().stacksTo(stackSize).rarity(Rarity.UNCOMMON);
		return new GemstoneItem(new GemData(type, form, volume), properties);
	}

	public static final ItemRegistryObject<Item> RAW_CHULL_LEG = ITEMS.register("raw_chull_leg", () -> new Item(new Item.Properties()
			.food(new FoodProperties.Builder()
					.nutrition(5)
					.saturationModifier(0.3f)
					.build())));

	public static final ItemRegistryObject<Item> COOKED_CHULL_LEG = ITEMS.register("cooked_chull_leg", () -> new Item(new Item.Properties()
			.food(new FoodProperties.Builder()
					.nutrition(10)
					.saturationModifier(0.8f)
					.build())));

	public static final ItemRegistryObject<Item> RAW_CHULL_MEAT = ITEMS.register("raw_chull_meat", () -> new Item(new Item.Properties()
			.food(new FoodProperties.Builder()
					.nutrition(4)
					.saturationModifier(0.3f)
					.build())));

	public static final ItemRegistryObject<Item> COOKED_CHULL_MEAT = ITEMS.register("cooked_chull_meat", () -> new Item(new Item.Properties()
			.food(new FoodProperties.Builder()
					.nutrition(8)
					.saturationModifier(0.8f)
					.build())));

	public static final ItemRegistryObject<Item> ROCKBUD_HUSK = ITEMS.register("rockbud_husk");

	public static final ItemRegistryObject<WatergourdItem> WATERGOURD = ITEMS.register("watergourd", () -> new WatergourdItem(new Item.Properties()
			.food(new FoodProperties.Builder()
					.nutrition(0)
					.saturationModifier(0f)
					.alwaysEdible()
					.build())
			.stacksTo(16)));

	public static final ItemRegistryObject<Item> LAVIS_GRAIN = ITEMS.register("lavis_grain");

	public static final ItemRegistryObject<Item> LAVIS_RATION = ITEMS.register("lavis_ration", () -> new Item(new Item.Properties()
			.food(new FoodProperties.Builder()
					.nutrition(4)
					.saturationModifier(0.6f)
					.build())));

	public static final ItemRegistryObject<Item> CHOUTA = ITEMS.register("chouta", () -> new Item(new Item.Properties()
			.food(new FoodProperties.Builder()
					.nutrition(6)
					.saturationModifier(0.8f)
					.build())));

	public static final ItemRegistryObject<Item> PILEVINE_FRUIT = ITEMS.register("pilevine_fruit", () -> new Item(new Item.Properties()
			.food(new FoodProperties.Builder()
					.nutrition(3)
					.saturationModifier(0.3f)
					.build())));

	public static final ItemRegistryObject<KnobweedSapItem> KNOBWEED_SAP = ITEMS.register("knobweed_sap", () -> new KnobweedSapItem(new Item.Properties()
			.craftRemainder(Items.GLASS_BOTTLE)
			.food(new FoodProperties.Builder()
					.nutrition(0)
					.saturationModifier(0f)
					.alwaysEdible()
					.build())
			.stacksTo(16)));

	public static final ItemRegistryObject<DeferredSpawnEggItem> CHULL_EGG = ITEMS.registerSpawnEgg(SurgebindingEntityTypes.CHULL, 0x6c482f, 0x8a1a08);
	public static final ItemRegistryObject<DeferredSpawnEggItem> CRYPTIC_EGG = ITEMS.registerSpawnEgg(SurgebindingEntityTypes.CRYPTIC, 0x272727, 0x4d4d4d);
}
