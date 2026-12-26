package com.ygocraft.cards.redu;

import com.ygocraft.engine.DuelEngine;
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
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** Return of the Duelist, lot A : Héroïque, Chronomal, Gagaga, Xyz (+ Excalibur, promo CT09). */
final class ReduScriptsA {
    private ReduScriptsA() {}

    static void register(CardScriptRegistry r) {
        heroic(r);
        chronomaly(r);
        xyz(r);
    }

    private static void heroic(CardScriptRegistry r) {
        // Heroic Champion - Excalibur — détachez 2 : ATK doublée (d'origine) jusqu'à la prochaine End Phase adverse.
        r.register(SimpleScript.of(60645181L, on("glory", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(2))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (up(me)) ctx.modifyStatsUntil(me, 2 * ctx.originalAtk(me) - ctx.effectiveAtk(me), 0, EffectContext.Until.END_OF_NEXT_TURN);
                }).build()));

        // Heroic Challenger - Spartan
        r.register(SimpleScript.of(50491121L, on("rally", EffectType.TRIGGER).optional().oncePerTurn()
                .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.AttackDeclared a
                        && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && c != ctx.source() && heroic(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (up(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.modifyStatsUntil(ctx.source(), ctx.originalAtk(t), 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                }).build()));

        // Heroic Challenger - War Hammer — équipe le monstre qu'il détruit au combat (1 seul), gagne son ATK.
        r.register(SimpleScript.of(26885836L, on("seize", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                        && spoil(ctx, d.uid()) != null)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0
                        && ctx.state().player(ctx.controller()).spellTraps().stream()
                        .noneMatch(c -> c.equippedToUid() != null && c.equippedToUid() == ctx.source().uid
                                && ctx.cardCounter(c, "hammer") == ctx.source().uid + 1))
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream()
                        .filter(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && spoil(ctx, d.uid()) != null)
                        .map(e -> ((DuelEvent.CardDestroyed) e).uid()).findFirst().orElse(-1))))
                .resolve(ctx -> {
                    CardInstance t = ctx.state().card(ctx.costValue());
                    if (!up(ctx.source()) || t == null || t.zone() != ZoneType.GRAVEYARD) return;
                    int atk = ctx.originalAtk(t);
                    if (!ctx.equipMonster(t, ctx.source())) return;
                    CardInstance held = ctx.state().card(t.uid);
                    ctx.setCardCounter(held, "hammer", ctx.source().uid + 1);
                    ctx.adjustEquipBonus(held, atk, 0);
                }).build()));

        // Heroic Challenger - Swordshield — depuis la main : pas de dommages de combat ce tour, Heroic indestructibles au combat.
        r.register(SimpleScript.of(52370835L, on("guard", EffectType.QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                        && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && heroic(c)))
                .cost(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source())))
                .resolve(ctx -> {
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, (c2, c) -> true);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                            (c2, c) -> c.controller() == c2.controller() && heroic(c));
                }).build()));

        // Heroic Challenger - Double Lance — (Matériel Synchro / Xyz non-Guerrier : texte lu par MaterialRules.)
        r.register(SimpleScript.of(89774530L, on("twin", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL)
                .condition(ctx -> room(ctx) && !lances(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = lances(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    ctx.specialSummon(ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst(), ctx.controller(),
                            BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        // Heroic Chance
        r.register(SimpleScript.of(53466826L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && heroic(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.modifyStatsUntil(t, ctx.effectiveAtk(t), 0, EffectContext.Until.END_OF_TURN);
                    int uid = t.uid;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (c2, c) -> c.uid == uid);
                }).build()));

        // Heroic Retribution Sword
        r.register(SimpleScript.of(49551909L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && heroic(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                rule("retribution", RestrictionKind.SHARED_BATTLE_DAMAGE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                rule("slay", RestrictionKind.DESTROYS_BATTLE_OPPONENTS, (ctx, c) -> c == ctx.equippedMonster(ctx.source()))));
    }

    private static void chronomaly(CardScriptRegistry r) {
        // Chronomaly Mayan Machine
        r.register(SimpleScript.of(25163248L, rule("double", RestrictionKind.DOUBLE_TRIBUTE,
                (ctx, c) -> ctx.race(c) == com.ygocraft.engine.card.MonsterRace.MACHINE)));

        // Chronomaly Colossal Head — depuis le Cimetière : passe 1 monstre de Niveau 3+ en Attaque en Défense.
        r.register(SimpleScript.of(52158283L, on("grave_stare", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard())
                .cost(Cost.of(ctx -> true, ctx -> ctx.banish(ctx.source())))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.position().isAttack() && !c.data.monster().isXyz() && ctx.level(c) >= 3))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !t.position().isAttack()) return;
                    boolean down = !t.isToken() && ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.defense", "ygocraft.option.defense_set")) == 1;
                    ctx.changePosition(t, down ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        // Chronomaly Golden Jet
        r.register(SimpleScript.of(88552992L, on("thrust", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.isFaceUp() && chrono(c) && !c.data.monster().isXyz()).toList()
                        .forEach(c -> ctx.setCardCounter(c, DuelEngine.LEVEL_FIXED_KEY, ctx.level(c) + 1))).build()));

        // Chronomaly Crystal Bones — Invocation propre depuis la main, puis un autre « Chronomaly » de la main ou du Cimetière.
        r.register(SimpleScript.of(15941690L,
                on("rise", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()).build(),
                on("assemble", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.summonedByOwnProcedure(ctx.source()))
                        .condition(ctx -> room(ctx) && !allies(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = allies(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build()));

        // Chronomaly Crystal Skull — défaussez-la : ajoutez 1 autre « Chronomaly ».
        r.register(SimpleScript.of(51435705L, on("search", EffectType.IGNITION).fromHand().hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                        && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && chrono(c))
                        && !skullTargets(ctx).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> {
                    List<CardInstance> found = skullTargets(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    ctx.returnToHand(c);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Chronomaly Moai — Invocation propre depuis la main, en Défense.
        r.register(SimpleScript.of(87430304L,
                on("wall", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && chrono(c))).build(),
                rule("in_defense", RestrictionKind.PROCEDURE_IN_DEFENSE, Filters.self())));

        // Chronomaly Crystal Chrononaut
        r.register(SimpleScript.of(93730230L, on("warp", EffectType.TRIGGER).optional().oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && up(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (!up(me)) return;
                    int uid = me.uid;
                    CardFilter self = (c2, c) -> c.uid == uid;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, self);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, self);
                    ctx.restrictThisTurn(RestrictionKind.REFLECT_BATTLE_DAMAGE, self);
                }).build()));

        // Number 33: Chronomaly Machu Mech
        r.register(SimpleScript.of(39139935L, on("drain", EffectType.IGNITION).oncePerTurn()
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int diff = Math.abs(ctx.originalAtk(t) - ctx.effectiveAtk(t));
                    if (diff == 0) return;
                    int before = ctx.state().player(ctx.opponent()).lifePoints();
                    ctx.inflictDamage(ctx.opponent(), diff);
                    int dealt = before - ctx.state().player(ctx.opponent()).lifePoints();
                    if (dealt > 0 && up(ctx.source())) ctx.modifyStats(ctx.source(), dealt, 0);
                }).build()));

        // Chronomaly Technology
        r.register(SimpleScript.of(90951921L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2 && ctx.canBanishFromGraveyard()
                        && ctx.cardsSummonedThisTurn().stream().noneMatch(c -> c.controller() == ctx.controller()
                        && ctx.wasSpecialSummoned(c) && !chrono(c)))
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                        (c2, c) -> c.controller() == c2.controller() && !chrono(c))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && chrono(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    List<CardInstance> top = ctx.state().player(ctx.controller()).deck().stream().limit(2).toList();
                    CardInstance pick = top.size() == 2 ? ctx.select("ygocraft.select.add_to_hand", top, 1, 1).getFirst() : null;
                    ctx.banish(t);
                    if (t.zone() != ZoneType.BANISHED || pick == null) return;
                    ctx.returnToHand(pick);
                    ctx.sendToGraveyard(top.get(0) == pick ? top.get(1) : top.get(0));
                }).build()));

        // Chronomaly Pyramid Eye Tablet
        r.register(SimpleScript.of(26345570L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("eye", EffectType.CONTINUOUS).aura(new StatAura((ctx, c) -> up(c) && c.controller() == ctx.controller() && chrono(c), 800, 0)).build()));

        // Stonehenge Methods
        r.register(SimpleScript.of(86555018L, on("activate", EffectType.CARD_ACTIVATION).specialSummons().allowedInDamageStep()
                .condition(ctx -> room(ctx) && !stones(ctx).isEmpty() && ctx.recentEvents().stream()
                        .anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && lostChronomaly(ctx, d.uid())))
                .resolve(ctx -> {
                    List<CardInstance> found = stones(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                        ctx.lockPositionUntilTurn(ctx.state().card(c.uid), Integer.MAX_VALUE);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static void xyz(CardScriptRegistry r) {
        // ZW - Phoenix Bow
        r.register(SimpleScript.of(87008374L,
                on("equip", EffectType.IGNITION).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().player(ctx.controller()).spellTraps().stream()
                                .noneMatch(c -> c.isFaceUp() && c.data.id() == ctx.source().data.id()))
                        .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && c.data.name().equals("Number C39: Utopia Ray")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.HAND && ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.equipFromHand(ctx.source(), t, 1100, 0);
                        }).build(),
                rule("unique", RestrictionKind.UNIQUE_ON_FIELD, (ctx, c) -> false),
                on("burn", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.equippedMonster(ctx.source()) != null
                                && ctx.destroyedByBattleThisTurn(ctx.equippedMonster(ctx.source())).stream()
                                .anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()));

        // Photon Caesar
        r.register(SimpleScript.of(13492423L, on("twin", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP))
                .condition(ctx -> room(ctx) && !caesars(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = caesars(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Superdimensional Robot Galaxy Destroyer
        r.register(SimpleScript.of(66523544L,
                on("wipe", EffectType.IGNITION).oncePerTurn().destroysSpellTraps(ctx -> !opponentBackrow(ctx).isEmpty())
                        .condition(ctx -> up(ctx.source()) && !opponentBackrow(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.destroyAll(opponentBackrow(ctx))).build(),
                rule("no_response", RestrictionKind.NO_CARD_ACTIVATIONS_IN_RESPONSE, (ctx, c) -> false)));

        // Number 6: Chronomaly Atlandis
        r.register(SimpleScript.of(9161357L,
                on("relic", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && c.data.name().startsWith("Number")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!up(ctx.source()) || !ctx.isStillValidTarget(t)) return;
                            int atk = ctx.originalAtk(t);
                            if (!ctx.equipMonster(t, ctx.source())) return;
                            CardInstance held = ctx.state().card(t.uid);
                            ctx.setCardCounter(held, "atlandis", ctx.source().uid + 1);
                            ctx.adjustEquipBonus(held, atk / 2, 0);
                        }).build(),
                on("judgment", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() != Phase.MAIN2)
                        .cost(Cost.of(ctx -> ctx.overlayCount(ctx.source()) > 0 && relic(ctx) != null, ctx -> {
                            CardInstance relic = relic(ctx);
                            ctx.detachMaterials(ctx.source(), 1);
                            ctx.sendToGraveyard(relic);
                            ctx.noBattlePhaseThisTurn();
                        }))
                        .resolve(ctx -> ctx.halveLifePoints(ctx.opponent())).build()));

        // Gagagarevenge
        r.register(SimpleScript.of(90673413L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && gagaga(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            CardInstance summoned = ctx.state().card(t.uid);
                            ctx.equip(ctx.source(), summoned, 0, 0);
                            ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }).build(),
                on("release", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.SPELL_TRAP_ZONE
                                && linked(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance m = linked(ctx);
                            if (m != null) ctx.destroy(m);
                        }).build(),
                on("legacy", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.equipHolderWhenItLeftTheField(ctx.source()) >= 0
                                && ctx.state().card(ctx.equipHolderWhenItLeftTheField(ctx.source())) != null
                                && ctx.state().card(ctx.equipHolderWhenItLeftTheField(ctx.source())).zone() == ZoneType.OVERLAY)
                        .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> c.isFaceUp() && c.data.monster().isXyz()).toList()
                                .forEach(c -> ctx.modifyStats(c, 300, 0))).build()));

        // Overlay Regen
        r.register(SimpleScript.of(27068117L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.data.monster().isXyz()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.attachMaterial(ctx.source(), t);
                }).build()));

        // Galaxy Queen's Light
        r.register(SimpleScript.of(52340274L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && !c.data.monster().isXyz() && ctx.level(c) >= 7))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int level = ctx.level(t);
                    ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(c -> c != t && c.isFaceUp() && !c.data.monster().isXyz()).toList()
                            .forEach(c -> ctx.setLevelThisTurn(c, level));
                }).build()));

        // Gagagarush — un effet de monstre adverse cible un de vos « Gagaga » : annulé, détruit, puis dommages.
        r.register(SimpleScript.of(13166204L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> targetsGagaga(ctx, ctx.respondingTo()))
                .resolve(ctx -> {
                    ChainLink link = ctx.respondingTo();
                    if (link == null || !ctx.negateEffect(link)) return;
                    CardInstance m = link.source();
                    if (!m.zone().isOnField() && m.zone() != ZoneType.HAND || !ctx.destroyAnywhere(m)) return;
                    CardInstance dead = ctx.state().card(m.uid);
                    if (dead == null || dead.zone() != ZoneType.GRAVEYARD) return;
                    ctx.then();
                    ctx.inflictDamage(ctx.opponent(), Math.max(dead.data.monster().atk(), dead.data.monster().def()));
                }).build()));

        // Xyz Soul
        r.register(SimpleScript.of(11228035L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.damageNotYetCalculated())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && c.data.monster().isXyz()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    boolean back = ctx.chooseOption(ctx.controller(), "ygocraft.select.xyz_soul_return",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0;
                    int bonus = t.data.monster().rank() * 200;
                    ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).toList()
                            .forEach(c -> ctx.modifyStatsUntil(c, bonus, 0, EffectContext.Until.END_OF_TURN));
                    if (back) ctx.returnToHand(t);                       // un Xyz « renvoyé en main » va dans l'Extra Deck
                }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mineUp(EffectContext ctx, CardInstance c) { return up(c) && c.controller() == ctx.controller(); }

    private static boolean heroic(CardInstance c) { return Filters.isArchetype(c, "Heroic"); }

    private static boolean chrono(CardInstance c) { return Filters.isArchetype(c, "Chronomaly"); }

    private static boolean gagaga(CardInstance c) { return Filters.isArchetype(c, "Gagaga"); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).roomForMonster(-1); }

    /** Le monstre {@code uid} détruit au combat par la source et au Cimetière, sinon null. */
    private static CardInstance spoil(EffectContext ctx, int uid) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .filter(c -> c.uid == uid && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()).findFirst().orElse(null);
    }

    private static List<CardInstance> named(EffectContext ctx, String name, ZoneType other) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.hand().stream(), (other == ZoneType.DECK ? me.deck() : me.graveyard()).stream())
                .filter(c -> c.data.name().equals(name) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> lances(EffectContext ctx) { return named(ctx, "Heroic Challenger - Double Lance", ZoneType.GRAVEYARD); }

    private static List<CardInstance> caesars(EffectContext ctx) { return named(ctx, "Photon Caesar", ZoneType.DECK); }

    private static List<CardInstance> allies(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.hand().stream(), me.graveyard().stream())
                .filter(c -> c.data.isMonster() && chrono(c) && !c.data.name().equals("Chronomaly Crystal Bones")
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> skullTargets(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.deck().stream(), me.graveyard().stream())
                .filter(c -> c.data.isMonster() && chrono(c) && !c.data.name().equals("Chronomaly Crystal Skull")).toList();
    }

    private static List<CardInstance> stones(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && chrono(c) && ctx.levelAtMost(c, 4)
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static boolean lostChronomaly(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && chrono(c)
                && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    private static List<CardInstance> opponentBackrow(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps();
    }

    /** La carte équipée à la source par son propre effet (Atlandis), ou null. */
    private static CardInstance relic(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.equippedToUid() != null
                && c.equippedToUid() == ctx.source().uid && ctx.cardCounter(c, "atlandis") == ctx.source().uid + 1).findFirst().orElse(null);
    }

    /** Monstre relancé par Gagagarevenge et encore sur le Terrain (lu après le départ de la carte), ou null. */
    private static CardInstance linked(EffectContext ctx) {
        int uid = ctx.previousCardCounter(ctx.source(), "linked") - 1;
        CardInstance m = uid < 0 ? null : ctx.state().card(uid);
        return m != null && m.zone() == ZoneType.MONSTER_ZONE ? m : null;
    }

    private static boolean targetsGagaga(EffectContext ctx, ChainLink link) {
        if (link == null || link.controller() != ctx.opponent() || !link.source().data.isMonster()
                || link.effect().type() == EffectType.CARD_ACTIVATION) return false;
        return link.targetUids().stream().map(u -> ctx.state().card(u)).anyMatch(c -> c != null && mineUp(ctx, c) && gagaga(c));
    }
}
