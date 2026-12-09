package com.ygocraft.cards.dcr;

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
import com.ygocraft.engine.state.CardInstance;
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
 */
public final class DcrScripts {
    private DcrScripts() {}

    /** IDs des cartes à effet de DCR déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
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
        // (La cible est choisie avec l'activation : elle doit déjà être au Cimetière avant le coût.)
        add(r, SimpleScript.of(29228529L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.spell_to_send",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c != ctx.source() && c.data.isSpell()).toList(), 2,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> c.data.isSpell())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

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
                    ctx.draw(ctx.controller(), 1);
                    ctx.draw(ctx.opponent(), 1);
                }).build()));
    }

    // ------------------------------------------------------------------ aides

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
