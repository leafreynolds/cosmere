package leaf.cosmere.surgebinding.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import org.jetbrains.annotations.NotNull;

//grit on the stormwind
public class StormDebrisParticle extends TextureSheetParticle
{
	protected StormDebrisParticle(ClientLevel level, double x, double y, double z,
	                              double xd, double yd, double zd, SpriteSet sprites)
	{
		super(level, x, y, z);
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		this.friction = 0.99f;
		this.gravity = 0.02f;
		this.lifetime = 20 + random.nextInt(25);
		this.quadSize = 0.04f + random.nextFloat() * 0.07f;
		//muddy grey to brown
		final float shade = 0.35f + random.nextFloat() * 0.25f;
		this.setColor(shade * 1.1f, shade, shade * 0.85f);
		this.pickSprite(sprites);
	}

	@Override
	public void tick()
	{
		super.tick();
		//gusty tumble
		yd += (random.nextFloat() - 0.5f) * 0.03f;
		zd += (random.nextFloat() - 0.5f) * 0.03f;
	}

	@Override
	public @NotNull ParticleRenderType getRenderType()
	{
		return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
	}

	public static class Provider implements ParticleProvider<SimpleParticleType>
	{
		private final SpriteSet sprites;

		public Provider(SpriteSet sprites)
		{
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(@NotNull SimpleParticleType type, @NotNull ClientLevel level,
		                               double x, double y, double z, double xd, double yd, double zd)
		{
			return new StormDebrisParticle(level, x, y, z, xd, yd, zd, sprites);
		}
	}
}
