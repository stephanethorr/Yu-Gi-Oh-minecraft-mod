package com.ygocraft.cards.shsp;

import com.ygocraft.cards.lod.LodScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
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
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.IntStream;

/** Shadow Specters, lot B. */
final class ShspScriptsB {
    private ShspScriptsB() {}

    static void register(CardScriptRegistry r) {
        bujin(r);
        others(r);
    }

    private static void bujin(CardScriptRegistry r) {
        // Bujin Mikazuchi
        add(r, 53678698L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("thunder", EffectType.TRIGGER).optional().canMissTiming().fromHand().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> inHand(ctx) && e instanceof DuelEvent.CardDestroyed d && lostBujinBeast(ctx, ctx.state().card(d.uid())))
                        .condition(ctx -> inHand(ctx) && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (inHand(ctx) && room(ctx)) ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }).build(),
                // « while you controlled this face-up card » : le compteur tombe si la carte quitte le Terrain
                on("watch", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!up(ctx.source()) || !(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.HAND || m.to() != ZoneType.GRAVEYARD) return;
                    CardInstance c = ctx.state().card(m.uid());
                    if (c != null && c.data.isMonster() && bujin(c) && c.owner == ctx.controller())
                        ctx.setCardCounter(ctx.source(), "bujin_sent", ctx.state().turnNumber());
                }).build(),
                on("relic", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> endPhase(e) && up(ctx.source()) && ctx.cardCounter(ctx.source(), "bujin_sent") == ctx.state().turnNumber())
                        .condition(ctx -> !bujinSpellTraps(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = bujinSpellTraps(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.reveal(c);
                            ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build());

        // Bujingi Crow
        add(r, 89662736L, on("crow", EffectType.TRIGGER).optional().fromHand().hardOncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> {
                    if (!inHand(ctx) || !(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() == Action.DeclareAttack.DIRECT) return false;
                    CardInstance t = ctx.state().card(a.targetUid()), atk = ctx.state().card(a.attackerUid());
                    return t != null && atk != null && up(t) && bujin(t) && ctx.race(t) == MonsterRace.BEAST_WARRIOR
                            && t.controller() == ctx.controller() && atk.controller() == ctx.opponent();
                })
                .cost(discardSelf())
                .resolve(ctx -> {
                    CardInstance atk = ctx.attacker();
                    if (atk == null) return;
                    int half = ctx.effectiveAtk(atk) / 2;
                    if (ctx.negateAttack()) ctx.inflictDamage(ctx.opponent(), half);
                }).build());

        // Bujingi Ibis
        add(r, 16157341L, on("ibis", EffectType.IGNITION).fromHand()
                .condition(ctx -> inHand(ctx) && ctx.state().phase() == Phase.MAIN1)
                .cost(discardSelf())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && bujin(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    ctx.restrictThisTurn(RestrictionKind.PIERCING, same(t));
                }).build());

        // Bujingi Boar
        add(r, 42551040L, on("grave_boar", EffectType.IGNITION)
                .condition(ctx -> inGrave(ctx) && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> up(c) && bujin(c)))
                .cost(banishSelf())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.position() == BattlePosition.FACE_UP_ATTACK))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || t.position() != BattlePosition.FACE_UP_ATTACK) return;
                    ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                    if (up(t) && t.position() == BattlePosition.FACE_UP_DEFENSE)
                        ctx.modifyStatsUntil(t, 0, -ctx.effectiveDef(t), EffectContext.Until.END_OF_TURN);
                }).build());

        // Bujingi Centipede
        add(r, 88940154L, on("grave_centipede", EffectType.IGNITION).hardOncePerTurn().destroysSpellTraps(ctx -> true)
                .condition(ctx -> inGrave(ctx) && ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> up(c) && bujin(c) && ctx.race(c) == MonsterRace.BEAST_WARRIOR))
                .cost(banishSelf())
                .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                        && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Bujintei Kagutsuchi
        add(r, 1855932L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("kagu_mill", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .resolve(ctx -> {
                            var deck = ctx.state().player(ctx.controller()).deck();
                            int bujins = 0;
                            for (CardInstance c : List.copyOf(deck.subList(0, Math.min(5, deck.size())))) {
                                ctx.sendToGraveyard(c);
                                if (c.zone() == ZoneType.GRAVEYARD && bujin(c)) bujins++;
                            }
                            if (bujins > 0 && up(ctx.source())) ctx.modifyStats(ctx.source(), 100 * bujins, 0);
                        }).build(),
                rule("kagu_guard", RestrictionKind.GUARDS_BY_DETACHING,
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && bujin(c) && ctx.race(c) == MonsterRace.BEAST_WARRIOR));

        // Bujin Regalia - The Mirror : jusqu'à la fin du prochain tour adverse (le tour suivant celui-ci)
        add(r, 35183853L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.atStartOfMainPhase1()
                        && ctx.state().player(ctx.opponent()).monsters().size() > ctx.state().player(ctx.controller()).monsters().size()
                        && ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> up(c) && bujin(c) && ctx.race(c) == MonsterRace.BEAST_WARRIOR))
                .resolve(ctx -> ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                        (x, c) -> c.data.isSpell() || c.data.isTrap(), ctx.state().turnNumber() + 1)).build());

        // Bujingi Raven
        add(r, 11958188L, on("raven", EffectType.TRIGGER).optional().canMissTiming().fromHand().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> inHand(ctx) && e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ravenFoe(ctx, d.uid()) != null)
                .cost(discardSelf())
                .resolve(ctx -> {
                    // le monstre vaincu est retrouvé par la liste du tueur
                    var fallen = ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster() && bujin(c)).toList();
                    for (int i = fallen.size() - 1; i >= 0; i--) {
                        CardInstance foe = ravenFoe(ctx, fallen.get(i).uid);
                        if (foe != null) { ctx.destroy(foe); return; }
                    }
                }).build());
    }

    private static void others(CardScriptRegistry r) {
        // Skelesaurus (Gémeau : les effets ne sont lus qu'une fois réinvoqué)
        add(r, 89362180L,
                rule("dino", RestrictionKind.BECOMES_EARTH_DINOSAUR, (ctx, c) -> false),
                on("fossil", EffectType.TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && skeleVictim(ctx, d.uid()) != null)
                        .condition(ctx -> room(ctx) && !skeleVictims(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = skeleVictims(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance t = found.getLast();
                            if (ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                                ctx.changeRaceWhileFaceUp(t, MonsterRace.ZOMBIE);
                        }).build());

        // Rasetsu (Esprit)
        r.register(new SimpleScript(43378076L, LodScripts.spirit(on("rasetsu", EffectType.TRIGGER).optional().canMissTiming()
                .when(ShspScriptsB::normalSummonedOrFlipped)
                .condition(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()) && !otherSpirits(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.reveal", ShspScriptsB::otherSpirits, 1, (ctx, l) -> {
                    ctx.reveal(l.getFirst());
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (x, c) -> false);
                }))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()
                        && c.position() == BattlePosition.FACE_UP_ATTACK))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t) && t.position() == BattlePosition.FACE_UP_ATTACK) ctx.returnToHand(t);
                }).build())));

        // Knight Day Grepher (Gémeau)
        add(r, 15767889L, on("grepher", EffectType.TRIGGER).optional().hardOncePerTurn()
                .when((ctx, e) -> endPhase(e) && up(ctx.source()) && ctx.state().turnPlayer() == ctx.controller())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isSpell() && c.data.spellType() == SpellType.EQUIP))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());

        // Vivid Knight : l'attaque se répond au déclenchement, l'effet de carte en Jeu-Rapide
        add(r, 52575195L,
                on("vivid_attack", EffectType.TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> inHand(ctx) && e instanceof DuelEvent.AttackDeclared a && vividGuarded(ctx, a.targetUid()) != null
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                        .condition(ctx -> vividReady(ctx))
                        .resolve(ctx -> vivid(ctx, ctx.attackTarget())).build(),
                on("vivid_effect", EffectType.QUICK).fromHand().specialSummons()
                        .condition(ctx -> vividReady(ctx) && vividTargeted(ctx) != null)
                        .resolve(ctx -> { if (vividTargeted(ctx) != null) vivid(ctx, vividTargeted(ctx)); }).build());

        // Magicalized Duston Mop
        add(r, 24845628L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().allCards().stream().noneMatch(c -> c != ctx.source() && c.zone().isOnField()
                                && c.isFaceUp() && c.controller() == ctx.controller() && c.data.id() == ctx.source().data.id()))
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                rule("no_tribute", RestrictionKind.CANNOT_BE_TRIBUTED, ShspScriptsB::mopped),
                rule("no_fusion", RestrictionKind.CANNOT_BE_FUSION_MATERIAL, ShspScriptsB::mopped),
                rule("no_synchro", RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, ShspScriptsB::mopped),
                rule("no_xyz", RestrictionKind.CANNOT_BE_XYZ_MATERIAL, ShspScriptsB::mopped),
                on("broom", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance self = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == self.uid && !d.byBattle() && inGrave(ctx)
                                    && self.owner == ctx.controller() && ctx.controllerWhenItLeftTheField(self) == self.owner
                                    && ctx.destroyedBy(self) != self.owner && ctx.destroyedBy(self) >= 0;
                        })
                        .condition(ctx -> !dustons(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = dustons(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.reveal(c);
                            ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build());

        // Divine Dragon Knight Felgrand
        add(r, 1639384L, on("felgrand", EffectType.QUICK).oncePerTurn().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.negateAndShieldThisTurn(t);
                }).build());

        // BIG Win!?
        add(r, 84677654L, on("activate", EffectType.CARD_ACTIVATION)
                .cost(Cost.declaring("ygocraft.select.declare_level",
                        ctx -> IntStream.rangeClosed(1, 12).mapToObj(i -> "number:" + i).toList()))
                .resolve(ctx -> {
                    int level = ctx.costValue() + 1;
                    var mine = ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).toList();
                    boolean a = ctx.tossCoin(), b = ctx.tossCoin();
                    if (a && b) {
                        for (CardInstance c : mine)
                            if (up(c) && ctx.level(c) > 0)
                                ctx.setCardCounter(c, EffectContext.LEVEL_COUNTER,
                                        ctx.cardCounter(c, EffectContext.LEVEL_COUNTER) + level - ctx.level(c));
                    } else if (!a && !b) ctx.setLifePoints(ctx.controller(), Math.max(0, ctx.state().player(ctx.controller()).lifePoints() - 500 * level));
                }).build());

        // Stardust Spark Dragon
        add(r, 83994433L, on("spark", EffectType.QUICK).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.addTurnShield(t);
                }).build());

        // Gagagatag
        add(r, 917796L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> !gagagas(ctx).isEmpty())
                .resolve(ctx -> {
                    var all = gagagas(ctx);
                    for (CardInstance c : all) ctx.modifyStatsUntil(c, 500 * all.size(), 0, EffectContext.Until.NEXT_OWN_STANDBY);
                }).build());
    }

    private static List<CardInstance> gagagas(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> up(c) && Filters.isArchetype(c, "Gagaga")).toList();
    }

    private static boolean mopped(EffectContext ctx, CardInstance c) { return c == ctx.equippedMonster(ctx.source()); }

    private static List<CardInstance> dustons(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Duston")).toList();
    }

    private static List<CardInstance> bujinSpellTraps(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> !c.data.isMonster() && bujin(c)).toList();
    }

    private static boolean lostBujinBeast(EffectContext ctx, CardInstance c) {
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && bujin(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.destroyedOnFieldThisTurn(c)
                && ctx.raceWhenItLeftTheField(c) == MonsterRace.BEAST_WARRIOR;
    }

    /** Le monstre adverse, encore sur le Terrain, qui a détruit au combat mon « Bujin » {@code uid} envoyé à mon Cimetière. */
    private static CardInstance ravenFoe(EffectContext ctx, int uid) {
        CardInstance fallen = ctx.state().card(uid);
        if (fallen == null || fallen.zone() != ZoneType.GRAVEYARD || !bujin(fallen) || fallen.owner != ctx.controller()
                || ctx.controllerWhenItLeftTheField(fallen) != ctx.controller()) return null;
        return ctx.state().player(ctx.opponent()).monsters().stream()
                .filter(m -> ctx.destroyedByBattleThisTurn(m).contains(fallen)).findFirst().orElse(null);
    }

    private static CardInstance skeleVictim(EffectContext ctx, int uid) {
        return skeleVictims(ctx).stream().filter(c -> c.uid == uid).findFirst().orElse(null);
    }

    private static List<CardInstance> skeleVictims(EffectContext ctx) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.zone() == ZoneType.GRAVEYARD
                && ctx.controllerWhenItLeftTheField(c) == ctx.opponent() && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> otherSpirits(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster()
                && c.data.monster().has(MonsterAbility.SPIRIT) && !Filters.hasName(c, "Rasetsu")).toList();
    }

    private static boolean normalSummonedOrFlipped(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
            return s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP;
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    private static CardInstance vividGuarded(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && up(c) && c.controller() == ctx.controller() && ctx.hasAttribute(c, Attribute.LIGHT)
                && ctx.race(c) == MonsterRace.BEAST_WARRIOR ? c : null;
    }

    /** « targets exactly 1 … (and no other cards) » par le dernier maillon, adverse. */
    private static CardInstance vividTargeted(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.controller() != ctx.opponent() || link.targetUids().size() != 1) return null;
        return vividGuarded(ctx, link.targetUids().getFirst());
    }

    private static boolean vividReady(EffectContext ctx) { return inHand(ctx) && ctx.canBeSpecialSummoned(ctx.source()); }

    private static void vivid(EffectContext ctx, CardInstance guarded) {
        if (guarded == null || vividGuarded(ctx, guarded.uid) == null || !inHand(ctx)) return;
        CardInstance self = ctx.source();
        BattlePosition position = ctx.choosePosition(self);                  // toute question avant de toucher au Duel
        ctx.banishUntilNextStandbyFreeingZone(guarded, ctx.controller());
        if (guarded.zone() == ZoneType.BANISHED && inHand(ctx) && room(ctx)) ctx.specialSummon(self, ctx.controller(), position);
    }

    private static Cost discardSelf() {
        return Cost.sending(Cost.of(ctx -> inHand(ctx), ctx -> ctx.sendToGraveyard(ctx.source())));
    }

    private static Cost banishSelf() {
        return Cost.of(ctx -> inGrave(ctx) && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()));
    }

    private static CardFilter same(CardInstance t) {
        int uid = t.uid, body = t.incarnation();
        return (x, c) -> c.uid == uid && c.incarnation() == body;
    }

    private static boolean endPhase(DuelEvent e) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END; }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean inHand(EffectContext ctx) { return ctx.source().zone() == ZoneType.HAND; }

    private static boolean inGrave(EffectContext ctx) { return ctx.source().zone() == ZoneType.GRAVEYARD; }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean bujin(CardInstance c) { return Filters.isArchetype(c, "Bujin"); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) {
        r.register(new SimpleScript(id, List.of(effects)));
    }
}
