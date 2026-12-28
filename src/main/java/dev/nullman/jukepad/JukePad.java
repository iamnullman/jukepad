package dev.nullman.jukepad;

import java.nio.file.Path;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nullman.jukepad.compat.Hud;
import dev.nullman.jukepad.mc.GameDevice;
import dev.nullman.jukepad.mc.PanelScreen;
import dev.nullman.jukepad.mc.WheelScreen;
import dev.nullman.jukepad.ui.HudView;
import dev.nullman.jukepad.ui.Texts;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class JukePad implements ClientModInitializer {

    public static final String ID = "jukepad";

    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
    private static final KeyMapping MENU = new KeyMapping("key.jukepad.menu", InputConstants.KEY_Y, CATEGORY);
    private static final KeyMapping WHEEL = new KeyMapping("key.jukepad.wheel", InputConstants.KEY_B, CATEGORY);
    private static final KeyMapping LIVE = new KeyMapping("key.jukepad.live", InputConstants.UNKNOWN.getValue(), CATEGORY);
    private static final KeyMapping STOP = new KeyMapping("key.jukepad.stop", InputConstants.UNKNOWN.getValue(), CATEGORY);
    private static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId();

    private static Core core;

    /** The voice chat may ask for it before this mod is initialized. */
    public static synchronized Core core() {
        if (core == null) {
            Path config = FabricLoader.getInstance().getConfigDir().resolve(ID);
            core = new Core(FabricLoader.getInstance().getGameDir(), config);
        }
        return core;
    }

    public static List<KeyMapping> keys() {
        return List.of(MENU, WHEEL, LIVE, STOP);
    }

    @Override
    public void onInitializeClient() {
        keys().forEach(KeyMappingHelper::registerKeyMapping);
        ClientTickEvents.END_CLIENT_TICK.register(JukePad::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            core().stopAll();
            core().saveNow();
        });
        Hud.add(Identifier.fromNamespaceAndPath(ID, "now"), graphics -> {
            Minecraft client = Minecraft.getInstance();
            if (!client.gui.hud.isHidden() && !(client.gui.screen() instanceof PanelScreen)) {
                GameDevice.draw(graphics, (paint, width, height) -> HudView.draw(core(), paint, width, height));
            }
        });
    }

    public static void updateLanguage() {
        Texts.language(core().settings().language, Minecraft.getInstance().getLanguageManager().getSelected());
    }

    private static void tick(Minecraft client) {
        updateLanguage();
        core().tick();
        for (Core.Notice notice; (notice = core().nextNotice()) != null; ) {
            SystemToast.addOrUpdate(client.gui.toastManager(), TOAST, Component.literal(Texts.full(notice.key())),
                    notice.detail().isEmpty() ? null : Component.literal(notice.detail()));
        }
        while (MENU.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new PanelScreen(null));
            }
        }
        while (WHEEL.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new WheelScreen(WHEEL));
            }
        }
        while (LIVE.consumeClick()) {
            core().toggleLive();
        }
        while (STOP.consumeClick()) {
            core().stopAll();
        }
    }
}
