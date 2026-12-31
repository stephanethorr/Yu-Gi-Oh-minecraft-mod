package com.ygocraft.cards.docs;

import com.ygocraft.cards.core.CoreScriptsE;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Dimension of Chaos, lot C (avec les cartes SDSE, YF08, J1510 et DOCSSP du même lot). */
final class DocsScriptsC {
    private DocsScriptsC() {}

    private static final String BLS = "Black Luster Soldier";
    private static final long SOUL = 79234734L, BEGINNING = 6628343L, EVENING = 32013448L;
    /** Effets « gagnés » par le Black Luster Soldier Invoqué par Rituel avec un Chevalier (scripts sans carte). */
    private static final long BEGINNING_GIFT = -BEGINNING, EVENING_GIFT = -EVENING;

    static void register(CardScriptRegistry r) {
        chargingGaia(r);
        superSoldierSoul(r);
        knights(r);
        superSoldier(r);
        superSoldierRitual(r);
        gatewayToChaos(r);
        superSoldierRebirth(r);
        superSoldierShield(r);
        CoreScriptsE.igknightScale(r, 93662626L);   // Igknight Veteran : même Effet Pendule que les autres Igknights
        beastEyes(r);
        skilledRed(r);
        beelzeus(r);
        potOfTheForbidden(r);
        limitOverdrive(r);
        sphereKuriboh(r);
        samuraiCavalry(r);
        giantPairfish(r);
        pendulumArea(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter filter) {
        return on(key, CONTINUOUS).restriction(kind, filter).build();
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) {
        r.register(new SimpleScript(id, List.of(effects)));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean bls(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, BLS); }

    /** Monstre « Gaia The Fierce Knight » (les deux casses existent sur les cartes). */
    private static boolean gaia(CardInstance c) {
        return c.data.isMonster() && Filters.nameOf(c).toLowerCase(java.util.Locale.ROOT).contains("gaia the fierce knight");
    }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return me(ctx).deck().stream().filter(c -> f.test(c) && ctx.addable(c)).toList();
    }

    private static List<CardInstance> grave(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return me(ctx).graveyard().stream().filter(f).toList();
    }

    private static void search(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        List<CardInstance> found = deck(ctx, f);
        if (found.isEmpty()) return;
        CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.shuffleDeck(ctx.controller());
    }

