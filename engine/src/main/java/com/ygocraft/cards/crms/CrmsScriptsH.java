package com.ygocraft.cards.crms;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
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
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Crimson Crisis, lot H : Magies et Pièges génériques. */
final class CrmsScriptsH {
    private CrmsScriptsH() {}

    static final CardData ARCHFIEND_TOKEN = CardData.monster(42956964L, "Nightmare Archfiend Token", new MonsterData(MonsterFrame.NORMAL,
            Set.of(), Attribute.DARK, MonsterRace.FIEND, 6, 2000, 2000), "");

    static void register(CardScriptRegistry r) {
        // Star Blast — Pay any number of LP in multiples of 500; reduce the Level of 1 monster you control or that is in your
        // hand by 1 for each 500 LP you paid, until the End Phase. (Le montant est déclaré à l'activation.)
        r.register(SimpleScript.of(67196946L, activation()
                .condition(ctx -> !blastAmounts(ctx).isEmpty())
                .cost(Cost.declaring(Cost.of(ctx -> !blastAmounts(ctx).isEmpty(), ctx -> ctx.payLifePoints(500 * (ctx.costValue() + 1))),
                        "ygocraft.select.star_blast_amount", CrmsScriptsH::blastAmounts))
                .resolve(ctx -> {
                    int levels = ctx.costValue() + 1;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.star_blast", blastable(ctx), 1, 1);
                    if (!chosen.isEmpty()) ctx.changeLevelThisTurn(chosen.getFirst(), -levels);
                }).build()));

        // Spirit Force — During your opponent's turn, at damage calculation: Make the battle damage you take from this battle 0,
        // then you can add 1 Warrior Tuner monster with 1500 or less DEF from your GY to your hand.
        r.register(SimpleScript.of(16674846L, activation()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                        && ctx.expectedBattleDamage(ctx.controller()) > 0)
                .allowedInDamageStep()
                .resolve(ctx -> {
                    List<CardInstance> tuners = me(ctx).graveyard().stream().filter(c -> c.data.isMonster()
                            && ctx.race(c) == MonsterRace.WARRIOR && c.data.monster().has(MonsterAbility.TUNER) && c.data.monster().def() <= 1500).toList();
                    List<CardInstance> back = ctx.select("ygocraft.select.spirit_force", tuners, 0, 1);
                    ctx.preventBattleDamage(ctx.controller());
                    if (back.isEmpty()) return;
                    ctx.then();
                    ctx.returnToHand(back.getFirst());
                }).build()));

