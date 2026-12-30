package com.ygocraft.cards.ltgy;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Lord of the Tachyon Galaxy, lot C (+ Bite Bug, pack de la 5D's / Zexal). */
final class LtgyScriptsC {
    private LtgyScriptsC() {}

    static void register(CardScriptRegistry r) {
        fireFist(r);
        formations(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static boolean formation(CardInstance c) { return Filters.isArchetype(c, "Fire Formation"); }

    private static boolean fist(CardInstance c) { return Filters.isArchetype(c, "Fire Fist"); }

    private static boolean fistMonster(CardInstance c) { return c.data.isMonster() && fist(c); }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean freeBack(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0; }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(p).toList();
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    /** « Set 1 … directly from your Deck ». */
    private static void setFromDeck(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        List<CardInstance> found = deck(ctx, p);
        if (found.isEmpty() || !freeBack(ctx)) return;
        ctx.setFromHand(ctx.select("ygocraft.select.set_st_from_deck", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean flippedUp(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s) return s.uid() == ctx.source().uid && s.type() == SummonType.FLIP;
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    private static int battleKey(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        return ctx.state().turnNumber() * 100_000 + (a == null ? 0 : a.uid);
    }

    // ------------------------------------------------------------------ Brotherhood of the Fire Fist

    private static void fireFist(CardScriptRegistry r) {
        java.util.function.Predicate<CardInstance> trap = c -> formation(c) && c.data.isTrap();
        java.util.function.Predicate<CardInstance> spell = c -> formation(c) && c.data.isSpell();
        java.util.function.Predicate<CardInstance> spellTrap = c -> formation(c) && (c.data.isSpell() || c.data.isTrap());

        // Wolf : Piège posé ; si Invoqué par Flip, aussi une Magie (facultatif).
        card(r, 93294869L, on("howl", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when(LtgyScriptsC::flippedUp)
                .condition(ctx -> freeBack(ctx) && !deck(ctx, trap).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream().anyMatch(e ->
                        e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP) ? 1 : 0)))
                .resolve(ctx -> {
                    if (deck(ctx, trap).isEmpty() || !freeBack(ctx)) return;
                    setFromDeck(ctx, trap);
                    if (ctx.costValue() != 1) return;
                    ctx.andThen(next -> {
                        List<CardInstance> spells = deck(next, spell);
                        if (spells.isEmpty() || !freeBack(next)) return;
                        List<CardInstance> picked = next.select("ygocraft.select.set_st_from_deck", spells, 0, 1);
                        if (picked.isEmpty()) return;
                        next.setFromHand(picked.getFirst());
                        next.shuffleDeck(next.controller());
                    });
                }));

        // Leopard
        card(r, 39699564L, on("pounce", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && ctx.summonedThisTurn(ctx.source()) && freeBack(ctx)
                        && ctx.tributesAllowed() && !deck(ctx, spellTrap).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> fistMonster(c) && ctx.canBeTributed(c)).toList(), 1, (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                .resolve(ctx -> setFromDeck(ctx, spellTrap)));

        // Rhino : durant le calcul des dommages, une fois par combat.
        card(r, 66084673L, on("charge", EffectType.QUICK).allowedInDamageStep()
                .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && battler(ctx) != null
                        && ctx.cardCounter(ctx.source(), "rhino") != battleKey(ctx)
                        && !myFormations(ctx).isEmpty() && !rhinoFodder(ctx).isEmpty())
                .cost(Cost.sending(Cost.chooseSet("ygocraft.select.send_to_graveyard", ctx -> {
                            List<CardInstance> out = new ArrayList<>(myFormations(ctx));
                            out.addAll(rhinoFodder(ctx));
                            return out;
                        }, 2, ctx -> !myFormations(ctx).isEmpty() && !rhinoFodder(ctx).isEmpty(),
                        (ctx, l) -> l.stream().filter(c -> c.zone() == ZoneType.HAND).count() == 1,   // 1 de la main + 1 Formation
                        (ctx, l) -> {
                            ctx.setCardCounter(ctx.source(), "rhino", battleKey(ctx));
                            for (CardInstance c : l) if (c.zone() == ZoneType.HAND) ctx.setCostValue(ctx.originalAtk(c));
                            l.forEach(ctx::sendToGraveyard);
                        })))
                .resolve(ctx -> {
                    CardInstance b = battler(ctx);
                    if (b != null) ctx.modifyStatsUntil(b, ctx.costValue(), 0, EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                }));

        // Buffalo : depuis le Cimetière, envoie 2 cartes (main / Terrain face recto).
        card(r, 92572371L, on("grave_stampede", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.sending(Cost.chooseSet("ygocraft.select.send_to_graveyard", LtgyScriptsC::buffaloFuel, 2,
                        ctx -> {
                            List<CardInstance> fuel = buffaloFuel(ctx);
                            return fuel.size() >= 2 && (room(ctx) || fuel.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE));
                        },
                        (ctx, l) -> room(ctx) || l.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE),
                        (ctx, l) -> l.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(me))
                        ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me));
                }));

        // Cardinal (Xyz) : 2 de vos « Fire Fist » / « Fire Formation » + 2 cartes adverses, mélangées dans les Decks.
        CardFilter mine = (ctx, c) -> side(ctx, c, ctx.controller()) && (fist(c) || formation(c));
        CardFilter theirs = (ctx, c) -> side(ctx, c, ctx.opponent());
        card(r, 58504745L, on("recall", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> monsterUp(ctx.source())
                        && ctx.state().allCards().stream().filter(c -> theirs.test(ctx, c) && ctx.canBeTargeted(c)).count() >= 2
                        && ctx.state().allCards().stream().filter(c -> mine.test(ctx, c) && ctx.canBeTargeted(c)).count()
                        + ctx.source().overlayUnits().stream().filter(c -> fist(c) || formation(c)).count() >= 2)   // détachées : ciblables
                .cost(Cost.detach(2))
                .target(Targeting.exactly(4, mine.or(theirs)).withSetRule((ctx, s) -> s.stream().filter(c -> mine.test(ctx, c)).count() == 2
                        && s.stream().filter(c -> theirs.test(ctx, c)).count() == 2).chosenAfterCost())
                .resolve(ctx -> {
                    for (CardInstance c : ctx.targets()) if (ctx.isStillValidTarget(c)) ctx.shuffleIntoDeckOf(c, c.owner);
                }));

        // Coyote
        card(r, 49785720L, on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx ->
                ctx.state().player(ctx.controller()).monsters().isEmpty() && !myFormations(ctx).isEmpty()));
    }

    /** Carte « sur le Terrain face recto ou au Cimetière » de ce joueur. */
    private static boolean side(EffectContext ctx, CardInstance c, int p) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == p || up(c) && c.controller() == p;
    }

    /** « Fire Formation » Magies/Pièges face recto que vous contrôlez. */
    private static List<CardInstance> myFormations(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(ctx.controller()).spellTraps());
        CardInstance field = ctx.state().player(ctx.controller()).fieldZone();
        if (field != null) out.add(field);
        out.removeIf(c -> !c.isFaceUp() || !formation(c));
        return out;
    }

    private static List<CardInstance> rhinoFodder(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> fistMonster(c) && ctx.originalAtk(c) > 0).toList();
    }

    /** Le monstre « Fire Fist » que vous contrôlez qui attaque ou est attaqué. */
    private static CardInstance battler(EffectContext ctx) {
        for (CardInstance c : new CardInstance[]{ctx.attacker(), ctx.attackTarget()})
            if (c != null && monsterUp(c) && c.controller() == ctx.controller() && fistMonster(c) && monsterUp(ctx.source())) return c;
        return null;
    }

    private static List<CardInstance> buffaloFuel(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(ctx.controller()).hand());
        out.addAll(ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).toList());
        ctx.state().player(ctx.controller()).spellTraps().stream().filter(CardInstance::isFaceUp).forEach(out::add);
        out.removeIf(c -> !fist(c) && !formation(c) || c == ctx.source());
        return out;
    }

    // ------------------------------------------------------------------ Fire Formation

    /** La carte Posée visée, distinguée d'elle-même revenue sur le Terrain. */
    private static int seal(CardInstance c) { return c.uid * 1000 + c.incarnation() % 1000 + 1; }

    private static void formations(CardScriptRegistry r) {
        CardFilter beast = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.BEAST_WARRIOR;

        // Gyokkou : cible 1 Magie/Piège Posée adverse ; elle ne peut ni répondre ni être activée tant que Gyokkou est là.
        card(r, 19059929L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .restriction(RestrictionKind.TARGETS_CANNOT_RESPOND, (ctx, c) -> false)
                        .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                                && !c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && !t.isFaceUp())
                                ctx.setCardCounter(ctx.source(), "gyokkou", seal(t));
                        }),
                on("seal", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ACTIVATED,
                        (ctx, c) -> up(ctx.source()) && !c.isFaceUp() && c.zone().isOnField() && ctx.cardCounter(ctx.source(), "gyokkou") == seal(c)),
                on("rally", EffectType.CONTINUOUS).aura(new EffectParts.StatAura(beast, 100, 0)));

        // Kaiyo : perçant ce tour (même si elle part), +300 ATK.
        card(r, 33665663L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                        .condition(EffectContext::damageNotYetCalculated)
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            int me = ctx.controller();
                            ctx.restrictThisTurn(RestrictionKind.PIERCING,
                                    (c2, c) -> monsterUp(c) && c.controller() == me && c2.race(c) == MonsterRace.BEAST_WARRIOR);
                        }),
                on("rally", EffectType.CONTINUOUS).aura(new EffectParts.StatAura(beast, 300, 0)));
    }

    // ------------------------------------------------------------------ autres

    private static boolean king(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Fire King"); }

    private static List<CardInstance> avatars(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && Filters.isArchetype(c, "Fire King Avatar") && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> whales(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER) && ctx.level(c) == 3 && ctx.canBeSpecialSummoned(c));
    }

    /** Monstres détruits et envoyés depuis votre Terrain à votre Cimetière dans ce lot d'événements. */
    private static List<CardInstance> drowned(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.CardDestroyed d) {
                CardInstance c = ctx.state().card(d.uid());
                if (c != null && c.data.isMonster() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && !out.contains(c)) out.add(c);
            }
        return out;
    }

    private static boolean waterDrowned(EffectContext ctx) {
        return drowned(ctx).stream().anyMatch(c -> ctx.wasFaceUpWhenItLeftTheField(c) && ctx.wasWaterWhenItLeftTheField(c)
                && ctx.hasAttribute(c, Attribute.WATER));
    }

    private static boolean reborn(EffectContext ctx, List<CardInstance> dead) {
        int free = 5 - ctx.state().player(ctx.controller()).monsters().size();
        return !dead.isEmpty() && free >= dead.size() && dead.stream().allMatch(ctx::canBeSpecialSummoned);
    }

    private static void others(CardScriptRegistry r) {
        // Fire King Avatar Garunix
        card(r, 54149433L,
                on("leap", EffectType.TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle() || ctx.source().zone() != ZoneType.HAND
                                    || ctx.state().damageTiming() != null) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c != ctx.source() && king(c) && ctx.wasFaceUpWhenItLeftTheField(c)
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                        })
                        .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(me))
                                ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me));
                        }),
                on("rebirth", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance me = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && me.zone() == ZoneType.GRAVEYARD
                                    && ctx.controllerWhenItLeftTheField(me) == me.owner && ctx.destroyedBy(me) != me.owner;
                        })
                        .condition(ctx -> room(ctx) && !avatars(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = avatars(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Torrential Reborn
        card(r, 7092142L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT).allowedInDamageStep()
                .condition(ctx -> waterDrowned(ctx) && reborn(ctx, drowned(ctx)))
                .cost(Cost.of(ctx -> true, ctx -> {
                    List<CardInstance> dead = drowned(ctx);
                    for (int i = 0; i < dead.size(); i++) ctx.setCardCounter(ctx.source(), "drowned" + i, dead.get(i).uid + 1);
                    ctx.setCostValue(dead.size());
                }))
                .resolve(ctx -> {
                    List<CardInstance> dead = new ArrayList<>();
                    for (int i = 0; i < ctx.costValue(); i++) {
                        CardInstance c = ctx.state().card(ctx.cardCounter(ctx.source(), "drowned" + i) - 1);
                        if (c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()) dead.add(c);
                    }
                    if (!reborn(ctx, dead)) return;
                    List<BattlePosition> positions = dead.stream().map(ctx::choosePosition).toList();
                    int done = 0;
                    for (int i = 0; i < dead.size(); i++) if (ctx.specialSummon(dead.get(i), ctx.controller(), positions.get(i))) done++;
                    if (done > 0) ctx.inflictDamage(ctx.opponent(), 500 * done);
                }));

        // Xyz Revenge
        card(r, 10275411L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> room(ctx) && ctx.state().player(ctx.opponent()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && ctx.overlayCount(c) > 0))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().isXyz() && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    ctx.andThen(next -> {
                        CardInstance back = next.state().card(t.uid);
                        List<CardInstance> units = next.state().player(next.opponent()).monsters().stream()
                                .flatMap(m -> m.overlayUnits().stream()).toList();
                        if (back == null || back.zone() != ZoneType.MONSTER_ZONE || units.isEmpty()) return;
                        next.moveMaterial(back, next.select("ygocraft.select.detach_from_opponent", units, 1, 1).getFirst());
                    });
                }));

        // Aurora Wing
        card(r, 70089580L, on("aurora", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(me))
                        ctx.specialSummon(me, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }));

        // Big Whale
        card(r, 18322364L, on("surface", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                .condition(ctx -> monsterUp(ctx.source()) && ctx.tributesAllowed() && ctx.canBeTributed(ctx.source())
                        && ctx.state().player(ctx.controller()).monsters().size() <= 3 && whales(ctx).size() >= 3)
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    List<CardInstance> found = whales(ctx);
                    if (found.size() < 3 || ctx.state().player(ctx.controller()).monsters().size() > 2) return;
                    List<CardInstance> picked = ctx.select("ygocraft.select.special_summon", found, 3, 3);
                    List<BattlePosition> positions = picked.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < picked.size(); i++)
                        if (ctx.specialSummon(picked.get(i), ctx.controller(), positions.get(i))) {
                            CardInstance c = ctx.state().card(picked.get(i).uid);
                            if (c != null) ctx.negateEffects(c);
                        }
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Bite Bug : procédure depuis la main ; si elle est utilisée, -300 ATK à un monstre adverse (obligatoire).
        card(r, 92142169L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && c.data.monster().isXyz())),
                on("bite", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.modifyStats(t, -300, 0);
                        }));
    }
}
