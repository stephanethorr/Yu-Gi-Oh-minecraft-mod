package com.ygocraft.cards.csoc;

import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.csoc.CsocScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** CSOC, lot D : monstres à effet, Syntoniseurs, Zombies (Synchro), Magie et Pièges. */
final class CsocScriptsD {
    private static final String DOOMED = "doomkaiser";
    /** « Gift Fiend Token » (Revival Gift). */
    static final CardData GIFT_TOKEN = CardData.monster(93912846L, "Gift Fiend Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.DARK, MonsterRace.FIEND, 3, 1500, 1500), "");

    private CsocScriptsD() {}

    static void register(CardScriptRegistry r) {
        // Healing Wave Generator
        add(r, new SimpleScript(31281980L, List.of(on("heal", IGNITION).oncePerTurn()
                .target(Targeting.exactly(1, (ctx, c) -> ownMonster(ctx, c) && c != ctx.source() && ctx.level(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.gainLifePoints(ctx.controller(), 100 * ctx.level(t));
                }).build())).recoversLp("heal", DamageThreat.CONTROLLER));

        // Turbo Synchron — la cible passe en Défense ; dommages subis en attaquant : Invoque un monstre de la main.
        add(r, 67270095L,
                on("turn", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid && a.targetUid() >= 0
                                && attackPosition(ctx.state().card(a.targetUid())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (t != null && attackPosition(t)) ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("boost", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> damageWhileAttacking(ctx, e) > 0)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.triggerEvents().stream()
                                .mapToInt(e -> damageWhileAttacking(ctx, e)).max().orElse(0))))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !me(ctx).hand().isEmpty())
                        .resolve(ctx -> {
                            var found = me(ctx).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().atk() >= 0
                                    && c.data.monster().atk() <= ctx.costValue() && ctx.canBeSpecialSummoned(c)).toList();
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Mad Archfiend
        add(r, 94664694L,
                rule("pierce", RestrictionKind.PIERCING, Filters.self()),
                on("guard", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && attackPosition(ctx.source()))
                        .resolve(ctx -> { if (attackPosition(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE); }));

        // Zombie Mammoth
        add(r, new SimpleScript(43642620L, List.of(
                rule("need_zombie", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> me(ctx).graveyard().stream()
                        .anyMatch(g -> g.data.isMonster() && ctx.race(g) == MonsterRace.ZOMBIE)).build(),
                on("burn", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controllerWhenItLeftTheField(ctx.source()), ctx.source().data.monster().atk()))
                        .build())).inflictsDamage("burn", DamageThreat.BOTH));

        // Plaguespreader Zombie — depuis le Cimetière : 1 carte de la main sur le Deck ; bannie en quittant le Terrain.
        add(r, 33420078L, on("grave_revive", IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.return_to_deck", ctx -> List.copyOf(me(ctx).hand()), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToDeckTop)))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.GRAVEYARD || !ctx.canBeSpecialSummoned(self) || me(ctx).freeMonsterZone() < 0) return;
                    if (!ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                    int uid = self.uid, life = ctx.state().card(uid).incarnation();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.BANISHED_WHEN_IT_LEAVES,
                            (c2, x) -> x.uid == uid && x.incarnation() == life, Integer.MAX_VALUE);
                }));

        // Goblin Decoy Squad
        add(r, new SimpleScript(18960169L, List.of(
                on("draw", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent() && d.sourceUid() == ctx.source().uid)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build(),
                PsvScripts.restAfterAttacking())).drawsCards("draw"));

        // Comrade Swordsman of Landstar
        add(r, 83602069L, on("aura", CONTINUOUS).aura(new StatAura(
                Filters.faceUpMonster().and(Filters.controlledByYou()).and(Filters.race(MonsterRace.WARRIOR)), 400, 0)));

        // Hanewata
        add(r, 20450925L, on("ward", QUICK).fromHand()
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> ctx.preventEffectDamageThisTurn(ctx.controller())));

        // The White Stone of Legend
        add(r, 79814787L, on("search", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    var found = me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Blue-Eyes White Dragon")).toList();
                    if (found.isEmpty()) return;
                    ctx.returnToHand(found.getFirst());
                    ctx.reveal(found.getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Tiger Dragon
        add(r, new SimpleScript(10097168L, List.of(on("claw", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && ctx.tributesOf(ctx.source()).stream().anyMatch(c -> ctx.race(c) == MonsterRace.DRAGON))
                .target(Targeting.upTo(2, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && !c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream()
                        .filter(c -> ctx.isStillValidTarget(c) && !c.isFaceUp()).toList()))
                .build())).destroysTargets("claw"));

        // Jade Knight
        add(r, 44364207L,
                rule("guard", RestrictionKind.CANNOT_BE_DESTROYED_BY_TRAPS, (ctx, c) -> attackPosition(ctx.source())
                        && ownMonster(ctx, c) && ctx.race(c) == MonsterRace.MACHINE && ctx.effectiveAtk(c) <= 1200),
                on("search", TRIGGER).optional().allowedInDamageStep().when(CsocScripts::diedInBattle)
                        .condition(ctx -> !jadeTargets(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = jadeTargets(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Doomkaiser Dragon
        add(r, new SimpleScript(6021033L, List.of(
                on("raise", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByOpponent())
                                .and((ctx, c) -> ctx.race(c) == MonsterRace.ZOMBIE && ctx.canBeSpecialSummoned(c))))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK))
                                ctx.setCardCounter(t, DOOMED, ctx.source().uid + 1);
                        }).build(),
                on("fall", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && !m.to().isOnField())
                        .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream()
                                .filter(c -> ctx.cardCounter(c, DOOMED) == ctx.source().uid + 1).toList()))
                        .build())).threatensMonsters("fall", MonsterThreat.ANY_MONSTER));

