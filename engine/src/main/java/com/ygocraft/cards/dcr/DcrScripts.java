package com.ygocraft.cards.dcr;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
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
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Dark Crisis (DCR). Mêmes règles que les autres extensions : une carte n'est scriptée que si TOUT son texte
 * est géré, avec le vocabulaire de {@code docs/CARD_FIDELITY.md}. Liste de travail : {@code docs/worklists/dcr.md} (avec,
 * pour chaque carte, le lien du script de référence EDOPro, lu pour les cas limites, jamais copié).
 *
 * <p>Lot A (24g-2) — 13 Magies : Precious Cards from Beyond (Continue) ; Butterfly Dagger - Elma, Shooting Star Bow -
 * Ceal, Gravity Axe - Grarl, Wicked-Breaking Flamberge - Baou, Rod of Silence - Kay'est, Twin Swords of Flashing Light -
 * Tryce, Rod of the Mind's Eye, Cestus of Dagla (Équipement) ; Fairy of the Spring, Token Thanksgiving, Spell
 * Reproduction, Dragged Down into the Grave (Normales). Les autres Magies passent en 24g-2-bis.</p>
 *
 * <p>Lot A' (24g-2-bis) — les 4 Magies Rituelles avec Shinato, King of a Higher Plane, Legendary Flame Lord et Dark
 * Master - Zorc ; Mustering of the Dark Scorpions, Archfiend's Oath. Les 5 dernières Magies sans monstre passent en
 * 24g-2-ter.</p>
 *
 * <p>24g-2-ter — Morale Boost, Non-Spellcasting Area, Different Dimension Gate (Continues) ; Cost Down, Final Countdown
 * (Normales).</p>
 *
 * <p>Lot B (24g-3) — 8 Pièges : Final Attack Orders (Continu) ; Sakuretsu Armor, Ray of Hope, Really Eternal Rest,
 * Altar for Tribute, Arsenal Robber, Interdimensional Matter Transporter, Frozen Soul (Normaux). Les autres passent en
 * 24g-3-bis ; Battle-Scarred va avec les Archfiends.</p>
 *
 * <p>24g-3-bis — les autres Pièges : Skill Drain (Continu) ; Ojama Trio, Staunch Defender, Dark Scorpion Combination,
 * Dice Re-Roll, Archfiend's Roar (Normaux) ; Spell Vanishing, Judgment of Anubis (Contre-Pièges).</p>
 */
public final class DcrScripts {
    private DcrScripts() {}

