package com.ygocraft.cards.lval;

import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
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
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Legacy of the Valiant, lot D (avec ses produits spéciaux). */
final class LvalScriptsD {
    private LvalScriptsD() {}

    private static final String CD = "Cyber Dragon";

    static void register(CardScriptRegistry r) {
        cyber(r);
        others(r);
        xyz(r);
    }

    private static void cyber(CardScriptRegistry r) {
        // Cyber Dragon Core — Invocation Normale : Magie/Piège « Cyber » du Deck ; au Cimetière : bannir, « Cyber Dragon » du Deck.
        add(r, 23893227L,
                on("grave_core#search", EffectType.TRIGGER).hardOncePerTurn()
                        .when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        .resolve(ctx -> search(ctx, c -> (c.data.isSpell() || c.data.isTrap()) && Filters.isArchetype(c, "Cyber"))),
                on("grave_core#grave", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> me(ctx).monsters().isEmpty() && !ctx.state().player(ctx.opponent()).monsters().isEmpty()
                                && room(ctx) && !cyberDragons(ctx).isEmpty())
                        .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> {
                            var found = cyberDragons(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Cyber Dragon Drei — tous vos « Cyber Dragon » deviennent Niveau 5 ; banni : 1 « Cyber Dragon » indestructible.
        add(r, 59281922L,
                on("levels", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        .condition(ctx -> !namedMonsters(ctx).isEmpty())
                        .cost(Cost.of(ctx -> !ctx.specialSummonedOtherRaceThisTurn(ctx.controller(), MonsterRace.MACHINE),
                                ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                        (c2, c) -> c.data.isMonster() && c2.race(c) != MonsterRace.MACHINE)))
                        .resolve(ctx -> namedMonsters(ctx).forEach(c -> ctx.setCardCounter(c, EffectContext.LEVEL_COUNTER,
                                ctx.cardCounter(c, EffectContext.LEVEL_COUNTER) + 5 - ctx.level(c)))),
                on("guard", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.to() == ZoneType.BANISHED && ctx.source().isFaceUp())
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && Filters.hasName(c, CD)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            EffectParts.CardFilter it = (c2, c) -> c.uid == uid && c.incarnation() == life;
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, it);
                        }));

        // Cyber Repair Plant — 1 des 2 effets, ou les 2 (3+ « Cyber Dragon » au Cimetière à l'activation).
        add(r, 86686671L,
                on("repair#search", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> dragonsInGrave(ctx) >= 1 && !lightMachines(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, c -> lightMachine(ctx, c))),
                on("repair#shuffle", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> dragonsInGrave(ctx) >= 1)
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && lightMachine(ctx, c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.shuffleIntoDeckOf(ctx.target(0), ctx.controller()); }),
                on("repair#both", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> dragonsInGrave(ctx) >= 3 && !lightMachines(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && lightMachine(ctx, c)))
                        .resolve(ctx -> {
                            boolean added = search(ctx, c -> lightMachine(ctx, c));
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            if (added) ctx.then();
                            ctx.shuffleIntoDeckOf(t, ctx.controller());
                        }));

