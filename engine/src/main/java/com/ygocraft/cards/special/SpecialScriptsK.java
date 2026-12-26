package com.ygocraft.cards.special;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Octobre 2004 à janvier 2005 : Dark Beginning 1, DBT, Tournament Pack 5, CMC, DL6, Cyber-Stein, Archfiend of Gilfer. */
final class SpecialScriptsK {
    private SpecialScriptsK() {}

    static void register(CardScriptRegistry r) {
        // Big Shield Gardna — annule une Magie qui le cible face verso ; attaqué : passe en Attaque à la fin du Damage Step.
        r.register(new SimpleScript(65240384L, List.of(
                EffectDefinition.builder("shield", CONTINUOUS).restriction(RestrictionKind.FACE_DOWN_NEGATES_TARGETING_SPELL, Filters.self()).build(),
                EffectDefinition.builder("lowered", CONTINUOUS).afterBeingAttacked((ctx, atk) -> {
                    if (faceUpMonster(ctx.source()) && !ctx.source().position().isAttack()) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_ATTACK);
                }).build())));
        // Makyura the Destructor — envoyé de la Zone Monstre au Cimetière : 1 Piège activable de la main ce tour.
        r.register(SimpleScript.of(21593977L, EffectDefinition.builder("destructor", TRIGGER).hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                        && m.from() == ZoneType.MONSTER_ZONE && m.to() == ZoneType.GRAVEYARD)
                .resolve(EffectContext::allowTrapFromHandThisTurn).build()));
        // Emes the Infinity — +700 ATK à chaque monstre adverse détruit au combat et envoyé au Cimetière.
        r.register(SimpleScript.of(43580269L, EffectDefinition.builder("infinity", TRIGGER).when(SpecialScriptsK::killed)
                .resolve(ctx -> { if (faceUpMonster(ctx.source())) ctx.modifyStats(ctx.source(), 700, 0); }).build()));
        // D.D. Assailant — détruit au combat par un monstre adverse : bannit ce monstre et cette carte.
        r.register(SimpleScript.of(70074904L, EffectDefinition.builder("assail", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && killer(ctx) != null)
                .resolve(ctx -> {
                    CardInstance foe = killer(ctx);
                    if (foe != null) ctx.banish(foe);
                    if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.banish(ctx.source());
                }).build()));
        // Twinheaded Beast — deux attaques par Battle Phase.
        r.register(SimpleScript.of(82035781L, EffectDefinition.builder("twice", CONTINUOUS).restriction(RestrictionKind.SECOND_ATTACK, Filters.self()).build()));
        // Luminous Soldier — +500 ATK contre un monstre TÉNÈBRES, pendant le Damage Step seulement.
        r.register(SimpleScript.of(57482479L, EffectDefinition.builder("light", CONTINUOUS).scalingAura(Filters.self(), ctx -> {
            CardInstance foe = ctx.attacker() == ctx.source() ? ctx.attackTarget() : ctx.attackTarget() == ctx.source() ? ctx.attacker() : null;
            return ctx.state().battleStep() == BattleStep.DAMAGE && foe != null && foe.isFaceUp() && ctx.hasAttribute(foe, Attribute.DARK) ? 500 : 0;
        }, ctx -> 0).build()));
        // Magical Thorn — 500 dommages par carte que l'adversaire défausse au Cimetière.
        r.register(new SimpleScript(53119267L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("thorn", TRIGGER).allowedInDamageStep().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && discarded(ctx, e))
                        .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.setCostValue((int) ctx.recentEvents().stream().filter(e -> discarded(ctx, e)).count())))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500 * ctx.costValue())).build())));
        // Abyss Soldier — une fois par tour, défaussez 1 monstre EAU : renvoie 1 carte du Terrain en main.
        r.register(SimpleScript.of(18318842L, EffectDefinition.builder("abyss", IGNITION).oncePerTurn()
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER)).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));
        // Inferno Hammer — après avoir tué un monstre adverse : retourne 1 monstre adverse face verso.
        r.register(SimpleScript.of(17185260L, EffectDefinition.builder("hammer", TRIGGER).optional().canMissTiming().when(SpecialScriptsK::killed)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and((ctx, c) -> !c.isToken() && ctx.faceDownAllowed())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                }).build()));
        // Teva — Invoqué par Sacrifice : l'adversaire ne peut pas attaquer pendant son prochain tour.
        r.register(SimpleScript.of(16469012L, EffectDefinition.builder("peace", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                .resolve(ctx -> {
                    int foe = ctx.opponent(), turn = ctx.state().turnNumber() + (ctx.state().turnPlayer() == foe ? 2 : 1);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == foe && c2.state().turnNumber() == turn, turn);
                }).build()));
        // Toon Gemini Elf.
        r.register(new SimpleScript(42386471L, SpecialScriptsK.toon(EffectDefinition.builder("steal", TRIGGER).makesDiscard()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));
        // Cyber-Stein — payez 5000 LP : Invoque 1 Fusion de l'Extra Deck en Attaque.
        r.register(SimpleScript.of(69015963L, EffectDefinition.builder("stein", IGNITION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !fusions(ctx).isEmpty())
                .cost(EffectParts.Cost.payLp(5000))
                .resolve(ctx -> {
                    List<CardInstance> found = fusions(ctx);
                    if (!found.isEmpty()) ctx.specialSummonFromExtra(ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst(), BattlePosition.FACE_UP_ATTACK);
                }).build()));
        // Archfiend of Gilfer — envoyé au Cimetière : s'équipe à 1 monstre face recto, qui perd 500 ATK.
        r.register(SimpleScript.of(50287060L, EffectDefinition.builder("possess", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && ctx.equipSelfTo(t)) ctx.adjustEquipBonus(ctx.source(), -500, 0);
                }).build()));
    }

    /**
     * Monstre Toon Invocable normalement : pas d'attaque le tour de son Invocation, détruit avec « Toon World », attaque
     * directe tant que vous contrôlez « Toon World » et que l'adversaire n'a aucun Toon ; plus l'effet {@code own}.
     */
    static List<EffectDefinition> toon(EffectDefinition own) {
        return List.of(
                EffectDefinition.builder("sickness", CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source() && ctx.summonedThisTurn(c)).build(),
                EffectDefinition.builder("direct", CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source()
                        && ctx.state().player(ctx.controller()).spellTraps().stream().anyMatch(w -> w.isFaceUp() && Filters.hasName(w, "Toon World"))
                        && ctx.state().player(ctx.opponent()).monsters().stream().noneMatch(m -> m.isFaceUp() && m.data.monster().has(com.ygocraft.engine.card.MonsterAbility.TOON))).build(),
                EffectDefinition.builder("world_gone", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && faceUpMonster(ctx.source())
                                && ctx.state().card(d.uid()) != null && Filters.hasName(ctx.state().card(d.uid()), "Toon World"))
                        .resolve(ctx -> { if (faceUpMonster(ctx.source())) ctx.destroy(ctx.source()); }).build(),
                own);
    }

    static boolean faceUpMonster(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** Cette carte vient de détruire au combat un monstre adverse, envoyé au Cimetière. */
    static boolean killed(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || !faceUpMonster(ctx.source())) return false;
        CardInstance v = ctx.state().card(d.uid());
        return v != null && ctx.controllerWhenItLeftTheField(v) == ctx.opponent() && v.zone() == ZoneType.GRAVEYARD && ctx.destroyedByBattleThisTurn(ctx.source()).contains(v);
    }

    /** Le monstre adverse qui a détruit cette carte au combat (peut-être au Cimetière lui aussi). */
    static CardInstance killer(EffectContext ctx) {
        List<CardInstance> seen = new ArrayList<>(ctx.state().player(ctx.opponent()).monsters());
        seen.addAll(ctx.state().player(ctx.opponent()).graveyard());
        return seen.stream().filter(m -> ctx.destroyedByBattleThisTurn(m).contains(ctx.source())).findFirst().orElse(null);
    }

    private static boolean discarded(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDiscarded d && d.player() == ctx.opponent() && ctx.state().card(d.uid()) != null
                && ctx.state().card(d.uid()).zone() == ZoneType.GRAVEYARD;
    }

    /** Sauf les Fusions « Must be Fusion Summoned » et « Must first be Special Summoned… ». */
    private static List<CardInstance> fusions(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().frame() == MonsterFrame.FUSION && !c.data.text().contains("Must ")).toList();
    }
}
