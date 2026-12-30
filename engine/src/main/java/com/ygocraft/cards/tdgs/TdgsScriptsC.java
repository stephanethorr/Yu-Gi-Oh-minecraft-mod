package com.ygocraft.cards.tdgs;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.tdgs.TdgsScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Magies de TDGS. */
final class TdgsScriptsC {
    private TdgsScriptsC() {}

    private static final String HOLDER = "holder", SEND = "spirit_returned";

    static void register(CardScriptRegistry r) {
        // Fighting Spirit — +300 ATK par monstre adverse ; détruite à la place du monstre au combat.
        add(r, 6178850L, List.of(MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                on("atk", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), ctx -> 300 * foe(ctx).monsters().size(), ctx -> 0).build(),
                rule("shield", RestrictionKind.DESTROYED_INSTEAD_IN_BATTLE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build()));

        // Domino Effect — un monstre adverse détruit au combat : envoyez 1 des vôtres pour détruire 1 des siens.
        add(r, 32663969L,
                on("activate", CARD_ACTIVATION),
                on("chain", TRIGGER).optional().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER).allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && ctx.state().card(d.uid()) != null && ctx.state().card(d.uid()).zone() == ZoneType.GRAVEYARD
                                && ctx.state().card(d.uid()).owner == ctx.opponent())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> me(ctx).monsters(), 1, (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, TdgsScripts::oppMonster))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Junk Barrage — le monstre équipé détruit au combat : dommages = moitié de l'ATK du monstre détruit.
        add(r, 79068663L, List.of(MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                on("burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> killed(ctx, e, ctx.equippedMonster(ctx.source())) != null)
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            CardInstance v = m == null ? null : lastVictim(ctx, m);
                            if (v != null) ctx.inflictDamage(ctx.opponent(), Math.max(0, v.data.monster().atk()) / 2);
                        }).build()));

        // Battle Tuned — bannissez 1 Syntoniseur du Cimetière : votre monstre gagne son ATK.
        add(r, 5052212L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.banishableGraveyardMonsters((c2, c) -> c.data.monster().isTuner()), 1,
                                (ctx, one) -> { ctx.setCostValue(Math.max(0, one.getFirst().data.monster().atk())); ctx.banish(one.getFirst()); }))
                        .target(Targeting.exactly(1, TdgsScripts::ownMonster))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.modifyStats(ctx.target(0), ctx.costValue(), 0); }));

        // De-Synchro — un Synchro retourne dans l'Extra Deck ; ses matériels reviennent.
        add(r, 32441317L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && synchro(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            boolean all = ctx.allSynchroMaterialsInGraveyard(t);
                            List<CardInstance> materials = ctx.synchroMaterialsInGraveyard(t);
                            List<BattlePosition> positions = all ? materials.stream().map(ctx::choosePosition).toList() : List.of();
                            ctx.returnToHand(t);
                            if (!all || ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() < materials.size()) return;
                            for (int i = 0; i < materials.size(); i++) ctx.specialSummon(materials.get(i), ctx.controller(), positions.get(i));
                        }));

        // Lightwave Tuning — un monstre LUMIÈRE Niveau 4 devient Syntoniseur.
        add(r, 78845026L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> ownMonster(ctx, c) && ctx.level(c) == 4
                                && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.LIGHT)))
                        .resolve(ctx -> {
                            if (!ctx.isStillValidTarget(ctx.target(0))) return;
                            int uid = ctx.target(0).uid, life = ctx.target(0).incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.TREATED_AS_TUNER, (c2, c) -> c.uid == uid && c.incarnation() == life, Integer.MAX_VALUE);
                        }));

        // Psi-Station — Psychique Invoqué Normalement : 500 LP, Niveau +1 et ATK +300.
        add(r, 4230620L,
                on("activate", CARD_ACTIVATION),
                on("charge", TRIGGER).optional()
                        .when((ctx, e) -> up(ctx.source()) && psychicNormalSummon(ctx, e) != null)
                        .cost(Cost.of(ctx -> me(ctx).lifePoints() >= 500, ctx -> ctx.payLifePoints(500)))
                        .resolve(ctx -> ctx.recentEvents().stream().map(e -> psychicNormalSummon(ctx, e)).filter(java.util.Objects::nonNull)
                                .findFirst().ifPresent(m -> {
                                    int uid = m.uid, life = m.incarnation();
                                    ctx.restrictUntilEndOfTurn(RestrictionKind.LEVEL_PLUS_ONE, (c2, c) -> c.uid == uid && c.incarnation() == life,
                                            Integer.MAX_VALUE);
                                    ctx.modifyStats(m, 300, 0);
                                })));

        // Psi-Impulse — Sacrifiez 1 Psychique : la main adverse retourne dans le Deck, il pioche 3.
        add(r, 31328739L,
                on("activate", CARD_ACTIVATION).drawsCards()
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> ctx.race(c) == MonsterRace.PSYCHIC && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            for (CardInstance c : List.copyOf(foe(ctx).hand())) ctx.shuffleIntoDeckOf(c, ctx.opponent());
                            ctx.shuffleDeck(ctx.opponent());
                            ctx.draw(ctx.opponent(), 3);
                        }));

        // Emergency Teleport — Psychique Niveau 3 ou moins de la main ou du Deck, banni à la End Phase.
        add(r, 67723438L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !teleportable(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = teleportable(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean deck = c.zone() == ZoneType.DECK;
                            if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) {
                                int uid = c.uid, life = c.incarnation();
                                ctx.atEndPhase(c2 -> {
                                    CardInstance m = c2.state().card(uid);
                                    if (m != null && m.incarnation() == life && m.zone() == ZoneType.MONSTER_ZONE) c2.banish(m);
                                });
                            }
                            if (deck) ctx.shuffleDeck(ctx.controller());
                        }));

        // Équipements Spirit : retournent dans la main quand le monstre équipé y retourne.
        add(r, 48716139L, spiritEquip(rule("pierce", RestrictionKind.PIERCING, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build()));
        add(r, 74115234L, spiritEquip(on("gain", TRIGGER).recoversLp(DamageThreat.CONTROLLER).allowedInDamageStep()
                .when((ctx, e) -> killed(ctx, e, ctx.equippedMonster(ctx.source())) != null)
                .resolve(ctx -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    CardInstance v = m == null ? null : lastVictim(ctx, m);
                    if (v != null) ctx.gainLifePoints(ctx.controller(), Math.max(0, v.data.monster().atk()));
                }).build()));
        add(r, 1200843L, List.of(spiritActivation(), LobScripts.equipOnlyTo((ctx, c) -> spirit(c)),
                rule("stay", RestrictionKind.SPIRITS_STAY, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                rule("shield", RestrictionKind.DESTROYED_INSTEAD_IN_BATTLE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build()));

        // Geartown — les « Ancient Gear » demandent 1 Sacrifice de moins ; détruite : en Invoque un.
        add(r, 37694547L,
                on("activate", CARD_ACTIVATION),
                rule("fewer", RestrictionKind.ONE_FEWER_TRIBUTE, (ctx, c) -> is(c, "Ancient Gear")),
                on("rebuild", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !gears(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = gears(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean deck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            if (deck) ctx.shuffleDeck(ctx.controller());
                        }));

        // Power Filter — personne n'Invoque Spécialement un monstre de 1000 ATK ou moins.
        add(r, 19844995L, on("activate", CARD_ACTIVATION),
                rule("filter", RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                        (ctx, c) -> up(ctx.source()) && c.data.isMonster() && c.data.monster().atk() <= 1000));

        // Lightsworn Sabre — +700 ATK à un « Lightsworn » ; milled : s'équipe à un Lightsworn que vous contrôlez.
        add(r, 30502181L, List.of(MrdScripts.equipActivation((ctx, c) -> c.isFaceUp() && is(c, "Lightsworn"), 700, 0),
                LobScripts.equipOnlyTo((ctx, c) -> is(c, "Lightsworn")),
                on("milled", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.DECK
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> ownMonster(ctx, c) && is(c, "Lightsworn")))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.source().zone() == ZoneType.GRAVEYARD)
                                ctx.equip(ctx.source(), ctx.target(0), 700, 0);
                        }).build()));

        // Unstable Evolution — ATK d'origine 2400 si vos LP sont plus bas, 1000 s'ils sont plus hauts.
        add(r, 62991886L, List.of(MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                on("evolve", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), ctx -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    int mine = me(ctx).lifePoints(), theirs = foe(ctx).lifePoints();
                    return m == null || mine == theirs ? 0 : (mine < theirs ? 2400 : 1000) - ctx.originalAtk(m);
                }, ctx -> 0).build()));

        // Recycling Batteries — récupère 2 monstres Tonnerre de 1500 ATK ou moins.
        add(r, 99995595L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && ctx.race(c) == MonsterRace.THUNDER && c.data.monster().atk() <= 1500))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));

        // Book of Eclipse — tous les monstres face verso ; à la End Phase, ceux de l'adversaire se retournent et il pioche.
        add(r, 35480699L,
                on("activate", CARD_ACTIVATION).drawsCards()
                        .condition(ctx -> fieldMonsters(ctx).stream().anyMatch(CardInstance::isFaceUp))
                        .resolve(ctx -> {
                            for (CardInstance c : fieldMonsters(ctx))
                                if (c.isFaceUp()) ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE);
                            ctx.atEndPhase(c2 -> {
                                var down = foe(c2).monsters().stream().filter(c -> !c.isFaceUp()).toList();
                                down.forEach(c -> c2.changePosition(c, BattlePosition.FACE_UP_DEFENSE));
                                if (!down.isEmpty()) c2.draw(c2.opponent(), down.size());
                            });
                        }));
    }

    private static CardInstance psychicNormalSummon(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != com.ygocraft.engine.summon.SummonType.NORMAL
                && s.type() != com.ygocraft.engine.summon.SummonType.TRIBUTE) return null;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && monsterUp(m) && ctx.race(m) == MonsterRace.PSYCHIC ? m : null;
    }

    private static List<CardInstance> teleportable(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream())
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC && c.data.monster().levelAtMost(3) && ctx.canBeSpecialSummoned(c))
                .toList();
    }

    private static List<CardInstance> gears(EffectContext ctx) {
        return java.util.stream.Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard()).flatMap(List::stream)
                .filter(c -> is(c, "Ancient Gear") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static EffectDefinition spiritActivation() {
        return MrdScripts.equipActivation((ctx, c) -> c.isFaceUp() && spirit(c), 0, 0);
    }

    private static List<EffectDefinition> spiritEquip(EffectDefinition effect) {
        return List.of(spiritActivation(), LobScripts.equipOnlyTo((ctx, c) -> spirit(c)), effect,
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m != null) ctx.setCardCounter(ctx.source(), HOLDER, m.uid + 1);
                }).build(),
                on("home", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved mv && mv.from() == ZoneType.MONSTER_ZONE && mv.to() == ZoneType.HAND
                                && ctx.previousCardCounter(ctx.source(), HOLDER) == mv.uid() + 1 && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build());
    }
}
