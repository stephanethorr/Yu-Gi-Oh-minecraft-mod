package com.ygocraft.cards.abpf;

import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.cards.lod.LodScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Absolute Powerforce, lot A. */
final class AbpfScriptsA {
    private AbpfScriptsA() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder activate() { return EffectDefinition.builder("activate", CARD_ACTIVATION); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean dark(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK); }

    private static boolean ritual(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL; }

    private static boolean myRitual(EffectContext ctx, CardInstance c) { return ritual(c) && up(c) && c.controller() == ctx.controller(); }

    private static boolean synchro(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO; }

    private static boolean faceUpContinuousSpell(CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.data.isSpell() && c.data.spellType() == SpellType.CONTINUOUS;
    }

    private static List<CardInstance> continuousSpells(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream().filter(AbpfScriptsA::faceUpContinuousSpell).toList();
    }

    private static CardInstance battler(EffectContext ctx) {
        return ctx.attacker() == ctx.source() ? ctx.attackTarget() : ctx.attackTarget() == ctx.source() ? ctx.attacker() : null;
    }

    /** « When you Ritual Summon a monster, you can banish this card from your GY as 1 of the monsters required » : commun aux Djinns. */
    private static void djinn(CardScriptRegistry r, long id, String counter, EffectDefinition.Builder... gained) {
        List<EffectDefinition.Builder> effects = new ArrayList<>(List.of(
                rule("ritual_rule", RestrictionKind.RITUAL_FROM_GRAVEYARD, Filters.self()),
                on("ritual_used", CONTINUOUS).resolve(ctx -> {
                    ctx.gainEffectsWhileOnField(ctx.target(0), id);
                    ctx.setCardCounter(ctx.target(0), counter, 1);
                })));
        effects.addAll(List.of(gained));
        card(r, id, effects.toArray(EffectDefinition.Builder[]::new));
    }

    static void register(CardScriptRegistry r) {
        monsters(r);
        djinns(r);
        rituals(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Dragon Queen of Tragic Endings — Cannot be Normal Summoned or Set. Must first be Special Summoned (from your hand) while
        // you control 3 or more face-up Continuous Spell Cards. When this attacking card inflicts Battle Damage to your opponent:
        // Your opponent sends 1 card from their hand to the Graveyard, then you draw 1 card. During your Standby Phase, if this
        // card is in your Graveyard and was sent there from the field: You can send 1 face-up Continuous Spell Card you control to
        // the Graveyard; Special Summon this card from the Graveyard.
        card(r, 80513550L,
                on("procedure", CONTINUOUS).summonProcedure(new EffectParts.NoMaterials(ctx -> continuousSpells(ctx).size() >= 3)),
                on("seen", CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    if (e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                            && m.to() == ZoneType.GRAVEYARD) ctx.setCardCounter(ctx.source(), "from_field", 1);
                })),
                on("toll", TRIGGER).drawsCards().makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent()
                                && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> {
                            List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                            if (hand.isEmpty()) return;
                            CardInstance c = ctx.select(ctx.opponent(), "ygocraft.select.send_to_graveyard", hand, 1, 1).getFirst();
                            ctx.sendToGraveyard(c);
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }),
                on("grave_rise", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.cardCounter(ctx.source(), "from_field") > 0)
                        .condition(ctx -> ctx.canBeSpecialSummoned(ctx.source()) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave", AbpfScriptsA::continuousSpells, 1,
                                (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Consecrated Light — Neither player can Normal or Special Summon DARK monsters or declare an attack with a DARK monster.
        // This card cannot be destroyed by battle with a DARK monster, also you take no battle damage from that battle.
        CardFilter vsDark = (ctx, c) -> c == ctx.source() && battler(ctx) != null && dark(ctx, battler(ctx));
        card(r, 2980764L,
                rule("no_normal", RestrictionKind.NO_NORMAL_SUMMON, AbpfScriptsA::dark),
                rule("no_special", RestrictionKind.SPECIAL_SUMMON_BLOCKED, AbpfScriptsA::dark),
                rule("no_attack", RestrictionKind.CANNOT_ATTACK, AbpfScriptsA::dark),
                rule("survive", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, vsDark),
                rule("no_damage", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, vsDark));

        // Gundari — This card cannot be Special Summoned. This card returns to its owner's hand during the End Phase of the turn
        // it is Normal Summoned or flipped face-up. If this card battles a Synchro Monster, return both monsters to their owners'
        // hands at the start of the Damage Step (without damage calculation).
        r.register(new SimpleScript(38975369L, LodScripts.spirit(on("banish_synchro", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                        && battler(ctx) != null && battler(ctx).isFaceUp() && synchro(battler(ctx)))
                .resolve(ctx -> {
                    CardInstance other = battler(ctx);
                    if (other == null || !synchro(other) || !up(ctx.source())) return;
                    ctx.returnToHand(other);
                    ctx.returnToHand(ctx.source());
                }).build())));

        // Cactus Bouncer — Cannot be Special Summoned. While another Plant monster is on the field, neither player can Special
        // Summon monsters.
        card(r, 31615285L,
                rule("no_special_self", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("bounce", RestrictionKind.SPECIAL_SUMMON_BLOCKED, (ctx, c) -> ctx.state().monstersOnField().stream()
                        .anyMatch(m -> m != ctx.source() && m.isFaceUp() && ctx.race(m) == MonsterRace.PLANT)));

        // Berfomet — When this card is Normal or Flip Summoned: You can add 1 "Gazelle the King of Mythical Beasts" from your Deck
        // to your hand.
        CardFilter gazelle = (ctx, c) -> Filters.hasName(c, "Gazelle the King of Mythical Beasts");
        card(r, 77207191L, on("call", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP))
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(c -> gazelle.test(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(c -> gazelle.test(ctx, c)).toList();
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Chimera the Flying Mythical Beast — When this card is destroyed: You can target 1 "Berfomet" or 1 "Gazelle the King of
        // Mythical Beasts" in your Graveyard; Special Summon that target.
        card(r, 4796100L, on("revive", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && (Filters.hasName(c, "Berfomet") || gazelle.test(ctx, c)) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));
    }

    private static void djinns(CardScriptRegistry r) {
        // Djinn Cursenchanter of Rituals — … While the monster Ritual Summoned using this card is face-up on the field, Synchro
        // Monsters' effects are negated.
        djinn(r, 77153811L, "djinn_curse", rule("djinn_curse", RestrictionKind.NEGATES_EFFECTS,
                (ctx, c) -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "djinn_curse") > 0 && synchro(c)));

        // Djinn Prognosticator of Rituals — … If you Ritual Summon using this card, if that Ritual Summoned monster inflicts battle
        // damage to your opponent, they discard 1 card.
        djinn(r, 4141820L, "djinn_discard", on("djinn_discard", TRIGGER).makesDiscard()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent()
                        && ctx.cardCounter(ctx.source(), "djinn_discard") > 0)
                .resolve(ctx -> {
                    List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                    if (!hand.isEmpty()) ctx.select(ctx.opponent(), "ygocraft.select.discard_one", hand, 1, 1).forEach(ctx::discard);
                }));

        // Djinn Disserere of Rituals — … The monster Ritual Summoned using this card is unaffected by Trap effects.
        djinn(r, 30492798L, "djinn_guard", rule("djinn_guard", RestrictionKind.UNAFFECTED_BY_TRAPS_AURA,
                (ctx, c) -> c == ctx.source() && ctx.cardCounter(ctx.source(), "djinn_guard") > 0));
    }

    private static void rituals(CardScriptRegistry r) {
        // Garlandolf, King of Destruction — This card can only be Ritual Summoned with the Ritual Spell Card, "Ritual of
        // Destruction". When this card is Ritual Summoned, destroy all other face-up monsters on the field with DEF less than or
        // equal to this card's ATK. This card gains 100 ATK for each monster destroyed by this effect.
        card(r, 30646525L,
                rule("only_ruin", RestrictionKind.RITUAL_ONLY_BY, (ctx, spell) -> Filters.hasName(spell, "Ritual of Destruction")),
                on("ravage", TRIGGER).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.RITUAL)
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            int atk = ctx.effectiveAtk(ctx.source());
                            List<CardInstance> doomed = ctx.state().monstersOnField().stream()
                                    .filter(m -> m != ctx.source() && m.isFaceUp() && ctx.effectiveDef(m) <= atk).toList();
                            ctx.destroyAll(doomed);
                            ctx.setCardCounter(ctx.source(), "ravaged", (int) doomed.stream().filter(m -> !up(m)).count());
                        }),
                on("trophies", CONTINUOUS).scalingAura(Filters.self(), ctx -> 100 * ctx.cardCounter(ctx.source(), "ravaged"), ctx -> 0));

