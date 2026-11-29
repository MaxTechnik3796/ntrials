package cz.maxtechnik.ntrials.block.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

public final class TrialSpawnerParticles {
    private TrialSpawnerParticles() {}

    public static ParticleOptions flameFor(boolean soulFlame) {
        return soulFlame ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
    }
    public static void spawnClientAmbient(Level level, BlockPos pos, boolean soulFlame) {
        RandomSource r = level.random;
        level.addParticle(
                flameFor(soulFlame),
                pos.getX() + 0.3 + r.nextDouble() * 0.4,
                pos.getY() + 0.5 + r.nextDouble() * 0.4,
                pos.getZ() + 0.3 + r.nextDouble() * 0.4,
                0.0, 0.05, 0.0
        );
    }
    public static void spawnClientBurst(Level level, BlockPos pos, boolean soulFlame, int count) {
        RandomSource r = level.random;
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;
        ParticleOptions particle = flameFor(soulFlame);
        for (int i = 0; i < count; i++) {
            double angle = r.nextDouble() * Math.PI * 2.0;
            double pitch = (r.nextDouble() - 0.5) * Math.PI * 0.5;
            double speed = 0.08 + r.nextDouble() * 0.1;
            level.addParticle(
                    particle, cx, cy, cz,
                    Math.cos(angle) * Math.cos(pitch) * speed,
                    Math.sin(pitch) * speed,
                    Math.sin(angle) * Math.cos(pitch) * speed
            );
        }
    }
    public static void sendServerBurst(ServerLevel level, BlockPos pos, boolean soulFlame, int count) {
        level.sendParticles(
                flameFor(soulFlame),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                count, 0.45, 0.45, 0.45, 0.06
        );
    }
}
