package com.ygocraft.cards.psv;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Pharaoh's Servant (PSV). Écrit par lots ; une carte n'est scriptée que si TOUT son texte (version
 * actuelle, affichée par le mod) est géré. Liste de travail : {@code docs/worklists/psv.md}.
 *
 * <p>Lot A : Rain of Mercy, Gift of The Mystical Elf, Buster Blader, Gravity Bind, Insect Barrier, 4-Starred Ladybug of
 * Doom, Bite Shoes, Backup Soldier, Limiter Removal, Bubonic Vermin, Insect Imitation.</p>
 * <p>Lot B (combat) : Mad Sword Beast, Fairy Meteor Crush (dommages perçants), Hayabusa Knight (seconde attaque),
 * Goblin Attack Force, Enchanted Javelin, Drill Bug.</p>
 */
public final class PsvScripts {
    private PsvScripts() {}

    /** IDs des cartes à effet de PSV déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchB(r);
    }

    static final long BUBONIC_VERMIN = 6104968L;

    /** Lot A : cartes qui n'utilisent que des mécaniques déjà présentes dans le moteur. */
    static void registerBatchA(CardScriptRegistry r) {
        // Rain of Mercy — Increases the Life Points of both players by 1000 points.
        add(r, spell(66719324L, Condition.ALWAYS, Targeting.NONE, ctx -> {
            ctx.gainLifePoints(ctx.controller(), 1000);
            ctx.gainLifePoints(ctx.opponent(), 1000);
        }));
        // Gift of The Mystical Elf — Increase your Life Points by 300 points for each monster on the field.
        add(r, spell(98299011L, Condition.ALWAYS, Targeting.NONE,
                ctx -> ctx.gainLifePoints(ctx.controller(), 300 * ctx.state().monstersOnField().size())));
        // Buster Blader — Gains 500 ATK for each Dragon monster your opponent controls or is in their GY.
        // (les monstres face verso adverses ne comptent pas : leur Type n'est pas connu)
        add(r, SimpleScript.of(78193831L, EffectDefinition.builder("dragons", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), PsvScripts::busterBladerBonus, ctx -> 0).build()));
        // Gravity Bind — Level 4 or higher monsters cannot attack. (Piège Continu)
        add(r, new SimpleScript(85742772L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK, (ctx, c) -> levelOf(c) >= 4).build())));
        // Insect Barrier — Insect-Type monsters your opponent controls cannot declare an attack. (Magie Continue)
        add(r, new SimpleScript(23615409L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK,
                                Filters.controlledByOpponent().and(Filters.race(MonsterRace.INSECT))).build())));
        // 4-Starred Ladybug of Doom — FLIP: Destroy all Level 4 monsters your opponent controls. (face recto : le
        // Niveau d'un monstre face verso n'est pas connu)
        add(r, SimpleScript.of(83994646L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .filter(m -> m.isFaceUp() && levelOf(m) == 4).toList().forEach(ctx::destroy)).build()));
        // Bite Shoes — FLIP: Change the battle position of 1 face-up monster on the field.
        add(r, SimpleScript.of(50122883L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
            List<CardInstance> faceUp = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
            if (faceUp.isEmpty()) return;
            CardInstance m = ctx.select("ygocraft.select.change_position", faceUp, 1, 1).getFirst();
            ctx.changePosition(m, m.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
        }).build()));
        // Backup Soldier — While there are 5 or more monsters in your Graveyard: Target up to 3 non-Effect Monsters with
        // 1500 or less ATK in your Graveyard; add them to your hand.
        add(r, SimpleScript.of(36280194L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()).count() >= 5)
                .target(Targeting.upTo(3, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> !ctx.isEffectMonster(c) && c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500)))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::returnToHand)).build()));
        // Limiter Removal — Double the ATK of all Machine monsters you currently control, until the end of this turn.
        // During the End Phase of this turn, destroy those monsters. (Magie Jeu-Rapide)
        add(r, spell(23171610L, ctx -> !myFaceUpMachines(ctx).isEmpty(), Targeting.NONE, ctx -> {
            for (CardInstance m : myFaceUpMachines(ctx)) {
                ctx.modifyStatsUntil(m, ctx.effectiveAtk(m), 0, EffectContext.Until.END_OF_TURN);
                ctx.destroyAtEndPhaseOfTurn(m, ctx.state().turnNumber());
            }
        }));
        // Bubonic Vermin — FLIP: You can Special Summon 1 "Bubonic Vermin" from your Deck in face-down Defense Position.
        // Then shuffle your Deck.
        add(r, SimpleScript.of(BUBONIC_VERMIN, EffectDefinition.builder("flip", EffectType.FLIP).optional()
                .resolve(ctx -> {
                    List<CardInstance> copies = ctx.state().player(ctx.controller()).deck().stream()
                            .filter(c -> c.data.id() == BUBONIC_VERMIN && ctx.canBeSpecialSummoned(c)).toList();
                    if (!copies.isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummon(copies.getFirst(), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Insect Imitation — Tribute 1 monster. Special Summon 1 Insect-Type monster from your Deck whose Level is 1
        // higher than the Tributed monster's. (le Niveau du monstre sacrifié est retenu par le coût)
        add(r, SimpleScript.of(96965364L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", PsvScripts::imitationTributes, 1, (ctx, chosen) -> {
                    ctx.setCostValue(levelOf(chosen.getFirst()));
                    ctx.sendToGraveyard(chosen.getFirst());
                }))
                .resolve(ctx -> {
                    List<CardInstance> insects = insectsOfLevel(ctx, ctx.costValue() + 1);
                    if (insects.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = ctx.select("ygocraft.select.special_summon", insects, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), ctx.choosePosition(chosen));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    static final long PARASITE_PARACIDE = 27911549L;

    /** Lot B : capacités de combat (perce-défense, seconde attaque) et cartes jouées pendant les attaques. */
    static void registerBatchB(CardScriptRegistry r) {
        // Mad Sword Beast — If this card attacks a Defense Position monster, inflict piercing battle damage.
        add(r, SimpleScript.of(79870141L, EffectDefinition.builder("piercing", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.PIERCING, Filters.self()).build()));
        // Fairy Meteor Crush — If the equipped monster attacks a Defense Position monster, inflict piercing battle damage
        // to your opponent. (Magie d'Équipement, sur n'importe quel monstre face recto)
        add(r, new SimpleScript(97687912L, List.of(equipActivation(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("piercing", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.PIERCING, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build())));
        // Hayabusa Knight — This card can make a second attack during each Battle Phase.
        add(r, SimpleScript.of(21015833L, EffectDefinition.builder("second_attack", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.SECOND_ATTACK, Filters.self()).build()));
        // Goblin Attack Force — If this card attacks, it is changed to Defense Position at the end of the Battle Phase,
        // and its battle position cannot be changed until the End Phase of your next turn.
        add(r, SimpleScript.of(78658564L, EffectDefinition.builder("rest", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof com.ygocraft.engine.event.DuelEvent.PhaseChanged p
                        && p.phase() == com.ygocraft.engine.phase.Phase.BATTLE && p.step() == com.ygocraft.engine.phase.BattleStep.END
                        && ctx.source().zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE && ctx.source().attacksThisTurn() > 0)
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() != com.ygocraft.engine.state.ZoneType.MONSTER_ZONE) return;
                    if (me.isFaceUp()) ctx.changePosition(me, BattlePosition.FACE_UP_DEFENSE);
                    ctx.lockPositionUntilTurn(me, ctx.state().turnNumber() + 2);     // jusqu'à la End Phase de votre prochain tour
                }).build()));
        // Enchanted Javelin — Select 1 attacking monster. Gain Life Points equal to its ATK. (pendant une attaque adverse)
        add(r, spell(96355986L, ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent(), Targeting.NONE, ctx -> {
            CardInstance a = ctx.attacker();
            if (a != null && a.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE)
                ctx.gainLifePoints(ctx.controller(), ctx.effectiveAtk(a));
        }));
        // Drill Bug — When this card inflicts Battle Damage to your opponent's Life Points, you can select 1 "Parasite
        // Paracide" card from your Deck, shuffle the Deck, and place "Parasite Paracide" on top of the Deck.
        add(r, SimpleScript.of(88733579L, EffectDefinition.builder("paracide", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof com.ygocraft.engine.event.DuelEvent.BattleDamage d
                        && d.sourceUid() == ctx.source().uid && d.player() == ctx.opponent())
                .condition(ctx -> !paracidesInDeck(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = paracidesInDeck(ctx);
                    if (found.isEmpty()) return;
                    CardInstance chosen = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    ctx.shuffleDeck(ctx.controller());
                    ctx.sendToDeckTop(chosen);
                }).build()));
    }

    // =============================================================================================== aides

    private static List<CardInstance> paracidesInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.id() == PARASITE_PARACIDE).toList();
    }

    /** Activation d'une Magie d'Équipement : cible 1 monstre, s'équipe et donne le bonus. */
    private static EffectDefinition equipActivation(EffectParts.CardFilter target, int atk, int def) {
        return EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
                }).build();
    }

    private static int levelOf(CardInstance c) {
        return c.data.isMonster() ? c.data.monster().level() : -1;
    }

    private static int busterBladerBonus(EffectContext ctx) {
        int dragons = 0;
        int opp = 1 - ctx.source().controller();
        for (CardInstance m : ctx.state().player(opp).monsters())
            if (m.isFaceUp() && m.data.monster().race() == MonsterRace.DRAGON) dragons++;
        for (CardInstance c : ctx.state().player(opp).graveyard())
            if (c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON) dragons++;
        return 500 * dragons;
    }

    private static List<CardInstance> myFaceUpMachines(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && m.data.monster().race() == MonsterRace.MACHINE).toList();
    }

    /** Monstres que l'on peut sacrifier pour Insect Imitation : ceux dont le Niveau + 1 existe en Insecte dans le Deck. */
    private static List<CardInstance> imitationTributes(EffectContext ctx) {
        // (un monstre face verso peut aussi être sacrifié : son contrôleur connaît son Niveau)
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance m : ctx.state().player(ctx.controller()).monsters())
            if (levelOf(m) > 0 && !insectsOfLevel(ctx, levelOf(m) + 1).isEmpty()) out.add(m);
        return out;
    }

    private static List<CardInstance> insectsOfLevel(EffectContext ctx, int level) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.INSECT
                        && c.data.monster().frame() != MonsterFrame.FUSION && levelOf(c) == level)
                .filter(ctx::canBeSpecialSummoned).toList();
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
