package com.ygocraft.cards.pgd;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Pharaonic Guardian (PGD). Mêmes règles que les autres extensions : une carte n'est scriptée que si TOUT son
 * texte est géré, avec le vocabulaire de {@code docs/CARD_FIDELITY.md}. Liste de travail : {@code docs/worklists/pgd.md}
 * (avec, pour chaque carte, le lien du script de référence EDOPro, lu pour les cas limites).
 *
 * <p>Lot A (24e-2) — les 23 Magies : Mirage of Nightmare, Call of the Mummy, Card Shuffle, Dark Room of Nightmare, Dark
 * Snake Syndrome, Banner of Courage, Buster Rancher, Necrovalley (règle « Cimetière intouchable » du moteur), Book of
 * Life, Book of Taiyou, Secret Pass to the Treasures, Timidity, Dark Designator, Reasoning, Different Dimension Capsule,
 * Hieroglyph Lithograph, Terraforming, Metamorphosis, Royal Tribute, Reversal Quiz, Question, Book of Moon, Pyramid
 * Energy.</p>
 *
 * <p>Lot B (24e-3) — les 25 Pièges : Ordeal of a Traveler, Bottomless Shifting Sand, Needle Wall, Coffin Seller, Narrow
 * Pass, Nightmare Wheel (Continus) ; Tutan Mask, Curse of Royal, Barrel Behind the Door, Trap of Board Eraser
 * (Contre-Pièges) ; Ring of Destruction, Needle Ceiling, Statue of the Wicked, Dark Coffin, Trap Dustshoot, Pyro Clock of
 * Destiny, Reckless Greed, Pharaoh's Treasure, Curse of Aging, Raigeki Break, Disturbance Strategy, Rite of Spirit, Non
 * Aggression Area, D. Tribe, Rope of Life (Normaux).</p>
 *
 * <p>Lot C (24e-4) — les 8 monstres FLIP (Jowls of Dark Demise, Poison Mummy, Dice Jar, Gravekeeper's Spy, Gravekeeper's
 * Guard, A Cat of Ill Omen, An Owl of Luck, Cobra Jar) et 17 monstres à effet : King Tiger Wanghu, Birdface, Kryuel,
 * Arsenal Bug, Timeater, Servant of Catabolism, Gora Turtle, Sasuke Samurai, Dark Dust Spirit, Royal Keeper, Swarm of
 * Scarabs, Swarm of Locusts, Giant Axe Mummy, 8-Claws Scorpion, Guardian Sphinx, Pyramid Turtle, Dark Scorpion
 * Burglars.</p>
 *
 * <p>Lot C' (24e-4-bis) — les cartes qui demandaient une mécanique nouvelle : Maiden of the Aqua (Terrain traité comme
 * « Umi »), Mucus Yolk (observateur sans chaîne), Moisture Creature (Invocation par 3 Sacrifices), Wandering Mummy
 * (monstres face verso mélangés), Great Dezard et Fushioh Richie (victoires au combat comptées, « Must be Special
 * Summoned by »).</p>
 *
 * <p>Lot D (24e-5) — 15 monstres à effet : Don Zaloog, Des Lacooda, Dark Jeroid, Newdoria, Helpoemer, Gravekeeper's Curse,
 * Gravekeeper's Spear Soldier, Gravekeeper's Cannonholder, Gravekeeper's Assailant, Mystical Knight of Jackal, Yomi Ship,
 * Winged Sage Falcos, Charm of Shabti, Nightmare Horse, Byser Shock.</p>
 *
 * <p>Lot D' (24e-5-bis) — Gravekeeper's Vassal, Gravekeeper's Watcher, Gravekeeper's Chief, A Man with Wdjat, Cobraman
 * Sakuzy, Spirit Reaper, Lava Golem (mécaniques nouvelles : voir docs/CARD_FIDELITY.md).</p>
 */
public final class PgdScripts {
    private PgdScripts() {}

