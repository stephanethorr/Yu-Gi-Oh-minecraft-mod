package com.ygocraft.cards.rgbt;

import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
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
import java.util.Set;

/** Raging Battle, lot F : Infernity, Skull Flame, X-Saber, Immortels liés à la terre, Ojama, decks de démarrage. */
public final class RgbtScriptsF {
    private RgbtScriptsF() {}

    static final CardData ROCKSTONE_TOKEN = CardData.monster(51987572L, "Rockstone Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.ROCK, 1, 0, 0), "");

    static void register(CardScriptRegistry r) {
        infernity(r);
        skullFlame(r);
        sabers(r);
        synchros(r);
        immortals(r);
        ojamas(r);
        others(r);
    }

    // ------------------------------------------------------------------ Infernity

    private static void infernity(CardScriptRegistry r) {
        // Infernity Dwarf — While you have no cards in your hand, if a monster you control attacks a Defense Position monster,
        // inflict piercing battle damage to your opponent.
        add(r, 25171661L, rule("pierce", RestrictionKind.PIERCING, (ctx, c) -> c.controller() == ctx.controller() && me(ctx).hand().isEmpty()));

        // Infernity Guardian — While you have no cards in your hand, this face-up card cannot be destroyed by battle or by card effects.
        CardFilter guarded = (ctx, c) -> c == ctx.source() && me(ctx).hand().isEmpty();
        add(r, 51566770L, rule("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, guarded),
                rule("effect", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, guarded));

        // Infernity Archfiend — When you draw this card, if you have no other cards in your hand: You can reveal this card; Special
        // Summon this card from your hand. When this card is Special Summoned: You can add 1 "Infernity" card from your Deck to your
        // hand. You must have no cards in your hand to activate and to resolve this effect.
        CardFilter infernity = (ctx, c) -> Filters.isArchetype(c, "Infernity");
        add(r, 99177923L,
                on("drawn", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDrawn d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.HAND)
                        .condition(ctx -> me(ctx).hand().size() == 1 && me(ctx).hand().contains(ctx.source()) && me(ctx).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.reveal(ctx.source())))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.HAND || me(ctx).hand().size() != 1 || me(ctx).freeMonsterZone() < 0) return;
                            ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                on("search", EffectType.TRIGGER).optional().when(RgbtScriptsF::specialSummonedSelf)
                        .condition(ctx -> me(ctx).hand().isEmpty() && !deck(ctx, infernity).isEmpty())
                        .resolve(ctx -> {
                            if (!me(ctx).hand().isEmpty()) return;
                            search(ctx, deck(ctx, infernity), 1);
                        }));
    }

    // ------------------------------------------------------------------ Skull Flame

