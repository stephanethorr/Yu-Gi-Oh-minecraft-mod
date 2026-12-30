package com.ygocraft.cards.cblz;

import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Cosmo Blazer et Zexal Collection Tin, lot F. */
final class CblzScriptsF {
    private CblzScriptsF() {}

    /** Compteur « You Got It Boss! » d'Orbital 7, montré sur la carte. */
    static final String BOSS = DuelEngine.SHOWN_COUNTER + "counter";

    static void register(CardScriptRegistry r) {
        cosmoBlazer(r);
        gagaga(r);
        photonMonsters(r);
        galaxyCards(r);
    }

    private static void cosmoBlazer(CardScriptRegistry r) {
        // Dododo Bot — Posé mais jamais Invoqué Normalement ; insensible aux autres cartes quand il attaque.
        r.register(SimpleScript.of(19700943L,
                on("no_summon", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_NORMAL_SUMMON, (ctx, c) -> false).build(),
                on("charge", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid) ctx.unaffectedDuringThisAttack(ctx.source());
                }).build()));

        // Gogogo Ghost — Invoqué Spécialement : ranime « Gogogo Golem » en Défense et passe en Défense.
        r.register(SimpleScript.of(56105047L, on("call", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                .condition(CblzScriptsF::room)
                .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && Filters.hasName(c, "Gogogo Golem")
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                    if (up(ctx.source()) && ctx.source().position().isAttack()) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        // Bacon Saver — du Cimetière, pendant le Battle Step d'une attaque : bannissez-le, l'attaque est annulée (1 fois par Duel).
        r.register(SimpleScript.of(82593786L, on("grave_negate", EffectType.QUICK)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().phase() == Phase.BATTLE
                        && ctx.state().battleStep() == BattleStep.BATTLE && ctx.attacker() != null && ctx.canBanishFromGraveyard()
                        && !ctx.usedOncePerDuel("bacon"))
                .cost(Cost.banishing(Cost.of(ctx -> !ctx.usedOncePerDuel("bacon") && ctx.canBanishFromGraveyard(), ctx -> {
                    ctx.markUsedOncePerDuel("bacon");
                    ctx.banish(ctx.source());
                })))
                .resolve(EffectContext::negateAttack).build()));

        // Garbage Ogre — envoyez-le de la main : cherchez « Garbage Lord ».
        r.register(SimpleScript.of(18698739L, on("litter", EffectType.IGNITION).fromHand().hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !lords(ctx).isEmpty())
                .cost(Cost.sending(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> search(ctx, lords(ctx))).build()));

        // Orbital 7 — retourné : 1 compteur ; retirez-les : ATK 2000, pas d'attaque directe, au Cimetière à la End Phase ;
        // Sacrifiez-le : récupérez un « Photon » / « Galaxy » du Cimetière.
        r.register(SimpleScript.of(71071546L,
                on("boss", EffectType.FLIP).resolve(ctx -> {
                    if (up(ctx.source())) ctx.setCardCounter(ctx.source(), BOSS, ctx.cardCounter(ctx.source(), BOSS) + 1);
                }).build(),
                on("overdrive", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.effectiveAtk(ctx.source()) != 2000)
                        .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), BOSS) > 0, ctx -> ctx.setCardCounter(ctx.source(), BOSS, 0)))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (!up(me)) return;
                            int uid = me.uid, life = me.incarnation();
                            ctx.setFinalAtk(me, 2000);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (c2, c) -> c.uid == uid && c.incarnation() == life);
                            ctx.atEndPhase(later -> {
                                CardInstance c = later.state().card(uid);
                                if (c != null && c.incarnation() == life && up(c)) later.sendToGraveyard(c);
                            });
                        }).build(),
                on("deliver", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.tributeSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && (photon(c) || galaxy(c)) && c != ctx.source()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Diamond Dire Wolf — détachez 1 : détruisez 1 de vos Bêtes / Bêtes-Guerriers / Bêtes Ailées et 1 autre carte.
        r.register(SimpleScript.of(95169481L, on("howl", EffectType.IGNITION).oncePerTurn()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.oneEach((ctx, c) -> up(c) && c.controller() == ctx.controller() && beast(ctx, c),
                        (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())).build()));

        // Zerozerock — vos monstres face recto en Attaque avec 0 ATK ne peuvent pas être visés par une attaque.
        r.register(SimpleScript.of(85446833L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("zero", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.position().isAttack() && ctx.effectiveAtk(c) == 0).build()));

        // Goblin Circus — votre End Phase : la carte du dessous du Deck passe dessus, ou est bannie face verso.
        r.register(SimpleScript.of(18658572L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("juggle", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> {
                            var deck = ctx.state().player(ctx.controller()).deck();
                            if (deck.isEmpty() || !ctx.source().zone().isOnField()) return;
                            CardInstance bottom = deck.getLast();
                            ctx.reveal(bottom);
                            ctx.andThen(next -> {
                                if (next.chooseOption(next.controller(), "ygocraft.select.goblin_circus",
                                        List.of("ygocraft.option.deck_top", "ygocraft.option.banish_face_down")) == 1 && next.canBanish())
                                    next.banishFaceDown(bottom);
                                else next.sendToDeckTop(bottom);
                            });
                        }).build()));
    }

    private static void gagaga(CardScriptRegistry r) {
        // Gagaga Clerk — depuis la main avec un autre « Gagaga ».
        r.register(SimpleScript.of(44250812L, on("clerk", EffectType.CONTINUOUS).handSpecialSummon(ctx ->
                ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && gagagaName(c) && !Filters.hasName(c, "Gagaga Clerk"))).build()));

        // Gagagadraw — bannissez 3 « Gagaga » du Cimetière : piochez 2.
        r.register(SimpleScript.of(21831848L, on("activate", EffectType.CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.banishableGraveyardMonsters((c2, c) -> gagagaName(c)), 3,
                        (ctx, l) -> l.forEach(ctx::banish)))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));

        // Dododo Warrior — sans Sacrifice avec 1800 ATK d'origine ; en attaquant, annule les effets du Cimetière adverse.
        r.register(SimpleScript.of(83274244L,
                on("free", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> true).build(),
                RdsScriptsE.originalStatsSetBySummon("weakened",
                        ctx -> ctx.cardCounter(ctx.source(), DuelEngine.NO_TRIBUTE_KEY) > 0, ctx -> 1800, null),
                on("silence", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid) ctx.negateOpponentGraveEffectsThisAttack();
                }).build()));

        // Gagagaback — un « Gagaga » détruit au combat ce tour : ranime les détruits au combat en Défense, 600 dommages chacun.
        r.register(SimpleScript.of(82052602L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.controller())
                .condition(ctx -> ctx.battleLossesThisTurn().stream().anyMatch(c -> gagagaName(c) && c.zone() != ZoneType.BANISHED)
                        && room(ctx) && !fallen(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = fallen(ctx);
                    var me = ctx.state().player(ctx.controller());
                    int free = (int) java.util.stream.IntStream.range(0, 5).filter(me::monsterZoneUsable).count();
                    int n = Math.min(free, found.size());
                    if (n <= 0) return;
                    var chosen = n == found.size() ? found : ctx.select("ygocraft.select.special_summon", found, n, n);
                    int summoned = 0;
                    for (CardInstance c : chosen) if (ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) summoned++;
                    if (summoned == 0) return;
                    int damage = 600 * summoned;
                    ctx.andThen(next -> next.inflictDamage(next.controller(), damage));
                }).build()));

        // Gagagashield — s'équipe à votre Magicien : deux fois par tour il n'est pas détruit.
        r.register(SimpleScript.of(18446701L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, CblzScriptsF::myWizard))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && myWizard(ctx, t) && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE)
                                ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                on("equip_only", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || myWizard(ctx, m);
                }).build(),
                on("guard", EffectType.CONTINUOUS).restriction(RestrictionKind.TWICE_PER_TURN_INDESTRUCTIBLE,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build()));
    }

    private static void photonMonsters(CardScriptRegistry r) {
        // Photon Pirate — bannissez un « Photon » du Cimetière : +1000 ATK jusqu'à la End Phase (2 fois par tour au total).
        r.register(SimpleScript.of(36834155L, on("plunder", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()) && ctx.activationsThisTurn().stream().filter(a -> !a.card() && a.player() == ctx.controller()
                        && ctx.state().card(a.uid()) != null && ctx.state().card(a.uid()).data.id() == 36834155L).count() < 2)
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.banishableGraveyardMonsters((c2, c) -> photon(c)), 1,
                        (ctx, l) -> ctx.banish(l.getFirst())))
                .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 1000, 0, EffectContext.Until.END_OF_TURN); }).build()));

        // Photon Satellite — son Niveau et celui d'un autre « Photon » deviennent leur somme.
        r.register(SimpleScript.of(63223260L, on("orbit", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.level(ctx.source()) > 0)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c != ctx.source()
                        && photon(c) && ctx.level(c) > 0))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), t = ctx.target(0);
                    if (!up(me) || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int sum = ctx.level(me) + ctx.level(t);
                    ctx.setCardCounter(me, DuelEngine.LEVEL_FIXED_KEY, sum);
                    ctx.setCardCounter(t, DuelEngine.LEVEL_FIXED_KEY, sum);
                }).build()));

        // Photon Slasher — depuis la main en Défense s'il y a un Xyz face recto.
        r.register(SimpleScript.of(9718968L,
                on("slash", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().allCards().stream()
                        .anyMatch(c -> up(c) && c.data.monster().isXyz())).build(),
                on("defense", EffectType.CONTINUOUS).restriction(RestrictionKind.PROCEDURE_IN_DEFENSE, Filters.self()).build()));

        // Kuriphoton — main : envoyez-le et payez 2000, aucun dommage ce tour ; Cimetière : échangez un « Photon » contre lui.
        r.register(SimpleScript.of(35112613L,
                on("shell", EffectType.QUICK).fromHand().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                        .cost(Cost.sending(Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 2000, ctx -> {
                            ctx.payLifePoints(2000);
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> ctx.preventAllDamageTo(ctx.controller(), ctx.state().turnNumber())).build(),
                on("grave_fetch", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.choose("ygocraft.select.send_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c.data.isMonster() && photon(c) && !Filters.hasName(c, "Kuriphoton")).toList(), 1,
                                (ctx, l) -> ctx.sendToGraveyard(l.getFirst())))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));

        // Dimension Wanderer — un monstre banni par l'effet de « Galaxy-Eyes Photon Dragon » : 3000 dommages.
        r.register(SimpleScript.of(62107612L, on("wander", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn()
                .allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.opponent())
                .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.BANISHED
                        && byGalaxyEyes(ctx, m.uid()))
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                .cost(Cost.sending(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 3000)).build()));
    }

    private static EffectDefinition.Builder knight(String key) {
        return on(key, EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL
                        && ctx.cardCounter(ctx.source(), DuelEngine.NO_TRIBUTE_KEY) > 0)
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    ctx.modifyStatsUntil(ctx.source(), -1000, 0, EffectContext.Until.END_OF_TURN);
                    if (!ctx.targets().isEmpty() && ctx.isStillValidTarget(ctx.target(0)) && room(ctx))
                        ctx.specialSummon(ctx.target(0), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                });
    }

    private static List<CardInstance> dragons(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()
                && Filters.hasName(c, "Galaxy-Eyes Photon Dragon") && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static void galaxyCards(CardScriptRegistry r) {
        // Galaxy Wizard — +4 Niveaux jusqu'à la fin du tour ; Sacrifiez-le : cherchez une carte « Galaxy ».
        r.register(SimpleScript.of(98555327L,
                on("ascend", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.changeLevelThisTurn(ctx.source(), 4); }).build(),
                on("seek", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && !stars(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> search(ctx, stars(ctx))).build()));

        // Galaxy Knight — sans Sacrifice avec un « Photon » / « Galaxy » ; ainsi Invoqué : -1000 ATK ce tour et ranime le Dragon.
        r.register(SimpleScript.of(35950025L,
                on("free", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                        (ctx, c) -> ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(m -> m.isFaceUp() && (photon(m) || galaxy(m)))).build(),
                // « Target … (if possible) » : cible obligatoire s'il y en a une, sinon le second effet
                knight("knight").condition(ctx -> !dragons(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> dragons(ctx).contains(c))).build(),
                knight("knight_alone").condition(ctx -> dragons(ctx).isEmpty()).build()));

        // Accellight — sans monstre : un « Photon » / « Galaxy » de Niveau 4 ou moins du Deck ; ni Invocation Normale ni Pose.
        r.register(SimpleScript.of(34838437L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && !ctx.state().player(ctx.controller()).normalSummonUsed() && room(ctx) && !young(ctx).isEmpty())
                .cost(Cost.of(ctx -> !ctx.state().player(ctx.controller()).normalSummonUsed(),
                        ctx -> ctx.banNormalSummons(ctx.controller(), ctx.state().turnNumber(), ctx.state().turnNumber(), true, false)))
                .resolve(ctx -> fromDeck(ctx, young(ctx), null)).build()));

        // Galaxy Expedition — avec un « Photon » / « Galaxy » de Niveau 5+ : un autre du Deck en Défense.
        r.register(SimpleScript.of(60222582L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && (photon(c) || galaxy(c)) && ctx.level(c) >= 5) && room(ctx) && !crew(ctx).isEmpty())
                .resolve(ctx -> fromDeck(ctx, crew(ctx), BattlePosition.FACE_UP_DEFENSE)).build()));

        // Galaxy Zero — ranime un « Photon » / « Galaxy » et s'y équipe : il n'attaque pas et n'active rien.
        r.register(SimpleScript.of(97617181L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(CblzScriptsF::room)
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && (photon(c) || galaxy(c))
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.isStillValidTarget(t)
                                    || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            ctx.setCardCounter(ctx.source(), "zero", t.uid + 1);
                            ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                on("equip_only", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || ctx.cardCounter(ctx.source(), "zero") == m.uid + 1;
                }).build(),
                on("frozen", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                on("mute", EffectType.CONTINUOUS).restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                on("instead", EffectType.CONTINUOUS).restriction(RestrictionKind.OPTIONAL_DESTROYED_INSTEAD,
                        (ctx, c) -> ctx.state().phase() == Phase.BATTLE && c == ctx.equippedMonster(ctx.source())).build(),
                on("fade", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.SPELL_TRAP_ZONE && m.to() != ZoneType.DECK
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()) && holder(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance m = holder(ctx);
                            if (m != null) ctx.setFinalAtk(m, 0);
                        }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean myGrave(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster();
    }

    private static boolean photon(CardInstance c) { return Filters.isArchetype(c, "Photon"); }

    private static boolean galaxy(CardInstance c) { return Filters.isArchetype(c, "Galaxy"); }

    private static boolean gagagaName(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Gagaga"); }

    private static boolean beast(EffectContext ctx, CardInstance c) {
        MonsterRace race = ctx.race(c);
        return race == MonsterRace.BEAST || race == MonsterRace.BEAST_WARRIOR || race == MonsterRace.WINGED_BEAST;
    }

    private static boolean myWizard(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.SPELLCASTER;
    }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> which) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(which).toList();
    }

    private static List<CardInstance> lords(EffectContext ctx) { return deck(ctx, c -> Filters.hasName(c, "Garbage Lord")); }

    private static List<CardInstance> stars(EffectContext ctx) {
        return deck(ctx, c -> galaxy(c) && !Filters.hasName(c, "Galaxy Wizard"));
    }

    private static List<CardInstance> young(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && (photon(c) || galaxy(c)) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> crew(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && (photon(c) || galaxy(c)) && ctx.level(c) >= 5
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE));
    }

    private static List<CardInstance> fallen(EffectContext ctx) {
        return ctx.myMonstersDestroyedByBattleThisTurn().stream()
                .filter(c -> ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static void search(EffectContext ctx, List<CardInstance> from) {
        if (from.isEmpty()) return;
        var found = ctx.selectRevealed("ygocraft.select.add_to_hand", from, 1, 1);
        if (found.isEmpty()) return;
        ctx.returnToHand(found.getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    /** Invoque 1 des cartes du Deck ; {@code position} null = au choix. */
    private static void fromDeck(EffectContext ctx, List<CardInstance> found, BattlePosition position) {
        if (found.isEmpty() || !room(ctx)) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), position != null ? position : ctx.choosePosition(c));
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean byGalaxyEyes(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.data.isMonster() && ctx.banishedByEffectOf(c) == 93717133L;
    }

    private static CardInstance holder(EffectContext ctx) {
        int uid = ctx.equipHolderWhenItLeftTheField(ctx.source());
        CardInstance m = uid < 0 ? null : ctx.state().card(uid);
        return m != null && up(m) ? m : null;
    }
}
