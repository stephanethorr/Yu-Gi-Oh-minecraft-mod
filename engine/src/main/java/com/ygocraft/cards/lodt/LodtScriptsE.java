package com.ygocraft.cards.lodt;

import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.cards.rds.RdsScriptsC;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.lodt.LodtScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** LODT, lot E : cartes restantes. */
final class LodtScriptsE {
    private LodtScriptsE() {}

    private static final String STANDBYS = "standbys", SPELL_PENDING = "spell_pending", EQUIPPED = "equipped_uid", ATTRIBUTE = "tualatin_attribute";

    private static List<CardInstance> fieldCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
    }

    private static boolean tributeSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE;
    }

    private static boolean phaseStart(EffectContext ctx, DuelEvent e, Phase phase, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == phase && ctx.state().turnPlayer() == player;
    }

    private static boolean destroyedByBattle(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** « Détruit à votre 2e Standby Phase après l'activation ». */
    private static EffectDefinition secondStandby() {
        return EffectDefinition.builder("expire", CONTINUOUS).onEvent((ctx, e) -> {
            if (!phaseStart(ctx, e, Phase.STANDBY, ctx.controller())) return;
            int n = ctx.cardCounter(ctx.source(), STANDBYS) + 1;
            ctx.setCardCounter(ctx.source(), STANDBYS, n);
            if (n >= 2) ctx.destroy(ctx.source());
        }).build();
    }

    static void register(CardScriptRegistry r) {
        monsters(r);
        spells(r);
        traps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Guardian of Order : 2 monstres LUMIÈRE face recto ; 1 seul exemplaire.
        add(r, SimpleScript.of(71799173L, EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.LIGHT)).count() >= 2
                        && me(ctx).monsters().stream().noneMatch(c -> c.isFaceUp() && Filters.hasName(c, "Guardian of Order"))).build(),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, Filters.self())));
        // Miracle Flipper : 1 seul ; seul attaquable ; détruit au combat, revient chez l'adversaire ; détruit par M/P, détruit 1 monstre.
        add(r, SimpleScript.of(131182L, rule("unique", RestrictionKind.UNIQUE_FACE_UP, Filters.self()),
                rule("taunt", RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> up(ctx.source()) && c != ctx.source()
                        && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()),
                EffectDefinition.builder("cross", TRIGGER).specialSummons().allowedInDamageStep()
                        .when(LodtScriptsE::destroyedByBattle)
                        .resolve(ctx -> ctx.atEndOfBattlePhase(end -> {
                            CardInstance self = end.source();
                            if (self.zone() == ZoneType.GRAVEYARD && end.state().player(end.opponent()).freeMonsterZone() >= 0
                                    && end.canBeSpecialSummoned(self))
                                end.specialSummon(self, end.opponent(), BattlePosition.FACE_UP_ATTACK);
                        })).build(),
                EffectDefinition.builder("revenge", TRIGGER).destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.sentToGraveyardBy(ctx.source()) != null && !ctx.sentToGraveyardBy(ctx.source()).isMonster())
                        .resolve(ctx -> {
                            List<CardInstance> theirs = List.copyOf(foe(ctx).monsters());
                            if (!theirs.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", theirs, 1, 1).getFirst());
                        }).build()).threatensMonsters("revenge", MonsterThreat.ANY_MONSTER));
        // Volcanic Queen : chez l'adversaire en Sacrifiant 1 de ses monstres ; 1000 dommages ; End Phase : Sacrifice ou 1000.
        add(r, SimpleScript.of(63014935L,
                EffectDefinition.builder("procedure", CONTINUOUS).opponentFieldProcedure((ctx, mats) -> mats.size() == 1).build(),
                EffectDefinition.builder("lock", CONTINUOUS).restriction(RestrictionKind.NO_NORMAL_SUMMON_THE_TURN_SUMMONED, (ctx, c) -> false).build(),
                EffectDefinition.builder("queen", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.send_cost", ctx -> fieldCards(ctx).stream()
                                .filter(c -> c != ctx.source() && c.controller() == ctx.controller()).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build(),
                EffectDefinition.builder("upkeep", TRIGGER).inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> phaseStart(ctx, e, Phase.END, ctx.controller()) && up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            List<CardInstance> others = me(ctx).monsters().stream().filter(c -> c != ctx.source() && ctx.canBeTributed(c)).toList();
                            if (!others.isEmpty() && ctx.chooseOption(ctx.controller(), "ygocraft.select.queen_upkeep",
                                    List.of("ygocraft.option.tribute", "ygocraft.option.damage_1000")) == 0)
                                ctx.tribute(ctx.select("ygocraft.select.tribute", others, 1, 1).getFirst());
                            else ctx.inflictDamage(ctx.controller(), 1000);
                        }).build()));
        // Dark Valkyria : Gemini (Normal jusqu'à sa ré-Invocation) ; 1 Compteur Magie, +300 chacun, 1 retiré détruit 1 monstre.
        add(r, SimpleScript.of(83269557L,
                EffectDefinition.builder("gemini", IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "gemini") == 0 && !me(ctx).normalSummonUsed())
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || me(ctx).normalSummonUsed()) return;
                            ctx.useNormalSummon();
                            ctx.setCardCounter(ctx.source(), "gemini", 1);
                        }).build(),
                EffectDefinition.builder("counter", IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "gemini") > 0 && !ctx.usedWhileFaceUp("counter"))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.markUsedWhileFaceUp("counter");
                            ctx.setCardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER, ctx.cardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER) + 1);
                        }).build(),
                EffectDefinition.builder("boost", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * ctx.cardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER), ctx -> 0).build(),
                EffectDefinition.builder("zap", IGNITION).destroysTargets()
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "gemini") > 0 && ctx.cardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER) > 0)
                        .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER) > 0,
                                ctx -> ctx.setCardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER, ctx.cardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER) - 1)))
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())
                .threatensMonsters("zap", MonsterThreat.TARGETED_MONSTER));
        // Goblin Recon Squad : attaque directe réussie, regarde 1 carte au hasard (Magie : au Cimetière) ; puis Défense figée.
        add(r, SimpleScript.of(82324312L, EffectDefinition.builder("recon", TRIGGER).optional().makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                                && b.player() == ctx.opponent() && b.victimUid() < 0)
                        .condition(ctx -> !foe(ctx).hand().isEmpty())
                        .resolve(ctx -> {
                            if (foe(ctx).hand().isEmpty()) return;
                            CardInstance c = foe(ctx).hand().get(ctx.randomIndex(foe(ctx).hand().size()));
                            ctx.reveal(c);
                            if (ctx.isSpellCard(c)) ctx.sendToGraveyard(c);
                        }).build(),
                PsvScripts.restAfterAttacking()));
        // Interplanetary Invader "A" : le monstre qui l'attaque (en Attaque) passe chez son contrôleur à la fin de la Battle Phase.
        add(r, SimpleScript.of(14729426L, EffectDefinition.builder("invader", CONTINUOUS).onEvent((ctx, e) -> {
            CardInstance self = ctx.source();
            if (!(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() != self.uid || self.position() != BattlePosition.FACE_UP_ATTACK) return;
            CardInstance attacker = ctx.state().card(a.attackerUid());
            int incarnation = attacker.incarnation();
            ctx.atEndOfBattlePhase(end -> {
                if (attacker.zone() == ZoneType.MONSTER_ZONE && attacker.incarnation() == incarnation) end.giveControl(attacker, end.controller());
            });
        }).build()));
        // Diskblade Rider : bannit 1 Piège Normal de votre Cimetière, +500 ATK jusqu'à la fin du tour adverse.
        add(r, SimpleScript.of(41113025L, EffectDefinition.builder("disk", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isTrap()
                        && c.data.trapType() == com.ygocraft.engine.card.TrapType.NORMAL))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.banish(t);
                    if (t.zone() == ZoneType.BANISHED && up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 500, 0, EffectContext.Until.END_OF_NEXT_TURN);
                }).build()));
        // Golden Ladybug : à votre Standby Phase, révélez-la depuis la main : 500 LP.
        add(r, SimpleScript.of(87102774L, EffectDefinition.builder("ladybug", TRIGGER).optional()
                .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.source().zone() == ZoneType.HAND)
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.HAND) return;
                    ctx.reveal(ctx.source());
                    ctx.gainLifePoints(ctx.controller(), 500);
                }).build()).recoversLp("ladybug", DamageThreat.CONTROLLER));
        // DUCKER Mobile Cannon : FLIP — 1 monstre Niveau 4 de votre Cimetière en main.
        add(r, SimpleScript.of(14506878L, EffectDefinition.builder("flip", FLIP)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().level() == 4))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));
        // The Lady in Wight : les Zombies Niveau 3 ou moins (autres) sont indestructibles au combat et insensibles aux M/P.
        CardFilter wights = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && !c.data.name().equals("The Lady in Wight")
                && c.data.isMonster() && c.data.monster().level() <= 3 && c.data.monster().race() == MonsterRace.ZOMBIE;
        add(r, SimpleScript.of(40991587L, rule("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, wights),
                rule("spells", RestrictionKind.UNAFFECTED_BY_SPELLS, wights), rule("traps", RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, wights)));
        // Simorgh, Bird of Ancestry : les VENT à 1 Sacrifice de moins ; par Sacrifices VENT seuls, renvoie 2 cartes adverses.
        add(r, SimpleScript.of(86489182L, rule("fewer", RestrictionKind.ONE_FEWER_TRIBUTE, (ctx, c) -> ctx.hasAttribute(c, Attribute.WIND)),
                EffectDefinition.builder("gust", TRIGGER)
                        .when((ctx, e) -> tributeSummoned(ctx, e) && !ctx.tributesOf(ctx.source()).isEmpty()
                                && ctx.tributesOf(ctx.source()).stream().allMatch(c -> ctx.hasAttribute(c, Attribute.WIND)))
                        .resolve(ctx -> {
                            List<CardInstance> theirs = fieldCards(ctx).stream().filter(c -> c.controller() == ctx.opponent()).toList();
                            if (theirs.isEmpty()) return;
                            ctx.select("ygocraft.select.return_to_hand", theirs, 1, Math.min(2, theirs.size())).forEach(ctx::returnToHand);
                        }).build()).threatensMonsters("gust", MonsterThreat.ANY_MONSTER).destroysSpellTraps("gust", ctx -> false));
        // Phantom Dragon : l'adversaire Invoque Spécialement, Invoquez-le de la main ; 2 de vos Zones Monstre inutilisables.
        add(r, SimpleScript.of(49879995L, EffectDefinition.builder("phantom", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial()
                        && ctx.source().zone() == ZoneType.HAND)
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.HAND || me(ctx).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()))) {
                        List<Integer> free = ctx.freeMonsterZoneCodes().stream()
                                .filter(z -> z / 5 == ctx.controller()).limit(2).toList();
                        ctx.blockMonsterZones(ctx.source(), free);
                    }
                }).build()));
        // Magical Exemplar : 2 Compteurs par Magie résolue ; retirez-en N : Invoque un Magicien de Niveau N.
        CardFilter caster = (ctx, c) -> (c.zone() == ZoneType.HAND || c.zone() == ZoneType.GRAVEYARD) && c.owner == ctx.controller()
                && c.data.isMonster() && c.data.monster().race() == MonsterRace.SPELLCASTER && ctx.level(c) > 0
                && ctx.level(c) <= ctx.cardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER) && ctx.canBeSpecialSummoned(c);
        add(r, SimpleScript.of(6061630L, EffectDefinition.builder("charge", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a && ctx.isSpellCardActivation(a))
                        ctx.setCardCounter(ctx.source(), SPELL_PENDING, ctx.cardCounter(ctx.source(), SPELL_PENDING) | 1 << a.number());
                    if (e instanceof DuelEvent.ChainLinkResolved res && (ctx.cardCounter(ctx.source(), SPELL_PENDING) & 1 << res.number()) != 0) {
                        ctx.setCardCounter(ctx.source(), SPELL_PENDING, ctx.cardCounter(ctx.source(), SPELL_PENDING) & ~(1 << res.number()));
                        if (!res.fizzled()) ctx.setCardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER, ctx.cardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER) + 2);
                    }
                }).build(),
                EffectDefinition.builder("exemplar", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                        .cost(Cost.choose("ygocraft.select.special_summon", ctx -> ctx.state().allCards().stream()
                                .filter(c -> caster.test(ctx, c)).toList(), 1, (ctx, chosen) -> {
                            CardInstance c = chosen.getFirst();
                            ctx.setCostValue(c.uid);
                            ctx.setCardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER, ctx.cardCounter(ctx.source(), com.ygocraft.cards.mfc.MfcScripts.SPELL_COUNTER) - ctx.level(c));
                        }))
                        .resolve(ctx -> {
                            CardInstance c = ctx.state().card(ctx.costValue());
                            if (c != null && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.GRAVEYARD) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build()));
        // Maniacal Servant : à la Standby Phase adverse, bannit des TÉNÈBRES du Cimetière : +500 DEF chacun jusqu'à la End Phase.
        add(r, SimpleScript.of(33455338L, EffectDefinition.builder("maniacal", TRIGGER).optional().oncePerTurn()
                .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()))
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.chooseUpTo("ygocraft.select.banish_cost", ctx -> me(ctx).graveyard().stream()
                                .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK)).toList(), 40,
                        (ctx, chosen) -> { ctx.setCostValue(chosen.size()); chosen.forEach(ctx::banish); }))
                .resolve(ctx -> {
                    if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 0, 500 * ctx.costValue(), EffectContext.Until.END_OF_TURN);
                }).build()));
        // Tualatin : vos monstres (2+) tous détruits au combat au tour adverse ; Invoqué, il bannit un Attribut du jeu.
        add(r, SimpleScript.of(27769400L, EffectDefinition.builder("tualatin", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.HAND
                                && ctx.state().turnPlayer() == ctx.opponent() && me(ctx).monsters().isEmpty()
                                && ctx.battleLossesThisTurn().size() >= 2
                                && ctx.battleLossesThisTurn().stream().allMatch(c -> c.zone() == ZoneType.GRAVEYARD))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.HAND || me(ctx).freeMonsterZone() < 0) return;
                            Attribute[] all = Attribute.values();
                            int chosen = ctx.chooseOption(ctx.controller(), "ygocraft.select.declare_attribute",
                                    java.util.Arrays.stream(all).map(a -> "ygocraft.attribute." + a.name().toLowerCase()).toList());
                            if (!ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                            ctx.setCardCounter(self, ATTRIBUTE, chosen + 1);
                            ctx.destroyAll(ctx.state().monstersOnField().stream()
                                    .filter(c -> c != self && c.isFaceUp() && ctx.hasAttribute(c, all[chosen])).toList());
                        }).build(),
                rule("no_summon", RestrictionKind.NO_NORMAL_SUMMON, LodtScriptsE::barredByTualatin),
                rule("no_special", RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED, LodtScriptsE::barredByTualatin))
                .threatensMonsters("tualatin", MonsterThreat.ANY_MONSTER));
        // Divine Knight Ishzark : les monstres qu'il détruit au combat sont bannis.
        add(r, SimpleScript.of(57902462L, rule("banish", RestrictionKind.BANISH_BATTLE_VICTIMS, Filters.self())));
        // Angel O7 : Invoqué par Sacrifice, les effets des monstres ne peuvent pas être activés.
        add(r, SimpleScript.of(56784842L, rule("o7", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                (ctx, c) -> c.data.isMonster() && ctx.wasTributeSummoned(ctx.source()))));
        // Maximum Six : Invoqué par Sacrifice, +200 x dé.
        add(r, SimpleScript.of(30707994L, EffectDefinition.builder("six", TRIGGER).when(LodtScriptsE::tributeSummoned)
                .resolve(ctx -> {
                    int die = ctx.rollDie();
                    if (up(ctx.source())) ctx.modifyStats(ctx.source(), 200 * die, 0);
                }).build()));
        // Fog King : 0 ou 1 Sacrifice (Invocation seule), ATK = somme des ATK d'origine ; personne ne peut Sacrifier.
        add(r, SimpleScript.of(6614221L,
                EffectDefinition.builder("free", CONTINUOUS).restriction(RestrictionKind.MAY_SUMMON_WITHOUT_TRIBUTES, Filters.self())
                        .onEvent((ctx, e) -> {
                            if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP && !s.type().isSpecial())
                                ctx.setOriginalAtk(ctx.source(), ctx.tributesOf(ctx.source()).stream().mapToInt(c -> Math.max(0, ctx.originalAtk(c))).sum(), null);
                        }).build(),
                rule("one", RestrictionKind.MAY_TRIBUTE_ONE, Filters.self()),
                rule("not_set", RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET, Filters.self()),
                rule("no_tributes", RestrictionKind.NO_TRIBUTES, (ctx, c) -> false)));
        // Fossil Dyna Pachycephalo : retourné, détruit les monstres Invoqués Spécialement ; aucune Invocation Spéciale.
        add(r, SimpleScript.of(42009836L, EffectDefinition.builder("dyna", TRIGGER).when(RdsScriptsC::flippedFaceUp)
                        .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream().filter(ctx::wasSpecialSummoned).toList())).build(),
                rule("lock", RestrictionKind.NO_SPECIAL_SUMMONS, (ctx, c) -> false)).threatensMonsters("dyna", MonsterThreat.ANY_MONSTER));
    }

    private static boolean barredByTualatin(EffectContext ctx, CardInstance c) {
        int a = ctx.cardCounter(ctx.source(), ATTRIBUTE);
        return a > 0 && c.data.isMonster() && c.controller() == ctx.opponent() && ctx.hasAttribute(c, Attribute.values()[a - 1]);
    }

    private static void spells(CardScriptRegistry r) {
        // Demise of the Land : l'adversaire Invoque Spécialement, activez 1 Magie de Terrain du Deck.
        add(r, SimpleScript.of(48934760L, act()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial())
                        && !fields(ctx).isEmpty())
                .resolve(ctx -> {
                    if (fields(ctx).isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.activate_field", fields(ctx), 1, 1).getFirst();
                    ctx.activateFieldSpell(f);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Cup of Ace : Face, vous piochez 2 ; Pile, l'adversaire.
        add(r, SimpleScript.of(37812118L, act().drawsCards().resolve(ctx -> ctx.draw(ctx.tossCoin() ? ctx.controller() : ctx.opponent(), 2)).build()));
        // Light of Redemption : 800 LP, 1 monstre LUMIÈRE banni revient en main.
        add(r, SimpleScript.of(2362787L, act().cost(Cost.payLp(800))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                        && c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));
        // Mystical Cards of Light : bloque 1 Zone Magie/Piège ; avec une autre, piochez 2 au lieu de 1.
        add(r, SimpleScript.of(48356796L, act().resolve(ctx -> {
                    List<Integer> free = ctx.unusedSpellTrapZoneCodes().stream().filter(z -> z / 5 == 2 + ctx.controller()).limit(1).toList();
                    if (!free.isEmpty()) ctx.blockMonsterZones(ctx.source(), free);
                }).build(),
                EffectDefinition.builder("draw", TRIGGER).optional().drawsCards()
                        .when((ctx, e) -> phaseStart(ctx, e, Phase.DRAW, ctx.controller()) && ctx.normalDrawPending())
                        .condition(ctx -> up(ctx.source()) && me(ctx).spellTraps().stream()
                                .anyMatch(c -> c != ctx.source() && up(c) && c.data.id() == 48356796L))
                        .resolve(ctx -> {
                            if (!ctx.normalDrawPending()) return;
                            ctx.skipNormalDraw();
                            ctx.draw(ctx.controller(), 2);
                        }).build()));
        // Level Tuning : -1 Niveau à tous vos monstres face recto jusqu'à la End Phase.
        add(r, SimpleScript.of(74741494L, act().condition(ctx -> me(ctx).monsters().stream().anyMatch(CardInstance::isFaceUp))
                .resolve(ctx -> me(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList()
                        .forEach(c -> ctx.setLevelThisTurn(c, Math.max(1, ctx.level(c) - 1)))).build()));
        // Deck Lockdown : ni recherche ni Invocation Spéciale depuis le Deck ; détruit à votre 2e Standby Phase.
        add(r, SimpleScript.of(1149109L, act().build(), rule("lockdown", RestrictionKind.DECK_LOCKED, (ctx, c) -> false), secondStandby()));
        // Ribbon of Rebirth : le monstre équipé détruit au combat revient à la End Phase.
        add(r, SimpleScript.of(37534148L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(ctx.source(), EQUIPPED, t.uid + 1);
                        }).build(),
                EffectDefinition.builder("ribbon", CONTINUOUS).onEvent(EventListener.alsoJustSentToGraveyard(EventListener.batch((ctx, events) -> {
                    CardInstance self = ctx.source();
                    int uid = (up(self) ? ctx.cardCounter(self, EQUIPPED) : ctx.previousCardCounter(self, EQUIPPED)) - 1;
                    if (events.stream().noneMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == uid)) return;
                    ctx.atEndPhase(end -> {
                        CardInstance m = end.state().card(uid);
                        if (m != null && m.zone() == ZoneType.GRAVEYARD && end.state().player(end.controller()).freeMonsterZone() >= 0
                                && end.canBeSpecialSummoned(m)) end.specialSummon(m, end.controller(), BattlePosition.FACE_UP_ATTACK);
                    });
                }))).build()));
        // Golden Bamboo Sword : avec une Magie d'Équipement « Bamboo Sword », piochez 2.
        add(r, SimpleScript.of(74029853L, act().drawsCards()
                .condition(ctx -> me(ctx).spellTraps().stream().anyMatch(c -> c != ctx.source() && up(c)
                        && c.data.spellType() == SpellType.EQUIP && c.data.name().contains("Bamboo Sword")))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));
        // Wetlands : Aqua / EAU / Niveau 2 ou moins : +1200 ATK.
        add(r, SimpleScript.of(2084239L, act().build(), EffectDefinition.builder("boost", CONTINUOUS).aura(new StatAura(
                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.race(c) == MonsterRace.AQUA
                        && ctx.hasAttribute(c, Attribute.WATER) && ctx.level(c) <= 2, 1200, 0)).build()));
        // Union Attack : 1 monstre gagne l'ATK des autres en Attaque pour cette Battle Phase, sans dommages ; les autres n'attaquent pas.
        add(r, SimpleScript.of(60399954L, act()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.controller() && me(ctx).monsters().size() >= 1)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    List<CardInstance> others = me(ctx).monsters().stream()
                            .filter(c -> c != t && c.position() == BattlePosition.FACE_UP_ATTACK).toList();
                    int sum = others.stream().mapToInt(ctx::effectiveAtk).sum();
                    ctx.modifyStatsUntil(t, sum, 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                    ctx.restrictThisTurn(RestrictionKind.NO_BATTLE_DAMAGE_FROM, (c2, c) -> c == t);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> others.contains(c));
                }).build()));
        // Owner's Seal : chaque monstre retourne à son propriétaire.
        add(r, SimpleScript.of(9720537L, act()
                .condition(ctx -> ctx.state().monstersOnField().stream().anyMatch(c -> c.controller() != c.owner))
                .resolve(ctx -> ctx.state().monstersOnField().stream().filter(c -> c.controller() != c.owner).toList()
                        .forEach(c -> ctx.giveControl(c, c.owner))).build()));
        // Dangerous Machine Type-6 : dé à chacune de vos Standby Phases.
        add(r, SimpleScript.of(76895648L, act().build(), EffectDefinition.builder("machine", TRIGGER)
                .makesDiscard().drawsCards().destroysTargets()
                .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && up(ctx.source()))
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    int die = ctx.rollDie();
                    ctx.andThen(next -> dangerousMachine(next, die));       // la question vient après le dé
                }).build())
                .threatensMonsters("machine", MonsterThreat.ANY_MONSTER));
    }

    private static void dangerousMachine(EffectContext ctx, int die) {
                    switch (die) {
                        case 1 -> discardOne(ctx, ctx.controller());
                        case 2 -> discardOne(ctx, ctx.opponent());
                        case 3 -> ctx.draw(ctx.controller(), 1);
                        case 4 -> ctx.draw(ctx.opponent(), 1);
                        case 5 -> {
                            if (!foe(ctx).monsters().isEmpty())
                                ctx.destroy(ctx.select("ygocraft.select.destroy", List.copyOf(foe(ctx).monsters()), 1, 1).getFirst());
                        }
                        default -> ctx.destroy(ctx.source());
                    }
    }

    private static void discardOne(EffectContext ctx, int player) {
        List<CardInstance> hand = List.copyOf(ctx.state().player(player).hand());
        if (!hand.isEmpty()) ctx.discard(ctx.select(player, "ygocraft.select.discard", hand, 1, 1).getFirst());
    }

    private static List<CardInstance> fields(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isSpell() && c.data.spellType() == SpellType.FIELD).toList();
    }

    private static void traps(CardScriptRegistry r) {
        // Limit Reverse : ranime 1 monstre de 1000 ATK ou moins ; passé en Défense, le monstre et le Piège sont détruits.
        add(r, SimpleScript.of(27551L, act().specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1000
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK)))
                        .resolve(ctx -> reviveLinked(ctx, ctx.target(0))).build(),
                leavesWithMonster(),
                EffectDefinition.builder("defense", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PositionChanged p) || !p.position().isDefense()) return;
                    for (CardInstance m : linked(ctx))
                        if (m.uid == p.uid()) {
                            CardInstance self = ctx.source();
                            ctx.destroy(m);
                            ctx.destroy(self);
                        }
                }).build()));
        // Tour of Doom : à la Standby Phase adverse, pièce : Face bloque l'adversaire ce tour, Pile vous bloque au vôtre.
        add(r, SimpleScript.of(62784717L, act().build(), EffectDefinition.builder("tour", TRIGGER)
                .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()) && up(ctx.source()))
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    boolean heads = ctx.tossCoin();
                    int who = heads ? ctx.opponent() : ctx.controller();
                    int turn = ctx.state().turnNumber() + (heads ? 0 : 1);
                    ctx.banNormalSummons(who, turn, turn, false, true);
                }).build()));
        // Destruction Jammer : défaussez 1, annulez un effet qui détruirait un monstre.
        add(r, SimpleScript.of(98956134L, act()
                .condition(ctx -> ctx.respondingTo() != null && ctx.threatensMonsters(ctx.respondingTo()))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()).threatensMonsters("activate", MonsterThreat.NEGATED_MONSTER));
        // Gladiator Lash : vous Invoquez Spécialement une « Gladiator Beast », l'adversaire défausse 1 carte.
        add(r, SimpleScript.of(97234686L, act().makesDiscard()
                .condition(ctx -> !foe(ctx).hand().isEmpty() && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s
                        && s.player() == ctx.controller() && s.type().isSpecial() && ctx.state().card(s.uid()) != null
                        && Filters.isArchetype(ctx.state().card(s.uid()), "Gladiator Beast")))
                .resolve(ctx -> discardOne(ctx, ctx.opponent())).build()));
        // Sanguine Swamp : les M/P face verso ne s'activent pas ; détruit avec toute autre M/P chez vous, et à la 2e Standby.
        add(r, SimpleScript.of(60627999L, act().build(),
                rule("swamp", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> c != ctx.source()
                        && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && !c.isFaceUp()),
                rule("alone", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> me(ctx).spellTraps().size() <= 1),
                secondStandby()));
        // Lucky Chance : une fois par Chaîne, un lancer d'Arcana : devinez, piochez 1 si juste.
        add(r, SimpleScript.of(96012004L, act().build(),
                EffectDefinition.builder("lucky", QUICK).drawsCards().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().effect().key().equals("arcana_toss"))
                        .cost(Cost.declaring("ygocraft.select.call_coin", ctx -> List.of("ygocraft.option.heads", "ygocraft.option.tails")))
                        .resolve(ctx -> {
                            boolean heads = ctx.costValue() == 0;
                            int owner = ctx.controller(), turn = ctx.state().turnNumber();
                            boolean[] done = {false};
                            ctx.watchEvents(turn, (c2, e) -> {
                                if (done[0] || !(e instanceof DuelEvent.CoinTossed t)) return false;
                                done[0] = true;
                                if (t.heads() == heads) c2.draw(owner, 1);
                                return true;
                            });
                        }).build()));
        // Summon Limit : 2 Invocations par joueur et par tour.
        add(r, SimpleScript.of(23516703L, act().build(), rule("limit", RestrictionKind.SUMMON_LIMIT_TWO, (ctx, c) -> false)));
        // Dice Try! : annule une carte ou un effet à dé et la détruit.
        add(r, SimpleScript.of(59905358L, act()
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && ctx.respondingTo().source().data.text().contains("six-sided die"))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()).destroysSpellTraps("activate", ctx -> true)
                .threatensMonsters("activate", MonsterThreat.NEGATED_MONSTER));
    }
}
