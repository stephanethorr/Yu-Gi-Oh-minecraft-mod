package com.ygocraft.cards.jotl;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Judgment of the Light, lot D. */
final class JotlScriptsD {
    private JotlScriptsD() {}

    static void register(CardScriptRegistry r) {
        monsters(r);
        xyzAndSynchro(r);
        spellsTraps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Schwarzschild Limit Dragon — If your opponent controls a monster with 2000 or more ATK, you can Special Summon
        // this card (from your hand).
        add(r, 6930746L, on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.opponent())
                .monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.effectiveAtk(c) >= 2000)));

        // Maiden with Eyes of Blue — 1 effet par tour (clé partagée « eyes# »), une seule fois.
        add(r, 88241506L,
                on("eyes#target", EffectType.QUICK).hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null
                                && ctx.respondingTo().targetUids().contains(ctx.source().uid)
                                && room(ctx) && !blueEyes(ctx).isEmpty())
                        .resolve(ctx -> summonBlueEyes(ctx, 1)),
                on("eyes#attack", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && up(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (!ctx.negateAttack() || !up(me)) return;
                            ctx.changePosition(me, me.position() == BattlePosition.FACE_UP_ATTACK
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                            ctx.andThen(next -> summonBlueEyes(next, 0));
                        }));

        // Fishborg Archer — depuis le Cimetière, sans monstre chez vous.
        add(r, 62023839L, on("grave_volley", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isMonster() && c.data.monster().attribute() == Attribute.WATER).toList(), 1,
                        (ctx, l) -> l.forEach(ctx::discard)))
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD || !room(ctx)
                            || !ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()))) return;
                    ctx.atStartOfBattlePhase(c2 -> c2.destroyAll(c2.state().player(c2.controller()).monsters().stream()
                            .filter(m -> !m.isFaceUp() || !c2.hasAttribute(m, Attribute.WATER)).toList()));
                }));

        // Rider of the Storm Winds — équipe un Dragon Normal depuis la main ou le Terrain.
        CardFilter vanillaDragon = (ctx, c) -> up(c) && c.controller() == ctx.controller() && c != ctx.source()
                && ctx.race(c) == MonsterRace.DRAGON && c.isNormalMonster();
        add(r, 14235211L,
                rider("ride", vanillaDragon).condition(ctx -> up(ctx.source())),
                rider("ride_hand", vanillaDragon).fromHand().condition(ctx -> ctx.source().zone() == ZoneType.HAND),
                on("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("substitute", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_INSTEAD,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source())));

        // Spell Recycler — quand un monstre adverse attaque : depuis le Cimetière.
        add(r, 45118716L, on("recycle", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD || !(e instanceof DuelEvent.AttackDeclared a)) return false;
                    CardInstance attacker = ctx.state().card(a.attackerUid());
                    return attacker != null && attacker.controller() == ctx.opponent();
                })
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isSpell()))
                .resolve(ctx -> {
                    var deck = ctx.state().player(ctx.controller()).deck();
                    if (deck.isEmpty()) return;
                    CardInstance top = deck.getFirst();
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                    CardInstance t = ctx.target(0);
                    if (top.zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t)) ctx.sendToDeckBottom(t);
                }));

        // Coach Soldier Wolfbark — ressuscite un Bête-Guerrier FEU de Niveau 4, effets annulés.
        CardFilter fireWarrior = Filters.monsterInGraveyard().and(Filters.ownedByYou()).and((ctx, c) ->
                ctx.race(c) == MonsterRace.BEAST_WARRIOR && ctx.hasAttribute(c, Attribute.FIRE) && ctx.level(c) == 4
                        && ctx.canBeSpecialSummoned(c));
        add(r, 3534077L, on("wolf_call", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && room(ctx))
                .target(Targeting.exactly(1, fireWarrior))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx) && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                        ctx.negateEffects(t);
                }));

        // Archfiend Cavalry — détruite par un effet depuis le Terrain.
        add(r, 92039899L, on("cav_charge", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && !d.byBattle()
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> Filters.isArchetype(c, "Archfiend") && !Filters.nameOf(c).equals("Archfiend Cavalry")
                                && ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    int life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c == t && c.incarnation() == life);
                }));

        // Tour Bus To Forbidden Realms
        CardFilter otherFiend = (ctx, c) -> c.data.isMonster() && c.data.monster().race() == MonsterRace.FIEND
                && c.data.monster().attribute() != Attribute.DARK && c.data.monster().attribute() != Attribute.LIGHT;
        add(r, 89732524L, on("flip", EffectType.FLIP)
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(c -> otherFiend.test(ctx, c)).toList();
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));
    }

    private static void xyzAndSynchro(CardScriptRegistry r) {
        // Googly-Eyes Drum Dragon
        CardFilter robot = (ctx, c) -> c.data.isMonster() && Filters.isArchetype(c, "Super Defense Robot")
                && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller();
        add(r, 77799846L,
                on("drum", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 1000, 0, ctx.state().turnPlayer() == ctx.controller()
                                    ? EffectContext.Until.END_OF_NEXT_TURN : EffectContext.Until.END_OF_TURN);
                        }),
                on("rebuild", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.materialsWhenItLeftTheField(ctx.source()) > 0)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> !ctx.canBanishFromGraveyard() ? List.<CardInstance>of()
                                : ctx.state().player(ctx.controller()).graveyard().stream()
                                .filter(c -> robot.test(ctx, c)).toList(), 1, (ctx, l) -> l.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.GRAVEYARD || !room(ctx)
                                    || !ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) return;
                            ctx.andThen(next -> {
                                List<CardInstance> spare = next.state().player(next.controller()).graveyard().stream()
                                        .filter(c -> robot.test(next, c)).toList();
                                next.select("ygocraft.select.material", spare, 0, 1).forEach(c -> { next.then(); next.attachMaterial(c, me); });
                            });
                        }));

        // Starliege Lord Galaxion — 1 Matériel : Galaxy-Eyes de la main ; 2 : du Deck.
        add(r, 40390147L, galaxion("align#hand", 1, ZoneType.HAND), galaxion("align#deck", 2, ZoneType.DECK));

        // Ice Princess Zereort — ATK à 0.
        add(r, 13183454L, on("zereort_zero", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.effectiveAtk(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.setFinalAtk(t, 0);
                }));

        // Mist Bird Clausolas — ATK 0 puis effets annulés jusqu'à la fin du tour.
        add(r, 15240238L, on("mist", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.effectiveAtk(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || ctx.effectiveAtk(t) <= 0) return;
                    ctx.setFinalAtkThisTurn(t, 0);
                    int life = t.incarnation();
                    if (ctx.effectiveAtk(t) == 0)
                        ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c == t && c.incarnation() == life);
                }));

        // Azure-Eyes Silver Dragon
        add(r, 40908371L,
                on("shine", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .resolve(ctx -> {
                            var mine = ctx.state().player(ctx.controller()).monsters().stream()
                                    .filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.DRAGON)
                                    .map(c -> c.uid + ":" + c.incarnation()).toList();
                            CardFilter these = (c2, c) -> mine.contains(c.uid + ":" + c.incarnation());
                            int last = ctx.state().turnNumber() + 1;
                            ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_TARGETED, these, last);
                            ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, these, last);
                        }),
                on("azure_recall", EffectType.TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller())
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> c.isNormalMonster() && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    private static void spellsTraps(CardScriptRegistry r) {
        // Dragon Shrine
        CardFilter dragon = (ctx, c) -> c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON;
        add(r, 41620959L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> !dragonsInDeck(ctx, dragon).isEmpty())
                .resolve(ctx -> {
                    CardInstance first = sendDragon(ctx, dragon);
                    if (first == null) return;
                    if (first.zone() == ZoneType.GRAVEYARD && first.isNormalMonster() && ctx.race(first) == MonsterRace.DRAGON)
                        ctx.andThen(next -> {
                            List<CardInstance> more = dragonsInDeck(next, dragon);
                            next.select("ygocraft.select.send_to_gy", more, 0, 1).forEach(c -> { next.then(); next.sendToGraveyard(c); });
                            next.shuffleDeck(next.controller());
                        });
                    else ctx.shuffleDeck(ctx.controller());
                }));

        // Castle of Dragon Souls
        CardFilter banishedDragon = (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                && c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c);
        add(r, 13513663L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().condition(ctx -> alone(ctx) && ctx.damageNotYetCalculated()),
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, Filters.self()),
                on("soul", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.damageNotYetCalculated())
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> !ctx.canBanishFromGraveyard() ? List.<CardInstance>of()
                                : ctx.state().player(ctx.controller()).graveyard().stream()
                                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON).toList(), 1,
                                (ctx, l) -> l.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && up(t))
                                ctx.modifyStatsUntil(t, 700, 0, EffectContext.Until.END_OF_TURN);
                        }),
                on("revive_banished", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(JotlScriptsD::room)
                        .target(Targeting.exactly(1, banishedDragon))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Dragon Shield
        CardFilter holder = (ctx, c) -> c == ctx.equippedMonster(ctx.source());
        r.register(SimpleScript.of(63300440L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.race(MonsterRace.DRAGON))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t) && ctx.race(t) == MonsterRace.DRAGON) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                on("battle", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, holder).build(),
                on("effects", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, holder).build(),
                on("no_damage", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_BATTLE_DAMAGE_EITHER_PLAYER_IN_ITS_BATTLES, holder).build(),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(Filters.race(MonsterRace.DRAGON))));

        // Sargasso Lighthouse
        add(r, 37511832L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().source().data.isSpell()
                                && ctx.wouldInflictDamage(ctx.respondingTo(), ctx.controller()))
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateDamage(ctx.respondingTo(), ctx.controller()); }),
                on("shelter", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_EFFECT_DAMAGE_FROM_WHILE_IN_GRAVEYARD,
                        (ctx, c) -> c.data.name().equals("Sargasso the D.D. Battlefield")),
                on("beacon", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> !sargasso(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = sargasso(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(found.getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Moon Dance Ritual
        CardFilter allMonsters = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && moonHolder(ctx) != null;
        add(r, 14005031L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.isMonster() && c.data.monster().isXyz()
                                && ctx.hasAttribute(c, Attribute.WIND) && ctx.overlayCount(c) == 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!up(ctx.source()) || !ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.setCardCounter(ctx.source(), "moon_uid", t.uid + 1);
                            ctx.setCardCounter(ctx.source(), "moon_inc", t.incarnation() + 1);
                            ctx.setCardCounter(ctx.source(), "moon_turn", ctx.state().turnNumber());
                        }),
                on("negate", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATES_EFFECTS, allMonsters),
                on("tied", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS,
                        (ctx, c) -> ctx.cardCounter(ctx.source(), "moon_uid") == 0 || moonHolder(ctx) != null),
                on("attach", EffectType.TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.cardCounter(ctx.source(), "moon_turn") == ctx.state().turnNumber() && moonHolder(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance t = moonHolder(ctx);
                            if (up(ctx.source()) && t != null) ctx.attachMaterial(ctx.source(), t);
                        }));

        // Black and White Wave
        add(r, 31677606L, on("activate", EffectType.CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.canBanish() && !ctx.state().player(ctx.controller()).deck().isEmpty()
                        && ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && c.data.monster() != null && c.data.monster().isXyz()
                        && c.overlayUnits().stream().anyMatch(u -> u.data.monster() != null && u.data.monster().frame() == MonsterFrame.SYNCHRO)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.banish(t);
                    CardInstance now = ctx.state().card(t.uid);
                    if (now != null && now.zone() != ZoneType.BANISHED) return;
                    ctx.then();
                    ctx.draw(ctx.controller(), 1);
                }));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder rider(String key, CardFilter vanillaDragon) {
        return on(key, EffectType.IGNITION).target(Targeting.exactly(1, vanillaDragon))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), t = ctx.target(0);
                    if (me.zone() != ZoneType.HAND && !up(me)) return;
                    if (ctx.isStillValidTarget(t) && vanillaDragon.test(ctx, t) && ctx.equipMonster(me, t)) return;
                    ctx.sendToGraveyard(me);
                });
    }

    private static EffectDefinition.Builder galaxion(String key, int cost, ZoneType from) {
        return on(key, EffectType.IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && room(ctx) && !galaxyEyes(ctx, from).isEmpty())
                .cost(Cost.detach(cost))
                .resolve(ctx -> {
                    List<CardInstance> found = galaxyEyes(ctx, from);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                    if (from == ZoneType.DECK) ctx.shuffleDeck(ctx.controller());
                });
    }

    private static List<CardInstance> galaxyEyes(EffectContext ctx, ZoneType from) {
        var p = ctx.state().player(ctx.controller());
        return (from == ZoneType.HAND ? p.hand() : p.deck()).stream()
                .filter(c -> c.data.name().equals("Galaxy-Eyes Photon Dragon") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> blueEyes(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        List<CardInstance> all = new ArrayList<>(p.hand());
        all.addAll(p.deck());
        all.addAll(p.graveyard());
        return all.stream().filter(c -> Filters.nameOf(c).equals("Blue-Eyes White Dragon") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void summonBlueEyes(EffectContext ctx, int min) {
        List<CardInstance> found = blueEyes(ctx);
        if (found.isEmpty() || !room(ctx)) return;
        List<CardInstance> pick = ctx.select("ygocraft.select.special_summon", found, min, 1);
        if (pick.isEmpty()) return;
        CardInstance c = pick.getFirst();
        boolean fromDeck = c.zone() == ZoneType.DECK;
        if (min == 0) ctx.then();   // « you can then »
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    private static List<CardInstance> dragonsInDeck(EffectContext ctx, CardFilter dragon) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> dragon.test(ctx, c)).toList();
    }

    private static CardInstance sendDragon(EffectContext ctx, CardFilter dragon) {
        List<CardInstance> found = dragonsInDeck(ctx, dragon);
        if (found.isEmpty()) return null;
        CardInstance c = ctx.select("ygocraft.select.send_to_gy", found, 1, 1).getFirst();
        ctx.sendToGraveyard(c);
        return c;
    }

    private static List<CardInstance> sargasso(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.name().equals("Sargasso the D.D. Battlefield")).toList();
    }

    /** Monstre ciblé par Moon Dance Ritual, tant qu'il est sur le Terrain. */
    private static CardInstance moonHolder(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "moon_uid") - 1;
        CardInstance c = uid < 0 ? null : ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == ctx.cardCounter(ctx.source(), "moon_inc") - 1 ? c : null;
    }

    private static boolean alone(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream()
                .noneMatch(c -> c != ctx.source() && c.isFaceUp() && c.data.id() == ctx.source().data.id());
    }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean up(CardInstance c) { return c != null && c.zone().isOnField() && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
