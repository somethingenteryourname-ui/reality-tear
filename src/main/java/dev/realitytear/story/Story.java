package dev.realitytear.story;

import dev.realitytear.data.TearData;
import dev.realitytear.net.Net;
import dev.realitytear.util.Fx;
import dev.realitytear.util.Scheduler;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The story is learned by studying what the tear left behind. Each piece of rift residue holds one
 * "vision": a short scene with lines of story, which also says what to try next.
 */
public final class Story {

    public static final int VISION_COLOR = 0xD7A6FF;
    public static final int THOUGHT_COLOR = 0xAAAAAA;
    public static final int HINT_COLOR = 0x7FD8FF;

    public record Vision(String title, String advancement, List<String> lines, String next) {
    }

    public static final Map<String, Vision> VISIONS = new LinkedHashMap<>();

    static {
        VISIONS.put("shard", new Vision("The Window", "vision_shard", List.of(
                "You press the shard to your ear. It's screaming... very, very quietly.",
                "For a second you see grass growing the wrong way, under a sky with no sun.",
                "It wasn't a portal. It was a SEAM, the place where this world was stitched together.",
                "And something just pulled one of the stitches loose."),
                "The ground where it closed is still bleeding. Collect what leaks out of the Reality Scar with a Glass Bottle, and mine the Fractured Stone around it."));
        VISIONS.put("static", new Vision("The Knocking", "vision_static", List.of(
                "The bottle buzzes like a storm someone folded up very small.",
                "Then you hear it: three slow knocks, coming from the inside of the sky.",
                "Something on the other side was trying to get in.",
                "...or trying to get YOU out."),
                "Static still carries the tear's frequency. Study the Fracture Dust next, then try tuning a Rift Shard with Amethyst and Dust."));
        VISIONS.put("dust", new Vision("The Stitching", "vision_dust", List.of(
                "Up close the dust is made of tiny, perfect cubes. Copies of copies of copies.",
                "Every block in this world is a reflection of something more real.",
                "Reflections have edges. Edges can be pried open.",
                "The seam is weakest where it already tore once."),
                "Craft a Resonant Shard: a Rift Shard in the middle, Amethyst Shards on the sides, Fracture Dust in the corners."));
        VISIONS.put("resonant", new Vision("The Frequency", "vision_resonant", List.of(
                "The tuned shard sings. Somewhere out there, the Reality Scar sings back.",
                "If the seam shook hard enough, it would split again, and this time you could hold it open.",
                "But you need to understand how it happened first.",
                "You need to SEE it."),
                "Craft a Seam Lens (Spyglass, two Resonant Shards and Bottled Static) and use it near the Reality Scar."));
        VISIONS.put("replay", new Vision("How It Happened", "how_it_happened", List.of(
                "The lens shows you the moment again, slowed down.",
                "Long ago, lightning struck this exact spot, and the seam cracked. It's been healing ever since.",
                "Until you walked by. It opened for you.",
                "There's a figure on the other side. It looks exactly like you.",
                "It's waving you closer.",
                "To open it again you'd need an anchor to grip the seam, four pylons to pin its edges, and a key cut from the tear itself."),
                "Build a Rift Anchor within 16 blocks of the Reality Scar, place 4 Seam Pylons within 6 blocks of the Anchor, then use a Tear Key on it."));
    }

    /** Players in the middle of a vision (one at a time). */
    private static final Set<UUID> BUSY = new HashSet<>();

    private Story() {
    }

    // ------------------------------------------------------------------ text helpers

    public static void thought(ServerPlayerEntity p, String s) {
        p.sendMessage(Text.literal(s).styled(st -> st.withItalic(true).withColor(THOUGHT_COLOR)), false);
    }

    public static void visionLine(ServerPlayerEntity p, String s) {
        MutableText t = Text.literal("✧ ").withColor(0x8A4DFF);
        t.append(Text.literal(s).styled(st -> st.withItalic(true).withColor(VISION_COLOR)));
        p.sendMessage(t, false);
    }

    public static void next(ServerPlayerEntity p, String s) {
        MutableText t = Text.literal("[Next] ").withColor(0x2FA8D8);
        t.append(Text.literal(s).withColor(HINT_COLOR));
        p.sendMessage(t, false);
    }

