package com.ygocraft.cards.drl2;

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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Dragons of Legend 2, lot D : Dragon Noir aux Yeux Rouges (Épée, Rituels, Pièges). */
final class Drl2ScriptsD {
    private Drl2ScriptsD() {}

    private static final long LORD_OF_THE_RED = 19025379L, PALADIN_OF_DARK_DRAGON = 71408082L, CHICK = 36262024L;

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean redEyes(CardInstance c) { return Filters.isArchetype(c, "Red-Eyes"); }

    private static List<CardInstance> mine(EffectContext ctx, java.util.function.Function<com.ygocraft.engine.state.PlayerState, List<CardInstance>> zone,
                                           java.util.function.Predicate<CardInstance> f) {
        return zone.apply(ctx.state().player(ctx.controller())).stream().filter(f).toList();
    }

    static void register(CardScriptRegistry r) {
        // Red-Eyes Black Dragon Sword — Must be Special Summoned with "The Claw of Hermos", using a Dragon monster. If this card
        // is Special Summoned: Target 1 other face-up monster on the field; equip this card to it. It gains 1000 ATK, and 500
        // ATK/DEF for each Dragon monster on the field and in the GYs.
        r.register(new SimpleScript(19747827L, List.of(
                on("never_normal", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                on("only_claw", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> Filters.hasName(by, "The Claw of Hermos")).build(),
                on("equip", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> c != ctx.source())))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (self.zone() != ZoneType.MONSTER_ZONE || !self.isFaceUp()) return;
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !ctx.equipMonsterOnSide(self, t, ctx.controller()))
                                ctx.sendToGraveyard(self);
                        }).build(),
                on("blade", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && Integer.valueOf(c.uid).equals(ctx.source().equippedToUid()),
                        ctx -> 1000 + 500 * dragons(ctx), ctx -> 500 * dragons(ctx)).build())));

        // Lord of the Red — Once per turn, during either player's turn, when a card or effect is activated, except "Lord of the
        // Red": You can target 1 monster on the field; destroy it. Once per turn (…): You can target 1 Spell/Trap Card on the
        // field; destroy it.
        r.register(new SimpleScript(LORD_OF_THE_RED, List.of(
                lord("lord_monster").destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> destroyTarget(ctx, ZoneType.MONSTER_ZONE)).build(),
                lord("lord_st").destroysTargets().destroysSpellTraps(ctx -> true)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE))
                        .resolve(ctx -> destroyTarget(ctx, null)).build())));

        // Red-Eyes Transmigration — used to Ritual Summon "Lord of the Red". You must also Tribute monsters from your hand or
        // field, and/or banish "Red-Eyes" monsters from your Graveyard, except "Red-Eyes B. Chick", whose total Levels equal 8+.
        r.register(com.ygocraft.cards.mrl.MrlScripts.ritualSpell(45410988L, m -> m.id() == LORD_OF_THE_RED, false, 0,
                ctx -> mine(ctx, p -> p.graveyard(), c -> c.data.isMonster() && c.data.monster().hasLevel() && redEyes(c) && c.data.id() != CHICK)));

        // Dark Dragon Ritual — used to Ritual Summon "Paladin of Dark Dragon" (Levels 4 or more). During your Main Phase, except
        // the turn this card was sent to the GY: banish this card from your GY; add 1 "Red-Eyes" Spell/Trap from your Deck.
        List<EffectDefinition> dark = new ArrayList<>(com.ygocraft.cards.mrl.MrlScripts.ritualSpell(18803791L, PALADIN_OF_DARK_DRAGON).effects());
        dark.add(on("grave_ritual", EffectType.IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source())
                        && ctx.state().turnPlayer() == ctx.controller() && !redEyesSpellTraps(ctx).isEmpty())
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                        ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> found = redEyesSpellTraps(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    ctx.returnToHand(c);
                    ctx.reveal(c);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
        r.register(new SimpleScript(18803791L, dark));

        // Paladin of Dark Dragon — At the start of the Damage Step, if this card attacks a Defense Position monster: Destroy that
        // monster. You can Tribute this card; Special Summon 1 "Red-Eyes" monster from your hand or Deck, except "Red-Eyes B.
        // Chick". You can only use this effect of "Paladin of Dark Dragon" once per turn.
        r.register(new SimpleScript(PALADIN_OF_DARK_DRAGON, List.of(
                on("cut", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && ctx.attacker() == ctx.source() && ctx.attackTarget() != null && defense(ctx.attackTarget()))
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (t != null && t.zone() == ZoneType.MONSTER_ZONE && defense(t)) ctx.destroy(t);
                        }).build(),
                on("paladin_ss", EffectType.IGNITION).specialSummons().hardOncePerTurn()
                        .condition(ctx -> !paladinTargets(ctx).isEmpty()
                                && (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 || ctx.source().sequence() < 5))
                        .cost(Cost.tributing(Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp(),
                                ctx -> ctx.tribute(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> found = paladinTargets(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = m.zone() == ZoneType.DECK;
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Red-Eyes Spirit — Target 1 "Red-Eyes" monster in your GY; Special Summon it.
        CardFilter spirit = Filters.cardInGraveyard().and(Filters.ownedByYou())
                .and((ctx, c) -> c.data.isMonster() && redEyes(c) && ctx.canBeSpecialSummoned(c));
        r.register(SimpleScript.of(44397496L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, spirit))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        // Red-Eyes Burn — If a face-up "Red-Eyes" monster(s) you control, except "Red-Eyes B. Chick", is destroyed by battle or
        // card effect: Target 1 of those monsters; both players take damage equal to its original ATK. 1 per turn.
        CardFilter burned = (ctx, c) -> (c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.BANISHED) && c.data.isMonster()
                && redEyes(c) && c.data.id() != CHICK && ctx.originalAtk(c) > 0 && ctx.wasFaceUpWhenItLeftTheField(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid);
        r.register(SimpleScript.of(71782404L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().allowedInDamageStep()
                .inflictsDamage(DamageThreat.BOTH)
                .target(Targeting.exactly(1, burned))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (t.zone() != ZoneType.GRAVEYARD && t.zone() != ZoneType.BANISHED) return;
                    int atk = ctx.originalAtk(t);
                    ctx.inflictDamage(ctx.opponent(), atk);
                    ctx.inflictDamage(ctx.controller(), atk);
                }).build()));
    }

    private static boolean defense(CardInstance c) {
        return c.position() == BattlePosition.FACE_UP_DEFENSE || c.position() == BattlePosition.FACE_DOWN_DEFENSE;
    }

    private static int dragons(EffectContext ctx) {
        int n = 0;
        for (int p = 0; p < 2; p++) {
            var side = ctx.state().player(p);
            for (CardInstance c : side.monsters())
                if (c.isFaceUp() && ctx.race(c) == com.ygocraft.engine.card.MonsterRace.DRAGON) n++;
            for (CardInstance c : side.graveyard())
                if (c.data.isMonster() && ctx.race(c) == com.ygocraft.engine.card.MonsterRace.DRAGON) n++;
        }
        return n;
    }

    private static EffectDefinition.Builder lord(String key) {
        return on(key, EffectType.QUICK).oncePerTurn().condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE
                && ctx.source().isFaceUp() && ctx.respondingTo() != null && ctx.respondingTo().source().data.id() != LORD_OF_THE_RED);
    }

    /** {@code zone} null : la cible est une Magie/Piège. */
    private static void destroyTarget(EffectContext ctx, ZoneType zone) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t) && (zone == null || t.zone() == zone)) ctx.destroy(t);
    }

    private static List<CardInstance> redEyesSpellTraps(EffectContext ctx) {
        return mine(ctx, p -> p.deck(), c -> (c.data.isSpell() || c.data.isTrap()) && redEyes(c) && ctx.addable(c));
    }

    private static List<CardInstance> paladinTargets(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(mine(ctx, p -> p.hand(), c -> true));
        out.addAll(ctx.state().player(ctx.controller()).deck());
        out.removeIf(c -> !c.data.isMonster() || !redEyes(c) || c.data.id() == CHICK || !ctx.canBeSpecialSummoned(c));
        return out;
    }
}
