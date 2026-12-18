/*
 * File updated ~ 8 - 10 - 2022 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.registries;

import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.common.compat.dynamickeybinds.PowerKeybinds;
import leaf.cosmere.common.registration.impl.ManifestationDeferredRegister;
import leaf.cosmere.common.registration.impl.ManifestationRegistryObject;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.manifestation.*;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.Map;

import static leaf.cosmere.api.Constants.Strings.KEYS_CATEGORY;
import static leaf.cosmere.sandmastery.common.utils.SandmasteryConstants.*;

public class SandmasteryManifestations
{
	public static final ManifestationDeferredRegister MANIFESTATIONS = new ManifestationDeferredRegister(Sandmastery.MODID);

	public static final Map<Taldain.Mastery, ManifestationRegistryObject<SandmasteryManifestation>> SANDMASTERY_POWERS =
			Arrays.stream(Taldain.Mastery.values())
					.collect(EnumUtils.toEnumMap(
							Taldain.Mastery.class,
							investiture ->
									MANIFESTATIONS.register(
											investiture.getName(),
											() -> makeSandmasteryManifestation(investiture))
					));

	// Keybinds, gated behind the matching power when DynamicKeybinds is installed
	public static final PowerKeybinds.Def KEY_LAUNCH = key(KEY_SANDMASTERY_LAUNCH, Taldain.Mastery.LAUNCH);
	public static final PowerKeybinds.Def KEY_ELEVATE = key(KEY_SANDMASTERY_ELEVATE, Taldain.Mastery.ELEVATE);
	public static final PowerKeybinds.Def KEY_STRIKE = key(KEY_SANDMASTERY_STRIKE, Taldain.Mastery.STRIKE);
	public static final PowerKeybinds.Def KEY_PLATFORM = key(KEY_SANDMASTERY_PLATFORM, Taldain.Mastery.PLATFORM);
	public static final PowerKeybinds.Def KEY_WALL = key(KEY_SANDMASTERY_WALL, Taldain.Mastery.WALL);
	public static final PowerKeybinds.Def KEY_SHIELD = key(KEY_SANDMASTERY_SHIELD, Taldain.Mastery.SHIELD);
	public static final PowerKeybinds.Def KEY_BUILDING = key(KEY_SANDMASTERY_BUILDING, Taldain.Mastery.BUILDING);
	public static final PowerKeybinds.Def KEY_DECOY = key(KEY_SANDMASTERY_DECOY, Taldain.Mastery.DECOY);
	public static final PowerKeybinds.Def KEY_BOOST = PowerKeybinds.add(KEY_SANDMASTERY_BOOST, GLFW.GLFW_KEY_UNKNOWN, KEYS_CATEGORY,
			spiritweb -> spiritweb.hasManifestationOfType(Manifestations.ManifestationTypes.SANDMASTERY));

	private static PowerKeybinds.Def key(String name, Taldain.Mastery mastery)
	{
		return PowerKeybinds.add(name, GLFW.GLFW_KEY_UNKNOWN, KEYS_CATEGORY,
				spiritweb -> spiritweb.hasManifestation(SANDMASTERY_POWERS.get(mastery).getManifestation()));
	}


	private static SandmasteryManifestation makeSandmasteryManifestation(Taldain.Mastery mastery)
	{
		switch (mastery)
		{
			case LAUNCH:
				return new MasteryLaunch(mastery);
			case ELEVATE:
				return new MasteryElevate(mastery);
			case CUSHION:
				return new MasteryCushion(mastery);
			case STRIKE:
				return new MasteryStrike(mastery);
			case PLATFORM:
				return new MasteryPlatform(mastery);
			case STAIR:
				return new MasteryStair(mastery);
			case SHIELD:
				return new MasteryShield(mastery);
			case WALL:
				return new MasteryWall(mastery);
			case BUILDING:
				return new MasteryBuilding(mastery);
			case DECOY:
				return new MasteryDecoy(mastery);
			default:
				return new SandmasteryManifestation(mastery);
		}
	}
}
