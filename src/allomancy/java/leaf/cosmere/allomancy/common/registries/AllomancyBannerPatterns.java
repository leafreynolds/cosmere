package leaf.cosmere.allomancy.common.registries;

import leaf.cosmere.allomancy.common.Allomancy;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class AllomancyBannerPatterns
{
	private AllomancyBannerPatterns()
	{
	}

	public static final DeferredRegister<BannerPattern> BANNER_PATTERNS = DeferredRegister.create(Registries.BANNER_PATTERN, Allomancy.MODID);

	public static final RegistryObject<BannerPattern> IRON = BANNER_PATTERNS.register("iron", () -> new BannerPattern("pm1"));
	public static final RegistryObject<BannerPattern> STEEL = BANNER_PATTERNS.register("steel", () -> new BannerPattern("pm2"));
	public static final RegistryObject<BannerPattern> TIN = BANNER_PATTERNS.register("tin", () -> new BannerPattern("pm3"));
	public static final RegistryObject<BannerPattern> PEWTER = BANNER_PATTERNS.register("pewter", () -> new BannerPattern("pm4"));

	public static final RegistryObject<BannerPattern> ZINC = BANNER_PATTERNS.register("zinc", () -> new BannerPattern("mm1"));
	public static final RegistryObject<BannerPattern> BRASS = BANNER_PATTERNS.register("brass", () -> new BannerPattern("mm2"));
	public static final RegistryObject<BannerPattern> COPPER = BANNER_PATTERNS.register("copper", () -> new BannerPattern("mm3"));
	public static final RegistryObject<BannerPattern> BRONZE = BANNER_PATTERNS.register("bronze", () -> new BannerPattern("mm4"));

	public static final RegistryObject<BannerPattern> CHROMIUM = BANNER_PATTERNS.register("chromium", () -> new BannerPattern("em1"));
	public static final RegistryObject<BannerPattern> NICROSIL = BANNER_PATTERNS.register("nicrosil", () -> new BannerPattern("em2"));
	public static final RegistryObject<BannerPattern> ALUMINUM = BANNER_PATTERNS.register("aluminum", () -> new BannerPattern("em3"));
	public static final RegistryObject<BannerPattern> DURALUMIN = BANNER_PATTERNS.register("duralumin", () -> new BannerPattern("em4"));

	public static final RegistryObject<BannerPattern> CADMIUM = BANNER_PATTERNS.register("cadmium", () -> new BannerPattern("tm1"));
	public static final RegistryObject<BannerPattern> BENDALLOY = BANNER_PATTERNS.register("bendalloy", () -> new BannerPattern("tm2"));
	public static final RegistryObject<BannerPattern> GOLD = BANNER_PATTERNS.register("gold", () -> new BannerPattern("tm3"));
	public static final RegistryObject<BannerPattern> ELECTRUM = BANNER_PATTERNS.register("electrum", () -> new BannerPattern("tm4"));

	public static final RegistryObject<BannerPattern> LERASIUM = BANNER_PATTERNS.register("lerasium", () -> new BannerPattern("gm1"));
	public static final RegistryObject<BannerPattern> ATIUM = BANNER_PATTERNS.register("atium", () -> new BannerPattern("gm2"));
	public static final RegistryObject<BannerPattern> MALATIUM = BANNER_PATTERNS.register("malatium", () -> new BannerPattern("gm3"));
	public static final RegistryObject<BannerPattern> HARMONIUM = BANNER_PATTERNS.register("harmonium", () -> new BannerPattern("gm4"));

}
