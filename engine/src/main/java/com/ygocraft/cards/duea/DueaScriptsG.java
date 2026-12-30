package com.ygocraft.cards.duea;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.FLIP;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.CostChoice;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Duelist Alliance, lot G (avec ses cartes de Deck de Démarrage 2014 et Astral Pack 5). */
final class DueaScriptsG {
    private DueaScriptsG() {}

    static void register(CardScriptRegistry r) {
        empowered(r);
        performapals(r);
        melodious(r);
        others(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean melodiousMonster(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, "Melodious");
    }

    private static boolean fromFieldToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    private static boolean normalSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static void specialSummonOne(EffectContext ctx, List<CardInstance> list, BattlePosition position) {
        if (list.isEmpty() || !room(ctx)) return;
        CardInstance pick = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
        ctx.specialSummon(pick, ctx.controller(), position == null ? ctx.choosePosition(pick) : position);
    }

    // ------------------------------------------------------------------ Guerriers Éveillés

    private static List<CardInstance> spellcasters(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.SPELLCASTER
                && c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> normalInHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isNormalMonster()
                && ctx.level(c) <= 4 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void empowered(CardScriptRegistry r) {
        // Ventdra, the Empowered Warrior — attaque directe ; du Terrain au Cimetière : 1 Monstre Normal en main.
        add(r, 93298460L, rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source()),
                on("recall", TRIGGER).optional().allowedInDamageStep().when(DueaScriptsG::fromFieldToGraveyard)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isNormalMonster() && (ctx.race(c) == MonsterRace.DRAGON
                                || ctx.race(c) == MonsterRace.WARRIOR || ctx.race(c) == MonsterRace.SPELLCASTER)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Arnis — détruit au combat par un monstre attaquant de l'adversaire, envoyé à votre Cimetière.
        add(r, 29687169L, on("recruit", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle()
                        && ctx.state().turnPlayer() != ctx.controller() && ctx.source().owner == ctx.controller())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && !spellcasters(ctx).isEmpty())
                .resolve(ctx -> {
                    specialSummonOne(ctx, spellcasters(ctx), BattlePosition.FACE_UP_ATTACK);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Terratiger — Invoqué Normalement : 1 Monstre Normal de Niveau 4 ou moins de la main, en Défense.
        add(r, 56681873L, on("call", TRIGGER).optional().canMissTiming().specialSummons().when(DueaScriptsG::normalSummonedSelf)
                .condition(ctx -> room(ctx) && !normalInHand(ctx).isEmpty())
                .resolve(ctx -> specialSummonOne(ctx, normalInHand(ctx), BattlePosition.FACE_UP_DEFENSE)));

        // Hydrotortoise — FLIP : détruisez 1 Magie/Piège adverse ciblée.
        add(r, 82176812L, on("flip", FLIP).destroysTargets().threatensTraps(com.ygocraft.cards.lob.LobScripts::targetsTrapOf)
                .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                        && c.controller() != ctx.controller()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));
    }

    // ------------------------------------------------------------------ Potartistes

    private static void weaken(EffectContext ctx) {
        foe(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList().forEach(c -> ctx.modifyStats(c, -600, -600));
    }

    private static void performapals(CardScriptRegistry r) {
        // Performapal Skeeter Skimmer — visé en Position d'Attaque : passe en Défense et annule l'attaque.
        add(r, 42562690L, on("skim", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid
                        && up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (!up(self) || self.position() != BattlePosition.FACE_UP_ATTACK) return;
                    ctx.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                    if (self.position() == BattlePosition.FACE_UP_DEFENSE) ctx.negateAttack();
                }));

        // Performapal Whip Snake — échange l'ATK et la DEF actuelles d'un monstre jusqu'à la fin du tour.
        add(r, 79967395L, on("whip", QUICK).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2))
                .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int atk = ctx.effectiveAtk(t), def = ctx.effectiveDef(t);
                    ctx.setFinalAtkThisTurn(t, def);
                    ctx.setFinalDefThisTurn(t, atk);
                }));

        // Performapal Sword Fish
        add(r, 15452043L,
                on("stab", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.FLIP && s.type() != SummonType.SET)
                        .resolve(DueaScriptsG::weaken),
                on("school", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() != ctx.source().uid && s.player() == ctx.controller()
                                && s.type() != SummonType.FLIP && s.type() != SummonType.SET && s.type() != SummonType.NORMAL
                                && s.type() != SummonType.TRIBUTE && up(ctx.source()))
                        .resolve(DueaScriptsG::weaken));