    private static Cost banishSelf() {
        return Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                ctx -> ctx.banish(ctx.source())));
    }

    // ------------------------------------------------------------------ Charging Gaia the Fierce Knight

    private static void chargingGaia(CardScriptRegistry r) {
        add(r, 7841921L,
                rule("free", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> true),
                on("charge_watch", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && !s.type().isSpecial())
                        ctx.setCardCounter(ctx.source(), "charge", ctx.wasTributeSummoned(ctx.source()) ? 0 : 1);
                }).build(),
                on("charge_stats", CONTINUOUS).originalStats(ctx -> ctx.cardCounter(ctx.source(), "charge") == 1
                        && ctx.cardCounter(ctx.source(), EffectContext.WAS_FACE_DOWN_COUNTER) == 0 ? 1900 : 2300, null).build(),
                on("charge_search", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Tributed t && t.uid() == ctx.source().uid)
                        .condition(ctx -> !deck(ctx, DocsScriptsC::bls).isEmpty())
                        .resolve(ctx -> search(ctx, DocsScriptsC::bls)).build());
    }

    // ------------------------------------------------------------------ Super Soldier Soul

    private static void superSoldierSoul(CardScriptRegistry r) {
        CardFilter knight = (ctx, c) -> Filters.hasName(c, "Beginning Knight") || Filters.hasName(c, "Evening Twilight Knight");
        add(r, 79234734L,
                on("soul_become", IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost",
                                ctx -> me(ctx).hand().stream().filter(DocsScriptsC::bls).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            // « until your opponent's next End Phase » : Ignition, donc à votre tour ; le suivant est à l'adversaire
                            int last = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 1 : 0);
                            ctx.setFinalAtkUntilTurn(self, 3000, last);
                            ctx.renameUntilTurn(self, BLS, last);
                        }).build(),
                on("grave_soul", IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !deck(ctx, c -> knight.test(ctx, c)).isEmpty())
                        .cost(banishSelf())
                        .resolve(ctx -> search(ctx, c -> knight.test(ctx, c))).build());
    }

    // ------------------------------------------------------------------ Beginning Knight / Evening Twilight Knight

    /** Le Chevalier utilisé pour Invoquer par Rituel un « Black Luster Soldier » lui donne ses effets (1 fois par tour). */
    private static EffectDefinition gift(long id, long gift) {
        return on("ritual_material", CONTINUOUS).resolve(ctx -> {
            CardInstance ritual = ctx.target(0);
            if (!bls(ritual) || ritual.zone() != ZoneType.MONSTER_ZONE || ctx.usedThisTurn("gift:" + id)) return;
            ctx.markUsedThisTurn("gift:" + id);
            ctx.gainEffectsWhileOnField(ritual, gift);
        }).build();
    }

    private static EffectDefinition banishGift(String key) {
        return on(key, IGNITION).oncePerTurn().threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> up(ctx.source()) && ctx.canBanish())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() != ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.banish(t);
                }).build();
    }

    /** « If this card is banished from the Graveyard » : recherche, 1 fois par tour. */
    private static EffectDefinition banishedSearch(java.util.function.Predicate<CardInstance> f) {
        return on("banished_search", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                        && m.from() == ZoneType.GRAVEYARD && m.to() == ZoneType.BANISHED)
                .condition(ctx -> !deck(ctx, f).isEmpty())
                .resolve(ctx -> search(ctx, f)).build();
    }

    private static void knights(CardScriptRegistry r) {
        add(r, BEGINNING, gift(BEGINNING, BEGINNING_GIFT),
                banishedSearch(c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.RITUAL));
        add(r, EVENING, gift(EVENING, EVENING_GIFT),
                banishedSearch(c -> c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL));
        add(r, BEGINNING_GIFT, banishGift("gift_banish_beginning"),
                // « this card can make a second attack in a row » : une seule fois (jamais une troisième)
                on("gift_twice", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.attacker() == ctx.source() && !ctx.usedThisTurn("twice:" + ctx.source().uid)
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .anyMatch(v -> v.uid == d.uid() && v.zone() == ZoneType.GRAVEYARD))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.markUsedThisTurn("twice:" + ctx.source().uid);
                            ctx.attackAgainInARow(ctx.source());
                        }).build());
        add(r, EVENING_GIFT, banishGift("gift_banish_evening"),
                on("gift_hand", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanish() && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (hand.isEmpty()) return;
                            CardInstance c = hand.get(ctx.randomIndex(hand.size()));
                            ctx.banishFaceDown(c);
                            if (c.zone() != ZoneType.BANISHED) return;
                            int life = c.incarnation();
                            ctx.atEndPhaseOfTurn(ctx.state().turnNumber() + 1, later -> {
                                if (c.zone() == ZoneType.BANISHED && c.incarnation() == life) later.returnToHand(c);
                            });
                        }).build());
    }

    // ------------------------------------------------------------------ Black Luster Soldier - Super Soldier

    private static void superSoldier(CardScriptRegistry r) {
        add(r, 54484652L,
                rule("once", RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, (ctx, c) -> true),
                on("super_burn", TRIGGER).allowedInDamageStep().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .anyMatch(v -> v.uid == d.uid() && v.zone() == ZoneType.GRAVEYARD))
                        .resolve(ctx -> {
                            CardInstance victim = ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                    .filter(v -> v.zone() == ZoneType.GRAVEYARD).reduce((a, b) -> b).orElse(null);
                            if (victim != null) ctx.inflictDamage(ctx.opponent(), Math.max(0, victim.data.monster().atk()));
                        }).build(),
                on("super_heir", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> {
                            CardInstance self = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == self.uid && self.zone() == ZoneType.GRAVEYARD
                                    && (d.byBattle() || ctx.controllerWhenItLeftTheField(self) == self.owner
                                    && ctx.destroyedBy(self) != self.owner);
                        })
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !heirs(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = heirs(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build());
    }

    private static List<CardInstance> heirs(EffectContext ctx) {
        return Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard()).flatMap(List::stream)
                .filter(c -> gaia(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ Super Soldier Ritual

    private static void superSoldierRitual(CardScriptRegistry r) {
        java.util.function.Predicate<CardData> which = d -> d.name().contains(BLS);
        List<EffectDefinition> effects = new ArrayList<>(MrlScripts.ritualSpell(14094090L, which, true, 8).effects());
        effects.add(on("grave_ritual", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source())
                        && me(ctx).freeMonsterZone() >= 0 && !handRituals(ctx).isEmpty())
                .cost(Cost.banishing(Cost.chooseSet("ygocraft.select.banish_cost",
                        ctx -> grave(ctx, c -> c.data.isMonster() && (ctx.hasAttribute(c, Attribute.LIGHT) || ctx.hasAttribute(c, Attribute.DARK))),
                        2,
                        ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && lightAndDark(ctx,
                                grave(ctx, c -> c.data.isMonster())),
                        DocsScriptsC::lightAndDark,
                        (ctx, two) -> { ctx.banish(ctx.source()); two.forEach(ctx::banish); })))
                .resolve(ctx -> {
                    List<CardInstance> found = handRituals(ctx);
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c));
                }).build());
        r.register(new SimpleScript(14094090L, effects));
    }

    /** Une carte LUMIÈRE et une autre TÉNÈBRES dans {@code cards} (exactement ces deux-là pour un choix de 2). */
    private static boolean lightAndDark(EffectContext ctx, List<CardInstance> cards) {
        return cards.stream().anyMatch(a -> ctx.hasAttribute(a, Attribute.LIGHT)
                && cards.stream().anyMatch(b -> b != a && ctx.hasAttribute(b, Attribute.DARK)));
    }

    private static List<CardInstance> handRituals(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> bls(c) && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL
                && ctx.canBeSpecialSummonedIgnoringConditions(c)).toList();
    }

    // ------------------------------------------------------------------ Gateway to Chaos

    private static void gatewayToChaos(CardScriptRegistry r) {
        java.util.function.Predicate<CardInstance> wanted = c -> gaia(c)
                || bls(c) && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL;
        java.util.function.Predicate<CardInstance> ritualSpell =
                c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.RITUAL;
        add(r, 40089744L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> !deck(ctx, wanted).isEmpty())
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.FIELD_ZONE) search(ctx, wanted); }).build(),
                on("gate_count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardMoved m) || ctx.source().zone() != ZoneType.FIELD_ZONE || !ctx.source().isFaceUp()
                            || m.to() != ZoneType.GRAVEYARD || m.from() != ZoneType.HAND && !m.from().isOnField()
                            || m.from() == ZoneType.OVERLAY) return;
                    CardInstance c = ctx.state().card(m.uid());
                    if (c != null && c.data.isMonster() && !c.isToken()) MfcScripts.placeSpellCounter(ctx, ctx.source());
                }).build(),
                on("gate_search", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && !deck(ctx, ritualSpell).isEmpty())
                        .cost(MfcScripts.removeOwnCounters(3))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.FIELD_ZONE) search(ctx, ritualSpell); }).build());
    }

    // ------------------------------------------------------------------ Super Soldier Rebirth

    private static List<CardInstance> rebirthHand(EffectContext ctx, String name) {
        return me(ctx).hand().stream().filter(c -> bls(c) && !Filters.nameOf(c).equals(name)
                && ctx.canBeSpecialSummonedIgnoringConditions(c)).toList();
    }

    private static void superSoldierRebirth(CardScriptRegistry r) {
        add(r, 73694478L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && bls(c)
                                && !rebirthHand(ctx, Filters.nameOf(c)).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            String name = Filters.nameOf(t);
                            ctx.sendToGraveyard(t);
                            if (t.zone() != ZoneType.GRAVEYARD) return;
                            List<CardInstance> found = rebirthHand(ctx, name);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c));
                        }).build(),
                on("grave_rebirth", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source()))
                        .cost(banishSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && bls(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }).build());
    }

    // ------------------------------------------------------------------ Super Soldier Shield

    private static void superSoldierShield(CardScriptRegistry r) {
        add(r, 799183L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> {
                            var l = ctx.respondingTo();
                            return l != null && (l.effect().type() == CARD_ACTIVATION || l.source().data.isMonster())
                                    && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && bls(m))
                                    && l.targetUids().stream().map(ctx.state()::card)
                                    .anyMatch(t -> t != null && t.zone() == ZoneType.MONSTER_ZONE);
                        })
                        .resolve(ctx -> {
                            var l = ctx.respondingTo();
                            if (l != null) ctx.negateActivation(l);
                        }).build(),
                on("grave_shield", QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeSpellTrapZone() >= 0)
                        .cost(MfcScripts.removeOwnSpellCounters(1))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.GRAVEYARD || !ctx.setFromHand(self)) return;
                            int uid = self.uid, life = self.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.BANISHED_WHEN_IT_LEAVES,
                                    (c2, x) -> x.uid == uid && x.incarnation() == life, Integer.MAX_VALUE);
                        }).build());
    }

    // ------------------------------------------------------------------ Beast-Eyes Pendulum Dragon

    private static void beastEyes(CardScriptRegistry r) {
        add(r, 72378329L,
                on("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 2
                        && mats.stream().anyMatch(a -> ctx.race(a) == MonsterRace.DRAGON && ctx.hasAttribute(a, Attribute.DARK)
                        && mats.stream().anyMatch(b -> b != a && ctx.race(b) == MonsterRace.BEAST))).build(),
                rule("tributes", RestrictionKind.CONTACT_MATERIALS_TRIBUTED, (ctx, c) -> false),
                rule("only", RestrictionKind.FUSION_OR_PROCEDURE_ONLY, (ctx, c) -> false),
                on("beast_burn", TRIGGER).allowedInDamageStep().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(v -> v.uid == d.uid()))
                        .resolve(ctx -> {
                            int atk = ctx.summonMaterialData(ctx.source()).stream()
                                    .filter(m -> m.monster().race() == MonsterRace.BEAST).mapToInt(m -> m.monster().atk()).findFirst().orElse(0);
                            if (atk > 0) ctx.inflictDamage(ctx.opponent(), atk);
                        }).build());
    }

    // ------------------------------------------------------------------ Skilled Red Magician

    private static List<CardInstance> archfiends(EffectContext ctx) {
        return Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard()).flatMap(List::stream)
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Archfiend") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void skilledRed(CardScriptRegistry r) {
        add(r, 65338781L,
                MfcScripts.spellCounterCharger(),
                on("skilled_red", IGNITION).specialSummons()
                        .condition(ctx -> !archfiends(ctx).isEmpty())
                        .cost(Cost.tributing(Cost.of(ctx -> up(ctx.source()) && MfcScripts.spellCounters(ctx, ctx.source()) >= 3,
                                ctx -> ctx.tribute(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> found = archfiends(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = m.zone() == ZoneType.DECK;
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("grave_charge", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(banishSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.controller() && MfcScripts.canTakeSpellCounter(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) MfcScripts.placeSpellCounter(ctx, t);
                        }).build());
    }

    // ------------------------------------------------------------------ Beelzeus of the Diabolic Dragons

    private static void beelzeus(CardScriptRegistry r) {
        add(r, 8763963L,
                rule("no_battle_death", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("no_effect_death", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, Filters.self()),
                rule("alone", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller()),
                on("beelzeus_drain", IGNITION).oncePerTurn().recoversLp(com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER)
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() != ctx.controller() && ctx.effectiveAtk(c) > 0))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (up(self)) {
                                int uid = self.uid, life = self.incarnation();
                                ctx.restrictThisTurn(RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, (c2, x) -> x.uid == uid && x.incarnation() == life);
                            }
                            if (!ctx.isStillValidTarget(t) || !up(t) || ctx.effectiveAtk(t) <= 0) return;
                            ctx.setFinalAtk(t, 0);
                            if (ctx.effectiveAtk(t) == 0) ctx.gainLifePoints(ctx.controller(), Math.max(0, ctx.originalAtk(t)));
                        }).build());
    }

    // ------------------------------------------------------------------ Pot of The Forbidden

    private static List<CardInstance> spellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY
                && (c.data.isSpell() || c.data.isTrap() || c.zone() == ZoneType.SPELL_TRAP_ZONE)).toList();
    }

    /** Effets possibles, dans l'ordre du texte (1 à 4). */
    private static List<Integer> potChoices(EffectContext ctx) {
        List<Integer> out = new ArrayList<>();
        if (me(ctx).deck().size() >= 2) out.add(1);
        if (!spellTraps(ctx).isEmpty()) out.add(2);
        if (!ctx.state().player(ctx.opponent()).monsters().isEmpty()) out.add(3);
        if (!ctx.state().player(ctx.opponent()).hand().isEmpty()) out.add(4);
        return out;
    }

    private static final String[] POT = {"ygocraft.option.pot_draw", "ygocraft.option.pot_return",
            "ygocraft.option.pot_destroy", "ygocraft.option.pot_shuffle"};

    private static void potOfTheForbidden(CardScriptRegistry r) {
        add(r, 91501248L, on("pot_flip", EffectType.FLIP).optional().hardOncePerTurn()
                .condition(ctx -> !potChoices(ctx).isEmpty())
                .cost(Cost.declaringEncoded("ygocraft.select.effect", ctx -> potChoices(ctx).stream().map(i -> POT[i - 1]).toList(),
                        (ctx, index) -> potChoices(ctx).get(index)))
                .resolve(ctx -> {
                    switch (ctx.costValue()) {
                        case 1 -> ctx.draw(ctx.controller(), 2);
                        case 2 -> spellTraps(ctx).forEach(ctx::returnToHand);
                        case 3 -> ctx.destroyAll(List.copyOf(ctx.state().player(ctx.opponent()).monsters()));
                        case 4 -> {
                            List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                            if (hand.isEmpty()) return;
                            // le choix du joueur EST le regard sur la main (question privée)
                            CardInstance c = ctx.select("ygocraft.select.shuffle_into_deck", hand, 1, 1).getFirst();
                            ctx.shuffleIntoDeckOf(c, c.owner);
                        }
                        default -> { }
                    }
                }).build());
    }

    // ------------------------------------------------------------------ Limit Overdrive

    private static boolean synchro(CardInstance c) {
        return up(c) && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO;
    }

    private static List<CardInstance> mySynchros(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(DocsScriptsC::synchro).toList();
    }

    private static List<CardInstance> overdriveTargets(EffectContext ctx, int level) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                && !c.isFaceUp() && c.data.monster().level() == level && ctx.canBeSpecialSummonedIgnoringConditions(c)).toList();
    }

    private static boolean overdrivePair(EffectContext ctx, List<CardInstance> two) {
        if (two.size() != 2 || ctx.isTuner(two.get(0)) == ctx.isTuner(two.get(1))) return false;
        int level = ctx.level(two.get(0)) + ctx.level(two.get(1));
        // les 2 renvoyés comptent : ils peuvent eux-mêmes être Invoqués
        return !overdriveTargets(ctx, level).isEmpty() || two.stream().anyMatch(c -> c.data.monster().level() == level);
    }

    private static void limitOverdrive(CardScriptRegistry r) {
        add(r, 35014241L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .cost(Cost.chooseSet("ygocraft.select.return_cost", DocsScriptsC::mySynchros, 2,
                        ctx -> {
                            List<CardInstance> all = mySynchros(ctx);
                            return all.stream().anyMatch(a -> all.stream().anyMatch(b -> overdrivePair(ctx, List.of(a, b))));
                        },
                        DocsScriptsC::overdrivePair,
                        (ctx, two) -> {
                            ctx.setCostValue(ctx.level(two.get(0)) + ctx.level(two.get(1)));
                            two.forEach(ctx::returnToHand);
                        }))
                .resolve(ctx -> {
                    List<CardInstance> found = overdriveTargets(ctx, ctx.costValue());
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c));
                }).build());
    }

    // ------------------------------------------------------------------ Sphere Kuriboh

    private static void sphereKuriboh(CardScriptRegistry r) {
        add(r, 33245030L,
                on("sphere_guard", TRIGGER).optional().fromHand()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.AttackDeclared a) || ctx.source().zone() != ZoneType.HAND) return false;
                            CardInstance m = ctx.state().card(a.attackerUid());
                            return m != null && m.controller() != ctx.controller() && m.position().isAttack();
                        })
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            CardInstance m = ctx.attacker();
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE && m.position() == BattlePosition.FACE_UP_ATTACK)
                                ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                rule("sphere_ritual", RestrictionKind.RITUAL_FROM_GRAVEYARD, (ctx, c) -> false));
    }

    // ------------------------------------------------------------------ Samurai Cavalry of Reptier

    private static boolean samuraiTarget(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return ctx.attacker() == ctx.source() && t != null && t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp()
                && t.controller() != ctx.controller() && !t.data.monster().isPendulum();
    }

    private static void samuraiCavalry(CardScriptRegistry r) {
        add(r, 93124273L, on("cavalry_cut", TRIGGER).optional().allowedInDamageStep().threatensMonsters()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && samuraiTarget(ctx))
                .resolve(ctx -> { if (samuraiTarget(ctx)) ctx.destroy(ctx.attackTarget()); }).build());
    }

    // ------------------------------------------------------------------ Giant Pairfish

    private static List<CardInstance> wyrms(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.WYRM
                && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void giantPairfish(CardScriptRegistry r) {
        add(r, 92723496L, on("pairfish", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !wyrms(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost",
                        ctx -> me(ctx).hand().stream().filter(c -> c.data.isMonster()).toList(), 1,
                        (ctx, one) -> one.forEach(ctx::discard)))
                .resolve(ctx -> {
                    List<CardInstance> found = wyrms(ctx);
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    // ------------------------------------------------------------------ Pendulum Area

    private static void pendulumArea(CardScriptRegistry r) {
        add(r, 2359348L, on("activate", CARD_ACTIVATION).destroysSpellTraps(ctx -> true)
                .condition(ctx -> !me(ctx).monsters().isEmpty()
                        && me(ctx).monsters().stream().allMatch(c -> c.isFaceUp() && c.data.isMonster() && c.data.monster().isPendulum()))
                .target(Targeting.exactly(2, (ctx, c) -> me(ctx).pendulumScales().contains(c)))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (!ctx.isStillValidTarget(a) || !ctx.isStillValidTarget(b)) return;
                    ctx.destroyAll(List.of(a, b));
                    if (me(ctx).pendulumScales().contains(a) || me(ctx).pendulumScales().contains(b)) return;
                    ctx.forbidSpecialSummonsThisTurnExceptPendulum(0);
                    ctx.forbidSpecialSummonsThisTurnExceptPendulum(1);
                }).build());
    }
}
