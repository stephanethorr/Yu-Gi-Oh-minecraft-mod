package com.ygocraft.cards.shsp;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/** Shadow Specters, lot D. */
final class ShspScriptsD {
    private ShspScriptsD() {}

    static void register(CardScriptRegistry r) {
        boxers(r);
        knights(r);
        others(r);
    }

    private static void boxers(CardScriptRegistry r) {
        // Battlin' Boxer Rib Gardna
        add(r, 24184846L, rib("grave_dodge#hand").fromHand(), rib("grave_dodge#grave"));

        // Battlin' Boxer Rabbit Puncher : Position de Défense, recto ou verso
        add(r, 61679541L, on("punch", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                        && ctx.attacker() == ctx.source() && ctx.attackTarget() != null && !ctx.attackTarget().position().isAttack())
                .resolve(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    if (t != null && t.zone() == ZoneType.MONSTER_ZONE && !t.position().isAttack()) ctx.destroy(t);
                }));

        // Battlin' Boxer Cheat Commissioner
        add(r, 76589815L,
                on("rage", EffectType.CONTINUOUS).restriction(RestrictionKind.MUST_ATTACK,
                        (ctx, c) -> c.controller() != ctx.controller() && up(c)),
                on("shielded", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                        (ctx, c) -> c == ctx.source() && me(ctx).monsters().stream().anyMatch(o -> o != c && up(o) && boxer(o))),
                on("cheat", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && up(ctx.source())
                                && Stream.of(a.attackerUid(), a.targetUid()).map(u -> ctx.state().card(u)).anyMatch(c -> c != null
                                        && c != ctx.source() && up(c) && c.controller() == ctx.controller() && boxer(c)))
                        .condition(ctx -> !foe(ctx).hand().isEmpty())
                        .cost(Cost.detach(2))
                        .resolve(ctx -> {
                            List<CardInstance> hand = List.copyOf(foe(ctx).hand());
                            if (hand.isEmpty()) return;
                            ctx.selectRevealed("ygocraft.select.look_hand", hand, 0, 1);           // toute la main (max 0 = rien montré)
                            List<CardInstance> spells = hand.stream().filter(c -> c.data.isSpell()
                                    && (c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD || me(ctx).freeSpellTrapZone() >= 0)).toList();
                            if (!spells.isEmpty())
                                ctx.setFromHandOnto(ctx.selectRevealed("ygocraft.select.set_opponent_spell", spells, 1, 1).getFirst(),
                                        ctx.controller());
                        }));

        // Battlin' Boxing Spirits : la carte du dessus est un coût, la cible vient après
        add(r, 36916401L, on("activate", EffectType.CARD_ACTIVATION).specialSummons().hardOncePerTurn()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !me(ctx).deck().isEmpty())
                .cost(Cost.milling(1, Cost.of(ctx -> !me(ctx).deck().isEmpty(), ctx -> ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && boxer(c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }));
    }

