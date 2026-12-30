package com.ygocraft.cards.cros;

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
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Crossed Souls et Starter Deck 2015, lot C : Performapal, Superheavy Samurai et divers. */
final class CrosScriptsC {
    private CrosScriptsC() {}

    private static final String PAL = "Performapal", SAMURAI = "Superheavy Samurai";

    static void register(CardScriptRegistry r) {
        performapals(r);
        samurai(r);
        others(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean is(CardInstance c, String archetype) { return Filters.isArchetype(c, archetype); }

    private static List<CardInstance> monsters(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static List<CardInstance> scales(EffectContext ctx) { return ctx.state().player(ctx.controller()).pendulumScales(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).roomForMonster(0); }

    private static boolean noSpellTrapInGrave(EffectContext ctx) { return grave(ctx).stream().noneMatch(c -> c.data.isSpell() || c.data.isTrap()); }

    /** Cartes « Performapal » face recto que je contrôle (monstres, Magies/Pièges et échelles). */
    private static long palsOnField(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp() && mine(ctx, c) && is(c, PAL)).count();
    }

    /** Attaque directe déclarée par l'adversaire. */
    private static boolean directAttack(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.AttackDeclared && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                && ctx.attackTarget() == null;
    }

    private static Cost banishSelfFromGrave() {
        return Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                ctx -> ctx.banish(ctx.source())));
    }

    // ------------------------------------------------------------------ « Performapal »

