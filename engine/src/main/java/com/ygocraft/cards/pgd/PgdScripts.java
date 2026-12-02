package com.ygocraft.cards.pgd;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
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

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Pharaonic Guardian (PGD). Mêmes règles que les autres extensions : une carte n'est scriptée que si TOUT son
 * texte est géré, avec le vocabulaire de {@code docs/CARD_FIDELITY.md}. Liste de travail : {@code docs/worklists/pgd.md}
 * (avec, pour chaque carte, le lien du script de référence EDOPro, lu pour les cas limites).
 *
 * <p>Lot A (24e-2) — les 23 Magies : Mirage of Nightmare, Call of the Mummy, Card Shuffle, Dark Room of Nightmare, Dark
 * Snake Syndrome, Banner of Courage, Buster Rancher, Necrovalley (règle « Cimetière intouchable » du moteur), Book of
 * Life, Book of Taiyou, Secret Pass to the Treasures, Timidity, Dark Designator, Reasoning, Different Dimension Capsule,
 * Hieroglyph Lithograph, Terraforming, Metamorphosis, Royal Tribute, Reversal Quiz, Question, Book of Moon, Pyramid
 * Energy.</p>
 */
public final class PgdScripts {
    private PgdScripts() {}

    /** IDs des cartes à effet de PGD déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static final long NECROVALLEY = 47355498L;

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
    }

    static void registerBatchA(CardScriptRegistry r) {
        // Mirage of Nightmare — Once per turn, during your opponent's Standby Phase: Draw cards until you have 4 cards in
        // your hand. If you do, during your next Standby Phase after that: Randomly discard the same number of cards you
        // drew (or your entire hand). (Le rejet n'a lieu que si la Magie est encore face recto : la détruire avant
        // évite de défausser, comme sur la carte réelle.)
        add(r, new SimpleScript(41482598L, List.of(activate(),
                EffectDefinition.builder("mirage", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()) && handSize(ctx) < 4)
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            int before = handSize(ctx);
                            if (before >= 4) return;
                            ctx.draw(ctx.controller(), 4 - before);
                            int drawn = handSize(ctx) - before;
                            if (drawn > 0) ctx.setCardCounter(ctx.source(), "mirage", ctx.cardCounter(ctx.source(), "mirage") + drawn);
                        }).build(),
                EffectDefinition.builder("nightmare", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.cardCounter(ctx.source(), "mirage") > 0)
                        .resolve(ctx -> {
                            int n = ctx.cardCounter(ctx.source(), "mirage");
                            if (n <= 0 || !faceUpOnField(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), "mirage", 0);
                            ctx.discardRandom(ctx.controller(), n);
                        }).build())));

        // Call of the Mummy — Once per turn: You can Special Summon 1 Zombie monster from your hand. You must control no
        // monsters to activate and to resolve this effect.
        add(r, new SimpleScript(4861205L, List.of(activate(),
                EffectDefinition.builder("mummy", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> noMonsters(ctx) && !zombiesInHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> zombies = zombiesInHand(ctx);
                            if (!noMonsters(ctx) || zombies.isEmpty() || !faceUpOnField(ctx.source())) return;
                            CardInstance z = ctx.select("ygocraft.select.special_summon_hand", zombies, 1, 1).getFirst();
                            ctx.specialSummon(z, ctx.controller(), ctx.choosePosition(z));
                        }).build())));

        // Card Shuffle — Pay 300 LP to use this card's effect. Shuffle either your or your opponent's Deck. You can only use
        // this effect during your turn, once per turn.
        add(r, new SimpleScript(12183332L, List.of(activate(),
                EffectDefinition.builder("shuffle", EffectType.IGNITION).oncePerTurn().cost(payLp(300))
                        .resolve(ctx -> {
                            int which = ctx.chooseOption(ctx.controller(), "ygocraft.select.shuffle_deck",
                                    List.of("ygocraft.option.my_deck", "ygocraft.option.opponent_deck"));
                            ctx.shuffleDeck(which == 0 ? ctx.controller() : ctx.opponent());
                        }).build())));

        // Dark Room of Nightmare — Each time your opponent takes damage from a card effect, except "Dark Room of
        // Nightmare", inflict 300 damage to your opponent.
        add(r, new SimpleScript(85562745L, List.of(activate(),
                EffectDefinition.builder("room", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.EffectDamage d
                                && d.player() == ctx.opponent() && d.amount() > 0 && !fromDarkRoom(ctx, d.sourceUid()))
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.inflictDamage(ctx.opponent(), 300); })
                        .build())));

        // Dark Snake Syndrome — During each of your Standby Phases: Inflict damage to both players. This damage begins at
        // 200 and is doubled during each of your following Standby Phases.
        add(r, new SimpleScript(47233801L, List.of(activate(),
                EffectDefinition.builder("venom", EffectType.TRIGGER).when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            int doublings = ctx.cardCounter(ctx.source(), "snake");
                            int damage = 200 << Math.min(doublings, 20);
                            ctx.setCardCounter(ctx.source(), "snake", doublings + 1);
                            ctx.inflictDamage(ctx.controller(), damage);
                            ctx.inflictDamage(ctx.opponent(), damage);
                        }).build())));

        // Banner of Courage — All monsters you control gain 200 ATK during your Battle Phase only.
        add(r, new SimpleScript(10012614L, List.of(activate(),
                EffectDefinition.builder("banner", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller(),
                                ctx -> ctx.state().turnPlayer() == ctx.controller() && ctx.state().phase() == Phase.BATTLE ? 200 : 0,
                                ctx -> 0).build())));

        // Buster Rancher — Only a monster with 1000 or less ATK can be equipped with this card. During damage calculation,
        // the equipped monster gains 2500 ATK if the opponent's monster it battles is in Attack Position with 2500 or more
        // ATK, OR in Defense Position with 2500 or more DEF. (Limite d'équipement vérifiée en continu, sans compter son
        // propre bonus.)
        add(r, new SimpleScript(84740193L, List.of(
                equip((ctx, c) -> Filters.faceUpMonster().test(ctx, c) && ctx.effectiveAtk(c) <= 1000, 0, 0),
                EffectDefinition.builder("rancher", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), PgdScripts::rancherBonus, ctx -> 0).build(),
                EffectDefinition.builder("limit", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || ctx.effectiveAtk(m) - rancherBonus(ctx) <= 1000;
                }).build())));

        // Necrovalley — All "Gravekeeper's" monsters gain 500 ATK and DEF. Cards in the Graveyard cannot be banished.
        // Negate any card effect that would move a card in the Graveyard to a different place. Negate any card effect that
        // changes Types or Attributes in the Graveyard. (Règle NECROVALLEY du moteur : les effets ne peuvent ni cibler, ni
        // déplacer, ni bannir une carte du Cimetière ; aucun effet du jeu ne change un Type / Attribut au Cimetière.)
        add(r, new SimpleScript(NECROVALLEY, List.of(activate(),
                EffectDefinition.builder("valley", EffectType.CONTINUOUS)
                        .aura(new EffectParts.StatAura((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && isGravekeeper(c), 500, 500))
                        .build(),
                EffectDefinition.builder("tombs", EffectType.CONTINUOUS).restriction(RestrictionKind.NECROVALLEY, (ctx, c) -> false).build())));

        // Book of Life — Target 1 Zombie monster in your GY and 1 monster in your opponent's GY; Special Summon the first
        // target, also banish the second target.
        add(r, SimpleScript.of(2204140L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> c.data.isMonster()
                        && c.data.monster().race() == MonsterRace.ZOMBIE && ctx.canBeTargeted(c) && ctx.canBeSpecialSummoned(c))
                        && ctx.canBanishFromGraveyard()
                        && ctx.state().player(ctx.opponent()).graveyard().stream().anyMatch(c -> c.data.isMonster() && ctx.canBeTargeted(c)))
                .target(new Targeting(2, 2, (ctx, c) -> Filters.monsterInGraveyard().test(ctx, c)
                        && (c.owner == ctx.controller() ? c.data.monster().race() == MonsterRace.ZOMBIE && ctx.canBeSpecialSummoned(c)
                        : ctx.canBanishFromGraveyard()))
                        .withSetRule((ctx, chosen) -> chosen.stream().filter(c -> c.owner == ctx.controller()).count() <= 1
                                && chosen.stream().filter(c -> c.owner != ctx.controller()).count() <= 1))
                .resolve(ctx -> {
                    CardInstance zombie = null, other = null;
                    for (CardInstance t : ctx.targets()) if (t.owner == ctx.controller()) zombie = t; else other = t;
                    BattlePosition pos = zombie != null && ctx.isStillValidTarget(zombie) ? ctx.choosePosition(zombie) : null;
                    if (pos != null) ctx.specialSummon(zombie, ctx.controller(), pos);
                    if (other != null && ctx.isStillValidTarget(other)) ctx.banish(other);
                }).build()));

        // Book of Taiyou — Flip 1 face-down monster on the field into face-up Attack Position. (Effet FLIP déclenché.)
        add(r, spell(38699854L, Condition.ALWAYS,
                Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()),
                ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && !ctx.target(0).isFaceUp()) ctx.changePosition(ctx.target(0), BattlePosition.FACE_UP_ATTACK); }));

        // Secret Pass to the Treasures — Select 1 face-up monster with 1000 or less ATK you control. This turn, it can
        // attack your opponent directly.
        add(r, spell(77876207L, Condition.ALWAYS,
                Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                        && ctx.effectiveAtk(c) <= 1000),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c == t);
                }));

        // Timidity — Neither player can destroy Set Spell and Trap Cards on the field until your opponent's next End Phase.
        add(r, spell(40350910L, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.restrictUntilEndOfTurn(
                RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                (c2, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && !c.isFaceUp(),
                ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 1 : 0))));

        // Dark Designator — Declare 1 Monster Card name. If the declared card is in your opponent's Deck, add 1 of that
        // card to your opponent's hand.
        add(r, spell(78053598L, ctx -> !monsterNames(ctx).isEmpty(), Targeting.NONE, ctx -> {
            List<com.ygocraft.engine.card.CardData> names = monsterNames(ctx);
            long declared = names.get(ctx.chooseOption(ctx.controller(), "ygocraft.select.declare_name",
                    names.stream().map(c -> "card:" + c.id()).toList())).id();
            List<CardInstance> copies = ctx.state().player(ctx.opponent()).deck().stream().filter(c -> c.data.id() == declared).toList();
            if (copies.isEmpty()) return;
            ctx.returnToHand(copies.getFirst());
            ctx.shuffleDeck(ctx.opponent());
        }));

        // Reasoning — Your opponent declares a monster Level from 1 to 12. Excavate cards from the top of your Deck until
        // you excavate a monster that can be Normal Summoned/Set, then, if that monster is the same Level as the one
        // declared, send all excavated cards to the GY. If not, Special Summon the excavated monster, also send the
        // remaining cards to the GY. (Aucun monstre possible dans le Deck : rien n'est envoyé, le Deck est mélangé.)
        add(r, SimpleScript.of(58577036L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                .resolve(ctx -> {
                    List<String> levels = new ArrayList<>();
                    for (int lv = 1; lv <= 12; lv++) levels.add("number:" + lv);
                    int declared = 1 + ctx.chooseOption(ctx.opponent(), "ygocraft.select.declare_level", levels);
                    List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                    int stop = -1;
                    for (int i = 0; i < deck.size(); i++) if (ctx.canBeNormalSummonedOrSet(deck.get(i))) { stop = i; break; }
                    List<CardInstance> excavated = stop < 0 ? deck : deck.subList(0, stop + 1);
                    CardInstance monster = stop < 0 ? null : deck.get(stop);
                    boolean summon = monster != null && monster.data.monster().level() != declared && ctx.canBeSpecialSummoned(monster);
                    BattlePosition pos = summon ? ctx.choosePosition(monster) : null;     // tout choix AVANT la moindre action
                    List<CardInstance> shown = List.copyOf(excavated);
                    shown.forEach(ctx::reveal);
                    if (monster == null) { ctx.shuffleDeck(ctx.controller()); return; }
                    if (summon) ctx.specialSummon(monster, ctx.controller(), pos);
                    for (CardInstance c : shown) if (c != monster || !summon) if (c.zone() == ZoneType.DECK) ctx.sendToGraveyard(c);
                }).build()));

        // Different Dimension Capsule — Select 1 card from your Deck and remove it from play face-down. During your 2nd
        // Standby Phase after activation, destroy this card and add the removed card to your hand.
        add(r, new SimpleScript(11961740L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                            if (deck.isEmpty()) return;
                            CardInstance chosen = ctx.select("ygocraft.select.capsule", deck, 1, 1).getFirst();
                            ctx.banishFaceDown(chosen);
                            ctx.shuffleDeck(ctx.controller());
                            if (!ctx.source().zone().isOnField()) return;
                            ctx.keepOnFieldForOpponentTurns(ctx.source(), 1_000);
                            ctx.setCardCounter(ctx.source(), "capsule", chosen.uid);
                            ctx.setCardCounter(ctx.source(), "capsule_standby", 0);
                        }).build(),
                EffectDefinition.builder("open", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.cardCounter(ctx.source(), "capsule") != 0)
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            int seen = ctx.cardCounter(ctx.source(), "capsule_standby") + 1;
                            ctx.setCardCounter(ctx.source(), "capsule_standby", seen);
                            if (seen < 2) return;
                            CardInstance kept = ctx.state().card(ctx.cardCounter(ctx.source(), "capsule"));
                            ctx.destroy(ctx.source());
                            if (kept != null && kept.zone() == ZoneType.BANISHED && !kept.isFaceUp()) ctx.returnToHand(kept);
                        }).build())));

        // Hieroglyph Lithograph — Pay 1000 LP. During the current Duel, your hand size limit becomes 7.
        add(r, SimpleScript.of(10248192L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(payLp(1000))
                .resolve(ctx -> ctx.setHandLimit(ctx.controller(), 7)).build()));

        // Terraforming — Add 1 Field Spell from your Deck to your hand.
        add(r, spell(73628505L, ctx -> !fieldSpellsInDeck(ctx).isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> found = fieldSpellsInDeck(ctx);
            if (found.isEmpty()) return;
            ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
            ctx.shuffleDeck(ctx.controller());
        }));

        // Metamorphosis — Tribute 1 monster. Special Summon 1 Fusion Monster from your Extra Deck with the same Level as
        // the Tributed monster. (Invocation Spéciale, pas une Invocation Fusion.)
        add(r, SimpleScript.of(46411259L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", PgdScripts::metamorphosisTributes, 1, (ctx, chosen) -> {
                    ctx.setCostValue(ctx.level(chosen.getFirst()));
                    ctx.tribute(chosen.getFirst());
                }))
                .resolve(ctx -> {
                    List<CardInstance> fusions = fusionsOfLevel(ctx, ctx.costValue());
                    if (fusions.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.fusion_extra", fusions, 1, 1).getFirst();
                    ctx.specialSummonFromExtra(f, ctx.choosePosition(f));
                }).build()));

        // Royal Tribute — If you control "Necrovalley": Both players discard any monsters in their hands.
        add(r, spell(72405967L, PgdScripts::controlsNecrovalley, Targeting.NONE, ctx -> {
            if (!controlsNecrovalley(ctx)) return;
            for (int p : new int[]{ctx.controller(), ctx.opponent()})
                for (CardInstance c : List.copyOf(ctx.state().player(p).hand())) if (c.data.isMonster()) ctx.discard(c);
        }));

        // Reversal Quiz — Send all cards in your hand and on your side of the field to the GY. Call the type of card
        // (Spell, Trap, or Monster) on top of your Deck. If you call it right, exchange your current LP with your
        // opponent's. (L'appel est demandé avant d'envoyer les cartes : rien ne le renseigne et aucun choix ne peut venir
        // après une action.)
        add(r, spell(5990062L, Condition.ALWAYS, Targeting.NONE, ctx -> {
            int call = ctx.chooseOption(ctx.controller(), "ygocraft.select.call_card_type",
                    List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap"));
            var me = ctx.state().player(ctx.controller());
            List<CardInstance> sent = new ArrayList<>(me.hand());
            for (CardInstance c : ctx.state().allCards())
                if (c.controller() == ctx.controller() && c.zone().isOnField() && c != ctx.source()) sent.add(c);
            for (CardInstance c : sent) if (c.zone() == ZoneType.HAND || c.zone().isOnField()) ctx.sendToGraveyard(c);
            List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
            if (deck.isEmpty()) return;
            CardInstance top = deck.getFirst();
            ctx.reveal(top);
            int type = top.data.isMonster() ? 0 : top.data.isSpell() ? 1 : 2;
            if (type == call) ctx.exchangeLifePoints();
        }));

        // Question — Your opponent cannot check cards in the Graveyard while answering. Your opponent calls the name of
        // the first monster found at the bottom of your Graveyard. Right: that monster is banished. Wrong: it is Special
        // Summoned to your side of the field. (L'adversaire choisit parmi tous les noms de monstres du jeu.)
        add(r, spell(38723936L, ctx -> bottomMonster(ctx) != null, Targeting.NONE, ctx -> {
            CardInstance bottom = bottomMonster(ctx);
            if (bottom == null) return;
            List<com.ygocraft.engine.card.CardData> names = monsterNames(ctx);
            long called = names.get(ctx.chooseOption(ctx.opponent(), "ygocraft.select.question",
                    names.stream().map(c -> "card:" + c.id()).toList())).id();
            if (called == bottom.data.id()) { ctx.banish(bottom); return; }
            if (ctx.canBeSpecialSummoned(bottom)) ctx.specialSummon(bottom, ctx.controller(), ctx.choosePosition(bottom));
        }).specialSummons("activate"));

        // Book of Moon — Target 1 face-up monster on the field; change that target to face-down Defense Position.
        add(r, spell(14087893L, Condition.ALWAYS, Targeting.exactly(1, Filters.faceUpMonster()), ctx -> {
            CardInstance t = ctx.target(0);
            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
        }));

        // Pyramid Energy — Choose 1 : all face-up monsters you control gain 200 ATK until the End Phase, or 500 DEF.
        add(r, spell(76754619L, Condition.ALWAYS, Targeting.NONE, ctx -> {
            int choice = ctx.chooseOption(ctx.controller(), "ygocraft.select.pyramid_energy",
                    List.of("ygocraft.option.pyramid_atk", "ygocraft.option.pyramid_def"));
            for (CardInstance m : List.copyOf(ctx.state().player(ctx.controller()).monsters()))
                if (m.isFaceUp()) ctx.modifyStatsUntil(m, choice == 0 ? 200 : 0, choice == 0 ? 0 : 500, EffectContext.Until.END_OF_TURN);
        }));
    }

    // =========================================================================== outils

    private static int rancherBonus(EffectContext ctx) {
        CardInstance m = ctx.equippedMonster(ctx.source());
        if (m == null || ctx.state().damageTiming() != DamageStepTiming.CALCULATION) return 0;
        CardInstance other = ctx.attacker() == m ? ctx.attackTarget() : ctx.attackTarget() == m ? ctx.attacker() : null;
        if (other == null || other.controller() == m.controller() || other.zone() != ZoneType.MONSTER_ZONE) return 0;
        boolean strong = other.position().isAttack() ? ctx.effectiveAtk(other) >= 2500 : ctx.effectiveDef(other) >= 2500;
        return strong ? 2500 : 0;
    }

    static boolean isGravekeeper(CardInstance c) { return c.data.name().startsWith("Gravekeeper's"); }

    private static boolean fromDarkRoom(EffectContext ctx, int uid) {
        CardInstance src = ctx.state().card(uid);
        return src != null && src.data.id() == 85562745L;
    }

    private static int handSize(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand().size(); }

    private static boolean noMonsters(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters().isEmpty(); }

    private static List<CardInstance> zombiesInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.ZOMBIE && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<com.ygocraft.engine.card.CardData> monsterNames(EffectContext ctx) {
        return ctx.allCardNames().stream().filter(com.ygocraft.engine.card.CardData::isMonster).toList();
    }

    private static List<CardInstance> fieldSpellsInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isSpell() && c.data.spellType() == SpellType.FIELD).toList();
    }

    private static List<CardInstance> metamorphosisTributes(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> !fusionsOfLevel(ctx, ctx.level(m)).isEmpty()).toList();
    }

    private static List<CardInstance> fusionsOfLevel(EffectContext ctx, int level) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(f -> f.data.isMonster() && f.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION
                        && f.data.monster().level() == level).toList();
    }

    static boolean controlsNecrovalley(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.data.id() == NECROVALLEY && c.controller() == ctx.controller()
                && c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp());
    }

    /** Le premier monstre en partant du bas du Cimetière (la carte arrivée le plus tôt). */
    private static CardInstance bottomMonster(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()).findFirst().orElse(null);
    }

    private static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    /** Début de la Standby Phase de {@code player}, cette carte face recto sur le Terrain. */
    private static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return faceUpOnField(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                && ctx.state().turnPlayer() == player;
    }

    private static EffectParts.Cost payLp(int amount) {
        return EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > amount, ctx -> ctx.payLifePoints(amount));
    }

    private static EffectDefinition activate() { return EffectDefinition.builder("activate", CARD_ACTIVATION).build(); }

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

    private static SimpleScript spell(long id, Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }
}
