package com.ygocraft.cards.drev;

import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.cards.crv.CrvScriptsC;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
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

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Duelist Revolution, lot G. */
final class DrevScriptsG {
    private DrevScriptsG() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    // ------------------------------------------------------------------ aides

    private static boolean self(EffectContext ctx, CardInstance c) { return c == ctx.source(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean onFieldUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean inGrave(EffectContext ctx) { return ctx.source().zone() == ZoneType.GRAVEYARD; }

    private static List<CardInstance> hand(EffectContext ctx, int player) { return ctx.state().player(player).hand(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean normalSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean usedForSynchro(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || !inGrave(ctx)) return false;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
    }

    /** Monstre que {@code by} vient de détruire au combat et d'envoyer au Cimetière (null sinon). */
    private static CardInstance killed(EffectContext ctx, DuelEvent e, CardInstance by) {
        if (by == null || !(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == by.uid) return null;
        return ctx.destroyedByBattleThisTurn(by).stream().filter(c -> c.uid == d.uid()).findFirst().orElse(null);
    }

    /** Idem, lu à la résolution (le dernier encore au Cimetière). */
    private static CardInstance lastKilled(EffectContext ctx, CardInstance by) {
        for (DuelEvent e : ctx.triggerEvents()) {
            CardInstance v = killed(ctx, e, by);
            if (v != null) return v;
        }
        return null;
    }

    /** ATK ↔ DEF ; face verso → Attaque face recto. */
    private static void switchPosition(EffectContext ctx, CardInstance c) {
        ctx.changePosition(c, c.position() == BattlePosition.FACE_UP_ATTACK ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
    }

    private static boolean afterDamage(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END;
    }

    /** « at the end of the Damage Step, Special Summon … » : sans chaîne, à la fin de la Damage Step de ce combat. */
    private static void atEndOfDamageStep(EffectContext ctx, java.util.function.Consumer<EffectContext> action) {
        ctx.watchEvents(ctx.state().turnNumber(), (c, e) -> {
            if (!afterDamage(e)) return false;
            c.applyOutsideChain(action::accept);
            return true;
        });
    }

    private static CardFilter banishedOwn(java.util.function.Predicate<CardInstance> f) {
        return (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller() && c.data.isMonster() && f.test(c);
    }

    private static boolean destroyedSetByOpponent(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.SPELL_TRAP_ZONE && inGrave(ctx)
                && ctx.destroyedOnFieldThisTurn(ctx.source()) && !ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                && ctx.destroyedBy(ctx.source()) == ctx.opponent();
    }

    private static boolean listsSynchro(EffectContext ctx, CardInstance f) {
        if (f.data.text().split("\n")[0].contains("Synchro Monster")) return true;
        List<Long> named = f.data.monster().namedMaterials();
        return ctx.allCardNames().stream().anyMatch(d -> named.contains(d.id()) && d.isMonster() && d.monster().frame() == MonsterFrame.SYNCHRO);
    }

    private static boolean opponentHasTwoOfAnAttribute(EffectContext ctx) {
        List<CardInstance> up = ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
        for (var a : com.ygocraft.engine.card.Attribute.values())
            if (up.stream().filter(c -> ctx.hasAttribute(c, a)).count() >= 2) return true;
        return false;
    }

    private static boolean unicornAllowed(EffectContext ctx) {
        return !ctx.state().player(ctx.opponent()).monsters().isEmpty() && ctx.state().player(ctx.controller()).monsters().stream()
                .anyMatch(c -> c.isFaceUp() && c.data.monster().isTuner());
    }

    private static boolean higherAtkOpponent(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream()
                .anyMatch(c -> c.isFaceUp() && ctx.effectiveAtk(c) > ctx.effectiveAtk(ctx.source()));
    }

    /** Desperate Tag : le monstre du contrôleur, face recto en Attaque, va être détruit par ce combat (calcul pas encore fait). */
    private static CardInstance doomed(EffectContext ctx) {
        DamageStepTiming t = ctx.state().damageTiming();
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (a == null || d == null || t != DamageStepTiming.BEFORE_CALCULATION) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : d, other = mine == a ? d : a;
        if (mine.controller() != ctx.controller() || mine.position() != BattlePosition.FACE_UP_ATTACK
                || other.position() == null || ctx.indestructibleByBattle(mine)) return null;   // l'autre a déjà quitté le Terrain
        int my = ctx.effectiveAtk(mine);
        int theirs = other.position().isAttack() ? ctx.effectiveAtk(other) : -1;   // en Défense, il ne détruit pas
        return theirs > 0 && theirs >= my ? mine : null;
    }

    private static List<CardInstance> warriors(EffectContext ctx) {
        return hand(ctx, ctx.controller()).stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR
                && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static String tag(EffectContext ctx) {
        return "tag" + ctx.state().turnNumber() + ":" + (ctx.attacker() == null ? 0 : ctx.attacker().uid);
    }

    private static void tagOut(EffectContext ctx) {
        ctx.markUsedThisTurn(tag(ctx));
        ctx.preventBattleDamage(ctx.controller());
        atEndOfDamageStep(ctx, c -> {
            List<CardInstance> list = warriors(c);
            if (list.isEmpty() || !room(c)) return;
            CardInstance pick = c.select("ygocraft.select.special_summon_hand", list, 1, 1).getFirst();
            c.specialSummon(pick, c.controller(), c.choosePosition(pick));
        });
    }

    // ------------------------------------------------------------------ cartes

    static void register(CardScriptRegistry r) {
        monsters(r);
        spells(r);
        traps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Earthquake Giant — Once per turn, when the battle position of this card is changed, you can select 1 monster your
        // opponent controls and change its battle position.
        card(r, 61864793L, on("quake", TRIGGER).optional().oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && monsterUp(ctx.source())
                        && !(p.from() == BattlePosition.FACE_DOWN_DEFENSE && p.position() == BattlePosition.FACE_UP_DEFENSE
                        && ctx.state().phase() == Phase.BATTLE && ctx.state().battleStep() == BattleStep.DAMAGE))   // retourné par une attaque
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) switchPosition(ctx, ctx.target(0)); }));

        // Dash Warrior — If this card attacks, it gains 1200 ATK during the Damage Step only.
        card(r, 34257001L, on("dash", CONTINUOUS).scalingAura(DrevScriptsG::self,
                ctx -> ctx.state().damageTiming() != null && ctx.attacker() == ctx.source() ? 1200 : 0, ctx -> 0));

        // A/D Changer — You can banish this card from your Graveyard, then target 1 monster on the field; change its battle position.
        card(r, 96146814L, on("grave_change", IGNITION)
                .condition(ctx -> inGrave(ctx) && ctx.canBanishFromGraveyard())
                .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .target(Targeting.exactly(1, Filters.monsterOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) switchPosition(ctx, ctx.target(0)); }));

        // Playful Possum — Main Phase: destroy this face-up card (opponent must control a monster with higher ATK, to activate
        // and to resolve). Your Standby Phase, if destroyed by this effect: Special Summon it from the GY.
        card(r, 69529567L,
                on("play_dead", IGNITION).threatensMonsters()
                        .condition(ctx -> monsterUp(ctx.source()) && higherAtkOpponent(ctx))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source()) || !higherAtkOpponent(ctx)) return;
                            ctx.setCardCounter(ctx.source(), "possum", 1);
                            if (!ctx.destroy(ctx.source())) ctx.setCardCounter(ctx.source(), "possum", 0);
                        }),
                on("wake", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && inGrave(ctx)
                                && ctx.previousCardCounter(ctx.source(), "possum") > 0)
                        .condition(DrevScriptsG::room)
                        .resolve(ctx -> {
                            if (inGrave(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Uni-Horned Familiar — face-up Defense, selected as attack target: banish 1 other monster you control to banish this
        // card. The attacking monster must attack. Your next Standby Phase, it returns to the field.
        card(r, 22318971L, on("escape", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid
                        && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE)
                .cost(Cost.choose("ygocraft.select.banish_cost",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c != ctx.source()).toList(), 1,
                        (ctx, one) -> one.forEach(ctx::banish)))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), attacker = ctx.attacker();
                    if (!monsterUp(me)) return;
                    ctx.banish(me);
                    if (me.zone() != ZoneType.BANISHED) return;
                    int uid = me.uid, life = me.incarnation(), player = ctx.controller();
                    if (attacker != null) {
                        int foe = attacker.uid;
                        ctx.restrictThisTurn(RestrictionKind.MUST_ATTACK, (c, x) -> x.uid == foe);
                    }
                    int now = ctx.state().turnNumber();
                    ctx.watchEvents(now + 2, (c, e) -> {
                        if (!(e instanceof DuelEvent.PhaseChanged p) || p.phase() != Phase.STANDBY || c.state().turnPlayer() != player)
                            return false;
                        CardInstance back = c.state().card(uid);
                        if (back != null && back.incarnation() == life && back.zone() == ZoneType.BANISHED)
                            c.returnToField(back, player, BattlePosition.FACE_UP_DEFENSE);
                        return true;
                    });
                }));

