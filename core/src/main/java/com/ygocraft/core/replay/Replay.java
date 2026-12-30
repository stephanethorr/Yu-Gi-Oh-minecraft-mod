package com.ygocraft.core.replay;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.DuelView;

import java.util.List;
import java.util.Objects;

/**
 * Un duel enregistré : graine + decks + actions (le moteur est déterministe). Reste sur le SERVEUR : il contient le deck
 * adverse ; le joueur n'en reçoit que la vue de son camp ({@code viewer}), comme en direct.
 *
 * @param decks 2 decks (camp 0, camp 1) ou 4 en 2v2 (les deux du camp 0 puis les deux du camp 1)
 * @param memberNames 2v2 : les 4 noms ; vide en 1v1
 */
public record Replay(String modVersion, long savedAt, int viewer, long seed, int startingLp, int startingHand, int firstPlayer,
                     List<String> names, List<String> memberNames, List<DuelDeck> decks, List<Step> steps, int winner, int turns) {
    public Replay {
        names = List.copyOf(names);
        memberNames = List.copyOf(memberNames);
        decks = List.copyOf(decks);
        steps = List.copyOf(steps);
    }

    /** Une action soumise au moteur (acceptée ou non) et l'empreinte des deux vues après elle (détection de divergence). */
    public record Step(int player, Action action, int check) {}

    public static int check(DuelView camp0, DuelView camp1) {
        return Objects.hash(camp0.toString(), camp1.toString());
    }
}