    public static void title(ServerPlayerEntity p, Text title, Text subtitle, int in, int stay, int out) {
        p.networkHandler.sendPacket(new TitleFadeS2CPacket(in, stay, out));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
        p.networkHandler.sendPacket(new TitleS2CPacket(title));
    }

    public static void actionbar(ServerPlayerEntity p, String s, int color) {
        p.sendMessage(Text.literal(s).withColor(color), true);
    }

    /** One-time hints, shown the first time something happens. */
    public static void hint(ServerPlayerEntity p, String key) {
        TearData d = TearData.get(p);
        String k = "hint:" + key;
        if (d.knows(k)) return;
        TearData.set(p, d.withInsight(k));
        switch (key) {
            case "static_bottled" -> thought(p, "The bottle crackles in your hand. Maybe you should study it (right-click).");
            case "dust" -> thought(p, "The cracked stone crumbles into glittering dust. It's warm. Study it (right-click).");
            case "resonant" -> thought(p, "The tuned shard is vibrating so fast it blurs.");
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ studying

    /** Right-click a residue item. */
    public static void study(ServerPlayerEntity p, String key) {
        Vision v = VISIONS.get(key);
        if (v == null) return;
        if (BUSY.contains(p.getUuid())) return;
        TearData d = TearData.get(p);
        if (d.knows(key)) {
            actionbar(p, "✧ " + v.title() + ": you've already seen what this remembers.", VISION_COLOR);
            next(p, v.next());
            return;
        }
        if (d.stage() < 1) {
            // only possible with cheats: give the story context anyway
            TearData.set(p, d.atLeast(1));
        }
        vision(p, key, v);
    }

    private static void vision(ServerPlayerEntity p, String key, Vision v) {
        ServerWorld w = (ServerWorld) p.getEntityWorld();
        BUSY.add(p.getUuid());
        int lineGap = 50;
        int total = 30 + v.lines().size() * lineGap + 20;

        Net.screen(p, Net.GLITCH, 14, 0.6f);
        Net.screen(p, Net.VISION, total, 0.9f);
        Net.shakePlayer(p, 0.8f, 14);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, total, 0, false, false, false));
        Fx.sound(w, p.getEntityPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.2f, 0.5f);
        Fx.sound(w, p.getEntityPos(), SoundEvents.AMBIENT_CAVE, 1.0f, 0.8f);
        title(p, Text.literal(""), Text.literal("~ " + v.title() + " ~").styled(st -> st.withItalic(true).withColor(VISION_COLOR)), 10, 50, 20);

        Scheduler.run(p, age -> {
            Vec3d c = p.getEntityPos().add(0, 1.1, 0);
            if (age % 3 == 0) {
                Fx.p(w, ParticleTypes.REVERSE_PORTAL, c, 3, 0.8, 0.02);
                Fx.p(w, Fx.dust(Fx.PURPLE, 1.0f), c, 2, 1.0, 0);
            }
            if (age % 24 == 0) Fx.sound(w, p.getEntityPos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.9f, 1.4f);
            int line = (age - 30) / lineGap;
            if (age >= 30 && (age - 30) % lineGap == 0 && line < v.lines().size()) {
                visionLine(p, v.lines().get(line));
                Fx.sound(w, p.getEntityPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 0.6f + line * 0.1f);
                if (line == v.lines().size() - 1) Net.screen(p, Net.GLITCH, 8, 0.35f);
            }
            if (age >= total) {
                BUSY.remove(p.getUuid());
                learn(p, key, v);
                return true;
            }
            return false;
        });
    }

    /** Records a vision as seen: advancement, a chime and what to do next. */
    public static void learn(ServerPlayerEntity p, String key, Vision v) {
        TearData.update(p, d -> d.withInsight(key));
        Advancements.grant(p, v.advancement());
        ServerWorld w = (ServerWorld) p.getEntityWorld();
        Fx.sound(w, p.getEntityPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.8f, 1.5f);
        next(p, v.next());
    }

    public static void unbusy(UUID id) {
        BUSY.remove(id);
    }

    public static boolean busy(ServerPlayerEntity p) {
        return BUSY.contains(p.getUuid());
    }

    public static void markBusy(ServerPlayerEntity p, boolean busy) {
        if (busy) BUSY.add(p.getUuid());
        else BUSY.remove(p.getUuid());
    }

    public static void clear() {
        BUSY.clear();
    }
}
