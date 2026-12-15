package dev.realitytear.client.test;

import dev.realitytear.block.ModBlocks;
import dev.realitytear.block.SeamHeartBlock;
import dev.realitytear.data.TearData;
import dev.realitytear.ending.Ending;
import dev.realitytear.event.TearEvent;
import dev.realitytear.item.ModItems;
import dev.realitytear.ritual.AnchorRitual;
import dev.realitytear.story.Replay;
import dev.realitytear.story.Story;
import dev.realitytear.world.Fracture;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Automated visual check, only run by the GitHub "visual test" job (never in normal play).
 * Plays through the whole story in a real game and takes screenshots.
 */
public class TearGameTest implements FabricClientGameTest {

    private static ServerPlayerEntity player(MinecraftServer server) {
        return server.getPlayerManager().getPlayerList().get(0);
    }

    private static void log(String s) {
        System.out.println("REALITY_TEST " + s);
    }

    private static void view(ClientGameTestContext ctx, Perspective perspective) {
        ctx.runOnClient(mc -> mc.options.setPerspective(perspective));
    }

    private static void tp(TestSingleplayerContext sp, boolean fracture, double x, double y, double z, float yaw, float pitch) {
        sp.getServer().runOnServer(server -> {
            ServerPlayerEntity p = player(server);
            ServerWorld w = fracture ? server.getWorld(Fracture.WORLD) : server.getOverworld();
            p.teleport(w, x, y, z, Set.of(), yaw, pitch, false);
        });
    }

    /** Runs a command from inside runOnServer (already on the server thread). */
    private static void cmd(MinecraftServer server, String command) {
        server.getCommandManager().parseAndExecute(server.getCommandSource(), command);
    }

