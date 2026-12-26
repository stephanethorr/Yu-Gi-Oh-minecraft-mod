package com.ygocraft.cards.numh;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Number Hunters, lot H. */
final class NumhScriptsH {
    private NumhScriptsH() {}

    static void register(CardScriptRegistry r) {
        heroic(r);
        xyz(r);
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean challenger(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Heroic Challenger"); }

    private static List<CardInstance> recruits(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>(me.hand());
        out.addAll(me.graveyard());
        out.removeIf(c -> !challenger(c) || Filters.hasName(c, "Heroic Challenger - Ambush Soldier") || !ctx.canBeSpecialSummoned(c));
        return out;
    }

    private static List<CardInstance> toShrink(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && challenger(c) && ctx.level(c) > 1).toList();
    }

    private static void heroic(CardScriptRegistry r) {
        // Ambush Soldier — Standby : Sacrifiez-le, jusqu'à 2 « Heroic Challenger » de la main / du Cimetière ; alors :
        // bannissez-le du Cimetière, vos « Heroic Challenger » deviennent Niveau 1.
        r.register(SimpleScript.of(92609670L,
                EffectDefinition.builder("ambush", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.timing() == null
                                && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                        .condition(ctx -> !recruits(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = recruits(ctx);
                            int room = ctx.freeMonsterZoneCodes().size();
                            if (found.isEmpty() || room == 0) return;
                            List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", found, 1, Math.min(2, Math.min(room, found.size())));
                            List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                        }).build(),
                EffectDefinition.builder("shrink", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && ctx.source().zone() == ZoneType.GRAVEYARD
                                && summonedBy(ctx, s.uid()) == ctx.source())
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanish() && !toShrink(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> toShrink(ctx).forEach(c -> ctx.setCardCounter(c, DuelEngine.LEVEL_FIXED_KEY, 1))).build()));

        // Clasp Sword — Invoqué par l'effet d'un monstre « Heroic Challenger » : cherche un « Heroic Challenger ».
        r.register(SimpleScript.of(28194325L, EffectDefinition.builder("clasp", EffectType.TRIGGER).optional().canMissTiming()
                .hardOncePerTurn()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid) return false;
                    CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
                    return by != null && challenger(by);
                })
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(NumhScriptsH::challenger))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(NumhScriptsH::challenger).toList();
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.returnToHand(c);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static CardInstance summonedBy(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c == null ? null : ctx.specialSummonedByEffectOf(c);
    }

    private static boolean hasMaterial(EffectContext ctx, String name) {
        return ctx.source().overlayUnits().stream().anyMatch(u -> Filters.hasName(u, name));
    }

    private static void xyz(CardScriptRegistry r) {
        // CXyz Battleship Cherry Blossom — End Phase adverse : défausse ; avec « Battlecruiser Dianthus » : 300 par carte.
        r.register(SimpleScript.of(76419637L,
                EffectDefinition.builder("tribute_hand", EffectType.TRIGGER).oncePerTurn().makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null
                                && ctx.state().turnPlayer() == ctx.opponent() && up(ctx.source()) && moreCards(ctx))
                        .resolve(ctx -> {
                            var hand = ctx.state().player(ctx.opponent()).hand();   // « if » vérifié à l'activation seulement
                            if (hand.isEmpty()) return;
                            ctx.discard(ctx.select(ctx.opponent(), "ygocraft.select.discard", List.copyOf(hand), 1, 1).getFirst());
                        }).build(),
                EffectDefinition.builder("salvo", EffectType.IGNITION).hardOncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .condition(ctx -> up(ctx.source()) && hasMaterial(ctx, "Battlecruiser Dianthus"))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(),
                                300 * (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).count())).build()));

        // CXyz Simon the Great Moral Leader — ignore les autres effets de monstres ; avec « Norito » : change la position et annule.
        CardFilter turnable = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                && !(c.data.monster() != null && c.data.monster().isLink());
        r.register(SimpleScript.of(41147577L,
                EffectDefinition.builder("untouchable", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.UNAFFECTED_BY_OTHER_MONSTER_EFFECTS, (ctx, c) -> c == ctx.source()).build(),
                EffectDefinition.builder("sermon", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && hasMaterial(ctx, "Norito the Moral Leader"))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, turnable))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            BattlePosition before = t.position();
                            ctx.changePosition(t, before == BattlePosition.FACE_UP_ATTACK ? BattlePosition.FACE_UP_DEFENSE
                                    : BattlePosition.FACE_UP_ATTACK);
                            if (t.position() == before || !t.isFaceUp()) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }).build()));

        // Coach King Giantrainer — détachez 1 : piochez, montrez ; monstre = 800. Trois fois par tour, pas de Battle Phase.
        r.register(SimpleScript.of(30741334L, EffectDefinition.builder("coach_drill", EffectType.IGNITION).drawsCards()
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1
                        && !ctx.state().player(ctx.controller()).deck().isEmpty()
                        && ctx.activationsThisTurn().stream().filter(a -> a.turn() == ctx.state().turnNumber()
                        && a.player() == ctx.controller() && !a.card() && a.data().id() == ctx.source().data.id()).count() < 3)
                .cost(Cost.detachAnd(1, ctx -> true, EffectContext::noBattlePhaseThisTurn))
                .resolve(ctx -> {
                    var deck = ctx.state().player(ctx.controller()).deck();
                    if (deck.isEmpty()) return;
                    ctx.draw(ctx.controller(), 1);
                    var hand = ctx.state().player(ctx.controller()).hand();
                    if (hand.isEmpty()) return;
                    CardInstance drawn = hand.getLast();
                    ctx.reveal(drawn);
                    if (!drawn.data.isMonster()) return;
                    ctx.then();
                    ctx.inflictDamage(ctx.opponent(), 800);
                }).build()));

        // Mechquipped Angineer — détachez 1 : votre monstre en Attaque passe en Défense, indestructible ce tour.
        r.register(SimpleScript.of(15914410L, EffectDefinition.builder("brace", EffectType.QUICK).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.position().isAttack() && c.controller() == ctx.controller()
                        && !(c.data.monster() != null && c.data.monster().isLink())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                    if (t.position() != BattlePosition.FACE_UP_DEFENSE) return;
                    int uid = t.uid, life = t.incarnation();
                    CardFilter it = (c2, c) -> c.uid == uid && c.incarnation() == life && c.isFaceUp();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, it);
                }).build()));
    }

    private static boolean moreCards(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).hand().size() > ctx.state().player(ctx.controller()).hand().size();
    }
}
