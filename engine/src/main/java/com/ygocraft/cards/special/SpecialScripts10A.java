package com.ygocraft.cards.special;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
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
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Produits spéciaux et booster Duel Terminal de janvier à mai 2010, lot A. */
final class SpecialScripts10A {
    private SpecialScripts10A() {}

    static final CardData ICE_COFFIN_TOKEN = CardData.monster(66661679L, "Ice Coffin Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.WATER, MonsterRace.AQUA, 1, 1000, 0), "");

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean summoned(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && java.util.Arrays.asList(types).contains(s.type());
    }

    private static boolean specialSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial();
    }

    private static List<CardInstance> foeMonsters(EffectContext ctx) { return List.copyOf(ctx.state().player(ctx.opponent()).monsters()); }

    /** L'autre monstre du combat où se trouve la source, sinon {@code null}. */
    private static CardInstance battler(EffectContext ctx) {
        return ctx.attacker() == ctx.source() ? ctx.attackTarget() : ctx.attackTarget() == ctx.source() ? ctx.attacker() : null;
    }

    static void register(CardScriptRegistry r) {
        obelisk(r);
        dt01(r);
        others(r);
    }

    private static void obelisk(CardScriptRegistry r) {
        // Obelisk the Tormentor — Requires 3 Tributes to Normal Summon (cannot be Normal Set). This card's Normal Summon cannot
        // be negated. When Normal Summoned, cards and effects cannot be activated. Neither player can target this card with card
        // effects. Once per turn, during the End Phase, if this card was Special Summoned: Send it to the GY. You can Tribute 2
        // monsters; destroy all monsters your opponent controls. This card cannot declare an attack the turn this effect is activated.
        CardFilter tributes = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && c != ctx.source();
        card(r, 10000000L,
                rule("three", RestrictionKind.MUST_TRIBUTE_THREE, (ctx, c) -> true),
                rule("silent", RestrictionKind.NO_ACTIVATION_ON_NORMAL_SUMMON, Filters.self()),
                rule("untargetable", RestrictionKind.CANNOT_BE_TARGETED, Filters.self()),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> { if (specialSummoned(ctx, e)) ctx.setCardCounter(ctx.source(), "special", 1); }),
                on("leave", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "special") > 0)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.sendToGraveyard(ctx.source()); }),
                on("smash", IGNITION).threatensMonsters()
                        .condition(ctx -> up(ctx.source()) && ctx.source().attacksThisTurn() == 0 && !foeMonsters(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute",
                                ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(c -> tributes.test(ctx, c)).toList(), 2,
                                (ctx, chosen) -> {
                                    chosen.forEach(ctx::tribute);
                                    CardInstance me = ctx.source();
                                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> c == me);
                                }))
                        .resolve(ctx -> ctx.destroyAll(foeMonsters(ctx))));
    }

    private static void dt01(CardScriptRegistry r) {
        // Reese the Ice Mistress — This card cannot be destroyed by battle with a Level 4 or higher monster.
        card(r, 30276969L, rule("ice", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                (ctx, c) -> c == ctx.source() && battler(ctx) != null && ctx.level(battler(ctx)) >= 4));

        // Royal Knight of the Ice Barrier — When this card is Tribute Summoned, Special Summon 1 "Ice Coffin Token" in Attack
        // Position to your opponent's side of the field. This Token cannot be Tributed for a Tribute Summon.
        card(r, 66661678L, on("coffin", TRIGGER).specialSummons()
                .when((ctx, e) -> summoned(ctx, e, SummonType.TRIBUTE))
                .resolve(ctx -> ctx.specialSummonToken(ICE_COFFIN_TOKEN, ctx.opponent(), BattlePosition.FACE_UP_ATTACK)));
        card(r, ICE_COFFIN_TOKEN.id(), rule("no_tribute", RestrictionKind.TRIBUTABLE_ONLY_FOR, (ctx, c) -> false));

        // Numbing Grub in the Ice Barrier — When this card is Normal Summoned, select 1 unused Main Monster Zone. While this
        // card is face-up on the field, that selected Main Monster Zone cannot be used.
        card(r, 92065772L, on("freeze", TRIGGER)
                .when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                .resolve(ctx -> {
                    List<Integer> free = ctx.freeMonsterZoneCodes();
                    if (!up(ctx.source()) || free.isEmpty()) return;
                    int i = ctx.chooseOption(ctx.controller(), "ygocraft.select.block_zone", free.stream()
                            .map(z -> "ygocraft.option.zone." + (z / 5 == ctx.controller() ? "mine" : "theirs") + "." + (z % 5 + 1)).toList());
                    ctx.blockMonsterZones(ctx.source(), List.of(free.get(i)));
                }));

        // Mist Condor — You can Special Summon this card from your hand by returning 1 face-up "Mist Valley" monster you control
        // to the hand. If you do, this card's ATK becomes 1700.
        card(r, 65549080L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1 && up(mats.getFirst())
                        && mats.getFirst().controller() == ctx.controller() && Filters.isArchetype(mats.getFirst(), "Mist Valley")),
                rule("returns", RestrictionKind.PROCEDURE_RETURNS_TO_HAND, Filters.self()),
                on("boost", CONTINUOUS).originalStats(ctx -> ctx.cardCounter(ctx.source(), "returned") > 0 ? 1700 : 1400, null));

        // Mist Valley Windmaster — Once per turn, if both players have 5 or more cards in their hand, you can activate this effect
        // to make both players send cards from their hand to the Graveyard until they have 4 cards.
        card(r, 92933195L, on("gale", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.state().player(0).hand().size() >= 5 && ctx.state().player(1).hand().size() >= 5)
                .resolve(ctx -> {
                    List<CardInstance> sent = new ArrayList<>();
                    for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                        List<CardInstance> hand = List.copyOf(ctx.state().player(p).hand());
                        if (hand.size() > 4) sent.addAll(ctx.select(p, "ygocraft.select.send_to_graveyard", hand, hand.size() - 4, hand.size() - 4));
                    }
                    sent.forEach(ctx::sendToGraveyard);
                }));
    }

    private static void others(CardScriptRegistry r) {
        // Elemental HERO Absolute Zero — Must be Fusion Summoned. Gains 500 ATK for each WATER monster on the field, except
        // "Elemental HERO Absolute Zero". If this card leaves the field: Destroy all monsters your opponent controls.
        card(r, 40854197L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("chill", CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * (int) ctx.state().monstersOnField().stream()
                        .filter(m -> m.isFaceUp() && ctx.hasAttribute(m, Attribute.WATER) && !Filters.hasName(m, "Elemental HERO Absolute Zero")).count(), ctx -> 0),
                on("zero", TRIGGER).threatensMonsters().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() != ZoneType.MONSTER_ZONE)
                        .resolve(ctx -> ctx.destroyAll(foeMonsters(ctx))));

        // The Big Saturn — Cannot be Special Summoned from the hand or Deck. Once per turn: You can discard 1 card and pay 1000
        // Life Points; this card gains 1000 ATK until the End Phase. When this card in your possession is destroyed by your
        // opponent's card effect and sent to your Graveyard: Both players take damage equal to this card's ATK in the Graveyard.
        card(r, 34004470L,
                rule("no_hand", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_HAND, Filters.self()),
                rule("no_deck", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK, Filters.self()),
                on("ring", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).lifePoints() >= 1000)
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand(), 1, (ctx, one) -> {
                            one.forEach(ctx::discard);
                            ctx.payLifePoints(1000);
                        }))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 1000, 0, EffectContext.Until.END_OF_TURN); }),
                on("burst", TRIGGER).allowedInDamageStep().inflictsDamage(EffectParts.DamageThreat.BOTH)
                        .when((ctx, e) -> {
                            CardInstance me = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && !d.byBattle() && me.zone() == ZoneType.GRAVEYARD
                                    && ctx.controllerWhenItLeftTheField(me) == me.owner && ctx.destroyedBy(me) != me.owner;
                        })
                        .resolve(ctx -> {
                            int atk = ctx.source().data.monster().atk();
                            ctx.inflictDamage(ctx.opponent(), atk);
                            ctx.inflictDamage(ctx.controller(), atk);
                        }));

        // Cyber Eltanin — Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) by banishing all LIGHT Machine
        // monsters from your field and GY. This card's ATK/DEF become the number of monsters banished for its Special Summon x 500.
        // If this card is Special Summoned: Send all other face-up monsters on the field to the GY.
        card(r, 33093439L,
                on("procedure", CONTINUOUS).banishingAtLeastProcedure(1, (ctx, c) -> c.data.isMonster()
                        && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.race(c) == MonsterRace.MACHINE),
                rule("all", RestrictionKind.PROCEDURE_BANISHES_ALL_FIELD_AND_GRAVEYARD, Filters.self()),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("stats", CONTINUOUS).originalStats(ctx -> 500 * ctx.banishedForSummon(ctx.source()), ctx -> 500 * ctx.banishedForSummon(ctx.source())),
                on("sweep", TRIGGER).when(SpecialScripts10A::specialSummoned)
                        .resolve(ctx -> ctx.state().monstersOnField().stream().filter(m -> m != ctx.source() && m.isFaceUp()).toList()
                                .forEach(ctx::sendToGraveyard)));

        // Malefic Blue-Eyes White Dragon — Cannot be Normal Summoned/Set. Must first be Special Summoned (from your hand) by
        // banishing 1 "Blue-Eyes White Dragon" from your Deck. There can only be 1 "Malefic" monster on the field. Other monsters
        // you control cannot declare an attack. If there is no face-up Field Spell Card on the field, destroy this card.
        card(r, 9433350L,
                on("procedure", CONTINUOUS).banishingProcedure(1, (ctx, c) -> Filters.hasName(c, "Blue-Eyes White Dragon")),
                rule("from_deck", RestrictionKind.PROCEDURE_BANISHES_FROM_DECK, Filters.self()),
                rule("unique", RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD, (ctx, c) -> Filters.isArchetype(c, "Malefic")),
                rule("alone", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller()),
                rule("needs_field", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.state().allCards().stream()
                        .anyMatch(f -> f.zone() == ZoneType.FIELD_ZONE && f.isFaceUp())));

        // The Tyrant Neptune — Cannot be Special Summoned. You can Tribute Summon this card by Tributing 1 monster. This card
        // gains the total original ATK and DEF of the monster(s) Tributed for its Tribute Summon. When this card is Tribute
        // Summoned: Target 1 Effect Monster in the Graveyard that was Tributed for the Tribute Summon; this card's name becomes
        // that target's name, and this card gains that target's effects.
        card(r, 88071625L,
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("one", RestrictionKind.MAY_TRIBUTE_ONE, Filters.self()),
                on("nep_count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!summoned(ctx, e, SummonType.TRIBUTE)) return;
                    int atk = 0, def = 0;
                    for (CardInstance t : ctx.tributesOf(ctx.source())) {
                        atk += Math.max(0, ctx.originalAtk(t));
                        def += Math.max(0, ctx.originalDef(t));
                    }
                    ctx.setCardCounter(ctx.source(), "nep_atk", atk);
                    ctx.setCardCounter(ctx.source(), "nep_def", def);
                }),
                on("nep_stats", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.cardCounter(ctx.source(), "nep_atk"),
                        ctx -> ctx.cardCounter(ctx.source(), "nep_def")),
                on("nep_gain", TRIGGER).when((ctx, e) -> summoned(ctx, e, SummonType.TRIBUTE))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && ctx.isEffectMonster(c)
                                && ctx.tributedForSummonOf(c, ctx.source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!up(ctx.source()) || !ctx.isStillValidTarget(t)) return;
                            ctx.rename(ctx.source(), t.data.name());
                            ctx.gainEffectsWhileOnField(ctx.source(), t.data.id());
                        }));
    }
}
