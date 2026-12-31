package com.ygocraft.cards.docs;

import static com.ygocraft.cards.core.CoreScriptsG.jump;
import static com.ygocraft.cards.core.CoreScriptsG.kaijuCost;
import static com.ygocraft.cards.core.CoreScriptsG.kaijuCounters;
import static com.ygocraft.cards.core.CoreScriptsG.kaijuProcedure;
import static com.ygocraft.cards.core.CoreScriptsG.onlyOneKaiju;
import static com.ygocraft.cards.core.CoreScriptsG.wreck;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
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
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Dimension of Chaos, lot F : Kozmo, Kaiju et cartes diverses. */
final class DocsScriptsF {
    private DocsScriptsF() {}

    private static final String KOZMO = "Kozmo", KAIJU = "Kaiju", DESKBOT = "Deskbot";
    private static final String KAIJU_COUNTER = EffectContext.KAIJU_COUNTER;
    private static final CardData DOG_TOKEN = CardData.monster(29491335L, "DOG Fighter Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.DARK, MonsterRace.MACHINE, 6, 2000, 2400), "");
    private static final CardData RADIAN_TOKEN = CardData.monster(28674153L, "Radian Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.DARK, MonsterRace.FIEND, 7, 2800, 0), "");

    static void register(CardScriptRegistry r) {
        kozmo(r);
        kaiju(r);
        monsters(r);
        others(r);
    }

    // ------------------------------------------------------------------ Kozmo

    private static void kozmo(CardScriptRegistry r) {
        // Kozmo Strawman
        add(r, 56907986L,
                jump("straw_jump", 3),
                on("straw_recall", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .cost(Cost.payLp(500))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                                && c.data.isMonster() && Filters.isArchetype(c, KOZMO) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.canBeSpecialSummoned(t)
                                    || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            ctx.negateEffects(t);
                            ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber());
                        }));

        // Kozmoll Wickedwitch
        add(r, 93302695L,
                jump("wicked_jump", 5),
                on("wicked_shield", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.payLp(1000))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            CardFilter me = same(self);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, me);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, me);
                        }));

        // Kozmo DOG Fighter
        add(r, 29491334L,
                on("dog_token", TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.step() == null
                                && p.timing() == null && up(ctx.source()))
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .resolve(ctx -> {
                            if (room(ctx)) ctx.specialSummonToken(DOG_TOKEN, ctx.controller(),
                                    tokenPosition(ctx));
                        }),
                wreck("grave_dog", 5));

        // Kozmo Dark Destroyer
        add(r, 55885348L,
                rule("veil", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self()),
                on("dark_break", TRIGGER).optional().allowedInDamageStep().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }),
                wreck("grave_dark", 7));

        // Kozmo Lightsword
        CardFilter psychicKozmo = Filters.faceUpMonster().and((ctx, c) -> ctx.race(c) == MonsterRace.PSYCHIC && Filters.isArchetype(c, KOZMO));
        CardFilter holder = (ctx, c) -> c == ctx.equippedMonster(ctx.source());
        add(r, 82270047L, List.of(
                MrdScripts.equipActivation(psychicKozmo, 500, 500), LobScripts.equipOnlyTo(psychicKozmo),
                rule("sword_twice", RestrictionKind.SECOND_ATTACK, holder).build(),
                rule("sword_no_direct", RestrictionKind.CANNOT_ATTACK_DIRECTLY, holder.and((ctx, c) -> c.attacksThisTurn() > 0)).build(),
                rule("sword_after_direct", RestrictionKind.CANNOT_ATTACK, holder.and((ctx, c) -> ctx.directAttackersThisBattlePhase().contains(c))).build(),
                rule("sword_pierce", RestrictionKind.PIERCING, holder).build(),
                on("sword_back", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.payLp(800))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source());
                        }).build()));
    }

    // ------------------------------------------------------------------ Kaiju

    private static void kaiju(CardScriptRegistry r) {
        // Radian, the Multidimensional Kaiju
        add(r, 28674152L,
                kaijuProcedure(), onlyOneKaiju(),
                on("radian_token", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx) && kaijuCounters(ctx) >= 2)
                        .cost(kaijuCost(2, ctx -> { }))
                        .resolve(ctx -> {
                            if (!room(ctx)) return;
                            List<Integer> before = mine(ctx).stream().map(c -> c.uid).toList();
                            if (!ctx.specialSummonToken(RADIAN_TOKEN, ctx.controller(), tokenPosition(ctx))) return;
                            for (CardInstance t : mine(ctx))
                                if (!before.contains(t.uid))
                                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, same(t), Integer.MAX_VALUE);
                        }));

        // Gameciel, the Sea Turtle Kaiju
        add(r, 55063751L,
                kaijuProcedure(), onlyOneKaiju(),
                on("gameciel_negate", QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                                && !Filters.hasName(ctx.respondingTo().source(), "Gameciel, the Sea Turtle Kaiju") && kaijuCounters(ctx) >= 2)
                        .cost(kaijuCost(2, ctx -> { }))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || !ctx.negateActivationOnly(link)) return;
                            CardInstance c = ctx.sourceStillThere(link);
                            if (c != null && ctx.canBanish()) ctx.banish(c);
                        }));

        // Kaiju Capture Mission
        add(r, 81057455L,
                on("activate", CARD_ACTIVATION),
                on("capture", QUICK).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && ctx.cardCounter(ctx.source(), KAIJU_COUNTER) < 3)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && Filters.isArchetype(c, KAIJU) && ctx.canBeTurnedFaceDown(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), self = ctx.source();
                            if (self.zone() != ZoneType.SPELL_TRAP_ZONE || !self.isFaceUp() || !ctx.isStillValidTarget(t) || !up(t)
                                    || !ctx.canBeTurnedFaceDown(t)) return;
                            ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                            int now = ctx.cardCounter(self, KAIJU_COUNTER);
                            if (!t.isFaceUp() && now < 3) ctx.setCardCounter(self, KAIJU_COUNTER, now + 1);
                        }),
                on("capture_draw", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn().drawsCards()
                        .when((ctx, e) -> {
                            CardInstance self = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == self.uid && self.zone() == ZoneType.GRAVEYARD
                                    && self.owner == ctx.controller() && ctx.controllerWhenItLeftTheField(self) == self.owner
                                    && ctx.sentToGraveyardByOpponentThisTurn(self);
                        })
                        .condition(ctx -> !me(ctx).deck().isEmpty())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)));
    }

    // ------------------------------------------------------------------ monstres

    private static void monsters(CardScriptRegistry r) {
        // The Legendary Fisherman III
        add(r, 44968687L,
                on("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 1
                        && Filters.hasName(mats.getFirst(), "The Legendary Fisherman")),
                rule("unbroken", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("unhurt", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, Filters.self()),
                rule("no_spells", RestrictionKind.UNAFFECTED_BY_SPELLS, Filters.self()),
                rule("no_traps", RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, Filters.self()),
                on("fisher_sweep", TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> ctx.canBanish() && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .resolve(ctx -> {
                            for (CardInstance c : List.copyOf(ctx.state().player(ctx.opponent()).monsters())) ctx.banish(c);
                            if (up(ctx.source())) ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                        }),
                on("fisher_tide", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.opponent()).banished().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> gone = List.copyOf(ctx.state().player(ctx.opponent()).banished());
                            if (gone.isEmpty()) return;
                            gone.forEach(ctx::sendToGraveyard);
                            if (gone.stream().anyMatch(c -> c.zone() == ZoneType.GRAVEYARD)) ctx.doubleNextDamageThisTurn(ctx.opponent());
                        }));

        // Performage Mirror Conductor
        add(r, 71578874L,
                on("pend_mirror", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.wasSpecialSummoned(c) && ctx.effectiveAtk(c) != ctx.effectiveDef(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.isStillValidTarget(t) || !up(t)) return;
                            int atk = ctx.effectiveAtk(t), def = ctx.effectiveDef(t), low = Math.min(atk, def);
                            ctx.modifyStatsUntil(t, low - atk, low - def, EffectContext.Until.END_OF_TURN);
                        }),
                on("mirror_swap", QUICK).oncePerTurn().allowedInDamageStep().inflictsDamage(DamageThreat.CONTROLLER)
                        .condition(ctx -> up(ctx.source()) && (ctx.state().damageTiming() == null || ctx.damageNotYetCalculated()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && !c.data.monster().isLink()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int atk = ctx.effectiveAtk(t), def = ctx.effectiveDef(t);
                            ctx.modifyStatsUntil(t, def - atk, atk - def, EffectContext.Until.END_OF_TURN);
                            ctx.inflictDamage(ctx.controller(), 500);
                        }));

        // Deskbot Jet
        add(r, 89544521L,
                on("jet_boost", CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * deskbotsOnField(ctx), ctx -> 500 * deskbotsOnField(ctx)),
                on("jet#swap", IGNITION).hardOncePerTurn().specialSummons().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && deck(ctx).stream().anyMatch(c -> deskbotMonster(c) && ctx.canBeSpecialSummoned(c)))
                        .target(Targeting.exactly(1, (ctx, c) -> myDeskbot(ctx, c) && (room(ctx) || c.zone() == ZoneType.MONSTER_ZONE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.destroy(t) || !room(ctx)) return;
                            List<CardInstance> found = deck(ctx).stream().filter(c -> deskbotMonster(c) && ctx.canBeSpecialSummoned(c)).toList();
                            if (found.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("jet#break", IGNITION).hardOncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .target(new Targeting(2, 2, (ctx, c) -> c.zone().isOnField() && c.isFaceUp(),
                                (ctx, s) -> s.stream().anyMatch(c -> myDeskbot(ctx, c))))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Old Entity Hastorr
        CardFilter arrested = (ctx, c) -> c == ctx.equippedMonster(ctx.source()) && ctx.cardCounter(ctx.source(), "hastorr") == c.uid + 1;
        add(r, 70913714L,
                on("hastorr_cling", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() == ZoneType.GRAVEYARD && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), self = ctx.source();
                            if (self.zone() != ZoneType.GRAVEYARD || !ctx.isStillValidTarget(t) || !up(t)
                                    || !ctx.equipMonsterOnSide(self, t, ctx.controller())) return;
                            ctx.setCardCounter(self, "hastorr", t.uid + 1);
                        }),
                rule("hastorr_bind", RestrictionKind.CANNOT_ATTACK, arrested),
                rule("hastorr_mute", RestrictionKind.NEGATES_EFFECTS, arrested),
                on("hastorr_seize", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.SPELL_TRAP_ZONE
                                && seized(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance t = seized(ctx);
                            if (t != null) ctx.giveControl(t, ctx.controller());
                        }));

        // Goyo Chaser
        add(r, 63364266L,
                on("chaser_boost", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * (int) ctx.state().monstersOnField().stream()
                        .filter(c -> c != ctx.source() && c.isFaceUp() && c.data.monster().frame() == MonsterFrame.SYNCHRO
                                && ctx.race(c) == MonsterRace.WARRIOR && ctx.hasAttribute(c, Attribute.EARTH)).count(), ctx -> 0),
                on("chaser_arrest", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && victim(ctx, d.uid()) != null)
                        .condition(ctx -> room(ctx) && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .anyMatch(c -> victim(ctx, c.uid) != null && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            List<CardInstance> killed = ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                    .filter(c -> victim(ctx, c.uid) != null).toList();
                            if (killed.isEmpty() || !room(ctx)) return;
                            CardInstance v = killed.getLast();
                            int atk = v.data.monster().atk();
                            if (!ctx.canBeSpecialSummoned(v) || !ctx.specialSummon(v, ctx.controller(), ctx.choosePosition(v))) return;
                            ctx.modifyStats(v, (atk + 1) / 2 - atk, 0);
                        }));

        // Toon Barrel Dragon
        add(r, 28112535L,
                rule("toon_sick", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source()
                        && (ctx.summonedThisTurn(c) || ctx.normalOrFlipSummonedThisTurn(c))),
                rule("toon_direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source()
                        && Filters.controlsToonWorld(ctx, c.controller()) && ctx.state().player(1 - c.controller()).monsters().stream()
                        .noneMatch(m -> m.isFaceUp() && toon(ctx, m))),
                on("toon_flak", IGNITION).oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            if (ctx.tossCoins(3).stream().filter(h -> h).count() >= 2) ctx.destroy(t);
                        }));

        // Red Sprinter
        Predicate<CardInstance> fiendTuner = c -> c.data.isMonster() && c.data.monster().has(MonsterAbility.TUNER)
                && c.data.monster().race() == MonsterRace.FIEND && c.data.monster().level() <= 3;
        add(r, 14886469L,
                on("sprint", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .condition(ctx -> me(ctx).monsters().stream().allMatch(c -> c == ctx.source()) && room(ctx)
                                && !handOrGrave(ctx, c -> fiendTuner.test(c) && ctx.canBeSpecialSummoned(c)).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = handOrGrave(ctx, c -> fiendTuner.test(c) && ctx.canBeSpecialSummoned(c));
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }));
    }

    // ------------------------------------------------------------------ Magies / Pièges

    private static void others(CardScriptRegistry r) {
        // First-Aid Squad
        MonsterData medic = new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.WARRIOR, 3, 1200, 400);
        add(r, 33622465L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && normalMonster(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }),
                on("grave_squad", TRIGGER).optional().canMissTiming().allowedInDamageStep().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.GRAVEYARD
                                && d.uid() != ctx.source().uid && ctx.state().card(d.uid()) != null && normalMonster(ctx.state().card(d.uid())))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD || !room(ctx)) return;
                            if (ctx.specialSummonAsNormalMonster(medic, BattlePosition.FACE_UP_DEFENSE)) ctx.banishWhenItLeaves(ctx.source());
                        }));

        // Shuffle Reborn
        add(r, 14816688L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> me(ctx).monsters().isEmpty() && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.canBeSpecialSummoned(t)
                                    || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            ctx.negateEffects(t);
                            int uid = t.uid, life = t.incarnation();
                            ctx.atEndPhase(x -> {
                                CardInstance back = x.state().card(uid);
                                if (back != null && back.zone() == ZoneType.MONSTER_ZONE && back.incarnation() == life) x.banish(back);
                            });
                        }),
                on("grave_reborn", IGNITION).hardOncePerTurn().drawsCards()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !me(ctx).deck().isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int owner = t.owner;
                            CardInstance back = ctx.shuffleIntoDeckOf(t, owner);
                            if (back == null && t.zone() != ZoneType.EXTRA_DECK) return;
                            ctx.draw(ctx.controller(), 1);
                            ctx.atEndPhase(x -> {
                                List<CardInstance> hand = x.state().player(x.controller()).hand();
                                if (hand.isEmpty() || !x.canBanish()) return;
                                x.applyOutsideChain(y -> y.banish(y.select("ygocraft.select.banish_from_hand",
                                        List.copyOf(y.state().player(y.controller()).hand()), 1, 1).getFirst()));
                            });
                        }));

        // Painful Escape
        add(r, 20513882L,
                on("activate", CARD_ACTIVATION)
                        .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                                        .filter(c -> ctx.canBeTributed(c) && !twins(ctx, c).isEmpty()).toList(), 1,
                                (ctx, chosen) -> {
                                    CardInstance t = chosen.getFirst();
                                    ctx.setCostValue(t.uid);
                                    ctx.tribute(t);
                                }))
                        .resolve(ctx -> {
                            CardInstance paid = ctx.state().card(ctx.costValue());
                            if (paid == null) return;
                            List<CardInstance> found = twins(ctx, paid);
                            if (found.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            boolean fromDeck = pick.zone() == ZoneType.DECK;
                            ctx.reveal(pick);
                            ctx.returnToHand(pick);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }));
    }

    // ------------------------------------------------------------------ commun

    /** Monstres du Deck et du Cimetière de même Type/Attribut/Niveau d'origine que {@code paid}, d'un autre nom. */
    private static List<CardInstance> twins(EffectContext ctx, CardInstance paid) {
        MonsterData p = paid.data.monster();
        if (p == null || p.level() <= 0 || p.frame() == MonsterFrame.XYZ || p.isLink()) return List.of();
        Predicate<CardInstance> twin = c -> c != paid && c.data.isMonster() && c.data.monster().race() == p.race()
                && c.data.monster().attribute() == p.attribute() && c.data.monster().level() == p.level()
                && c.data.monster().frame() != MonsterFrame.XYZ && !c.data.monster().isLink() && !c.data.name().equals(paid.data.name());
        return java.util.stream.Stream.concat(deck(ctx).stream(), me(ctx).graveyard().stream()).filter(twin).toList();
    }

    /** Monstre adverse face recto que Hastorr équipait par son effet quand il a quitté le Terrain, sinon null. */
    private static CardInstance seized(EffectContext ctx) {
        int was = ctx.previousCardCounter(ctx.source(), "hastorr") - 1;
        CardInstance t = was < 0 ? null : ctx.state().card(was);
        return t != null && up(t) && t.controller() == ctx.opponent() ? t : null;
    }

    private static CardInstance victim(EffectContext ctx, int uid) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .filter(c -> c.uid == uid && ctx.controllerWhenItLeftTheField(c) == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD).findFirst().orElse(null);
    }

    private static int deskbotsOnField(EffectContext ctx) {
        return (int) ctx.state().allCards().stream()
                .filter(c -> c.zone().isOnField() && c.isFaceUp() && Filters.isArchetype(c, DESKBOT)).count();
    }

    private static boolean myDeskbot(EffectContext ctx, CardInstance c) {
        return c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.controller() && Filters.isArchetype(c, DESKBOT);
    }

    private static boolean deskbotMonster(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, DESKBOT); }

    private static boolean toon(EffectContext ctx, CardInstance c) {
        return c.data.monster() != null && c.data.monster().has(MonsterAbility.TOON) || ctx.isToon(c);
    }

    private static boolean normalMonster(CardInstance c) {
        return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.NORMAL;
    }

    private static CardFilter same(CardInstance card) {
        int uid = card.uid, life = card.incarnation();
        return (ctx, c) -> c.uid == uid && c.incarnation() == life;
    }

    private static List<CardInstance> handOrGrave(EffectContext ctx, Predicate<CardInstance> f) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream()).filter(f).toList();
    }

    private static BattlePosition tokenPosition(EffectContext ctx) {
        return ctx.chooseOption(ctx.controller(), "ygocraft.select.position", List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1
                ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static List<CardInstance> mine(EffectContext ctx) { return List.copyOf(me(ctx).monsters()); }
    private static List<CardInstance> deck(EffectContext ctx) { return me(ctx).deck(); }
    private static boolean room(EffectContext ctx) { return me(ctx).roomForMonster(0); }
    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        add(r, id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList());
    }

    private static void add(CardScriptRegistry r, long id, List<EffectDefinition> effects) {
        r.register(new SimpleScript(id, effects));
    }
}
