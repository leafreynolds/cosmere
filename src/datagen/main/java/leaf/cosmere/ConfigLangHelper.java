package leaf.cosmere;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import leaf.cosmere.api.text.StringHelper;
import leaf.cosmere.common.config.ICosmereConfig;
import net.neoforged.neoforge.common.data.LanguageProvider;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ConfigLangHelper
{
	public static void addConfigs(LanguageProvider lang, String modid, ICosmereConfig... configs)
	{
		Set<String> added = new HashSet<>();
		for (ICosmereConfig config : configs)
		{
			addEntries(lang, modid, config.getConfigSpec().getSpec(), added);
		}
	}

	private static void addEntries(LanguageProvider lang, String modid, UnmodifiableConfig spec, Set<String> added)
	{
		for (Map.Entry<String, Object> entry : spec.valueMap().entrySet())
		{
			if (added.add(entry.getKey()))
			{
				lang.add(modid + ".configuration." + entry.getKey(), toLabel(entry.getKey()));
			}
			if (entry.getValue() instanceof UnmodifiableConfig section)
			{
				addEntries(lang, modid, section, added);
			}
		}
	}

	// "hudXCoordinate" / "aviar_bonus_range" -> "Hud X Coordinate" / "Aviar Bonus Range"
	static String toLabel(String key)
	{
		String spaced = key.replaceAll("([a-z0-9])([A-Z])", "$1 $2").replaceAll("([A-Z])([A-Z][a-z])", "$1 $2");
		return StringHelper.fixCapitalisation(spaced);
	}
}
