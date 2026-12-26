package com.ygocraft.cards.anpr;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** Ancient Prophecy, lot H. */
final class AnprScriptsH {
    private AnprScriptsH() {}

    static final CardData GHOST_TOKEN = CardData.monster(35268888L, "Ghost Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.FIEND, 1, 0, 0), "");

    private static final String BLOCKED = "cb_attack";

    private static void cardH(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder effectH(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder ruleH(String key, RestrictionKind kind, EffectParts.CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean ownMonster(EffectContext ctx, CardInstance c) { return monsterUp(c) && c.controller() == ctx.controller(); }

    private static boolean myTurn(EffectContext ctx) { return ctx.state().turnPlayer() == ctx.controller(); }

    /** Numéro de l'attaque en cours, pour n'y réagir qu'une fois. */
    private static int attackId(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        return a == null ? 0 : ctx.state().turnNumber() * 10_000 + a.uid * 10 + a.attacksThisTurn();
    }

    /** L'autre monstre du combat en cours, si {@code source} combat (sinon null). */
    private static CardInstance battleOpponent(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        return a == null || d == null ? null : a == ctx.source() ? d : d == ctx.source() ? a : null;
    }

    static void register(CardScriptRegistry r) {
        lotMonsters(r);
        lotTraps(r);
    }

    private static void lotMonsters(CardScriptRegistry r) {
        // Card Blocker
        cardH(r, 42256406L,
                effectH("turtle", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source()) && ctx.source().position().isAttack())
                                ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                effectH("intercept", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && monsterUp(ctx.source()) && a.targetUid() > 0
                                && a.targetUid() != ctx.source().uid && ownMonster(ctx, ctx.state().card(a.targetUid())))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.retargetAttack(ctx.source()); }),
                effectH("guard", TRIGGER).optional()
                        // l'attaque déclarée sur elle, ou détournée sur elle par une chaîne
                        .when((ctx, e) -> (e instanceof DuelEvent.AttackDeclared || e instanceof DuelEvent.ChainResolved)
                                && monsterUp(ctx.source()) && ctx.attackTarget() == ctx.source() && !me(ctx).deck().isEmpty()
                                && ctx.cardCounter(ctx.source(), BLOCKED) != attackId(ctx))
                        .resolve(ctx -> {
                            int max = Math.min(3, me(ctx).deck().size());
                            if (max == 0) return;
                            int n = 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.card_blocker",
                                    List.of("ygocraft.option.number_1", "ygocraft.option.number_2", "ygocraft.option.number_3").subList(0, max));
                            ctx.setCardCounter(ctx.source(), BLOCKED, attackId(ctx));
                            int before = me(ctx).graveyard().size();
                            ctx.sendTopOfDeckToGraveyard(ctx.controller(), n);
                            if (monsterUp(ctx.source()))
                                ctx.modifyStatsUntil(ctx.source(), 0, 500 * (me(ctx).graveyard().size() - before), EffectContext.Until.END_OF_TURN);
                        }));

        // Arcana Knight Joker
        cardH(r, 6150044L, effectH("negate", QUICK).oncePerTurn().allowedInDamageStep()
                .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null
                        && ctx.respondingTo().targetUids().contains(ctx.source().uid))
                .cost(new Cost() {
                    private List<CardInstance> same(EffectContext ctx) {
                        CardInstance from = ctx.respondingTo().source();
                        return me(ctx).hand().stream().filter(c -> from.data.isMonster() ? c.data.isMonster()
                                : from.data.isSpell() ? c.data.isSpell() : c.data.isTrap()).toList();
                    }
                    public boolean canPay(EffectContext ctx) {
                        return !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS) && !same(ctx).isEmpty();
                    }
                    public void pay(EffectContext ctx) { throw new IllegalStateException(); }
                    public EffectParts.CostChoice choice(EffectContext ctx) {
                        return new EffectParts.CostChoice("ygocraft.select.discard_cost", same(ctx), 1, 1);
                    }
                    public void pay(EffectContext ctx, List<CardInstance> chosen) { chosen.forEach(ctx::discard); }
                })
                .resolve(ctx -> ctx.negateEffect(ctx.respondingTo())));

        // Armed Sea Hunter
        cardH(r, 20470500L,
                effectH("negate", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == com.ygocraft.engine.phase.DamageStepTiming.AFTER_CALCULATION
                                && ctx.foughtInLastBattle(ctx.source()) && otherWater(ctx) && fought(ctx).stream().anyMatch(ctx::isEffectMonster))
                        .resolve(ctx -> {
                            if (otherWater(ctx)) fought(ctx).stream().filter(ctx::isEffectMonster).forEach(ctx::negateEffectsAnywhere);
                        }),
                // détruit au combat, il est déjà au Cimetière quand la chaîne se résout : annulé sans chaîne, comme dans le jeu réel
                // (l'envoi au Cimetière vient après le calcul des dommages)
                ruleH("victims", RestrictionKind.NEGATE_BATTLE_VICTIMS, (ctx, c) -> c == ctx.source() && otherWater(ctx)),
                ruleH("shield", RestrictionKind.MAY_DESTROY_INSTEAD, (ctx, c) -> ownMonster(ctx, c) && c != ctx.source()
                        && ctx.hasAttribute(c, Attribute.WATER) && ctx.levelAtMost(c, 3)));

        // Armityle the Chaos Phantasm
        List<String> beasts = List.of("Uria, Lord of Searing Flames", "Hamon, Lord of Striking Thunder", "Raviel, Lord of Phantasms");
        cardH(r, 43378048L,
                effectH("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 3
                        && beasts.stream().allMatch(n -> mats.stream().anyMatch(c -> Filters.hasName(c, n)))),
                ruleH("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                effectH("chaos", CONTINUOUS).scalingAura(Filters.self(), ctx -> myTurn(ctx) ? 10_000 : 0, ctx -> 0));

        // Gaia Plate the Earth Giant
        EffectParts.CardFilter battled = (ctx, c) -> monsterUp(ctx.source()) && ctx.state().battleStep() == BattleStep.DAMAGE
                && c == battleOpponent(ctx);
        cardH(r, 14258627L,
                effectH("procedure", CONTINUOUS).alsoBanishingProcedure(2, (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.ROCK),
                effectH("upkeep", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && myTurn(ctx) && monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            List<CardInstance> rocks = ctx.banishableGraveyardMonsters((x, c) -> x.race(c) == MonsterRace.ROCK);
                            List<CardInstance> paid = rocks.isEmpty() ? List.of() : ctx.select("ygocraft.select.banish_or_send", rocks, 0, 1);
                            if (paid.isEmpty()) ctx.sendToGraveyard(ctx.source()); else ctx.banish(paid.getFirst());
                        }),
                ruleH("halve_atk", RestrictionKind.HALVE_ATK, battled),
                ruleH("halve_def", RestrictionKind.HALVE_DEF, battled));
    }

    private static boolean otherWater(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c != ctx.source() && c.isFaceUp() && ctx.hasAttribute(c, Attribute.WATER));
    }

    /** Le monstre que la source vient de combattre (sur le Terrain ou parti au Cimetière). */
    private static List<CardInstance> fought(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c != ctx.source() && ctx.foughtInLastBattle(c)).toList();
    }

    private static void lotTraps(CardScriptRegistry r) {
        // Skill Successor
        cardH(r, 73729209L,
                effectH("activate", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, AnprScriptsH::ownMonster))
                        .resolve(ctx -> boost(ctx, 400)),
                effectH("grave_boost", QUICK).allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && myTurn(ctx) && ctx.damageNotYetCalculated()
                                && !ctx.sentToGraveyardThisTurn(ctx.source()) && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(EffectContext::canBanishFromGraveyard, ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, AnprScriptsH::ownMonster))
                        .resolve(ctx -> boost(ctx, 800)));

        // Reinforce Truth
        EffectParts.CardFilter recruit = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR && ctx.levelAtMost(c, 2)
                && ctx.canBeSpecialSummoned(c);
        cardH(r, 10118318L, effectH("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && me(ctx).deck().stream().anyMatch(c -> recruit.test(ctx, c))
                        && (!myTurn(ctx) || !ctx.hasAttackedThisTurn(ctx.controller())
                        && (ctx.state().phase() == Phase.DRAW || ctx.state().phase() == Phase.STANDBY || ctx.state().phase() == Phase.MAIN1)))
                .cost(Cost.of(ctx -> true, ctx -> { if (myTurn(ctx)) ctx.noBattlePhaseThisTurn(); }))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> recruit.test(ctx, c)).toList();
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Fairy Wind
        cardH(r, 73507661L, effectH("activate", CARD_ACTIVATION).inflictsDamage(DamageThreat.BOTH)
                .destroysSpellTraps(ctx -> !faceUpSpellTraps(ctx).isEmpty())
                .threatensTraps((ctx, p) -> faceUpSpellTraps(ctx).stream().anyMatch(c -> c.data.isTrap() && c.controller() == p))
                .condition(ctx -> !faceUpSpellTraps(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> all = faceUpSpellTraps(ctx);
                    List<Integer> incarnations = all.stream().map(CardInstance::incarnation).toList();
                    ctx.destroyAll(all);
                    int destroyed = 0;
                    for (int i = 0; i < all.size(); i++)
                        if (all.get(i).incarnation() != incarnations.get(i) || !all.get(i).zone().isOnField()) destroyed++;
                    if (destroyed == 0) return;
                    ctx.inflictDamage(ctx.opponent(), 300 * destroyed);
                    ctx.inflictDamage(ctx.controller(), 300 * destroyed);
                }));

        // Imperial Custom
        EffectParts.CardFilter protectedTraps = (ctx, c) -> up(c) && !Filters.hasName(c, "Imperial Custom")
                && (c.isTrapMonster() || c.data.isTrap() && c.data.trapType() == TrapType.CONTINUOUS);
        cardH(r, 9995766L,
                effectH("activate", CARD_ACTIVATION).condition(ctx -> me(ctx).spellTraps().stream()
                        .noneMatch(c -> c != ctx.source() && c.isFaceUp() && Filters.hasName(c, "Imperial Custom"))),
                ruleH("effect", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, protectedTraps),
                ruleH("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, protectedTraps));

        // Depth Amulet
        cardH(r, 8279188L,
                effectH("activate", CARD_ACTIVATION).resolve(ctx -> ctx.keepOnFieldForOpponentTurns(ctx.source(), 3)),
                effectH("block", QUICK)
                        .condition(ctx -> up(ctx.source()) && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                                && ctx.state().battleStep() != BattleStep.DAMAGE && ctx.cardCounter(ctx.source(), BLOCKED) != attackId(ctx))
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, chosen) -> {
                            ctx.setCardCounter(ctx.source(), BLOCKED, attackId(ctx));
                            chosen.forEach(ctx::discard);
                        }))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.negateAttack(); }));

        // Battle Teleportation
        cardH(r, 71652522L, effectH("activate", CARD_ACTIVATION)
                .condition(ctx -> myTurn(ctx) && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.BATTLE)
                        && psychics(ctx).size() == 1)
                .target(Targeting.exactly(1, (ctx, c) -> ownMonster(ctx, c) && ctx.race(c) == MonsterRace.PSYCHIC))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int uid = t.uid, life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (x, c) -> c.uid == uid && c.incarnation() == life);
                    ctx.atEndOfBattlePhase(c2 -> {
                        CardInstance m = c2.state().card(uid);
                        if (m != null && m.incarnation() == life && m.zone() == ZoneType.MONSTER_ZONE && m.controller() == c2.controller())
                            c2.giveControl(m, c2.opponent());
                    });
                }));

        // Damage Translation
        cardH(r, 35268887L, effectH("activate", CARD_ACTIVATION).specialSummons()
                .resolve(ctx -> {
                    ctx.halveEffectDamageThisTurn(ctx.controller());
                    ctx.atEndPhase(c2 -> {
                        for (int n = c2.effectDamageCountThisTurn(c2.controller()); n > 0; n--)
                            if (!c2.specialSummonToken(GHOST_TOKEN, c2.controller(), BattlePosition.FACE_UP_DEFENSE)) break;
                    });
                }));

        // Battle of the Elements
        cardH(r, 60530944L, effectH("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().monstersOnField().stream().allMatch(CardInstance::isFaceUp)
                        && (mixed(ctx, ctx.controller()) || mixed(ctx, ctx.opponent())))
                .resolve(ctx -> {
                    List<CardInstance> leaving = new java.util.ArrayList<>();
                    for (int p : new int[]{ctx.state().turnPlayer(), 1 - ctx.state().turnPlayer()}) {
                        if (!mixed(ctx, p)) continue;
                        List<CardInstance> mine = List.copyOf(ctx.state().player(p).monsters());
                        CardInstance kept = ctx.select(p, "ygocraft.select.keep_attribute", mine, 1, 1).getFirst();
                        Attribute a = ctx.attribute(kept);
                        mine.stream().filter(c -> !ctx.hasAttribute(c, a)).forEach(leaving::add);
                    }
                    leaving.forEach(ctx::sendToGraveyard);
                }));
    }

    private static void boost(EffectContext ctx, int atk) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, atk, 0, EffectContext.Until.END_OF_TURN);
    }

    private static List<CardInstance> faceUpSpellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c != ctx.source() && c.isFaceUp()
                && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)).toList();
    }

    private static List<CardInstance> psychics(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.PSYCHIC).toList();
    }

    private static boolean mixed(EffectContext ctx, int player) {
        return ctx.state().player(player).monsters().stream().map(ctx::attribute).distinct().count() > 1;
    }
}
