package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.common.registration.impl.FluidDeferredRegister;
import leaf.cosmere.common.registration.impl.FluidRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.fluids.EmeraldPoolBlock;
import leaf.cosmere.surgebinding.common.fluids.EmeraldPoolFluid;
import leaf.cosmere.surgebinding.common.fluids.EmeraldPoolFluidType;
import leaf.cosmere.surgebinding.common.fluids.ShadesmarBeadsBlock;
import leaf.cosmere.surgebinding.common.fluids.ShadesmarBeadsFluidType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

public class SurgebindingFluids
{
	public static final FluidDeferredRegister FLUIDS = new FluidDeferredRegister(Surgebinding.MODID);

	public static final FluidRegistryObject<ShadesmarBeadsFluidType, BaseFlowingFluid.Source, BaseFlowingFluid.Flowing,
			ShadesmarBeadsBlock> BEADS = FLUIDS.register("shadesmar_beads", ShadesmarBeadsFluidType::new,
			BaseFlowingFluid.Source::new, BaseFlowingFluid.Flowing::new,
			source -> new ShadesmarBeadsBlock(source, liquid(MapColor.COLOR_BLACK)),
			properties -> properties
					.slopeFindDistance(2)
					.levelDecreasePerBlock(2)
					.tickRate(30)
					.explosionResistance(100f));

	public static final FluidRegistryObject<EmeraldPoolFluidType, EmeraldPoolFluid.Source, EmeraldPoolFluid.Flowing,
			EmeraldPoolBlock> EMERALD_POOL = FLUIDS.register("emerald_pool", EmeraldPoolFluidType::new,
			EmeraldPoolFluid.Source::new, EmeraldPoolFluid.Flowing::new,
			source -> new EmeraldPoolBlock(source, liquid(MapColor.EMERALD)),
			properties -> properties
					.slopeFindDistance(1)
					.levelDecreasePerBlock(8)
					.tickRate(20)
					.explosionResistance(100f));

	private static BlockBehaviour.Properties liquid(MapColor colour)
	{
		return BlockBehaviour.Properties.of()
				.mapColor(colour)
				.replaceable()
				.noCollission()
				.strength(100f)
				.pushReaction(PushReaction.DESTROY)
				.noLootTable()
				.liquid()
				.sound(SoundType.EMPTY);
	}
}
