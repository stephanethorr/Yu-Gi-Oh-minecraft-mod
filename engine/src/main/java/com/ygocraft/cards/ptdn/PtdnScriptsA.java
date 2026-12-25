package com.ygocraft.cards.ptdn;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.ptdn.PtdnScripts.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** PTDN, lot A : monstres TÉNÈBRES. */
final class PtdnScriptsA {
    private PtdnScriptsA() {}

    static final CardData ROSE_TOKEN = token(31986289L, "Regenerating Rose Token", Attribute.DARK, MonsterRace.PLANT, 3, 1200, 1200);
    static final CardData METABO_TOKEN = token(49808197L, "Metabo Token", Attribute.DARK, MonsterRace.FIEND, 1, 0, 0);

    private static Cost sendFromHand(java.util.function.BiPredicate<EffectContext, CardInstance> f) {
        return Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand().stream()
                .filter(c -> c != ctx.source() && f.test(ctx, c)).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard));
    }

    private static boolean monsterRoom(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    /** « Cannot be Normal Summoned/Set. Must be Special Summoned … [this way] » : aucun autre effet ne l'Invoque. */
    static EffectDefinition noOtherSummon() { return self("only", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED); }

    static EffectDefinition onlyProperly() { return self("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY); }

    /** Yubel : indestructible au combat, pas de dommages de combat, renvoie l'ATK de l'attaquant. */
    private static List<EffectDefinition> yubelBattle() {
        return List.of(self("battle_proof", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE),
                self("no_damage", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES));
    }

    private static EffectDefinition reflectOnAttacked() {
        return EffectDefinition.builder("reflect", TRIGGER).allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.opponent())
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION
                        && ctx.attackTarget() == ctx.source() && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                .resolve(ctx -> {
                    CardInstance a = ctx.attacker();
                    if (a != null && up(a)) ctx.inflictDamage(ctx.opponent(), ctx.effectiveAtk(a));
                }).build();
    }

    private static List<CardInstance> nightmareOptions(EffectContext ctx, String name) {
        return java.util.stream.Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard()).flatMap(List::stream)
                .filter(c -> Filters.hasName(c, name) && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    private static void summonForm(EffectContext ctx, String name) {
        List<CardInstance> found = nightmareOptions(ctx, name);
        if (found.isEmpty() || !monsterRoom(ctx)) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        boolean fromDeck = c.zone() == ZoneType.DECK;
        ctx.specialSummonProperly(c, ctx.controller(), ctx.choosePosition(c));
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    static void register(CardScriptRegistry r) {
        // Dark Grepher : Invocation de la main en défaussant 1 TÉNÈBRES Niv. 5+ ; 1/tour : défausser 1 TÉNÈBRES, envoyer 1 du Deck.
        add(r, SimpleScript.of(14536035L,
                EffectDefinition.builder("procedure", CONTINUOUS).sendingEachProcedure((ctx, c) -> c.zone() == ZoneType.HAND
                        && c != ctx.source() && dark(ctx, c) && ctx.level(c) >= 5).build(),
                EffectDefinition.builder("grepher", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !deck(ctx, c -> dark(ctx, c)).isEmpty())
                        .cost(sendFromHand(PtdnScripts::dark))
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, c -> dark(ctx, c));
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Rainbow Dark Dragon : bannir 7 TÉNÈBRES de noms différents ; bannir tous les autres TÉNÈBRES, +500 ATK par carte.
        add(r, SimpleScript.of(79407975L, noOtherSummon(), self("distinct", RestrictionKind.PROCEDURE_DISTINCT_NAMES),
                EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon().banishingProcedure(7, (ctx, c) -> dark(ctx, c)).build(),
                EffectDefinition.builder("banish", IGNITION).condition(ctx -> up(ctx.source()) && !otherDark(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            int n = 0;
                            for (CardInstance c : otherDark(ctx)) { ctx.banish(c); if (ctx.state().card(c.uid).zone() == ZoneType.BANISHED) n++; }
                            ctx.modifyStats(ctx.source(), 500 * n, 0);
                        }).build()));

        // Samsara Lotus
        add(r, SimpleScript.of(5592689L,
                EffectDefinition.builder("revive", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> endPhaseOf(ctx, e, ctx.controller()) && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> monsterRoom(ctx) && me(ctx).spellTraps().isEmpty() && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).spellTraps().isEmpty())
                                ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }).build(),
                EffectDefinition.builder("burn", TRIGGER).inflictsDamage((ctx, p) -> p == ctx.controller())
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && up(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controller(), 1000)).build()));

        // Regenerating Rose
        add(r, SimpleScript.of(31986288L, EffectDefinition.builder("tokens", TRIGGER).optional().specialSummons()
                .when(PtdnScripts::destroyedByBattleAndSent)
                .condition(ctx -> me(ctx).monsters().size() <= 3)
                .resolve(ctx -> {
                    if (me(ctx).monsters().size() > 3) return;
                    for (int i = 0; i < 2; i++) ctx.specialSummonToken(ROSE_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }).build()));

        // Yubel
        add(r, new SimpleScript(78371393L, concat(yubelBattle(), reflectOnAttacked(),
                EffectDefinition.builder("hunger", TRIGGER).threatensMonsters().when((ctx, e) -> endPhaseOf(ctx, e, ctx.controller()) && up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            List<CardInstance> others = me(ctx).monsters().stream().filter(c -> c != ctx.source() && ctx.canBeTributed(c)).toList();
                            if (others.isEmpty()) ctx.destroy(ctx.source());
                            else ctx.tribute(ctx.select("ygocraft.select.tribute", others, 1, 1).getFirst());
                        }).build(),
                EffectDefinition.builder("reborn", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.destroyedBy(ctx.source()) != ctx.source().uid)
                        .condition(ctx -> monsterRoom(ctx) && !nightmareOptions(ctx, "Yubel - Terror Incarnate").isEmpty())
                        .resolve(ctx -> summonForm(ctx, "Yubel - Terror Incarnate")).build())));

        // Yubel - Terror Incarnate
        add(r, new SimpleScript(4779091L, concat(yubelBattle(), onlyProperly(), reflectOnAttacked(),
                EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("sweep", TRIGGER).when((ctx, e) -> endPhaseOf(ctx, e, ctx.controller()) && up(ctx.source()))
                        .threatensMonsters()
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroyAll(bothMonsters(ctx).filter(c -> c != ctx.source()).toList()); }).build(),
                EffectDefinition.builder("next", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> monsterRoom(ctx) && !nightmareOptions(ctx, "Yubel - The Ultimate Nightmare").isEmpty())
                        .resolve(ctx -> summonForm(ctx, "Yubel - The Ultimate Nightmare")).build())));

        // Yubel - The Ultimate Nightmare
        add(r, new SimpleScript(31764700L, concat(yubelBattle(), onlyProperly(),
                EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("track", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int foeUid = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : -1;
                    ctx.setCardCounter(ctx.source(), "nightmare_foe", foeUid + 1);
                }).build(),
                EffectDefinition.builder("nightmare", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == com.ygocraft.engine.phase.DamageStepTiming.AFTER_CALCULATION
                                && up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK && nightmareFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foeCard = nightmareFoe(ctx);
                            ctx.setCardCounter(ctx.source(), "nightmare_foe", 0);
                            if (foeCard == null) return;
                            int atk = ctx.effectiveAtk(foeCard);
                            ctx.inflictDamage(ctx.opponent(), atk);
                            ctx.destroy(foeCard);
                        }).build())));

        // Dark Horus : après la résolution d'une Magie activée par l'adversaire en Main Phase, ranimer 1 TÉNÈBRES Niv. 4.
        add(r, SimpleScript.of(66214679L,
                EffectDefinition.builder("watch", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a) {
                        boolean ok = a.player() == ctx.opponent() && ctx.isSpellCardActivation(a)
                                && (ctx.state().phase() == com.ygocraft.engine.phase.Phase.MAIN1 || ctx.state().phase() == com.ygocraft.engine.phase.Phase.MAIN2)
                                && ctx.state().turnPlayer() == ctx.opponent();
                        ctx.setCardCounter(ctx.source(), "horus_link_" + a.number(), ok ? 1 : 0);
                    }
                }).build(),
                EffectDefinition.builder("horus", TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.ChainLinkResolved res && !res.fizzled() && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "horus_link_" + res.number()) == 1)
                        .condition(ctx -> monsterRoom(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> Filters.cardInGraveyard().test(ctx, c) && c.owner == ctx.controller()
                                && dark(ctx, c) && c.data.monster().level() == 4 && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            if (up(ctx.source()) && ctx.isStillValidTarget(ctx.target(0)))
                                ctx.specialSummon(ctx.target(0), ctx.controller(), ctx.choosePosition(ctx.target(0)));
                        }).build()));

        // The Dark Creator
        add(r, SimpleScript.of(92719314L, onlyProperly(),
                EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon()
                        .handSpecialSummon((ctx, mats) -> mats.isEmpty() && me(ctx).monsters().isEmpty() && darkInGrave(ctx) >= 5).build(),
                EffectDefinition.builder("creator", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && monsterRoom(ctx))
                        .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> grave(ctx, c -> dark(ctx, c) && grave(ctx, x -> x != c && dark(ctx, x) && ctx.canBeSpecialSummoned(x)).size() > 0), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && dark(ctx, c)
                                && ctx.canBeSpecialSummoned(c)).chosenAfterCost())
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.specialSummon(ctx.target(0), ctx.controller(), ctx.choosePosition(ctx.target(0)));
                        }).build()));

        // Dark Nephthys
        add(r, SimpleScript.of(38107923L,
                EffectDefinition.builder("nephthys_send", IGNITION).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && darkInGrave(ctx) >= 3 && ctx.canBanishFromGraveyard())
                        .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> grave(ctx, c -> dark(ctx, c)), 2,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.HAND) return;
                            ctx.sendToGraveyard(ctx.source());
                            ctx.specialSummonAtNextStandby(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }).build(),
                EffectDefinition.builder("destroy", TRIGGER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> summoned(ctx, e) && ((DuelEvent.Summoned) e).type().isSpecial())
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Dark Armed Dragon
        add(r, SimpleScript.of(65192027L, noOtherSummon(),
                EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon()
                        .handSpecialSummon((ctx, mats) -> mats.isEmpty() && darkInGrave(ctx) == 3).build(),
                EffectDefinition.builder("armed", IGNITION).condition(ctx -> up(ctx.source()) && ctx.canBanishFromGraveyard())
                        .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> grave(ctx, c -> dark(ctx, c)), 1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .threatensMonsters().destroysSpellTraps(ctx -> true)
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Dark Crusader
        add(r, SimpleScript.of(91596726L, EffectDefinition.builder("crusader", IGNITION).condition(ctx -> up(ctx.source()))
                .cost(sendFromHand(PtdnScripts::dark))
                .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 400, 0); }).build()));

        // Armageddon Knight
        add(r, SimpleScript.of(28985331L, EffectDefinition.builder("knight", TRIGGER).optional()
                .when((ctx, e) -> summoned(ctx, e))
                .condition(ctx -> !deck(ctx, c -> dark(ctx, c)).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = deck(ctx, c -> dark(ctx, c));
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Doomsday Horror
        java.util.function.ToIntFunction<EffectContext> banishedDark = ctx -> 300 * (int) java.util.stream.Stream
                .concat(me(ctx).banished().stream(), foe(ctx).banished().stream()).filter(c -> c.isFaceUp() && dark(ctx, c)).count();
        add(r, SimpleScript.of(64379430L,
                EffectDefinition.builder("power", CONTINUOUS).originalStats(banishedDark, banishedDark).build(),
                EffectDefinition.builder("return", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            for (CardInstance c : java.util.stream.Stream.concat(me(ctx).banished().stream(), foe(ctx).banished().stream())
                                    .filter(c -> c.isFaceUp() && dark(ctx, c)).toList()) ctx.sendToGraveyard(c);
                        }).build()));

        // Obsidian Dragon : Magies et Pièges qui ne ciblent que 1 de vos TÉNÈBRES face recto : annulés et détruits.
        EffectParts.CardFilter myDark = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller() && dark(ctx, c);
        add(r, SimpleScript.of(90464188L, rule("spells", RestrictionKind.NEGATE_TARGETING_SPELLS, myDark),
                rule("traps", RestrictionKind.NEGATE_TARGETING_TRAPS, myDark)));

        // Shadowpriestess of Ohm
        add(r, SimpleScript.of(27869883L, EffectDefinition.builder("ohm", IGNITION).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(c -> c.isFaceUp() && dark(ctx, c) && ctx.canBeTributed(c)).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)).build()));

        // Dark Horus, Vengeful Shinobi, The Immortal Bushi
        add(r, SimpleScript.of(26046205L, EffectDefinition.builder("shinobi", TRIGGER).drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid
                        && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        add(r, SimpleScript.of(52035300L,
                EffectDefinition.builder("warrior_only", CONTINUOUS).restriction(RestrictionKind.TRIBUTABLE_ONLY_FOR,
                        (ctx, c) -> race(ctx, c, MonsterRace.WARRIOR)).build(),
                self("no_effect_tribute", RestrictionKind.CANNOT_BE_TRIBUTED_BY_EFFECTS),
                EffectDefinition.builder("bushi", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> bushiOk(ctx))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && bushiOk(ctx))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }).build()));

        // Imprisoned Queen Archfiend
        add(r, SimpleScript.of(52248570L,
                EffectDefinition.builder("upkeep", TRIGGER).threatensMonsters().when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            if (me(ctx).lifePoints() >= 1000) ctx.payLifePoints(1000); else ctx.destroy(ctx.source());
                        }).build(),
                EffectDefinition.builder("queen", TRIGGER).optional()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> pandemonium(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> Filters.faceUpMonster().test(ctx, c) && race(ctx, c, MonsterRace.FIEND) && ctx.levelAtMost(c, 4)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && pandemonium(ctx) && ctx.isStillValidTarget(ctx.target(0)))
                                ctx.modifyStatsUntil(ctx.target(0), 1000, 0, EffectContext.Until.END_OF_TURN);
                        }).build()));

        // Darklord Zerato
        add(r, SimpleScript.of(40921744L,
                EffectDefinition.builder("one_tribute", CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> dark(ctx, c)
                        && me(ctx).graveyard().stream().filter(x -> dark(ctx, x)).map(x -> x.data.name()).distinct().count() >= 4).build(),
                EffectDefinition.builder("zerato", IGNITION).threatensMonsters()
                        .condition(ctx -> up(ctx.source()) && !foe(ctx).monsters().isEmpty())
                        .cost(sendFromHand(PtdnScripts::dark))
                        .resolve(ctx -> {
                            ctx.destroyAll(foe(ctx).monsters());
                            ctx.setCardCounter(ctx.source(), "zerato_turn", ctx.state().turnNumber());
                        }).build(),
                EffectDefinition.builder("price", TRIGGER).oncePerTurn().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.END && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "zerato_turn") == ctx.state().turnNumber())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }).build()));

        // Metabo Globster : Sacrifié pour l'Invocation d'un TÉNÈBRES → 3 Jetons.
        add(r, SimpleScript.of(49808196L, EffectDefinition.builder("metabo", TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE
                        && ctx.state().card(s.uid()) != null && dark(ctx, ctx.state().card(s.uid()))
                        && ctx.tributedForSummonOf(ctx.source(), ctx.state().card(s.uid())))
                .condition(ctx -> me(ctx).monsters().size() <= 2)
                .resolve(ctx -> {
                    if (me(ctx).monsters().size() > 2) return;
                    for (int i = 0; i < 3; i++)
                        if (ctx.specialSummonToken(METABO_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                            me(ctx).monsters().stream().filter(c -> c.data.id() == METABO_TOKEN.id()).forEach(c -> ctx.forbidTribute(c, true));
                }).build()));

        // Belial - Marquis of Darkness
        add(r, SimpleScript.of(33655493L,
                EffectDefinition.builder("shield", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED,
                        (ctx, c) -> othersOfMine(ctx, c)).build(),
                EffectDefinition.builder("untargetable", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT_SPELLS_TRAPS,
                        (ctx, c) -> othersOfMine(ctx, c)).build()));

        // Legendary Fiend
        add(r, SimpleScript.of(99747800L, EffectDefinition.builder("grow", TRIGGER).when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && up(ctx.source()))
                .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 700, 0); }).build()));

        // Vampire's Curse
        add(r, SimpleScript.of(34294855L, EffectDefinition.builder("curse", TRIGGER).optional().when(PtdnScripts::destroyedByBattleAndSent)
                .allowedInDamageStep().specialSummons()
                .condition(ctx -> me(ctx).lifePoints() >= 500)
                .cost(Cost.payLp(500))
                .resolve(ctx -> {
                    CardInstance c = ctx.source();
                    int next = ctx.state().turnNumber() + 1;
                    ctx.watchEvents(next, (w, e) -> {
                        if (!(e instanceof DuelEvent.PhaseChanged p) || p.phase() != com.ygocraft.engine.phase.Phase.STANDBY
                                || w.state().turnNumber() != next) return false;
                        CardInstance me = w.state().card(c.uid);
                        if (me != null && me.zone() == ZoneType.GRAVEYARD && w.specialSummon(me, w.controller(), BattlePosition.FACE_UP_ATTACK))
                            w.modifyStats(w.state().card(c.uid), 500, 0);
                        return true;
                    });
                }).build()));

        // Dark-Eyes Illusionist
        add(r, SimpleScript.of(38247752L, EffectDefinition.builder("flip", com.ygocraft.engine.effect.EffectType.FLIP)
                .target(Targeting.exactly(1, Filters.monsterOnField()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(ctx.source())) ctx.setCardCounter(t, "illusion", ctx.source().uid + 1);
                }).build(),
                EffectDefinition.builder("bind", CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> up(ctx.source()) && ctx.cardCounter(c, "illusion") == ctx.source().uid + 1).build()));

        // Goblin Zombie
        add(r, SimpleScript.of(63665875L,
                EffectDefinition.builder("mill", TRIGGER).when(PtdnScripts::inflictsBattleDamage)
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 1)).build(),
                EffectDefinition.builder("zombie", TRIGGER).when(PtdnScripts::sentFromField)
                        .resolve(ctx -> search(ctx, deck(ctx, c -> race(ctx, c, MonsterRace.ZOMBIE) && c.data.monster().def() <= 1200))).build()));

        // Dark Red Enchanter
        add(r, new SimpleScript(45462639L, List.of(MfcScripts.spellCounterCharger(),
                EffectDefinition.builder("charge", TRIGGER).when((ctx, e) -> summoned(ctx, e) && ((DuelEvent.Summoned) e).type().usesNormalSummon())
                        .resolve(ctx -> { if (up(ctx.source())) { MfcScripts.placeSpellCounter(ctx, ctx.source()); MfcScripts.placeSpellCounter(ctx, ctx.source()); } }).build(),
                EffectDefinition.builder("power", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * MfcScripts.spellCounters(ctx, ctx.source()), ctx -> 0).build(),
                EffectDefinition.builder("enchant", IGNITION).oncePerTurn().makesDiscard()
                        .condition(ctx -> !foe(ctx).hand().isEmpty()).cost(MfcScripts.removeOwnCounters(2))
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));
    }

    private static List<CardInstance> otherDark(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).monsters().stream().filter(c -> c != ctx.source() && c.isFaceUp()),
                me(ctx).graveyard().stream()).filter(c -> dark(ctx, c)).toList();
    }

    private static CardInstance nightmareFoe(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "nightmare_foe") - 1;
        CardInstance c = uid < 0 ? null : ctx.state().card(uid);
        return c != null && up(c) && c.controller() == ctx.opponent() ? c : null;
    }

    private static boolean othersOfMine(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                && !Filters.hasName(c, "Belial - Marquis of Darkness");
    }

    private static boolean bushiOk(EffectContext ctx) {
        return me(ctx).monsters().isEmpty() && me(ctx).graveyard().stream().filter(c -> c.data.isMonster())
                .allMatch(c -> c.data.monster().race() == MonsterRace.WARRIOR);
    }

    private static boolean pandemonium(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> up(c) && Filters.hasName(c, "Pandemonium"));
    }

    private static List<EffectDefinition> concat(List<EffectDefinition> base, EffectDefinition... more) {
        var out = new java.util.ArrayList<>(base);
        out.addAll(java.util.Arrays.asList(more));
        return out;
    }
}
