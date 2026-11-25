package io.github.they4kman.ftbquestsweb.mixin;

import dev.ftb.mods.ftbquests.quest.DependencyRequirement;
import dev.ftb.mods.ftbquests.quest.Quest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** FTB Quests 2001.4.13 has no public getter for a quest's dependency requirement. */
@Mixin(value = Quest.class, remap = false)
public interface QuestAccessor {
    @Accessor("dependencyRequirement")
    DependencyRequirement ftbquestsweb$getDependencyRequirement();
}
