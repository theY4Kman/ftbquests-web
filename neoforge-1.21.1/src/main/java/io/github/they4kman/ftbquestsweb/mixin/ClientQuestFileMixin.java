package io.github.they4kman.ftbquestsweb.mixin;

import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import dev.ftb.mods.ftbquests.quest.BaseQuestFile;
import io.github.they4kman.ftbquestsweb.live.ChangeTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientQuestFile.class, remap = false)
public abstract class ClientQuestFileMixin {
    @Inject(method = "syncFromServer", at = @At("TAIL"))
    private static void ftbquestsweb$syncFromServer(BaseQuestFile newInstance, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markReset(); // new quest file: icon ids start over
    }
}
