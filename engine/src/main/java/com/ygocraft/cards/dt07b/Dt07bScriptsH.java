package com.ygocraft.cards.dt07b;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.NoMaterials;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duel Terminal 7b, lot H. */
final class Dt07bScriptsH {
    private Dt07bScriptsH() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { r.register(new SimpleScript(id, List.of(effects))); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f).build(); }

    private static EffectDefinition own(RestrictionKind kind) { return rule(kind.name().toLowerCase(java.util.Locale.ROOT), kind, Filters.self()); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean freeMonsterZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean specialSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial();
    }

    private static boolean sentFromFieldToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    private static final String SPARROW = "D.D. Esper Star Sparrow", PUMA = "Beast-Warrior Puma", GAIRUDA = "Phoenix Beast Gairuda",
            HAMMER = "Ironhammer the Giant";
    private static final List<String> QUARTET = List.of(SPARROW, PUMA, GAIRUDA, HAMMER);

    private static boolean controls(EffectContext ctx, String name) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, name));
    }

    private static CardFilter offering(String name) {
        return (ctx, c) -> (c.zone() == ZoneType.HAND || monsterUp(c)) && Filters.hasName(c, name);
    }

    private static boolean quartetInGrave(EffectContext ctx) {
        return QUARTET.stream().allMatch(n -> me(ctx).graveyard().stream().anyMatch(c -> Filters.hasName(c, n) && ctx.canBeSpecialSummoned(c)));
    }

    private static List<CardInstance> sparrows(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).deck().stream(), me(ctx).graveyard().stream())
                .filter(c -> Filters.hasName(c, SPARROW)).toList();
    }

    /** « 1 face-up … Monster from anywhere on the field », par type de carte d'Extra Deck (ou Rituel). */
    private static CardFilter framed(MonsterFrame frame) {
        return (ctx, c) -> monsterUp(c) && c.data.isMonster() && c.data.monster().frame() == frame;
    }

    static void register(CardScriptRegistry r) {
        // D.D. Esper Star Sparrow
        add(r, 80208158L,
                own(RestrictionKind.UNIQUE_ON_FIELD),
                rule("decoy_target", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT,
                        (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()),
                rule("decoy_attack", RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                        (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()),
                on("grave_intercept", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && e instanceof DuelEvent.AttackDeclared a
                                && a.targetUid() == Action.DeclareAttack.DIRECT && ctx.state().turnPlayer() == ctx.opponent())
                        .condition(ctx -> freeMonsterZone(ctx) && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.GRAVEYARD || !ctx.specialSummon(self, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                            ctx.banishWhenItLeaves(ctx.state().card(self.uid));
                        }).build());

        // Beast-Warrior Puma
        add(r, 16796157L, on("fetch", IGNITION)
                .condition(ctx -> monsterUp(ctx.source()) && !sparrows(ctx).isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    List<CardInstance> found = sparrows(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.selectRevealed("ygocraft.select.search_deck_or_graveyard", found, 1, 1).getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    ctx.returnToHand(c);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build());

        // Ironhammer the Giant
        add(r, 79185500L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> controls(ctx, SPARROW) && controls(ctx, PUMA) && controls(ctx, GAIRUDA)).build(),
                own(RestrictionKind.CANNOT_CHANGE_POSITION),
                on("open_way", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c == t && c.incarnation() == life);
                        }).build());

        // D.D. Jet Iron
        add(r, 15574615L,
                on("procedure", CONTINUOUS).cannotNormalSummon().procedure(SummonProcedure.sendingEach(
                        offering(SPARROW), offering(PUMA), offering(GAIRUDA), offering(HAMMER))).build(),
                on("assemble", IGNITION).specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && quartetInGrave(ctx)
                                && ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() >= 3)
                        .cost(Cost.tributeSelf())
                        .target(Targeting.exactly(4, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && QUARTET.stream().anyMatch(n -> Filters.hasName(c, n)) && ctx.canBeSpecialSummoned(c))
                                .withSetRule((ctx, s) -> s.size() == 4 && QUARTET.stream().allMatch(n -> s.stream().anyMatch(c -> Filters.hasName(c, n)))))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && ctx.canBeSpecialSummoned(c)).toList();
                            if (ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() < back.size()) return;
                            List<BattlePosition> positions = back.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < back.size(); i++) ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i));
                        }).build());

        // Sophia, Goddess of Rebirth
        add(r, 4335427L,
                on("procedure", CONTINUOUS).cannotNormalSummon().procedure(SummonProcedure.banishingEach(
                        framed(MonsterFrame.RITUAL), framed(MonsterFrame.FUSION), framed(MonsterFrame.SYNCHRO), framed(MonsterFrame.XYZ))).build(),
                own(RestrictionKind.PROCEDURE_BANISHES_EITHER_FIELD),
                own(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY),
                own(RestrictionKind.SUMMON_CANNOT_BE_NEGATED),
                on("rebirth", TRIGGER)
                        .restriction(RestrictionKind.NO_RESPONSE_TO_THIS_EFFECT, (ctx, c) -> false)
                        .when(Dt07bScriptsH::specialSummoned)
                        .resolve(ctx -> {
                            List<CardInstance> all = new ArrayList<>();
                            for (PlayerState p : List.of(me(ctx), foe(ctx))) {          // Magies / Pièges avant leurs monstres
                                all.addAll(p.spellTraps());
                                all.addAll(ctx.state().allCards().stream()
                                        .filter(c -> c.zone() == ZoneType.FIELD_ZONE && c.controller() == (p == me(ctx) ? ctx.controller() : ctx.opponent())).toList());
                            }
                            for (PlayerState p : List.of(me(ctx), foe(ctx))) {
                                all.addAll(p.monsters());
                                all.addAll(p.hand());
                                all.addAll(p.graveyard());
                            }
                            all.remove(ctx.source());
                            all.stream().distinct().toList().forEach(ctx::banish);
                        }).build());
    }
}
