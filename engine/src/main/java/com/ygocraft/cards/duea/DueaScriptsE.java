package com.ygocraft.cards.duea;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** Duelist Alliance, lot E. */
final class DueaScriptsE {
    private DueaScriptsE() {}

    private static final String ABYSS = "Burning Abyss", UA = "U.A.", BALLOON = "shown_balloon";

    static void register(CardScriptRegistry r) {
        burningAbyss(r);
        ua(r);
        others(r);
    }

    // ------------------------------------------------------------------ Burning Abyss

    private static void burningAbyss(CardScriptRegistry r) {
        // Scarm
        add(r, 84764038L, abyssOnly(), abyssHandSummon("scarm#summon"),
                on("scarm#search", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> endPhase(e) && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardThisTurn(ctx.source()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !scarmTargets(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, scarmTargets(ctx))));
        // Graff
        add(r, 20758643L, abyssOnly(), abyssHandSummon("graff#summon"),
                on("graff#gy", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when(DueaScriptsE::sentToGy)
                        .condition(ctx -> room(ctx) && !graffTargets(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = graffTargets(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // Cir
        add(r, 57143342L, abyssOnly(), abyssHandSummon("cir#summon"),
                on("cir#gy", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when(DueaScriptsE::sentToGy)
                        .condition(DueaScriptsE::room)
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && abyssMonster(c)
                                && !Filters.hasName(c, "Cir, Malebranche of the Burning Abyss") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (room(ctx) && ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
        // Dante — le nombre de cartes envoyées fait partie du coût ; l'ATK compte celles arrivées au Cimetière.
        add(r, 83531441L,
                on("descent", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.declaring(Cost.detachAnd(1, ctx -> !me(ctx).deck().isEmpty() && ctx.canSendDeckToGraveyard(), ctx -> {
                            int before = me(ctx).graveyard().size();
                            ctx.sendTopOfDeckToGraveyard(ctx.controller(), ctx.costValue() + 1);
                            ctx.setCardCounter(ctx.source(), "dante_sent", me(ctx).graveyard().size() - before);
                        }), "ygocraft.select.mill_count", ctx -> List.of("ygocraft.option.mill_1", "ygocraft.option.mill_2", "ygocraft.option.mill_3")
                                .subList(0, Math.max(1, Math.min(3, me(ctx).deck().size())))))
                        .resolve(ctx -> {
                            int sent = ctx.cardCounter(ctx.source(), "dante_sent");
                            if (up(ctx.source()) && sent > 0)
                                ctx.modifyStatsUntil(ctx.source(), 500 * sent, 0, EffectContext.Until.END_OF_TURN);
                        }),
                rule("rest", RestrictionKind.DEFENSE_AFTER_ATTACKING, Filters.self()),
                on("guide", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when(DueaScriptsE::sentToGy)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && myGrave(ctx, c) && Filters.isArchetype(c, ABYSS)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }));
        // The Traveler and the Burning Abyss
        add(r, 20036055L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(DueaScriptsE::room)
                .target(new Targeting(1, 5, (ctx, c) -> myGrave(ctx, c) && abyssMonster(c) && ctx.sentToGraveyardThisTurn(c)
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE),
                        (ctx, chosen) -> chosen.size() <= freeZones(ctx)))
                .resolve(ctx -> {
                    List<CardInstance> ok = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (ok.size() > freeZones(ctx) && freeZones(ctx) > 0)
                        ok = ctx.select("ygocraft.select.special_summon", ok, freeZones(ctx), freeZones(ctx));
                    for (CardInstance c : ok) if (room(ctx)) ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }));
    }

    /** « If you control a monster that is not a "Burning Abyss" monster, destroy this card. » (face verso = pas « Burning Abyss ») */
    private static EffectDefinition.Builder abyssOnly() {
        return rule("abyss_only", RestrictionKind.DESTROYED_UNLESS,
                (ctx, self) -> me(ctx).monsters().stream().allMatch(c -> c.isFaceUp() && Filters.isArchetype(c, ABYSS)));
    }

    /** « If you control no Spell/Trap Cards: You can Special Summon this card from your hand. » */
    private static EffectDefinition.Builder abyssHandSummon(String key) {
        return on(key, EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && me(ctx).spellTraps().isEmpty()
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                });
    }

    private static boolean abyssMonster(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, ABYSS); }

    private static List<CardInstance> scarmTargets(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK) && ctx.race(c) == MonsterRace.FIEND
                && c.data.monster().level() == 3 && c.data.monster().hasLevel()
                && !Filters.hasName(c, "Scarm, Malebranche of the Burning Abyss")).toList();
    }

    private static List<CardInstance> graffTargets(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> abyssMonster(c) && !Filters.hasName(c, "Graff, Malebranche of the Burning Abyss")
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ U.A.

    private static void ua(CardScriptRegistry r) {
        CardFilter locked = (ctx, c) -> c.controller() != ctx.controller() && ctx.attacker() != null && ctx.attacker().uid == ctx.source().uid;
        // U.A. Mighty Slugger
        add(r, 56421754L, uaProcedure("U.A. Mighty Slugger"), uaReturns(), uaOnce(),
                rule("lock", RestrictionKind.CANNOT_BE_ACTIVATED, locked),
                rule("lock_monsters", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, locked));
        // U.A. Perfect Ace
        add(r, 82419869L, uaProcedure("U.A. Perfect Ace"), uaReturns(), uaOnce(),
                on("deny", EffectType.QUICK).oncePerTurn().allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() != ctx.controller() && ctx.respondingTo() != null)
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));
        // U.A. Stadium
        add(r, 19814508L, on("activate", EffectType.CARD_ACTIVATION),
                on("uast_search", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)
                                && uaOnMySide(ctx, s.uid()))
                        .condition(ctx -> !uaInDeck(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, uaInDeck(ctx))),
                on("uast_boost", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && uaOnMySide(ctx, s.uid()))
                        .resolve(ctx -> List.copyOf(me(ctx).monsters()).stream().filter(CardInstance::isFaceUp)
                                .forEach(m -> ctx.modifyStats(m, 500, 0))));
    }

    /** « You can Special Summon this card (from your hand) by returning 1 "U.A." monster you control to the hand, except "…". » */
    private static EffectDefinition.Builder uaProcedure(String name) {
        return on("procedure", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                && !ctx.usedOncePerDuel("procedure:" + ctx.source().data.id() + ":" + ctx.state().turnNumber())
                && up(mats.getFirst()) && mats.getFirst().controller() == ctx.controller()
                && Filters.isArchetype(mats.getFirst(), UA) && !Filters.hasName(mats.getFirst(), name));
    }

    private static EffectDefinition.Builder uaReturns() { return rule("returns", RestrictionKind.PROCEDURE_RETURNS_TO_HAND, Filters.self()); }

    private static EffectDefinition.Builder uaOnce() { return rule("once", RestrictionKind.PROCEDURE_ONCE_PER_TURN, Filters.self()); }

    private static boolean uaOnMySide(EffectContext ctx, int uid) {
        CardInstance m = ctx.state().card(uid);
        return m != null && up(m) && m.controller() == ctx.controller() && Filters.isArchetype(m, UA);
    }

    private static List<CardInstance> uaInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, UA)).toList();
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Gaia, the Polar Knight
        add(r, 14882493L,
                on("gaia_search", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !lightWarriors(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c != ctx.source() && ctx.hasAttribute(c, Attribute.DARK)).toList(), 1,
                                (ctx, l) -> ctx.tribute(l.getFirst())))
                        .resolve(ctx -> {
                            List<CardInstance> found = lightWarriors(ctx);
                            if (found.isEmpty()) return;
                            search(ctx, found);
                            if (!me(ctx).hand().isEmpty())
                                ctx.select("ygocraft.select.send_cost", List.copyOf(me(ctx).hand()), 1, 1).forEach(ctx::sendToGraveyard);
                        }),
                on("gaia_boost", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanishFromGraveyard())
                        .cost(Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> ctx.banishableGraveyardMonsters((x, c) -> x.hasAttribute(c, Attribute.LIGHT)), 1,
                                (ctx, l) -> ctx.banish(l.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(t) && ctx.isStillValidTarget(t)) ctx.modifyStatsUntil(t, 500, 0, EffectContext.Until.END_OF_NEXT_TURN);
                        }));
        // Number 58: Burner Visor — « either: » : une seule des deux par tour.
        add(r, 93108839L,
                on("visor#equip", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller() && c.data.monster().isXyz()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!up(ctx.source())) return;
                            if (ctx.isStillValidTarget(t) && up(t) && t.controller() == ctx.controller()) ctx.equipSelfTo(t);
                            else ctx.sendToGraveyard(ctx.source());
                        }),
                on("visor#unequip", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(ctx.source()) != null
                                && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && room(ctx))
                                ctx.unequipAndSummon(ctx.source(), BattlePosition.FACE_UP_ATTACK);
                        }),
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("visor_burn", EffectType.TRIGGER).optional().allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent()
                                && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(ctx.source()) != null
                                && d.sourceUid() == ctx.equippedMonster(ctx.source()).uid)
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.inflictDamage(ctx.opponent(), 500);
                        }));
        // Wightprince — le nom « Skull Servant » au Cimetière est lu par le moteur d'après le texte.
        add(r, 57473560L,
                on("procession", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when(DueaScriptsE::sentToGy)
                        .condition(ctx -> ctx.canSendDeckToGraveyard() && !named(ctx, "Skull Servant").isEmpty()
                                && !named(ctx, "The Lady in Wight").isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> servants = named(ctx, "Skull Servant"), ladies = named(ctx, "The Lady in Wight");
                            if (servants.isEmpty() || ladies.isEmpty()) return;
                            CardInstance a = ctx.select("ygocraft.select.send_cost", servants, 1, 1).getFirst();
                            CardInstance b = ctx.select("ygocraft.select.send_cost", ladies, 1, 1).getFirst();
                            boolean fromDeck = a.zone() == ZoneType.DECK || b.zone() == ZoneType.DECK;
                            ctx.sendToGraveyard(a);
                            ctx.sendToGraveyard(b);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }),
                on("grave_crown", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBanishFromGraveyard()
                                && !kings(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> me(ctx).graveyard().stream().filter(c -> c != ctx.source() && Filters.hasName(c, "Skull Servant")).toList(), 2,
                                (ctx, l) -> {
                                    l.forEach(ctx::banish);
                                    ctx.banish(ctx.source());
                                }))
                        .resolve(ctx -> {
                            List<CardInstance> found = kings(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // Batteryman 9-Volt
        add(r, 60549248L,
                on("volt_search", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .condition(ctx -> !batteries(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = batteries(ctx);
                            if (found.isEmpty()) return;
                            search(ctx, found);
                            CardInstance self = ctx.source();
                            if (up(self)) {
                                ctx.setFinalAtk(self, 2 * ctx.originalAtk(self));
                                ctx.setFinalDef(self, 2 * ctx.originalDef(self));
                            }
                        }),
                on("drained", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> endPhase(e) && up(ctx.source()) && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }));
        // Wonder Balloons
        add(r, 78574395L, on("activate", EffectType.CARD_ACTIVATION),
                on("inflate", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && !me(ctx).hand().isEmpty())
                        .cost(Cost.chooseUpTo("ygocraft.select.send_cost", ctx -> List.copyOf(me(ctx).hand()), ctx -> me(ctx).hand().size(),
                                (ctx, l) -> {
                                    l.forEach(ctx::sendToGraveyard);
                                    ctx.setCardCounter(ctx.source(), "balloon_sent", l.size());
                                }))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                                ctx.setCardCounter(ctx.source(), BALLOON,
                                        ctx.cardCounter(ctx.source(), BALLOON) + ctx.cardCounter(ctx.source(), "balloon_sent"));
                        }),
                on("squeeze", EffectType.CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() != ctx.controller(),
                        ctx -> -300 * ctx.cardCounter(ctx.source(), BALLOON), ctx -> 0));
        // Feast of the Wild LV5
        add(r, 55416843L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx) && !warriors(ctx).isEmpty())
                .resolve(ctx -> {
                    int max = Math.min(2, freeZones(ctx));
                    List<CardInstance> found = warriors(ctx);
                    if (max <= 0 || found.isEmpty()) return;
                    for (CardInstance c : ctx.select("ygocraft.select.special_summon", found, 1, Math.min(max, found.size()))) {
                        if (!room(ctx) || !ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) continue;
                        CardInstance m = ctx.state().card(c.uid);
                        ctx.negateEffects(m);
                        int life = m.incarnation();
                        ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, x) -> x == m && x.incarnation() == life);
                    }
                }));
        // Chain Dispel — l'activation d'une Carte Magie/Piège seulement (pas les effets d'une carte déjà face recto).
        add(r, 3171055L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().effect().type() == EffectType.CARD_ACTIVATION
                        && (ctx.respondingTo().source().data.isSpell() || ctx.respondingTo().source().data.isTrap()))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) return;
                    String name = Filters.nameOf(link.source());
                    ctx.state().player(link.controller()).deck().stream().filter(c -> Filters.hasName(c, name)).toList()
                            .forEach(ctx::destroyAnywhere);
                    ctx.shuffleDeck(link.controller());
                }));
    }

    private static List<CardInstance> lightWarriors(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)
                && ctx.race(c) == MonsterRace.WARRIOR && c.data.monster().hasLevel() && c.data.monster().level() == 4).toList();
    }

    private static List<CardInstance> named(EffectContext ctx, String name) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream())
                .filter(c -> Filters.hasName(c, name)).toList();
    }

    private static List<CardInstance> kings(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "King of the Skull Servants") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> batteries(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Batteryman")).toList();
    }

    private static List<CardInstance> warriors(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR && c.data.monster().hasLevel()
                        && c.data.monster().level() == 5 && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ aides

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static int freeZones(EffectContext ctx) {
        int n = 0;
        for (int i = 0; i < PlayerState.MONSTER_ZONES; i++) if (me(ctx).monsterZoneUsable(i)) n++;
        return room(ctx) ? n : 0;
    }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean endPhase(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null;
    }

    private static boolean sentToGy(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(c -> {
            ctx.returnToHand(c);
            ctx.reveal(c);
        });
        ctx.shuffleDeck(ctx.controller());
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
