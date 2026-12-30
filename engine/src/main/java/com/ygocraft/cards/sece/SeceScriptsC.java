package com.ygocraft.cards.sece;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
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
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Secrets of Eternity, lot C (avec les cartes SDHS, PGL2 et JUMP du même lot). */
final class SeceScriptsC {
    private SeceScriptsC() {}

    private static final String EQUIPPED_BY_OWN = "explossum", MORPH = "Morphtronic";

    static void register(CardScriptRegistry r) {
        heroes(r);
        others(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter filter) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, filter).build();
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean onFieldUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean is(CardInstance c, String archetype) { return Filters.isArchetype(c, archetype); }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        return me(ctx).deck().stream().filter(p).toList();
    }

    /** « add 1 … from your Deck to your hand » : choix, ajout, mélange. */
    private static void search(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.add_to_hand", options, 1, 1).getFirst();
        ctx.reveal(c);
        ctx.returnToHand(c);
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean changeSpell(CardInstance c) {
        return c.data.isSpell() && c.data.spellType() == SpellType.QUICK_PLAY && is(c, "Change");
    }

    private static EffectDefinition onlyMaskChange() {
        return rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false);
    }

    /** « Masked HERO » de l'Extra Deck acceptant l'Invocation « Mask Change ». */
    private static List<CardInstance> masked(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.isMonster() && is(c, "Masked HERO") && p.test(c)).toList();
    }

    private static void maskSummon(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty()) return;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        ctx.specialSummonProperly(m, ctx.controller(), ctx.choosePosition(m));
    }

    /** Attribut et Niveau sur le Terrain (d'origine si face verso). */
    private static Attribute maskAttribute(EffectContext ctx, CardInstance c) {
        return c.isFaceUp() ? ctx.attribute(c) : c.data.monster().attribute();
    }

    private static int maskLevel(EffectContext ctx, CardInstance c) {
        return c.isFaceUp() ? ctx.level(c) : c.data.monster().level();
    }

    private static List<CardInstance> higherMasked(EffectContext ctx, Attribute a, int level) {
        return masked(ctx, c -> c.data.monster().attribute() == a && c.data.monster().level() > level);
    }

    private static List<CardInstance> sameLevelMasked(EffectContext ctx, CardInstance t) {
        int level = t.data.monster().level();
        String name = t.data.name();
        return masked(ctx, c -> c.data.monster().level() == level && !c.data.name().equals(name));
    }

    /** Ce monstre a détruit au combat un monstre adverse, arrivé au Cimetière. */
    private static boolean killedToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent());
    }

    private static void heroes(CardScriptRegistry r) {
        // Elemental HERO Shadow Mist (un seul des deux effets par tour : préfixe « mist# » commun)
        r.register(SimpleScript.of(50720316L,
                on("mist#sp", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> !deck(ctx, SeceScriptsC::changeSpell).isEmpty())
                        .resolve(ctx -> search(ctx, deck(ctx, SeceScriptsC::changeSpell))).build(),
                on("mist#gy", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !otherHeroes(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, otherHeroes(ctx))).build()));

        // Mask Change II
        r.register(SimpleScript.of(93600443L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .cost(MfcScripts.discardOne())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.monster().hasLevel()
                        && !higherMasked(ctx, ctx.attribute(c), ctx.level(c)).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.MONSTER_ZONE) return;
                    Attribute a = maskAttribute(ctx, t);
                    int level = maskLevel(ctx, t), uid = t.uid;
                    ctx.sendToGraveyard(t);
                    CardInstance after = ctx.state().card(uid);
                    if (after != null && after.zone() == ZoneType.MONSTER_ZONE) return;       // pas parti par cet effet
                    ctx.then();
                    ctx.andThen(next -> maskSummon(next, higherMasked(next, a, level)));
                }).build()));

        // Form Change
        r.register(SimpleScript.of(84536654L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.isExtraDeck()
                        && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION && is(c, "HERO")
                        && !sameLevelMasked(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.MONSTER_ZONE) return;
                    int uid = t.uid, level = t.data.monster().level();
                    String name = t.data.name();
                    ctx.shuffleIntoDeckOf(t, t.owner);
                    CardInstance after = ctx.state().card(uid);
                    if (after != null && after.zone() == ZoneType.MONSTER_ZONE) return;       // pas retourné à l'Extra Deck
                    ctx.then();
                    ctx.andThen(next -> maskSummon(next,
                            masked(next, c -> c.data.monster().level() == level && !c.data.name().equals(name))));
                }).build()));

        // Mask Charge
        r.register(SimpleScript.of(87819421L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.oneEach(
                        (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && is(c, "HERO"),
                        (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && changeSpell(c)))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand))
                .build()));

        // Contrast HERO Chaos
        r.register(SimpleScript.of(23204029L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                rule("light", RestrictionKind.ALSO_LIGHT, Filters.self()),
                on("chaos", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> onFieldUp(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !onFieldUp(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c.uid == uid && c.incarnation() == life);
                        }).build()));

        // Masked HERO Koga
        r.register(SimpleScript.of(50608164L, onlyMaskChange(),
                on("koga_atk", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 500 * foe(ctx).monsters().size(), ctx -> 0).build(),
                on("koga", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish",
                                ctx -> !ctx.canBanish() || !ctx.canBanishFromGraveyard() ? List.<CardInstance>of()
                                        : me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && is(c, "HERO")).toList(), 1,
                                (ctx, one) -> {
                                    ctx.setCostValue(Math.max(0, one.getFirst().data.monster().atk()));
                                    ctx.banish(one.getFirst());
                                }))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t))
                                ctx.modifyStatsUntil(t, -ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                        }).build()));

        // Masked HERO Divine Wind
        r.register(SimpleScript.of(22093873L, onlyMaskChange(),
                rule("wall", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("lone", RestrictionKind.OPPONENT_ONE_ATTACKER, Filters.self()),
                on("draw", EffectType.TRIGGER).optional().allowedInDamageStep().drawsCards()
                        .when(SeceScriptsC::killedToGrave)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // Masked HERO Dark Law
        r.register(SimpleScript.of(58481572L, onlyMaskChange(),
                rule("banish", RestrictionKind.BANISH_INSTEAD, (ctx, c) -> c.owner == ctx.opponent()),
                on("law", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> {
                            if (ctx.state().phase() == Phase.DRAW || ctx.state().battleStep() == BattleStep.DAMAGE
                                    || !(e instanceof DuelEvent.CardDrawn || e instanceof DuelEvent.CardMoved m
                                    && m.from() == ZoneType.DECK && m.to() == ZoneType.HAND)) return false;
                            CardInstance c = ctx.state().card(e instanceof DuelEvent.CardDrawn d ? d.uid() : ((DuelEvent.CardMoved) e).uid());
                            return c != null && c.owner == ctx.opponent() && up(ctx.source());
                        })
                        .condition(ctx -> !foe(ctx).hand().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = foe(ctx).hand();
                            if (!hand.isEmpty()) ctx.banish(hand.get(ctx.randomIndex(hand.size())));
                        }).build()));

        // Elemental HERO Core
        r.register(SimpleScript.of(95486586L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("core_double", EffectType.TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source())
                                && (e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid
                                || e instanceof DuelEvent.AttackRedirected x && x.targetUid() == ctx.source().uid))
                        .resolve(ctx -> {
                            if (up(ctx.source()))
                                ctx.setFinalAtkUntilDamageStepEnds(ctx.source(), 2 * ctx.effectiveAtk(ctx.source()));
                        }).build(),
                on("core_break", EffectType.TRIGGER).optional().oncePerTurn().destroysTargets().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && up(ctx.source()) && ctx.involvedInDamageCalculationThisTurn().contains(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                on("core_revive", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION
                                && is(c, "Elemental HERO") && c.data.monster().level() <= 8))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t))
                                ctx.specialSummonIgnoringConditions(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));

        // Masked HERO Anki
        r.register(SimpleScript.of(59642500L, onlyMaskChange(),
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                rule("half", RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, (ctx, c) -> c == ctx.source() && ctx.attacker() == c
                        && ctx.attackTarget() == null && !foe(ctx).monsters().isEmpty()
                        && ctx.restrictionCount(c, RestrictionKind.CAN_ATTACK_DIRECTLY) < 2),
                on("anki", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when(SeceScriptsC::killedToGrave)
                        .condition(ctx -> !deck(ctx, SeceScriptsC::changeSpell).isEmpty())
                        .resolve(ctx -> search(ctx, deck(ctx, SeceScriptsC::changeSpell))).build()));
    }

    private static List<CardInstance> otherHeroes(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && is(c, "HERO") && !c.data.name().equals("Elemental HERO Shadow Mist"));
    }

    // ---------------------------------------------------------------- autres cartes du lot

    private static boolean morphGrave(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && is(c, MORPH);
    }

    private static List<CardInstance> top(EffectContext ctx, int n) { return me(ctx).deck().stream().limit(n).toList(); }

    private static boolean windUp(CardInstance c) { return c.data.isMonster() && is(c, "Wind-Up"); }

    private static List<CardInstance> windUpMaterials(EffectContext ctx, CardInstance xyz) {
        List<CardInstance> out = new ArrayList<>(me(ctx).hand().stream().filter(SeceScriptsC::windUp).toList());
        me(ctx).monsters().stream().filter(c -> c != xyz && c.isFaceUp() && windUp(c)).forEach(out::add);
        return out;
    }

    private static boolean machineXyz(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && c.data.monster().isXyz() && ctx.race(c) == MonsterRace.MACHINE;
    }

    private static List<CardInstance> rankUps(EffectContext ctx, CardInstance base) {
        return me(ctx).extraDeck().stream().filter(c -> windUp(c) && c.data.monster().isXyz()
                && c.data.monster().rank() == base.data.monster().rank() + 1 && ctx.rankUpSummonable(c, base)).toList();
    }

    /** « You cannot activate these effects in the same Chain » (Zenmaiday). */
    private static boolean notInChain(EffectContext ctx) {
        return ctx.state().chain().links().stream().noneMatch(l -> l.source().uid == ctx.source().uid
                && l.effect().type() != EffectType.CARD_ACTIVATION);
    }

    private static boolean volcanic(CardInstance c) { return is(c, "Volcanic"); }

    private static boolean mainPhase(EffectContext ctx) {
        return ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2;
    }

    private static boolean room(EffectContext ctx) { return me(ctx).freeSpellTrapZone() >= 0; }

    private static boolean hurtByOpponent(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.BattleDamage b) return b.player() == ctx.controller() && b.amount() > 0;
        if (!(e instanceof DuelEvent.EffectDamage d) || d.player() != ctx.controller() || d.amount() <= 0) return false;
        CardInstance by = ctx.state().card(d.sourceUid());
        return by != null && by.controller() == ctx.opponent();
    }

    private static List<CardInstance> stardusts(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).graveyard());
        out.addAll(me(ctx).extraDeck());
        return out.stream().filter(c -> c.data.isMonster() && is(c, "Stardust") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean monarchReveal(CardInstance c) {
        return c.data.isMonster() && c.data.monster().def() == 1000
                && (c.data.monster().atk() == 2400 || c.data.monster().atk() == 2800);
    }

    private static List<CardInstance> monarchCards(EffectContext ctx) {
        return deck(ctx, c -> !c.data.isMonster() && is(c, "Monarch") && !c.data.name().equals("Tenacity of the Monarchs"));
    }

    private static void others(CardScriptRegistry r) {
        // Morphtronic Smartfon : « Must first be… » (cannotNormalSummon : doit d'abord sortir par sa procédure)
        r.register(SimpleScript.of(15521027L,
                on("procedure", EffectType.CONTINUOUS).cannotNormalSummon()
                        .banishingProcedure(1, SeceScriptsC::morphGrave).build(),
                on("smart_call", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> {
                            int die = ctx.rollDie();
                            ctx.andThen(next -> {
                                List<CardInstance> seen = next.excavate(next.controller(), die);
                                List<CardInstance> hits = seen.stream().filter(c -> is(c, MORPH)).toList();
                                if (!hits.isEmpty()) next.returnToHand(next.selectRevealed("ygocraft.select.add_to_hand", hits, 1, 1).getFirst());
                                next.shuffleDeck(next.controller());
                            });
                        }).build(),
                on("smart_peek", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> {
                            int die = ctx.rollDie();
                            ctx.andThen(next -> {
                                List<CardInstance> seen = top(next, die);
                                if (seen.isEmpty()) return;
                                List<CardInstance> order = next.select("ygocraft.select.order_top", seen, seen.size(), seen.size());
                                if (next.chooseOption(next.controller(), "ygocraft.select.top_or_bottom",
                                        List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom")) == 1)
                                    order.forEach(next::sendToDeckBottom);                    // la 1re choisie reste la plus haute
                                else next.reorderDeckTop(next.controller(), order);
                            });
                        }).build()));

        // Zenmaiday
        r.register(SimpleScript.of(83319610L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("wind_attach", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> onFieldUp(ctx.source()) && notInChain(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> machineXyz(ctx, c) && !windUpMaterials(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            List<CardInstance> options = windUpMaterials(ctx, t);
                            if (!options.isEmpty())
                                ctx.attachMaterial(ctx.select("ygocraft.select.attach_material", options, 1, 1).getFirst(), t);
                        }).build(),
                on("wind_rank", EffectType.QUICK).specialSummons()
                        .condition(ctx -> onFieldUp(ctx.source()) && notInChain(ctx))
                        .cost(Cost.sending(Cost.of(ctx -> onFieldUp(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && windUp(c)
                                && c.data.monster().isXyz() && !rankUps(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller()) return;
                            List<CardInstance> options = rankUps(ctx, t);
                            if (options.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            ctx.rankUpSummon(x, t, ctx.choosePosition(x));
                        }).build()));

        // Dragocytos Corrupted Nethersoul Dragon
        r.register(SimpleScript.of(21435914L,
                rule("wall", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                on("again", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> killedToGrave(ctx, e) && ctx.attacker() == ctx.source() && ctx.source().attacksThisTurn() < 2)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            ctx.attackAgainInARow(self);
                            int uid = self.uid;
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (x, c) -> c.uid == uid);
                        }).build(),
                on("halve", EffectType.TRIGGER).optional().oncePerTurn().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.effectiveAtk(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int before = ctx.effectiveAtk(t);
                            ctx.setFinalAtk(t, (before + 1) / 2);
                            int lost = before - ctx.effectiveAtk(t);
                            if (lost > 0) ctx.inflictDamage(ctx.opponent(), lost);
                        }).build()));

        // Absolute King Back Jack
        r.register(SimpleScript.of(60990740L,
                on("grave_jack", EffectType.QUICK).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() != ctx.controller()
                                && ctx.canBanishFromGraveyard() && !me(ctx).deck().isEmpty() && room(ctx))
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> {
                            if (me(ctx).deck().isEmpty()) return;
                            CardInstance c = ctx.excavate(ctx.controller(), 1).getFirst();
                            if (c.data.isTrap() && c.data.trapType() == TrapType.NORMAL && ctx.setFromHand(c)) {
                                int uid = c.uid, life = c.incarnation();
                                ctx.restrictThisTurn(RestrictionKind.ACTIVATES_THE_TURN_SET, (x, k) -> k.uid == uid && k.incarnation() == life);
                            } else ctx.sendToGraveyard(c);
                        }).build(),
                on("peek", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).deck().size() >= 3)
                        .resolve(ctx -> {
                            List<CardInstance> seen = top(ctx, 3);
                            if (seen.size() > 1)
                                ctx.reorderDeckTop(ctx.controller(), ctx.select("ygocraft.select.order_top", seen, seen.size(), seen.size()));
                        }).build()));

        // Blaze Accelerator Reload (le changement de nom est lu dans le texte)
        r.register(SimpleScript.of(52198054L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("reload", EffectType.QUICK).hardOncePerTurn().drawsCards()
                        .condition(ctx -> onFieldUp(ctx.source()) && mainPhase(ctx) && me(ctx).hand().stream().anyMatch(SeceScriptsC::volcanic)
                                && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = me(ctx).hand().stream().filter(SeceScriptsC::volcanic).toList();
                            if (!onFieldUp(ctx.source()) || options.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.send_to_graveyard", options, 1, 1).getFirst();
                            int uid = c.uid;
                            ctx.sendToGraveyard(c);
                            CardInstance after = ctx.state().card(uid);
                            if (after != null && after.zone() == ZoneType.GRAVEYARD) ctx.draw(ctx.controller(), 1);
                        }).build(),
                on("grave_reload", EffectType.QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && mainPhase(ctx) && ctx.canBanishFromGraveyard()
                                && !deck(ctx, SeceScriptsC::volcanic).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> options = deck(ctx, SeceScriptsC::volcanic);
                            if (options.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", options, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Explossum
        CardFilter foeXyz = (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.data.monster().isXyz();
        r.register(SimpleScript.of(38210374L,
                on("blow#hand", EffectType.IGNITION).fromHand().threatensMonsters()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx))
                        .target(Targeting.exactly(1, foeXyz)).resolve(SeceScriptsC::latch).build(),
                on("blow#field", EffectType.IGNITION).threatensMonsters()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .target(Targeting.exactly(1, foeXyz)).resolve(SeceScriptsC::latch).build(),
                on("fuse", EffectType.CONTINUOUS).onEvent((ctx, e) -> checkEmpty(ctx)).build(),
                on("drain", EffectType.TRIGGER).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() != ctx.controller() && holder(ctx) != null
                                && !holder(ctx).overlayUnits().isEmpty())
                        .resolve(ctx -> {
                            CardInstance h = holder(ctx);
                            if (h != null) ctx.detachMaterials(h, 1);
                            checkEmpty(ctx);
                        }).build()));

        // Junk Giant
        r.register(SimpleScript.of(34492631L,
                on("giant", EffectType.CONTINUOUS).handSpecialSummon(ctx -> foe(ctx).monsters().stream()
                        .anyMatch(m -> m.isFaceUp() && m.data.monster().hasLevel() && !ctx.levelAtMost(m, 4))).build(),
                rule("sure", RestrictionKind.SYNCHRO_UNNEGATABLE, Filters.self()),
                rule("silence", RestrictionKind.SYNCHRO_SILENCES, Filters.self())));

        // Stardust Re-Spark
        r.register(SimpleScript.of(20590784L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards().specialSummons()
                .condition(ctx -> {
                    CardInstance a = ctx.attacker();
                    return a != null && a.controller() == ctx.opponent() && ctx.attackTarget() == null && ctx.wasSpecialSummoned(a)
                            && ctx.effectiveAtk(a) >= me(ctx).lifePoints() && !me(ctx).deck().isEmpty();
                })
                .resolve(ctx -> {
                    if (!ctx.negateAttack()) return;
                    ctx.draw(ctx.controller(), 1);
                    ctx.then();
                    ctx.andThen(next -> {
                        List<CardInstance> options = stardusts(next);
                        if (options.isEmpty()) return;
                        List<CardInstance> picked = next.select("ygocraft.select.special_summon", options, 0, 1);
                        if (!picked.isEmpty())
                            next.specialSummon(picked.getFirst(), next.controller(), next.choosePosition(picked.getFirst()));
                    });
                }).build()));

        // Tenacity of the Monarchs
        r.register(SimpleScript.of(33609262L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> !monarchCards(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.reveal_cost", ctx -> me(ctx).hand().stream().filter(SeceScriptsC::monarchReveal).toList(), 1,
                        (ctx, one) -> one.forEach(ctx::reveal)))
                .resolve(ctx -> search(ctx, monarchCards(ctx))).build()));

        // Peropero Cerperus
        r.register(SimpleScript.of(69764158L, on("grave_bark", EffectType.TRIGGER).optional().allowedInDamageStep().destroysTargets()
                .threatensMonsters().destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && hurtByOpponent(ctx, e))
                .condition(ctx -> ctx.canBanishFromGraveyard())
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
    }

    /** Explossum : le monstre équipé par son propre effet (null sinon). */
    private static CardInstance holder(EffectContext ctx) {
        CardInstance self = ctx.source();
        if (self.zone() != ZoneType.SPELL_TRAP_ZONE || ctx.cardCounter(self, EQUIPPED_BY_OWN) != 1) return null;
        return ctx.equippedMonster(self);
    }

    private static void checkEmpty(EffectContext ctx) {
        CardInstance h = holder(ctx);
        if (h != null && h.overlayUnits().isEmpty() && !ctx.effectsNegated(ctx.source())) ctx.destroy(h);
    }

    private static void latch(EffectContext ctx) {
        CardInstance self = ctx.source(), t = ctx.target(0);
        if (self.zone() != ZoneType.HAND && !up(self)) return;
        if (!ctx.isStillValidTarget(t) || !up(t) || !ctx.equipMonsterOnSide(self, t, ctx.controller())) {
            ctx.sendToGraveyard(self);
            return;
        }
        ctx.setCardCounter(self, EQUIPPED_BY_OWN, 1);
        checkEmpty(ctx);
    }
}
