package com.ygocraft.cards.orcs;

import com.ygocraft.cards.crv.CrvScriptsC;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Order of Chaos, lot F : cartes du Duel Terminal DT06 (Laval, Vylon, Gishki, Gusto, Steelswarm, Gem-Knight). */
final class OrcsScriptsF {
    private OrcsScriptsF() {}

    static void register(CardScriptRegistry r) {
        laval(r);
        vylon(r);
        gishki(r);
        gusto(r);
        steelswarm(r);
        gemKnight(r);
    }

    private static void laval(CardScriptRegistry r) {
        // Laval Volcano Handmaiden — envoyée au Cimetière avec un autre « Laval » au Cimetière : 1 « Laval » du Deck au Cimetière.
        add(r, 2407147L, on("flow", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> sentToGrave(ctx, e))
                .condition(ctx -> otherLavalInGrave(ctx) && me(ctx).deck().stream().anyMatch(c -> laval(c) && c.data.isMonster()))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> c.data.isMonster() && laval(c)).toList();
                    if (!otherLavalInGrave(ctx) || found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Laval Cannon — Invoqué Normalement / Flip : Invoque Spécialement 1 « Laval » banni.
        add(r, 38492752L, on("recall", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> normalOrFlip(ctx, e))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                        && c.data.isMonster() && laval(c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Laval Stennon — Synchro : envoyez 1 carte de la main ; ciblé : bannissez 1 « Laval » pour annuler et détruire.
        add(r, 20374351L,
                on("toll", EffectType.TRIGGER).when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                        .resolve(ctx -> {
                            var hand = me(ctx).hand();
                            if (!hand.isEmpty()) ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", List.copyOf(hand), 1, 1).getFirst());
                        }),
                on("ward", EffectType.QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().targetUids().contains(ctx.source().uid))
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> me(ctx).graveyard().stream()
                                .filter(c -> c.data.isMonster() && laval(c)).toList(), 1, (ctx, l) -> ctx.banish(l.getFirst())))
                        .resolve(ctx -> negateAndDestroy(ctx)));
    }

    private static void vylon(CardScriptRegistry r) {
        // Vylon Sphere — quitte la Zone Monstre : 500 LP, s'équipe ; envoyée depuis là : équipe 1 Magie d'Équipement du Cimetière.
        add(r, 75886890L, vylonEquip("attach"),
                on("rearm", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(ctx.source()) != null)
                        .cost(Cost.sending(Cost.of(ctx -> ctx.equippedMonster(ctx.source()) != null, ctx -> {
                            ctx.setCostValue(ctx.equippedMonster(ctx.source()).uid);
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && equipSpell(c)
                                && holderFits(ctx, c)).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance holder = ctx.state().card(ctx.costValue());
                            CardInstance t = ctx.target(0);
                            if (holder != null && ctx.isStillValidTarget(t) && upField(holder)) ctx.equipWithoutActivating(t, holder);
                        }));

        // Vylon Tetra — s'équipe ; détruite à la place du monstre équipé (au choix).
        add(r, 1281505L, vylonEquip("attach"),
                on("shield", EffectType.CONTINUOUS).restriction(RestrictionKind.OPTIONAL_DESTROYED_INSTEAD,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source())));

        // Vylon Stella — s'équipe ; fin de Damage Step : détruit le monstre adverse combattu par le monstre équipé.
        add(r, 38679204L, vylonEquip("attach"),
                on("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    int foe = m == null ? 0 : a.attackerUid() == m.uid ? a.targetUid() : a.targetUid() == m.uid ? a.attackerUid() : 0;
                    ctx.setCardCounter(ctx.source(), "foe", Math.max(foe, 0));
                }),
                on("smite", EffectType.TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && foe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance f = foe(ctx);
                            ctx.setCardCounter(ctx.source(), "foe", 0);
                            if (f != null) ctx.destroy(f);
                        }));