    /** IDs des cartes à effet de DCR déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchABis(r);
        registerBatchATer(r);
        registerBatchB(r);
        registerBatchBBis(r);
        registerBatchC(r);
        registerBatchD(r);
        DcrScriptsE.register(r);
        DcrScriptsF.register(r);
        DcrScriptsG.register(r);
        DcrScriptsH.register(r);
    }

    static void registerBatchA(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Magie Continue

        // Precious Cards from Beyond — When you Tribute Summon a monster using 2 or more Tributes: Draw 2 cards.
        // (Une Pose par Sacrifice n'est pas une Invocation par Sacrifice.)
        add(r, new SimpleScript(68304813L, List.of(activate(),
                EffectDefinition.builder("draw", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.Summoned s
                                && s.type() == SummonType.TRIBUTE && s.player() == ctx.controller()
                                && ctx.state().card(s.uid()) != null && ctx.tributesForSummon(ctx.state().card(s.uid())) >= 2)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build())));

        // ------------------------------------------------------------------ Magies d'Équipement

        // Butterfly Dagger - Elma — The equipped monster gains 300 ATK. When this card is destroyed and sent to the
        // Graveyard while equipped: You can return this card to the hand. (Pas quand elle est détruite parce que le
        // monstre a quitté le Terrain : référence EDOPro.)
        add(r, new SimpleScript(69243953L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!faceUpOnField(ctx.source()) || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 300, 0);
                            remember(ctx, t);
                        }).build(),
                followEquip(),
                EffectDefinition.builder("return", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.SPELL_TRAP_ZONE && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source())
                                && remembered(ctx) != null)
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build())));

        // Shooting Star Bow - Ceal — The equipped monster loses 1000 ATK, but it can attack your opponent directly.
        add(r, new SimpleScript(95638658L, List.of(equip(Filters.faceUpMonster(), -1000, 0, null),
                equippedRule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY))));

        // Gravity Axe - Grarl — The equipped monster gains 500 ATK. Monsters your opponent controls cannot change their
        // battle positions. (Ni changement manuel ni Invocation Flip : référence EDOPro.)
        add(r, new SimpleScript(32022366L, List.of(equip(Filters.faceUpMonster(), 500, 0, null),
                EffectDefinition.builder("gravity", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_CHANGE_POSITION,
                                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()).build())));

        // Wicked-Breaking Flamberge - Baou — Send 1 card from your hand to the GY, then target 1 monster on the field; equip
        // this card to that target. It gains 500 ATK. Negate the effects of opponent's monsters destroyed by battle with
        // the equipped monster.
        add(r, new SimpleScript(68427465L, List.of(equip(Filters.faceUpMonster(), 500, 0, sendOneFromHand()),
                equippedRule("baou", RestrictionKind.NEGATE_BATTLE_VICTIMS))));

        // Rod of Silence - Kay'est — The equipped monster gains 500 DEF. Negate other Spell effects that target the equipped
        // monster, and if you do, destroy that Spell Card. (Annulation et destruction faites par le moteur.)
        add(r, new SimpleScript(95515060L, List.of(equip(Filters.faceUpMonster(), 0, 500, null),
                equippedRule("silence", RestrictionKind.NEGATE_TARGETING_SPELLS))));

        // Twin Swords of Flashing Light - Tryce — Send 1 card from your hand to the Graveyard; equip this card to a monster.
        // It loses 500 ATK, but it can make a second attack during each Battle Phase.
        add(r, new SimpleScript(21900719L, List.of(equip(Filters.faceUpMonster(), -500, 0, sendOneFromHand()),
                equippedRule("twice", RestrictionKind.SECOND_ATTACK))));

        // Rod of the Mind's Eye — If a monster equipped with this card inflicts Battle Damage to your opponent, the damage
        // becomes 1000 points. (Règle BATTLE_DAMAGE_DEALT_IS_1000 : dommages ramenés ou portés à 1000.)
        add(r, new SimpleScript(94793422L, List.of(equip(Filters.faceUpMonster(), 0, 0, null),
                equippedRule("mind", RestrictionKind.BATTLE_DAMAGE_DEALT_IS_1000))));

        // Cestus of Dagla — Equip only to a Fairy-Type monster. It gains 500 ATK. If it inflicts battle damage to your
        // opponent: Gain LP equal to the damage inflicted. (Détruite par la règle si le monstre n'est plus une Elfe.)
        add(r, new SimpleScript(28106077L, List.of(equip(Filters.faceUpMonster().and(Filters.race(MonsterRace.FAIRY)), 500, 0, null),
                EffectDefinition.builder("fairy_only", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m == null || ctx.race(m) == MonsterRace.FAIRY;
                        }).build(),
                EffectDefinition.builder("gain", EffectType.TRIGGER).recoversLp(EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.BattleDamage b
                                && b.player() == ctx.opponent() && ctx.equippedMonster(ctx.source()) != null
                                && b.sourceUid() == ctx.equippedMonster(ctx.source()).uid)
                        .resolve(ctx -> ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.BattleDamage b
                                        && b.player() == ctx.opponent())
                                .mapToInt(e -> ((DuelEvent.BattleDamage) e).amount()).findFirst()
                                .ifPresent(n -> ctx.gainLifePoints(ctx.controller(), n))).build())));

        // ------------------------------------------------------------------ Magies Normales

        // Fairy of the Spring — Target 1 Equip Spell Card in your Graveyard; add that target to your hand. That Equip Spell
        // Card cannot be activated this turn.
        add(r, SimpleScript.of(20188127L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> c.data.isSpell() && c.data.spellType() == SpellType.EQUIP)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.returnToHand(t);
                    if (t.zone() == ZoneType.HAND) ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, (c2, c) -> c == t);
                }).build()));

        // Token Thanksgiving — Destroy all tokens on the field. Increase your Life Points by the number of tokens destroyed
        // x 800 points.
        add(r, SimpleScript.of(57182235L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .condition(ctx -> !tokens(ctx).isEmpty())
                .resolve(ctx -> {
                    int n = 0;
                    for (CardInstance t : tokens(ctx)) if (ctx.destroy(t)) n++;
                    if (n > 0) ctx.gainLifePoints(ctx.controller(), n * 800);
                }).build())
                .threatensMonsters("activate", (ctx, below) -> !tokens(ctx).isEmpty()));

        // Spell Reproduction — Send 2 Spells from your hand to the GY, then target 1 Spell in your GY; add it to your hand.
        // (Cible choisie après le coût, comme EDOPro : une Magie envoyée par le coût peut être ciblée ; il faut déjà une Magie
        // au Cimetière pour activer la carte.)
        add(r, SimpleScript.of(29228529L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.spell_to_send",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c != ctx.source() && c.data.isSpell()).toList(), 2,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> c.data.isSpell()))
                        .chosenAfterCost())
                .resolve(ctx -> { if (!ctx.targets().isEmpty() && ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); })
                .build()));

        // Dragged Down into the Grave — Both players reveal their hands, each chooses 1 card from their opponent's hand,
        // then you discard the chosen cards from both players' hands, then both players draw 1 card. (Activable si les deux
        // mains ont une carte ; vous choisissez d'abord.)
        add(r, SimpleScript.of(16435215L, EffectDefinition.builder("activate", CARD_ACTIVATION).makesDiscard()
                .condition(ctx -> ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> c != ctx.source())
                        && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> mine = ctx.state().player(ctx.controller()).hand();
                    List<CardInstance> theirs = ctx.state().player(ctx.opponent()).hand();
                    List<CardInstance> chosen = new java.util.ArrayList<>();
                    if (!theirs.isEmpty())
                        chosen.addAll(ctx.selectRevealed(ctx.controller(), "ygocraft.select.dragged_down", theirs, 1, 1));
                    if (!mine.isEmpty())
                        chosen.addAll(ctx.selectRevealed(ctx.opponent(), "ygocraft.select.dragged_down", mine, 1, 1));
                    for (CardInstance c : chosen) if (c.zone() == ZoneType.HAND) ctx.discard(c);
                    ctx.then();
                    ctx.draw(ctx.controller(), 1);
                    ctx.draw(ctx.opponent(), 1);
                }).build()));
    }

    static final long DON_ZALOOG = 76922029L;

    static void registerBatchABis(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Magies Rituelles et Monstres Rituels
        // « This card can only be Ritual Summoned with … » : règle du moteur (Monstre Rituel = procédure obligatoire).

        // Shinato's Ark — This card is used to Ritual Summon "Shinato, King of a Higher Plane". You must also Tribute
        // monsters whose total Levels equal 8 or more from the field or your hand.
        add(r, MrlScripts.ritualSpell(60365591L, 86327225L));
        // Incandescent Ordeal — This card is used to Ritual Summon "Legendary Flame Lord". You must also Tribute monsters
        // whose total Levels equal 7 or more from the field or your hand.
        add(r, MrlScripts.ritualSpell(33031674L, 60258960L));
        // Contract with the Dark Master — This card is used to Ritual Summon "Dark Master - Zorc". You must also Tribute
        // monsters from your hand or field whose total Levels equal 8 or more.
        add(r, MrlScripts.ritualSpell(96420087L, 97642679L));
        // Contract with the Abyss — This card can be used to Ritual Summon any DARK Ritual Monster. You must also Tribute
        // monsters from your hand or field whose total Levels exactly equal the Level of the Ritual Monster you Ritual Summon.
        add(r, MrlScripts.ritualSpell(69035382L, m -> m.monster().attribute() == Attribute.DARK, true));

        // Shinato, King of a Higher Plane — […] When this card destroys a Defense Position monster and sends it to the
        // Graveyard as a result of battle, inflict damage to your opponent's Life Points equal to the original ATK of the
        // destroyed monster. (Déclencheur obligatoire ; ATK d'origine = ATK imprimée, retenue à l'activation.)
        add(r, SimpleScript.of(86327225L, EffectDefinition.builder("shinato", EffectType.TRIGGER)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUpOnField(ctx.source())
                        && shinatoVictim(ctx, ctx.state().card(d.uid())))
                .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> {
                    for (DuelEvent e : ctx.recentEvents())
                        if (e instanceof DuelEvent.CardDestroyed d && d.byBattle() && shinatoVictim(ctx, ctx.state().card(d.uid()))) {
                            ctx.setCardCounter(ctx.source(), "shinato_damage", Math.max(0, ctx.state().card(d.uid()).data.monster().atk()));
                            return;
                        }
                }))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.cardCounter(ctx.source(), "shinato_damage"))).build()));

        // Legendary Flame Lord — […] Each time you or your opponent activates 1 Spell Card, put 1 Spell Counter on this
        // card. Remove 3 Spell Counters from this card to destroy all monsters on the field except this card.
        // (Compteur placé quand la Magie se résout, comme les cartes de MFC ; effet d'Ignition, référence EDOPro.)
        add(r, new SimpleScript(60258960L, List.of(MfcScripts.spellCounterCharger(),
                EffectDefinition.builder("flame", EffectType.IGNITION)
                        .threatensMonsters((ctx, below) -> !othersOnField(ctx).isEmpty())
                        .cost(MfcScripts.removeOwnCounters(3))
                        .condition(ctx -> !othersOnField(ctx).isEmpty())
                        .resolve(ctx -> othersOnField(ctx).forEach(ctx::destroy)).build())));

        // Dark Master - Zorc — You can Ritual Summon this card with "Contract with the Dark Master". Once per turn: You can
        // roll a six-sided die, then destroy all monsters your opponent controls if you roll 1 or 2, destroy 1 monster your
        // opponent controls if you roll 3, 4 or 5, or destroy all monsters you control if you roll 6. (Le monstre détruit
        // sur 3-5 est choisi après le lancer, sans cibler.)
        add(r, SimpleScript.of(97642679L, EffectDefinition.builder("zorc", EffectType.IGNITION).oncePerTurn()
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .resolve(ctx -> {
                    int die = ctx.rollDie();
                    List<CardInstance> theirs = ctx.state().player(ctx.opponent()).monsters();
                    if (die <= 2) theirs.forEach(ctx::destroy);
                    else if (die <= 5) ctx.andThen(c2 -> {
                        List<CardInstance> now = c2.state().player(c2.opponent()).monsters();
                        if (!now.isEmpty()) c2.destroy(c2.select("ygocraft.select.destroy", now, 1, 1).getFirst());
                    });
                    else ctx.state().player(ctx.controller()).monsters().forEach(ctx::destroy);
                }).build()));

        // ------------------------------------------------------------------ Magie Normale

        // Mustering of the Dark Scorpions — If you control a face-up "Don Zaloog": You can Special Summon any number of
        // "Dark Scorpion" monsters from your hand, but only 1 copy of each. (Don Zaloog compte comme « Dark Scorpion » :
        // référence EDOPro ; chacun face recto, position au choix.)
        add(r, SimpleScript.of(68191243L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && m.data.id() == DON_ZALOOG)
                        && monsterRoom(ctx) > 0 && !scorpionsInHand(ctx, List.of()).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> chosen = new java.util.ArrayList<>();
                    int room = monsterRoom(ctx);
                    while (chosen.size() < room) {
                        List<CardInstance> left = scorpionsInHand(ctx, chosen);
                        if (left.isEmpty()) break;
                        List<CardInstance> pick = ctx.select("ygocraft.select.special_summon", left, chosen.isEmpty() ? 1 : 0, 1);
                        if (pick.isEmpty()) break;
                        chosen.addAll(pick);
                    }
                    List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();   // choix avant d'Invoquer
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                }).build()));

        // ------------------------------------------------------------------ Magie Continue

        // Archfiend's Oath — Once per turn: You can pay 500 Life Points, then declare 1 card name; excavate the top card of
        // your Deck, and if it is the declared card, add it to your hand. Otherwise, send it to the Graveyard. (Nom déclaré
        // à l'activation, comme EDOPro.)
        add(r, new SimpleScript(22796548L, List.of(activate(),
                EffectDefinition.builder("oath", EffectType.IGNITION).oncePerTurn()
                        .cost(com.ygocraft.cards.mfc.MfcScripts.declareName(EffectParts.Cost.of(
                                ctx -> ctx.state().player(ctx.controller()).lifePoints() > 500, ctx -> ctx.payLifePoints(500))))
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty() && !ctx.allCardNames().isEmpty())
                        .resolve(ctx -> {
                            List<com.ygocraft.engine.card.CardData> all = ctx.allCardNames();
                            List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                            if (all.isEmpty() || deck.isEmpty()) return;
                            String name = all.get(ctx.costValue()).name();
                            CardInstance top = deck.getFirst();
                            ctx.reveal(top);
                            if (top.data.name().equals(name)) ctx.returnToHand(top);
                            else ctx.sendToGraveyard(top);
                        }).build())));
    }

    static void registerBatchATer(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Magies Continues

        // Morale Boost — Each time a player equips an Equip Spell Card, increase the Life Points of the controller of that
        // Equip Spell Card by 1000 points. Each time an Equip Spell Card is removed from the field, the controller of that
        // Equip Spell Card takes 1000 points of damage. (Déclencheurs obligatoires, référence EDOPro : déplacer un Équipement
        // l'équipe aussi ; seule une Magie d'Équipement qui équipait un monstre compte en partant ; 1000 par joueur concerné
        // et par événement, même si plusieurs Équipements partent ensemble.)
        add(r, new SimpleScript(93671934L, List.of(activate(),
                EffectDefinition.builder("morale_lp", EffectType.TRIGGER)
                        .recoversLp((ctx, p) -> (ctx.cardCounter(ctx.source(), "morale_lp") >> p & 1) == 1)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && equipper(ctx, e) >= 0)
                        .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS,
                                ctx -> ctx.setCardCounter(ctx.source(), "morale_lp", playersOf(ctx, DcrScripts::equipper))))
                        .resolve(ctx -> {
                            for (int p = 0; p < 2; p++)
                                if ((ctx.cardCounter(ctx.source(), "morale_lp") >> p & 1) == 1) ctx.gainLifePoints(p, 1000);
                        }).build(),
                EffectDefinition.builder("morale_damage", EffectType.TRIGGER)
                        .inflictsDamage((ctx, p) -> (ctx.cardCounter(ctx.source(), "morale_damage") >> p & 1) == 1)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && unequipped(ctx, e) >= 0)
                        .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS,
                                ctx -> ctx.setCardCounter(ctx.source(), "morale_damage", playersOf(ctx, DcrScripts::unequipped))))
                        .resolve(ctx -> {
                            for (int p = 0; p < 2; p++)
                                if ((ctx.cardCounter(ctx.source(), "morale_damage") >> p & 1) == 1) ctx.inflictDamage(p, 1000);
                        }).build())));

        // Non-Spellcasting Area — All face-up monsters, except for Effect Monsters, are unaffected by other Spell effects.
        // (Bonus des Magies d'Équipement et de Terrain compris.)
        add(r, new SimpleScript(20065549L, List.of(activate(),
                EffectDefinition.builder("area", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.UNAFFECTED_BY_SPELLS, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                                && c.isFaceUp() && !ctx.isEffectMonster(c)).build())));

        // Different Dimension Gate — Activate this card by targeting 1 monster on each side of the field; banish those
        // targets. When this card is destroyed and sent to the Graveyard: Return those banished monsters to the field in the
        // same battle positions they were in. (Chez le joueur qui les contrôlait ; sans zone libre, au Cimetière ; un monstre
        // qui a quitté les bannis entre-temps ne revient pas. Retour sans chaîne, comme EDOPro : EVENT_TO_GRAVE continu.)
        add(r, new SimpleScript(56460688L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .condition(ctx -> !ctx.state().player(ctx.controller()).monsters().isEmpty()
                                && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .target(Targeting.exactly(2, Filters.monsterOnField()).withSetRule((ctx, chosen) ->
                                chosen.stream().anyMatch(c -> c.controller() == ctx.controller())
                                        && chosen.stream().anyMatch(c -> c.controller() == ctx.opponent())))
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            for (int i = 0; i < 2; i++) {
                                CardInstance t = ctx.target(i);
                                if (!ctx.isStillValidTarget(t)) continue;
                                int pos = t.position().ordinal(), was = t.controller();
                                ctx.banish(t);
                                if (t.zone() != ZoneType.BANISHED) continue;
                                ctx.setCardCounter(ctx.source(), "gate_uid_" + i, t.uid + 1);
                                ctx.setCardCounter(ctx.source(), "gate_inc_" + i, t.incarnation() + 1);
                                ctx.setCardCounter(ctx.source(), "gate_pos_" + i, pos + 1);
                                ctx.setCardCounter(ctx.source(), "gate_ctl_" + i, was + 1);
                            }
                        }).build(),
                EffectDefinition.builder("return", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.SPELL_TRAP_ZONE
                            && m.to() == ZoneType.GRAVEYARD && ctx.source().zone() == ZoneType.GRAVEYARD
                            && ctx.destroyedOnFieldThisTurn(ctx.source()))) return;
                    for (int i : gateBanished(ctx))
                        ctx.returnToField(ctx.state().card(ctx.previousCardCounter(ctx.source(), "gate_uid_" + i) - 1),
                                ctx.previousCardCounter(ctx.source(), "gate_ctl_" + i) - 1,
                                BattlePosition.values()[ctx.previousCardCounter(ctx.source(), "gate_pos_" + i) - 1]);
                })).build())));

        // ------------------------------------------------------------------ Magies Normales

        // Cost Down — Discard 1 card; for the rest of this turn, reduce the Levels of all monsters in your hand by 2 (even
        // after they are Summoned). (Aussi les monstres ajoutés à la main ensuite ; gardé par ceux Invoqués depuis la main
        // ce tour-ci, perdu s'ils quittent le Terrain ou passent face verso : référence EDOPro.)
        add(r, SimpleScript.of(23265313L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(MfcScripts.discardOne())
                .resolve(ctx -> {
                    int turn = ctx.state().turnNumber();
                    java.util.Set<String> before = new java.util.HashSet<>();      // déjà sur le Terrain : non concernés
                    for (CardInstance m : ctx.state().player(ctx.controller()).monsters()) before.add(m.uid + ":" + m.incarnation());
                    ctx.restrictThisTurn(RestrictionKind.LEVEL_MINUS_TWO, (c2, c) -> c.data.isMonster() && c.controller() == c2.controller()
                            && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.MONSTER_ZONE && c2.arrivedFrom(c) == ZoneType.HAND
                                    && c.turnPlaced() == turn && !before.contains(c.uid + ":" + c.incarnation())));
                }).build()));

        // Final Countdown — Pay 2000 Life Points. After 20 turns have passed (counting the turn you activate this card as the
        // 1st turn), you win the Duel. (À la fin du 20e tour, même si la carte a quitté le Cimetière ensuite.)
        add(r, SimpleScript.of(95308449L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 2000, ctx -> ctx.payLifePoints(2000)))
                .resolve(ctx -> {
                    int winner = ctx.controller();
                    ctx.atEndOfTurn(ctx.state().turnNumber() + 20 - 1, c2 -> c2.decideDuel(winner, "final_countdown"));
                }).build()));
    }

    static void registerBatchB(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Piège Continu

        // Final Attack Orders — All face-up monsters on the field are changed to Attack Position and their battle positions
        // cannot be changed. (Ni changement de position ni Invocation Flip : référence EDOPro, comme Gravity Axe - Grarl.)
        add(r, new SimpleScript(52503575L, List.of(activate(),
                EffectDefinition.builder("orders", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.FORCED_ATTACK, Filters.faceUpMonster()).build(),
                EffectDefinition.builder("frozen", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_CHANGE_POSITION, Filters.monsterOnField()).build())));

        // ------------------------------------------------------------------ Pièges Normaux

        // Sakuretsu Armor — When an opponent's monster declares an attack: Target the attacking monster; destroy that target.
        add(r, SimpleScript.of(56120475L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysTargets()
                .threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                .condition(com.ygocraft.cards.lon.LonScripts::opponentDeclaredAttack)
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Ray of Hope — Add 2 LIGHT monsters from your Graveyard to your Deck and shuffle it. (Les 2 monstres sont ciblés :
        // référence EDOPro.)
        add(r, SimpleScript.of(82529174L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(2, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and(Filters.attribute(Attribute.LIGHT))))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList()
                        .forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))).build()));

        // Really Eternal Rest — Destroy all monsters equipped with an Equip Card(s).
        add(r, SimpleScript.of(28121403L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .threatensMonsters((ctx, below) -> !equippedMonsters(ctx).isEmpty())
                .condition(ctx -> !equippedMonsters(ctx).isEmpty())
                .resolve(ctx -> equippedMonsters(ctx).forEach(ctx::destroy)).build()));

        // Altar for Tribute — Select 1 monster on your side of the field and send it to the Graveyard. Increase your Life
        // Points by an amount equal to the original ATK of the monster. (Envoi = coût, ATK imprimée : référence EDOPro.)
        add(r, SimpleScript.of(21070956L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .cost(EffectParts.Cost.choose("ygocraft.select.monster_to_send",
                        ctx -> ctx.state().player(ctx.controller()).monsters(), 1, (ctx, chosen) -> chosen.forEach(m -> {
                            ctx.setCardCounter(ctx.source(), "altar_lp", Math.max(0, m.data.monster().atk()));
                            ctx.sendToGraveyard(m);
                        })))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), ctx.cardCounter(ctx.source(), "altar_lp"))).build()));

        // Arsenal Robber — Your opponent selects 1 Equip Spell Card from his/her Deck and sends it to the Graveyard.
        add(r, SimpleScript.of(55348096L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> equips = ctx.state().player(ctx.opponent()).deck().stream().filter(DcrScripts::isEquipSpell).toList();
                    if (!equips.isEmpty())
                        ctx.selectRevealed(ctx.opponent(), "ygocraft.select.equip_to_send", equips, 1, 1).forEach(ctx::sendToGraveyard);
                }).build()));

        // Interdimensional Matter Transporter — Target 1 face-up monster you control; banish that target until the End
        // Phase. (Il revient dans la même position chez vous ; sans zone libre, au Cimetière. Activée pendant l'End Phase :
        // à la fin de celle-ci, EDOPro : EVENT_PHASE + PHASE_END.)
        add(r, SimpleScript.of(36261276L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || t.controller() != ctx.controller()) return;
                    BattlePosition pos = t.position();
                    int player = t.controller();
                    ctx.banish(t);
                    if (t.zone() != ZoneType.BANISHED) return;
                    int inc = t.incarnation();
                    ctx.atEndPhase(c2 -> { if (t.zone() == ZoneType.BANISHED && t.incarnation() == inc) c2.returnToField(t, player, pos); });
                }).build()));

        // Frozen Soul — You can only activate this card when your Life Points are at least 2000 lower than your opponent's.
        // Skip your opponent's next Battle Phase.
        add(r, SimpleScript.of(57069605L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).lifePoints() + 2000 <= ctx.state().player(ctx.opponent()).lifePoints())
                .resolve(ctx -> ctx.skipNextPhase(ctx.opponent(), com.ygocraft.engine.phase.Phase.BATTLE)).build()));
    }

    /** Jeton Ojama (Bête / LUMIÈRE / Niveau 2 / ATK 0 / DEF 1000). */
    public static final com.ygocraft.engine.card.CardData OJAMA_TOKEN = com.ygocraft.engine.card.CardData.monster(29843092L, "Ojama Token",
            new com.ygocraft.engine.card.MonsterData(com.ygocraft.engine.card.MonsterFrame.NORMAL, java.util.Set.of(), Attribute.LIGHT,
                    MonsterRace.BEAST, 2, 0, 1000), "");

