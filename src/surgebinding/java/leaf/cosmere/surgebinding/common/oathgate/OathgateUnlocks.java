package leaf.cosmere.surgebinding.common.oathgate;

import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashSet;
import java.util.Set;

//gate locations unlocked in this world
public class OathgateUnlocks extends SavedData
{
	//unlocked from the start
	public static final Set<String> START = Set.of("narak", OathgateSites.URITHIRU);
	private static final String NAME = "surgebinding_oathgates";
	private static final String TAG_UNLOCKED = "Unlocked";

	private final Set<String> unlocked = new LinkedHashSet<>(START);

	public static OathgateUnlocks get(MinecraftServer server)
	{
		return server.overworld().getDataStorage()
				.computeIfAbsent(new SavedData.Factory<>(OathgateUnlocks::new, OathgateUnlocks::load), NAME);
	}

	public static OathgateUnlocks load(CompoundTag tag, HolderLookup.Provider registries)
	{
		OathgateUnlocks data = new OathgateUnlocks();
		ListTag list = tag.getList(TAG_UNLOCKED, Tag.TAG_STRING);
		for (int i = 0; i < list.size(); i++)
		{
			data.unlocked.add(list.getString(i));
		}
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
	{
		ListTag list = new ListTag();
		unlocked.forEach(id -> list.add(StringTag.valueOf(id)));
		tag.put(TAG_UNLOCKED, list);
		return tag;
	}

	public boolean isUnlocked(String location)
	{
		return unlocked.contains(location);
	}

	//true when actively unlocking
	public boolean unlock(String location)
	{
		if (!unlocked.add(location))
		{
			return false;
		}
		setDirty();
		return true;
	}
}
