package com.ygocraft.cards.ltgy;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.redu.ReduScriptsC;
import com.ygocraft.engine.card.Attribute;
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

import java.util.ArrayList;
import java.util.List;

/** Lord of the Tachyon Galaxy, lot F. */
final class LtgyScriptsF {
    private LtgyScriptsF() {}

    static void register(CardScriptRegistry r) {
        spellbooks(r);
        monsters(r);
        xyz(r);
        spellsAndTraps(r);
    }

    // ------------------------------------------------------------------ Prophétie / « Spellbook »

    private static void spellbooks(CardScriptRegistry r) {
        // Wheel of Prophecy
        r.register(SimpleScript.of(65961085L, on("wheel", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || !s.type().isSpecial()) return false;
                    CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
                    return by != null && by.data.isMonster() && ctx.race(by) == MonsterRace.SPELLCASTER;
                })
                .target(Targeting.upTo(99, (ctx, c) -> banishedBook(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (back.isEmpty()) return;
                    back.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    ctx.state().allCards().stream().filter(c -> banishedBook(ctx, c)).toList().forEach(ctx::sendToGraveyard);
                }).build()));

        // Spellbook of Judgment
        r.register(SimpleScript.of(46448938L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .resolve(ctx -> {
                    int after = ctx.activationsThisTurn().size();
                    ctx.atEndPhase(later -> later.applyOutsideChain(free -> judgment(free, after)));   // choix : hors chaîne
                }).build()));

