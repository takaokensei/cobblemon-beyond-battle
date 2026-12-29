package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.interaction.PokemonInteractions;
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.CarriedDrop;
import dev.companions.CastFrame;
import dev.companions.CompanionsSounds;
import dev.companions.DirectOrder;
import dev.companions.FlameSurfaceKt;
import dev.companions.ImpactSurface;
import dev.companions.OrderPacketKind;
import dev.companions.Phase;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;
import org.joml.Vector3f;
import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Disposable real-flow client probe (NEVER bundled in the Companions JAR).
 * Exercises the REAL server-authoritative player path: Survival mode, real Cobblemon AI (NoAI=false),
 * Charmeleon starting 180 deg away from the stone wall, real C2S DirectOrder packets (no synthetic CastFrame).
 * Captures phase-exact unobstructed side-view PNG screenshots in `<gameDir>/screenshots/`.
 */
public final class Probe implements ClientModInitializer {
    private class_1113 flameVoice;
    private boolean voiceActive;
    private boolean entered, soundsChecked, orderedFirst, orderedSecond, canceledSecond;
    private boolean shotAim, shotCharge, shotFire1, shotFire3, shotRest, shotCancel;
    private volatile int ticks;
    private int seen, clientTime, stageTicks, firstDoneAt = -1;
    private int fireAge, restAge, cancelWait = -1;
    private volatile UUID trainer;
    private volatile int actorId = -1;
    private volatile boolean stageReady;
    private volatile Phase observedPhase = Phase.DONE;
    private volatile class_243 targetPoint;
    private volatile class_243 sidePos;
    private volatile class_243 midPoint;
    private PokemonEntity entity;
    private class_1542 drop;
    private volatile boolean setupFetch, returning, delivered;
    private volatile class_243 fetchPoint;
    private int fetchTicks, deliveredTicks;
    private volatile boolean equipFlower, showFlower, flowerShown;
    private int flowerAge;
    private boolean shotCarry;

    /** One official Cobblemon effect per row, each ordered by its Portuguese name like a player would do. */
    private record Show(String species, String move, String order) {}
    private static final List<Show> SHOWS = List.of(
        new Show("pikachu", "thunderbolt", "usa choque do trovão"),
        new Show("squirtle", "watergun", "usa revólver d'água"),
        new Show("bulbasaur", "razorleaf", "solta folha navalha ali"),
        new Show("gastly", "shadowball", "usa bola sombria"),
        new Show("eevee", "quickattack", "usa ataque rápido"),
        new Show("pikachu", "thunderbolt", "usa choque do trovão"));
    private volatile int showWanted = -1, showReady = -1;
    private int show = -1, showTicks, showCast, showEnd;
    private int materialTicks, impactTick = -1;
    private boolean shotImpact;

    // Isolated renderer check after all real orders. These columns exist only on the
    // disposable client. No CastFrame, target sound or extra server order is generated.
    private boolean showMaterials(class_310 mc) {
        materialTicks++;
        var center = new class_243(Math.floor(targetPoint.field_1352), targetPoint.field_1351, sidePos.field_1350);
        moveAndAimClient(mc, sidePos, center);
        if (materialTicks == 1 || materialTicks == 30) {
            var blocks = new class_2248[] {class_2246.field_27119, class_2246.field_10161, class_2246.field_10491};
            var expected = new ImpactSurface[] {ImpactSurface.METAL, ImpactSurface.WOOD, ImpactSurface.SNOW};
            for (int i = 0; i < blocks.length; i++) {
                var end = center.method_1031(0, 0, (i - 1) * 2);
                if (materialTicks == 1) {
                    for (int dy = -1; dy <= 1; dy++) {
                        var pos = class_2338.method_49637(end.field_1352, end.field_1351 + dy, end.field_1350);
                        mc.field_1687.method_8501(pos, blocks[i].method_9564());
                    }
                } else {
                    var surface = FlameSurfaceKt.flameSurface(mc, end.method_1031(-2, 0, 0), end);
                    if (surface != expected[i]) throw new AssertionError("Expected " + expected[i] + ", got " + surface);
                    System.out.println("PROBE_MATERIAL " + surface);
                }
            }
        }
        if (materialTicks == 25 || materialTicks == 35 || materialTicks == 39) {
            snap(mc, "flame_materials_" + materialTicks + ".png");
        }
        return materialTicks >= 52;
    }