        // Descending Lost Star — Target 1 Synchro Monster in your GY; Special Summon it in Defense Position, but its effects are
        // negated, its Level is reduced by 1, its DEF becomes 0, also its battle position cannot be changed.
        r.register(SimpleScript.of(42079445L, activation().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && synchro(c)
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                    ctx.negateEffects(t);
                    ctx.lowerLevelOnField(t, 1);
                    ctx.setOriginalDef(t, 0);
                    ctx.lockPositionUntilTurn(t, Integer.MAX_VALUE);
                }).build()));

        // Shining Silver Force — Counter : when your opponent activates a Trap Card that inflicts damage: negate the activation,
        // destroy it and all face-up Spell and Trap Cards your opponent controls.
        r.register(SimpleScript.of(89563150L, activation()
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    return l != null && l.controller() == ctx.opponent() && l.effect().type() == EffectType.CARD_ACTIVATION
                            && l.source().data.isTrap() && (ctx.wouldInflictDamage(l, 0) || ctx.wouldInflictDamage(l, 1));
                })
                .threatensTraps((ctx, p) -> p == ctx.opponent())
                .resolve(ctx -> {
                    var l = ctx.respondingTo();
                    if (l == null) return;
                    ctx.negateActivation(l);
                    ctx.destroyAll(ctx.state().player(ctx.opponent()).spellTraps().stream()
                            .filter(c -> c.isFaceUp() && c != l.source()).toList());
                }).build()));

        // Half or Nothing — During your opponent's Battle Phase (except the Damage Step): your opponent chooses 1 of these effects.
        // ● Halve the ATK of all monsters they currently control, until the end of the Battle Phase. ● End the Battle Phase.
        r.register(SimpleScript.of(15552258L, activation()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().phase() == Phase.BATTLE
                        && ctx.state().damageTiming() == null)
                .resolve(ctx -> {
                    int pick = ctx.chooseOption(ctx.opponent(), "ygocraft.select.half_or_nothing",
                            List.of("ygocraft.option.halve_atk", "ygocraft.option.end_battle"));
                    if (pick == 1) {
                        ctx.endBattlePhase();
                        return;
                    }
                    for (CardInstance m : ctx.state().player(ctx.opponent()).monsters())
                        if (m.isFaceUp()) ctx.modifyStatsUntil(m, -(ctx.effectiveAtk(m) / 2), 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                }).build()));

        // Nightmare Archfiends — Tribute 1 monster; Special Summon 3 "Nightmare Archfiend Tokens" to your opponent's field in
        // Attack Position. Each time 1 is destroyed, its controller takes 800 damage.
        r.register(SimpleScript.of(42956963L, activation().specialSummons()
                .condition(ctx -> freeZones(ctx, ctx.opponent()) >= 3)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> List.copyOf(me(ctx).monsters()), 1,
                        (ctx, l) -> ctx.tribute(l.getFirst())))
                .resolve(ctx -> {
                    int opp = ctx.opponent();
                    if (freeZones(ctx, opp) < 3) return;
                    for (int i = 0; i < 3; i++) {
                        List<CardInstance> before = List.copyOf(ctx.state().player(opp).monsters());
                        if (!ctx.specialSummonToken(ARCHFIEND_TOKEN, opp, BattlePosition.FACE_UP_ATTACK)) return;
                        for (CardInstance t : ctx.state().player(opp).monsters())
                            if (!before.contains(t))
                                ctx.whenDestroyed(t, c2 -> c2.inflictDamage(c2.controllerWhenItLeftTheField(c2.target(0)), 800));
                    }
                }).build()));

        // Ebon Arrow — Select 1 face-up monster you control. Until the End Phase it loses 500 ATK and inflicts piercing damage ;
        // when it destroys a monster by battle and sends it to the GY this turn, inflict its original DEF to your opponent.
        r.register(SimpleScript.of(88341502L, activation()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                .allowedInDamageStep()
                .condition(EffectContext::damageNotYetCalculated)
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int life = t.incarnation(), turn = ctx.state().turnNumber();
                    ctx.modifyStatsUntil(t, -500, 0, EffectContext.Until.END_OF_TURN);
                    ctx.restrictThisTurn(RestrictionKind.PIERCING, (c2, c) -> c == t && c.incarnation() == life);
                    ctx.watchEvents(turn, (c2, e) -> {
                        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                        // t peut avoir été détruit dans le même combat
                        if (t.incarnation() != life && t.zone() == ZoneType.MONSTER_ZONE) return false;
                        c2.destroyedByBattleThisTurn(t).stream().filter(v -> v.uid == d.uid() && v.zone() == ZoneType.GRAVEYARD).findFirst()
                                .ifPresent(v -> c2.inflictDamage(c2.opponent(), Math.max(0, v.data.monster().def())));
                        return false;                                  // chaque monstre détruit ce tour
                    });
                }).build()));

        // Fake Explosion — When an opponent's monster declares an attack: monsters cannot be destroyed by this battle ; after
        // damage calculation, Special Summon 1 "Summon Reactor SK" from your hand or GY. (shortcut: activable sans Réacteur.)
        r.register(SimpleScript.of(41234315L, activation()
                .condition(com.ygocraft.cards.mrd.MrdScripts::opponentJustAttacked)
                .resolve(ctx -> {
                    if (ctx.attacker() == null) return;
                    ctx.protectBattlersThisBattle();
                    ctx.afterThisDamageCalculation(c2 -> {
                        List<CardInstance> found = new ArrayList<>(me(c2).hand());
                        found.addAll(me(c2).graveyard());
                        found.removeIf(c -> !Filters.hasName(c, "Summon Reactor SK") || !c2.canBeSpecialSummoned(c));
                        if (me(c2).freeMonsterZone() < 0) return;
                        List<CardInstance> chosen = c2.select("ygocraft.select.special_summon", found, 1, 1);
                        if (!chosen.isEmpty()) c2.specialSummon(chosen.getFirst(), c2.controller(), c2.choosePosition(chosen.getFirst()));
                    });
                }).build()));

        // Synchro Change — Banish 1 face-up Synchro Monster you control ; Special Summon 1 Synchro Monster from your Extra Deck
        // with the same Level. Its effects are negated.
        r.register(SimpleScript.of(36737092L, activation().specialSummons()
                .cost(Cost.choose("ygocraft.select.banish_synchro", ctx -> me(ctx).monsters().stream()
                        .filter(m -> m.isFaceUp() && synchro(m) && !sameLevel(ctx, ctx.level(m)).isEmpty()).toList(), 1, (ctx, l) -> {
                    ctx.setCostValue(ctx.level(l.getFirst()));
                    ctx.banish(l.getFirst());
                }))
                .resolve(ctx -> {
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", sameLevel(ctx, ctx.costValue()), 1, 1);
                    if (chosen.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance s = chosen.getFirst();
                    if (ctx.specialSummonFromExtra(s, ctx.choosePosition(s))) ctx.negateEffects(s);
                }).build()));
    }

    private static EffectDefinition.Builder activation() { return EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean synchro(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO; }

    private static int freeZones(EffectContext ctx, int player) {
        return (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == player).count();
    }

    private static List<CardInstance> sameLevel(EffectContext ctx, int level) {
        return me(ctx).extraDeck().stream().filter(c -> synchro(c) && c.data.monster().level() == level).toList();
    }

    /** Monstres à votre Terrain ou en main dont le Niveau peut encore baisser. */
    private static List<CardInstance> blastable(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).hand());
        out.addAll(me(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList());
        out.removeIf(c -> !c.data.isMonster() || ctx.levelAtMost(c, 1));
        return out;
    }

    private static List<String> blastAmounts(EffectContext ctx) {
        int levels = Math.min((me(ctx).lifePoints() - 1) / 500, blastable(ctx).stream().mapToInt(ctx::level).max().orElse(1) - 1);
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= levels; i++) out.add("number:" + i * 500);
        return out;
    }
}
