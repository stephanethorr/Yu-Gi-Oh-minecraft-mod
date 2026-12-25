package com.ygocraft.cards.potd;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.potd.PotdScripts.add;
import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.cards.potd.PotdScriptsB.*;
import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** POTD, lot B : « Alien » et Compteurs A, Neo-Spacians, Fusions contact de Neos. */
public final class PotdScriptsC {
    private PotdScriptsC() {}

    private static final String NEOS = "Elemental HERO Neos";

    static void placeACounters(EffectContext ctx, CardInstance c, int n) {
        if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()) ctx.setCardCounter(c, A_COUNTER, ctx.cardCounter(c, A_COUNTER) + n);
    }

    /** Un monstre face recto de l'adversaire, choisi à la résolution, reçoit 1 Compteur A. */
    private static void placeOnOpponentMonster(EffectContext ctx) {
        List<CardInstance> options = foe(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
        if (!options.isEmpty()) placeACounters(ctx, ctx.select("ygocraft.select.a_counter", options, 1, 1).getFirst(), 1);
    }

    /** Ce monstre détruit au combat par cette carte, encore au Cimetière, avait-il un Compteur A ? */
    private static List<CardInstance> markedVictims(EffectContext ctx) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> ctx.previousCardCounter(c, A_COUNTER) > 0).toList();
    }

    public static boolean neoSpaceActive(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp()
                && Filters.hasName(c, "Neo Space") && !ctx.effectsNegated(c));
    }

    /** Fusion qui cite « Elemental HERO Neos » comme Matériel. */
    private static boolean neosFusion(CardInstance c) {
        return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION && c.data.text().contains("\"" + NEOS + "\" + ");
    }

    /** Fusion contact de Neos : procédure sans Polymerization, matériels au Deck, retour à l'Extra Deck à l'End Phase (au choix sous Neo Space). */
    public static SimpleScript neos(long id, String partner, EffectDefinition... own) {
        List<EffectDefinition> all = new ArrayList<>(List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 2
                        && mats.stream().anyMatch(c -> Filters.hasName(c, NEOS)) && mats.stream().anyMatch(c -> Filters.hasName(c, partner))).build(),
                rule("to_deck", RestrictionKind.CONTACT_MATERIALS_TO_DECK, (ctx, c) -> false),
                neosReturn("neos_return", false).build(), neosReturn("neos_may_return", true).optional().build()));
        all.addAll(List.of(own));
        return new SimpleScript(id, all);
    }

    private static EffectDefinition.Builder neosReturn(String key, boolean underNeoSpace) {
        return EffectDefinition.builder(key, TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source())
                        && (neoSpaceActive(ctx) || ctx.isEquippedWith(ctx.source(), "Instant Neo Space")) == underNeoSpace)
                .resolve(ctx -> { if (up(ctx.source())) ctx.returnToHand(ctx.source()); });        // un monstre Fusion va dans l'Extra Deck
    }

    /** Cible actuelle de Dark Neos (toujours la même carte, face recto), sinon null. */
    private static CardInstance darkTarget(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "dark_target") - 1;
        CardInstance t = uid < 0 ? null : ctx.state().card(uid);
        return t != null && up(t) && t.incarnation() == ctx.cardCounter(ctx.source(), "dark_incarnation") ? t : null;
    }

    private static List<CardInstance> dolphins(EffectContext ctx) {
        List<CardInstance> from = new ArrayList<>(me(ctx).hand());
        from.addAll(me(ctx).deck());
        return summonable(ctx, from, c -> Filters.hasName(c, "Neo-Spacian Aqua Dolphin"));
    }

    private static List<CardInstance> chrysalises(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && Filters.isArchetype(c, "Chrysalis")).toList();
    }

    /** Monstres de la main ou du Deck cités entre guillemets par le texte des « Chrysalis » contrôlés. */
    private static List<CardInstance> cited(EffectContext ctx) {
        List<CardInstance> from = new ArrayList<>(me(ctx).hand()), chrysalis = chrysalises(ctx);
        from.addAll(me(ctx).deck());
        return summonable(ctx, from, m -> chrysalis.stream().anyMatch(c -> c.data.text().contains("\"" + m.data.name() + "\"")));
    }

    private static List<CardInstance> alienCards(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, "Alien")).toList();
    }

    static void register(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Aliens (perte d'ATK / DEF : moteur, A_COUNTER)

        // Alien Grey — FLIP: Place 1 A-Counter on 1 face-up monster on your opponent's side of the field. (If a monster with an A-Counter
        // battles an "Alien" monster, it loses 300 ATK and DEF for each A-Counter during damage calculation only.) After this card has
        // been flipped face-up, when it is destroyed by battle and sent to the Graveyard, draw 1 card.
        String flipped = "alien_flipped";
        add(r, SimpleScript.of(62437709L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(PotdScriptsC::placeOnOpponentMonster).build(),
                EffectDefinition.builder("noted", CONTINUOUS).onEvent(EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                            && p.position().isFaceUp()) ctx.setCardCounter(ctx.source(), flipped, 1);
                })).build(),
                EffectDefinition.builder("grey", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD
                                && Math.max(ctx.previousCardCounter(ctx.source(), flipped), ctx.cardCounter(ctx.source(), flipped)) == 1)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // Alien Skull — You can Tribute 1 face-up Level 3 or lower monster on your opponent's side of the field to Special Summon this
        // card to your opponent's side of the field. If you Special Summon this monster this way, place 1 A-Counter on this card, and you
        // cannot Normal Summon or Set the same turn. (If a monster with an A-Counter battles an "Alien" monster, it loses 300 ATK and DEF
        // for each A-Counter during damage calculation only.)
        add(r, SimpleScript.of(25920413L, EffectDefinition.builder("procedure", CONTINUOUS).opponentFieldSpecialSummon((ctx, mats) -> mats.size() == 1
                        && mats.getFirst().isFaceUp() && mats.getFirst().data.monster().hasLevel() && ctx.levelAtMost(mats.getFirst(), 3)).build(),
                rule("lock", RestrictionKind.NO_NORMAL_SUMMON_THE_TURN_SUMMONED, (ctx, c) -> false),
                EffectDefinition.builder("skull", CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.setCardCounter(ctx.source(), A_COUNTER, 1);
                })).build()));

        // Alien Hunter — If this card destroys a monster with an A-Counter by battle, it can attack once again in a row.
        add(r, SimpleScript.of(62315111L, EffectDefinition.builder("hunter", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                        && markedVictims(ctx).stream().anyMatch(c -> c.uid == d.uid()))
                .resolve(ctx -> { if (up(ctx.source())) ctx.allowAttackAgain(ctx.source()); }).build()));

        // Alien Warrior — When this card is destroyed by battle and sent to the Graveyard, place 2 A-Counters on the monster that destroyed
        // it. (If a monster with an A-Counter battles an "Alien" monster, it loses 300 ATK and DEF for each A-Counter during damage
        // calculation only.)
        add(r, SimpleScript.of(98719226L, EffectDefinition.builder("warrior", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> ctx.state().monstersOnField().stream().filter(m -> ctx.destroyedByBattleThisTurn(m).contains(ctx.source()))
                        .findFirst().ifPresent(m -> placeACounters(ctx, m, 2))).build()));

        // Alien Mother — If this card destroys a monster with an A-Counter by battle and sends it to the Graveyard, Special Summon the
        // destroyed monster to your side of the field at the end of the Battle Phase. When this card is removed from the field, all
        // monsters that were Special Summoned by this card's effect are destroyed.
        String child = "alien_mother";
        add(r, SimpleScript.of(24104865L, EffectDefinition.builder("mother", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END && up(ctx.source())
                                && markedVictims(ctx).stream().anyMatch(ctx::canBeSpecialSummoned))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            List<CardInstance> all = markedVictims(ctx).stream().filter(ctx::canBeSpecialSummoned).toList();
                            int free = 5 - me(ctx).monsters().size();
                            if (all.size() > free) all = free == 0 ? List.of() : ctx.select("ygocraft.select.special_summon", all, free, free);
                            List<BattlePosition> positions = new ArrayList<>();
                            for (CardInstance c : all) positions.add(ctx.choosePosition(c));
                            for (int i = 0; i < all.size(); i++) if (ctx.specialSummon(all.get(i), ctx.controller(), positions.get(i)))
                                ctx.setCardCounter(all.get(i), child, ctx.source().uid + 1);
                        }).build(),
                EffectDefinition.builder("mother_left", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && !m.to().isOnField() && ctx.state().monstersOnField().stream().anyMatch(c -> ctx.cardCounter(c, child) == ctx.source().uid + 1))
                        .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream()
                                .filter(c -> ctx.cardCounter(c, child) == ctx.source().uid + 1).toList())).build()));

        // Cosmic Horror Gangi'el — If you're Tributing a monster on your side of the field that is owned by your opponent, this card can be
        // Normal Summoned with 1 Tribute. Once per turn, you can place 1 A-Counter on a monster on your opponent's side of the field.
        // (If a monster with an A-Counter battles an "Alien" monster, it loses 300 ATK and DEF for each A-Counter during damage
        // calculation only.)
        add(r, SimpleScript.of(51192573L, rule("one", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> c.controller() == ctx.controller() && c.owner != ctx.controller()),
                EffectDefinition.builder("gangiel", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && foe(ctx).monsters().stream().anyMatch(CardInstance::isFaceUp))
                        .resolve(PotdScriptsC::placeOnOpponentMonster).build()));

        // Flying Saucer Muusik'i — While this card is face-up on the field, you can select and add 1 "Alien" card from your Deck to your hand
        // instead of conducting your normal draw during your Draw Phase.
        add(r, SimpleScript.of(97697678L, EffectDefinition.builder("saucer", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW && ctx.state().turnPlayer() == ctx.controller()
                        && ctx.normalDrawPending() && up(ctx.source()))
                .condition(ctx -> !alienCards(ctx).isEmpty())
                .cost(Cost.of(Condition.ALWAYS, EffectContext::skipNormalDraw))
                .resolve(ctx -> {
                    if (!up(ctx.source()) || alienCards(ctx).isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", alienCards(ctx), 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Brainwashing Beam — Select 1 monster with at least 1 A-Counter on your opponent's side of the field and take control of that
        // monster. During each of your End Phases, remove 1 A-Counter from that controlled monster. If all A-Counters are removed from
        // that monster, or that monster is destroyed, destroy this card.
        add(r, SimpleScript.of(59258334L, act()
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())
                                .and((ctx, c) -> ctx.cardCounter(c, A_COUNTER) > 0)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp() && up(ctx.source()) && ctx.takeControlWhileFaceUp(t)) link(ctx, t);
                        }).build(),
                EffectDefinition.builder("beam", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller()
                                && up(ctx.source()) && linked(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance m = linked(ctx);
                            if (m != null && up(ctx.source())) ctx.setCardCounter(m, A_COUNTER, Math.max(0, ctx.cardCounter(m, A_COUNTER) - 1));
                        }).build(),
                rule("destroyed_unless", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> linked(ctx) == null || ctx.cardCounter(linked(ctx), A_COUNTER) > 0),
                linkedDestroysThis()));

        // ------------------------------------------------------------------ Neo-Spacians et Neos

        // Neo-Spacian Aqua Dolphin — Once per turn: You can discard 1 card; look at your opponent's hand and choose 1 monster. If you
        // control a monster with ATK greater than or equal to the ATK of the chosen card, destroy the chosen card, and if you do, inflict
        // 500 damage to your opponent. Otherwise, take 500 damage.
        add(r, SimpleScript.of(17955766L, EffectDefinition.builder("dolphin", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.BOTH)
                .condition(ctx -> up(ctx.source()) && !foe(ctx).hand().isEmpty()).cost(MfcScripts.discardOne())
                .resolve(ctx -> {
                    List<CardInstance> hand = List.copyOf(foe(ctx).hand()), monsters = hand.stream().filter(c -> c.data.isMonster()).toList();
                    if (hand.isEmpty()) return;
                    List<CardInstance> chosen = monsters.isEmpty() ? List.of() : ctx.selectRevealed("ygocraft.select.dolphin", monsters, 1, 1);
                    for (CardInstance c : hand) if (!c.data.isMonster()) ctx.reveal(c);                 // le reste de la main est montré ensuite
                    if (chosen.isEmpty()) return;
                    int atk = Math.max(0, ctx.effectiveAtk(chosen.getFirst()));
                    if (me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.effectiveAtk(m) >= atk)) {
                        if (ctx.destroyAnywhere(chosen.getFirst())) ctx.inflictDamage(ctx.opponent(), 500);
                    } else ctx.inflictDamage(ctx.controller(), 500);
                }).build()));

        // Chrysalis Dolphin — By Tributing this card while "Neo Space" is on the field, Special Summon 1 "Neo-Spacian Aqua Dolphin" from your
        // hand or Deck.
        add(r, SimpleScript.of(42682609L, EffectDefinition.builder("chrysalis", IGNITION).specialSummons()
                .condition(ctx -> !dolphins(ctx).isEmpty() && ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.isFaceUp()
                        && Filters.hasName(c, "Neo Space")))
                .cost(Cost.tributeSelf()).resolve(ctx -> summonOne(ctx, dolphins(ctx))).build()));

        // Contact — Send all "Chrysalis" monsters you control to the Graveyard, and Special Summon 1 monster from your hand or Deck that is
        // written in the card text of those cards.
        add(r, SimpleScript.of(16616620L, act().specialSummons().condition(ctx -> !cited(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = cited(ctx);
                    if (options.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    BattlePosition position = ctx.choosePosition(m);
                    boolean deck = m.zone() == ZoneType.DECK;
                    chrysalises(ctx).forEach(ctx::sendToGraveyard);
                    ctx.specialSummon(m, ctx.controller(), position);
                    if (deck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Neo Space — "Elemental HERO Neos" and all Fusion Monsters that specifically list "Elemental HERO Neos" as a Fusion Material gain 500
        // ATK. Fusion Monsters that specifically list "Elemental HERO Neos" as a Fusion Material do not have to activate their effects during
        // the End Phase that shuffle them into the Extra Deck. (2e phrase : neosReturn)
        add(r, SimpleScript.of(42015635L, act().build(), EffectDefinition.builder("neo_space", CONTINUOUS).aura(
                new com.ygocraft.engine.effect.EffectParts.StatAura(Filters.faceUpMonster().and((ctx, c) -> Filters.hasName(c, NEOS) || neosFusion(c)), 500, 0)).build()));

        // Elemental HERO Aqua Neos — "Elemental HERO Neos" + "Neo-Spacian Aqua Dolphin". Must first be Special Summoned (from your Extra Deck) by
        // shuffling the above cards you control into the Deck. (You do not use "Polymerization".) Once per turn: You can discard 1 card;
        // destroy 1 random card in your opponent's hand. During the End Phase: Shuffle this card into the Extra Deck.
        r.register(neos(55171412L, "Neo-Spacian Aqua Dolphin", EffectDefinition.builder("aqua", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && !foe(ctx).hand().isEmpty()).cost(MfcScripts.discardOne())
                .resolve(ctx -> {
                    List<CardInstance> hand = foe(ctx).hand();
                    if (!hand.isEmpty()) ctx.destroyAnywhere(hand.get(ctx.randomIndex(hand.size())));
                }).build()));

        // Elemental HERO Flare Neos — "Elemental HERO Neos" + "Neo-Spacian Flare Scarab". Must first be Special Summoned (from your Extra Deck) by
        // shuffling the above cards you control into the Deck. (You do not use "Polymerization".) This card gains 400 ATK for each
        // Spell/Trap Card on the field. During the End Phase: Shuffle this card into the Extra Deck.
        r.register(neos(81566151L, "Neo-Spacian Flare Scarab", EffectDefinition.builder("flare", CONTINUOUS).scalingAura(Filters.self(),
                ctx -> 400 * (int) ctx.state().allCards().stream().filter(c -> Filters.spellTrapOnField().test(ctx, c)).count(), ctx -> 0).build()));

        // Elemental HERO Dark Neos — "Elemental HERO Neos" + "Neo-Spacian Dark Panther". Must first be Special Summoned (from your Extra Deck) by
        // shuffling the above cards you control into the Deck. (You do not use "Polymerization".) If this card is not already targeting a
        // monster with its effect: You can target 1 face-up Effect Monster on the field; while you control this face-up card, that
        // target's effect on the field is negated. During the End Phase: Shuffle this card into the Extra Deck.
        CardFilter effectMonster = Filters.faceUpMonster().and((ctx, c) -> ctx.isEffectMonster(c));
        r.register(neos(28677304L, "Neo-Spacian Dark Panther", EffectDefinition.builder("dark", IGNITION)
                .condition(ctx -> up(ctx.source()) && darkTarget(ctx) == null)
                .target(Targeting.exactly(1, effectMonster))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (!up(self) || !ctx.isStillValidTarget(t) || !t.isFaceUp() || darkTarget(ctx) != null) return;
                    ctx.setCardCounter(self, "dark_target", t.uid + 1);
                    ctx.setCardCounter(self, "dark_incarnation", t.incarnation());
                    int stay = self.incarnation(), life = t.incarnation(), owner = ctx.controller();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.uid == t.uid && c.incarnation() == life
                            && up(self) && self.incarnation() == stay && self.controller() == owner, Integer.MAX_VALUE);
                }).build()));
    }

    /** Monstre lié à cette carte (voir {@link PotdScriptsB#link}), toujours le même sur le Terrain, sinon null. */
    static CardInstance linked(EffectContext ctx) {
        int link = ctx.cardCounter(ctx.source(), "linked");
        CardInstance m = link == 0 ? null : ctx.state().card(link - 1);
        return m != null && m.zone() == ZoneType.MONSTER_ZONE && ctx.cardCounter(m, "linked_by") == ctx.source().uid + 1 ? m : null;
    }
}