        // Ritual of Destruction — … During your Main Phase, you can remove from play this card from your Graveyard. If you do,
        // during this turn, any monster destroyed by battle with a Ritual Monster you control will be returned to the top of the
        // Deck instead of being sent to the Graveyard.
        List<EffectDefinition> ruin = new ArrayList<>(MrlScripts.ritualSpell(52913738L, m -> m.name().equals("Garlandolf, King of Destruction"), false).effects());
        ruin.add(on("grave_ruin", IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                .cost(Cost.banishing(Cost.of(ctx -> true, ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.BATTLE_VICTIMS_TO_DECK_TOP, AbpfScriptsA::myRitual)).build());
        r.register(new SimpleScript(52913738L, ruin));

        // Advance Force — You can Tribute 1 Level 5 or higher monster to Tribute Summon a Level 7 or higher monster.
        card(r, 38589847L, activate(),
                rule("double", RestrictionKind.DOUBLE_TRIBUTE_FOR_HIGH, (ctx, c) -> c.data.isMonster() && ctx.level(c) >= 5));

        // Ascending Soul — Once per turn, when a Ritual Monster(s) is Ritual Summoned: You can target 1 monster in your Graveyard
        // that was Tributed for the Ritual Summon; add that target to your hand.
        card(r, 88301833L, activate(), on("ascend", TRIGGER).optional().oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.RITUAL)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && ctx.triggerEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.RITUAL
                        && ctx.state().card(s.uid()) != null && ctx.tributedForSummonOf(c, ctx.state().card(s.uid())))))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Ritual Cage — You take no battle damage from attacks involving a Ritual Monster you control. Ritual Monsters you control
        // cannot be targeted by, or destroyed by, monster effects.
        card(r, 25796442L, activate(),
                rule("no_damage", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, AbpfScriptsA::myRitual),
                rule("no_target", RestrictionKind.CANNOT_BE_TARGETED_BY_MONSTERS, AbpfScriptsA::myRitual),
                rule("no_destroy", RestrictionKind.CANNOT_BE_DESTROYED_BY_MONSTERS, AbpfScriptsA::myRitual));
    }
}
