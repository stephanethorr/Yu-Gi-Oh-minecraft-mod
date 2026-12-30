package com.ygocraft.mod.client.tutorial;

import com.ygocraft.core.tutorial.Tutorial.Lesson;
import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.duel.ClientDuelState;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Consigne du duel guidé, posée sur la main adverse (dos de cartes) : un simple texte, rien n'est bloqué. */
public final class TutorialOverlay {
    private TutorialOverlay() {}

    private static String duelId;
    private static int step;

    public static void draw(GuiGraphicsExtractor g, Font font, ClientDuelState duel, Rect area, int screenHeight) {
        List<String> tags = duel.seatTags();
        Lesson lesson = tags.size() > 1 ? Lesson.byTag(tags.get(1)) : null;
        if (lesson == null || duel.view() == null || duel.closed() != null) return;
        if (!duel.duelId().equals(duelId)) { duelId = duel.duelId(); step = 0; }
        step = lesson.step(duel.view(), step);
        boolean done = step >= lesson.steps().size();
        Component text = done ? Component.translatable("ygocraft.tutorial.done") : Component.literal((step + 1) + "/"
                + lesson.steps().size() + " · ").append(Component.translatable(lesson.steps().get(step).key()));
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(text, area.w() - 12));
        int main = lines.size();
        if (screenHeight >= 300) lines.addAll(font.split(Component.translatable("ygocraft.tutorial.quit"), area.w() - 12));
        g.nextStratum();
        Theme.panel(g, new Rect(area.x(), 2, area.w(), lines.size() * 10 + 10), true);
        for (int i = 0; i < lines.size(); i++)
            g.centeredText(font, lines.get(i), area.x() + area.w() / 2, 8 + i * 10, i < main ? Theme.TEXT : Theme.DIM);
    }
}