    private static void snap(class_310 mc, String fileName) {
        try {
            File dir = new File(mc.field_1697, "screenshots");
            dir.mkdirs();
            class_318.method_22690(mc.field_1697, fileName, mc.method_1522(), msg ->
                System.out.println("PROBE_SHOT " + fileName + " -> " + msg.getString()));
        } catch (Throwable t) {
            System.out.println("PROBE_SHOT_ERR " + fileName + " " + t);
        }
    }

    private int serverTick;
    private long serverMoved = System.nanoTime(), calmSince = System.nanoTime();

    /** A busy machine can freeze the server for seconds and then run all its missed ticks at once. */
    private void watchServer(class_310 mc) {
        long now = System.nanoTime(), frozen = (now - serverMoved) / 1_000_000;
        int tick = mc.method_1576() == null ? serverTick : mc.method_1576().method_3780();
        if (frozen > 250) calmSince = now;
        if (tick == serverTick) return;
        serverTick = tick;
        serverMoved = now;
        if (frozen > 500 && observedPhase != Phase.DONE) System.out.println("PROBE_STALL during a cast, ms=" + frozen);
    }

    private boolean calm() { return System.nanoTime() - calmSince > 3_000_000_000L; }

    private static void reportFlowerClip(Object clip) {
        if (clip instanceof BedrockActiveAnimation bedrock) {
            System.out.println("FLOWER_CLIP " + bedrock.getAnimation().getName());
        }
    }

