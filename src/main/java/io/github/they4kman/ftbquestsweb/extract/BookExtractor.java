package io.github.they4kman.ftbquestsweb.extract;

import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import dev.ftb.mods.ftbquests.client.FTBQuestsClientConfig;
import dev.ftb.mods.ftbquests.client.gui.quests.ViewQuestPanel;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.ChapterGroup;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import dev.ftb.mods.ftbquests.quest.ProgressionMode;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestLink;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.reward.RewardAutoClaim;
import dev.ftb.mods.ftbquests.quest.task.Task;
import dev.ftb.mods.ftbquests.quest.theme.property.ThemeProperties;
import io.github.they4kman.ftbquestsweb.icon.IconRegistry;
import io.github.they4kman.ftbquestsweb.model.BookView;
import io.github.they4kman.ftbquestsweb.model.ChapterState;
import io.github.they4kman.ftbquestsweb.model.ChapterView;
import io.github.they4kman.ftbquestsweb.model.DescLine;
import io.github.they4kman.ftbquestsweb.model.Extraction;
import io.github.they4kman.ftbquestsweb.model.GroupView;
import io.github.they4kman.ftbquestsweb.model.ImageView;
import io.github.they4kman.ftbquestsweb.model.LinkView;
import io.github.they4kman.ftbquestsweb.model.ProgressView;
import io.github.they4kman.ftbquestsweb.model.QuestDetails;
import io.github.they4kman.ftbquestsweb.model.QuestState;
import io.github.they4kman.ftbquestsweb.model.QuestView;
import io.github.they4kman.ftbquestsweb.model.RewardView;
import io.github.they4kman.ftbquestsweb.model.TaskState;
import io.github.they4kman.ftbquestsweb.model.TaskView;
import io.github.they4kman.ftbquestsweb.model.ThemeView;
import io.github.they4kman.ftbquestsweb.text.TextRuns;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Reads the client-side FTB Quests book into the immutable JSON model. Client thread only. */
public final class BookExtractor {
  private final IconRegistry icons;

  public BookExtractor(IconRegistry icons) {
    this.icons = icons;
  }

  public Extraction extract() {
    if (!ClientQuestFile.exists()) {
      return new Extraction(BookView.empty(), Set.of());
    }
    ClientQuestFile file = ClientQuestFile.INSTANCE;
    TeamData team = file.selfTeamData;
    Player player = Minecraft.getInstance().player;
    if (team == null || player == null) {
      return new Extraction(BookView.empty(), Set.of());
    }
    boolean canEdit = file.canEdit();
    UUID playerId = player.getUUID();

    Set<String> revealKey = new LinkedHashSet<>();
    Map<String, QuestState> questStates = new LinkedHashMap<>();
    Map<String, TaskState> taskStates = new LinkedHashMap<>();
    Map<String, Boolean> rewardClaims = new LinkedHashMap<>();
    Map<String, ChapterState> chapterStates = new LinkedHashMap<>();

    List<GroupView> groups = new ArrayList<>();
    for (ChapterGroup group : file.getChapterGroups()) {
      if (!canEdit && !group.isVisible(team)) {
        continue;
      }
      List<ChapterView> chapters = new ArrayList<>();
      for (Chapter chapter : group.getVisibleChapters(team)) {
        chapters.add(chapter(file, team, player, playerId, canEdit, chapter, revealKey, questStates,
            taskStates, rewardClaims, chapterStates));
      }
      if (chapters.isEmpty()) {
        continue;
      }
      String groupId = QuestObjectBase.getCodeString(group);
      revealKey.add(groupId);
      groups.add(new GroupView(groupId, TextRuns.of(group.getTitle()), icons.ref(group.getIcon()), chapters));
    }
    revealKey.add("e:" + canEdit);

    ThemeView theme = new ThemeView(
        Map.of("text", ThemeProperties.TEXT_COLOR.get().toString(),
            "background", ThemeProperties.WIDGET_BACKGROUND.get().toString()),
        Map.of("lock", icons.ref(ThemeProperties.LOCK_ICON.get()),
            "background", icons.ref(ThemeProperties.BACKGROUND.get()),
            "pagebreak", icons.ref(ViewQuestPanel.PAGEBREAK_ICON)));
    ProgressView progress = new ProgressView(questStates, taskStates, rewardClaims, chapterStates);
    return new Extraction(new BookView(true, theme, groups, progress), revealKey);
  }

