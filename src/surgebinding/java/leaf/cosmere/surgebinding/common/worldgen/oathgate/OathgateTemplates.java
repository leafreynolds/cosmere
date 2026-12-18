package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import leaf.cosmere.common.structure.StructureBuilds;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

//templates face south, structure void keeps, air clears
public final class OathgateTemplates
{
	//rooms never reach the terrain
	public static final int PHYSICAL_GROUND_LAYER = -1;
	public static final int COGNITIVE_GROUND_LAYER = 0;
	public static final int COGNITIVE_FLOOR_DEPTH = 8;
	public static final Vec3i BUILD_SIZE = new Vec3i(47, 48, 47);
	public static final int ROOM_LIMIT = 16;

	public record Entry(BlockPos pos, BlockState state)
	{
	}

	//footprint ignores ramps
	public record Template(Vec3i size, List<Entry> blocks, int footprint, double[] layerRadius)
	{
		public int half()
		{
			return Math.max(size.getX(), size.getZ()) / 2;
		}

		public double radiusAt(int layer)
		{
			return layer < 0 || layer >= layerRadius.length ? 0 : layerRadius[layer];
		}
	}

	private static final Map<StructureTemplate, Template> PARSED = Collections.synchronizedMap(new WeakHashMap<>());

	private OathgateTemplates()
	{
	}

	public static ResourceLocation id(OathgateKind kind, String site)
	{
		String name = site.startsWith("urithiru_") ? site.substring("urithiru_".length()) : site;
		return Surgebinding.rl("oathgate/" + kind.getSerializedName() + "/" + name);
	}

	public static void registerBuildPresets()
	{
		for (OathgateKind kind : OathgateKind.values())
		{
			int floor = kind.cognitive() ? COGNITIVE_FLOOR_DEPTH + COGNITIVE_GROUND_LAYER : 0;
			StructureBuilds.Check check = kind.cognitive() ? OathgateTemplates::checkPlatform : OathgateTemplates::checkRoom;
			StructureBuilds.register(Surgebinding.rl("oathgate/" + kind.getSerializedName() + "/").toString(),
					new StructureBuilds.Preset(BUILD_SIZE, floor, check));
		}
	}

	private static List<BlockPos> keyholes(ServerLevel level, BoundingBox box)
	{
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
		{
			if (level.getBlockState(p).is(SurgebindingBlocks.OATHGATE_KEYHOLE.getBlock()))
			{
				out.add(p.immutable());
			}
		}
		return out;
	}

	private static double fromCentre(BoundingBox box, BlockPos p)
	{
		return Math.hypot(p.getX() - box.getCenter().getX(), p.getZ() - box.getCenter().getZ());
	}

	private static List<Component> checkRoom(ServerLevel level, BoundingBox box)
	{
		List<BlockPos> keyholes = keyholes(level, box);
		if (keyholes.isEmpty())
		{
			return List.of(problem("no_keyhole", "There is no Oathgate keyhole"));
		}
		if (keyholes.stream().noneMatch(k -> fromCentre(box, k) <= ROOM_LIMIT))
		{
			return List.of(problem("far_keyhole", "The keyhole is more than 16 blocks from the centre"));
		}
		//only lamps inside the box ship
		long lamps = 0;
		for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
		{
			if (fromCentre(box, p) <= ROOM_LIMIT && level.getBlockState(p).is(SurgebindingBlocks.OATHGATE_LAMP.getBlock()))
			{
				lamps++;
			}
		}
		if (lamps >= OathgateTravel.LAMPS)
		{
			return List.of();
		}
		return List.of(problem("lamps", "The keyhole needs ten gemstone lamps within 16 blocks of the centre"));
	}

	private static List<Component> checkPlatform(ServerLevel level, BoundingBox box)
	{
		return keyholes(level, box).isEmpty()
		       ? List.of(problem("no_keyhole", "There is no Oathgate keyhole"))
		       : List.of();
	}

	private static Component problem(String key, String fallback)
	{
		return Component.translatableWithFallback("command.surgebinding.structure." + key, fallback);
	}

	public static int groundLayer(OathgateKind kind)
	{
		return kind.cognitive() ? COGNITIVE_GROUND_LAYER : PHYSICAL_GROUND_LAYER;
	}

	public static int baseY(OathgateLayout g)
	{
		return g.kind().cognitive() ? g.top() - COGNITIVE_FLOOR_DEPTH - COGNITIVE_GROUND_LAYER : g.top();
	}

	public static Optional<Template> find(StructureTemplateManager manager, OathgateKind kind, String site)
	{
		int ground = groundLayer(kind);
		return manager.get(id(kind, site)).map(t -> PARSED.computeIfAbsent(t, x -> parse(x, ground)));
	}

