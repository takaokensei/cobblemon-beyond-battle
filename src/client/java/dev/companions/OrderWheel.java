package dev.companions;

import com.cobblemon.mod.common.api.moves.Move;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.gui.PokemonGuiUtilsKt;
import com.cobblemon.mod.common.client.gui.ProfileTransformType;
import com.cobblemon.mod.common.client.gui.TypeIcon;
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState;
import com.cobblemon.mod.common.entity.PoseType;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.activestate.SentOutState;
import com.mojang.blaze3d.platform.InputConstants;
import dev.companions.action.MoveCatalog;
import dev.companions.action.TargetKind;
import dev.companions.work.DigPolicy;
import dev.companions.work.FarmTeamState;
import dev.companions.work.HelperState;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class OrderWheel implements ClientModInitializer {
    private static UUID helper;
    private static final Map<UUID, String> farmRoles = new LinkedHashMap<>();

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(HelperState.Companion.getTYPE(), (state, context) -> helper = state.getPartner());
        ClientPlayNetworking.registerGlobalReceiver(FarmTeamState.Companion.getTYPE(), (state, context) -> {
            farmRoles.clear();
            for (var entry : state.getEntries()) {
                farmRoles.put(entry.getPartner(), entry.getRole());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { helper = null; farmRoles.clear(); });
        var key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.companions.wheel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, "category.companions"));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) {
                if (mc.screen == null && mc.getOverlay() == null && available(mc)) {
                    mc.setScreen(new Menu(mc.player, key));
                }
            }
        });
    }

    private static boolean available(Minecraft mc) {
        return mc.player != null && mc.player.isAlive() && !mc.player.isSpectator()
            && mc.getConnection() != null && ClientPlayNetworking.canSend(DirectOrder.Companion.getTYPE());
    }

    private static final class Menu extends Screen {
        private static final int HELP = 10, SETTINGS = 11, DIVE = 12, DIG = 13;
        private static final WheelChoice[] CHOICES = WheelChoice.values();
        private final LocalPlayer trainer;
        private final KeyMapping opener;
        private final List<Pokemon> partners;
        private final List<Offer> moves;
        private final List<FloatingState> portraits;
        private final boolean hasDigger;
        private int page, hover;
        private long focusedAt;

        private record Offer(Move move, int partner) {}

        Menu(LocalPlayer trainer, KeyMapping opener) {
            super(Component.translatable("wheel.companions.title"));
            this.trainer = trainer;
            this.opener = opener;
            partners = sentOut();
            portraits = partners.stream().map(p -> new FloatingState()).toList();
            boolean digger = false;
            var known = new LinkedHashMap<String, Offer>();
            for (int i = 0; i < partners.size(); i++) {
                var mon = partners.get(i);
                var types = new java.util.ArrayList<String>();
                for (var t : mon.getTypes()) types.add(t.getShowdownId());
                var moveNames = new java.util.ArrayList<String>();
                for (var move : mon.getMoveSet()) {
                    if (move != null) {
                        moveNames.add(move.getName());
                        if (WheelMoves.phrase(move.getName()) != null)
                            known.putIfAbsent(move.getName(), new Offer(move, i));
                    }
                }
                if (DigPolicy.canDig(types, mon.getSpecies().getName(), mon.getAbility().getName(), moveNames)) {
                    digger = true;
                }
            }
            hasDigger = digger;
            moves = List.copyOf(known.values());
        }

        private static List<Pokemon> sentOut() {
            var result = new java.util.ArrayList<Pokemon>();
            for (var pokemon : CobblemonClient.INSTANCE.getStorage().getParty()) {
                if (pokemon != null && !pokemon.isFainted() && pokemon.getState() instanceof SentOutState)
                    result.add(pokemon);
            }
            return result;
        }

        private WheelMoves wheel() {
            return WheelMoves.layout(width, height, moves.size() - page * WheelMoves.PAGE);
        }

        private int helperIndex() {
            for (int i = 0; i < partners.size(); i++)
                if (partners.get(i).getUuid().equals(helper)) return i;
            return -1;
        }

        private boolean hasWaterPartner() {
            for (var pokemon : partners) {
                for (var type : pokemon.getTypes()) {
                    if ("water".equalsIgnoreCase(type.getName())) return true;
                }
            }
            return false;
        }

        private int pick(double x, double y) {
            var ring = wheel();
            double right = (x - ring.cx()) / ring.scale() - 78, down = (y - ring.cy()) / ring.scale() - 96;
            if (right >= 0 && right < 52 && down >= 0 && down < 14) return SETTINGS;
            double left = (x - ring.cx()) / ring.scale() + 130;
            if (hasWaterPartner() && left >= 0 && left < 52 && down >= 0 && down < 14) return DIVE;
            double digDown = (y - ring.cy()) / ring.scale() + 110;
            if (hasDigger && right >= 0 && right < 52 && digDown >= 0 && digDown < 14) return DIG;
            if (!partners.isEmpty() && Math.abs(x - ring.cx()) < 30 * ring.scale()
                && Math.abs(y - ring.cy() - 29 * ring.scale()) < 7 * ring.scale()) return HELP;
            return ring.pick(x, y);
        }

        private Offer offer(int key) {
            return moves.get(page * WheelMoves.PAGE + key - 5);
        }

        @Override public boolean isPauseScreen() { return false; }

        @Override
        public void tick() {
            if (minecraft.player != trainer || !available(minecraft) || !partners.equals(sentOut())) onClose();
        }

        @Override
        public void mouseMoved(double x, double y) {
            int next = pick(x, y);
            if (hover == next) return;
            hover = next;
            focusedAt = System.nanoTime();
            if (hover != 0) minecraft.getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_LOOM_SELECT_PATTERN, 1.5f, 0.22f));
        }

        private String command(int key) {
            if (key == HELP) return helperIndex() >= 0 ? "companions stop" : "companions order ajuda aqui";
            if (key == DIVE) return "companions order dive";
            if (key == DIG) return "companions dig";
            if (key == WheelMoves.FIELD) return "companions work " + (FieldWorkBadge.isOn() ? "off" : "on");
            if (key <= 0 || key > 4 + wheel().count()) return null;
            if (key <= 4) return "companions order " + CHOICES[key - 1].phrase;
            var selected = offer(key);
            String id = selected.move().getName();
            for (var move : partners.get(selected.partner()).getMoveSet()) {
                if (move != null && move.getName().equals(id)) {
                    String phrase = WheelMoves.phrase(id);
                    if (phrase != null) return "companions order " + phrase;
                }
            }
            return null;
        }

        private void choose(int key) {
            if (minecraft.screen != this) return;
            if (key == SETTINGS) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
                minecraft.setScreen(new dev.companions.settings.SettingsScreen(null));
                return;
            }
            if (minecraft.player == trainer && available(minecraft) && partners.equals(sentOut())) {
                String command = command(key);
                if (command != null) {
                    trainer.connection.sendCommand(command);
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.15f));
                }
            }
            onClose();
        }

        @Override
        public boolean mouseClicked(double x, double y, int button) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) onClose();
            else if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) choose(pick(x, y));
            else return false;
            return true;
        }

        @Override
        public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
            if (moves.size() <= WheelMoves.PAGE || vertical == 0) return false;
            int pages = (moves.size() + WheelMoves.PAGE - 1) / WheelMoves.PAGE;
            page = Math.floorMod(page + (vertical < 0 ? 1 : -1), pages);
            mouseMoved(x, y);
            return true;
        }

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            int number = key - GLFW.GLFW_KEY_1 + 1;
            if (number >= 1 && number <= 4 + wheel().count()) {
                choose(number);
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override
        public boolean keyReleased(int key, int scan, int modifiers) {
            // Tap to browse or hold, point and release. World-changing field work requires a click.
            if (opener.matches(key, scan) && hover > 0 && hover < WheelMoves.FIELD) {
                choose(hover);
                return true;
            }
            return super.keyReleased(key, scan, modifiers);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            var ring = wheel();
            g.fill(0, 0, width, height, 0x44091422);
            g.pose().pushPose();
            g.pose().translate(ring.cx(), ring.cy(), 0);
            g.pose().scale(ring.scale(), ring.scale(), 1);
            float t = Math.clamp((System.nanoTime() - focusedAt) / 95_000_000f, 0f, 1f);
            for (int key = 1; key <= 4 + ring.count(); key++)
                sector(g, ring, key, key == hover ? 1 - (1 - t) * (1 - t) : 0);
            hub(g, partialTick);
            // Outside the ring, so it never takes the place of an order.
            boolean focused = hover == SETTINGS;
            g.fill(78, 96, 130, 110, focused ? 0xffe0fffa : 0xd00c1727);
            fit(g, Component.translatable("wheel.companions.settings"), 104, 99, 46, focused ? 0xff0c1727 : 0xffacf7ea);
            if (hasWaterPartner()) {
                boolean diveFocused = hover == DIVE;
                g.fill(-130, 96, -78, 110, diveFocused ? 0xffe0fffa : 0xd00c1727);
                fit(g, Component.translatable("wheel.companions.dive"), -104, 99, 46, diveFocused ? 0xff0c1727 : 0xff7ce0ff);
            }
            if (hasDigger) {
                boolean digFocus = hover == DIG;
                g.fill(78, -110, 130, -96, digFocus ? 0xffe0fffa : 0xd00c1727);
                fit(g, Component.translatable("dig.companions.wheel"), 104, -107, 46, digFocus ? 0xff0c1727 : 0xfff5d487);
            }
            if (!farmRoles.isEmpty()) {
                int rowY = 114;
                for (var pokemon : partners) {
                    String role = farmRoles.get(pokemon.getUuid());
                    if (role == null) continue;
                    Component line = pokemon.getDisplayName(false).copy()
                        .append(Component.literal(" · "))
                        .append(Component.translatable("work.companions.farm_role." + role));
                    g.fill(56, rowY, 130, rowY + 11, 0xd00c1727);
                    fit(g, line, 93, rowY + 2, 70, 0xffacf7ea);
                    rowY += 12;
                }
            }
            g.pose().popPose();
        }

        private void sector(GuiGraphics g, WheelMoves ring, int key, float focus) {
            Move move = key <= 4 ? null : offer(key).move();
            int color = move == null ? 0xff77e8db : 0xff000000 | move.getType().getPrimaryColor();
            WheelArt.sector(g, ring, key, color, focus);
            double angle = ring.angle(key);
            double distance = WheelMoves.MID + 6 * focus;
            g.pose().pushPose();
            g.pose().translate(Math.round(Math.sin(angle) * distance), -Math.round(Math.cos(angle) * distance), 0);
            float zoom = 1 + 0.09f * focus;
            g.pose().scale(zoom, zoom, 1);
            Component label;
            if (move == null) {
                WheelArt.glyph(g, key);
                label = Component.translatable("wheel.companions." + CHOICES[key - 1].name().toLowerCase(Locale.ROOT));
            } else {
                new TypeIcon(-8, -14, move.getType(), null, false, false, 0f, 0f, 1f).render(g);
                label = move.getDisplayName();
            }
            fit(g, label, move == null ? 0 : (key < 7 ? -1 : 1), 6, ring.span(key) == 2 ? 43 : 56, 0xffffffff);
            g.fill(-22, -13, -12, -2, 0xff0c1727);
            fit(g, Component.literal(Integer.toString(key)), -17, -11, 8, 0xffe1fffb);
            g.pose().popPose();
        }

        private void hub(GuiGraphics g, float partialTick) {
            WheelArt.hub(g);
            boolean work = FieldWorkBadge.isOn();
            boolean toggle = hover == WheelMoves.FIELD;
            g.fill(-30, -36, 30, -22, toggle ? 0xffe0fffa : 0xff0c1727);
            fit(g, Component.translatable("wheel.companions.field"), -8, -33, 39, toggle ? 0xff0c1727 : 0xffffffff);
            g.fill(13, -33, 27, -25, work ? 0xff18ac90 : 0xff586679);
            int knob = work ? 20 : 14;
            g.fill(knob, -32, knob + 6, -26, 0xffffffff);
            Offer selected = hover >= 5 && hover < WheelMoves.FIELD ? offer(hover) : null;
            int active = helperIndex();
            int index = selected == null ? Math.max(0, active) : selected.partner();
            if (!partners.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(0, -31, 30);
                PokemonGuiUtilsKt.drawProfilePokemon(partners.get(index).asRenderablePokemon(), g.pose(),
                    new Quaternionf().rotationXYZ(0.23f, 0.61f, 0), PoseType.PROFILE, portraits.get(index),
                    partialTick, 24f, ProfileTransformType.PROFILE, false, 1, 1, 1, 1, 0, 0, 13);
                g.pose().popPose();
            }
            Component name = partners.isEmpty() ? title : partners.get(index).getDisplayName(false);
            Component detail = null;
            Component moveTargets = null;
            if (selected != null) {
                var move = selected.move();
                name = move.getDisplayName();
                var spec = MoveCatalog.INSTANCE.get(move.getName());
                double range = spec.getMaxRange();
                detail = Component.translatable("wheel.companions.range", move.getType().getDisplayName(),
                    range == (int) range ? Integer.toString((int) range) : Double.toString(range));
                var targets = Component.empty();
                for (var target : TargetKind.values()) {
                    if (!spec.getSupportedTargets().contains(target)) continue;
                    if (!targets.getString().isEmpty()) targets.append(Component.literal(" · "));
                    targets.append(Component.translatable("wheel.companions.target." + target.name().toLowerCase(Locale.ROOT)));
                }
                if (!targets.getString().isEmpty()) moveTargets = targets;
            } else if (toggle) {
                detail = Component.translatable(work ? "wheel.companions.disable" : "wheel.companions.enable");
            } else if (hover > 0 && hover <= 4) {
                detail = Component.translatable("wheel.companions.short." + CHOICES[hover - 1].name().toLowerCase(Locale.ROOT));
            } else if (hover == 0 && moves.size() > WheelMoves.PAGE && active < 0) {
                detail = Component.translatable("wheel.companions.scroll").append(" " + (page + 1) + "/" +
                    ((moves.size() + WheelMoves.PAGE - 1) / WheelMoves.PAGE));
            } else if (hover == 0 && partners.isEmpty()) {
                detail = Component.translatable("wheel.companions.missing.partner");
            } else if (hover == 0 && moves.isEmpty()) {
                detail = Component.translatable("wheel.companions.missing.move");
            }
            boolean button = !partners.isEmpty() && (hover == HELP || hover == 0);
            if (button && detail != null) name = detail;
            fit(g, name, 0, button ? 13 : detail == null ? 20 : 16, 75, 0xffffffff);
            if (button) {
                boolean focused = hover == HELP;
                int ink = WheelArt.help(g, active >= 0, focused);
                String label = active < 0 ? "help_here" : focused ? "stop_help" : "helping";
                fit(g, Component.translatable("wheel.companions." + label), 5, 25, 46, ink);
                return;
            }
            if (detail != null) fit(g, detail, 0, 27, 65, 0xffacf7ea);
            if (moveTargets != null) fit(g, moveTargets, 0, 39, 65, 0xffacf7ea);
        }

        private void fit(GuiGraphics g, Component text, int x, int y, int space, int color) {
            int pixels = font.width(text);
            float scale = Math.min(1f, (float) space / Math.max(1, pixels));
            g.pose().pushPose();
            g.pose().translate(x - pixels * scale / 2, y + (1 - scale) * 4, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, text, 0, 0, color, false);
            g.pose().popPose();
        }
    }
}
