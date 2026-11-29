/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.fabrial;

import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.api.investiture.Planet;

import java.util.Set;

//a block or item that turns investiture into an effect, drawing from investiture it can reach
public interface IInvestedDevice
{
	//a device only says the type it runs on
	boolean accepts(InvestitureKey key);

	//planets whose investiture the device can draw on,
	// investiture with no planet works anywhere
	//not actually sure if we will use this? might just end up being roshar and sel for most machines
	Set<Planet> planets();
}
