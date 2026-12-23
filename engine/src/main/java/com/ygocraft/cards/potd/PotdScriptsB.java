package com.ygocraft.cards.potd;

import com.ygocraft.cards.crv.CrvScriptsC;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.potd.PotdScripts.add;
import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** POTD, lot A, Magies et Pièges. */
public final class PotdScriptsB {
    private PotdScriptsB() {}

    private static final ThreadLocal<Boolean> COMPARING = ThreadLocal.withInitial(() -> false);   // Dark City lit l'ATK sans se compter
    private static final CardData SERAPHIM_TOKEN = token(16946850L, "Synthetic Seraphim Token", Attribute.LIGHT, MonsterRace.FAIRY, 1, 300);

    static boolean alien(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Alien"); }

    /** Cette carte Posée vient d'être détruite et envoyée au Cimetière. */
    private static boolean destroyedWhileSet(EffectContext ctx, DuelEvent e) {
        CardInstance self = ctx.source();
        return e instanceof DuelEvent.CardMoved m && m.uid() == self.uid && m.to() == ZoneType.GRAVEYARD && m.from().isOnField()
                && self.zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(self) && !ctx.wasFaceUpWhenItLeftTheField(self);
    }

    /** Le monstre lié à cette carte (compteur « uid + 1 ») est détruit s'il est encore sur le Terrain. */
    public static void destroyLinked(EffectContext ctx) {
        int link = ctx.previousCardCounter(ctx.source(), "linked");
        CardInstance m = link == 0 ? null : ctx.state().card(link - 1);
        if (m != null && m.zone() == ZoneType.MONSTER_ZONE && ctx.cardCounter(m, "linked_by") == ctx.source().uid + 1) ctx.destroy(m);
    }

    public static void link(EffectContext ctx, CardInstance m) {
        ctx.setCardCounter(ctx.source(), "linked", m.uid + 1);
        ctx.setCardCounter(m, "linked_by", ctx.source().uid + 1);
    }

    public static EffectDefinition leftDestroysLinked() {
        return EffectDefinition.builder("left", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField()
                        && ctx.previousCardCounter(ctx.source(), "linked") > 0)
                .resolve(PotdScriptsB::destroyLinked).build();
    }

    public static EffectDefinition linkedDestroysThis() {
        return EffectDefinition.builder("monster_destroyed", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && ctx.cardCounter(ctx.source(), "linked") == d.uid() + 1)
                .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }).build();
    }

    /** Condition de {@link CrvScriptsC#fuse} : un monstre Fusion {@code kind} de l'Extra Deck a ses Matériels (main + Terrain, ou Terrain + Cimetière). */
    public static boolean canFuse(EffectContext ctx, CardFilter kind, boolean fieldOrGrave) {
        if (ctx.isRuleActive(RestrictionKind.NO_FUSION_SUMMONS)) return false;
        List<CardInstance> pool = new ArrayList<>(me(ctx).monsters());
        if (!fieldOrGrave) pool.addAll(me(ctx).hand());
        else if (ctx.canBanishFromGraveyard(ctx.controller())) pool.addAll(me(ctx).graveyard());
        List<CardData> materials = pool.stream().filter(c -> c.data.isMonster()).map(ctx::materialData).toList();
        return me(ctx).extraDeck().stream().anyMatch(f -> f.data.monster().frame() == MonsterFrame.FUSION && kind.test(ctx, f)
                && (!MaterialRules.darkFusionOnly(f.data) || Filters.hasName(ctx.source(), "Dark Fusion"))
                && MaterialRules.fusionPossible(f.data, materials));
    }

    private static boolean controlsHero(EffectContext ctx) { return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && hero(c)); }

    private static List<CardInstance> smallHeroes(EffectContext ctx) {
        return summonable(ctx, me(ctx).hand(), c -> hero(c) && ctx.level(c) <= 4);
    }

    private static List<CardInstance> elementalHeroes(EffectContext ctx) {
        return summonable(ctx, me(ctx).hand(), c -> Filters.isArchetype(c, "Elemental HERO"));
    }

    private static List<CardInstance> quickPlays(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isSpell() && c.data.spellType() == SpellType.QUICK_PLAY).toList();
    }

    private static List<CardInstance> fallenHeroes(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && hero(c)
                && (ctx.destroyedOnFieldThisTurn(c) || ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid))
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean myHeroDestroyedByOpponent(EffectContext ctx) {
        return ctx.recentEvents().stream().anyMatch(e -> {
            CardInstance c = e instanceof DuelEvent.CardDestroyed d && !d.byBattle() ? ctx.state().card(d.uid()) : null;
            return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && hero(c)
                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.destroyedBy(c) == ctx.opponent();
        });
    }

    private static List<CardInstance> aliensOfLevel(EffectContext ctx, int level) {
        return summonable(ctx, me(ctx).deck(), c -> alien(c) && ctx.level(c) == level);
    }

    static void register(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Magies

        // Cyclone Blade — Equip only to a "Destiny HERO" monster. At the end of the Damage Step, if the equipped monster attacked:
        // Target 1 Spell/Trap Card on the field; destroy that target.
        CardFilter destiny = Filters.faceUpMonster().and((ctx, c) -> hero(c));
        add(r, SimpleScript.of(22147147L, MrdScripts.equipActivation(destiny, 0, 0), LobScripts.equipOnlyTo(destiny),
                EffectDefinition.builder("cyclone", TRIGGER).destroysTargets().destroysSpellTraps(ctx -> true).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && up(ctx.source()) && ctx.equippedMonster(ctx.source()) != null 
                                && ctx.foughtInLastBattle(ctx.equippedMonster(ctx.source()))
                                && ctx.equippedMonster(ctx.source()).controller() == ctx.state().turnPlayer())
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Dark City — When a "Destiny HERO" monster attacks, if its ATK is lower than the ATK of the attack target, the attacking
        // monster gains 1000 ATK during damage calculation only.
        add(r, SimpleScript.of(53527835L, act().build(), EffectDefinition.builder("dark_city", CONTINUOUS)
                .scalingAura((ctx, c) -> c == ctx.attacker() && hero(c), ctx -> {
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                    if (COMPARING.get() || a == null || t == null || ctx.state().damageTiming() != DamageStepTiming.CALCULATION) return 0;
                    COMPARING.set(true);
                    try { return ctx.effectiveAtk(a) < ctx.effectiveAtk(t) ? 1000 : 0; } finally { COMPARING.set(false); }
                }, ctx -> 0).build()));

        // Fake Hero — Special Summon 1 "Elemental HERO" monster from your hand. That monster cannot attack, and returns to the hand
        // during the End Phase.
        add(r, SimpleScript.of(78387742L, act().specialSummons().condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !elementalHeroes(ctx).isEmpty())
                .resolve(ctx -> {
                    CardInstance m = summonOne(ctx, elementalHeroes(ctx));
                    if (m == null) return;
                    ctx.forbidAttackUntilTurn(m, Integer.MAX_VALUE);
                    int stay = m.incarnation();
                    ctx.atEndPhase(c2 -> { if (m.zone() == ZoneType.MONSTER_ZONE && m.incarnation() == stay) c2.returnToHand(m); });
                }).build()));

        // Spell Calling — When this face-down card is destroyed and sent to the Graveyard by the effect of a Spell or Trap Card
        // controlled by your opponent, select 1 Quick-Play Spell Card from your Deck and Set it after showing it to your opponent.
        add(r, SimpleScript.of(41160595L, act().condition(ctx -> false).build(), EffectDefinition.builder("calling", TRIGGER)
                .when((ctx, e) -> destroyedWhileSet(ctx, e) && ctx.destroyedBy(ctx.source()) == ctx.opponent()
                        && ctx.sentToGraveyardBy(ctx.source()) != null && !ctx.sentToGraveyardBy(ctx.source()).isMonster())
                .resolve(ctx -> {
                    if (quickPlays(ctx).isEmpty() || me(ctx).freeSpellTrapZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.add_to_hand", quickPlays(ctx), 1, 1).getFirst();
                    ctx.reveal(c);
                    ctx.setFromHand(c);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Vehicroid Connection Zone — Fusion Summon 1 "Vehicroid" Fusion Monster from your Extra Deck, using monsters from your hand or
        // field as Fusion Materials, and if you do, it cannot be destroyed by card effects, and its effects cannot be negated.
        CardFilter vehicroid = (ctx, c) -> Filters.isArchetype(c, "Vehicroid");
        add(r, SimpleScript.of(23299957L, act().specialSummons().condition(ctx -> canFuse(ctx, vehicroid, false))
                .resolve(ctx -> {
                    CardInstance f = CrvScriptsC.fuse(ctx, vehicroid, false);
                    if (f == null) return;
                    int stay = f.incarnation();
                    for (RestrictionKind k : List.of(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, RestrictionKind.EFFECTS_CANNOT_BE_NEGATED))
                        ctx.restrictUntilEndOfTurn(k, (c2, c) -> c.uid == f.uid && c.incarnation() == stay && c.isFaceUp(), Integer.MAX_VALUE);
                }).build()));

        // D - Spirit — Special Summon 1 Level 4 or lower "Destiny HERO" monster from your hand. You must not control any face-up
        // "Destiny HERO" monsters to activate and to resolve this effect.
        add(r, SimpleScript.of(89899996L, act().specialSummons()
                .condition(ctx -> !controlsHero(ctx) && me(ctx).freeMonsterZone() >= 0 && !smallHeroes(ctx).isEmpty())
                .resolve(ctx -> { if (!controlsHero(ctx)) summonOne(ctx, smallHeroes(ctx)); }).build()));

        // Overload Fusion — Fusion Summon 1 DARK Machine Fusion Monster from your Extra Deck, by banishing Fusion Materials listed on
        // it from your field or GY.
        CardFilter darkMachine = (ctx, c) -> c.data.monster().attribute() == Attribute.DARK && c.data.monster().race() == MonsterRace.MACHINE;
        add(r, SimpleScript.of(3659803L, act().specialSummons().condition(ctx -> canFuse(ctx, darkMachine, true))
                .resolve(ctx -> CrvScriptsC.fuse(ctx, darkMachine, true)).build()));

        // ------------------------------------------------------------------ Pièges Continus

        // Cyber Summon Blaster — Each time a Machine monster(s) is Special Summoned, while this card is already face-up in your Spell &
        // Trap Zone: Inflict 300 damage to your opponent.
        add(r, SimpleScript.of(63477921L, act().build(), EffectDefinition.builder("blaster", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                .allowedInDamageStep()
                .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.Summoned s && s.type().isSpecial() && ctx.state().card(s.uid()) != null
                        && ctx.state().card(s.uid()).isFaceUp() && ctx.race(ctx.state().card(s.uid())) == MonsterRace.MACHINE)
                .resolve(ctx -> { if (up(ctx.source())) ctx.inflictDamage(ctx.opponent(), 300); }).build()));

        // Fossil Excavation — Activate this card by discarding 1 card, then target 1 Dinosaur-Type monster in your Graveyard; Special
        // Summon that target. Negate the effects of that monster on the field. When this card leaves the field, destroy that monster.
        // When that monster is destroyed, destroy this card.
        add(r, SimpleScript.of(23869735L, act().specialSummons().cost(com.ygocraft.cards.mfc.MfcScripts.discardOne())
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> dinosaur(ctx, c) && ctx.canBeSpecialSummoned(c))).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(ctx.source()) || me(ctx).freeMonsterZone() < 0
                                    || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            link(ctx, t);
                            int stay = t.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                    (c2, c) -> c.uid == t.uid && c.incarnation() == stay, Integer.MAX_VALUE);
                        }).build(), leftDestroysLinked(), linkedDestroysThis()));

        // Synthetic Seraphim — Each time a Counter Trap Card is activated, immediately after it resolves, Special Summon 1 "Synthetic
        // Seraphim Token" (Fairy/LIGHT/Level 1/ATK 300/DEF 300).
        // shortcut: sans chaîne, donc Jeton toujours en Défense (l'observateur ne peut rien demander) ; à revoir si une carte l'exige.
        add(r, SimpleScript.of(16946849L, act().build(), EffectDefinition.builder("seraphim", CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.ChainLinkAdded a) {
                CardInstance c = ctx.state().card(a.uid());
                ctx.setCardCounter(ctx.source(), "trap_link_" + a.number(), ctx.isTrapCardActivation(a) && c != null
                        && c.data.trapType() == TrapType.COUNTER ? 1 : 0);
            } else if (e instanceof DuelEvent.ChainLinkResolved res && ctx.cardCounter(ctx.source(), "trap_link_" + res.number()) == 1) {
                ctx.setCardCounter(ctx.source(), "trap_link_" + res.number(), 0);
                if (!res.fizzled() && me(ctx).freeMonsterZone() >= 0)
                    ctx.specialSummonToken(SERAPHIM_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
            }
        }).build()));

        // ------------------------------------------------------------------ Pièges Normaux

        // Destiny Mirage — When a "Destiny HERO" monster you control is destroyed and sent to the Graveyard by an opponent's card
        // effect: Special Summon, to your side of the field, all "Destiny HERO" monsters that were destroyed and sent to either
        // Graveyard this turn.
        add(r, SimpleScript.of(15294090L, act().specialSummons().allowedInDamageStep()
                .condition(ctx -> myHeroDestroyedByOpponent(ctx) && me(ctx).freeMonsterZone() >= 0 && !fallenHeroes(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> all = fallenHeroes(ctx);
                    int free = 5 - me(ctx).monsters().size();
                    if (all.size() > free) all = free == 0 ? List.of() : ctx.select("ygocraft.select.special_summon", all, free, free);
                    List<BattlePosition> positions = new ArrayList<>();
                    for (CardInstance c : all) positions.add(ctx.choosePosition(c));              // tout est choisi avant la 1re Invocation
                    for (int i = 0; i < all.size(); i++) ctx.specialSummon(all.get(i), ctx.controller(), positions.get(i));
                }).build()));

        // D - Chain — Target a "Destiny HERO" monster you control; equip this card to that target. It gains 500 ATK. When it destroys a
        // monster your opponent controls by battle and sends it to the Graveyard: Inflict 500 damage to your opponent.
        add(r, SimpleScript.of(43405287L, act().allowedInDamageStep().target(Targeting.exactly(1, destiny.and(Filters.controlledByYou())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp()) ctx.equip(ctx.source(), ctx.target(0), 500, 0); }).build(),
                EffectDefinition.builder("chain", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && ctx.equippedMonster(ctx.source()) != null && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && ctx.destroyedByBattleThisTurn(ctx.equippedMonster(ctx.source())).stream()
                                .anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));

        // Crop Circles — Send any number of monsters from your side of the field to the Graveyard to activate this card. Select from
        // your Deck 1 "Alien" monster whose Level is equal to the total Levels of the sent monsters, and Special Summon it. If you
        // fail to find a monster to Special Summon, you take 2000 damage.
        add(r, SimpleScript.of(24082387L, act().specialSummons().inflictsDamage(DamageThreat.CONTROLLER)
                .cost(Cost.chooseUpTo("ygocraft.select.send_to_graveyard", ctx -> me(ctx).monsters().stream().filter(c -> !c.isToken()).toList(), 5,
                        (ctx, sent) -> {
                            ctx.setCostValue(sent.stream().filter(c -> c.data.monster().hasLevel()).mapToInt(ctx::level).sum());
                            sent.forEach(ctx::sendToGraveyard);
                        }))
                .resolve(ctx -> { if (summonOne(ctx, aliensOfLevel(ctx, ctx.costValue())) == null) ctx.inflictDamage(ctx.controller(), 2000); }).build()));

        // The Paths of Destiny — Both players toss a coin once. If a player's result is Heads, they gain 2000 Life Points, and if their
        // result is Tails, they take 2000 damage.
        add(r, SimpleScript.of(50470982L, act().inflictsDamage(DamageThreat.BOTH).recoversLp(DamageThreat.BOTH).resolve(ctx -> {
            boolean mine = ctx.tossCoin(), theirs = ctx.tossCoin();
            for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                if (p == ctx.controller() ? mine : theirs) ctx.gainLifePoints(p, 2000);
                else ctx.inflictDamage(p, 2000);
            }
        }).build()));

        // Orbital Bombardment — Send 1 "Alien" monster from your side of the field to the Graveyard to activate this card. Destroy 1
        // Spell or Trap Card on the field.
        CardFilter otherSpellTrap = Filters.spellTrapOnField().and(Filters.notSelf());
        add(r, SimpleScript.of(96875080L, act().destroysSpellTraps(ctx -> true)
                .cost(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).monsters().stream().filter(c -> alien(c) && !c.isToken()).toList(), 1,
                        (ctx, one) -> one.forEach(ctx::sendToGraveyard)))
                .condition(ctx -> ctx.state().allCards().stream().anyMatch(c -> otherSpellTrap.test(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> options = ctx.state().allCards().stream().filter(c -> otherSpellTrap.test(ctx, c)).toList();
                    if (!options.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy_spell_trap", options, 1, 1).getFirst());
                }).build()));

        // Wonder Garage — When this face-down card is destroyed and sent to the Graveyard, you can Special Summon 1 Level 4 or lower
        // Machine-Type "roid" monster from your hand.
        add(r, SimpleScript.of(50684552L, act().condition(ctx -> false).build(), EffectDefinition.builder("garage", TRIGGER).optional().canMissTiming()
                .specialSummons().when(PotdScriptsB::destroyedWhileSet)
                .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).hand(), c -> roid(c) && ctx.race(c) == MonsterRace.MACHINE && ctx.level(c) <= 4)))
                .build()));

        // Supercharge — When your opponent declares an attack while the only monsters you control are Machine-Type "roid" monster(s):
        // Draw 2 cards.
        add(r, SimpleScript.of(97705809L, act().drawsCards()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.recentEvents().stream().anyMatch(DuelEvent.AttackDeclared.class::isInstance)
                        && !me(ctx).monsters().isEmpty()
                        && me(ctx).monsters().stream().allMatch(c -> c.isFaceUp() && roid(c) && ctx.race(c) == MonsterRace.MACHINE))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));
    }
}