        // Vylon Prism — s'équipe ; +1000 ATK pendant la Damage Step si le monstre équipé attaque ou est attaqué.
        add(r, 74064212L, vylonEquip("attach"),
                on("refract", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()),
                        ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && ctx.state().battleStep() == BattleStep.DAMAGE && (ctx.attacker() == m || ctx.attackTarget() == m) ? 1000 : 0;
                        }, ctx -> 0));

        // Vylon Hept — 1 fois par tour : Invoque 1 Carte Monstre « Vylon » équipée, bannie quand elle quitte le Terrain.
        add(r, 168917L, on("free", EffectType.IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && room(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.controller() == ctx.controller()
                        && c.equippedToUid() != null && c.data.isMonster() && vylon(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx) && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                        ctx.banishWhenItLeaves(ctx.state().card(t.uid));
                }));

        // Vylon Alpha — Synchro : équipe 1 Magie d'Équipement du Cimetière ; équipé, les Magies/Pièges (hors Équipements) ne le détruisent pas.
        add(r, 56768355L,
                on("gear", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && equipSpell(c)
                                && ctx.canEquipTo(c, ctx.source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t)) ctx.equipWithoutActivating(t, ctx.source());
                        }),
                on("plating", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_SPELL_TRAP, (ctx, c) -> {
                    ChainLink l = ctx.resolvingLink();
                    return c == ctx.source() && !equips(ctx, c).isEmpty() && (l == null || l.source().equippedToUid() == null);
                }));

        // Vylon Omega — Synchro : détruit les monstres Invoqués Normalement ; s'équipe d'un « Vylon » ; annule les effets de monstre.
        add(r, 93157004L,
                on("purge", EffectType.TRIGGER).when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream()
                                .filter(c -> upField(c) && !ctx.wasSpecialSummoned(c) && !c.isToken() && !c.isTrapMonster()).toList())),
                on("assemble", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && vylon(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t)) ctx.equipMonster(t, ctx.source());
                        }),
                on("negate", EffectType.QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && monsterEffectActivated(ctx.respondingTo()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_equip", ctx -> equips(ctx, ctx.source()), 1,
                                (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .resolve(ctx -> negateAndDestroy(ctx)));

        // Vylon Component — Équipement « Vylon » : perforation ; envoyé du Terrain au Cimetière : 1 Magie « Vylon » du Deck en main.
        CardFilter fits = Filters.faceUpMonster().and((ctx, c) -> vylon(c));
        add(r, 55046718L,
                List.of(MrdScripts.equipActivation(fits, 0, 0), LobScripts.equipOnlyTo(fits),
                        on("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING,
                                (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                        on("search", EffectType.TRIGGER).optional().allowedInDamageStep()
                                .when((ctx, e) -> sentToGrave(ctx, e) && ((DuelEvent.CardMoved) e).from().isOnField()
                                        && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                                .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> c.data.isSpell() && vylon(c)))
                                .resolve(ctx -> search(ctx, c -> c.data.isSpell() && vylon(c))).build()));

        // Vylon Element — vos Équipements « Vylon » détruits : Invoque autant de Syntoniseurs « Vylon » du Deck.
        add(r, 92035412L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("regrow", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && lostVylonEquip(ctx, d.uid()))
                        .condition(ctx -> room(ctx) && me(ctx).deck().stream().anyMatch(c -> vylonTuner(ctx, c)))
                        .resolve(ctx -> {
                            long lost = ctx.triggerEvents().stream()
                                    .filter(e -> e instanceof DuelEvent.CardDestroyed d && lostVylonEquip(ctx, d.uid())).count();
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> vylonTuner(ctx, c)).toList();
                            int max = (int) Math.min(Math.min(lost, found.size()), ctx.freeMonsterZoneCodes().stream()
                                    .filter(z -> z / 5 == ctx.controller()).count());
                            if (max <= 0) return;
                            List<CardInstance> picked = ctx.select("ygocraft.select.special_summon", found, 1, max);
                            List<BattlePosition> positions = picked.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < picked.size(); i++)
                                if (ctx.specialSummon(picked.get(i), ctx.controller(), positions.get(i)))
                                    ctx.restrictSynchroMaterialTo(ctx.state().card(picked.get(i).uid), "Vylon");
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static void gishki(CardScriptRegistry r) {
        // Gishki Reliever — Invoqué Normalement / Flip : renvoie 1 autre de vos monstres (avec un autre « Gishki »).
        add(r, 37557626L, on("relieve", EffectType.TRIGGER).optional()
                .when((ctx, e) -> normalOrFlip(ctx, e))
                .condition(ctx -> otherGishki(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (otherGishki(ctx) && ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                }));

        // Gishki Noellia — excave 5 : Magies Rituelles et « Gishki » au Cimetière, le reste au fond du Deck dans l'ordre choisi.
        add(r, 63942761L, on("dredge", EffectType.TRIGGER).optional()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL))
                .condition(ctx -> me(ctx).deck().size() >= 5)
                .resolve(ctx -> {
                    if (me(ctx).deck().size() < 5) return;
                    List<CardInstance> seen = me(ctx).deck().stream().limit(5).toList();   // l'ordre se choisit avant de montrer
                    Predicate<CardInstance> sinks = c -> c.data.isSpell() && c.data.spellType() == SpellType.RITUAL
                            || c.data.isMonster() && Filters.isArchetype(c, "Gishki");
                    List<CardInstance> rest = seen.stream().filter(sinks.negate()).toList();
                    if (rest.size() > 1) rest = ctx.select("ygocraft.select.order_bottom", rest, rest.size(), rest.size());
                    ctx.excavate(ctx.controller(), 5);
                    for (CardInstance c : seen.stream().filter(sinks).toList()) ctx.sendToGraveyard(c);
                    for (CardInstance c : rest) ctx.sendToDeckBottom(c);
                }));

        // Evigishki Tetrogre — 1 fois par tour : type déclaré, chaque joueur envoie 1 carte de ce type (sauf défausse adverse).
        add(r, 21496848L, on("maw", EffectType.IGNITION).oncePerTurn().makesDiscard()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.declaring("ygocraft.select.declare_type_card",
                        ctx -> List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap")))
                .resolve(ctx -> {
                    int kind = ctx.costValue();
                    Predicate<CardInstance> ofKind = c -> kind == 0 ? c.data.isMonster() : kind == 1 ? c.data.isSpell() : c.data.isTrap();
                    int opp = ctx.opponent();
                    var oppHand = ctx.state().player(opp).hand();
                    if (!oppHand.isEmpty() && ctx.chooseOption(opp, "ygocraft.select.tetrogre_discard",
                            List.of("ygocraft.option.no", "ygocraft.option.yes")) == 1) {
                        ctx.discard(ctx.select(opp, "ygocraft.select.discard_cost", List.copyOf(oppHand), 1, 1).getFirst());
                        return;
                    }
                    List<CardInstance> sent = new ArrayList<>();
                    for (int p : new int[]{ctx.controller(), opp}) {
                        List<CardInstance> found = ctx.state().player(p).deck().stream().filter(ofKind).toList();
                        if (!found.isEmpty()) sent.add(ctx.select(p, "ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                    }
                    for (CardInstance c : sent) {
                        int owner = c.owner;
                        ctx.sendToGraveyard(c);
                        ctx.shuffleDeck(owner);
                    }
                }));

        // Forbidden Arts of the Gishki — Rituel « Gishki » avec des monstres des deux Terrains ; ATK divisée par 2 ; pas de BP.
        add(r, 28429121L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.tributesAllowed()                    // Main Phase 1 : vérifiée par le coût (Urgent Ritual Art l'ignore)
                        && gishkiRituals(ctx).stream().anyMatch(m -> exactSet(ctx, m)))
                .cost(Cost.of(ctx -> ctx.state().phase() == Phase.MAIN1, EffectContext::noBattlePhaseThisTurn))
                .resolve(ctx -> {
                    List<CardInstance> rituals = gishkiRituals(ctx).stream().filter(m -> exactSet(ctx, m)).toList();
                    if (rituals.isEmpty() || !ctx.tributesAllowed()) return;
                    CardInstance ritual = ctx.select("ygocraft.select.ritual_monster", rituals, 1, 1).getFirst();
                    List<CardInstance> pool = fieldPool(ctx);
                    List<CardInstance> tributes = List.of();
                    for (int attempt = 0; attempt < 8; attempt++) {
                        tributes = ctx.select("ygocraft.select.ritual_tributes", pool, 1, pool.size());
                        if (tributes.stream().mapToInt(ctx::level).sum() == ctx.level(ritual)) break;
                    }
                    BattlePosition pos = ctx.choosePosition(ritual);
                    if (ctx.ritualSummonFromEitherField(ritual, tributes)) {
                        ctx.summonedInPosition(ritual, pos);
                        CardInstance on = ctx.state().card(ritual.uid);
                        int atk = ctx.effectiveAtk(on);
                        ctx.modifyStats(on, -(atk - atk / 2), 0);
                    }
                }));
    }

    private static void gusto(CardScriptRegistry r) {
        // Gusto Squirro — détruit par un effet et envoyé au Cimetière : 1 « Gusto » de Niveau 5+ du Deck.
        add(r, 336369L, on("nest", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> room(ctx) && !bigGusto(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = bigGusto(ctx);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Reeze, Whirlwind of Gusto — 1 carte de la main au fond du Deck : échange le contrôle.
        CardFilter theirs = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent();
        CardFilter mine = (ctx, c) -> up(c) && c.controller() == ctx.controller() && gusto(c);
        add(r, 36331074L, on("swap", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.controlCanChange())
                .cost(Cost.choose("ygocraft.select.to_deck_bottom", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.sendToDeckBottom(l.getFirst())))
                .target(Targeting.oneEach(theirs, mine))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (ctx.isStillValidTarget(a) && ctx.isStillValidTarget(b)) ctx.swapControl(a, b);
                }));

        // Daigusto Sphreez — récupère 1 « Gusto » ; dommages de combat de vos « Gusto » à l'adversaire ; indestructible au combat.
        add(r, 29552709L,
                on("gather", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && gusto(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("reflect", EffectType.CONTINUOUS).restriction(RestrictionKind.REFLECT_BATTLE_DAMAGE,
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && gusto(c)),
                on("sturdy", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source()));
    }

    private static void steelswarm(CardScriptRegistry r) {
        // Steelswarm Genome — compte pour 2 Sacrifices pour un « Steelswarm ».
        add(r, 62729173L, on("double", EffectType.CONTINUOUS).restriction(RestrictionKind.DOUBLE_TRIBUTE, (ctx, c) -> steel(c)));

        // Steelswarm Sentinel — en Attaque : les monstres Invoqués Spécialement de Niveau 5+ n'activent pas leurs effets.
        add(r, 99214782L, on("lockdown", EffectType.CONTINUOUS).restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                (ctx, c) -> up(ctx.source()) && ctx.source().position().isAttack() && c.zone() == ZoneType.MONSTER_ZONE
                        && c.data.isMonster() && ctx.wasSpecialSummoned(c) && ctx.level(c) >= 5));

        // Steelswarm Sting — envoyé de votre Terrain à votre Cimetière : détruit 1 Rituel / Fusion / Synchro face recto.
        add(r, 35618486L, on("sting", EffectType.TRIGGER).allowedInDamageStep().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> sentToGrave(ctx, e) && ((DuelEvent.CardMoved) e).from() == ZoneType.MONSTER_ZONE
                        && ctx.source().owner == ctx.controllerWhenItLeftTheField(ctx.source()))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> {
                    MonsterFrame f = c.data.monster().frame();
                    return f == MonsterFrame.RITUAL || f == MonsterFrame.FUSION || f == MonsterFrame.SYNCHRO;
                })))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Steelswarm Longhorn — Invoqué par Sacrifice de « Steelswarm » : 1000 LP, détruit 1 monstre.
        add(r, 62007535L, on("gore", EffectType.IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source()) && ctx.wasTributeSummoned(ctx.source())
                        && ctx.tributesOf(ctx.source()).stream().anyMatch(OrcsScriptsF::steel))
                .cost(Cost.payLp(1000))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Steelswarm Hercules — 3 « Steelswarm » Sacrifiés ; la moitié des LP : détruit toutes les autres cartes.
        add(r, 94092230L,
                on("no_special", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("three", EffectType.CONTINUOUS).restriction(RestrictionKind.MUST_TRIBUTE_THREE, (ctx, c) -> steel(c)),
                on("crush", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).lifePoints() > 1
                                && ctx.state().allCards().stream().anyMatch(c -> c != ctx.source() && c.zone().isOnField()))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.payLifePoints(me(ctx).lifePoints() / 2)))
                        .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream()
                                .filter(c -> c != ctx.source() && c.zone().isOnField()).distinct().toList())));

        // Infestation Ripples — 500 LP : « Steelswarm » de Niveau 4 ou moins du Cimetière.
        add(r, 81218874L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx))
                .cost(Cost.payLp(500))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && steel(c)
                        && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Infestation Tool — 1 « Steelswarm » du Deck au Cimetière : +800 ATK jusqu'à la End Phase.
        add(r, 27207573L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> MrdScripts.cardActivationBelow(ctx, false, true) || ctx.state().battleStep() != BattleStep.DAMAGE
                        || ctx.damageNotYetCalculated())
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave", ctx -> me(ctx).deck().stream().filter(OrcsScriptsF::steel).toList(), 1,
                        (ctx, l) -> {
                            ctx.sendToGraveyard(l.getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        })))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && steel(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStatsUntil(t, 800, 0, EffectContext.Until.END_OF_TURN);
                }));
    }

    private static void gemKnight(CardScriptRegistry r) {
        // Gem-Knight Citrine — quand elle attaque ou est attaquée, l'adversaire n'active rien jusqu'à la fin de la Damage Step.
        CardFilter locked = (ctx, c) -> c.controller() == ctx.opponent() && fighting(ctx);
        add(r, 67985943L,
                on("lock_cards", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ACTIVATED, locked),
                on("lock_effects", EffectType.CONTINUOUS).restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, locked));

        // Gem-Knight Prismaura — 1 « Gem-Knight » de la main au Cimetière : détruit 1 carte face recto.
        add(r, 93379652L, on("shine", EffectType.IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave", ctx -> me(ctx).hand().stream()
                        .filter(c -> Filters.isArchetype(c, "Gem-Knight")).toList(), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Pyroxene Fusion — Fusion « Gem-Knight » avec la main et le Terrain.
        CardFilter gem = (ctx, c) -> Filters.isArchetype(c, "Gem-Knight");
        add(r, 55824220L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> CrvScriptsC.canFuse(ctx, gem, false))
                .resolve(ctx -> CrvScriptsC.fuse(ctx, gem, false)));
    }

    // ------------------------------------------------------------------ aides

    /** « If this card is sent from the Monster Card Zone to the GY: pay 500 LP, target 1 face-up monster you control; equip. » */
    private static EffectDefinition.Builder vylonEquip(String key) {
        return on(key, EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> sentToGrave(ctx, e) && ((DuelEvent.CardMoved) e).from() == ZoneType.MONSTER_ZONE)
                .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0)
                .cost(Cost.payLp(500))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && up(t)) ctx.equipMonster(ctx.source(), t);
                });
    }

    private static boolean holderFits(EffectContext ctx, CardInstance equip) {
        CardInstance m = ctx.state().card(ctx.costValue());
        if (m == null) m = ctx.equippedMonster(ctx.source());
        return m != null && ctx.canEquipTo(equip, m);
    }

    private static CardInstance foe(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "foe");
        CardInstance f = uid > 0 ? ctx.state().card(uid) : null;
        return f != null && f.zone() == ZoneType.MONSTER_ZONE && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                && ctx.equippedMonster(ctx.source()) != null && f.controller() != ctx.equippedMonster(ctx.source()).controller() ? f : null;
    }

    private static List<CardInstance> equips(EffectContext ctx, CardInstance m) {
        return ctx.state().allCards().stream()
                .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && Integer.valueOf(m.uid).equals(c.equippedToUid())).toList();
    }

    private static boolean lostVylonEquip(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c != ctx.source() && vylon(c) && ctx.equipControllerWhenItLeftTheField(c) == ctx.controller();
    }

    private static boolean vylonTuner(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().isTuner() && vylon(c) && ctx.canBeSpecialSummoned(c);
    }

    private static boolean monsterEffectActivated(ChainLink l) {
        return l != null && l.source().data.isMonster() && l.effect().type() != EffectType.CARD_ACTIVATION
                && l.source().zone() != ZoneType.SPELL_TRAP_ZONE;
    }

    private static void negateAndDestroy(EffectContext ctx) {
        ChainLink l = ctx.respondingTo();
        if (ctx.negateActivationOnly(l)) ctx.destroyAnywhere(l.source());
    }

    private static boolean otherGishki(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c != ctx.source() && c.isFaceUp() && Filters.isArchetype(c, "Gishki"));
    }

    private static List<CardInstance> gishkiRituals(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL
                && Filters.isArchetype(c, "Gishki") && ctx.ritualAllowed(c)).toList();
    }

    private static List<CardInstance> fieldPool(EffectContext ctx) {
        return ctx.state().allCards().stream()
                .filter(c -> upField(c) && ctx.level(c) > 0 && ctx.canBeTributed(c)).toList();
    }

    /** Un sous-ensemble des monstres face recto a-t-il exactement le Niveau de {@code ritual} (et une zone se libère) ? */
    private static boolean exactSet(EffectContext ctx, CardInstance ritual) {
        List<CardInstance> pool = fieldPool(ctx);
        boolean free = me(ctx).freeMonsterZone() >= 0;
        for (int mask = 1; mask < 1 << pool.size(); mask++) {
            int sum = 0;
            boolean own = false;
            for (int i = 0; i < pool.size(); i++) if ((mask & 1 << i) != 0) {
                sum += ctx.level(pool.get(i));
                own |= pool.get(i).controller() == ctx.controller();
            }
            if (sum == ctx.level(ritual) && (free || own)) return true;
        }
        return false;
    }

    private static List<CardInstance> bigGusto(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && gusto(c) && c.data.monster().hasLevel()
                && ctx.level(c) >= 5 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void search(EffectContext ctx, Predicate<CardInstance> f) {
        List<CardInstance> found = me(ctx).deck().stream().filter(f).toList();
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean otherLavalInGrave(EffectContext ctx) {
        return me(ctx).graveyard().stream().anyMatch(c -> c.data.isMonster() && laval(c) && !Filters.hasName(c, "Laval Volcano Handmaiden"));
    }

    private static boolean fighting(EffectContext ctx) {
        return ctx.state().phase() == Phase.BATTLE && ctx.source().zone() == ZoneType.MONSTER_ZONE
                && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source());
    }

    private static boolean sentToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType type) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == type;
    }

    private static boolean normalOrFlip(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static void add(CardScriptRegistry r, long id, List<EffectDefinition> effects) {
        r.register(new SimpleScript(id, effects));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean upField(CardInstance c) { return up(c); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean equipSpell(CardInstance c) { return c.data.isSpell() && c.data.spellType() == SpellType.EQUIP; }

    private static boolean laval(CardInstance c) { return Filters.isArchetype(c, "Laval"); }

    private static boolean vylon(CardInstance c) { return Filters.isArchetype(c, "Vylon"); }

    private static boolean gusto(CardInstance c) { return Filters.isArchetype(c, "Gusto"); }

    private static boolean steel(CardInstance c) { return c != null && c.data.isMonster() && Filters.isArchetype(c, "Steelswarm"); }
}
