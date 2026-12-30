package com.ygocraft.cards.sovr;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Stardust Overdrive (et SDWS, HA01), lot G. */
final class SovrScriptsG {
    private SovrScriptsG() {}

    private static final String SHOWN = "shown_counter", GATEWAY = "Gateway of the Six";

    static void register(CardScriptRegistry r) {
        monsters(r);
        spells(r);
        rituals(r);
    }

    private static EffectDefinition rule(String key, RestrictionKind kind, EffectParts.CardFilter affected) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, affected).build();
    }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean freeZone(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static List<CardInstance> mine(EffectContext ctx, ZoneType zone, java.util.function.Predicate<CardInstance> f) {
        var p = ctx.state().player(ctx.controller());
        List<CardInstance> list = switch (zone) {
            case HAND -> p.hand();
            case DECK -> p.deck();
            case GRAVEYARD -> p.graveyard();
            default -> p.monsters();
        };
        return list.stream().filter(f).toList();
    }

    private static boolean monsterTargetedBySpellTrap(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.effect().type() == CARD_ACTIVATION && (link.source().data.isSpell() || link.source().data.isTrap())
                && link.targetUids().stream().map(ctx.state()::card).anyMatch(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE);
    }

    private static void monsters(CardScriptRegistry r) {
        // Phoenix Gearfried (Gemini : le moteur ignore ses effets tant qu'il n'est pas réveillé).
        r.register(SimpleScript.of(69488544L,
                EffectDefinition.builder("recall", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.ChainLinkAdded a && a.player() != ctx.controller()
                                && ctx.isSpellCardActivation(a))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.isGemini()
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && freeZone(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build(),
                EffectDefinition.builder("negate", QUICK).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> faceUp(ctx.source()) && monsterTargetedBySpellTrap(ctx))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_graveyard", ctx -> ctx.state().player(ctx.controller()).spellTraps().stream()
                                        .filter(c -> c.isFaceUp() && ctx.equippedMonster(c) != null).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));

        // Swap Frog — main en défaussant 1 EAU ; envoie 1 Aqua EAU Niveau 2- ; renvoie 1 monstre : 1 « Frog » Normal en plus.
        r.register(SimpleScript.of(9126351L,
                EffectDefinition.builder("hand_summon", CONTINUOUS)
                        .discardingProcedure((ctx, c) -> c != ctx.source() && c.zone() == ZoneType.HAND && c.data.isMonster()
                                && ctx.hasAttribute(c, Attribute.WATER)).build(),
                rule("discards", RestrictionKind.PROCEDURE_DISCARDS, Filters.self()),
                EffectDefinition.builder("feed", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && !swapFood(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> list = swapFood(ctx);
                            if (!list.isEmpty()) ctx.sendToGraveyard(ctx.select("ygocraft.select.send_graveyard", list, 1, 1).getFirst());
                        }).build(),
                EffectDefinition.builder("swap", IGNITION).oncePerTurn()
                        .condition(ctx -> faceUp(ctx.source()) && !ctx.usedOncePerDuel("swap_frog:" + ctx.state().turnNumber()))
                        .cost(Cost.choose("ygocraft.select.return_hand", ctx -> ctx.state().player(ctx.controller()).monsters(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::returnToHand)))
                        .resolve(ctx -> {
                            ctx.markUsedOncePerDuel("swap_frog:" + ctx.state().turnNumber());
                            ctx.allowExtraNormalSummon(c -> Filters.isArchetype(c, "Frog") && !Filters.hasName(c, "Swap Frog"));
                        }).build()));

        // Guardian Eatos — sans monstre au Cimetière : depuis la main ; 1 Équipement envoyé : bannit jusqu'à 3 monstres adverses.
        r.register(SimpleScript.of(34022290L,
                EffectDefinition.builder("hand_summon", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).graveyard().stream().noneMatch(c -> c.data.isMonster())).build(),
                EffectDefinition.builder("devour", IGNITION)
                        .condition(ctx -> faceUp(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_graveyard", ctx -> ctx.state().player(ctx.controller()).spellTraps().stream()
                                        .filter(c -> c.owner == ctx.controller() && c.data.spellType() == SpellType.EQUIP
                                                && ctx.equippedMonster(c) == ctx.source()).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.upTo(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()
                                && ctx.canBanishFromGraveyard()))
                        .resolve(ctx -> {
                            int n = 0;
                            for (CardInstance t : ctx.targets()) if (ctx.isStillValidTarget(t)) {
                                ctx.banish(t);
                                if (t.zone() == ZoneType.BANISHED) n++;
                            }
                            if (faceUp(ctx.source()) && n > 0) ctx.modifyStatsUntil(ctx.source(), 500 * n, 0, EffectContext.Until.END_OF_TURN);
                        }).build()));

        // Archlord Kristya — 4 Fées exactement au Cimetière ; pas d'Invocation Spéciale ; retourne au-dessus du Deck.
        r.register(SimpleScript.of(59509952L,
                EffectDefinition.builder("hand_summon", CONTINUOUS).handSpecialSummon(ctx -> mine(ctx, ZoneType.GRAVEYARD, c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY).size() == 4).build(),
                EffectDefinition.builder("recover", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && ctx.race(c) == MonsterRace.FAIRY))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build(),
                rule("no_special", RestrictionKind.NO_SPECIAL_SUMMONS, (ctx, c) -> true),
                rule("to_deck", RestrictionKind.DECK_TOP_INSTEAD_OF_GRAVEYARD, Filters.self())));

        // Djinn Releaser of Rituals — Sacrifice de Rituel depuis le Cimetière (règle moteur).
        r.register(SimpleScript.of(8903700L, rule("ritual_grave", RestrictionKind.RITUAL_TRIBUTE_FROM_GRAVEYARD, Filters.self())));

        // Max Warrior — +400 quand il attaque un monstre ; après une victoire : Niveau 2, ATK/DEF d'origine divisées.
        r.register(SimpleScript.of(94538053L,
                EffectDefinition.builder("charge", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.state().damageTiming() != null
                        && ctx.attacker() == ctx.source() && ctx.attackTarget() != null ? 400 : 0, ctx -> 0).build(),
                EffectDefinition.builder("halved", CONTINUOUS).originalStats(
                        ctx -> ctx.cardCounter(ctx.source(), "max_tired") > 0 ? 900 : 1800,
                        ctx -> ctx.cardCounter(ctx.source(), "max_tired") > 0 ? 400 : 800).build(),
                EffectDefinition.builder("tire", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() != ctx.source().uid
                                && ctx.foughtInLastBattle(ctx.source()) && ctx.state().card(d.uid()) != null
                                && ctx.controllerWhenItLeftTheField(ctx.state().card(d.uid())) == ctx.opponent())
                        .resolve(ctx -> {
                            if (!faceUp(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), "max_tired", 1);
                            ctx.setCardCounter(ctx.source(), EffectContext.LEVEL_COUNTER, -2);
                        }).build(),
                EffectDefinition.builder("rest", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller()
                            && ctx.cardCounter(ctx.source(), "max_tired") > 0) {
                        ctx.setCardCounter(ctx.source(), "max_tired", 0);
                        ctx.setCardCounter(ctx.source(), EffectContext.LEVEL_COUNTER, 0);
                    }
                })).build()));

        // Zero Gardna — Sacrifice : ce tour, vos monstres ne sont pas détruits au combat et vous ne subissez pas de dommages de combat.
        r.register(SimpleScript.of(93816465L, EffectDefinition.builder("shield", QUICK).cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (c2, c) -> c.controller() == c2.controller());
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, (c2, c) -> true);
                }).build()));
    }

    /** « 1 Level 2 or lower WATER Aqua monster from your Deck or face-up field ». */
    private static List<CardInstance> swapFood(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return Stream.concat(ctx.isRuleActive(RestrictionKind.NO_DECK_TO_GRAVEYARD) ? Stream.<CardInstance>empty() : p.deck().stream(), p.monsters().stream().filter(CardInstance::isFaceUp))
                .filter(c -> c.data.isMonster() && ctx.level(c) >= 1 && ctx.levelAtMost(c, 2) && ctx.race(c) == MonsterRace.AQUA
                        && ctx.hasAttribute(c, Attribute.WATER)).toList();
    }

    // ------------------------------------------------------------------ Magies

    private static void spells(CardScriptRegistry r) {
        gateway(r);

        // Molting Escape — Reptile : une fois par tour non détruit au combat, +300 ATK à la fin du Damage Step.
        EffectParts.CardFilter reptile = Filters.faceUpMonster().and(Filters.race(MonsterRace.REPTILE));
        r.register(SimpleScript.of(95784434L,
                MrdScripts.equipActivation(reptile, 0, 0), LobScripts.equipOnlyTo(reptile),
                rule("escape", RestrictionKind.EQUIP_SAVES_ONCE, (ctx, c) -> false),
                EffectDefinition.builder("grow", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.timing() != DamageStepTiming.END
                            || ctx.cardCounter(ctx.source(), "shield_applied") == 0) return;
                    ctx.setCardCounter(ctx.source(), "shield_applied", 0);
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m != null) ctx.modifyStats(m, 300, 0);
                }).build()));

        // Supervise — Gemini : devient un Monstre à Effet ; envoyée au Cimetière face recto : ranime 1 Monstre Normal.
        EffectParts.CardFilter gemini = (ctx, c) -> faceUp(c) && c.isGemini();
        r.register(SimpleScript.of(95750695L,
                MrdScripts.equipActivation(gemini, 0, 0), LobScripts.equipOnlyTo(gemini),
                rule("awaken", RestrictionKind.AWAKENS_EQUIPPED_GEMINI, (ctx, c) -> false),
                EffectDefinition.builder("rise", TRIGGER).specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.isNormalMonster() && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && freeZone(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));

        // Attack Pheromones — votre Reptile attaque un monstre en Défense : il passe en Attaque à la fin du Damage Step.
        r.register(SimpleScript.of(68786330L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("lure", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a) {
                        CardInstance atk = ctx.state().card(a.attackerUid());
                        CardInstance def = a.targetUid() > 0 ? ctx.state().card(a.targetUid()) : null;
                        ctx.setCardCounter(ctx.source(), "lured", atk != null && def != null && atk.controller() == ctx.controller()
                                && ctx.race(atk) == MonsterRace.REPTILE && def.position().isDefense() ? def.uid + 1 : 0);
                    } else if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END) {
                        int uid = ctx.cardCounter(ctx.source(), "lured") - 1;
                        if (uid < 0) return;
                        ctx.setCardCounter(ctx.source(), "lured", 0);
                        CardInstance def = ctx.state().card(uid);
                        if (def != null && faceUp(def) && def.position().isDefense()) ctx.changePosition(def, BattlePosition.FACE_UP_ATTACK);
                    }
                }).build()));

        // Raging Mad Plants — +300 par Plante au Cimetière ce tour ; vos Plantes détruites à la End Phase.
        r.register(SimpleScript.of(95507060L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !plants(ctx).isEmpty() && !mine(ctx, ZoneType.GRAVEYARD, c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT).isEmpty()
                        && ctx.damageNotYetCalculated())
                .allowedInDamageStep()
                .resolve(ctx -> {
                    int n = 300 * mine(ctx, ZoneType.GRAVEYARD, c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT).size();
                    for (CardInstance c : plants(ctx)) ctx.modifyStatsUntil(c, n, 0, EffectContext.Until.END_OF_TURN);
                    ctx.atEndPhase(end -> end.destroyAll(end.state().player(end.controller()).monsters().stream()
                            .filter(c -> end.race(c) == MonsterRace.PLANT).toList()));
                }).build()));

        // Berserker Crush — bannit 1 monstre du Cimetière (coût) : Winged Kuriboh prend son ATK/DEF jusqu'à la fin du tour.
        r.register(SimpleScript.of(15471265L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.damageNotYetCalculated())
                .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.banishableGraveyardMonsters(EffectParts.CardFilter.ANY), 1,
                        (ctx, chosen) -> {
                            CardInstance m = chosen.getFirst();
                            ctx.setCostValue(Math.max(0, m.data.monster().atk()) * 100_000 + Math.max(0, m.data.monster().def()));
                            ctx.banish(m);
                        }))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())
                        .and((ctx, c) -> Filters.hasName(c, "Winged Kuriboh"))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.setFinalAtkThisTurn(t, ctx.costValue() / 100_000);
                    ctx.setFinalDefThisTurn(t, ctx.costValue() % 100_000);
                }).build()));

        // Detonate — détruit vos « Kuriboh » / Jetons Kuriboh, puis autant de cartes adverses (au plus).
        r.register(SimpleScript.of(89086566L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !kuribohs(ctx).isEmpty())
                .resolve(ctx -> {
                    int n = 0;
                    for (CardInstance k : kuribohs(ctx)) if (ctx.destroy(k)) n++;
                    if (n == 0) return;
                    int max = n;
                    ctx.andThen(next -> {
                        var foe = next.state().player(next.opponent());
                        List<CardInstance> list = Stream.concat(foe.monsters().stream(), foe.spellTraps().stream()).distinct().toList();
                        if (list.isEmpty()) return;
                        next.destroyAll(next.select("ygocraft.select.destroy", list, 1, Math.min(max, list.size())));
                    });
                }).build()));

        // Herculean Power — adversaire avec un monstre, vous sans : 1 Gemini Niveau 4 ou moins depuis la main.
        r.register(SimpleScript.of(57441100L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty()
                                && ctx.state().player(ctx.controller()).monsters().isEmpty() && !geminis(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> list = geminis(ctx);
                            if (ctx.state().player(ctx.opponent()).monsters().isEmpty()
                                    || !ctx.state().player(ctx.controller()).monsters().isEmpty() || list.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build()));

        // Hidden Armory — coût : dessus du Deck au Cimetière, plus d'Invocation / Pose Normale ce tour ; 1 Équipement en main.
        r.register(SimpleScript.of(52105192L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty()
                        && !ctx.state().player(ctx.controller()).normalSummonUsed()
                        && (!mine(ctx, ZoneType.GRAVEYARD, SovrScriptsG::equipSpell).isEmpty()
                        || mine(ctx, ZoneType.DECK, SovrScriptsG::equipSpell).stream().anyMatch(ctx::addable)))
                .cost(Cost.milling(1, Cost.of(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty(), ctx -> {
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                    ctx.banNormalSummons(ctx.controller(), ctx.state().turnNumber(), ctx.state().turnNumber(), true, false);
                })))
                .resolve(ctx -> {
                    var p = ctx.state().player(ctx.controller());
                    List<CardInstance> list = Stream.concat(p.deck().stream(), p.graveyard().stream()).filter(SovrScriptsG::equipSpell).filter(ctx::addable).toList();
                    if (list.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck", list, 1, 1).getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    ctx.returnToHand(c);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Evolution Burst — avec « Cyber Dragon » : détruit 1 carte adverse ; « Cyber Dragon » n'attaque pas ce tour.
        r.register(SimpleScript.of(52875873L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .destroysSpellTraps(ctx -> true).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> !cyberDragons(ctx).isEmpty() && cyberDragons(ctx).stream().noneMatch(c -> c.attacksThisTurn() > 0))
                .cost(Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK,
                        (c2, c) -> c.controller() == c2.controller() && Filters.hasName(c, "Cyber Dragon"))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Faustian Bargain — envoie 1 monstre Invoqué Spécialement, puis 1 Monstre Normal Niveau 4 ou moins depuis la main.
        r.register(SimpleScript.of(68396778L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !normals(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && ctx.wasSpecialSummoned(c)
                        && (c.controller() == ctx.controller() || freeZone(ctx))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    List<CardInstance> list = normals(ctx);
                    if (!ctx.isStillValidTarget(t) || list.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                    BattlePosition pos = ctx.choosePosition(c);
                    ctx.sendToGraveyard(t);
                    if (t.zone() != ZoneType.MONSTER_ZONE && (t.zone() == ZoneType.GRAVEYARD || t.isToken()) && freeZone(ctx))
                        ctx.specialSummon(c, ctx.controller(), pos);
                }).build()));
    }

    private static boolean equipSpell(CardInstance c) { return c.data.isSpell() && c.data.spellType() == SpellType.EQUIP; }

    private static List<CardInstance> plants(EffectContext ctx) {
        return mine(ctx, ZoneType.MONSTER_ZONE, c -> c.isFaceUp() && ctx.race(c) == MonsterRace.PLANT);
    }

    private static List<CardInstance> kuribohs(EffectContext ctx) {
        return mine(ctx, ZoneType.MONSTER_ZONE, c -> c.isFaceUp() && (Filters.hasName(c, "Kuriboh") || Filters.hasName(c, "Kuriboh Token")));
    }

    private static List<CardInstance> geminis(EffectContext ctx) {
        if (!freeZone(ctx)) return List.of();
        return mine(ctx, ZoneType.HAND, c -> c.isGemini() && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> cyberDragons(EffectContext ctx) {
        return mine(ctx, ZoneType.MONSTER_ZONE, c -> c.isFaceUp() && Filters.hasName(c, "Cyber Dragon"));
    }

    private static List<CardInstance> normals(EffectContext ctx) {
        return mine(ctx, ZoneType.HAND, c -> c.data.isNormalMonster() && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c));
    }

    // ------------------------------------------------------------------ Gateway of the Six

    private static void gateway(CardScriptRegistry r) {
        r.register(SimpleScript.of(27970830L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("bushido", CONTINUOUS).onEvent(EffectParts.EventListener.batch((ctx, events) -> {
                    boolean summoned = events.stream().anyMatch(e -> {
                        if (!(e instanceof DuelEvent.Summoned s) || s.type() == SummonType.FLIP) return false;
                        CardInstance c = ctx.state().card(s.uid());
                        return c != null && faceUp(c) && Filters.isArchetype(c, "Six Samurai");
                    });
                    if (summoned) ctx.setCardCounter(ctx.source(), SHOWN, ctx.cardCounter(ctx.source(), SHOWN) + 2);
                })).build(),
                EffectDefinition.builder("bushido_atk", IGNITION).cost(bushido(2))
                        .target(Targeting.exactly(1, (ctx, c) -> faceUp(c) && ctx.isEffectMonster(c) && sixOrShien(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, 500, 0, EffectContext.Until.END_OF_TURN);
                        }).build(),
                EffectDefinition.builder("bushido_add", IGNITION).cost(bushido(4))
                        .condition(ctx -> !samurai(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> list = samurai(ctx);
                            if (list.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.search_deck", list, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.returnToHand(c);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                EffectDefinition.builder("bushido_rise", IGNITION).cost(bushido(6)).specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.isArchetype(c, "Shien") && ctx.isEffectMonster(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && freeZone(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));
    }

    private static boolean sixOrShien(CardInstance c) { return Filters.isArchetype(c, "Six Samurai") || Filters.isArchetype(c, "Shien"); }

    private static List<CardInstance> samurai(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return Stream.concat(p.deck().stream(), p.graveyard().stream())
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Six Samurai") && ctx.addable(c)).toList();
    }

    /** « Remove N Bushido Counters from your field » : répartis sur vos Gateway of the Six, la source d'abord. */
    private static Cost bushido(int n) {
        return Cost.of(ctx -> gateways(ctx).stream().mapToInt(c -> ctx.cardCounter(c, SHOWN)).sum() >= n, ctx -> {
            int left = n;
            for (CardInstance c : gateways(ctx)) {
                int take = Math.min(left, ctx.cardCounter(c, SHOWN));
                ctx.setCardCounter(c, SHOWN, ctx.cardCounter(c, SHOWN) - take);
                left -= take;
            }
        });
    }

    private static List<CardInstance> gateways(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>(ctx.state().player(ctx.controller()).spellTraps().stream()
                .filter(c -> c.isFaceUp() && Filters.hasName(c, GATEWAY)).toList());
        if (all.remove(ctx.source())) all.addFirst(ctx.source());
        return all;
    }

    // ------------------------------------------------------------------ Rituels

    private static void rituals(CardScriptRegistry r) {
        // Ritual of Grace — Rituel de Northwemko ; au Cimetière : se bannit, 1 Rituel à vous devient inciblable ce tour.
        List<EffectDefinition> grace = new ArrayList<>(MrlScripts.ritualSpell(60234913L, 61757117L).effects());
        grace.add(EffectDefinition.builder("grave_grace", IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ritualsUp(ctx).isEmpty())
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> list = ritualsUp(ctx);
                    if (list.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.monster", list, 1, 1).getFirst();
                    int uid = m.uid, incarnation = m.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_TARGETED, (c2, c) -> c.uid == uid && c.incarnation() == incarnation);
                }).build());
        r.register(new SimpleScript(60234913L, grace));

        // Preparation of Rites — 1 Monstre Rituel Niveau 7 ou moins du Deck, puis (facultatif) 1 Magie Rituelle du Cimetière.
        r.register(SimpleScript.of(96729612L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !smallRituals(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = smallRituals(ctx);
                    if (list.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.search_deck", list, 1, 1).getFirst();
                    List<CardInstance> spells = mine(ctx, ZoneType.GRAVEYARD, c -> c.data.isSpell() && c.data.spellType() == SpellType.RITUAL);
                    List<CardInstance> back = spells.isEmpty() ? List.of() : ctx.select("ygocraft.select.add_to_hand", spells, 0, 1);
                    ctx.returnToHand(m);
                    ctx.shuffleDeck(ctx.controller());
                    if (!back.isEmpty()) {
                        ctx.then();
                        ctx.returnToHand(back.getFirst());
                    }
                }).build()));
    }

    private static List<CardInstance> ritualsUp(EffectContext ctx) {
        return mine(ctx, ZoneType.MONSTER_ZONE, c -> c.isFaceUp() && c.data.monster().frame() == MonsterFrame.RITUAL);
    }

    private static List<CardInstance> smallRituals(EffectContext ctx) {
        return mine(ctx, ZoneType.DECK, c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL
                && c.data.monster().levelAtMost(7));
    }
}
