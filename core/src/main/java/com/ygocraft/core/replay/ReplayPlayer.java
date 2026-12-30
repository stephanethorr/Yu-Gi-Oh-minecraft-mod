package com.ygocraft.core.replay;

import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.DuelView;

import java.util.ArrayList;
import java.util.List;

/** Rejoue un {@link Replay} d'une traite (à appeler hors du thread serveur) : les images successives vues par le joueur. */
public final class ReplayPlayer {
    private ReplayPlayer() {}

    public record Frame(DuelView view, List<DuelEvent> events) {}

    /** {@code diverged} : le mod a changé depuis l'enregistrement ; les images s'arrêtent avant la divergence. */
    public record Result(List<Frame> frames, boolean diverged) {}

    private static DuelView seen(DuelView camp0, DuelView camp1, int viewer) {
        return viewer == 0 ? ReplayViews.reveal(camp0, camp1) : ReplayViews.reveal(camp1, camp0);
    }

    public static Result play(Replay r, CardRepository cards, CardScriptRegistry scripts) {
        List<Frame> frames = new ArrayList<>();
        try {
            DuelEngine engine = new DuelEngine(cards, scripts, new DuelConfig(r.startingLp(), r.startingHand(), false), r.seed());
            var d = r.decks();
            var events = d.size() == 4 ? engine.startTag(d.subList(0, 2), d.subList(2, 4), r.firstPlayer())
                    : engine.start(d.get(0), d.get(1), r.firstPlayer());
            frames.add(new Frame(seen(engine.viewFor(0), engine.viewFor(1), r.viewer()), List.copyOf(events)));
            for (Replay.Step step : r.steps()) {
                SubmitResult result = engine.submit(step.player(), step.action());
                DuelView view0 = engine.viewFor(0), view1 = engine.viewFor(1);
                if (Replay.check(view0, view1) != step.check()) return new Result(frames, true);
                DuelView view = seen(view0, view1, r.viewer());
                if (!result.events().isEmpty() || !view.equals(frames.getLast().view()))
                    frames.add(new Frame(view, List.copyOf(result.events())));
            }
            return new Result(frames, false);
        } catch (RuntimeException e) {                       // carte disparue, script modifié…
            return new Result(frames, true);
        }
    }
}
