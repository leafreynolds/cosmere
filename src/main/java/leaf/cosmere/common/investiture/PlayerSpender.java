/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.investiture;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.investiture.*;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.compat.curios.CuriosCompat;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.IItemHandler;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.List;

//a player paying from everything they carry
public class PlayerSpender implements ISpender
{
	private final Player player;

	public PlayerSpender(Player player)
	{
		this.player = player;
	}

	@Override
	public AccessList access()
	{
		AccessList access = new AccessList().addIdentity(player.getUUID());
		SpiritwebCapability.get(player).ifPresent(spiritweb -> addHomePlanets(spiritweb, access));
		NeoForge.EVENT_BUS.post(new InvestitureAccessEvent(player, access));
		return access;
	}

	@Override
	public double efficiency(InvestitureKey key)
	{
		return NeoForge.EVENT_BUS.post(new InvestitureEfficiencyEvent(player, key)).getEfficiency();
	}

	private static void addHomePlanets(ISpiritweb spiritweb, AccessList access)
	{
		for (Manifestations.ManifestationTypes type : Manifestations.ManifestationTypes.values())
		{
			Planet planet = type.getPlanet();
			if (planet != null && spiritweb.hasManifestationOfType(type))
			{
				access.addPlanet(planet);
			}
		}
	}

	//curios, armour, hotbar, then the rest of the inventory
	@Override
	public List<IInvestitureStore> reachableStores()
	{
		List<IInvestitureStore> stores = new ArrayList<>();

		if (CuriosCompat.CuriosIsPresent())
		{
			CuriosApi.getCuriosInventory(player).ifPresent(curios -> addStores(stores, curios.getEquippedCurios()));
		}

		Inventory inventory = player.getInventory();
		for (ItemStack stack : inventory.armor)
		{
			addStore(stores, stack);
		}
		for (int i = 0; i < Inventory.getSelectionSize(); i++)
		{
			addStore(stores, inventory.items.get(i));
		}
		addStore(stores, player.getOffhandItem());
		for (int i = Inventory.getSelectionSize(); i < inventory.items.size(); i++)
		{
			addStore(stores, inventory.items.get(i));
		}
		return stores;
	}

	private static void addStores(List<IInvestitureStore> stores, IItemHandler handler)
	{
		for (int slot = 0; slot < handler.getSlots(); slot++)
		{
			addStore(stores, handler.getStackInSlot(slot));
		}
	}

	private static void addStore(List<IInvestitureStore> stores, ItemStack stack)
	{
		IInvestitureStore store = CosmereItemCapabilities.getInvestitureStore(stack);
		if (store != null)
		{
			stores.add(store);
		}
	}

	@Override
	public Level level()
	{
		return player.level();
	}

	@Override
	public Vec3 position()
	{
		return player.position();
	}
}
