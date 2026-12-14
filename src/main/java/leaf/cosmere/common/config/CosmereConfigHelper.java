/*
 * File updated ~ 27 - 2 - 2023 ~ Leaf
 */

package leaf.cosmere.common.config;

import leaf.cosmere.client.ConfigScreenRegistration;
import leaf.cosmere.common.Cosmere;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLEnvironment;

public class CosmereConfigHelper
{
	public static void registerConfig(ModContainer modContainer, ICosmereConfig config)
	{
		modContainer.registerConfig(
				config.getConfigType(),
				config.getConfigSpec(),
				Cosmere.MODID + "/" + config.getFileName() + ".toml");

		if (FMLEnvironment.dist.isClient())
		{
			ConfigScreenRegistration.register(modContainer);
		}
	}
}
