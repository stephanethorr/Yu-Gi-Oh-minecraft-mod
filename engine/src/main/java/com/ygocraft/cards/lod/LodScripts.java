package com.ygocraft.cards.lod;

import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Legacy of Darkness (LOD). Mêmes règles que les autres extensions : une carte n'est scriptée que si TOUT son
 * texte est géré, avec le vocabulaire de {@code docs/CARD_FIDELITY.md}. Liste de travail : {@code docs/worklists/lod.md}
 * (avec, pour chaque carte, le lien du script de référence EDOPro, lu pour les cas limites).
 *
 * <p>Lot A (Magies), 1re partie : The A. Forces, Spring of Rebirth, Fusion Sword Murasame Blade, Heart of Clear Water,
 * Smoke Grenade of the Thief, Reinforcement of the Army, The Warrior Returning Alive, A Wingbeat of Giant Dragon,
 * Dragon's Gunfire, Stamping Destruction, Fengsheng Mirror, Creature Swap, Emergency Provisions, The Puppet Magic of
 * Dark Ruler.</p>
 * <p>Lot A (Magies), 2e partie : Double Snare, Magic Reflector, Array of Revealing Light, The Secret of the Bandit,
 * After the Struggle, Super Rejuvenation.</p>
 * <p>Lot A (Magies), 3e partie : Second Coin Toss, A Legendary Ocean, Convulsion of Nature. Spiritual Energy Settle
 * Machine dépend des monstres Spirit : avec eux (24d-4/5).</p>
 */
public final class LodScripts {
    private LodScripts() {}

