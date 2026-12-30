package com.ygocraft.cards.sece;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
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
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Secrets of Eternity, lot B. */
final class SeceScriptsB {
    private SeceScriptsB() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean ritualBeast(CardInstance c) { return Filters.isArchetype(c, "Ritual Beast"); }

    private static int freeMain(EffectContext ctx) {
        return (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
    }

    static void register(CardScriptRegistry r) {
        ritualBeasts(r);
        fusionsAndMonsters(r);
        others(r);
    }

    // ------------------------------------------------------------------ Bêtes Spirituelles

    /** Monstres « Ritual Beast » du Deck du même Type que {@code extra}. */
    private static List<CardInstance> sameType(EffectContext ctx, CardInstance extra) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ritualBeast(c) && ctx.race(c) == ctx.race(extra)).toList();
    }

    private static List<CardInstance> rampenguBanishable(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> ritualBeast(c) && !sameType(ctx, c).isEmpty()).toList();
    }

    private static void ritualBeasts(CardScriptRegistry r) {
        // Rampengu — bannit 1 « Ritual Beast » de l'Extra Deck, envoie 1 « Ritual Beast » de même Type du Deck.
        add(r, 88123329L, rule("once", RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, (ctx, c) -> false),
                on("feed", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanish() && !rampenguBanishable(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> extra = rampenguBanishable(ctx);
                            if (extra.isEmpty()) return;
                            CardInstance gone = ctx.select("ygocraft.select.banish", extra, 1, 1).getFirst();
                            ctx.banish(gone);
                            if (gone.zone() != ZoneType.BANISHED) return;
                            List<CardInstance> found = sameType(ctx, gone);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Ritual Beast Ambush — 1 Dompteur + 1 Bête Spirituelle (bannis / Cimetière) en Défense ; puis « Ritual Beast » seulement.
        add(r, 57815601L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> freeMain(ctx) >= 2)
                .target(Targeting.oneEach(
                        (ctx, c) -> lost(ctx, c) && Filters.isArchetype(c, "Ritual Beast Tamer"),
                        (ctx, c) -> lost(ctx, c) && Filters.isArchetype(c, "Spiritual Beast")))
                .resolve(ctx -> {
                    List<CardInstance> back = new ArrayList<>(ctx.targets().stream()
                            .filter(t -> ctx.isStillValidTarget(t) && ctx.canBeSpecialSummoned(t, BattlePosition.FACE_UP_DEFENSE)).toList());
                    int room = freeMain(ctx);
                    if (room > 0 && !back.isEmpty()) {
                        if (back.size() > room) {
                            CardInstance keep = ctx.select("ygocraft.select.special_summon", back, 1, 1).getFirst();
                            back.stream().filter(c -> c != keep && c.zone() == ZoneType.BANISHED).toList().forEach(ctx::sendToGraveyard);
                            back = new ArrayList<>(List.of(keep));
                        }
                        ctx.specialSummonTogether(back, ctx.controller(), back.stream().map(c -> BattlePosition.FACE_UP_DEFENSE).toList());
                    }
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (c2, c) -> !ritualBeast(c));
                }));
    }

    /** Monstre à soi, au Cimetière ou banni face recto, Invocable en Défense. */
    private static boolean lost(EffectContext ctx, CardInstance c) {
        return (c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.BANISHED && c.isFaceUp()) && c.owner == ctx.controller()
                && c.data.isMonster() && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
    }

    // ------------------------------------------------------------------ Fusion et monstres

    private static boolean tributedDark(EffectContext ctx) {
        return ctx.tributesOf(ctx.source()).stream().anyMatch(c -> ctx.tributedAttribute(c) == Attribute.DARK);
    }

    private static boolean tributeSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE;
    }

    /** Caius : bannit les cibles, 1000 dommages, puis toutes les cartes de même nom des monstres TÉNÈBRES bannis. */
    private static void caius(EffectContext ctx) {
        List<CardInstance> banished = new ArrayList<>();
        List<Integer> sides = new ArrayList<>();
        for (CardInstance t : ctx.targets()) {
            if (!ctx.isStillValidTarget(t)) continue;
            int side = t.controller();
            boolean token = t.isToken();
            ctx.banish(t);
            if (token || t.zone() == ZoneType.BANISHED) {
                banished.add(t);
                sides.add(side);
            }
        }
        if (banished.isEmpty()) return;
        ctx.inflictDamage(ctx.opponent(), 1000);
        boolean first = true;
        for (int i = 0; i < banished.size(); i++) {
            CardInstance b = banished.get(i);
            if (b.isToken() || !b.data.isMonster() || b.data.monster().attribute() != Attribute.DARK) continue;
            String name = Filters.nameOf(b);
            PlayerState p = ctx.state().player(sides.get(i));
            List<CardInstance> same = Stream.of(p.hand(), p.deck(), p.extraDeck(), p.graveyard())
                    .flatMap(List::stream).filter(c -> Filters.nameOf(c).equals(name)).toList();
            if (same.isEmpty()) continue;
            if (first) ctx.then();
            first = false;
            boolean fromDeck = same.stream().anyMatch(c -> c.zone() == ZoneType.DECK);
            same.forEach(ctx::banish);
            if (fromDeck) ctx.shuffleDeck(sides.get(i));
        }
    }

    private static EffectDefinition.Builder caiusEffect(String key, int max, boolean dark) {
        return on(key, TRIGGER).inflictsDamage(DamageThreat.OPPONENT).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> tributeSummonedSelf(ctx, e) && tributedDark(ctx) == dark)
                .target(new Targeting(1, max, (ctx, c) -> c.zone().isOnField()))
                .resolve(SeceScriptsB::caius);
    }

    private static List<CardInstance> gaias(EffectContext ctx) {
        return Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard()).flatMap(List::stream)
                .filter(c -> c.data.isMonster() && Filters.nameOf(c).toLowerCase(java.util.Locale.ROOT).contains("gaia the fierce knight")
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void fusionsAndMonsters(CardScriptRegistry r) {
        // Rune-Eyes Pendulum Dragon — attaques selon le Niveau d'origine du Matériel ; protégé s'il a absorbé un Pendule.
        add(r, 1516510L, on("runes", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || s.type() != SummonType.FUSION) return;
                    CardInstance me = ctx.source();
                    // le Magicien (un substitut d'Odd-Eyes ne l'est pas) ; 2 Magiciens substituables : le plus haut Niveau
                    int level = ctx.fusionMaterialsUsed(me).stream()
                            .filter(m -> !Filters.nameOf(m).equals("Odd-Eyes Pendulum Dragon") && m.data.monster().race() == MonsterRace.SPELLCASTER)
                            .mapToInt(m -> m.data.monster().level()).max().orElse(0);
                    if (level > 0) ctx.setCardCounter(me, "runes", level >= 5 ? 3 : 2);
                    if (ctx.fusedWithPendulumSummoned(me)) ctx.setCardCounter(me, "runes_ward", ctx.state().turnNumber());
                }),
                rule("twice", RestrictionKind.TWO_ATTACKS_ON_MONSTERS, (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "runes") == 2),
                rule("thrice", RestrictionKind.THREE_ATTACKS_ON_MONSTERS, (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "runes") == 3),
                rule("ward", RestrictionKind.UNAFFECTED_BY_OPPONENT_CARDS,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "runes_ward") == ctx.state().turnNumber()));

        // Caius the Mega Monarch — 1 Sacrifice de monstre Invoqué par Sacrifice ; bannit 1 (2 si TÉNÈBRES sacrifié).
        add(r, 87288189L, rule("one_tribute", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.wasTributeSummoned(c)),
                rule("one_tribute_set", RestrictionKind.MAY_SET_WITH_ONE_TRIBUTE_TOO, (ctx, c) -> false),
                caiusEffect("void", 1, false), caiusEffect("void_dark", 2, true));

        // Skilled Blue Magician — compteurs de Magie ; Invoque 1 « Gaia The Fierce Knight » ; donne 1 compteur depuis le Cimetière.
        r.register(new SimpleScript(88901771L, List.of(MfcScripts.spellCounterCharger(),
                on("skilled", IGNITION).specialSummons()
                        .condition(ctx -> !gaias(ctx).isEmpty())
                        .cost(Cost.tributing(Cost.of(ctx -> up(ctx.source()) && MfcScripts.spellCounters(ctx, ctx.source()) >= 3,
                                ctx -> ctx.tribute(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> found = gaias(ctx);
                            if (found.isEmpty() || freeMain(ctx) <= 0) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = m.zone() == ZoneType.DECK;
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("grave_charge", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.controller() && MfcScripts.canTakeSpellCounter(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) MfcScripts.placeSpellCounter(ctx, t);
                        }).build())));

        // Dragoons of Draconia — Effet Pendule : un Monstre Normal détruit au combat un monstre adverse : ajoute un Normal Niv. 4+.
        CardFilter bigNormal = (ctx, c) -> c.data.isNormalMonster() && c.data.monster().level() >= 4;
        add(r, 73779005L, on("pend_muster", TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                        && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && m.data.isNormalMonster()
                                && ctx.destroyedByBattleThisTurn(m).stream().anyMatch(v -> v.uid == d.uid()
                                        && ctx.controllerWhenItLeftTheField(v) == ctx.opponent())))
                .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> bigNormal.test(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> bigNormal.test(ctx, c)).toList();
                    if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || found.isEmpty()) return;
                    ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Doggy Diver — procédure si tous vos monstres face recto sont Niveau 4 ; Matériel Xyz seulement pour un Xyz Guerrier.
        add(r, 1003028L, on("procedure", CONTINUOUS).handSpecialSummon(ctx -> {
                    var mine = me(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
                    return !ctx.usedOncePerDuel("procedure:" + ctx.source().data.id() + ":" + ctx.state().turnNumber()) && !ctx.state().player(ctx.opponent()).monsters().isEmpty() && !mine.isEmpty()
                            && mine.stream().allMatch(c -> ctx.level(c) == 4);
                }),
                rule("once_way", RestrictionKind.PROCEDURE_ONCE_PER_TURN, (ctx, c) -> false),
                rule("warrior_xyz", RestrictionKind.XYZ_MATERIAL_ONLY_FOR, (ctx, xyz) -> ctx.race(xyz) == MonsterRace.WARRIOR));

        // Thunderclap Skywolf — Invoqué Spécialement depuis le Cimetière : détruit les monstres adverses, pas de Battle Phase.
        add(r, 13683298L, on("clap", TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()
                        && ctx.arrivedFrom(ctx.source()) == ZoneType.GRAVEYARD)
                .condition(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(CardInstance::isFaceUp))
                // « your Battle Phase » : rien à payer pendant le tour adverse
                .cost(Cost.of(ctx -> ctx.state().turnPlayer() != ctx.controller() || !ctx.battlePhaseThisTurn(), ctx -> {
                    if (ctx.state().turnPlayer() == ctx.controller()) ctx.noBattlePhaseThisTurn();
                }))
                .resolve(ctx -> ctx.destroyAll(ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList())));
    }

    // ------------------------------------------------------------------ Pièges

    private static boolean attackDeclared(EffectContext ctx) {
        return ctx.attackTarget() != null && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared);
    }

    private static void shrink(EffectContext ctx) {
        int turn = ctx.state().turnNumber();
        java.util.Set<String> before = new java.util.HashSet<>();     // déjà sur le Terrain : pas concernés
        for (int p = 0; p < 2; p++)
            for (CardInstance m : ctx.state().player(p).monsters()) before.add(m.uid + ":" + m.incarnation());
        ctx.restrictThisTurn(RestrictionKind.LEVEL_MINUS_ONE, (c2, c) -> c.data.isMonster() && (c.zone() == ZoneType.HAND
                || c.zone() == ZoneType.MONSTER_ZONE && c2.arrivedFrom(c) == ZoneType.HAND && c.turnPlaced() == turn
                        && !before.contains(c.uid + ":" + c.incarnation())));
    }

    private static void others(CardScriptRegistry r) {
        // Soul Strike — LP ≤ 4000, attaque déclarée : moitié des LP, +ATK = 4000 − LP jusqu'à la fin du tour adverse.
        add(r, 36376145L, on("activate", CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> me(ctx).lifePoints() <= 4000 && attackDeclared(ctx))
                .cost(Cost.of(ctx -> me(ctx).lifePoints() > 1, ctx -> ctx.payLifePoints(me(ctx).lifePoints() / 2)))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    int gap = 4000 - me(ctx).lifePoints();
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || gap <= 0) return;
                    ctx.modifyStatsUntil(t, gap, 0, ctx.state().turnPlayer() == ctx.opponent()
                            ? EffectContext.Until.END_OF_TURN : EffectContext.Until.END_OF_NEXT_TURN);
                }));

        // Mischief of the Gnomes — Niveaux des monstres en main −1 ce tour ; une 2e fois en se bannissant du Cimetière.
        add(r, 164710L, on("activate", CARD_ACTIVATION).resolve(SeceScriptsB::shrink),
                on("grave_shrink", QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))))
                        .resolve(SeceScriptsB::shrink));
    }
}