        // Revived King Ha Des
        add(r, 5309481L, rule("negate", RestrictionKind.NEGATE_BATTLE_VICTIMS,
                (ctx, c) -> ownMonster(ctx, c) && ctx.race(c) == MonsterRace.ZOMBIE));

        // Everliving Underworld Cannon
        add(r, new SimpleScript(31467372L, List.of(on("activate", CARD_ACTIVATION).build(), on("fire", TRIGGER)
                .when((ctx, e) -> !ctx.usedThisTurn("cannon") && ctx.source().isFaceUp() && e instanceof DuelEvent.Summoned s && s.type().isSpecial() && zombieOfMine(ctx, s.uid()))
                .cost(Cost.of(ctx -> !ctx.usedThisTurn("cannon"), ctx -> ctx.markUsedThisTurn("cannon")))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800))
                .build())).inflictsDamage("fire", DamageThreat.OPPONENT));

        // Urgent Tuning
        add(r, 94634433L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE && !tunable(ctx).isEmpty())
                .resolve(ctx -> {
                    var monsters = tunable(ctx);
                    if (monsters.isEmpty()) return;
                    CardInstance synchro = ctx.select("ygocraft.select.special_summon", monsters, 1, 1).getFirst();
                    List<List<CardInstance>> sets = ctx.synchroMaterialSets(synchro);
                    List<CardInstance> chosen = new ArrayList<>();
                    while (sets.stream().noneMatch(s -> s.size() == chosen.size())) {    // les ensembles restants contiennent le choix
                        var next = sets.stream().flatMap(List::stream).distinct().filter(c -> !chosen.contains(c)).toList();
                        CardInstance pick = ctx.select("ygocraft.select.synchro_material", next, 1, 1).getFirst();
                        chosen.add(pick);
                        sets = sets.stream().filter(s -> s.contains(pick)).toList();
                    }
                    ctx.synchroSummon(synchro, chosen, ctx.choosePosition(synchro));
                }));

        // Synchro Strike
        add(r, 30123142L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && ctx.synchroMaterialCount(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t))
                        ctx.modifyStatsUntil(t, 500 * ctx.synchroMaterialCount(t), 0, EffectContext.Until.END_OF_TURN);
                }));

        // Lineage of Destruction
        add(r, 29307554L, on("activate", CARD_ACTIVATION)
                .condition(EffectContext::destroyedDefenseMonsterThisTurn)
                .target(Targeting.exactly(1, (ctx, c) -> ownMonster(ctx, c) && ctx.level(c) == 8))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.allowAttacks(t, 2);
                }));

        // Revival Gift
        add(r, 93912845L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && foe(ctx).monsters().size() <= 3)
                .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> c.data.monster().isTuner() && ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    BattlePosition mine = ctx.choosePosition(t);
                    BattlePosition gifts = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1
                            ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                    if (ctx.specialSummon(t, ctx.controller(), mine)) {
                        int uid = t.uid, life = ctx.state().card(uid).incarnation();
                        ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                (c2, x) -> x.uid == uid && x.incarnation() == life, Integer.MAX_VALUE);
                    }
                    if (foe(ctx).monsters().size() > 3) return;
                    ctx.specialSummonToken(GIFT_TOKEN, ctx.opponent(), gifts);
                    ctx.specialSummonToken(GIFT_TOKEN, ctx.opponent(), gifts);
                }));
    }

    private static boolean attackPosition(CardInstance c) {
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_ATTACK;
    }

    /** Dommages de combat subis par le contrôleur pendant que cette carte attaque (0 sinon). */
    private static int damageWhileAttacking(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage d && d.player() == ctx.controller() && d.victimUid() == ctx.source().uid
                && ctx.state().turnPlayer() == ctx.controller() ? d.amount() : 0;
    }

    private static List<CardInstance> jadeTargets(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().level() == 4
                && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.race(c) == MonsterRace.MACHINE).toList();
    }

    private static boolean zombieOfMine(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && monsterUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.ZOMBIE;
    }

    private static List<CardInstance> tunable(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> !ctx.synchroMaterialSets(c).isEmpty()).toList();
    }
}
