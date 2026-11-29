/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.investiture;

import leaf.cosmere.api.fabrial.IInvestedDevice;
import leaf.cosmere.api.investiture.*;
import leaf.cosmere.common.cap.CosmereStoreCapabilities;
import leaf.cosmere.common.datamaps.CosmereDataMaps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

//a device block paying from its own stores, then from any store touching one of its faces
//devices have no identity, so only investiture nobody is keyed to works for them
public class DeviceSpender implements ISpender
{
	private final Level level;
	private final BlockPos pos;
	private final IInvestedDevice device;
	private final List<IInvestitureStore> ownStores;

	public DeviceSpender(Level level, BlockPos pos, IInvestedDevice device, List<IInvestitureStore> ownStores)
	{
		this.level = level;
		this.pos = pos;
		this.device = device;
		this.ownStores = ownStores;
	}

	public IInvestedDevice device()
	{
		return device;
	}

	@Override
	public AccessList access()
	{
		AccessList access = new AccessList();
		for (Planet planet : device.planets())
		{
			access.addPlanet(planet);
		}
		return access;
	}

	@Override
	public List<IInvestitureStore> reachableStores()
	{
		List<IInvestitureStore> stores = new ArrayList<>(ownStores);
		for (Direction direction : Direction.values())
		{
			//asked for by the face that touches this device
			IInvestitureStore neighbour = CosmereStoreCapabilities.getBlockStore(level, pos.relative(direction), direction.getOpposite());
			if (neighbour != null && !stores.contains(neighbour))
			{
				stores.add(neighbour);
			}
		}
		return stores;
	}

	//set per block by the cosmere:device_efficiency data map
	@Override
	public double efficiency(InvestitureKey key)
	{
		return CosmereDataMaps.getDeviceEfficiency(level.getBlockState(pos).getBlock());
	}

	@Override
	public Level level()
	{
		return level;
	}

	@Override
	public Vec3 position()
	{
		return Vec3.atCenterOf(pos);
	}

	public boolean pay(long cost)
	{
		return InvestiturePayments.pay(this, cost, device::accepts);
	}

	public boolean canPay(long cost)
	{
		return InvestiturePayments.canPay(this, cost, device::accepts);
	}
}
