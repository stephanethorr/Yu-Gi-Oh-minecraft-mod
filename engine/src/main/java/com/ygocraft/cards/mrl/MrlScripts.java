package com.ygocraft.cards.mrl;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Spell Ruler / Magic Ruler (MRL). Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 *
 * <p>Lot A : Terrains d'Attribut (Gaia Power…), Ookazi, Upstart Goblin, Mystical Space Typhoon, Giant Trunade,
 * Final Destiny, monstres « recruteurs » (Mystic Tomato, Shining Angel, Giant Rat, Mother Grizzly,
 * Flying Kamakiri #1).</p>
 *
 * <p>Lot B : Équipements qui reviennent sur le Deck ou infligent des dommages (Axe of Despair, Black Pendant, Horn of
 * Light, Malevolent Nuzzler, Horn of the Unicorn, Megamorph), Jeu-Rapide / Piège de stats (Rush Recklessly, The Reliable
 * Guardian, Snake Fang), Eternal Rest, Chorus of Sanctuary, Messenger of Peace, Eatgaboon, House of Adhesive Tape, monstres
 * à stats variables (Maha Vailo, Flash Assailant, Boar Soldier), recherches à l'Invocation (Senju of the Thousand Hands,
 * Sonic Bird), Karate Man, Giant Germ, Nimble Momonga, UFO Turtle.</p>
 */
public final class MrlScripts {
    private MrlScripts() {}