    /** IDs des cartes à effet de LOD déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchA2(r);
        registerBatchA3(r);
    }

    static void registerBatchA(CardScriptRegistry r) {
        // The A. Forces — All Warrior-Type monsters you control gain 200 ATK for each Warrior or Spellcaster-Type monster
        // you control. (Type actuel : DNA Surgery compte ; seuls les monstres face recto ont un Type connu.)
        add(r, new SimpleScript(403847L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("forces", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> mine(ctx, c) && ctx.race(c) == MonsterRace.WARRIOR,
                                ctx -> 200 * (int) ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(m -> m.isFaceUp() && (ctx.race(m) == MonsterRace.WARRIOR || ctx.race(m) == MonsterRace.SPELLCASTER))
                                        .count(),
                                ctx -> 0).build())));

        // Spring of Rebirth — Increase your Life Points by 500 points every time monsters return from the field to the
        // owner's hand. (Référence EDOPro : monstres des deux joueurs ; 500 une fois par retour, même si plusieurs
        // monstres reviennent en même temps.)
        add(r, new SimpleScript(94425169L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("rebirth", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardMoved m
                                && m.from() == ZoneType.MONSTER_ZONE && m.to() == ZoneType.HAND)
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 500)).build())));

        // Fusion Sword Murasame Blade — Equip only to a Warrior-Type monster. It gains 800 ATK. While equipped to a
        // monster, this card cannot be destroyed by card effects. (Détruite par la règle si le monstre n'est plus Guerrier.)
        add(r, new SimpleScript(37684215L, List.of(
                equip(Filters.faceUpMonster().and((ctx, c) -> ctx.race(c) == MonsterRace.WARRIOR), 800, 0),
                EffectDefinition.builder("unbreakable", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                                (ctx, c) -> c == ctx.source() && ctx.equippedMonster(ctx.source()) != null).build(),
                EffectDefinition.builder("warrior_only", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m == null || ctx.race(m) == MonsterRace.WARRIOR;
                        }).build())));

        // Heart of Clear Water — If the equipped monster's ATK is 1300 or higher, this card is destroyed. The monster
        // equipped with this card is not destroyed as a result of battle or by the effect of a card that targets the
        // monster. (Damage calculation is applied normally.)
        add(r, new SimpleScript(64801562L, List.of(
                equip(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("battle", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                EffectDefinition.builder("targeted", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_TARGETING_EFFECT, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                EffectDefinition.builder("too_strong", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m == null || ctx.effectiveAtk(m) < 1300;
                        }).build())));

        // Smoke Grenade of the Thief — When this card is destroyed by a card effect while equipped to a monster: Look at
        // your opponent's hand and discard 1 card from their hand. (Destruction par la règle, faute de monstre : non.)
        add(r, new SimpleScript(63789924L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(ctx.source(), "equipped", 1);   // Posée face verso puis détruite : pas d'effet
                        }).build(),
                EffectDefinition.builder("smoke", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid
                                && s.from() == ZoneType.SPELL_TRAP_ZONE && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), "equipped") == 1)
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (hand.isEmpty()) return;
                            ctx.selectRevealed("ygocraft.select.discard_opponent", List.copyOf(hand), 1, 1).forEach(ctx::discard);
                        }).build())));

        // Reinforcement of the Army — Add 1 Level 4 or lower Warrior monster from your Deck to your hand.
        add(r, spell(32807846L, ctx -> !armyRecruits(ctx).isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> found = armyRecruits(ctx);
            if (found.isEmpty()) return;
            ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
            ctx.shuffleDeck(ctx.controller());
        }));

        // The Warrior Returning Alive — Target 1 Warrior-Type monster in your Graveyard; add that target to your hand.
        add(r, spell(95281259L, EffectParts.Condition.ALWAYS,
                Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> c.data.monster().race() == MonsterRace.WARRIOR)),
                ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // A Wingbeat of Giant Dragon — Return 1 Level 5 or higher Dragon-Type monster you control to the hand, and if you
        // do, destroy all Spell and Trap Cards on the field.
        add(r, SimpleScript.of(28596933L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !bigDragons(ctx).isEmpty())
                .threatensTraps((ctx, p) -> spellTraps(ctx).stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> {
                    List<CardInstance> dragons = bigDragons(ctx);
                    if (dragons.isEmpty()) return;
                    CardInstance d = ctx.select("ygocraft.select.return_dragon", dragons, 1, 1).getFirst();
                    ctx.returnToHand(d);
                    if (d.zone() != ZoneType.HAND) return;
                    for (CardInstance c : spellTraps(ctx)) if (c != ctx.source()) ctx.destroy(c);
                }).build()));

        // Dragon's Gunfire — If you control a Dragon monster: Activate 1 of these effects; ● Inflict 800 damage to your
        // opponent. ● Target 1 monster with 800 or less DEF; destroy that target. (Un effet = un choix d'activation.)
        add(r, new SimpleScript(55991637L, List.of(
                EffectDefinition.builder("burn", CARD_ACTIVATION).condition(LodScripts::controlsDragon)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)).build(),
                EffectDefinition.builder("destroy", CARD_ACTIVATION).condition(LodScripts::controlsDragon)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> ctx.effectiveDef(c) <= 800)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.effectiveDef(t) <= 800) ctx.destroy(t);
                        }).build())));

        // Stamping Destruction — If you control a Dragon monster: Target 1 Spell/Trap on the field; destroy that target,
        // and if you do, inflict 500 damage to its controller.
        add(r, SimpleScript.of(81385346L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(LodScripts::controlsDragon)
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.notSelf())))
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int controller = t.controller();
                    if (ctx.destroy(t)) ctx.inflictDamage(controller, 500);
                }).build()));

        // Fengsheng Mirror — Look at your opponent's hand. Select and discard 1 Spirit monster to the Graveyard if Spirit
        // monsters exist in his/her hand.
        add(r, spell(37406863L, ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
            if (hand.isEmpty()) return;
            // toute la main est montrée ; seuls les monstres Spirit peuvent être choisis (0 si aucun)
            List<CardInstance> spirits = hand.stream().filter(c -> c.data.isMonster()
                    && c.data.monster().abilities().contains(MonsterAbility.SPIRIT)).toList();
            List<CardInstance> seen = ctx.selectRevealed("ygocraft.select.discard_spirit", hand, spirits.isEmpty() ? 0 : 1, 1);
            for (CardInstance c : seen) if (spirits.contains(c)) ctx.discard(c);
        }));

        // Creature Swap — Each player chooses 1 monster they control and switches control of those monsters with each
        // other. Those monsters cannot change their battle positions for the rest of this turn.
        add(r, spell(31036355L, ctx -> !ctx.state().player(ctx.controller()).monsters().isEmpty()
                && !ctx.state().player(ctx.opponent()).monsters().isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> mine = List.copyOf(ctx.state().player(ctx.controller()).monsters());
            List<CardInstance> theirs = List.copyOf(ctx.state().player(ctx.opponent()).monsters());
            if (mine.isEmpty() || theirs.isEmpty()) return;
            CardInstance a = ctx.select(ctx.controller(), "ygocraft.select.creature_swap", mine, 1, 1).getFirst();
            CardInstance b = ctx.select(ctx.opponent(), "ygocraft.select.creature_swap", theirs, 1, 1).getFirst();
            ctx.giveControl(a, ctx.opponent());
            ctx.giveControl(b, ctx.controller());
            ctx.lockPositionThisTurn(a);
            ctx.lockPositionThisTurn(b);
        }));

        // Emergency Provisions — Send any number of other Spell/Trap Cards you control to the Graveyard; gain 1000 LP for
        // each card sent to the Graveyard this way. (Magie Jeu-Rapide ; l'envoi est le coût, au moins 1 carte.)
        add(r, SimpleScript.of(53046408L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.chooseUpTo("ygocraft.select.provisions", LodScripts::otherSpellTrapsYouControl, 6,
                        (ctx, chosen) -> {
                            int sent = 0;
                            for (CardInstance c : chosen) {
                                ctx.sendToGraveyard(c);
                                if (c.zone() == ZoneType.GRAVEYARD) sent++;
                            }
                            ctx.setCostValue(sent);
                        }))
                .resolve(ctx -> { if (ctx.costValue() > 0) ctx.gainLifePoints(ctx.controller(), 1000 * ctx.costValue()); }).build()));

        // The Puppet Magic of Dark Ruler — Select 1 Fiend-Type monster from your Graveyard. Remove from play monsters on
        // your side of the field whose total Levels exactly equal the Level of the selected Fiend-Type monster. Then
        // Special Summon the selected monster from your Graveyard. (Le texte actuel CIBLE le Démon.)
        add(r, spell(40703393L, EffectParts.Condition.ALWAYS,
                Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou()).and((ctx, c) ->
                        c.data.monster().race() == MonsterRace.FIEND && ctx.canBeSpecialSummoned(c)
                                && subsetWithLevels(ctx, levelsOnField(ctx), c.data.monster().level()))),
                ctx -> {
                    CardInstance fiend = ctx.target(0);
                    if (!ctx.isStillValidTarget(fiend)) return;
                    int need = fiend.data.monster().level();
                    List<CardInstance> pool = new ArrayList<>(levelsOnField(ctx));
                    if (!subsetWithLevels(ctx, pool, need)) return;
                    // choix un par un, en ne proposant que les monstres qui gardent une somme exacte possible
                    List<CardInstance> chosen = new ArrayList<>();
                    int left = need;
                    while (left > 0) {
                        final int rest = left;
                        List<CardInstance> ok = pool.stream().filter(m -> ctx.level(m) == rest
                                || (ctx.level(m) < rest && subsetWithLevels(ctx, without(pool, m), rest - ctx.level(m)))).toList();
                        CardInstance m = ctx.select("ygocraft.select.banish_levels", ok, 1, 1).getFirst();
                        chosen.add(m);
                        pool.remove(m);
                        left -= ctx.level(m);
                    }
                    var position = ctx.choosePosition(fiend);               // tous les choix avant de modifier le duel
                    for (CardInstance m : chosen) ctx.banish(m);
                    if (chosen.stream().allMatch(m -> m.zone() == ZoneType.BANISHED))
                        ctx.specialSummon(fiend, ctx.controller(), position);
                }));
    }

    static void registerBatchA2(CardScriptRegistry r) {
        // Double Snare — Destroy 1 face-up card on the field that has an effect that negates Trap Cards' effects.
        // (= une carte dont un effet annule les Pièges, comme Jinzo ; elle est ciblée)
        add(r, spell(3682106L, EffectParts.Condition.ALWAYS, Targeting.exactly(1, (ctx, c) -> ctx.negatesTraps(c)),
                ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && ctx.negatesTraps(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Magic Reflector — Target 1 face-up Spell Card you control; place 1 counter on it. If it would ever be
        // destroyed, remove the counter instead. (Référence EDOPro : pas elle-même ; destruction par un effet.)
        add(r, spell(61844784L, EffectParts.Condition.ALWAYS,
                Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller() && c.isFaceUp()
                        && c.data.isSpell() && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)),
                ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp()) ctx.addDestructionShield(ctx.target(0)); }));

        // Array of Revealing Light — Declare 1 Type of monster. Any monster of the declared Type cannot declare an attack
        // during the turn it is Normal Summoned, Flip Summoned or Special Summoned. (Magie de Terrain ; Type actuel.)
        add(r, new SimpleScript(69296555L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).resolve(ctx -> {
                    int race = ctx.chooseOption(ctx.controller(), "ygocraft.select.declare_type", raceKeys());
                    if (faceUpOnField(ctx.source())) ctx.declareType(MonsterRace.values()[race]);
                }).build(),
                EffectDefinition.builder("array", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && ctx.declaredType(ctx.source()) != null && ctx.race(c) == ctx.declaredType(ctx.source())
                                && ctx.summonedThisTurn(c)).build())));

        // The Secret of the Bandit — This card can only be activated during Main Phase 1. Select 1 face-up monster on the
        // field. Each time the selected monster inflicts Battle Damage to your opponent's Life Points this turn, your
        // opponent discards 1 random card. (Référence EDOPro : ciblé, l'un ou l'autre côté ; déclencheur obligatoire.)
        add(r, new SimpleScript(99351431L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).condition(LodScripts::mainPhase1)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.setCardCounter(t, "bandit_turn", ctx.state().turnNumber());
                            ctx.setCardCounter(t, "bandit_card", ctx.source().uid + 1);
                        }).build(),
                EffectDefinition.builder("steal", EffectType.TRIGGER)
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.BattleDamage b) || b.player() != ctx.opponent()) return false;
                            CardInstance m = ctx.state().card(b.sourceUid());
                            return m != null && ctx.cardCounter(m, "bandit_turn") == ctx.state().turnNumber()
                                    && ctx.cardCounter(m, "bandit_card") == ctx.source().uid + 1;
                        })
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));

        // After the Struggle — This card can only be activated during Main Phase 1. All monsters on both sides of the
        // field that have been involved in damage calculation are destroyed during the End Step of the turn.
        // (Référence EDOPro : attaquants et cibles d'un calcul des dommages, détruits à la fin de la Battle Phase.)
        add(r, spell(25345186L, LodScripts::mainPhase1, Targeting.NONE, ctx -> ctx.atEndOfBattlePhase(later -> {
            for (CardInstance m : later.involvedInDamageCalculationThisTurn())
                if (m.zone() == ZoneType.MONSTER_ZONE) later.destroy(m);
        })));

        // Super Rejuvenation — During the End Phase of the turn this card was activated, draw a number of cards equal to
        // the combined number of Dragon monsters you discarded or Tributed from your hand or field this turn.
        add(r, spell(27770341L, EffectParts.Condition.ALWAYS, Targeting.NONE, ctx -> ctx.atEndPhase(later -> {
            int n = later.tributedOrDiscardedThisTurn(later.controller(), MonsterRace.DRAGON);
            if (n > 0) later.draw(later.controller(), n);
        })));
    }

    static void registerBatchA3(CardScriptRegistry r) {
        // Second Coin Toss — When a coin toss is performed, you can choose to redo the coin toss. (If the toss involved
        // multiple coin flips, redo all of them.) You can only use the effect of "Second Coin Toss" once per turn.
        // (Référence EDOPro : seulement vos propres lancers ; on voit le résultat avant de décider.)
        add(r, new SimpleScript(36562627L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("redo", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.MAY_REDO_COIN_TOSSES, (ctx, c) -> false).build())));

        // A Legendary Ocean — (This card's name is always treated as "Umi".) All WATER monsters on the field gain 200
        // ATK/DEF. Reduce the Level of all WATER monsters in both players' hands and on the field by 1.
        // (Niveau réduit : Sacrifices pour l'Invocation Normale, effets qui lisent le Niveau via ctx.level.)
        add(r, new SimpleScript(295517L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("water", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && ctx.attribute(c) == com.ygocraft.engine.card.Attribute.WATER, ctx -> 200, ctx -> 200).build(),
                EffectDefinition.builder("levels", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.LEVEL_MINUS_ONE, (ctx, c) -> c.data.isMonster()
                                && (c.zone() == ZoneType.HAND || (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()))
                                && ctx.attribute(c) == com.ygocraft.engine.card.Attribute.WATER).build())));

        // Convulsion of Nature — As long as this card remains face-up on the field, both players must turn their
        // respective Decks upside down and proceed with the current Duel. (La carte du dessus est visible par tous et
        // on pioche par l'autre bout ; les Decks se retournent quand elle quitte le Terrain ou est annulée.)
        add(r, new SimpleScript(62966332L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("upside_down", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.DECKS_TURNED_OVER, (ctx, c) -> false).build())));
    }

    private static boolean mainPhase1(EffectContext ctx) { return ctx.state().phase() == com.ygocraft.engine.phase.Phase.MAIN1; }

    private static List<String> raceKeys() {
        return java.util.Arrays.stream(MonsterRace.values()).map(x -> "ygocraft.race." + x.name().toLowerCase(java.util.Locale.ROOT)).toList();
    }

    // ------------------------------------------------------------------------------------------------ outils

    private static boolean mine(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller();
    }

    private static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean controlsDragon(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.DRAGON);
    }

    private static List<CardInstance> bigDragons(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.DRAGON && ctx.level(m) >= 5).toList();
    }

    private static List<CardInstance> spellTraps(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>();
        for (int p = 0; p < 2; p++)
            for (CardInstance c : ctx.state().allCards())
                if (c.controller() == p && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)) all.add(c);
        return all;
    }

    private static List<CardInstance> otherSpellTrapsYouControl(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c != ctx.source() && c.controller() == ctx.controller()
                && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)).toList();
    }

    private static List<CardInstance> armyRecruits(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().race() == MonsterRace.WARRIOR && c.data.monster().level() <= 4).toList();
    }

    /** Vos monstres du Terrain qui ont un Niveau (pas les Xyz / Lien). */
    private static List<CardInstance> levelsOnField(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> ctx.level(m) > 0).toList();
    }

    private static List<CardInstance> without(List<CardInstance> pool, CardInstance m) {
        List<CardInstance> rest = new ArrayList<>(pool);
        rest.remove(m);
        return rest;
    }

    /** Un sous-ensemble (non vide si total > 0) de ces monstres a-t-il exactement ce total de Niveaux ? */
    static boolean subsetWithLevels(EffectContext ctx, List<CardInstance> monsters, int total) {
        boolean[] reach = new boolean[total + 1];
        reach[0] = true;
        for (CardInstance m : monsters) {
            int l = ctx.level(m);
            for (int s = total; s >= l; s--) if (reach[s - l]) reach[s] = true;
        }
        return total > 0 && reach[total];
    }

    private static EffectDefinition equip(EffectParts.CardFilter target, int atk, int def) {
        return EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
                }).build();
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    private static SimpleScript spell(long id, EffectParts.Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }
}