  private ChapterView chapter(ClientQuestFile file, TeamData team, Player player, UUID playerId, boolean canEdit,
      Chapter chapter, Set<String> revealKey, Map<String, QuestState> questStates,
      Map<String, TaskState> taskStates, Map<String, Boolean> rewardClaims,
      Map<String, ChapterState> chapterStates) {
    String chapterId = QuestObjectBase.getCodeString(chapter);
    revealKey.add(chapterId);
    chapterStates.put(chapterId, new ChapterState(team.getRelativeProgress(chapter), team.isCompleted(chapter),
        team.hasUnclaimedRewards(playerId, chapter)));

    List<Quest> shown = new ArrayList<>();
    Set<Quest> shownSet = new LinkedHashSet<>();
    for (Quest quest : chapter.getQuests()) {
      if (canEdit || quest.isVisible(team)) {
        shown.add(quest);
        shownSet.add(quest);
      }
    }

    List<QuestView> quests = new ArrayList<>();
    for (Quest quest : shown) {
      quests.add(quest(file, team, player, playerId, canEdit, quest, shownSet, revealKey, questStates,
          taskStates, rewardClaims));
    }

    List<LinkView> links = new ArrayList<>();
    for (QuestLink link : chapter.getQuestLinks()) {
      Quest target = link.getQuest().orElse(null);
      if (target == null || !(canEdit || target.isVisible(team)) || !link.isVisible(team)) {
        continue;
      }
      String linkId = QuestObjectBase.getCodeString(link);
      revealKey.add(linkId);
      links.add(new LinkView(linkId, QuestObjectBase.getCodeString(target), link.getX(), link.getY(),
          link.getWidth(), link.getHeight(), link.getShape()));
      questState(file, team, playerId, player, canEdit, target, questStates);
    }

    List<ImageView> images = new ArrayList<>();
    chapter.getImages().stream()
        .filter(image -> canEdit || image.shouldShowImage(team))
        .sorted(Comparator.comparingInt(ChapterImage::getOrder))
        .forEach(image -> images.add(new ImageView(icons.ref(image.getImage()), image.getX(), image.getY(),
            image.getWidth(), image.getHeight(), image.getRotation(), image.getAlpha(), image.getOrder(),
            image.isAlignToCorner())));

    Map<String, String> lineColors = new LinkedHashMap<>();
    lineColors.put("completed", ThemeProperties.DEPENDENCY_LINE_COMPLETED_COLOR.get(chapter).toString());
    lineColors.put("uncompleted", ThemeProperties.DEPENDENCY_LINE_UNCOMPLETED_COLOR.get(chapter).toString());
    lineColors.put("requires", ThemeProperties.DEPENDENCY_LINE_REQUIRES_COLOR.get(chapter).toString());
    lineColors.put("requiredFor", ThemeProperties.DEPENDENCY_LINE_REQUIRED_FOR_COLOR.get(chapter).toString());

    return new ChapterView(chapterId, TextRuns.of(chapter.getTitle()), icons.ref(chapter.getIcon()),
        chapter.getDefaultQuestShape(), quests, links, images, lineColors);
  }

  private QuestView quest(ClientQuestFile file, TeamData team, Player player, UUID playerId, boolean canEdit,
      Quest quest, Set<Quest> shownInChapter, Set<String> revealKey, Map<String, QuestState> questStates,
      Map<String, TaskState> taskStates, Map<String, Boolean> rewardClaims) {
    String id = QuestObjectBase.getCodeString(quest);
    revealKey.add(id);

    QuestDetails details = null;
    if (canEdit || !quest.hideDetailsUntilStartable() || team.canStartTasks(quest)) {
      details = details(team, playerId, canEdit, quest, revealKey, taskStates, rewardClaims);
    }
    if (details != null) {
      revealKey.add("d:" + id);
      if (!details.pages().isEmpty() && details.pages().stream().anyMatch(page -> !page.isEmpty())) {
        revealKey.add("t:" + id);
      }
    }

    List<String> dependencies = new ArrayList<>();
    quest.streamDependencies().forEach(dep -> {
      if (dep.isValid() && dep instanceof Quest depQuest && shownInChapter.contains(depQuest)) {
        dependencies.add(QuestObjectBase.getCodeString(depQuest));
      }
    });

    questState(file, team, playerId, player, canEdit, quest, questStates);

    return new QuestView(id, quest.getX(), quest.getY(), quest.getWidth(), quest.getHeight(), quest.getShape(),
        icons.ref(quest.getIcon()), quest.getIconScale(), TextRuns.of(quest.getTitle()),
        TextRuns.of(quest.getSubtitle()), dependencies, quest.shouldHideDependencyLines(), quest.isOptional(),
        quest.canBeRepeated(), quest.getMinRequiredDependencies(), details);
  }

