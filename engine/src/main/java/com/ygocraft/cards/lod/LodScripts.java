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
 * <p>Lot B (Pièges) : Fatal Abacus, Life Absorbing Machine, Soul Demolition, The Dragon's Bead, Dragon's Rage, Bad
 * Reaction to Simochi, Ominous Fortunetelling, Bark of Dark Ruler, Ready for Intercepting, A Feint Plan, Burst Breath,
 * Blast with Chain, Disappear, Bubble Crash, Bottomless Trap Hole, Nutrient Z, Drop Off, Fiend Comedian. Spirit's
 * Invitation dépend des monstres Spirit (24d-4/5).</p>
 * <p>Lot B, 2e partie (24d-3b) : Royal Oppression (catégorie « effet qui Invoque Spécialement »), Last Turn.</p>
 * <p>Lot C (24d-4) : règle des monstres Spirit ({@link #spirit}), Spiritual Energy Settle Machine, Spirit's Invitation ;
 * monstres FLIP Mysterious Guard, Dragon Manipulator, Fiber Jar ; Yata-Garasu, Dark Ruler Ha Des, Lesser Fiend,
 * Possessed Dark Soul, Winged Minion, Skull Knight #2, Ryu-Kishin Clown, Twin-Headed Wolf, Freed the Matchless General,
 * Throwstone Unit, Marauding Captain, Frontier Wiseman, Exiled Force, The Hunter with 7 Weapons, Shadow Tamer, Tyrant
 * Dragon, Spear Dragon, Spirit Ryu, Cave Dragon.</p>
 * <p>Lot D (24d-5) : Gray Wing, Troop Dragon, Serpentine Princess, Patrician of Darkness, Thunder Nyan Nyan, Gradius'
 * Option, Woodland Sprite, Airknight Parshath, Twin-Headed Behemoth, Injection Fairy Lily et les Spirits Maharaghi, Inaba
 * White Rabbit, Susa Soldier, Yamata Dragon, Otohime, Hino-Kagu-Tsuchi, Asura Priest, Fushi No Tori, Great Long Nose.</p>
 */
public final class LodScripts {
    private LodScripts() {}

    /** IDs des cartes à effet de LOD déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchA2(r);
        registerBatchA3(r);
        registerBatchB(r);
        registerBatchB2(r);
        registerBatchC(r);
        registerBatchD(r);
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
        add(r, summoningSpell(40703393L, EffectParts.Condition.ALWAYS,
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

    static void registerBatchB(CardScriptRegistry r) {
        // Fatal Abacus — Each time 1 monster is sent from the field to the Graveyard, inflict 500 points of damage per card
        // to the respective card owner's Life Points. (un seul déclenchement par envoi simultané, 500 par monstre)
        add(r, new SimpleScript(77910045L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("abacus", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && monsterSentFromField(ctx, e) != null)
                        .resolve(ctx -> {
                            int[] perOwner = new int[2];
                            for (DuelEvent e : ctx.recentEvents()) {
                                CardInstance c = monsterSentFromField(ctx, e);
                                if (c != null) perOwner[c.owner]++;
                            }
                            for (int p = 0; p < 2; p++) if (perOwner[p] > 0) ctx.inflictDamage(p, 500 * perOwner[p]);
                        }).build())));

        // Life Absorbing Machine — During your Standby Phase, gain Life Points equal to half of the total Life Points you
        // paid during your last turn. (moitié arrondie au supérieur ; rien payé : pas d'effet)
        add(r, new SimpleScript(14318794L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("absorb", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.lifePointsPaidDuringLastTurn(ctx.controller()) > 0)
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), (ctx.lifePointsPaidDuringLastTurn(ctx.controller()) + 1) / 2))
                        .build())));

        // Soul Demolition — You can only activate this card's effect when you have a Fiend-Type monster on your side of the
        // field. Pay 500 Life Points to use this effect. Both players select 1 Monster Card from their opponent's Graveyard.
        // Remove the selected cards from play. (Texte actuel / EDOPro : chaque joueur bannit 1 monstre de SON Cimetière, le
        // joueur du tour choisit en premier ; effet rapide réutilisable ; Spirit Elimination remplace par le Terrain.)
        add(r, new SimpleScript(76297408L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("demolish", EffectType.QUICK)
                        .condition(ctx -> controlsFaceUp(ctx, MonsterRace.FIEND)
                                && (!ctx.banishableGraveyardMonstersOf(0, EffectParts.CardFilter.ANY).isEmpty()
                                || !ctx.banishableGraveyardMonstersOf(1, EffectParts.CardFilter.ANY).isEmpty()))
                        .cost(EffectParts.Cost.of(ctx -> lifePoints(ctx) >= 500, ctx -> ctx.payLifePoints(500)))
                        .resolve(ctx -> {
                            int first = ctx.state().turnPlayer();
                            List<CardInstance> chosen = new ArrayList<>();
                            for (int p : new int[]{first, 1 - first}) {
                                List<CardInstance> own = ctx.banishableGraveyardMonstersOf(p, EffectParts.CardFilter.ANY);
                                if (!own.isEmpty()) chosen.addAll(ctx.select(p, "ygocraft.select.soul_demolition", own, 1, 1));
                            }
                            chosen.forEach(ctx::banish);
                        }).build())));

        // The Dragon's Bead — Discard 1 card from your hand. Negate the effect of a Trap Card that targets 1 face-up
        // Dragon-Type monster and destroy the Trap Card. (effet rapide du Piège Continu face recto, en réponse)
        add(r, new SimpleScript(92408984L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("bead", EffectType.QUICK)
                        .condition(LodScripts::trapTargetsDragon)
                        .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost",
                                ctx -> ctx.state().player(ctx.controller()).hand(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build())));

        // Dragon's Rage — Dragon-Type monsters you control inflict piercing Battle Damage when they attack a Defense
        // Position monster.
        add(r, new SimpleScript(54178050L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("rage", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.PIERCING, (ctx, c) -> mine(ctx, c) && ctx.race(c) == MonsterRace.DRAGON).build())));

        // Bad Reaction to Simochi — As long as this card remains face-up on the field, any effect of increasing your
        // opponent's Life Points is changed to inflict the same amount of points in damage to your opponent's Life Points.
        add(r, new SimpleScript(40633297L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("simochi", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.REVERSE_RECOVERY, EffectParts.CardFilter.ANY).build())));

        // Ominous Fortunetelling — During your Standby Phase, select 1 random card from your opponent's hand. Call the type
        // of card (Monster, Spell, or Trap). If you call it right, inflict 700 points of damage to your opponent's Life
        // Points. You can use this effect only once per turn. (la carte est montrée aux deux joueurs)
        add(r, new SimpleScript(56995655L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("fortune", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (hand.isEmpty()) return;
                            CardInstance picked = hand.get(ctx.randomIndex(hand.size()));
                            int call = ctx.chooseOption(ctx.controller(), "ygocraft.select.call_card_type",
                                    List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap"));
                            ctx.reveal(picked);
                            int actual = picked.data.isMonster() ? 0 : picked.data.isSpell() ? 1 : 2;
                            if (call == actual) ctx.inflictDamage(ctx.opponent(), 700);
                        }).build())));

        // Bark of Dark Ruler — If a Fiend-Type monster you control battles, during the Damage Step: Pay LP (in multiples of
        // 100 points), then target the opponent's battling monster; that opponent's monster loses that much ATK and DEF,
        // until the end of this turn. (EDOPro : montant au plus vos LP, la plus haute des ATK/DEF de la cible et 5000)
        add(r, SimpleScript.of(41925941L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> barkTarget(ctx) != null && barkMax(ctx, barkTarget(ctx)) >= 100)
                .target(Targeting.exactly(1, (ctx, c) -> c == barkTarget(ctx)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || t.zone() != ZoneType.MONSTER_ZONE) return;
                    int max = barkMax(ctx, t);
                    if (max < 100) return;
                    List<String> amounts = new ArrayList<>();
                    for (int v = 100; v <= max; v += 100) amounts.add("number:" + v);
                    int paid = 100 * (ctx.chooseOption(ctx.controller(), "ygocraft.select.bark_amount", amounts) + 1);
                    ctx.payLifePoints(paid);
                    ctx.modifyStatsUntil(t, -paid, -paid, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Ready for Intercepting — Target 1 Warrior or Spellcaster monster on the field; change that target to face-down
        // Defense Position. (seul un monstre face recto a un Type connu ; pas un Jeton)
        add(r, spell(31785398L, EffectParts.Condition.ALWAYS, Targeting.exactly(1, Filters.faceUpMonster()
                .and((ctx, c) -> (ctx.race(c) == MonsterRace.WARRIOR || ctx.race(c) == MonsterRace.SPELLCASTER)
                        && !c.isToken() && ctx.faceDownAllowed())), ctx -> {
            CardInstance t = ctx.target(0);
            if (ctx.isStillValidTarget(t) && t.isFaceUp())
                ctx.changePosition(t, com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        }));

        // A Feint Plan — A player cannot attack face-down monsters during this turn. (les deux joueurs ; l'attaque directe
        // reste interdite si l'adversaire n'a que des monstres face verso)
        add(r, spell(68170903L, EffectParts.Condition.ALWAYS, Targeting.NONE, ctx -> ctx.restrictThisTurn(
                RestrictionKind.CANNOT_BE_ATTACK_TARGET, (c2, m) -> m.zone() == ZoneType.MONSTER_ZONE && !m.isFaceUp())));

        // Burst Breath — Tribute 1 Dragon-Type monster; destroy all face-up monsters on the field whose DEF is less than or
        // equal to the ATK the Tributed monster had on the field.
        add(r, SimpleScript.of(80163754L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", LodScripts::burstDragons, 1, (ctx, chosen) -> {
                    ctx.setCostValue(ctx.effectiveAtk(chosen.getFirst()));
                    ctx.tribute(chosen.getFirst());
                }))
                .resolve(ctx -> faceUpMonsters(ctx).stream().filter(m -> ctx.effectiveDef(m) <= ctx.costValue()).toList()
                        .forEach(ctx::destroy)).build()));

        // Blast with Chain — Target 1 face-up monster you control; equip this card to that target. It gains 500 ATK. If this
        // card is destroyed by a card effect while equipped: Target 1 card on the field; destroy that target.
        add(r, new SimpleScript(98239899L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || t.controller() != ctx.controller()) return;
                            ctx.equip(ctx.source(), t, 500, 0);
                            ctx.setCardCounter(ctx.source(), "equipped", 1);
                        }).build(),
                EffectDefinition.builder("own_only", EffectType.CONTINUOUS)        // équipée seulement à un de vos monstres
                        .restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m == null || m.controller() == ctx.controller();
                        }).build(),
                EffectDefinition.builder("blast", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid
                                && s.from() == ZoneType.SPELL_TRAP_ZONE && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), "equipped") == 1)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Disappear — Remove from play 1 card from your opponent's Graveyard. (EDOPro : cible)
        add(r, spell(24623598L, EffectParts.Condition.ALWAYS,
                Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByOpponent())),
                ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }));

        // Bubble Crash — This card can only be activated when any player has 6 or more cards on the field and/or in their
        // hand. The player(s) then select and send cards to their respective Graveyards until the amount remaining on the
        // field and in their hand is 5. (EDOPro : Bubble Crash compte pour son contrôleur mais ne peut pas être choisie ;
        // vous choisissez d'abord, puis l'adversaire ; tout est envoyé ensemble)
        add(r, spell(61622107L, ctx -> handAndField(ctx, 0).size() >= 6 || handAndField(ctx, 1).size() >= 6, Targeting.NONE, ctx -> {
            List<CardInstance> sent = new ArrayList<>();
            for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                List<CardInstance> all = handAndField(ctx, p);
                if (all.size() < 6) continue;
                List<CardInstance> choosable = all.stream().filter(c -> c != ctx.source()).toList();
                int excess = all.size() - 5;
                sent.addAll(ctx.select(p, "ygocraft.select.bubble_crash", choosable, excess, excess));
            }
            sent.forEach(ctx::sendToGraveyard);
        }));

        // Bottomless Trap Hole — When your opponent Summons a monster(s) with 1500 or more ATK: Destroy that monster(s) with
        // 1500 or more ATK, and if you do, banish it. (Invocation Normale, Flip ou Spéciale ; ne cible pas : les monstres
        // concernés sont marqués à l'activation)
        add(r, SimpleScript.of(29401950L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !bottomlessVictims(ctx).isEmpty())
                .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> bottomlessVictims(ctx)
                        .forEach(m -> ctx.setCardCounter(m, "bottomless_" + ctx.source().uid, 1))))
                .resolve(ctx -> faceUpMonsters(ctx).stream()
                        .filter(m -> ctx.cardCounter(m, "bottomless_" + ctx.source().uid) == 1 && ctx.effectiveAtk(m) >= 1500)
                        .toList().forEach(ctx::destroyAndBanish)).build()));

        // Nutrient Z — During damage calculation, when you are about to take 2000 or more battle damage: Gain 4000 LP first.
        add(r, SimpleScript.of(29389368L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().damageTiming() == com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION
                        && ctx.expectedBattleDamage(ctx.controller()) >= 2000)
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 4000)).build()));

        // Drop Off — When your opponent draws for their normal draw in their Draw Phase: Your opponent discards 1 card they
        // just drew. (la carte piochée est retenue à l'activation)
        add(r, SimpleScript.of(55773067L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> normalDraw(ctx) != null)
                .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.setCostValue(normalDraw(ctx).uid + 1)))
                .resolve(ctx -> {
                    CardInstance drawn = ctx.state().card(ctx.costValue() - 1);
                    if (drawn != null && drawn.zone() == ZoneType.HAND && drawn.controller() == ctx.opponent()) ctx.discard(drawn);
                }).build()));

        // Fiend Comedian — Toss a coin and call it. If you call it right, all your opponent's cards in the Graveyard are
        // removed from play immediately. If you call it wrong, send a number of cards equal to the cards in your opponent's
        // Graveyard from your Deck to your Graveyard. (EDOPro : il faut au moins autant de cartes dans votre Deck)
        add(r, spell(81172176L, ctx -> !comedianVictims(ctx).isEmpty()
                && ctx.state().player(ctx.controller()).deck().size() >= ctx.state().player(ctx.opponent()).graveyard().size(),
                Targeting.NONE, ctx -> {
                    if (ctx.callCoin()) comedianVictims(ctx).forEach(ctx::banish);
                    else ctx.sendTopOfDeckToGraveyard(ctx.controller(), ctx.state().player(ctx.opponent()).graveyard().size());
                }));
    }

    static void registerBatchB2(CardScriptRegistry r) {
        // Royal Oppression — Either player can pay 800 Life Points to negate the Special Summon of a monster(s), and/or an
        // effect that Special Summons a monster(s), and destroy those cards. (Piège Continu ; effet rapide des deux joueurs,
        // sans limite ; « stop » = activer la carte directement en réponse, comme EDOPro)
        EffectParts.Cost pay800 = EffectParts.Cost.of(ctx -> lifePoints(ctx) >= 800, ctx -> ctx.payLifePoints(800));
        EffectParts.Resolution oppress = ctx -> {
            var link = ctx.respondingTo();
            if (link != null) ctx.negateActivation(link);
            else specialSummonsToNegate(ctx).forEach(ctx::negateSummon);
        };
        add(r, new SimpleScript(93016201L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("stop", CARD_ACTIVATION).condition(LodScripts::canOppress).cost(pay800).resolve(oppress).build(),
                EffectDefinition.builder("oppress", EffectType.QUICK).eitherPlayer()
                        .condition(LodScripts::canOppress).cost(pay800).resolve(oppress).build())));

        // Last Turn — This card can only be activated during your opponent's turn when your Life Points are 1000 or less.
        // Select 1 monster on your side of the field and send all other cards on the field and in their respective owners'
        // hands to their respective Graveyards. After that, your opponent selects and Special Summons 1 monster from their
        // Deck in face-up Attack Position and attacks your selected monster. (Any Battle Damage from this battle is treated
        // as 0.) The player whose monster remains alone on the field at the End Phase of this turn wins the Duel. Any other
        // case results in a DRAW. (Le monstre du Deck est choisi avant l'envoi au Cimetière, qui ne change pas le Deck ;
        // activée pendant l'End Phase : vérification à la suivante, comme EDOPro.)
        add(r, SimpleScript.of(28566710L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> lifePoints(ctx) <= 1000 && ctx.state().turnPlayer() == ctx.opponent()
                        && !ctx.state().player(ctx.controller()).monsters().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters();
                    if (mine.isEmpty()) return;
                    CardInstance kept = ctx.select("ygocraft.select.last_turn_keep", mine, 1, 1).getFirst();
                    List<CardInstance> fromDeck = ctx.state().player(ctx.opponent()).deck().stream()
                            .filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
                    CardInstance challenger = fromDeck.isEmpty() ? null
                            : ctx.select(ctx.opponent(), "ygocraft.select.last_turn_challenger", fromDeck, 1, 1).getFirst();
                    for (CardInstance c : List.copyOf(ctx.state().allCards()))
                        if (c != kept && (c.zone() == ZoneType.HAND || c.zone().isOnField())) ctx.sendToGraveyard(c);
                    if (challenger != null && ctx.specialSummon(challenger, ctx.opponent(), com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK))
                        ctx.battleWithoutDamage(challenger, kept);
                    ctx.atNextEndPhase(end -> {
                        boolean m0 = !end.state().player(0).monsters().isEmpty(), m1 = !end.state().player(1).monsters().isEmpty();
                        end.decideDuel(m0 && !m1 ? 0 : m1 && !m0 ? 1 : 2, m0 != m1 ? "last_turn" : "last_turn_draw");
                    });
                }).build()));
    }

    static void registerBatchC(CardScriptRegistry r) {
        // Spiritual Energy Settle Machine — As long as this card remains face-up on the field, all Spirit monsters remain
        // face-up on the field and do not return to their owners' hands during the End Phase even if they are Normal
        // Summoned or flipped face-up. Discard 1 card from your hand during each of your End Phases. If you do not, destroy
        // this card. When this card is removed from the field, all face-up Spirit monsters return to the owners' hands.
        add(r, new SimpleScript(99173029L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .resolve(ctx -> ctx.setCardCounter(ctx.source(), "active", 1)).build(),
                EffectDefinition.builder("settle", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.SPIRITS_STAY, EffectParts.CardFilter.ANY).build(),
                EffectDefinition.builder("upkeep", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.PhaseChanged p
                                && p.phase() == com.ygocraft.engine.phase.Phase.END && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            List<CardInstance> hand = ctx.state().player(ctx.controller()).hand();
                            int choice = hand.isEmpty() ? 1 : ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                                    List.of("ygocraft.option.discard_one", "ygocraft.option.destroy_card"));
                            if (choice == 0) ctx.select("ygocraft.select.settle_discard", hand, 1, 1).forEach(ctx::discard);
                            else ctx.destroy(ctx.source());
                        }).build(),
                EffectDefinition.builder("release", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.SPELL_TRAP_ZONE && !ctx.source().zone().isOnField()
                                && ctx.previousCardCounter(ctx.source(), "active") == 1)
                        .resolve(ctx -> ctx.state().monstersOnField().stream()
                                .filter(m -> m.isFaceUp() && m.data.monster().has(MonsterAbility.SPIRIT)).toList()
                                .forEach(ctx::returnToHand)).build())));

        // Spirit's Invitation — Each time your Spirit monster returns to your hand, select 1 monster on your opponent's side
        // of the field and return it to its owner's hand. Pay 500 Life Points during each of your Standby Phases. If you do
        // not, destroy this card.
        add(r, new SimpleScript(92394653L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("invite", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardMoved m
                                && m.from() == ZoneType.MONSTER_ZONE && m.to() == ZoneType.HAND && ctx.state().card(m.uid()) != null
                                && ctx.state().card(m.uid()).owner == ctx.controller()
                                && ctx.state().card(m.uid()).data.monster().has(MonsterAbility.SPIRIT))
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> theirs = ctx.state().player(ctx.opponent()).monsters();
                            if (!theirs.isEmpty()) ctx.select("ygocraft.select.return_to_hand", theirs, 1, 1).forEach(ctx::returnToHand);
                        }).build(),
                upkeep(500))));

        // Mysterious Guard — FLIP: Target 1 face-up monster on the field, and if you control a face-up Warrior-Type
        // monster, you can target 1 additional face-up monster on the field; return the first target to the top of the
        // Deck, then return the additional target (if any) to the hand if you still control a face-up Warrior-Type monster.
        add(r, SimpleScript.of(1347977L, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(new Targeting(1, 2, Filters.faceUpMonster()).withSetRule((ctx, chosen) -> chosen.size() == 1
                        || controlsFaceUp(ctx, MonsterRace.WARRIOR)))
                .resolve(ctx -> {
                    CardInstance first = ctx.target(0);
                    if (ctx.isStillValidTarget(first) && first.isFaceUp()) ctx.sendToDeckTop(first);
                    if (ctx.targets().size() < 2) return;
                    CardInstance second = ctx.target(1);
                    if (ctx.isStillValidTarget(second) && second.isFaceUp() && controlsFaceUp(ctx, MonsterRace.WARRIOR))
                        ctx.returnToHand(second);
                }).build()));

        // Dragon Manipulator — FLIP: Take control of 1 face-up Dragon-Type monster on your opponent's side of the field
        // until the end of the End Phase.
        add(r, SimpleScript.of(63018132L, takeControlFlip(MonsterRace.DRAGON)));
        // Shadow Tamer — (This card is always treated as an "Archfiend" card.) FLIP: Target 1 Fiend-Type monster your
        // opponent controls; take control of that target until the End Phase.
        add(r, SimpleScript.of(37620434L, takeControlFlip(MonsterRace.FIEND)));

        // Fiber Jar — FLIP: Each player shuffles all cards from their hand, field, and Graveyard into the Deck, then draws 5
        // cards.
        add(r, SimpleScript.of(78706415L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
            for (CardInstance c : List.copyOf(ctx.state().allCards())) {
                if (c.zone() != ZoneType.HAND && c.zone() != ZoneType.GRAVEYARD && !c.zone().isOnField()) continue;
                if (c.isToken()) ctx.sendToGraveyard(c); else ctx.shuffleIntoDeckOf(c, c.owner);
            }
            ctx.shuffleDeck(0);
            ctx.shuffleDeck(1);
            ctx.draw(ctx.controller(), 5);
            ctx.draw(ctx.opponent(), 5);
        }).build()));

        // Yata-Garasu — Spirit. When this card inflicts Battle Damage to your opponent, they skip their next Draw Phase.
        add(r, new SimpleScript(3078576L, spirit(EffectDefinition.builder("crow", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .resolve(ctx -> ctx.skipNextPhase(ctx.opponent(), com.ygocraft.engine.phase.Phase.DRAW)).build())));

        // Dark Ruler Ha Des — Cannot be Special Summoned from the GY. Negate the effects of monsters destroyed by battle with
        // Fiend monsters you control.
        add(r, new SimpleScript(53982768L, List.of(
                EffectDefinition.builder("no_revival", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD, Filters.self()).build(),
                EffectDefinition.builder("ruler", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.NEGATE_BATTLE_VICTIMS, (ctx, c) -> mine(ctx, c) && ctx.race(c) == MonsterRace.FIEND).build())));

        // Lesser Fiend — (This card is always treated as an "Archfiend" card.) Banish any monster destroyed by battle with
        // this card.
        add(r, SimpleScript.of(16475472L, EffectDefinition.builder("banish", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.BANISH_BATTLE_VICTIMS, Filters.self()).build()));

        // Possessed Dark Soul — You can Tribute this face-up card; take control of all face-up Level 3 or lower monsters
        // your opponent currently controls.
        add(r, SimpleScript.of(52860176L, EffectDefinition.builder("possess", EffectType.IGNITION).cost(tributeSelf())
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .filter(m -> m.isFaceUp() && ctx.level(m) > 0 && ctx.level(m) <= 3).toList()
                        .forEach(m -> ctx.giveControl(m, ctx.controller()))).build()));

        // Winged Minion — Tribute this face-up card. Select 1 face-up Fiend-Type monster on the field. Increase the ATK and
        // DEF of the monster by 700 points as long as it remains face-up on the field.
        add(r, SimpleScript.of(89258225L, EffectDefinition.builder("minion", EffectType.IGNITION).cost(tributeSelf())
                .condition(ctx -> faceUpMonsters(ctx).stream().anyMatch(m -> m != ctx.source() && ctx.race(m) == MonsterRace.FIEND))
                .resolve(ctx -> {
                    List<CardInstance> fiends = faceUpMonsters(ctx).stream().filter(m -> ctx.race(m) == MonsterRace.FIEND).toList();
                    if (!fiends.isEmpty()) ctx.select("ygocraft.select.boost", fiends, 1, 1).forEach(m -> ctx.modifyStats(m, 700, 700));
                }).build()));

        // Skull Knight #2 — If you Tribute Summon a Fiend-Type monster by Tributing this monster, Special Summon 1 "Skull
        // Knight #2" from your Deck. Then shuffle your Deck.
        add(r, SimpleScript.of(15653824L, EffectDefinition.builder("knight", EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE
                        && s.player() == ctx.controller() && ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.state().card(s.uid()) != null && ctx.tributedForSummonOf(ctx.source(), ctx.state().card(s.uid()))
                        && ctx.race(ctx.state().card(s.uid())) == MonsterRace.FIEND)
                .condition(ctx -> !knights(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> copies = knights(ctx);
                    if (copies.isEmpty()) return;
                    CardInstance k = copies.getFirst();
                    ctx.specialSummon(k, ctx.controller(), ctx.choosePosition(k));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Ryu-Kishin Clown — When this card is Summoned (including Flip Summon and Special Summon), select 1 face-up monster
        // on the field and change its battle position.
        add(r, SimpleScript.of(42647539L, EffectDefinition.builder("clown", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                .resolve(ctx -> {
                    List<CardInstance> up = faceUpMonsters(ctx).stream().filter(m -> !m.data.monster().isLink()).toList();
                    if (up.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.change_position", up, 1, 1).getFirst();
                    ctx.changePosition(m, m.position().isAttack() ? com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE
                            : com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
                }).build()));

        // Twin-Headed Wolf — While you control another Fiend monster, negate the effects of Flip monsters destroyed by battle
        // with this card.
        add(r, SimpleScript.of(88132637L, EffectDefinition.builder("wolf", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NEGATE_FLIP_BATTLE_VICTIMS, (ctx, c) -> c == ctx.source()
                        && ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(m -> m != ctx.source() && m.isFaceUp() && ctx.race(m) == MonsterRace.FIEND)).build()));

        // Freed the Matchless General — Negate any Spell effects that target this card, and if you do, destroy that Spell
        // Card. During your Draw Phase, instead of conducting your normal draw: You can add 1 Level 4 or lower Warrior-Type
        // monster from your Deck to your hand. This card must be face-up on the field to activate and to resolve this effect.
        add(r, new SimpleScript(49681811L, List.of(
                EffectDefinition.builder("matchless", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.NEGATE_TARGETING_SPELLS, Filters.self()).build(),
                EffectDefinition.builder("recruit", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.DRAW
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.normalDrawPending()
                                && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        .condition(ctx -> !armyRecruits(ctx).isEmpty())
                        .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, EffectContext::skipNormalDraw))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.MONSTER_ZONE || !ctx.source().isFaceUp()) return;
                            List<CardInstance> found = armyRecruits(ctx);
                            if (found.isEmpty()) return;
                            ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                            ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Throwstone Unit — Tribute 1 Warrior-Type monster on your side of the field to destroy 1 face-up monster on the field
        // whose DEF is equal to or less than the ATK of this card. (pas lui-même, comme EDOPro)
        add(r, SimpleScript.of(76075810L, EffectDefinition.builder("throw", EffectType.IGNITION)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(m -> m != ctx.source() && (m.isFaceUp() ? ctx.race(m) : m.data.monster().race()) == MonsterRace.WARRIOR).toList(),
                        1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> ctx.effectiveDef(c) <= ctx.effectiveAtk(ctx.source()))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                            && ctx.effectiveDef(t) <= ctx.effectiveAtk(ctx.source())) ctx.destroy(t);
                }).build()));

        // Marauding Captain — Your opponent cannot target Warrior monsters for attacks, except this one. When this card is
        // Normal Summoned: You can Special Summon 1 Level 4 or lower monster from your hand.
        add(r, new SimpleScript(2460565L, List.of(
                EffectDefinition.builder("captain", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c != ctx.source() && mine(ctx, c)
                                && ctx.race(c) == MonsterRace.WARRIOR).build(),
                EffectDefinition.builder("call", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                        .condition(ctx -> !smallInHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> small = smallInHand(ctx);
                            if (small.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", small, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }).build())));

        // Frontier Wiseman — Negate any Spell effects that target a Warrior-Type monster you control, and if you do, destroy
        // that card.
        add(r, SimpleScript.of(38742075L, EffectDefinition.builder("wiseman", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NEGATE_TARGETING_SPELLS, (ctx, c) -> mine(ctx, c) && ctx.race(c) == MonsterRace.WARRIOR).build()));

        // Exiled Force — You can Tribute this card to target 1 monster on the field; destroy that target.
        add(r, SimpleScript.of(74131780L, EffectDefinition.builder("exile", EffectType.IGNITION).cost(tributeSelf())
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.notSelf())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // The Hunter with 7 Weapons — When this card is Normal Summoned, declare 1 Type of monster. When battling that Type
        // of monster, increase the ATK of this card by 1000 points during Damage Calculation.
        add(r, new SimpleScript(1525329L, List.of(
                EffectDefinition.builder("declare", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                        .resolve(ctx -> {
                            int race = ctx.chooseOption(ctx.controller(), "ygocraft.select.declare_type", raceKeys());
                            if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                                ctx.declareType(MonsterRace.values()[race]);
                        }).build(),
                EffectDefinition.builder("hunt", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> huntingTarget(ctx) ? 1000 : 0, ctx -> 0).build())));

        // Tyrant Dragon — During your Battle Phase, if your opponent controls a monster after this card's first attack, this
        // card can make a second attack. Negate any Trap effects that target this card on the field, and if you do, destroy
        // that Trap. This card cannot be Special Summoned from the GY, unless you Tribute 1 Dragon monster.
        add(r, new SimpleScript(94568601L, List.of(
                EffectDefinition.builder("second", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.SECOND_ATTACK, (ctx, c) -> c == ctx.source()
                                && !ctx.state().player(ctx.opponent()).monsters().isEmpty()).build(),
                EffectDefinition.builder("tyrant", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.NEGATE_TARGETING_TRAPS, Filters.self()).build(),
                EffectDefinition.builder("revival", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.SPECIAL_SUMMON_FROM_GRAVEYARD_TRIBUTES_DRAGON, Filters.self()).build())));

        // Spear Dragon — Piercing. If this card attacks, it is changed to Defense Position at the end of the Damage Step.
        add(r, new SimpleScript(31553716L, List.of(
                EffectDefinition.builder("spear", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()).build(),
                EffectDefinition.builder("rest", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.DEFENSE_AFTER_ATTACKING, Filters.self()).build())));

        // Spirit Ryu — During your Battle Step, if this card battles (Quick Effect): You can discard 1 Dragon monster to the
        // GY; this card gains 1000 ATK/DEF until the end of the Battle Phase.
        // (le joueur du tour n'a pas la priorité juste après sa déclaration d'attaque dans ce moteur : l'effet est aussi
        // utilisable au début du Damage Step, avant le calcul des dommages)
        add(r, SimpleScript.of(67957315L, EffectDefinition.builder("ryu", EffectType.QUICK).allowedInDamageStep()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.controller() && ryuTiming(ctx)
                        && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source()))
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        ctx.modifyStatsUntil(ctx.source(), 1000, 1000, EffectContext.Until.END_OF_BATTLE_PHASE);
                }).build()));

        // Cave Dragon — Cannot be Normal Summoned while you control a monster. This card cannot declare an attack unless you
        // control another Dragon-Type monster. (Pose Normale comprise)
        add(r, new SimpleScript(93220472L, List.of(
                EffectDefinition.builder("lonely", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.NORMAL_SUMMON_ONLY_WITHOUT_MONSTERS, Filters.self()).build(),
                EffectDefinition.builder("pack", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source()
                                && ctx.state().player(ctx.controller()).monsters().stream()
                                .noneMatch(m -> m != ctx.source() && m.isFaceUp() && ctx.race(m) == MonsterRace.DRAGON)).build())));
    }

    static void registerBatchD(CardScriptRegistry r) {
        // Gray Wing — Discard 1 card from your hand during your Main Phase 1. This monster can attack twice during the
        // Battle Phase of this turn. (pas si cet effet a déjà été appliqué ce tour-ci, comme EDOPro)
        add(r, SimpleScript.of(29618570L, EffectDefinition.builder("wings", EffectType.IGNITION)
                .condition(ctx -> mainPhase1(ctx) && ctx.state().turnNumber() > 1
                        && ctx.cardCounter(ctx.source(), "double_attack") != ctx.state().turnNumber())
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() != ZoneType.MONSTER_ZONE || !me.isFaceUp()) return;
                    int incarnation = me.incarnation();
                    ctx.setCardCounter(me, "double_attack", ctx.state().turnNumber());
                    ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (c2, c) -> c == c2.source() && c.incarnation() == incarnation);
                }).build()));

        // Troop Dragon — If this card is destroyed by battle and sent to the GY: Special Summon 1 "Troop Dragon" from your
        // Deck. (obligatoire)
        add(r, SimpleScript.of(55013285L, EffectDefinition.builder("troop", EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !troops(ctx).isEmpty()
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> copies = troops(ctx);
                    if (copies.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance t = copies.getFirst();
                    ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Serpentine Princess — If this face-up card is returned from the field to your Deck, select and Special Summon 1
        // Level 3 or lower monster from your Deck to your side of the field. Then shuffle your Deck.
        add(r, SimpleScript.of(71829750L, EffectDefinition.builder("princess", EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.DECK && ctx.source().zone() == ZoneType.DECK && ctx.leftFieldFaceUp(ctx.source()))
                .resolve(ctx -> {
                    List<CardInstance> small = ctx.state().player(ctx.controller()).freeMonsterZone() < 0 ? List.of()
                            : ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                            && c.data.monster().hasLevel() && c.data.monster().level() <= 3 && ctx.canBeSpecialSummoned(c)).toList();
                    if (!small.isEmpty()) {
                        CardInstance m = ctx.select("ygocraft.select.special_summon", small, 1, 1).getFirst();
                        ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                    }
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Patrician of Darkness — You choose the attack targets for your opponent's attacks. (le joueur adverse déclare
        // l'attaque d'un monstre ; vous choisissez lequel de vos monstres il attaque, parmi ceux qu'il pourrait attaquer)
        add(r, SimpleScript.of(19153634L, EffectDefinition.builder("patrician", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.OPPONENT_CHOOSES_ATTACK_TARGETS, (ctx, c) -> c.controller() == ctx.opponent()).build()));

        // Thunder Nyan Nyan — If there is a non-LIGHT monster on your side of the field, destroy this face-up card.
        // (monstres face recto, comme EDOPro)
        add(r, SimpleScript.of(70797118L, EffectDefinition.builder("nyan", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.state().player(ctx.controller()).monsters().stream()
                        .noneMatch(m -> m.isFaceUp() && ctx.attribute(m) != com.ygocraft.engine.card.Attribute.LIGHT)).build()));

        // Gradius' Option — This card cannot be Normal Summoned or Set. This monster can only be Special Summoned by
        // selecting 1 face-up "Gradius" on your side of the field. The ATK and DEF of this card becomes the same as the ATK
        // and DEF of the selected "Gradius". If the selected "Gradius" is removed from the field, destroy this card.
        add(r, new SimpleScript(14291024L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                        .summonProcedure((ctx, mats) -> mats.isEmpty() && !gradii(ctx).isEmpty()).build(),
                EffectDefinition.builder("select", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .resolve(ctx -> {
                            List<CardInstance> options = gradii(ctx);
                            if (options.isEmpty() || ctx.source().zone() != ZoneType.MONSTER_ZONE) return;
                            CardInstance g = ctx.select("ygocraft.select.gradius", options, 1, 1).getFirst();
                            ctx.setCardCounter(ctx.source(), "gradius", g.uid + 1);
                            ctx.setCardCounter(ctx.source(), "gradius_incarnation", g.incarnation());
                        }).build(),
                EffectDefinition.builder("copy", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> linkedGradius(ctx) == null ? 0 : ctx.effectiveAtk(linkedGradius(ctx)),
                                ctx -> linkedGradius(ctx) == null ? 0 : ctx.effectiveDef(linkedGradius(ctx))).build(),
                // sélectionné : il doit rester ; pas encore sélectionné (déclencheur en attente) : il faut un Gradius face recto
                EffectDefinition.builder("leave", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.cardCounter(c, "gradius") == 0
                                ? !gradii(ctx).isEmpty() : linkedGradius(ctx) != null).build())));

        // Woodland Sprite — Send 1 Equip Card equipped to this card to the Graveyard. Inflict 500 points of damage to your
        // opponent's Life Points.
        add(r, SimpleScript.of(6979239L, EffectDefinition.builder("sprite", EffectType.IGNITION)
                .cost(EffectParts.Cost.choose("ygocraft.select.send_equip", LodScripts::equipsOnSelf, 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));

        // Airknight Parshath — If this card attacks a Defense Position monster, inflict piercing battle damage. If this card
        // inflicts battle damage to your opponent: Draw 1 card.
        add(r, new SimpleScript(18036057L, List.of(
                EffectDefinition.builder("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()).build(),
                EffectDefinition.builder("draw", EffectType.TRIGGER).when(LodScripts::damagedOpponent)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build())));

        // Twin-Headed Behemoth — During the End Phase, if this card is in the GY because it was destroyed on the field and
        // sent there this turn: You can Special Summon this card, but its ATK/DEF become 1000. You can only use this effect
        // of "Twin-Headed Behemoth" once per Duel.
        add(r, SimpleScript.of(43586926L, EffectDefinition.builder("behemoth", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.END
                        && ctx.destroyedOnFieldThisTurn(ctx.source()) && ctx.duelFlag("behemoth:" + ctx.controller()) == 0)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.setDuelFlag("behemoth:" + ctx.controller(), 1)))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (!ctx.destroyedOnFieldThisTurn(me)) return;
                    var monster = me.data.monster();
                    if (ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me)))
                        ctx.modifyStats(me, 1000 - monster.atk(), 1000 - monster.def());
                }).build()));

        // Injection Fairy Lily — If this card attacks or is attacked, during damage calculation (in either player's turn):
        // You can pay 2000 LP once per battle; this card gains 3000 ATK during that damage calculation only.
        add(r, SimpleScript.of(79575620L, EffectDefinition.builder("injection", EffectType.QUICK).allowedInDamageStep()
                .condition(ctx -> lilyBattle(ctx) != 0 && ctx.cardCounter(ctx.source(), "injection") != lilyBattle(ctx))
                .cost(EffectParts.Cost.of(ctx -> lifePoints(ctx) >= 2000, ctx -> {
                    ctx.setCardCounter(ctx.source(), "injection", lilyBattle(ctx));
                    ctx.payLifePoints(2000);
                }))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        ctx.modifyStatsUntil(ctx.source(), 3000, 0, EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                }).build()));

        // ---- Spirits : « This card cannot be Special Summoned. This card returns to the owner's hand during the End Phase
        //      of the turn that this card is Normal Summoned or flipped face-up. » (voir spirit()) ----

        // Maharaghi — If this card is Normal Summoned or flipped face-up, look at 1 card on the top of your Deck during your
        // next Draw Phase (before you draw), and return the card to the top or the bottom of your Deck.
        add(r, new SimpleScript(40695128L, spirit(
                EffectDefinition.builder("arm", EffectType.TRIGGER).when(LodScripts::normalSummonedOrFlipped)
                        .resolve(ctx -> {
                            ctx.setDuelFlag("maharaghi:" + ctx.controller(), ctx.source().uid + 1);
                            ctx.setDuelFlag("maharaghi_turn:" + ctx.controller(), ctx.state().turnNumber());
                        }).build(),
                EffectDefinition.builder("look", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.DRAW
                                && ctx.normalDrawPending() && maharaghiArmed(ctx))
                        .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS,
                                ctx -> ctx.setDuelFlag("maharaghi:" + ctx.state().turnPlayer(), 0)))
                        .resolve(ctx -> {
                            int p = ctx.state().turnPlayer();
                            List<CardInstance> deck = ctx.state().player(p).deck();
                            if (deck.isEmpty()) return;
                            ctx.select(p, "ygocraft.select.maharaghi", List.of(deck.getFirst()), 0, 1).forEach(ctx::sendToDeckBottom);
                        }).build())));

        // Inaba White Rabbit — This monster attacks your opponent's Life Points directly. (seulement directement, comme EDOPro)
        add(r, new SimpleScript(77084837L, spirit(
                EffectDefinition.builder("direct", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build(),
                EffectDefinition.builder("only_direct", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK_MONSTERS, Filters.self()).build())));

        // Susa Soldier — The Battle Damage this card inflicts to your opponent's Life Points is halved.
        add(r, new SimpleScript(40473581L, spirit(EffectDefinition.builder("halve", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.HALVE_BATTLE_DAMAGE, Filters.self()).build())));

        // Yamata Dragon — When this card inflicts Battle Damage to your opponent, draw cards until you have 5 cards in your hand.
        add(r, new SimpleScript(76862289L, spirit(EffectDefinition.builder("hydra", EffectType.TRIGGER).when(LodScripts::damagedOpponent)
                .resolve(ctx -> {
                    int missing = 5 - ctx.state().player(ctx.controller()).hand().size();
                    if (missing > 0) ctx.draw(ctx.controller(), missing);
                }).build())));

        // Otohime — When this card is Normal Summoned or flipped face-up: You can target 1 face-up monster your opponent
        // controls; change that target's battle position.
        add(r, new SimpleScript(39751093L, spirit(EffectDefinition.builder("tide", EffectType.TRIGGER).optional().canMissTiming()
                .allowedInDamageStep().when(LodScripts::normalSummonedOrFlipped)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and((ctx, c) -> !c.data.monster().isLink())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || t.controller() != ctx.opponent()) return;
                    ctx.changePosition(t, t.position().isAttack() ? com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE
                            : com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
                }).build())));

        // Hino-Kagu-Tsuchi — If this card inflicts Battle Damage to your opponent, they discard all cards in their hand
        // during the next Draw Phase, before they draw.
        add(r, new SimpleScript(75745607L, spirit(EffectDefinition.builder("blaze", EffectType.TRIGGER).when(LodScripts::damagedOpponent)
                .resolve(ctx -> ctx.beforeNextDraw(ctx.opponent(), later ->
                        List.copyOf(later.state().player(later.opponent()).hand()).forEach(later::discard))).build())));

        // Asura Priest — This card can attack all monsters your opponent controls once each.
        add(r, new SimpleScript(2134346L, spirit(EffectDefinition.builder("all", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.ATTACK_ALL, Filters.self()).build())));

        // Fushi No Tori — When this card inflicts Battle Damage to your opponent's Life Points, increase your Life Points by
        // an amount equal to the Battle Damage. (montant retenu au moment où l'effet se déclenche)
        add(r, new SimpleScript(38538445L, spirit(EffectDefinition.builder("phoenix", EffectType.TRIGGER).when(LodScripts::damagedOpponent)
                .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.setCostValue(damageDealt(ctx))))
                .resolve(ctx -> { if (ctx.costValue() > 0) ctx.gainLifePoints(ctx.controller(), ctx.costValue()); }).build())));

        // Great Long Nose — If this card inflicts Battle Damage to your opponent's Life Points, your opponent skips their next
        // Battle Phase.
        add(r, new SimpleScript(2356994L, spirit(EffectDefinition.builder("nose", EffectType.TRIGGER).when(LodScripts::damagedOpponent)
                .resolve(ctx -> ctx.skipNextPhase(ctx.opponent(), com.ygocraft.engine.phase.Phase.BATTLE)).build())));
    }

    private static List<CardInstance> troops(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.id() == 55013285L && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Gradius face recto que vous contrôlez (Gradius' Option). */
    private static List<CardInstance> gradii(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m.isFaceUp() && m.data.id() == 10992251L).toList();
    }

    /** Le Gradius sélectionné par cette Gradius' Option, s'il est toujours sur le Terrain (même carte). */
    private static CardInstance linkedGradius(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "gradius") - 1;
        CardInstance g = uid < 0 ? null : ctx.state().card(uid);
        return g != null && g.zone() == ZoneType.MONSTER_ZONE && g.incarnation() == ctx.cardCounter(ctx.source(), "gradius_incarnation") ? g : null;
    }

    /** Cartes d'Équipement équipées à cette carte (Woodland Sprite). */
    private static List<CardInstance> equipsOnSelf(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()
                && ctx.equippedMonster(c) == ctx.source()).toList();
    }

    /** « When/If this card inflicts Battle Damage to your opponent » */
    private static boolean damagedOpponent(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent();
    }

    /** Dommages de combat que cette carte vient d'infliger à l'adversaire (Fushi No Tori). */
    private static int damageDealt(EffectContext ctx) {
        int amount = 0;
        for (DuelEvent e : ctx.recentEvents())
            if (damagedOpponent(ctx, e)) amount = ((DuelEvent.BattleDamage) e).amount();
        return amount;
    }

    /** « If this card is Normal Summoned or flipped face-up » (Invocation Flip, retourné par une attaque ou un effet). */
    private static boolean normalSummonedOrFlipped(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s) return s.uid() == ctx.source().uid
                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE);
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    /** Maharaghi : c'est CETTE carte qui a armé l'effet pour la Draw Phase du joueur du tour, lors d'un tour précédent. */
    private static boolean maharaghiArmed(EffectContext ctx) {
        int p = ctx.state().turnPlayer();
        return ctx.duelFlag("maharaghi:" + p) == ctx.source().uid + 1 && ctx.duelFlag("maharaghi_turn:" + p) < ctx.state().turnNumber();
    }

    /**
     * Injection Fairy Lily : identifiant du combat en cours si cette carte y participe et que les dommages vont être
     * calculés (fenêtre « pendant le calcul des dommages »), sinon 0.
     */
    private static int lilyBattle(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        if (a == null || ctx.state().damageTiming() != com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION
                || (a != ctx.source() && ctx.attackTarget() != ctx.source()) || !faceUpOnField(ctx.source())) return 0;
        return ctx.state().turnNumber() * 1_000_000 + a.uid * 16 + a.attacksThisTurn();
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

    private static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return faceUpOnField(ctx.source()) && e instanceof DuelEvent.PhaseChanged p
                && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY && ctx.state().turnPlayer() == player;
    }

    /** Monstre envoyé du Terrain (zone Monstre) au Cimetière par cet événement, sinon null. */
    private static CardInstance monsterSentFromField(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.GRAVEYARD) return null;
        CardInstance c = ctx.state().card(m.uid());
        return c != null && c.data.isMonster() ? c : null;
    }

    private static int lifePoints(EffectContext ctx) { return ctx.state().player(ctx.controller()).lifePoints(); }

    private static boolean controlsFaceUp(EffectContext ctx, MonsterRace race) {
        return ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.race(m) == race);
    }

    /** The Dragon's Bead : le maillon auquel on répond est l'activation d'un Piège qui cible un Dragon face recto. */
    private static boolean trapTargetsDragon(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.effect().type() != CARD_ACTIVATION || !link.source().data.isTrap()) return false;
        for (int uid : link.targetUids()) {
            CardInstance t = ctx.state().card(uid);
            if (t != null && t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp() && ctx.race(t) == MonsterRace.DRAGON) return true;
        }
        return false;
    }

    /** Bark of Dark Ruler : monstre adverse face recto qui combat un de vos Démons face recto, pendant le Damage Step. */
    private static CardInstance barkTarget(EffectContext ctx) {
        var timing = ctx.state().damageTiming();
        if (ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE || (timing != com.ygocraft.engine.phase.DamageStepTiming.START
                && timing != com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION)) return null;
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (a == null || d == null || !a.isFaceUp() || !d.isFaceUp()) return null;
        if (mine(ctx, a) && ctx.race(a) == MonsterRace.FIEND && d.controller() == ctx.opponent()) return d;
        if (mine(ctx, d) && ctx.race(d) == MonsterRace.FIEND && a.controller() == ctx.opponent()) return a;
        return null;
    }

    /** Montant maximal (multiple de 100) : vos LP, la plus haute des ATK/DEF de la cible (arrondie à la centaine) et 5000. */
    private static int barkMax(EffectContext ctx, CardInstance t) {
        int stat = Math.max(ctx.effectiveAtk(t), ctx.effectiveDef(t));
        int cap = Math.min(Math.min(lifePoints(ctx), 5000), (stat + 99) / 100 * 100);
        return cap / 100 * 100;
    }

    private static List<CardInstance> faceUpMonsters(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
    }

    /** Burst Breath : vos Dragons dont l'ATK détruirait au moins un AUTRE monstre face recto. */
    private static List<CardInstance> burstDragons(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(d -> ctx.race(d) == MonsterRace.DRAGON && faceUpMonsters(ctx).stream()
                        .anyMatch(m -> m != d && ctx.effectiveDef(m) <= ctx.effectiveAtk(d))).toList();
    }

    /** Cartes en main et sur le Terrain contrôlées par ce joueur (Bubble Crash). */
    private static List<CardInstance> handAndField(EffectContext ctx, int player) {
        return ctx.state().allCards().stream().filter(c -> c.controller() == player
                && (c.zone() == ZoneType.HAND || c.zone().isOnField())).toList();
    }

    /** Bottomless Trap Hole : monstres que l'adversaire vient d'Invoquer, face recto avec 1500 ATK ou plus. */
    private static List<CardInstance> bottomlessVictims(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.opponent()) continue;
            CardInstance c = ctx.state().card(s.uid());
            if (c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.effectiveAtk(c) >= 1500 && !out.contains(c)) out.add(c);
        }
        return out;
    }

    /**
     * Monstre Spirit : ne peut pas être Invoqué Spécialement ; retourne en main pendant l'End Phase du tour où il a été
     * Invoqué Normalement ou retourné face recto (sauf sous Spiritual Energy Settle Machine). {@code more} : ses autres
     * effets.
     */
    static List<EffectDefinition> spirit(EffectDefinition... more) {
        List<EffectDefinition> out = new ArrayList<>(List.of(
                EffectDefinition.builder("spirit_only", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()).build(),
                EffectDefinition.builder("spirit_return", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.END
                                && spiritMustReturn(ctx))
                        .resolve(ctx -> { if (spiritMustReturn(ctx)) ctx.returnToHand(ctx.source()); }).build()));
        out.addAll(List.of(more));
        return out;
    }

    private static boolean ryuTiming(EffectContext ctx) {
        var step = ctx.state().battleStep();
        var t = ctx.state().damageTiming();
        return step == com.ygocraft.engine.phase.BattleStep.BATTLE || (step == com.ygocraft.engine.phase.BattleStep.DAMAGE
                && (t == com.ygocraft.engine.phase.DamageStepTiming.START || t == com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION));
    }

    private static boolean spiritMustReturn(EffectContext ctx) {
        CardInstance me = ctx.source();
        return me.zone() == ZoneType.MONSTER_ZONE && me.isFaceUp() && ctx.normalSummonedOrFlippedThisTurn(me)
                && !ctx.isRuleActive(RestrictionKind.SPIRITS_STAY);
    }

    /** « During each of your Standby Phases, pay N LP or destroy this card. » */
    private static EffectDefinition upkeep(int lp) {
        return EffectDefinition.builder("upkeep", EffectType.TRIGGER).when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                .resolve(ctx -> {
                    if (!faceUpOnField(ctx.source())) return;
                    boolean canPay = lifePoints(ctx) > lp;
                    int choice = canPay ? ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                            List.of("ygocraft.option.pay_" + lp, "ygocraft.option.destroy_card")) : 1;
                    if (choice == 0) ctx.payLifePoints(lp); else ctx.destroy(ctx.source());
                }).build();
    }

    /** FLIP : prenez le contrôle d'1 monstre face recto adverse de ce Type jusqu'à l'End Phase (cible). */
    private static EffectDefinition takeControlFlip(MonsterRace race) {
        return EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and((ctx, c) -> ctx.race(c) == race)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.race(t) == race) ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                }).build();
    }

    /** Coût « Sacrifiez cette carte (face recto) ». */
    private static EffectParts.Cost tributeSelf() {
        return EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp(),
                ctx -> ctx.tribute(ctx.source())));
    }

    private static List<CardInstance> knights(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.id() == 15653824L && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> smallInHand(EffectContext ctx) {
        if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return List.of();
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().hasLevel()
                && c.data.monster().level() <= 4 && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** The Hunter with 7 Weapons : en calcul des dommages contre un monstre du Type déclaré. */
    private static boolean huntingTarget(EffectContext ctx) {
        var timing = ctx.state().damageTiming();
        if (timing != com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION && timing != com.ygocraft.engine.phase.DamageStepTiming.CALCULATION)
            return false;
        MonsterRace declared = ctx.declaredType(ctx.source());
        if (declared == null) return false;
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        CardInstance other = a == ctx.source() ? d : d == ctx.source() ? a : null;
        return other != null && other.zone() == ZoneType.MONSTER_ZONE && other.isFaceUp() && ctx.race(other) == declared;
    }

    /** Royal Oppression : monstres dont l'Invocation SPÉCIALE est en attente de réponse (pas pendant une chaîne). */
    private static List<CardInstance> specialSummonsToNegate(EffectContext ctx) {
        if (ctx.respondingTo() != null) return List.of();
        return ctx.beingSummoned().stream().filter(m -> ctx.recentEvents().stream().anyMatch(e ->
                e instanceof DuelEvent.Summoned s && s.uid() == m.uid && s.type().isSpecial())).toList();
    }

    private static boolean canOppress(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null ? link.effect().specialSummons() : !specialSummonsToNegate(ctx).isEmpty();
    }

    /** Drop Off : carte que l'adversaire vient de piocher normalement pendant sa Draw Phase (toujours dans sa main). */
    private static CardInstance normalDraw(EffectContext ctx) {
        if (ctx.state().phase() != com.ygocraft.engine.phase.Phase.DRAW || ctx.state().turnPlayer() != ctx.opponent()) return null;
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.CardDrawn d) || d.player() != ctx.opponent() || ctx.drawnByEffect(d)) continue;
            CardInstance c = ctx.state().card(d.uid());
            if (c != null && c.zone() == ZoneType.HAND) return c;
        }
        return null;
    }

    /** Fiend Comedian : cartes du Cimetière adverse à bannir (Spirit Elimination adverse : ses monstres du Terrain à la place). */
    private static List<CardInstance> comedianVictims(EffectContext ctx) {
        if (!ctx.canBanishFromGraveyard()) return List.of();
        List<CardInstance> out = new ArrayList<>(ctx.state().player(ctx.opponent()).graveyard().stream()
                .filter(c -> !c.data.isMonster()).toList());
        out.addAll(ctx.banishableGraveyardMonstersOf(ctx.opponent(), EffectParts.CardFilter.ANY));
        return out;
    }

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

    /** Magie / Piège qui Invoque Spécialement à sa résolution (Royal Oppression peut l'annuler). */
    private static SimpleScript summoningSpell(long id, EffectParts.Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return spell(id, cond, targeting, res).specialSummons("activate");
    }

    private static SimpleScript spell(long id, EffectParts.Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }
}
