package com.ygocraft.cards.glas;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.glas.GlasScripts.add;
import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.cards.glas.GlasScripts.samurai;
import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;
import static com.ygocraft.engine.effect.EffectContext.SECOND_ATTACK_COUNTER;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** GLAS, lot C : HEROs, Fusions, « Six Samurai », Gemini, « Alien » et les autres monstres. */
final class GlasScriptsC {
    private GlasScriptsC() {}

    private static boolean onMyTurn(EffectContext ctx) { return ctx.state().turnPlayer() == ctx.controller(); }

    /** Une des 2 faces de Fusion « Evil HERO » : Invoquée seulement par l'effet de « Dark Fusion ». */
    private static EffectDefinition darkOnly() {
        return rule("dark_only", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()
                && (ctx.resolvingLink() == null || !Filters.hasName(ctx.resolvingLink().source(), "Dark Fusion")));
    }

    private static EffectDefinition pierce() { return rule("pierce", RestrictionKind.PIERCING, Filters.self()); }

    private static List<CardInstance> foeFaceUp(EffectContext ctx) {
        return foe(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
    }

    private static boolean fiend(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND; }

    private static SimpleScript geminiOnly(long id, EffectDefinition... own) { return SimpleScript.of(id, own); }

    /** Destruction d'un monstre visé (« you can target … destroy that target »). */
    private static EffectDefinition.Builder strike(String key, com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return EffectDefinition.builder(key, IGNITION).destroysTargets().threatensMonsters()
                .target(Targeting.exactly(1, f))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); });
    }

    private static CardInstance neosFusionReturnable(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && c.isFaceUp() && c.data.isMonster()
                && c.data.monster().frame() == MonsterFrame.FUSION && c.data.text().contains("\"Elemental HERO Neos\"") ? c : null;
    }

    static void register(CardScriptRegistry r) {
        // ---------------------------------------------------------------- Evil HERO
        add(r, SimpleScript.of(58554959L, pierce(),                                                   // Malicious Edge
                rule("one_tribute", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> !foe(ctx).monsters().isEmpty())));

        add(r, SimpleScript.of(95943058L,                                                             // Infernal Gainer
                EffectDefinition.builder("overclock", IGNITION).ignitionDuring(Phase.MAIN1)
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && c.controller() == ctx.controller() && c != ctx.source() && fiend(ctx, c)))
                        .cost(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.setCardCounter(ctx.target(0), SECOND_ATTACK_COUNTER, 1);
                            CardInstance self = ctx.source();
                            int back = ctx.state().turnNumber() + 4;                      // votre 2e Standby Phase après celle-ci
                            ctx.watchEvents(back, (c2, e) -> {
                                if (!(e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && c2.state().turnNumber() == back)) return false;
                                if (self.zone() == ZoneType.BANISHED)
                                    c2.applyOutsideChain(c3 -> c3.specialSummon(self, self.owner, BattlePosition.FACE_UP_ATTACK));
                                return true;
                            });
                        }).build()));

        add(r, SimpleScript.of(22160245L, darkOnly(), pierce(),                                       // Inferno Wing
                EffectDefinition.builder("scorch", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()))
                        .resolve(ctx -> ctx.destroyedByBattleThisTurn(ctx.source()).stream().reduce((a, b) -> b)
                                .ifPresent(c -> ctx.inflictDamage(ctx.opponent(),
                                        Math.max(0, Math.max(c.data.monster().atk(), c.data.monster().def()))))).build()));

        add(r, SimpleScript.of(21947653L, darkOnly(),                                                 // Lightning Golem
                strike("bolt", Filters.monsterOnField()).oncePerTurn().build()));

        add(r, SimpleScript.of(58332301L, darkOnly(),                                                 // Dark Gaia
                EffectDefinition.builder("mass", CONTINUOUS).originalStats(ctx -> ctx.cardCounter(ctx.source(), "gaia_atk"), ctx -> 0).build(),
                EffectDefinition.builder("shove", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        .condition(ctx -> foe(ctx).monsters().stream().anyMatch(c -> c.position().isDefense()))
                        .resolve(ctx -> foe(ctx).monsters().stream().filter(c -> c.position().isDefense()).toList()
                                .forEach(c -> ctx.flipWithoutEffect(c, BattlePosition.FACE_UP_ATTACK))).build()));

        // ---------------------------------------------------------------- Elemental HERO
        add(r, SimpleScript.of(60493189L, pierce(),                                                   // Plasma Vice
                rule("fusion_only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                strike("plasma", (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && c.position().isAttack())
                        .condition(ctx -> !me(ctx).hand().isEmpty())
                        .cost(com.ygocraft.cards.mfc.MfcScripts.discardOne())
                        .build()));

        add(r, SimpleScript.of(17032740L,                                                             // Chaos Neos
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 3
                        && mats.stream().anyMatch(c -> Filters.hasName(c, "Elemental HERO Neos"))
                        && mats.stream().anyMatch(c -> Filters.hasName(c, "Neo-Spacian Dark Panther"))
                        && mats.stream().anyMatch(c -> Filters.hasName(c, "Neo-Spacian Glow Moss"))).build(),
                rule("to_deck", RestrictionKind.CONTACT_MATERIALS_TO_DECK, (ctx, c) -> false),
                rule("only_extra", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                EffectDefinition.builder("retreat", TRIGGER).oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.returnToHand(ctx.source());                                       // Fusion : retourne à l'Extra Deck
                            ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList()
                                    .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE));
                        }).build(),
                EffectDefinition.builder("chaos", IGNITION).oncePerTurn().ignitionDuring(Phase.MAIN1).threatensMonsters()
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> {
                            long heads = ctx.tossCoins(3).stream().filter(b -> b).count();
                            if (heads == 3) ctx.destroyAll(new ArrayList<>(foe(ctx).monsters()));
                            else if (heads == 2) ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                    (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == c2.opponent());
                            else if (heads == 1) me(ctx).monsters().stream().toList().forEach(ctx::returnToHand);
                        }).build()));

        add(r, SimpleScript.of(3897065L,                                                              // Stealth Union
                EffectDefinition.builder("assimilate", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c != ctx.source()
                                && ctx.race(c) != MonsterRace.MACHINE))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && up(ctx.source()) && ctx.equipMonster(ctx.target(0), ctx.source()))
                                ctx.setCardCounter(ctx.source(), "union_equip", 1);
                        }).build(),
                rule("sweep", RestrictionKind.ATTACKS_ALL_MONSTERS, (ctx, c) -> c == ctx.source()
                        && ctx.cardCounter(ctx.source(), "union_equip") == 1
                        && ctx.state().allCards().stream().anyMatch(q -> q.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(q) == c && q.data.isMonster())),
                pierce(),
                EffectDefinition.builder("halved", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        ctx.setOriginalAtk(ctx.source(), 1800, EffectContext.Until.END_OF_DAMAGE_STEP);
                }).build()));

        add(r, SimpleScript.of(64463828L, rule("gemini_live", RestrictionKind.GEMINI_MONSTERS_HAVE_EFFECTS, Filters.self())));  // Raptinus

        // ---------------------------------------------------------------- « Six Samurai »
        add(r, SimpleScript.of(38280762L,                                                             // Enishi
                EffectDefinition.builder("procedure", CONTINUOUS).banishingProcedure(2, (ctx, c) -> samurai(c)).build(),
                strike("edict", Filters.faceUpMonster()).oncePerTurn()
                        .cost(Cost.of(ctx -> true, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                        .build()));

        add(r, new SimpleScript(65685470L, com.ygocraft.cards.mfc.MfcScripts.union(                   // Spirit of the Six Samurai
                (ctx, c) -> c.isFaceUp() && samurai(c), 500, 500, false, true,
                EffectDefinition.builder("spirit_draw", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.unionHolder(ctx.source()) != null
                                && ctx.destroyedByBattleThisTurn(ctx.unionHolder(ctx.source())).stream().anyMatch(c -> c.uid == d.uid()))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build())));

        // ---------------------------------------------------------------- Gemini
        add(r, geminiOnly(76520646L,                                                                  // Infinity Dark
                EffectDefinition.builder("twist", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.changePosition(t, t.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }).build()));

        add(r, geminiOnly(3918345L, rule("mirror", RestrictionKind.REFLECT_BATTLE_DAMAGE, Filters.self())));   // Magical Reflect Slime

        add(r, geminiOnly(39303359L, com.ygocraft.cards.tlm.TlmScriptsB.gearLock()));                 // Ancient Gear Knight

        add(r, geminiOnly(38468214L,                                                                  // Alien Hypno
                EffectDefinition.builder("hypnosis", IGNITION)
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && ctx.controlCanChange())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c.isFaceUp() && ctx.cardCounter(c, A_COUNTER) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.takeControlWhileOnField(t)) ctx.setCardCounter(t, "hypnotized", ctx.source().uid + 1);
                        }).build(),
                EffectDefinition.builder("fade", TRIGGER).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && onMyTurn(ctx) && up(ctx.source())
                                && me(ctx).monsters().stream().anyMatch(m -> ctx.cardCounter(m, "hypnotized") == ctx.source().uid + 1))
                        .resolve(ctx -> me(ctx).monsters().stream().filter(m -> ctx.cardCounter(m, "hypnotized") == ctx.source().uid + 1).toList()
                                .forEach(m -> {
                                    int left = ctx.cardCounter(m, A_COUNTER) - 1;
                                    if (left >= 0) ctx.setCardCounter(m, A_COUNTER, left);
                                    if (left <= 0) ctx.destroy(m);
                                })).build()));

        // ---------------------------------------------------------------- Aliens
        add(r, SimpleScript.of(91070115L,                                                             // Alien Telepath
                EffectDefinition.builder("probe", IGNITION).oncePerTurn().destroysTargets()
                        .condition(ctx -> foeFaceUp(ctx).stream().anyMatch(c -> ctx.cardCounter(c, A_COUNTER) > 0))
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .cost(Cost.choose("ygocraft.select.a_counter", ctx -> foeFaceUp(ctx).stream().filter(c -> ctx.cardCounter(c, A_COUNTER) > 0).toList(), 1,
                                (ctx, chosen) -> ctx.setCardCounter(chosen.getFirst(), A_COUNTER, ctx.cardCounter(chosen.getFirst(), A_COUNTER) - 1)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())
                .destroysSpellTraps("probe", ctx -> true));

        // ---------------------------------------------------------------- Autres monstres
        add(r, SimpleScript.of(61538782L,                                                             // Truckroid
                EffectDefinition.builder("load", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()))
                        .resolve(ctx -> ctx.destroyedByBattleThisTurn(ctx.source()).stream().reduce((a, b) -> b).ifPresent(m -> {
                            if (up(ctx.source()) && m.zone() == ZoneType.GRAVEYARD) {
                                int atk = Math.max(0, m.data.monster().atk());
                                if (ctx.equipMonster(m, ctx.source())) ctx.adjustEquipBonus(m, atk, 0);
                            }
                        })).build()));

        add(r, SimpleScript.of(98049038L,                                                             // Stealthroid
                GlasScriptsB.battledNote(),
                EffectDefinition.builder("sabotage", TRIGGER).destroysTargets()
                        .when((ctx, e) -> GlasScriptsB.endOfBattleAfterFighting(ctx, e) && ctx.source().attacksThisTurn() > 0
                                && me(ctx).monsters().stream().anyMatch(c -> c != ctx.source() && c.isFaceUp() && Filters.isArchetype(c, "roid")))
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())
                .destroysSpellTraps("sabotage", ctx -> true));

        add(r, SimpleScript.of(984114L,                                                               // Expressroid
                EffectDefinition.builder("freight", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && Filters.isArchetype(c, "roid") && !Filters.hasName(c, "Expressroid")))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)).build()));

        add(r, SimpleScript.of(30525991L,                                                             // Witch Doctor of Sparta
                EffectDefinition.builder("hex", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.DECK && m.to() == ZoneType.MONSTER_ZONE)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));

        add(r, SimpleScript.of(66707058L, rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),   // Goblin Black Ops
                com.ygocraft.cards.psv.PsvScripts.restAfterAttacking()));

        add(r, SimpleScript.of(2196767L,                                                              // Gambler of Legend
                EffectDefinition.builder("wager", IGNITION).oncePerTurn().threatensMonsters().makesDiscard()
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> {
                            long heads = ctx.tossCoins(3).stream().filter(b -> b).count();
                            if (heads == 3) ctx.destroyAll(new ArrayList<>(foe(ctx).monsters()));
                            else if (heads == 2) ctx.discardRandom(ctx.opponent(), 1);
                            else if (heads == 1) {
                                List<CardInstance> mine = new ArrayList<>(me(ctx).monsters());
                                me(ctx).spellTraps().stream().filter(c -> !mine.contains(c)).forEach(mine::add);
                                if (!mine.isEmpty()) ctx.andThen(next -> next.destroy(next.select("ygocraft.select.destroy", mine, 1, 1).getFirst()));
                            } else me(ctx).hand().stream().toList().forEach(ctx::discard);
                        }).build())
                .destroysSpellTraps("wager", ctx -> !me(ctx).spellTraps().isEmpty()));

        add(r, SimpleScript.of(64262809L,                                                             // Dragon Ice
                rule("alone", RestrictionKind.SUMMON_REQUIRES, (ctx, c) -> ctx.state().monstersOnField().stream()
                        .noneMatch(m -> m != ctx.source() && m.isFaceUp() && Filters.hasName(m, "Dragon Ice"))),
                EffectDefinition.builder("thaw", TRIGGER).optional().specialSummons().fromHand()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.SPECIAL && s.player() == ctx.opponent()
                                && (ctx.source().zone() == ZoneType.HAND || ctx.source().zone() == ZoneType.GRAVEYARD))
                        .condition(ctx -> !me(ctx).hand().stream().filter(c -> c != ctx.source()).toList().isEmpty()
                                && me(ctx).freeMonsterZone() >= 0)
                        .cost(com.ygocraft.cards.mfc.MfcScripts.discardOne())
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND || ctx.source().zone() == ZoneType.GRAVEYARD)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }).build()));

        add(r, SimpleScript.of(91250514L,                                                             // Tongue Twister
                EffectDefinition.builder("noted", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.wasTributeSummoned(ctx.source()))
                        ctx.setCardCounter(ctx.source(), "tongue", 1);
                }).build(),
                EffectDefinition.builder("spit", TRIGGER).drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), "tongue") == 1)
                        .resolve(ctx -> {
                            ctx.draw(ctx.controller(), 2);
                            if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.banish(ctx.source());
                        }).build()));

        add(r, SimpleScript.of(27655513L,                                                             // Skreech
                EffectDefinition.builder("sink", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        .resolve(ctx -> {
                            List<CardInstance> water = me(ctx).deck().stream()
                                    .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER)).toList();
                            int n = Math.min(2, water.size());
                            if (n > 0) ctx.select("ygocraft.select.search_deck", water, n, n).forEach(ctx::sendToGraveyard);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        add(r, SimpleScript.of(54040221L,                                                             // Royal Firestorm Guards
                EffectDefinition.builder("rekindle", TRIGGER).drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.SPECIAL)
                        .target(Targeting.exactly(4, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.PYRO))
                        .resolve(ctx -> {
                            if (!ctx.targets().stream().allMatch(ctx::isStillValidTarget)) return;
                            ctx.targets().forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                            ctx.draw(ctx.controller(), 2);
                        }).build()));

        add(r, SimpleScript.of(28297833L,                                                             // Necroface
                EffectDefinition.builder("gather", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.SPECIAL)
                        .resolve(ctx -> {
                            List<CardInstance> banished = ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.BANISHED).toList();
                            int main = 0;
                            for (CardInstance c : banished) {
                                if (!c.data.isExtraDeck()) main++;
                                ctx.shuffleIntoDeckOf(c, c.owner);
                            }
                            if (up(ctx.source()) && main > 0) ctx.modifyStats(ctx.source(), 100 * main, 0);
                        }).build(),
                EffectDefinition.builder("devour", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.BANISHED)
                        .resolve(ctx -> {
                            for (int p = 0; p < 2; p++)
                                ctx.state().player(p).deck().stream().limit(5).toList().forEach(ctx::banish);
                        }).build()));
    }
}
