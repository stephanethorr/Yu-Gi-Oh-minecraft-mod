package com.ygocraft.cards.ioc;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.ioc.IocScripts.add;
import static com.ygocraft.cards.ioc.IocScripts.banishFromGraveyardCost;
import static com.ygocraft.cards.ioc.IocScripts.faceUpOnField;
import static com.ygocraft.cards.ioc.IocScripts.isEnd;
import static com.ygocraft.cards.ioc.IocScripts.tributeCost;

/**
 * IOC, lot D' (24h-5) : monstres à coût (Sacrifice / bannissement du Cimetière) ou à effet de Phase — Anti-Aircraft Flower,
 * Orca Mega-Fortress of Darkness, Lekunga, Freed the Brave Wanderer, Chaosrider Gustaph, Strike Ninja, Molten Zombie,
 * Stealth Bird, Manticore of Darkness, Coach Goblin, Chopman the Desperate Outlaw, D.D. Scout Plane.
 */
public final class IocScriptsD2 {
    private IocScriptsD2() {}

    /** Jeton Lekunga (Plante / EAU / Niveau 2 / 700 / 700). */
    public static final CardData LEKUNGA_TOKEN = CardData.monster(62543394L, "Lekunga Token", new MonsterData(MonsterFrame.NORMAL,
            java.util.Set.of(), Attribute.WATER, MonsterRace.PLANT, 2, 700, 700), "");

