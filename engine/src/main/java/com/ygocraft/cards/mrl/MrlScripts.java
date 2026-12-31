package com.ygocraft.cards.mrl;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Spell Ruler / Magic Ruler (MRL). Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 *
 * <p>Lot A : Terrains d'Attribut (Gaia Power…), Ookazi, Upstart Goblin, Mystical Space Typhoon, Giant Trunade,
 * Final Destiny, monstres « recruteurs » (Mystic Tomato, Shining Angel, Giant Rat, Mother Grizzly,
 * Flying Kamakiri #1).</p>
 */
public final class MrlScripts {
    private MrlScripts() {}

    /** IDs des cartes à effet de MRL déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchB(r);
        registerBatchC(r);
        registerBatchD(r);
        registerBatchE(r);
        registerBatchF(r);
        registerBatchG(r);
    }

    static final long SWORDS_OF_REVEALING_LIGHT = 72302403L, RELINQUISHED = 64631466L;

    /**
     * Lot G : Cyber Jar, Spear Cretin, Kotodama, Weather Report, Tailor of the Fickle, Fairy's Hand Mirror, Chain Energy,
     * Relinquished.
     */
    static void registerBatchG(CardScriptRegistry r) {
        // Cyber Jar — FLIP: Destroy all monsters on the field, then both players reveal the top 5 cards of their Decks, then
        // Special Summon all revealed Level 4 or lower monsters in face-up Attack or face-down Defense Position, also add
        // any remaining cards to their hand. (moins de 5 cartes : autant que possible)
        add(r, SimpleScript.of(34124316L, EffectDefinition.builder("flip", EffectType.FLIP).specialSummons().resolve(ctx -> {
            // tous les choix (positions) d'abord, avant de modifier le duel
            List<List<CardInstance>> tops = new ArrayList<>();
            java.util.Map<CardInstance, BattlePosition> positions = new java.util.HashMap<>();
            for (int p = 0; p < 2; p++) {
                List<CardInstance> deck = ctx.state().player(p).deck();
                List<CardInstance> top = List.copyOf(deck.subList(0, Math.min(5, deck.size())));
                tops.add(top);
                for (CardInstance c : top)
                    if (jarSummonable(ctx, c)) {
                        int o = ctx.chooseOption(p, "ygocraft.select.cyber_jar_position",
                                List.of("ygocraft.option.attack", "ygocraft.option.defense_set"));
                        positions.put(c, o == 0 ? BattlePosition.FACE_UP_ATTACK : BattlePosition.FACE_DOWN_DEFENSE);
                    }
            }
            ctx.state().monstersOnField().forEach(ctx::destroy);
            ctx.then();
            for (int p = 0; p < 2; p++) {
                for (CardInstance c : tops.get(p)) ctx.reveal(c);
                for (CardInstance c : tops.get(p)) {
                    BattlePosition pos = positions.get(c);
                    if (pos == null || !ctx.specialSummon(c, p, pos)) ctx.returnToHand(c);
                }
            }
        }).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));
        // Spear Cretin — FLIP: When this card is sent to the GY after being flipped, each player selects 1 monster from
        // their GY, and Special Summons it in face-up Attack Position or face-down Defense Position.
        // Spear Cretin — chaque joueur cible 1 monstre de son Cimetière (EDOPro) ; « après avoir été retourné ».
        add(r, new SimpleScript(58551308L, List.of(
                EffectDefinition.builder("flip", EffectType.FLIP).specialSummons()
                        .target(Targeting.eachPlayer((ctx, p) -> ctx.source().zone() == ZoneType.GRAVEYARD ? cretinChoices(ctx, p) : List.of()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.setCardCounter(ctx.source(), "flipped", 1);
                            else cretinRevival(ctx);                                       // retourné par une attaque puis détruit
                        }).build(),
                EffectDefinition.builder("revive", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), "flipped") == 1)
                        .target(Targeting.eachPlayer(MrlScripts::cretinChoices))
                        .resolve(MrlScripts::cretinRevival).build())));
        // Kotodama : face-up monsters with the same name on the field are destroyed (the newly face-up ones; all of
        // them if they arrived at the same time). (Effet continu sans chaîne, comme EDOPro.)
        add(r, SimpleScript.of(19406822L, EffectDefinition.builder("same_name", EffectType.CONTINUOUS)
                .onEvent(EffectParts.EventListener.batch((ctx, events) -> kotodamaVictims(ctx, events).forEach(ctx::destroy))).build()));
        // Weather Report — FLIP: Destroys all of your opponent's face-up "Swords of Revealing Light". If one is destroyed,
        // you can perform your Battle Phase twice this turn (or your next turn, if activated during your opponent's turn).
        add(r, SimpleScript.of(72053645L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
            boolean destroyed = false;
            for (CardInstance c : ctx.state().player(ctx.opponent()).spellTraps())
                if (c.isFaceUp() && c.data.id() == SWORDS_OF_REVEALING_LIGHT && ctx.destroy(c)) destroyed = true;
            if (destroyed) ctx.grantSecondBattlePhase(ctx.controller());
        }).build()));
        // Tailor of the Fickle : Switch 1 Equip Card equipped to a monster to another correct target.
        // Tailor of the Fickle — cible l'Équipement puis son nouveau monstre (EDOPro) ; monstre invalide : l'Équipement part au Cimetière.
        add(r, spell(43641473L, ctx -> !tailorPairs(ctx).isEmpty(),
                Targeting.exactly(2, (ctx, c) -> tailorPairs(ctx).stream().anyMatch(p -> p[0] == c || p[1] == c))
                        .withSetRule((ctx, s) -> tailorPairs(ctx).stream().anyMatch(p -> s.contains(p[0]) && s.contains(p[1]))),
                ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    CardInstance equip = a.zone() == ZoneType.SPELL_TRAP_ZONE ? a : b, to = equip == a ? b : a;
                    if (equip.zone() != ZoneType.SPELL_TRAP_ZONE || !equip.isFaceUp() || !ctx.isStillValidTarget(equip)) return;
                    if (to.zone() == ZoneType.MONSTER_ZONE && ctx.isStillValidTarget(to) && ctx.canEquipTo(equip, to)) ctx.moveEquip(equip, to);
                    else ctx.sendToGraveyard(equip);
                }));
        // Fairy's Hand Mirror : When your opponent activates a Spell Card that targets exactly 1 monster (and no other
        // cards) on the field: Target another card that would be an appropriate target; that Spell now targets it.
        add(r, SimpleScript.of(17653779L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> mirrorable(ctx, ctx.respondingTo()))
                .target(Targeting.exactly(1, (ctx, c) -> ctx.respondingTo() != null && ctx.isAppropriateTarget(ctx.respondingTo(), c)))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link != null && ctx.isStillValidTarget(ctx.target(0))) ctx.retarget(link, ctx.target(0));
                }).build()));
        // Chain Energy : Each player must pay 500 LP per card to Normal Summon, Special Summon, Set or activate cards from
        // their hand.
        add(r, new SimpleScript(79323590L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("energy", EffectType.CONTINUOUS).handTax(500).build())));
        // Relinquished : Once per turn: target 1 monster your opponent controls; equip it to this card (max. 1). This
        // card's ATK/DEF become equal to that equipped monster's. If this card would be destroyed by battle, destroy that
        // equipped monster instead. While equipped with it, battle damage you take from battles involving this card
        // inflicts equal effect damage to your opponent.
        add(r, new SimpleScript(RELINQUISHED, List.of(absorb(), copyEquipped(),
                EffectDefinition.builder("mirror", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller()
                                && b.victimUid() == ctx.source().uid && relinquishedEquip(ctx) != null)
                        // montant retenu à l'activation : « ce qui vient de se passer » change pendant la chaîne
                        .cost(EffectParts.Cost.of(Condition.ALWAYS, ctx -> {
                            int amount = 0;
                            for (DuelEvent e : ctx.recentEvents())
                                if (e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller() && b.victimUid() == ctx.source().uid)
                                    amount += b.amount();
                            ctx.setCostValue(amount);
                        }))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())).build())).inflictsDamage("mirror", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
    }

    /** Spear Cretin : chaque joueur choisit 1 monstre de son Cimetière (tous les choix d'abord), puis les Invocations. */
    private static List<CardInstance> cretinChoices(EffectContext ctx, int p) {
        if (ctx.state().player(p).freeMonsterZone() < 0) return List.of();
        return ctx.state().player(p).graveyard().stream().filter(c -> c != ctx.source() && c.data.isMonster()
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
    }

    private static void cretinRevival(EffectContext ctx) {
        List<CardInstance> targets = ctx.targets().stream().filter(c -> c.zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(c)
                && ctx.state().player(c.owner).freeMonsterZone() >= 0).toList();
        BattlePosition[] pos = new BattlePosition[targets.size()];
        for (int i = 0; i < pos.length; i++) {
            CardInstance c = targets.get(i);
            // face recto interdit (Rivalry of Warlords) : face verso sans question
            pos[i] = ctx.canBeSpecialSummoned(c) && ctx.chooseOption(c.owner, "ygocraft.select.position", List.of("ygocraft.option.attack",
                    "ygocraft.option.defense_set")) == 0 ? BattlePosition.FACE_UP_ATTACK : BattlePosition.FACE_DOWN_DEFENSE;
        }
        for (int i = 0; i < pos.length; i++) ctx.specialSummon(targets.get(i), targets.get(i).owner, pos[i]);
    }

    /** Relinquished, Thousand-Eyes Restrict : « Once per turn: target 1 monster your opponent controls; equip it to this card (max. 1) ». */
    public static EffectDefinition absorb() {
        return EffectDefinition.builder("absorb", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> relinquishedEquip(ctx) == null)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    if (relinquishedEquip(ctx) != null || !ctx.isStillValidTarget(ctx.target(0))) return;
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        ctx.equipMonster(ctx.target(0), ctx.source());
                }).build();
    }

    /** … « This card's ATK/DEF become equal to that equipped monster's. If this card would be destroyed by battle, destroy that equipped monster instead. » */
    public static EffectDefinition copyEquipped() {
        return EffectDefinition.builder("copy", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(),
                        ctx -> relinquishedEquip(ctx) == null ? 0 : relinquishedEquip(ctx).data.monster().atk() - ctx.source().data.monster().atk(),
                        ctx -> relinquishedEquip(ctx) == null ? 0 : relinquishedEquip(ctx).data.monster().def() - ctx.source().data.monster().def())
                .battleSubstitute(MrlScripts::relinquishedEquip).build();
    }

    /** Monstre adverse équipé à ce Relinquished (Carte d'Équipement), ou null. */
    private static CardInstance relinquishedEquip(EffectContext ctx) {
        for (CardInstance c : ctx.state().player(ctx.controller()).spellTraps())
            if (c.data.isMonster() && c.equippedToUid() != null && c.equippedToUid() == ctx.source().uid) return c;
        return null;
    }

    private static boolean jarSummonable(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().hasLevel() && c.data.monster().levelAtMost(4)
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE);
    }

    /** Paires (Carte d'Équipement, nouveau monstre possible) pour Tailor of the Fickle. */
    private static List<CardInstance[]> tailorPairs(EffectContext ctx) {
        List<CardInstance[]> out = new ArrayList<>();
        for (CardInstance eq : allSpellTraps(ctx)) {
            if (!eq.isFaceUp() || ctx.equippedMonster(eq) == null) continue;
            for (CardInstance m : ctx.state().monstersOnField())
                if (m != ctx.equippedMonster(eq) && ctx.canEquipTo(eq, m)) out.add(new CardInstance[]{eq, m});
        }
        return out;
    }

    /** Magie adverse qui cible exactement 1 monstre sur le Terrain, et une autre cible possible existe. */
    private static boolean mirrorable(EffectContext ctx, com.ygocraft.engine.chain.ChainLink link) {
        if (link == null || link.controller() != ctx.opponent() || !link.source().data.isSpell()
                || link.effect().type() != CARD_ACTIVATION || link.targetUids().size() != 1) return false;
        CardInstance t = ctx.state().card(link.targetUids().getFirst());
        if (t == null || t.zone() != ZoneType.MONSTER_ZONE) return false;
        List<CardInstance> field = new ArrayList<>(ctx.state().monstersOnField());
        field.addAll(allSpellTraps(ctx));
        return field.stream().anyMatch(c -> ctx.isAppropriateTarget(link, c));
    }

    /**
     * Monstres à détruire par Kotodama d'après ces événements : pour chaque nom porté par plusieurs monstres face recto,
     * les nouveaux arrivés (Invoqués / retournés face recto) ; tous s'ils arrivent ensemble ou si Kotodama vient d'arriver.
     */
    private static List<CardInstance> kotodamaVictims(EffectContext ctx, List<DuelEvent> events) {
        java.util.Set<Integer> fresh = new java.util.HashSet<>();
        for (DuelEvent e : events) {
            if (e instanceof DuelEvent.Summoned s) fresh.add(s.uid());
            if (e instanceof DuelEvent.PositionChanged p && p.position().isFaceUp() && p.from() != null && !p.from().isFaceUp()) fresh.add(p.uid());
        }
        if (fresh.isEmpty()) return List.of();
        boolean kotodamaArrived = fresh.contains(ctx.source().uid);
        List<CardInstance> faceUp = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
        java.util.Map<String, List<CardInstance>> byName = new java.util.HashMap<>();
        for (CardInstance m : faceUp) byName.computeIfAbsent(m.data.name(), k -> new ArrayList<>()).add(m);
        List<CardInstance> out = new ArrayList<>();
        for (List<CardInstance> group : byName.values()) {
            if (group.size() < 2) continue;
            List<CardInstance> newcomers = group.stream().filter(m -> fresh.contains(m.uid)).toList();
            if (kotodamaArrived || newcomers.size() == group.size()) out.addAll(group);
            else out.addAll(newcomers);
        }
        return out;
    }

    /**
     * Lot F : Electric Snake, Minar, Penguin Knight, Ameba, Griggle, Snatch Steal, Spellbinding Circle, Curse of Fiend,
     * Dark Zebra, Banisher of the Light, Ceremonial Bell, Jigen Bakudan.
     */
    static void registerBatchF(CardScriptRegistry r) {
        // Electric Snake : discarded from your hand to the GY by an effect of a card controlled by your opponent: draw 2.
        add(r, SimpleScript.of(11324436L, EffectDefinition.builder("snake", EffectType.TRIGGER)
                .when((ctx, e) -> sentByOpponent(ctx, e, ZoneType.HAND)).drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));
        // Minar : … : inflict 1000 damage to your opponent.
        add(r, SimpleScript.of(32539892L, EffectDefinition.builder("minar", EffectType.TRIGGER)
                .when((ctx, e) -> sentByOpponent(ctx, e, ZoneType.HAND)).resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()).inflictsDamage("minar", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Penguin Knight : sent directly from your Deck to the GY by an effect of your opponent: shuffle your GY into your
        // Deck to form a new Deck.
        add(r, SimpleScript.of(36039163L, EffectDefinition.builder("penguin", EffectType.TRIGGER)
                .when((ctx, e) -> sentByOpponent(ctx, e, ZoneType.DECK)).resolve(ctx -> {
                    ctx.state().player(ctx.controller()).graveyard().forEach(ctx::sendToDeckTop);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Ameba : when control of this face-up card shifts to your opponent, inflict 2000 damage to them (once while face-up).
        add(r, controlShift(95174353L, "ameba", ctx -> ctx.inflictDamage(ctx.controller(), 2000)).inflictsDamage("ameba", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));
        // Griggle : … increase your Life Points by 3000 (once while face-up).
        add(r, controlShift(95744531L, "griggle", ctx -> ctx.gainLifePoints(ctx.source().owner, 3000)).recoversLp("griggle", (ctx, p) -> p == ctx.source().owner));
        // Snatch Steal : Equip only to a monster your opponent controls. Take control of the equipped monster. During each
        // of your opponent's Standby Phases: They gain 1000 Life Points.
        add(r, new SimpleScript(45986603L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(t, "snatched_by", ctx.source().uid);
                            ctx.giveControl(t, ctx.controller());
                        }).build(),
                EffectDefinition.builder("give_back", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField())
                        .resolve(ctx -> {
                            for (CardInstance m : ctx.state().monstersOnField())
                                if (ctx.cardCounter(m, "snatched_by") == ctx.source().uid) {
                                    ctx.setCardCounter(m, "snatched_by", 0);
                                    ctx.giveControl(m, m.owner);
                                }
                        }).build(),
                // Tailor of the Fickle déplace Snatch Steal : l'ancien monstre revient à son propriétaire, le nouveau est pris
                EffectDefinition.builder("follow", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.EquipMoved m && m.equipUid() == ctx.source().uid)
                        .resolve(ctx -> {
                            CardInstance now = ctx.equippedMonster(ctx.source());
                            for (CardInstance m : ctx.state().monstersOnField())
                                if (m != now && ctx.cardCounter(m, "snatched_by") == ctx.source().uid) {
                                    ctx.setCardCounter(m, "snatched_by", 0);
                                    ctx.giveControl(m, m.owner);
                                }
                            if (now != null && now.zone() == ZoneType.MONSTER_ZONE) {
                                ctx.setCardCounter(now, "snatched_by", ctx.source().uid);
                                ctx.giveControl(now, ctx.controller());
                            }
                        }).build(),
                EffectDefinition.builder("tribute_lp", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.opponent() && ctx.source().zone().isOnField() && ctx.source().isFaceUp())
                        .resolve(ctx -> ctx.gainLifePoints(ctx.opponent(), 1000)).build())));
        // Spellbinding Circle : Activate by targeting 1 monster your opponent controls; it cannot attack or change its
        // battle position. When that monster is destroyed, destroy this card.
        add(r, new SimpleScript(18807108L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            if (!ctx.isStillValidTarget(ctx.target(0))) return;
                            ctx.setCardCounter(ctx.source(), "bound", ctx.target(0).uid);
                            ctx.setCardCounter(ctx.source(), "bound_inc", ctx.target(0).incarnation() + 1);
                        }).build(),
                EffectDefinition.builder("no_attack", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK, MrlScripts::boundByCircle).build(),
                EffectDefinition.builder("no_position", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_CHANGE_POSITION, MrlScripts::boundByCircle).build(),
                EffectDefinition.builder("collapse", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && ctx.source().zone().isOnField()
                                && d.uid() == ctx.cardCounter(ctx.source(), "bound") && d.uid() != 0)
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }).build())));
        // Curse of Fiend : only during your Standby Phase: Attack Position monsters ↔ Defense Position ; their positions
        // cannot be changed this turn (except by card effects).
        add(r, SimpleScript.of(12470447L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .ignitionDuring(com.ygocraft.engine.phase.Phase.STANDBY)
                .condition(ctx -> !ctx.state().monstersOnField().isEmpty())
                .resolve(ctx -> {
                    for (CardInstance m : ctx.state().monstersOnField()) {
                        if (m.data.isMonster() && m.data.monster().isLink()) continue;
                        ctx.changePosition(m, m.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        ctx.lockPositionThisTurn(m);
                    }
                }).build()));
        // Dark Zebra : If this is the only monster you control during your Standby Phase, it is changed to Defense
        // Position. You cannot change the position of this card during the same turn.
        add(r, SimpleScript.of(59784896L, EffectDefinition.builder("zebra", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY
                        && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && ctx.source().isFaceUp() && ctx.state().player(ctx.controller()).monsters().size() == 1)
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.MONSTER_ZONE) return;
                    if (!ctx.source().position().isAttack()) return;                 // verrou seulement si elle change
                    ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                    ctx.lockPositionThisTurn(ctx.source());
                }).build()));
        // Banisher of the Light : Any card sent to the Graveyard is banished instead.
        add(r, SimpleScript.of(61528025L, EffectDefinition.builder("banish", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.BANISH_INSTEAD, Filters.notSelf()).build()));
        // Ceremonial Bell : Both players must keep their hands revealed.
        add(r, SimpleScript.of(20228463L, EffectDefinition.builder("bell", EffectType.CONTINUOUS)
                .restriction(EffectParts.RestrictionKind.HANDS_REVEALED, (ctx, c) -> true).build()));
        // Jigen Bakudan — FLIP: After this card is flipped, Tribute it during your Standby Phase to destroy all monsters
        // you control and inflict damage equal to half of the total ATK of the destroyed cards (excluding this monster).
        add(r, new SimpleScript(90020065L, List.of(
                EffectDefinition.builder("flip", EffectType.FLIP)
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.setCardCounter(ctx.source(), "armed", 1); }).build(),
                EffectDefinition.builder("blast", EffectType.TRIGGER)       // « Tribute it » : obligatoire
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                                && ctx.source().isFaceUp() && ctx.cardCounter(ctx.source(), "armed") == 1)
                        .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp(),
                                ctx -> ctx.tribute(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters();
                            int total = mine.stream().mapToInt(ctx::effectiveAtk).sum();
                            mine.forEach(ctx::destroy);
                            ctx.inflictDamage(ctx.opponent(), total / 2);
                        }).threatensMonsters(MonsterThreat.ANY_MONSTER).build())).inflictsDamage("blast", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
    }

    /** Carte envoyée de la main / du Deck au Cimetière par un effet de l'adversaire de son propriétaire. */
    private static boolean sentByOpponent(EffectContext ctx, DuelEvent e, ZoneType from) {
        return e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.from() == from
                && s.byPlayer() != ctx.source().owner && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** Effet quand le contrôle de cette carte face recto passe à l'adversaire (une fois tant qu'elle reste face recto). */
    private static SimpleScript controlShift(long id, String key, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder(key, EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.ControlChanged c && c.uid() == ctx.source().uid && c.from() == ctx.source().owner
                        && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && !ctx.usedWhileFaceUp(key))
                .cost(EffectParts.Cost.of(Condition.ALWAYS, ctx -> ctx.markUsedWhileFaceUp(key)))
                .resolve(res).build());
    }

    /** Monstre ciblé par ce Spellbinding Circle (même exemplaire). */
    private static boolean boundByCircle(EffectContext ctx, CardInstance c) {
        int uid = ctx.cardCounter(ctx.source(), "bound");
        return uid != 0 && c.uid == uid && c.incarnation() + 1 == ctx.cardCounter(ctx.source(), "bound_inc");
    }

    static final long LABYRINTH_WALL = 67284908L, WALL_SHADOW = 63162310L, GIANT_GERM = 95178994L, NIMBLE_MOMONGA = 22567609L;

    /**
     * Lot E : Eatgaboon, House of Adhesive Tape, Giant Germ, Nimble Momonga, Karate Man, Megamorph, Hiro's Shadow Scout,
     * Invader of the Throne, Wall Shadow, Magical Labyrinth, Painful Choice, Toll, Gravekeeper's Servant.
     */
    static void registerBatchE(CardScriptRegistry r) {
        // Eatgaboon / House of Adhesive Tape : monstre Invoqué Normalement / par Flip par l'adversaire avec 500 ATK / DEF ou
        // moins : détruit.
        add(r, summonTrap(42578427L, true).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));
        add(r, summonTrap(15083728L, false).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));
        // Giant Germ : détruit au combat et envoyé au Cimetière : 500 de dommages, puis vous pouvez Invoquer Spécialement
        // autant de « Giant Germ » de votre Deck que voulu, en Attaque face recto.
        add(r, swarm(GIANT_GERM, ctx -> ctx.inflictDamage(ctx.opponent(), 500), BattlePosition.FACE_UP_ATTACK).inflictsDamage("swarm", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Nimble Momonga : … gagnez 1000 LP, puis autant de « Nimble Momonga » que voulu, en Défense face verso.
        add(r, swarm(NIMBLE_MOMONGA, ctx -> ctx.gainLifePoints(ctx.controller(), 1000), BattlePosition.FACE_DOWN_DEFENSE).recoversLp("swarm", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));
        // Karate Man : You can double the original ATK of this card once per turn. If you used this effect, destroy this
        // card during the End Phase.
        add(r, SimpleScript.of(23289281L, EffectDefinition.builder("double", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.MONSTER_ZONE || !ctx.source().isFaceUp()) return;
                    ctx.setOriginalAtk(ctx.source(), 2 * ctx.originalAtk(ctx.source()), null);
                    ctx.destroyAtEndPhaseOfTurn(ctx.source(), ctx.state().turnNumber());
                }).build()));
        // Megamorph : LP inférieurs à l'adversaire : ATK du monstre équipé = 2× son ATK d'origine ; supérieurs : la moitié.
        add(r, new SimpleScript(22046459L, List.of(equipActivation(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("morph", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), MrlScripts::megamorphDelta, ctx -> 0).build())));
        // Hiro's Shadow Scout — FLIP: Your opponent draws 3 cards. Both players look at the cards. If there are any Spell
        // Cards among them, discard all those Spell Card(s) to the Graveyard.
        add(r, SimpleScript.of(81863068L, EffectDefinition.builder("flip", EffectType.FLIP).makesDiscard().drawsCards().resolve(ctx -> {
            java.util.Set<CardInstance> before = new java.util.HashSet<>(opponentHand(ctx));
            ctx.draw(ctx.opponent(), 3);
            for (CardInstance c : opponentHand(ctx)) {
                if (before.contains(c)) continue;
                ctx.reveal(c);
                if (c.data.isSpell()) ctx.discard(c);
            }
        }).build()));
        // Invader of the Throne — FLIP: Select 1 monster on your opponent's side of the field and switch control of it
        // with this card. This effect cannot be activated during the Battle Phase.
        add(r, SimpleScript.of(3056267L, EffectDefinition.builder("flip", EffectType.FLIP)
                .condition(ctx -> ctx.state().phase() != com.ygocraft.engine.phase.Phase.BATTLE)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || ctx.source().zone() != ZoneType.MONSTER_ZONE) return;
                    int me = ctx.controller();
                    ctx.giveControl(t, me);
                    ctx.giveControl(ctx.source(), 1 - me);
                }).build()));
        // Wall Shadow : Cannot be Normal Summoned/Set. Must first be Special Summoned with "Magical Labyrinth".
        add(r, SimpleScript.of(WALL_SHADOW, EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build()));
        // Magical Labyrinth : Equip only to "Labyrinth Wall". You can Tribute the equipped monster; Special Summon
        // "Wall Shadow" from your Deck.
        add(r, new SimpleScript(64389297L, List.of(
                equipActivation(Filters.faceUpMonster().and((ctx, c) -> c.data.id() == LABYRINTH_WALL), 0, 0),
                EffectDefinition.builder("shadow", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> ctx.equippedMonster(ctx.source()) != null && !wallShadows(ctx).isEmpty())
                        .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.equippedMonster(ctx.source()) != null
                                && ctx.equippedMonster(ctx.source()).controller() == ctx.controller()
                                && ctx.canBeTributed(ctx.equippedMonster(ctx.source())),
                                ctx -> ctx.tribute(ctx.equippedMonster(ctx.source())))))
                        .resolve(ctx -> {
                            List<CardInstance> shadows = wallShadows(ctx);
                            if (shadows.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance s = ctx.select("ygocraft.select.special_summon", shadows, 1, 1).getFirst();
                            BattlePosition pos = ctx.choosePosition(s);
                            ctx.specialSummonProperly(s, ctx.controller(), pos);
                            ctx.shuffleDeck(ctx.controller());
                        }).build())));
        // Painful Choice : Select 5 cards from your Deck and show them to your opponent. Your opponent selects 1 card among
        // them. Add that card to your hand and discard the remaining cards to the Graveyard.
        add(r, spell(74191942L, ctx -> ctx.state().player(ctx.controller()).deck().size() >= 5, Targeting.NONE, ctx -> {
            List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
            if (deck.size() < 5) return;
            List<CardInstance> five = ctx.select("ygocraft.select.painful_choice", deck, 5, 5);
            CardInstance kept = ctx.selectRevealed(ctx.opponent(), "ygocraft.select.painful_choice_opponent", five, 1, 1).getFirst();
            five.stream().filter(c -> c != kept).forEach(c -> { ctx.reveal(c); ctx.sendToGraveyard(c); });
            ctx.returnToHand(kept);                                  // montrée à l'adversaire (recherche dans le Deck)
            ctx.shuffleDeck(ctx.controller());
        }));
        // Toll : Each player must pay 500 Life Points to declare an attack.
        add(r, new SimpleScript(82003859L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("toll", EffectType.CONTINUOUS)
                        .attackTax((ctx, c) -> true, ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 500,
                                ctx -> ctx.payLifePoints(500)).build())));
        // Gravekeeper's Servant : Your opponent must send 1 card from the top of their Deck to the Graveyard to declare an attack.
        add(r, new SimpleScript(16762927L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("servant", EffectType.CONTINUOUS)
                        .attackTax(Filters.controlledByOpponent(), ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty()
                                        && !ctx.isRuleActive(com.ygocraft.engine.effect.EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD),
                                ctx -> {          // 2 exemplaires et 1 seule carte : le 2e n'a plus rien à envoyer
                            var deck = ctx.state().player(ctx.controller()).deck();
                            if (!deck.isEmpty()) ctx.sendToGraveyard(deck.getFirst());
                        }).build())));
    }

    private static int megamorphDelta(EffectContext ctx) {
        CardInstance m = ctx.equippedMonster(ctx.source());
        if (m == null) return 0;
        int orig = ctx.originalAtk(m), mine = ctx.state().player(ctx.controller()).lifePoints(),
                theirs = ctx.state().player(ctx.opponent()).lifePoints();
        if (mine < theirs) return orig;                 // ×2
        if (mine > theirs) return orig / 2 - orig;       // moitié
        return 0;
    }

    private static List<CardInstance> wallShadows(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.id() == WALL_SHADOW).toList();
    }

    /** Piège « monstre Invoqué Normalement ou par Flip par l'adversaire avec 500 ATK (ou DEF) ou moins : détruit ». */
    private static SimpleScript summonTrap(long id, boolean byAtk) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> lowSummon(ctx, byAtk) != null)
                .target(Targeting.exactly(1, (ctx, c) -> c == lowSummon(ctx, byAtk)))
                .resolve(ctx -> {       // revérifié à la résolution : face recto, ATK / DEF toujours ≤ 500
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && (byAtk ? ctx.effectiveAtk(t) : ctx.effectiveDef(t)) <= 500) ctx.destroy(t);
                }).build());
    }

    private static CardInstance lowSummon(EffectContext ctx, boolean byAtk) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                    && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE
                    || s.type() == com.ygocraft.engine.summon.SummonType.FLIP)) {
                CardInstance c = ctx.state().card(s.uid());
                if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && (byAtk ? ctx.effectiveAtk(c) : ctx.effectiveDef(c)) <= 500) return c;
            }
        }
        return null;
    }

    /**
     * Giant Germ / Nimble Momonga : détruit au combat et envoyé au Cimetière : effet {@code first}, puis Invocation
     * Spéciale facultative d'autant d'exemplaires du Deck que voulu (choisis avant toute modification).
     */
    private static SimpleScript swarm(long id, EffectParts.Resolution first, BattlePosition position) {
        return SimpleScript.of(id, EffectDefinition.builder("swarm", EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    List<CardInstance> copies = ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.id() == id).toList();
                    int room = 5 - (int) ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m.sequence() < 5).count();
                    List<CardInstance> chosen = copies.isEmpty() || room <= 0 ? List.of()
                            : ctx.select("ygocraft.select.special_summon_any", copies, 0, Math.min(room, copies.size()));
                    first.resolve(ctx);
                    for (CardInstance c : chosen) ctx.specialSummon(c, ctx.controller(), position);
                    if (!chosen.isEmpty()) ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    public static final long TOON_WORLD = 15259703L;

    /** Lot D : Toon World et les monstres Toon (Toon Mermaid, Toon Summoned Skull, Manga Ryu-Ran, Blue-Eyes Toon Dragon). */
    static void registerBatchD(CardScriptRegistry r) {
        // Toon World : Activate this card by paying 1000 LP.
        add(r, SimpleScript.of(TOON_WORLD, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(payLp(1000)).build()));
        add(r, toon(65458948L, 0));   // Toon Mermaid
        add(r, toon(91842653L, 1));   // Toon Summoned Skull
        add(r, toon(38369349L, 2));   // Manga Ryu-Ran
        add(r, toon(53183600L, 2));   // Blue-Eyes Toon Dragon
    }

    /**
     * Monstre Toon : Invocation Spéciale depuis la main en Sacrifiant {@code tributes} monstres tant que vous contrôlez
     * « Toon World » ; ne peut pas attaquer le tour de son Invocation ; 500 LP pour déclarer une attaque ; détruit si
     * « Toon World » est détruit ; attaque directe sauf si l'adversaire contrôle un Toon (il doit alors l'attaquer).
     */
    private static SimpleScript toon(long id, int tributes) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                        .summonProcedure((ctx, mats) -> mats.size() == tributes && controlsToonWorld(ctx)).build(),
                EffectDefinition.builder("toon", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.TOON, Filters.self()).build(),
                EffectDefinition.builder("summoning_sickness", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK,
                                (ctx, c) -> c == ctx.source() && c.turnPlaced() == ctx.state().turnNumber()).build(),
                EffectDefinition.builder("attack_cost", EffectType.CONTINUOUS)
                        .attackCost(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 500, ctx -> ctx.payLifePoints(500)).build(),
                EffectDefinition.builder("world_gone", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && ctx.source().zone() == ZoneType.MONSTER_ZONE
                                && ctx.state().card(d.uid()) != null && ctx.state().card(d.uid()).data.id() == TOON_WORLD)
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.destroy(ctx.source()); }).build()));
    }

    private static boolean controlsToonWorld(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream().anyMatch(c -> c.isFaceUp() && c.data.id() == TOON_WORLD);
    }

    /**
     * Lot C : Magies Rituelles (Black Illusion Ritual, Commencement Dance, Hamburger Recipe, Turtle Oath) et Monstres
     * Rituels sans autre effet que leur procédure (Performance of Sword, Hungry Burger, Crab Turtle).
     */
    static void registerBatchC(CardScriptRegistry r) {
        add(r, ritualSpell(41426869L, 64631466L));   // Black Illusion Ritual → Relinquished (Niveau 1 : 1 monstre de Niveau 1+)
        add(r, ritualSpell(43417563L, 4849037L));    // Commencement Dance → Performance of Sword (Niveaux ≥ 6)
        add(r, ritualSpell(80811661L, 30243636L));   // Hamburger Recipe → Hungry Burger (Niveaux ≥ 6)
        add(r, ritualSpell(76806714L, 91782219L));   // Turtle Oath → Crab Turtle (Niveaux ≥ 8)
        // « This monster can only be Ritual Summoned with … » : règle du moteur (Monstre Rituel = procédure obligatoire)
        for (long id : new long[]{4849037L, 30243636L, 91782219L}) add(r, new SimpleScript(id, List.of()));
    }

    /**
     * Magie Rituelle : Invoque par Rituel {@code ritualId} depuis la main en Sacrifiant, depuis la main ou le Terrain,
     * des monstres dont le total des Niveaux est au moins égal au sien (sans Sacrifice superflu).
     * Le choix est redemandé tant qu'il n'est pas valide (aucune modification du duel avant).
     */
    public static SimpleScript ritualSpell(long spellId, long ritualId) {
        return ritualSpell(spellId, m -> m.id() == ritualId, false);
    }

    /**
     * Magie Rituelle pour tout Monstre Rituel accepté par {@code which} ; {@code exact} : total des Niveaux exactement
     * égal à celui du Monstre Rituel (Contract with the Abyss), sinon au moins égal.
     */
    public static SimpleScript ritualSpell(long spellId, java.util.function.Predicate<com.ygocraft.engine.card.CardData> which, boolean exact) {
        return ritualSpell(spellId, which, exact, 0);
    }

    /** {@code total} &gt; 0 : total de Niveaux fixé par le texte (« equal 12 or more »), quel que soit le Niveau actuel du Rituel. */
    public static SimpleScript ritualSpell(long spellId, java.util.function.Predicate<com.ygocraft.engine.card.CardData> which, boolean exact, int total) {
        return ritualSpell(spellId, which, exact, total, ctx -> List.of());
    }

    /** {@code banishable} : monstres du Cimetière qu'on peut bannir comme Sacrifices (Red-Eyes Transmigration). */
    public static SimpleScript ritualSpell(long spellId, java.util.function.Predicate<com.ygocraft.engine.card.CardData> which, boolean exact, int total,
                                           java.util.function.Function<EffectContext, List<CardInstance>> banishable) {
        return SimpleScript.of(spellId, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.tributesAllowed() && ritualMonsters(ctx, which).stream().anyMatch(m -> canRitual(ctx, m, exact, total, banishable)))
                .resolve(ctx -> {
                    List<CardInstance> rituals = ritualMonsters(ctx, which).stream().filter(m -> canRitual(ctx, m, exact, total, banishable)).toList();
                    if (rituals.isEmpty() || !ctx.tributesAllowed()) return;
                    CardInstance ritual = ctx.select("ygocraft.select.ritual_monster", rituals, 1, 1).getFirst();
                    List<CardInstance> pool = tributePool(ctx, ritual, banishable);
                    List<CardInstance> tributes = List.of();
                    for (int attempt = 0; attempt < 8; attempt++) {
                        tributes = ctx.select("ygocraft.select.ritual_tributes", pool, 1, pool.size());
                        if (validRitual(ctx, ritual, tributes, exact, total, banishable)) break;
                    }
                    BattlePosition pos = ctx.choosePosition(ritual);
                    boolean banishes = tributes.stream().anyMatch(t -> banishable.apply(ctx).contains(t));
                    if ((!banishes && total <= 0 || validRitual(ctx, ritual, tributes, exact, total, banishable))
                            && (banishes ? ctx.ritualSummonAll(List.of(ritual), tributes) : ctx.ritualSummon(ritual, tributes, exact)))
                        ctx.summonedInPosition(ritual, pos);
                }).build());
    }

    private static List<CardInstance> ritualMonsters(EffectContext ctx, java.util.function.Predicate<com.ygocraft.engine.card.CardData> which) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster()
                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL && which.test(c.data) && ctx.ritualAllowed(c)).toList();
    }

    /** Sacrifices possibles : monstres de la main (sauf le Rituel) et du Terrain du joueur, avec un Niveau. */
    private static List<CardInstance> tributePool(EffectContext ctx, CardInstance ritual,
            java.util.function.Function<EffectContext, List<CardInstance>> banishable) {
        List<CardInstance> pool = new ArrayList<>();
        for (CardInstance c : ctx.state().player(ctx.controller()).hand())
            if (c != ritual && c.data.isMonster() && c.data.monster().hasLevel()) pool.add(c);
        for (CardInstance c : ctx.state().player(ctx.controller()).monsters())
            if (c.data.monster().hasLevel()) pool.add(c);
        pool.addAll(ctx.graveRitualTributes());                                       // Djinn Releaser of Rituals
        pool.addAll(ctx.ritualGraveyardMaterials());                                  // Djinn
        if (ctx.canBanishFromGraveyard()) for (CardInstance c : banishable.apply(ctx)) if (!pool.contains(c)) pool.add(c);
        CardInstance lent = ctx.borrowedTribute();                                    // Soul Exchange
        if (lent != null && ctx.canBeTributed(lent) && lent.data.monster().hasLevel()) pool.addFirst(lent);
        return pool;
    }

    private static boolean validRitual(EffectContext ctx, CardInstance ritual, List<CardInstance> tributes, boolean exact, int total,
            java.util.function.Function<EffectContext, List<CardInstance>> banishable) {
        CardInstance lent = ctx.borrowedTribute();
        return (lent == null || tributes.contains(lent) || !tributePool(ctx, ritual, banishable).contains(lent))
                && (tributes.size() == 1 && ctx.ritualAlone(tributes.getFirst(), ritual) || com.ygocraft.engine.summon.MaterialRules.ritual(ritual.data, tributes.stream().map(t -> t.data).toList(), exact,
                        total > 0 ? total : ctx.level(ritual), tributes.stream().map(ctx::level).toList()));
    }

    /**
     * Le total des Niveaux disponibles suffit (ou, {@code exact}, une partie des Sacrifices possibles fait exactement le
     * Niveau), et une zone Monstre sera libre (ou libérée par un Sacrifice du Terrain).
     */
    private static boolean canRitual(EffectContext ctx, CardInstance ritual, boolean exact, int total,
            java.util.function.Function<EffectContext, List<CardInstance>> banishable) {
        List<CardInstance> pool = tributePool(ctx, ritual, banishable);
        pool.removeIf(t -> com.ygocraft.engine.summon.MaterialRules.ritualForbids(ritual.data, t.data, ctx.level(t)));   // « without using … »
        if (pool.stream().anyMatch(t -> ctx.ritualAlone(t, ritual))) return true;
        int need = total > 0 ? total : ctx.level(ritual);   // Niveaux actuels (A Legendary Ocean, Cost Down)
        boolean free = ctx.state().player(ctx.controller()).freeMonsterZone() >= 0;
        if (ctx.borrowedTribute() != null && pool.contains(ctx.borrowedTribute())) {       // ce monstre adverse est imposé : tous les ensembles
            for (int mask = 1; mask < 1 << Math.min(pool.size(), 16); mask++) {
                List<CardInstance> set = new ArrayList<>();
                for (int i = 0; i < Math.min(pool.size(), 16); i++) if ((mask >> i & 1) == 1) set.add(pool.get(i));
                if ((free || set.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()))
                        && validRitual(ctx, ritual, set, exact, total, banishable)) return true;
            }
            return false;
        }
        if (!exact) {
            int sum = pool.stream().mapToInt(ctx::level).sum();
            return sum >= need && (free || pool.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE));
        }
        boolean[][] reach = new boolean[need + 1][2];      // [total][un Sacrifice du Terrain inclus ?]
        reach[0][0] = true;
        for (CardInstance c : pool) {
            int l = ctx.level(c), f = c.zone() == ZoneType.MONSTER_ZONE ? 1 : 0;
            for (int s = need; s >= l; s--) for (int k = 0; k < 2; k++) if (reach[s - l][k]) reach[s][k | f] = true;
        }
        return reach[need][1] || (free && reach[need][0]);
    }

    /**
     * Lot B : Magies d'Équipement (Black Pendant, Horn of the Unicorn, Malevolent Nuzzler, Horn of Light, Axe of
     * Despair), UFO Turtle, Rush Recklessly, The Reliable Guardian, Snake Fang, Confiscation, Delinquent Duo,
     * The Forceful Sentry, Darkness Approaches, Eternal Rest, Chorus of Sanctuary, Messenger of Peace, Senju of the
     * Thousand Hands, Sonic Bird, Flash Assailant, Maha Vailo, Boar Soldier.
     */
    static void registerBatchB(CardScriptRegistry r) {
        // Black Pendant : +500 ATK. When this card is sent from the field to the GY: Inflict 500 damage to your opponent.
        add(r, new SimpleScript(65169794L, List.of(equipActivation(Filters.faceUpMonster(), 500, 0),
                EffectDefinition.builder("burn", EffectType.TRIGGER).when(MrlScripts::sentFromFieldToGraveyard)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build())));
        // Horn of the Unicorn : +700 ATK/DEF. When this card is sent from the field to the GY: Return it to the top of the Deck.
        add(r, new SimpleScript(64047146L, List.of(equipActivation(Filters.faceUpMonster(), 700, 700),
                EffectDefinition.builder("return", EffectType.TRIGGER).when(MrlScripts::sentFromFieldToGraveyard)
                        .resolve(MrlScripts::backOnTop).build())));
        // Malevolent Nuzzler : +700 ATK. When sent from the field to the GY: You can pay 500 LP; place this card on top of your Deck.
        add(r, new SimpleScript(99597615L, List.of(equipActivation(Filters.faceUpMonster(), 700, 0),
                EffectDefinition.builder("return", EffectType.TRIGGER).optional().canMissTiming().when(MrlScripts::sentFromFieldToGraveyard)
                        .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 500, ctx -> ctx.payLifePoints(500)))
                        .resolve(MrlScripts::backOnTop).build())));
        // Horn of Light : +800 DEF. When sent from the field to the GY, if you pay 500 LP, this card returns to the top of your Deck.
        add(r, new SimpleScript(38552107L, List.of(equipActivation(Filters.faceUpMonster(), 0, 800),
                EffectDefinition.builder("return", EffectType.TRIGGER).optional().canMissTiming().when(MrlScripts::sentFromFieldToGraveyard)
                        .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 500, ctx -> ctx.payLifePoints(500)))
                        .resolve(MrlScripts::backOnTop).build())));
        // Axe of Despair : +1000 ATK. When sent from the field to the GY: You can Tribute 1 monster; place this card on top of your Deck.
        add(r, new SimpleScript(40619825L, List.of(equipActivation(Filters.faceUpMonster(), 1000, 0),
                EffectDefinition.builder("return", EffectType.TRIGGER).optional().canMissTiming().when(MrlScripts::sentFromFieldToGraveyard)
                        .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(MrlScripts::backOnTop).build())));
        // UFO Turtle : recruteur FIRE.
        add(r, recruiter(60806437L, Attribute.FIRE));
        // Rush Recklessly : Target 1 face-up monster on the field; it gains 700 ATK until the end of this turn.
        add(r, SimpleScript.of(70046172L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, Filters.faceUpMonster())).resolve(ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                ctx.modifyStatsUntil(ctx.target(0), 700, 0, EffectContext.Until.END_OF_TURN);
        }).build()));
        // The Reliable Guardian : Increase 1 face-up monster's DEF by 700 points until the end of this turn.
        add(r, SimpleScript.of(16430187L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, Filters.faceUpMonster())).resolve(ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                ctx.modifyStatsUntil(ctx.target(0), 0, 700, EffectContext.Until.END_OF_TURN);
        }).build()));
        // Snake Fang (Piège) : Decrease 1 selected monster's DEF by 500 points during the turn this card is activated.
        add(r, SimpleScript.of(596051L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, Filters.faceUpMonster())).resolve(ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                ctx.modifyStatsUntil(ctx.target(0), 0, -500, EffectContext.Until.END_OF_TURN);
        }).build()));
        // Confiscation : Pay 1000 LP. Look at your opponent's hand, select 1 card in it and discard that card.
        add(r, SimpleScript.of(17375316L, EffectDefinition.builder("activate", CARD_ACTIVATION).makesDiscard()
                .condition(ctx -> !opponentHand(ctx).isEmpty())
                .cost(payLp(1000))
                .resolve(ctx -> {
                    List<CardInstance> hand = opponentHand(ctx);
                    if (hand.isEmpty()) return;
                    ctx.selectRevealed("ygocraft.select.discard_opponent", hand, 1, 1).forEach(ctx::discard);
                }).build()));
        // Delinquent Duo : Pay 1000 LP; your opponent discards 1 random card, and if they have any other cards, discard 1 more of their choice.
        add(r, SimpleScript.of(44763025L, EffectDefinition.builder("activate", CARD_ACTIVATION).makesDiscard()
                .condition(ctx -> !opponentHand(ctx).isEmpty())
                .cost(payLp(1000))
                .resolve(ctx -> {
                    // tirage au hasard d'abord (sans modifier le duel), puis le choix de l'adversaire parmi les autres cartes
                    List<CardInstance> hand = opponentHand(ctx);
                    if (hand.isEmpty()) return;
                    CardInstance random = hand.get(ctx.randomIndex(hand.size()));
                    List<CardInstance> rest = hand.stream().filter(c -> c != random).toList();
                    List<CardInstance> chosen = rest.isEmpty() ? List.of()
                            : ctx.select(ctx.opponent(), "ygocraft.select.discard", rest, 1, 1);
                    ctx.discard(random);
                    chosen.forEach(ctx::discard);
                }).build()));
        // The Forceful Sentry : Look at your opponent's hand. Select 1 card among them and return it to the Deck. Shuffle.
        add(r, spell(42829885L, ctx -> !opponentHand(ctx).isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> hand = opponentHand(ctx);
            if (hand.isEmpty()) return;
            ctx.selectRevealed("ygocraft.select.deck_return", hand, 1, 1).forEach(ctx::sendToDeckTop);
            ctx.shuffleDeck(ctx.opponent());
        }));
        // Darkness Approaches : Discard 2 cards. Select 1 face-up monster and change it to face-down Defense Position.
        add(r, SimpleScript.of(80168720L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", MrlScripts::otherCardsInHand, 2,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                        ctx.changePosition(ctx.target(0), BattlePosition.FACE_DOWN_DEFENSE);
                }).build()));
        // Eternal Rest : Destroy all monsters equipped with Equip Cards.
        add(r, spell(95051344L, ctx -> !equippedMonsters(ctx).isEmpty(), Targeting.NONE,
                ctx -> equippedMonsters(ctx).forEach(ctx::destroy)).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));
        // Chorus of Sanctuary : Increase the DEF of all Defense Position monsters by 500 points.
        add(r, new SimpleScript(81380218L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("aura", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.monsterOnField().and(Filters.defensePosition()), 0, 500)).build())));
        // Messenger of Peace : Monsters with 1500 or more ATK cannot declare an attack. Once per turn, during your Standby
        // Phase, pay 100 LP or destroy this card.
        add(r, new SimpleScript(44656491L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("peace", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK,
                                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && ctx.effectiveAtk(c) >= 1500).build(),
                EffectDefinition.builder("upkeep", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone().isOnField() && ctx.source().isFaceUp())
                        .resolve(ctx -> {
                            boolean canPay = ctx.state().player(ctx.controller()).lifePoints() >= 100;
                            int choice = canPay ? ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                                    List.of("ygocraft.option.pay_100", "ygocraft.option.destroy_card")) : 1;
                            if (choice == 0) ctx.payLifePoints(100);
                            else ctx.destroy(ctx.source());
                        }).build())));
        // Senju of the Thousand Hands / Sonic Bird : When this card is Normal or Flip Summoned: You can add 1 Ritual
        // Monster / Ritual Spell from your Deck to your hand.
        add(r, searcherOnSummon(23401839L, c -> c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL));
        add(r, searcherOnSummon(57617178L, c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.RITUAL));
        // Flash Assailant : Decrease the ATK and DEF of this card by 400 points for each card in your hand.
        add(r, SimpleScript.of(96890582L, EffectDefinition.builder("hand", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> -400 * ctx.state().player(ctx.controller()).hand().size(),
                        ctx -> -400 * ctx.state().player(ctx.controller()).hand().size()).build()));
        // Maha Vailo : This card gains 500 ATK for each Equip Card equipped to this card.
        add(r, SimpleScript.of(93013676L, EffectDefinition.builder("equips", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> 500 * equipCount(ctx, ctx.source()), ctx -> 0).build()));
        // Boar Soldier : If this card is Normal Summoned, destroy this card. If your opponent controls 1 or more monsters,
        // decrease the ATK of this card by 1000 points.
        add(r, new SimpleScript(21340051L, List.of(
                EffectDefinition.builder("self_destruct", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.destroy(ctx.source()); }).threatensMonsters(MonsterThreat.ANY_MONSTER).build(),
                EffectDefinition.builder("weak", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> ctx.state().player(ctx.opponent()).monsters().isEmpty() ? 0 : -1000, ctx -> 0).build())));
    }

    static void registerBatchA(CardScriptRegistry r) {
        // --- Terrains : « All <Attribut> monsters gain 500 ATK and lose 400 DEF. » --------------------------------
        add(r, attributeField(56594520L, Attribute.EARTH));   // Gaia Power
        add(r, attributeField(82999629L, Attribute.WATER));   // Umiiruka
        add(r, attributeField(19384334L, Attribute.FIRE));    // Molten Destruction
        add(r, attributeField(45778932L, Attribute.WIND));    // Rising Air Current
        add(r, attributeField(81777047L, Attribute.LIGHT));   // Luminous Spark
        add(r, attributeField(18161786L, Attribute.DARK));    // Mystic Plasma Zone

        // Ookazi : Inflict 800 damage to your opponent.
        add(r, spell(19523799L, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.inflictDamage(ctx.opponent(), 800)).inflictsDamage("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Upstart Goblin : Draw 1 card, then your opponent gains 1000 LP.
        add(r, spell(70368879L, ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty(), Targeting.NONE, ctx -> {
            ctx.draw(ctx.controller(), 1);
            ctx.then();
            ctx.gainLifePoints(ctx.opponent(), 1000);
        }).drawsCards("activate").recoversLp("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Mystical Space Typhoon : Target 1 Spell/Trap on the field; destroy that target. (Magie Jeu-Rapide)
        add(r, SimpleScript.of(5318639L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.notSelf())))
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .destroysSpellTraps(ctx -> !ctx.targets().isEmpty())
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()).destroysTargets("activate"));
        // Giant Trunade : Return all Spell and Trap Cards on the field to the hand. (pas elle-même : elle se résout)
        add(r, spell(42703248L, ctx -> allSpellTraps(ctx).stream().anyMatch(c -> c != ctx.source()), Targeting.NONE,
                ctx -> allSpellTraps(ctx).stream().filter(c -> c != ctx.source()).forEach(ctx::returnToHand)));
        // Final Destiny : Discard 5 cards from your hand. Destroy all cards on the field.
        add(r, SimpleScript.of(18591904L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().monstersOnField().isEmpty() || allSpellTraps(ctx).stream().anyMatch(c -> c != ctx.source()))
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", MrlScripts::otherCardsInHand, 5,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .threatensTraps((ctx, p) -> allSpellTraps(ctx).stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .destroysSpellTraps(ctx -> allSpellTraps(ctx).stream().anyMatch(c -> c != ctx.source()))
                .resolve(ctx -> {
                    List<CardInstance> all = new ArrayList<>(ctx.state().monstersOnField());
                    all.addAll(allSpellTraps(ctx));
                    ctx.destroyAll(all.stream().filter(c -> c != ctx.source()).toList());
                }).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));

        // --- « When this card is destroyed by battle and sent to the GY: You can Special Summon 1 <Attribut> monster
        //       with 1500 or less ATK from your Deck, in face-up Attack Position. » ----------------------------------
        add(r, recruiter(83011277L, Attribute.DARK));    // Mystic Tomato
        add(r, recruiter(95956346L, Attribute.LIGHT));   // Shining Angel
        add(r, recruiter(97017120L, Attribute.EARTH));   // Giant Rat
        add(r, recruiter(57839750L, Attribute.WATER));   // Mother Grizzly
        add(r, recruiter(84834865L, Attribute.WIND));    // Flying Kamakiri #1
    }

    // =============================================================================================== aides

    private static SimpleScript attributeField(long id, Attribute attribute) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("aura", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.faceUpMonster().and(Filters.attribute(attribute)), 500, -400)).build()));
    }

    /** Recruteur : déclencheur optionnel quand il est détruit au combat et envoyé au Cimetière. */
    /** « When destroyed by battle and sent to the GY: Special Summon 1 <kind> monster with 1500 or less ATK from your Deck in Attack Position » (UFOroid : Machine). */
    public static SimpleScript recruiter(long id, EffectParts.CardFilter kind) {
        return SimpleScript.of(id, EffectDefinition.builder("recruit", EffectType.TRIGGER).specialSummons().optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !recruits(ctx, kind).isEmpty()   // « and sent to the GY »
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> options = recruits(ctx, kind);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    static SimpleScript recruiter(long id, Attribute attribute) {
        return recruiter(id, (ctx, c) -> c.data.monster().attribute() == attribute);
    }

    private static List<CardInstance> recruits(EffectContext ctx, EffectParts.CardFilter kind) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && kind.test(ctx, c))
                .filter(c -> c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500)
                .filter(ctx::canBeSpecialSummoned).toList();
    }

    /** Activation d'une Magie d'Équipement : cible 1 monstre, s'équipe et donne le bonus. */
    private static EffectDefinition equipActivation(EffectParts.CardFilter target, int atk, int def) {
        return EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
                }).build();
    }

    /** « When this card is sent from the field to the GY » */
    private static boolean sentFromFieldToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    /** Remet cette carte (encore au Cimetière) sur le dessus du Deck. */
    private static void backOnTop(EffectContext ctx) {
        if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.sendToDeckTop(ctx.source());
    }

    private static EffectParts.Cost payLp(int amount) {
        return EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= amount, ctx -> ctx.payLifePoints(amount));
    }

    private static List<CardInstance> opponentHand(EffectContext ctx) { return ctx.state().player(ctx.opponent()).hand(); }

    /** Magies d'Équipement face recto sur le Terrain équipées à {@code monster}. */
    private static int equipCount(EffectContext ctx, CardInstance monster) {
        int n = 0;
        for (CardInstance c : allSpellTraps(ctx))
            if (c.isFaceUp() && ctx.equippedMonster(c) == monster) n++;
        return n;
    }

    private static List<CardInstance> equippedMonsters(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(m -> equipCount(ctx, m) > 0).toList();
    }

    /** « When this card is Normal or Flip Summoned: You can add 1 <carte> from your Deck to your hand. » */
    private static SimpleScript searcherOnSummon(long id, java.util.function.Predicate<CardInstance> wanted) {
        return SimpleScript.of(id, EffectDefinition.builder("search", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE
                        || s.type() == com.ygocraft.engine.summon.SummonType.FLIP))
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(wanted))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(wanted).toList();
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static List<CardInstance> otherCardsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList();
    }

    private static List<CardInstance> allSpellTraps(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(0).spellTraps());
        out.addAll(ctx.state().player(1).spellTraps());
        return out;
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
