package com.ygocraft.cards.nech;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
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

import java.util.List;
import java.util.stream.Stream;

/** The New Challengers, lot F. */
final class NechScriptsF {
    private NechScriptsF() {}

    private static final String ABYSS = "Burning Abyss", UA = "U.A.", BAMBOO = "Bamboo Sword", UTOPIA = "Utopia";

    static void register(CardScriptRegistry r) {
        burningAbyss(r);
        ua(r);
        xyz(r);
        others(r);
    }

    // ------------------------------------------------------------------ Burning Abyss

    private static void burningAbyss(CardScriptRegistry r) {
        // Rubic
        add(r, 734741L, abyssOnly(), abyssHandSummon("rubic#summon"),
                rule("abyss_synchro", RestrictionKind.SYNCHRO_MATERIAL_ONLY_FOR, (ctx, c) -> Filters.isArchetype(c, ABYSS)));
        // Alich : les 2 effets partagent une limite (groupe « alich »)
        add(r, 47728740L, abyssOnly(), abyssHandSummon("alich#summon"),
                on("alich#gy", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .when(NechScriptsF::sentToGy)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }));
        // Calcab
        add(r, 73213494L, abyssOnly(), abyssHandSummon("calcab#summon"),
                on("calcab#gy", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when(NechScriptsF::sentToGy)
                        .target(Targeting.exactly(1, (ctx, c) -> setSpellTrap(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.returnToHand(t);
                        }));
        // Virgil
        add(r, 601193L, rule("unique", RestrictionKind.UNIQUE_FACE_UP, Filters.self()),
                on("virgil_recycle", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.discard_cost",
                                ctx -> me(ctx).hand().stream().filter(c -> Filters.isArchetype(c, ABYSS)).toList(), 1,
                                (ctx, l) -> ctx.discard(l.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()
                                || c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                        }),
                on("virgil_draw", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .condition(ctx -> !me(ctx).deck().isEmpty())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));
        // Fire Lake
        add(r, 36006208L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .destroysSpellTraps(ctx -> true)
                .threatensMonsters()
                .cost(Cost.sending(Cost.chooseSet("ygocraft.select.send_abyss_two", NechScriptsF::abyssToSend, 2,
                        ctx -> abyssPairExists(ctx), (ctx, chosen) -> leavesTarget(ctx, chosen),
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .target(new Targeting(1, 3, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));
    }

    private static List<CardInstance> abyssToSend(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && Filters.isArchetype(c, ABYSS)).toList();
    }

    /** Le coût doit laisser au moins une carte à cibler (les Équipements des 2 monstres envoyés partent avec eux). */
    private static boolean leavesTarget(EffectContext ctx, List<CardInstance> sent) {
        return Stream.of(ctx.controller(), ctx.opponent()).map(p -> ctx.state().player(p))
                .flatMap(p -> Stream.of(p.monsters(), p.spellTraps(), p.fieldZone() == null ? List.<CardInstance>of() : List.of(p.fieldZone()))
                        .flatMap(List::stream))
                .anyMatch(c -> c != ctx.source() && !sent.contains(c)
                        && sent.stream().noneMatch(m -> Integer.valueOf(m.uid).equals(c.equippedToUid())));
    }

    private static boolean abyssPairExists(EffectContext ctx) {
        List<CardInstance> found = abyssToSend(ctx);
        for (int i = 0; i < found.size(); i++)
            for (int j = i + 1; j < found.size(); j++)
                if (leavesTarget(ctx, List.of(found.get(i), found.get(j)))) return true;
        return false;
    }

    /** « If you control a monster that is not a "Burning Abyss" monster, destroy this card. » */
    private static EffectDefinition.Builder abyssOnly() {
        return rule("abyss_only", RestrictionKind.DESTROYED_UNLESS,
                (ctx, self) -> me(ctx).monsters().stream().allMatch(c -> c.isFaceUp() && Filters.isArchetype(c, ABYSS)));
    }

    /** « If you control no Spell/Trap Cards: You can Special Summon this card from your hand. » */
    private static EffectDefinition.Builder abyssHandSummon(String key) {
        return on(key, EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && me(ctx).spellTraps().isEmpty()
                        && me(ctx).fieldZone() == null && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                });
    }

    // ------------------------------------------------------------------ U.A.

    private static void ua(CardScriptRegistry r) {
        // U.A. Midfielder
        add(r, 72491806L, uaProcedure("U.A. Midfielder"), uaReturns(), uaOnce(),
                on("midfield_swap", EffectType.QUICK).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && monsterUp(c) && c.controller() == ctx.controller()
                                && Filters.isArchetype(c, UA) && !uaInHand(ctx, Filters.nameOf(c)).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            String name = Filters.nameOf(t);
                            ctx.returnToHand(t);
                            if (t.zone() != ZoneType.HAND || !room(ctx)) return;
                            List<CardInstance> found = uaInHand(ctx, name);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));
        // U.A. Goalkeeper
        add(r, 9485511L, uaProcedure("U.A. Goalkeeper"), uaReturns(), uaOnce(),
                on("keeper_save", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() != ctx.controller())
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, UA)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.ONCE_PER_TURN_INDESTRUCTIBLE, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }));
        // U.A. Powered Jersey
        CardFilter uaOnly = (ctx, c) -> Filters.isArchetype(c, UA);
        CardFilter worn = (ctx, c) -> c == ctx.equippedMonster(ctx.source());
        add(r, 35884610L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && uaOnly.test(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.equip(ctx.source(), t, 1000, 1000);
                        }),
                rule("equip_only", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || uaOnly.test(ctx, m);
                }),
                rule("double", RestrictionKind.DOUBLE_DAMAGE_IN_MONSTER_BATTLES, worn),
                on("again", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && m != null && ctx.attacker() != null
                                    && ctx.attacker().uid == m.uid && m.attacksThisTurn() < 2
                                    && ctx.destroyedByBattleThisTurn(m).stream().anyMatch(c -> c.uid == d.uid());
                        })
                        .condition(ctx -> up(ctx.source()) && ctx.equippedMonster(ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (!up(ctx.source()) || m == null) return;
                            int uid = m.uid, life = m.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }),
                on("jersey_banish", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.step() == null
                                && p.timing() == null && ctx.state().turnPlayer() == ctx.controller()
                                && up(ctx.source()) && ctx.equippedMonster(ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance m = up(ctx.source()) ? ctx.equippedMonster(ctx.source()) : null;
                            if (m != null) ctx.banish(m);
                        }),
                on("jersey_back", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> sentToGy(ctx, e) && heldReturned(ctx))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source());
                        }));
    }

    private static boolean heldReturned(EffectContext ctx) {
        int uid = ctx.equipHolderWhenItLeftTheField(ctx.source());
        CardInstance held = uid < 0 ? null : ctx.state().card(uid);
        return held != null && held.zone() == ZoneType.HAND;
    }

    private static List<CardInstance> uaInHand(EffectContext ctx, String except) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, UA)
                && !Filters.hasName(c, except) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static EffectDefinition.Builder uaProcedure(String name) {
        return on("procedure", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                && !ctx.usedOncePerDuel("procedure:" + ctx.source().data.id() + ":" + ctx.state().turnNumber())
                && up(mats.getFirst()) && mats.getFirst().controller() == ctx.controller()
                && Filters.isArchetype(mats.getFirst(), UA) && !Filters.hasName(mats.getFirst(), name));
    }

    private static EffectDefinition.Builder uaReturns() { return rule("returns", RestrictionKind.PROCEDURE_RETURNS_TO_HAND, Filters.self()); }

    private static EffectDefinition.Builder uaOnce() { return rule("once", RestrictionKind.PROCEDURE_ONCE_PER_TURN, Filters.self()); }

    // ------------------------------------------------------------------ Xyz

    private static void xyz(CardScriptRegistry r) {
        // Number 39: Utopia Beyond
        add(r, 21521304L,
                on("beyond_zero", EffectType.TRIGGER).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .resolve(ctx -> List.copyOf(ctx.state().player(ctx.opponent()).monsters()).stream()
                                .filter(CardInstance::isFaceUp).forEach(c -> ctx.setFinalAtk(c, 0))),
                on("beyond_swap", EffectType.QUICK).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.oneEach(
                                (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && c.data.isMonster() && c.data.monster().isXyz(),
                                (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                        && Filters.isArchetype(c, UTOPIA) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance out = null, in = null;
                            for (CardInstance t : ctx.targets()) if (t.zone() == ZoneType.GRAVEYARD) in = t; else out = t;
                            if (out == null || !ctx.isStillValidTarget(out) || !up(out)) return;
                            ctx.banish(out);
                            if (out.zone() == ZoneType.MONSTER_ZONE || in == null || !ctx.isStillValidTarget(in) || !room(ctx)) return;
                            if (ctx.specialSummon(in, ctx.controller(), ctx.choosePosition(in))) ctx.gainLifePoints(ctx.controller(), 1250);
                        }));
        // CXyz Barian Hope
        add(r, 67926903L,
                on("keep_atk", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> 1000 * ctx.source().overlayUnits().size(), ctx -> 0),
                on("barian_copy", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && !c.data.isNormalMonster()
                                && c.data.name().contains("Number ")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t))
                                ctx.copyUntil(ctx.source(), t, ctx.state().turnNumber() + 1);
                        }));
        // Number 99: Utopic Dragon
        add(r, 51543904L,
                on("utopic_revive", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && c.data.name().contains("Number ")
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (room(ctx) && ctx.isStillValidTarget(t)
                                    && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) ctx.negateEffects(t);
                        }),
                on("utopic_negate", EffectType.QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && monsterEffect(ctx.respondingTo())
                                && ctx.respondingTo().targetUids().contains(ctx.source().uid))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> negateAndDestroy(ctx, ctx.respondingTo())));
    }

    private static boolean monsterEffect(ChainLink link) {
        return link != null && link.effect().type() != EffectType.CARD_ACTIVATION && link.source().data.isMonster();
    }

    /** « negate the activation, and if you do, destroy that card » (la carte peut être encore dans la main). */
    private static void negateAndDestroy(EffectContext ctx, ChainLink link) {
        if (link == null || !ctx.negateActivationOnly(link)) return;
        CardInstance c = link.source();
        if (c.zone().isOnField() || c.zone() == ZoneType.HAND) ctx.destroy(c);
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Cursed Bamboo Sword
        add(r, 42199039L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.equip(ctx.source(), t, 0, 0);
                        }),
                on("cursed", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.equippedMonster(ctx.source()) != null
                                && !ctx.hasDirectAttack(ctx.equippedMonster(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone().isOnField() && c.isFaceUp()
                                && c.controller() == ctx.controller() && c.data.name().contains(BAMBOO)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.returnToHand(t);
                            CardInstance m = ctx.source().zone().isOnField() ? ctx.equippedMonster(ctx.source()) : null;
                            if (t.zone() != ZoneType.HAND || m == null) return;
                            int uid = m.uid, life = m.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }),
                on("bamboo_search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when(NechScriptsF::sentToGy)
                        .condition(ctx -> !bamboos(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = bamboos(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // Valerifawn
        add(r, 24096499L, on("fawn", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && room(ctx))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && ctx.race(c) == MonsterRace.BEAST
                        && ctx.levelAtMost(c, 2) && c.data.id() != ctx.source().data.id() && (attackOk(ctx, c) || setOk(ctx, c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!room(ctx) || !ctx.isStillValidTarget(t)) return;
                    boolean attack = attackOk(ctx, t), set = setOk(ctx, t);
                    if (!attack && !set) return;
                    if (attack && set) set = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.face_up_attack", "ygocraft.option.face_down_defense")) == 1;
                    ctx.specialSummon(t, ctx.controller(), set ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                }));
        // Block Spider
        add(r, 79636594L,
                rule("web", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c != ctx.source() && monsterUp(c)
                        && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.INSECT),
                on("spiders", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> room(ctx) && !spiders(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = spiders(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // Solemn Scolding
        add(r, 92512625L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> me(ctx).spellTraps().stream().noneMatch(c -> c != ctx.source() && !c.isFaceUp())
                        && (ctx.respondingTo() == null ? !ctx.beingSummoned().isEmpty()
                        : monsterEffect(ctx.respondingTo()) || ctx.respondingTo().effect().type() == EffectType.CARD_ACTIVATION))
                .cost(Cost.payLp(3000))
                .resolve(ctx -> {
                    if (ctx.respondingTo() != null) negateAndDestroy(ctx, ctx.respondingTo());
                    else ctx.beingSummoned().forEach(ctx::negateSummon);
                }));
        // Denko Sekka
        add(r, 13974207L, rule("no_special", RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> false),
                rule("no_set", RestrictionKind.NOBODY_CAN_SET_SPELL_TRAPS, (ctx, c) -> noSet(ctx)),
                rule("no_flip", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> setSpellTrap(c) && noSet(ctx)));
        // Xyz Change Tactics
        add(r, 11705261L, on("activate", EffectType.CARD_ACTIVATION),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, Filters.self()),
                on("tactics", EffectType.TRIGGER).optional().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.XYZ && utopiaOnMySide(ctx, s.uid()))
                        .condition(ctx -> up(ctx.source()) && !me(ctx).deck().isEmpty())
                        .cost(Cost.payLp(500))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.draw(ctx.controller(), 1); }));
    }

    private static boolean utopiaOnMySide(EffectContext ctx, int uid) {
        CardInstance m = ctx.state().card(uid);
        return m != null && monsterUp(m) && m.controller() == ctx.controller() && Filters.isArchetype(m, UTOPIA);
    }

    private static boolean noSet(EffectContext ctx) {
        return me(ctx).spellTraps().stream().allMatch(CardInstance::isFaceUp)
                && (me(ctx).fieldZone() == null || me(ctx).fieldZone().isFaceUp());
    }

    private static boolean setSpellTrap(CardInstance c) {
        return (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && !c.isFaceUp();
    }

    private static boolean attackOk(EffectContext ctx, CardInstance c) { return ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK); }

    private static boolean setOk(EffectContext ctx, CardInstance c) { return ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE); }

    private static List<CardInstance> spiders(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Block Spider") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> bamboos(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.name().contains(BAMBOO) && !Filters.hasName(c, "Cursed Bamboo Sword")).toList();
    }

    // ------------------------------------------------------------------ aides

    private static boolean sentToGy(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean myGrave(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller();
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
