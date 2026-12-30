package com.ygocraft.cards.drev;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duelist Revolution, lot H. */
final class DrevScriptsH {
    private DrevScriptsH() {}

    private static final String LEVELS = "material_levels";

    static void register(CardScriptRegistry r) {
        monsters(r);
        spells(r);
        traps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Effect Veiler — Main Phase adverse, envoyée depuis la main : annule 1 monstre à Effet adverse jusqu'à la fin du tour.
        add(r, 97268402L, on("veil", QUICK).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().turnPlayer() == ctx.opponent() && mainPhase(ctx))
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> oppUp(ctx, c) && ctx.isEffectMonster(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int uid = t.uid, life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, x) -> x.uid == uid && x.incarnation() == life);
                }));

        // Damage Eater — depuis le Cimetière, tour adverse : les dommages d'un effet adverse deviennent un gain de LP.
        add(r, 60741115L, on("grave_eat", QUICK)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.opponent()
                        && ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && (ctx.wouldInflictDamage(ctx.respondingTo(), 0) || ctx.wouldInflictDamage(ctx.respondingTo(), 1)))
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.damageBecomesLp(ctx.respondingTo()); }));

        // Stronghold Guardian — pendant la Damage Step, envoyée depuis la main : +1500 DEF à votre monstre en Défense attaqué.
        add(r, 23535429L, on("guard", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().battleStep() == BattleStep.DAMAGE
                        && ctx.damageNotYetCalculated() && defender(ctx) != null)
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> {
                    ctx.setCostValue(defender(ctx).uid);
                    ctx.sendToGraveyard(ctx.source());
                })))
                .resolve(ctx -> {
                    CardInstance d = ctx.state().card(ctx.costValue());
                    if (d != null && d.zone() == ZoneType.MONSTER_ZONE && d.isFaceUp())
                        ctx.modifyStatsUntil(d, 0, 1500, EffectContext.Until.END_OF_TURN);
                }));

        // Egotistical Ape — Invocation en envoyant 1 Bête de la main ; puis Niveau + ou - celui de la Bête.
        add(r, 96914272L,
                on("procedure", CONTINUOUS).sendingEachProcedure((ctx, c) -> c.zone() == ZoneType.HAND && c != ctx.source()
                        && c.data.isMonster() && ctx.race(c) == MonsterRace.BEAST),
                ape("level#up", 1), ape("level#down", -1));

        // Monoceros — Invocation en bannissant 1 Magie de la main ; matériel Synchro avec un Syntoniseur Bête : il revient.
        add(r, 58807980L,
                on("procedure", CONTINUOUS).banishingProcedure(1, (ctx, c) -> c.zone() == ZoneType.HAND && c.data.isSpell()),
                rule("from_hand", RestrictionKind.PROCEDURE_BANISHES_FROM_HAND, (ctx, c) -> false),
                on("recall", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> { CardInstance s = usedForSynchro(ctx, e); return s != null && s.controller() == ctx.controller(); })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && beastTuner(ctx, c)
                                && ctx.canBeSpecialSummoned(c) && usedWithSource(ctx, c)))
                        .resolve(ctx -> summonTarget(ctx)));

        // Unibird — bannit elle-même et 1 monstre : Invoque 1 Synchro du Cimetière de Niveau ≤ leurs Niveaux d'origine.
        add(r, 21296383L, on("call", IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && !birdPartners(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.banish_field", DrevScriptsH::birdPartners, 1, (ctx, chosen) -> {
                    int sum = originalLevel(ctx.source()) + originalLevel(chosen.getFirst());
                    ctx.banish(ctx.source());
                    ctx.banish(chosen.getFirst());
                    ctx.setCostValue(sum);
                }))
                .target(Targeting.exactly(1, (ctx, c) -> graveSynchro(ctx, c)
                        && c.data.monster().levelAtMost((ctx.costValue() > 0 ? ctx.costValue() : birdMax(ctx)))).chosenAfterCost())
                .resolve(ctx -> summonTarget(ctx)));

        // Mine Mole — 1 fois par tour pas détruite au combat ; matériel d'un Synchro Bête : piochez 1 ; bannie si l'adversaire la retire.
        add(r, 94079037L,
                rule("hold", RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, (ctx, c) -> c == ctx.source()),
                rule("vanish", RestrictionKind.BANISHED_WHEN_REMOVED_BY_OPPONENT, (ctx, c) -> false),
                on("draw", TRIGGER).drawsCards()
                        .when((ctx, e) -> { CardInstance s = usedForSynchro(ctx, e); return s != null && ctx.race(s) == MonsterRace.BEAST; })
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Delta Flyer — 1 fois par tour : +1 au Niveau d'un autre monstre.
        add(r, 57568840L, on("lift", IGNITION).oncePerTurn()
                .target(Targeting.exactly(1, (ctx, c) -> ownUp(ctx, c) && c != ctx.source() && c.data.monster().hasLevel()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) addLevel(ctx, t, 1);
                }));

        // Hypnocorn — Invoquée Normalement, seule face à un adversaire : détruit 1 Magie/Piège Posé.
        add(r, SimpleScript.of(20351153L, on("horn", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)
                        && !foe(ctx).monsters().isEmpty() && me(ctx).monsters().stream().allMatch(m -> m == ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> setBackrow(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                }).build()).destroysTargets("horn"));

        // Elephun — détruite au combat : récupère 1 Bête / Bête-Guerrier / Bête Ailée bannie de Niveau 3 ou moins.
        add(r, 88845345L, on("recover", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                        && c.data.isMonster() && c.data.monster().levelAtMost(3) && beastFamily(ctx, c, true)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Ambitious Gofer — jusqu'à 2 monstres adverses : détruits, sauf si l'adversaire révèle 1 monstre de sa main.
        add(r, SimpleScript.of(41224658L, on("greed", IGNITION).oncePerTurn().threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                .target(Targeting.upTo(2, (ctx, c) -> oppMonster(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> held = foe(ctx).hand().stream().filter(c -> c.data.isMonster()).toList();
                    if (!held.isEmpty() && !ctx.selectRevealed(ctx.opponent(), "ygocraft.select.reveal_to_negate", held, 0, 1).isEmpty()) return;
                    ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList());
                }).build()).destroysTargets("greed"));

        // Thunder Unicorn — 1 adverse perd 500 ATK par monstre à vous ; seule la Licorne peut attaquer ce tour.
        add(r, 77506119L, on("thunder", IGNITION).oncePerTurn()
                .target(Targeting.exactly(1, (ctx, c) -> oppUp(ctx, c)))
                .cost(Cost.of(ctx -> true, ctx -> onlyIAttack(ctx)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    int n = me(ctx).monsters().size();
                    if (n > 0 && ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.modifyStatsUntil(t, -500 * n, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Lightning Tricorn — détruite par l'adversaire : Invoque « Thunder Unicorn » ou « Voltic Bicorn » du Cimetière.
        add(r, 49389523L, on("herd", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.destroyedBy(ctx.source()) != ctx.controller())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && (c.data.name().equals("Thunder Unicorn") || c.data.name().equals("Voltic Bicorn"))
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> summonTarget(ctx)));

        // Dark Desertapir — bannie : Invoque 1 Bête de Niveau 4 ou moins du Cimetière.
        add(r, 70187958L, on("tapir", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.BANISHED)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().levelAtMost(4) && ctx.race(c) == MonsterRace.BEAST && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> summonTarget(ctx)));

        // Rapid Warrior — Main Phase 1 : attaque directement ce tour, les autres monstres ne peuvent pas attaquer.
        add(r, 255998L, on("rush", IGNITION).ignitionDuring(Phase.MAIN1)
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                .cost(Cost.of(ctx -> true, ctx -> onlyIAttack(ctx)))
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    int uid = s.uid, life = s.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, x) -> x.uid == uid && x.incarnation() == life);
                }));

        // Monster Eye — 1000 LP : « Polymerization » du Cimetière vers la main.
        add(r, 84133008L, on("eye", IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && polymerization(ctx) != null)
                .cost(Cost.payLp(1000))
                .resolve(ctx -> { CardInstance p = polymerization(ctx); if (p != null) ctx.returnToHand(p); }));
    }

    private static void spells(CardScriptRegistry r) {
        // Double Cyclone — 1 Magie/Piège de chaque côté.
        add(r, SimpleScript.of(75652080L, on("activate", CARD_ACTIVATION)
                        .target(Targeting.oneEach((ctx, c) -> backrow(c) && c != ctx.source() && c.controller() == ctx.controller(),
                                (ctx, c) -> backrow(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())).build())
                .destroysTargets("activate").destroysSpellTraps("activate", ctx -> true));

        // Beast Rage — vos monstres gagnent 200 ATK par Bête / Bête Ailée bannie.
        add(r, 9999961L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> banishedBeasts(ctx) > 0 && me(ctx).monsters().stream().anyMatch(CardInstance::isFaceUp))
                .resolve(ctx -> {
                    int bonus = 200 * banishedBeasts(ctx);
                    for (CardInstance m : me(ctx).monsters()) if (m.isFaceUp() && bonus > 0) ctx.modifyStats(m, bonus, 0);
                }));

        // Pestilence — ATK 0 ; 500 dommages à son contrôleur à chacune de vos Standby Phases.
        add(r, 62472614L,
                com.ygocraft.cards.mrd.MrdScripts.equipActivation((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && (ctx.race(c) == MonsterRace.WARRIOR || ctx.race(c) == MonsterRace.BEAST_WARRIOR
                        || ctx.race(c) == MonsterRace.SPELLCASTER), 0, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo((ctx, c) -> ctx.race(c) == MonsterRace.WARRIOR
                        || ctx.race(c) == MonsterRace.BEAST_WARRIOR || ctx.race(c) == MonsterRace.SPELLCASTER),
                rule("sick", RestrictionKind.ATK_BECOMES_ZERO, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                on("plague", TRIGGER).inflictsDamage((ctx, p) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && m.controller() == p;
                        })
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && ctx.equippedMonster(ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m != null) ctx.inflictDamage(m.controller(), 500);
                        }).build());

        // Wiseman's Chalice — sans monstre : réanime un monstre adverse, rendu à la End Phase ; ni Sacrifice ni Synchro.
        add(r, 35262428L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).monsters().isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    ctx.forbidTribute(t, false);
                    ctx.forbidSynchroMaterial(t);
                    int life = t.incarnation();
                    ctx.atEndPhase(c2 -> {
                        if (t.zone() == ZoneType.MONSTER_ZONE && t.incarnation() == life) c2.giveControl(t, c2.opponent());
                    });
                }));

        // Pot of Duality — 3 cartes du dessus, 1 en main ; 1 par tour, pas d'Invocation Spéciale ce tour.
        add(r, SimpleScript.of(98645731L, on("activate", CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> me(ctx).deck().size() >= 3 && !ctx.specialSummonedThisTurn(ctx.controller()))
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, x) -> false)))
                .resolve(ctx -> {
                    PlayerState p = me(ctx);
                    if (p.deck().isEmpty()) return;
                    List<CardInstance> top = List.copyOf(p.deck().subList(0, Math.min(3, p.deck().size())));
                    List<CardInstance> keep = ctx.select("ygocraft.select.add_to_hand", top, 1, 1);
                    ctx.excavate(ctx.controller(), top.size());
                    ctx.returnToHand(keep.getFirst());
                    ctx.then();
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Mooyan Curry — 1 joueur gagne 200 LP.
        add(r, SimpleScript.of(58074572L, on("activate", CARD_ACTIVATION)
                .cost(Cost.declaring("ygocraft.select.player", ctx -> List.of("ygocraft.option.yourself", "ygocraft.option.opponent")))
                .recoversLp((ctx, p) -> p == (ctx.costValue() == 0 ? ctx.controller() : ctx.opponent()))
                .resolve(ctx -> ctx.gainLifePoints(ctx.costValue() == 0 ? ctx.controller() : ctx.opponent(), 200)).build()));
    }

    private static void traps(CardScriptRegistry r) {
        // Battle Instinct — attaque directe et aucun monstre : Bête de Niveau 4 ou moins de la main, en Attaque.
        add(r, 60534585L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx) && ctx.attackTarget() == null
                        && me(ctx).monsters().isEmpty() && !instinctive(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> h = instinctive(ctx);
                    if (h.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", h, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }));

        // Parallel Selection — votre Synchro détruit par l'adversaire : 1 Magie bannie revient en main.
        add(r, 23327298L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d)) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c.zone() == ZoneType.GRAVEYARD && synchro(c) && c.owner == ctx.controller()
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.destroyedBy(c) != ctx.controller();
                }))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                        && c.data.isSpell()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Barrier Wave — Sacrifier 1 Synchro : les attaquants adverses passent en Défense, dommages = DEF de l'attaquant.
        add(r, 96700602L, on("activate", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx) && ctx.attacker() != null)
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                        .filter(m -> synchro(m) && ctx.canBeTributed(m)).toList(), 1, (ctx, one) -> one.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    CardInstance a = ctx.attacker();
                    for (CardInstance m : foe(ctx).monsters())
                        if (m.isFaceUp() && m.position().isAttack()) ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE);
                    ctx.then();
                    if (a != null && a.zone() == ZoneType.MONSTER_ZONE) ctx.inflictDamage(ctx.opponent(), ctx.effectiveDef(a));
                }));

        // Beast Rising — 1 fois par tour : bannit 1 Bête / Bête-Guerrier, une autre gagne son ATK d'origine.
        add(r, 84962466L, on("activate", CARD_ACTIVATION),
                on("rise", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && ctx.damageNotYetCalculated()
                                && risingFodder(ctx).size() > 0)
                        .cost(Cost.choose("ygocraft.select.banish_field", DrevScriptsH::risingFodder, 1, (ctx, one) -> {
                            ctx.setCostValue(ctx.originalAtk(one.getFirst()));
                            ctx.banish(one.getFirst());
                        }))
                        .target(Targeting.exactly(1, (ctx, c) -> ownUp(ctx, c) && beastFamily(ctx, c, false)).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, ctx.costValue(), 0);
                        }));

        // Paradox Fusion — Contre-Piège : bannit 1 Fusion, annule une Invocation Spéciale ou une Magie/un Piège ; elle revient.
        add(r, 57355219L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() == null ? !specialsBeingSummoned(ctx).isEmpty()
                        : ctx.respondingTo().effect().type() == EffectType.CARD_ACTIVATION)
                .cost(Cost.choose("ygocraft.select.banish_field", ctx -> me(ctx).monsters().stream()
                        .filter(m -> m.isFaceUp() && m.data.monster().frame() == MonsterFrame.FUSION).toList(), 1, (ctx, one) -> {
                    ctx.setCostValue(one.getFirst().uid);
                    ctx.banish(one.getFirst());
                }))
                .resolve(ctx -> {
                    CardInstance fusion = ctx.state().card(ctx.costValue());
                    if (ctx.respondingTo() != null) {
                        var link = ctx.respondingTo();
                        if (ctx.negateActivationOnly(link)) ctx.destroyAnywhere(link.source());
                    } else specialsBeingSummoned(ctx).forEach(ctx::negateSummon);
                    if (fusion == null || fusion.zone() != ZoneType.BANISHED) return;
                    int life = fusion.incarnation(), turn = ctx.state().turnNumber();
                    boolean mine = ctx.state().turnPlayer() == ctx.controller();
                    int second = turn + (mine ? (ctx.state().phase() == Phase.END ? 4 : 2) : 3);
                    ctx.atEndPhaseOfTurn(second, c2 -> {
                        if (fusion.zone() == ZoneType.BANISHED && fusion.incarnation() == life)
                            c2.returnToField(fusion, c2.controller(), BattlePosition.FACE_UP_ATTACK);
                    });
                }).threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER));

        // Chivalry — Battle Phase : annule l'effet d'un Monstre à Effet adverse et le détruit.
        add(r, 56532632L, on("activate", CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE && ctx.respondingTo() != null
                        && ctx.respondingTo().controller() == ctx.opponent() && ctx.respondingTo().source().data.isMonster()
                        && ctx.isEffectMonster(ctx.respondingTo().source()))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link != null && ctx.negateActivationOnly(link)) ctx.destroyAnywhere(link.source());
                }));

        // Mystical Refpanel — une Magie qui vise 1 joueur s'applique à l'autre.
        add(r, 35563539L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().effect().type() == EffectType.CARD_ACTIVATION
                        && ctx.isSpellCard(ctx.respondingTo().source()) && ctx.affectsOnePlayer(ctx.respondingTo()))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.swapPlayers(ctx.respondingTo()); }));
    }

    // ---- aides ----

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { r.register(SimpleScript.of(id, effects)); }

    private static void add(CardScriptRegistry r, SimpleScript s) { r.register(s); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, EffectParts.CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    /** Une option d'Egotistical Ape : {@code sign} × le Niveau de la Bête envoyée. */
    private static EffectDefinition.Builder ape(String key, int sign) {
        return on(key, TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL
                        && ctx.summonedByOwnProcedure(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        addLevel(ctx, ctx.source(), sign * ctx.cardCounter(ctx.source(), LEVELS));
                });
    }

    private static void addLevel(EffectContext ctx, CardInstance c, int delta) {
        ctx.setCardCounter(c, EffectContext.LEVEL_COUNTER, ctx.cardCounter(c, EffectContext.LEVEL_COUNTER) + delta);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean mainPhase(EffectContext ctx) {
        return ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2;
    }

    private static boolean ownUp(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller();
    }

    private static boolean oppMonster(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent();
    }

    private static boolean oppUp(EffectContext ctx, CardInstance c) { return oppMonster(ctx, c) && c.isFaceUp(); }

    private static boolean backrow(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE; }

    private static boolean setBackrow(CardInstance c) { return backrow(c) && !c.isFaceUp(); }

    private static boolean synchro(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO; }

    private static boolean beastTuner(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().isTuner() && ctx.race(c) == MonsterRace.BEAST;
    }

    private static boolean beastFamily(EffectContext ctx, CardInstance c, boolean winged) {
        MonsterRace race = ctx.race(c);
        return race == MonsterRace.BEAST || race == MonsterRace.BEAST_WARRIOR || winged && race == MonsterRace.WINGED_BEAST;
    }

    private static void summonTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }

    /** Le monstre Synchro Invoqué avec {@code ctx.source()} comme Matériel (la source est au Cimetière), sinon null. */
    private static CardInstance usedForSynchro(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return null;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source()) ? m : null;
    }

    private static boolean usedWithSource(EffectContext ctx, CardInstance tuner) {
        return ctx.state().monstersOnField().stream().anyMatch(m -> synchro(m)
                && ctx.synchroMaterialsInGraveyard(m).containsAll(List.of(ctx.source(), tuner)));
    }

    private static int originalLevel(CardInstance c) {
        return c.data.isMonster() && c.data.monster().hasLevel() ? c.data.monster().level() : 0;
    }

    private static boolean graveSynchro(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && synchro(c) && ctx.canBeSpecialSummoned(c);
    }

    /** Monstres bannissables avec Unibird : il faut un Synchro du Cimetière assez petit. */
    private static List<CardInstance> birdPartners(EffectContext ctx) {
        int lowest = me(ctx).graveyard().stream().filter(c -> graveSynchro(ctx, c)).mapToInt(c -> c.data.monster().level()).min().orElse(99);
        return me(ctx).monsters().stream().filter(m -> m != ctx.source() && m.isFaceUp()
                && originalLevel(ctx.source()) + originalLevel(m) >= lowest).toList();
    }

    private static int birdMax(EffectContext ctx) {
        return originalLevel(ctx.source()) + birdPartners(ctx).stream().mapToInt(DrevScriptsH::originalLevel).max().orElse(0);
    }

    private static void onlyIAttack(EffectContext ctx) {
        int uid = ctx.source().uid, life = ctx.source().incarnation(), player = ctx.controller();
        ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, x) -> x.controller() == player && (x.uid != uid || x.incarnation() != life));
    }

    private static CardInstance polymerization(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c.data.name().equals("Polymerization")).findFirst().orElse(null);
    }

    private static CardInstance defender(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        return a != null && t != null && t.zone() == ZoneType.MONSTER_ZONE && t.controller() == ctx.controller() && !t.position().isAttack() && t.isFaceUp() ? t : null;
    }

    private static int banishedBeasts(EffectContext ctx) {
        return (int) ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                && c.data.isMonster() && (ctx.race(c) == MonsterRace.BEAST || ctx.race(c) == MonsterRace.WINGED_BEAST)).count();
    }

    private static List<CardInstance> instinctive(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().levelAtMost(4) && ctx.race(c) == MonsterRace.BEAST
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK)).toList();
    }

    private static List<CardInstance> risingFodder(EffectContext ctx) {
        List<CardInstance> mine = me(ctx).monsters().stream().filter(m -> m.isFaceUp() && beastFamily(ctx, m, false)).toList();
        return mine.size() < 2 ? List.of() : mine;
    }

    private static List<CardInstance> specialsBeingSummoned(EffectContext ctx) {
        return ctx.respondingTo() != null ? List.of() : ctx.beingSummoned().stream().filter(c -> !ctx.beingNormalSummoned(c)).toList();
    }
}
