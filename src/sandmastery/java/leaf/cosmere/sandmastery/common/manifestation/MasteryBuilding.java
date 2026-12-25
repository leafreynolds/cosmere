package leaf.cosmere.sandmastery.common.manifestation;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Block;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.Direction;
import leaf.cosmere.sandmastery.common.utils.RibbonRules;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.diem.trial.DiemTrials;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.utils.BuildGuide;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

//a build guide of sand outlines. Tap the key to place the selected part where you look, hold it to solidify the guide
public class MasteryBuilding extends SandmasteryManifestation
{
	//released within this many ticks is a tap, held longer solidifies
	public static final int HOLD_TICKS = 8;
	private static final int BLOCKS_PER_TICK = 4;
	//a ribbon carrying a block is busy this long: out to the cell with it, then back for the next
	public static final int CARRY_CYCLE = 20;
	//and stays coiled this long after, waiting for the next, before reaching back to the guide
	public static final int CARRY_LINGER = CARRY_CYCLE + 40;

	public MasteryBuilding(Taldain.Mastery mastery)
	{
		super(mastery);
	}

	public static boolean inGuideDimension(LivingEntity living, BuildGuide.Guide guide)
	{
		return guide.dimension() == null || guide.dimension().equals(living.level().dimension().location());
	}

