package leaf.cosmere.surgebinding.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

//tumbling chunks of the land flying through the storm
public class StormChunkParticle extends TextureSheetParticle
{
	private static final Block[] TORN = {
			Blocks.DIRT, Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.STONE,
			Blocks.OAK_LEAVES, Blocks.OAK_PLANKS, Blocks.SAND, Blocks.COARSE_DIRT,
	};

	private final float u0;
	private final float v0;
	private final float spin;

	protected StormChunkParticle(ClientLevel level, double x, double y, double z,
	                             double xd, double yd, double zd)
	{
		super(level, x, y, z);
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		this.friction = 0.995f;
		this.gravity = 0.04f;
		this.hasPhysics = true;
		this.lifetime = 30 + random.nextInt(30);
		this.quadSize = 0.12f + random.nextFloat() * random.nextFloat() * 0.35f;
		final BlockState state = TORN[random.nextInt(TORN.length)].defaultBlockState();
		setSprite(Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state));
		//leaves keep their green
		final float shade = 0.55f + random.nextFloat() * 0.25f;
		if (state.is(Blocks.OAK_LEAVES))
		{
			setColor(0.35f * shade, 0.55f * shade, 0.25f * shade);
		}
		else
		{
			setColor(shade, shade, shade);
		}
		//a random patch of the texture
		this.u0 = random.nextFloat() * 3;
		this.v0 = random.nextFloat() * 3;
		this.spin = (random.nextFloat() - 0.5f) * 0.6f;
		this.roll = random.nextFloat() * Mth.TWO_PI;
		this.oRoll = roll;
	}

	@Override
	public void tick()
	{
		super.tick();
		oRoll = roll;
		roll += spin;
		//gusty tumble
		yd += (random.nextFloat() - 0.5f) * 0.05f;
		zd += (random.nextFloat() - 0.5f) * 0.05f;
		//grounded chunks settle and end
		if (onGround)
		{
			xd *= 0.6;
			lifetime = Math.min(lifetime, age + 5);
		}
	}

	@Override
	protected float getU0()
	{
		return sprite.getU((u0 + 1) / 4f);
	}

	@Override
	protected float getU1()
	{
		return sprite.getU(u0 / 4f);
	}

	@Override
	protected float getV0()
	{
		return sprite.getV(v0 / 4f);
	}

	@Override
	protected float getV1()
	{
		return sprite.getV((v0 + 1) / 4f);
	}

	@Override
	public @NotNull ParticleRenderType getRenderType()
	{
		return ParticleRenderType.TERRAIN_SHEET;
	}

	public static class Provider implements ParticleProvider<SimpleParticleType>
	{
		@Override
		public Particle createParticle(@NotNull SimpleParticleType type, @NotNull ClientLevel level,
		                               double x, double y, double z, double xd, double yd, double zd)
		{
			return new StormChunkParticle(level, x, y, z, xd, yd, zd);
		}
	}
}