        // Spellbook of Miracles
        r.register(SimpleScript.of(43841694L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(new Targeting(2, 3, (ctx, c) -> banishedBook(ctx, c) || miracleXyz(ctx, c))
                        .withSetRule((ctx, s) -> s.stream().filter(c -> c.data.isMonster()).count() == 1))
                .resolve(ctx -> {
                    CardInstance xyz = ctx.targets().stream().filter(c -> c.data.isMonster()).findFirst().orElse(null);
                    if (xyz == null || !ctx.isStillValidTarget(xyz) || !ctx.canBeSpecialSummoned(xyz)) return;
                    if (!ctx.specialSummon(xyz, ctx.controller(), ctx.choosePosition(xyz))) return;
                    List<CardInstance> books = ctx.targets().stream().filter(c -> c.data.isSpell() && ctx.isStillValidTarget(c)).toList();
                    if (books.isEmpty()) return;
                    ctx.then();
                    books.forEach(c -> ctx.attachMaterial(c, ctx.state().card(xyz.uid)));
                }).build()));
    }

    private static boolean book(CardInstance c) { return c.data.isSpell() && Filters.isArchetype(c, "Spellbook"); }

    private static boolean banishedBook(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller() && book(c);
    }

    private static boolean miracleXyz(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && c.data.monster().isXyz()
                && ctx.race(c) == MonsterRace.SPELLCASTER && ctx.canBeSpecialSummoned(c);
    }

    /** End Phase de Spellbook of Judgment : {@code after} activations avaient eu lieu à sa résolution. */
    private static void judgment(EffectContext ctx, int after) {
        var all = ctx.activationsThisTurn();
        int n = (int) all.subList(Math.min(after, all.size()), all.size()).stream()
                .filter(a -> a.card() && a.data().isSpell() && !a.negated()).count();
        List<CardInstance> books = me(ctx).deck().stream()
                .filter(c -> book(c) && !Filters.hasName(c, "Spellbook of Judgment")).toList();
        if (n == 0 || books.isEmpty()) return;
        List<CardInstance> found = ctx.selectRevealed("ygocraft.select.add_to_hand", books, 1, Math.min(n, books.size()));
        found.forEach(ctx::returnToHand);
        int added = (int) found.stream().filter(c -> c.zone() == ZoneType.HAND).count();
        ctx.applyOutsideChain(next -> {
            List<CardInstance> casters = added == 0 || me(next).freeMonsterZone() < 0 ? List.of() : me(next).deck().stream()
                    .filter(c -> c.data.isMonster() && next.race(c) == MonsterRace.SPELLCASTER && next.levelAtMost(c, added)
                            && next.canBeSpecialSummoned(c)).toList();
            List<CardInstance> pick = casters.isEmpty() ? List.of() : next.select("ygocraft.select.special_summon", casters, 0, 1);
            if (!pick.isEmpty()) {
                next.then();
                next.specialSummon(pick.getFirst(), next.controller(), next.choosePosition(pick.getFirst()));
            }
            next.shuffleDeck(next.controller());
        });
    }

    // ------------------------------------------------------------------ Monstres

    private static void monsters(CardScriptRegistry r) {
        // Madolche Hootcake
        r.register(SimpleScript.of(91350799L, ReduScriptsC.flee(),
                on("ferry", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanishFromGraveyard() && !madolches(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.banish(t);
                            if (t.zone() != ZoneType.BANISHED) return;
                            ctx.andThen(next -> {
                                List<CardInstance> found = madolches(next);
                                if (found.isEmpty() || me(next).freeMonsterZone() < 0) return;
                                CardInstance pick = next.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                                next.specialSummon(pick, next.controller(), next.choosePosition(pick));
                                next.shuffleDeck(next.controller());
                            });
                        }).build()));

        // Noble Knight Gwalchavad : Monstre Normal tant qu'il n'a pas de « Noble Arms » (le moteur ignore alors cet effet)
        r.register(SimpleScript.of(13391185L, on("recall", EffectType.IGNITION).hardOncePerTurn().destroysSpellTraps(ctx -> true)
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && Filters.isArchetype(c, "Noble Knight")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.returnToHand(t);
                    if (t.zone() != ZoneType.HAND) return;
                    ctx.andThen(next -> {
                        List<CardInstance> arms = me(next).spellTraps().stream()
                                .filter(c -> c.isFaceUp() && c.data.isSpell() && next.equippedMonster(c) != null && Filters.isArchetype(c, "Noble Arms"))
                                .toList();
                        if (!arms.isEmpty()) next.destroy(next.select("ygocraft.select.destroy_card", arms, 1, 1).getFirst());
                    });
                }).build()));

        // Gogogo Gigas
        r.register(SimpleScript.of(19667590L, on("rise", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                .when((ctx, e) -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD || !(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial()
                            || s.player() != ctx.controller()) return false;
                    CardInstance c = ctx.state().card(s.uid());
                    return c != null && c != ctx.source() && c.isFaceUp() && c.data.name().contains("Gogogo");
                })
                .condition(ctx -> !ctx.battlePhaseThisTurn() && me(ctx).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                .cost(Cost.of(ctx -> !ctx.battlePhaseThisTurn(), EffectContext::noBattlePhaseThisTurn))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0
                            && ctx.canBeSpecialSummoned(self, BattlePosition.FACE_UP_DEFENSE))
                        ctx.specialSummon(self, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        // Zombowwow
        r.register(SimpleScript.of(27971137L,
                on("charge", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid && up(ctx.source()))
                        ctx.modifyStats(ctx.source(), 500, 0);
                }).build(),
                on("swarm", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.triggerEvents().stream().anyMatch(o ->
                                o instanceof DuelEvent.CardMoved m && m.uid() == d.uid() && m.from().isOnField()))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !nothings(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = nothings(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (!ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m))) return;
                            ctx.shuffleDeck(ctx.controller());
                            ctx.negateEffects(m);
                            // « your next End Phase » : la sienne, ou la suivante si on y est déjà
                            int turn = ctx.state().turnNumber();
                            if (ctx.state().turnPlayer() != ctx.controller()) turn++;
                            else if (ctx.state().phase() == Phase.END) turn += 2;
                            int uid = m.uid, life = ctx.state().card(uid).incarnation();
                            ctx.atEndPhaseOfTurn(turn, later -> {
                                CardInstance now = later.state().card(uid);
                                if (now != null && now.zone() == ZoneType.MONSTER_ZONE && now.incarnation() == life) later.destroy(now);
                            });
                        }).build()));

        // Blackwing - Gram the Shining Star
        r.register(SimpleScript.of(17377751L, on("call", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !wings(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = wings(ctx);
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m))) ctx.negateEffects(m);
                }).build()));

        // Bachibachibachi : le Xyz Invoqué avec elle perce (« xyz_gain… », voir DuelEngine.grantMaterialEffects)
        r.register(SimpleScript.of(83272895L, on("xyz_gain_pierce", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.PIERCING, (ctx, c) -> c == ctx.source() && c.data.monster().isXyz()).build()));

        // Mimimic
        r.register(SimpleScript.of(45651298L, on("procedure", EffectType.CONTINUOUS)
                .handSpecialSummon(ctx -> !ctx.usedOncePerDuel(mimimicTurn(ctx))
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.level(c) == 3))
                .onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.markUsedOncePerDuel(mimimicTurn(ctx));
                }).build()));

        // Sonic Warrior
        r.register(SimpleScript.of(17932494L, on("boom", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.levelAtMost(c, 2)).toList()
                        .forEach(c -> ctx.modifyStats(c, 500, 0))).build()));
    }

    private static String mimimicTurn(EffectContext ctx) { return "mimimic:" + ctx.state().turnNumber(); }

    private static List<CardInstance> madolches(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Madolche")
                && !Filters.hasName(c, "Madolche Hootcake") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> nothings(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.level(c) == 1 && c.data.monster().atk() == 0
                && c.data.monster().def() == 0 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> wings(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Blackwing") && ctx.levelAtMost(c, 4)
                && !ctx.isTuner(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ Xyz

    private static void xyz(CardScriptRegistry r) {
        // CXyz Mechquipped Djinn Angeneral
        r.register(SimpleScript.of(41309158L,
                on("stand", EffectType.TRIGGER).optional().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.position().isAttack()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && !t.position().isAttack()) ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                        }).build(),
                on("blast", EffectType.TRIGGER).optional().allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid
                                && d.player() == ctx.opponent() && d.amount() > 0 && up(ctx.source())
                                && ctx.source().overlayUnits().stream().anyMatch(c -> Filters.hasName(c, "Mechquipped Angineer")))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()));

        // Norito the Moral Leader
        r.register(SimpleScript.of(14152862L, on("decree", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                .condition(ctx -> up(ctx.source()) && opponentCard(ctx))
                .cost(Cost.detach(1))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));

        // Night Papilloperative
        r.register(SimpleScript.of(2191144L, on("flutter", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    int units = ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE)
                            .mapToInt(ctx::overlayCount).sum();
                    ctx.modifyStats(ctx.source(), 300 * units, 0);
                }).build()));

        // King of the Feral Imps
        r.register(SimpleScript.of(11398059L, on("call", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && !reptiles(ctx).isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    List<CardInstance> found = reptiles(ctx);
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static List<CardInstance> reptiles(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.REPTILE).toList();
    }

    // ------------------------------------------------------------------ Magies et Pièges

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Madolche Nights
        r.register(SimpleScript.of(79759367L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().effect().type() != EffectType.CARD_ACTIVATION
                        && ctx.respondingTo().source().data.isMonster()
                        && me(ctx).graveyard().stream().noneMatch(c -> c.data.isMonster()))
                .resolve(ctx -> {
                    if (!ctx.negateActivationOnly(ctx.respondingTo())) return;
                    List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                    if (hand.isEmpty() || me(ctx).monsters().stream()
                            .noneMatch(c -> c.isFaceUp() && Filters.hasName(c, "Madolche Puddingcess"))) return;
                    ctx.then();
                    CardInstance c = hand.get(ctx.randomIndex(hand.size()));
                    ctx.shuffleIntoDeckOf(c, c.owner);
                }).build()));

        // Heraldry Record
        r.register(SimpleScript.of(37241623L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && ctx.respondingTo().source().data.isMonster() && ctx.respondingTo().source().data.monster().isXyz()
                        && ctx.detachedToActivate(ctx.respondingTo()))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));

        // High Tide on Fire Island
        r.register(SimpleScript.of(32542011L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .threatensMonsters(MonsterThreat.ANY_MONSTER).makesDiscard()
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.level(c) >= 7
                        && (ctx.hasAttribute(c, Attribute.WATER) || ctx.hasAttribute(c, Attribute.FIRE)))
                        && (controls(ctx, Attribute.FIRE) || controls(ctx, Attribute.WATER) && me(ctx).freeMonsterZone() >= 0
                        && !tideReturns(ctx).isEmpty()))
                .resolve(LtgyScriptsF::highTide).build()));

        // Jewels of the Valiant
        r.register(SimpleScript.of(72710085L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("shine", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && e instanceof DuelEvent.CardMoved m && loneBanished(ctx, m) != null)
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> c.data.isMonster()))
                        .cost(Cost.of(ctx -> true, ctx -> {                     // l'Attribut banni est retenu à l'activation
                            for (DuelEvent e : ctx.triggerEvents())
                                if (e instanceof DuelEvent.CardMoved m && loneBanished(ctx, m) != null)
                                    ctx.setCostValue(loneBanished(ctx, m).data.monster().attribute().ordinal());
                        }))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()) return;
                            Attribute not = Attribute.values()[ctx.costValue()];
                            List<CardInstance> found = me(ctx).deck().stream()
                                    .filter(c -> c.data.isMonster() && !ctx.hasAttribute(c, not)).toList();
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Noble Arms of Destiny
        CardFilter warrior = Filters.faceUpMonster().and(Filters.race(MonsterRace.WARRIOR));
        EffectDefinition equip = MrdScripts.equipActivation(warrior, 0, 0);
        r.register(SimpleScript.of(7452945L,
                on("activate", EffectType.CARD_ACTIVATION).condition(LtgyScriptsF::noOtherDestiny)
                        .target(equip.targeting()).resolve(equip.resolution()).build(),
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false).build(),
                LobScripts.equipOnlyTo(Filters.race(MonsterRace.WARRIOR)),
                on("guard", EffectType.CONTINUOUS).restriction(RestrictionKind.EQUIP_SAVES_ONCE_ALSO_EFFECTS, (ctx, c) -> false).build(),
                on("return", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0 && noOtherDestiny(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                                && ctx.race(c) == MonsterRace.WARRIOR && Filters.isArchetype(c, "Noble Knight")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && noOtherDestiny(ctx))
                                ctx.equipWithoutActivating(ctx.source(), t);
                        }).build()));
    }

    private static boolean noOtherDestiny(EffectContext ctx) {
        return me(ctx).spellTraps().stream().noneMatch(c -> c != ctx.source() && c.isFaceUp() && Filters.hasName(c, "Noble Arms of Destiny"));
    }

    private static boolean opponentCard(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.controller() == ctx.opponent() && link.effect().type() == EffectType.CARD_ACTIVATION
                && (link.source().data.isSpell() || link.source().data.isTrap());
    }

    private static boolean controls(EffectContext ctx, Attribute a) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.hasAttribute(c, a));
    }

    private static List<CardInstance> tideReturns(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER)
                && ctx.sentForMonsterEffectThisTurn(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void highTide(EffectContext ctx) {
        if (controls(ctx, Attribute.WATER)) {
            List<CardInstance> back = tideReturns(ctx);
            int n = Math.min(ctx.freeMonsterZoneCodes().size(), back.size());
            if (n > 0) {
                List<CardInstance> chosen = n < back.size() ? ctx.select("ygocraft.select.special_summon", back, n, n) : back;
                List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();   // tous les choix avant d'Invoquer
                boolean any = false;
                for (int i = 0; i < chosen.size(); i++) any |= ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                if (any) {
                    ctx.andThen(next -> {
                        next.destroy(next.select("ygocraft.select.destroy_card", new ArrayList<>(me(next).monsters()), 1, 1).getFirst());
                        next.andThen(LtgyScriptsF::tideFire);
                    });
                    return;
                }
            }
        }
        tideFire(ctx);
    }

    private static void tideFire(EffectContext ctx) {
        if (!controls(ctx, Attribute.FIRE)) return;
        List<CardInstance> all = ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).toList();
        CardInstance t = ctx.select("ygocraft.select.destroy_card", all, 1, 1).getFirst();
        ctx.destroy(t);
        if (t.zone() == ZoneType.MONSTER_ZONE || me(ctx).hand().isEmpty()) return;
        ctx.andThen(next -> {
            if (!me(next).hand().isEmpty())
                next.discard(next.select("ygocraft.select.discard", new ArrayList<>(me(next).hand()), 1, 1).getFirst());
        });
    }

    /** « Exactly 1 monster is banished from your Graveyard (and no other cards at the same time) » : ce monstre, ou null. */
    private static CardInstance loneBanished(EffectContext ctx, DuelEvent.CardMoved m) {
        if (m.from() != ZoneType.GRAVEYARD || m.to() != ZoneType.BANISHED
                || ctx.triggerEvents().stream().filter(e -> e instanceof DuelEvent.CardMoved o && o.to() == ZoneType.BANISHED).count() != 1)
            return null;
        CardInstance c = ctx.state().card(m.uid());
        return c != null && c.owner == ctx.controller() && c.data.isMonster() ? c : null;
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
}
