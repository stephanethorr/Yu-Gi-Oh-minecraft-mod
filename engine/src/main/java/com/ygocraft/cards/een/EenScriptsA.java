package com.ygocraft.cards.een;

import com.ygocraft.cards.crv.CrvScriptsE;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static com.ygocraft.cards.een.EenScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** EEN, lot A : cartes entièrement couvertes par les primitives existantes. */
final class EenScriptsA {
    private EenScriptsA() {}

    static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    static boolean hasZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    static List<CardInstance> named(List<CardInstance> cards, String name) {
        return cards.stream().filter(c -> Filters.hasName(c, name)).toList();
    }

    static boolean controlsFaceUp(EffectContext ctx, String name) {
        return named(me(ctx).monsters(), name).stream().anyMatch(CardInstance::isFaceUp);
    }

    /** « When this card destroys an opponent's monster by battle and sends it to the GY » : la victime de {@code e}, sinon null. */
    static CardInstance battleVictim(EffectContext ctx, CardInstance killer, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return null;
        return ctx.destroyedByBattleThisTurn(killer).stream().filter(c -> c.uid == d.uid()).findFirst().orElse(null);
    }

    static boolean destroyedByBattleToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** Invoque 1 des {@code options} (choix, puis position) ; mélange le Deck si elle en vient. */
    static void summonOne(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || !hasZone(ctx)) return;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        BattlePosition pos = ctx.choosePosition(m);
        boolean fromDeck = m.zone() == ZoneType.DECK;
        ctx.specialSummon(m, ctx.controller(), pos);
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    static List<CardInstance> summonableFromDeck(EffectContext ctx, String name) {
        return named(me(ctx).deck(), name).stream().filter(ctx::canBeSpecialSummoned).toList();
    }

    private static final List<String> OJAMA_TRIO = List.of("Ojama Green", "Ojama Yellow", "Ojama Black");

    private static List<CardInstance> faceUpOjamas(EffectContext ctx, CardInstance except) {
        return ctx.state().monstersOnField().stream()
                .filter(c -> c != except && c.isFaceUp() && Filters.isArchetype(c, "Ojama")).toList();
    }