    private static EffectDefinition.Builder rib(String key) {
        return on(key, EffectType.QUICK)
                .condition(ctx -> (ctx.source().zone() == ZoneType.HAND || ctx.source().zone() == ZoneType.GRAVEYARD) && ctx.canBanish())
                .cost(Cost.of(ctx -> ctx.canBanish(), ctx -> ctx.banish(ctx.source())))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && boxer(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.banishUntilNextStandby(t, ctx.controller());
                });
    }

    private static void knights(CardScriptRegistry r) {
        // Lady of the Lake
        add(r, 10736540L,
                on("warrior_only", EffectType.CONTINUOUS).restriction(RestrictionKind.SYNCHRO_MATERIAL_ONLY_FOR,
                        (ctx, c) -> c.data.isMonster() && c.data.monster().race() == MonsterRace.WARRIOR),
                on("used", EffectType.CONTINUOUS).restriction(RestrictionKind.BANISHED_AS_SYNCHRO_MATERIAL, Filters.self()),
                on("summon_knight", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isNormalMonster() && knight(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }),
                on("grave_lake", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && knight(c) && ctx.level(c) == 5))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), self = ctx.source();
                            if (!ctx.isStillValidTarget(t) || !up(t) || ctx.levelAtMost(t, 1)) return;
                            boolean rise = self.zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(self);
                            BattlePosition pos = rise ? ctx.choosePosition(self) : null;      // la question avant de modifier
                            ctx.lowerLevelOnField(t, 1);
                            if (rise) ctx.specialSummon(self, ctx.controller(), pos);
                        }));

        // Noble Knight Borz : Monstre Normal tant qu'il n'a pas de « Noble Arms » (le moteur ignore alors ces effets)
        add(r, 47120245L,
                on("dark", EffectType.CONTINUOUS).restriction(RestrictionKind.BECOMES_DARK, Filters.self()),
                on("level", EffectType.CONTINUOUS).restriction(RestrictionKind.LEVEL_PLUS_ONE, Filters.self()),
                on("forge", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && armsInDeck(ctx).size() >= 3)
                        .resolve(ctx -> {
                            List<CardInstance> found = armsInDeck(ctx);
                            if (found.size() < 3) return;
                            List<CardInstance> three = ctx.select("ygocraft.select.borz_reveal", found, 3, 3);
                            three.forEach(ctx::reveal);
                            CardInstance got = three.get(ctx.randomIndex(three.size()));
                            ctx.returnToHand(got);
                            three.stream().filter(c -> c != got).forEach(ctx::sendToGraveyard);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Ignoble Knight of High Laundsallyn
        add(r, 83519853L,
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("arm", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0 && !equippable(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = equippable(ctx);
                            if (!up(ctx.source()) || found.isEmpty() || me(ctx).freeSpellTrapZone() < 0) return;
                            ctx.equipWithoutActivating(ctx.select("ygocraft.select.equip_from_deck", found, 1, 1).getFirst(), ctx.source());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("mark", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (up(ctx.source()) && !ctx.destroyedByBattleThisTurn(ctx.source()).isEmpty())
                        ctx.setCardCounter(ctx.source(), "high_laundsallyn", ctx.state().turnNumber());
                })),
                on("spoils", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && p.timing() == null && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "high_laundsallyn") == ctx.state().turnNumber())
                        .condition(ctx -> !spoils(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = spoils(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Sacred Noble Knight of King Artorigus
        add(r, 10613952L,
                on("art_arsenal", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.upTo(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && arms(c)
                                        && ctx.canEquipTo(c, ctx.source()))
                                .withSetRule((ctx, s) -> s.size() <= freeZones(ctx)
                                        && s.stream().map(c -> c.data.name()).distinct().count() == s.size()))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            if (up(ctx.source()) && back.size() <= freeZones(ctx))
                                back.forEach(c -> ctx.equipWithoutActivating(c, ctx.source()));
                        }),
                on("art_cleave", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("art_legacy", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && knight(c) && !c.data.monster().isXyz() && !c.data.monster().isLink()
                                && c.data.monster().level() >= 4 && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Noble Arms - Excaliburn
        CardFilter nobleKnight = (ctx, c) -> up(c) && knight(c);
        EffectDefinition equip = MrdScripts.equipActivation(nobleKnight, 0, 0);
        r.register(SimpleScript.of(46008667L,
                on("activate", EffectType.CARD_ACTIVATION).target(equip.targeting()).resolve(equip.resolution()).build(),
                LobScripts.equipOnlyTo((ctx, c) -> knight(c)),
                on("veil", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT,
                        (ctx, c) -> ctx.equippedMonster(ctx.source()) == c).build(),
                on("grave_ascend", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source())
                                && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && knight(c)
                                && c.data.monster().isXyz() && !ascensions(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            var found = ascensions(ctx, t);
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.rankUpSummon(x, t, ctx.choosePosition(x));
                        }).build()));
    }

    private static void others(CardScriptRegistry r) {
        // Soul Drain Dragon
        add(r, 55735315L,
                on("nomi", EffectType.CONTINUOUS).cannotNormalSummon(),
                on("by_effect", EffectType.CONTINUOUS).restriction(RestrictionKind.FREELY_SPECIAL_SUMMONABLE, Filters.self()),   // la règle suivante limite
                on("only_dragon_xyz", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_BY,
                        (ctx, by) -> by.data.isMonster() && by.data.monster().isXyz() && ctx.race(by) == MonsterRace.DRAGON
                                && by.controller() == ctx.controller()),
                on("no_direct", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK_DIRECTLY, Filters.self()),
                on("drain", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .condition(ctx -> up(ctx.source()) && me(ctx).lifePoints() < foe(ctx).lifePoints())
                        .resolve(ctx -> {
                            int gap = foe(ctx).lifePoints() - me(ctx).lifePoints();
                            if (!up(ctx.source()) || gap <= 0) return;
                            ctx.modifyStats(ctx.source(), gap, 0);
                            ctx.preventAllDamageTo(ctx.opponent(), ctx.state().turnNumber());
                        }));

        // Armored Kappa
        add(r, 50789693L,
                on("kappa_temper", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            boolean atk = ctx.chooseOption(ctx.controller(), "ygocraft.select.kappa_stat",
                                    List.of("ygocraft.option.excelion_atk", "ygocraft.option.kappa_def")) == 0;
                            ctx.modifyStats(ctx.source(), atk ? 1000 : 0, atk ? 0 : 1000);
                        }),
                on("kappa_guard", EffectType.QUICK)
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.BATTLE
                                && ctx.state().battleStep() == BattleStep.BATTLE && ctx.attacker() != null
                                && !ctx.usedOncePerDuel("kappa_shell")
                                && (ctx.attacker().controller() == ctx.controller()      // « an attack involving your monster »
                                        || ctx.attackTarget() != null && ctx.attackTarget().controller() == ctx.controller()))
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> {
                            ctx.markUsedOncePerDuel("kappa_shell");
                            ctx.discard(l.getFirst());
                        }))
                        .resolve(ctx -> {
                            int p = ctx.controller();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (c2, c) -> c.controller() == p);
                            ctx.preventBattleDamage(p);
                        }));

        // Marina, Princess of Sunflowers
        add(r, 78540593L, on("revenge", EffectType.TRIGGER).optional().allowedInDamageStep().destroysTargets()
                .destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> up(ctx.source()) && loneFallenPlant(ctx, e))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (up(ctx.source()) && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Meliae of the Trees : « 1 fois par tour, 1 de ces effets »
        add(r, 64245689L,
                meliae("meliae_send").condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("meliae") && !deckPlants(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = deckPlants(ctx);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                meliae("meliae_call").specialSummons()
                        .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("meliae") && me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Terrene Toothed Tsuchinoko : obligatoire, une fois par tour
        add(r, 77428945L, on("burrow", EffectType.TRIGGER).hardOncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.NORMAL
                        && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP)
                .resolve(ctx -> Stream.concat(me(ctx).monsters().stream(), foe(ctx).monsters().stream())
                        .filter(c -> c != ctx.source() && up(c) && !c.isToken() && ctx.wasSpecialSummoned(c)).toList()
                        .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE))));

        // Oh Tokenbaum! : la valeur du coût code le Niveau (×10) et le nombre de Jetons
        add(r, 97173708L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> tokenLevels(ctx).stream().anyMatch(level -> !revivable(ctx, level).isEmpty()))
                .cost(tokenTribute())
                .target(new Targeting(1, 5, (ctx, c) -> ctx.costValue() == 0          // avant le coût : tout Niveau payable
                        ? tokenLevels(ctx).stream().anyMatch(l -> revivable(ctx, l).contains(c))
                        : revivable(ctx, ctx.costValue() / 10).contains(c))
                        .withSetRule((ctx, s) -> ctx.costValue() == 0 || s.size() <= ctx.costValue() % 10 && s.size() <= freeMonsterZones(ctx))
                        .chosenAfterCost())
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (back.size() > freeMonsterZones(ctx)) return;
                    List<BattlePosition> positions = back.stream().map(ctx::choosePosition).toList();   // les questions avant d'Invoquer
                    for (int i = 0; i < back.size(); i++) {
                        CardInstance t = back.get(i);
                        if (!ctx.specialSummon(t, ctx.controller(), positions.get(i))) continue;
                        ctx.negateEffects(t);
                        ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber());
                    }
                }));

        // Armed Protector Dragon
        add(r, 29330706L,
                on("armory", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c.isFaceUp() && c.controller() == ctx.controller() && ctx.equippedMonster(c) != null),
                on("plated", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * equipped(ctx), ctx -> 0));
    }

    // ------------------------------------------------------------------ aides

    /** « Tribute 2 or more Tokens with the same Level » : de 2 à tous les Jetons, d'un seul Niveau. */
    private static Cost tokenTribute() {
        Cost pick = Cost.chooseUpTo("ygocraft.select.tribute_cost", ShspScriptsD::tributableTokens, 5, (ctx, chosen) -> {
            ctx.setCostValue(ctx.level(chosen.getFirst()) * 10 + chosen.size());
            chosen.forEach(ctx::tribute);
        });
        return new Cost() {
            public boolean canPay(EffectContext ctx) { return tokenLevels(ctx).stream().anyMatch(l -> !revivable(ctx, l).isEmpty()); }
            public void pay(EffectContext ctx) { pick.pay(ctx); }
            public boolean tributes() { return true; }
            public com.ygocraft.engine.effect.EffectParts.CostChoice choice(EffectContext ctx) { return pick.choice(ctx); }
            public boolean chosenAllowed(EffectContext ctx, List<CardInstance> chosen) {
                return chosen.size() >= 2 && chosen.stream().map(ctx::level).distinct().count() == 1
                        && !revivable(ctx, ctx.level(chosen.getFirst())).isEmpty();
            }
            public void pay(EffectContext ctx, List<CardInstance> chosen) { pick.pay(ctx, chosen); }
        };
    }

    private static EffectDefinition.Builder meliae(String key) {
        return on(key, EffectType.IGNITION).cost(Cost.detachAnd(1, ctx -> !ctx.usedThisTurn("meliae"),
                ctx -> ctx.markUsedThisTurn("meliae")));
    }

    private static boolean loneFallenPlant(EffectContext ctx, DuelEvent e) {
        List<DuelEvent.CardDestroyed> gone = ctx.recentEvents().stream().filter(DuelEvent.CardDestroyed.class::isInstance)
                .map(DuelEvent.CardDestroyed.class::cast).toList();
        if (gone.size() != 1 || !e.equals(gone.getFirst())) return false;
        CardInstance c = ctx.state().card(gone.getFirst().uid());
        return c != null && c != ctx.source() && c.data.isMonster() && c.zone() == ZoneType.GRAVEYARD
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.destroyedOnFieldThisTurn(c)
                && ctx.raceWhenItLeftTheField(c) == MonsterRace.PLANT;
    }

    private static List<CardInstance> armsInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, "Noble Arms")).toList();
    }

    private static List<CardInstance> equippable(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> arms(c) && ctx.canEquipTo(c, ctx.source())).toList();
    }

    private static List<CardInstance> spoils(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> knight(c) || Filters.isArchetype(c, "Noble Arms")).toList();
    }

    private static List<CardInstance> ascensions(EffectContext ctx, CardInstance base) {
        return me(ctx).extraDeck().stream().filter(x -> x.data.isMonster() && x.data.monster().isXyz() && knight(x)
                && !x.data.name().equals(base.data.name()) && ctx.rankUpSummonable(x, base)).toList();
    }

    private static List<CardInstance> deckPlants(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT).toList();
    }

    private static List<CardInstance> tributableTokens(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isToken() && ctx.canBeTributed(c)).toList();
    }

    /** Les Niveaux pour lesquels au moins 2 Jetons peuvent être Sacrifiés. */
    private static List<Integer> tokenLevels(EffectContext ctx) {
        List<Integer> all = tributableTokens(ctx).stream().map(ctx::level).toList();
        return all.stream().distinct().filter(l -> all.stream().filter(l::equals).count() >= 2).toList();
    }

    private static List<CardInstance> revivable(EffectContext ctx, int level) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && !c.data.monster().isXyz() && !c.data.monster().isLink()
                && c.data.monster().level() == level && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static int freeMonsterZones(EffectContext ctx) { return ctx.freeMonsterZoneCodes().size(); }

    private static int freeZones(EffectContext ctx) { return 5 - me(ctx).spellTraps().size(); }

    private static int equipped(EffectContext ctx) {
        return (int) Stream.of(me(ctx), foe(ctx))
                .flatMap(p -> p.spellTraps().stream())
                .filter(c -> c.isFaceUp() && ctx.equippedMonster(c) == ctx.source()).count();
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }
    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean boxer(CardInstance c) { return c.data.name().contains("Battlin' Boxer"); }
    private static boolean knight(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Noble Knight"); }
    private static boolean arms(CardInstance c) { return c.data.isSpell() && Filters.isArchetype(c, "Noble Arms"); }
}