        // Performapal Hip Hippo — après son Invocation Normale : 1 Invocation par Sacrifice en plus (Niveau 7+), 1 fois par tour.
        add(r, 41440148L, on("gallop", CONTINUOUS).onEvent((ctx, e) -> {
            if (!normalSummonedSelf(ctx, e)) return;
            String key = "hippo:" + ctx.state().turnNumber() + ":" + ctx.controller();
            if (ctx.usedOncePerDuel(key)) return;
            ctx.markUsedOncePerDuel(key);
            ctx.allowExtraTributeSummon();
        }));
    }

    // ------------------------------------------------------------------ Musiciennes

    private static List<CardInstance> lightFairies(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY
                && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void melodious(CardScriptRegistry r) {
        // Aria the Melodious Diva — tant que cette carte Invoquée Spécialement est là.
        CardFilter protectedByAria = (ctx, c) -> up(ctx.source()) && ctx.wasSpecialSummoned(ctx.source()) && melodiousMonster(ctx, c);
        add(r, 40502912L, rule("no_target", RestrictionKind.CANNOT_BE_TARGETED, protectedByAria),
                rule("no_battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, protectedByAria));

        // Sonata the Melodious Diva
        add(r, 76990617L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Melodious"))),
                on("choir", CONTINUOUS).aura(new StatAura((ctx, c) -> up(c) && c.controller() == ctx.controller()
                        && ctx.race(c) == MonsterRace.FAIRY && ctx.wasSpecialSummoned(ctx.source()), 500, 500)));

        // Mozarta the Melodious Maestra — puis seuls des monstres LUMIÈRE peuvent être Invoqués Spécialement ce tour.
        add(r, 3395226L, on("conduct", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && room(ctx) && !lightFairies(ctx).isEmpty())
                .cost(Cost.of(ctx -> !ctx.specialSummonedOtherAttributeThisTurn(ctx.controller(), Attribute.LIGHT),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                                (c2, c) -> c.controller() == c2.controller() && !c2.hasAttribute(c, Attribute.LIGHT))))
                .resolve(ctx -> specialSummonOne(ctx, lightFairies(ctx), null)));
    }

    // ------------------------------------------------------------------ Raiza, Magies, Artéfact, Lumière, Insecte, Piège, Fusion

    private static boolean onField(CardInstance c) { return c.zone().isOnField(); }

    private static boolean tributedWind(EffectContext ctx) {
        return ctx.tributesOf(ctx.source()).stream().anyMatch(ctx::wasWindWhenItLeftTheField);
    }

    /** Cible supplémentaire de Raiza (Sacrifice VENT) : choisie avant les autres, 0 ou 1 carte du Terrain. */
    private static final class RaizaExtra implements Cost {
        private static List<CardInstance> options(EffectContext ctx) {
            if (!tributedWind(ctx)) return List.of();
            List<CardInstance> field = ctx.state().allCards().stream().filter(c -> onField(c) && ctx.canBeTargeted(c)).toList();
            return field.size() < 2 ? List.of() : field;        // il faut encore une carte du Terrain pour la première cible
        }

        @Override public boolean canPay(EffectContext ctx) { return true; }
        @Override public void pay(EffectContext ctx) { ctx.setCostValue(-1); }
        @Override public CostChoice choice(EffectContext ctx) {
            List<CardInstance> options = options(ctx);
            return options.isEmpty() ? null : new CostChoice("ygocraft.select.raiza_extra", options, 0, 1);
        }
        @Override public void pay(EffectContext ctx, List<CardInstance> chosen) {
            ctx.setCostValue(chosen.isEmpty() ? -1 : chosen.getFirst().uid);
        }
    }

    private static boolean graveCardExists(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.GRAVEYARD && ctx.canBeTargeted(c));
    }

    private static void raiza(EffectContext ctx) {
        List<CardInstance> targets = new ArrayList<>(ctx.targets());
        CardInstance extra = ctx.costValue() >= 0 && !targets.isEmpty() ? targets.removeLast() : null;
        List<CardInstance> top = targets.stream().filter(ctx::isStillValidTarget).toList();
        boolean extraValid = extra != null && ctx.isStillValidTarget(extra);
        if (top.size() == 2 && top.get(0).owner == top.get(1).owner) {
            // « in any order » : la carte choisie ici sera au-dessus
            CardInstance first = ctx.select("ygocraft.select.raiza_top", top, 1, 1).getFirst();
            CardInstance second = top.get(0) == first ? top.get(1) : top.get(0);
            top = List.of(second, first);
        }
        top.forEach(ctx::sendToDeckTop);
        if (extraValid && onField(extra)) {
            ctx.then();
            ctx.returnToHand(extra);
        }
    }

    private static List<CardInstance> highInsects(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().level() >= 5
                && ctx.race(c) == MonsterRace.INSECT).toList();
    }

    private static List<CardInstance> otherInsects(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.INSECT
                && !Filters.hasName(c, "Resonance Insect")).toList();
    }

    private static EffectDefinition.Builder lanceaBan(String key) {
        return on(key, QUICK)
                .condition(ctx -> ctx.state().turnPlayer() != ctx.controller()
                        && !ctx.usedOncePerDuel("lancea:" + ctx.state().turnNumber()))
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.NO_BANISHING, (c2, c) -> true));
    }

    private static Cost lanceaTribute(ZoneType from) {
        return Cost.tributing(Cost.of(ctx -> ctx.source().zone() == from && (from == ZoneType.HAND || ctx.source().isFaceUp())
                        && ctx.canBeTributed(ctx.source()),
                ctx -> {
                    ctx.markUsedOncePerDuel("lancea:" + ctx.state().turnNumber());
                    ctx.tribute(ctx.source());
                }));
    }

    private static void others(CardScriptRegistry r) {
        // Raiza the Mega Monarch — 1 seul Sacrifice s'il a été Invoqué par Sacrifice.
        add(r, 69327790L,
                rule("one_tribute", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.wasTributeSummoned(c)),
                rule("one_tribute_set", RestrictionKind.MAY_SET_WITH_ONE_TRIBUTE_TOO, (ctx, c) -> false),
                on("storm", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                        .cost(new RaizaExtra())
                        .target(new Targeting(1, 2, (ctx, c) -> (onField(c) || c.zone() == ZoneType.GRAVEYARD) && c.uid != ctx.costValue())
                                .withSetRule((ctx, s) -> s.stream().filter(DueaScriptsG::onField).count() == 1
                                        && s.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count() == (graveCardExists(ctx) ? 1 : 0))
                                .chosenAfterCost().alsoTargetingCostCard())
                        .resolve(DueaScriptsG::raiza));

        // The Monarchs Stormforth
        add(r, 79844764L, on("activate", CARD_ACTIVATION).hardOncePerTurn()
                .cost(Cost.of(ctx -> !ctx.specialSummonedFromExtraDeckThisTurn(ctx.controller()),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                                (c2, c) -> c.zone() == ZoneType.EXTRA_DECK && c.owner == c2.controller())))
                .resolve(EffectContext::allowOpponentTributeThisTurn));

        // Artifact Lancea — posée comme Magie ; détruite au tour adverse : Invoquée ; Sacrifiez-la : plus de bannissement.
        add(r, 34267821L,
                rule("as_spell", RestrictionKind.MAY_BE_SET_AS_SPELL, (ctx, c) -> c == ctx.source()),
                on("return", TRIGGER).allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() != ctx.controller()
                                && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.SPELL_TRAP_ZONE
                                && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(s))
                                ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                        }),
                lanceaBan("seal").cost(lanceaTribute(ZoneType.MONSTER_ZONE)),
                lanceaBan("seal_hand").fromHand().cost(lanceaTribute(ZoneType.HAND)));

        // Felis, Lightsworn Archer
        add(r, 73176465L,
                on("felis_rule", CONTINUOUS).cannotNormalSummon(),
                rule("free", RestrictionKind.FREELY_SPECIAL_SUMMONABLE, Filters.self()),
                on("wake", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.DECK
                                && m.to() == ZoneType.GRAVEYARD && ctx.sentFromDeckByMonsterEffect(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                on("arrow", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && me(ctx).deck().size() >= 3)
                        .cost(Cost.tributeSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() != ctx.controller()))
                        .resolve(ctx -> {
                            if (!ctx.isStillValidTarget(ctx.target(0)) || !ctx.destroy(ctx.target(0))) return;
                            ctx.then();
                            ctx.sendTopOfDeckToGraveyard(ctx.controller(), 3);
                        }));

        // Resonance Insect
        add(r, 96938986L,
                on("call", TRIGGER).optional().allowedInDamageStep().when(DueaScriptsG::fromFieldToGraveyard)
                        .condition(ctx -> !highInsects(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> list = highInsects(ctx);
                            if (list.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.add_to_hand", list, 1, 1).getFirst();
                            ctx.returnToHand(pick);
                            ctx.reveal(pick);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("echo", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.BANISHED
                                && ctx.source().isFaceUp())
                        .condition(ctx -> !otherInsects(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> list = otherInsects(ctx);
                            if (list.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", list, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // That Six — Piège Continu : le résultat d'un dé peut être changé.
        add(r, 39454112L, on("activate", CARD_ACTIVATION), rule("six", RestrictionKind.DIE_RESULT_MAY_BE_CHANGED, (ctx, c) -> false));

        // Panzer Dragon — détruite et envoyée au Cimetière : détruisez 1 carte du Terrain.
        add(r, 72959823L, on("shell", TRIGGER).optional().allowedInDamageStep().destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, (ctx, c) -> onField(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));
    }
}
