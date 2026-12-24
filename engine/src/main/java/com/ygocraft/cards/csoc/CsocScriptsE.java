package com.ygocraft.cards.csoc;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ygocraft.cards.csoc.CsocScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** CSOC, lot E : Magies, Pièges et les trois monstres à Jeton. */
final class CsocScriptsE {
    private CsocScriptsE() {}

    static final CardData IVY_TOKEN = token(30069399L, "Ivy Token", 0);
    static final CardData SEED_TOKEN = token(38041941L, "Seed Token", 0);
    static final CardData NEEDLE_TOKEN = token(74440056L, "Needle Token", 500);

    private static CardData token(long id, String name, int stats) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.PLANT, 1, stats, stats), "");
    }

    /** Invoque le Jeton en Défense chez l'adversaire et le renvoie (null s'il n'a pas pu). */
    private static CardInstance tokenForFoe(EffectContext ctx, CardData token) {
        List<CardInstance> before = List.copyOf(foe(ctx).monsters());
        if (!ctx.specialSummonToken(token, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE)) return null;
        return foe(ctx).monsters().stream().filter(c -> !before.contains(c)).findFirst().orElse(null);
    }

    private static boolean caster(EffectContext ctx, int player) {
        return ctx.state().player(player).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.SPELLCASTER);
    }

    private static List<CardInstance> morphtronics(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters((x, c) -> Filters.isArchetype(c, "Morphtronic"));
    }

    private static boolean higherFoe(EffectContext ctx) { return battling(ctx) != null; }

    /** {votre monstre, monstre adverse à l'ATK supérieure} du combat en cours, sinon null. */
    private static CardInstance[] battling(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (a == null || d == null) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : d, theirs = mine == a ? d : a;
        if (mine.controller() != ctx.controller() || theirs.controller() == ctx.controller()
                || mine.zone() != ZoneType.MONSTER_ZONE || theirs.zone() != ZoneType.MONSTER_ZONE
                || ctx.effectiveAtk(theirs) <= ctx.effectiveAtk(mine)) return null;
        return new CardInstance[]{mine, theirs};
    }

    private static List<CardInstance> zombiesFromFoeGrave(EffectContext ctx) {
        return ctx.recentEvents().stream()
                .map(e -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() ? ctx.state().card(s.uid()) : null)
                .filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && c.owner == ctx.opponent()
                        && ctx.arrivedFrom(c) == ZoneType.GRAVEYARD && ctx.race(c) == MonsterRace.ZOMBIE).toList();
    }

    private static List<CardInstance> fallen(EffectContext ctx) {
        return ctx.recentEvents().stream()
                .map(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() ? ctx.state().card(d.uid()) : null)
                .filter(c -> c != null && ctx.positionWhenDestroyedByBattle(c) != null
                        && ctx.canBeSpecialSummoned(c, ctx.controllerWhenItLeftTheField(c))).toList();
    }

    private static boolean onField(CardInstance c) { return c.zone().isOnField(); }

    private static boolean seedPlant(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT
                && ctx.level(c) <= 4 && !Filters.hasName(c, "Seed of Flame") && ctx.canBeSpecialSummoned(c, ctx.controller());
    }

    static void register(CardScriptRegistry r) {
        // Card Rotator — Send 1 card from your hand to the Graveyard. Change the battle positions of all monsters your opponent
        // controls. (Face-down Defense Position monsters are flipped to face-up Attack Position.)
        add(r, 72767833L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !foe(ctx).monsters().isEmpty())
                .cost(Cost.choose("ygocraft.select.send_to_grave",
                        ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> List.copyOf(foe(ctx).monsters()).forEach(m -> ctx.changePosition(m,
                        m.position() == BattlePosition.FACE_UP_ATTACK ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK))));

        // Factory of 100 Machines — Remove from play all "Morphtronic" monsters from your Graveyard. Target face-up Machine-Type
        // monster you control gains 200 ATK for each card removed, until the End Phase.
        add(r, 7030340L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.damageNotYetCalculated() && !morphtronics(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> ownMonster(ctx, c) && ctx.race(c) == MonsterRace.MACHINE))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    List<CardInstance> gone = morphtronics(ctx);
                    gone.forEach(ctx::banish);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.modifyStatsUntil(t, 200 * gone.size(), 0, EffectContext.Until.END_OF_TURN);
                }));

        // Secret Village of the Spellcasters — If only you control a Spellcaster monster, your opponent cannot activate Spell
        // Cards. If you control no Spellcaster monsters, you cannot activate Spell Cards.
        add(r, 68462976L, on("activate", CARD_ACTIVATION),
                rule("village", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> {
                    if (!c.data.isSpell()) return false;
                    boolean mine = caster(ctx, ctx.controller());
                    return c.controller() == ctx.controller() ? !mine : mine && !caster(ctx, ctx.opponent());
                }));

        // Omega Goggles — Equip only to a monster you control. Once per turn, you can look at 1 random card in your opponent's
        // hand. The equipped monster cannot attack the turn you activate this effect.
        add(r, 4857085L, List.of(
                MrdScripts.equipActivation(Filters.faceUpMonster().and(Filters.controlledByYou()), 0, 0),
                LobScripts.equipOnlyTo((ctx, m) -> m.controller() == ctx.controller()),
                on("goggles", IGNITION).oncePerTurn()
                        .condition(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && m.attacksThisTurn() == 0 && !foe(ctx).hand().isEmpty();
                        })
                        .cost(Cost.of(ctx -> true, ctx -> ctx.forbidAttackUntilTurn(ctx.equippedMonster(ctx.source()), ctx.state().turnNumber())))
                        .resolve(ctx -> {
                            List<CardInstance> hand = foe(ctx).hand();
                            if (!hand.isEmpty())
                                ctx.selectRevealed("ygocraft.select.omega_goggles", List.of(hand.get(ctx.randomIndex(hand.size()))), 1, 1);
                        }).build()));

        // Battle Mania — Activate only during your opponent's Standby Phase. All face-up monsters your opponent controls are
        // changed to Attack Position, and cannot change their battle positions this turn. All monsters your opponent currently
        // controls must attack this turn, if able.
        add(r, 31245780L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().phase() == Phase.STANDBY
                        && !foe(ctx).monsters().isEmpty())
                .resolve(ctx -> {
                    Map<Integer, Integer> present = new HashMap<>();
                    for (CardInstance m : List.copyOf(foe(ctx).monsters())) {
                        if (m.isFaceUp()) {
                            ctx.changePosition(m, BattlePosition.FACE_UP_ATTACK);
                            ctx.lockPositionThisTurn(m);
                        }
                        present.put(m.uid, m.incarnation());
                    }
                    ctx.restrictThisTurn(RestrictionKind.MUST_ATTACK, (c2, c) -> Integer.valueOf(c.incarnation()).equals(present.get(c.uid)));
                }));

        // Confusion Chaff — Activate only when your opponent declares a second direct attack during the same Battle Phase.
        // Conduct battle between the attacking monster and the first monster that attacked directly (other effects cannot be
        // activated during this battle).
        // shortcut: les effets restent activables pendant ce combat ; à fermer si le moteur sait verrouiller une Damage Step.
        add(r, 67630339L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> {
                    List<CardInstance> direct = ctx.directAttackersThisBattlePhase();
                    CardInstance a = ctx.attacker();
                    return direct.size() == 2 && a != null && ctx.attackTarget() == null && a.controller() == ctx.opponent()
                            && direct.get(0) != null && direct.get(0) != a && direct.get(0).zone() == ZoneType.MONSTER_ZONE
                            && direct.get(0).controller() == a.controller();
                })
                .resolve(ctx -> {
                    List<CardInstance> direct = ctx.directAttackersThisBattlePhase();
                    if (!direct.isEmpty()) ctx.retargetAttackToOwn(direct.get(0));
                }));

        // Prideful Roar — During damage calculation, if your monster battles an opponent's monster with a higher ATK: Pay LP
        // equal to the difference in ATK; your monster gains ATK equal to that difference +300, during damage calculation only.
        add(r, 66518841L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && higherFoe(ctx))
                .cost(Cost.of(ctx -> {
                    CardInstance[] b = battling(ctx);
                    return b != null && me(ctx).lifePoints() > ctx.effectiveAtk(b[1]) - ctx.effectiveAtk(b[0]);
                }, ctx -> {
                    CardInstance[] b = battling(ctx);
                    int diff = ctx.effectiveAtk(b[1]) - ctx.effectiveAtk(b[0]);
                    ctx.setCostValue(diff);
                    ctx.payLifePoints(diff);
                }))
                .resolve(ctx -> {
                    CardInstance a = ctx.attacker(), d = ctx.attackTarget();
                    if (a == null || d == null) return;
                    ctx.modifyStatsUntil(a.controller() == ctx.controller() ? a : d, ctx.costValue() + 300, 0,
                            EffectContext.Until.END_OF_DAMAGE_STEP);
                }));

        // Trap of the Imperial Tomb — When a Zombie monster(s) is Special Summoned from your opponent's GY to your field:
        // Target 2 cards on the field; destroy them.
        add(r, 80955168L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !zombiesFromFoeGrave(ctx).isEmpty())
                .target(new Targeting(2, 2, (ctx, c) -> onField(c) && c != ctx.source()))
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .destroysSpellTraps(ctx -> ctx.targets().stream().anyMatch(c -> c.zone() != ZoneType.MONSTER_ZONE))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // DNA Checkup — Select 1 face-down monster you control. Your opponent declares 2 Attributes. Reveal the selected
        // monster. If its Attribute is one of the declared Attributes, your opponent draws 2 cards. If not, you draw 2 cards.
        add(r, 27340877L, on("activate", CARD_ACTIVATION).drawsCards()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp() && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.isFaceUp()) return;
                    List<Attribute> left = new ArrayList<>(List.of(Attribute.values()));
                    List<Attribute> said = new ArrayList<>();
                    for (int i = 0; i < 2; i++)
                        said.add(left.remove(ctx.chooseOption(ctx.opponent(), "ygocraft.select.declare_attribute",
                                left.stream().map(a -> "ygocraft.attribute." + a.name().toLowerCase(java.util.Locale.ROOT)).toList())));
                    ctx.reveal(t);
                    ctx.draw(said.stream().anyMatch(a -> ctx.hasAttribute(t, a)) ? ctx.opponent() : ctx.controller(), 2);
                }));

        // Gozen Match — Each player can only control 1 Attribute of monster. Send all other face-up monsters they control to the GY.
        add(r, 53334471L, on("activate", CARD_ACTIVATION),
                rule("gozen", RestrictionKind.ONE_ATTRIBUTE_PER_PLAYER, com.ygocraft.engine.effect.EffectParts.CardFilter.ANY));

        // Giant Trap Hole — When 2 or more monsters are Special Summoned at the same time: Destroy all monsters on the field.
        // shortcut: « au même moment » = dans le même lot d'événements (deux maillons d'une chaîne comptent ensemble).
        add(r, 80723580L, on("activate", CARD_ACTIVATION).threatensMonsters()
                .condition(ctx -> ctx.recentEvents().stream()
                        .filter(e -> e instanceof DuelEvent.Summoned s && s.type().isSpecial()).count() >= 2)
                .resolve(ctx -> ctx.destroyAll(List.copyOf(fieldMonsters(ctx)))));

        // Treacherous Trap Hole — If you have no Trap Cards in your Graveyard: Target 2 monsters on the field; destroy those targets.
        add(r, 99590524L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> me(ctx).graveyard().stream().noneMatch(c -> c.data.isTrap()))
                .target(new Targeting(2, 2, Filters.monsterOnField()))
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Time Machine — When a monster is destroyed by battle and sent to the GY: Special Summon that monster to the same field
        // it was on, in the same battle position it was in when destroyed.
        add(r, 80987696L, on("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> !fallen(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.time_machine", CsocScriptsE::fallen, 1,
                        (ctx, chosen) -> ctx.setCostValue(chosen.getFirst().uid)))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.costValue());
                    BattlePosition pos = m == null ? null : ctx.positionWhenDestroyedByBattle(m);
                    if (pos != null) ctx.specialSummon(m, ctx.controllerWhenItLeftTheField(m), pos);
                }));

        // Virus Cannon — Tribute any number of monsters, except Tokens; your opponent sends an equal number of Spells from their
        // Deck to the GY (or all their Spells, if lower than the number of Tributes).
        add(r, 54591086L, on("activate", CARD_ACTIVATION)
                .cost(Cost.chooseUpTo("ygocraft.select.tribute",
                        ctx -> me(ctx).monsters().stream().filter(c -> !c.isToken() && ctx.canBeTributed(c)).toList(), 10,
                        (ctx, chosen) -> { ctx.setCostValue(chosen.size()); chosen.forEach(ctx::tribute); }))
                .resolve(ctx -> {
                    List<CardInstance> spells = foe(ctx).deck().stream().filter(c -> c.data.isSpell()).toList();
                    int n = Math.min(ctx.costValue(), spells.size());
                    List<CardInstance> sent = spells.size() > n
                            ? ctx.select(ctx.opponent(), "ygocraft.select.virus_cannon", spells, n, n) : spells;
                    sent.forEach(ctx::sendToGraveyard);
                    ctx.shuffleDeck(ctx.opponent());
                }));

        // Wall of Ivy — FLIP: Special Summon 1 "Ivy Token" (Plant-Type/EARTH/Level 1/ATK 0/DEF 0) in Defense Position to your
        // opponent's side of the field. When this Token is destroyed, its controller takes 300 damage.
        add(r, 30069398L, on("flip", FLIP).specialSummons()
                .resolve(ctx -> {
                    CardInstance token = tokenForFoe(ctx, IVY_TOKEN);
                    if (token != null) ctx.whenDestroyed(token, c2 -> c2.inflictDamage(c2.controllerWhenItLeftTheField(token), 300));
                }));

        // Seed of Flame — When this card you control is destroyed by a card effect and sent to your Graveyard: You can target 1
        // Level 4 or lower Plant-Type monster in your Graveyard, except "Seed of Flame"; Special Summon that target, and if you
        // do, Special Summon 1 "Seed Token" (Plant-Type/EARTH/Level 1/ATK 0/DEF 0) to your opponent's side of the field in
        // Defense Position. This Token cannot be Tributed for a Tribute Summon.
        add(r, 38041940L, on("seed", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner
                        && ctx.recentEvents().stream().anyMatch(x -> x instanceof DuelEvent.CardMoved m && m.uid() == d.uid()
                        && m.from() == ZoneType.MONSTER_ZONE))
                .target(Targeting.exactly(1, CsocScriptsE::seedPlant))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    CardInstance token = tokenForFoe(ctx, SEED_TOKEN);
                    if (token != null) ctx.forbidTribute(token, true);
                }));

        // Cactus Fighter — If this card destroys an opponent's monster by battle, Special Summon 1 "Needle Token" (Plant-Type/
        // EARTH/Level 1/ATK 500/DEF 500) to your opponent's side of the field in Defense Position.
        add(r, 74440055L, on("needle", TRIGGER).specialSummons().allowedInDamageStep()
                .when((ctx, e) -> killed(ctx, e, ctx.source()) != null)
                .resolve(ctx -> tokenForFoe(ctx, NEEDLE_TOKEN)));
    }
}