    static void register(CardScriptRegistry r) {
        // Anti-Aircraft Flower — By Tributing 1 Insect-Type monster on your side of the field, inflict 800 damage to your opponent.
        add(r, SimpleScript.of(65064143L, EffectDefinition.builder("flower", EffectType.IGNITION)
                .cost(tributeCost((ctx, c) -> c.isFaceUp() && ctx.race(c) == MonsterRace.INSECT))
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)).build()));

        // Orca Mega-Fortress of Darkness — By Tributing 1 "Torpedo Fish": destroy 1 monster on the field. By Tributing 1
        // "Cannonball Spear Shellfish": destroy 1 Spell or Trap Card on the field.
        add(r, new SimpleScript(63120904L, List.of(
                EffectDefinition.builder("orca_monster", EffectType.IGNITION).threatensMonsters()
                        .cost(tributeCost((ctx, c) -> c.isFaceUp() && c.data.name().equals("Torpedo Fish")))
                        .condition(ctx -> !ctx.state().monstersOnField().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().monstersOnField();
                            if (!all.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", all, 1, 1).getFirst());
                        }).build(),
                EffectDefinition.builder("orca_spelltrap", EffectType.IGNITION)
                        .cost(tributeCost((ctx, c) -> c.isFaceUp() && c.data.name().equals("Cannonball Spear Shellfish")))
                        .destroysSpellTraps(ctx -> !spellTraps(ctx).isEmpty())
                        .condition(ctx -> !spellTraps(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> all = spellTraps(ctx);
                            if (!all.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy_spell_trap", all, 1, 1).getFirst());
                        }).build())));

        // Lekunga — You can banish 2 WATER monsters from your Graveyard; Special Summon 1 "Lekunga Token" in Attack Position.
        add(r, SimpleScript.of(62543393L, EffectDefinition.builder("lekunga", EffectType.IGNITION).specialSummons()
                .cost(banishFromGraveyardCost(2, Filters.attribute(Attribute.WATER).and(Filters.controlledByYou())))
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> ctx.specialSummonToken(LEKUNGA_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK)).build()));

        // Freed the Brave Wanderer — Once per turn: You can banish 2 LIGHT monsters from your Graveyard to target 1 face-up
        // monster on the field with higher ATK than this face-up card; destroy that target.
        add(r, SimpleScript.of(16556849L, EffectDefinition.builder("freed", EffectType.IGNITION).oncePerTurn().threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                .cost(banishFromGraveyardCost(2, Filters.attribute(Attribute.LIGHT).and(Filters.controlledByYou())))
                .condition(ctx -> faceUpOnField(ctx.source()))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.notSelf())
                        .and((ctx, c) -> ctx.effectiveAtk(c) > ctx.effectiveAtk(ctx.source())))).destroysTargets()
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Chaosrider Gustaph — Once per turn, you can banish up to 2 Spell Cards from your Graveyard. This card gains 300 ATK
        // for each card banished, until the end of your opponent's next turn.
        add(r, SimpleScript.of(47829960L, EffectDefinition.builder("gustaph", EffectType.IGNITION).oncePerTurn()
                .cost(EffectParts.Cost.chooseUpTo("ygocraft.select.banish_graveyard", ctx -> ctx.state().player(ctx.controller()).graveyard()
                        .stream().filter(c -> c.data.isSpell()).toList(), 2, (ctx, chosen) -> {
                    ctx.setCostValue(chosen.size());
                    chosen.forEach(ctx::banish);
                }))
                .condition(ctx -> faceUpOnField(ctx.source()))
                .resolve(ctx -> {
                    if (faceUpOnField(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 300 * ctx.costValue(), 0, EffectContext.Until.END_OF_NEXT_TURN);
                }).build()));

        // Strike Ninja — (Quick Effect): You can banish 2 DARK monsters from your GY; banish this face-up card until the
        // End Phase. You can only use this effect of "Strike Ninja" once per turn.
        add(r, SimpleScript.of(41006930L, EffectDefinition.builder("ninja", EffectType.QUICK).oncePerTurn()
                .cost(banishFromGraveyardCost(2, Filters.attribute(Attribute.DARK).and(Filters.controlledByYou())))
                .condition(ctx -> faceUpOnField(ctx.source()))
                .resolve(ctx -> {
                    CardInstance ninja = ctx.source();
                    if (!faceUpOnField(ninja)) return;
                    BattlePosition pos = ninja.position();
                    int player = ninja.controller();
                    ctx.banish(ninja);
                    ctx.atEndPhase(end -> { if (ninja.zone() == ZoneType.BANISHED) end.returnToField(ninja, player, pos); });
                }).build()));

        // Molten Zombie — When this card is Special Summoned from the Graveyard: Draw 1 card.
        add(r, SimpleScript.of(4732017L, EffectDefinition.builder("zombie", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL
                        && ctx.arrivedFrom(ctx.source()) == ZoneType.GRAVEYARD)
                .drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // Stealth Bird — Once per turn: You can change this card to face-down Defense Position. When this card is Flip
        // Summoned: Inflict 1000 damage to your opponent.
        add(r, new SimpleScript(3510565L, List.of(
                EffectDefinition.builder("hide", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> faceUpOnField(ctx.source()) && ctx.faceDownAllowed())
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }).build(),
                EffectDefinition.builder("flip", EffectType.TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build())));

        // Manticore of Darkness — During the End Phase of the turn this card was sent to the Graveyard: You can send to the
        // Graveyard 1 Beast, Beast-Warrior, or Winged Beast-Type monster from your hand or your side of the field; Special
        // Summon this card from your Graveyard.
        add(r, SimpleScript.of(77121851L, EffectDefinition.builder("manticore", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> isEnd(ctx, e, ctx.state().turnPlayer()) && ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.monstersSentToGraveyardThisTurn(ctx.source().owner).contains(ctx.source()))
                .condition(ctx -> !manticoreFodder(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    List<CardInstance> fodder = manticoreFodder(ctx);
                    if (fodder.isEmpty() || ctx.source().zone() != ZoneType.GRAVEYARD) return;
                    var pos = ctx.choosePosition(ctx.source());
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_cost", fodder, 1, 1).getFirst());
                    ctx.specialSummon(ctx.source(), ctx.controller(), pos);
                }).build()));

        // Coach Goblin — While this card is face-up on your side of the field, you can return 1 Normal Monster Card in your
        // hand to the bottom of your Deck during your End Phase to draw 1 card. You can only use this effect once per turn.
        add(r, SimpleScript.of(42541548L, EffectDefinition.builder("coach", EffectType.TRIGGER).drawsCards().optional()
                .when((ctx, e) -> faceUpOnField(ctx.source()) && isEnd(ctx, e, ctx.controller()))
                .condition(ctx -> !normalsInHand(ctx).isEmpty() && ctx.state().player(ctx.controller()).deck().size() >= 1)
                .resolve(ctx -> {
                    List<CardInstance> normals = normalsInHand(ctx);
                    if (normals.isEmpty() || !faceUpOnField(ctx.source())) return;
                    ctx.sendToDeckBottom(ctx.select("ygocraft.select.return_deck_bottom", normals, 1, 1).getFirst());
                    ctx.draw(ctx.controller(), 1);
                }).build()));

        // Chopman the Desperate Outlaw — When this card is Flip Summoned, you can equip 1 Equip Spell Card in your Graveyard to this card.
        add(r, SimpleScript.of(40884383L, EffectDefinition.builder("chopman", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP)
                .condition(ctx -> !equipsInGraveyard(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> equips = equipsInGraveyard(ctx);
                    if (equips.isEmpty() || !faceUpOnField(ctx.source())) return;
                    ctx.equipWithoutActivating(ctx.select("ygocraft.select.equip_from_graveyard", equips, 1, 1).getFirst(), ctx.source());
                }).build()));

        // D.D. Scout Plane — Once per turn, during the End Phase, if this card is currently banished, and was banished this
        // turn: Special Summon it in face-up Attack Position.
        add(r, SimpleScript.of(3773196L, EffectDefinition.builder("scout", EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.BANISHED)
                .resolve(ctx -> ctx.atEndPhase(end -> {
                    CardInstance plane = ctx.source();
                    if (plane.zone() == ZoneType.BANISHED && end.canBeSpecialSummoned(plane))
                        end.specialSummon(plane, plane.owner, BattlePosition.FACE_UP_ATTACK);
                })).build()));
    }

    /** Suite du lot D' : les monstres qui demandaient une primitive de plus (restrictions, compteurs, écoute de chaîne). */
    static void registerMore(CardScriptRegistry r) {
        // Gora Turtle of Illusion — Negate the effect of Spell and Trap Cards controlled by your opponent that target this face-up card.
        add(r, new SimpleScript(42868711L, List.of(
                EffectDefinition.builder("gora_spell", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_TARGETING_SPELLS, Filters.self()).build(),
                EffectDefinition.builder("gora_trap", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_TARGETING_TRAPS, Filters.self()).build())));

        // Insect Princess — All Insect monsters your opponent controls are changed to Attack Position. If this card destroys an
        // Insect monster by battle: This card gains 500 ATK.
        add(r, new SimpleScript(37957847L, List.of(
                EffectDefinition.builder("princess", EffectType.CONTINUOUS).restriction(RestrictionKind.FORCED_ATTACK,
                        (ctx, c) -> c.controller() == ctx.opponent() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.race(c) == MonsterRace.INSECT).build(),
                EffectDefinition.builder("feast", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.byBattle() && victim(ctx, d.uid()) != null
                                && victim(ctx, d.uid()).data.isMonster() && victim(ctx, d.uid()).data.monster().race() == MonsterRace.INSECT)
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.modifyStats(ctx.source(), 500, 0); }).build())));

        // Balloon Lizard — Put 1 counter on this card during each of your Standby Phases. When this card is destroyed, inflict
        // damage to the controller of the card that destroyed it equal to the number of counters X 400 points.
        // shortcut: le destructeur est déduit (combat ou effet adverse = l'adversaire, sinon soi), à affiner si le moteur expose la source.
        add(r, new SimpleScript(39892082L, List.of(
                EffectDefinition.builder("inflate", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.PhaseChanged p
                                && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.setCardCounter(ctx.source(), "balloon", ctx.cardCounter(ctx.source(), "balloon") + 1); }).build(),
                EffectDefinition.builder("pop", EffectType.TRIGGER).inflictsDamage(EffectParts.DamageThreat.BOTH)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            int n = ctx.previousCardCounter(ctx.source(), "balloon");
                            if (n <= 0) return;
                            boolean byOpponent = ctx.destroyedOnFieldByOpponentThisTurn(ctx.source()) || ctx.recentEvents().stream()
                                    .anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle());
                            ctx.inflictDamage(byOpponent ? 1 - ctx.source().owner : ctx.source().owner, 400 * n);
                        }).build())));

        // Spirit of the Pot of Greed — While this card is in face-up Attack Position on the field, if a player activates "Pot of
        // Greed", they can draw 1 more card. (shortcut : la pioche en plus est automatique, sans choix.)
        add(r, new SimpleScript(4896788L, List.of(EffectDefinition.builder("spirit", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
            if (!faceUpOnField(ctx.source()) || ctx.source().position() != BattlePosition.FACE_UP_ATTACK) return;
            if (e instanceof DuelEvent.ChainLinkAdded a) {
                CardInstance c = ctx.state().card(a.uid());
                ctx.setCardCounter(ctx.source(), "pot_" + a.number(), c != null && c.data.name().equals("Pot of Greed") ? 1 + a.player() : 0);
            } else if (e instanceof DuelEvent.ChainLinkResolved res) {
                int by = ctx.cardCounter(ctx.source(), "pot_" + res.number());
                if (by == 0) return;
                ctx.setCardCounter(ctx.source(), "pot_" + res.number(), 0);
                if (!res.fizzled() && !ctx.state().player(by - 1).deck().isEmpty()) ctx.draw(by - 1, 1);
            }
        }).build())));

        // Dark Magician of Chaos — During the End Phase, if this card was Normal or Special Summoned this turn: You can target 1
        // Spell in your GY; add it to your hand. You can only use this effect once per turn. If this card destroys an opponent's
        // monster by battle, after damage calculation: Banish that opponent's monster. If this face-up card would leave the
        // field, banish it instead. (shortcut : « leave the field » = envoyée au Cimetière.)
        add(r, new SimpleScript(40737112L, List.of(
                EffectDefinition.builder("recover", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && isEnd(ctx, e, ctx.state().turnPlayer()) && ctx.summonedThisTurn(ctx.source()))
                        .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> c.data.isSpell())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build(),
                EffectDefinition.builder("exile", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.byBattle() && victim(ctx, d.uid()) != null)
                        .resolve(ctx -> ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && victim(ctx, d.uid()) != null)
                                .map(e -> victim(ctx, ((DuelEvent.CardDestroyed) e).uid())).forEach(v -> { if (v.zone() == ZoneType.GRAVEYARD) ctx.banish(v); })).build(),
                EffectDefinition.builder("leave", EffectType.CONTINUOUS).restriction(RestrictionKind.BANISH_INSTEAD, Filters.self()).build())));
    }

    /** Monstre adverse détruit au combat par cette carte (uid donné), sinon null. */
    private static CardInstance victim(EffectContext ctx, int uid) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.uid == uid && c.owner == ctx.opponent()).findFirst().orElse(null);
    }

    private static List<CardInstance> spellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE).toList();
    }

    private static List<CardInstance> manticoreFodder(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.monsters().stream())
                .filter(c -> c.data.isMonster() && (c.zone() == ZoneType.HAND || c.isFaceUp())
                        && (ctx.race(c) == MonsterRace.BEAST || ctx.race(c) == MonsterRace.BEAST_WARRIOR || ctx.race(c) == MonsterRace.WINGED_BEAST)).toList();
    }

    private static List<CardInstance> normalsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.NORMAL).toList();
    }

    private static List<CardInstance> equipsInGraveyard(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isSpell() && c.data.spellType() == SpellType.EQUIP && ctx.canEquipTo(c, ctx.source())).toList();
    }
}
