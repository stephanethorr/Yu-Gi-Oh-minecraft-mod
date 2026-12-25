package com.ygocraft.cards.abpf;

import com.ygocraft.cards.rgbt.RgbtScriptsD;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Absolute Powerforce, lot B : Koa'ki Meiru, Gardiens de Tombeau, Reptilianne. */
final class AbpfScriptsB {
    private static final String CORE = "Iron Core of Koa'ki Meiru";
    private static final String KOAKI = "Koa'ki Meiru", GK = "Gravekeeper's", REPTILIANNE = "Reptilianne";

    private AbpfScriptsB() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, EffectParts.CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean gravekeeper(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, GK); }

    private static boolean koakiMonster(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, KOAKI); }

    private static List<CardInstance> mine(EffectContext ctx, ZoneType zone, java.util.function.Predicate<CardInstance> f) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == zone && c.controller() == ctx.controller() && f.test(c)).toList();
    }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(f).toList();
    }

    /** « Add 1 … from your Deck to your hand » : montrée, puis Deck mélangé. */
    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static final EffectParts.CardFilter OPPONENTS_CARD = (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent();

    private static boolean opponentHasSpellTrap(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                && c.controller() == ctx.opponent());
    }

    private static void destroyTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t)) ctx.destroy(t);
    }

    static void register(CardScriptRegistry r) {
        reptiliannes(r);
        koaki(r);
        gravekeepers(r);
        others(r);
    }

    // ------------------------------------------------------------------ Reptilia

    private static void reptiliannes(CardScriptRegistry r) {
        // Reptilianne Servant — Seul monstre face recto, sinon détruite ; détruite quand une Magie / un Piège la cible ;
        // aucun joueur ne peut Invoquer Normalement.
        add(r, 16008155L,
                rule("alone", RestrictionKind.DESTROYED_UNLESS, (ctx, self) -> ctx.state().monstersOnField().stream()
                        .noneMatch(m -> m != ctx.source() && m.isFaceUp())),
                on("fragile", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.ChainLinkAdded added)) return;
                    var link = ctx.respondingTo();
                    if (link != null && link.number() == added.number() && (link.source().data.isSpell() || link.source().data.isTrap())
                            && link.targetUids().contains(ctx.source().uid)) ctx.destroy(ctx.source());
                }),
                rule("no_summon", RestrictionKind.NO_NORMAL_SUMMON, (ctx, c) -> true));

        // Reptilianne Gardna — détruite et envoyée au Cimetière (vous la contrôliez) : ajoute 1 monstre « Reptilianne » du Deck.
        add(r, 43002864L, on("search", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                .resolve(ctx -> search(ctx, deck(ctx, c -> c.data.isMonster() && Filters.isArchetype(c, REPTILIANNE)))));

        // Reptilianne Naga — pas détruite au combat ; l'ATK d'un monstre qui l'a combattue devient 0 à la fin de la Battle Phase ;
        // pendant votre End Phase, passe de Défense face recto en Attaque face recto.
        add(r, 79491903L,
                rule("tough", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.step() != BattleStep.DAMAGE) return;
                    CardInstance a = ctx.attacker(), b = ctx.attackTarget(), self = ctx.source();
                    CardInstance other = a != null && a.uid == self.uid ? b : b != null && b.uid == self.uid ? a : null;
                    if (other == null) return;
                    int uid = other.uid, incarnation = other.incarnation();
                    ctx.atEndOfBattlePhase(end -> {
                        CardInstance o = end.state().card(uid);
                        if (o != null && o.incarnation() == incarnation && monsterUp(o)
                                && end.involvedInDamageCalculationThisTurn().contains(o)) end.setFinalAtk(o, 0);
                    });
                }),
                on("stand", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && monsterUp(ctx.source()) && ctx.source().position().isDefense())
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source()) && ctx.source().position().isDefense())
                                ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_ATTACK);
                        }));

        // Reptilianne Vaskii — Invocation Spéciale seulement en Sacrifiant 2 monstres face recto à 0 ATK de n'importe quel Terrain ;
        // une fois par tour, détruit 1 monstre adverse face recto ; 1 seule face recto sur le Terrain.
        add(r, 16886617L,
                on("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 2
                        && mats.stream().allMatch(c -> monsterUp(c) && ctx.effectiveAtk(c) == 0 && ctx.canBeTributed(c))),
                rule("either", RestrictionKind.PROCEDURE_TRIBUTES_EITHER_FIELD, (ctx, c) -> false),
                rule("sealed", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("unique", RestrictionKind.UNIQUE_ON_FIELD, (ctx, c) -> false),
                on("destroy", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            if (ctx.target(0).isFaceUp()) destroyTarget(ctx);
                        }));

        // Reptilianne Rage — le monstre équipé devient Reptile et gagne 800 ATK ; détruite : 1 monstre adverse perd 800 ATK.
        add(r, 91580102L,
                on("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster())).resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 800, 0);
                }),
                rule("reptile", RestrictionKind.TREATED_AS_REPTILE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("venom", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, -800, 0);
                        }));

        // Viper's Rebirth — seulement des Reptiles dans votre Cimetière : Invoque 1 monstre non Syntoniseur, détruit en End Phase.
        add(r, 64973456L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).graveyard().stream()
                        .filter(c -> c.data.isMonster()).allMatch(c -> ctx.race(c) == MonsterRace.REPTILE))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && !c.data.monster().isTuner() && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || ctx.state().player(ctx.controller()).freeMonsterZone() < 0
                            || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    int uid = t.uid, incarnation = ctx.state().card(uid).incarnation();
                    ctx.atEndPhase(end -> {
                        CardInstance c = end.state().card(uid);
                        if (c != null && c.incarnation() == incarnation && c.zone() == ZoneType.MONSTER_ZONE) end.destroy(c);
                    });
                }));

        // Serpent Suppression — les monstres adverses en Attaque à 0 ATK ne sont pas détruits au combat par vos… « Reptilianne ».
        add(r, 19451302L,
                on("activate", CARD_ACTIVATION),
                rule("coil", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    CardInstance a = ctx.attacker(), b = ctx.attackTarget();
                    if (a == null || b == null || c.controller() == ctx.controller() || c.position() != BattlePosition.FACE_UP_ATTACK) return false;
                    CardInstance other = a.uid == c.uid ? b : b.uid == c.uid ? a : null;
                    return other != null && Filters.isArchetype(other, REPTILIANNE) && ctx.effectiveAtk(c) == 0;
                }));
    }

    // ------------------------------------------------------------------ Koa'ki Meiru

    private static void koaki(CardScriptRegistry r) {
        // Koa'ki Meiru Urnight — entretien Bête-Guerrier ; une fois par tour, montrez 1 Iron Core : Invoque 1 « Koa'ki » du Deck.
        add(r, 30936186L, RgbtScriptsD.upkeepRace(MonsterRace.BEAST_WARRIOR),
                on("call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !urnightChoices(ctx).isEmpty())
                        .cost(Cost.of(ctx -> !mine(ctx, ZoneType.HAND, c -> Filters.hasName(c, CORE)).isEmpty(),
                                ctx -> ctx.reveal(mine(ctx, ZoneType.HAND, c -> Filters.hasName(c, CORE)).getFirst())))
                        .resolve(ctx -> {
                            List<CardInstance> found = urnightChoices(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Iron Core Specimen Lab — détruit à votre End Phase sans Iron Core montré ; un « Koa'ki » détruit en End Phase : son
        // propriétaire peut ajouter 1 « Koa'ki » du Deck.
        add(r, 53039326L,
                on("activate", CARD_ACTIVATION),
                on("upkeep", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE) return;
                            List<CardInstance> cores = mine(ctx, ZoneType.HAND, c -> Filters.hasName(c, CORE));
                            if (!cores.isEmpty() && ctx.chooseOption(ctx.controller(), "ygocraft.select.koaki",
                                    List.of("ygocraft.option.koaki_reveal", "ygocraft.option.koaki_destroy")) == 0) ctx.reveal(cores.getFirst());
                            else ctx.destroy(ctx.source());
                        }),
                on("sample", TRIGGER).optional().allowedInDamageStep()
                        .when(EffectParts.TriggerWhen.by((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || ctx.state().phase() != Phase.END) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && koakiMonster(c) && ctx.destroyedOnFieldThisTurn(c)
                                    && ctx.state().player(c.owner).deck().stream().anyMatch(AbpfScriptsB::koakiMonster)
                                    && ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp();
                        }, (ctx, e) -> ctx.state().card(((DuelEvent.CardDestroyed) e).uid()).owner))
                        .resolve(ctx -> search(ctx, deck(ctx, AbpfScriptsB::koakiMonster))));

        // Core Transport Unit — une fois par tour, défaussez 1 carte : ajoute 1 Iron Core du Deck.
        add(r, 30770156L,
                on("activate", CARD_ACTIVATION),
                on("ship", IGNITION).oncePerTurn()
                        .condition(ctx -> !deck(ctx, c -> Filters.hasName(c, CORE)).isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .resolve(ctx -> search(ctx, deck(ctx, c -> Filters.hasName(c, CORE)))));

        // Core Blast — à votre Standby Phase, si l'adversaire a plus de monstres : détruit des cartes adverses jusqu'à en laisser
        // autant que vous avez de monstres (« Koa'ki » face recto requis).
        add(r, 18517177L,
                on("activate", CARD_ACTIVATION),
                on("blast", TRIGGER).optional().oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                                && ctx.source().isFaceUp() && blastCount(ctx) > 0)
                        .resolve(ctx -> {
                            int n = blastCount(ctx);
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || n <= 0) return;
                            List<CardInstance> all = opponentsCards(ctx);
                            ctx.destroyAll(ctx.select("ygocraft.select.destroy_one", all, n, n));
                        }));
    }

    private static List<CardInstance> urnightChoices(EffectContext ctx) {
        return deck(ctx, c -> koakiMonster(c) && c.data.monster().levelAtMost(4) && !c.data.name().equals("Koa'ki Meiru Urnight")
                && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> opponentsCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList();
    }

    /** Core Blast : combien de cartes adverses détruire (0 : condition non remplie). */
    private static int blastCount(EffectContext ctx) {
        int you = mine(ctx, ZoneType.MONSTER_ZONE, c -> true).size();
        long foeMonsters = ctx.state().monstersOnField().stream().filter(m -> m.controller() == ctx.opponent()).count();
        boolean core = !mine(ctx, ZoneType.MONSTER_ZONE, c -> c.isFaceUp() && koakiMonster(c)).isEmpty();
        return core && foeMonsters > you ? opponentsCards(ctx).size() - you : 0;
    }

    // ------------------------------------------------------------------ Gardiens du Tombeau

    private static void gravekeepers(CardScriptRegistry r) {
        // Gravekeeper's Visionary — 1 Sacrifice « Gravekeeper's » suffit ; +200 ATK par « Gravekeeper's » au Cimetière ;
        // à la place d'être détruit, défaussez 1 monstre « Gravekeeper's ».
        add(r, 3825890L,
                rule("one_tribute", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> gravekeeper(c)),
                on("atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> 200 * (int) ctx.state().player(ctx.controller()).graveyard().stream()
                        .filter(AbpfScriptsB::gravekeeper).count(), ctx -> 0),
                rule("instead", RestrictionKind.MAY_DISCARD_INSTEAD, (ctx, c) -> gravekeeper(c)));

        // Gravekeeper's Descendant — Sacrifiez 1 autre « Gravekeeper's » face recto : détruit 1 carte adverse ciblée.
        add(r, 30213599L, on("destroy", IGNITION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .destroysSpellTraps(AbpfScriptsB::opponentHasSpellTrap)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> mine(ctx, ZoneType.MONSTER_ZONE, c -> c != ctx.source()
                        && c.isFaceUp() && gravekeeper(c) && ctx.canBeTributed(c)), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .target(Targeting.exactly(1, OPPONENTS_CARD))
                .resolve(AbpfScriptsB::destroyTarget));

        // Gravekeeper's Stele — 2 « Gravekeeper's » du Cimetière dans la main ; Necrovalley ne l'annule pas.
        add(r, 99523325L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && gravekeeper(c)))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)),
                rule("unaffected", RestrictionKind.UNAFFECTED_BY_NECROVALLEY, (ctx, c) -> false));
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Alien Brain — votre Reptile détruit au combat par un attaquant adverse : prenez-le, il devient Reptile.
        add(r, 17490535L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> brainTarget(ctx) != null)
                .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.setCostValue(brainTarget(ctx).uid)))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.costValue());
                    if (m != null && monsterUp(m) && m.controller() == ctx.opponent() && ctx.takeControl(m, null))
                        ctx.changeRaceWhileFaceUp(m, MonsterRace.REPTILE);
                }));
    }

    /** L'attaquant adverse qui vient de détruire au combat un de vos monstres Reptile, sinon null. */
    private static CardInstance brainTarget(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) continue;
            CardInstance lost = ctx.state().card(d.uid());
            if (lost == null || lost.zone() != ZoneType.GRAVEYARD || ctx.controllerWhenItLeftTheField(lost) != ctx.controller()
                    || ctx.raceWhenItLeftTheField(lost) != MonsterRace.REPTILE) continue;
            if (ctx.state().turnPlayer() != ctx.opponent()) continue;          // « attacking monster »
            for (CardInstance a : ctx.state().player(ctx.opponent()).monsters())
                if (a.isFaceUp() && ctx.destroyedByBattleThisTurn(a).stream().anyMatch(c -> c.uid == lost.uid)) return a;
        }
        return null;
    }
}