  private QuestDetails details(TeamData team, UUID playerId, boolean canEdit, Quest quest, Set<String> revealKey,
      Map<String, TaskState> taskStates, Map<String, Boolean> rewardClaims) {
    List<List<DescLine>> pages;
    if (quest.getHideTextUntilComplete().get(false) && !team.isCompleted(quest)) {
      pages = List.of();
    } else {
      pages = TextRuns.description(quest.getDescription(), icons::ref);
    }

    List<TaskView> tasks = new ArrayList<>();
    boolean sequential = quest.getRequireSequentialTasks();
    for (Task task : quest.getTasks()) {
      String taskId = QuestObjectBase.getCodeString(task);
      revealKey.add("k:" + taskId);
      tasks.add(new TaskView(taskId, TextRuns.of(task.getTitle()), icons.ref(task.getIcon()),
          task.hideProgressNumbers()));
      long progress = team.getProgress(task);
      taskStates.put(taskId, new TaskState(progress,
          task.formatProgress(team, progress) + "/" + task.formatMaxProgress(), team.isCompleted(task)));
      if (DetailVisibility.stopsAfterTask(canEdit, sequential, team.isCompleted(task))) {
        break;
      }
    }

    List<RewardView> rewards = new ArrayList<>();
    for (Reward reward : quest.getRewards()) {
      if (!DetailVisibility.rewardVisible(canEdit, team.isRewardBlocked(reward),
          reward.getAutoClaimType() == RewardAutoClaim.INVISIBLE)) {
        continue;
      }
      String rewardId = QuestObjectBase.getCodeString(reward);
      revealKey.add("r:" + rewardId);
      rewards.add(new RewardView(rewardId, TextRuns.of(reward.getTitle()), icons.ref(reward.getIcon())));
      rewardClaims.put(rewardId, team.isRewardClaimed(playerId, reward));
    }
    return new QuestDetails(pages, tasks, rewards);
  }

  private void questState(ClientQuestFile file, TeamData team, UUID playerId, Player player, boolean canEdit,
      Quest q, Map<String, QuestState> out) {
    String id = QuestObjectBase.getCodeString(q);
    if (out.containsKey(id)) {
      return;
    }
    boolean completed = team.isCompleted(q);
    boolean started = completed || team.isStarted(q);
    boolean depsComplete = team.areDependenciesComplete(q);
    // QuestButton (2001.4.13) derives canStart from these, not TeamData.canStartTasks.
    boolean canStart = completed || started || depsComplete;
    boolean pinned = team.isQuestPinned(player, q.id);
    StatusResult result = QuestStatus.of(new StatusInput(canStart, completed, started, depsComplete,
        team.hasUnclaimedRewards(playerId, q), pinned,
        q.getProgressionMode() == ProgressionMode.FLEXIBLE && q.allTasksCompleted(team)));

    Color4I outline = switch (result.status()) {
      case "locked" -> ThemeProperties.QUEST_LOCKED_COLOR.get(q);
      case "completed" -> ThemeProperties.QUEST_COMPLETED_COLOR.get(q);
      case "started" -> ThemeProperties.QUEST_STARTED_COLOR.get(q);
      default -> ThemeProperties.QUEST_NOT_STARTED_COLOR.get(q);
    };

    Icon badge = switch (result.badge()) {
      case ALERT -> ThemeProperties.ALERT_ICON.get(q);
      case PIN -> ThemeProperties.PIN_ICON_ON.get();
      case CHECK -> ThemeProperties.CHECK_ICON.get(q);
      case FLEX_CHECK -> new ThemeProperties.CheckIcon(Color4I.rgb(0x606060), Color4I.rgb(0x808080));
      case NONE -> Color4I.empty();
    };

    boolean lockIcon = result.dimmed() && file.showLockIcons() && FTBQuestsClientConfig.SHOW_LOCK_ICON.get()
        && !q.shouldHideLockIcon();
    out.put(id, new QuestState(result.status(), outline.toString(), icons.ref(badge), result.dimmed(), lockIcon,
        team.getRelativeProgress(q), canEdit && !q.isVisible(team)));
  }
}
