package com.ygocraft.mod.client.career;

import com.ygocraft.core.career.Career;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Carrière solo : une ligne par époque, un bouton par palier (le dernier est le boss). */
public final class CareerScreen extends Screen {
    private Message.CareerState state;
    private Rect frame;
    private final List<Button> cells = new ArrayList<>();

    public CareerScreen(Message.CareerState state) {
        super(Component.translatable("ygocraft.career.title"));
        this.state = state;
    }

    public void update(Message.CareerState next) {
        state = next;
        rebuildWidgets();
    }

    private int rowHeight() { return Math.min(38, (frame.h() - 76) / Career.ERAS.size()); }
    private int labelWidth() { return Math.max(62, frame.w() / 5); }

    @Override
    protected void init() {
        int w = Math.min(width - 8, 380), h = Math.min(height - 8, 236);
        frame = new Rect((width - w) / 2, (height - h) / 2, w, h);
        cells.clear();
        int row = rowHeight(), left = frame.x() + 8 + labelWidth(), y = frame.y() + 24;
        for (Career.Era era : Career.ERAS) {
            int cell = (frame.x() + frame.w() - 8 - left) / era.steps().size(), x = left;
            for (Career.Step s : era.steps()) {
                boolean done = s.index() < state.cleared();
                boolean open = s.index() == state.cleared() && s.index() < state.playable();
                String mark = done ? "✔ " : s.boss() ? "★ " : "";
                Button b = Theme.widget(font, Component.literal(mark + s.duelist().name()), () -> challenge(s.index()),
                        x + 1, y + 1, cell - 2, row - 3, done ? Theme.Style.ON : open ? Theme.Style.MAIN : Theme.Style.STD);
                b.active = open;
                cells.add(addRenderableWidget(b));
                x += cell;
            }
            y += row;
        }
        addRenderableWidget(Theme.widget(font, Component.translatable("gui.done"), this::onClose,
                frame.x() + frame.w() / 2 - 40, frame.y() + frame.h() - 20, 80, 15, Theme.Style.STD));
    }

    private void challenge(int step) {
        YgoClientNetworking.send(new Message.CareerChallenge(step));
        onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        Theme.wall(g, width, height);
        Theme.panel(g, frame, false);
        Theme.band(g, frame);
        g.centeredText(font, title, frame.x() + frame.w() / 2, frame.y() + 5, Theme.GOLD);
        int row = rowHeight(), y = frame.y() + 24;
        for (Career.Era era : Career.ERAS) {
            boolean here = era.steps().getFirst().index() <= state.cleared() && era.steps().getLast().index() >= state.cleared();
            Theme.fitted(g, font, Component.translatable(era.nameKey()),
                    new Rect(frame.x() + 8, y + 4, labelWidth() - 4, row - 6), here ? Theme.GOLD : Theme.TEXT);
            y += row;
        }
        // détail du palier survolé, sinon du prochain
        int shown = state.cleared();
        for (int i = 0; i < cells.size(); i++) if (cells.get(i).isMouseOver(mouseX, mouseY)) shown = i;
        Component info;
        Career.Step s = Career.step(shown);
        if (s == null) info = Component.translatable("ygocraft.career.complete");
        else if (s.index() >= state.playable()) info = Component.translatable("ygocraft.career.not_yet");
        else info = Component.translatable(s.index() < state.cleared() ? "ygocraft.career.done" : "ygocraft.career.info",
                    s.duelist().name(), Component.translatable(s.level().translationKey()), s.money(), s.boosters());
        Theme.fitted(g, font, info, new Rect(frame.x() + 8, y + 3, frame.w() - 16, frame.y() + frame.h() - 24 - y - 3), Theme.DIM);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