    private void moveAndAimClient(class_310 mc, class_243 pos, class_243 lookAt) {
        var p = mc.field_1724;
        if (p == null) return;
        p.method_5808(pos.field_1352, pos.field_1351, pos.field_1350, p.method_36454(), p.method_36455());
        class_243 eye = p.method_33571();
        double dx = lookAt.field_1352 - eye.field_1352;
        double dy = lookAt.field_1351 - eye.field_1351;
        double dz = lookAt.field_1350 - eye.field_1350;
        double horiz = Math.hypot(dx, dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.max(1e-6, horiz)));
        p.method_36456(yaw);
        p.method_36457(pitch);
        p.method_5847(yaw);
    }

    /** A channel has a single receiver, so wrap the mod's own one: note the phase, then let it run unchanged. */
    @SuppressWarnings("unchecked")
    private void observeFrames() {
        var type = CastFrame.Companion.getTYPE();
        var original = (ClientPlayNetworking.PlayPayloadHandler<CastFrame>) ClientPlayNetworking.unregisterGlobalReceiver(type.comp_2242());
        if (original == null) throw new IllegalStateException("Companions did not register its receiver");
        ClientPlayNetworking.registerGlobalReceiver(type, (msg, ctx) -> {
            var next = msg.getCanceled() ? Phase.DONE : msg.getPhase();
            if (next != observedPhase) {
                System.out.println("PROBE_PHASE " + next);
                if (next == Phase.FIRE) fireAge = 0;
                if (next == Phase.REST) restAge = 0;
            }
            observedPhase = next;
            original.receive(msg, ctx);
        });
    }

    private static void holdVoiceKey(boolean down) {
        class_304.method_1416(class_3675.class_307.field_1668.method_1447(86), down); // V via KeyMapping.set
    }

    /** The server drops numbers it has seen. The probe sends its own orders, so move the mod's counter past them. */
    private static void followProbeSequence(long last) {
        try {
            for (var mod : net.fabricmc.loader.api.FabricLoader.getInstance().getEntrypoints("client", ClientModInitializer.class)) {
                if (!mod.getClass().getName().equals("dev.companions.FieldClient")) continue;
                var counter = mod.getClass().getDeclaredField("sequence");
                counter.setAccessible(true);
                counter.setLong(mod, last);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** V is down since tick 60. Plays a spoken order into the virtual microphone and lets go when it ends. */
    private void speakOrder(class_310 mc) {
        try {
            if (showTicks == 75) {
                var lang = dev.companions.speech.VoiceLanguage.fromMinecraft(mc.method_1526().method_4669());
                String wav = lang == dev.companions.speech.VoiceLanguage.EN
                    ? System.getProperty("fieldlab.speech.en")
                    : System.getProperty("fieldlab.speech");
                System.out.println("PROBE_VOICE speaking " + lang.getCode());
                speech = new ProcessBuilder("paplay", "--device=fieldlab_mic", wav).inheritIO().start();
            }
            if (showTicks == 85) snap(mc, "voice_listening.png");
            if (speech != null && speechEnd == 0 && !speech.isAlive()) {
                speechEnd = showTicks;
                holdVoiceKey(false);
            }
            if (speechEnd > 0 && showTicks == speechEnd + 14) snap(mc, "voice_heard.png");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The first press only downloads the recognizer, like on a player's computer. */
    private void setUpVoice(class_310 mc) {
        if (show == 0 && showTicks == 5) holdVoiceKey(true);
        if (show == 0 && showTicks == 25) {
            holdVoiceKey(false);
            snap(mc, "voice_setup.png");
        }
        var lang = dev.companions.speech.VoiceLanguage.fromMinecraft(mc.method_1526().method_4669());
        if (!voiceReady && dev.companions.speech.SpeechFiles.INSTANCE.ready(mc.field_1697.toPath().resolve("companions-voice"), lang)) {
            voiceReady = true;
            System.out.println("PROBE_VOICE ready " + lang.getCode());
        }
    }

    private Process speech;
    private int speechEnd;
    private boolean voiceReady;
    private int voiceWait;

    /** Runs after the older checks. The last row is canceled halfway. Returns true when every row is done. */
    private boolean showOfficialMoves(class_310 mc) {
        if (show < 0 || showEnd >= 45 || showTicks > 500) {
            if (show >= 0 && showEnd < 45) System.out.println("PROBE_OFFICIAL timeout " + SHOWS.get(show).move());
            if (++show >= SHOWS.size()) return true;
            showTicks = showCast = showEnd = 0;
            showWanted = show;
        }
        if (showReady != show) { showTicks = 0; return false; }
        var row = SHOWS.get(show);
        boolean cancel = show == SHOWS.size() - 1;
        showTicks++;
        mc.field_1690.method_31043(class_5498.field_26664);
        boolean voice = row.move().equals("quickattack");
        // A spoken order leaves when the key is released, so keep aiming until the partner reacts.
        moveAndAimClient(mc, sidePos, showTicks <= 62 || voice && showCast == 0 ? targetPoint : midPoint);
        setUpVoice(mc);
        // The spoken order needs the download that the first row started. Give a slow server two minutes.
        if (voice && !voiceReady && voiceWait++ < 2400) { showTicks = 0; return false; }
        if (showTicks == 60) {
            System.out.println("PROBE_OFFICIAL order " + row.move() + (cancel ? " (cancel)" : voice ? " (voice)" : ""));
            if (voice) {
                followProbeSequence(9L + 2 * show);
                holdVoiceKey(true);
            }
            else ClientPlayNetworking.send(new DirectOrder(10L + 2 * show, OrderPacketKind.TEXT_OR_VOICE_ORDER, row.order(), 1f, false));
        }
        if (voice) speakOrder(mc);
        if (observedPhase == Phase.CHARGE || observedPhase == Phase.FIRE || showCast > 0 && observedPhase == Phase.REST) {
            showCast++;
            if (cancel && showCast == 12) {
                System.out.println("PROBE_OFFICIAL cancel");
                ClientPlayNetworking.send(new DirectOrder(11L + 2 * show, OrderPacketKind.CANCEL, "", 1f, false));
            }
            if (!cancel && showCast % 7 == 0) snap(mc, String.format(Locale.ROOT, "official_%s_%02d.png", row.move(), showCast));
        } else if (showCast > 0) {
            showEnd++;
            if (!cancel && (showEnd == 3 || showEnd == 8)) snap(mc, String.format(Locale.ROOT, "official_%s_end%02d.png", row.move(), showEnd));
            if (cancel && showEnd == 40) snap(mc, "official_after_cancel.png");
        }
        return false;
    }

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) {
            throw new IllegalStateException("Use disposable test world only");
        }
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!mc.method_1530()) return;
            if (!entered && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                observeFrames();
                System.out.println("PROBE launching fresh real-flow demo world");
                mc.method_41735().method_41895(
                    "Demo_World",
                    MinecraftServer.field_17704,
                    class_5285.field_40367,
                    class_5317::method_41598,
                    mc.field_1755
                );
            }
            if (mc.field_1724 == null || mc.field_1687 == null) return;
            trainer = mc.field_1724.method_5667();
            if (mc.field_1755 != null && mc.field_1755.getClass().getName().equals("net.minecraft.class_417")) {
                mc.method_1507(null);
            }
            clientTime++;
            watchServer(mc);

            if (!soundsChecked && clientTime >= 15) {
                soundsChecked = true;
                // Observe the resolved file after Minecraft follows event aliases.
                mc.method_1483().method_4878((instance, event, distance) -> {
                    String id = instance.method_4775().toString();
                    if (!id.startsWith("companions:move.flamethrower.")) return;
                    System.out.println("AUDIO_RESOLVED " + instance.method_4776().method_4766());
                    if (id.endsWith(".target")) {
                        impactTick = clientTime;
                        System.out.println("PROBE_FLAME volume=" + instance.method_4781() + " pitch=" + instance.method_4782());
                    }
                    if (id.endsWith(".actor")) flameVoice = instance;
                });
                for (var se : CompanionsSounds.INSTANCE.getALL()) {
                    var loaded = mc.method_1483().method_4869(se.method_14833()) != null;
                    System.out.println("PROBE_SOUND " + se.method_14833() + " loaded=" + loaded);
                }
            }

            // One readback for the whole burst. Wait for actual contact even when the
            // server runs behind the client, and keep the repeat cast free for cancel.
            if (!shotImpact && !orderedSecond && impactTick >= 0 && clientTime - impactTick >= 8) {
                shotImpact = true;
                snap(mc, "flame_impact_8.png");
            }
            boolean playing = flameVoice != null && mc.method_1483().method_4877(flameVoice);
            if (playing != voiceActive) {
                voiceActive = playing;
                System.out.println("AUDIO_ACTOR active=" + voiceActive);
            }

            if (stageReady && targetPoint != null && sidePos != null && midPoint != null) {
                // Let the terrain and models render before the first order. On software GL, loading
                // the world can otherwise batch several phase packets into a single client tick.
                int castTick = ++stageTicks - 100;
                if (castTick <= 84 && !orderedFirst) {
                    mc.field_1690.method_31043(class_5498.field_26664);
                    moveAndAimClient(mc, sidePos, targetPoint);
                }
                if (castTick >= 85 && (calm() || castTick > 700) && !orderedFirst && ClientPlayNetworking.canSend(DirectOrder.Companion.getTYPE())) {
                    orderedFirst = true;
                    moveAndAimClient(mc, sidePos, targetPoint);
                    System.out.println("PROBE sending real DirectOrder TRIGGER_PRIMARY #1");
                    ClientPlayNetworking.send(new DirectOrder(1L, OrderPacketKind.TRIGGER_PRIMARY, "", 1.0f, false));
                }

                // Frame unobstructed side-profile of Charmeleon + stone wall once cast starts.
                if (orderedFirst && !orderedSecond) {
                    if (observedPhase == Phase.AIM && !shotAim) {
                        shotAim = true;
                        moveAndAimClient(mc, sidePos, midPoint);
                        snap(mc, "m2_01_aim_turn.png");
                    }
                    if (observedPhase == Phase.CHARGE && !shotCharge) {
                        shotCharge = true;
                        moveAndAimClient(mc, sidePos, midPoint);
                        snap(mc, "m2_02_charge.png");
                    }
                    if (observedPhase == Phase.FIRE) {
                        fireAge++;
                        if (fireAge == 3 && !shotFire1) {
                            shotFire1 = true;
                            mc.field_1690.method_31043(class_5498.field_26664);
                            moveAndAimClient(mc, sidePos, midPoint);
                            snap(mc, "m2_03_fire_first_person.png");
                        }
                        if (fireAge == 7 && !shotFire3) {
                            shotFire3 = true;
                            mc.field_1690.method_31043(class_5498.field_26665); // THIRD_PERSON_BACK
                            moveAndAimClient(mc, sidePos, midPoint);
                            snap(mc, "m2_04_fire_third_person.png");
                        }
                        // Return to the side view once the third-person frame has rendered.
                        if (fireAge == 9) mc.field_1690.method_31043(class_5498.field_26664);
                    }
                    if (observedPhase == Phase.REST) restAge++;
                    // A slow runner can receive REST and DONE almost together. Do not wait for a rest that is over.
                    if (!shotRest && (restAge >= 2 || shotFire1 && observedPhase == Phase.DONE)) {
                        shotRest = true;
                        mc.field_1690.method_31043(class_5498.field_26664);
                        moveAndAimClient(mc, sidePos, midPoint);
                        snap(mc, "m2_05_rest.png");
                    }
                }

                // Software rendering and world generation can put the two clocks far apart.
                // Wait for the real recovery and let the partner turn back before casting again.
                if (shotRest && observedPhase == Phase.DONE && firstDoneAt < 0) firstDoneAt = ticks;
                int recovered = firstDoneAt < 0 ? -1 : ticks - firstDoneAt;
                if (orderedSecond && observedPhase == Phase.AIM) moveAndAimClient(mc, sidePos, midPoint);
                if (recovered >= 50 && !orderedSecond) {
                    mc.field_1690.method_31043(class_5498.field_26664);
                    moveAndAimClient(mc, sidePos, targetPoint);
                }
                if (recovered >= 70 && (calm() || recovered > 700) && !orderedSecond && ClientPlayNetworking.canSend(DirectOrder.Companion.getTYPE())) {
                    orderedSecond = true;
                    moveAndAimClient(mc, sidePos, targetPoint);
                    System.out.println("PROBE sending real DirectOrder TRIGGER_PRIMARY #2 (for cancel test)");
                    ClientPlayNetworking.send(new DirectOrder(2L, OrderPacketKind.TRIGGER_PRIMARY, "", 1.0f, false));
                }
                if (orderedSecond && observedPhase == Phase.FIRE && !canceledSecond && ClientPlayNetworking.canSend(DirectOrder.Companion.getTYPE())) {
                    fireAge++;
                    // Cancel before the server's four-tick contact delay.
                    if (fireAge >= 2) {
                        snap(mc, "aim_repeat.png");
                        canceledSecond = true;
                        cancelWait = 0;
                        moveAndAimClient(mc, sidePos, midPoint);
                        System.out.println("PROBE sending real DirectOrder CANCEL #3");
                        ClientPlayNetworking.send(new DirectOrder(3L, OrderPacketKind.CANCEL, "", 1.0f, false));
                    }
                }
                if (cancelWait >= 0) {
                    cancelWait++;
                    if (cancelWait == 18 && !shotCancel) {
                        shotCancel = true;
                        moveAndAimClient(mc, sidePos, midPoint);
                        snap(mc, "m2_06_after_cancel.png");
                    }
                }
            }

            if (actorId > 0 && mc.field_1687.method_8469(actorId) instanceof PokemonEntity actor && actor.getDelegate() instanceof PosableState pose) {
                if (clientTime % 6 == 0) {
                    var mat = pose.getLocatorStates().get("special");
                    if (mat != null && targetPoint != null) {
                        var origin = mat.getOrigin();
                        var fwd = mat.getMatrix().transformDirection(new Vector3f(0f, 0f, -1f));
                        var toT = targetPoint.method_1020(origin).method_1029();
                        double dot = fwd.x * toT.field_1352 + fwd.y * toT.field_1351 + fwd.z * toT.field_1350;
                        System.out.printf(
                            Locale.ROOT,
                            "PROBE_TELEM t=%d ph=%s anim=%d body=%.1f head=%.1f pitch=%.1f mouthDot=%.3f%n",
                            clientTime, observedPhase, pose.getActiveAnimations().size(),
                            actor.field_6283, actor.method_5791(), actor.method_36455(), dot
                        );
                    }
                }
            }

            // Keep the two cast checks intact. Then retrieve a real dropped diamond using the phrase packet.
            if (shotCancel && cancelWait >= 70) setupFetch = true;
            if (fetchPoint != null) {
                fetchTicks++;
                if (fetchTicks <= 14) moveAndAimClient(mc, sidePos, fetchPoint);
                if (fetchTicks == 10) snap(mc, "fetch_01_aim.png");
                if (fetchTicks == 14) {
                    ClientPlayNetworking.send(new DirectOrder(4L, OrderPacketKind.TEXT_OR_VOICE_ORDER, "busca", 1f, false));
                }
                if (returning && mc.field_1687.method_8469(actorId) instanceof PokemonEntity a) {
                    moveAndAimClient(mc, sidePos, new class_243(a.method_23317(), a.method_23318() + 0.8, a.method_23321()));
                    if (!shotCarry && a.method_5739(mc.field_1724) <= 4.4) {
                        shotCarry = true;
                        snap(mc, "fetch_02_carry.png");
                    }
                }
                if (delivered) {
                    deliveredTicks++;
                    if (deliveredTicks == 10) snap(mc, "fetch_03_handoff.png");
                    if (deliveredTicks == 20) {
                        ClientPlayNetworking.send(new DirectOrder(5L, OrderPacketKind.TEXT_OR_VOICE_ORDER, "segue", 1f, false));
                    }
                    if (deliveredTicks >= 20 && mc.field_1687.method_8469(actorId) instanceof PokemonEntity a) {
                        boolean together = deliveredTicks >= 50 && deliveredTicks < 162;
                        mc.field_1690.method_31043(together ? class_5498.field_26665 : class_5498.field_26664);
                        var gaze = together ? sidePos.method_1031(1, 1.3, 8) : a.method_33571();
                        moveAndAimClient(mc, sidePos, gaze);
                        if (flowerShown && (++flowerAge == 6 || flowerAge == 12 || flowerAge == 18)) {
                            snap(mc, "flower_after_" + flowerAge + ".png");
                            if (a.getDelegate() instanceof PosableState state) {
                                if (state.getPrimaryAnimation() != null) reportFlowerClip(state.getPrimaryAnimation().getAnimation());
                                state.getActiveAnimations().forEach(Probe::reportFlowerClip);
                            }
                        }
                        switch (deliveredTicks) {
                            case 43 -> snap(mc, "presence_01_greeting.png");
                            case 87 -> snap(mc, "presence_02_shared.png");
                            case 155 -> snap(mc, "presence_03_rest.png");
                            case 157 -> equipFlower = true;
                            case 169 -> {
                                snap(mc, "flower_before.png");
                                showFlower = true;
                            }
                            case 192 -> snap(mc, "presence_04_return.png");
                            case 194 -> ClientPlayNetworking.send(new DirectOrder(6L, OrderPacketKind.CANCEL, "", 1f, false));
                        }
                    }
                }
            }

            // A slow runner once ran out of 600 server ticks one second after the pickup. Leave room for that.
            if (!delivered && (ticks >= 1200 || clientTime >= 1800)) {
                System.out.println("PROBE timed out before delivery");
                mc.method_1592();
            } else if (deliveredTicks >= 210 && (materialTicks > 0 || showOfficialMoves(mc)) && showMaterials(mc)) {
                System.out.println("PROBE finished cleanly at clientTime=" + clientTime);
                mc.method_1592();
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (trainer == null || !server.method_3799()) return;
            var p = server.method_3760().method_14602(trainer);
            if (p == null) return;
            var w = p.method_51469();
            ticks++;
            if (ticks == 30) {
                p.method_7336(class_1934.field_9215); // Survival
                double x = Math.floor(p.method_23317()) + 0.5;
                double y = Math.floor(p.method_23318());
                double z = Math.floor(p.method_23321()) + 0.5;
                for (int dx = -8; dx <= 5; dx++) {
                    for (int dz = -2; dz <= 10; dz++) {
                        for (int dy = -1; dy <= 5; dy++) {
                            var bp = new class_2338((int) Math.floor(x) + dx, (int) y + dy, (int) Math.floor(z) + dz);
                            boolean floor = dy == -1;
                            boolean wall = dz == 6 && dx >= -1 && dx <= 1 && dy >= 0 && dy <= 3;
                            w.method_8501(bp, (floor || wall ? class_2246.field_10340 : class_2246.field_10124).method_9564());
                        }
                    }
                }
                sidePos = new class_243(x - 5.2, y, z + 3.0);
                targetPoint = new class_243(x + 0.5, y + 1.5, z + 6.0);
                midPoint = new class_243(x + 0.5, y + 1.2, z + 3.4);
                var props = PokemonProperties.Companion.parse("charmeleon level=40");
                props.setMoves(List.of("flamethrower"));
                var mon = props.create();
                Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
                // Real AI active (NoAI=false!), starting 180 deg AWAY from the stone wall!
                entity = mon.sendOut(w, new class_243(x + 0.5, y, z + 0.6), null, e -> kotlin.Unit.INSTANCE);
                if (entity != null) {
                    entity.method_36456(180f);
                    entity.method_5847(180f);
                    entity.method_5636(180f);
                    actorId = entity.method_5628();
                }
                // Move the trainer on the server. A client-side move is undone by the next position sync.
                p.field_13987.method_14363(sidePos.field_1352, sidePos.field_1351, sidePos.field_1350, -90f, 0f);
                stageReady = true;
                System.out.println("PROBE stage ready (Survival, NoAI=false, initialYaw=180) actorId=" + actorId);
            }
            if (showWanted != showReady) {
                var row = SHOWS.get(showWanted);
                if (entity != null) entity.getPokemon().recall();
                var props = PokemonProperties.Companion.parse(row.species() + " level=40");
                props.setMoves(List.of(row.move()));
                var mon = props.create();
                Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
                // The older checks leave the trainer anywhere on the platform.
                p.field_13987.method_14363(sidePos.field_1352, sidePos.field_1351, sidePos.field_1350, -90f, 0f);
                entity = mon.sendOut(w, new class_243(targetPoint.field_1352, sidePos.field_1351, targetPoint.field_1350 - 5.4), null, e -> kotlin.Unit.INSTANCE);
                if (entity != null) actorId = entity.method_5628();
                showReady = showWanted;
            }
            if (setupFetch && drop == null) {
                var point = sidePos.method_1031(9, 0, 0);
                drop = new class_1542(w, point.field_1352, point.field_1351 + 0.1, point.field_1350,
                    new class_1799(class_1802.field_8477, 1), 0, 0, 0);
                drop.method_6975();
                if (!w.method_8649(drop)) throw new IllegalStateException("fetch drop spawn failed");
                fetchPoint = point;
            }
            if (equipFlower) {
                equipFlower = false;
                // Keep the delivered diamond intact in the next slot. A diamond must not trigger the greeting.
                var inventory = p.method_31548();
                var other = PokemonInteractions.INSTANCE.findInteraction(entity);
                if (p.method_6047().method_31574(class_1802.field_8477) && inventory.method_5438(1).method_7960()
                        && (other == null || !"companions:flower_greeting".equals(other.getGrouping().toString()))) {
                    inventory.method_5447(1, p.method_6047());
                    p.method_6122(class_1268.field_5808, new class_1799(class_1802.field_8880, 1)); // Poppy
                }
            }
            if (showFlower) {
                showFlower = false;
                var key = class_2960.method_60655("companions", "flower_greeting");
                var match = PokemonInteractions.INSTANCE.findInteraction(entity);
                if (match != null && key.equals(match.getGrouping())) {
                    var result = p.method_7287(entity, class_1268.field_5808); // Player.interactOn
                    var held = p.method_6047();
                    if (result.method_23665() && entity.getPokemon().isOnInteractionCooldown(key)
                            && held.method_31574(class_1802.field_8880) && held.method_7947() == 1
                            && p.method_31548().method_18861(class_1802.field_8477) == 1) {
                        System.out.println("FLOWER_OK diamond ignored, poppy accepted and retained, cooldown active");
                        flowerShown = true;
                    }
                }
            }
            if (drop != null && !delivered) {
                if (!returning && ((CarriedDrop) drop).companionsCarried()) {
                    System.out.println("PROBE_FETCH picked up");
                    returning = true;
                }
                if (returning && drop.method_31481() && p.method_31548().method_18861(class_1802.field_8477) == 1) {
                    System.out.println("PROBE_FETCH delivered");
                    delivered = true;
                }
            }
            if (entity != null && ticks % 25 == 0) {
                System.out.printf(
                    Locale.ROOT,
                    "PROBE_SERVER t=%d mon=%s hp=%.1f pp=%d onFire=%s%n",
                    ticks, entity.getPokemon().getUuid().toString().substring(0, 8), entity.method_6032(),
                    entity.getPokemon().getMoveSet().get(0).getCurrentPp(),
                    entity.method_5809()
                );
            }
        });
    }
}