	private static Template parse(StructureTemplate template, int ground)
	{
		CompoundTag tag = template.save(new CompoundTag());
		ListTag palette = tag.contains("palettes")
		                  ? tag.getList("palettes", Tag.TAG_LIST).getList(0)
		                  : tag.getList("palette", Tag.TAG_COMPOUND);
		List<BlockState> states = new ArrayList<>();
		for (int i = 0; i < palette.size(); i++)
		{
			states.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(i)));
		}
		ListTag blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
		List<Entry> out = new ArrayList<>(blocks.size());
		for (int i = 0; i < blocks.size(); i++)
		{
			CompoundTag b = blocks.getCompound(i);
			ListTag pos = b.getList("pos", Tag.TAG_INT);
			BlockPos at = new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
			out.add(new Entry(at, states.get(b.getInt("state"))));
		}
		int footprint = footprint(template.getSize(), out, ground);
		double[] radius = new double[template.getSize().getY()];
		for (Entry e : out)
		{
			if (!e.state().isAir())
			{
				double r = Math.hypot(e.pos().getX() - template.getSize().getX() / 2,
						e.pos().getZ() - template.getSize().getZ() / 2);
				radius[e.pos().getY()] = Math.max(radius[e.pos().getY()], r);
			}
		}
		return new Template(template.getSize(), List.copyOf(out), footprint, radius);
	}

	private static int footprint(Vec3i size, List<Entry> blocks, int ground)
	{
		int cx = size.getX() / 2;
		int cz = size.getZ() / 2;
		Set<Long> base = new HashSet<>();
		for (Entry e : blocks)
		{
			//air counts too
			if (e.pos().getY() == ground)
			{
				base.add(BlockPos.asLong(e.pos().getX(), 0, e.pos().getZ()));
			}
		}
		int directions = 32;
		double[] reach = new double[directions];
		for (int i = 0; i < directions; i++)
		{
			double a = i * Math.PI * 2 / directions;
			double r = 0;
			while (r < size.getX())
			{
				int x = cx + (int) Math.round(Math.cos(a) * (r + 0.5));
				int z = cz + (int) Math.round(Math.sin(a) * (r + 0.5));
				if (!base.contains(BlockPos.asLong(x, 0, z)))
				{
					break;
				}
				r += 0.5;
			}
			reach[i] = r;
		}
		Arrays.sort(reach);
		return (int) Math.ceil(reach[directions * 3 / 4]);
	}

	public static Set<Long> occupied(Template t, OathgateLayout g)
	{
		Set<Long> out = new HashSet<>();
		Rotation rotation = rotation(g.angle());
		int base = baseY(g);
		for (Entry e : t.blocks())
		{
			if (!e.state().isAir())
			{
				BlockPos p = world(t, g, rotation, base, e.pos());
				out.add(p.asLong());
			}
		}
		return out;
	}

	private static BlockPos world(Template t, OathgateLayout g, Rotation rotation, int base, BlockPos pos)
	{
		int dx = pos.getX() - t.size().getX() / 2;
		int dz = pos.getZ() - t.size().getZ() / 2;
		return switch (rotation)
		{
			case CLOCKWISE_90 -> new BlockPos(g.x() - dz, base + pos.getY(), g.z() + dx);
			case CLOCKWISE_180 -> new BlockPos(g.x() - dx, base + pos.getY(), g.z() - dz);
			case COUNTERCLOCKWISE_90 -> new BlockPos(g.x() + dz, base + pos.getY(), g.z() - dx);
			default -> new BlockPos(g.x() + dx, base + pos.getY(), g.z() + dz);
		};
	}

	public static Rotation rotation(float angle)
	{
		Direction facing = Direction.getNearest(Math.cos(angle), 0, Math.sin(angle));
		for (Rotation r : Rotation.values())
		{
			if (r.rotate(Direction.SOUTH) == facing)
			{
				return r;
			}
		}
		return Rotation.NONE;
	}

	public static void draw(Template t, OathgateLayout g, BlockCanvas c)
	{
		Rotation rotation = rotation(g.angle());
		int base = baseY(g);
		int ground = groundLayer(g.kind());
		//too cold for moss on aimia
		boolean bare = g.kind() == OathgateKind.CITY && g.site().equals("akinah");
		for (Entry e : t.blocks())
		{
			BlockPos p = world(t, g, rotation, base, e.pos());
			int x = p.getX();
			int z = p.getZ();
			if (!c.covers(x, z))
			{
				continue;
			}
			int y = p.getY();
			BlockState state = e.state().rotate(rotation);
			if (bare && state.is(Blocks.MOSSY_STONE_BRICKS))
			{
				state = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
			}
			if (state.isAir())
			{
				c.clear(x, y, z);
				continue;
			}
			c.set(x, y, z, state);
			boolean full = state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
			if (e.pos().getY() == ground && full)
			{
				c.fillDown(x, y - 1, z, state, 160);
			}
		}
	}
}
