package com.ygocraft.cards.psv;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Pharaoh's Servant (PSV). Écrit par lots ; une carte n'est scriptée que si TOUT son texte (version
 * actuelle, affichée par le mod) est géré. Liste de travail : {@code docs/worklists/psv.md}.
 *
 * <p>Lot A : Rain of Mercy, Gift of The Mystical Elf, Buster Blader, Gravity Bind, Insect Barrier, 4-Starred Ladybug of
 * Doom, Bite Shoes, Backup Soldier, Limiter Removal, Bubonic Vermin, Insect Imitation.</p>
 * <p>Lot B (combat) : Mad Sword Beast, Fairy Meteor Crush (dommages perçants), Hayabusa Knight (seconde attaque),
 * Goblin Attack Force, Enchanted Javelin, Drill Bug.</p>
 * <p>Lot C (dommages, LP, déclencheurs de Pièges) : Numinous Healer, Attack and Receive, Minor Goblin Official, Burning
 * Land, Solemn Wishes, Skull Invitation, Chain Destruction, Michizure, Shadow of Eyes, Ceasefire.</p>
 * <p>Lot D (phases sautées, Équipements, résurrections) : Time Seal, Solomon's Lawbook, Gamble, 7 Completed, Invitation
 * to a Dark Sleep, Gearfried the Iron Knight, Type Zero Magic Crusher, Dust Tornado, Premature Burial, Call of the
 * Haunted, Monster Recovery.</p>
 * <p>Lot E (procédures et combat) : The Fiend Megacyber, Deepsea Warrior, The Legendary Fisherman, Bombardment Beetle,
 * Vampire Baby, Sword Hunter, Morphing Jar #2.</p>
 * <p>Lot F (annulations) : Jinzo, Imperial Order, Mystic Probe, Metal Detector, World Suppression, Armored Glass,
 * Magic Drain.</p>
 * <p>Lot G (bannissements, mains révélées, destructions par l'adversaire) : Nobleman of Crossout, Nobleman of
 * Extermination, The Shallow Grave, Earthshaker, Respect Play, The Eye of Truth, Inspection, Gust, Driving Snow.</p>
 * <p>Lot H : Lightforce Sword, Appropriate, Forced Requisition, The Regulation of Tribe, Cold Wave, Shift, Infinite
 * Dismissal.</p>
 * <p>Lot J : Graverobber, Kiseitai, Major Riot, Magical Hats, Parasite Paracide (PSV complète).</p>
 * <p>Lot I : Mirror Wall, DNA Surgery, Light of Intervention, Prohibition, Dimensionhole, Ground Collapse.</p>
 */
public final class PsvScripts {
    private PsvScripts() {}

    /** IDs des cartes à effet de PSV déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchB(r);
        registerBatchC(r);
        registerBatchD(r);
        registerBatchE(r);
        registerBatchF(r);
        registerBatchG(r);
        registerBatchH(r);
        registerBatchI(r);
        registerBatchJ(r);
    }

    static final long BUBONIC_VERMIN = 6104968L;

    /** Lot A : cartes qui n'utilisent que des mécaniques déjà présentes dans le moteur. */
    static void registerBatchA(CardScriptRegistry r) {
        // Rain of Mercy — Increases the Life Points of both players by 1000 points.
        add(r, spell(66719324L, Condition.ALWAYS, Targeting.NONE, ctx -> {
            ctx.gainLifePoints(ctx.controller(), 1000);
            ctx.gainLifePoints(ctx.opponent(), 1000);
        }).recoversLp("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.BOTH));
        // Gift of The Mystical Elf — Increase your Life Points by 300 points for each monster on the field.
        add(r, spell(98299011L, Condition.ALWAYS, Targeting.NONE,
                ctx -> ctx.gainLifePoints(ctx.controller(), 300 * ctx.state().monstersOnField().size())).recoversLp("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));
        // Buster Blader — Gains 500 ATK for each Dragon monster your opponent controls or is in their GY.
        // (les monstres face verso adverses ne comptent pas : leur Type n'est pas connu)
        add(r, SimpleScript.of(78193831L, EffectDefinition.builder("dragons", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), PsvScripts::busterBladerBonus, ctx -> 0).build()));
        // Gravity Bind — Level 4 or higher monsters cannot attack. (Piège Continu)
        add(r, new SimpleScript(85742772L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK, (ctx, c) -> levelOf(ctx, c) >= 4).build())));
        // Insect Barrier — Insect-Type monsters your opponent controls cannot declare an attack. (Magie Continue)
        add(r, new SimpleScript(23615409L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK,
                                Filters.controlledByOpponent().and(Filters.race(MonsterRace.INSECT))).build())));
        // 4-Starred Ladybug of Doom — FLIP: Destroy all Level 4 monsters your opponent controls. (face recto : le
        // Niveau d'un monstre face verso n'est pas connu)
        add(r, SimpleScript.of(83994646L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .filter(m -> m.isFaceUp() && levelOf(ctx, m) == 4).toList().forEach(ctx::destroy)).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));
        // Bite Shoes — FLIP: Change the battle position of 1 face-up monster on the field.
        add(r, SimpleScript.of(50122883L, EffectDefinition.builder("flip", EffectType.FLIP).target(Targeting.exactly(1, Filters.faceUpMonster())).resolve(ctx -> {
            CardInstance m = ctx.target(0);
            if (!ctx.isStillValidTarget(m) || !m.isFaceUp()) return;
            ctx.changePosition(m, m.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
        }).build()));
        // Backup Soldier — While there are 5 or more monsters in your Graveyard: Target up to 3 non-Effect Monsters with
        // 1500 or less ATK in your Graveyard; add them to your hand.
        add(r, SimpleScript.of(36280194L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()).count() >= 5)
                .target(Targeting.upTo(3, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> !ctx.isEffectMonster(c) && c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500)))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::returnToHand)).build()));
        // Limiter Removal — Double the ATK of all Machine monsters you currently control, until the end of this turn.
        // During the End Phase of this turn, destroy those monsters. (Magie Jeu-Rapide)
        add(r, SimpleScript.of(23171610L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> !myFaceUpMachines(ctx).isEmpty()).resolve(ctx -> {
            for (CardInstance m : myFaceUpMachines(ctx)) {
                ctx.modifyStatsUntil(m, ctx.effectiveAtk(m), 0, EffectContext.Until.END_OF_TURN);
                ctx.destroyAtEndPhaseOfTurn(m, ctx.state().turnNumber());
            }
        }).build()));
        // Bubonic Vermin — FLIP: You can Special Summon 1 "Bubonic Vermin" from your Deck in face-down Defense Position.
        // Then shuffle your Deck.
        add(r, SimpleScript.of(BUBONIC_VERMIN, EffectDefinition.builder("flip", EffectType.FLIP).specialSummons().optional()
                .resolve(ctx -> {
                    List<CardInstance> copies = ctx.state().player(ctx.controller()).deck().stream()
                            .filter(c -> c.data.id() == BUBONIC_VERMIN && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
                    if (!copies.isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummon(copies.getFirst(), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Insect Imitation — Tribute 1 monster. Special Summon 1 Insect-Type monster from your Deck whose Level is 1
        // higher than the Tributed monster's. (le Niveau du monstre sacrifié est retenu par le coût)
        add(r, SimpleScript.of(96965364L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", PsvScripts::imitationTributes, 1, (ctx, chosen) -> {
                    ctx.setCostValue(levelOf(ctx, chosen.getFirst()));
                    ctx.tribute(chosen.getFirst());
                }))
                .resolve(ctx -> {
                    List<CardInstance> insects = insectsOfLevel(ctx, ctx.costValue() + 1);
                    if (insects.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = ctx.select("ygocraft.select.special_summon", insects, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), ctx.choosePosition(chosen));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    static final long PARASITE_PARACIDE = 27911549L;

    /** Lot B : capacités de combat (perce-défense, seconde attaque) et cartes jouées pendant les attaques. */
    static void registerBatchB(CardScriptRegistry r) {
        // Mad Sword Beast — If this card attacks a Defense Position monster, inflict piercing battle damage.
        add(r, SimpleScript.of(79870141L, EffectDefinition.builder("piercing", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.PIERCING, Filters.self()).build()));
        // Fairy Meteor Crush — If the equipped monster attacks a Defense Position monster, inflict piercing battle damage
        // to your opponent. (Magie d'Équipement, sur n'importe quel monstre face recto)
        add(r, new SimpleScript(97687912L, List.of(equipActivation(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("piercing", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.PIERCING, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build())));
        // Hayabusa Knight — This card can make a second attack during each Battle Phase.
        add(r, SimpleScript.of(21015833L, EffectDefinition.builder("second_attack", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.SECOND_ATTACK, Filters.self()).build()));
        // Goblin Attack Force — If this card attacks, it is changed to Defense Position at the end of the Battle Phase,
        // and its battle position cannot be changed until the End Phase of your next turn.
        add(r, SimpleScript.of(78658564L, restAfterAttacking()));
        // Enchanted Javelin — Select 1 attacking monster. Gain Life Points equal to its ATK. (pendant une attaque adverse)
        add(r, spell(96355986L, ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent(),
                Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()), ctx -> {
            CardInstance a = ctx.target(0);
            if (ctx.isStillValidTarget(a)) ctx.gainLifePoints(ctx.controller(), ctx.effectiveAtk(a));
        }).recoversLp("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));
        // Drill Bug — When this card inflicts Battle Damage to your opponent's Life Points, you can select 1 "Parasite
        // Paracide" card from your Deck, shuffle the Deck, and place "Parasite Paracide" on top of the Deck.
        add(r, SimpleScript.of(88733579L, EffectDefinition.builder("paracide", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof com.ygocraft.engine.event.DuelEvent.BattleDamage d
                        && d.sourceUid() == ctx.source().uid && d.player() == ctx.opponent())
                .condition(ctx -> !paracidesInDeck(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = paracidesInDeck(ctx);
                    if (found.isEmpty()) return;
                    CardInstance chosen = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    ctx.shuffleDeck(ctx.controller());
                    ctx.sendToDeckTop(chosen);
                }).build()));
    }

    static final long NUMINOUS_HEALER = 2130625L, ATTACK_AND_RECEIVE = 63689843L;

    /** Lot C : dommages et LP (nouvel événement EffectDamage), Pièges « Quand… », retournement sans effet FLIP. */
    static void registerBatchC(CardScriptRegistry r) {
        // Numinous Healer — You can only activate this card when you take damage to your Life Points. Increase your Life
        // Points by 1000 points. Also, increase your Life Points by 500 points for each "Numinous Healer" card in your
        // Graveyard.
        add(r, spell(NUMINOUS_HEALER, PsvScripts::justTookDamage, Targeting.NONE, ctx ->
                ctx.gainLifePoints(ctx.controller(), 1000 + 500 * copiesInGraveyard(ctx, NUMINOUS_HEALER))).recoversLp("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));
        // Attack and Receive — You can only activate this card when you take damage to your Life Points. Inflict 700 points
        // of damage to your opponent's Life Points. Also, inflict 300 points of damage to your opponent's Life Points for
        // each "Attack and Receive" card in your Graveyard.
        add(r, spell(ATTACK_AND_RECEIVE, PsvScripts::justTookDamage, Targeting.NONE, ctx ->
                ctx.inflictDamage(ctx.opponent(), 700 + 300 * copiesInGraveyard(ctx, ATTACK_AND_RECEIVE))).inflictsDamage("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Minor Goblin Official — You can only activate this card when your opponent's Life Points are 3000 or less.
        // Inflict 500 points of damage to your opponent's Life Points during each of his/her Standby Phases.
        add(r, new SimpleScript(1918087L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().player(ctx.opponent()).lifePoints() <= 3000).build(),
                EffectDefinition.builder("standby", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build())));
        // Burning Land — When this card is activated: If there are any Field Spell Cards on the field, destroy them.
        // During each player's Standby Phase: The turn player takes 500 damage.
        add(r, new SimpleScript(24294108L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).destroysSpellTraps(ctx -> {
                    for (int p = 0; p < 2; p++) {
                        CardInstance field = ctx.state().player(p).fieldZone();
                        if (field != null && field.isFaceUp()) return true;
                    }
                    return false;
                }).resolve(ctx -> {
                    for (int p = 0; p < 2; p++) {
                        CardInstance field = ctx.state().player(p).fieldZone();
                        if (field != null && field.isFaceUp()) ctx.destroy(field);
                    }
                }).build(),
                EffectDefinition.builder("standby", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.state().turnPlayer()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.state().turnPlayer(), 500)).build())));
        // Solemn Wishes — Increase your Life Points by 500 points each time you draw a card (or cards).
        // (une seule fois par pioche, même de plusieurs cartes : les événements simultanés déclenchent une fois)
        add(r, new SimpleScript(35346968L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("draw", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof com.ygocraft.engine.event.DuelEvent.CardDrawn d
                                && d.player() == ctx.controller())
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 500)).build())));
        // Skull Invitation — Each time a card(s) is sent to the Graveyard, inflict 300 damage to its owner for each card sent.
        add(r, new SimpleScript(98139712L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("invitation", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && sentToGraveyard(ctx, e) != null)
                        .resolve(ctx -> {
                            int[] perOwner = new int[2];
                            for (var e : ctx.recentEvents()) {
                                CardInstance c = sentToGraveyard(ctx, e);
                                if (c != null) perOwner[c.owner]++;
                            }
                            for (int p = 0; p < 2; p++) if (perOwner[p] > 0) ctx.inflictDamage(p, 300 * perOwner[p]);
                        }).build())));
        // Chain Destruction — When a monster(s) with 2000 or less ATK is Summoned: Target 1 of them; destroy all cards with
        // that name in its controller's hand and Main Deck. (cartes de la main / du Deck envoyées au Cimetière)
        add(r, SimpleScript.of(1248895L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !justSummonedWeak(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> justSummonedWeak(ctx).contains(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    var owner = ctx.state().player(t.controller());
                    List<CardInstance> victims = new ArrayList<>();
                    for (CardInstance c : owner.hand()) if (c.data.name().equals(t.data.name())) victims.add(c);
                    for (CardInstance c : owner.deck()) if (c.data.name().equals(t.data.name())) victims.add(c);
                    victims.forEach(ctx::destroyAnywhere);
                    ctx.shuffleDeck(t.controller());
                }).build()));
        // Michizure — When a monster is sent from the field to your GY, even during the Damage Step: Target 1 monster on
        // the field; destroy it.
        add(r, SimpleScript.of(37580756L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof com.ygocraft.engine.event.DuelEvent.CardMoved m
                        && m.from() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && m.to() == com.ygocraft.engine.state.ZoneType.GRAVEYARD
                        && ctx.state().card(m.uid()) != null && ctx.state().card(m.uid()).owner == ctx.controller()))
                .target(Targeting.exactly(1, Filters.monsterOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).threatensMonsters(MonsterThreat.TARGETED_MONSTER).build()));
        // Shadow of Eyes — When a monster(s) is Set on your opponent's field: Target 1 of those Set monsters; change that
        // Set monster to face-up Attack Position. (Flip Effects are not activated.)
        add(r, SimpleScript.of(58621589L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !justSetByOpponent(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> justSetByOpponent(ctx).contains(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.flipWithoutEffect(t, BattlePosition.FACE_UP_ATTACK);
                }).build()));
        // Ceasefire — If a face-down Defense Position monster or an Effect Monster is on the field: Change all face-down
        // Defense Position monsters on the field to face-up Defense Position (Flip monsters' effects are not activated at
        // this time), also inflict 500 damage to your opponent for each Effect Monster on the field.
        add(r, spell(36468556L, ctx -> ctx.state().monstersOnField().stream()
                .anyMatch(m -> m.position() == BattlePosition.FACE_DOWN_DEFENSE || (m.isFaceUp() && ctx.isEffectMonster(m))), Targeting.NONE, ctx -> {
            for (CardInstance m : ctx.state().monstersOnField())
                if (m.position() == BattlePosition.FACE_DOWN_DEFENSE) ctx.flipWithoutEffect(m, BattlePosition.FACE_UP_DEFENSE);
            long effects = ctx.state().monstersOnField().stream().filter(ctx::isEffectMonster).count();
            if (effects > 0) ctx.inflictDamage(ctx.opponent(), (int) (500 * effects));
        }).inflictsDamage("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
    }

    /** Lot D : phases / tours sautés, Équipements particuliers, résurrections liées à une carte. */
    static void registerBatchD(CardScriptRegistry r) {
        // Time Seal — Skip the Draw Phase of your opponent's next turn.
        add(r, spell(35316708L, Condition.ALWAYS, Targeting.NONE,
                ctx -> ctx.skipNextPhase(ctx.opponent(), com.ygocraft.engine.phase.Phase.DRAW)));
        // Solomon's Lawbook — Skip your next Standby Phase.
        add(r, spell(23471572L, Condition.ALWAYS, Targeting.NONE,
                ctx -> ctx.skipNextPhase(ctx.controller(), com.ygocraft.engine.phase.Phase.STANDBY)));
        // Gamble — You can only activate this card when your opponent's hand is 6 or more cards and your hand is 2 or less.
        // Toss a coin and call heads or tails. If you call it right, draw until your hand has 5 cards. If you call it wrong,
        // skip your next turn.
        add(r, spell(37313786L, ctx -> ctx.state().player(ctx.opponent()).hand().size() >= 6
                && ctx.state().player(ctx.controller()).hand().size() <= 2, Targeting.NONE, ctx -> {
            if (ctx.callCoin()) {
                int missing = 5 - ctx.state().player(ctx.controller()).hand().size();
                if (missing > 0) ctx.draw(ctx.controller(), missing);
            } else {
                ctx.skipNextTurn(ctx.controller());
            }
        }).drawsCards("activate"));
        // 7 Completed — Activate this card by choosing ATK or DEF; equip only to a Machine monster. It gains 700 ATK or
        // DEF, depending on the choice.
        add(r, new SimpleScript(86198326L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(declare("ygocraft.select.seven_completed", ctx -> List.of("ygocraft.option.atk", "ygocraft.option.def")))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.race(MonsterRace.MACHINE))))
                .resolve(ctx -> {
                    int choice = ctx.costValue();                  // choisi à l'activation
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.equip(ctx.source(), t, choice == 0 ? 700 : 0, choice == 0 ? 0 : 700);
                }).build(), com.ygocraft.cards.lob.LobScripts.equipOnlyTo(Filters.race(MonsterRace.MACHINE)))));
        // Invitation to a Dark Sleep — When this monster is summoned (excluding Special Summon), select 1 of your
        // opponent's monsters. As long as this card remains face-up on the field, the selected monster cannot attack.
        add(r, new SimpleScript(52675689L, List.of(
                EffectDefinition.builder("sleep", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof com.ygocraft.engine.event.DuelEvent.Summoned sm && sm.uid() == ctx.source().uid
                                && sm.type() != com.ygocraft.engine.summon.SummonType.SPECIAL)
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && faceUpOnField(ctx.source())) ctx.setCardCounter(ctx.source(), "sleep", t.uid + 1);
                        }).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK,
                                (ctx, c) -> ctx.cardCounter(ctx.source(), "sleep") == c.uid + 1).build())));
        // Gearfried the Iron Knight — If either player equips an Equip Card(s) to this card: Destroy that Equip Card(s).
        add(r, SimpleScript.of(423705L, EffectDefinition.builder("unequip", EffectType.TRIGGER)
                // un Équipement arrive à la résolution d'un maillon (Magie d'Équipement), par un déplacement de carte
                // (monstre devenu Équipement) ou un transfert d'Équipement — pas à chaque événement (sinon boucle)
                .when((ctx, e) -> faceUpOnField(ctx.source()) && (e instanceof com.ygocraft.engine.event.DuelEvent.ChainLinkResolved
                        || e instanceof com.ygocraft.engine.event.DuelEvent.CardMoved || e instanceof com.ygocraft.engine.event.DuelEvent.EquipMoved)
                        && !equipsOn(ctx, ctx.source()).isEmpty())
                .resolve(ctx -> equipsOn(ctx, ctx.source()).forEach(ctx::destroy)).build()));
        // Type Zero Magic Crusher — Discard 1 Spell Card from your hand to inflict 500 points of damage to your opponent's
        // Life Points. (Piège Continu : effet activable tant qu'il est face recto)
        add(r, new SimpleScript(21237481L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("crush", EffectType.QUICK)
                        .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost",
                                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isSpell()).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build())));
        // Dust Tornado — Target 1 Spell/Trap your opponent controls; destroy that target, then you can Set 1 Spell/Trap
        // from your hand.
        add(r, SimpleScript.of(60082869L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> {
                    List<CardInstance> settable = ctx.state().player(ctx.controller()).hand().stream()
                            .filter(c -> !c.data.isMonster()).toList();
                    List<CardInstance> toSet = settable.isEmpty() ? List.of()
                            : ctx.select("ygocraft.select.set_from_hand", settable, 0, 1);   // « you can » : 0 ou 1
                    if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                    ctx.then();
                    toSet.forEach(ctx::setFromHand);
                }).build()).destroysTargets("activate"));
        // Premature Burial — Activate this card by paying 800 LP, then target 1 monster in your Graveyard; Special Summon
        // that target in Attack Position and equip it with this card. When this card is destroyed, destroy the equipped
        // monster.
        add(r, new SimpleScript(70828912L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons().cost(payLp(800))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> ctx.canBeSpecialSummoned(c))))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }).build(),
                EffectDefinition.builder("destroyed", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof com.ygocraft.engine.event.DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .resolve(ctx -> destroyLinked(ctx, ctx.previousCardCounter(ctx.source(), "linked"))).threatensMonsters(MonsterThreat.ANY_MONSTER).build())));
        // Call of the Haunted — Activate this card by targeting 1 monster in your GY; Special Summon that target in Attack
        // Position. When this card leaves the field, destroy that monster. When that monster is destroyed, destroy this card.
        add(r, new SimpleScript(97077563L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> ctx.canBeSpecialSummoned(c))))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && faceUpOnField(ctx.source())
                                    && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK))
                                ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }).build(),
                EffectDefinition.builder("left", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof com.ygocraft.engine.event.DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from().isOnField() && !m.to().isOnField())
                        .resolve(ctx -> destroyLinked(ctx, ctx.previousCardCounter(ctx.source(), "linked"))).threatensMonsters(MonsterThreat.ANY_MONSTER).build(),
                EffectDefinition.builder("monster_destroyed", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof com.ygocraft.engine.event.DuelEvent.CardDestroyed d
                                && ctx.cardCounter(ctx.source(), "linked") == d.uid() + 1)
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.destroy(ctx.source()); }).build())));
        // Monster Recovery — Target 1 monster you control that is owned by you; if that monster is still on the field,
        // shuffle it and your entire hand into the Deck, also, after that, draw cards equal to the number of cards you
        // shuffled from your hand into the Deck by this effect. (You cannot activate this card if you have a card in your
        // hand that is owned by your opponent.)
        add(r, SimpleScript.of(93108433L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.state().player(ctx.controller()).hand().stream().allMatch(c -> c.owner == ctx.controller()))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByYou()).and(Filters.ownedByYou())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    List<CardInstance> hand = ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList();
                    ctx.sendToDeckTop(t);
                    hand.forEach(ctx::sendToDeckTop);
                    ctx.shuffleDeck(ctx.controller());
                    if (!hand.isEmpty()) ctx.draw(ctx.controller(), hand.size());
                }).build()));
    }

    static final long UMI = 22702055L;

    /** Lot E : Invocation Spéciale intrinsèque, immunités liées à Umi, monstres détruits au combat, excavation. */
    static void registerBatchE(CardScriptRegistry r) {
        // The Fiend Megacyber — If your opponent controls at least 2 more monsters than you do, you can Special Summon this
        // card (from your hand). (Invocation Spéciale intrinsèque : sans chaîne)
        add(r, SimpleScript.of(66362965L, EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                .handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && ctx.state().player(1 - ctx.controller()).monsters().size() >= ctx.state().player(ctx.controller()).monsters().size() + 2)
                .build()));
        // Deepsea Warrior — As long as "Umi" is face-up on the field, this card is unaffected by any Spell Cards.
        add(r, SimpleScript.of(24128274L, EffectDefinition.builder("umi", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.UNAFFECTED_BY_SPELLS, (ctx, c) -> c == ctx.source() && umiOnField(ctx)).build()));
        // The Legendary Fisherman — While "Umi" is on the field, this card is unaffected by Spell effects and cannot be
        // targeted for attacks, but does not prevent your opponent from attacking you directly.
        add(r, new SimpleScript(3643300L, List.of(
                EffectDefinition.builder("umi", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.UNAFFECTED_BY_SPELLS, (ctx, c) -> c == ctx.source() && umiOnField(ctx)).build(),
                EffectDefinition.builder("hidden", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c == ctx.source() && umiOnField(ctx)).build())));
        // Bombardment Beetle — FLIP: Pick up and see 1 face-down Defense Position Monster Card on your opponent's side of
        // the field. If it is an Effect Monster, destroy it (its Flip Effect is not activated), and if the card is not,
        // return it to its original position. (la carte est montrée ; son propriétaire la connaît déjà)
        add(r, SimpleScript.of(57409948L, EffectDefinition.builder("flip", EffectType.FLIP).target(Targeting.exactly(1, Filters.controlledByOpponent().and((ctx, m) -> m.position() == BattlePosition.FACE_DOWN_DEFENSE)))
                .resolve(ctx -> {
            CardInstance seen = ctx.target(0);
            if (!ctx.isStillValidTarget(seen) || seen.isFaceUp()) return;
            ctx.reveal(seen);
            if (ctx.isEffectMonster(seen)) ctx.destroy(seen);
        }).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));
        // Vampire Baby — At the end of the Battle Phase, if this card destroyed a monster by battle and sent it to the
        // Graveyard this turn: You can Special Summon that monster to your side of the field.
        add(r, SimpleScript.of(56387350L, EffectDefinition.builder("revive", EffectType.TRIGGER).specialSummons().optional()
                .when((ctx, e) -> endOfBattlePhase(e) && faceUpOnField(ctx.source()))
                .condition(ctx -> !vampireVictims(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> victims = vampireVictims(ctx);
                    if (victims.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance v = victims.size() == 1 ? victims.getFirst()
                            : ctx.select("ygocraft.select.special_summon", victims, 1, 1).getFirst();
                    ctx.specialSummon(v, ctx.controller(), ctx.choosePosition(v));
                }).build()));
        // Sword Hunter — At the end of the Battle Phase, if this card destroyed a monster(s) by battle and sent it to the
        // Graveyard this Battle Phase: Equip all those monsters from the Graveyard to this card as an Equip Spell Card(s)
        // with this effect. ● The equipped monster gains 200 ATK.
        add(r, SimpleScript.of(51345461L, EffectDefinition.builder("trophies", EffectType.TRIGGER)
                .when((ctx, e) -> endOfBattlePhase(e) && faceUpOnField(ctx.source()) && !ctx.destroyedByBattleThisTurn(ctx.source()).isEmpty())
                .resolve(ctx -> {
                    for (CardInstance v : ctx.destroyedByBattleThisTurn(ctx.source())) {
                        if (!faceUpOnField(ctx.source()) || ctx.state().player(ctx.controller()).freeSpellTrapZone() < 0) break;
                        if (ctx.equipMonster(v, ctx.source())) ctx.adjustEquipBonus(v, 200, 0);
                    }
                }).build()));
        // Morphing Jar #2 — FLIP: Shuffle all monsters on the field into the Deck. Then, each player excavates cards from
        // the top of their Deck, until they excavate the same number of monsters they shuffled into their Main Deck. Special
        // Summon all excavated Level 4 or lower monsters in face-down Defense Position, also send the remaining cards to the
        // Graveyard.
        add(r, SimpleScript.of(79106360L, EffectDefinition.builder("flip", EffectType.FLIP).specialSummons().resolve(ctx -> {
            int[] shuffled = new int[2];
            for (CardInstance m : ctx.state().monstersOnField()) {
                if (!m.data.isExtraDeck()) shuffled[m.owner]++;              // Fusions : Extra Deck, pas le Main Deck
                ctx.sendToDeckTop(m);
            }
            for (int p = 0; p < 2; p++) ctx.shuffleDeck(p);
            ctx.then();
            for (int p = 0; p < 2; p++) {
                List<CardInstance> deck = ctx.state().player(p).deck();
                List<CardInstance> excavated = new ArrayList<>();
                int monsters = 0;
                for (CardInstance c : deck) {
                    if (monsters >= shuffled[p]) break;
                    excavated.add(c);
                    if (c.data.isMonster()) monsters++;
                }
                for (CardInstance c : excavated) ctx.reveal(c);
                for (CardInstance c : excavated) {
                    boolean summon = c.data.isMonster() && c.data.monster().level() <= 4 && !c.data.isExtraDeck()
                            && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE) && ctx.state().player(p).freeMonsterZone() >= 0;
                    if (!summon || !ctx.specialSummon(c, p, BattlePosition.FACE_DOWN_DEFENSE)) ctx.sendToGraveyard(c);
                }
            }
        }).build()));
    }

    /** Lot F : annulations (Jinzo, Imperial Order) et annulations « pendant ce tour » par catégorie. */
    static void registerBatchF(CardScriptRegistry r) {
        // Jinzo — Trap Cards, and their effects on the field, cannot be activated. Negate all Trap effects on the field.
        add(r, SimpleScript.of(77585513L, EffectDefinition.builder("jammer", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.NEGATE_TRAPS, (ctx, c) -> false).build()));
        // Imperial Order — Negate all Spell effects on the field. Once per turn, during the Standby Phase, you must pay
        // 700 LP (this is not optional), or this card is destroyed.
        add(r, new SimpleScript(61740673L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("order", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.NEGATE_SPELLS, (ctx, c) -> false).build(),
                EffectDefinition.builder("upkeep", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.state().turnPlayer()))
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            if (ctx.state().player(ctx.controller()).lifePoints() >= 700) ctx.payLifePoints(700);
                            else ctx.destroy(ctx.source());
                        }).build())));
        // Mystic Probe — You can only activate this card when a Continuous Spell Card is activated. Negate all Continuous
        // Spell Cards during the turn this card is activated.
        add(r, categoryNegation(49251811L, c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.CONTINUOUS,
                EffectContext.NegatedCategory.CONTINUOUS_SPELLS));
        // Metal Detector — You can only activate this card when a Continuous Trap Card is activated. Negate all Continuous
        // Trap Cards during the turn this card is activated.
        add(r, categoryNegation(75646520L, c -> c.data.isTrap() && c.data.trapType() == com.ygocraft.engine.card.TrapType.CONTINUOUS,
                EffectContext.NegatedCategory.CONTINUOUS_TRAPS));
        // World Suppression — You can only activate this card when a Field Spell Card is activated. Negate the Field Spell
        // Card during the turn this card is activated.
        add(r, categoryNegation(12253117L, c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD,
                EffectContext.NegatedCategory.FIELD_SPELLS));
        // Armored Glass — You can only activate this card when a monster is equipped with an Equip Card. Negate the effects
        // of all Equip Cards on the field during the turn this card is activated.
        add(r, spell(36868108L, ctx -> ctx.state().monstersOnField().stream().anyMatch(m -> !equipsOn(ctx, m).isEmpty()),
                Targeting.NONE, ctx -> ctx.negateThisTurn(EffectContext.NegatedCategory.EQUIP_CARDS)));
        // Magic Drain — When your opponent activates a Spell Card: They can discard 1 Spell Card to negate this card's
        // effect, otherwise negate the activation of their Spell Card, and if you do, destroy it. (Contre-Piège)
        add(r, SimpleScript.of(59344077L, EffectDefinition.builder("activate", CARD_ACTIVATION).makesDiscard()
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() == ctx.opponent() && link.source().data.isSpell()
                            && link.effect().type() == CARD_ACTIVATION;
                })
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) return;
                    List<CardInstance> spells = ctx.state().player(ctx.opponent()).hand().stream().filter(c -> c.data.isSpell()).toList();
                    List<CardInstance> paid = spells.isEmpty() ? List.of()
                            : ctx.select(ctx.opponent(), "ygocraft.select.magic_drain", spells, 0, 1);
                    if (!paid.isEmpty()) { ctx.discard(paid.getFirst()); return; }   // Magic Drain est annulé
                    ctx.negateActivation(link);
                }).build()));
    }

    /** Lot G : bannissements de toutes les copies, mains révélées, Pièges qui répondent à une destruction par l'adversaire. */
    static void registerBatchG(CardScriptRegistry r) {
        // Nobleman of Crossout — Target 1 face-down monster on the field; destroy that target, and if you do, banish it,
        // then, if it was a Flip monster, each player reveals their Main Deck, then banishes all cards from it with that
        // monster's name. (le filtre de cible ne regarde pas l'identité de la carte face verso)
        add(r, spell(71044499L, Condition.ALWAYS, Targeting.exactly(1, Filters.monsterOnField().and((ctx, c) -> !c.isFaceUp())), ctx -> {
            CardInstance t = ctx.target(0);
            // détruite ET bannie directement : jamais au Cimetière (Sangan, Witch of the Black Forest ne se déclenchent pas)
            if (!ctx.isStillValidTarget(t) || t.isFaceUp() || !ctx.destroyAndBanish(t)) return;
            ctx.then();
            if (t.data.isMonster() && t.data.monster().has(com.ygocraft.engine.card.MonsterAbility.FLIP)) banishFromDecks(ctx, t.data.name());
        }).threatensMonsters("activate", MonsterThreat.TARGETED_MONSTER));
        // Nobleman of Extermination — Target 1 Set Spell/Trap on the field; destroy that target, and if you do, banish it,
        // then, if it was a Trap, each player reveals their Main Deck, then banishes all cards from it with that name.
        add(r, SimpleScript.of(17449108L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and((ctx, c) -> !c.isFaceUp())))
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .destroysSpellTraps(ctx -> !ctx.targets().isEmpty())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    // détruite ET bannie directement : jamais au Cimetière (Sangan, Witch of the Black Forest ne se déclenchent pas)
                    if (!ctx.isStillValidTarget(t) || t.isFaceUp() || !ctx.destroyAndBanish(t)) return;
                    ctx.then();
                    if (t.data.isTrap()) banishFromDecks(ctx, t.data.name());
                }).build()).destroysTargets("activate"));
        // The Shallow Grave — Each player targets 1 monster in their own GY; each player Special Summons the target from
        // their GY in face-down Defense Position. (choix faits à la résolution, d'abord vous puis l'adversaire)
        add(r, summoningSpell(43434803L, ctx -> !shallowGraveChoices(ctx, ctx.controller()).isEmpty()
                || !shallowGraveChoices(ctx, ctx.opponent()).isEmpty(), Targeting.NONE, ctx -> {
            CardInstance[] chosen = new CardInstance[2];
            for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                List<CardInstance> choices = shallowGraveChoices(ctx, p);
                if (!choices.isEmpty()) chosen[p] = ctx.select(p, "ygocraft.select.shallow_grave", choices, 1, 1).getFirst();
            }
            for (int p : new int[]{ctx.controller(), ctx.opponent()})
                if (chosen[p] != null && ctx.state().player(p).freeMonsterZone() >= 0)
                    ctx.specialSummon(chosen[p], p, BattlePosition.FACE_DOWN_DEFENSE);
        }));
        // Earthshaker — Select 2 Monster Card Attributes. Your opponent then selects 1 of the 2 Attributes and destroys all
        // face-up monsters with that Attribute on the field.
        add(r, spell(60866277L, Condition.ALWAYS, Targeting.NONE, ctx -> {
            List<com.ygocraft.engine.card.Attribute> all = List.of(com.ygocraft.engine.card.Attribute.values());
            var first = all.get(ctx.chooseOption(ctx.controller(), "ygocraft.select.earthshaker", attributeKeys(all)));
            List<com.ygocraft.engine.card.Attribute> rest = all.stream().filter(a -> a != first).toList();
            var second = rest.get(ctx.chooseOption(ctx.controller(), "ygocraft.select.earthshaker", attributeKeys(rest)));
            List<com.ygocraft.engine.card.Attribute> pair = List.of(first, second);
            var doomed = pair.get(ctx.chooseOption(ctx.opponent(), "ygocraft.select.earthshaker_opponent", attributeKeys(pair)));
            ctx.state().monstersOnField().stream()
                    .filter(m -> m.isFaceUp() && ctx.hasAttribute(m, doomed)).toList().forEach(ctx::destroy);
        }).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));
        // Respect Play — During their respective turns, each player must show their opponent their hand. (Piège Continu)
        add(r, new SimpleScript(8951260L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("respect", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.HANDS_REVEALED, (ctx, c) -> c.controller() == ctx.state().turnPlayer()).build())));
        // The Eye of Truth — Your opponent must keep their hand revealed. Once per turn, during your opponent's Standby
        // Phase, if they have a Spell(s) in their hand: They gain 1000 LP if they have a Spell(s) in their hand at
        // resolution. (Piège Continu)
        add(r, new SimpleScript(34694160L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("eye", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.HANDS_REVEALED, (ctx, c) -> c.controller() == ctx.opponent()).build(),
                EffectDefinition.builder("standby", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()) && opponentHoldsSpell(ctx))
                        .resolve(ctx -> { if (opponentHoldsSpell(ctx)) ctx.gainLifePoints(ctx.opponent(), 1000); }).build())));
        // Inspection — During your opponent's Standby Phase, you can pay 500 Life Points to randomly select 1 card in your
        // opponent's hand and look at it. (Magie Continue ; la carte n'est montrée qu'à vous)
        add(r, new SimpleScript(16227556L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("inspect", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()))
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .cost(payLp(500))
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (hand.isEmpty()) return;
                            CardInstance seen = hand.get(ctx.randomIndex(hand.size()));
                            ctx.selectRevealed("ygocraft.select.inspection", List.of(seen), 1, 1);
                        }).build())));
        // Gust — You can activate this card when 1 or more of your Spell Cards are destroyed and sent from the field to the
        // Graveyard by a card effect your opponent controls. Destroy 1 Spell or Trap Card on the field.
        add(r, destroyedByOpponentAnswer(73079365L, c -> c.data.isSpell()).destroysTargets("activate"));
        // Driving Snow — You can only activate this card when 1 or more of your Trap Cards are destroyed and sent from the
        // field to the Graveyard by a card effect your opponent controls. Destroy 1 Spell or Trap Card on the field.
        add(r, destroyedByOpponentAnswer(473469L, c -> c.data.isTrap()).destroysTargets("activate"));
    }

    /** Lot H : pioches et défausses suivies, verrous, attaques / cibles détournées. */
    static void registerBatchH(CardScriptRegistry r) {
        // Lightforce Sword — Banish 1 random card from your opponent's hand, face-down. During your opponent's 4th Standby
        // Phase after this card's activation, return that card to their hand.
        add(r, spell(49587034L, ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
            if (hand.isEmpty()) return;
            CardInstance c = hand.get(ctx.randomIndex(hand.size()));
            ctx.banishFaceDown(c);
            ctx.returnToHandAtStandby(c, ctx.opponent(), 4);
        }));
        // Appropriate — Activate only when your opponent draws a card(s) outside of either Draw Phase. After that, each
        // time your opponent draws a card(s) outside of either Draw Phase, immediately draw 2 cards. (Piège Continu)
        add(r, new SimpleScript(48539234L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> opponentEffectDraw(ctx, e))).build(),
                EffectDefinition.builder("draw", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && opponentEffectDraw(ctx, e))
                        .drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), 2)).build())));
        // Forced Requisition — You can activate this card when you discard from your hand. After that, each time you
        // discard from your hand, your opponent must also discard the same number of cards. (Piège Continu)
        add(r, new SimpleScript(74923978L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).condition(ctx -> myDiscards(ctx) > 0).build(),
                EffectDefinition.builder("requisition", EffectType.TRIGGER).makesDiscard()
                        .when((ctx, e) -> faceUpOnField(ctx.source())
                                && e instanceof com.ygocraft.engine.event.DuelEvent.CardDiscarded d && d.player() == ctx.controller())
                        .cost(EffectParts.Cost.of(Condition.ALWAYS, ctx -> ctx.setCostValue(myDiscards(ctx))))
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            int n = Math.min(ctx.costValue(), hand.size());
                            if (n > 0) ctx.select(ctx.opponent(), "ygocraft.select.discard", hand, n, n).forEach(ctx::discard);
                        }).build())));
        // The Regulation of Tribe — Declare 1 Type of monster. Monsters of the declared Type cannot attack. Tribute 1
        // monster from your side of the field during each of your Standby Phases. If you do not, this card is destroyed.
        add(r, new SimpleScript(296499L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .cost(declare("ygocraft.select.declare_type", ctx -> raceKeys()))        // déclaré à l'activation
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.declareType(MonsterRace.values()[ctx.costValue()]); }).build(),
                EffectDefinition.builder("regulation", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE
                                && c.isFaceUp() && ctx.race(c) == ctx.declaredType(ctx.source())).build(),
                EffectDefinition.builder("upkeep", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters().stream().filter(ctx::canBeTributed).toList();
                            List<CardInstance> tribute = mine.isEmpty() ? List.of() : ctx.select("ygocraft.select.upkeep_tribute", mine, 0, 1);
                            if (tribute.isEmpty()) ctx.destroy(ctx.source()); else ctx.tribute(tribute.getFirst());
                        }).build())));
        // Cold Wave — This card can only be activated at the start of Main Phase 1. Until your next turn, you and your
        // opponent cannot play or Set any Spell or Trap Cards.
        add(r, spell(60682203L, EffectContext::atStartOfMainPhase1, Targeting.NONE, ctx -> ctx.lockSpellTrapsUntilNextTurnOf(ctx.controller())));
        // Shift — When your opponent targets exactly 1 monster you control (and no other cards) for an attack, or with a
        // Spell/Trap effect: Target another monster you control that would be an appropriate target; that
        // attack/Spell/Trap now targets the new target.
        add(r, SimpleScript.of(59560625L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, PsvScripts::canShiftTo))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    if (ctx.respondingTo() != null) ctx.retarget(ctx.respondingTo(), t);
                    else ctx.retargetAttack(t);
                }).build()));
        // Infinite Dismissal — Level 3 or lower monsters are destroyed during the End Phase of the turn that they are
        // Normal Summoned or Flip Summoned. (Piège Continu)
        add(r, new SimpleScript(54109233L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("dismiss", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof com.ygocraft.engine.event.DuelEvent.PhaseChanged p
                                && p.phase() == com.ygocraft.engine.phase.Phase.END && !dismissed(ctx).isEmpty())
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) dismissed(ctx).forEach(ctx::destroy); }).threatensMonsters(MonsterThreat.ANY_MONSTER).build())));
    }

    /** Lot I : Types modifiés, zones bloquées, monstres face verso interdits, nom de carte déclaré. */
    static void registerBatchI(CardScriptRegistry r) {
        // Mirror Wall — Each of your opponent's monsters that conducted an attack while this card was face-up on the field
        // has its ATK halved as long as this card remains on the field. During each of your Standby Phases, pay 2000 LP or
        // destroy this card. (Piège Continu ; activable pendant une attaque : l'attaquant est concerné)
        add(r, new SimpleScript(22359980L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep().build(),
                EffectDefinition.builder("wall", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.HALVE_ATK, (ctx, c) -> c.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE
                                && c.controller() == ctx.opponent() && ctx.attackedWhileFaceUp(c, ctx.source())).build(),
                EffectDefinition.builder("upkeep", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            boolean canPay = ctx.state().player(ctx.controller()).lifePoints() > 2000;
                            int choice = canPay ? ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                                    List.of("ygocraft.option.pay_2000", "ygocraft.option.destroy_card")) : 1;
                            if (choice == 0) ctx.payLifePoints(2000); else ctx.destroy(ctx.source());
                        }).build())));
        // DNA Surgery — Activate this card by declaring 1 Monster Type. All face-up monsters on the field become that Type.
        add(r, new SimpleScript(74701381L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .cost(declare("ygocraft.select.declare_type", ctx -> raceKeys()))        // déclaré à l'activation
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.declareType(MonsterRace.values()[ctx.costValue()]); }).build(),
                EffectDefinition.builder("surgery", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.BECOMES_DECLARED_TYPE, (ctx, c) -> true).build())));
        // Light of Intervention — While this card is on the field, Monster Cards cannot be Set or flipped face-down. If a
        // Monster Card would be Set, it must be Normal Summoned in face-up Defense Position.
        add(r, new SimpleScript(62867251L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("light", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.NO_FACE_DOWN_MONSTERS, (ctx, c) -> false).build())));
        // Prohibition — Activate by declaring 1 card name. Cards with that name, and their effects, cannot be used. Cards
        // already on the field are not affected (including face-down cards).
        add(r, new SimpleScript(43711255L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).condition(ctx -> !ctx.allCardNames().isEmpty())
                        .cost(declare("ygocraft.select.declare_name",
                                ctx -> ctx.allCardNames().stream().map(c -> "card:" + c.id()).toList()))
                        .resolve(ctx -> {
                            List<com.ygocraft.engine.card.CardData> all = ctx.allCardNames();
                            if (faceUpOnField(ctx.source())) ctx.setCardCounter(ctx.source(), "shown_name", (int) all.get(ctx.costValue()).id());
                        }).build(),
                EffectDefinition.builder("prohibition", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.PROHIBITED,
                                (ctx, c) -> c.data.id() == ctx.cardCounter(ctx.source(), "shown_name")).build())));
        // Dimensionhole — Select 1 monster on your side of the field and remove it from play until your next Standby
        // Phase. While the monster is removed from play, its Monster Card Zone cannot be used.
        add(r, SimpleScript.of(22959079L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE
                        && c.controller() == ctx.controller()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banishUntilNextStandby(ctx.target(0), ctx.controller()); })
                .build()));
        // Ground Collapse — Select 2 Main Monster Zones on the field. Neither player can use the selected zones. You
        // cannot select a zone that is occupied by a Monster Card.
        add(r, SimpleScript.of(90502999L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.freeMonsterZoneCodes().size() >= 2)
                .resolve(ctx -> {
                    List<Integer> free = new java.util.ArrayList<>(ctx.freeMonsterZoneCodes());
                    if (free.size() < 2) return;
                    List<Integer> chosen = new java.util.ArrayList<>();
                    for (int n = 0; n < 2; n++)
                        chosen.add(free.remove(ctx.chooseOption(ctx.controller(), "ygocraft.select.block_zone",
                                free.stream().map(z -> "ygocraft.option.zone." + (z / 5 == ctx.controller() ? "mine" : "theirs") + "." + (z % 5 + 1)).toList())));
                    if (faceUpOnField(ctx.source())) ctx.blockMonsterZones(ctx.source(), chosen);
                }).build()));
    }

    /** Lot J : cartes prêtées, monstre devenu Équipement, monstres renvoyés puis Invoqués, cartes déguisées. */
    static void registerBatchJ(CardScriptRegistry r) {
        // Graverobber — Select 1 Spell Card from your opponent's Graveyard. You can use it as your hand until the end of
        // the turn. If you use it, you take 2000 points of damage.
        add(r, SimpleScript.of(61705417L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == com.ygocraft.engine.state.ZoneType.GRAVEYARD
                        && c.owner == ctx.opponent() && c.data.isSpell()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.borrowToHand(ctx.target(0), 2000); }).build()));
        // Kiseitai — When your opponent's monster attacks this card in face-down Defense Position, this card becomes an
        // Equip Spell Card equipped to the attacking monster (no damage calculation). During each of your opponent's
        // Standby Phases, increase your LP by half of the ATK of the equipped monster.
        add(r, new SimpleScript(4266839L, List.of(
                EffectDefinition.builder("parasite", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof com.ygocraft.engine.event.DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                                && p.from() == BattlePosition.FACE_DOWN_DEFENSE && ctx.attackTarget() == ctx.source()
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                                && ctx.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE)
                        .resolve(ctx -> ctx.equipSelfTo(ctx.attacker())).build(),
                EffectDefinition.builder("drain", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent())
                                && ctx.source().zone() == com.ygocraft.engine.state.ZoneType.SPELL_TRAP_ZONE)
                        .resolve(ctx -> {
                            CardInstance m = faceUpOnField(ctx.source()) ? ctx.equippedMonster(ctx.source()) : null;
                            if (m != null) ctx.gainLifePoints(ctx.controller(), ctx.effectiveAtk(m) / 2);
                        }).build())).recoversLp("drain", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));
        // Major Riot — You can activate this card when 1 or more of your monsters are returned from the field to your hand
        // by your opponent's effect. Return all Monster Cards on the field to their respective hands. Both players then
        // Special Summon from their hand the same number of Monster Cards in face-down Defense Position.
        add(r, summoningSpell(9074847L, ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof com.ygocraft.engine.event.DuelEvent.CardMoved m
                && ctx.myMonsterReturnedByOpponent(m)), Targeting.NONE, ctx -> {
            List<CardInstance> field = ctx.state().monstersOnField();
            List<List<CardInstance>> chosen = new java.util.ArrayList<>(List.of(List.of(), List.of()));
            for (int p : new int[]{ctx.controller(), ctx.opponent()}) {            // choix AVANT de renvoyer les monstres
                List<CardInstance> back = field.stream().filter(m -> m.owner == p && !m.data.isExtraDeck()).toList();
                List<CardInstance> options = new java.util.ArrayList<>(ctx.state().player(p).hand().stream()
                        .filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList());
                back.stream().filter(c -> ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).forEach(options::add);
                int n = Math.min(back.size(), options.size());
                if (n > 0 && ctx.faceDownAllowed()) chosen.set(p, ctx.select(p, "ygocraft.select.special_summon_hand", options, n, n));
            }
            field.forEach(ctx::returnToHand);
            for (int p : new int[]{ctx.controller(), ctx.opponent()})
                for (CardInstance c : chosen.get(p))
                    if (c.zone() == com.ygocraft.engine.state.ZoneType.HAND) ctx.specialSummon(c, p, BattlePosition.FACE_DOWN_DEFENSE);
        }));
        // Magical Hats — During your opponent's Battle Phase: choose 2 Spells/Traps from your Deck and 1 monster in your
        // Main Monster Zone. Special Summon them as Normal Monsters (ATK 0/DEF 0) in face-down Defense Position, Set the
        // chosen monster if it is face-up, and shuffle them. The 2 cards are destroyed at the end of the Battle Phase.
        add(r, spell(81210420L, ctx -> ctx.state().phase() == com.ygocraft.engine.phase.Phase.BATTLE
                && ctx.state().turnPlayer() == ctx.opponent() && hatsPossible(ctx), Targeting.NONE, ctx -> {
            if (!hatsPossible(ctx)) return;
            CardInstance monster = ctx.select("ygocraft.select.hats_monster", mainZoneMonsters(ctx), 1, 1).getFirst();
            List<CardInstance> hats = ctx.select("ygocraft.select.hats_cards", spellTrapsInDeck(ctx), 2, 2);
            ctx.hideAmong(monster, hats);
        }).specialSummons("activate"));
        // Parasite Paracide — FLIP: Put this card face-up in your opponent's Deck and shuffle it. When your opponent draws
        // this card, it is Special Summoned to their side of the field in face-up Defense Position, and inflicts 1000
        // damage to them. Then, while face-up, all monsters your opponent controls become Insect-Type.
        add(r, new SimpleScript(PARASITE_PARACIDE, List.of(
                EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
                    if (ctx.source().zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE) ctx.shuffleFaceUpIntoDeckOf(ctx.source(), ctx.opponent());
                }).build(),
                EffectDefinition.builder("drawn", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof com.ygocraft.engine.event.DuelEvent.CardDrawn d && d.uid() == ctx.source().uid
                                && ctx.source().owner != d.player())                     // arrivée dans ce Deck par son effet FLIP
                        .resolve(ctx -> {
                            if (ctx.source().zone() != com.ygocraft.engine.state.ZoneType.HAND
                                    || !ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                            ctx.declareType(MonsterRace.INSECT);
                            ctx.inflictDamage(ctx.controller(), 1000);
                        }).build(),
                EffectDefinition.builder("infest", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.BECOMES_DECLARED_TYPE, (ctx, c) -> c.controller() != ctx.source().owner).build())).inflictsDamage("drawn", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));
    }

    private static List<CardInstance> mainZoneMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.sequence() < com.ygocraft.engine.state.PlayerState.MONSTER_ZONES && !m.isDisguised()).toList();
    }

    private static List<CardInstance> spellTrapsInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> !c.data.isMonster()).toList();
    }

    private static boolean hatsPossible(EffectContext ctx) {
        return ctx.faceDownAllowed() && !mainZoneMonsters(ctx).isEmpty() && spellTrapsInDeck(ctx).size() >= 2
                && ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() >= 2;
    }

    private static boolean opponentEffectDraw(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) {
        return e instanceof com.ygocraft.engine.event.DuelEvent.CardDrawn d && d.player() == ctx.opponent() && ctx.drawnByEffect(d);
    }

    /** Nombre de cartes que le contrôleur vient de défausser (coûts, effets et limite de main). */
    private static int myDiscards(EffectContext ctx) {
        return (int) ctx.recentEvents().stream().filter(e -> e instanceof com.ygocraft.engine.event.DuelEvent.CardDiscarded d
                && d.player() == ctx.controller()).count();
    }

    private static EffectParts.Cost declare(String prompt, java.util.function.Function<EffectContext, List<String>> options) {
        return EffectParts.Cost.declaring(EffectParts.Cost.of(Condition.ALWAYS, ctx -> { }), prompt, options);
    }

    private static List<String> raceKeys() {
        return java.util.Arrays.stream(MonsterRace.values()).map(x -> "ygocraft.race." + x.name().toLowerCase(java.util.Locale.ROOT)).toList();
    }

    /** Shift : autre monstre que vous contrôlez vers lequel l'attaque ou la Magie / le Piège adverse peut être détourné. */
    private static boolean canShiftTo(EffectContext ctx, CardInstance c) {
        if (c.zone() != com.ygocraft.engine.state.ZoneType.MONSTER_ZONE || c.controller() != ctx.controller()) return false;
        var link = ctx.respondingTo();
        if (link != null) {
            if (link.controller() != ctx.opponent() || link.source().data.isMonster() || link.targetUids().size() != 1) return false;
            CardInstance t = ctx.state().card(link.targetUids().getFirst());
            return t != null && t != c && t.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && t.controller() == ctx.controller()
                    && ctx.isAppropriateTarget(link, c);
        }
        CardInstance attacked = ctx.attackTarget();
        return ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent() && attacked != null && attacked != c
                && attacked.controller() == ctx.controller() && ctx.canRetargetAttack(c);
    }

    private static List<CardInstance> dismissed(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(m -> m.isFaceUp() && m.data.monster().hasLevel() && ctx.level(m) <= 3
                && ctx.normalOrFlipSummonedThisTurn(m)).toList();
    }

    /** Gust / Driving Snow : répond à la destruction de vos cartes par un effet adverse en détruisant 1 Magie/Piège. */
    private static SimpleScript destroyedByOpponentAnswer(long id, java.util.function.Predicate<CardInstance> kind) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof com.ygocraft.engine.event.DuelEvent.SentByEffect s
                        && (s.from() == com.ygocraft.engine.state.ZoneType.SPELL_TRAP_ZONE || s.from() == com.ygocraft.engine.state.ZoneType.FIELD_ZONE)
                        && s.byPlayer() == ctx.opponent() && ctx.state().card(s.uid()) != null
                        && ctx.state().card(s.uid()).zone() == com.ygocraft.engine.state.ZoneType.GRAVEYARD
                        && ctx.state().card(s.uid()).owner == ctx.controller() && kind.test(ctx.state().card(s.uid()))))
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.notSelf())))
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());
    }

    /** Chaque joueur montre son Main Deck et bannit toutes les cartes de ce nom (Nobleman of Crossout / Extermination). */
    private static void banishFromDecks(EffectContext ctx, String name) {
        for (int p = 0; p < 2; p++) {
            List<CardInstance> copies = ctx.state().player(p).deck().stream().filter(c -> c.data.name().equals(name)).toList();
            for (CardInstance c : copies) { ctx.reveal(c); ctx.banish(c); }
            ctx.shuffleDeck(p);                                   // le Deck a été montré
        }
    }

    /** Monstres du Cimetière de {@code player} qu'il pourrait Invoquer face verso avec The Shallow Grave. */
    private static List<CardInstance> shallowGraveChoices(EffectContext ctx, int player) {
        if (ctx.state().player(player).freeMonsterZone() < 0) return List.of();
        return ctx.state().player(player).graveyard().stream()
                .filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
    }

    private static List<String> attributeKeys(List<com.ygocraft.engine.card.Attribute> attributes) {
        return attributes.stream().map(a -> "ygocraft.attribute." + a.name().toLowerCase(java.util.Locale.ROOT)).toList();
    }

    private static boolean opponentHoldsSpell(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).hand().stream().anyMatch(c -> c.data.isSpell());
    }

    /** « You can only activate this card when a <catégorie> is activated. Negate … during the turn. » */
    private static SimpleScript categoryNegation(long id, java.util.function.Predicate<CardInstance> activated,
                                                 EffectContext.NegatedCategory category) {
        return spell(id, ctx -> {
            var link = ctx.respondingTo();
            return link != null && link.effect().type() == CARD_ACTIVATION && activated.test(link.source());
        }, Targeting.NONE, ctx -> ctx.negateThisTurn(category));
    }

    // =============================================================================================== aides

    /** « Umi » sur le Terrain (A Legendary Ocean, ou le Terrain traité comme « Umi » par Maiden of the Aqua). */
    private static boolean umiOnField(EffectContext ctx) { return ctx.umiOnField(); }

    private static boolean endOfBattlePhase(com.ygocraft.engine.event.DuelEvent e) {
        return e instanceof com.ygocraft.engine.event.DuelEvent.PhaseChanged p
                && p.phase() == com.ygocraft.engine.phase.Phase.BATTLE && p.step() == com.ygocraft.engine.phase.BattleStep.END;
    }

    private static List<CardInstance> vampireVictims(EffectContext ctx) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(ctx::canBeSpecialSummoned).toList();
    }

    /** Monstre lié par un compteur « uid + 1 » (0 = aucun) : détruit s'il est encore sur le Terrain. */
    private static void destroyLinked(EffectContext ctx, int linked) {
        if (linked <= 0) return;
        CardInstance m = ctx.state().card(linked - 1);
        // retourné face verso : le lien est rompu, il n'est pas détruit
        if (m != null && m.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && m.isFaceUp()) ctx.destroy(m);
    }

    /** Cartes d'Équipement face recto (Magies, monstres équipés comme Relinquished) équipées à {@code monster}. */
    private static List<CardInstance> equipsOn(EffectContext ctx, CardInstance monster) {
        List<CardInstance> out = new ArrayList<>();
        for (int p = 0; p < 2; p++)
            for (CardInstance c : ctx.state().player(p).spellTraps())
                if (c.isFaceUp() && ctx.equippedMonster(c) == monster) out.add(c);
        return out;
    }

    private static EffectParts.Cost payLp(int amount) {
        return EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > amount, ctx -> ctx.payLifePoints(amount));
    }

    private static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    /** « When you take damage to your Life Points » : dommages de combat ou d'effet (pas un paiement de LP). */
    private static boolean justTookDamage(EffectContext ctx) {
        for (var e : ctx.recentEvents()) {
            if (e instanceof com.ygocraft.engine.event.DuelEvent.BattleDamage d && d.player() == ctx.controller() && d.amount() > 0) return true;
            if (e instanceof com.ygocraft.engine.event.DuelEvent.EffectDamage d && d.player() == ctx.controller() && d.amount() > 0) return true;
        }
        return false;
    }

    private static int copiesInGraveyard(EffectContext ctx, long id) {
        return (int) ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.id() == id).count();
    }

    /** Début de la Standby Phase de {@code player}, cette carte face recto sur le Terrain. */
    private static boolean standbyOf(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e, int player) {
        return faceUpOnField(ctx.source()) && e instanceof com.ygocraft.engine.event.DuelEvent.PhaseChanged p
                && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY && ctx.state().turnPlayer() == player;
    }

    /** Carte qui vient d'arriver au Cimetière (depuis n'importe où), sinon null. */
    private static CardInstance sentToGraveyard(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e) {
        if (!(e instanceof com.ygocraft.engine.event.DuelEvent.CardMoved m) || m.to() != com.ygocraft.engine.state.ZoneType.GRAVEYARD) return null;
        CardInstance c = ctx.state().card(m.uid());
        return c != null && c.zone() == com.ygocraft.engine.state.ZoneType.GRAVEYARD ? c : null;
    }

    /** Monstres face recto de 2000 ATK ou moins qui viennent d'être Invoqués (n'importe quelle Invocation). */
    private static List<CardInstance> justSummonedWeak(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (var e : ctx.recentEvents())
            if (e instanceof com.ygocraft.engine.event.DuelEvent.Summoned s) {
                CardInstance c = ctx.state().card(s.uid());
                if (c != null && c.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.effectiveAtk(c) <= 2000) out.add(c);
            }
        return out;
    }

    /** « If this card attacks, it is changed to Defense Position at the end of the Battle Phase » + position figée jusqu'à la fin de votre prochain tour. */
    public static EffectDefinition restAfterAttacking() {
        return EffectDefinition.builder("rest", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof com.ygocraft.engine.event.DuelEvent.PhaseChanged p
                        && p.phase() == com.ygocraft.engine.phase.Phase.BATTLE && p.step() == com.ygocraft.engine.phase.BattleStep.END
                        && ctx.source().zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && ctx.source().attacksThisTurn() > 0)
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() != com.ygocraft.engine.state.ZoneType.MONSTER_ZONE) return;
                    if (me.isFaceUp()) ctx.changePosition(me, BattlePosition.FACE_UP_DEFENSE);
                    ctx.lockPositionUntilTurn(me, ctx.state().turnNumber() + 2);     // jusqu'à la End Phase de votre prochain tour
                }).build();
    }

    /** Monstres que l'adversaire vient de Poser (toujours face verso sur le Terrain). */
    public static List<CardInstance> justSetByOpponent(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (var e : ctx.recentEvents())
            if (e instanceof com.ygocraft.engine.event.DuelEvent.MonsterSet ms && ms.player() == ctx.opponent()) {
                CardInstance c = ctx.state().card(ms.uid());
                if (c != null && c.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && !c.isFaceUp()) out.add(c);
            }
        return out;
    }

    private static List<CardInstance> paracidesInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.id() == PARASITE_PARACIDE).toList();
    }

    /** Activation d'une Magie d'Équipement : cible 1 monstre, s'équipe et donne le bonus. */
    private static EffectDefinition equipActivation(EffectParts.CardFilter target, int atk, int def) {
        return EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
                }).build();
    }

    /** Niveau actuel (A Legendary Ocean, Demotion…) ; -1 pour une Magie / un Piège. */
    private static int levelOf(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() ? ctx.level(c) : -1;
    }

    private static int busterBladerBonus(EffectContext ctx) {
        int dragons = 0;
        int opp = 1 - ctx.source().controller();
        for (CardInstance m : ctx.state().player(opp).monsters())
            if (m.isFaceUp() && ctx.race(m) == MonsterRace.DRAGON) dragons++;
        for (CardInstance c : ctx.state().player(opp).graveyard())
            if (c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON) dragons++;
        return 500 * dragons;
    }

    private static List<CardInstance> myFaceUpMachines(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.MACHINE).toList();
    }

    /** Monstres que l'on peut sacrifier pour Insect Imitation : ceux dont le Niveau + 1 existe en Insecte dans le Deck. */
    private static List<CardInstance> imitationTributes(EffectContext ctx) {
        // (un monstre face verso peut aussi être sacrifié : son contrôleur connaît son Niveau)
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance m : ctx.state().player(ctx.controller()).monsters())
            if (levelOf(ctx, m) > 0 && !insectsOfLevel(ctx, levelOf(ctx, m) + 1).isEmpty()) out.add(m);
        return out;
    }

    private static List<CardInstance> insectsOfLevel(EffectContext ctx, int level) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.INSECT
                        && c.data.monster().frame() != MonsterFrame.FUSION && levelOf(ctx, c) == level)
                .filter(ctx::canBeSpecialSummoned).toList();
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    /** Magie / Piège qui Invoque Spécialement à sa résolution (Royal Oppression peut l'annuler). */
    private static SimpleScript summoningSpell(long id, Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return spell(id, cond, targeting, res).specialSummons("activate");
    }

    private static SimpleScript spell(long id, Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }
}
