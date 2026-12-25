package com.ygocraft.core.duel;

import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Historique lisible d'un duel, construit à partir de ce qu'un observateur reçoit (événements + sa vue) : une carte
 * qu'il ne voit pas reste « une carte » (id 0), une carte posée n'est jamais nommée. Pur et testable.
 */
public final class DuelLog {
    /** Une ligne : clé {@code ygocraft.log.<key>}, camp (%1), cartes (%2, %3 ; 0 = inconnue) et nombre (%4). */
    public record Entry(String key, int player, long card, long other, int amount) {}

    private static final int MAX = 200;
    private final List<Entry> entries = new ArrayList<>();
    private final Map<Integer, CardView> seen = new HashMap<>();     // cartes déjà vues, au cas où l'une quitte la vue

    public List<Entry> entries() { return List.copyOf(entries); }

    public void clear() { entries.clear(); seen.clear(); }

    /** À appeler à chaque instantané, avec la vue reçue en même temps que les événements. */
    public void add(List<DuelEvent> events, List<CardView> view) {
        for (CardView c : view) seen.put(c.uid(), c);                // une carte redevenue cachée remplace l'ancienne
        for (DuelEvent e : events) entry(e);
        if (entries.size() > MAX) entries.subList(0, entries.size() - MAX).clear();
    }

    private long card(int uid) {
        CardView c = seen.get(uid);
        return c == null || c.hidden() ? 0 : c.cardId();
    }

    private int owner(int uid) {
        CardView c = seen.get(uid);
        return c == null ? -1 : c.controller();
    }

    private void line(String key, int player, long card, long other, int amount) {
        entries.add(new Entry(key, player, card, other, amount));
    }

    private void entry(DuelEvent e) {
        switch (e) {
            case DuelEvent.TurnStarted t -> line("turn", t.player(), 0, 0, t.turn());
            case DuelEvent.CardDrawn d -> line("draw", d.player(), 0, 0, 0);
            case DuelEvent.Summoned s -> line(switch (s.type()) {
                case NORMAL, TRIBUTE -> "summon";
                case FLIP -> "flip_summon";
                case SET -> null;                                    // MonsterSet le dit déjà
                default -> "special_summon";
            }, s.player(), card(s.uid()), 0, 0);
            case DuelEvent.MonsterSet m -> line("set_monster", m.player(), 0, 0, 0);
            case DuelEvent.SpellTrapSet s -> line("set_card", s.player(), 0, 0, 0);
            case DuelEvent.ChainLinkAdded c -> line("activate", c.player(), card(c.uid()), 0, c.number());
            case DuelEvent.ActivationNegated n -> line("negated", owner(n.uid()), card(n.uid()), 0, 0);
            case DuelEvent.SummonNegated n -> line("summon_negated", owner(n.uid()), card(n.uid()), 0, 0);
            case DuelEvent.AttackDeclared a -> {
                if (a.targetUid() < 0) line("attack_direct", owner(a.attackerUid()), card(a.attackerUid()), 0, 0);
                else line("attack", owner(a.attackerUid()), card(a.attackerUid()), card(a.targetUid()), 0);
            }
            case DuelEvent.CardDestroyed d -> line("destroyed", owner(d.uid()), card(d.uid()), 0, 0);
            case DuelEvent.CardDiscarded d -> line("discard", d.player(), card(d.uid()), 0, 0);
            case DuelEvent.CardRevealed r -> line("to_hand", r.player(), r.cardId(), 0, 0);
            case DuelEvent.LifePointsChanged l -> line(l.newLp() < l.oldLp() ? "lp_lost" : "lp_gained", l.player(), 0, 0,
                    Math.abs(l.newLp() - l.oldLp()));
            case DuelEvent.PositionChanged p -> line(p.position().isFaceUp() ? "position" : "face_down", owner(p.uid()),
                    p.position().isFaceUp() ? card(p.uid()) : 0, 0, 0);
            case DuelEvent.ControlChanged c -> line("control", c.to(), card(c.uid()), 0, 0);
            case DuelEvent.CoinTossed c -> line(c.heads() ? "heads" : "tails", c.player(), 0, 0, 0);
            case DuelEvent.DiceRolled d -> line("dice", d.player(), 0, 0, d.value());
            case DuelEvent.TurnSkipped t -> line("turn_skipped", t.player(), 0, 0, 0);
            default -> {}
        }
        if (!entries.isEmpty() && entries.getLast().key() == null) entries.removeLast();
    }
}
