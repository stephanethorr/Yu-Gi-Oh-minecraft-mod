package com.ygocraft.cards.special;

import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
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
import java.util.Set;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** CT05 (2e série), JUMP 9, DP08, promos CRMS et JUMP : cartes Synchro de Yusei et compagnie. */
final class SpecialScriptsLot12 {
    private SpecialScriptsLot12() {}

    private static final CardData FLUFF_TOKEN = CardData.monster(15341822L, "Fluff Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.WIND, MonsterRace.PLANT, 1, 0, 0), "");

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean sentToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static boolean summoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    private static List<CardInstance> speedWarriors(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return Stream.of(p.hand(), p.deck(), p.graveyard()).flatMap(List::stream)
                .filter(c -> Filters.hasName(c, "Speed Warrior") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> dragons(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return Stream.of(p.hand(), p.graveyard()).flatMap(List::stream)
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && !Filters.hasName(c, "Red-Eyes Darkness Metal Dragon")
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> deckWarriors(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR).toList();
    }

    private static int graveWarriors(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR).count();
    }

    private static List<CardInstance> colossals(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> Filters.hasName(c, "Colossal Fighter") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> field(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
    }

    /** Une fois par tour pour les deux options d'Armory Arm. */
    private static final Cost ARMORY_ONCE = Cost.of(ctx -> !ctx.usedThisTurn("armory"), ctx -> ctx.markUsedThisTurn("armory"));

    static void register(CardScriptRegistry r) {
        // Black Rose Dragon — Synchro Summoned: you can destroy all cards on the field. Once per turn: banish 1 Plant from your
        // GY, target 1 Defense Position monster of your opponent: face-up Attack, ATK 0 until the end of the turn.
        r.register(new SimpleScript(73580471L, List.of(
                EffectDefinition.builder("storm", TRIGGER).optional().canMissTiming().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> field(ctx).stream().anyMatch(c -> c.zone() != ZoneType.MONSTER_ZONE))
                        .when((ctx, e) -> summoned(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.SYNCHRO)
                        .resolve(ctx -> ctx.destroyAll(field(ctx))).build(),
                EffectDefinition.builder("thorns", IGNITION).oncePerTurn()
                        .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.banishableGraveyardMonstersOf(ctx.controller(),
                                (c2, c) -> c2.race(c) == MonsterRace.PLANT), 1, (ctx, one) -> one.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && !c.position().isAttack()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || t.position().isAttack()) return;
                            ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                            if (faceUp(t)) ctx.setFinalAtkThisTurn(t, 0);
                        }).build())));

        // Turbo Warrior — attacks a Level 6 or higher Synchro: halve its ATK until the end of the Damage Step. Cannot be
        // targeted by the effects of Level 6 or lower monsters.
        r.register(new SimpleScript(46195773L, List.of(
                EffectDefinition.builder("brake", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && ctx.attacker() == ctx.source() && bigSynchro(ctx, ctx.attackTarget()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (faceUp(ctx.source()) && ctx.attacker() == ctx.source() && bigSynchro(ctx, t))
                                ctx.modifyStatsUntil(t, -(ctx.effectiveAtk(t) / 2), 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                        }).build(),
                EffectDefinition.builder("shield", CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_LEVEL_6_OR_LOWER_MONSTERS, Filters.self()).build())));

        // Dandylion — sent to the GY: 2 Fluff Tokens in Defense; no Tribute Summon with them this turn.
        r.register(SimpleScript.of(15341821L, EffectDefinition.builder("fluff", TRIGGER).specialSummons()
                .when(SpecialScriptsLot12::sentToGraveyard)
                .resolve(ctx -> {
                    var p = ctx.state().player(ctx.controller());
                    if (!p.roomForMonster(-1) || java.util.stream.IntStream.range(0, 5).filter(p::monsterZoneUsable).count() < 2) return;
                    List<CardInstance> before = List.copyOf(p.monsters());
                    for (int i = 0; i < 2; i++) ctx.specialSummonToken(FLUFF_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                    p.monsters().stream().filter(t -> !before.contains(t)).forEach(ctx::forbidTributeSummonThisTurn);
                }).build()));

        // Red-Eyes Darkness Metal Dragon — from the hand by banishing 1 face-up Dragon you control (once per turn). Once per
        // turn: Special Summon 1 other Dragon from your hand or GY.
        CardFilter fodder = (ctx, c) -> faceUp(c) && ctx.race(c) == MonsterRace.DRAGON && !ctx.usedOncePerDuel(metalTurn(ctx));
        r.register(new SimpleScript(88264978L, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).alsoBanishingProcedure(1, fodder).onEvent((ctx, e) -> {
                    if (summoned(ctx, e) && ctx.summonedByOwnProcedure(ctx.source())) ctx.markUsedOncePerDuel(metalTurn(ctx));
                }).build(),
                EffectDefinition.builder("from_field", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_BANISHES_FROM_FIELD, (ctx, c) -> false).build(),
                EffectDefinition.builder("call", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !dragons(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> list = dragons(ctx);
                            if (list.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance d = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                            ctx.specialSummon(d, ctx.controller(), ctx.choosePosition(d));
                        }).build())));

        // Fortress Warrior — no battle damage for you from its battles; once per turn not destroyed by battle.
        r.register(new SimpleScript(66288028L, List.of(
                EffectDefinition.builder("wall", CONTINUOUS).restriction(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, Filters.self()).build(),
                EffectDefinition.builder("sturdy", CONTINUOUS)
                        .restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()).build())));

        // Tuningware — may be Level 2 for a Synchro Summon. Sent to the GY for a Synchro Summon: draw 1.
        r.register(new SimpleScript(92676637L, List.of(
                EffectDefinition.builder("flex", CONTINUOUS).restriction(RestrictionKind.MAY_BE_LEVEL_2_FOR_SYNCHRO, Filters.self()).build(),
                EffectDefinition.builder("draw", TRIGGER).drawsCards()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO
                                    || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
                        })
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build())));

        // Armory Arm — once per turn: equip to 1 monster (+1000 ATK), or unequip and Special Summon in Attack. The equipped
        // monster destroys a monster by battle: damage equal to its ATK.
        r.register(new SimpleScript(29071332L, List.of(
                EffectDefinition.builder("equip", IGNITION)
                        .condition(ctx -> faceUp(ctx.source()) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .cost(ARMORY_ONCE)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && faceUp(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (faceUp(ctx.source()) && ctx.isStillValidTarget(t)) ctx.equipSelfTo(t);
                        }).build(),
                EffectDefinition.builder("unequip", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(ctx.source()) != null
                                && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .cost(ARMORY_ONCE)
                        .resolve(ctx -> ctx.unequipAndSummon(ctx.source(), BattlePosition.FACE_UP_ATTACK)).build(),
                EffectDefinition.builder("arm", CONTINUOUS)
                        .scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), ctx -> 1000, ctx -> 0).build(),
                EffectDefinition.builder("blast", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && m != null
                                    && ctx.destroyedByBattleThisTurn(m).stream().anyMatch(c -> c.uid == d.uid());
                        })
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m == null) return;
                            var victims = ctx.destroyedByBattleThisTurn(m);
                            if (!victims.isEmpty() && victims.getLast().zone() == ZoneType.GRAVEYARD)
                                ctx.inflictDamage(ctx.opponent(), Math.max(0, victims.getLast().data.monster().atk()));
                        }).build())));

        // Give and Take — 1 monster from your GY to the opponent's field in Defense; 1 of your monsters gains its Level.
        r.register(SimpleScript.of(55465441L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0)
                .target(Targeting.oneEach(
                        (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && c.data.monster().hasLevel() && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE),
                        (ctx, c) -> faceUp(c) && c.controller() == ctx.controller() && ctx.level(c) > 0))
                .resolve(ctx -> {
                    CardInstance gift = null, mine = null;
                    for (CardInstance t : ctx.targets()) {
                        if (!ctx.isStillValidTarget(t)) continue;
                        if (t.zone() == ZoneType.GRAVEYARD) gift = t; else mine = t;
                    }
                    if (gift == null || !ctx.specialSummon(gift, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE)) return;
                    if (mine != null && faceUp(mine)) ctx.setLevelThisTurn(mine, ctx.level(mine) + ctx.level(gift));
                }).build()));

        // Limiter Overload — sent to the GY: Special Summon 1 "Speed Warrior" from your hand, Deck, or GY.
        r.register(SimpleScript.of(92450185L, EffectDefinition.builder("overload", TRIGGER).specialSummons()
                .when(SpecialScriptsLot12::sentToGraveyard)
                .resolve(ctx -> {
                    List<CardInstance> list = speedWarriors(ctx);
                    if (list.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance s = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                    boolean fromDeck = s.zone() == ZoneType.DECK;
                    ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Colossal Fighter/Assault Mode — only by "Assault Mode Activate" (pas encore dans le mod). Special Summoned: up to 2
        // Warriors from the Deck to the GY. Opponent's monsters lose 100 ATK per Warrior in your GY. Destroyed on the field:
        // 1 "Colossal Fighter" from your GY.
        r.register(new SimpleScript(38898779L, List.of(
                EffectDefinition.builder("sealed", CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("muster", TRIGGER).optional()
                        .when((ctx, e) -> summoned(ctx, e) && !deckWarriors(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> list = deckWarriors(ctx);
                            if (list.isEmpty()) return;
                            ctx.select("ygocraft.select.send_to_graveyard", list, 1, Math.min(2, list.size())).forEach(ctx::sendToGraveyard);
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                EffectDefinition.builder("pressure", CONTINUOUS)
                        .scalingAura((ctx, c) -> faceUp(c) && c.controller() == ctx.opponent(), ctx -> -100 * graveWarriors(ctx), ctx -> 0).build(),
                EffectDefinition.builder("revive", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.destroyedOnFieldThisTurn(ctx.source()) && !colossals(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> list = colossals(ctx);
                            if (list.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance c = list.size() == 1 ? list.getFirst()
                                    : ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build())));

        // Chimeratech Fortress Dragon — "Cyber Dragon" + 1+ Machines from either field, sent to the GY; original ATK = 1000 x
        // materials. (« Cannot be used as Fusion Material » : MaterialRules, d'après le texte.)
        r.register(new SimpleScript(79229522L, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> fortressMaterials(ctx, mats)).build(),
                EffectDefinition.builder("either_field", CONTINUOUS)
                        .restriction(RestrictionKind.CONTACT_SENDS_FROM_EITHER_FIELD, (ctx, c) -> false).build(),
                RdsScriptsE.originalStatsSetBySummon("assemble", ctx -> ctx.cardCounter(ctx.source(), "contact_materials") > 0,
                        ctx -> 1000 * ctx.cardCounter(ctx.source(), "contact_materials"), null))));
    }

    private static boolean bigSynchro(EffectContext ctx, CardInstance t) {
        return t != null && faceUp(t) && t.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.level(t) >= 6;
    }

    private static String metalTurn(EffectContext ctx) { return "red_eyes_metal:" + ctx.state().turnNumber(); }

    /** 1 « Cyber Dragon » et uniquement des Machines à côté. */
    private static boolean fortressMaterials(EffectContext ctx, List<CardInstance> mats) {
        return mats.size() >= 2 && mats.stream().anyMatch(d -> Filters.hasName(d, "Cyber Dragon")
                && mats.stream().allMatch(m -> m == d || m.data.isMonster() && ctx.race(m) == MonsterRace.MACHINE));
    }
}
