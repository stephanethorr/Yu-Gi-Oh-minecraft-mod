package com.ygocraft.cards.ioc;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.ioc.IocScripts.add;
import static com.ygocraft.cards.ioc.IocScripts.spell;
import static com.ygocraft.cards.ioc.IocScripts.tributeCost;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * IOC, lot E (24h-6) : Magies — continues (Heart of the Underdog, Stumbling, Yellow Luster Shield, D.D. Borderline, Recycle,
 * Soul Absorption), équipement (Fuhma Shuriken), normales, Jeu-Rapide et Rituel.
 */
public final class IocScriptsE {
    private IocScriptsE() {}

    public static final CardData LAMB_TOKEN = CardData.monster(60764582L, "Lamb Token", new MonsterData(MonsterFrame.NORMAL,
            java.util.Set.of(), Attribute.EARTH, MonsterRace.BEAST, 1, 0, 0), "");
    public static final CardData ARMY_ANT_TOKEN = CardData.monster(22493812L, "Army Ant Token", new MonsterData(MonsterFrame.NORMAL,
            java.util.Set.of(), Attribute.EARTH, MonsterRace.INSECT, 4, 500, 1200), "");

    static void register(CardScriptRegistry r) {
        continuous(r);
        normal(r);
    }

    // ================================================================================================ continues