    private static List<CardInstance> attackLevel3(EffectContext ctx) {
        return ctx.state().monstersOnField().stream()
                .filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK && ctx.level(c) == 3).toList();
    }

    private static boolean sameName(CardInstance a, CardInstance b) {
        return Filters.hasName(a, b.data.name()) || Filters.hasName(b, a.data.name());
    }

    private static List<CardInstance> namesakesInDeck(EffectContext ctx, CardInstance m) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && sameName(c, m) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Monstre face recto de Niveau 3 ou moins attaqué par cette carte (Nanobreaker), sinon null. */
    private static CardInstance weakTarget(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return ctx.attacker() == ctx.source() && t != null && faceUp(t) && ctx.level(t) >= 1 && ctx.levelAtMost(t, 3) ? t : null;
    }

    static void register(CardScriptRegistry r) {
        // King's Knight — When this card is Normal Summoned while you control "Queen's Knight": You can Special Summon 1 "Jack's
        // Knight" from your Deck.
        add(r, SimpleScript.of(64788463L, EffectDefinition.builder("knights", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> hasZone(ctx) && controlsFaceUp(ctx, "Queen's Knight") && !summonableFromDeck(ctx, "Jack's Knight").isEmpty())
                .resolve(ctx -> summonOne(ctx, summonableFromDeck(ctx, "Jack's Knight"))).build()));

        // Elemental HERO Bladedge — Piercing battle damage.
        add(r, SimpleScript.of(59793705L, EffectDefinition.builder("pierce", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.PIERCING, Filters.self()).build()));

        // Reborn Zombie — While you have no cards in your hand and this card is in Attack Position, it cannot be destroyed by battle.
        add(r, SimpleScript.of(23421244L, EffectDefinition.builder("reborn", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source() && me(ctx).hand().isEmpty()
                        && c.position().isAttack()).build()));

        // W-Wing Catapult — Union pour "V-Tiger Jet" : +400 ATK/DEF, détruite à sa place (combat ou effet).
        add(r, new SimpleScript(96300057L, MfcScripts.union(Set.of("V-Tiger Jet"), 400, 400, false, false)));

        // Hydrogeddon — When this card destroys an opponent's monster by battle and sends it to the GY: You can Special Summon 1
        // "Hydrogeddon" from your Deck.
        add(r, SimpleScript.of(22587018L, EffectDefinition.builder("hydro", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> {
                    CardInstance v = faceUp(ctx.source()) ? battleVictim(ctx, ctx.source(), e) : null;
                    return v != null && ctx.controllerWhenItLeftTheField(v) == ctx.opponent();
                })
                .condition(ctx -> hasZone(ctx) && !summonableFromDeck(ctx, "Hydrogeddon").isEmpty())
                .resolve(ctx -> summonOne(ctx, summonableFromDeck(ctx, "Hydrogeddon"))).build()));

        // Oxygeddon — If this card is destroyed by battle with a Pyro monster and sent to the GY: Each player takes 800 damage.
        add(r, SimpleScript.of(58071123L, EffectDefinition.builder("oxygen", EffectType.TRIGGER).inflictsDamage(DamageThreat.BOTH)
                .when((ctx, e) -> destroyedByBattleToGraveyard(ctx, e) && ctx.state().allCards().stream()
                        .anyMatch(k -> k.data.isMonster() && ctx.race(k) == MonsterRace.PYRO && battleVictim(ctx, k, e) != null))
                .resolve(ctx -> { for (int p = 0; p < 2; p++) ctx.inflictDamage(p, 800); }).build()));

        // Etoile Cyber — If this card attacks your opponent directly, it gains 500 ATK during the Damage Step only.
        add(r, SimpleScript.of(11460577L, EffectDefinition.builder("etoile", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> ctx.state().battleStep() == BattleStep.DAMAGE && ctx.attacker() == ctx.source()
                        && ctx.attackTarget() == null ? 500 : 0, ctx -> 0).build()));

        // B.E.S. Tetran — comme Crystal Core, puis : Once per turn, you can remove 1 counter on this card to destroy 1 Spell or
        // Trap Card on the field. (Cible, comme EDOPro.)
        add(r, new SimpleScript(44954628L, CrvScriptsE.besAnd(EffectDefinition.builder("tetran_fire", EffectType.IGNITION).oncePerTurn()
                .destroysTargets().threatensTraps((ctx, p) -> ctx.target(0).data.isTrap() && ctx.target(0).controller() == p)
                .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER) > 0, ctx -> ctx.setCardCounter(ctx.source(),
                        CrvScriptsE.COUNTER, ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER) - 1)))
                .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Nanobreaker — If this card attacks a face-up Level 3 or lower monster, destroy the monster immediately with this card's
        // effect without applying damage calculation. (Début du Damage Step, comme EDOPro : un monstre face verso n'est pas concerné.)
        add(r, SimpleScript.of(70948327L, EffectDefinition.builder("nano", EffectType.TRIGGER).threatensMonsters()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && weakTarget(ctx) != null)
                .resolve(ctx -> { if (weakTarget(ctx) != null) ctx.destroy(weakTarget(ctx)); }).build()));

        // Scarr, Scout of Dark World — When this card is destroyed by battle and sent to the Graveyard: Add 1 Level 4 or lower
        // "Dark World" monster from your Deck to your hand.
        add(r, SimpleScript.of(5498296L, EffectDefinition.builder("scout", EffectType.TRIGGER)
                .when(EenScriptsA::destroyedByBattleToGraveyard)
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.levelAtMost(c, 4)
                            && Filters.isArchetype(c, "Dark World")).toList();
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Chthonian Alliance — The equipped monster gains 800 ATK for each other face-up monster on the field that has the same
        // name it does.
        add(r, new SimpleScript(46910446L, List.of(MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("alliance", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), ctx -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null ? 0 : 800 * (int) ctx.state().monstersOnField().stream()
                            .filter(c -> c != m && c.isFaceUp() && sameName(c, m)).count();
                }, ctx -> 0).build())));

        // Pot of Avarice — Target 5 monsters in your GY; shuffle all 5 into the Deck, then draw 2 cards. (2 cartes dans le Deck à
        // l'activation, comme EDOPro ; les monstres d'Extra Deck retournent dans l'Extra Deck.)
        add(r, SimpleScript.of(67169062L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .target(Targeting.exactly(5, Filters.monsterInGraveyard().and(Filters.ownedByYou())))
                .resolve(ctx -> {
                    if (!ctx.targets().stream().allMatch(ctx::isStillValidTarget)) return;
                    ctx.targets().forEach(ctx::sendToDeckTop);
                    if (me(ctx).graveyard().stream().anyMatch(ctx.targets()::contains)) return;       // Necrovalley
                    ctx.shuffleDeck(ctx.controller());
                    ctx.then();
                    ctx.draw(ctx.controller(), 2);
                }).build()));

        // Dark World Lightning — Target 1 Set card on the field; destroy that target, then discard 1 card. (La défausse est un
        // effet : elle déclenche les monstres « Dark World ».)
        add(r, SimpleScript.of(93554166L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysTargets().makesDiscard()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .threatensTraps((ctx, p) -> ctx.target(0).data.isTrap() && ctx.target(0).controller() == p)
                .destroysSpellTraps(ctx -> !ctx.targets().isEmpty() && !ctx.target(0).data.isMonster())
                .condition(ctx -> me(ctx).hand().stream().anyMatch(c -> c != ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c != ctx.source()))
                .resolve(ctx -> {
                    List<CardInstance> hand = me(ctx).hand();
                    List<CardInstance> chosen = hand.isEmpty() ? List.of() : ctx.select("ygocraft.select.discard_one", hand, 1, 1);
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.destroy(t);
                    ctx.then();
                    chosen.forEach(ctx::discard);
                }).build()));

        // Ojamagic — If this card is sent from the hand or field to the GY: Add 1 each of "Ojama Green", "Ojama Yellow" and
        // "Ojama Black" from your Deck to your hand. (Les trois ou rien ; l'activer ne fait rien d'autre.)
        add(r, new SimpleScript(24643836L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("ojamagic", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && (m.from() == ZoneType.HAND || m.from().isOnField()))
                        .resolve(ctx -> {
                            List<CardInstance> trio = new ArrayList<>();
                            for (String n : OJAMA_TRIO) named(me(ctx).deck(), n).stream().findFirst().ifPresent(trio::add);
                            if (trio.size() < 3) return;
                            trio.forEach(ctx::returnToHand);
                            ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Ojamuscle — Select 1 face-up "Ojama King". Destroy all "Ojama" monsters on the field, except the selected "Ojama King". It
        // gains 1000 ATK for each monster destroyed this way. (Monstres face recto, comme EDOPro.)
        add(r, SimpleScript.of(98259197L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters()
                .target(Targeting.exactly(1, (ctx, c) -> faceUp(c) && Filters.hasName(c, "Ojama King") && !faceUpOjamas(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance king = ctx.target(0);
                    List<CardInstance> doomed = faceUpOjamas(ctx, king);
                    ctx.destroyAll(doomed);
                    int n = (int) doomed.stream().filter(c -> !ctx.state().monstersOnField().contains(c)).count();
                    if (n > 0 && ctx.isStillValidTarget(king) && king.isFaceUp()) ctx.modifyStats(king, 1000 * n, 0);
                }).build()));

        // Level Limit - Area A — Change all face-up Level 3 or lower monsters to Attack Position. (Continu : ils y restent.)
        add(r, new SimpleScript(54976796L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("area_a", EffectType.CONTINUOUS).restriction(RestrictionKind.FORCED_ATTACK,
                        (ctx, c) -> faceUp(c) && ctx.level(c) >= 1 && ctx.levelAtMost(c, 3)).build())));

        // Feather Wind — When a Spell/Trap Card is activated while you control a face-up "Elemental HERO Avian": Negate the
        // activation and destroy it.
        add(r, SimpleScript.of(71060915L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.effect().type() == CARD_ACTIVATION && !link.source().data.isMonster()
                            && controlsFaceUp(ctx, "Elemental HERO Avian");
                })
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));

        // The Forces of Darkness — Target 2 "Dark World" monsters in your Graveyard; add those targets to your hand.
        add(r, SimpleScript.of(29826127L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(2, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> Filters.isArchetype(c, "Dark World"))))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)).build()));

        // Simultaneous Loss — Each player sends the top card of their Deck to the Graveyard.
        add(r, SimpleScript.of(92219931L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !me(ctx).deck().isEmpty() && !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .resolve(ctx -> { for (int p = 0; p < 2; p++) ctx.sendTopOfDeckToGraveyard(p, 1); }).build()));

        // Weed Out — Pay 500 Life Points. Destroy all face-up Attack Position Level 3 monsters.
        add(r, SimpleScript.of(28604635L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(Cost.payLp(500))
                .threatensMonsters((ctx, below) -> !attackLevel3(ctx).isEmpty())
                .condition(ctx -> !attackLevel3(ctx).isEmpty())
                .resolve(ctx -> ctx.destroyAll(attackLevel3(ctx))).build()));

        // The League of Uniform Nomenclature — Select 1 face-up Level 2 or lower Normal Monster you control to activate this card.
        // Special Summon as many cards as possible from your Deck with the same name as the selected monster.
        add(r, SimpleScript.of(55008284L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(EenScriptsA::hasZone)
                .target(Targeting.exactly(1, (ctx, c) -> faceUp(c) && c.controller() == ctx.controller() && c.isNormalMonster()
                        && ctx.levelAtMost(c, 2) && !namesakesInDeck(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int room = (int) IntStream.range(0, 5).filter(me(ctx)::monsterZoneUsable).count();
                    List<CardInstance> chosen = namesakesInDeck(ctx, t).stream().limit(room).toList();
                    List<BattlePosition> pos = chosen.stream().map(ctx::choosePosition).toList();     // questions avant toute modification
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), pos.get(i));
                    if (!chosen.isEmpty()) ctx.shuffleDeck(ctx.controller());
                }).build()));
    }
}
