package com.ygocraft.cards.redu;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.DuelEngine;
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
import com.ygocraft.engine.effect.EffectParts.NoMaterials;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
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
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static com.ygocraft.engine.effect.EffectType.*;

/** Return of the Duelist, lot H (+ Gawayn, Slifer et le Sceau d'Orichalque, des produits spéciaux). */
final class ReduScriptsH {
    private ReduScriptsH() {}

    private static final CardData CHEWBONE_JR = CardData.monster(7392746L, "Chewbone Jr. Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.ZOMBIE, 1, 100, 300), "");

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { r.register(new SimpleScript(id, List.of(effects))); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f).build(); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean freeMonsterZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean summoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial();
    }

    private static boolean leftToGraveyardFromField(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    static void register(CardScriptRegistry r) {
        monsters(r);
        spellsAndTraps(r);
        gods(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Noble Knight Gawayn — Invocation Spéciale depuis la main en Défense si vous contrôlez un Monstre Normal LUMIÈRE.
        add(r, 19680539L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && c.isNormalMonster() && ctx.hasAttribute(c, Attribute.LIGHT))).build(),
                rule("defense", RestrictionKind.PROCEDURE_IN_DEFENSE, Filters.self()));

        // Grandsoil the Elemental Lord
        add(r, 61468779L,
                on("procedure", CONTINUOUS).procedure(new SummonProcedure(new NoMaterials(ctx -> me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.EARTH)).count() == 5), false, 0, null, false, false)).build(),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("revive", TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when(ReduScriptsH::summoned)
                        .condition(ReduScriptsH::freeMonsterZone)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && freeMonsterZone(ctx) && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build(),
                rule("skip", RestrictionKind.SKIPS_NEXT_BATTLE_PHASE_WHEN_IT_LEAVES, Filters.self()));

