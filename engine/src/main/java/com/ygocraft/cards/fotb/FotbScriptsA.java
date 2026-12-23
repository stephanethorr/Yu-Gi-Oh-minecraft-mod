package com.ygocraft.cards.fotb;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.fotb.FotbScripts.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** FOTB, lot A : « Crystal Beast » et leurs Magies / Pièges. */
final class FotbScriptsA {
    private FotbScriptsA() {}

    static boolean crystal(CardInstance c) { return c.data.isMonster() && c.data.name().contains("Crystal Beast"); }

    /** « Crystal Beast » face recto dans la Zone Magie/Piège du joueur. */
    static List<CardInstance> stored(EffectContext ctx, int player) {
        return ctx.state().player(player).spellTraps().stream()
                .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && crystal(c)).toList();
    }

    static List<CardInstance> stored(EffectContext ctx) { return stored(ctx, ctx.controller()); }

    private static final CardFilter MY_STORED = (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && crystal(c) && c.controller() == ctx.controller();

    private static EffectDefinition asSpell() { return rule("crystal", RestrictionKind.PLACED_AS_SPELL_WHEN_DESTROYED, (ctx, c) -> false); }

    private static SimpleScript beast(long id, EffectDefinition... more) {
        EffectDefinition[] all = new EffectDefinition[more.length + 1];
        all[0] = asSpell();
        System.arraycopy(more, 0, all, 1, more.length);
        return SimpleScript.of(id, all);
    }

    private static boolean room(EffectContext ctx) { return me(ctx).freeSpellTrapZone() >= 0; }

    private static boolean monsterRoom(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static List<CardInstance> placeable(EffectContext ctx) {
        return java.util.stream.Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard()).flatMap(List::stream).filter(FotbScriptsA::crystal).toList();
    }

    static void register(CardScriptRegistry r) {
        // Crystal Beast Amethyst Cat : attaque directe (dommages divisés par deux quand elle contourne des monstres).
        add(r, beast(32933942L,
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                rule("half", RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT,
                        (ctx, c) -> c == ctx.source() && ctx.attackTarget() == null && !foe(ctx).monsters().isEmpty())));
        // Crystal Beast Emerald Tortoise : un de vos monstres qui a attaqué passe en Défense.
        CardFilter attacked = Filters.faceUpMonster().and(Filters.controlledByYou())
                .and((ctx, c) -> c.attacksThisTurn() > 0 && c.position() == BattlePosition.FACE_UP_ATTACK);
        add(r, beast(68215963L, EffectDefinition.builder("tortoise", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, attacked))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                }).build()));
        // Crystal Beast Topaz Tiger : +400 pendant la Damage Step quand elle attaque un monstre.
        add(r, beast(95600067L, EffectDefinition.builder("tiger", EffectType.CONTINUOUS)
                .scalingAura((ctx, c) -> c == ctx.source() && c == ctx.attacker() && ctx.attackTarget() != null && ctx.state().damageTiming() != null,
                        ctx -> 400, ctx -> 0).build()));
        // Crystal Beast Amber Mammoth : reprend l'attaque portée contre un autre « Crystal Beast ».
        add(r, beast(69937550L, EffectDefinition.builder("mammoth", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && MrdScripts.opponentJustAttacked(ctx))
                .condition(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    return up(ctx.source()) && t != null && t != ctx.source() && t.isFaceUp() && crystal(t) && t.controller() == ctx.controller()
                            && ctx.canRetargetAttack(ctx.source());
                })
                .resolve(ctx -> { if (up(ctx.source())) ctx.retargetAttack(ctx.source()); }).build()));
        // Crystal Beast Cobalt Eagle : une carte « Crystal Beast » face recto revient sur le Deck.
        add(r, beast(21698716L, EffectDefinition.builder("eagle", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.controller()
                        && c.data.name().contains("Crystal Beast")))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }).build()));
        // Crystal Beast Sapphire Pegasus : Invoquée, place 1 « Crystal Beast » (main, Deck, Cimetière) en Magie Continue.
        add(r, beast(7093411L, EffectDefinition.builder("pegasus", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                .condition(ctx -> room(ctx) && !placeable(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = placeable(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.crystal_place", found, 1, 1).getFirst();
                    boolean deck = c.zone() == ZoneType.DECK;
                    ctx.placeAsSpell(c);
                    if (deck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Rare Value : l'adversaire choisit un de vos « Crystal Beast » rangés, puis vous piochez 2.
        add(r, SimpleScript.of(60876124L, act().drawsCards().condition(ctx -> stored(ctx).size() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> found = stored(ctx);
                    if (found.size() < 2) return;
                    CardInstance c = ctx.select(ctx.opponent(), "ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                    ctx.sendToGraveyard(c);
                    ctx.draw(ctx.controller(), 2);
                }).build()));
        // Crystal Blessing : jusqu'à 2 « Crystal Beast » du Cimetière deviennent des Magies Continues.
        CardFilter mine = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && crystal(c);
        add(r, SimpleScript.of(35486099L, act().condition(FotbScriptsA::room)
                .target(Targeting.upTo(2, mine).withSetRule((ctx, chosen) -> chosen.size() <= 5 - me(ctx).spellTraps().size()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::placeAsSpell)).build()));
        // Crystal Abundance : 4 « Crystal Beast » rangés au Cimetière, tout le Terrain y part, puis des « Crystal Beast » reviennent.
        add(r, SimpleScript.of(72881007L, act().specialSummons().condition(ctx -> stored(ctx).size() >= 4)
                .cost(Cost.choose("ygocraft.select.send_cost", FotbScriptsA::stored, 4, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> {
                    List<CardInstance> all = ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).toList();
                    int theirs = (int) all.stream().filter(c -> c.controller() == ctx.opponent()).count();
                    // questions avant toute modification : le Cimetière et les « Crystal Beast » qui vont y partir
                    List<CardInstance> back = java.util.stream.Stream.concat(me(ctx).graveyard().stream(), all.stream().filter(c -> c.owner == ctx.controller()))
                            .filter(FotbScriptsA::crystal).toList();
                    int n = Math.min(Math.min(theirs, back.size()), 5);
                    if (n > 0 && back.size() > n) back = ctx.select("ygocraft.select.special_summon", back, n, n);
                    BattlePosition position = n > 0 ? ctx.choosePosition(back.getFirst()) : null;
                    all.forEach(ctx::sendToGraveyard);
                    if (position != null) for (CardInstance c : back) if (ctx.canBeSpecialSummoned(c)) ctx.specialSummon(c, ctx.controller(), position);
                }).build()));
        // Crystal Promise : 1 « Crystal Beast » rangé revient.
        add(r, SimpleScript.of(8275702L, act().specialSummons().condition(ctx -> monsterRoom(ctx))
                .target(Targeting.exactly(1, MY_STORED.and((ctx, c) -> ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterRoom(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));
        // Crystal Raigeki : envoyez un « Crystal Beast » rangé, détruisez 1 carte adverse.
        add(r, SimpleScript.of(96331676L, act().destroysTargets()
                .cost(Cost.choose("ygocraft.select.send_cost", FotbScriptsA::stored, 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())
                .destroysSpellTraps("activate", ctx -> true).threatensMonsters("activate", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER));
        // Last Resort : l'adversaire attaque, activez « Ancient City - Rainbow Ruins » depuis le Deck ; il pioche s'il avait un Terrain.
        add(r, SimpleScript.of(97970833L, act().drawsCards()
                .condition(ctx -> MrdScripts.opponentJustAttacked(ctx) && !ruins(ctx).isEmpty())
                .cost(Cost.of(com.ygocraft.engine.effect.EffectParts.Condition.ALWAYS,
                        ctx -> ctx.setCostValue(foe(ctx).fieldZone() != null && foe(ctx).fieldZone().isFaceUp() ? 1 : 0)))
                .resolve(ctx -> {
                    List<CardInstance> found = ruins(ctx);
                    if (found.isEmpty()) return;
                    boolean draw = ctx.costValue() == 1 && ctx.chooseOption(ctx.opponent(), "ygocraft.select.draw_one",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0;
                    ctx.activateFieldSpell(found.getFirst());
                    ctx.shuffleDeck(ctx.controller());
                    if (draw) ctx.draw(ctx.opponent(), 1);
                }).build()));

        ruinsScript(r);
    }

    private static List<CardInstance> ruins(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Ancient City - Rainbow Ruins")).toList();
    }

    /** Ancient City - Rainbow Ruins : un effet de plus par « Crystal Beast » rangé (1 à 5). */
    private static void ruinsScript(CardScriptRegistry r) {
        add(r, SimpleScript.of(34487429L, EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                rule("indestructible", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> c == ctx.source() && !stored(ctx).isEmpty()),
                EffectDefinition.builder("halve", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && stored(ctx).size() >= 2 && ctx.attacker() != null
                                && (ctx.attacker().controller() != ctx.controller() || ctx.attackTarget() != null))
                        .resolve(ctx -> ctx.halveBattleDamage(ctx.controller())).build(),
                EffectDefinition.builder("negate", QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && stored(ctx).size() >= 3 && ctx.respondingTo() != null
                                && ctx.respondingTo().effect().type() == CARD_ACTIVATION)
                        .cost(Cost.choose("ygocraft.select.send_cost",
                                ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && crystal(c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build(),
                EffectDefinition.builder("ruins_draw", IGNITION).oncePerTurn().drawsCards()
                        .condition(ctx -> up(ctx.source()) && stored(ctx).size() >= 4 && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build(),
                EffectDefinition.builder("ruins_call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && stored(ctx).size() >= 5 && monsterRoom(ctx))
                        .target(Targeting.exactly(1, MY_STORED.and((ctx, c) -> ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterRoom(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build())
                .destroysSpellTraps("negate", ctx -> true));
    }
}
