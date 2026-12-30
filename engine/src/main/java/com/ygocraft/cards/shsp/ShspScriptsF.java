package com.ygocraft.cards.shsp;

import com.ygocraft.cards.fotb.FotbScripts;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Shadow Specters, lot F. */
final class ShspScriptsF {
    private ShspScriptsF() {}

    private static final long DRU = 24062258L, PONPOKO = 92729410L, TANTAN = 28118128L, WAKE = 98850929L;
    private static final String PUMPKIN = DuelEngine.SHOWN_COUNTER + "pumpkin", UNTRIBUTED = "untributed";

    static void register(CardScriptRegistry r) {
        secretSect(r);
        raccoons(r);
        sylvan(r);
        monarchs(r);
        traps(r);

        // Genomix Fighter
        List<String> races = Arrays.stream(MonsterRace.values()).map(x -> "ygocraft.race." + x.name().toLowerCase(Locale.ROOT)).toList();
        r.register(SimpleScript.of(42155488L,
                on("free", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> true).build(),
                on("mark", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL
                            && ctx.tributesOf(ctx.source()).isEmpty()) {
                        ctx.setCardCounter(ctx.source(), UNTRIBUTED, 1);
                        ctx.setCardCounter(ctx.source(), EffectContext.LEVEL_COUNTER, 3 - ctx.source().data.monster().level());
                    }
                }).build(),
                on("weak", EffectType.CONTINUOUS).originalStats(
                        ctx -> ctx.cardCounter(ctx.source(), UNTRIBUTED) == 1 ? 1100 : ctx.source().originalAtk(),
                        ctx -> ctx.source().originalDef()).build(),
                on("declare", EffectType.IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                        .cost(Cost.declaring(Cost.of(ctx -> true, ShspScriptsF::onlyDeclaredType), "ygocraft.select.declare_type", ctx -> races))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            CardInstance self = ctx.source();
                            ctx.setCardCounter(self, EffectContext.SYNCHRO_RACE_COUNTER + ctx.state().turnNumber(), ctx.costValue() + 1);
                            // Type montré sur la carte jusqu'à la fin du tour
                            ctx.setCardCounter(self, "shown_type", ctx.costValue() + 1);
                            ctx.atEndOfTurn(ctx.state().turnNumber(), end -> end.setCardCounter(self, "shown_type", 0));
                        }).build()));

        // Puralis, the Purple Pyrotile
        r.register(SimpleScript.of(37038993L, on("burn", EffectType.TRIGGER).allowedInDamageStep()
                .when(ShspScriptsF::fieldToGraveyard)
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList()
                        .forEach(c -> ctx.modifyStats(c, -500, 0))).build()));

        // Granmarg the Mega Monarch
        r.register(SimpleScript.of(15545291L,
                on("one_tribute", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.wasTributeSummoned(c)).build(),
                on("one_tribute_set", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.MAY_SET_WITH_ONE_TRIBUTE_TOO, (ctx, c) -> false).build(),
                on("quake", EffectType.TRIGGER).destroysTargets().drawsCards().threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> tributeSummonedSelf(ctx, e) && anySetCard(ctx))
                        .target(Targeting.upTo(2, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp()))
                        .resolve(ShspScriptsF::quake).build(),
                // obligatoire : sans carte Posée, l'effet s'active quand même (et peut faire piocher)
                on("quake_empty", EffectType.TRIGGER).drawsCards()
                        .when((ctx, e) -> tributeSummonedSelf(ctx, e) && !anySetCard(ctx))
                        .resolve(ShspScriptsF::quake).build()));

        // Pumprincess the Princess of Ghosts
        r.register(SimpleScript.of(17601919L,
                on("pumpkin", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_BE_PLACED_AS_SPELL_WHEN_DESTROYED, (ctx, c) -> false).build(),
                on("grow", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.step() == null
                                && p.timing() == null && asSpell(ctx.source()))
                        .resolve(ctx -> {
                            if (asSpell(ctx.source())) ctx.setCardCounter(ctx.source(), PUMPKIN, ctx.cardCounter(ctx.source(), PUMPKIN) + 1);
                        }).build(),
                on("wither", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> asSpell(ctx.source()) && c.zone() == ZoneType.MONSTER_ZONE && c.controller() != ctx.controller(),
                        ctx -> -100 * ctx.cardCounter(ctx.source(), PUMPKIN),
                        ctx -> -100 * ctx.cardCounter(ctx.source(), PUMPKIN)).build()));
    }

    private static boolean tributeSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE;
    }

    private static boolean anySetCard(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && !c.isFaceUp());
    }

    private static void quake(EffectContext ctx) {
        boolean draw = ctx.tributesOf(ctx.source()).stream().anyMatch(c -> ctx.tributedAttribute(c) == Attribute.EARTH);
        ctx.destroyAll(ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && !c.isFaceUp()).toList());
        if (draw) {
            ctx.then();
            ctx.draw(ctx.controller(), 1);
        }
    }

    // ------------------------------------------------------------------ Secret Sect Druids

    private static void secretSect(CardScriptRegistry r) {
        // Wid — envoyée du Terrain au Cimetière : Posez 1 Magie Continue de votre Cimetière (pas activable ce tour).
        r.register(SimpleScript.of(97064649L, on("seal", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                .when(ShspScriptsF::fieldToGraveyard)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isSpell() && c.data.spellType() == SpellType.CONTINUOUS))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.setFromHand(t)) return;
                    int life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (x, c) -> c.uid == t.uid && c.incarnation() == life);
                }).build()));

        // Dru — Invoquée Normalement : ranime un TÉNÈBRES de Niveau 4 à 0 ATK et/ou DEF, effets annulés.
        r.register(SimpleScript.of(DRU, on("raise", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn().specialSummons()
                .when(ShspScriptsF::normalSummoned)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.id() != DRU && c.data.monster().frame() != MonsterFrame.XYZ && ctx.levelAtMost(c, 4) && !ctx.levelAtMost(c, 3)
                        && ctx.hasAttribute(c, Attribute.DARK) && (c.data.monster().atk() == 0 || c.data.monster().def() == 0)
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                            && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) ctx.negateEffects(t);
                }).build()));
    }

    // ------------------------------------------------------------------ Baby Raccoons

    private static boolean littleBeast(EffectContext ctx, CardInstance c, long except, BattlePosition position) {
        return c.data.isMonster() && c.data.id() != except && c.data.monster().race() == MonsterRace.BEAST && c.data.monster().level() == 2
                && ctx.canBeSpecialSummoned(c, position);
    }

    private static List<CardInstance> fromDeck(EffectContext ctx, long except, BattlePosition position) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> littleBeast(ctx, c, except, position)).toList();
    }

    private static void raccoons(CardScriptRegistry r) {
        r.register(SimpleScript.of(PONPOKO, on("call", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when(ShspScriptsF::normalSummoned)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                        && !fromDeck(ctx, PONPOKO, BattlePosition.FACE_DOWN_DEFENSE).isEmpty())
                .cost(Cost.of(ctx -> ctx.specialSummonsThisTurn(ctx.controller()).stream()
                                .allMatch(d -> d.monster().race() == MonsterRace.BEAST),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                (x, c) -> c.data.isMonster() && x.race(c) != MonsterRace.BEAST)))
                .resolve(ctx -> {
                    var found = fromDeck(ctx, PONPOKO, BattlePosition.FACE_DOWN_DEFENSE);
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.reveal(c);
                    ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        r.register(SimpleScript.of(TANTAN, on("flip", EffectType.FLIP).specialSummons()
                .resolve(ctx -> {
                    var found = fromDeck(ctx, TANTAN, BattlePosition.FACE_UP_ATTACK);
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    // ------------------------------------------------------------------ Sylvan

    /** « excavate the top card of your Deck, and if it is a Plant-Type monster, send it to the GY. Otherwise, place it on the bottom » */
    private static void excavateOne(EffectContext ctx) {
        List<CardInstance> top = ctx.excavate(ctx.controller(), 1);
        if (top.isEmpty()) return;
        CardInstance c = top.getFirst();
        if (c.data.isMonster() && c.data.monster().race() == MonsterRace.PLANT) ctx.sendToGraveyard(c);
        else ctx.sendToDeckBottom(c);
    }

    private static boolean milled(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.DECK
                && ctx.excavatedAndSent(ctx.source());
    }

    private static EffectDefinition.Builder excavation(String key) {
        return on(key, EffectType.TRIGGER).optional().allowedInDamageStep()
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty());
    }

    private static void sylvan(CardScriptRegistry r) {
        // Snapdrassinagon
        r.register(SimpleScript.of(47741109L,
                excavation("fall").when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                        && m.to() == ZoneType.GRAVEYARD && (m.from() == ZoneType.HAND || m.from().isOnField())
                        && ctx.source().zone() == ZoneType.GRAVEYARD).resolve(ShspScriptsF::excavateOne).build(),
                excavation("bloom").when(ShspScriptsF::milled).resolve(ShspScriptsF::excavateOne).build()));

        // Bladefender
        r.register(SimpleScript.of(11682713L,
                excavation("slash").when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                        && ctx.controllerWhenItLeftTheField(c) == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD))
                        .resolve(ShspScriptsF::excavateOne).build(),
                on("regrow", EffectType.TRIGGER).optional().allowedInDamageStep().when(ShspScriptsF::milled)
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));
    }

    // ------------------------------------------------------------------ Monarques, Serpent, Sanctuaire

    private static List<CardInstance> monarchs(EffectContext ctx, int atk, String except) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().atk() == atk && c.data.monster().def() == 1000 && !c.data.name().equals(except)).toList();
    }

    /** Les ATK (2400 / 2800) qu'on peut chercher pour le monstre Sacrifié qui vient d'être Invoqué. */
    private static List<Integer> monarchAtks(EffectContext ctx) {
        CardInstance m = tributeSummoned(ctx);
        if (m == null) return List.of();
        return java.util.stream.Stream.of(2400, 2800).filter(atk -> !monarchs(ctx, atk, Filters.nameOf(m)).isEmpty()).toList();
    }

    private static CardInstance tributeSummoned(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE && s.player() == ctx.controller()) {
                CardInstance c = ctx.state().card(s.uid());
                if (c != null && up(c)) return c;
            }
        return null;
    }

    private static boolean extraDeckKind(CardData d) {
        return d.isMonster() && (d.monster().isXyz() || d.monster().frame() == MonsterFrame.SYNCHRO
                || d.monster().frame() == MonsterFrame.FUSION);
    }

    /** Sortes de monstres face recto contrôlés (Rituel, Fusion, Synchro, Xyz). */
    private static int kinds(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && !c.isToken())
                .map(c -> c.data.monster().frame())
                .filter(f -> f == MonsterFrame.RITUAL || f == MonsterFrame.FUSION || f == MonsterFrame.SYNCHRO || f == MonsterFrame.XYZ)
                .distinct().count();
    }

    /** 0 : monstre (Cimetière ou banni), 1 : Piège, 2 : Magie ; -1 sinon (ou effet pas débloqué). */
    private static int wakeGroup(EffectContext ctx, CardInstance c) {
        if (c.owner != ctx.controller() || c.zone() != ZoneType.GRAVEYARD && c.zone() != ZoneType.BANISHED) return -1;
        if (c.data.isMonster()) return c.isFaceUp() && !extraDeckKind(c.data) ? 0 : -1;
        if (c.zone() != ZoneType.GRAVEYARD) return -1;
        if (c.data.isTrap()) return kinds(ctx) >= 3 ? 1 : -1;
        return kinds(ctx) >= 4 && c.data.id() != WAKE ? 2 : -1;
    }

    private static boolean faceUpSpell(EffectContext ctx, CardInstance c) {
        return c.isFaceUp() && (c.zone() == ZoneType.FIELD_ZONE || FotbScripts.continuousSpell(ctx, c)
                || c.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.isSpellCard(c));
    }

    private static boolean sanctuaryHolds(EffectContext ctx) {
        boolean mine = ctx.state().allCards().stream().anyMatch(c -> c != ctx.source() && c.controller() == ctx.controller() && faceUpSpell(ctx, c));
        return mine && ctx.state().allCards().stream().noneMatch(c -> c.controller() == ctx.opponent() && faceUpSpell(ctx, c));
    }

    private static List<CardInstance> intruders(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.Summoned s && s.type() != SummonType.FLIP && s.type() != SummonType.SET) {
                CardInstance c = ctx.state().card(s.uid());
                if (c != null && up(c) && c.controller() == ctx.opponent() && ctx.race(c) != MonsterRace.SPELLCASTER) out.add(c);
            }
        return out;
    }

    private static void monarchs(CardScriptRegistry r) {
        // Return of the Monarchs
        r.register(SimpleScript.of(61466310L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("lock", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                        (ctx, c) -> c.zone() == ZoneType.EXTRA_DECK).build(),
                on("return", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE && s.player() == ctx.controller()
                                && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                        .condition(ctx -> !monarchAtks(ctx).isEmpty())
                        .cost(Cost.declaring(Cost.of(ctx -> true, ctx -> {
                            CardInstance m = tributeSummoned(ctx);
                            if (m == null) return;
                            ctx.setCardCounter(ctx.source(), "monarch_atk", monarchAtks(ctx).get(ctx.costValue()));
                            ctx.setCardCounter(ctx.source(), "monarch_uid", m.uid);
                            ctx.setCardCounter(ctx.source(), "monarch_life", m.incarnation());
                        }), "ygocraft.select.monarch", ctx -> monarchAtks(ctx).stream().map(a -> "ygocraft.option.monarch_" + a).toList()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.SPELL_TRAP_ZONE || !self.isFaceUp()) return;
                            CardInstance m = ctx.state().card(ctx.cardCounter(self, "monarch_uid"));
                            if (m == null || m.incarnation() != ctx.cardCounter(self, "monarch_life") || !up(m)) return;
                            var found = monarchs(ctx, ctx.cardCounter(self, "monarch_atk"), Filters.nameOf(m));
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Sacred Serpent's Wake — une cible par effet choisi ; au plus une de chaque sorte.
        r.register(SimpleScript.of(WAKE, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> kinds(ctx) >= 2)
                .target(new Targeting(1, 3, (ctx, c) -> wakeGroup(ctx, c) >= 0).withSetRule((ctx, chosen) ->
                        chosen.stream().map(c -> wakeGroup(ctx, c)).distinct().count() == chosen.size()))
                .resolve(ctx -> ctx.targets().stream()
                        .sorted(java.util.Comparator.comparingInt((CardInstance c) -> c.data.isMonster() ? 0 : c.data.isTrap() ? 1 : 2)).toList()
                        .forEach(c -> {
                            if (!ctx.isStillValidTarget(c)) return;
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                        })).build()));

        // Secret Sanctuary of the Spellcasters — effet obligatoire (EDOPro : déclencheur).
        r.register(SimpleScript.of(25407643L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().build(),
                on("alone", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) ->
                        ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.SPELLCASTER)).build(),
                on("bind", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type() != SummonType.FLIP
                                && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                        .condition(ctx -> sanctuaryHolds(ctx) && !intruders(ctx).isEmpty())
                        .cost(Cost.of(ctx -> true, ctx -> {
                            int i = 0;
                            for (CardInstance m : intruders(ctx)) {
                                ctx.setCardCounter(ctx.source(), "bind" + i, m.uid);
                                ctx.setCardCounter(ctx.source(), "life" + i++, m.incarnation());
                            }
                            ctx.setCardCounter(ctx.source(), "bound", i);
                        }))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.SPELL_TRAP_ZONE || !self.isFaceUp() || !sanctuaryHolds(ctx)) return;
                            for (int i = 0; i < ctx.cardCounter(self, "bound"); i++) {
                                CardInstance m = ctx.state().card(ctx.cardCounter(self, "bind" + i));
                                int life = ctx.cardCounter(self, "life" + i);
                                if (m == null || m.incarnation() != life || !up(m) || ctx.race(m) == MonsterRace.SPELLCASTER) continue;
                                CardFilter that = (x, c) -> c.uid == m.uid && c.incarnation() == life;
                                ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, that);
                                ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, that);
                            }
                        }).build()));
    }

    // ------------------------------------------------------------------ Pièges

    private static boolean synchroOrXyz(CardInstance c) {
        return c.data.isMonster() && (c.data.monster().isXyz() || c.data.monster().frame() == MonsterFrame.SYNCHRO);
    }

    private static void traps(CardScriptRegistry r) {
        // Survival of the Fittest
        CardFilter myDino = (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.DINOSAUR;
        r.register(SimpleScript.of(58272005L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, myDino))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && myDino.test(ctx, t) && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE)
                                ctx.equip(ctx.source(), t, 1000, 0);
                        }).build(),
                on("limit", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || ctx.race(m) == MonsterRace.DINOSAUR;
                }).build(),
                on("hunt", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && m != null && up(m) && m == ctx.attacker()
                                    && m.attacksThisTurn() == 1 && ctx.destroyedByBattleThisTurn(m).stream()
                                    .anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) != m.controller()
                                            && c.zone() == ZoneType.GRAVEYARD);
                        })
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m == null || !up(m) || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
                            int life = m.incarnation();
                            ctx.allowAttackAgain(m);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (x, c) -> c.uid == m.uid && c.incarnation() == life);
                        }).build()));

        // Intrigue Shield
        CardFilter mine = (ctx, c) -> up(c) && c.controller() == ctx.controller();
        r.register(SimpleScript.of(23122036L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, mine))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && mine.test(ctx, t) && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE)
                                ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                on("guard", EffectType.CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source()) && c.position().isAttack()).build(),
                on("parry", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m != null && (ctx.attacker() == m || ctx.attackTarget() == m);
                }).build()));

        // Grisaille Prison
        r.register(SimpleScript.of(22888900L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && (ctx.wasTributeSummoned(c) || ctx.wasRitualOrFusionSummoned(c))))
                .resolve(ctx -> {
                    int last = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 1 : 2);
                    ctx.blockSynchroAndXyzSummons(last);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> synchroOrXyz(c), last);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                            (x, c) -> c.zone() == ZoneType.MONSTER_ZONE && synchroOrXyz(c), last);
                }).build()));
    }

    // ------------------------------------------------------------------ communs

    /** Genomix : « you cannot Normal or Special Summon monsters, except the declared Type », payé à l'activation. */
    private static void onlyDeclaredType(EffectContext ctx) {
        MonsterRace declared = MonsterRace.values()[ctx.costValue()];
        CardFilter other = (x, c) -> c.data.isMonster() && x.race(c) != declared;
        ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, other);
        ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_MATCHING, other);
    }

    private static boolean fieldToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean asSpell(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp(); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }
}
