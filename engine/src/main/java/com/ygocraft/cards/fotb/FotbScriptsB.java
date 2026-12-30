package com.ygocraft.cards.fotb;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.fotb.FotbScripts.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** FOTB, lot B : « Volcanic » et « Blaze Accelerator ». */
final class FotbScriptsB {
    private FotbScriptsB() {}

    private static final String ACCELERATOR = "Blaze Accelerator", TRI = "Tri-Blaze Accelerator", SHELL = "Volcanic Shell",
            SCATTERSHOT = "Volcanic Scattershot";
    /** Marque d'un monstre envoyé au Cimetière par l'effet d'un « Blaze Accelerator » (Volcanic Scattershot). */
    private static final String BLAZED = "blazed";

    private static boolean volcanic(CardInstance c) { return c.data.isMonster() && c.data.name().contains("Volcanic"); }

    private static boolean accelerator(CardInstance c) { return c.data.name().contains(ACCELERATOR); }

    private static List<CardInstance> handPyros(EffectContext ctx, int maxAtk) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PYRO && c.data.monster().atk() <= maxAtk).toList();
    }

    /** « Accélérateur » : envoie le Pyro depuis la main (et le marque pour Scattershot). */
    private static void fire(EffectContext ctx, int maxAtk, int damage) {
        CardInstance t = ctx.target(0);
        List<CardInstance> ammo = handPyros(ctx, maxAtk);
        if (ammo.isEmpty() || !ctx.isStillValidTarget(t)) return;
        CardInstance shot = ctx.select("ygocraft.select.send_to_graveyard", ammo, 1, 1).getFirst();
        ctx.sendToGraveyard(shot);
        ctx.setCardCounter(shot, BLAZED, 1);
        ctx.destroy(t);
        if (damage > 0) ctx.inflictDamage(ctx.opponent(), damage);
    }

    private static void noAttackThisTurn(EffectContext ctx) {
        int me = ctx.controller();
        ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == me && c.zone() == ZoneType.MONSTER_ZONE);
    }

    private static void noSelfAttack(EffectContext ctx) { ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber()); }

    private static List<CardInstance> accelerators(EffectContext ctx, String name) {
        return me(ctx).spellTraps().stream().filter(c -> c.isFaceUp() && Filters.hasName(c, name)).toList();
    }

    private static final CardData TOKEN = CardData.monster(68815402L, "Wild Fire Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.FIRE, MonsterRace.PYRO, 3, 1000, 1000), "");

    static void register(CardScriptRegistry r) {
        // Volcanic Rocket : Invoquée, 1 « Blaze Accelerator » du Deck ou du Cimetière.
        add(r, SimpleScript.of(76459806L, EffectDefinition.builder("rocket", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                .condition(ctx -> deckOrGrave(ctx, FotbScriptsB::accelerator).stream().anyMatch(ctx::addable))
                .resolve(ctx -> search(ctx, deckOrGrave(ctx, FotbScriptsB::accelerator).stream().filter(ctx::addable).toList())).build()));
        // Volcanic Doomfire : Invoquée en envoyant « Tri-Blaze Accelerator » ; l'adversaire doit l'attaquer ; rase ses monstres.
        add(r, SimpleScript.of(32543380L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon()
                        .sendingEachProcedure((ctx, c) -> c.zone().isOnField() && c.isFaceUp() && Filters.hasName(c, TRI)).build(),
                rule("decoy", RestrictionKind.MUST_BE_ATTACKED, Filters.self()),
                rule("forced", RestrictionKind.MUST_ATTACK, (ctx, c) -> up(ctx.source()) && c.controller() == ctx.opponent()
                        && c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_ATTACK),
                EffectDefinition.builder("doom", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.zone() == ZoneType.GRAVEYARD))
                        .resolve(ctx -> {
                            int n = 0;
                            for (CardInstance m : List.copyOf(foe(ctx).monsters())) if (ctx.destroy(m)) n++;
                            if (n > 0) ctx.inflictDamage(ctx.opponent(), 500 * n);
                        }).build()));
        // Volcanic Shell : depuis le Cimetière, 500 LP pour un autre Volcanic Shell.
        add(r, SimpleScript.of(33365932L, EffectDefinition.builder("grave_shell", IGNITION).oncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !deckNamed(ctx, SHELL).isEmpty())
                .cost(Cost.payLp(500)).resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD) search(ctx, deckNamed(ctx, SHELL));
                }).build()));
        // Volcanic Scattershot : 500 en allant au Cimetière ; par un Accélérateur, 2 autres Scattershot rasent le Terrain adverse.
        add(r, SimpleScript.of(69750546L,
                EffectDefinition.builder("scatter", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> sentToGrave(ctx, e)).resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build(),
                EffectDefinition.builder("blazed", TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> sentToGrave(ctx, e) && ctx.cardCounter(ctx.source(), BLAZED) == 1)
                        .condition(ctx -> scattershots(ctx).size() >= 2 && !foe(ctx).monsters().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = scattershots(ctx);
                            if (options.size() < 2) return;
                            boolean deck = false;
                            for (CardInstance c : ctx.select("ygocraft.select.send_to_graveyard", options, 2, 2)) {
                                deck |= c.zone() == ZoneType.DECK;
                                ctx.sendToGraveyard(c);
                            }
                            if (deck) ctx.shuffleDeck(ctx.controller());
                            ctx.destroyAll(List.copyOf(foe(ctx).monsters()));
                        }).build()));
        // Volcanic Blaster : détruite au combat, 1 « Volcanic » du Deck sur le dessus.
        add(r, SimpleScript.of(81020140L, EffectDefinition.builder("blaster", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> me(ctx).deck().stream().anyMatch(FotbScriptsB::volcanic))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(FotbScriptsB::volcanic).toList();
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.top_of_deck", found, 1, 1).getFirst();
                    ctx.shuffleDeck(ctx.controller());
                    ctx.sendToDeckTop(c);
                }).build()));
        // Volcanic Slicer / Hammerer : dommages, puis pas d'attaque ce tour.
        add(r, SimpleScript.of(17415895L, EffectDefinition.builder("slicer", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> up(ctx.source())).cost(Cost.of(com.ygocraft.engine.effect.EffectParts.Condition.ALWAYS, FotbScriptsB::noSelfAttack))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));
        add(r, SimpleScript.of(54514594L, EffectDefinition.builder("hammerer", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> up(ctx.source()) && me(ctx).graveyard().stream().anyMatch(FotbScriptsB::volcanic))
                .cost(Cost.of(com.ygocraft.engine.effect.EffectParts.Condition.ALWAYS, FotbScriptsB::noSelfAttack))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 200 * (int) me(ctx).graveyard().stream().filter(FotbScriptsB::volcanic).count())).build()));
        // Soul of Fire : l'adversaire pioche, vous bannissez un Pyro du Deck pour la moitié de son ATK.
        add(r, SimpleScript.of(95026693L, act().drawsCards().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> !deckPyros(ctx).isEmpty())
                .cost(Cost.of(com.ygocraft.engine.effect.EffectParts.Condition.ALWAYS, FotbScriptsB::noAttackThisTurn))
                .resolve(ctx -> {
                    List<CardInstance> found = deckPyros(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.banish_from_deck", found, 1, 1).getFirst();
                    int atk = c.data.monster().atk();
                    ctx.draw(ctx.opponent(), 1);
                    ctx.banish(c);
                    ctx.shuffleDeck(ctx.controller());
                    ctx.inflictDamage(ctx.opponent(), Math.max(0, atk) / 2);
                }).build()));
        // Blaze Accelerator : un Pyro de 500 ATK ou moins de la main détruit un monstre adverse.
        add(r, SimpleScript.of(69537999L, act().build(), EffectDefinition.builder("blaze", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source()) && !handPyros(ctx, 500).isEmpty())
                .cost(Cost.of(com.ygocraft.engine.effect.EffectParts.Condition.ALWAYS, FotbScriptsB::noAttackThisTurn))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> fire(ctx, 500, 0)).build()));
        // Tri-Blaze Accelerator : activée en envoyant un « Blaze Accelerator » ; tout Pyro détruit et inflige 500.
        add(r, SimpleScript.of(21420702L,
                act().cost(Cost.choose("ygocraft.select.send_cost", ctx -> accelerators(ctx, ACCELERATOR), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))).build(),
                EffectDefinition.builder("tri_blaze", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER).inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()) && !handPyros(ctx, Integer.MAX_VALUE).isEmpty())
                        .cost(Cost.of(com.ygocraft.engine.effect.EffectParts.Condition.ALWAYS, FotbScriptsB::noAttackThisTurn))
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> fire(ctx, Integer.MAX_VALUE, 500)).build()));
        // Wild Fire : 500 LP, un Accélérateur et tous les monstres détruits, un Jeton Pyro.
        add(r, SimpleScript.of(68815401L, act().specialSummons().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> me(ctx).spellTraps().stream().anyMatch(c -> c.isFaceUp() && accelerator(c)))
                .cost(Cost.payLp(500))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).spellTraps().stream().filter(c -> c.isFaceUp() && accelerator(c)).toList();
                    if (found.isEmpty()) return;
                    CardInstance a = found.size() == 1 ? found.getFirst() : ctx.select("ygocraft.select.destroy", found, 1, 1).getFirst();
                    noAttackThisTurn(ctx);
                    if (!ctx.destroy(a)) return;
                    ctx.destroyAll(List.copyOf(ctx.state().monstersOnField()));
                    ctx.specialSummonToken(TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }).build())
                .destroysSpellTraps("activate", ctx -> true));
        // Firewall : attaque directe annulée en bannissant un Pyro ; 500 LP à chaque Standby ou destruction.
        add(r, SimpleScript.of(94804055L, act().build(),
                EffectDefinition.builder("firewall", QUICK)
                        .condition(ctx -> up(ctx.source()) && ctx.attacker() != null && ctx.attackTarget() == null
                                && ctx.attacker().controller() == ctx.opponent() && MrdScripts.opponentJustAttacked(ctx))
                        .cost(Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> ctx.banishableGraveyardMonsters((c2, c) -> c2.race(c) == MonsterRace.PYRO), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.negateAttack(); }).build(),
                EffectDefinition.builder("upkeep", TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            if (me(ctx).lifePoints() >= 500 && ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                                    List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0) ctx.payLifePoints(500);
                            else ctx.destroy(ctx.source());
                        }).build()));
        // Volcanic Recharge : jusqu'à 3 « Volcanic » du Cimetière retournent dans le Deck.
        add(r, SimpleScript.of(33725271L, act().condition(ctx -> me(ctx).graveyard().stream().anyMatch(FotbScriptsB::volcanic))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).graveyard().stream().filter(FotbScriptsB::volcanic).toList();
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.return_to_deck", found, 1, Math.min(3, found.size()))
                            .forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                }).build()));
    }

    private static boolean sentToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static List<CardInstance> scattershots(EffectContext ctx) {
        List<CardInstance> deck = ctx.isRuleActive(com.ygocraft.engine.effect.EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD) ? List.of() : me(ctx).deck();
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), deck.stream())
                .filter(c -> Filters.hasName(c, SCATTERSHOT)).toList();
    }

    private static List<CardInstance> deckPyros(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.PYRO).toList();
    }
}