    /** IDs des cartes à effet de PGD déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static final long NECROVALLEY = 47355498L;

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchB(r);
        registerBatchC(r);
        registerBatchCBis(r);
        registerBatchD(r);
        registerBatchDBis(r);
    }

    static void registerBatchDBis(CardScriptRegistry r) {
        // Gravekeeper's Vassal — Any battle damage this card inflicts to your opponent is treated as effect damage instead.
        add(r, SimpleScript.of(99690140L, EffectDefinition.builder("vassal", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.BATTLE_DAMAGE_IS_EFFECT_DAMAGE, Filters.self()).build()));

        // Gravekeeper's Watcher — During either player's turn, when your opponent activates a Spell/Trap Card or monster
        // effect that could make them discard when it resolves: You can send this card from your hand to the Graveyard;
        // negate the activation, and if you do, destroy it. (Effets déclarés « makesDiscard » : défausse de n'importe quel
        // joueur ; l'effet d'une Magie / d'un Piège déjà face recto n'est pas une activation de carte.)
        add(r, SimpleScript.of(26084285L, EffectDefinition.builder("watch", EffectType.QUICK).fromHand()
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() == ctx.opponent() && link.effect().makesDiscard()
                            && (link.source().data.isMonster() || link.effect().type() == CARD_ACTIVATION);
                })
                .cost(EffectParts.Cost.sending(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).threatensMonsters(MonsterThreat.NEGATED_MONSTER).build()));

        // Gravekeeper's Chief — You can only control 1 face-up "Gravekeeper's Chief". Your GY is unaffected by
        // "Necrovalley". When this card is Tribute Summoned: You can target 1 "Gravekeeper's" monster in your GY; Special
        // Summon that target.
        add(r, new SimpleScript(62473983L, List.of(
                EffectDefinition.builder("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false).build(),
                EffectDefinition.builder("chief_grave", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.OWN_GRAVEYARD_UNAFFECTED_BY_NECROVALLEY, (ctx, c) -> false).build(),
                EffectDefinition.builder("chief", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> isGravekeeper(c) && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build())));

        // A Man with Wdjat — When you Normal Summon this card, and during each of your Standby Phases, select 1 Set card on
        // your opponent's side of the field. Pick it up and look at it, then return it to its original position.
        // (« Select » = cible, comme les autres anciens textes ; la carte n'est montrée qu'à son joueur.)
        EffectParts.Resolution wdjat = ctx -> {
            CardInstance t = ctx.target(0);
            if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.selectRevealed(ctx.controller(), "ygocraft.select.look_at", List.of(t), 0, 1);
        };
        EffectParts.CardFilter setCard = (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent();
        add(r, new SimpleScript(51351302L, List.of(
                EffectDefinition.builder("wdjat", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() == com.ygocraft.engine.summon.SummonType.NORMAL)
                        .target(Targeting.exactly(1, setCard)).resolve(wdjat).build(),
                EffectDefinition.builder("wdjat_standby", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .target(Targeting.exactly(1, setCard)).resolve(wdjat).build())));

        // Cobraman Sakuzy — You can flip this card into face-down Defense Position once per turn during your Main Phase.
        // When this card is flipped face-up, look at all Set Spell and Trap Cards on your opponent's side of the field and
        // then return them to their original position. (Effet de retournement, comme Royal Keeper ; montrées à son joueur.)
        add(r, new SimpleScript(75109441L, List.of(turnSelfFaceDown(),
                EffectDefinition.builder("look", EffectType.FLIP).resolve(ctx -> {
                    List<CardInstance> set = ctx.state().player(ctx.opponent()).spellTraps().stream().filter(c -> !c.isFaceUp()).toList();
                    if (!set.isEmpty()) ctx.selectRevealed(ctx.controller(), "ygocraft.select.look_at", set, 0, 1);
                }).build())));

        // Spirit Reaper — Cannot be destroyed by battle. After resolving a card effect that targets this face-up card,
        // destroy this card. When this card inflicts battle damage to your opponent by a direct attack: Discard 1 random
        // card from their hand.
        add(r, new SimpleScript(23205979L, List.of(
                EffectDefinition.builder("ghost", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()).build(),
                EffectDefinition.builder("fragile", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_AFTER_TARGETED, (ctx, c) -> false).build(),
                EffectDefinition.builder("reap", EffectType.TRIGGER).makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                                && b.player() == ctx.opponent() && b.victimUid() < 0)
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));

        // Lava Golem — Cannot be Normal Summoned/Set. Must first be Special Summoned (from your hand) to your opponent's
        // field by Tributing 2 monsters they control. You cannot Normal Summon/Set the turn you Special Summon this card.
        // Once per turn, during your Standby Phase: Take 1000 damage. (« your » = son contrôleur ; sans réponse possible à
        // la procédure, comme toute Invocation Spéciale intrinsèque.)
        add(r, new SimpleScript(102380L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).opponentFieldProcedure((ctx, mats) -> mats.size() == 2).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_NORMAL_SUMMON_THE_TURN_SUMMONED, (ctx, c) -> false).build(),
                EffectDefinition.builder("lava", EffectType.TRIGGER).oncePerTurn().inflictsDamage(EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.inflictDamage(ctx.controller(), 1000); }).build())));
    }

    static void registerBatchD(CardScriptRegistry r) {
        // Don Zaloog — When this card inflicts battle damage to your opponent: You can activate 1 of these effects;
        // ● Discard 1 random card from their hand. ● Send the top 2 cards of their Deck to the GY.
        // (L'effet est choisi à l'activation, parmi ceux qui peuvent faire quelque chose, comme EDOPro ; un seul possible :
        // retenu sans question.)
        add(r, SimpleScript.of(76922029L, EffectDefinition.builder("zaloog", EffectType.TRIGGER).makesDiscard().optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .cost(EffectParts.Cost.declaring(EffectParts.Cost.of(ctx -> zaloogCanDiscard(ctx) || zaloogCanMill(ctx),
                                ctx -> ctx.setCostValue(zaloogCanDiscard(ctx) ? 0 : 1)), "ygocraft.select.zaloog",
                        ctx -> zaloogCanDiscard(ctx) && zaloogCanMill(ctx)
                                ? List.of("ygocraft.option.zaloog_discard", "ygocraft.option.zaloog_mill") : List.of()))
                .resolve(ctx -> {
                    if (ctx.costValue() == 0) ctx.discardRandom(ctx.opponent(), 1);
                    else ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 2);
                }).build()));

        // Des Lacooda — Once per turn: You can change this card to face-down Defense Position. When this card is Flip
        // Summoned: Draw 1 card.
        add(r, new SimpleScript(2326738L, List.of(turnSelfFaceDown(),
                EffectDefinition.builder("draw", EffectType.TRIGGER).when(PgdScripts::flipSummoned)
                        .drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), 1)).build())));

        // Dark Jeroid — If this card is Summoned: Target 1 face-up monster on the field; it loses 800 ATK.
        add(r, SimpleScript.of(90980792L, EffectDefinition.builder("jeroid", EffectType.TRIGGER).when(PgdScripts::summonedSelf)
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, -800, 0);
                }).build()));

        // Newdoria — If this card is destroyed by battle and sent to the GY: Target 1 monster on the field; destroy that
        // target.
        add(r, SimpleScript.of(4335645L, EffectDefinition.builder("newdoria", EffectType.TRIGGER).destroysTargets()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, Filters.monsterOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).threatensMonsters(MonsterThreat.TARGETED_MONSTER).build()));

        // Helpoemer — Cannot be Special Summoned from the GY. At the end of your opponent's Battle Phase, if this card is in
        // the GY because it was destroyed by battle: Make your opponent discard 1 random card. This card must be in the GY
        // to activate and to resolve this effect. (À chaque Battle Phase adverse tant qu'il reste au Cimetière.)
        add(r, new SimpleScript(76052811L, List.of(
                EffectDefinition.builder("grave", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD, Filters.self()).build(),
                EffectDefinition.builder("helpoemer", EffectType.TRIGGER).makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE
                                && p.step() == com.ygocraft.engine.phase.BattleStep.END && ctx.state().turnPlayer() == ctx.opponent()
                                && ctx.battleDestructionPosition(ctx.source()) != null)
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> {
                            if (ctx.battleDestructionPosition(ctx.source()) != null) ctx.discardRandom(ctx.opponent(), 1);
                        }).build())));

        // Gravekeeper's Curse — If this card is Summoned: Inflict 500 damage to your opponent.
        add(r, SimpleScript.of(50712728L, EffectDefinition.builder("curse", EffectType.TRIGGER).when(PgdScripts::summonedSelf)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));

        // Gravekeeper's Spear Soldier — If this card attacks a Defense Position monster, inflict piercing Battle Damage to
        // your opponent.
        add(r, SimpleScript.of(63695531L, EffectDefinition.builder("pierce", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.PIERCING, Filters.self()).build()));

        // Gravekeeper's Cannonholder — You can Tribute 1 "Gravekeeper's" monster, except "Gravekeeper's Cannonholder";
        // inflict 700 damage to your opponent.
        add(r, SimpleScript.of(99877698L, EffectDefinition.builder("cannon", EffectType.IGNITION)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(m -> isGravekeeper(m) && !m.data.name().equals("Gravekeeper's Cannonholder")).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 700)).build()));

        // Gravekeeper's Assailant — When this card declares an attack while "Necrovalley" is on the field: You can target 1
        // face-up monster your opponent controls; change that target's battle position.
        add(r, SimpleScript.of(25262697L, EffectDefinition.builder("assail", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid && necrovalleyOnField(ctx))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.changePosition(t, t.position() == BattlePosition.FACE_UP_ATTACK ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                }).build()));

        // Mystical Knight of Jackal — When this card destroys 1 monster on your opponent's side of the field and sends it to
        // your opponent's Graveyard as a result of battle, you can then return the card to the top of your opponent's Deck.
        add(r, SimpleScript.of(98745000L, EffectDefinition.builder("jackal", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUpOnField(ctx.source())
                        && isBattleVictim(ctx, ctx.state().card(d.uid()), false))
                .cost(EffectParts.Cost.of(Condition.ALWAYS, ctx -> rememberVictim(ctx, false)))
                .resolve(ctx -> {
                    CardInstance v = rememberedVictim(ctx);
                    if (v != null) ctx.sendToDeckTop(v);
                }).build()));

        // Yomi Ship — If this card is destroyed by battle and sent to the GY: Destroy the monster that destroyed this card.
        add(r, SimpleScript.of(51534754L, EffectDefinition.builder("yomi", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> List.copyOf(ctx.state().monstersOnField()).stream()
                        .filter(m -> ctx.destroyedByBattleThisTurn(m).contains(ctx.source())).forEach(ctx::destroy)).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));

        // Winged Sage Falcos — When this card destroys an opponent's face-up Attack Position monster by battle and sends it
        // to their Graveyard: You can place that monster on top of their Deck.
        add(r, SimpleScript.of(87523462L, EffectDefinition.builder("falcos", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUpOnField(ctx.source())
                        && isBattleVictim(ctx, ctx.state().card(d.uid()), true))
                .cost(EffectParts.Cost.of(Condition.ALWAYS, ctx -> rememberVictim(ctx, true)))
                .resolve(ctx -> {
                    CardInstance v = rememberedVictim(ctx);
                    if (v != null) ctx.sendToDeckTop(v);
                }).build()));

        // Charm of Shabti — During either player's turn: You can discard this card; until the End Phase, "Gravekeeper's"
        // monsters you control cannot be destroyed by battle.
        add(r, SimpleScript.of(50412166L, EffectDefinition.builder("charm", EffectType.QUICK).fromHand()
                .cost(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS), ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == c2.controller() && isGravekeeper(c))).build()));

        // Nightmare Horse — This card can attack your opponent's Life Points directly even if there is a monster on your
        // opponent's side of the field.
        add(r, SimpleScript.of(59290628L, EffectDefinition.builder("direct", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build()));

        // Byser Shock — If this card is Summoned: Return all Set cards on the field to the hand.
        add(r, SimpleScript.of(17597059L, EffectDefinition.builder("shock", EffectType.TRIGGER).when(PgdScripts::summonedSelf)
                .resolve(ctx -> {
                    List<CardInstance> set = new ArrayList<>();
                    for (int p = 0; p < 2; p++) {
                        for (CardInstance m : ctx.state().player(p).monsters()) if (!m.isFaceUp()) set.add(m);
                        for (CardInstance st : ctx.state().player(p).spellTraps()) if (!st.isFaceUp()) set.add(st);
                    }
                    set.forEach(ctx::returnToHand);
                }).build()));
    }

    private static boolean zaloogCanDiscard(EffectContext ctx) { return !ctx.state().player(ctx.opponent()).hand().isEmpty(); }

    private static boolean zaloogCanMill(EffectContext ctx) { return !ctx.isRuleActive(com.ygocraft.engine.effect.EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD) && ctx.state().player(ctx.opponent()).deck().size() >= 2; }

    /** « If this card is Summoned » : Invocation Normale, par Sacrifice, Flip ou Spéciale (pas une Pose). */
    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != com.ygocraft.engine.summon.SummonType.SET;
    }

    public static boolean necrovalleyOnField(EffectContext ctx) {
        // Gravekeeper's Priestess : sans Magie de Terrain face recto, le Terrain porte le nom « Necrovalley »
        if (ctx.isRuleActive(RestrictionKind.FIELD_TREATED_AS_NECROVALLEY)
                && ctx.state().allCards().stream().noneMatch(c -> c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp())) return true;
        return ctx.state().allCards().stream().anyMatch(c -> c.data.id() == NECROVALLEY && c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp());
    }

    /**
     * {@code v} : monstre adverse que cette carte a détruit au combat ce tour-ci et qui est dans le Cimetière de son
     * propriétaire depuis ce combat (Mystical Knight of Jackal) ; {@code faceUpAttack} : il était en Attaque face recto
     * pendant ce combat (Winged Sage Falcos).
     */
    private static boolean isBattleVictim(EffectContext ctx, CardInstance v, boolean faceUpAttack) {
        BattlePosition pos = v == null ? null : ctx.battleDestructionPosition(v);
        return pos != null && v.owner == ctx.opponent() && ctx.destroyedByBattleThisTurn(ctx.source()).contains(v)
                && (!faceUpAttack || pos == BattlePosition.FACE_UP_ATTACK);
    }

    /** À l'activation : retient la victime du combat qui vient d'avoir lieu (événements qui ont déclenché l'effet). */
    private static void rememberVictim(EffectContext ctx, boolean faceUpAttack) {
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.CardDestroyed d && d.byBattle() && isBattleVictim(ctx, ctx.state().card(d.uid()), faceUpAttack)) {
                CardInstance v = ctx.state().card(d.uid());
                ctx.setCardCounter(ctx.source(), "victim", v.uid);
                ctx.setCardCounter(ctx.source(), "victim_inc", v.incarnation() + 1);
                return;
            }
    }

    /** La victime retenue, si elle est toujours la même carte dans le Cimetière. */
    private static CardInstance rememberedVictim(EffectContext ctx) {
        CardInstance v = ctx.state().card(ctx.cardCounter(ctx.source(), "victim"));
        return v != null && v.zone() == ZoneType.GRAVEYARD && v.incarnation() + 1 == ctx.cardCounter(ctx.source(), "victim_inc") ? v : null;
    }

    public static final long GREAT_DEZARD = 88989706L, FUSHIOH_RICHIE = 39711336L;

    static void registerBatchCBis(CardScriptRegistry r) {
        // Maiden of the Aqua — As long as this card remains face-up on the field, the field is treated as "Umi" (however
        // there is no increasing or decreasing of ATK/DEF due to "Umi"'s effect). If there is an active Field Spell Card on
        // the field, this effect is not applied. (Lu par EffectContext.umiOnField : Deepsea Warrior, The Legendary
        // Fisherman, Tornado Wall.)
        add(r, SimpleScript.of(17214465L, EffectDefinition.builder("umi", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.FIELD_TREATED_AS_UMI, (ctx, c) -> false).build()));

        // Mucus Yolk — This card can attack your opponent's Life Points directly. Each time this card inflicts Battle Damage
        // to your opponent's Life Points, increase the ATK of this card by 1000 points during your next Standby Phase. The
        // ATK increase lasts as long as this card remains face-up on the field. (Dommages comptés sans chaîne ; la hausse est
        // un déclencheur obligatoire de votre Standby Phase, comme EDOPro ; les compteurs suivent la carte tant qu'elle
        // reste face recto sur le Terrain.)
        add(r, new SimpleScript(70307656L, List.of(
                EffectDefinition.builder("direct", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build(),
                EffectDefinition.builder("yolk", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance self = ctx.source();
                    if (e instanceof DuelEvent.BattleDamage b && b.sourceUid() == self.uid && b.player() == ctx.opponent() && b.amount() > 0)
                        ctx.setCardCounter(self, "yolk_pending", ctx.cardCounter(self, "yolk_pending") + 1);
                }).build(),
                EffectDefinition.builder("grow", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && faceUpOnField(ctx.source())
                                && ctx.cardCounter(ctx.source(), "yolk_pending") > 0)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!faceUpOnField(self)) return;
                            ctx.setCardCounter(self, "yolk_atk", ctx.cardCounter(self, "yolk_atk") + 1000 * ctx.cardCounter(self, "yolk_pending"));
                            ctx.setCardCounter(self, "yolk_pending", 0);
                        }).build(),
                EffectDefinition.builder("growth", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> ctx.cardCounter(ctx.source(), "yolk_atk"), ctx -> 0).build())));

        // Moisture Creature — If you Tribute Summon this monster by Tributing 3 monsters on the field, destroy all Spell and
        // Trap Cards on your opponent's side of the field. (3 Sacrifices permis à la place de 2 ; effet déclenché obligatoire.)
        add(r, new SimpleScript(75285069L, List.of(
                EffectDefinition.builder("three", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_THREE, (ctx, c) -> false).build(),
                EffectDefinition.builder("moisture", EffectType.TRIGGER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE && ctx.tributesForSummon(ctx.source()) == 3)
                        .threatensTraps((ctx, p) -> p == ctx.opponent() && ctx.state().player(p).spellTraps().stream().anyMatch(c -> c.data.isTrap()))
                        .resolve(ctx -> List.copyOf(ctx.state().player(ctx.opponent()).spellTraps()).forEach(ctx::destroy)).build())));

        // Wandering Mummy — You can flip this card into face-down Defense Position once per turn during your Main Phase.
        // After you use this effect, rearrange the face-down Defense Position monsters in your Main Monster Zones, then
        // return them in face-down Defense Position. (Mélange au hasard, nouveaux identifiants : l'adversaire ne peut pas
        // suivre les cartes.)
        add(r, SimpleScript.of(42994702L, EffectDefinition.builder("set", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && ctx.faceDownAllowed())
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.MONSTER_ZONE || !ctx.source().isFaceUp()) return;
                    ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE);
                    ctx.shuffleFaceDownMonsters(ctx.controller());
                }).build()));

        // Great Dezard — When this monster destroys the following number of monsters as a result of battle, the following
        // effects are activated in order: One: As long as this card remains face-up on the field, negate the activation and
        // effects of all Spell and Trap Cards that target this card and destroy them. Two: You can Special Summon 1 "Fushioh
        // Richie" from your hand or your Deck by Tributing this card during your Main Phase. (Monstres détruits au combat
        // comptés sans chaîne tant qu'il reste face recto sur le Terrain.)
        add(r, new SimpleScript(GREAT_DEZARD, List.of(
                EffectDefinition.builder("count", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                            && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()))
                        ctx.setCardCounter(ctx.source(), "dezard", ctx.cardCounter(ctx.source(), "dezard") + 1);
                }).build(),
                negatesCardsTargetingIt("one", ctx -> dezardWins(ctx) >= 1),
                EffectDefinition.builder("two", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> dezardWins(ctx) >= 2 && !richies(ctx).isEmpty())
                        .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp(),
                                ctx -> ctx.tribute(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> options = richies(ctx);
                            if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance chosen = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            boolean fromDeck = chosen.zone() == ZoneType.DECK;
                            ctx.specialSummonProperly(chosen, ctx.controller(), ctx.choosePosition(chosen));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Fushioh Richie — This card cannot be Normal Summoned or Set. This card can only be Special Summoned from your hand
        // or your Deck by Tributing 1 "Great Dezard" that has fulfilled the condition. You can flip this card into face-down
        // Defense Position once per turn during your Main Phase. As long as this monster remains face-up on the field,
        // negate the activation and effects of all Spell and Trap Cards that target this card and destroy them. When this
        // card is flipped face-up, you can Special Summon 1 Zombie-Type monster from your Graveyard.
        // (Jamais Invoqué Spécialement autrement, même après ; le Zombie est ciblé, comme la référence EDOPro.)
        add(r, new SimpleScript(FUSHIOH_RICHIE, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                turnSelfFaceDown(),
                negatesCardsTargetingIt("richie", Condition.ALWAYS),
                EffectDefinition.builder("rise", EffectType.FLIP).optional().specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> c.data.monster().race() == MonsterRace.ZOMBIE && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build())));
    }

    /** « negate the activation … of all Spell and Trap Cards that target this card and destroy them » : maillon obligatoire, juste au-dessus (EDOPro). */
    private static EffectDefinition negatesCardsTargetingIt(String key, Condition active) {
        return EffectDefinition.builder(key, EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.ChainLinkAdded a && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()
                        && active.test(ctx) && ctx.respondingTo() != null && ctx.respondingTo().number() == a.number() && targetsSource(ctx))
                .resolve(ctx -> { if (targetsSource(ctx)) ctx.negateActivation(ctx.respondingTo()); }).build();
    }

    private static boolean targetsSource(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.effect().type() == CARD_ACTIVATION && !link.source().data.isMonster() && link.targetUids().contains(ctx.source().uid);
    }

    /** Great Dezard : monstres qu'il a détruits au combat depuis qu'il est face recto sur le Terrain. */
    private static int dezardWins(EffectContext ctx) { return ctx.cardCounter(ctx.source(), "dezard"); }

    /** Fushioh Richie de votre main ou de votre Deck que Great Dezard peut Invoquer. */
    private static List<CardInstance> richies(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (List<CardInstance> zone : List.of(ctx.state().player(ctx.controller()).hand(), ctx.state().player(ctx.controller()).deck()))
            for (CardInstance c : zone) if (c.data.id() == FUSHIOH_RICHIE && ctx.canBeSpecialSummonedProperly(c)) out.add(c);
        return out;
    }

    public static final com.ygocraft.engine.card.CardData SNAKE_TOKEN = com.ygocraft.engine.card.CardData.monster(86801872L,
            "Poisonous Snake Token", new com.ygocraft.engine.card.MonsterData(com.ygocraft.engine.card.MonsterFrame.NORMAL,
                    java.util.Set.of(), com.ygocraft.engine.card.Attribute.EARTH, MonsterRace.REPTILE, 3, 1200, 1200), "");

    static void registerBatchC(CardScriptRegistry r) {
        // ---------------------------------------------------------------- monstres FLIP

        // Jowls of Dark Demise — FLIP: Take control of 1 monster on your opponent's side of the field until the end of the
        // turn that this card's effect is activated. When the controlled monster attacks, it can attack your opponent's
        // Life Points directly. (Cible, comme la référence EDOPro.)
        add(r, SimpleScript.of(5257687L, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.controller() != ctx.opponent()) return;
                    if (ctx.takeControl(t, EffectContext.Until.END_OF_TURN))
                        ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c == t);
                }).build()));

        // Poison Mummy — FLIP: Inflict 500 damage to your opponent.
        add(r, SimpleScript.of(43716289L, EffectDefinition.builder("flip", EffectType.FLIP).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));

        // Dice Jar — FLIP: Both players roll a six-sided die. The player with the lower result takes damage equal to their
        // opponent's roll x 500. However, if the winner rolled a 6, the loser takes 6000 damage. If the rolls are the same,
        // both players roll again.
        add(r, SimpleScript.of(3549275L, EffectDefinition.builder("flip", EffectType.FLIP).inflictsDamage(EffectParts.DamageThreat.BOTH)
                .resolve(ctx -> {
                    int mine, theirs;
                    do {
                        mine = ctx.rollDieFor(ctx.controller());
                        theirs = ctx.rollDieFor(ctx.opponent());
                    } while (mine == theirs);
                    int loser = mine < theirs ? ctx.controller() : ctx.opponent();
                    int winning = Math.max(mine, theirs);
                    ctx.inflictDamage(loser, winning == 6 ? 6000 : winning * 500);
                }).build()));

        // Gravekeeper's Spy — FLIP: Special Summon 1 "Gravekeeper's" monster with 1500 or less ATK from your Deck.
        add(r, SimpleScript.of(24317029L, EffectDefinition.builder("flip", EffectType.FLIP).specialSummons()
                .resolve(ctx -> {
                    List<CardInstance> options = ctx.state().player(ctx.controller()).deck().stream()
                            .filter(c -> c.data.isMonster() && isGravekeeper(c) && c.data.monster().atk() <= 1500 && ctx.canBeSpecialSummoned(c)).toList();
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), ctx.choosePosition(chosen));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Gravekeeper's Guard — FLIP: Target 1 monster your opponent controls; return that target to the hand.
        add(r, SimpleScript.of(37101832L, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // A Cat of Ill Omen — FLIP: Choose 1 Trap from your Deck and place it on top of your Deck, or, if "Necrovalley" is
        // on the field, you can add that Trap to your hand instead.
        add(r, SimpleScript.of(24140059L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> topOrHand(ctx, c -> c.data.isTrap())).build()));

        // An Owl of Luck — FLIP: Select 1 Field Spell Card from your Deck and place it on top of your Deck. If "Necrovalley"
        // is on the field, you can add the selected Field Spell Card to your hand instead.
        add(r, SimpleScript.of(23927567L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> topOrHand(ctx, c -> c.data.isSpell() && c.data.spellType() == SpellType.FIELD)).build()));

        // Cobra Jar — FLIP: Special Summon 1 "Poisonous Snake Token" (Reptile-Type/EARTH/3 Stars/ATK 1200/DEF 1200). When
        // the "Poisonous Snake Token" is destroyed as a result of battle, inflict 500 points of damage to your opponent's
        // Life Points. (Les 500 dommages : sans chaîne, comme la référence EDOPro.)
        add(r, SimpleScript.of(86801871L, EffectDefinition.builder("flip", EffectType.FLIP).specialSummons()
                .resolve(ctx -> {
                    if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                    if (!ctx.specialSummonToken(SNAKE_TOKEN, ctx.controller(), pos)) return;
                    ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(m -> m.isToken() && m.data.id() == SNAKE_TOKEN.id()).max(java.util.Comparator.comparingInt(m -> m.uid))
                            .ifPresent(token -> ctx.whenDestroyedByBattle(token, c2 -> c2.inflictDamage(c2.opponent(), 500)));
                }).build()));

        // ---------------------------------------------------------------- monstres à effet

        // King Tiger Wanghu — When a monster(s) with 1400 or less ATK is Normal Summoned or Special Summoned: Destroy those
        // monsters with 1400 or less ATK. This card must be face-up on the field to activate and to resolve this effect.
        // (Les monstres concernés sont notés à l'activation, sans les cibler.)
        add(r, SimpleScript.of(83986578L, EffectDefinition.builder("tiger", EffectType.TRIGGER)
                .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.Summoned s && s.uid() != ctx.source().uid
                        && s.type() != com.ygocraft.engine.summon.SummonType.FLIP && s.type() != com.ygocraft.engine.summon.SummonType.SET
                        && weak(ctx, ctx.state().card(s.uid())))
                .cost(EffectParts.Cost.of(Condition.ALWAYS, ctx -> {
                    // Invoqué en même temps que les autres : il ne les voit pas (référence EDOPro)
                    boolean self = ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid);
                    List<CardInstance> prey = self ? List.of() : weakSummoned(ctx);
                    ctx.setCardCounter(ctx.source(), "prey", prey.size());
                    for (int i = 0; i < prey.size(); i++) {
                        ctx.setCardCounter(ctx.source(), "prey" + i, prey.get(i).uid);
                        ctx.setCardCounter(ctx.source(), "prey_inc" + i, prey.get(i).incarnation() + 1);
                    }
                }))
                .resolve(ctx -> {
                    if (!faceUpOnField(ctx.source())) return;
                    List<CardInstance> doomed = new ArrayList<>();
                    for (int i = 0; i < ctx.cardCounter(ctx.source(), "prey"); i++) {
                        CardInstance m = ctx.state().card(ctx.cardCounter(ctx.source(), "prey" + i));
                        if (m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp() && m.incarnation() + 1 == ctx.cardCounter(ctx.source(), "prey_inc" + i)
                                && ctx.effectiveAtk(m) <= 1400) doomed.add(m);
                    }
                    doomed.forEach(ctx::destroy);
                }).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));

        // Birdface — When this card is destroyed by battle and sent to the GY: You can add 1 "Harpie Lady" from your Deck to
        // your hand.
        add(r, SimpleScript.of(45547649L, EffectDefinition.builder("search", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !named(ctx, "Harpie Lady").isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = named(ctx, "Harpie Lady");
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Kryuel — When this card is sent to the Graveyard as a result of battle, toss a coin and call it. If you call it
        // right, destroy 1 monster on your opponent's side of the field. (Le monstre est choisi après le lancer, comme
        // EDOPro.)
        add(r, SimpleScript.of(82642348L, EffectDefinition.builder("curse", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    if (ctx.callCoin()) ctx.andThen(c2 -> {
                        List<CardInstance> theirs = c2.state().player(c2.opponent()).monsters();
                        if (!theirs.isEmpty()) c2.destroy(c2.select("ygocraft.select.destroy", theirs, 1, 1).getFirst());
                    });
                }).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));

        // Arsenal Bug — If you control no other Insect-Type monsters, this card's ATK and DEF become 1000. (Insectes face
        // recto, comme la référence EDOPro.)
        add(r, SimpleScript.of(42364374L, EffectDefinition.builder("alone", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> lonelyBug(ctx) ? 1000 - ctx.source().data.monster().atk() : 0,
                        ctx -> lonelyBug(ctx) ? 1000 - ctx.source().data.monster().def() : 0).build()));

        // Timeater — If this card destroys an opponent's monster by battle: Your opponent skips their next Main Phase 1.
        add(r, SimpleScript.of(44913552L, EffectDefinition.builder("time", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent()))
                .resolve(ctx -> ctx.skipNextPhase(ctx.opponent(), Phase.MAIN1)).build()));

        // Servant of Catabolism — This monster may attack your opponent's Life Points directly.
        add(r, SimpleScript.of(2792265L, EffectDefinition.builder("direct", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build()));

        // Gora Turtle — As long as this card remains face-up on the field, monsters with an ATK equal to 1900 or more cannot
        // declare an attack.
        add(r, SimpleScript.of(80233946L, EffectDefinition.builder("shell", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && ctx.effectiveAtk(c) >= 1900).build()));

        // Sasuke Samurai — At the start of the Damage Step, if this card attacks a face-down Defense Position monster:
        // Destroy that face-down monster.
        add(r, SimpleScript.of(16222645L, EffectDefinition.builder("cut", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && ctx.attacker() == ctx.source()
                        && ctx.attackTarget() != null && ctx.attackTarget().position() == BattlePosition.FACE_DOWN_DEFENSE)
                .resolve(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    if (t != null && t.zone() == ZoneType.MONSTER_ZONE && t.position() == BattlePosition.FACE_DOWN_DEFENSE) ctx.destroy(t);
                }).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));

        // Dark Dust Spirit — Cannot be Special Summoned. During the End Phase of the turn this card is Normal Summoned or
        // flipped face-up: Return it to the hand. When this card is Normal Summoned or flipped face-up: Destroy all other
        // face-up monsters on the field.
        add(r, new SimpleScript(89111398L, com.ygocraft.cards.lod.LodScripts.spirit(
                EffectDefinition.builder("dust", EffectType.TRIGGER).when(PgdScripts::normalSummonedOrFlipped)
                        .resolve(ctx -> ctx.state().monstersOnField().stream().filter(m -> m != ctx.source() && m.isFaceUp()).toList()
                                .forEach(ctx::destroy)).threatensMonsters(MonsterThreat.ANY_MONSTER).build())));

        // Royal Keeper — Once per turn, you can flip this card into face-down Defense Position. When this card is flipped
        // face-up, it gains 300 ATK and DEF until the end of the turn. (If attacked, this effect resolves after damage
        // calculation.) (Effet de retournement : il se résout après le calcul des dommages, comme un effet FLIP.)
        add(r, new SimpleScript(16509093L, List.of(turnSelfFaceDown(),
                EffectDefinition.builder("keeper", EffectType.FLIP).resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        ctx.modifyStatsUntil(ctx.source(), 300, 300, EffectContext.Until.END_OF_TURN);
                }).build())));

        // Swarm of Scarabs — Once per turn: You can change this card to face-down Defense Position. When this card is Flip
        // Summoned: Target 1 monster your opponent controls; destroy that target.
        add(r, new SimpleScript(15383415L, List.of(turnSelfFaceDown(),
                EffectDefinition.builder("scarabs", EffectType.TRIGGER).when(PgdScripts::flipSummoned)
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).threatensMonsters(MonsterThreat.TARGETED_MONSTER).build())));

        // Swarm of Locusts — Once per turn: You can change this card to face-down Defense Position. When this card is Flip
        // Summoned: Target 1 Spell/Trap Card your opponent controls; destroy that target.
        add(r, new SimpleScript(41872150L, List.of(turnSelfFaceDown(),
                EffectDefinition.builder("locusts", EffectType.TRIGGER).when(PgdScripts::flipSummoned).destroysTargets()
                        .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Giant Axe Mummy — You can flip this card into face-down Defense Position once per turn during your Main Phase. If
        // the ATK of a monster on your opponent's side of the field that attacks this card in face-down Defense Position is
        // lower than the DEF of this monster, the attacking monster is destroyed. (Comparé au calcul des dommages ;
        // l'attaquant est détruit à la fin du Damage Step, par un effet obligatoire.)
        add(r, new SimpleScript(78266168L, List.of(turnSelfFaceDown(),
                EffectDefinition.builder("guard", EffectType.CONTINUOUS).afterBeingAttacked((ctx, attacker) -> {
                    if (ctx.attackTargetWasFaceDown() && attacker.controller() == ctx.opponent()
                            && ctx.effectiveAtk(attacker) < ctx.effectiveDef(ctx.source())) {
                        ctx.setCardCounter(ctx.source(), "axe_victim", attacker.uid);
                        ctx.setCardCounter(ctx.source(), "axe_inc", attacker.incarnation() + 1);
                    }
                }).build(),
                EffectDefinition.builder("axe", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && ctx.cardCounter(ctx.source(), "axe_victim") != 0)
                        .cost(EffectParts.Cost.of(Condition.ALWAYS, ctx -> {
                            ctx.setCardCounter(ctx.source(), "axe_victim_link", ctx.cardCounter(ctx.source(), "axe_victim"));
                            ctx.setCardCounter(ctx.source(), "axe_inc_link", ctx.cardCounter(ctx.source(), "axe_inc"));
                            ctx.setCardCounter(ctx.source(), "axe_victim", 0);
                        }))
                        .resolve(ctx -> {
                            CardInstance a = ctx.state().card(ctx.cardCounter(ctx.source(), "axe_victim_link"));
                            if (a != null && a.zone() == ZoneType.MONSTER_ZONE && a.incarnation() + 1 == ctx.cardCounter(ctx.source(), "axe_inc_link"))
                                ctx.destroy(a);
                        }).threatensMonsters(MonsterThreat.ANY_MONSTER).build())));

        // 8-Claws Scorpion — Once per turn, you can flip this card into face-down Defense Position. When this card attacks an
        // opponent's face-down Defense Position monster, this card's ATK becomes 2400 during damage calculation only.
        add(r, new SimpleScript(14261867L, List.of(turnSelfFaceDown(),
                EffectDefinition.builder("claws", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> ctx.state().damageTiming() == DamageStepTiming.CALCULATION && ctx.attacker() == ctx.source()
                                && ctx.attackTarget() != null && ctx.attackTarget().controller() == ctx.opponent() && ctx.attackTargetWasFaceDown()
                                ? 2400 - ctx.source().data.monster().atk() : 0, ctx -> 0).build())));

        // Guardian Sphinx — Once per turn: You can change this card to face-down Defense Position. When this card is Flip
        // Summoned: Return all monsters your opponent controls to the hand.
        add(r, new SimpleScript(40659562L, List.of(turnSelfFaceDown(),
                EffectDefinition.builder("sphinx", EffectType.TRIGGER).when(PgdScripts::flipSummoned)
                        .resolve(ctx -> List.copyOf(ctx.state().player(ctx.opponent()).monsters()).forEach(ctx::returnToHand)).build())));

        // Pyramid Turtle — When this card is destroyed by battle and sent to the GY: You can Special Summon 1 Zombie monster
        // with 2000 or less DEF from your Deck. (Position au choix, face recto.)
        add(r, SimpleScript.of(77044671L, EffectDefinition.builder("recruit", EffectType.TRIGGER).specialSummons().optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !pyramidZombies(ctx).isEmpty()
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> options = pyramidZombies(ctx);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), ctx.choosePosition(chosen));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Dark Scorpion Burglars — When this card inflicts Battle Damage to your opponent: Your opponent sends 1 Spell Card
        // from their Deck to the Graveyard.
        add(r, SimpleScript.of(40933924L, EffectDefinition.builder("burgle", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .resolve(ctx -> {
                    List<CardInstance> spells = ctx.state().player(ctx.opponent()).deck().stream().filter(c -> c.data.isSpell()).toList();
                    if (spells.isEmpty()) return;
                    ctx.selectRevealed(ctx.opponent(), "ygocraft.select.burglars", spells, 1, 1).forEach(ctx::sendToGraveyard);
                }).build()));
    }

    public static final com.ygocraft.engine.card.CardData WICKED_TOKEN = com.ygocraft.engine.card.CardData.monster(65810490L,
            "Wicked Token", new com.ygocraft.engine.card.MonsterData(com.ygocraft.engine.card.MonsterFrame.NORMAL, java.util.Set.of(),
                    com.ygocraft.engine.card.Attribute.DARK, MonsterRace.FIEND, 4, 1000, 1000), "");

    static void registerBatchB(CardScriptRegistry r) {
        // ---------------------------------------------------------------- Pièges Continus

        // Ordeal of a Traveler — When an opponent's monster declares an attack: Your opponent chooses 1 random card in your
        // hand and calls the type of the card (Monster, Spell, or Trap), and if they call it wrong, return the attacking
        // monster to the hand. (L'adversaire annonce avant le tirage : il ne voit pas la carte avant, c'est équivalent.)
        add(r, new SimpleScript(39537362L, List.of(activate(),
                EffectDefinition.builder("ordeal", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.AttackDeclared a
                                && ctx.state().card(a.attackerUid()) != null && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                        .condition(ctx -> handSize(ctx) > 0)
                        .resolve(ctx -> {
                            CardInstance attacker = ctx.attacker();
                            List<CardInstance> hand = ctx.state().player(ctx.controller()).hand();
                            if (!faceUpOnField(ctx.source()) || hand.isEmpty() || attacker == null
                                    || attacker.zone() != ZoneType.MONSTER_ZONE) return;
                            int call = ctx.chooseOption(ctx.opponent(), "ygocraft.select.call_card_type",
                                    List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap"));
                            CardInstance shown = hand.get(ctx.randomIndex(hand.size()));
                            ctx.reveal(shown);
                            if (cardType(shown) != call) ctx.returnToHand(attacker);
                        }).build())));

        // Bottomless Shifting Sand — At the end of your opponent's turn, destroy the face-up monster(s) with the highest ATK
        // on the field. During your own Standby Phase, if you have 4 or less cards in your hand, this card is destroyed.
        add(r, new SimpleScript(76532077L, List.of(activate(),
                EffectDefinition.builder("sand", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.opponent())
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            List<CardInstance> up = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
                            int best = up.stream().mapToInt(ctx::effectiveAtk).max().orElse(-1);
                            up.stream().filter(m -> ctx.effectiveAtk(m) == best).toList().forEach(ctx::destroy);
                        }).threatensMonsters(MonsterThreat.ANY_MONSTER).build(),
                EffectDefinition.builder("sinking", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && handSize(ctx) <= 4)
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.destroy(ctx.source()); }).build())));

        // Needle Wall — Once per turn, during your Standby Phase: Roll a six-sided die. Treat your opponent's Main Monster
        // Zones as numbers 1-5, counting from your right, and destroy the monster that is in the same Main Monster Zone as
        // the result. If the result is 6, roll again. (Zone n = n-ième zone de l'adversaire en partant de SA gauche.)
        add(r, new SimpleScript(38299233L, List.of(activate(),
                EffectDefinition.builder("needles", EffectType.TRIGGER).oncePerTurn().when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            int die = ctx.rollDie();
                            while (die == 6) die = ctx.rollDie();
                            int zone = die - 1;
                            for (CardInstance m : List.copyOf(ctx.state().player(ctx.opponent()).monsters()))
                                if (m.sequence() == zone) ctx.destroy(m);
                        }).threatensMonsters(MonsterThreat.ANY_MONSTER).build())));

        // Coffin Seller — Each time a monster(s) is sent to your opponent's GY: Inflict 300 damage to your opponent.
        add(r, new SimpleScript(65830223L, List.of(activate(),
                EffectDefinition.builder("coffin", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.GRAVEYARD
                                && ctx.state().card(m.uid()) != null && ctx.state().card(m.uid()).data.isMonster()
                                && ctx.state().card(m.uid()).owner == ctx.opponent() && ctx.state().card(m.uid()).zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.inflictDamage(ctx.opponent(), 300); }).build())));

        // Narrow Pass — This card can only be activated when both players have 2 monsters or less on their respective sides
        // of the field. Both players can only Normal Summon up to 2 additional monsters on their sides of the field.
        // (Compté depuis la résolution de l'activation : Invocations Normales et par Sacrifice ; les Poses ne comptent pas.)
        add(r, new SimpleScript(40172183L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().size() <= 2
                                && ctx.state().player(ctx.opponent()).monsters().size() <= 2)
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            for (int p = 0; p < 2; p++) ctx.setCardCounter(ctx.source(), "pass" + p, ctx.normalSummonCount(p) + 1);
                        }).build(),
                EffectDefinition.builder("pass", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_NORMAL_SUMMON, (ctx, c) -> {
                    int base = ctx.cardCounter(ctx.source(), "pass" + c.controller());
                    return base > 0 && ctx.normalSummonCount(c.controller()) - (base - 1) >= 2;
                }).build())));

        // Nightmare Wheel — Activate this card by targeting 1 monster your opponent controls; it cannot attack or change its
        // battle position. When it leaves the field, destroy this card. Once per turn, during your Standby Phase: Inflict
        // 500 damage to your opponent. That monster must be on the field to activate and to resolve this effect.
        add(r, new SimpleScript(54704216L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !faceUpOnField(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), "wheel", t.uid);
                            ctx.setCardCounter(ctx.source(), "wheel_inc", t.incarnation() + 1);
                        }).build(),
                EffectDefinition.builder("no_attack", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, PgdScripts::boundByWheel).build(),
                EffectDefinition.builder("no_position", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_CHANGE_POSITION, PgdScripts::boundByWheel).build(),
                EffectDefinition.builder("broken", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                                && m.uid() != 0 && m.uid() == ctx.cardCounter(ctx.source(), "wheel"))
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.destroy(ctx.source()); }).build(),
                EffectDefinition.builder("spin", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && wheelMonster(ctx) != null)
                        .resolve(ctx -> { if (faceUpOnField(ctx.source()) && wheelMonster(ctx) != null) ctx.inflictDamage(ctx.opponent(), 500); })
                        .build())));

        // ---------------------------------------------------------------- Contre-Pièges

        // Tutan Mask — When a Spell/Trap Card is activated that targets exactly 1 Zombie monster on the field (and no other
        // cards): Negate the activation, and if you do, destroy it.
        add(r, spell(3149764L, ctx -> {
            CardInstance t = soleTarget(ctx);
            return t != null && t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp() && ctx.race(t) == MonsterRace.ZOMBIE;
        }, Targeting.NONE, ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Curse of Royal — Negate the activation and the effect of a Spell or Trap Card that includes the effect of
        // destroying 1 Spell or Trap Card and destroy it. (Comme la référence EDOPro : une Magie / un Piège qui cible
        // exactement 1 Magie / Piège sur le Terrain pour le détruire.)
        add(r, spell(2926176L, ctx -> {
            CardInstance t = soleTarget(ctx);
            return t != null && ctx.respondingTo().effect().destroysTargets()
                    && (t.zone() == ZoneType.SPELL_TRAP_ZONE || t.zone() == ZoneType.FIELD_ZONE) && !t.data.isMonster();
        }, Targeting.NONE, ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Barrel Behind the Door — Activate only when a card's effect that would inflict damage to you is activated. Your
        // opponent takes the damage instead. (Pas contre l'effet d'une Magie / d'un Piège déjà sur le Terrain qui n'est
        // pas son activation, comme la référence EDOPro.)
        add(r, SimpleScript.of(78783370L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> damageEffectAgainst(ctx, ctx.controller()))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.redirectDamage(ctx.respondingTo(), ctx.controller()); }).build()));

        // Trap of Board Eraser — You can only activate this card when an effect that inflicts damage to your Life Points is
        // activated (except Battle Damage). Negate the Effect Damage you receive and your opponent then selects 1 card from
        // his/her hand and discards it.
        add(r, SimpleScript.of(3055837L, EffectDefinition.builder("activate", CARD_ACTIVATION).makesDiscard()
                .condition(ctx -> damageEffectAgainst(ctx, ctx.controller()) && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                    List<CardInstance> chosen = hand.isEmpty() ? List.of()
                            : ctx.select(ctx.opponent(), "ygocraft.select.board_eraser_discard", hand, 1, 1);
                    if (ctx.respondingTo() != null) ctx.negateDamage(ctx.respondingTo(), ctx.controller());
                    chosen.forEach(ctx::discard);
                }).build()));

        // ---------------------------------------------------------------- Pièges Normaux

        // Ring of Destruction — During your opponent's turn: Target 1 face-up monster your opponent controls whose ATK is
        // less than or equal to their LP; destroy that face-up monster, and if you do, take damage equal to its original
        // ATK, then inflict damage to your opponent, equal to the damage you took. You can only activate 1 "Ring of
        // Destruction" per turn.
        add(r, SimpleScript.of(83555666L, EffectDefinition.builder("activate", CARD_ACTIVATION).hardOncePerTurn()
                .inflictsDamage(EffectParts.DamageThreat.BOTH)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.opponent()
                        && ctx.effectiveAtk(c) <= ctx.state().player(ctx.opponent()).lifePoints()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int original = ctx.originalAtk(t);
                    if (!ctx.destroy(t)) return;
                    var me = ctx.state().player(ctx.controller());
                    int before = me.lifePoints();
                    ctx.inflictDamage(ctx.controller(), original);
                    int taken = before - me.lifePoints();
                    ctx.then();
                    if (taken > 0 && me.lifePoints() > 0) ctx.inflictDamage(ctx.opponent(), taken);
                }).threatensMonsters(MonsterThreat.TARGETED_MONSTER).build()));

        // Needle Ceiling — When there are 4 or more monsters on the field: Destroy all face-up monsters.
        add(r, spell(38411870L, ctx -> ctx.state().monstersOnField().size() >= 4
                        && ctx.state().monstersOnField().stream().anyMatch(CardInstance::isFaceUp), Targeting.NONE,
                ctx -> ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList().forEach(ctx::destroy)).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));

        // Statue of the Wicked — When this face-down card is destroyed and sent to the Graveyard, Special Summon 1 "Wicked
        // Token" (Fiend-Type/DARK/Level 4/ATK 1000/DEF 1000) on your side of the field. (Pas d'effet à l'activation : la
        // carte ne s'active pas.)
        add(r, SimpleScript.of(65810489L, EffectDefinition.builder("wicked", EffectType.TRIGGER).specialSummons()
                .when(PgdScripts::destroyedWhileSet)
                .resolve(ctx -> {
                    if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                    ctx.specialSummonToken(WICKED_TOKEN, ctx.controller(), pos);
                }).build()));

        // Dark Coffin — When this face-down card is destroyed and sent to the Graveyard, your opponent selects and executes
        // 1 of the following effects: ● Discard 1 random card in their hand. ● Select 1 monster on their side of the field
        // and destroy it.
        add(r, SimpleScript.of(1804528L, EffectDefinition.builder("coffin", EffectType.TRIGGER).makesDiscard()
                .when(PgdScripts::destroyedWhileSet)
                .resolve(ctx -> {
                    var them = ctx.state().player(ctx.opponent());
                    boolean hand = !them.hand().isEmpty(), monsters = !them.monsters().isEmpty();
                    if (!hand && !monsters) return;
                    int choice = hand && monsters ? ctx.chooseOption(ctx.opponent(), "ygocraft.select.dark_coffin",
                            List.of("ygocraft.option.coffin_discard", "ygocraft.option.coffin_destroy")) : hand ? 0 : 1;
                    if (choice == 0) { ctx.discardRandom(ctx.opponent(), 1); return; }
                    ctx.select(ctx.opponent(), "ygocraft.select.dark_coffin_destroy", them.monsters(), 1, 1).forEach(ctx::destroy);
                }).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));

        // Trap Dustshoot — Activate only if your opponent has 4 or more cards in their hand. Look at your opponent's hand,
        // select 1 Monster Card in it, and return that card to its owner's Deck. (Le reste de la main est montré ensuite.)
        add(r, spell(64697231L, ctx -> ctx.state().player(ctx.opponent()).hand().size() >= 4, Targeting.NONE, ctx -> {
            List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
            if (hand.isEmpty()) return;
            List<CardInstance> monsters = hand.stream().filter(c -> c.data.isMonster()).toList();
            List<CardInstance> chosen = ctx.selectRevealed("ygocraft.select.dustshoot", monsters, 1, 1);
            for (CardInstance c : hand) if (!c.data.isMonster()) ctx.reveal(c);
            for (CardInstance c : chosen) {
                ctx.sendToDeckTop(c);
                ctx.shuffleDeck(c.owner);
            }
        }));

        // Pyro Clock of Destiny — Move the turn count forward by 1 turn. The turn in which this card is activated continues
        // as normal. (Il faut un compte de tours en cours — Swords of Revealing Light, Lightforce Sword, Steel Scorpion ;
        // s'il y en a plusieurs, le joueur choisit lequel avancer, comme dans la référence EDOPro.)
        add(r, spell(1082946L, ctx -> !ctx.turnCountHolders().isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> holders = ctx.turnCountHolders();
            if (holders.isEmpty()) return;
            int i = ctx.chooseOption(ctx.controller(), "ygocraft.select.pyro_clock", holders.stream().map(c -> "card:" + c.data.id()).toList());
            ctx.advanceTurnCount(i);
        }).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));   // Steel Scorpion : le délai avancé détruit le monstre

        // Reckless Greed — Draw 2 cards and skip your next 2 Draw Phases.
        add(r, spell(37576645L, ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2, Targeting.NONE, ctx -> {
            ctx.draw(ctx.controller(), 2);
            ctx.skipNextPhase(ctx.controller(), Phase.DRAW);
            ctx.skipNextPhase(ctx.controller(), Phase.DRAW);
        }).drawsCards("activate"));

        // Pharaoh's Treasure — Shuffle this card face-up into your Deck. If you draw this face-up card that was added to the
        // Deck by this effect: Send it to the GY, then target 1 card in your GY, except this card; add that target to your
        // hand. (Effet obligatoire au moment de la pioche ; la cible est choisie à l'activation.)
        add(r, new SimpleScript(63571750L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).resolve(ctx -> {
                    if (!ctx.source().zone().isOnField()) return;
                    CardInstance inDeck = ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner);
                    if (inDeck != null && inDeck.zone() == ZoneType.DECK) ctx.setCardCounter(inDeck, "treasure", 1);
                }).build(),
                EffectDefinition.builder("treasure", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDrawn d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.HAND && ctx.previousCardCounter(ctx.source(), "treasure") == 1)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c != ctx.source()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() != ZoneType.HAND || !ctx.isStillValidTarget(t)) return;
                            ctx.sendToGraveyard(ctx.source());
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }).build())));

        // Curse of Aging — Discard 1 card from your hand. Decrease the ATK and DEF of all monsters on your opponent's side of
        // the field by 500 points until the end of the turn this card is activated. (Défausse = coût ; monstres face recto.)
        add(r, SimpleScript.of(41398771L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(CardInstance::isFaceUp))
                .cost(discardOne())
                .resolve(ctx -> {
                    for (CardInstance m : List.copyOf(ctx.state().player(ctx.opponent()).monsters()))
                        if (m.isFaceUp()) ctx.modifyStatsUntil(m, -500, -500, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Raigeki Break — Discard 1 card, then target 1 card on the field; destroy it.
        add(r, SimpleScript.of(4178474L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysTargets()
                .cost(discardOne())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).threatensMonsters(MonsterThreat.TARGETED_MONSTER).build()));

        // Disturbance Strategy — Your opponent shuffles their entire hand into the Deck, then draws the same number of cards.
        add(r, spell(77561728L, ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
            if (hand.isEmpty()) return;
            int returned = 0;
            for (CardInstance c : hand) {
                ctx.sendToDeckTop(c);
                if (c.zone() == ZoneType.DECK) returned++;
            }
            ctx.shuffleDeck(ctx.opponent());
            ctx.then();
            ctx.draw(ctx.opponent(), returned);
        }).drawsCards("activate"));

        // Rite of Spirit — Target 1 "Gravekeeper's" monster in your GY; Special Summon that target. This card's activation
        // and effect are unaffected by "Necrovalley".
        add(r, new SimpleScript(30450531L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && isGravekeeper(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build(),
                EffectDefinition.builder("valley_proof", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.UNAFFECTED_BY_NECROVALLEY, (ctx, c) -> false).build())));

        // Non Aggression Area — You can only activate this card during your Standby Phase. Discard 1 card from your hand.
        // Your opponent cannot Normal Summon, Set and/or Special Summon during his/her next turn. (Défausse = coût.)
        add(r, SimpleScript.of(76848240L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().phase() == Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller())
                .cost(discardOne())
                .resolve(ctx -> ctx.forbidSummonsDuringNextTurnOf(ctx.opponent())).build()));

        // D. Tribe — All monsters on your side of the field are treated as Dragon-Type until the End Phase of this turn.
        // (Les monstres face recto au moment de la résolution, comme la référence EDOPro.)
        add(r, spell(2833249L, ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(CardInstance::isFaceUp),
                Targeting.NONE, ctx -> {
                    for (CardInstance m : List.copyOf(ctx.state().player(ctx.controller()).monsters()))
                        if (m.isFaceUp()) ctx.changeRaceUntilEndOfTurn(m, MonsterRace.DRAGON);
                }));

        // Rope of Life — When a monster(s) is destroyed by battle and sent to your GY: Discard your entire hand (min.1), then
        // target 1 of those monsters; Special Summon it, and if you do, it gains 800 ATK.
        add(r, SimpleScript.of(93382620L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> c != ctx.source()),
                        ctx -> List.copyOf(ctx.state().player(ctx.controller()).hand()).forEach(ctx::discard)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && ctx.canBeSpecialSummoned(c) && justDestroyedByBattle(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) ctx.modifyStats(t, 800, 0);
                }).build()));
    }

    static void registerBatchA(CardScriptRegistry r) {
        // Mirage of Nightmare — Once per turn, during your opponent's Standby Phase: Draw cards until you have 4 cards in
        // your hand. If you do, during your next Standby Phase after that: Randomly discard the same number of cards you
        // drew (or your entire hand). (Le rejet n'a lieu que si la Magie est encore face recto : la détruire avant
        // évite de défausser, comme sur la carte réelle.)
        add(r, new SimpleScript(41482598L, List.of(activate(),
                EffectDefinition.builder("mirage", EffectType.TRIGGER).drawsCards().oncePerTurn()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()) && handSize(ctx) < 4)
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            int before = handSize(ctx);
                            if (before >= 4) return;
                            ctx.draw(ctx.controller(), 4 - before);
                            int drawn = handSize(ctx) - before;
                            if (drawn > 0) ctx.setCardCounter(ctx.source(), "mirage", ctx.cardCounter(ctx.source(), "mirage") + drawn);
                        }).build(),
                EffectDefinition.builder("nightmare", EffectType.TRIGGER).makesDiscard()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.cardCounter(ctx.source(), "mirage") > 0)
                        .resolve(ctx -> {
                            int n = ctx.cardCounter(ctx.source(), "mirage");
                            if (n <= 0 || !faceUpOnField(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), "mirage", 0);
                            ctx.discardRandom(ctx.controller(), n);
                        }).build())));

        // Call of the Mummy — Once per turn: You can Special Summon 1 Zombie monster from your hand. You must control no
        // monsters to activate and to resolve this effect.
        add(r, new SimpleScript(4861205L, List.of(activate(),
                EffectDefinition.builder("mummy", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> noMonsters(ctx) && !zombiesInHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> zombies = zombiesInHand(ctx);
                            if (!noMonsters(ctx) || zombies.isEmpty() || !faceUpOnField(ctx.source())) return;
                            CardInstance z = ctx.select("ygocraft.select.special_summon_hand", zombies, 1, 1).getFirst();
                            ctx.specialSummon(z, ctx.controller(), ctx.choosePosition(z));
                        }).build())));

        // Card Shuffle — Pay 300 LP to use this card's effect. Shuffle either your or your opponent's Deck. You can only use
        // this effect during your turn, once per turn.
        add(r, new SimpleScript(12183332L, List.of(activate(),
                EffectDefinition.builder("shuffle", EffectType.IGNITION).oncePerTurn().cost(payLp(300))
                        .resolve(ctx -> {
                            int which = ctx.chooseOption(ctx.controller(), "ygocraft.select.shuffle_deck",
                                    List.of("ygocraft.option.my_deck", "ygocraft.option.opponent_deck"));
                            ctx.shuffleDeck(which == 0 ? ctx.controller() : ctx.opponent());
                        }).build())));

        // Dark Room of Nightmare — Each time your opponent takes damage from a card effect, except "Dark Room of
        // Nightmare", inflict 300 damage to your opponent.
        add(r, new SimpleScript(85562745L, List.of(activate(),
                EffectDefinition.builder("room", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.EffectDamage d
                                && d.player() == ctx.opponent() && d.amount() > 0 && !fromDarkRoom(ctx, d.sourceUid()))
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.inflictDamage(ctx.opponent(), 300); })
                        .build())));

        // Dark Snake Syndrome — During each of your Standby Phases: Inflict damage to both players. This damage begins at
        // 200 and is doubled during each of your following Standby Phases.
        add(r, new SimpleScript(47233801L, List.of(activate(),
                EffectDefinition.builder("venom", EffectType.TRIGGER).when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            int doublings = ctx.cardCounter(ctx.source(), "snake");
                            int damage = 200 << Math.min(doublings, 20);
                            ctx.setCardCounter(ctx.source(), "snake", doublings + 1);
                            ctx.inflictDamage(ctx.controller(), damage);
                            ctx.inflictDamage(ctx.opponent(), damage);
                        }).build())));

        // Banner of Courage — All monsters you control gain 200 ATK during your Battle Phase only.
        add(r, new SimpleScript(10012614L, List.of(activate(),
                EffectDefinition.builder("banner", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller(),
                                ctx -> ctx.state().turnPlayer() == ctx.controller() && ctx.state().phase() == Phase.BATTLE ? 200 : 0,
                                ctx -> 0).build())));

        // Buster Rancher — Only a monster with 1000 or less ATK can be equipped with this card. During damage calculation,
        // the equipped monster gains 2500 ATK if the opponent's monster it battles is in Attack Position with 2500 or more
        // ATK, OR in Defense Position with 2500 or more DEF. (Limite d'équipement vérifiée en continu, sans compter son
        // propre bonus.)
        add(r, new SimpleScript(84740193L, List.of(
                equip((ctx, c) -> Filters.faceUpMonster().test(ctx, c) && ctx.effectiveAtk(c) <= 1000, 0, 0),
                EffectDefinition.builder("rancher", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), PgdScripts::rancherBonus, ctx -> 0).build(),
                EffectDefinition.builder("limit", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || ctx.effectiveAtk(m) - rancherBonus(ctx) <= 1000;
                }).build())));

        // Necrovalley — All "Gravekeeper's" monsters gain 500 ATK and DEF. Cards in the Graveyard cannot be banished.
        // Negate any card effect that would move a card in the Graveyard to a different place. Negate any card effect that
        // changes Types or Attributes in the Graveyard. (Règle NECROVALLEY du moteur : les effets ne peuvent ni cibler, ni
        // déplacer, ni bannir une carte du Cimetière ; aucun effet du jeu ne change un Type / Attribut au Cimetière.)
        add(r, new SimpleScript(NECROVALLEY, List.of(activate(),
                EffectDefinition.builder("valley", EffectType.CONTINUOUS)
                        .aura(new EffectParts.StatAura((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && isGravekeeper(c), 500, 500))
                        .build(),
                EffectDefinition.builder("tombs", EffectType.CONTINUOUS).restriction(RestrictionKind.NECROVALLEY, (ctx, c) -> false).build())));

        // Book of Life — Target 1 Zombie monster in your GY and 1 monster in your opponent's GY; Special Summon the first
        // target, also banish the second target.
        add(r, SimpleScript.of(2204140L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> c.data.isMonster()
                        && c.data.monster().race() == MonsterRace.ZOMBIE && ctx.canBeTargeted(c) && ctx.canBeSpecialSummoned(c))
                        && ctx.canBanishFromGraveyard()
                        && ctx.state().player(ctx.opponent()).graveyard().stream().anyMatch(c -> c.data.isMonster() && ctx.canBeTargeted(c)))
                .target(new Targeting(2, 2, (ctx, c) -> Filters.monsterInGraveyard().test(ctx, c)
                        && (c.owner == ctx.controller() ? c.data.monster().race() == MonsterRace.ZOMBIE && ctx.canBeSpecialSummoned(c)
                        : ctx.canBanishFromGraveyard()))
                        .withSetRule((ctx, chosen) -> chosen.stream().filter(c -> c.owner == ctx.controller()).count() <= 1
                                && chosen.stream().filter(c -> c.owner != ctx.controller()).count() <= 1))
                .resolve(ctx -> {
                    CardInstance zombie = null, other = null;
                    for (CardInstance t : ctx.targets()) if (t.owner == ctx.controller()) zombie = t; else other = t;
                    BattlePosition pos = zombie != null && ctx.isStillValidTarget(zombie) ? ctx.choosePosition(zombie) : null;
                    if (pos != null) ctx.specialSummon(zombie, ctx.controller(), pos);
                    if (other != null && ctx.isStillValidTarget(other)) ctx.banish(other);
                }).build()));

        // Book of Taiyou — Flip 1 face-down monster on the field into face-up Attack Position. (Effet FLIP déclenché.)
        add(r, spell(38699854L, Condition.ALWAYS,
                Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()),
                ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && !ctx.target(0).isFaceUp()) ctx.changePosition(ctx.target(0), BattlePosition.FACE_UP_ATTACK); }));

        // Secret Pass to the Treasures — Select 1 face-up monster with 1000 or less ATK you control. This turn, it can
        // attack your opponent directly.
        add(r, spell(77876207L, Condition.ALWAYS,
                Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                        && ctx.effectiveAtk(c) <= 1000),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c == t);
                }));

        // Timidity — Neither player can destroy Set Spell and Trap Cards on the field until your opponent's next End Phase.
        add(r, spell(40350910L, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.restrictUntilEndOfTurn(
                RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                (c2, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && !c.isFaceUp(),
                ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 1 : 0))));

        // Dark Designator — Declare 1 Monster Card name. If the declared card is in your opponent's Deck, add 1 of that
        // card to your opponent's hand.
        add(r, SimpleScript.of(78053598L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !monsterNames(ctx).isEmpty())
                .cost(EffectParts.Cost.declaring("ygocraft.select.declare_name",      // nom déclaré à l'activation
                        ctx -> monsterNames(ctx).stream().map(c -> "card:" + c.id()).toList()))
                .resolve(ctx -> {
                    long declared = monsterNames(ctx).get(ctx.costValue()).id();
                    List<CardInstance> copies = ctx.state().player(ctx.opponent()).deck().stream().filter(c -> c.data.id() == declared).toList();
                    if (copies.isEmpty()) return;
                    ctx.returnToHand(copies.getFirst());
                    ctx.shuffleDeck(ctx.opponent());
                }).build()));

        // Reasoning — Your opponent declares a monster Level from 1 to 12. Excavate cards from the top of your Deck until
        // you excavate a monster that can be Normal Summoned/Set, then, if that monster is the same Level as the one
        // declared, send all excavated cards to the GY. If not, Special Summon the excavated monster, also send the
        // remaining cards to the GY. (Aucun monstre possible dans le Deck : rien n'est envoyé, le Deck est mélangé.)
        add(r, SimpleScript.of(58577036L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                .resolve(ctx -> {
                    List<String> levels = new ArrayList<>();
                    for (int lv = 1; lv <= 12; lv++) levels.add("number:" + lv);
                    int declared = 1 + ctx.chooseOption(ctx.opponent(), "ygocraft.select.declare_level", levels);
                    List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                    int stop = -1;
                    for (int i = 0; i < deck.size(); i++) if (ctx.canBeNormalSummonedOrSet(deck.get(i))) { stop = i; break; }
                    List<CardInstance> excavated = stop < 0 ? deck : deck.subList(0, stop + 1);
                    CardInstance monster = stop < 0 ? null : deck.get(stop);
                    boolean summon = monster != null && monster.data.monster().level() != declared && ctx.canBeSpecialSummoned(monster);
                    BattlePosition pos = summon ? ctx.choosePosition(monster) : null;     // tout choix AVANT la moindre action
                    List<CardInstance> shown = List.copyOf(excavated);
                    shown.forEach(ctx::reveal);
                    if (monster == null) { ctx.shuffleDeck(ctx.controller()); return; }
                    if (summon) ctx.specialSummon(monster, ctx.controller(), pos);
                    for (CardInstance c : shown) if (c != monster || !summon) if (c.zone() == ZoneType.DECK) ctx.sendToGraveyard(c);
                }).build()));

        // Different Dimension Capsule — Select 1 card from your Deck and remove it from play face-down. During your 2nd
        // Standby Phase after activation, destroy this card and add the removed card to your hand.
        add(r, new SimpleScript(11961740L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                            if (deck.isEmpty()) return;
                            CardInstance chosen = ctx.select("ygocraft.select.capsule", deck, 1, 1).getFirst();
                            ctx.banishFaceDown(chosen);
                            ctx.shuffleDeck(ctx.controller());
                            if (!ctx.source().zone().isOnField()) return;
                            ctx.keepOnFieldWithCount(ctx.source(), 2);   // 2 Standby Phases
                            ctx.setCardCounter(ctx.source(), "capsule", chosen.uid);
                            ctx.setCardCounter(ctx.source(), "capsule_standby", 0);
                        }).build(),
                EffectDefinition.builder("open", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.cardCounter(ctx.source(), "capsule") != 0)
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            int seen = ctx.cardCounter(ctx.source(), "capsule_standby") + 1;
                            ctx.setCardCounter(ctx.source(), "capsule_standby", seen);
                            if (seen < 2) { ctx.keepOnFieldWithCount(ctx.source(), 2 - seen); return; }
                            CardInstance kept = ctx.state().card(ctx.cardCounter(ctx.source(), "capsule"));
                            ctx.destroy(ctx.source());
                            if (kept != null && kept.zone() == ZoneType.BANISHED && !kept.isFaceUp()) ctx.returnToHand(kept);
                        }).build())));

        // Hieroglyph Lithograph — Pay 1000 LP. During the current Duel, your hand size limit becomes 7.
        add(r, SimpleScript.of(10248192L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(payLp(1000))
                .resolve(ctx -> ctx.setHandLimit(ctx.controller(), 7)).build()));

        // Terraforming — Add 1 Field Spell from your Deck to your hand.
        add(r, spell(73628505L, ctx -> !fieldSpellsInDeck(ctx).isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> found = fieldSpellsInDeck(ctx);
            if (found.isEmpty()) return;
            ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
            ctx.shuffleDeck(ctx.controller());
        }));

        // Metamorphosis — Tribute 1 monster. Special Summon 1 Fusion Monster from your Extra Deck with the same Level as
        // the Tributed monster. (Invocation Spéciale, pas une Invocation Fusion.)
        add(r, SimpleScript.of(46411259L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", PgdScripts::metamorphosisTributes, 1, (ctx, chosen) -> {
                    ctx.setCostValue(ctx.level(chosen.getFirst()));
                    ctx.tribute(chosen.getFirst());
                }))
                .resolve(ctx -> {
                    List<CardInstance> fusions = fusionsOfLevel(ctx, ctx.costValue());
                    if (fusions.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.fusion_extra", fusions, 1, 1).getFirst();
                    ctx.specialSummonFromExtra(f, ctx.choosePosition(f));
                }).build()));

        // Royal Tribute — If you control "Necrovalley": Both players discard any monsters in their hands.
        add(r, spell(72405967L, PgdScripts::controlsNecrovalley, Targeting.NONE, ctx -> {
            if (!controlsNecrovalley(ctx)) return;
            for (int p : new int[]{ctx.controller(), ctx.opponent()})
                for (CardInstance c : List.copyOf(ctx.state().player(p).hand())) if (c.data.isMonster()) ctx.discard(c);
        }).makesDiscard("activate"));

        // Reversal Quiz — Send all cards in your hand and on your side of the field to the GY. Call the type of card
        // (Spell, Trap, or Monster) on top of your Deck. If you call it right, exchange your current LP with your
        // opponent's. (L'appel est demandé avant d'envoyer les cartes : rien ne le renseigne et aucun choix ne peut venir
        // après une action.)
        add(r, spell(5990062L, Condition.ALWAYS, Targeting.NONE, ctx -> {
            int call = ctx.chooseOption(ctx.controller(), "ygocraft.select.call_card_type",
                    List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap"));
            var me = ctx.state().player(ctx.controller());
            List<CardInstance> sent = new ArrayList<>(me.hand());
            for (CardInstance c : ctx.state().allCards())
                if (c.controller() == ctx.controller() && c.zone().isOnField() && c != ctx.source()) sent.add(c);
            for (CardInstance c : sent) if (c.zone() == ZoneType.HAND || c.zone().isOnField()) ctx.sendToGraveyard(c);
            List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
            if (deck.isEmpty()) return;
            CardInstance top = deck.getFirst();
            ctx.reveal(top);
            int type = top.data.isMonster() ? 0 : top.data.isSpell() ? 1 : 2;
            if (type == call) ctx.exchangeLifePoints();
        }));

        // Question — Your opponent cannot check cards in the Graveyard while answering. Your opponent calls the name of
        // the first monster found at the bottom of your Graveyard. Right: that monster is banished. Wrong: it is Special
        // Summoned to your side of the field. (L'adversaire choisit parmi tous les noms de monstres du jeu.)
        add(r, spell(38723936L, ctx -> bottomMonster(ctx) != null, Targeting.NONE, ctx -> {
            CardInstance bottom = bottomMonster(ctx);
            if (bottom == null) return;
            List<com.ygocraft.engine.card.CardData> names = monsterNames(ctx);
            long called = names.get(ctx.chooseOption(ctx.opponent(), "ygocraft.select.question",
                    names.stream().map(c -> "card:" + c.id()).toList())).id();
            if (called == bottom.data.id()) { ctx.banish(bottom); return; }
            if (ctx.canBeSpecialSummoned(bottom)) ctx.specialSummon(bottom, ctx.controller(), ctx.choosePosition(bottom));
        }).specialSummons("activate"));

        // Book of Moon — Target 1 face-up monster on the field; change that target to face-down Defense Position.
        add(r, spell(14087893L, Condition.ALWAYS, Targeting.exactly(1, Filters.faceUpMonster()), ctx -> {
            CardInstance t = ctx.target(0);
            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
        }));

        // Pyramid Energy — Choose 1 : all face-up monsters you control gain 200 ATK until the End Phase, or 500 DEF.
        add(r, SimpleScript.of(76754619L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .cost(EffectParts.Cost.declaring("ygocraft.select.pyramid_energy",      // « select and activate 1 »
                        ctx -> List.of("ygocraft.option.pyramid_atk", "ygocraft.option.pyramid_def")))
                .resolve(ctx -> {
            int choice = ctx.costValue();
            for (CardInstance m : List.copyOf(ctx.state().player(ctx.controller()).monsters()))
                if (m.isFaceUp()) ctx.modifyStatsUntil(m, choice == 0 ? 200 : 0, choice == 0 ? 0 : 500, EffectContext.Until.END_OF_TURN);
        }).build()));
    }

    // =========================================================================== outils

    /** « Once per turn: You can change this card to face-down Defense Position. » (effet d'Ignition, OPT par exemplaire) */
    private static EffectDefinition turnSelfFaceDown() {
        return EffectDefinition.builder("set", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && ctx.faceDownAllowed())
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE);
                }).build();
    }

    /** « When this card is Flip Summoned » */
    private static boolean flipSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == com.ygocraft.engine.summon.SummonType.FLIP;
    }

    /** « When this card is Normal Summoned or flipped face-up » */
    private static boolean normalSummonedOrFlipped(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s) return s.uid() == ctx.source().uid
                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE);
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    /** Monstres face recto de 1400 ATK ou moins qui viennent d'être Invoqués Normalement ou Spécialement (King Tiger Wanghu). */
    private static List<CardInstance> weakSummoned(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.Summoned s && s.uid() != ctx.source().uid && s.type() != com.ygocraft.engine.summon.SummonType.FLIP
                    && s.type() != com.ygocraft.engine.summon.SummonType.SET) {
                CardInstance m = ctx.state().card(s.uid());
                if (weak(ctx, m) && !out.contains(m)) out.add(m);
            }
        return out;
    }

    private static boolean weak(EffectContext ctx, CardInstance m) {
        return m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp() && ctx.effectiveAtk(m) <= 1400;
    }

    /** Cartes de votre Deck qui portent exactement ce nom. */
    private static List<CardInstance> named(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> Filters.hasName(c, name)).toList();
    }

    /** Arsenal Bug : aucun autre Insecte face recto de votre côté. */
    private static boolean lonelyBug(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .noneMatch(m -> m != ctx.source() && m.isFaceUp() && ctx.race(m) == MonsterRace.INSECT);
    }

    private static List<CardInstance> pyramidZombies(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().race() == MonsterRace.ZOMBIE && c.data.monster().def() <= 2000 && ctx.canBeSpecialSummoned(c)).toList();
    }

    /**
     * A Cat of Ill Omen / An Owl of Luck : 1 carte du Deck choisie, placée sur le dessus du Deck (mélangé avant) — ou
     * ajoutée à la main si Necrovalley est sur le Terrain et que le joueur le veut.
     */
    private static void topOrHand(EffectContext ctx, java.util.function.Predicate<CardInstance> kind) {
        List<CardInstance> options = ctx.state().player(ctx.controller()).deck().stream().filter(kind).toList();
        if (options.isEmpty()) return;
        CardInstance chosen = ctx.select("ygocraft.select.search_deck", options, 1, 1).getFirst();
        boolean valley = necrovalleyOnField(ctx);
        boolean toHand = valley && ctx.chooseOption(ctx.controller(), "ygocraft.select.top_or_hand",
                List.of("ygocraft.option.deck_top", "ygocraft.option.to_hand")) == 1;
        if (toHand) { ctx.returnToHand(chosen); ctx.shuffleDeck(ctx.controller()); return; }
        ctx.shuffleDeck(ctx.controller());
        ctx.sendToDeckTop(chosen);
    }

    /** 0 = Monstre, 1 = Magie, 2 = Piège (ordre des options « ygocraft.option.card_* »). */
    private static int cardType(CardInstance c) { return c.data.isMonster() ? 0 : c.data.isSpell() ? 1 : 2; }

    /** La seule cible de l'activation d'une Magie / d'un Piège à laquelle on répond (null sinon). */
    private static CardInstance soleTarget(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.effect().type() != CARD_ACTIVATION || link.source().data.isMonster() || link.targetUids().size() != 1) return null;
        CardInstance t = ctx.state().card(link.targetUids().getFirst());
        return t != null && t.incarnation() == link.targetIncarnations().getFirst() ? t : null;
    }

    /**
     * Le maillon auquel on répond est un effet qui infligerait des dommages à {@code player} : effet de monstre ou
     * activation d'une Magie / d'un Piège (pas l'effet d'une Magie / d'un Piège déjà face recto, référence EDOPro).
     */
    private static boolean damageEffectAgainst(EffectContext ctx, int player) {
        var link = ctx.respondingTo();
        if (link == null) return false;
        if (!link.source().data.isMonster() && link.effect().type() != CARD_ACTIVATION) return false;
        return ctx.wouldInflictDamage(link, player);
    }

    /** « When this face-down card is destroyed and sent to the Graveyard » (depuis le Terrain). */
    private static boolean destroyedWhileSet(EffectContext ctx, DuelEvent e) {
        CardInstance self = ctx.source();
        return e instanceof DuelEvent.CardMoved m && m.uid() == self.uid && m.to() == ZoneType.GRAVEYARD && m.from().isOnField()
                && self.zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(self) && !ctx.wasFaceUpWhenItLeftTheField(self);
    }

    /** Ce monstre vient d'être détruit au combat (événements qui ont ouvert cette fenêtre). */
    private static boolean justDestroyedByBattle(EffectContext ctx, CardInstance c) {
        return ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == c.uid);
    }

    private static boolean boundByWheel(EffectContext ctx, CardInstance c) {
        int uid = ctx.cardCounter(ctx.source(), "wheel");
        return uid != 0 && c.uid == uid && c.incarnation() + 1 == ctx.cardCounter(ctx.source(), "wheel_inc");
    }

    /** Le monstre de Nightmare Wheel, s'il est encore sur le Terrain. */
    private static CardInstance wheelMonster(EffectContext ctx) {
        CardInstance m = ctx.state().card(ctx.cardCounter(ctx.source(), "wheel"));
        return m != null && m.zone() == ZoneType.MONSTER_ZONE && boundByWheel(ctx, m) ? m : null;
    }

    /** Coût « Défaussez 1 carte » (une autre carte que celle-ci). */
    private static EffectParts.Cost discardOne() {
        return EffectParts.Cost.choose("ygocraft.select.discard_cost",
                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                (ctx, chosen) -> chosen.forEach(ctx::discard));
    }

    private static final ThreadLocal<Boolean> RANCHER = ThreadLocal.withInitial(() -> false);

    private static int rancherBonus(EffectContext ctx) {
        CardInstance m = ctx.equippedMonster(ctx.source());
        if (m == null || ctx.state().damageTiming() != DamageStepTiming.CALCULATION) return 0;
        CardInstance other = ctx.attacker() == m ? ctx.attackTarget() : ctx.attackTarget() == m ? ctx.attacker() : null;
        if (other == null || other.controller() == m.controller() || other.zone() != ZoneType.MONSTER_ZONE) return 0;
        if (RANCHER.get()) return 0;   // deux monstres équipés se comparent : sinon récursion sans fin
        RANCHER.set(true);
        try {
            boolean strong = other.position().isAttack() ? ctx.effectiveAtk(other) >= 2500 : ctx.effectiveDef(other) >= 2500;
            return strong ? 2500 : 0;
        } finally { RANCHER.set(false); }
    }

    static boolean isGravekeeper(CardInstance c) { return c.data.name().startsWith("Gravekeeper's"); }

    private static boolean fromDarkRoom(EffectContext ctx, int uid) {
        CardInstance src = ctx.state().card(uid);
        return src != null && src.data.id() == 85562745L;
    }

    private static int handSize(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand().size(); }

    private static boolean noMonsters(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters().isEmpty(); }

    private static List<CardInstance> zombiesInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.ZOMBIE && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<com.ygocraft.engine.card.CardData> monsterNames(EffectContext ctx) {
        return ctx.allCardNames().stream().filter(com.ygocraft.engine.card.CardData::isMonster).toList();
    }

    private static List<CardInstance> fieldSpellsInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isSpell() && c.data.spellType() == SpellType.FIELD).toList();
    }

    private static List<CardInstance> metamorphosisTributes(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> !fusionsOfLevel(ctx, ctx.level(m)).isEmpty()).toList();
    }

    private static List<CardInstance> fusionsOfLevel(EffectContext ctx, int level) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(f -> f.data.isMonster() && f.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION
                        && f.data.monster().level() == level && !com.ygocraft.engine.summon.MaterialRules.fusionFirst(f.data)).toList();
    }

    static boolean controlsNecrovalley(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.data.id() == NECROVALLEY && c.controller() == ctx.controller()
                && c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp());
    }

    /** Le premier monstre en partant du bas du Cimetière (la carte arrivée le plus tôt). */
    private static CardInstance bottomMonster(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()).findFirst().orElse(null);
    }

    private static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    /** Début de la Standby Phase de {@code player}, cette carte face recto sur le Terrain. */
    private static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return faceUpOnField(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                && ctx.state().turnPlayer() == player;
    }

    private static EffectParts.Cost payLp(int amount) {
        return EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= amount, ctx -> ctx.payLifePoints(amount));
    }

    private static EffectDefinition activate() { return EffectDefinition.builder("activate", CARD_ACTIVATION).build(); }

    private static EffectDefinition equip(EffectParts.CardFilter target, int atk, int def) {
        return EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
                }).build();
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
