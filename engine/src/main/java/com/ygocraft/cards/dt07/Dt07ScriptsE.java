package com.ygocraft.cards.dt07;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duel Terminal 7a, lot E : Gishki et Gusto. */
final class Dt07ScriptsE {
    private Dt07ScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Gishki Avance — 1 fois par tour : un « Gishki » du Deck sur le dessus.
        add(r, 16693254L, on("advance", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && me(ctx).deck().stream().anyMatch(Dt07ScriptsE::gishkiMonster))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(Dt07ScriptsE::gishkiMonster).toList();
                    if (found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.deck_top", found, 1, 1).getFirst();
                    ctx.shuffleDeck(ctx.controller());
                    ctx.reorderDeckTop(ctx.controller(), List.of(pick));
                }));

        // Gusto Griffin — envoyée de la main à votre Cimetière : un « Gusto » du Deck (1 fois par tour, par nom).
        add(r, 42082363L, on("fledge", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.HAND
                        && m.to() == ZoneType.GRAVEYARD && ctx.source().owner == ctx.controller())
                .condition(ctx -> room(ctx) && !gustos(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = gustos(ctx);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Evigishki Levianima — en attaquant : pioche et montre ; « Gishki » : regarde 1 carte au hasard de la main adverse.
        add(r, 71203602L, on("tide", TRIGGER).drawsCards().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                .resolve(ctx -> {
                    List<CardInstance> drawn = me(ctx).deck().isEmpty() ? List.of() : List.of(me(ctx).deck().getFirst());
                    ctx.draw(ctx.controller(), 1);
                    if (drawn.isEmpty()) return;
                    CardInstance c = ctx.state().card(drawn.getFirst().uid);
                    if (c == null || c.zone() != ZoneType.HAND) return;
                    ctx.reveal(c);
                    if (!gishkiMonster(c)) return;
                    ctx.andThen(next -> {
                        List<CardInstance> hand = next.state().player(next.opponent()).hand();
                        if (!hand.isEmpty()) next.selectRevealed("ygocraft.select.look_at", List.of(hand.get(next.randomIndex(hand.size()))), 0, 1);
                    });
                }));

        // Gishki Photomirror — Rituel « Gishki » payé en LP (Niveau x 500), sans Sacrifice.
        add(r, 9236985L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx) && !photoRituals(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = photoRituals(ctx);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance ritual = ctx.select("ygocraft.select.ritual_monster", found, 1, 1).getFirst();
                    var pos = ctx.choosePosition(ritual);
                    ctx.payLifePoints(ctx.level(ritual) * 500);
                    if (ctx.ritualSummonWithoutTributes(ritual)) ctx.summonedInPosition(ritual, pos);
                }));

        // Dust Storm of Gusto — ce tour, l'adversaire n'active rien quand vos « Gusto » déclarent une attaque.
        add(r, 8414337L, on("activate", CARD_ACTIVATION)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                        (x, c) -> c.controller() != x.controller() && gustoAttacking(x))));
    }

    private static boolean gustoAttacking(EffectContext x) {
        CardInstance a = x.attacker();
        return a != null && x.state().battleStep() == BattleStep.BATTLE && a.controller() == x.controller() && a.isFaceUp()
                && Filters.isArchetype(a, "Gusto");
    }

    private static List<CardInstance> photoRituals(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> gishkiMonster(c) && c.data.monster().frame() == MonsterFrame.RITUAL
                && ctx.ritualAllowed(c) && me(ctx).lifePoints() >= ctx.level(c) * 500).toList();
    }

    private static List<CardInstance> gustos(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Gusto") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean gishkiMonster(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Gishki"); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }
}
