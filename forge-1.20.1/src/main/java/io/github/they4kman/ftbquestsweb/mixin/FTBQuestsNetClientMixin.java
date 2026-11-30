package io.github.they4kman.ftbquestsweb.mixin;

import dev.ftb.mods.ftbquests.client.FTBQuestsNetClient;
import dev.ftb.mods.ftbquests.net.TeamDataUpdate;
import dev.ftb.mods.ftbquests.quest.QuestObjectType;
import dev.ftb.mods.ftbquests.quest.TeamData;
import io.github.they4kman.ftbquestsweb.live.ChangeTracker;
import java.util.Date;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the quest book dirty after FTB Quests applies a server packet on the client. */
@Mixin(value = FTBQuestsNetClient.class, remap = false)
public abstract class FTBQuestsNetClientMixin {

    @Inject(method = "updateTaskProgress", at = @At("TAIL"))
    private static void ftbquestsweb$updateTaskProgress(UUID teamId, long task, long progress, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markProgress();
    }

    @Inject(method = "objectStarted", at = @At("TAIL"))
    private static void ftbquestsweb$objectStarted(UUID teamId, long id, @Nullable Date time, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markProgress();
    }

    @Inject(method = "objectCompleted", at = @At("TAIL"))
    private static void ftbquestsweb$objectCompleted(UUID teamId, long id, @Nullable Date time, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markProgress();
    }

    @Inject(method = "claimReward", at = @At("TAIL"))
    private static void ftbquestsweb$claimReward(UUID teamId, UUID player, long rewardId, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markProgress();
    }

    @Inject(method = "resetReward", at = @At("TAIL"))
    private static void ftbquestsweb$resetReward(UUID teamId, UUID player, long rewardId, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markProgress();
    }

    @Inject(method = "syncTeamData", at = @At("TAIL"))
    private static void ftbquestsweb$syncTeamData(boolean self, TeamData data, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markProgress();
    }

    @Inject(method = "syncLock", at = @At("TAIL"))
    private static void ftbquestsweb$syncLock(UUID id, boolean lock, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markProgress();
    }

    @Inject(method = "syncRewardBlocking", at = @At("TAIL"))
    private static void ftbquestsweb$syncRewardBlocking(UUID teamId, boolean rewardsBlocked, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markProgress();
    }

    @Inject(method = "togglePinned", at = @At("TAIL"))
    private static void ftbquestsweb$togglePinned(long id, boolean pinned, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markProgress();
    }

    @Inject(method = "editObject", at = @At("TAIL"))
    private static void ftbquestsweb$editObject(long id, CompoundTag nbt, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }

    @Inject(method = "createObject", at = @At("TAIL"))
    private static void ftbquestsweb$createObject(long id, long parent, QuestObjectType type, CompoundTag nbt, @Nullable CompoundTag extra, UUID creator, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }

    @Inject(method = "deleteObject", at = @At("TAIL"))
    private static void ftbquestsweb$deleteObject(long id, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }

    @Inject(method = "moveQuest", at = @At("TAIL"))
    private static void ftbquestsweb$moveQuest(long id, long chapter, double x, double y, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }

    @Inject(method = "moveChapter", at = @At("TAIL"))
    private static void ftbquestsweb$moveChapter(long id, boolean movingUp, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }

    @Inject(method = "changeChapterGroup", at = @At("TAIL"))
    private static void ftbquestsweb$changeChapterGroup(long id, long newGroupId, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }

    @Inject(method = "moveChapterGroup", at = @At("TAIL"))
    private static void ftbquestsweb$moveChapterGroup(long id, boolean movingUp, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }

    @Inject(method = "syncEditingMode", at = @At("TAIL"))
    private static void ftbquestsweb$syncEditingMode(UUID teamId, boolean editingMode, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }

    @Inject(method = "setEditorPermission", at = @At("TAIL"))
    private static void ftbquestsweb$setEditorPermission(boolean hasPermission, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }

    @Inject(method = "teamDataChanged", at = @At("TAIL"))
    private static void ftbquestsweb$teamDataChanged(TeamDataUpdate oldDataUpdate, TeamDataUpdate newDataUpdate, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }

    @Inject(method = "updateTeamData", at = @At("TAIL"))
    private static void ftbquestsweb$updateTeamData(UUID teamId, String name, CallbackInfo ci) {
        ChangeTracker.INSTANCE.markStructure();
    }
}