    private static void performapals(CardScriptRegistry r) {
        // Performapal Elephammer
        card(r, 340002L,
                rule("free", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> palsOnField(ctx) >= 2),
                rule("lonely", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source()
                        && ctx.state().allCards().stream().noneMatch(o -> o != c && o.zone().isOnField() && o.isFaceUp()
                        && mine(ctx, o) && is(o, PAL))),
                on("sweep", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        .condition(ctx -> !opposingBackRow(ctx).isEmpty())
                        .resolve(ctx -> opposingBackRow(ctx).forEach(ctx::returnToHand)));

        // Performapal Bowhopper
        card(r, 37745740L,
                on("bow_burn", IGNITION).hardOncePerTurn().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> monsters(ctx).stream().filter(c -> is(c, PAL)).toList(), 1,
                                (ctx, chosen) -> {
                                    CardInstance t = chosen.getFirst();
                                    ctx.setCostValue(100 * (t.isFaceUp() ? ctx.level(t) : t.data.monster().level()));
                                    ctx.tribute(t);
                                }))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())),
                on("bow_recover", IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> monsters(ctx).stream().filter(c -> is(c, PAL)).toList(), 1,
                                (ctx, chosen) -> {
                                    ctx.setCostValue(chosen.getFirst().uid);
                                    ctx.tribute(chosen.getFirst());
                                }))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && is(c, PAL) && c.uid != ctx.costValue()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }));

        // Performapal Lizardraw
        card(r, 73130445L,
                on("pend_lizard", IGNITION).hardOncePerTurn().drawsCards()
                        .condition(ctx -> scales(ctx).contains(ctx.source()) && !deck(ctx).isEmpty()
                                && scales(ctx).stream().anyMatch(c -> c != ctx.source() && is(c, PAL) && !Filters.hasName(c, "Performapal Lizardraw")))
                        .resolve(ctx -> {
                            if (scales(ctx).contains(ctx.source()) && ctx.destroy(ctx.source())) ctx.draw(ctx.controller(), 1);
                        }),
                on("lizard_draw", TRIGGER).optional().hardOncePerTurn().drawsCards().allowedInDamageStep()
                        .when(CrosScriptsC::allyLostToOpponent)
                        .condition(ctx -> palMonsters(ctx) > 0 && deck(ctx).size() >= palMonsters(ctx))
                        .resolve(ctx -> ctx.draw(ctx.controller(), palMonsters(ctx))));

        // Performapal Springoose
        card(r, 128454L, on("grave_goose", IGNITION).hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard())
                .cost(banishSelfFromGrave())
                .target(Targeting.exactly(2, (ctx, c) -> scales(ctx).contains(c) && (is(c, PAL) || is(c, "Magician"))
                        || up(c) && mine(ctx, c) && c.isPendulumCard()))
                .resolve(ctx -> {
                    List<CardInstance> t = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (t.size() == 2) t.forEach(ctx::returnToHand);
                }));

        // Performapal Recasting
        card(r, 71705144L, on("activate", CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> !deck(ctx).isEmpty() && !recastable(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> pals = recastable(ctx);
                    if (pals.isEmpty()) return;
                    List<CardInstance> picked = ctx.select("ygocraft.select.shuffle_into_deck", pals, 1, pals.size());
                    picked.forEach(ctx::reveal);
                    int moved = 0;
                    for (CardInstance c : picked) if (ctx.shuffleIntoDeckOf(c, c.owner) != null) moved++;
                    if (moved > 0) ctx.draw(ctx.controller(), moved + 1);
                }));

        // Performapal Pinch Helper
        card(r, 36415522L,
                on("activate", CARD_ACTIVATION),
                on("helper_negate", TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && directAttack(ctx, e))
                        .condition(ctx -> room(ctx) && !helpers(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp() || !ctx.negateAttack()) return;
                            List<CardInstance> found = helpers(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick))) ctx.negateEffects(ctx.state().card(pick.uid));
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("helper_shield", TRIGGER).optional()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.AttackDeclared) || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE
                                    || !ctx.source().isFaceUp()) return false;
                            CardInstance a = ctx.attacker(), d = ctx.attackTarget();
                            return a != null && d != null && a.controller() != d.controller();
                        })
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.canReachGraveyard(ctx.source()),
                                ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            CardInstance a = ctx.attacker(), d = ctx.attackTarget();
                            if (a != null && d != null) ctx.preventBattleDamage(ctx.controller());
                        }));

        // Performapal Thunderhino
        card(r, 70458081L,
                rule("veil", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c != ctx.source() && up(c) && mine(ctx, c) && is(c, PAL)),
                rule("instead", RestrictionKind.BANISH_FROM_GRAVE_TO_GUARD, (ctx, c) -> c.isFaceUp() && mine(ctx, c) && is(c, PAL)
                        && !Filters.hasName(c, "Performapal Thunderhino")));
    }

    private static List<CardInstance> opposingBackRow(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps();
    }

    private static int palMonsters(EffectContext ctx) {
        return (int) monsters(ctx).stream().filter(c -> c.isFaceUp() && is(c, PAL)).count();
    }

    /** « Another face-up monster you control is destroyed by your opponent's attack or card effect ». */
    private static boolean allyLostToOpponent(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || d.uid() == ctx.source().uid || !up(ctx.source())) return false;
        CardInstance c = ctx.departed(d.uid());
        if (c == null || ctx.zoneWhenItLeftTheField(c) != ZoneType.MONSTER_ZONE || !ctx.wasFaceUpWhenItLeftTheField(c)
                || ctx.controllerWhenItLeftTheField(c) != ctx.controller()) return false;
        if (!d.byBattle()) return ctx.removedByOpponentEffect(c);
        CardInstance a = ctx.attacker();
        return a != null && a.uid != d.uid() && a.controller() == ctx.opponent();
    }

    private static List<CardInstance> recastable(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> c != ctx.source() && c.data.isMonster() && is(c, PAL)).toList();
    }

    private static List<CardInstance> helpers(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && is(c, PAL) && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ « Superheavy Samurai »

    private static boolean samuraiUp(EffectContext ctx, CardInstance c) { return up(c) && mine(ctx, c) && is(c, SAMURAI); }

    private static EffectDefinition.Builder equip(String key, ZoneType from) {
        return on(key, IGNITION)
                .condition(ctx -> ctx.source().zone() == from && (from == ZoneType.HAND || ctx.source().isFaceUp())
                        && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && samuraiUp(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (self.zone() != from || from == ZoneType.MONSTER_ZONE && !self.isFaceUp()) return;
                    if (!ctx.isStillValidTarget(t) || !samuraiUp(ctx, t) || !ctx.equipMonster(self, t)) ctx.sendToGraveyard(self);
                });
    }

    /** Mon monstre « Superheavy Samurai » en Défense qui combat un monstre adverse, ou null. */
    private static CardInstance defendingSamurai(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (a == null || d == null) return null;
        CardInstance m = mine(ctx, a) ? a : d;
        CardInstance o = m == a ? d : a;
        return samuraiUp(ctx, m) && m.position().isDefense() && !mine(ctx, o) ? m : null;
    }

    private static List<CardInstance> battleballSynchros(EffectContext ctx, int level) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                        && is(c, SAMURAI) && c.data.monster().level() == level && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static void samurai(CardScriptRegistry r) {
        // Superheavy Samurai Big Waraji
        card(r, 36523152L,
                on("procedure", CONTINUOUS).handSpecialSummon(CrosScriptsC::noSpellTrapInGrave),
                on("waraji_lock", CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (x, c) -> !is(c, SAMURAI));
                })),
                rule("double", RestrictionKind.DOUBLE_TRIBUTE, (ctx, summoned) -> ctx.race(summoned) == MonsterRace.MACHINE));

        // Superheavy Samurai Gigagloves
        card(r, 62017867L,
                on("glove_sort", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> noSpellTrapInGrave(ctx) && deck(ctx).size() >= 5)
                        .resolve(ctx -> {
                            if (deck(ctx).size() < 5) return;
                            List<CardInstance> top = List.copyOf(deck(ctx).subList(0, 5));
                            ctx.reorderDeckTop(ctx.controller(), ctx.select("ygocraft.select.order_top", top, 5, 5));
                        }),
                on("grave_gloves", TRIGGER).optional()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && directAttack(ctx, e))
                        .condition(ctx -> !deck(ctx).isEmpty())
                        .cost(banishSelfFromGrave())
                        .resolve(ctx -> {
                            if (deck(ctx).isEmpty()) return;
                            CardInstance top = ctx.excavate(ctx.controller(), 1).getFirst();
                            CardInstance a = ctx.attacker();
                            if (is(top, SAMURAI) && ctx.addable(top)) {
                                ctx.returnToHand(top);
                                if (top.zone() == ZoneType.HAND) {
                                    if (a != null && up(a)) ctx.setFinalAtk(a, 0);
                                    return;
                                }
                            }
                            ctx.sendToGraveyard(top);
                        }));

        // Superheavy Samurai Battleball
        card(r, 9402966L, on("ball", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && noSpellTrapInGrave(ctx)
                        && monsters(ctx).stream().allMatch(c -> c.isFaceUp() && is(c, SAMURAI)))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.level(c) > 0
                        && !battleballSynchros(ctx, ctx.source().data.monster().level() + c.data.monster().level()).isEmpty()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source(), t = ctx.target(0);
                    if (!up(self) || !ctx.isStillValidTarget(t) || !up(t)) return;
                    ctx.sendToGraveyard(self);
                    ctx.sendToGraveyard(t);
                    if (self.zone() != ZoneType.GRAVEYARD || t.zone() != ZoneType.GRAVEYARD) return;
                    List<CardInstance> found = battleballSynchros(ctx, self.data.monster().level() + t.data.monster().level());
                    if (found.isEmpty()) return;
                    CardInstance s = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummonTreatedAsSynchro(s, ctx.choosePosition(s));
                }));

        // Superheavy Samurai Soulbuster Gauntlet
        card(r, 35800511L,
                equip("equip_hand", ZoneType.HAND).fromHand(),
                equip("equip_field", ZoneType.MONSTER_ZONE),
                on("gauntlet_def", CONTINUOUS).aura(new com.ygocraft.engine.effect.EffectParts.StatAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), 0, 400)),
                on("gauntlet_double", QUICK).allowedInDamageStep().fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().battleStep() == BattleStep.DAMAGE
                                && ctx.state().damageTiming() != DamageStepTiming.AFTER_CALCULATION
                                && ctx.state().damageTiming() != DamageStepTiming.DESTRUCTION_PENDING
                                && ctx.state().damageTiming() != DamageStepTiming.END
                                && noSpellTrapInGrave(ctx) && defendingSamurai(ctx) != null)
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.canReachGraveyard(ctx.source()),
                                ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            CardInstance m = defendingSamurai(ctx);
                            if (m != null) ctx.setFinalDefThisTurn(m, 2 * ctx.originalDef(m));
                        }));
    }

    // ------------------------------------------------------------------ divers

    private static void others(CardScriptRegistry r) {
        // D/D/D Dragon King Pendragon
        card(r, 56619314L,
                on("pendragon_summon", IGNITION).specialSummons().fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.chooseSet("ygocraft.select.tribute_cost", CrosScriptsC::pendragonFodder, 2,
                                ctx -> pendragonPairExists(ctx), (ctx, chosen) -> pendragonPair(ctx, chosen) && roomAfter(ctx, chosen),
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.HAND && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                on("pendragon_rage", IGNITION).oncePerTurn().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()) && !hand(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> hand(ctx), 1, (ctx, chosen) -> ctx.discard(chosen.getFirst())))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            ctx.modifyStatsUntil(self, 500, 0, EffectContext.Until.END_OF_TURN);
                            List<CardInstance> back = ctx.state().allCards().stream().filter(c -> c.zone().isOnField()
                                    && (c.zone() != ZoneType.MONSTER_ZONE || c.isTrapMonster())).toList();
                            if (!back.isEmpty()) ctx.select("ygocraft.select.destroy", back, 0, 1).forEach(ctx::destroy);
                        }));

        // Odd-Eyes Saber Dragon
        card(r, 19221310L,
                on("saber_summon", IGNITION).specialSummons().fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.chooseSet("ygocraft.select.tribute_cost",
                                ctx -> monsters(ctx).stream().filter(c -> ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.LIGHT)).toList(), 1,
                                ctx -> monsters(ctx).stream().anyMatch(c -> ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.LIGHT)
                                        && !oddEyes(ctx, List.of(c)).isEmpty()),
                                (ctx, chosen) -> !oddEyes(ctx, chosen).isEmpty(),
                                (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            List<CardInstance> found = oddEyes(ctx, List.of());
                            if (found.isEmpty() || self.zone() != ZoneType.HAND) return;
                            CardInstance d = ctx.select("ygocraft.select.send_cost", found, 1, 1).getFirst();
                            boolean fromDeck = d.zone() == ZoneType.DECK;
                            ctx.sendToGraveyard(d);
                            boolean sent = d.zone() == ZoneType.GRAVEYARD;
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                            if (sent && ctx.canBeSpecialSummoned(self)) ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                on("saber_slash", TRIGGER).optional().allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == ctx.source().uid || !up(ctx.source())
                                    || ctx.attacker() != ctx.source() && ctx.attackTarget() != ctx.source()) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.zone() == ZoneType.GRAVEYARD;
                        })
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().player(ctx.opponent()).monsters();
                            if (!all.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", all, 1, 1).getFirst());
                        }));

        // Putrid Pudding Body Buddies
        card(r, 85101097L,
                rule("no_fusion", RestrictionKind.CANNOT_BE_FUSION_MATERIAL, Filters.self()),
                rule("no_synchro", RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, Filters.self()),
                rule("no_xyz", RestrictionKind.CANNOT_BE_XYZ_MATERIAL, Filters.self()),
                rule("no_tribute", RestrictionKind.CANNOT_BE_TRIBUTED, Filters.self()),
                rule("no_tribute_effect", RestrictionKind.CANNOT_BE_TRIBUTED_BY_EFFECTS, Filters.self()),
                on("pudding_give", TRIGGER).optional().destroysTargets()
                        .when((ctx, e) -> myPhase(ctx, e, Phase.END) && up(ctx.source()))
                        // EDOPro : le contrôle doit pouvoir changer
                        .condition(ctx -> ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> scales(ctx).contains(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.destroy(t)) return;
                            if (up(ctx.source()) && mine(ctx, ctx.source())) ctx.giveControl(ctx.source(), ctx.opponent());
                        }),
                on("pudding_rot", TRIGGER).inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> myPhase(ctx, e, Phase.STANDBY) && up(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controller(), 300)));

        // Lose 1 Turn
        com.ygocraft.engine.effect.EffectParts.Condition noneSpecial = ctx -> monsters(ctx).stream().noneMatch(ctx::wasSpecialSummoned);
        card(r, 24348804L,
                on("activate", CARD_ACTIVATION).condition(noneSpecial),
                // activée en réponse à une Invocation Spéciale : « vous pouvez aussi les mettre en Défense » (EDOPro : target1)
                on("activate_down", CARD_ACTIVATION).condition(ctx -> noneSpecial.test(ctx) && !summonedInAttack(ctx).isEmpty())
                        .target(turnDownTargets())
                        .resolve(CrosScriptsC::turnDown),
                rule("numb", RestrictionKind.NEGATES_EFFECTS, (ctx, c) -> up(c) && specialThisTurn(ctx, c)),
                on("turn_down", TRIGGER)
                        .when((ctx, e) -> ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && toTurnDown(ctx, e) != null)
                        .target(turnDownTargets())
                        .resolve(CrosScriptsC::turnDown));

        // Doomdog Octhros
        card(r, 58616392L, on("howl", TRIGGER).hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    List<CardInstance> found = deck(ctx).stream().filter(c -> c.data.isMonster() && c.data.monster().level() == 8
                            && c.data.monster().race() == MonsterRace.FIEND && ctx.addable(c)).toList();
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.returnToHand(c);
                    ctx.reveal(c);
                    ctx.shuffleDeck(ctx.controller());
                }));
    }

    private static List<CardInstance> pendragonFodder(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>(monsters(ctx));
        for (CardInstance c : hand(ctx)) if (c != ctx.source() && c.data.isMonster()) all.add(c);
        return all.stream().filter(c -> ctx.race(c) == MonsterRace.DRAGON || ctx.race(c) == MonsterRace.FIEND).toList();
    }

    /** 1 Dragon et 1 AUTRE Démon. */
    private static boolean pendragonPair(EffectContext ctx, List<CardInstance> two) {
        if (two.size() != 2) return false;
        CardInstance a = two.get(0), b = two.get(1);
        return ctx.race(a) == MonsterRace.DRAGON && ctx.race(b) == MonsterRace.FIEND
                || ctx.race(b) == MonsterRace.DRAGON && ctx.race(a) == MonsterRace.FIEND;
    }

    private static boolean roomAfter(EffectContext ctx, List<CardInstance> gone) {
        return ctx.state().player(ctx.controller()).roomForMonster((int) gone.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).count());
    }

    private static boolean pendragonPairExists(EffectContext ctx) {
        List<CardInstance> all = pendragonFodder(ctx).stream().filter(ctx::canBeTributed).toList();
        for (CardInstance a : all)
            for (CardInstance b : all)
                if (a != b && pendragonPair(ctx, List.of(a, b)) && roomAfter(ctx, List.of(a, b))) return true;
        return false;
    }

    /** « Odd-Eyes Dragon » envoyables : main, Deck ou Terrain, hors {@code gone}. */
    private static List<CardInstance> oddEyes(EffectContext ctx, List<CardInstance> gone) {
        List<CardInstance> all = new ArrayList<>(hand(ctx));
        if (!ctx.isRuleActive(RestrictionKind.NO_DECK_TO_GRAVEYARD)) all.addAll(deck(ctx));
        all.addAll(ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp() && mine(ctx, c)).toList());
        return all.stream().filter(c -> !gone.contains(c) && Filters.hasName(c, "Odd-Eyes Dragon")).toList();
    }

    private static boolean myPhase(EffectContext ctx, DuelEvent e, Phase phase) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == phase && ctx.state().turnPlayer() == ctx.controller();
    }

    private static boolean specialThisTurn(EffectContext ctx, CardInstance c) {
        SummonType t = ctx.summonTypeThisTurn(c);
        return t != null && t != SummonType.NORMAL && t != SummonType.TRIBUTE && t != SummonType.FLIP;
    }

    private static List<CardInstance> summonedInAttack(EffectContext ctx) {
        return ctx.triggerEvents().stream().map(e -> toTurnDown(ctx, e)).filter(java.util.Objects::nonNull).distinct().toList();
    }

    /** Toutes les cibles : chaque monstre à Effet qui vient d'arriver en Attaque. */
    private static Targeting turnDownTargets() {
        return Targeting.upTo(7, (ctx, c) -> summonedInAttack(ctx).contains(c))
                .withSetRule((ctx, chosen) -> chosen.size() == summonedInAttack(ctx).size());
    }

    private static void turnDown(EffectContext ctx) {
        if (!ctx.source().isFaceUp()) return;
        for (CardInstance c : ctx.targets())
            if (ctx.isStillValidTarget(c) && up(c) && c.position().isAttack()) ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE);
    }

    /** Monstre à Effet que cet événement vient d'Invoquer Spécialement en Position d'Attaque, sinon null. */
    private static CardInstance toTurnDown(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE
                || s.type() == SummonType.FLIP) return null;
        CardInstance c = ctx.state().card(s.uid());
        return c != null && up(c) && c.position().isAttack() && !c.data.monster().isLink() && ctx.isEffectMonster(c) ? c : null;
    }
}
