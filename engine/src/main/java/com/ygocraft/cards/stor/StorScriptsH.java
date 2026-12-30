package com.ygocraft.cards.stor;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Storm of Ragnarok, lot H (et les promos / decks de la tranche). */
final class StorScriptsH {
    private StorScriptsH() {}

    private static final String SYMPHONIC = "Symphonic Warrior", HERO = "Elemental HERO", MALEFIC = "Malefic";

    static void register(CardScriptRegistry r) {
        heroes(r);
        malefics(r);
        symphonic(r);
        tikis(r);
        others(r);
    }

    private static void heroes(CardScriptRegistry r) {
        // Elemental HERO Ice Edge — When this card inflicts battle damage to your opponent by a direct attack: You can target 1
        // Set card in your opponent's Spell & Trap Card Zone; destroy that target. Once per turn, during your Main Phase 1: You
        // can discard 1 card; this card can attack your opponent directly this turn.
        card(r, 41077745L,
                on("shatter", TRIGGER).optional().canMissTiming().allowedInDamageStep().destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent()
                                && d.sourceUid() == ctx.source().uid && d.victimUid() < 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && !c.isFaceUp()
                                && c.controller() == ctx.opponent()))
                        .resolve(StorScriptsH::destroyTarget),
                on("glide", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1)
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            int uid = self.uid, incarnation = self.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (x, c) -> c.uid == uid && c.incarnation() == incarnation);
                        }));

        // Elemental HERO The Shining — 1 "Elemental HERO" monster + 1 LIGHT monster. Must be Fusion Summoned and cannot be
        // Special Summoned by other ways. This card gains 300 ATK for each of your banished "Elemental HERO" monsters. When this
        // card is sent from the field to the Graveyard: You can target up to 2 of your banished "Elemental HERO" monsters; add
        // those targets to your hand.
        CardFilter goneHero = (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                && c.data.isMonster() && Filters.isArchetype(c, HERO);
        card(r, 22061412L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("shine", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * (int) me(ctx).banished().stream()
                        .filter(c -> goneHero.test(ctx, c)).count(), ctx -> 0),
                on("return", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .target(new Targeting(1, 2, goneHero))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));
    }

    private static void malefics(CardScriptRegistry r) {
        // Malefic Cyber End Dragon — Cannot be Normal Summoned or Set. Cannot be Special Summoned, except by removing from play 1
        // "Cyber End Dragon" from your Extra Deck. Only 1 face-up "Malefic" monster. Other monsters you control cannot declare an
        // attack. No face-up Field Spell: destroy this card.
        card(r, 1710476L, malefic((ctx, c) -> Filters.hasName(c, "Cyber End Dragon"),
                rule("from_extra", RestrictionKind.PROCEDURE_BANISHES_FROM_EXTRA, Filters.self())));
        // Malefic Rainbow Dragon — Comme ci-dessus, en bannissant 1 "Rainbow Dragon" de votre main ou de votre Deck.
        card(r, 598988L, malefic((ctx, c) -> Filters.hasName(c, "Rainbow Dragon"),
                rule("from_deck", RestrictionKind.PROCEDURE_BANISHES_FROM_DECK, Filters.self()),
                rule("from_hand", RestrictionKind.PROCEDURE_BANISHES_FROM_HAND, Filters.self())));

        // Malefic Truth Dragon — Cannot be Normal Summoned/Set. Must be Special Summoned by its own effect, and cannot be Special
        // Summoned by other ways. If a "Malefic" monster you control, except "Malefic Truth Dragon", is destroyed by battle or by
        // card effect: You can pay half your Life Points; Special Summon this card from your hand or Graveyard. There can only be
        // 1 "Malefic" monster on the field. If there is no face-up Field Spell Card on the field, destroy this card. If this card
        // destroys an opponent's monster by battle: Destroy all face-up monsters your opponent controls.
        card(r, 37115575L,
                on("procedure", CONTINUOUS).cannotNormalSummon(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                rule("unique", RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD, (ctx, c) -> Filters.isArchetype(c, MALEFIC)),
                rule("needs_field", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> fieldSpell(ctx)),
                on("truth", TRIGGER).fromHand().optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || d.uid() == ctx.source().uid) return false;
                            CardInstance c = ctx.state().card(d.uid()), self = ctx.source();
                            return (self.zone() == ZoneType.HAND || self.zone() == ZoneType.GRAVEYARD) && c != null && c.data.isMonster()
                                    && Filters.isArchetype(c, MALEFIC) && !Filters.hasName(c, "Malefic Truth Dragon")
                                    && ctx.destroyedOnFieldThisTurn(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                                    && freeZone(ctx);
                        })
                        .cost(Cost.of(ctx -> me(ctx).lifePoints() > 1, ctx -> ctx.payLifePoints(me(ctx).lifePoints() / 2)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if ((self.zone() == ZoneType.HAND || self.zone() == ZoneType.GRAVEYARD) && freeZone(ctx))
                                ctx.specialSummonProperly(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                trackFoe(),
                on("sweep", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when(StorScriptsH::killedFoe)
                        .resolve(ctx -> ctx.destroyAll(ctx.state().player(ctx.opponent()).monsters().stream()
                                .filter(CardInstance::isFaceUp).toList())));

        // Malefic Paradox Dragon — "Malefic Parallel Gear" + 1 non-Tuner "Malefic" monster. When this card is Synchro Summoned,
        // you can select 1 Synchro Monster in either player's Graveyard, and Special Summon it. There can only be 1 face-up
        // "Malefic Paradox Dragon" on the field. If "Malefic World" is not face-up on the field, destroy this card.
        card(r, 8310162L,
                rule("unique", RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD, (ctx, c) -> Filters.hasName(c, "Malefic Paradox Dragon")),
                rule("needs_world", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.state().allCards().stream()
                        .anyMatch(f -> f.zone() == ZoneType.FIELD_ZONE && f.isFaceUp() && Filters.hasName(f, "Malefic World"))),
                on("paradox", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO
                                && freeZone(ctx))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and((ctx, c) ->
                                c.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.canBeSpecialSummoned(c))))
                        .resolve(StorScriptsH::summonTarget));

        // Malefic Parallel Gear — When using this card as a Synchro Material Monster, the other Synchro Material Monster is 1
        // "Malefic" monster in your hand.
        card(r, 74509280L, rule("gear", RestrictionKind.SYNCHRO_PARTNER_FROM_HAND, (ctx, c) -> Filters.isArchetype(c, MALEFIC)));

        // Malefic Claw Stream — Activate only if you control a face-up "Malefic" monster. Select 1 monster your opponent
        // controls, and destroy it.
        card(r, 53063039L, on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, MALEFIC)))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(StorScriptsH::destroyTarget));
    }

    private static void symphonic(CardScriptRegistry r) {
        CardFilter anySymphonic = Filters.faceUpMonster().and((ctx, c) -> Filters.isArchetype(c, SYMPHONIC));
        CardFilter mySymphonic = anySymphonic.and(Filters.controlledByYou());
        Cost banishSelf = Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                ctx -> ctx.banish(ctx.source())));

        // Symphonic Warrior Basses — Once per turn, you can select 1 face-up "Symphonic Warrior" monster on the field. Increase
        // its Level by the number of cards in your hand; this increase lasts until the End Phase. You can remove from play this
        // card from your Graveyard to select 1 face-up "Symphonic Warrior" monster you control, and increase its Level by the
        // number of cards in your hand; this increase lasts until the End Phase.
        card(r, 68933343L,
                on("boost", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()) && !me(ctx).hand().isEmpty())
                        .target(Targeting.exactly(1, anySymphonic)).resolve(StorScriptsH::raiseLevel),
                on("grave_echo", IGNITION).condition(ctx -> !me(ctx).hand().isEmpty()).cost(banishSelf)
                        .target(Targeting.exactly(1, mySymphonic)).resolve(StorScriptsH::raiseLevel));

        // Symphonic Warrior Piaano — Once per turn, you can declare 1 Monster Type and select 1 face-up "Symphonic Warrior"
        // monster on the field. That monster becomes that Monster Type. You can declare 1 Monster Type and remove from play this
        // card from your Graveyard to select 1 face-up "Symphonic Warrior" monster you control, and make it that Monster Type.
        card(r, 31826057L,
                on("retype", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                        .cost(Cost.declaring("ygocraft.select.declare_type", ctx -> raceKeys()))
                        .target(Targeting.exactly(1, anySymphonic)).resolve(StorScriptsH::retype),
                on("grave_echo", IGNITION).cost(Cost.declaring(banishSelf, "ygocraft.select.declare_type", ctx -> raceKeys()))
                        .target(Targeting.exactly(1, mySymphonic)).resolve(StorScriptsH::retype));
    }

    private static void tikis(CardScriptRegistry r) {
        // Tiki Soul — Special Summon this card as an Effect Monster (Rock/LIGHT/Level 4/ATK 1000/DEF 1800). (This card is also
        // still a Trap Card.) While this card is an Effect Monster, if another Trap Card you control that is a monster would be
        // destroyed by your opponent's card and sent to your Graveyard, you can Set it in the Spell & Trap Card Zone instead.
        card(r, 49514333L,
                trapMonster(Attribute.LIGHT, 1000, 1800),
                rule("soul", RestrictionKind.SET_INSTEAD_OF_DESTRUCTION, (ctx, c) -> ctx.source().isTrapMonster() && c != ctx.source()
                        && c.isTrapMonster() && c.controller() == ctx.controller() && c.owner == ctx.controller()));

        // Tiki Curse — Special Summon this card as an Effect Monster (Rock/DARK/Level 4/ATK 1800/DEF 1000). (This card is also
        // still a Trap Card.) While this card is an Effect Monster, if another Trap Card that is a monster battles an opponent's
        // monster, after damage calculation: Destroy that opponent's monster.
        card(r, 3129635L,
                trapMonster(Attribute.DARK, 1800, 1000),
                on("curse", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && cursed(ctx) != null)
                        .cost(Cost.of(ctx -> cursed(ctx) != null, ctx -> ctx.setCostValue(cursed(ctx).uid)))
                        .resolve(ctx -> {
                            CardInstance foe = ctx.state().card(ctx.costValue());
                            if (ctx.source().isTrapMonster() && foe != null && foe.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(foe);
                        }));
    }

    private static void others(CardScriptRegistry r) {
        // Top Runner — All face-up Synchro Monsters you control gain 600 ATK.
        card(r, 53623827L, on("pace", CONTINUOUS).aura(new StatAura((ctx, c) -> up(c) && c.controller() == ctx.controller()
                && c.data.monster().frame() == MonsterFrame.SYNCHRO, 600, 0)));

        // Divine Wind of Mist Valley — Once per turn, if a WIND monster you control returns to the hand (except during the Damage
        // Step): You can Special Summon 1 Level 4 or lower WIND monster from your Deck.
        card(r, 15854426L,
                on("activate", CARD_ACTIVATION),
                on("gust", TRIGGER).oncePerTurn().optional().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.HAND
                                    || !ctx.source().isFaceUp() || !ctx.source().zone().isOnField()) return false;
                            CardInstance c = ctx.state().card(m.uid());
                            return c != null && c.data.isMonster() && c.data.monster().attribute() == Attribute.WIND
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && freeZone(ctx) && !breeze(ctx).isEmpty();
                        })
                        .resolve(ctx -> {
                            List<CardInstance> options = breeze(ctx);
                            if (!ctx.source().zone().isOnField() || !freeZone(ctx) || options.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Seven Swords Warrior — 1 Tuner + 1 or more non-Tuner monsters. Once per turn, when an Equip Card is equipped to this
        // card: Inflict 800 damage to your opponent. Once per turn: You can target 1 Equip Card equipped to this card; send it to
        // the Graveyard. When an Equip Card equipped to this card is sent to the Graveyard (except during the Damage Step): You
        // can target 1 face-up monster your opponent controls; destroy that target.
        card(r, 43366227L,
                on("sheath", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Equipped q)
                        ctx.setCardCounter(ctx.source(), "blade_" + q.equipUid(), q.monsterUid() == ctx.source().uid ? 1 : 0);
                    else if (e instanceof DuelEvent.EquipMoved m)
                        ctx.setCardCounter(ctx.source(), "blade_" + m.equipUid(), m.toUid() == ctx.source().uid ? 1 : 0);
                }),
                on("strike", TRIGGER).oncePerTurn().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> up(ctx.source()) && (e instanceof DuelEvent.Equipped q && q.monsterUid() == ctx.source().uid
                                || e instanceof DuelEvent.EquipMoved m && m.toUid() == ctx.source().uid))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)),
                on("discard_blade", IGNITION).oncePerTurn()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp()
                                && ctx.equippedMonster(c) == ctx.source()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToGraveyard(ctx.target(0)); }),
                on("riposte", TRIGGER).optional().canMissTiming().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> {
                            if (!up(ctx.source()) || !(e instanceof DuelEvent.CardMoved m) || !m.from().isOnField()
                                    || m.to() != ZoneType.GRAVEYARD || ctx.cardCounter(ctx.source(), "blade_" + m.uid()) != 1) return false;
                            CardInstance c = ctx.state().card(m.uid());
                            return c != null && ctx.leftTheFieldEquipped(c);
                        })
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(StorScriptsH::destroyTarget));

        // The Winged Dragon of Ra — Cannot be Special Summoned. Requires 3 Tributes to Normal Summon (cannot be Normal Set). This
        // card's Normal Summon cannot be negated. When Normal Summoned, other cards and effects cannot be activated. When this
        // card is Normal Summoned: You can pay LP so that you only have 100 left; this card gains ATK/DEF equal to the amount of
        // LP paid. You can pay 1000 LP, then target 1 monster on the field; destroy that target.
        card(r, 10000010L,
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("three", RestrictionKind.MUST_TRIBUTE_THREE, (ctx, c) -> true),
                rule("silent", RestrictionKind.NO_ACTIVATION_ON_NORMAL_SUMMON, Filters.self()),
                // clé « unanswerable… » : le moteur ne laisse rien chaîner à ce maillon
                on("unanswerable_pay", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .cost(Cost.of(ctx -> me(ctx).lifePoints() >= 100, ctx -> {
                            int paid = me(ctx).lifePoints() - 100;
                            ctx.setCostValue(paid);
                            ctx.payLifePoints(paid);
                        }))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), ctx.costValue(), ctx.costValue()); }),
                on("burn", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.payLp(1000))
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(StorScriptsH::destroyTarget));

        // Frozen Fitzgerald — 1 DARK Tuner + 1 non-Tuner Beast-Type monster. If this card attacks, your opponent cannot activate
        // any Spell or Trap Cards until the end of the Damage Step. When this card is destroyed by battle and sent to the
        // Graveyard, while you control no monsters, you can discard 1 card to Special Summon this card from the Graveyard in
        // face-up Defense Position.
        card(r, 94515289L,
                rule("freeze", RestrictionKind.LOCKS_SPELL_TRAPS_WHILE_ATTACKING, Filters.self()),
                on("thaw", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).monsters().isEmpty()
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && freeZone(ctx))
                                ctx.specialSummon(self, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Ape Fighter — If this card destroys an opponent's monster by battle: This card gains 300 ATK. If this card does not
        // attack during your turn, the ATK gained from this effect returns to 0 during the End Phase of that turn.
        card(r, 41098335L,
                trackFoe(),
                on("fury", TRIGGER).allowedInDamageStep().when(StorScriptsH::killedFoe)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.setCardCounter(ctx.source(), "fury", ctx.cardCounter(ctx.source(), "fury") + 1); }),
                on("calm", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller()
                            && ctx.source().attacksThisTurn() == 0) ctx.setCardCounter(ctx.source(), "fury", 0);
                }),
                on("strength", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * ctx.cardCounter(ctx.source(), "fury"), ctx -> 0));

        // Roaring Earth — If a Beast-Type monster you control attacks a Defense Position monster, inflict piercing battle damage
        // to your opponent. If you inflict battle damage to your opponent with this effect: Target 1 face-up monster your
        // opponent controls; that target loses 500 ATK and DEF. (This remains even if this card leaves the field.)
        CardFilter myBeast = (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.BEAST;
        card(r, 4587638L,
                on("activate", CARD_ACTIVATION),
                rule("quake", RestrictionKind.PIERCING, myBeast),
                on("tremor", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.BattleDamage d) || d.player() != ctx.opponent() || d.victimUid() < 0
                                    || !ctx.source().isFaceUp()) return false;
                            CardInstance a = ctx.state().card(d.sourceUid()), v = ctx.state().card(d.victimUid());
                            if (a == null || v == null || a.controller() != ctx.controller() || !a.data.isMonster()
                                    || ctx.race(a) != MonsterRace.BEAST) return false;
                            BattlePosition p = v.zone() == ZoneType.MONSTER_ZONE ? v.position() : ctx.battleDestructionPosition(v);
                            return p != null && p.isDefense();
                        })
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, -500, -500);
                        }));
    }

    // ---- aides ----

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    /** Monstres « Malefic » à procédure de bannissement : unique, seul attaquant, détruit sans Magie de Terrain. */
    private static EffectDefinition.Builder[] malefic(CardFilter material, EffectDefinition.Builder... from) {
        java.util.List<EffectDefinition.Builder> all = new java.util.ArrayList<>(List.of(
                on("procedure", CONTINUOUS).banishingProcedure(1, material),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                rule("unique", RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD, (ctx, c) -> Filters.isArchetype(c, MALEFIC)),
                rule("alone", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller()),
                rule("needs_field", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> fieldSpell(ctx))));
        all.addAll(List.of(from));
        return all.toArray(EffectDefinition.Builder[]::new);
    }

    private static boolean fieldSpell(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(f -> f.zone() == ZoneType.FIELD_ZONE && f.isFaceUp());
    }

    /** Retient l'adversaire de combat de la source (les monstres sont détruits avant les déclencheurs). */
    private static EffectDefinition.Builder trackFoe() {
        return on("track", CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.evenIfNegated((ctx, e) -> {
            if (!(e instanceof DuelEvent.AttackDeclared a)) return;
            int foe = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : -1;
            ctx.setCardCounter(ctx.source(), "foe", foe + 1);
        }));
    }

    private static boolean killedFoe(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source()) && ctx.cardCounter(ctx.source(), "foe") == d.uid() + 1;
    }

    /** Tiki Curse : le monstre adverse qui vient de combattre un autre de vos Pièges-Monstres ou de ceux de l'adversaire. */
    private static CardInstance cursed(EffectContext ctx) {
        int[] b = ctx.lastBattle();
        if (b == null || b[1] < 0 || !ctx.source().isTrapMonster()) return null;
        for (int i = 0; i < 2; i++) {
            CardInstance trap = ctx.state().card(b[i]), foe = ctx.state().card(b[1 - i]);
            if (trap != null && foe != null && trap.uid != ctx.source().uid && trap.data.isTrap()
                    && foe.zone() == ZoneType.MONSTER_ZONE && foe.controller() == ctx.opponent()) return foe;
        }
        return null;
    }

    private static EffectDefinition.Builder trapMonster(Attribute attribute, int atk, int def) {
        MonsterData as = new MonsterData(MonsterFrame.EFFECT, Set.of(), attribute, MonsterRace.ROCK, 4, atk, def);
        return on("activate", CARD_ACTIVATION).specialSummons()
                .condition(StorScriptsH::freeZone)
                .resolve(ctx -> ctx.specialSummonAsTrapMonster(as, ctx.choosePosition(ctx.source())));
    }

    private static List<CardInstance> breeze(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().attribute() == Attribute.WIND
                && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<String> raceKeys() {
        return java.util.Arrays.stream(MonsterRace.values()).map(x -> "ygocraft.race." + x.name().toLowerCase(java.util.Locale.ROOT)).toList();
    }

    private static void retype(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changeRaceWhileFaceUp(t, MonsterRace.values()[ctx.costValue()]);
    }

    private static void raiseLevel(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        int cards = me(ctx).hand().size();
        if (cards > 0 && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changeLevelThisTurn(t, cards);
    }

    private static void destroyTarget(EffectContext ctx) {
        if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
    }

    private static void summonTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t) && freeZone(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean freeZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
}
