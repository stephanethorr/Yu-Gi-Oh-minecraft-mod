package com.ygocraft.cards.special;

import com.ygocraft.cards.dcr.DcrScriptsF;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Octobre et novembre 2005 : Dark Revelation 2 (rien de neuf), Structure Deck Warrior's Triumph, TP7, avant-première EEN. */
final class SpecialScriptsP {
    private SpecialScriptsP() {}

    static void register(CardScriptRegistry r) {
        // Gilford the Legend — pas d'Invocation Spéciale ; Invoqué Normalement : équipez autant de Magies d'Équipement de
        // votre Cimetière que possible à vos Guerriers.
        r.register(new SimpleScript(69933858L, List.of(
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                EffectDefinition.builder("arsenal", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(ctx -> freeZones(ctx) > 0 && !graveEquips(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> equips = graveEquips(ctx);
                            int n = Math.min(freeZones(ctx), equips.size());
                            if (n <= 0) return;
                            if (n < equips.size()) equips = ctx.select("ygocraft.select.target", equips, n, n);
                            List<CardInstance> holders = new ArrayList<>();
                            for (CardInstance equip : equips) {          // tous les choix avant le premier équipement
                                List<CardInstance> options = warriors(ctx, equip);
                                holders.add(options.size() == 1 ? options.getFirst()
                                        : ctx.select("ygocraft.select.target", options, 1, 1).getFirst());
                            }
                            for (int i = 0; i < holders.size(); i++) ctx.equipWithoutActivating(equips.get(i), holders.get(i));
                        }).build())));

        // Warrior Lady of the Wasteland — détruite au combat : Invoquez de votre Deck 1 Guerrier TERRE de 1500 ATK ou moins.
        r.register(MrlScripts.recruiter(5438492L, (ctx, c) -> ctx.hasAttribute(c, Attribute.EARTH) && ctx.race(c) == MonsterRace.WARRIOR));

        // Divine Sword - Phoenix Blade — Guerrier seulement, +300 ATK ; depuis le Cimetière : bannissez 2 Guerriers de
        // votre Cimetière, reprenez-la en main.
        r.register(new SimpleScript(31423101L, List.of(
                MrdScripts.equipActivation((ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR, 300, 0),
                LobScripts.equipOnlyTo((ctx, c) -> ctx.race(c) == MonsterRace.WARRIOR),
                EffectDefinition.builder("grave_recover", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(EffectParts.Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> ctx.banishableGraveyardMonsters((c2, c) -> c2.race(c) == MonsterRace.WARRIOR), 2,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build())));

        // D.D. Warrior — après le calcul des dommages d'un combat : bannissez l'autre monstre et cette carte.
        r.register(DcrScriptsF.banishAfterBattle(37043180L, false));

        // Warrior Elimination — détruisez tous les monstres Guerrier du Terrain.
        r.register(SimpleScript.of(90873992L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !faceUpWarriors(ctx).isEmpty())
                .resolve(ctx -> faceUpWarriors(ctx).forEach(ctx::destroy)).build()));

        // Fortress Whale's Oath
        r.register(MrlScripts.ritualSpell(77454922L, 62337487L));
        r.register(new SimpleScript(62337487L, List.of()));

        // Exchange of the Spirit — 15 cartes ou plus dans les deux Cimetières, 1000 LP : chacun échange Cimetière et Deck.
        // Une seule activation par Duel.
        r.register(SimpleScript.of(17484499L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !ctx.usedOncePerDuel("exchange_spirit")
                        && ctx.state().player(ctx.controller()).graveyard().size() >= 15
                        && ctx.state().player(ctx.opponent()).graveyard().size() >= 15)
                .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 1000, ctx -> {
                    ctx.payLifePoints(1000);
                    ctx.markUsedOncePerDuel("exchange_spirit");
                }))
                .resolve(ctx -> {
                    ctx.swapDeckAndGraveyard(ctx.state().turnPlayer());
                    ctx.swapDeckAndGraveyard(1 - ctx.state().turnPlayer());
                }).build()));
    }

    private static int freeZones(EffectContext ctx) {
        return (int) java.util.stream.IntStream.range(0, 5).filter(i -> ctx.state().player(ctx.controller()).spellTraps().stream()
                .noneMatch(c -> c.sequence() == i && c.zone() == ZoneType.SPELL_TRAP_ZONE)).count();
    }

    private static List<CardInstance> graveEquips(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isSpell() && c.data.spellType() == SpellType.EQUIP && !warriors(ctx, c).isEmpty()).toList();
    }

    private static List<CardInstance> warriors(EffectContext ctx, CardInstance equip) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.WARRIOR && ctx.canEquipTo(equip, m)).toList();
    }

    private static List<CardInstance> faceUpWarriors(EffectContext ctx) {
        return java.util.stream.IntStream.of(0, 1).boxed().flatMap(p -> ctx.state().player(p).monsters().stream())
                .filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.WARRIOR).toList();
    }
}