    private static final BlockPos[] SCAR = new BlockPos[1];

    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> {
            mc.options.getViewDistance().setValue(5);
            mc.options.getSimulationDistance().setValue(5);
        });
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            sp.getClientWorld().waitForChunksRender();
            sp.getServer().runCommand("time set 12800");
            sp.getServer().runCommand("weather clear");
            sp.getServer().runCommand("gamerule doDaylightCycle false");
            sp.getServer().runCommand("gamemode creative @a");
            ctx.waitTicks(10);
            ctx.setScreen(() -> null);

            // ---------------------------------------------------------- act 1: the tear
            sp.getServer().runOnServer(server -> {
                ServerPlayerEntity p = player(server);
                ServerWorld w = server.getOverworld();
                int y = w.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, 0, 0);
                p.teleport(w, 0.5, y, 0.5, Set.of(), 0f, 5f, false);
                // flatten a little stage in front of the player
                cmd(server, "fill -6 " + (y - 1) + " -2 6 " + (y - 1) + " 16 minecraft:grass_block");
                cmd(server, "fill -6 " + y + " -2 6 " + (y + 8) + " 16 minecraft:air");
            });
            ctx.waitTicks(20);
            sp.getClientWorld().waitForChunksRender();
            sp.getServer().runOnServer(server -> TearEvent.start(player(server)));
            ctx.waitTicks(40);
            ctx.takeScreenshot("01_sparks");
            ctx.waitTicks(40);
            ctx.takeScreenshot("02_tear_opens");
            ctx.waitTicks(50);
            ctx.takeScreenshot("03_tear_open");
            view(ctx, Perspective.THIRD_PERSON_BACK);
            ctx.waitTicks(10);
            ctx.takeScreenshot("04_tear_third_person");
            view(ctx, Perspective.FIRST_PERSON);
            // walk up to it: it snaps shut
            sp.getServer().runOnServer(server -> {
                ServerPlayerEntity p = player(server);
                p.teleport(server.getOverworld(), p.getX(), p.getY(), p.getZ() + 7.6, Set.of(), 0f, 5f, false);
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("05_snap_shut");
            ctx.waitTicks(60);
            ctx.takeScreenshot("06_scar_and_shards");
            sp.getServer().runOnServer(server -> {
                TearData d = TearData.get(player(server));
                SCAR[0] = d.scarPos();
                log("stage=" + d.stage() + " scar=" + d.scarPos());
            });
            ctx.waitTicks(100);

            // ---------------------------------------------------------- act 2: residue + visions
            sp.getServer().runOnServer(server -> {
                ServerPlayerEntity p = player(server);
                p.getInventory().clear();
                p.getInventory().setStack(0, new ItemStack(ModItems.RIFT_SHARD, 7));
                p.getInventory().setStack(1, new ItemStack(ModItems.BOTTLED_STATIC, 4));
                p.getInventory().setStack(2, new ItemStack(ModItems.FRACTURE_DUST, 20));
                p.getInventory().setStack(3, new ItemStack(ModItems.RESONANT_SHARD, 10));
                p.getInventory().setStack(4, new ItemStack(ModItems.SEAM_LENS));
                p.getInventory().setStack(5, new ItemStack(ModItems.TEAR_KEY));
                p.getInventory().setStack(6, new ItemStack(ModBlocks.RIFT_ANCHOR));
                p.getInventory().setStack(7, new ItemStack(ModBlocks.SEAM_PYLON, 4));
                p.getInventory().setStack(8, new ItemStack(ModItems.SEAM_CORE, 4));
                Story.study(p, "shard");
            });
            ctx.waitTicks(90);
            ctx.takeScreenshot("07_vision_and_items");
            ctx.waitTicks(200);
            sp.getServer().runOnServer(server -> {
                ServerPlayerEntity p = player(server);
                // stand back from the scar, looking at it
                p.teleport(server.getOverworld(), SCAR[0].getX() + 0.5, SCAR[0].getY(), SCAR[0].getZ() - 6.5, Set.of(), 0f, 0f, false);
            });
            ctx.waitTicks(10);
            sp.getServer().runOnServer(server -> Replay.start(player(server), SCAR[0]));
            ctx.waitTicks(150);
            ctx.takeScreenshot("08_replay_figure");
            ctx.waitTicks(200);
            sp.getServer().runOnServer(server -> log("insights=" + TearData.get(player(server)).insights()));

            // ---------------------------------------------------------- act 3: the ritual
            final BlockPos[] anchor = new BlockPos[1];
            final List<BlockPos> pylons = new ArrayList<>();
            sp.getServer().runOnServer(server -> {
                ServerWorld w = server.getOverworld();
                BlockPos a = SCAR[0].add(0, 0, 8);
                anchor[0] = a;
                cmd(server, "fill " + (a.getX() - 6) + " " + a.getY() + " " + (a.getZ() - 6) + " " + (a.getX() + 6) + " " + (a.getY() + 8) + " " + (a.getZ() + 6) + " minecraft:air");
                w.setBlockState(a, ModBlocks.RIFT_ANCHOR.getDefaultState());
                int[][] off = {{4, 4}, {-4, 4}, {4, -4}, {-4, -4}};
                for (int[] o : off) {
                    BlockPos py = a.add(o[0], 0, o[1]);
                    w.setBlockState(py, ModBlocks.SEAM_PYLON.getDefaultState());
                    pylons.add(py);
                }
                ServerPlayerEntity p = player(server);
                p.teleport(w, a.getX() + 0.5, a.getY(), a.getZ() + 9.5, Set.of(), 180f, -12f, false);
            });
            ctx.waitTicks(20);
            sp.getServer().runOnServer(server -> AnchorRitual.run(player(server), server.getOverworld(), anchor[0], pylons, SCAR[0]));
            ctx.waitTicks(60);
            ctx.takeScreenshot("09_ritual_pylons");
            ctx.waitTicks(90);
            ctx.takeScreenshot("10_ritual_crystal");
            ctx.waitTicks(55);
            ctx.takeScreenshot("11_ritual_rip");
            ctx.waitTicks(40);
            ctx.takeScreenshot("12_seam_open");
            view(ctx, Perspective.THIRD_PERSON_BACK);
            ctx.waitTicks(5);
            ctx.takeScreenshot("13_seam_open_third_person");
            view(ctx, Perspective.FIRST_PERSON);
            ctx.waitTicks(80);

            // ---------------------------------------------------------- act 4: into the Fracture
            sp.getServer().runOnServer(server -> {
                ServerPlayerEntity p = player(server);
                p.teleport(server.getOverworld(), anchor[0].getX() + 0.5, anchor[0].getY() + 1.5, anchor[0].getZ() + 0.5, Set.of(), 180f, 0f, false);
            });
            ctx.waitTicks(80);
            sp.getServer().runOnServer(server -> log("in fracture=" + (player(server).getEntityWorld().getRegistryKey() == Fracture.WORLD)
                    + " generated=" + Fracture.generated(server.getWorld(Fracture.WORLD))));
            ctx.waitTicks(80);
            sp.getClientWorld().waitForChunksRender();
            ctx.waitTicks(20);
            ctx.takeScreenshot("14_fracture_arrival");
            tp(sp, true, 0.5, 65, 59.5, 0f, -8f);
            ctx.waitTicks(30);
            ctx.takeScreenshot("15_way_home");
            tp(sp, true, 10.5, 92, 70.5, 160f, 18f);
            ctx.waitTicks(40);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("16_fracture_overview");

            // a core island and its guardians
            BlockPos ped = Fracture.pedestal(0);
            tp(sp, true, ped.getX() - 4.5, ped.getY() + 1, ped.getZ() + 0.5, -90f, 15f);
            ctx.waitTicks(40);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("17_core_island");
            sp.getServer().runOnServer(server -> {
                ServerWorld f = server.getWorld(Fracture.WORLD);
                BlockState st = f.getBlockState(ped);
                log("pedestal=" + st);
                if (st.isOf(ModBlocks.CORE_PEDESTAL)) Fracture.takeCore(player(server), f, ped, st);
            });
            ctx.waitTicks(45);
            ctx.takeScreenshot("18_guardians");
            sp.getServer().runCommand("kill @e[type=minecraft:vex]");
            sp.getServer().runCommand("kill @e[type=minecraft:zombie]");

            // the heart and the ending
            tp(sp, true, 7.5, 73, 16.5, 157f, -12f);
            ctx.waitTicks(40);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("19_seam_heart");
            sp.getServer().runOnServer(server -> {
                ServerWorld f = server.getWorld(Fracture.WORLD);
                ServerPlayerEntity p = player(server);
                BlockState hs = f.getBlockState(Fracture.HEART);
                log("heart=" + hs);
                if (hs.isOf(ModBlocks.SEAM_HEART)) {
                    f.setBlockState(Fracture.HEART, hs.with(SeamHeartBlock.CORES, 3));
                    Ending.insertCore(p, f, Fracture.HEART, f.getBlockState(Fracture.HEART), new ItemStack(ModItems.SEAM_CORE));
                }
            });
            ctx.waitTicks(90);
            ctx.takeScreenshot("20_ending_shatter");
            ctx.waitTicks(100);
            ctx.takeScreenshot("21_ending_hand");
            ctx.waitTicks(70);
            ctx.takeScreenshot("22_ending_white");
            ctx.waitTicks(60);
            ctx.takeScreenshot("23_credits");
            ctx.waitTicks(200);
            ctx.takeScreenshot("24_credits_scroll");
            ctx.setScreen(() -> null);
            ctx.waitTicks(60);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("25_back_home");
            sp.getServer().runOnServer(server -> {
                ServerPlayerEntity p = player(server);
                log("final stage=" + TearData.get(p).stage() + " world=" + p.getEntityWorld().getRegistryKey().getValue());
            });
        }
    }
}
