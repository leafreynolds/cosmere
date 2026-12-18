package leaf.cosmere.common.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

//build spaces set up in this world
public class StructureBuildData extends SavedData
{
	private static final String NAME = "cosmere_structure_builds";
	private static final String TAG_BUILDS = "Builds";

	private final Map<ResourceLocation, Build> builds = new LinkedHashMap<>();

	//origin is the box's low corner
	public record Build(ResourceLocation id, ResourceKey<Level> dimension, BlockPos origin, Vec3i size,
	                    int floorLayer)
	{
		public BoundingBox box()
		{
			return BoundingBox.fromCorners(origin, origin.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1));
		}

		public BlockPos floor()
		{
			return origin.offset(size.getX() / 2, floorLayer, size.getZ() / 2);
		}

		public CompoundTag save()
		{
			CompoundTag tag = new CompoundTag();
			tag.putString("Id", id.toString());
			tag.putString("Dimension", dimension.location().toString());
			tag.putLong("Origin", origin.asLong());
			tag.putIntArray("Size", new int[]{size.getX(), size.getY(), size.getZ()});
			tag.putInt("FloorLayer", floorLayer);
			return tag;
		}

		public static Optional<Build> load(CompoundTag tag)
		{
			ResourceLocation id = ResourceLocation.tryParse(tag.getString("Id"));
			ResourceLocation dim = ResourceLocation.tryParse(tag.getString("Dimension"));
			int[] size = tag.getIntArray("Size");
			if (id == null || dim == null || size.length != 3)
			{
				return Optional.empty();
			}
			return Optional.of(new Build(id, ResourceKey.create(Registries.DIMENSION, dim),
					BlockPos.of(tag.getLong("Origin")), new Vec3i(size[0], size[1], size[2]),
					tag.getInt("FloorLayer")));
		}
	}

	public static StructureBuildData get(MinecraftServer server)
	{
		return server.overworld().getDataStorage()
				.computeIfAbsent(new SavedData.Factory<>(StructureBuildData::new, StructureBuildData::load), NAME);
	}

	public static StructureBuildData load(CompoundTag tag, HolderLookup.Provider registries)
	{
		StructureBuildData data = new StructureBuildData();
		ListTag list = tag.getList(TAG_BUILDS, Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++)
		{
			Build.load(list.getCompound(i)).ifPresent(b -> data.builds.put(b.id(), b));
		}
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
	{
		ListTag list = new ListTag();
		builds.values().forEach(b -> list.add(b.save()));
		tag.put(TAG_BUILDS, list);
		return tag;
	}

	//one space per id
	public void put(Build build)
	{
		builds.put(build.id(), build);
		setDirty();
	}

	public Optional<Build> get(ResourceLocation id)
	{
		return Optional.ofNullable(builds.get(id));
	}

	public Collection<Build> all()
	{
		return List.copyOf(builds.values());
	}

	//the box you stand in, else the closest
	public Optional<Build> near(ResourceKey<Level> dimension, BlockPos at, int reach)
	{
		return builds.values().stream()
				.filter(b -> b.dimension().equals(dimension))
				.filter(b -> b.box().inflatedBy(reach).isInside(at))
				.min(Comparator.comparingDouble(b -> b.box().getCenter().distSqr(at)));
	}
}
