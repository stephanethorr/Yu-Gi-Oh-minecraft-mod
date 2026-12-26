package com.ygocraft.cards.ltgy;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** Lord of the Tachyon Galaxy, lot H (et YS13, promo JUMP de juillet 2013). */
final class LtgyScriptsH {
    private LtgyScriptsH() {}

    static void register(CardScriptRegistry r) {
        gagaga(r);
        constellarAndSwarm(r);
        xyz(r);
        monsters(r);
        spellsAndTraps(r);
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean gagagaCard(CardInstance c) { return Filters.isArchetype(c, "Gagaga"); }

    private static List<CardInstance> hand(EffectContext ctx, CardFilter f) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> f.test(ctx, c)).toList();
    }

    private static void gagaga(CardScriptRegistry r) {
        // Gagagawind — Invoque 1 « Gagaga » de la main en tant que Niveau 4.
        CardFilter fromHand = (ctx, c) -> c.data.isMonster() && gagagaCard(c) && ctx.canBeSpecialSummoned(c);
        r.register(SimpleScript.of(57782164L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx) && !hand(ctx, fromHand).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = hand(ctx, fromHand);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m)))
                        ctx.setCardCounter(ctx.state().card(m.uid), DuelEngine.LEVEL_FIXED_KEY, 4);
                }).build()));

        // Gagaga Child — depuis la main avec un autre « Gagaga » ; alors : prend le Niveau d'un « Gagaga » (pas de Battle Phase).
        CardFilter otherLevel = (ctx, c) -> up(c) && c.controller() == ctx.controller() && c != ctx.source() && gagagaCard(c)
                && ctx.level(c) > 0 && ctx.level(c) != ctx.level(ctx.source());
        r.register(SimpleScript.of(94203886L,
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx ->
                        ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(c -> c.isFaceUp() && gagagaCard(c) && !Filters.hasName(c, "Gagaga Child"))).build(),
                EffectDefinition.builder("level", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL
                                && ctx.specialSummonedByEffectOf(ctx.source()) == null)
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1)
                        .cost(Cost.of(ctx -> true, EffectContext::noBattlePhaseThisTurn))
                        .target(Targeting.exactly(1, otherLevel))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.level(t) > 0)
                                ctx.setCardCounter(ctx.source(), DuelEngine.LEVEL_FIXED_KEY, ctx.level(t));
                        }).build()));
    }

    // ------------------------------------------------------------------ Constellar Sombre / Evilswarm Kerykeion

    private static void constellarAndSwarm(CardScriptRegistry r) {
        salvager(r, 78358521L, "Constellar");
        salvager(r, 4756629L, "lswarm");
    }

    private static void salvager(CardScriptRegistry r, long id, String archetype) {
        CardFilter mine = (ctx, c) -> c.data.isMonster() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                && Filters.isArchetype(c, archetype);
        // à l'activation la cible est déjà choisie : le coût ne peut pas la bannir
        java.util.function.Function<EffectContext, List<CardInstance>> costs = ctx -> ctx.banishableGraveyardMonsters(
                (c2, c) -> mine.test(c2, c) && (c2.targets().isEmpty() || c != c2.target(0)));
        CardFilter summonable = (ctx, c) -> Filters.isArchetype(c, archetype);
        r.register(SimpleScript.of(id,
                EffectDefinition.builder("discount", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.GRAVEYARD_ONE_FEWER_TRIBUTE_THE_TURN_SENT, summonable).build(),
                EffectDefinition.builder("salvage", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost", costs, 1, (ctx, l) -> l.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, (ctx, c) -> mine.test(ctx, c)
                                && ctx.banishableGraveyardMonsters(mine).stream().anyMatch(o -> o != c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                            if (up(ctx.source())) ctx.markUsedWhileFaceUp("gain" + ctx.state().turnNumber());
                        }).build(),
                EffectDefinition.builder("call", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.usedWhileFaceUp("gain" + ctx.state().turnNumber())
                                && ctx.normalSummonableNow().stream().anyMatch(c -> summonable.test(ctx, c)))
                        .resolve(ctx -> ctx.normalSummonNow(c -> Filters.isArchetype(c, archetype), false)).build()));
    }

    // ------------------------------------------------------------------ Xyz

    private static void xyz(CardScriptRegistry r) {
        // Constellar Omega — détachez 1 : vos « Constellar » présents ignorent les Magies / Pièges ce tour.
        r.register(SimpleScript.of(26329679L, EffectDefinition.builder("star_shield", EffectType.QUICK).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    var held = ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(c -> c.isFaceUp() && Filters.isArchetype(c, "Constellar"))
                            .collect(java.util.stream.Collectors.toMap(c -> c.uid, CardInstance::incarnation));
                    CardFilter kept = (c2, c) -> c.isFaceUp() && Integer.valueOf(c.incarnation()).equals(held.get(c.uid));
                    ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_SPELLS, kept);
                    ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, kept);
                }).build()));

        // Fairy Cheer Girl — détachez 1 : piochez 1.
        r.register(SimpleScript.of(51960178L, EffectDefinition.builder("cheer", EffectType.IGNITION).hardOncePerTurn().drawsCards()
                .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.controller()).deck().isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // CXyz Dark Fairy Cheer Girl — du Terrain au Cimetière : piochez 1 ; avec « Fairy Cheer Girl » : 400 par carte en main.
        r.register(SimpleScript.of(23454876L,
                EffectDefinition.builder("farewell", EffectType.TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build(),
                EffectDefinition.builder("finale", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()))
                        .condition(ctx -> up(ctx.source()) && ctx.source().overlayUnits().stream()
                                .anyMatch(u -> Filters.hasName(u, "Fairy Cheer Girl")))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 400 * ctx.state().player(ctx.controller()).hand().size()))
                        .build()));

        // Zubaba General — détachez 1 : équipez 1 Guerrier de la main ; +ATK des monstres équipés ainsi.
        CardFilter warriors = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR;
        r.register(SimpleScript.of(31563350L, EffectDefinition.builder("arm", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0
                        && !hand(ctx, warriors).isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    List<CardInstance> found = hand(ctx, warriors);
                    if (!up(ctx.source()) || found.isEmpty() || ctx.state().player(ctx.controller()).freeSpellTrapZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.equip_from_hand", found, 1, 1).getFirst();
                    int atk = ctx.originalAtk(m);
                    if (ctx.equipMonster(m, ctx.source())) ctx.adjustEquipBonus(ctx.state().card(m.uid), atk, 0);
                }).build()));
    }

    // ------------------------------------------------------------------ autres monstres

    private static void monsters(CardScriptRegistry r) {
        // Blizzard Falcon — ATK supérieure à l'ATK d'origine : 1500 dommages (une fois tant qu'il est face recto).
        r.register(SimpleScript.of(43694481L, EffectDefinition.builder("falcon_dive", EffectType.IGNITION).hardOncePerTurn()
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source()) && !ctx.usedWhileFaceUp("dive")
                        && ctx.effectiveAtk(ctx.source()) > ctx.originalAtk(ctx.source()))
                .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedWhileFaceUp("dive")))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1500)).build()));

        // Ghost Fairy Elfobia — révélez un VENT : les monstres de Niveau supérieur n'activent plus d'effets.
        CardFilter winds = (ctx, c) -> c.data.isMonster() && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.WIND);
        r.register(SimpleScript.of(44663232L, EffectDefinition.builder("hush", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && !hand(ctx, winds).isEmpty())
                .cost(Cost.choose("ygocraft.select.reveal", ctx -> hand(ctx, winds), 1, (ctx, s) -> {
                    ctx.reveal(s.getFirst());
                    ctx.setCostValue(ctx.level(s.getFirst()));
                }))
                .resolve(ctx -> {
                    int level = ctx.costValue();
                    // « jusqu'à la fin de la prochaine Main Phase 1 adverse » : le tour adverse suivant, jusqu'à la sortie de sa MP1
                    int last = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.opponent() ? 2 : 1);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, (c2, c) ->
                            c.data.isMonster() && c2.level(c) > level
                                    && (c2.state().turnNumber() < last || c2.state().phase() == Phase.DRAW
                                    || c2.state().phase() == Phase.STANDBY || c2.state().phase() == Phase.MAIN1), last);
                }).build()));

        // Gentlemander — l'adversaire attaque : Invocation depuis la main ; lui seul peut alors être attaqué.
        r.register(SimpleScript.of(54635862L,
                EffectDefinition.builder("arrive", EffectType.TRIGGER).optional().fromHand().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.AttackDeclared a
                                && ctx.state().card(a.attackerUid()) != null
                                && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() == ZoneType.HAND && room(ctx)) ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me));
                        }).build(),
                EffectDefinition.builder("only_me", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                        (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()).build()));

        // Altitude Knight — un autre monstre retourne du Terrain à la main ou au Deck : envoyez 1 VENT du Deck au Cimetière.
        CardFilter windDeck = winds;
        r.register(SimpleScript.of(27632240L, EffectDefinition.builder("gust", EffectType.TRIGGER).oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE && m.uid() != ctx.source().uid
                        && (m.to() == ZoneType.HAND || m.to() == ZoneType.DECK) && up(ctx.source())
                        && ctx.state().card(m.uid()) != null && !ctx.state().card(m.uid()).isToken())
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(c -> windDeck.test(ctx, c)).toList();
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    // ------------------------------------------------------------------ Magie / Piège

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Magnum Shield — Guerrier : en Attaque, +DEF d'origine en ATK ; en Défense, +ATK d'origine en DEF.
        CardFilter warrior = (ctx, c) -> up(c) && ctx.race(c) == MonsterRace.WARRIOR;
        r.register(SimpleScript.of(84877802L,
                com.ygocraft.cards.mrd.MrdScripts.equipActivation(warrior, 0, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(warrior),
                EffectDefinition.builder("magnum", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source()),
                        ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && m.position().isAttack() ? ctx.originalDef(m) : 0;
                        },
                        ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && !m.position().isAttack() ? ctx.originalAtk(m) : 0;
                        }).build()));

        // Puzzle Reborn — exactement 1 de vos monstres (et aucune autre carte) détruit par un effet : Invoquez-le.
        r.register(SimpleScript.of(30585393L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx) && lost(ctx) != null)
                .target(Targeting.exactly(1, (ctx, c) -> c == lost(ctx) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance m = ctx.target(0);
                    if (ctx.isStillValidTarget(m) && room(ctx)) ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));
    }

    /** L'unique carte que la dernière action a détruite, si c'est par un effet et que c'était votre monstre ; sinon {@code null}. */
    private static CardInstance lost(EffectContext ctx) {
        List<DuelEvent.CardDestroyed> gone = ctx.recentEvents().stream().filter(DuelEvent.CardDestroyed.class::isInstance)
                .map(DuelEvent.CardDestroyed.class::cast).toList();
        if (gone.size() != 1 || gone.getFirst().byBattle()) return null;
        int uid = gone.getFirst().uid();
        CardInstance c = ctx.state().card(uid);
        boolean monster = ctx.recentEvents().stream()
                .anyMatch(e -> e instanceof DuelEvent.CardMoved m && m.uid() == uid && m.from() == ZoneType.MONSTER_ZONE);
        return c != null && monster && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                && (c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.BANISHED) ? c : null;
    }
}