    /** IDs des cartes à effet de MRL déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchB(r);
    }

    static void registerBatchA(CardScriptRegistry r) {
        // --- Terrains : « All <Attribut> monsters gain 500 ATK and lose 400 DEF. » --------------------------------
        add(r, attributeField(56594520L, Attribute.EARTH));   // Gaia Power
        add(r, attributeField(82999629L, Attribute.WATER));   // Umiiruka
        add(r, attributeField(19384334L, Attribute.FIRE));    // Molten Destruction
        add(r, attributeField(45778932L, Attribute.WIND));    // Rising Air Current
        add(r, attributeField(81777047L, Attribute.LIGHT));   // Luminous Spark
        add(r, attributeField(18161786L, Attribute.DARK));    // Mystic Plasma Zone

        // Ookazi : Inflict 800 damage to your opponent.
        add(r, spell(19523799L, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.inflictDamage(ctx.opponent(), 800)));
        // Upstart Goblin : Draw 1 card, then your opponent gains 1000 LP.
        add(r, spell(70368879L, ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty(), Targeting.NONE, ctx -> {
            ctx.draw(ctx.controller(), 1);
            ctx.gainLifePoints(ctx.opponent(), 1000);
        }));
        // Mystical Space Typhoon : Target 1 Spell/Trap on the field; destroy that target. (Magie Jeu-Rapide)
        add(r, SimpleScript.of(5318639L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.notSelf())))
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
        // Giant Trunade : Return all Spell and Trap Cards on the field to the hand. (pas elle-même : elle se résout)
        add(r, spell(42703248L, ctx -> allSpellTraps(ctx).stream().anyMatch(c -> c != ctx.source()), Targeting.NONE,
                ctx -> allSpellTraps(ctx).stream().filter(c -> c != ctx.source()).forEach(ctx::returnToHand)));
        // Final Destiny : Discard 5 cards from your hand. Destroy all cards on the field.
        add(r, SimpleScript.of(18591904L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", MrlScripts::otherCardsInHand, 5,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .threatensTraps((ctx, p) -> allSpellTraps(ctx).stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> {
                    List<CardInstance> all = new ArrayList<>(ctx.state().monstersOnField());
                    all.addAll(allSpellTraps(ctx));
                    all.stream().filter(c -> c != ctx.source()).forEach(ctx::destroy);
                }).build()));

        // --- « When this card is destroyed by battle and sent to the GY: You can Special Summon 1 <Attribut> monster
        //       with 1500 or less ATK from your Deck, in face-up Attack Position. » ----------------------------------
        add(r, recruiter(83011277L, Attribute.DARK));    // Mystic Tomato
        add(r, recruiter(95956346L, Attribute.LIGHT));   // Shining Angel
        add(r, recruiter(97017120L, Attribute.EARTH));   // Giant Rat
        add(r, recruiter(57839750L, Attribute.WATER));   // Mother Grizzly
        add(r, recruiter(84834865L, Attribute.WIND));    // Flying Kamakiri #1
    }


    /** Lot B (voir l'en-tête). Textes : version actuelle (celle affichée par le mod quand elle diffère, voir CARD_FIDELITY). */
    static void registerBatchB(CardScriptRegistry r) {
        add(r, recruiter(60806437L, Attribute.FIRE));    // UFO Turtle

        // --- Équipements -----------------------------------------------------------------------------------------------
        // Black Pendant : +500 ATK. If this card is sent from the field to the GY: Inflict 500 damage to your opponent.
        add(r, new SimpleScript(65169794L, List.of(equipActivation(500, 0),
                EffectDefinition.builder("leave", EffectType.TRIGGER).when(MrlScripts::sentFromFieldToGraveyard)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build())));
        // Malevolent Nuzzler : +700 ATK. If sent from the field to the GY: You can pay 500 LP; place it on top of your Deck.
        add(r, backToDeckTop(99597615L, 700, 0, payLp(500)));
        // Horn of Light : +800 DEF. If sent from the field to the GY: You can pay 500 LP; place it on top of your Deck.
        add(r, backToDeckTop(38552107L, 0, 800, payLp(500)));
        // Axe of Despair : +1000 ATK. If sent from the field to the GY: You can Tribute 1 monster; place it on top of your Deck.
        add(r, backToDeckTop(40619825L, 1000, 0, EffectParts.Cost.choose("ygocraft.select.tribute",
                ctx -> ctx.state().player(ctx.controller()).monsters(), 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))));
        // Horn of the Unicorn : +700 ATK/DEF. If sent from the field to the GY: Place it on top of your Deck (obligatoire).
        add(r, new SimpleScript(64047146L, List.of(equipActivation(700, 700),
                EffectDefinition.builder("return", EffectType.TRIGGER).when(MrlScripts::sentFromFieldToGraveyard)
                        .resolve(MrlScripts::toDeckTopIfInGraveyard).build())));
        // Megamorph : while your LP < opponent's, the equipped monster's ATK becomes double its original ATK ; while
        // your LP > opponent's, half its original ATK.
        add(r, new SimpleScript(22046459L, List.of(equipActivation(0, 0),
                EffectDefinition.builder("morph", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), MrlScripts::megamorphDelta, ctx -> 0).build())));

        // --- Jeu-Rapide / Piège : modifications jusqu'à la fin du tour (activables pendant la Damage Step) ----------------
        // Rush Recklessly : Target 1 face-up monster on the field; it gains 700 ATK until the end of this turn.
        add(r, untilEndOfTurn(70046172L, 700, 0));
        // The Reliable Guardian : Target 1 face-up monster on the field; it gains 700 DEF until the end of this turn.
        add(r, untilEndOfTurn(16430187L, 0, 700));
        // Snake Fang : Target 1 face-up monster on the field; it loses 500 DEF until the end of this turn.
        add(r, untilEndOfTurn(596051L, 0, -500));

        // --- Magies ------------------------------------------------------------------------------------------------------
        // Eternal Rest : Destroy all monsters equipped with an Equip Card.
        add(r, spell(95051344L, ctx -> !equippedMonsters(ctx).isEmpty(), Targeting.NONE,
                ctx -> equippedMonsters(ctx).forEach(ctx::destroy)));
        // Chorus of Sanctuary (Terrain) : All Defense Position monsters gain 500 DEF.
        add(r, new SimpleScript(81380218L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("aura", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.faceUpMonster().and(Filters.defensePosition()), 0, 500)).build())));
        // Messenger of Peace (Continue) : Monsters with 1500 or more ATK cannot declare an attack. Once per turn, during
        // your Standby Phase, pay 100 LP or destroy this card.
        add(r, new SimpleScript(44656491L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("peace", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK,
                                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && ctx.effectiveAtk(c) >= 1500).build(),
                EffectDefinition.builder("upkeep", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField()) return;
                            boolean canPay = ctx.state().player(ctx.controller()).lifePoints() >= 100;
                            if (canPay && ctx.chooseOption(ctx.controller(), "ygocraft.select.messenger_upkeep",
                                    List.of("ygocraft.option.pay_100_lp", "ygocraft.option.destroy_this")) == 0)
                                ctx.payLifePoints(100);
                            else ctx.destroy(ctx.source());
                        }).build())));

        // --- Pièges « Trap Hole » inversés --------------------------------------------------------------------------------
        // Eatgaboon : When your opponent Normal or Flip Summons a monster with 500 or less ATK: Target it; destroy it.
        add(r, summonHole(42578427L, true));
        // House of Adhesive Tape : … with 500 or less DEF …
        add(r, summonHole(15083728L, false));

        // --- Monstres --------------------------------------------------------------------------------------------------
        // Maha Vailo : gains 500 ATK for each Equip Card equipped to this card.
        add(r, SimpleScript.of(93013676L, EffectDefinition.builder("vailo", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> 500 * (int) allSpellTraps(ctx).stream()
                        .filter(c -> ctx.equippedMonster(c) == ctx.source()).count(), ctx -> 0).build()));
        // Flash Assailant : loses 400 ATK and DEF for each card in your hand.
        add(r, SimpleScript.of(96890582L, EffectDefinition.builder("assailant", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> -400 * ctx.state().player(ctx.controller()).hand().size(),
                        ctx -> -400 * ctx.state().player(ctx.controller()).hand().size()).build()));
        // Boar Soldier : If this card is Normal Summoned: Destroy it. While your opponent controls a monster, this card
        // loses 1000 ATK.
        add(r, new SimpleScript(21340051L, List.of(
                EffectDefinition.builder("boar", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.destroy(ctx.source()); }).build(),
                EffectDefinition.builder("weak", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> ctx.state().player(ctx.opponent()).monsters().isEmpty() ? 0 : -1000,
                                ctx -> 0).build())));
        // Senju of the Thousand Hands : If this card is Normal or Flip Summoned: You can add 1 Ritual Monster from your
        // Deck to your hand.
        add(r, summonSearch(23401839L, c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL));
        // Sonic Bird : If this card is Normal or Flip Summoned: You can add 1 Ritual Spell from your Deck to your hand.
        add(r, summonSearch(57617178L, c -> c.data.isSpell() && c.data.spellType() == SpellType.RITUAL));
        // Karate Man : Once per turn: You can make this card's original ATK become double its original ATK, until the
        // End Phase. Destroy this card during the End Phase if you used this effect.
        add(r, SimpleScript.of(23289281L, EffectDefinition.builder("karate", EffectType.IGNITION).oncePerTurn()
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() != ZoneType.MONSTER_ZONE || !me.isFaceUp()) return;
                    ctx.modifyStatsUntil(me, me.data.monster().atk(), 0, EffectContext.Until.END_OF_TURN);
                    ctx.destroyAtEndPhaseOfTurn(me, ctx.state().turnNumber());
                }).build()));
        // Giant Germ : If this card is destroyed by battle and sent to the GY: Inflict 500 damage to your opponent, then
        // you can Special Summon any number of "Giant Germ" from your Deck in Attack Position.
        add(r, swarm(95178994L, BattlePosition.FACE_UP_ATTACK, ctx -> ctx.inflictDamage(ctx.opponent(), 500)));
        // Nimble Momonga : … Gain 1000 LP, then you can Special Summon any number of "Nimble Momonga" from your Deck in
        // face-down Defense Position.
        add(r, swarm(22567609L, BattlePosition.FACE_DOWN_DEFENSE, ctx -> ctx.gainLifePoints(ctx.controller(), 1000)));
    }

    // =============================================================================================== aides

    private static SimpleScript attributeField(long id, Attribute attribute) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("aura", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.faceUpMonster().and(Filters.attribute(attribute)), 500, -400)).build()));
    }

    /** Recruteur : déclencheur optionnel quand il est détruit au combat et envoyé au Cimetière. */
    static SimpleScript recruiter(long id, Attribute attribute) {
        return SimpleScript.of(id, EffectDefinition.builder("recruit", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !recruits(ctx, attribute).isEmpty()   // « and sent to the GY »
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> options = recruits(ctx, attribute);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static List<CardInstance> recruits(EffectContext ctx, Attribute attribute) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().attribute() == attribute)
                .filter(c -> c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500)
                .filter(ctx::canBeSpecialSummoned).toList();
    }

    private static List<CardInstance> otherCardsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList();
    }

    private static List<CardInstance> allSpellTraps(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(0).spellTraps());
        out.addAll(ctx.state().player(1).spellTraps());
        return out;
    }

    /** Activation d'une Magie d'Équipement : cible 1 monstre face recto, s'équipe et donne le bonus. */
    private static EffectDefinition equipActivation(int atk, int def) {
        return EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
                }).build();
    }

    /** Équipement « If this card is sent from the field to the GY: You can [coût]; place this card on top of your Deck. » */
    private static SimpleScript backToDeckTop(long id, int atk, int def, EffectParts.Cost cost) {
        return new SimpleScript(id, List.of(equipActivation(atk, def),
                EffectDefinition.builder("return", EffectType.TRIGGER).optional().cost(cost)
                        .when(MrlScripts::sentFromFieldToGraveyard)
                        .resolve(MrlScripts::toDeckTopIfInGraveyard).build()));
    }

    private static void toDeckTopIfInGraveyard(EffectContext ctx) {
        if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.sendToDeckTop(ctx.source());
    }

    private static EffectParts.Cost payLp(int amount) {
        return EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= amount, ctx -> ctx.payLifePoints(amount));
    }

    /** Megamorph : écart entre l'ATK « devenue » (double / moitié de l'ATK d'origine) et l'ATK d'origine. */
    private static int megamorphDelta(EffectContext ctx) {
        CardInstance m = ctx.equippedMonster(ctx.source());
        if (m == null || !m.data.isMonster()) return 0;
        int original = Math.max(0, m.data.monster().atk());
        int mine = ctx.state().player(ctx.controller()).lifePoints(), theirs = ctx.state().player(ctx.opponent()).lifePoints();
        if (mine < theirs) return original;
        if (mine > theirs) return original / 2 - original;
        return 0;
    }

    /** « Target 1 face-up monster on the field; it gains/loses X until the end of this turn. » */
    private static SimpleScript untilEndOfTurn(long id, int atk, int def) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, atk, def, EffectContext.Until.END_OF_TURN);
                }).build());
    }

    /** Monstres sur le Terrain équipés d'au moins une carte d'Équipement. */
    private static List<CardInstance> equippedMonsters(EffectContext ctx) {
        return allSpellTraps(ctx).stream().map(ctx::equippedMonster)
                .filter(m -> m != null && m.zone() == ZoneType.MONSTER_ZONE).distinct().toList();
    }

    /** Eatgaboon (ATK ≤ 500) / House of Adhesive Tape (DEF ≤ 500) : « When your opponent Normal or Flip Summons … ». */
    private static SimpleScript summonHole(long id, boolean byAtk) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !weakSummoned(ctx, byAtk).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> weakSummoned(ctx, byAtk).contains(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());
    }

    private static List<CardInstance> weakSummoned(EffectContext ctx, boolean byAtk) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents()) {
            if (e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                    && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP)) {
                CardInstance c = ctx.state().card(s.uid());
                if (c == null || c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) continue;
                if ((byAtk ? ctx.effectiveAtk(c) : ctx.effectiveDef(c)) <= 500) out.add(c);
            }
        }
        return out;
    }

    /** « If this card is Normal or Flip Summoned: You can add 1 … from your Deck to your hand. » */
    private static SimpleScript summonSearch(long id, java.util.function.Predicate<CardInstance> wanted) {
        return SimpleScript.of(id, EffectDefinition.builder("search", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP))
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(wanted))
                .resolve(ctx -> {
                    List<CardInstance> options = ctx.state().player(ctx.controller()).deck().stream().filter(wanted).toList();
                    List<CardInstance> chosen = ctx.select("ygocraft.select.search_deck", options, 1, 1);
                    if (chosen.isEmpty()) return;
                    ctx.returnToHand(chosen.getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    /**
     * Giant Germ / Nimble Momonga : déclencheur obligatoire quand il est détruit au combat et envoyé au Cimetière ;
     * {@code first} s'applique, puis on peut Invoquer Spécialement autant d'exemplaires du Deck que voulu. Le choix est
     * demandé avant toute modification (règle de {@link EffectContext#select}) ; l'ordre des effets reste celui du texte.
     */
    private static SimpleScript swarm(long id, BattlePosition position, EffectParts.Resolution first) {
        return SimpleScript.of(id, EffectDefinition.builder("swarm", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    List<CardInstance> copies = ctx.state().player(ctx.controller()).deck().stream()
                            .filter(c -> c.data.id() == id).filter(ctx::canBeSpecialSummoned).toList();
                    int room = freeMonsterZones(ctx);
                    List<CardInstance> chosen = room == 0 || copies.isEmpty() ? List.of()
                            : ctx.select("ygocraft.select.special_summon_any", copies, 0, Math.min(room, copies.size()));
                    first.resolve(ctx);
                    for (CardInstance c : chosen) ctx.specialSummon(c, ctx.controller(), position);
                    if (!chosen.isEmpty()) ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static int freeMonsterZones(EffectContext ctx) {
        int n = 0;
        var p = ctx.state().player(ctx.controller());
        for (int i = 0; i < 5; i++) if (p.monsterZone(i) == null) n++;
        return n;
    }

    /** « If this card is sent from the field to the GY » */
    private static boolean sentFromFieldToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                && m.to() == ZoneType.GRAVEYARD;
    }

    /** Début de la Standby Phase du joueur {@code player}, cette carte étant face recto sur le Terrain. */
    private static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY
                && ctx.state().turnPlayer() == player && ctx.source().zone().isOnField() && ctx.source().isFaceUp();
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