    private static void continuous(CardScriptRegistry r) {
        // Heart of the Underdog — During your Draw Phase, when you draw a Normal Monster(s): You can reveal it; draw 1 more card.
        add(r, new SimpleScript(35762283L, List.of(act().build(),
                EffectDefinition.builder("underdog", EffectType.TRIGGER).drawsCards().optional()
                        .when((ctx, e) -> onField(ctx.source()) && e instanceof DuelEvent.CardDrawn c && c.player() == ctx.controller()
                                && ctx.state().turnPlayer() == ctx.controller() && !ctx.drawnByEffect(c) && normalMonster(ctx.state().card(c.uid())))
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> {
                            CardInstance drawn = ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.CardDrawn)
                                    .map(e -> ctx.state().card(((DuelEvent.CardDrawn) e).uid())).filter(c -> c != null && normalMonster(c)).findFirst().orElse(null);
                            if (drawn != null) ctx.reveal(drawn);
                            ctx.draw(ctx.controller(), 1);
                        }).build())));

        // Stumbling — Any monster that is Normal Summoned, Flip Summoned or Special Summoned is changed to Defense Position.
        add(r, new SimpleScript(34646691L, List.of(act().build(),
                EffectDefinition.builder("stumble", EffectType.TRIGGER).eitherPlayer()
                        .when((ctx, e) -> onField(ctx.source()) && e instanceof DuelEvent.Summoned s && ctx.state().card(s.uid()) != null)
                        .resolve(ctx -> ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.Summoned)
                                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                                .filter(m -> m != null && m.zone() == ZoneType.MONSTER_ZONE && m.position() == BattlePosition.FACE_UP_ATTACK)
                                .forEach(m -> ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE))).build())));

        // Yellow Luster Shield — Increase the DEF of all monsters on your side of the field by 300 points.
        add(r, new SimpleScript(4542651L, List.of(act().build(),
                EffectDefinition.builder("aura", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.faceUpMonster().and(Filters.controlledByYou()), 0, 300)).build())));

        // D.D. Borderline — When there are no Spell Cards in your Graveyard, neither player can conduct their Battle Phase.
        add(r, new SimpleScript(60912752L, List.of(act().build(),
                EffectDefinition.builder("border", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_BATTLE_PHASE,
                        (ctx, c) -> ctx.state().player(c.controller()).graveyard().stream().noneMatch(g -> g.data.isSpell())).build())));

        // Recycle — During your Standby Phase, by paying 300 Life Points, select 1 non-Monster Card in your Graveyard and
        // return it to the bottom of your Deck.
        add(r, new SimpleScript(96316857L, List.of(act().build(),
                EffectDefinition.builder("recycle", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> onField(ctx.source()) && e instanceof DuelEvent.PhaseChanged p
                                && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller())
                        .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 300 && !nonMonsters(ctx).isEmpty(),
                                ctx -> ctx.payLifePoints(300)))
                        .resolve(ctx -> {
                            List<CardInstance> options = nonMonsters(ctx);
                            if (!options.isEmpty()) ctx.sendToDeckBottom(ctx.select("ygocraft.select.return_deck_bottom_card", options, 1, 1).getFirst());
                        }).build())));

        // Soul Absorption — If a card(s) is banished: Gain 500 LP for each.
        add(r, new SimpleScript(68073522L, List.of(act().build(),
                EffectDefinition.builder("absorb", EffectType.TRIGGER).eitherPlayer().recoversLp(EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> onField(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.BANISHED)
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 500 * Math.max(1, (int) ctx.recentEvents().stream()
                                .filter(e -> e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.BANISHED).count()))).build())));

        // Fuhma Shuriken — Equip only to a "Ninja" monster. It gains 700 ATK. When this card is sent from the field to the
        // Graveyard: Inflict 700 damage to your opponent.
        add(r, new SimpleScript(9373534L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, ninja()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 700, 0);
                        }).build(),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(ninja()),
                EffectDefinition.builder("shuriken", EffectType.TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && m.from() == ZoneType.SPELL_TRAP_ZONE)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 700)).build())));
    }

    // ================================================================================================ normales / Jeu-Rapide / Rituel

    private static void normal(CardScriptRegistry r) {
        // Wild Nature's Release — Target 1 Beast or Beast-Warrior-Type monster; it gains ATK equal to its current DEF until
        // the End Phase. During the End Phase, destroy it.
        add(r, spell(61166988L, Condition.ALWAYS, Targeting.exactly(1, Filters.faceUpMonster()
                        .and((ctx, c) -> ctx.race(c) == MonsterRace.BEAST || ctx.race(c) == MonsterRace.BEAST_WARRIOR)),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.modifyStatsUntil(t, ctx.effectiveDef(t), 0, EffectContext.Until.END_OF_TURN);
                    ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber());
                }).threatensMonsters("activate", MonsterThreat.TARGETED_MONSTER));

        // Ojama Delta Hurricane!! — You can only activate this card while "Ojama Green", "Ojama Yellow" and "Ojama Black" are
        // face-up on your side of the field. Destroy all cards on your opponent's side of the field.
        add(r, SimpleScript.of(8251996L, act()
                .condition(ctx -> hasAllOjamas(ctx) && !opponentCards(ctx).isEmpty()).threatensMonsters()
                .threatensTraps((ctx, p) -> p == ctx.opponent()).destroysSpellTraps(ctx -> hasAllOjamas(ctx))
                .resolve(ctx -> opponentCards(ctx).forEach(ctx::destroy)).build()));

        // Chaos End — You can only activate this card if 7 or more of your cards are currently removed from play. Destroy all
        // Monster Cards on the field.
        add(r, spell(61044390L, ctx -> ctx.state().player(ctx.controller()).banished().size() >= 7 && !ctx.state().monstersOnField().isEmpty(),
                Targeting.NONE, ctx -> ctx.state().monstersOnField().forEach(ctx::destroy))
                .threatensMonsters("activate", MonsterThreat.ANY_MONSTER));

        // Chaos Greed — You can only activate this card if 4 or more of your cards are currently removed from play and there
        // are no cards in your Graveyard. Draw 2 cards from your Deck.
        add(r, spell(97439308L, ctx -> ctx.state().player(ctx.controller()).banished().size() >= 4
                        && ctx.state().player(ctx.controller()).graveyard().isEmpty() && ctx.state().player(ctx.controller()).deck().size() >= 2,
                Targeting.NONE, ctx -> ctx.draw(ctx.controller(), 2)).drawsCards("activate"));

        // D.D. Designator — Declare 1 card name. Look at your opponent's hand, and if they have the declared card in their
        // hand, remove that 1 card from play. If they do not, remove 1 random card in your hand from play.
        add(r, SimpleScript.of(33423043L, act().cost(MfcScripts.declareName(EffectParts.Cost.NONE))
                .condition(ctx -> !ctx.allCardNames().isEmpty())
                .resolve(ctx -> {
                    String name = ctx.allCardNames().get(ctx.costValue()).name();
                    List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                    ctx.selectRevealed("ygocraft.select.look_hand", hand, 0, 1);        // la main adverse est montrée
                    CardInstance hit = hand.stream().filter(c -> c.data.name().equals(name)).findFirst().orElse(null);
                    if (hit != null) { ctx.banish(hit); return; }
                    List<CardInstance> mine = ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList();
                    if (!mine.isEmpty()) ctx.banish(mine.get(ctx.randomIndex(mine.size())));
                }).build()));

        // Primal Seed — If "Black Luster Soldier - Envoy of the Beginning" or "Chaos Emperor Dragon - Envoy of the End" is on
        // the field: Target 2 of your banished cards; add both those targets to your hand.
        add(r, spell(23701465L, ctx -> ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp()
                        && (c.data.name().equals("Black Luster Soldier - Envoy of the Beginning")
                        || c.data.name().equals("Chaos Emperor Dragon - Envoy of the End"))),
                Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller()),
                ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::returnToHand)));

        // Thunder Crash — Destroy all monsters you control, and if you do, inflict 300 damage to your opponent for each monster destroyed.
        add(r, spell(69196160L, ctx -> !ctx.state().player(ctx.controller()).monsters().isEmpty(), Targeting.NONE, ctx -> {
            int n = 0;
            for (CardInstance m : List.copyOf(ctx.state().player(ctx.controller()).monsters())) if (ctx.destroy(m)) n++;
            if (n > 0) ctx.inflictDamage(ctx.opponent(), 300 * n);
        }).threatensMonsters("activate", MonsterThreat.ANY_MONSTER).inflictsDamage("activate", EffectParts.DamageThreat.OPPONENT));

        // Dimension Distortion — You can only activate this card if there are no cards in your Graveyard. Select 1 removed
        // from play monster and Special Summon it on your side of the field.
        add(r, spell(95194279L, ctx -> ctx.state().player(ctx.controller()).graveyard().isEmpty() && !banishedMonsters(ctx, ctx.controller()).isEmpty(),
                Targeting.NONE, ctx -> {
                    List<CardInstance> options = banishedMonsters(ctx, ctx.controller());
                    if (options.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon_banished", options, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).specialSummons("activate"));

        // Gryphon's Feather Duster — Destroy all Spell and Trap Cards on your side of the field. Increase your Life Points by
        // the number of destroyed cards x 500 points.
        add(r, SimpleScript.of(34370473L, act().recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .condition(ctx -> !myBackrow(ctx).isEmpty()).destroysSpellTraps(ctx -> !myBackrow(ctx).isEmpty())
                .resolve(ctx -> {
                    int n = 0;
                    for (CardInstance c : myBackrow(ctx)) if (ctx.destroy(c)) n++;
                    if (n > 0) ctx.gainLifePoints(ctx.controller(), 500 * n);
                }).build()));

        // Stray Lambs — Special Summon 2 "Lamb Tokens" (Beast/EARTH/Level 1/ATK 0/DEF 0) in Defense Position. You cannot
        // Summon other monsters the turn you activate this card (but you can Set).
        add(r, spell(60764581L, ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && freeZones(ctx.state().player(ctx.controller())) >= 2,
                Targeting.NONE, ctx -> {
                    if (freeZones(ctx.state().player(ctx.controller())) < 2) return;
                    ctx.specialSummonToken(LAMB_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                    ctx.specialSummonToken(LAMB_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON, (c2, c) -> false);
                }).specialSummons("activate"));

        // Smashing Ground — Destroy the 1 face-up monster your opponent controls that has the highest DEF (your choice, if tied).
        add(r, spell(97169186L, ctx -> !opponentFaceUp(ctx).isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> faceUp = opponentFaceUp(ctx);
            if (faceUp.isEmpty()) return;
            int highest = faceUp.stream().mapToInt(ctx::effectiveDef).max().orElseThrow();
            List<CardInstance> tied = faceUp.stream().filter(c -> ctx.effectiveDef(c) == highest).toList();
            ctx.destroy(tied.size() == 1 ? tied.getFirst() : ctx.select("ygocraft.select.destroy", tied, 1, 1).getFirst());
        }).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));

        // Dimension Fusion — Pay 2000 Life Points. Both players Special Summon as many of their removed from play monsters as possible.
        add(r, SimpleScript.of(23557835L, act().specialSummons()
                .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 2000, ctx -> ctx.payLifePoints(2000)))
                .resolve(ctx -> {
                    List<CardInstance> chosen = new java.util.ArrayList<>();
                    for (int p : new int[]{ctx.controller(), ctx.opponent()}) {        // chacun choisit les siens s'il manque de zones
                        var side = ctx.state().player(p);
                        List<CardInstance> options = banishedMonsters(ctx, p);
                        int n = Math.min(options.size(), (int) java.util.stream.IntStream.range(0, 5).filter(side::monsterZoneUsable).count());
                        if (n > 0) chosen.addAll(ctx.select(p, "ygocraft.select.special_summon", options, n, n));
                    }
                    List<BattlePosition> pos = chosen.stream().map(m -> ctx.choosePosition(m.owner, m)).toList();
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), chosen.get(i).owner, pos.get(i));
                }).build()));

        // Salvage — Target 2 WATER monsters with 1500 or less ATK in your Graveyard; add those targets to your hand.
        add(r, spell(96947648L, Condition.ALWAYS, Targeting.exactly(2, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and(Filters.attribute(Attribute.WATER)).and((ctx, c) -> c.data.monster().atk() <= 1500)),
                ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::returnToHand)));

        // Ultra Evolution Pill — Tribute 1 Reptile monster; Special Summon 1 Dinosaur monster from your hand.
        add(r, SimpleScript.of(22431243L, act().specialSummons()
                .cost(tributeCost((ctx, c) -> c.isFaceUp() && ctx.race(c) == MonsterRace.REPTILE))
                .condition(ctx -> !dinosaursInHand(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = dinosaursInHand(ctx);
                    if (options.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.summon_from_hand", options, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));

        // Multiplication of Ants — Tribute 1 Insect-Type Monster on your side of the field. Special Summon 2 "Army Ant Tokens"
        // (Insect/EARTH/Level 4/ATK 500/DEF 1200). The tokens cannot be used as a Tribute for a Tribute Summon.
        add(r, SimpleScript.of(22493811L, act().specialSummons()
                .cost(tributeCost((ctx, c) -> c.isFaceUp() && ctx.race(c) == MonsterRace.INSECT))
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().size() <= 4)
                .resolve(ctx -> {
                    for (int i = 0; i < 2; i++) {
                        List<CardInstance> before = ctx.state().player(ctx.controller()).monsters();
                        if (!ctx.specialSummonToken(ARMY_ANT_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                        for (CardInstance t : ctx.state().player(ctx.controller()).monsters()) if (!before.contains(t)) ctx.forbidTribute(t, true);
                    }
                }).build()));

        // Jade Insect Whistle — Your opponent selects 1 Insect-Type Monster from their Deck. After shuffling the Deck, place
        // the card on top of the Deck.
        add(r, spell(95214051L, ctx -> !insectsInDeck(ctx).isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> insects = insectsInDeck(ctx);
            if (insects.isEmpty()) return;
            CardInstance pick = ctx.select(ctx.opponent(), "ygocraft.select.top_of_deck", insects, 1, 1).getFirst();
            ctx.shuffleDeck(ctx.opponent());
            ctx.sendToDeckTop(pick);
        }));

        // Reload (Jeu-Rapide) — Add all cards in your hand to your Deck and shuffle it. Then draw the same number of cards.
        add(r, spell(22589918L, ctx -> !ctx.state().player(ctx.controller()).hand().isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.controller()).hand());
            if (hand.isEmpty()) return;
            hand.forEach(ctx::sendToDeckTop);
            ctx.shuffleDeck(ctx.controller());
            ctx.draw(ctx.controller(), hand.size());
        }).drawsCards("activate"));

        // Dedication through Light and Darkness (Jeu-Rapide) — Tribute 1 "Dark Magician"; Special Summon 1 "Dark Magician of
        // Chaos" from your hand, Deck, or Graveyard.
        add(r, SimpleScript.of(69542930L, act().specialSummons()
                .cost(tributeCost((ctx, c) -> c.isFaceUp() && c.data.name().equals("Dark Magician")))
                .condition(ctx -> !chaosMagicians(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = chaosMagicians(ctx);
                    if (options.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon_any", options, 1, 1).getFirst();
                    boolean fromDeck = m.zone() == ZoneType.DECK;
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Earth Chant (Rituel) — This card can be used to Ritual Summon any EARTH Ritual Monster. You must also Tribute monsters
        // from your hand or field whose total Levels exactly equal the Level of the Ritual Monster you Ritual Summon.
        add(r, MrlScripts.ritualSpell(59820352L, d -> d.monster().attribute() == Attribute.EARTH, true));
    }

    // ================================================================================================ aides

    private static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", CARD_ACTIVATION); }

    private static boolean onField(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp(); }

    private static boolean normalMonster(CardInstance c) {
        return c != null && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.NORMAL;
    }

    private static EffectParts.CardFilter ninja() {
        return Filters.faceUpMonster().and((ctx, c) -> Filters.isArchetype(c, "Ninja"));
    }

    private static List<CardInstance> nonMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> !c.data.isMonster()).toList();
    }

    private static boolean hasAllOjamas(EffectContext ctx) {
        for (String n : new String[]{"Ojama Green", "Ojama Yellow", "Ojama Black"})
            if (ctx.state().player(ctx.controller()).monsters().stream().noneMatch(c -> c.isFaceUp() && c.data.name().equals(n))) return false;
        return true;
    }

    private static List<CardInstance> opponentCards(EffectContext ctx) {
        PlayerState p = ctx.state().player(ctx.opponent());
        List<CardInstance> all = new ArrayList<>(p.monsters());
        all.addAll(p.spellTraps());
        return all;
    }

    private static List<CardInstance> myBackrow(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream().filter(c -> c != ctx.source()).toList();
    }

    private static List<CardInstance> banishedMonsters(EffectContext ctx, int owner) {
        return ctx.state().player(owner).banished().stream().filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> opponentFaceUp(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
    }

    private static int freeZones(PlayerState p) { return 5 - p.monsters().size(); }

    private static List<CardInstance> dinosaursInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DINOSAUR && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> insectsInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.INSECT).toList();
    }

    private static List<CardInstance> chaosMagicians(EffectContext ctx) {
        PlayerState p = ctx.state().player(ctx.controller());
        List<CardInstance> all = new ArrayList<>(p.hand());
        all.addAll(p.deck());
        all.addAll(p.graveyard());
        return all.stream().filter(c -> c.data.name().equals("Dark Magician of Chaos") && ctx.canBeSpecialSummoned(c)).toList();
    }
}
