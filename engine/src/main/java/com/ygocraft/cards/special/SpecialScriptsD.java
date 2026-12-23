package com.ygocraft.cards.special;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectContext.Until;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Map;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Tournament Pack: 2nd Season (TP2), promos The Eternal Duelist Soul (EDS) et Forbidden Memories (FMR). */
final class SpecialScriptsD {
    private static final long METALMORPH = 68540058L;
    /** Monstre équipé de Metalmorph → forme métal du Deck (Red-Eyes Black Dragon, Zoa). */
    private static final Map<Long, Long> METAL_FORMS = Map.of(74677422L, 64335804L, 24311372L, 50705071L);

    private SpecialScriptsD() {}

    static void register(CardScriptRegistry r) {
        // --- TP2 -------------------------------------------------------------------------------
        // Morphing Jar — FLIP : les deux joueurs défaussent leur main puis piochent 5.
        r.register(SimpleScript.of(33508719L, EffectDefinition.builder("flip", EffectType.FLIP).drawsCards().resolve(ctx -> {
            for (int p : new int[]{ctx.controller(), ctx.opponent()}) List.copyOf(ctx.state().player(p).hand()).forEach(ctx::discard);
            ctx.draw(ctx.controller(), 5);
            ctx.draw(ctx.opponent(), 5);
        }).build()));
        // Dragon Seeker — Invoqué Normalement ou par Flip : détruit 1 Dragon face recto (obligatoire, sans cibler).
        r.register(SimpleScript.of(28563545L, EffectDefinition.builder("seek", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP)
                        || e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp() && ctx.source().isFaceUp())
                .resolve(ctx -> {
                    List<CardInstance> dragons = faceUp(ctx, MonsterRace.DRAGON);
                    if (!dragons.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", dragons, 1, 1).getFirst());
                }).build()));
        // Exile of the Wicked — détruit tous les Démons.
        r.register(SimpleScript.of(26725158L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !faceUp(ctx, MonsterRace.FIEND).isEmpty())
                .resolve(ctx -> faceUp(ctx, MonsterRace.FIEND).forEach(ctx::destroy)).build()));
        // Call of the Grave — annule l'effet du Monster Reborn adverse.
        r.register(SimpleScript.of(16970158L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() != ctx.controller()
                        && Filters.hasName(ctx.respondingTo().source(), "Monster Reborn"))
                .resolve(ctx -> ctx.negateEffect(ctx.respondingTo())).build()));
        r.register(MrlScripts.ritualSpell(43694075L, 3627449L));     // Novox's Prayer → Skull Guardian
        r.register(MrlScripts.ritualSpell(31066283L, 99721536L));    // Revival of Dokurorider → Dokurorider
        r.register(SimpleScript.of(3627449L));
        r.register(SimpleScript.of(99721536L));
        r.register(SimpleScript.of(30451366L));                      // Mystical Sheep #1 : substitut (MaterialRules, d'après le texte)
        r.register(LobScripts.heal(47852924L, 800));                 // Soul of the Pure

        // --- EDS -------------------------------------------------------------------------------
        // Exchange — chaque joueur voit la main adverse et y prend 1 carte.
        r.register(SimpleScript.of(5556668L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> c != ctx.source())
                        && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .resolve(ctx -> {
                    var mine = ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList();
                    var theirs = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                    if (mine.isEmpty() || theirs.isEmpty()) return;
                    CardInstance take = ctx.selectRevealed(ctx.controller(), "ygocraft.select.add_to_hand", theirs, 1, 1).getFirst();
                    CardInstance give = ctx.selectRevealed(ctx.opponent(), "ygocraft.select.add_to_hand", mine, 1, 1).getFirst();
                    ctx.giveToHandOf(take, ctx.controller());
                    ctx.giveToHandOf(give, ctx.opponent());
                }).build()));
        // Graceful Dice / Skull Dice — dé à six faces, ±100 par point jusqu'à la fin du tour.
        r.register(dice(74137509L, false));
        r.register(dice(126218L, true));

        // --- FMR -------------------------------------------------------------------------------
        // Harpie's Pet Dragon — +300 ATK/DEF par « Harpie Lady » sur le Terrain.
        r.register(SimpleScript.of(52040216L, EffectDefinition.builder("harpies", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), SpecialScriptsD::harpieBonus, SpecialScriptsD::harpieBonus).build()));
        // Metalmorph — s'équipe : +300 ATK/DEF, et au calcul des dommages l'attaquant gagne la moitié de l'ATK de sa cible.
        // L'Invocation de Red-Eyes Black Metal Dragon / Metalzoa depuis le Deck est portée par ce Piège.
        // shortcut: effet d'allumage (Chaîne) au lieu d'une procédure d'Invocation depuis le Deck, que le moteur n'a pas.
        r.register(SimpleScript.of(METALMORPH,
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.equip(ctx.source(), ctx.target(0), 300, 300); }).build(),
                EffectDefinition.builder("strike", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()) && c == ctx.attacker(), ctx -> {
                            CardInstance t = ctx.attackTarget();
                            return t != null && ctx.state().damageTiming() == DamageStepTiming.CALCULATION ? ctx.effectiveAtk(t) / 2 : 0;
                        }, ctx -> 0).build(),
                EffectDefinition.builder("metal_form", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> metalForm(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance metal = metalForm(ctx);
                            if (metal == null) return;
                            ctx.tribute(ctx.equippedMonster(ctx.source()));
                            ctx.specialSummonProperly(metal, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));
        for (long form : METAL_FORMS.values()) r.register(SimpleScript.of(form, EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build()));
    }

    private static List<CardInstance> faceUp(EffectContext ctx, MonsterRace race) {
        return ctx.state().monstersOnField().stream().filter(m -> m.isFaceUp() && ctx.race(m) == race).toList();
    }

    private static int harpieBonus(EffectContext ctx) {
        return 300 * (int) ctx.state().monstersOnField().stream().filter(m -> m.isFaceUp() && Filters.hasName(m, "Harpie Lady")).count();
    }

    /** La forme métal (dans votre Deck) du monstre que ce Piège équipe, ou null. */
    private static CardInstance metalForm(EffectContext ctx) {
        CardInstance m = ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() ? ctx.equippedMonster(ctx.source()) : null;
        if (m == null || m.controller() != ctx.controller()) return null;
        Long form = METAL_FORMS.get(m.data.id());
        return form == null ? null : ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.id() == form).findFirst().orElse(null);
    }

    private static SimpleScript dice(long id, boolean onOpponent) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> !ctx.state().player(onOpponent ? ctx.opponent() : ctx.controller()).monsters().isEmpty())
                .resolve(ctx -> {
                    int delta = (onOpponent ? -100 : 100) * ctx.rollDie();
                    ctx.state().player(onOpponent ? ctx.opponent() : ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).toList()
                            .forEach(m -> ctx.modifyStatsUntil(m, delta, delta, Until.END_OF_TURN));
                }).build());
    }
}
