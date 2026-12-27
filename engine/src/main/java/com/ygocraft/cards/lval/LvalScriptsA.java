package com.ygocraft.cards.lval;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** Legacy of the Valiant, lot A : les « Ghostrick » et les cartes voisines. */
final class LvalScriptsA {
    private LvalScriptsA() {}

    /** Même clé que Number 40 : ce sont les mêmes String Counters. */
    private static final String STRING = "shown_string";

    static void register(CardScriptRegistry r) {
        ghostrickMonsters(r);
        ghostrickCards(r);
        others(r);
    }

    private static void ghostrickMonsters(CardScriptRegistry r) {
        // Ghostrick Jackfrost
        r.register(SimpleScript.of(61318483L, needsGhostrick(), hide(),
                on("chill", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> (e instanceof DuelEvent.AttackDeclared || e instanceof DuelEvent.AttackRedirected)
                                && ctx.source().zone() == ZoneType.HAND && directAttacker(ctx) != null)
                        .condition(ctx -> jackfrostReady(ctx))
                        .resolve(ctx -> {
                            CardInstance a = directAttacker(ctx);
                            if (a == null || !ctx.faceDownAllowed()) return;
                            ctx.changePosition(a, BattlePosition.FACE_DOWN_DEFENSE);
                            if (a.isFaceUp()) return;
                            if (ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }).build()));

        // Ghostrick Mary
        r.register(SimpleScript.of(98707192L, needsGhostrick(), hide(),
                on("wail", EffectType.TRIGGER).optional().hardOncePerTurn().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && tookDamage(ctx, e))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && !deckGhosts(ctx).isEmpty())
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.discard(ctx.source())))
                        .resolve(ctx -> {
                            List<CardInstance> found = deckGhosts(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            ctx.specialSummon(ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst(), ctx.controller(),
                                    BattlePosition.FACE_DOWN_DEFENSE);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Ghostrick Nekomusume — obligatoire.
        r.register(SimpleScript.of(24101897L, needsGhostrick(), hide(),
                on("hiss", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && bigSummoned(ctx, e) != null)
                        .condition(ctx -> up(ctx.source()) && otherGhostrick(ctx) && ctx.faceDownAllowed())
                        .resolve(ctx -> {
                            if (!otherGhostrick(ctx) || !ctx.faceDownAllowed()) return;
                            ctx.triggerEvents().stream().map(e -> bigSummoned(ctx, e)).filter(c -> c != null).distinct().toList()
                                    .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE));
                        }).build()));

        // Ghostrick Skeleton — « up to » : le nombre est choisi à la résolution.
        r.register(SimpleScript.of(51196805L, needsGhostrick(), hide(),
                on("rattle", EffectType.TRIGGER).hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> flippedUp(ctx, e))
                        .resolve(ctx -> {
                            List<CardInstance> deck = ctx.state().player(ctx.opponent()).deck();
                            int max = Math.min((int) ctx.state().player(ctx.controller()).monsters().stream()
                                    .filter(c -> c.isFaceUp() && ghostrick(c)).count(), deck.size());
                            if (max <= 0) return;
                            int n = number(ctx, max);
                            ctx.state().player(ctx.opponent()).deck().stream().limit(n).toList().forEach(ctx::banishFaceDown);
                        }).build()));

        // Ghostrick Mummy
        r.register(SimpleScript.of(97584500L, needsGhostrick(), hide(),
                rule("extra", RestrictionKind.EXTRA_NORMAL_SUMMON, (ctx, c) -> c.data.isMonster() && ghostrick(c)).build(),
                rule("dark_only", RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                        (ctx, c) -> !ctx.hasAttribute(c, Attribute.DARK)).build()));

        // Ghostrick Yeti
        r.register(SimpleScript.of(84472026L, needsGhostrick(), hide(),
                on("fur", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> flippedUp(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && ghostrick(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            CardFilter it = (c2, c) -> c.uid == uid && c.incarnation() == life;
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, it);
                        }).build()));