    static void registerBatchBBis(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Piège Continu

        // Skill Drain — Activate by paying 1000 LP. Negate the effects of all face-up monsters while they are face-up on the
        // field (but their effects can still be activated). (Règle NEGATE_MONSTER_EFFECTS du moteur : un effet activé est
        // annulé à la résolution si le monstre est encore face recto sur le Terrain.)
        add(r, new SimpleScript(82732705L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).cost(payLp(1000)).build(),
                EffectDefinition.builder("drain", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.NEGATE_MONSTER_EFFECTS, (ctx, c) -> false).build())));

        // ------------------------------------------------------------------ Pièges Normaux

        // Ojama Trio — Special Summon 3 "Ojama Tokens" (Beast-Type/LIGHT/Level 2/ATK 0/DEF 1000) to your opponent's field in
        // Defense Position. They cannot be Tributed for a Tribute Summon, and each time 1 is destroyed, its controller takes
        // 300 damage. (3 zones libres adverses exigées ; les 300 vont au joueur qui contrôlait le Jeton : référence EDOPro.)
        add(r, SimpleScript.of(29843091L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> freeZones(ctx.state().player(ctx.opponent())) >= 3)
                .resolve(ctx -> {
                    int opp = ctx.opponent();
                    if (freeZones(ctx.state().player(opp)) < 3) return;
                    for (int i = 0; i < 3; i++) {
                        List<CardInstance> before = ctx.state().player(opp).monsters();
                        if (!ctx.specialSummonToken(OJAMA_TOKEN, opp, BattlePosition.FACE_UP_DEFENSE)) return;
                        for (CardInstance t : ctx.state().player(opp).monsters()) {
                            if (before.contains(t)) continue;
                            ctx.forbidTribute(t, true);
                            ctx.whenDestroyed(t, c2 -> c2.inflictDamage(c2.controllerWhenItLeftTheField(c2.target(0)), 300));
                        }
                    }
                }).build()));

        // Staunch Defender — You can only activate this card when your opponent declares an attack. Select 1 face-up monster
        // on your side of the field. During this turn, your opponent can only designate the selected monster as an attack
        // target and your opponent must attack the selected monster with all face-up monsters. (Le monstre est ciblé :
        // référence EDOPro ; l'attaque déjà déclarée garde sa cible.)
        add(r, SimpleScript.of(92854392L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(com.ygocraft.cards.lon.LonScripts::opponentDeclaredAttack)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || t.controller() != ctx.controller()) return;
                    int inc = t.incarnation(), opp = ctx.opponent();
                    ctx.restrictThisTurn(RestrictionKind.MUST_BE_ATTACKED, (c2, c) -> c == t && c.incarnation() == inc);
                    ctx.restrictThisTurn(RestrictionKind.MUST_ATTACK, (c2, c) -> c.controller() == opp && c.isFaceUp());
                }).build()));

        // Dark Scorpion Combination — You can only activate this card when there are "Don Zaloog", "Cliff the Trap Remover",
        // "Dark Scorpion - Chick the Yellow", "Dark Scorpion - Gorg the Strong", and "Dark Scorpion - Meanae the Thorn"
        // face-up on your side of the field. During this turn, any of these 5 cards can attack your opponent's Life Points
        // directly. In that case, the Battle Damage inflicted to your opponent by each of those cards becomes 400 points.
        add(r, SimpleScript.of(20858318L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> scorpionFive(ctx).size() == SCORPION_FIVE.size())
                .resolve(ctx -> {
                    for (CardInstance m : scorpionFive(ctx)) {
                        int inc = m.incarnation();
                        EffectParts.CardFilter it = (c2, c) -> c == m && c.incarnation() == inc;
                        ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, it);
                        ctx.restrictThisTurn(RestrictionKind.DIRECT_ATTACK_DAMAGE_IS_400, it);
                    }
                }).build()));

        // Dice Re-Roll — One time, during the rest of this turn, if either player(s) rolls a die (or dice), you can have the
        // player(s) re-roll. (You can only gain this effect once per turn.)
        add(r, SimpleScript.of(83241722L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(EffectContext::allowDiceRerollThisTurn).build()));

        // Archfiend's Roar — Pay 500 Life Points, then target 1 "Archfiend" monster in your Graveyard; Special Summon that
        // target. It cannot be Tributed. Destroy it during the End Phase of this turn. (« Archfiend » : nom qui le contient, ou
        // « always treated as an "Archfiend" card » : Summoned Skull, Lesser Fiend…)
        add(r, SimpleScript.of(56246017L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons().cost(payLp(500))
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> Filters.isArchetype(c, "Archfiend") && ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                    ctx.forbidTribute(t, false);
                    ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber());
                }).build()));

        // ------------------------------------------------------------------ Contre-Pièges

        // Spell Vanishing — Discard 2 cards from your hand. Negate the activation of a Spell Card and destroy it. Also, look
        // at your opponent's hand and Deck and if you find any Spell Cards of the same name as the destroyed Spell Card, send
        // all of them to the Graveyard. (Main et Deck adverses montrés, puis mélangés : référence EDOPro.)
        add(r, SimpleScript.of(29735721L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> spellActivationBelow(ctx) && !handAndDeck(ctx, ctx.opponent()).isEmpty())
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", DcrScripts::otherCardsInHand, 2,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    String name = ctx.respondingTo().source().data.name();
                    int opp = ctx.opponent();
                    List<CardInstance> seen = handAndDeck(ctx, opp);
                    // regarder avant d'annuler : une question n'est posée qu'avant toute modification du Duel
                    if (!seen.isEmpty()) ctx.selectRevealed(ctx.controller(), "ygocraft.select.look_at", seen, 0, 1);
                    ctx.negateActivation(ctx.respondingTo());
                    seen.stream().filter(c -> c.data.isSpell() && c.data.name().equals(name)).toList().forEach(ctx::sendToGraveyard);
                    ctx.shuffleDeck(opp);
                }).build()));

        // Judgment of Anubis — When your opponent activates a Spell Card that would destroy a Spell/Trap Card(s) on the field:
        // Discard 1 card; negate the activation, and if you do, destroy it, then you can destroy 1 face-up monster your
        // opponent controls, and if you do that, inflict damage to your opponent equal to the destroyed monster's ATK on the
        // field. (Magies déclarées « destroysSpellTraps » : Mystical Space Typhoon, Heavy Storm, Burning Land…)
        add(r, SimpleScript.of(55256016L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return spellActivationBelow(ctx) && link.controller() == ctx.opponent() && ctx.destroysSpellTrapsOf(link);
                })
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", DcrScripts::otherCardsInHand, 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    ctx.negateActivation(ctx.respondingTo());
                    ctx.andThen(c2 -> {
                        List<CardInstance> mons = c2.state().player(c2.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
                        if (mons.isEmpty()) return;
                        List<CardInstance> pick = c2.select("ygocraft.select.anubis_destroy", mons, 0, 1);
                        if (pick.isEmpty()) return;
                        CardInstance m = pick.getFirst();
                        int atk = c2.effectiveAtk(m);
                        if (c2.destroy(m)) c2.inflictDamage(c2.opponent(), atk);
                    });
                }).build()));
    }

    /** 24g-4a — les 3 monstres FLIP, les 6 Guardians et Little-Winguard. */
    static void registerBatchC(CardScriptRegistry r) {
        // ------------------------------------------------------------------ monstres FLIP

        // Arsenal Summoner — FLIP: Add 1 "Guardian" card from your Deck to your hand, except "Celtic Guardian", "Winged
        // Dragon, Guardian of the Fortress #1", "Winged Dragon, Guardian of the Fortress #2", "Guardian of the Labyrinth",
        // or "The Reliable Guardian".
        add(r, SimpleScript.of(85489096L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> searchDeck(ctx, c -> c.data.name().contains("Guardian") && !NOT_GUARDIANS.contains(c.data.name()))).build()));
        // Des Feral Imp — FLIP: Target 1 card in your Graveyard; shuffle that target into the Deck.
        add(r, SimpleScript.of(81985784L, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.shuffleIntoDeckOf(ctx.target(0), ctx.target(0).owner); }).build()));
        // Iron Blacksmith Kotetsu — FLIP: Add 1 Equip Spell from your Deck to your hand.
        add(r, SimpleScript.of(73431236L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> searchDeck(ctx, DcrScripts::isEquipSpell)).build()));

        // ------------------------------------------------------------------ Guardians
        // « Cannot be Summoned unless you control a face-up … » : Invocation Normale, Flip ou Spéciale ; la Pose reste
        // permise (référence EDOPro : pas de EFFECT_CANNOT_MSET).

        // Guardian Elma — … "Butterfly Dagger - Elma". When this card is Normal or Special Summoned: You can target 1
        // appropriate Equip Spell Card in your Graveyard; equip that target to this card.
        add(r, new SimpleScript(74367458L, List.of(guardianCondition("Butterfly Dagger - Elma"),
                EffectDefinition.builder("equip", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != com.ygocraft.engine.summon.SummonType.FLIP)
                        .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> isEquipSpell(c) && ctx.canEquipTo(c, ctx.source())
                                        && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (faceUpOnField(ctx.source()) && ctx.isStillValidTarget(t)) ctx.equipWithoutActivating(t, ctx.source());
                        }).build())));
        // Guardian Ceal — … "Shooting Star Bow - Ceal". You can send 1 Equip Spell Card you control that is equipped to this
        // card to the Graveyard to target 1 monster your opponent controls; destroy that target.
        add(r, new SimpleScript(10755153L, List.of(guardianCondition("Shooting Star Bow - Ceal"),
                EffectDefinition.builder("ceal", EffectType.IGNITION).threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .cost(EffectParts.Cost.choose("ygocraft.select.send_equip_cost", DcrScripts::myEquipsOnSource, 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));
        // Guardian Grarl — … "Gravity Axe - Grarl". If this is the only card in your hand, you can Special Summon it (from
        // your hand).
        add(r, new SimpleScript(47150851L, List.of(guardianCondition("Gravity Axe - Grarl"),
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                        .handSpecialSummon((ctx, mats) -> mats.isEmpty() && ctx.state().player(ctx.controller()).hand().size() == 1).build())));
        // Guardian Baou — … "Wicked-Breaking Flamberge - Baou". When this card destroys an opponent's monster by battle and
        // sends it to the Graveyard: It gains 1000 ATK. Negate the effects of monsters destroyed by battle with this card.
        add(r, new SimpleScript(73544866L, List.of(guardianCondition("Wicked-Breaking Flamberge - Baou"),
                EffectDefinition.builder("negate", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.NEGATE_BATTLE_VICTIMS, Filters.self()).build(),
                EffectDefinition.builder("gain", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && battleVictimInGraveyard(ctx, ctx.state().card(d.uid())))
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.modifyStats(ctx.source(), 1000, 0); }).build())));
        // Guardian Kay'est — … "Rod of Silence - Kay'est". This card is unaffected by Spell effects and cannot be targeted
        // for attacks, but does not prevent your opponent from attacking you directly.
        add(r, new SimpleScript(9633505L, List.of(guardianCondition("Rod of Silence - Kay'est"),
                EffectDefinition.builder("spells", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_SPELLS, Filters.self()).build(),
                EffectDefinition.builder("untargetable", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED, Filters.self()).build())));
        // Guardian Tryce — … "Twin Swords of Flashing Light - Tryce". When this card is destroyed and sent to the Graveyard:
        // Special Summon the monster from the Graveyard that was used for its Tribute Summon.
        add(r, new SimpleScript(46037213L, List.of(guardianCondition("Twin Swords of Flashing Light - Tryce"),
                EffectDefinition.builder("revive", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()) && tryceTribute(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance t = tryceTribute(ctx);
                            if (t != null) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));   // face recto, au choix (EDOPro)
                        }).build())));

        // ------------------------------------------------------------------ autres

        // Little-Winguard — Once per turn, during your End Phase: You can change the battle position of this card.
        add(r, SimpleScript.of(90790253L, EffectDefinition.builder("position", EffectType.IGNITION).oncePerTurn()
                .ignitionDuring(com.ygocraft.engine.phase.Phase.END)
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (faceUpOnField(me)) ctx.changePosition(me, me.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                }).build()));
    }

    static final java.util.Set<String> NOT_GUARDIANS = java.util.Set.of("Celtic Guardian", "Winged Dragon, Guardian of the Fortress #1",
            "Winged Dragon, Guardian of the Fortress #2", "Guardian of the Labyrinth", "The Reliable Guardian");

    /**
     * « Cannot be Summoned unless you control a face-up … » (carte de ce nom, face recto sur votre Terrain). Par nom :
     * CardTextAuditTest rattache un identifiant au code qui le suit.
     */
    private static EffectDefinition guardianCondition(String equipName) {
        return EffectDefinition.builder("condition", EffectType.CONTINUOUS).restriction(RestrictionKind.SUMMON_REQUIRES,
                (ctx, c) -> ctx.state().allCards().stream().anyMatch(x -> x.data.name().equals(equipName) && x.isFaceUp()
                        && x.zone().isOnField() && x.controller() == ctx.controller())).build();
    }

    /** Ajoute 1 carte de votre Deck à votre main (si possible), puis mélange. */
    private static void searchDeck(EffectContext ctx, java.util.function.Predicate<CardInstance> filter) {
        List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(filter).toList();
        if (found.isEmpty()) return;
        ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
        ctx.shuffleDeck(ctx.controller());
    }

    /** Magies d'Équipement que vous contrôlez, équipées à cette carte (coût de Guardian Ceal). */
    private static List<CardInstance> myEquipsOnSource(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream()
                .filter(c -> c.isFaceUp() && isEquipSpell(c) && ctx.equippedMonster(c) == ctx.source()).toList();
    }

    /** Monstre adverse que cette carte a détruit au combat et qui est dans le Cimetière depuis ce combat. */
    private static boolean battleVictimInGraveyard(EffectContext ctx, CardInstance v) {
        return v != null && v.owner == ctx.opponent() && v.zone() == ZoneType.GRAVEYARD && ctx.battleDestructionPosition(v) != null
                && ctx.destroyedByBattleThisTurn(ctx.source()).contains(v);
    }

    /** Guardian Tryce : le monstre Sacrifié pour son Invocation Sacrifice, toujours dans le Cimetière. */
    private static CardInstance tryceTribute(EffectContext ctx) {
        for (CardInstance c : ctx.state().player(ctx.controller()).graveyard())
            if (c.data.isMonster() && ctx.tributedForSummonOf(c, ctx.source())) return c;
        return null;
    }

    /** 24g-4b-1 — Gyaku-Gire Panda, Blindly Loyal Goblin, Despair from the Dark, Fear from the Dark. */
    static void registerBatchD(CardScriptRegistry r) {
        // Gyaku-Gire Panda — Increase the ATK of this card by 500 points for each monster on your opponent's side of the
        // field. When this card attacks with an ATK that is higher than the DEF of your opponent's Defense Position monster,
        // inflict the difference as Battle Damage to your opponent's Life Points.
        add(r, new SimpleScript(9817927L, List.of(
                EffectDefinition.builder("atk", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 500 * ctx.state().player(ctx.opponent()).monsters().size(), ctx -> 0).build(),
                EffectDefinition.builder("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()).build())));
        // Blindly Loyal Goblin — As long as this card remains face-up on the field, control of this card cannot switch.
        add(r, SimpleScript.of(35215622L, EffectDefinition.builder("loyal", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CONTROL_LOCKED, Filters.self()).build()));
        // Despair from the Dark — If this card is sent from your hand or Deck to your GY by an opponent's card effect:
        // Special Summon this card.
        add(r, fromTheDark(71200730L));
        // Fear from the Dark — When this card is sent from your hand or Deck to your Graveyard by an opponent's card effect:
        // Special Summon this card.
        add(r, fromTheDark(34193084L));
    }

    /** « sent from your hand or Deck to your GY by an opponent's card effect: Special Summon this card » (obligatoire). */
    private static SimpleScript fromTheDark(long id) {
        return SimpleScript.of(id, EffectDefinition.builder("revive", EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid
                        && (s.from() == ZoneType.HAND || s.from() == ZoneType.DECK)
                        && s.byPlayer() != ctx.source().owner && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD)
                        ctx.specialSummon(ctx.source(), ctx.source().owner, ctx.choosePosition(ctx.source()));
                }).build());
    }

    // ------------------------------------------------------------------ aides

    private static EffectParts.Cost payLp(int amount) {
        return EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > amount, ctx -> ctx.payLifePoints(amount));
    }

    /** Zones de monstre libres et utilisables de ce joueur. */
    private static int freeZones(PlayerState ps) {
        int n = 0;
        for (int i = 0; i < PlayerState.MONSTER_ZONES; i++) if (ps.monsterZoneUsable(i) && ps.roomForMonster(-n)) n++;
        return n;
    }

    /** Les 5 cartes de Dark Scorpion Combination, par nom : CardTextAuditTest rattache un identifiant au code qui le suit. */
    static final List<String> SCORPION_FIVE = List.of("Don Zaloog", "Dark Scorpion - Cliff the Trap Remover",
            "Dark Scorpion - Chick the Yellow", "Dark Scorpion - Gorg the Strong", "Dark Scorpion - Meanae the Thorn");

    private static List<CardInstance> scorpionFive(EffectContext ctx) {
        List<CardInstance> out = new java.util.ArrayList<>();
        for (String name : SCORPION_FIVE)
            ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m.isFaceUp() && m.data.name().equals(name)).findFirst().ifPresent(out::add);
        return out;
    }

    /** Activation d'une carte Magie juste en dessous dans la chaîne. */
    private static boolean spellActivationBelow(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.effect().type() == CARD_ACTIVATION && link.source().data.isSpell();
    }

    private static List<CardInstance> otherCardsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList();
    }

    private static List<CardInstance> handAndDeck(EffectContext ctx, int player) {
        List<CardInstance> out = new java.util.ArrayList<>(ctx.state().player(player).hand());
        out.addAll(ctx.state().player(player).deck());
        return out;
    }

    /** Monstres sur le Terrain auxquels au moins une carte est équipée (Really Eternal Rest). */
    private static List<CardInstance> equippedMonsters(EffectContext ctx) {
        List<CardInstance> out = new java.util.ArrayList<>();
        for (CardInstance c : ctx.state().allCards())
            if (c.zone() == ZoneType.SPELL_TRAP_ZONE) {
                CardInstance m = ctx.equippedMonster(c);
                if (m != null && m.zone() == ZoneType.MONSTER_ZONE && !out.contains(m)) out.add(m);
            }
        return out;
    }

    /** Joueurs (masque de bits) concernés par les événements qui ont déclenché cet effet. */
    private static int playersOf(EffectContext ctx, java.util.function.ToIntBiFunction<EffectContext, DuelEvent> who) {
        int mask = 0;
        for (DuelEvent e : ctx.recentEvents()) { int p = who.applyAsInt(ctx, e); if (p >= 0) mask |= 1 << p; }
        return mask;
    }

    private static boolean isEquipSpell(CardInstance c) {
        return c != null && c.data.isSpell() && c.data.spellType() == SpellType.EQUIP;
    }

    /** Morale Boost : contrôleur de la Magie d'Équipement qui vient d'être équipée (ou déplacée), sinon -1. */
    private static int equipper(EffectContext ctx, DuelEvent e) {
        int uid = e instanceof DuelEvent.Equipped q ? q.equipUid() : e instanceof DuelEvent.EquipMoved m ? m.equipUid() : -1;
        CardInstance c = uid < 0 ? null : ctx.state().card(uid);
        return isEquipSpell(c) && c.zone() == ZoneType.SPELL_TRAP_ZONE ? c.controller() : -1;
    }

    /** Morale Boost : contrôleur de la Magie d'Équipement qui vient de quitter le Terrain en équipant un monstre, sinon -1. */
    private static int unequipped(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.SPELL_TRAP_ZONE) return -1;
        CardInstance c = ctx.state().card(m.uid());
        return isEquipSpell(c) ? ctx.equipControllerWhenItLeftTheField(c) : -1;
    }

    /** Different Dimension Gate : indices (0, 1) des monstres qu'elle a bannis et qui le sont toujours. */
    private static List<Integer> gateBanished(EffectContext ctx) {
        List<Integer> out = new java.util.ArrayList<>();
        for (int i = 0; i < 2; i++) {
            CardInstance c = ctx.state().card(ctx.previousCardCounter(ctx.source(), "gate_uid_" + i) - 1);
            if (c != null && c.zone() == ZoneType.BANISHED && c.incarnation() == ctx.previousCardCounter(ctx.source(), "gate_inc_" + i) - 1)
                out.add(i);
        }
        return out;
    }

    /** Monstre en Défense que Shinato a détruit au combat et qui est au Cimetière depuis ce combat. */
    private static boolean shinatoVictim(EffectContext ctx, CardInstance v) {
        BattlePosition pos = v == null ? null : ctx.battleDestructionPosition(v);
        return pos != null && pos.isDefense() && ctx.destroyedByBattleThisTurn(ctx.source()).contains(v);
    }

    private static List<CardInstance> othersOnField(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(m -> m != ctx.source()).toList();
    }

    /** Zones Monstre que le joueur peut encore occuper (Kaiser Colosseum compris). */
    private static int monsterRoom(EffectContext ctx) {
        PlayerState ps = ctx.state().player(ctx.controller());
        int n = 0;
        for (int i = 0; i < PlayerState.MONSTER_ZONES; i++) if (ps.monsterZoneUsable(i) && ps.roomForMonster(-n)) n++;
        return n;
    }

    /** « Dark Scorpion » de la main Invocables, sauf ceux dont le nom est déjà choisi. */
    private static List<CardInstance> scorpionsInHand(EffectContext ctx, List<CardInstance> chosen) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && (c.data.name().startsWith("Dark Scorpion") || c.data.id() == DON_ZALOOG)
                        && !chosen.contains(c) && chosen.stream().noneMatch(o -> o.data.name().equals(c.data.name()))
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> tokens(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(CardInstance::isToken).toList();
    }

    /** Coût « Send 1 card from your hand to the GY » (envoi, pas défausse ; une autre carte que celle-ci). */
    private static EffectParts.Cost sendOneFromHand() {
        return EffectParts.Cost.choose("ygocraft.select.hand_to_send",
                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard));
    }

    /** Activation d'une Magie d'Équipement : (coût), cible 1 monstre, s'équipe (modificateurs d'ATK / DEF). */
    private static EffectDefinition equip(EffectParts.CardFilter target, int atk, int def, EffectParts.Cost cost) {
        EffectDefinition.Builder b = EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, target));
        if (cost != null) b.cost(cost);
        return b.resolve(ctx -> {
            CardInstance t = ctx.target(0);
            if (faceUpOnField(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
        }).build();
    }

    /** Règle continue qui s'applique au monstre équipé. */
    private static EffectDefinition equippedRule(String key, RestrictionKind kind) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS)
                .restriction(kind, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build();
    }

    /** Suit le monstre équipé si la carte est déplacée sur un autre monstre (Tailor of the Fickle). */
    private static EffectDefinition followEquip() {
        return EffectDefinition.builder("follow", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
            if (!(e instanceof DuelEvent.EquipMoved m) || m.equipUid() != ctx.source().uid) return;
            CardInstance now = ctx.equippedMonster(ctx.source());
            if (now != null) remember(ctx, now);
        }).build();
    }

    /** Retient le monstre lié à cette carte (uid et incarnation). */
    private static void remember(EffectContext ctx, CardInstance m) {
        ctx.setCardCounter(ctx.source(), "linked", m.uid + 1);
        ctx.setCardCounter(ctx.source(), "linked_inc", m.incarnation() + 1);
    }

    /** Le monstre retenu avant que cette carte quitte le Terrain, s'il est toujours le même sur le Terrain, sinon null. */
    private static CardInstance remembered(EffectContext ctx) {
        int uid = ctx.previousCardCounter(ctx.source(), "linked") - 1;
        int inc = ctx.previousCardCounter(ctx.source(), "linked_inc") - 1;
        if (uid < 0) return null;
        CardInstance m = ctx.state().card(uid);
        return m != null && m.zone() == ZoneType.MONSTER_ZONE && m.incarnation() == inc ? m : null;
    }

    private static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static EffectDefinition activate() { return EffectDefinition.builder("activate", CARD_ACTIVATION).build(); }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
