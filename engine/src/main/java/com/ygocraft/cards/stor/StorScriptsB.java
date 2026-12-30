package com.ygocraft.cards.stor;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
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
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** Storm of Ragnarok, lot B : les « Nordic », les « Aesir » et quelques cartes isolées. */
final class StorScriptsB {
    private StorScriptsB() {}

    private static final String NORDIC = "Nordic", AESIR = "Aesir";

    private static final CardData BEAST_TOKEN = token(15394084L, "Nordic Beast Token", MonsterRace.BEAST, 3, 0, 0);
    private static final CardData EINHERJAR_TOKEN = token(40844553L, "Einherjar Token", MonsterRace.WARRIOR, 4, 1000, 1000);

    private static CardData token(long id, String name, MonsterRace race, int level, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, race, level, atk, def),
                "Special Summoned by a card effect.");
    }

    static void register(CardScriptRegistry r) {
        nordicMonsters(r);
        aesir(r);
        relicsAndSpells(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean nordic(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, NORDIC); }

    private static boolean aesirCard(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, AESIR); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean twoZones(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters().size() <= 3; }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> theirs(EffectContext ctx) { return ctx.state().player(ctx.opponent()).monsters(); }

    private static boolean ownAesir(EffectContext ctx, CardInstance c) { return monsterUp(c) && c.controller() == ctx.controller() && aesirCard(c); }

    private static Targeting aesirTarget() { return Targeting.exactly(1, (ctx, c) -> ownAesir(ctx, c)); }

    private static boolean ownNordicOrAesir(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && c.controller() == ctx.controller() && (nordic(c) || aesirCard(c));
    }

    private static boolean self(EffectContext ctx, DuelEvent e, SummonType type) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == type;
    }

    private static boolean normalSummonedSelf(EffectContext ctx, DuelEvent e) {
        return self(ctx, e, SummonType.NORMAL) || self(ctx, e, SummonType.TRIBUTE);
    }

    private static boolean sentFromFieldToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    private static boolean standby(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == player;
    }

    private static boolean endPhase(DuelEvent e) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END; }

    private static void search(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(f).toList();
        if (found.isEmpty()) return;
        CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.returnToHand(pick);
        ctx.reveal(pick);
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean canSearch(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return ctx.state().player(ctx.controller()).deck().stream().anyMatch(f);
    }

    /** « Target 1 [card] in your GY; add that target to your hand. » */
    private static EffectDefinition.Builder salvage(EffectDefinition.Builder b, CardFilter f) {
        return b.target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && f.test(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                });
    }

    private static boolean relic(CardInstance c) { return Filters.isArchetype(c, "Nordic Relic"); }

    private static void summonSelf(EffectContext ctx) {
        CardInstance self = ctx.source();
        if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
            ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
    }

    // ------------------------------------------------------------------ monstres « Nordic »

    private static void nordicMonsters(CardScriptRegistry r) {
        // Tanngrisnir
        add(r, 15394083L, on("grisnir_tokens", TRIGGER).specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    if (!twoZones(ctx)) return;
                    BattlePosition pos = ctx.choosePosition(ctx.source());
                    for (int i = 0; i < 2; i++) ctx.specialSummonToken(BEAST_TOKEN, ctx.controller(), pos);
                }));

        // Guldfaxe
        add(r, 41788781L, on("guld_ride", CONTINUOUS).handSpecialSummon(ctx -> mine(ctx).isEmpty()
                && theirs(ctx).stream().anyMatch(c -> c.isFaceUp() && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO)));

        // Garmr — après le calcul des dommages
        add(r, 88283496L,
                on("garmr_track", CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int foe = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : 0;
                    ctx.setCardCounter(ctx.source(), "garmr", Math.max(foe, 0));
                })),
                on("garmr_howl", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && garmrFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = garmrFoe(ctx);
                            ctx.setCardCounter(ctx.source(), "garmr", 0);
                            if (foe != null) ctx.returnToHand(foe);
                        }));

        // Tanngnjostr
        add(r, 14677495L,
                on("njostr_rise", TRIGGER).optional().fromHand().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                        })
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(StorScriptsB::summonSelf),
                on("njostr_call", TRIGGER).optional().oncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                                && p.from().isDefense() && p.position() == BattlePosition.FACE_UP_ATTACK)
                        .condition(ctx -> room(ctx) && ctx.state().player(ctx.controller()).deck().stream().anyMatch(c -> njostrPick(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(c -> njostrPick(ctx, c)).toList();
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(pick, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Ljosalf
        add(r, 40666140L, on("ljosalf_call", TRIGGER).optional().specialSummons().when(StorScriptsB::normalSummonedSelf)
                .condition(ctx -> room(ctx) && mine(ctx).stream().anyMatch(t -> monsterUp(t) && t != ctx.source() && !ljosalfPicks(ctx, t).isEmpty()))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && c != ctx.source()
                        && !ljosalfPicks(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !room(ctx)) return;
                    List<CardInstance> found = ljosalfPicks(ctx, t);
                    if (found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                }));

        // Svartalf
        add(r, 77060848L, salvage(on("svartalf_call", TRIGGER).optional().when(StorScriptsB::normalSummonedSelf), (ctx, c) -> nordic(c)));

        // Dverg
        add(r, 13455953L,
                on("dverg_extra", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!normalSummonedSelf(ctx, e)) return;
                    String key = "dverg_extra_" + ctx.state().turnNumber();
                    if (ctx.usedOncePerDuel(key)) return;
                    ctx.markUsedOncePerDuel(key);
                    ctx.allowExtraNormalSummon(StorScriptsB::nordic);
                }),
                salvage(on("dverg_relic", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> sentFromFieldToGrave(ctx, e) && ctx.wasFaceUpWhenItLeftTheField(ctx.source())), (ctx, c) -> relic(c)));

        // Valkyrie
        add(r, 40844552L, on("valkyrie_call", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> normalSummonedSelf(ctx, e) && !theirs(ctx).isEmpty() && onlyCard(ctx))
                .condition(StorScriptsB::twoZones)
                .cost(Cost.choose("ygocraft.select.banish_cost",
                        ctx -> !ctx.canBanish() ? List.of() : ctx.state().player(ctx.controller()).hand().stream().filter(StorScriptsB::nordic).toList(), 2,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> {
                    if (!twoZones(ctx)) return;
                    for (int i = 0; i < 2; i++) ctx.specialSummonToken(EINHERJAR_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }));

        // Mimir
        add(r, 76348260L, on("mimir_return", TRIGGER).optional().oncePerTurn().specialSummons()
                .when((ctx, e) -> standby(ctx, e, ctx.controller()) && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                        && mine(ctx).stream().anyMatch(c -> c.isFaceUp() && nordic(c)))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isSpell()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.GRAVEYARD && room(ctx)) ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }));

        // Tyr
        add(r, 2333365L,
                rule("tyr_shield", RestrictionKind.CANNOT_BE_ATTACKED,
                        (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && nordic(c) && !Filters.hasName(c, "Tyr of the Nordic Champions")),
                rule("tyr_alone", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.state().allCards().stream()
                        .anyMatch(o -> o != ctx.source() && monsterUp(o) && nordic(o))));

        // Vanadis : la substitution est lue par MaterialRules
        add(r, 61777313L, on("vanadis_level", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && ctx.state().player(ctx.controller()).deck().stream().anyMatch(StorScriptsB::nordic))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(StorScriptsB::nordic).toList();
                    if (found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                    int level = pick.data.monster().level();
                    ctx.sendToGraveyard(pick);
                    ctx.shuffleDeck(ctx.controller());
                    if (pick.zone() == ZoneType.GRAVEYARD && monsterUp(ctx.source())) ctx.setLevelThisTurn(ctx.source(), level);
                }));
    }

    private static CardInstance garmrFoe(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "garmr");
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        return foe != null && monsterUp(ctx.source()) && foe.zone() == ZoneType.MONSTER_ZONE && foe.data.isMonster()
                && !foe.data.monster().isLink() && ctx.level(foe) > 0 && ctx.levelAtMost(foe, 4) ? foe : null;
    }

    private static boolean njostrPick(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Nordic Beast") && !Filters.hasName(c, "Tanngnjostr of the Nordic Beasts")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
    }

    private static List<CardInstance> ljosalfPicks(EffectContext ctx, CardInstance t) {
        int max = ctx.level(t);
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> nordic(c) && ctx.levelAtMost(c, max) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean onlyCard(EffectContext ctx) {
        return ctx.state().allCards().stream().noneMatch(c -> c != ctx.source() && c.zone().isOnField() && c.controller() == ctx.controller());
    }

    // ------------------------------------------------------------------ Aesir

    /** « Once per turn, during the End Phase, if this face-up card you controlled was destroyed by your opponent's card and sent to
     *  your GY this turn: You can banish 1 "…" Tuner from your GY; Special Summon this card. » */
    private static EffectDefinition.Builder revive(String key, String tuner) {
        return on(key, TRIGGER).optional().oncePerTurn().specialSummons()
                .when((ctx, e) -> endPhase(e) && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.destroyedOnFieldByOpponentThisTurn(ctx.source())
                        && ctx.wasFaceUpWhenItLeftTheField(ctx.source()) && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller()
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> !ctx.canBanish() || !ctx.canBanishFromGraveyard() ? List.of()
                        : ctx.state().player(ctx.controller()).graveyard().stream()
                        .filter(c -> c.data.isMonster() && c.data.monster().isTuner() && Filters.isArchetype(c, tuner)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.GRAVEYARD && room(ctx)) ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                });
    }

    private static boolean revived(EffectContext ctx, DuelEvent e) {
        CardInstance self = ctx.source();
        return self(ctx, e, SummonType.SPECIAL) && ctx.specialSummonedByEffectOf(self) == self;
    }

    private static void aesir(CardScriptRegistry r) {
        // Thor
        add(r, 30604579L,
                on("thor_hammer", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && theirs(ctx).stream().anyMatch(CardInstance::isFaceUp))
                        .resolve(ctx -> {
                            Set<List<Integer>> hit = theirs(ctx).stream().filter(CardInstance::isFaceUp)
                                    .map(c -> List.of(c.uid, c.incarnation())).collect(java.util.stream.Collectors.toSet());
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                    (c2, c) -> hit.contains(List.of(c.uid, c.incarnation())));
                        }),
                revive("thor_revive", "Nordic Beast"),
                on("thor_wrath", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).when(StorScriptsB::revived)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)));

        // Loki
        add(r, 67098114L,
                on("loki_trick", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return monsterUp(ctx.source()) && ctx.state().phase() == Phase.BATTLE && ctx.state().turnPlayer() == ctx.controller()
                                    && link != null && link.controller() == ctx.opponent() && link.effect().type() == CARD_ACTIVATION
                                    && (link.source().data.isSpell() || link.source().data.isTrap());
                        })
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())),
                revive("loki_revive", "Nordic Alfar"),
                salvage(on("loki_recover", TRIGGER).optional().when(StorScriptsB::revived), (ctx, c) -> c.data.isTrap()));

        // Odin
        add(r, 93483212L,
                on("odin_aegis", IGNITION).oncePerTurn().condition(ctx -> monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!monsterUp(self)) return;
                            int life = self.incarnation();
                            CardFilter me = (c2, c) -> c == self && c.incarnation() == life;
                            ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_SPELLS, me);
                            ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, me);
                        }),
                revive("odin_revive", "Nordic Ascendant"),
                on("odin_wisdom", TRIGGER).optional().drawsCards().when(StorScriptsB::revived)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));
    }

    // ------------------------------------------------------------------ reliques, Magies et Pièges

    private static void relicsAndSpells(CardScriptRegistry r) {
        // Draupnir
        CardFilter nordicOrAesir = (ctx, c) -> monsterUp(c) && (nordic(c) || aesirCard(c));
        r.register(new SimpleScript(55154048L, List.of(
                MrdScripts.equipActivation(nordicOrAesir, 800, 0),
                LobScripts.equipOnlyTo(nordicOrAesir),
                on("draupnir_search", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> canSearch(ctx, StorScriptsB::relic))
                        .resolve(ctx -> search(ctx, StorScriptsB::relic)).build())));

        // Gotterdammerung
        add(r, 91148083L, on("twilight", CARD_ACTIVATION)
                .condition(ctx -> ctx.controlCanChange() && theirs(ctx).size() < 5)
                .target(Targeting.exactly(1, (ctx, c) -> ownAesir(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.giveControl(t, ctx.opponent())) return;
                    int life = t.incarnation();
                    ctx.atEndPhaseOfTurn(ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 1 : 2), c2 -> {
                        if (t.zone() != ZoneType.MONSTER_ZONE || t.incarnation() != life || !c2.destroy(t)) return;
                        c2.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == c2.opponent()).toList()
                                .forEach(c2::banish);
                    });
                }));

        // March Towards Ragnarok
        add(r, 28643791L, on("march", CARD_ACTIVATION).target(aesirTarget()).resolve(ctx -> {
            CardInstance t = ctx.target(0);
            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
            int life = t.incarnation();
            CardFilter it = (c2, c) -> c == t && c.incarnation() == life;
            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, it);
            ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_SPELLS, it);
            ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, it);
        }));

        // Mjollnir
        add(r, 89914395L, on("mjollnir", CARD_ACTIVATION).target(aesirTarget()).resolve(ctx -> {
            CardInstance t = ctx.target(0);
            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
            int life = t.incarnation();
            ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (c2, c) -> c == t && c.incarnation() == life);
        }));

        // Solemn Authority
        add(r, 16308000L,
                on("solemn", CARD_ACTIVATION).target(aesirTarget()).resolve(ctx -> {
                    if (!ctx.isStillValidTarget(ctx.target(0))) return;
                    RdsScriptsE.bind(ctx, ctx.target(0));
                    ctx.keepOnFieldWithCount(ctx.source(), 2);
                    ctx.setCardCounter(ctx.source(), "standbys", 0);
                }),
                rule("solemn_shield", RestrictionKind.CANNOT_BE_TARGETED, RdsScriptsE::bound),
                on("solemn_end", TRIGGER)
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && standby(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField()) return;
                            int seen = ctx.cardCounter(ctx.source(), "standbys") + 1;
                            ctx.setCardCounter(ctx.source(), "standbys", seen);
                            if (seen < 2) ctx.keepOnFieldWithCount(ctx.source(), 2 - seen);
                            else ctx.sendToGraveyard(ctx.source());
                        }));

        // Brisingamen
        add(r, 42793609L, on("brisingamen", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.oneEach((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller(),
                        (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (ctx.isStillValidTarget(a) && ctx.isStillValidTarget(b) && monsterUp(a) && monsterUp(b))
                        ctx.setFinalAtkThisTurn(a, Math.max(0, ctx.originalAtk(b)));
                }));

        // Laevateinn
        add(r, 89792713L,
                on("laevateinn", CARD_ACTIVATION).destroysTargets()
                        .restriction(RestrictionKind.NO_RESPONSE_TO_THIS_EFFECT, (ctx, c) -> false)
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && ctx.destroyedMonsterByBattleThisTurn(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.destroy(t);
                        }));

        // Gungnir
        add(r, 15286412L, on("gungnir", CARD_ACTIVATION).destroysTargets()
                // La cible ne peut pas être le seul monstre qui puisse payer le coût.
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()
                        && mine(ctx).stream().anyMatch(m -> m != c && ownNordicOrAesir(ctx, m))))
                .threatensMonsters()
                .destroysSpellTraps(ctx -> ctx.targets().stream().anyMatch(c -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE))
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> !ctx.canBanish() ? List.of()
                                : mine(ctx).stream().filter(c -> ownNordicOrAesir(ctx, c) && !ctx.targets().contains(c)).toList(), 1,
                        (ctx, chosen) -> {
                            CardInstance m = chosen.getFirst();
                            ctx.banish(m);
                            ctx.setCardCounter(ctx.source(), "gungnir", m.uid);
                        }))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.cardCounter(ctx.source(), "gungnir"));
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                    if (m == null || m.zone() != ZoneType.BANISHED) return;
                    int life = m.incarnation();
                    int[] ends = {0};
                    if (ctx.state().phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller()) ends[0] = 1;
                    ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
                        if (!endPhase(e) || c2.state().turnPlayer() != c2.controller() || ++ends[0] < 2) return false;
                        if (m.zone() == ZoneType.BANISHED && m.incarnation() == life)
                            c2.returnToField(m, c2.controller(), BattlePosition.FACE_UP_ATTACK);
                        return true;
                    });
                }));

        // Odin's Eye
        add(r, 88069166L,
                on("eye", CARD_ACTIVATION),
                on("eye_look", QUICK).oncePerTurn()
                        .restriction(RestrictionKind.NO_RESPONSE_TO_THIS_EFFECT, (ctx, c) -> false)
                        .condition(ctx -> ctx.source().isFaceUp() && ctx.state().phase() == Phase.STANDBY)
                        .target(aesirTarget())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                            List<CardInstance> hidden = ctx.state().allCards().stream()
                                    .filter(c -> c.controller() == ctx.opponent()
                                            && (c.zone() == ZoneType.HAND || c.zone().isOnField() && !c.isFaceUp())).toList();
                            if (!hidden.isEmpty()) ctx.selectRevealed("ygocraft.select.odins_eye", hidden, 0, 1);
                            int life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c == t && c.incarnation() == life);
                        }));

        // Gleipnir
        add(r, 14464864L, on("gleipnir", CARD_ACTIVATION).condition(ctx -> canSearch(ctx, StorScriptsB::nordic))
                .resolve(ctx -> search(ctx, StorScriptsB::nordic)));

        // The Nordic Lights
        add(r, 50433147L,
                on("lights", CARD_ACTIVATION),
                rule("lights_ward", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> monsterUp(c) && nordic(c)),
                on("lights_out", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream().filter(c -> monsterUp(c) && nordic(c)).toList())));

        // Megingjord
        add(r, 86827882L, on("belt", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.exactly(1, (ctx, c) -> ownNordicOrAesir(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    ctx.setFinalAtkThisTurn(t, Math.max(0, ctx.originalAtk(t)) * 2);
                    ctx.setFinalDefThisTurn(t, Math.max(0, ctx.originalDef(t)) * 2);
                    int life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (c2, c) -> c == t && c.incarnation() == life);
                }));
    }

    // ------------------------------------------------------------------ cartes isolées

    private static void others(CardScriptRegistry r) {
        // Tyrant's Tirade
        add(r, 76721030L,
                on("tirade", CARD_ACTIVATION).cost(Cost.choose("ygocraft.select.tribute",
                        ctx -> mine(ctx).stream().toList(), 2, (ctx, chosen) -> chosen.forEach(ctx::tribute))),
                rule("tirade_mute", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                        (ctx, c) -> c.zone() == ZoneType.HAND || c.zone() == ZoneType.MONSTER_ZONE));

        // Maxx "C"
        add(r, 23434538L, on("maxx", QUICK).fromHand().hardOncePerTurn().drawsCards().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> {
                    int foe = ctx.opponent();
                    ctx.watchEvents(ctx.state().turnNumber(), (c2, e) -> {
                        // Un seul tirage par Invocation, même de plusieurs monstres à la fois.
                        java.util.function.Predicate<DuelEvent> hit = x -> x instanceof DuelEvent.Summoned s && s.player() == foe && s.type().isSpecial();
                        if (hit.test(e) && c2.triggerEvents().stream().filter(hit).findFirst().orElse(null) == e) c2.draw(c2.controller(), 1);
                        return false;
                    });
                }));

        // Chaos Hunter
        add(r, 97940434L,
                on("hunter_rise", TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial())
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                                && ctx.state().player(ctx.controller()).hand().size() > 1)
                        .cost(Cost.choose("ygocraft.select.discard_cost",
                                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .resolve(StorScriptsB::summonSelf),
                rule("hunter_ban", RestrictionKind.OPPONENT_CANNOT_BANISH, (ctx, c) -> false));

        // Forbidden Lance
        add(r, 27243130L, on("lance", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    ctx.modifyStatsUntil(t, -800, 0, EffectContext.Until.END_OF_TURN);
                    int life = t.incarnation();
                    CardFilter it = (c2, c) -> c == t && c.incarnation() == life;
                    ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_SPELLS, it);
                    ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, it);
                }));

        // Resonator Engine
        add(r, 15576074L, on("engine", CARD_ACTIVATION)
                .condition(ctx -> canSearch(ctx, c -> levelFour(ctx, c)))
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && Filters.isArchetype(c, "Resonator")))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(c -> levelFour(ctx, c)).toList();
                    if (found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.returnToHand(pick);
                    if (pick.zone() != ZoneType.HAND) return;
                    ctx.reveal(pick);
                    back.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Foolish Return
        add(r, 88369727L, on("foolish", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                }));
    }

    private static boolean levelFour(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.level(c) == 4; }
}
