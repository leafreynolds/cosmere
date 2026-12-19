package leaf.cosmere.feruchemy.common.registries;

import leaf.cosmere.feruchemy.common.Feruchemy;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class FeruchemyBannerPatterns
{
	private FeruchemyBannerPatterns()
	{
	}

	public static final DeferredRegister<BannerPattern> BANNER_PATTERNS = DeferredRegister.create(Registries.BANNER_PATTERN, Feruchemy.MODID);

	public static final RegistryObject<BannerPattern> IRON = BANNER_PATTERNS.register("iron", () -> new BannerPattern("pa1"));
	public static final RegistryObject<BannerPattern> STEEL = BANNER_PATTERNS.register("steel", () -> new BannerPattern("pa2"));
	public static final RegistryObject<BannerPattern> TIN = BANNER_PATTERNS.register("tin", () -> new BannerPattern("pa3"));
	public static final RegistryObject<BannerPattern> PEWTER = BANNER_PATTERNS.register("pewter", () -> new BannerPattern("pa4"));

	public static final RegistryObject<BannerPattern> ZINC = BANNER_PATTERNS.register("zinc", () -> new BannerPattern("ma1"));
	public static final RegistryObject<BannerPattern> BRASS = BANNER_PATTERNS.register("brass", () -> new BannerPattern("ma2"));
	public static final RegistryObject<BannerPattern> COPPER = BANNER_PATTERNS.register("copper", () -> new BannerPattern("ma3"));
	public static final RegistryObject<BannerPattern> BRONZE = BANNER_PATTERNS.register("bronze", () -> new BannerPattern("ma4"));

	public static final RegistryObject<BannerPattern> CHROMIUM = BANNER_PATTERNS.register("chromium", () -> new BannerPattern("ea1"));
	public static final RegistryObject<BannerPattern> NICROSIL = BANNER_PATTERNS.register("nicrosil", () -> new BannerPattern("ea2"));
	public static final RegistryObject<BannerPattern> ALUMINUM = BANNER_PATTERNS.register("aluminum", () -> new BannerPattern("ea3"));
	public static final RegistryObject<BannerPattern> DURALUMIN = BANNER_PATTERNS.register("duralumin", () -> new BannerPattern("ea4"));

	public static final RegistryObject<BannerPattern> CADMIUM = BANNER_PATTERNS.register("cadmium", () -> new BannerPattern("ta1"));
	public static final RegistryObject<BannerPattern> BENDALLOY = BANNER_PATTERNS.register("bendalloy", () -> new BannerPattern("ta2"));
	public static final RegistryObject<BannerPattern> GOLD = BANNER_PATTERNS.register("gold", () -> new BannerPattern("ta3"));
	public static final RegistryObject<BannerPattern> ELECTRUM = BANNER_PATTERNS.register("electrum", () -> new BannerPattern("ta4"));

	public static final RegistryObject<BannerPattern> LERASIUM = BANNER_PATTERNS.register("lerasium", () -> new BannerPattern("ga1"));
	public static final RegistryObject<BannerPattern> ATIUM = BANNER_PATTERNS.register("atium", () -> new BannerPattern("ga2"));
	public static final RegistryObject<BannerPattern> HARMONIUM = BANNER_PATTERNS.register("harmonium", () -> new BannerPattern("ga3"));

}
