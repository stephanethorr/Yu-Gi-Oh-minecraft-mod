package com.ygocraft.cards.sovr;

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
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Stardust Overdrive (et HA01, TF04, DDY1), lot C : Vers, Reptilia, Alliés de la Justice. */
final class SovrScriptsC {
    private SovrScriptsC() {}

    private static final String REPTILIANNE = "Reptilianne";
    private static final CardData WORM_TOKEN = token(43140792L, "Worm Token", MonsterRace.INSECT);
    private static final CardData REPTILIANNE_TOKEN = token(21179144L, "Reptilianne Token", MonsterRace.REPTILE);

    private static CardData token(long id, String name, MonsterRace race) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, race, 1, 0, 0),
                "Special Summoned by a card effect.");
    }

    static void register(CardScriptRegistry r) {
        worms(r);
        reptiliannes(r);
        others(r);
        spellsAndTraps(r);
    }

    // ------------------------------------------------------------------ Vers

    private static void worms(CardScriptRegistry r) {
        // Worm Apocalypse — FLIP : détruit 1 Magie/Piège du Terrain.
        add(r, 88650530L, on("flip", FLIP).target(Targeting.exactly(1, Filters.spellTrapOnField()))
                .destroysSpellTraps(ctx -> true)
                .resolve(ctx -> destroyIfValid(ctx, ctx.target(0))));
        // Worm Barses — Invoqué Normalement : 1 monstre en Défense passe en Attaque face recto.
        add(r, 15658249L, on("attack", TRIGGER)
                .when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                .target(Targeting.exactly(1, Filters.defensePosition()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.position().isDefense()) ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                }));
        // Worm Cartaros — FLIP : ajoute 1 « Worm » Reptile de Niveau 4 ou moins.
        add(r, 51043243L, on("flip", FLIP).resolve(ctx -> {
            List<CardInstance> found = me(ctx).deck().stream()
                    .filter(c -> wormReptile(ctx, c) && c.data.monster().levelAtMost(4)).toList();
            if (found.isEmpty()) return;
            CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
            ctx.returnToHand(c);
            ctx.shuffleDeck(ctx.controller());
        }));
        // Worm Dimikles — FLIP : +300 ATK/DEF.
        add(r, 88438982L, on("flip", FLIP).resolve(ctx -> {
            if (faceUp(ctx.source())) ctx.modifyStats(ctx.source(), 300, 300);
        }));
        // Worm Erokin — jamais Invoqué Spécialement ; une fois par tour, retourne 1 « Worm » Reptile face verso.
        add(r, 14936691L,
                on("sealed", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("hide", IGNITION).oncePerTurn()
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> wormReptile(ctx, c) && !c.isToken())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && faceUp(t)) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        }));
        // Warm Worm — détruit : les 3 cartes du dessus du Deck adverse au Cimetière.
        add(r, 16751086L, on("mill", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 3)));
    }

    private static boolean wormReptile(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Worm") && ctx.race(c) == MonsterRace.REPTILE;
    }

    // ------------------------------------------------------------------ Reptilia

    private static void reptiliannes(CardScriptRegistry r) {
        // Reptilianne Gorgon — après le calcul d'une attaque de sa part : l'attaqué tombe à 0 ATK et ne change plus de position.
        add(r, 43426903L,
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "foe", a.attackerUid() == ctx.source().uid ? Math.max(0, a.targetUid() + 1) : 0);
                }),
                on("petrify", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && petrified(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = petrified(ctx);
                            if (foe == null) return;
                            if (faceUp(ctx.source())) ctx.setCardCounter(ctx.source(), "foe", 0);
                            petrify(ctx, foe);
                        }));
        // Reptilianne Medusa — envoyez 1 carte de la main ; 1 monstre adverse tombe à 0 ATK et ne change plus de position.
        add(r, 89810518L, on("petrify", IGNITION)
                .cost(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && faceUp(t)) petrify(ctx, t);
                }));
        // Reptilianne Scylla — détruit au combat un monstre à 0 ATK : Invoquez-le en Défense, effets annulés.
        add(r, 16909657L, on("devour", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && devoured(ctx, d.uid()) != null)
                .cost(Cost.of(Condition.ALWAYS, ctx -> {
                    for (DuelEvent e : ctx.recentEvents())
                        if (e instanceof DuelEvent.CardDestroyed d && d.byBattle() && devoured(ctx, d.uid()) != null)
                            ctx.setCostValue(d.uid());
                }))
                .resolve(ctx -> {
                    CardInstance c = ctx.state().card(ctx.costValue());
                    if (c == null || c.zone() != ZoneType.GRAVEYARD || !ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)) return;
                    if (ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) ctx.negateEffects(c);
                }));
        // Reptilianne Viper — Invoquée Normalement : vous pouvez prendre le contrôle d'un monstre adverse à 0 ATK.
        add(r, 42303365L, on("charm", TRIGGER).optional()
                .when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())
                        .and((ctx, c) -> ctx.effectiveAtk(c) == 0)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && faceUp(t) && ctx.effectiveAtk(t) == 0) ctx.takeControl(t, null);
                }));
        // Reptilianne Hydra — Invoquée par Synchro : détruit les monstres adverses à 0 ATK et pioche autant.
        add(r, 60634565L, on("feast", TRIGGER).drawsCards()
                .threatensMonsters((ctx, below) -> !withoutAtk(ctx).isEmpty())
                .when((ctx, e) -> summoned(ctx, e, SummonType.SYNCHRO))
                .resolve(ctx -> {
                    List<CardInstance> doomed = withoutAtk(ctx);
                    if (doomed.isEmpty()) return;
                    ctx.destroyAll(doomed);
                    int gone = (int) doomed.stream().filter(c -> c.zone() != ZoneType.MONSTER_ZONE).count();
                    if (gone > 0) ctx.draw(ctx.controller(), gone);
                }));
    }

    private static void petrify(EffectContext ctx, CardInstance c) {
        ctx.setFinalAtk(c, 0);
        ctx.lockPositionUntilTurn(c, Integer.MAX_VALUE);
    }

    private static CardInstance petrified(EffectContext ctx) {
        CardInstance self = ctx.source();
        // détruite dans ce combat : elle n'est plus sur le Terrain mais son effet « après le calcul » s'applique quand même
        int uid = (faceUp(self) ? ctx.cardCounter(self, "foe")
                : ctx.wasDestroyedByBattleThisTurn(self) ? ctx.previousCardCounter(self, "foe") : 0) - 1;
        CardInstance c = uid < 0 ? null : ctx.state().card(uid);
        return c != null && faceUp(c) && c.controller() != ctx.controller() ? c : null;
    }

    /** Le monstre {@code uid} détruit au combat par la source, qui avait 0 ATK et peut revenir ; sinon null. */
    private static CardInstance devoured(EffectContext ctx, int uid) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .filter(c -> c.uid == uid && c.zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE))
                .filter(c -> { int[] s = ctx.battleStats(uid); return s != null && s[0] == 0; })
                .findFirst().orElse(null);
    }

    private static List<CardInstance> withoutAtk(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) == 0).toList();
    }

    // ------------------------------------------------------------------ autres monstres

    private static void others(CardScriptRegistry r) {
        // Ally of Justice Garadholg / Rudra — contre un monstre LUMIÈRE, pendant la Damage Step.
        add(r, 25771826L, on("light", CONTINUOUS).scalingAura(Filters.self(), ctx -> againstLight(ctx) ? 200 : 0, ctx -> 0));
        add(r, 52265835L, on("light", CONTINUOUS).scalingAura(Filters.self(), ctx -> againstLight(ctx) ? 700 : 0, ctx -> 0));

        // Knight of the Red Lotus — depuis la main avec exactement 3 Monstres Normaux au Cimetière, en en bannissant 2.
        add(r, 46237548L,
                on("procedure", CONTINUOUS).alsoBanishingProcedure(2,
                        (ctx, c) -> c.isNormalMonster() && me(ctx).graveyard().stream().filter(CardInstance::isNormalMonster).count() == 3),
                on("revive", IGNITION).oncePerTurn().specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                                && c.isNormalMonster() && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> summonTarget(ctx)));

        // Ice Queen — jamais Invoquée depuis le Cimetière ; détruite : reprenez 1 Magie (3 Magiciens au Cimetière).
        add(r, 14462257L,
                on("sealed", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD, Filters.self()),
                on("thaw", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.destroyedOnFieldThisTurn(ctx.source()) && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                        .condition(SovrScriptsC::threeSpellcasters)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                                && c.data.isSpell()))
                        .resolve(ctx -> {
                            if (threeSpellcasters(ctx) && ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }));

        // Victoria — réanime un Dragon adverse ; vos autres Elfes ne peuvent pas être attaqués.
        add(r, 75162696L,
                on("tame", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.opponent()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> summonTarget(ctx)),
                on("guard", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c != ctx.source()
                        && c.controller() == ctx.controller() && faceUp(c) && ctx.race(c) == MonsterRace.FAIRY));

        // Mother Spider — Cimetière d'Insectes seulement : envoyez 2 monstres adverses en Défense face recto.
        EffectParts.CardFilter prey = (ctx, c) -> onlyInsects(ctx) && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                && c.position().isDefense() && c.controller() == ctx.opponent();
        add(r, 17021204L,
                on("procedure", CONTINUOUS).alsoSendingProcedure(prey, prey),
                on("reach", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_SENDS_OPPONENT_CARDS, Filters.self()));

        // Catoblepas and the Witch of Fate — bannissez 1 monstre à ATK « ? » : détruit les monstres que l'adversaire Invoque.
        add(r, 54360049L, on("gaze", TRIGGER).optional()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> faceUp(ctx.source()) && opponentSpecialSummon(ctx, e) && !unknownAtk(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.banish_graveyard", SovrScriptsC::unknownAtk, 1, (ctx, chosen) -> {
                    for (DuelEvent e : ctx.recentEvents())
                        if (opponentSpecialSummon(ctx, e))
                            ctx.setCardCounter(ctx.state().card(((DuelEvent.Summoned) e).uid()), "gazed", ctx.source().uid + 1);
                    chosen.forEach(ctx::banish);
                }))
                .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream()
                        .filter(c -> ctx.cardCounter(c, "gazed") == ctx.source().uid + 1).toList())));

        // Spyder Spider — détruit un monstre adverse en Défense : réanime 1 Insecte de Niveau 4 ou moins.
        add(r, 80637190L, on("web", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.destroyedByBattleThisTurn(ctx.source())
                        .stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent() && ctx.battleDestructionPosition(c).isDefense()))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                        && c.data.isMonster() && c.data.monster().levelAtMost(4) && ctx.race(c) == MonsterRace.INSECT && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> summonTarget(ctx)));

        // Vice Dragon — depuis la main si seul l'adversaire a des monstres, ATK/DEF d'origine divisées par 2.
        add(r, 54343893L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty() && me(ctx).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()),
                on("halved", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    CardInstance self = ctx.source();
                    if (e instanceof DuelEvent.Summoned s && s.uid() == self.uid && ctx.summonedByOwnProcedure(self)) {
                        ctx.setOriginalAtk(self, self.data.monster().atk() / 2, null);
                        ctx.setOriginalDef(self, self.data.monster().def() / 2, null);
                    }
                })));
    }

    private static boolean againstLight(EffectContext ctx) {
        CardInstance self = ctx.source();
        CardInstance foe = ctx.attacker() == self ? ctx.attackTarget() : ctx.attackTarget() == self ? ctx.attacker() : null;
        return ctx.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE && foe != null && foe.isFaceUp()
                && ctx.hasAttribute(foe, Attribute.LIGHT);
    }

    private static boolean threeSpellcasters(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.SPELLCASTER).count() >= 3;
    }

    private static boolean onlyInsects(EffectContext ctx) {
        List<CardInstance> monsters = me(ctx).graveyard().stream().filter(c -> c.data.isMonster()).toList();
        return !monsters.isEmpty() && monsters.stream().allMatch(c -> ctx.race(c) == MonsterRace.INSECT);
    }

    private static boolean opponentSpecialSummon(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial();
    }

    private static List<CardInstance> unknownAtk(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters((c2, c) -> c.data.isMonster() && c.data.monster().atk() == MonsterData.UNKNOWN_STAT);
    }

    private static void summonTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (!ctx.isStillValidTarget(t) || !ctx.canBeSpecialSummoned(t) || me(ctx).freeMonsterZone() < 0) return;
        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }

    // ------------------------------------------------------------------ Magies et Pièges

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Worm Bait — 2 Jetons Ver ; pas de monstre de Niveau 3 ou 4 Invoqué (Normalement ou Spécialement) ce tour.
        add(r, 43140791L, spell().specialSummons()
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.INSECT)
                        && ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() >= 2
                        && ctx.cardsSummonedThisTurn().stream().noneMatch(c -> c.owner == ctx.controller() && levelThreeOrFour(c)))
                .cost(Cost.of(Condition.ALWAYS, ctx -> {
                    int you = ctx.controller();
                    EffectParts.CardFilter mine = (c2, c) -> c.controller() == you && levelThreeOrFour(c);
                    ctx.restrictThisTurn(RestrictionKind.NO_NORMAL_SUMMON, mine);
                    ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED, mine);
                }))
                .resolve(ctx -> twoTokens(ctx, WORM_TOKEN)));

        // Reptilianne Spawn — bannissez 1 « Reptilianne » du Cimetière : 2 Jetons.
        add(r, 21179143L, spell().specialSummons()
                .condition(ctx -> ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() >= 2)
                .cost(Cost.choose("ygocraft.select.banish_graveyard",
                        ctx -> ctx.banishableGraveyardMonsters((c2, c) -> Filters.isArchetype(c, REPTILIANNE)), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> twoTokens(ctx, REPTILIANNE_TOKEN)));

        // Reptilianne Poison — 1 monstre adverse en Défense passe en Attaque face recto, ATK 0.
        add(r, 90576781L, spell()
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, REPTILIANNE)))
                .target(Targeting.exactly(1, Filters.defensePosition().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.position().isDefense()) return;
                    ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                    if (faceUp(t)) ctx.setFinalAtk(t, 0);
                }));

        // Synchro Barrier — sacrifiez 1 Synchro : aucun dommage jusqu'à la End Phase du prochain tour.
        add(r, 21879581L, spell()
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(c -> c.data.monster() != null && c.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.canBeTributed(c))
                        .toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> ctx.preventAllDamageTo(ctx.controller(), ctx.state().turnNumber() + 1)));

        // Moray of Greed — 2 monstres EAU de la main dans le Deck, puis piochez 3.
        add(r, 22123627L, spell().drawsCards()
                .condition(ctx -> water(ctx).size() >= 2 && me(ctx).deck().size() >= 1)
                .resolve(ctx -> {
                    List<CardInstance> hand = water(ctx);
                    if (hand.size() < 2) return;
                    for (CardInstance c : ctx.selectRevealed("ygocraft.select.shuffle_into_deck", hand, 2, 2)) ctx.sendToDeckBottom(c);
                    ctx.shuffleDeck(ctx.controller());
                    ctx.then();
                    ctx.draw(ctx.controller(), 3);
                }));
    }

    private static List<CardInstance> water(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c != ctx.source() && c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER)).toList();
    }

    private static boolean levelThreeOrFour(CardInstance c) {
        return c.data.isMonster() && (c.data.monster().level() == 3 || c.data.monster().level() == 4);
    }

    /** Les deux Jetons ou aucun ; positions demandées avant toute modification. */
    private static void twoTokens(EffectContext ctx, CardData token) {
        if (ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() < 2) return;
        List<BattlePosition> positions = new ArrayList<>();
        for (int i = 0; i < 2; i++)
            positions.add(ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                    List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
        for (BattlePosition p : positions) ctx.specialSummonToken(token, ctx.controller(), p);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder spell() { return on("activate", CARD_ACTIVATION); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean summoned(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && faceUp(ctx.source()) && List.of(types).contains(s.type());
    }

    private static void destroyIfValid(EffectContext ctx, CardInstance t) {
        if (ctx.isStillValidTarget(t)) ctx.destroy(t);
    }
}