        // D.D. Unicorn Knight — Special Summon condition; when Summoned this way, revive 1 banished Level 3 or lower non-Tuner
        // (effects negated); no Normal Summon/Set the turn you Special Summon it.
        card(r, 95291684L,
                on("own", CONTINUOUS).procedure(new SummonProcedure(
                        new EffectParts.NoMaterials(ctx -> unicornAllowed(ctx) && !ctx.state().player(ctx.controller()).normalSummonUsed()))),
                rule("free", RestrictionKind.FREELY_SPECIAL_SUMMONABLE, (ctx, c) -> false),
                rule("only_if", RestrictionKind.SPECIAL_SUMMON_REQUIRES, (ctx, c) -> unicornAllowed(ctx)),
                on("no_normal", CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()) {
                        int t = ctx.state().turnNumber();
                        ctx.banNormalSummons(s.player(), t, t, true, false);
                    }
                })),
                on("ally", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.summonedByOwnProcedure(ctx.source()))
                        .condition(DrevScriptsG::room)
                        .target(Targeting.exactly(1, banishedOwn(c -> c.data.monster().level() > 0 && c.data.monster().levelAtMost(3)
                                && !c.data.monster().isTuner()).and((ctx, c) -> ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !room(ctx)) return;
                            BattlePosition pos = ctx.choosePosition(t);
                            if (ctx.specialSummon(t, ctx.controller(), pos)) ctx.negateEffects(t);
                        }));

        // Bicorn Re'em — sent to the GY as Synchro Material: send the top 2 cards of your opponent's Deck to the GY.
        card(r, 58685438L, on("mill", TRIGGER).when(DrevScriptsG::usedForSynchro)
                .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 2)));

        // Trident Warrior — Normal Summoned: you can Special Summon 1 Level 3 monster from your hand.
        card(r, 20474741L, on("trident", TRIGGER).optional().specialSummons().when(DrevScriptsG::normalSummonedSelf)
                .condition(ctx -> room(ctx) && !level3(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = level3(ctx);
                    if (list.isEmpty() || !room(ctx)) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon_hand", list, 1, 1).getFirst();
                    ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                }));

        // Rhinotaurus — 2 or more of your opponent's monsters destroyed by battle in the same Battle Phase: second attack.
        card(r, 83957459L, rule("twice", RestrictionKind.SECOND_ATTACK,
                (ctx, c) -> c == ctx.source() && ctx.battleLossCount(ctx.opponent()) >= 2));

        // Lock Cat — Normal Summoned: you can revive 1 Level 1 Beast from your GY in face-up Defense; its effects are negated.
        CardFilter smallBeast = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && c.data.monster().level() == 1 && c.data.monster().race() == MonsterRace.BEAST && ctx.canBeSpecialSummoned(c);
        card(r, 52346240L, on("lock", TRIGGER).optional().specialSummons().when(DrevScriptsG::normalSummonedSelf)
                .condition(DrevScriptsG::room).target(Targeting.exactly(1, smallBeast))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx) && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                        ctx.negateEffects(t);
                }));

        // Synchro Fusionist — sent to the GY as Synchro Material: add 1 « Polymerization » / « Fusion » Spell from your Deck.
        card(r, 15839054L, on("search", TRIGGER).optional().when(DrevScriptsG::usedForSynchro)
                .condition(ctx -> !fusionSpells(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = fusionSpells(ctx);
                    if (list.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.add_to_hand", list, 1, 1).getFirst();
                    ctx.reveal(pick);
                    ctx.returnToHand(pick);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Ultimate Axon Kicker — Fusion only; not destroyed by card effects; piercing; gain LP equal to the destroyed monster's ATK.
        card(r, 40101111L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                rule("tough", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, DrevScriptsG::self),
                rule("pierce", RestrictionKind.PIERCING, DrevScriptsG::self),
                on("drain", TRIGGER).allowedInDamageStep().recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> killed(ctx, e, ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance v = lastKilled(ctx, ctx.source());
                            if (v != null) ctx.gainLifePoints(ctx.controller(), Math.max(0, v.data.monster().atk()));
                        }));

        // Voltic Bicorn — destroyed by your opponent's card: both players send the top 7 cards of their Deck to the GY.
        card(r, 13995824L, on("volt", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.destroyedBy(ctx.source()) == ctx.opponent() && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller())
                .resolve(ctx -> {
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), 7);
                    ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 7);
                }));

        // D.D. Destroyer — removed from play from the field: you can select 1 face-up card your opponent controls and destroy it.
        card(r, 44792253L, on("revenge", TRIGGER).optional().canMissTiming().allowedInDamageStep().destroysTargets()
                .destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.BANISHED)
                .target(Targeting.exactly(1, (ctx, c) -> onFieldUp(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Stygian Street Patrol — burn Level x 100 ; banish from GY : Special Summon 1 Fiend with 2000 or less ATK from the hand.
        card(r, 13521194L,
                on("burn", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> killed(ctx, e, ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance v = lastKilled(ctx, ctx.source());
                            if (v != null) ctx.inflictDamage(ctx.opponent(), 100 * v.data.monster().level());
                        }),
                on("grave_call", IGNITION).specialSummons()
                        .condition(ctx -> inGrave(ctx) && room(ctx) && ctx.canBanishFromGraveyard() && !smallFiends(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> list = smallFiends(ctx);
                            if (list.isEmpty() || !room(ctx)) return;
                            CardInstance pick = ctx.select("ygocraft.select.special_summon_hand", list, 1, 1).getFirst();
                            ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                        }));

        // Alector, Sovereign of Birds — hand procedure; once per turn negate 1 face-up card for the turn; only 1 on the field.
        card(r, 17573739L,
                on("own", CONTINUOUS).handSpecialSummon(ctx -> opponentHasTwoOfAnAttribute(ctx)),
                rule("unique", RestrictionKind.UNIQUE_ON_FIELD, (ctx, c) -> false),
                on("hush", IGNITION).oncePerTurn().condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> onFieldUp(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !onFieldUp(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c, x) -> x.uid == uid && x.incarnation() == life);
                        }));
    }

    private static List<CardInstance> level3(EffectContext ctx) {
        return hand(ctx, ctx.controller()).stream()
                .filter(c -> c.data.isMonster() && ctx.level(c) == 3 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> fusionSpells(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isSpell()
                && (c.data.name().contains("Polymerization") || c.data.name().contains("Fusion"))
                && !c.data.name().equals("Diffusion Wave-Motion")).toList();
    }

    private static List<CardInstance> smallFiends(EffectContext ctx) {
        return hand(ctx, ctx.controller()).stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND
                && c.data.monster().atk() <= 2000 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void spells(CardScriptRegistry r) {
        // Blind Spot Strike — your Attack Position monster gains ATK equal to the DEF of 1 opponent's face-up Defense monster.
        CardFilter theirs = (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent() && c.position().isDefense();
        CardFilter mine = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && c.position() == BattlePosition.FACE_UP_ATTACK;
        card(r, 49267971L, on("activate", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.oneEach(mine, theirs))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (a == null || !mine.test(ctx, a)) { a = ctx.target(1); b = ctx.target(0); }
                    if (a != null && b != null && ctx.isStillValidTarget(a) && ctx.isStillValidTarget(b) && mine.test(ctx, a) && theirs.test(ctx, b))
                        ctx.modifyStatsUntil(a, ctx.effectiveDef(b), 0, EffectContext.Until.END_OF_TURN);
                }));

        // Unicorn Beacon — banished Level 5 or lower Beast / Winged Beast; banish 1 hand card and Special Summon it in Attack.
        CardFilter beast = banishedOwn(c -> c.data.monster().level() > 0 && c.data.monster().levelAtMost(5)
                && (c.data.monster().race() == MonsterRace.BEAST || c.data.monster().race() == MonsterRace.WINGED_BEAST))
                .and((ctx, c) -> ctx.canBeSpecialSummoned(c));
        card(r, 63595262L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx) && hand(ctx, ctx.controller()).stream().anyMatch(c -> c != ctx.source()))
                .target(Targeting.exactly(1, beast))
                .resolve(ctx -> {
                    List<CardInstance> cards = hand(ctx, ctx.controller()).stream().filter(c -> c != ctx.source()).toList();
                    if (cards.isEmpty()) return;
                    CardInstance out = ctx.select("ygocraft.select.banish_from_hand", cards, 1, 1).getFirst();
                    ctx.banish(out);
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }));

        // Miracle Synchro Fusion — Fusion (field / GY materials banished) of a Fusion that lists a Synchro Monster;
        // Set card destroyed by the opponent's effect: draw 1.
        CardFilter synchroFusion = DrevScriptsG::listsSynchro;
        card(r, 36484016L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> CrvScriptsC.canFuse(ctx, synchroFusion, true))
                        .resolve(ctx -> CrvScriptsC.fuse(ctx, synchroFusion, true)),
                on("backup", TRIGGER).drawsCards().allowedInDamageStep().when(DrevScriptsG::destroyedSetByOpponent)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Cursed Armaments — equip: -600 ATK for each monster you control ; sent from the field to the GY: re-equip.
        r.register(new SimpleScript(98867329L, List.of(
                MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                on("curse", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()),
                        ctx -> -600 * ctx.state().player(ctx.controller()).monsters().size(), ctx -> 0).build(),
                on("return", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            if (inGrave(ctx) && ctx.isStillValidTarget(ctx.target(0))) ctx.equipWithoutActivating(ctx.source(), ctx.target(0));
                        }).build())));

        // Summoning Curse — after a Special Summon, the controller banishes 1 card from their hand; End Phase: 500 LP or destroy.
        card(r, 61650133L,
                on("activate", CARD_ACTIVATION),
                on("toll", TRIGGER)
                        .when((ctx, e) -> onFieldUp(ctx.source()) && e instanceof DuelEvent.Summoned s && s.type().isSpecial()
                                && !hand(ctx, s.player()).isEmpty())
                        .resolve(DrevScriptsG::toll),
                on("upkeep", TRIGGER).threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> onFieldUp(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> {
                            if (!onFieldUp(ctx.source())) return;
                            boolean pay = ctx.state().player(ctx.controller()).lifePoints() >= 500 && ctx.chooseOption(ctx.controller(),
                                    "ygocraft.select.upkeep", List.of("ygocraft.option.pay_500", "ygocraft.option.destroy_card")) == 0;
                            if (pay) ctx.payLifePoints(500);
                            else ctx.destroy(ctx.source());
                        }));

        // Half Shut — cannot be destroyed by battle this turn, ATK halved until the end of this turn.
        card(r, 73048641L, on("activate", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    int uid = t.uid, life = t.incarnation(), half = ctx.effectiveAtk(t) / 2;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (c, x) -> x.uid == uid && x.incarnation() == life);
                    ctx.modifyStatsUntil(t, -half, 0, EffectContext.Until.END_OF_TURN);
                }));
    }

    /** Summoning Curse : chaque contrôleur d'un monstre Invoqué Spécialement bannit 1 carte de sa main (les choix d'abord). */
    private static void toll(EffectContext ctx) {
        List<Integer> players = ctx.triggerEvents().stream()
                .filter(e -> e instanceof DuelEvent.Summoned s && s.type().isSpecial())
                .map(e -> {
                    DuelEvent.Summoned s = (DuelEvent.Summoned) e;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && m.zone() == ZoneType.MONSTER_ZONE ? m.controller() : s.player();
                }).distinct().toList();
        List<CardInstance> out = new java.util.ArrayList<>();
        for (int p : players)
            if (!hand(ctx, p).isEmpty()) out.addAll(ctx.select(p, "ygocraft.select.banish_from_hand", hand(ctx, p), 1, 1));
        out.forEach(ctx::banish);
    }

    private static void traps(CardScriptRegistry r) {
        // Desperate Tag — face-up Attack monster destroyed by battle, during damage calculation: no damage, Special Summon
        // 1 Level 4 or lower Warrior from the hand at the end of the Damage Step.
        card(r, 34149830L,
                on("activate", CARD_ACTIVATION),
                on("activate_tag", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                        .condition(ctx -> doomed(ctx) != null && !warriors(ctx).isEmpty())
                        .resolve(DrevScriptsG::tagOut),
                on("tag", QUICK).allowedInDamageStep().specialSummons()
                        .condition(ctx -> onFieldUp(ctx.source()) && doomed(ctx) != null && !warriors(ctx).isEmpty()
                                && !ctx.usedThisTurn(tag(ctx)))
                        .resolve(ctx -> { if (onFieldUp(ctx.source())) tagOut(ctx); }));

        // Howl of the Wild — your monster destroys an opponent's monster by battle: 300 damage per face-up Beast you control.
        card(r, 97922283L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep(),
                on("howl", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> onFieldUp(ctx.source()) && beasts(ctx) > 0 && ctx.state().allCards().stream()
                                .filter(c -> c.controller() == ctx.controller() && c.data.isMonster())
                                .anyMatch(c -> {
                                    CardInstance v = killed(ctx, e, c);
                                    return v != null && v.owner == ctx.opponent();
                                }))
                        .resolve(ctx -> { if (onFieldUp(ctx.source())) ctx.inflictDamage(ctx.opponent(), 300 * beasts(ctx)); }));

        // Reanimation Wave — direct attack: halve the battle damage; at the end of the Damage Step revive a Synchro whose Level is
        // lower than or equal to the attacker's.
        card(r, 60312997L, on("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> ctx.attacker() != null && ctx.attackTarget() == null && ctx.attacker().controller() == ctx.opponent()
                        && MrdScripts.opponentJustAttacked(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.attacker() != null
                        && c.data.monster().levelAtMost(ctx.level(ctx.attacker()))))
                .resolve(ctx -> {
                    ctx.halveBattleDamage(ctx.controller());
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int uid = t.uid, life = t.incarnation();
                    atEndOfDamageStep(ctx, c -> {
                        CardInstance s = c.state().card(uid);
                        if (s != null && s.incarnation() == life && s.zone() == ZoneType.GRAVEYARD && room(c) && c.canBeSpecialSummoned(s))
                            c.specialSummon(s, c.controller(), c.choosePosition(s));
                    });
                }));

        // Chain Whirlwind — after a card on the field is destroyed by a card effect: destroy 2 Spells/Traps on the field.
        card(r, 22205600L, on("activate", CARD_ACTIVATION).allowedInDamageStep().destroysTargets().destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle()
                        && ctx.recentEvents().stream().anyMatch(m -> m instanceof DuelEvent.CardMoved cm && cm.uid() == d.uid()
                        && cm.from().isOnField())))
                .target(Targeting.exactly(2, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                        && c != ctx.source()))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Horn of the Phantom Beast — equip to 1 Beast / Beast-Warrior you control: +800 ATK, draw 1 when it destroys a monster.
        CardFilter horned = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                && (ctx.race(c) == MonsterRace.BEAST || ctx.race(c) == MonsterRace.BEAST_WARRIOR);
        card(r, 21350571L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, horned))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && horned.test(ctx, ctx.target(0)))
                                ctx.equip(ctx.source(), ctx.target(0), 800, 0);
                        }),
                on("horn_draw", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance v = onFieldUp(ctx.source()) ? killed(ctx, e, ctx.equippedMonster(ctx.source())) : null;
                            return v != null && v.owner == ctx.opponent();
                        })
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Anti-Magic Prism — opponent activates a Quick-Play Spell: destroy 1 card on the field.
        card(r, 20138923L, on("activate", CARD_ACTIVATION).allowedInDamageStep().destroysTargets().destroysSpellTraps(ctx -> true)
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && ctx.respondingTo().effect().type() == CARD_ACTIVATION && ctx.respondingTo().source().data.isSpell()
                        && ctx.respondingTo().source().data.spellType() == SpellType.QUICK_PLAY)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Super Rush Recklessly — destroy your Beast, and if you do, shuffle 1 opponent's monster into the Deck.
        CardFilter myBeast = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.BEAST;
        CardFilter foe = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent();
        card(r, 32854013L, on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .target(Targeting.oneEach(myBeast, foe))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (a == null || !myBeast.test(ctx, a)) { a = ctx.target(1); b = ctx.target(0); }
                    if (a != null && ctx.isStillValidTarget(a) && myBeast.test(ctx, a) && ctx.destroy(a) && b != null && ctx.isStillValidTarget(b))
                        ctx.shuffleIntoDeckOf(b, b.owner);
                }));
    }

    private static int beasts(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.BEAST).count();
    }
}
