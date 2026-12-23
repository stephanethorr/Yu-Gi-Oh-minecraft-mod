package com.ygocraft.cards.special;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Promos du printemps 2004 : Dawn of Destiny, Power of Chaos (Kaiba, Joey), Tour 2004, Reshef of Destruction. */
final class SpecialScriptsI {
    private SpecialScriptsI() {}

    static void register(CardScriptRegistry r) {
        // Mesmeric Control — pendant le prochain tour adverse, ses monstres ne changent pas de position.
        r.register(SimpleScript.of(48642904L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(ctx -> {
                    int me = ctx.controller();
                    int last = ctx.state().turnNumber() + (ctx.state().turnPlayer() == me ? 1 : 2);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_CHANGE_POSITION, (c2, c) -> c.controller() != me, last);
                }).build()));
        // Dark Sage — Sacrifiez « Dark Magician » après un Time Wizard réussi (effet porté par Time Wizard, voir MrdScripts).
        r.register(SimpleScript.of(92377303L, EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build()));
        // Widespread Ruin — à l'attaque adverse : détruit le monstre en Attaque adverse à la plus haute ATK.
        r.register(SimpleScript.of(77754944L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(com.ygocraft.cards.lon.LonScripts::opponentDeclaredAttack)
                .resolve(ctx -> {
                    List<CardInstance> attackers = ctx.state().player(ctx.opponent()).monsters().stream()
                            .filter(m -> m.isFaceUp() && m.position().isAttack()).toList();
                    if (attackers.isEmpty()) return;
                    int best = attackers.stream().mapToInt(ctx::effectiveAtk).max().orElseThrow();
                    List<CardInstance> tied = attackers.stream().filter(m -> ctx.effectiveAtk(m) == best).toList();
                    ctx.destroy(tied.size() == 1 ? tied.getFirst() : ctx.select("ygocraft.select.destroy", tied, 1, 1).getFirst());
                }).build()));
        // Aqua Chorus — les monstres qui partagent leur nom gagnent 500 ATK/DEF.
        r.register(new SimpleScript(95132338L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated).build(),
                EffectDefinition.builder("chorus", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && ctx.state().monstersOnField().stream().anyMatch(o -> o != c && o.isFaceUp() && o.data.name().equals(c.data.name())),
                        ctx -> 500, ctx -> 500).build())));
        // Seal of the Ancients — payez 1000 : voyez les cartes face verso adverses.
        r.register(SimpleScript.of(97809599L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.payLp(1000))
                .condition(ctx -> !hidden(ctx).isEmpty())
                .resolve(ctx -> ctx.selectRevealed("ygocraft.select.look_at", hidden(ctx), 0, 1)).build()));
        // Machine King — +100 ATK par monstre Machine.
        r.register(SimpleScript.of(46700124L, EffectDefinition.builder("kingdom", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> 100 * (int) ctx.state().monstersOnField().stream()
                        .filter(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.MACHINE).count(), ctx -> 0).build()));
        // Sebek's Blessing — après des dommages d'attaque directe : gagnez autant de LP.
        r.register(SimpleScript.of(22537443L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep().recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .condition(ctx -> directDamage(ctx) > 0)
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), directDamage(ctx))).build()));
        // Sword of Dragon's Soul — Guerrier +700 ATK ; le Dragon combattu est détruit à la fin de la Battle Phase.
        EffectParts.CardFilter warrior = Filters.faceUpMonster().and(Filters.race(MonsterRace.WARRIOR));
        r.register(new SimpleScript(61405855L, List.of(
                com.ygocraft.cards.mrd.MrdScripts.equipActivation(warrior, 700, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(warrior),
                EffectDefinition.builder("slay", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION && foughtDragon(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance dragon = foughtDragon(ctx);
                            if (dragon != null) ctx.atEndOfBattlePhase(c2 -> { if (dragon.zone() == ZoneType.MONSTER_ZONE) c2.destroy(dragon); });
                        }).build())));
        // Dark Magician Knight — à son Invocation Spéciale : détruit 1 carte du Terrain.
        r.register(SimpleScript.of(50725996L,
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("slash", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
        // Knight's Title — Sacrifiez 1 « Dark Magician » : Invoquez « Dark Magician Knight ».
        r.register(SimpleScript.of(87210505L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.tributesAllowed() && !magicians(ctx).isEmpty() && !named(ctx, "Dark Magician Knight", true).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> mine = magicians(ctx), knights = named(ctx, "Dark Magician Knight", true);
                    if (mine.isEmpty() || knights.isEmpty() || !ctx.tributesAllowed()) return;
                    CardInstance tribute = ctx.select("ygocraft.select.tribute", mine, 1, 1).getFirst();
                    ctx.tribute(tribute);
                    ctx.specialSummonProperly(knights.getFirst(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }).build()));
        // Sage's Stone — avec « Dark Magician Girl » : Invoquez « Dark Magician » de la main ou du Deck.
        r.register(SimpleScript.of(13604200L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && Filters.hasName(m, "Dark Magician Girl"))
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !named(ctx, "Dark Magician", false).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = named(ctx, "Dark Magician", false);
                    if (!found.isEmpty()) ctx.specialSummon(found.getFirst(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }).build()));
    }

    private static List<CardInstance> magicians(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m.isFaceUp() && Filters.hasName(m, "Dark Magician")).toList();
    }

    private static List<CardInstance> named(EffectContext ctx, String name, boolean graveToo) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>(me.hand());
        out.addAll(me.deck());
        if (graveToo) out.addAll(me.graveyard());
        out.removeIf(c -> !Filters.hasName(c, name));
        return out;
    }

    private static List<CardInstance> hidden(EffectContext ctx) {
        var foe = ctx.state().player(ctx.opponent());
        List<CardInstance> out = new ArrayList<>(foe.monsters());
        out.addAll(foe.spellTraps());
        out.removeIf(CardInstance::isFaceUp);
        return out;
    }

    private static int directDamage(EffectContext ctx) {
        return ctx.recentEvents().stream().mapToInt(e -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent()
                && b.victimUid() < 0 ? b.amount() : 0).sum();
    }

    private static CardInstance foughtDragon(EffectContext ctx) {
        CardInstance bearer = ctx.equippedMonster(ctx.source()), a = ctx.attacker(), t = ctx.attackTarget();
        if (bearer == null || a == null || t == null) return null;
        CardInstance foe = a == bearer ? t : t == bearer ? a : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && ctx.race(foe) == MonsterRace.DRAGON ? foe : null;
    }
}
