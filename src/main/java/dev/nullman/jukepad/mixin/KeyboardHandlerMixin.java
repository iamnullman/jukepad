package dev.nullman.jukepad.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nullman.jukepad.JukePad;
import dev.nullman.jukepad.input.Combos;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void jukepad$playSound(long window, int action, KeyEvent event, CallbackInfo info) {
        Combos.Action kind = action == InputConstants.PRESS ? Combos.Action.PRESS
                : action == InputConstants.RELEASE ? Combos.Action.RELEASE : Combos.Action.REPEAT;
        boolean typing = Minecraft.getInstance().gui.screen() != null;
        Combos.Result result = JukePad.core().combos().handle(kind, event.key(), typing, InputConstants::isKeyDown);
        result.sound().ifPresent(JukePad.core()::toggle);
        if (result.hide()) {
            info.cancel();
        }
    }
}