        // Ghostrick Dullahan
        r.register(SimpleScript.of(46895036L,
                on("glow", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c == ctx.source(), LvalScriptsA::dullahanBonus, ctx -> 0).build(),
                on("behead", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && beforeCalculation(ctx))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.setFinalAtkThisTurn(t, (ctx.effectiveAtk(t) + 1) / 2);
                        }).build(),
                on("grave_head", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> sentHere(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD
                                && c.owner == ctx.controller() && ghostrick(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));
    }

    private static void ghostrickCards(CardScriptRegistry r) {
        // Ghostrick Museum — le monstre qui a infligé des dommages est noté jusqu'à la fin de la Damage Step.
        r.register(SimpleScript.of(7617062L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                rule("still", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.controller() == ctx.controller()
                        && c.zone() == ZoneType.MONSTER_ZONE && !ghostrick(c)).build(),
                rule("shut", RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()).build(),
                rule("past", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> ctx.state().player(1 - c.controller()).monsters()
                        .stream().noneMatch(CardInstance::isFaceUp)).build(),
                on("note", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared)
                        ctx.state().allCards().stream().filter(c -> ctx.cardCounter(c, "museum") != 0)
                                .forEach(c -> ctx.setCardCounter(c, "museum", 0));
                    else if (e instanceof DuelEvent.BattleDamage d) {
                        CardInstance m = ctx.state().card(d.sourceUid());
                        if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.setCardCounter(m, "museum", 1);
                    }
                }).build(),
                on("freeze", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && !hitters(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!ctx.faceDownAllowed()) return;
                            hitters(ctx).forEach(c -> {
                                ctx.setCardCounter(c, "museum", 0);
                                ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE);
                            });
                        }).build()));

        // Ghostrick-Go-Round — deux effets qui partagent le « une fois par tour » (préfixe de clé commun).
        r.register(SimpleScript.of(37055344L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("spin#hide", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> goRoundOpen(ctx) && !foeFaceDown(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && ghostrick(c) && !c.isToken()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!onFieldFaceUp(ctx.source()) || !ctx.isStillValidTarget(t) || !up(t) || !ctx.faceDownAllowed()) return;
                            ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                            if (t.isFaceUp() || foeFaceDown(ctx).isEmpty()) return;
                            ctx.changePosition(ctx.select("ygocraft.select.position_change", foeFaceDown(ctx), 1, 1).getFirst(),
                                    BattlePosition.FACE_UP_ATTACK);
                        }).build(),
                on("spin#show", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> goRoundOpen(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()
                                && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!onFieldFaceUp(ctx.source()) || !ctx.isStillValidTarget(t) || t.isFaceUp()) return;
                            ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                            if (!t.isFaceUp() || !ghostrick(t) || !ctx.faceDownAllowed()) return;
                            List<CardInstance> foes = ctx.state().player(ctx.opponent()).monsters().stream()
                                    .filter(c -> c.isFaceUp() && !c.isToken()).toList();
                            if (!foes.isEmpty())
                                ctx.changePosition(ctx.select("ygocraft.select.set_face_down", foes, 1, 1).getFirst(),
                                        BattlePosition.FACE_DOWN_DEFENSE);
                        }).build()));
    }

    private static void others(CardScriptRegistry r) {
        // Rainbow Kuriboh — « chaque effet une fois par tour » : deux clés distinctes.
        r.register(SimpleScript.of(2830693L,
                on("cling", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> (e instanceof DuelEvent.AttackDeclared || e instanceof DuelEvent.AttackRedirected)
                                && ctx.source().zone() == ZoneType.HAND && foeAttacker(ctx) != null)
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && foeAttacker(ctx) != null
                                && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() != ZoneType.HAND) return;
                            if (!ctx.isStillValidTarget(t) || !up(t) || !ctx.equipFromHand(ctx.source(), t, 0, 0)) {
                                ctx.sendToGraveyard(ctx.source());
                                return;
                            }
                            ctx.stopAttackOf(t);                     // « It cannot attack » : l'attaque en cours s'arrête
                        }).build(),
                rule("bound", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> onFieldFaceUp(ctx.source())
                        && ctx.equippedMonster(ctx.source()) == c).build(),
                on("grave_rise", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> (e instanceof DuelEvent.AttackDeclared || e instanceof DuelEvent.AttackRedirected)
                                && ctx.source().zone() == ZoneType.GRAVEYARD && directAttacker(ctx) != null)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.GRAVEYARD || !room(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                            if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)))
                                ctx.banishWhenItLeaves(ctx.state().card(self.uid));
                        }).build()));

        // Power Tool Mecha Dragon
        r.register(SimpleScript.of(68084557L,
                on("charge", EffectType.TRIGGER).optional().hardOncePerTurn().canMissTiming().allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.controller() && equippedWithSpell(ctx, e))
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build(),
                on("fetch", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> movable(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && movable(ctx, t)) ctx.moveEquip(t, ctx.source());
                        }).build()));

        // Evilswarm Exciton Knight
        r.register(SimpleScript.of(46772449L,
                on("exciton", EffectType.QUICK).destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && excitonWindow(ctx) && count(ctx, ctx.opponent()) > count(ctx, ctx.controller())
                                && !allOtherCards(ctx).isEmpty()
                                && ctx.state().chain().links().stream().noneMatch(l -> l.source() == ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            ctx.destroyAll(allOtherCards(ctx));
                            ctx.preventAllDamageTo(ctx.opponent(), ctx.state().turnNumber());
                        }).build()));

        // Obedience Schooled
        r.register(SimpleScript.of(72537897L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty() && pups(ctx).stream()
                                .map(c -> c.data.name()).distinct().count() >= 3)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                (c2, c) -> c2.race(c) != MonsterRace.BEAST)))
                        .resolve(ctx -> {
                            if (!ctx.state().player(ctx.controller()).monsters().isEmpty() && freeZones(ctx) < 3) return;
                            List<CardInstance> picked = new ArrayList<>();
                            for (int i = 0; i < 3; i++) {
                                List<CardInstance> left = pups(ctx).stream()
                                        .filter(c -> picked.stream().noneMatch(p -> p.data.name().equals(c.data.name()))).toList();
                                if (left.isEmpty()) return;
                                picked.add(ctx.select("ygocraft.select.special_summon", left, 1, 1).getFirst());
                            }
                            List<BattlePosition> positions = picked.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < 3; i++) {
                                if (!ctx.specialSummon(picked.get(i), ctx.controller(), positions.get(i))) continue;
                                CardInstance m = ctx.state().card(picked.get(i).uid);
                                ctx.negateEffects(m);
                                int life = m.incarnation();
                                ctx.atEndPhase(end -> {
                                    CardInstance x = end.state().card(m.uid);
                                    if (x != null && x.zone() == ZoneType.MONSTER_ZONE && x.incarnation() == life) end.destroy(x);
                                });
                            }
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Blackfeather Darkrage Dragon — « send up to 5 » : nombre choisi à la résolution.
        r.register(SimpleScript.of(60992105L,
                on("rage", EffectType.TRIGGER).optional().oncePerTurn().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && tookDamage(ctx, e))
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                            if (deck.isEmpty()) return;
                            int n = number(ctx, Math.min(5, deck.size()));
                            List<Integer> top = deck.stream().limit(n).map(c -> c.uid).toList();
                            ctx.sendTopOfDeckToGraveyard(ctx.controller(), n);
                            boolean monster = top.stream().map(u -> ctx.state().card(u))
                                    .anyMatch(c -> c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster());
                            if (!monster || !up(ctx.source())) return;
                            ctx.then();
                            ctx.modifyStats(ctx.source(), 400, 0);
                        }).build()));

        // Fairy Knight Ingunar
        r.register(SimpleScript.of(19684740L,
                on("sweep", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && !allOtherCards(ctx).isEmpty())
                        .cost(Cost.detach(2))
                        .restriction(RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_THIS_EFFECT, (ctx, c) -> false)
                        .resolve(ctx -> allOtherCards(ctx).forEach(ctx::returnToHand)).build()));

        // The Monarchs Awaken
        r.register(SimpleScript.of(26822796L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().player(ctx.controller()).extraDeck().isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.wasTributeSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.negateAndShield(t);
                        }).build()));

        // Swordsman from a Distant Land — détruit à la 5e End Phase en comptant celle du tour de l'attaque.
        r.register(SimpleScript.of(85255550L,
                on("challenge", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && ctx.attacker() == ctx.source() && ctx.attackTarget() != null && up(ctx.attackTarget())
                                && ctx.attackTarget().controller() == ctx.opponent())
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (t == null || t.zone() != ZoneType.MONSTER_ZONE) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.atEndPhaseOfTurn(ctx.state().turnNumber() + 4, end -> {
                                CardInstance x = end.state().card(uid);
                                if (x != null && x.zone() == ZoneType.MONSTER_ZONE && x.incarnation() == life) end.destroy(x);
                            });
                        }).build()));

        // Dark Artist — DEF divisée par 2 (arrondie au-dessus) pendant le calcul des dommages seulement.
        r.register(SimpleScript.of(72520073L,
                rule("smudge", RestrictionKind.HALVE_DEF, (ctx, c) -> c == ctx.source()
                        && ctx.state().damageTiming() == DamageStepTiming.CALCULATION && ctx.attackTarget() == c
                        && ctx.attacker() != null && ctx.hasAttribute(ctx.attacker(), Attribute.LIGHT)).build()));

        // Number C40: Gimmick Puppet of Dark Strings
        r.register(SimpleScript.of(69170557L,
                on("snap", EffectType.TRIGGER).allowedInDamageStep().drawsCards()
                        .inflictsDamage((ctx, p) -> p == ctx.opponent()).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .resolve(ctx -> {
                            List<CardInstance> doomed = stringed(ctx);
                            if (doomed.isEmpty()) return;
                            List<Integer> uids = doomed.stream().map(c -> c.uid).toList();
                            ctx.destroyAll(doomed);
                            List<CardInstance> after = uids.stream().map(u -> ctx.state().card(u)).toList();
                            if (after.stream().allMatch(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE)) return;
                            ctx.draw(ctx.controller(), 1);
                            int best = after.stream().filter(c -> c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster())
                                    .mapToInt(ctx::originalAtk).max().orElse(0);
                            if (best > 0) {
                                ctx.then();
                                ctx.inflictDamage(ctx.opponent(), best);
                            }
                        }).build(),
                on("strings", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !foeFaceUp(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> foeFaceUp(ctx).forEach(c -> ctx.setCardCounter(c, STRING, ctx.cardCounter(c, STRING) + 1)))
                        .build()));

        // Gimmick Puppet Humpty Dumpty
        r.register(SimpleScript.of(8226374L,
                on("fall", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .condition(ctx -> room(ctx) && !handPuppets(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = handPuppets(ctx);
                            if (hand.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.summon_from_hand", hand, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    /** « Cannot be Normal Summoned, unless you control a "Ghostrick" monster » (la Pose reste permise). */
    private static EffectDefinition needsGhostrick() {
        return rule("needs", RestrictionKind.NORMAL_SUMMON_REQUIRES, (ctx, c) -> ctx.state().player(ctx.controller()).monsters()
                .stream().anyMatch(m -> m.isFaceUp() && ghostrick(m))).build();
    }

    /** « Once per turn: You can change this card to face-down Defense Position. » */
    private static EffectDefinition hide() {
        return on("hide", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.faceDownAllowed())
                .resolve(ctx -> { if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }).build();
    }

    private static boolean ghostrick(CardInstance c) { return Filters.isArchetype(c, "Ghostrick"); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean onFieldFaceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static int freeZones(EffectContext ctx) {
        return (int) IntStream.range(0, 5).filter(i -> ctx.state().player(ctx.controller()).monsterZone(i) == null).count();
    }

    /** « up to N » : 1..max. */
    private static int number(EffectContext ctx, int max) {
        return max <= 1 ? 1 : 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.count",
                IntStream.rangeClosed(1, max).mapToObj(i -> "ygocraft.option.count_" + i).toList());
    }

    private static CardInstance foeAttacker(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        return a != null && up(a) && a.controller() == ctx.opponent() ? a : null;
    }

    private static CardInstance directAttacker(EffectContext ctx) {
        return ctx.attackTarget() == null ? foeAttacker(ctx) : null;
    }

    private static boolean jackfrostReady(EffectContext ctx) {
        CardInstance a = directAttacker(ctx);
        return ctx.source().zone() == ZoneType.HAND && a != null && !a.isToken() && ctx.faceDownAllowed() && room(ctx)
                && ctx.canBeSpecialSummoned(ctx.source());
    }

    private static boolean tookDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage d && d.player() == ctx.controller() && d.amount() > 0
                || e instanceof DuelEvent.EffectDamage f && f.player() == ctx.controller() && f.amount() > 0;
    }

    private static List<CardInstance> deckGhosts(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && ghostrick(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Le monstre de Niveau 4 ou plus que cet événement vient d'Invoquer (Normale ou Spéciale), encore face recto. */
    private static CardInstance bigSummoned(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() == SummonType.FLIP) return null;
        CardInstance c = ctx.state().card(s.uid());
        return c != null && up(c) && !c.isToken() && ctx.level(c) >= 4 ? c : null;
    }

    private static boolean otherGhostrick(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c != ctx.source() && up(c) && ghostrick(c));
    }

    private static boolean flippedUp(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s) return s.uid() == ctx.source().uid && s.type() == SummonType.FLIP;
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    private static boolean sentHere(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static int dullahanBonus(EffectContext ctx) {
        return 200 * (int) ctx.state().allCards().stream()
                .filter(c -> onFieldFaceUp(c) && c.controller() == ctx.source().controller() && ghostrick(c)).count();
    }

    /** Une modification d'ATK reste permise en Damage Step jusqu'au calcul des dommages exclu. */
    private static boolean beforeCalculation(EffectContext ctx) {
        DamageStepTiming t = ctx.state().damageTiming();
        return t == null || t == DamageStepTiming.START || t == DamageStepTiming.BEFORE_CALCULATION;
    }

    private static List<CardInstance> hitters(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> up(c) && !c.isToken() && ctx.cardCounter(c, "museum") != 0).toList();
    }

    private static boolean goRoundOpen(EffectContext ctx) {
        return onFieldFaceUp(ctx.source()) && ctx.state().phase() == Phase.BATTLE && ctx.faceDownAllowed();
    }

    private static List<CardInstance> foeFaceDown(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> !c.isFaceUp()).toList();
    }

    private static List<CardInstance> foeFaceUp(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
    }

    private static boolean equippedWithSpell(EffectContext ctx, DuelEvent e) {
        int equip = e instanceof DuelEvent.Equipped q && q.monsterUid() == ctx.source().uid ? q.equipUid()
                : e instanceof DuelEvent.EquipMoved m && m.toUid() == ctx.source().uid ? m.equipUid() : -1;
        CardInstance c = equip < 0 ? null : ctx.state().card(equip);
        return c != null && c.data.isSpell();
    }

    /** « Appropriate face-up Equip Card » : un Équipement porté par un autre monstre et qui peut équiper la source. */
    private static boolean movable(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && ctx.equippedMonster(c) != null
                && ctx.equippedMonster(c) != ctx.source() && ctx.canEquipTo(c, ctx.source());
    }

    private static boolean excitonWindow(EffectContext ctx) {
        boolean mine = ctx.state().turnPlayer() == ctx.controller();
        return mine ? ctx.state().phase().isMain() : ctx.state().phase() == Phase.BATTLE;
    }

    private static int count(EffectContext ctx, int p) {
        return (int) ctx.state().allCards().stream()
                .filter(c -> c.controller() == p && (c.zone().isOnField() || c.zone() == ZoneType.HAND)).count();
    }

    private static List<CardInstance> allOtherCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c != ctx.source() && c.zone().isOnField()).toList();
    }

    private static List<CardInstance> pups(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.BEAST
                && ctx.isEffectMonster(c) && ctx.levelAtMost(c, 2) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> stringed(EffectContext ctx) {
        return ctx.state().allCards().stream()
                .filter(c -> c.zone() == ZoneType.MONSTER_ZONE && ctx.cardCounter(c, STRING) > 0).toList();
    }

    private static List<CardInstance> handPuppets(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster()
                && Filters.isArchetype(c, "Gimmick Puppet") && ctx.canBeSpecialSummoned(c)).toList();
    }
}