        // Cyber Network
        add(r, 12670770L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("activate_banish", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> dragonOnField(ctx) && !lightMachines(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField()) return;
                            ctx.markUsedThisTurn("net");
                            banishFromDeck(ctx);
                        }),
                on("banish", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && !ctx.usedThisTurn("net")
                                && dragonOnField(ctx) && !lightMachines(ctx).isEmpty())
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) banishFromDeck(ctx); }),
                on("timer", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.step() == null && p.timing() == null
                            && ctx.state().turnPlayer() == ctx.controller() && me.zone().isOnField() && me.isFaceUp()) {
                        int n = ctx.cardCounter(me, "net_standby") + 1;
                        ctx.setCardCounter(me, "net_standby", n);
                        if (n == 3) ctx.destroy(me);
                    }
                }),
                on("crash", EffectType.TRIGGER).specialSummons().allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .cost(Cost.of(ctx -> !ctx.battlePhaseThisTurn(), EffectContext::noBattlePhaseThisTurn))
                        .resolve(ctx -> {
                            List<CardInstance> back = me(ctx).banished().stream()
                                    .filter(c -> c.isFaceUp() && lightMachine(ctx, c) && ctx.canBeSpecialSummoned(c)).toList();
                            int free = 5 - me(ctx).monsters().size();
                            if (back.isEmpty() || free <= 0 || me(ctx).freeMonsterZone() < 0) return;
                            if (back.size() > free) back = ctx.select("ygocraft.select.special_summon", back, free, free);
                            List<BattlePosition> positions = back.stream().map(ctx::choosePosition).toList();
                            boolean any = false;
                            for (int i = 0; i < back.size(); i++) {
                                CardInstance c = back.get(i);
                                if (ctx.specialSummon(c, ctx.controller(), positions.get(i))) {
                                    ctx.forbidActivation(c);
                                    any = true;
                                }
                            }
                            if (!any) return;
                            List<CardInstance> spellTraps = new ArrayList<>(me(ctx).spellTraps());
                            if (me(ctx).fieldZone() != null) spellTraps.add(me(ctx).fieldZone());
                            ctx.destroyAll(spellTraps);
                        }));

        // Cyber Dragon Nova
        add(r, 58069384L,
                on("revive", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && room(ctx))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && Filters.hasName(c, CD) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }),
                on("boost", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost", LvalScriptsD::novaFodder, 1, (ctx, l) -> ctx.banish(l.getFirst())))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 2100, 0, EffectContext.Until.END_OF_TURN);
                        }),
                on("legacy", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> leftToMyGrave(ctx, e) && ctx.sentToGraveyardByOpponentThisTurn(ctx.source())
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                        .condition(ctx -> !machineFusions(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = machineFusions(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummonFromExtra(c, ctx.choosePosition(c));
                        }));
    }

    private static void others(CardScriptRegistry r) {
        // Xyz Avenger
        add(r, 86062400L,
                on("immune", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_XYZ_MONSTERS, Filters.self()),
                on("vengeance", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> destroyedByBattle(ctx, e) && xyzKiller(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance killer = xyzKiller(ctx);
                            if (killer == null) return;
                            int rank = killer.data.monster().rank(), foe = ctx.opponent();
                            List<CardInstance> extra = List.copyOf(ctx.state().player(foe).extraDeck());
                            if (extra.isEmpty()) return;
                            if (rank <= 3) ctx.sendToGraveyard(ctx.select(foe, "ygocraft.select.send_to_graveyard", extra, 1, 1).getFirst());
                            else if (rank == 4) ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", extra, 1, 1).getFirst());
                            else {
                                int n = Math.min(rank, extra.size());
                                (n == extra.size() ? extra : ctx.select(foe, "ygocraft.select.send_to_graveyard", extra, n, n))
                                        .forEach(ctx::sendToGraveyard);
                            }
                        }));

        // Nikitama — Spirit ; Invocation Normale d'un Spirit en plus ; envoyé au Cimetière : pioche 1.
        var nikitama = com.ygocraft.cards.lod.LodScripts.spirit(
                on("guest", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    boolean me = e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                            && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP)
                            || e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null
                            && !p.from().isFaceUp() && p.position().isFaceUp();
                    String once = "nikitama:" + ctx.state().turnNumber() + ":" + ctx.controller();   // 1 seul gain par tour et par joueur
                    if (me && !ctx.usedOncePerDuel(once)) {
                        ctx.markUsedOncePerDuel(once);
                        ctx.allowExtraNormalSummon(c -> c.data.isMonster() && c.data.monster().has(MonsterAbility.SPIRIT));
                    }
                }).build(),
                on("farewell", EffectType.TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> spiritControlled(ctx))
                        .resolve(ctx -> { if (spiritControlled(ctx)) ctx.draw(ctx.controller(), 1); }).build());
        r.register(new SimpleScript(24701235L, nikitama));

        // Ancient Pixie Dragon
        add(r, 4179255L,
                on("watch", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a) {
                        CardInstance c = ctx.state().card(a.uid());
                        boolean field = ctx.isSpellCardActivation(a) && c != null && c.data.isSpell() && c.data.spellType() == SpellType.FIELD
                                && ctx.state().turnPlayer() == ctx.controller();
                        ctx.setCardCounter(ctx.source(), "pixie_link_" + a.number(), field ? 1 : 0);
                    }
                }),
                on("sip", EffectType.TRIGGER).hardOncePerTurn().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.ChainLinkResolved res && !res.fizzled() && monsterUp(ctx.source())
                                && ctx.cardCounter(ctx.source(), "pixie_link_" + res.number()) == 1)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)),
                on("pierce", EffectType.IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()) && fieldSpellUp(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.position() == BattlePosition.FACE_UP_ATTACK))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.position() == BattlePosition.FACE_UP_ATTACK && fieldSpellUp(ctx)) ctx.destroy(t);
                        }));

        // Sirenorca
        add(r, 50074392L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx ->
                        controls(ctx, MonsterRace.FISH) && controls(ctx, MonsterRace.WINGED_BEAST)),
                on("song", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.summonedByOwnProcedure(ctx.source()))
                        .condition(ctx -> !leveled(ctx).isEmpty())
                        .cost(Cost.declaring(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                                        (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == c2.controller()
                                                && !c2.hasAttribute(c, Attribute.WATER))),
                                "ygocraft.select.level_3to5",
                                ctx -> List.of("ygocraft.option.level_3", "ygocraft.option.level_4", "ygocraft.option.level_5")))
                        .resolve(ctx -> {
                            int level = 3 + ctx.costValue();
                            leveled(ctx).forEach(c -> ctx.setCardCounter(c, EffectContext.LEVEL_COUNTER,
                                    ctx.cardCounter(c, EffectContext.LEVEL_COUNTER) + level - ctx.level(c)));
                        }));

        // Gorgonic Golem
        add(r, 37984162L,
                on("stone", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> destroyedByBattle(ctx, e) && killer(ctx) != null)
                        .resolve(ctx -> { CardInstance k = killer(ctx); if (k != null && k.isFaceUp()) ctx.setFinalAtk(k, 0); }),
                on("grave_petrify", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .restriction(RestrictionKind.TARGETS_CANNOT_RESPOND, (ctx, c) -> false)
                        .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                                && !c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || t.isFaceUp()) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }));

        // Silent Wobby
        add(r, 71015787L,
                on("drift", EffectType.IGNITION).fromHand().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.HAND || ctx.state().player(ctx.opponent()).freeMonsterZone() < 0) return;
                            if (ctx.specialSummon(me, ctx.opponent(), ctx.choosePosition(me)))
                                ctx.setCardCounter(me, "wobby", me.incarnation() + 1);
                        }),
                on("gift", EffectType.TRIGGER).hardOncePerTurn().drawsCards().recoversLp((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()
                                && ctx.cardCounter(ctx.source(), "wobby") == ctx.source().incarnation() + 1)
                        .resolve(ctx -> {
                            int before = me(ctx).hand().size();
                            ctx.draw(ctx.controller(), 1);
                            if (me(ctx).hand().size() > before) ctx.gainLifePoints(ctx.opponent(), 2000);
                        }),
                on("small_hand", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROLLER_HAND_LIMIT_THREE, (ctx, c) -> false));

        // Chirubimé, Princess of Autumn Leaves
        add(r, 87294988L,
                on("shelter", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c != ctx.source()
                        && monsterUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.PLANT),
                on("seedling", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> leftToMyGrave(ctx, e) && (ctx.sentToGraveyardByOpponentThisTurn(ctx.source())
                                || ctx.destroyedBy(ctx.source()) == ctx.opponent()))
                        .condition(ctx -> room(ctx) && !plants(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = plants(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Beelze of the Diabolic Dragons
        add(r, 34408491L,
                on("unbreakable", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                on("unbreakable_effect", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, Filters.self()),
                on("feed", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> monsterUp(ctx.source()) && damage(ctx, e) > 0)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream().mapToInt(e -> damage(ctx, e)).sum())))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStats(ctx.source(), ctx.costValue(), 0); }));

        // Xyz Override — le paiement de remplacement est dans Cost.detach (le moteur lit ce texte sur la carte).
        add(r, 32999573L, on("activate", EffectType.CARD_ACTIVATION));

        // Big Belly Knight
        add(r, 32696942L,
                on("belch", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.OVERLAY
                                && m.to() == ZoneType.GRAVEYARD && ctx.sentAsCostBy(ctx.source()) != null
                                && ctx.sentAsCostBy(ctx.source()).isMonster())
                        .condition(ctx -> room(ctx) && !smallInHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = smallInHand(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Leo, the Keeper of the Sacred Tree
        add(r, 8561192L, on("aloof", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT,
                (ctx, c) -> c == ctx.source() && !(ctx.state().turnPlayer() == ctx.controller() && ctx.state().phase() == Phase.MAIN2)));

        // Ghost of a Grudge
        add(r, 67113830L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().player(ctx.opponent()).graveyard().size() >= 8 && !grudged(ctx).isEmpty())
                .resolve(ctx -> grudged(ctx).forEach(c -> ctx.setFinalAtk(c, 0))));
    }

    private static void xyz(CardScriptRegistry r) {
        // Number C88: Gimmick Puppet Disaster Leo — Invocation par « Rank-Up-Magic » seulement : règle lue dans le texte par le moteur.
        add(r, 6165656L,
                on("only_rum", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("aloof", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED, Filters.self()),
                on("roar", EffectType.IGNITION).oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)),
                on("disaster", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && monsterUp(ctx.source())
                            && ctx.state().turnPlayer() == ctx.controller() && ctx.overlayCount(ctx.source()) == 0
                            && ctx.state().player(ctx.opponent()).lifePoints() <= 2000)
                        ctx.decideDuel(ctx.controller(), "disaster_leo");
                })));

        // Number C15: Gimmick Puppet Giant Hunter
        add(r, 33776843L, on("hunt", EffectType.IGNITION).oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    boolean monster = t.zone() == ZoneType.MONSTER_ZONE;
                    int atk = monster ? Math.max(0, ctx.originalAtk(t)) : 0;
                    if (!ctx.destroy(t) || atk <= 0) return;
                    ctx.inflictDamage(ctx.opponent(), atk);
                }));
    }

    // ---- aides ----

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean summoned(EffectContext ctx, DuelEvent e, SummonType first, SummonType second) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && (s.type() == first || s.type() == second);
    }

    /** Ajoute 1 carte du Deck à la main ; true si une carte a été ajoutée. */
    private static boolean search(EffectContext ctx, java.util.function.Predicate<CardInstance> which) {
        List<CardInstance> found = me(ctx).deck().stream().filter(c -> which.test(c) && ctx.addable(c)).toList();
        if (found.isEmpty()) return false;
        ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
        return true;
    }

    private static List<CardInstance> cyberDragons(EffectContext ctx) {
        return me(ctx).deck().stream()
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, CD) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> namedMonsters(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && Filters.hasName(c, CD)).toList();
    }

    private static long dragonsInGrave(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> Filters.hasName(c, CD)).count();
    }

    private static boolean lightMachine(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.race(c) == MonsterRace.MACHINE;
    }

    private static List<CardInstance> lightMachines(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> lightMachine(ctx, c)).toList();
    }

    private static boolean dragonOnField(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, CD));
    }

    private static void banishFromDeck(EffectContext ctx) {
        var found = lightMachines(ctx);
        if (found.isEmpty()) return;
        ctx.banish(ctx.select("ygocraft.select.banish_cost", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static List<CardInstance> novaFodder(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).hand());
        out.addAll(me(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList());
        out.removeIf(c -> !Filters.hasName(c, CD));
        return out;
    }

    private static List<CardInstance> machineFusions(EffectContext ctx) {
        // depuis l'Extra Deck, sans Invocation Fusion : sauf « Must be Special Summoned … » (Chimeratech Fortress) ou « Fusion Summoned »
        return room(ctx) ? me(ctx).extraDeck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION && ctx.race(c) == MonsterRace.MACHINE
                && !c.data.text().contains("Must be ") && !c.data.text().contains("annot be Special Summoned")).toList() : List.of();
    }

    private static boolean leftToMyGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && myGrave(ctx, ctx.source());
    }

    private static boolean destroyedByBattle(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** Le monstre (encore sur le Terrain) qui a détruit la source au combat. */
    private static CardInstance killer(EffectContext ctx) {
        return ctx.state().monstersOnField().stream()
                .filter(m -> ctx.destroyedByBattleThisTurn(m).contains(ctx.source())).findFirst().orElse(null);
    }

    private static CardInstance xyzKiller(EffectContext ctx) {
        CardInstance k = killer(ctx);
        return k != null && k.isFaceUp() && k.data.monster().isXyz() ? k : null;
    }

    private static boolean spiritControlled(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && c.data.monster().has(MonsterAbility.SPIRIT));
    }

    private static boolean fieldSpellUp(EffectContext ctx) {
        for (int p = 0; p < 2; p++) {
            CardInstance f = ctx.state().player(p).fieldZone();
            if (f != null && f.isFaceUp()) return true;
        }
        return false;
    }

    private static boolean controls(EffectContext ctx, MonsterRace race) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.race(c) == race);
    }

    private static List<CardInstance> leveled(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.level(c) > 0).toList();
    }

    private static List<CardInstance> plants(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT
                && !Filters.hasName(c, "Chirubimé, Princess of Autumn Leaves") && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Dommages de ce fait pour Beelze : combat impliquant cette carte, ou effet d'une carte adverse. */
    private static int damage(EffectContext ctx, DuelEvent e) {
        int self = ctx.source().uid;
        if (e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller() && (b.sourceUid() == self || b.victimUid() == self))
            return b.amount();
        if (e instanceof DuelEvent.EffectDamage d && d.player() == ctx.controller()) {
            CardInstance src = ctx.state().card(d.sourceUid());
            if (src != null && src.controller() != ctx.controller()) return d.amount();
        }
        return 0;
    }

    private static List<CardInstance> smallInHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.levelAtMost(c, 3) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> grudged(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) > 0).toList();
    }
}
