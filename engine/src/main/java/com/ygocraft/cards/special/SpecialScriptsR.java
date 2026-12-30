package com.ygocraft.cards.special;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.special.SpecialScriptsJ.onlyProperly;
import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** SD6, DP1, DP2 (janvier-février 2006). */
final class SpecialScriptsR {
    private SpecialScriptsR() {}

    private static final String BUBBLEMAN = "Elemental HERO Bubbleman", CLAYMAN = "Elemental HERO Clayman",
            BURSTINATRIX = "Elemental HERO Burstinatrix";

    static void register(CardScriptRegistry r) {
        spellcasters(r);
        heroes(r);
        chazz(r);
    }

    private static void spellcasters(CardScriptRegistry r) {
        // Magical Blast — 200 dommages par Magicien ; au Cimetière, avant la pioche : renoncer à piocher pour la reprendre.
        r.register(new SimpleScript(91819979L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> mySpellcasters(ctx) > 0)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 200 * mySpellcasters(ctx))).build(),
                EffectDefinition.builder("return", TRIGGER).optional()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && e instanceof DuelEvent.PhaseChanged p
                                && p.phase() == Phase.DRAW && ctx.state().turnPlayer() == ctx.controller() && ctx.normalDrawPending())
                        .cost(Cost.of(EffectContext::normalDrawPending, EffectContext::skipNormalDraw))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build())));

        // Mystic Box — détruisez un monstre adverse, puis donnez le contrôle d'un des vôtres à votre adversaire.
        r.register(SimpleScript.of(25774450L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysTargets()
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .target(Targeting.oneEach(Filters.monsterOnField().and(Filters.controlledByOpponent()),
                        Filters.monsterOnField().and(Filters.controlledByYou())))
                .resolve(ctx -> {
                    CardInstance theirs = ctx.target(0), mine = ctx.target(1);
                    if (!ctx.isStillValidTarget(theirs) || !ctx.destroy(theirs) || !ctx.isStillValidTarget(mine)) return;
                    ctx.then();
                    ctx.giveControl(mine, ctx.opponent());
                }).build()));

        // Nightmare's Steelcage — 2 tours adverses ; aucun monstre ne peut attaquer.
        r.register(new SimpleScript(58775978L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .resolve(ctx -> ctx.keepOnFieldForOpponentTurns(ctx.source(), 2)).build(),
                rule("cage", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> true))));

        // Magical Dimension — Sacrifiez votre monstre ciblé, Invoquez un Magicien de la main, puis détruisez 1 monstre.
        r.register(SimpleScript.of(28553439L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(ctx -> mySpellcasters(ctx) > 0 && me(ctx).hand().stream().anyMatch(c -> isSpellcaster(ctx, c)))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByYou())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.canBeTributed(t)) return;
                    List<CardInstance> hand = me(ctx).hand().stream()
                            .filter(c -> isSpellcaster(ctx, c) && ctx.canBeSpecialSummonedWithout(c, t)).toList();
                    if (hand.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", hand, 1, 1).getFirst();
                    BattlePosition position = ctx.choosePosition(m);
                    // le monstre à détruire est choisi avant toute modification (le nouveau venu en fait partie)
                    List<CardInstance> victims = Stream.concat(monsters(ctx).filter(c -> c != t), Stream.of(m)).toList();
                    List<CardInstance> victim = ctx.select("ygocraft.select.destroy", victims, 0, 1);
                    ctx.tribute(t);
                    if (ctx.specialSummon(m, ctx.controller(), position) && !victim.isEmpty()) {
                        ctx.then();
                        ctx.destroy(victim.getFirst());
                    }
                }).build()));

        // Dark Eradicator Warlock — Sacrifice de « Dark Magician » ; chaque Magie Normale activée : 1000 dommages.
        r.register(new SimpleScript(29436665L, List.of(tributing("Dark Magician"), onlyProperly(),
                EffectDefinition.builder("eradicate", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a) {
                        CardInstance c = ctx.state().card(a.uid());
                        boolean normal = ctx.isSpellCardActivation(a) && c != null && c.data.spellType() == SpellType.NORMAL;
                        ctx.setCardCounter(ctx.source(), "spell_link_" + a.number(), normal ? 1 : 0);
                    } else if (e instanceof DuelEvent.ChainLinkResolved res
                            && ctx.cardCounter(ctx.source(), "spell_link_" + res.number()) == 1) {
                        ctx.setCardCounter(ctx.source(), "spell_link_" + res.number(), 0);
                        if (!res.fizzled()) ctx.inflictDamage(ctx.opponent(), 1000);
                    }
                }).build())));

        // Mythical Beast Cerberus — un compteur par Magie, +500 ATK chacun ; retirés en fin de Battle Phase s'il a combattu.
        r.register(new SimpleScript(55424270L, List.of(com.ygocraft.cards.mfc.MfcScripts.spellCounterCharger(),
                EffectDefinition.builder("fangs", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 500 * com.ygocraft.cards.mfc.MfcScripts.spellCounters(ctx, ctx.source()), ctx -> 0).build(),
                EffectDefinition.builder("spent", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && faceUp(ctx.source()) && ctx.involvedInDamageCalculationThisTurn().contains(ctx.source())
                                && com.ygocraft.cards.mfc.MfcScripts.spellCounters(ctx, ctx.source()) > 0)
                        .resolve(ctx -> com.ygocraft.cards.mfc.MfcScripts.removeSpellCounters(ctx, ctx.source(),
                                com.ygocraft.cards.mfc.MfcScripts.spellCounters(ctx, ctx.source()))).build())));
    }

    private static void heroes(CardScriptRegistry r) {
        // Bubble Blaster — Bubbleman : +800 ; au combat, ce n'est que le Blaster qui est détruit, sans dommages.
        r.register(new SimpleScript(53586134L, List.of(
                com.ygocraft.cards.mrd.MrdScripts.equipActivation(Filters.faceUpMonster().and((ctx, c) -> Filters.hasName(c, BUBBLEMAN)), 800, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo((ctx, c) -> Filters.hasName(c, BUBBLEMAN)),
                rule("shield", RestrictionKind.DESTROYED_INSTEAD_IN_BATTLE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                rule("no_damage", RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, SpecialScriptsR::beatsBlasterHolder))));

        // Burst Return — avec Burstinatrix : les autres « Elemental HERO » face recto retournent dans la main.
        r.register(SimpleScript.of(27191436L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(ctx -> controls(ctx, BURSTINATRIX) && !otherHeroes(ctx).isEmpty())
                .resolve(ctx -> { if (controls(ctx, BURSTINATRIX)) otherHeroes(ctx).forEach(ctx::returnToHand); }).build()));

        // Bubble Illusion — avec Bubbleman : 1 Piège activable depuis la main ce tour.
        r.register(SimpleScript.of(80075749L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> controls(ctx, BUBBLEMAN))
                .resolve(EffectContext::allowTrapFromHandThisTurn).build()));

        // Elemental HERO Steam Healer — gagne l'ATK du monstre qu'il détruit au combat.
        r.register(new SimpleScript(81197327L, List.of(onlyProperly(),
                EffectDefinition.builder("steam", TRIGGER).recoversLp(EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUp(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                        && c.zone() == ZoneType.GRAVEYARD))
                        .resolve(ctx -> ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .filter(c -> c.zone() == ZoneType.GRAVEYARD).reduce((a, b) -> b)
                                .ifPresent(c -> ctx.gainLifePoints(ctx.controller(), Math.max(0, c.data.monster().atk())))).build())));

        // Clay Charge — Clayman attaqué : l'attaquant et Clayman sont détruits, 800 dommages.
        r.register(SimpleScript.of(22479888L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT).threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx) && ctx.attackTarget() != null
                        && ctx.attackTarget().controller() == ctx.controller() && Filters.hasName(ctx.attackTarget(), CLAYMAN))
                .resolve(ctx -> {
                    CardInstance clay = ctx.attackTarget(), attacker = ctx.attacker();
                    if (clay == null || attacker == null || !Filters.hasName(clay, CLAYMAN)) return;
                    if (!clay.isFaceUp()) ctx.reveal(clay);
                    ctx.destroyAll(List.of(attacker, clay));
                    ctx.inflictDamage(ctx.opponent(), 800);
                }).build()));
    }

    private static void chazz(CardScriptRegistry r) {
        // Magical Mallet — mélangez des cartes de la main dans le Deck, piochez-en autant.
        r.register(SimpleScript.of(85852291L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> me(ctx).hand().stream().anyMatch(c -> c != ctx.source()))
                .resolve(ctx -> {
                    List<CardInstance> hand = List.copyOf(me(ctx).hand());
                    if (hand.isEmpty()) return;
                    List<CardInstance> back = ctx.select("ygocraft.select.shuffle_into_deck", hand, 0, hand.size());
                    if (back.isEmpty()) return;
                    back.forEach(ctx::sendToDeckTop);
                    ctx.shuffleDeck(ctx.controller());
                    ctx.draw(ctx.controller(), back.size());
                }).build()));

        // Ring of Defense — les dommages d'un effet de Piège deviennent 0.
        r.register(SimpleScript.of(58641905L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().source().data.isTrap()
                        && (ctx.wouldInflictDamage(ctx.respondingTo(), 0) || ctx.wouldInflictDamage(ctx.respondingTo(), 1)))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) return;
                    for (int p = 0; p < 2; p++) if (ctx.wouldInflictDamage(link, p)) ctx.negateDamage(link, p);
                }).build()));

        // Inferno Reckless Summon — toutes les copies du monstre Invoqué ; l'adversaire fait de même avec l'un des siens.
        r.register(SimpleScript.of(12247206L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> summonedSmall(ctx) != null && theirFaceUp(ctx).findAny().isPresent())
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(summonedSmall(ctx).uid)))   // retenu pour la résolution
                .resolve(SpecialScriptsR::reckless).build()));

        // Armed Dragon LV10 — Sacrifice d'« Armed Dragon LV7 » ; envoyez 1 carte : détruisez les monstres adverses face recto.
        r.register(new SimpleScript(59464593L, List.of(tributing("Armed Dragon LV7"),
                EffectDefinition.builder("storm", IGNITION).threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> faceUp(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> ctx.destroyAll(ctx.state().player(ctx.opponent()).monsters().stream()
                                .filter(CardInstance::isFaceUp).toList())).build())));

        // The Grave of Enkindling — chacun ressuscite un monstre en Défense, à position figée.
        r.register(SimpleScript.of(84136000L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                        && ctx.state().card(d.uid()) != null && ctx.state().card(d.uid()).zone() == ZoneType.GRAVEYARD
                        && ctx.controllerWhenItLeftTheField(ctx.state().card(d.uid())) == ctx.controller())
                        && (!revivable(ctx, 0).isEmpty() || !revivable(ctx, 1).isEmpty()))
                .resolve(ctx -> {
                    CardInstance[] chosen = new CardInstance[2];
                    for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                        List<CardInstance> options = revivable(ctx, p);
                        if (!options.isEmpty()) chosen[p] = ctx.select(p, "ygocraft.select.special_summon", options, 1, 1).getFirst();
                    }
                    for (int p = 0; p < 2; p++)
                        if (chosen[p] != null && ctx.specialSummon(chosen[p], p, BattlePosition.FACE_UP_DEFENSE))
                            ctx.lockPositionUntilTurn(chosen[p], Integer.MAX_VALUE);
                }).build()));
    }

    private static EffectDefinition tributing(String name) {
        return EffectDefinition.builder("tribute", CONTINUOUS)
                .summonProcedure((ctx, mats) -> mats.size() == 1 && Filters.hasName(mats.getFirst(), name)).build();
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean faceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static Stream<CardInstance> monsters(EffectContext ctx) {
        return Stream.concat(ctx.state().player(0).monsters().stream(), ctx.state().player(1).monsters().stream());
    }

    private static boolean isSpellcaster(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.SPELLCASTER;
    }

    private static int mySpellcasters(EffectContext ctx) {
        return (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && isSpellcaster(ctx, c)).count();
    }

    private static boolean controls(EffectContext ctx, String name) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, name));
    }

    private static List<CardInstance> otherHeroes(EffectContext ctx) {
        return monsters(ctx).filter(c -> c.isFaceUp() && Filters.isArchetype(c, "Elemental HERO")
                && !Filters.hasName(c, BURSTINATRIX)).toList();
    }

    /** « by battle » : le monstre {@code attacking} détruirait le porteur du Blaster dans ce combat. */
    private static boolean beatsBlasterHolder(EffectContext ctx, CardInstance attacking) {
        CardInstance m = ctx.equippedMonster(ctx.source());
        if (m == null || m.controller() != ctx.controller() || attacking == null || attacking == m) return false;
        if (ctx.attacker() != m && ctx.attackTarget() != m) return false;
        int atk = ctx.effectiveAtk(attacking);
        return m.position().isAttack() ? atk >= ctx.effectiveAtk(m) : atk > ctx.effectiveDef(m);
    }

    private static CardInstance summonedSmall(EffectContext ctx) {
        List<CardInstance> mine = ctx.recentEvents().stream()
                .filter(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.controller() && s.type().isSpecial())
                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid())).toList();
        if (mine.size() != 1) return null;
        CardInstance c = mine.getFirst();
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.effectiveAtk(c) <= 1500 ? c : null;
    }

    private static Stream<CardInstance> theirFaceUp(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp);
    }

    private static List<CardInstance> copies(EffectContext ctx, int player, String name) {
        PlayerState p = ctx.state().player(player);
        return Stream.of(p.hand(), p.deck(), p.graveyard()).flatMap(List::stream)
                .filter(c -> c.data.isMonster() && c.data.name().equals(name) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void reckless(EffectContext ctx) {
        CardInstance summoned = ctx.state().card(ctx.costValue());
        List<CardInstance> picked = new ArrayList<>();
        List<Integer> players = new ArrayList<>();
        List<BattlePosition> positions = new ArrayList<>();
        for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
            String name;
            if (p == ctx.controller()) name = summoned == null ? null : summoned.data.name();   // même si elle est déjà partie
            else {
                List<CardInstance> up = theirFaceUp(ctx).toList();
                name = up.isEmpty() ? null : ctx.select(p, "ygocraft.select.reckless_monster", up, 1, 1).getFirst().data.name();
            }
            if (name == null) continue;
            int free = (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == p).count();
            List<CardInstance> options = copies(ctx, p, name);
            int n = Math.min(free, options.size());
            if (n == 0) continue;
            for (CardInstance c : options.size() > n ? ctx.select(p, "ygocraft.select.special_summon", options, n, n) : options) {
                picked.add(c);
                players.add(p);
                positions.add(p == ctx.controller() ? BattlePosition.FACE_UP_ATTACK : ctx.choosePosition(p, c));
            }
        }
        boolean[] fromDeck = new boolean[2];
        for (int i = 0; i < picked.size(); i++) {
            fromDeck[players.get(i)] |= picked.get(i).zone() == ZoneType.DECK;
            ctx.specialSummon(picked.get(i), players.get(i), positions.get(i));
        }
        for (int p = 0; p < 2; p++) if (fromDeck[p]) ctx.shuffleDeck(p);
    }

    private static List<CardInstance> revivable(EffectContext ctx, int player) {
        return ctx.state().player(player).graveyard().stream()
                .filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }
}
