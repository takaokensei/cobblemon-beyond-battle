package dev.companions.settings;

import com.mojang.serialization.Codec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * Looks and behaves like Minecraft's own option screens.
 * In Java on purpose: Kotlin casts to the hidden type OptionInstance.ValueSet, and the game crashes when the screen opens.
 */
public final class SettingsScreen extends OptionsSubScreen {
    public SettingsScreen(Screen back) {
        super(back, Minecraft.getInstance().options, Component.translatable("settings.companions.title"));
    }

    @Override
    protected void addOptions() {
        var now = Settings.getNow();
        var voices = List.of(Settings.Voice.values());
        var voice = new OptionInstance<Settings.Voice>(
            "settings.companions.voice", tip("voice"),
            (name, value) -> Component.translatable("settings.companions.voice." + value.name().toLowerCase(Locale.ROOT)),
            new OptionInstance.Enum<>(voices, Codec.INT.xmap(voices::get, Settings.Voice::ordinal)),
            now.getVoice(), value -> save(value, null, null, null, null));
        var shake = new OptionInstance<Integer>(
            "settings.companions.shake", tip("shake"),
            (name, value) -> value == 0 ? CommonComponents.optionNameValue(name, CommonComponents.OPTION_OFF)
                : Component.translatable("options.percent_value", name, value),
            new OptionInstance.IntRange(0, 100), now.getShake(), value -> save(null, value, null, null, null));
        list.addSmall(voice, shake,
            OptionInstance.createBoolean("settings.companions.effects", tip("effects"), now.getEffects(),
                value -> save(null, null, value, null, null)),
            OptionInstance.createBoolean("settings.companions.glow", tip("glow"), now.getGlow(),
                value -> save(null, null, null, value, null)),
            OptionInstance.createBoolean("settings.companions.scenes", tip("scenes"), now.getScenes(),
                value -> save(null, null, null, null, value)));
    }

    /** Changes one value and keeps the others. */
    private static void save(Settings.Voice voice, Integer shake, Boolean effects, Boolean glow, Boolean scenes) {
        var now = Settings.getNow();
        Settings.INSTANCE.change(new Settings.Values(
            voice != null ? voice : now.getVoice(), shake != null ? shake : now.getShake(),
            effects != null ? effects : now.getEffects(), glow != null ? glow : now.getGlow(),
            scenes != null ? scenes : now.getScenes()));
    }

    private static <T> OptionInstance.TooltipSupplier<T> tip(String name) {
        return OptionInstance.cachedConstantTooltip(Component.translatable("settings.companions." + name + ".tip"));
    }
}