        // Soul of Silvermountain
        add(r, 91895091L,
                on("seal", IGNITION).oncePerTurn().condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && !c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source()) && ctx.isStillValidTarget(ctx.target(0))) ctx.setCardCounter(ctx.target(0), sealKey(ctx), 1);
                        }).build(),
                rule("sealed", RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.cardCounter(c, sealKey(ctx)) == 1),
                on("revive", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> monsterUp(ctx.source()) && ctx.overlayCount(ctx.source()) > 0 && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()))
                        .condition(ReduScriptsH::freeMonsterZone)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && ctx.hasAttribute(c, Attribute.EARTH) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && freeMonsterZone(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }).build());

        // Silver Sentinel — se Pose comme une Magie ; détruite Posée par l'adversaire : revient à la End Phase et détruit 1 carte.
        add(r, 9791914L,
                rule("as_spell", RestrictionKind.MAY_BE_SET_AS_SPELL, (ctx, c) -> c == ctx.source()),
                on("note", CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.alsoJustSentToGraveyard(
                        new com.ygocraft.engine.effect.EffectParts.EventListener() {
                            public void on(EffectContext ctx, DuelEvent e) {}
                            public void onAll(EffectContext ctx, List<DuelEvent> events) {
                                int uid = ctx.source().uid;
                                if (events.stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == uid && !d.byBattle())
                                        && events.stream().anyMatch(e -> e instanceof DuelEvent.CardMoved m && m.uid() == uid
                                        && m.from() == ZoneType.SPELL_TRAP_ZONE && m.to() == ZoneType.GRAVEYARD)
                                        && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()) && ctx.destroyedBy(ctx.source()) == ctx.opponent())
                                    ctx.setCardCounter(ctx.source(), "sentinel", ctx.state().turnNumber());
                            }
                        })).build(),
                // « si possible » : une cible obligatoire dès que l'adversaire contrôle une carte
                comeBack("return", true), comeBack("return_alone", false));

        // Block Golem
        add(r, 72580321L,
                on("tribute", IGNITION).specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).graveyard().stream().filter(c -> c.data.isMonster())
                                .allMatch(c -> ctx.hasAttribute(c, Attribute.EARTH))
                                && ctx.freeMonsterZoneCodes().stream().anyMatch(z -> z / 5 == ctx.controller()))
                        .cost(Cost.tributeSelf())
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && ctx.race(c) == MonsterRace.ROCK && ctx.levelAtMost(c, 4) && !Filters.hasName(c, "Block Golem")
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && ctx.canBeSpecialSummoned(c)).toList();
                            long room = ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
                            if (back.size() < 2 || room < 2) return;
                            List<BattlePosition> positions = back.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < back.size(); i++) ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i));
                            ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                                    (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE && back.contains(c));
                        }).build());

        // Illusory Snatcher
        add(r, 35073065L,
                on("snatch", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.Summoned s
                                && s.type() == SummonType.TRIBUTE && s.player() == ctx.controller())
                        .condition(ctx -> freeMonsterZone(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.recentEvents().stream()
                                .filter(e -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE)
                                .map(e -> ((DuelEvent.Summoned) e).uid()).findFirst().ifPresent(ctx::setCostValue)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.HAND || !ctx.canBeSpecialSummoned(self)) return;
                            if (!ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                            CardInstance t = ctx.state().card(ctx.costValue());
                            if (t == null || !monsterUp(t) || !monsterUp(self)) return;
                            ctx.changeRaceWhileFaceUp(self, ctx.race(t));
                            ctx.changeAttribute(self, ctx.attribute(t), false);
                            if (ctx.level(t) > 0) ctx.setCardCounter(self, DuelEngine.LEVEL_FIXED_KEY, ctx.level(t));
                        }).build());

        // Damage Mage
        add(r, 50613779L,
                on("heal", TRIGGER).optional().canMissTiming().specialSummons().recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.EffectDamage d
                                && d.player() == ctx.controller() && d.amount() > 0)
                        .condition(ctx -> freeMonsterZone(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream()
                                .filter(e -> e instanceof DuelEvent.EffectDamage d && d.player() == ctx.controller())
                                .mapToInt(e -> ((DuelEvent.EffectDamage) e).amount()).sum())))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.HAND || !ctx.canBeSpecialSummoned(self)) return;
                            if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.gainLifePoints(ctx.controller(), ctx.costValue());
                        }).build());

        // Chewbone — 3 Jetons chez l'adversaire (tous les trois, ou aucun).
        add(r, 7392745L, on("flip", FLIP).specialSummons()
                .resolve(ctx -> {
                    if (ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.opponent()).count() < 3) return;
                    for (int i = 0; i < 3; i++) ctx.specialSummonToken(CHEWBONE_JR, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE);
                }).build());
    }

    /** Silver Sentinel : retour à la End Phase, avec (ou sans) une carte adverse à détruire. */
    private static EffectDefinition comeBack(String key, boolean targeted) {
        var e = on(key, TRIGGER).specialSummons()
                .when((ctx, ev) -> ev instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.cardCounter(ctx.source(), "sentinel") == ctx.state().turnNumber())
                .condition(ctx -> freeMonsterZone(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                        && targeted == !(foe(ctx).monsters().isEmpty() && foe(ctx).spellTraps().isEmpty()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.GRAVEYARD || !freeMonsterZone(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                    if (!ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                    if (targeted && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                });
        if (targeted) e.destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()));
        return e.build();
    }

    private static String sealKey(EffectContext ctx) { return "seal:" + ctx.source().uid + ":" + ctx.source().incarnation(); }

    // ------------------------------------------------------------ Magies et Pièges

    private static boolean crystal(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Crystal Beast"); }

    private static boolean ultimateCrystal(CardInstance c) {
        return Filters.isArchetype(c, "Ultimate Crystal") || c.data.name().equals("Rainbow Dragon") || c.data.name().equals("Rainbow Dark Dragon");
    }

    private static boolean nobleKnight(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.WARRIOR && Filters.isArchetype(c, "Noble Knight");
    }

    private static boolean noGallatin(EffectContext ctx) {
        return me(ctx).spellTraps().stream().noneMatch(c -> c != ctx.source() && c.isFaceUp() && Filters.hasName(c, "Noble Arms - Gallatin"));
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Noble Arms - Gallatin
        CardFilter warrior = Filters.faceUpMonster().and(Filters.race(MonsterRace.WARRIOR));
        EffectDefinition activate = MrdScripts.equipActivation(warrior, 1000, 0);
        add(r, 14745409L,
                on("activate", CARD_ACTIVATION).condition(ReduScriptsH::noGallatin).target(activate.targeting()).resolve(activate.resolution()).build(),
                LobScripts.equipOnlyTo(Filters.race(MonsterRace.WARRIOR)),
                on("rust", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller()
                            && ctx.equippedMonster(ctx.source()) != null) ctx.adjustEquipBonus(ctx.source(), -200, 0);
                }).build(),
                on("return", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0 && noGallatin(ctx))
                        .target(Targeting.exactly(1, ReduScriptsH::nobleKnight))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() != ZoneType.GRAVEYARD || !ctx.isStillValidTarget(t) || !noGallatin(ctx)) return;
                            if (ctx.equipSelfTo(t)) ctx.equip(ctx.source(), t, 1000, 0);
                        }).build());

        // Advanced Dark
        add(r, 12644061L,
                on("activate", CARD_ACTIVATION).build(),
                rule("dark", RestrictionKind.BECOMES_DARK, (ctx, c) -> crystal(c)),
                on("blind", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() < 0) return;
                    CardInstance attacker = ctx.state().card(a.attackerUid()), target = ctx.state().card(a.targetUid());
                    if (attacker != null && target != null && ultimateCrystal(attacker)) ctx.negateEffectsThisBattlePhase(target);
                }).build(),
                on("guard", QUICK).allowedInDamageStep()
                        .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && up(ctx.source())
                                && ctx.expectedBattleDamage(ctx.controller()) > 0
                                && java.util.stream.Stream.of(ctx.attacker(), ctx.attackTarget())
                                .anyMatch(c -> c != null && c.controller() == ctx.controller() && crystal(c))
                                && me(ctx).deck().stream().anyMatch(ReduScriptsH::crystal))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).deck().stream().filter(ReduScriptsH::crystal).toList(), 1,
                                (ctx, l) -> { ctx.sendToGraveyard(l.getFirst()); ctx.shuffleDeck(ctx.controller()); })))
                        .resolve(ctx -> ctx.preventBattleDamage(ctx.controller())).build());

        // Advance Zone
        add(r, 76224717L,
                on("activate", CARD_ACTIVATION).build(),
                on("advance", TRIGGER).optional().oncePerTurn().drawsCards().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source()) && tributes(ctx) > 0)
                        .resolve(ctx -> {
                            int n = tributes(ctx);
                            if (n < 1 || !up(ctx.source())) return;
                            List<CardInstance> set = ctx.state().allCards().stream()
                                    .filter(c -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()).toList();
                            CardInstance doomed = set.isEmpty() ? null : ctx.select("ygocraft.select.destroy", set, 1, 1).getFirst();
                            List<CardInstance> grave = me(ctx).graveyard().stream().filter(c -> c.data.isMonster()).toList();
                            CardInstance back = n >= 3 && !grave.isEmpty() ? ctx.select("ygocraft.select.add_to_hand", grave, 1, 1).getFirst() : null;
                            if (doomed != null) ctx.destroy(doomed);
                            if (n >= 2) { ctx.then(); ctx.draw(ctx.controller(), 1); }
                            if (back != null && back.zone() == ZoneType.GRAVEYARD) { ctx.then(); ctx.returnToHand(back); }
                        }).build());

        // Spirit Converter
        CardFilter level4Light = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && ctx.level(c) == 4 && ctx.hasAttribute(c, Attribute.LIGHT);
        add(r, 20802187L,
                on("activate", CARD_ACTIVATION).build(),
                on("convert", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && me(ctx).monsters().stream().anyMatch(c -> level4Light.test(ctx, c)))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && c.data.monster().isXyz()))
                        .resolve(ctx -> {
                            CardInstance xyz = ctx.target(0);
                            if (!ctx.isStillValidTarget(xyz) || !monsterUp(xyz)) return;
                            List<CardInstance> units = me(ctx).monsters().stream().filter(c -> c != xyz && level4Light.test(ctx, c)).toList();
                            if (!units.isEmpty()) ctx.attachMaterial(ctx.select("ygocraft.select.material", units, 1, 1).getFirst(), xyz);
                        }).build(),
                on("recall", TRIGGER).allowedInDamageStep()
                        .when(ReduScriptsH::leftToGraveyardFromField)
                        .target(Targeting.exactly(2, ReduScriptsH::thunder).withSetRule((ctx, s) -> s.size() == 2
                                && s.get(0).data.name().equals(s.get(1).data.name())))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)).build());

        // Lucky Punch
        add(r, 36378044L,
                on("activate", CARD_ACTIVATION).build(),
                on("punch", TRIGGER).optional().oncePerTurn().drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.AttackDeclared a && ctx.state().card(a.attackerUid()) != null
                                && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            long heads = ctx.tossCoins(3).stream().filter(h -> h).count();
                            if (heads == 3) ctx.draw(ctx.controller(), 3);
                            else if (heads == 0) ctx.destroy(ctx.source());
                        }).build(),
                on("pay", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> ctx.payLifePoints(6000)).build());   // « perdez » des LP, pas des dommages

        // Rebound
        add(r, 983995L,
                on("activate", CARD_ACTIVATION).makesDiscard()
                        .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent() && bounces(ctx))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null) return;
                            List<CardInstance> hand = List.copyOf(foe(ctx).hand());
                            List<CardInstance> field = ctx.state().allCards().stream()
                                    .filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList();
                            boolean fromHand = !hand.isEmpty() && (field.isEmpty() || ctx.chooseOption(ctx.controller(), "ygocraft.select.rebound",
                                    List.of("ygocraft.option.opponent_hand", "ygocraft.option.opponent_field")) == 0);
                            CardInstance picked = fromHand || field.isEmpty() ? null : ctx.select("ygocraft.select.send_to_graveyard", field, 1, 1).getFirst();
                            if (!ctx.negateEffect(link)) return;
                            if (fromHand) ctx.sendToGraveyard(hand.get(ctx.randomIndex(hand.size())));
                            else if (picked != null) ctx.sendToGraveyard(picked);
                        }).build(),
                on("draw", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && !d.byBattle()
                                && ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                                && ctx.destroyedBy(ctx.source()) == ctx.opponent())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build());

        // Miracle Contact
        add(r, 35255456L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !contactOptions(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = contactOptions(ctx);
                    if (options.isEmpty()) return;
                    CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                    List<CardInstance> mats = new ArrayList<>();
                    for (int i = 0, n = MaterialRules.fusionCount(fusion.data); i < n; i++) {
                        List<CardInstance> next = contactPool(ctx).stream().filter(c -> !mats.contains(c) && completes(ctx, fusion, mats, c)).toList();
                        mats.add(ctx.select("ygocraft.select.fusion_materials", next, 1, 1).getFirst());
                    }
                    BattlePosition position = ctx.choosePosition(fusion);
                    for (CardInstance m : mats) ctx.shuffleIntoDeckOf(m, m.owner);
                    if (ctx.specialSummonFromExtra(fusion, position))     // conditions d'Invocation ignorées
                        ctx.markProperlySummoned(fusion);
                }).build());
    }

    private static boolean thunder(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && ctx.level(c) == 4
                && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.race(c) == MonsterRace.THUNDER;
    }

    /** Monstres Sacrifiés ce tour pour les Invocations Sacrifice de ce joueur. */
    private static int tributes(EffectContext ctx) { return ctx.tributeSummonMaterialsThisTurn(); }

    /** Cartes à plusieurs effets dont le texte parle de « renvoyer en main » : les clés des seuls effets qui le font depuis le Terrain. */
    private static final Map<Long, String> BOUNCE_KEYS = Map.ofEntries(
            Map.entry(2356994L, "spirit_return"),
            Map.entry(3078576L, "spirit_return"),
            Map.entry(9126351L, "swap"),
            Map.entry(13108445L, "tide"),
            Map.entry(14772491L, "soul_left"),
            Map.entry(15854426L, ""),
            Map.entry(16226786L, ""),
            Map.entry(17032740L, "chaos"),
            Map.entry(17241370L, "spirit_return"),
            Map.entry(18654201L, ""),
            Map.entry(19019586L, "bounce"),
            Map.entry(20374520L, "knave"),
            Map.entry(23212990L, "bounce"),
            Map.entry(31053337L, "bounce sweep"),
            Map.entry(31863912L, "roll"),
            Map.entry(34853266L, "spirit_return"),
            Map.entry(36995273L, ""),
            Map.entry(37742478L, "return"),
            Map.entry(38273745L, "ouro#bounce"),
            Map.entry(38538445L, "spirit_return"),
            Map.entry(38975369L, "spirit_return banish_synchro"),
            Map.entry(39188539L, "bounce"),
            Map.entry(39537362L, "ordeal"),
            Map.entry(39751093L, "spirit_return"),
            Map.entry(40659562L, "sphinx"),
            Map.entry(40695128L, "spirit_return"),
            Map.entry(43543777L, "spirit_return"),
            Map.entry(44877690L, "home push"),
            Map.entry(45452224L, "spirit_return"),
            Map.entry(46159582L, ""),
            Map.entry(47826112L, "hand_rise grave_rise tide"),
            Map.entry(48716139L, ""),
            Map.entry(48996569L, "grand"),
            Map.entry(50278554L, "twin"),
            Map.entry(50418970L, ""),
            Map.entry(50866755L, "spirit_return"),
            Map.entry(52323207L, "bounce"),
            Map.entry(60417395L, "recall"),
            Map.entry(61587183L, "chick#bounce"),
            Map.entry(68319538L, "recall"),
            Map.entry(68875140L, "goblin"),
            Map.entry(69243953L, ""),
            Map.entry(69954399L, "plague"),
            Map.entry(73551138L, "spirit_return"),
            Map.entry(74115234L, ""),
            Map.entry(74530899L, "sweep"),
            Map.entry(75209824L, "bounce"),
            Map.entry(75524092L, "claw"),
            Map.entry(75745607L, "spirit_return"),
            Map.entry(76862289L, "spirit_return"),
            Map.entry(78512663L, "neos_return neos_may_return"),
            Map.entry(81122844L, ""),
            Map.entry(81278754L, "splash"),
            Map.entry(82841979L, "return"),
            Map.entry(89111398L, "spirit_return"),
            Map.entry(89521713L, "recall"),
            Map.entry(92394653L, "invite"),
            Map.entry(94215860L, "spirit_return yaksha"),
            Map.entry(94425169L, ""),
            Map.entry(97997309L, "fate#bounce"),
            Map.entry(99173029L, "release"));

    private static final Pattern BOUNCE = Pattern.compile("(?i)\\breturn\\b[^.;:]*\\b(?:to|into) (?:the |its |their |your )?(?:owner'?s'? |owners' )?hands?\\b");

    /**
     * L'effet auquel on répond renvoie-t-il une carte du Terrain à la main ? Lu dans les cibles et le texte (hors coûts) ; pour
     * une carte à plusieurs effets, {@link #BOUNCE_KEYS} dit lequel (à compléter avec toute nouvelle carte de ce genre).
     */
    private static boolean bounces(EffectContext ctx) {
        var link = ctx.respondingTo();
        CardInstance source = link.source();
        if (!link.targetUids().isEmpty() && link.targetUids().stream().map(ctx.state()::card).noneMatch(t -> t != null && t.zone().isOnField())) return false;
        String keys = BOUNCE_KEYS.get(source.data.id());
        if (keys != null) return List.of(keys.split(" ")).contains(link.effect().key());
        var m = BOUNCE.matcher(source.data.text());
        while (m.find()) {
            String s = m.group().toLowerCase(java.util.Locale.ROOT);
            if (!s.contains("graveyard") && !s.contains("gy") && !s.contains("banish") && !s.contains("deck")) return true;
        }
        return false;
    }

    private static List<CardInstance> contactPool(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).hand());
        pool.addAll(me(ctx).monsters());
        pool.addAll(me(ctx).graveyard());
        pool.removeIf(c -> !c.data.isMonster() || c.isToken());
        return pool;
    }

    /** {@code c} ajouté à {@code chosen} permet-il encore de réunir tous les Matériels ? */
    private static boolean completes(EffectContext ctx, CardInstance fusion, List<CardInstance> chosen, CardInstance c) {
        if (!MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))) return false;
        List<CardInstance> picked = new ArrayList<>(chosen);
        picked.add(c);
        if (picked.size() == MaterialRules.fusionCount(fusion.data))
            return MaterialRules.fusion(fusion.data, picked.stream().map(ctx::materialData).toList());
        return contactPool(ctx).stream().anyMatch(n -> !picked.contains(n) && completes(ctx, fusion, picked, n));
    }

    private static List<CardInstance> contactOptions(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(f -> f.data.isMonster() && f.data.monster().frame() == MonsterFrame.FUSION
                && Filters.isArchetype(f, "Elemental HERO") && f.data.text().contains("\"Elemental HERO Neos\"")
                && contactPool(ctx).stream().anyMatch(c -> completes(ctx, f, List.of(), c))
                && (freeMonsterZone(ctx) || !me(ctx).monsters().isEmpty())).toList();
    }

    // ------------------------------------------------------------ Slifer et le Sceau

    private static int cardsInHand(EffectContext ctx) { return me(ctx).hand().size(); }

    private static void gods(CardScriptRegistry r) {
        // Slifer the Sky Dragon
        add(r, 10000020L,
                rule("three", RestrictionKind.MUST_TRIBUTE_THREE, (ctx, c) -> true),
                rule("unstoppable", RestrictionKind.NORMAL_SUMMON_CANNOT_BE_NEGATED, Filters.self()),
                rule("silent", RestrictionKind.NO_ACTIVATION_ON_NORMAL_SUMMON, Filters.self()),
                on("power", CONTINUOUS).scalingAura(Filters.self(), ctx -> 1000 * cardsInHand(ctx), ctx -> 1000 * cardsInHand(ctx)).build(),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> { if (summoned(ctx, e)) ctx.setCardCounter(ctx.source(), "special", 1); }).build(),
                on("leave", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "special") > 0)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.sendToGraveyard(ctx.source()); }).build(),
                on("thunder", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.Summoned s && struck(ctx, s.uid()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            List<CardInstance> dead = new ArrayList<>();
                            for (DuelEvent e : ctx.triggerEvents()) {
                                if (!(e instanceof DuelEvent.Summoned s) || !struck(ctx, s.uid())) continue;
                                CardInstance c = ctx.state().card(s.uid());
                                int before = ctx.effectiveAtk(c);
                                ctx.modifyStats(c, -2000, 0);
                                if (before > 0 && ctx.effectiveAtk(c) <= 0) dead.add(c);
                            }
                            if (!dead.isEmpty()) { ctx.then(); ctx.destroyAll(dead); }
                        }).build());

        // The Seal of Orichalcos
        add(r, 48179391L,
                on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> !ctx.usedOncePerDuel("orichalcos"))
                        .cost(Cost.of(ctx -> !ctx.usedOncePerDuel("orichalcos"), ctx -> ctx.markUsedOncePerDuel("orichalcos")))
                        .resolve(ctx -> ctx.destroyAll(me(ctx).monsters().stream().filter(ctx::wasSpecialSummoned).toList())).build(),
                on("power", CONTINUOUS).aura(new com.ygocraft.engine.effect.EffectParts.StatAura(
                        Filters.faceUpMonster().and(Filters.controlledByYou()), 500, 0)).build(),
                rule("once", RestrictionKind.ONCE_PER_TURN_INDESTRUCTIBLE, Filters.self()),
                rule("guard", RestrictionKind.CANNOT_BE_ATTACK_TARGET, ReduScriptsH::weakest),
                rule("no_extra", RestrictionKind.SPECIAL_SUMMON_BLOCKED, (ctx, c) -> c.zone() == ZoneType.EXTRA_DECK && c.owner == ctx.controller()));
    }

    private static boolean struck(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && monsterUp(c) && c.controller() == ctx.opponent() && c.position() == BattlePosition.FACE_UP_ATTACK;
    }

    /** Votre monstre de plus faible ATK, tant que vous avez au moins 2 monstres face recto en Attaque. */
    private static boolean weakest(EffectContext ctx, CardInstance c) {
        if (!monsterUp(c) || c.controller() != ctx.controller()) return false;
        List<CardInstance> mine = me(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
        if (mine.stream().filter(m -> m.position() == BattlePosition.FACE_UP_ATTACK).count() < 2) return false;
        int atk = ctx.effectiveAtk(c);
        return mine.stream().allMatch(m -> ctx.effectiveAtk(m) >= atk);
    }
}
