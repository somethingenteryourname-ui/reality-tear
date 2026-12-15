package dev.realitytear.util;

import dev.realitytear.net.Net;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** Particle + sound building blocks for the cutscenes (server side, seen by every client nearby). */
public final class Fx {

    public static final int PURPLE = 0xB04DFF;
    public static final int VIOLET = 0x7A2BD6;
    public static final int CYAN = 0x5FF3FF;
    public static final int WHITE = 0xFFFFFF;
    public static final int PINK = 0xFF6BD6;

    private static final Random RANDOM = Random.create();
    private static final double EYE_CLEAR = 2.0;

    private Fx() {
    }

    public static Random random() {
        return RANDOM;
    }

    public static double rand(double min, double max) {
        return min + RANDOM.nextDouble() * (max - min);
    }

    public static DustParticleEffect dust(int rgb, float size) {
        return new DustParticleEffect(rgb, MathHelper.clamp(size, 0.01f, 4.0f));
    }

    public static DustColorTransitionParticleEffect fade(int from, int to, float size) {
        return new DustColorTransitionParticleEffect(from, to, MathHelper.clamp(size, 0.01f, 4.0f));
    }

    public static BlockStateParticleEffect block(BlockState state) {
        return new BlockStateParticleEffect(ParticleTypes.BLOCK, state);
    }

    /** Particles right in front of someone's eyes turn into huge blobs, so those are skipped. */
    private static boolean nearEyes(ServerWorld w, Vec3d at, double margin) {
        double m2 = margin * margin;
        for (ServerPlayerEntity pl : w.getPlayers()) {
            if (pl.getEyePos().squaredDistanceTo(at) < m2) return true;
        }
        return false;
    }

    public static void p(ServerWorld w, ParticleEffect e, Vec3d at, int count, double spread, double speed) {
        p(w, e, at, count, spread, spread, spread, speed);
    }

    public static void p(ServerWorld w, ParticleEffect e, Vec3d at, int count, double dx, double dy, double dz, double speed) {
        if (count <= 0) return;
        double reach = Math.max(dx, Math.max(dy, dz)) * 2.2 + EYE_CLEAR;
        if (!nearEyes(w, at, reach)) {
            w.spawnParticles(e, true, false, at.x, at.y, at.z, count, dx, dy, dz, speed);
            return;
        }
        int n = Math.min(count, 50);
        for (int i = 0; i < n; i++) {
            Vec3d q = at.add(RANDOM.nextGaussian() * dx, RANDOM.nextGaussian() * dy, RANDOM.nextGaussian() * dz);
            if (nearEyes(w, q, EYE_CLEAR)) continue;
            w.spawnParticles(e, true, false, q.x, q.y, q.z, 1, 0, 0, 0, speed);
        }
    }

    /** One particle with an exact velocity (direction * speed). */
    public static void vel(ServerWorld w, ParticleEffect e, Vec3d at, Vec3d dir, double speed) {
        if (nearEyes(w, at, EYE_CLEAR)) return;
        w.spawnParticles(e, true, false, at.x, at.y, at.z, 0, dir.x, dir.y, dir.z, speed);
    }

    public static void ring(ServerWorld w, ParticleEffect e, Vec3d c, double r, int points, double phase) {
        for (int i = 0; i < points; i++) {
            double a = phase + i * Math.PI * 2 / points;
            p(w, e, new Vec3d(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r), 1, 0, 0);
        }
    }

    public static void ringOut(ServerWorld w, ParticleEffect e, Vec3d c, double r, int points, double speed) {
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            Vec3d dir = new Vec3d(Math.cos(a), 0, Math.sin(a));
            vel(w, e, c.add(dir.multiply(r)), dir, speed);
        }
    }

    public static void line(ServerWorld w, ParticleEffect e, Vec3d a, Vec3d b, double step, int countPer, double spread) {
        Vec3d d = b.subtract(a);
        double len = d.length();
        if (len < 1e-4) return;
        Vec3d n = d.multiply(1 / len);
        for (double t = 0; t <= len; t += step) {
            p(w, e, a.add(n.multiply(t)), countPer, spread, 0);
        }
    }

    /** Jagged lightning-style line. */
    public static void zigzag(ServerWorld w, ParticleEffect e, Vec3d a, Vec3d b, int segments, double jitter) {
        Vec3d prev = a;
        for (int i = 1; i <= segments; i++) {
            Vec3d next = a.lerp(b, i / (double) segments);
            if (i < segments) next = next.add(rand(-jitter, jitter), rand(-jitter, jitter), rand(-jitter, jitter));
            line(w, e, prev, next, 0.2, 1, 0.02);
            prev = next;
        }
    }

    /** Rising spiral around a vertical axis. */
    public static void spiral(ServerWorld w, ParticleEffect e, Vec3d base, double radius, double height, double turns, int points, double phase) {
        for (int i = 0; i < points; i++) {
            double f = i / (double) points;
            double a = phase + f * turns * Math.PI * 2;
            p(w, e, base.add(Math.cos(a) * radius, f * height, Math.sin(a) * radius), 1, 0, 0);
        }
    }

    /** Particles pulled in toward a point from a sphere around it. */
    public static void implode(ServerWorld w, ParticleEffect e, Vec3d c, double r, int points, double speed) {
        for (int i = 0; i < points; i++) {
            double y = rand(-1, 1);
            double rad = Math.sqrt(1 - y * y);
            double t = rand(0, Math.PI * 2);
            Vec3d dir = new Vec3d(Math.cos(t) * rad, y, Math.sin(t) * rad);
            vel(w, e, c.add(dir.multiply(r)), dir.multiply(-1), speed);
        }
    }

    /** Expanding ring over several ticks. */
    public static void shockwave(Entity owner, ServerWorld w, ParticleEffect e, Vec3d c, double maxR, int ticks, int points) {
        Scheduler.repeat(owner, ticks, age -> {
            double r = maxR * (age + 1) / ticks;
            ring(w, e, c, r, Math.max(8, (int) (points * (r / maxR))), age * 0.2);
        });
    }

    // ---------------------------------------------------------------- sounds

    public static void sound(ServerWorld w, Vec3d at, SoundEvent s, float volume, float pitch) {
        w.playSound((Entity) null, at.x, at.y, at.z, s, SoundCategory.AMBIENT, volume, pitch);
    }

    public static void sound(ServerWorld w, Vec3d at, RegistryEntry<SoundEvent> s, float volume, float pitch) {
        w.playSound((Entity) null, at.x, at.y, at.z, s, SoundCategory.AMBIENT, volume, pitch);
    }

    /** Sound + camera shake for a big moment. */
    public static void boom(ServerWorld w, Vec3d at, float shake, double radius) {
        Net.shake(w, at, shake, radius);
    }
}