	@Override
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		return submodule.getBuildGuide().anyPlaced() && inGuideDimension(data.getLiving(), submodule.getBuildGuide());
	}

	@Override
	public void tickAlways(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		//blocks in flight still land when the key is let go or the ribbons are taken away
		for (int k = 0; k < submodule.carrySlots(); k++)
		{
			SandmasterySpiritwebSubmodule.Carry carry = submodule.getCarry(k);
			if (carry == null || carry.item().isEmpty() && now >= carry.start() + CARRY_LINGER)
			{
				if (carry != null)
				{
					submodule.setCarry(k, null);
				}
				continue;
			}
			if (!carry.item().isEmpty() && now >= carry.land())
			{
				land(data.getLiving(), carry);
				submodule.setCarry(k, new SandmasterySpiritwebSubmodule.Carry(carry.pos(), carry.block(), ItemStack.EMPTY, carry.start(), carry.land()));
			}
		}
	}

	@Override
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		LivingEntity living = data.getLiving();
		int held = submodule.getBuildingHeldTicks();
		//crouching with the key opens the guide screen on the client instead
		if (submodule.isHotkeyDown(SandmasteryConstants.BUILDING_HOTKEY_FLAG))
		{
			submodule.setBuildingHeldTicks(held + 1);
			if (held + 1 > HOLD_TICKS && !living.isCrouching() && submodule.isInUse(mastery))
			{
				solidify(data, submodule, n, now);
			}
			return;
		}
		submodule.setBuildingHeldTicks(0);
		if (held > 0 && held <= HOLD_TICKS && !living.isCrouching())
		{
			placeSelected(data, submodule, n, now);
		}
		if (submodule.isInUse(mastery) && living.tickCount % 20 == 0)
		{
			submodule.spend(data, 0.01);
		}
	}

	private void placeSelected(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		LivingEntity living = data.getLiving();
		BuildGuide.Guide current = submodule.getBuildGuide();
		//a tap with nothing in the guide starts one with the default shape
		BuildGuide.Guide guide = current.parts().isEmpty() ? current.withParts(List.of(BuildGuide.Part.DEFAULT), 0) : current;
		BuildGuide.Part selected = guide.selectedPart();
		if (selected == null || !submodule.spend(data, 0.25))
		{
			return;
		}
		HitResult hit = living.pick(3 + n, 0, false);
		BlockPos anchor = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
		                  ? block.getBlockPos().relative(block.getDirection())
		                  : BlockPos.containing(hit.getLocation());
		List<BuildGuide.Part> parts = new ArrayList<>(guide.parts());
		parts.set(guide.selected(), selected.placedAt(anchor, living.getDirection()));
		//a guide moved to a new dimension leaves the old one's parts behind
		if (!inGuideDimension(living, guide))
		{
			parts.replaceAll(part -> part == parts.get(guide.selected()) ? part : part.placedAt(null, part.facing()));
		}
		submodule.setBuildGuide(BuildGuide.clamp(guide.withParts(parts, guide.selected()).withDimension(living.level().dimension().location()), n));
		submodule.markAction(mastery, now, Vec3.atCenterOf(anchor));
		data.syncToClients(null);
	}

	//scaffold beside the guide a few blocks a tick, or the block in the offhand carried into it as fast as the ribbons allow
	private void solidify(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		LivingEntity living = data.getLiving();
		Level level = living.level();
		boolean scaffold = submodule.getBuildGuide().mode() == BuildGuide.Mode.SCAFFOLD;
		Set<BlockPos> targets = scaffold ? submodule.getGuideScaffold() : submodule.getGuideCells();
		BlockState sand = SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock().defaultBlockState();
		int budget = scaffold ? BLOCKS_PER_TICK : RibbonRules.carriedBlocksThisTick(n, living.tickCount);
		double reach = 16 + 2 * n;
		boolean refresh = scaffold && living.tickCount % 20 == 0;

		int placed = 0;
		BlockPos last = null;
		for (BlockPos pos : targets)
		{
			if (pos.distToCenterSqr(living.position()) > reach * reach)
			{
				continue;
			}
			BlockState there = level.getBlockState(pos);
			//held scaffold doesn't crumble
			if (refresh && there.is(sand.getBlock()))
			{
				level.setBlockAndUpdate(pos, sand);
				continue;
			}
			if (placed >= budget || !there.isAir() || !mayBuild(living, pos) || !scaffold && inFlightTo(submodule, pos))
			{
				continue;
			}
			if (scaffold)
			{
				if (!submodule.spend(data, 0.25))
				{
					break;
				}
				level.setBlockAndUpdate(pos, sand);
				if (living instanceof ServerPlayer player)
				{
					DiemTrials.onSandPlaced(player, pos);
				}
			}
			else
			{
				int ribbon = freeRibbon(submodule, n, now);
				if (ribbon < 0 || !(living instanceof Player player) || !(player.getOffhandItem().getItem() instanceof BlockItem item) || !submodule.spend(data, 1))
				{
					break;
				}
				//picked up now, set down when the ribbon gets there; further cells take a little longer
				ItemStack one = player.getOffhandItem().copyWithCount(1);
				player.getOffhandItem().consume(1, player);
				long travel = Math.clamp(Math.round(Math.sqrt(pos.distToCenterSqr(player.position())) * 0.6), 4, CARRY_CYCLE / 2);
				submodule.setCarry(ribbon, new SandmasterySpiritwebSubmodule.Carry(pos, item.getBlock().defaultBlockState(), one, now, now + travel));
			}
			placed++;
			last = pos;
		}
		if (last != null && living.tickCount % 5 == 0)
		{
			submodule.markAction(mastery, now, Vec3.atCenterOf(last));
		}
	}

	//a ribbon back from its last block, or -1 while they're all out
	private static int freeRibbon(SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		for (int k = 0; k < n; k++)
		{
			SandmasterySpiritwebSubmodule.Carry carry = submodule.getCarry(k);
			if (carry == null || now >= carry.start() + CARRY_CYCLE)
			{
				return k;
			}
		}
		return -1;
	}

	private static boolean inFlightTo(SandmasterySpiritwebSubmodule submodule, BlockPos pos)
	{
		for (int k = 0; k < submodule.carrySlots(); k++)
		{
			SandmasterySpiritwebSubmodule.Carry carry = submodule.getCarry(k);
			if (carry != null && !carry.item().isEmpty() && carry.pos().equals(pos))
			{
				return true;
			}
		}
		return false;
	}

	//the ribbon sets its block down as the player would. If the spot was taken meanwhile, the block drops there instead
	private static void land(LivingEntity living, SandmasterySpiritwebSubmodule.Carry carry)
	{
		ItemStack one = carry.item();
		BlockPos pos = carry.pos();
		if (living instanceof Player player && one.getItem() instanceof BlockItem item && living.level().getBlockState(pos).isAir() && mayBuild(living, pos))
		{
			BlockPlaceContext context = new BlockPlaceContext(player, InteractionHand.OFF_HAND, one, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
			if (item.place(context).consumesAction())
			{
				//placing plays the sound to everyone but the placer, who hears it from their own client normally
				if (player instanceof ServerPlayer serverPlayer)
				{
					SoundType sound = living.level().getBlockState(pos).getSoundType(living.level(), pos, player);
					serverPlayer.playNotifySound(sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
				}
				return;
			}
		}
		Block.popResource(living.level(), pos, one);
	}

	private static boolean mayBuild(LivingEntity living, BlockPos pos)
	{
		return !(living instanceof Player player) || (player.mayBuild() && living.level().mayInteract(player, pos));
	}
}
