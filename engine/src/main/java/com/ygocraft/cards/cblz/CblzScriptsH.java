package com.ygocraft.cards.cblz;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.summon.SummonType;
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

/** Cosmo Blazer (et Message in a Bottle, ZTIN), lot H. */
final class CblzScriptsH {
    private CblzScriptsH() {}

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

    private static boolean blackwing(CardInstance c) { return Filters.isArchetype(c, "Blackwing"); }

    private static List<CardInstance> sleepers(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER) && ctx.level(c) == 8
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static long myZones(EffectContext ctx) {
        return ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
    }

    private static int detachableUnits(EffectContext ctx) { return me(ctx).monsters().stream().mapToInt(ctx::overlayCount).sum(); }

    private static boolean sleepingFish(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && ctx.race(c) == MonsterRace.FISH
                && ctx.level(c) == 4 && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
    }

    private static boolean negatable(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && c.controller() == ctx.opponent() && ctx.isEffectMonster(c) && !ctx.effectsNegated(c);
    }

    private static void breakthrough(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (!ctx.isStillValidTarget(t) || !negatable(ctx, t)) return;
        int life = t.incarnation();
        ctx.setCardCounter(t, "eot:breakthrough", 1);                  // effacé si retourné face verso
        ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                (c2, c) -> c == t && c.incarnation() == life && c2.cardCounter(c, "eot:breakthrough") == 1);
    }

    /** Message in a Bottle : 3 Niveaux différents. */
    private static boolean bottled(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && ctx.level(c) > 0
                && ctx.canBeSpecialSummoned(c);
    }

    private static void messageInABottle(EffectContext ctx) {
        List<CardInstance> found = ctx.targets().stream().filter(ctx::isStillValidTarget).filter(ctx::canBeSpecialSummoned).toList();
        if (found.size() != 3 || myZones(ctx) < 3) return;
        List<BattlePosition> positions = found.stream().map(ctx::choosePosition).toList();
        for (int i = 0; i < 3; i++) {
            CardInstance c = found.get(i);
            if (!ctx.specialSummon(c, ctx.controller(), positions.get(i))) continue;
            ctx.negateEffects(c);
            ctx.setFinalAtk(c, 0);
        }
        int me = ctx.controller();
        boolean[] xyz = {false};
        ctx.watchEvents(ctx.state().turnNumber(), (c, e) -> {
            if (e instanceof DuelEvent.Summoned s && s.player() == me && s.type() == SummonType.XYZ) xyz[0] = true;
            return xyz[0];
        });
        ctx.atEndPhase(end -> {
            if (!xyz[0]) end.setLifePoints(me, Math.max(0, end.state().player(me).lifePoints() - 4000));
        });
    }

    static void register(CardScriptRegistry r) {
        monsters(r);
        spellsAndTraps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Pyrorex the Elemental Lord
        add(r, 35842855L,
                on("procedure", CONTINUOUS).procedure(new SummonProcedure(new NoMaterials(ctx -> me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE)).count() == 5), false, 0, null, false, false)).build(),
                own(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY),
                own(RestrictionKind.SKIPS_NEXT_BATTLE_PHASE_WHEN_IT_LEAVES),
                on("burn", TRIGGER).optional().canMissTiming().hardOncePerTurn().threatensMonsters().inflictsDamage(DamageThreat.BOTH)
                        .when(CblzScriptsH::specialSummoned)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int half = Math.max(0, ctx.originalAtk(t)) / 2;
                            if (!ctx.destroy(t) || half == 0) return;
                            ctx.inflictDamage(ctx.controller(), half);
                            ctx.inflictDamage(ctx.opponent(), half);
                        }).build());

        // Red Duston — matériels : MaterialRules (texte)
        add(r, 61019812L,
                own(RestrictionKind.CANNOT_BE_TRIBUTED),
                own(RestrictionKind.UNIQUE_FACE_UP),
                on("sting", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controllerWhenItLeftTheField(ctx.source()), 500)).build());

        // Blackwing - Gladius the Midnight Sun
        add(r, 28190303L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> {
                    var up = me(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
                    return up.size() == 1 && blackwing(up.getFirst()) && !Filters.hasName(up.getFirst(), "Blackwing - Gladius the Midnight Sun");
                }).build(),
                own(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE));

        // Blackwing - Damascus the Polar Night
        add(r, 58131925L, on("night", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                        && (ctx.state().battleStep() != BattleStep.DAMAGE || ctx.damageNotYetCalculated()))
                .cost(Cost.of(ctx -> true, ctx -> ctx.discard(ctx.source())))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && blackwing(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, 500, 0, EffectContext.Until.END_OF_TURN);
                }).build());

        // Xyz Remora
        add(r, 43138260L,
                on("procedure", CONTINUOUS).procedure(SummonProcedure.banishing(2, CardFilter.ANY)).build(),
                own(RestrictionKind.PROCEDURE_DETACHES),
                on("school", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> specialSummoned(ctx, e) && ctx.summonedByOwnProcedure(ctx.source()))
                        .condition(ctx -> myZones(ctx) >= 2)
                        .target(Targeting.exactly(2, CblzScriptsH::sleepingFish))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c)
                                    && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
                            if (myZones(ctx) < back.size()) return;
                            for (CardInstance c : back) {
                                if (!ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) continue;
                                CardInstance x = ctx.state().card(c.uid);
                                int life = x.incarnation();
                                ctx.negateEffects(x);
                                ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK, (c2, o) -> o.uid == x.uid && o.incarnation() == life, Integer.MAX_VALUE);
                                ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_CHANGE_POSITION, (c2, o) -> o.uid == x.uid && o.incarnation() == life, Integer.MAX_VALUE);
                                ctx.restrictXyzMaterialTo(x, Attribute.WATER);
                            }
                        }).build());

        // Ignition Beast Volcannon
        add(r, 10365322L, on("ignite", TRIGGER).optional().canMissTiming().threatensMonsters().inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (!ctx.isStillValidTarget(t) || t.controller() != ctx.opponent() || self.zone() != ZoneType.MONSTER_ZONE) return;
                    ctx.destroyAll(List.of(self, t));
                    if (t.zone() != ZoneType.GRAVEYARD || self.zone() != ZoneType.GRAVEYARD) return;
                    ctx.then();
                    ctx.inflictDamage(ctx.opponent(), Math.max(0, ctx.originalAtk(t)));
                }).build());

        // Inari Fire — revient à votre prochaine Standby Phase
        add(r, 62953041L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.SPELLCASTER)).build(),
                own(RestrictionKind.UNIQUE_FACE_UP),
                on("marked", CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    CardInstance self = ctx.source();
                    if (e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == self.uid && self.zone() == ZoneType.GRAVEYARD
                            && ctx.wasFaceUpWhenItLeftTheField(self)) {
                        boolean comingThisTurn = ctx.state().turnPlayer() == self.owner && ctx.state().phase() == Phase.DRAW;
                        ctx.setCardCounter(self, "inari", ctx.state().turnNumber()
                                + (comingThisTurn ? 0 : ctx.state().turnPlayer() == self.owner ? 2 : 1));
                    }
                })).build(),
                on("revive", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.source().owner
                                && ctx.cardCounter(ctx.source(), "inari") == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && freeMonsterZone(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, self.owner, ctx.choosePosition(self));
                        }).build());

        // Pyrotech Mech - Shiryu
        add(r, 61231400L,
                rule("one", RestrictionKind.MAY_TRIBUTE_ONE, (ctx, c) -> false),
                rule("summon_only", RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET, (ctx, c) -> false),
                own(RestrictionKind.PIERCING),
                on("overheat", TRIGGER).inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && monsterUp(ctx.source())
                                && ctx.wasTributeSummoned(ctx.source()) && ctx.tributesForSummon(ctx.source()) == 1)
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.inflictDamage(ctx.controller(), 1000); }).build());

        // Star Drawing — le Xyz Invoqué avec elle pioche 1 (et elle peut compter Niveau 5 : moteur)
        add(r, 24610207L,
                own(RestrictionKind.MAY_BE_LEVEL_5_FOR_XYZ),
                on("draw", TRIGGER).drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.XYZ
                                && ctx.source().zone() == ZoneType.OVERLAY && ctx.state().card(s.uid()) != null
                                && ctx.state().card(s.uid()).overlayUnits().contains(ctx.source())
                                && !ctx.effectsNegated(ctx.state().card(s.uid())))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build());

        // Leotaur
        add(r, 98225108L, on("hunt", CONTINUOUS).scalingAura(Filters.self(), ctx -> {
            CardInstance self = ctx.source();
            CardInstance other = ctx.attacker() == self ? ctx.attackTarget() : ctx.attackTarget() == self ? ctx.attacker() : null;
            return ctx.state().battleStep() == BattleStep.DAMAGE && other != null && !other.isNormalMonster() ? 500 : 0;
        }, ctx -> 0).build());
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Xyz Dimension Splash — ne s'active jamais : seulement quand elle est bannie alors qu'elle est Posée
        add(r, 71541986L, on("splash", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.BANISHED && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                .condition(ctx -> myZones(ctx) >= 2 && sleepers(ctx).size() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> found = sleepers(ctx);
                    if (found.size() < 2 || myZones(ctx) < 2) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", found, 2, 2);
                    List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < 2; i++) {
                        CardInstance c = chosen.get(i);
                        if (!ctx.specialSummon(c, ctx.controller(), positions.get(i))) continue;
                        CardInstance x = ctx.state().card(c.uid);
                        int life = x.incarnation();
                        ctx.negateEffects(x);
                        ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK, (c2, o) -> o.uid == x.uid && o.incarnation() == life, Integer.MAX_VALUE);
                        ctx.forbidTribute(x, false);
                    }
                    ctx.shuffleDeck(ctx.controller());
                }).build());

        // Breakthrough Skill
        add(r, 78474168L,
                on("activate", CARD_ACTIVATION).target(Targeting.exactly(1, CblzScriptsH::negatable)).resolve(CblzScriptsH::breakthrough).build(),
                on("grave_negate", QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.controller()
                                && !ctx.sentToGraveyardThisTurn(ctx.source()) && ctx.canBanishFromGraveyard())
                        .cost(Cost.of(EffectContext::canBanishFromGraveyard, ctx -> ctx.banish(ctx.source())))
                        .target(Targeting.exactly(1, CblzScriptsH::negatable))
                        .resolve(CblzScriptsH::breakthrough).build());

        // Message in a Bottle
        add(r, 97433739L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !ctx.nonXyzSpecialSummonedThisTurn(ctx.controller()) && myZones(ctx) >= 3)
                .cost(Cost.of(ctx -> !ctx.nonXyzSpecialSummonedThisTurn(ctx.controller()),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_SPECIAL_SUMMONS_ONLY_XYZ, (c2, c) -> false)))
                .target(Targeting.exactly(3, CblzScriptsH::bottled).withSetRule((ctx, s) -> s.size() == 3
                        && s.stream().map(ctx::level).distinct().count() == 3))
                .resolve(CblzScriptsH::messageInABottle).build());
    }
}