    private static void skullFlame(CardScriptRegistry r) {
        CardFilter flame = (ctx, c) -> Filters.hasName(c, "Skull Flame");
        CardFilter head = (ctx, c) -> Filters.hasName(c, "Burning Skull Head");

        // Supersonic Skull Flame — This card cannot be Normal Summoned or Set. This card can only be Special Summoned by removing from
        // play 1 "Skull Flame" from your Graveyard. Once per turn, you can inflict 400 damage to your opponent for each "Burning Skull
        // Head" in your Graveyard. When this card is sent from the field to the Graveyard, you can Special Summon 1 "Skull Flame" from
        // your Graveyard.
        add(r, 63804806L,
                on("procedure", EffectType.CONTINUOUS).banishingProcedure(1, flame),
                rule("only", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> true),
                on("burn", EffectType.IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> !grave(ctx, head).isEmpty())
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 400 * grave(ctx, head).size())),
                on("revive", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !revivable(ctx, grave(ctx, flame)).isEmpty())
                        .resolve(ctx -> summonOne(ctx, revivable(ctx, grave(ctx, flame)))));

        // Skull Flame — Once per turn, you can Special Summon 1 "Burning Skull Head" from your hand. You cannot conduct your Battle
        // Phase the turn you activate this effect. You can add 1 "Burning Skull Head" from your Graveyard to your hand instead of
        // conducting a normal draw in your Draw Phase.
        add(r, 99899504L,
                on("head", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.state().phase() == Phase.MAIN1 && me(ctx).freeMonsterZone() >= 0
                                && !revivable(ctx, hand(ctx, head)).isEmpty())
                        .cost(Cost.of(Condition.ALWAYS, EffectContext::noBattlePhaseThisTurn))
                        .resolve(ctx -> summonOne(ctx, revivable(ctx, hand(ctx, head)))),
                on("recall", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.normalDrawPending()
                                && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        .condition(ctx -> !grave(ctx, head).isEmpty())
                        .cost(Cost.of(EffectContext::normalDrawPending, EffectContext::skipNormalDraw))
                        .resolve(ctx -> {
                            List<CardInstance> found = grave(ctx, head);
                            if (!found.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                        }));

        // Burning Skull Head — When this card is Special Summoned from your hand, inflict 1000 damage to your opponent. You can remove
        // from play this face-up card you control to return 1 removed from play "Skull Flame" to its owner's Graveyard.
        add(r, 26293219L,
                on("burn", EffectType.TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> specialSummonedSelf(ctx, e) && ctx.arrivedFrom(ctx.source()) == ZoneType.HAND)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)),
                on("return", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE, ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && flame.test(ctx, c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToGraveyard(ctx.target(0)); }));
    }

    // ------------------------------------------------------------------ X-Saber

    private static void sabers(CardScriptRegistry r) {
        // X-Saber Airbellum — If this card inflicts battle damage to your opponent by a direct attack: Discard 1 random card from
        // your opponent's hand.
        r.register(new SimpleScript(90508760L, List.of(on("discard", EffectType.TRIGGER)
                .when((ctx, e) -> dealtDamage(ctx, e) && ((DuelEvent.BattleDamage) e).victimUid() == -1)
                .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).makesDiscard().build())));

        // X-Saber Galahad — If this card attacks an opponent's monster, this card gains 300 ATK during the Damage Step only. If this
        // card is attacked by an opponent's monster, this card loses 500 ATK during the Damage Step only. When this card is selected
        // as an attack target, you can Tribute another "Saber" monster to negate the attack.
        add(r, 50604950L,
                on("atk", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.state().battleStep() != BattleStep.DAMAGE ? 0
                        : ctx.attacker() == ctx.source() && ctx.attackTarget() != null ? 300
                        : ctx.attackTarget() == ctx.source() && ctx.attacker() != null ? -500 : 0, ctx -> 0),
                on("parry", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid)
                        .cost(Cost.choose("ygocraft.select.tribute_cost",
                                ctx -> me(ctx).monsters().stream().filter(m -> m != ctx.source() && m.isFaceUp() && Filters.isArchetype(m, "Saber")).toList(),
                                1, (ctx, cards) -> cards.forEach(ctx::tribute)))
                        .resolve(EffectContext::negateAttack));

        // Pride of the Weak — When a Level 2 or lower monster you control destroys an opponent's monster by battle and sends it to the
        // Graveyard, if you have no cards in your hand, draw 2 cards.
        add(r, 86016245L, on("draw", EffectType.TRIGGER).drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().isFaceUp()
                        && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && me(ctx).hand().isEmpty() && weakKill(ctx, d.uid()))
                .resolve(ctx -> {
                    if (ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && me(ctx).hand().isEmpty())
                        ctx.draw(ctx.controller(), 2);
                }));

        // Gottoms' Emergency Call — If a face-up "X-Saber" monster is on the field: Target 2 "X-Saber" monsters in any Graveyard;
        // Special Summon both to your side of the field.
        CardFilter xSaber = (ctx, c) -> c.data.isMonster() && Filters.isArchetype(c, "X-Saber");
        add(r, 13504844L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && freeZones(ctx) >= 2
                        && ctx.state().monstersOnField().stream().anyMatch(m -> m.isFaceUp() && xSaber.test(ctx, m)))
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && xSaber.test(ctx, c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    List<CardInstance> valid = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    List<BattlePosition> positions = valid.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < valid.size() && me(ctx).freeMonsterZone() >= 0; i++)
                        ctx.specialSummon(valid.get(i), ctx.controller(), positions.get(i));
                }));
    }

    // ------------------------------------------------------------------ Synchro et Syntoniseurs

    private static void synchros(CardScriptRegistry r) {
        // Road Warrior — "Road Synchron" + 2 or more non-Tuner monsters. Once per turn: You can Special Summon 1 Level 2 or lower
        // Warrior or Machine-Type monster from your Deck.
        CardFilter small = (ctx, c) -> c.data.isMonster() && c.data.monster().hasLevel() && c.data.monster().levelAtMost(2)
                && (c.data.monster().race() == MonsterRace.WARRIOR || c.data.monster().race() == MonsterRace.MACHINE);
        add(r, 2322421L, on("recruit", EffectType.IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !revivable(ctx, deck(ctx, small)).isEmpty())
                .resolve(ctx -> {
                    summonOne(ctx, revivable(ctx, deck(ctx, small)));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // X-Saber Urbellum — When this card inflicts Battle Damage to your opponent while they have 4 or more cards in their hand,
        // place 1 random card from their hand on top of their Deck.
        add(r, 80108118L, on("bounce", EffectType.TRIGGER)
                .when((ctx, e) -> dealtDamage(ctx, e) && ctx.state().player(ctx.opponent()).hand().size() >= 4)
                .resolve(ctx -> {
                    List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                    if (hand.size() >= 4) ctx.sendToDeckTop(hand.get(ctx.randomIndex(hand.size())));
                }));

        // Road Synchron — When using this card as Synchro Material for the Synchro Summon of a monster other than "Road Warrior",
        // reduce this card's Level by 2. If this card attacks, at the end of the Damage Step: Increase its Level by 1 until the end of
        // this turn.
        add(r, 71971554L,
                rule("material", RestrictionKind.SYNCHRO_LEVEL_MINUS_TWO, (ctx, synchro) -> !synchro.data.name().equals("Road Warrior")),
                // l'attaquant n'est plus désigné à la fin du Damage Step : retenu à la déclaration
                on("memory", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared d && d.attackerUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "attacked", ctx.state().turnNumber());
                }),
                on("rev", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && ctx.cardCounter(ctx.source(), "attacked") == ctx.state().turnNumber())
                        .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.setCardCounter(ctx.source(), "attacked", 0)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.MONSTER_ZONE && self.isFaceUp()) ctx.setLevelThisTurn(self, ctx.level(self) + 1);
                        }));

        // Powered Tuner — This card gains 500 ATK for each face-up Tuner monster on the field.
        add(r, 50621530L, on("atk", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * (int) ctx.state().monstersOnField()
                .stream().filter(m -> m.isFaceUp() && m.data.monster() != null && m.data.monster().isTuner()).count(), ctx -> 0));

        // Ally of Justice Catastor — 1 Tuner + 1+ non-Tuner monsters. At the start of the Damage Step, if this card battles a face-up
        // non-DARK monster: Destroy that monster.
        add(r, 26593852L, on("purge", EffectType.TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && nonDarkFoe(ctx) != null)
                .resolve(ctx -> {
                    CardInstance m = nonDarkFoe(ctx);
                    if (m != null) ctx.destroy(m);
                }));
    }

    // ------------------------------------------------------------------ Immortels liés à la terre

    private static void immortals(CardScriptRegistry r) {
        // Earthbound Immortal Aslla piscu — There can only be 1 "Earthbound Immortal" monster on the field. If there is no face-up
        // Field Spell Card on the field, destroy this card. Your opponent cannot target this card for attacks. This card can attack
        // your opponent directly. When this face-up card leaves the field, except by its own effect: Destroy as many face-up monsters
        // your opponent controls as possible, and if you do, inflict 800 damage to your opponent for each monster destroyed.
        List<EffectDefinition> aslla = new ArrayList<>(immortal());
        aslla.add(on("wrath", EffectType.TRIGGER).inflictsDamage(DamageThreat.OPPONENT).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when(TriggerWhen.by((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.MONSTER_ZONE && !m.to().isOnField()
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()) && !ctx.leftByOwnRule(ctx.source()),
                        (ctx, e) -> ctx.controllerWhenItLeftTheField(ctx.source())))
                .resolve(ctx -> {
                    List<CardInstance> victims = ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
                    ctx.destroyAll(victims);
                    long destroyed = victims.stream().filter(v -> v.zone() != ZoneType.MONSTER_ZONE).count();
                    if (destroyed > 0) ctx.inflictDamage(ctx.opponent(), 800 * (int) destroyed);
                }).build());
        r.register(new SimpleScript(10875327L, aslla));

        // Earthbound Immortal Ccapac Apu — … Your opponent's monsters cannot target this card for attacks. This card can attack
        // directly. If this card destroys an opponent's monster by battle: Inflict damage to your opponent equal to the destroyed
        // monster's original ATK.
        List<EffectDefinition> ccapac = new ArrayList<>(immortal());
        ccapac.add(on("devour", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> killed(ctx, e) && victimAtk(ctx, ((DuelEvent.CardDestroyed) e).uid()) > 0)
                .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.setCostValue(ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                        .filter(c -> c.owner == ctx.opponent()).reduce((x, y) -> y).map(c -> victimAtk(ctx, c.uid)).orElse(0))))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())).build());
        r.register(new SimpleScript(46263076L, ccapac));
    }

    public static List<EffectDefinition> immortal() {
        CardFilter immortals = (ctx, c) -> Filters.isArchetype(c, "Earthbound Immortal");
        return List.of(
                rule("unique", RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD, immortals).build(),
                rule("field", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    for (int p = 0; p < 2; p++) {
                        CardInstance f = ctx.state().player(p).fieldZone();
                        if (f != null && f.isFaceUp()) return true;
                    }
                    return false;
                }).build(),
                rule("hidden", RestrictionKind.CANNOT_BE_ATTACKED, Filters.self()).build(),
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build());
    }

    private static int victimAtk(EffectContext ctx, int uid) {
        CardInstance v = ctx.state().card(uid);
        return v == null ? 0 : Math.max(0, ctx.originalAtk(v));
    }

    // ------------------------------------------------------------------ Ojama

    static boolean ojama(CardInstance c) { return Filters.isArchetype(c, "Ojama") || Filters.hasName(c, "Ojamuscle"); }

    private static void ojamas(CardScriptRegistry r) {
        CardFilter ojamaMonster = (ctx, c) -> c.data.isMonster() && ojama(c);
        CardFilter any = (ctx, c) -> ojama(c);

        // Ojama Red — When this card is Normal Summoned: You can Special Summon up to 4 "Ojama" monsters from your hand in Attack
        // Position.
        add(r, 37132349L, on("rally", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !revivable(ctx, hand(ctx, ojamaMonster)).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = revivable(ctx, hand(ctx, ojamaMonster));
                    int max = Math.min(Math.min(4, found.size()), freeZones(ctx));
                    if (max < 1) return;
                    for (CardInstance c : ctx.select("ygocraft.select.special_summon", found, 1, max))
                        ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }));

        // Ojama Blue — When this card is destroyed by battle and sent to the GY: You can add 2 "Ojama" cards from your Deck to your hand.
        add(r, 64627453L, on("search", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> deck(ctx, any).size() >= 2)
                .resolve(ctx -> { if (deck(ctx, any).size() >= 2) search(ctx, deck(ctx, any), 2); }));

        // Ojama Country — Once per turn, you can send 1 "Ojama" card from your hand to the Graveyard to Special Summon 1 "Ojama"
        // monster from your Graveyard. While you control a face-up "Ojama" monster, switch the original ATK and DEF of all monsters
        // on the field. ("Ojama" can include "Ojamuscle".)
        add(r, 90011152L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("revive", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp() && me(ctx).freeMonsterZone() >= 0
                                && (!revivable(ctx, grave(ctx, ojamaMonster)).isEmpty() || !hand(ctx, ojamaMonster).isEmpty()))
                        .cost(Cost.sending(Cost.chooseSet("ygocraft.select.ojama_send", ctx -> hand(ctx, any), 1,
                                ctx -> !revivable(ctx, grave(ctx, ojamaMonster)).isEmpty() || !hand(ctx, ojamaMonster).isEmpty(),
                                (ctx, chosen) -> !revivable(ctx, grave(ctx, ojamaMonster)).isEmpty() || chosen.getFirst().data.isMonster(),
                                (ctx, cards) -> cards.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> summonOne(ctx, revivable(ctx, grave(ctx, ojamaMonster)))),
                rule("swap", RestrictionKind.SWAP_ORIGINAL_STATS,
                        (ctx, c) -> me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && ojama(m))));
    }

    // ------------------------------------------------------------------ Autres

    private static void others(CardScriptRegistry r) {
        // Beast King Barbaros — You can Normal Summon/Set this card without Tributing, but its original ATK becomes 1900. You can
        // Tribute 3 monsters to Tribute Summon (but not Set) this card. If Summoned this way: Destroy all cards your opponent controls.
        r.register(new SimpleScript(78651105L, List.of(
                rule("free", RestrictionKind.MAY_SUMMON_WITHOUT_TRIBUTES, (ctx, c) -> false).build(),
                rule("three", RestrictionKind.MAY_TRIBUTE_THREE, (ctx, c) -> false).build(),
                RdsScriptsE.originalStatsSetBySummon("weakened",
                        ctx -> ctx.cardCounter(ctx.source(), com.ygocraft.engine.DuelEngine.NO_TRIBUTE_KEY) > 0, ctx -> 1900, null),
                on("stampede", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE
                                && ctx.tributesForSummon(ctx.source()) == 3)
                        .resolve(ctx -> {
                            PlayerState foe = ctx.state().player(ctx.opponent());
                            List<CardInstance> all = new ArrayList<>(foe.monsters());
                            foe.spellTraps().stream().filter(c -> !all.contains(c)).forEach(all::add);
                            ctx.destroyAll(all);
                        }).build())));

        // Winged Kuriboh LV9 — Activate only as Chain Link 3 or higher (Quick Effect): You can Special Summon this card from your hand.
        // Spell Cards that have been activated are banished instead of being sent to the GY. The ATK/DEF of this card are each equal to
        // the number of Spells in your opponent's GY x 500. You can only control 1 "Winged Kuriboh LV9".
        java.util.function.ToIntFunction<EffectContext> spells =
                ctx -> 500 * (int) ctx.state().player(ctx.opponent()).graveyard().stream().filter(c -> c.data.isSpell()).count();
        add(r, 33776734L,
                on("swoop", EffectType.QUICK).fromHand().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().chain().size() >= 2 && me(ctx).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                rule("banish", RestrictionKind.BANISH_INSTEAD, (ctx, c) -> c.data.isSpell() && (c.data.spellType() != com.ygocraft.engine.card.SpellType.PENDULUM || ctx.activatedAsScale(c)) && c.zone().isOnField() && c.isFaceUp()),
                on("stats", EffectType.CONTINUOUS).originalStats(spells, spells),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, Filters.self()));

        // Emperor Sem — Each time you Tribute Summon a monster, each player can select 1 card from their Graveyard and return it to
        // the top of their Deck.
        add(r, 21672573L, on("return", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE && s.player() == ctx.controller()
                        && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                .resolve(ctx -> {
                    List<CardInstance> chosen = new ArrayList<>();
                    for (int p : new int[]{ctx.state().turnPlayer(), 1 - ctx.state().turnPlayer()})
                        chosen.addAll(ctx.select(p, "ygocraft.select.grave_to_deck_top", ctx.state().player(p).graveyard(), 0, 1));
                    chosen.forEach(ctx::sendToDeckTop);
                }));

        // Rockstone Warrior — You take no Battle Damage from battles involving this card. When this attacking card is destroyed by
        // battle and sent to the Graveyard, Special Summon 2 "Rockstone Tokens". These Tokens cannot be Tributed for a Tribute Summon.
        // « attaquant » = détruit au combat pendant le tour de son contrôleur
        add(r, 51987571L,
                rule("safe", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, Filters.self()),
                on("rubble", EffectType.TRIGGER).allowedInDamageStep().specialSummons()
                        .when(TriggerWhen.by((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                        && ctx.source().zone() == ZoneType.GRAVEYARD
                                        && ctx.state().turnPlayer() == ctx.controllerWhenItLeftTheField(ctx.source()),
                                (ctx, e) -> ctx.controllerWhenItLeftTheField(ctx.source())))
                        .resolve(ctx -> {
                            if (freeZones(ctx) < 2) return;
                            BattlePosition pos = ctx.choosePosition(ctx.state().detached(ROCKSTONE_TOKEN, ctx.controller()));
                            for (int i = 0; i < 2; i++) {
                                List<CardInstance> before = List.copyOf(me(ctx).monsters());
                                if (!ctx.specialSummonToken(ROCKSTONE_TOKEN, ctx.controller(), pos)) return;
                                me(ctx).monsters().stream().filter(m -> !before.contains(m)).forEach(t -> ctx.forbidTribute(t, true));
                            }
                        }));

        // Level Warrior — If there are no monsters on the field, you can Normal Summon this card as a Level 2 monster. If your
        // opponent controls a monster and you control no monsters, you can Special Summon this card (from your hand) as a Level 4 monster.
        add(r, 97385276L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()),
                on("level", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance self = ctx.source();
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != self.uid) return;
                    if (ctx.summonedByOwnProcedure(self)) {
                        ctx.setCardCounter(self, com.ygocraft.engine.DuelEngine.LEVEL_FIXED_KEY, 4);
                    } else if (s.type() == SummonType.NORMAL && ctx.state().monstersOnField().size() == 1) {
                        ctx.applyOutsideChain(later -> {
                            if (later.chooseOption(later.controller(), "ygocraft.select.level_warrior",
                                    List.of("ygocraft.option.level_2", "ygocraft.option.level_3")) == 0)
                                later.setCardCounter(later.source(), com.ygocraft.engine.DuelEngine.LEVEL_FIXED_KEY, 2);
                        });
                    }
                }));

        // Strong Wind Dragon — Cannot be destroyed by battle with a monster that has the same ATK. If this card is Tribute Summoned
        // by Tributing a Dragon-Type monster: It gains ATK equal to half the original ATK of the Tributed monster. If this card attacks
        // a Defense Position monster, inflict piercing battle damage to your opponent.
        add(r, 23770284L,
                rule("equal", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    if (c != ctx.source()) return false;
                    CardInstance foe = ctx.attacker() == c ? ctx.attackTarget() : ctx.attackTarget() == c ? ctx.attacker() : null;
                    return foe != null && ctx.effectiveAtk(foe) == ctx.effectiveAtk(c);
                }),
                rule("pierce", RestrictionKind.PIERCING, Filters.self()),
                on("devour", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || s.type() != SummonType.TRIBUTE) return;
                    int gain = ctx.tributesOf(ctx.source()).stream().filter(t -> t.data.monster().race() == MonsterRace.DRAGON)
                            .mapToInt(t -> Math.max(0, t.data.monster().atk()) / 2).sum();
                    if (gain > 0) ctx.modifyStats(ctx.source(), gain, 0);
                }));

        // Emissary from Pandemonium — This card cannot be Special Summoned. You can Normal Summon this card with 1 Tribute. If you
        // do, it becomes Level 5 and its original ATK and DEF are halved.
        r.register(new SimpleScript(42685062L, List.of(
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> true).build(),
                rule("one", RestrictionKind.MAY_TRIBUTE_ONE, (ctx, c) -> false).build(),
                rule("no_set", RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET, (ctx, c) -> false).build(),
                RdsScriptsE.originalStatsSetBySummon("halved", ctx -> ctx.tributesForSummon(ctx.source()) == 1, ctx -> 1300, ctx -> 900),
                on("level", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.tributesForSummon(ctx.source()) == 1)
                        ctx.setCardCounter(ctx.source(), com.ygocraft.engine.DuelEngine.LEVEL_FIXED_KEY, 5);
                }).build())));

        // Battlestorm — This card gains 100 ATK for each Winged Beast-Type monster you control. Once per turn: You can target 1
        // Spell/Trap Card your opponent controls; destroy that target. You must control 3 or more Winged Beast-Type monsters to
        // activate and to resolve this effect.
        add(r, 69695704L,
                on("flock", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> 100 * wingedBeasts(ctx), ctx -> 0),
                on("storm", EffectType.IGNITION).oncePerTurn().destroysTargets()
                        .condition(ctx -> wingedBeasts(ctx) >= 3)
                        .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            if (wingedBeasts(ctx) >= 3 && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static List<CardInstance> hand(EffectContext ctx, CardFilter f) { return me(ctx).hand().stream().filter(c -> f.test(ctx, c)).toList(); }

    private static List<CardInstance> deck(EffectContext ctx, CardFilter f) { return me(ctx).deck().stream().filter(c -> f.test(ctx, c)).toList(); }

    private static List<CardInstance> grave(EffectContext ctx, CardFilter f) { return me(ctx).graveyard().stream().filter(c -> f.test(ctx, c)).toList(); }

    private static List<CardInstance> revivable(EffectContext ctx, List<CardInstance> cards) {
        return cards.stream().filter(ctx::canBeSpecialSummoned).toList();
    }

    /** Zones Monstre principales libres du contrôleur. */
    private static int freeZones(EffectContext ctx) {
        return (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
    }

    private static void summonOne(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    private static void search(EffectContext ctx, List<CardInstance> found, int n) {
        if (found.size() < n) return;
        for (CardInstance c : ctx.select("ygocraft.select.search_deck", found, n, n)) ctx.returnToHand(c);
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean dealtDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent() && b.amount() > 0;
    }

    /** Ce monstre vient de détruire au combat un monstre de l'adversaire. */
    private static boolean killed(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent());
    }

    private static boolean specialSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL;
    }

    private static boolean weakKill(EffectContext ctx, int victim) {
        CardInstance v = ctx.state().card(victim);
        return v != null && v.owner == ctx.opponent() && v.zone() == ZoneType.GRAVEYARD && me(ctx).monsters().stream()
                .anyMatch(m -> m.isFaceUp() && ctx.level(m) >= 1 && ctx.levelAtMost(m, 2) && ctx.destroyedByBattleThisTurn(m).contains(v));
    }

    private static int wingedBeasts(EffectContext ctx) {
        return (int) me(ctx).monsters().stream().filter(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.WINGED_BEAST).count();
    }

    private static CardInstance nonDarkFoe(EffectContext ctx) {
        CardInstance self = ctx.source(), a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance foe = a == self ? t : t == self ? a : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && foe.isFaceUp() && !ctx.hasAttribute(foe, Attribute.DARK) ? foe : null;
    }
}
