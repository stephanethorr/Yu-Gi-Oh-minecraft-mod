package com.ygocraft.cards.mfc;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts;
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
 * Scripts de Magician's Force (MFC). Mêmes règles que les autres extensions : une carte n'est scriptée que si TOUT son
 * texte est géré, avec le vocabulaire de {@code docs/CARD_FIDELITY.md}. Liste de travail : {@code docs/worklists/mfc.md}
 * (avec, pour chaque carte, le lien du script de référence EDOPro, lu pour les cas limites, jamais copié).
 *
 * <p>Lot A (24f-2) — 19 Magies : Kishido Spirit, Wave-Motion Cannon, Continuous Destruction Punch, Mass Driver, Senri Eye
 * (Continues) ; Demotion, Autonomous Action Unit, Raregold Armor, Metalsilver Armor, Big Bang Shot (Équipement) ; Ante,
 * Dark Core, Tribute Doll, Amazoness Spellcaster, Gather Your Mind, Emblem of Dragon Destroyer (Normales) ; Poison of the
 * Old Man, Jar Robber, Spellbook Organization (Jeu-Rapide) ; et la Magie Rituelle White Dragon Ritual avec Paladin of
 * White Dragon. Frontline Base et Combination Attack vont avec les Unions (24f-4), Mega Ton Magical Cannon avec les
 * compteurs de Magie (24f-5).</p>
 *
 * <p>Lot A' (24f-2-bis) — Kaiser Colosseum, Double Spell, Diffusion Wave-Motion (mécaniques nouvelles du moteur).
 * 24f-2-ter — My Body as a Shield, avec la catégorie « effet qui détruirait un monstre du Terrain »
 * ({@code threatensMonsters}), déclarée par toutes les cartes qui détruisent un monstre.</p>
 *
 * <p>Lot B (24f-3) — 13 Pièges : Spell Shield Type-8 (Contre-Piège) ; Huge Revolution, Thunder of Ruler, Meteorain,
 * Pineapple Blast, Secret Barrel, Physical Double, Adhesion Trap Hole, Amazoness Archers, Dramatic Rescue, Hidden
 * Spellbook, Disarmament, The Spell Absorbing Life (Normaux). Rivalry of Warlords et Remove Brainwashing (mécaniques
 * nouvelles) passent en 24f-3-bis ; Formation Union va avec les Unions (24f-4) ; Pitch-Black Power Stone, Anti-Spell,
 * Exhausting Spell, Miracle Restoring avec les compteurs de Magie (24f-5).</p>
 *
 * <p>Lot B' (24f-3-bis) — Rivalry of Warlords (1 seul Type de monstre par joueur) et Remove Brainwashing (contrôle rendu
 * aux propriétaires) : deux règles du moteur, appliquées sans chaîne.</p>
 *
 * <p>Unions (24f-4) — règle des monstres Union ({@link #union}) et Y-Dragon Head, Z-Metal Tank, Kiryu, Burning Beast,
 * Freezing Beast, Pitch-Dark Dragon, Zombie Tiger, Second Goblin, Des Dendle, Koitsu, avec Vampiric Orchis. Union Rider,
 * Frontline Base, Formation Union et Combination Attack passent en 24f-4-bis.</p>
 *
 * <p>Unions (24f-4-bis) — Union Rider, Frontline Base, Formation Union, Combination Attack ({@link #registerUnionsBis}).</p>
 *
 * <p>Compteurs de Magie (24f-5) — {@link #registerSpellCounters} : Skilled White / Dark Magician, Apprentice Magician,
 * Breaker the Magical Warrior, Royal Magical Library, Magical Marionette, Magical Plant Mandragola, Armor Exe, Mega Ton
 * Magical Cannon, Pitch-Black Power Stone, Anti-Spell, Exhausting Spell, Miracle Restoring.</p>
 *
 * <p>Lot E (24f-6) — {@link #registerBatchE} : 19 monstres à effet et FLIP (Dark Magician Girl, les Amazoness, Spell
 * Canceller…). Les 8 qui demandent une mécanique nouvelle passent en 24f-6-bis ({@link #registerBatchEBis}).</p>
 */
public final class MfcScripts {
    private MfcScripts() {}

    /** IDs des cartes à effet de MFC déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static final long POT_OF_GREED = 55144522L, BUSTER_BLADER = 78193831L, BLUE_EYES = 89631139L;
    public static final long PALADIN_OF_WHITE_DRAGON = 73398797L, GATHER_YOUR_MIND = 7512044L;

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchABis(r);
        registerBatchATer(r);
        registerBatchB(r);
        registerBatchBBis(r);
        registerUnions(r);
        registerUnionsBis(r);
        registerSpellCounters(r);
        registerBatchE(r);
        registerBatchEBis(r);
    }

    static final long WICKED_PLANT_TOKEN_ID = 12965762L, DES_DENDLE = 12965761L;
    /** Jeton de Des Dendle (Plante / TERRE / Niveau 1 / 800 / 800). */
    public static final com.ygocraft.engine.card.CardData WICKED_PLANT_TOKEN = com.ygocraft.engine.card.CardData.monster(
            WICKED_PLANT_TOKEN_ID, "Wicked Plant Token", new com.ygocraft.engine.card.MonsterData(com.ygocraft.engine.card.MonsterFrame.NORMAL,
                    java.util.Set.of(), com.ygocraft.engine.card.Attribute.EARTH, MonsterRace.PLANT, 1, 800, 800), "");

    static void registerUnions(CardScriptRegistry r) {
        // Y-Dragon Head — Once per turn, you can either: Target 1 "X-Head Cannon" you control; equip this card to that
        // target, OR: Unequip this card and Special Summon it. A monster equipped with this card gains 400 ATK/DEF, also if
        // the equipped monster would be destroyed by battle or card effect, destroy this card instead.
        add(r, new SimpleScript(65622692L, union(java.util.Set.of("X-Head Cannon"), 400, 400, false, false)));

        // Z-Metal Tank — Once per turn, you can either: Target 1 "X-Head Cannon" or "Y-Dragon Head" you control; equip this
        // card to that target, OR: Unequip this card and Special Summon it. A monster equipped with this card gains 600
        // ATK/DEF, also if the equipped monster would be destroyed by battle or card effect, destroy this card instead.
        add(r, new SimpleScript(64500000L, union(java.util.Set.of("X-Head Cannon", "Y-Dragon Head"), 600, 600, false, false)));

        // Kiryu — Once per turn, during your Main Phase, if you control this card on the field, you can equip it to your
        // "Dark Blade" as an Equip Spell Card, OR unequip the Union equipment and Special Summon this card in face-up Attack
        // Position. While equipped to a monster by this card's effect, increase the ATK/DEF of the equipped monster by 900
        // points, and you can Tribute this card to allow the equipped monster to attack your opponent's Life Points
        // directly this turn. (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster is
        // destroyed as a result of battle, destroy this card instead.)
        add(r, new SimpleScript(84814897L, union(java.util.Set.of("Dark Blade"), 900, 900, true, true,
                EffectDefinition.builder("kiryu_direct", EffectType.IGNITION)
                        .condition(ctx -> ctx.unionHolder(ctx.source()) != null)
                        .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.unionHolder(ctx.source()) != null, ctx -> {
                            ctx.setCostValue(ctx.unionHolder(ctx.source()).uid);
                            ctx.tribute(ctx.source());
                        })))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (m == null || m.zone() != ZoneType.MONSTER_ZONE || !m.isFaceUp()) return;
                            int inc = m.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c == m && c.incarnation() == inc);
                        }).build())));

        // Burning Beast — … you can equip it to your "Freezing Beast" as an Equip Spell Card, OR unequip the Union equipment
        // and Special Summon this card in face-up Attack Position. While equipped to a monster by this card's effect, each
        // time the equipped monster inflicts Battle Damage to your opponent, destroy 1 face-up Spell or Trap Card on the
        // field. (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster is destroyed as a
        // result of battle, destroy this card instead.) (La carte est choisie à la résolution : le texte ne cible pas.)
        add(r, new SimpleScript(59364406L, union(java.util.Set.of("Freezing Beast"), 0, 0, true, true, beastDestroys(true))));

        // Freezing Beast — même texte, équipée à « Burning Beast » : destroy 1 face-down Spell or Trap Card on the field.
        add(r, new SimpleScript(85359414L, union(java.util.Set.of("Burning Beast"), 0, 0, true, true, beastDestroys(false))));

        // Pitch-Dark Dragon — … equip it to your "Dark Blade" … While equipped to a monster by this card's effect, increase
        // the ATK/DEF of the equipped monster by 400 points. When it attacks with an ATK that is higher than the DEF of a
        // Defense Position monster, inflict the difference as Battle Damage to your opponent's Life Points. (1 monster can
        // only be equipped with 1 Union Monster at a time. If the equipped monster is destroyed as a result of battle,
        // destroy this card instead.)
        add(r, new SimpleScript(47415292L, union(java.util.Set.of("Dark Blade"), 400, 400, true, true, unionPiercing())));

        // Koitsu — … equip it to your "Aitsu" … increase the ATK of the equipped monster by 3000 points. When it attacks with
        // an ATK that is higher than the DEF of a Defense Position monster, inflict the difference as Battle Damage to your
        // opponent's Life Points. (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster is
        // destroyed as a result of battle, destroy this card instead.)
        add(r, new SimpleScript(69456283L, union(java.util.Set.of("Aitsu"), 3000, 0, true, true, unionPiercing())));

        // Zombie Tiger — Once per turn, you can either: Target 1 "Decayed Commander" you control; equip this card to that
        // target, OR: Unequip this card and Special Summon it in Attack Position. While equipped by this effect, the equipped
        // monster gains 500 ATK/DEF. If the equipped monster destroys an opponent's monster by battle: Discard 1 random card
        // from their hand. (A monster can only be equipped with 1 Union monster at a time. If the equipped monster would be
        // destroyed by battle, destroy this card instead.)
        add(r, new SimpleScript(47693640L, union(java.util.Set.of("Decayed Commander"), 500, 500, true, true,
                EffectDefinition.builder("tiger_discard", EffectType.TRIGGER).makesDiscard()
                        .when(MfcScripts::holderDestroyedByBattle)
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));

        // Second Goblin — … equip it to your "Giant Orc" … While equipped to a monster by this card's effect, you can change
        // the equipped monster's battle position once per turn. (1 monster can only be equipped with 1 Union Monster at a
        // time. If the equipped monster is destroyed as a result of battle, destroy this card instead.)
        add(r, new SimpleScript(19086954L, union(java.util.Set.of("Giant Orc"), 0, 0, true, true, unionPositionChange())));

        // Des Dendle — … equip it to your "Vampiric Orchis" … While equipped to a monster by this card's effect, each time the
        // equipped monster destroys 1 of your opponent's monsters, Special Summon 1 "Wicked Plant Token" (Plant-Type/EARTH/
        // Level 1/ATK 800/DEF 800). (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster
        // is destroyed as a result of battle, destroy this card instead.) (Monstre détruit au combat ; position au choix.)
        add(r, new SimpleScript(DES_DENDLE, union(java.util.Set.of("Vampiric Orchis"), 0, 0, true, true,
                EffectDefinition.builder("dendle_token", EffectType.TRIGGER).specialSummons()
                        .when(MfcScripts::holderDestroyedByBattle)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                                    List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                            ctx.specialSummonToken(WICKED_PLANT_TOKEN, ctx.controller(), pos);
                        }).build())));

        // Vampiric Orchis — When this card is Normal Summoned: You can Special Summon 1 "Des Dendle" from your hand.
        add(r, SimpleScript.of(46571052L, EffectDefinition.builder("orchis", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                .condition(ctx -> !dendlesInHand(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> dendles = dendlesInHand(ctx);
                    if (dendles.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", dendles, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));
    }

    static void registerUnionsBis(CardScriptRegistry r) {
        // Union Rider — You can take control of up to 1 Union Monster that is currently a monster on your opponent's side of
        // the field, and equip it to this card. The Union Monster that is equipped to this card cannot be changed back to a
        // monster using its own effect. (Référence EDOPro : effet d'Ignition 1 fois par tour, qui cible, seulement si aucune
        // Union n'est déjà équipée par cet effet ; l'Union n'est pas équipée « par son effet » : ni ses bonus ni « se
        // libérer ».)
        add(r, SimpleScript.of(11743119L, EffectDefinition.builder("rider", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> ridden(ctx) == null && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())
                        .and((ctx, c) -> isUnion(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ridden(ctx) != null || !ctx.isStillValidTarget(t) || !t.isFaceUp() || !ctx.controlCanChange()
                            || !faceUpOnField(ctx.source())) return;
                    ctx.equipMonster(t, ctx.source());
                }).build()));

        // Frontline Base — Once per turn: You can Special Summon 1 Level 4 or lower Union monster from your hand.
        // (Position face recto au choix, comme EDOPro.)
        add(r, new SimpleScript(46181000L, List.of(activate(),
                EffectDefinition.builder("frontline", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !frontlineUnions(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> unions = frontlineUnions(ctx);
                            if (unions.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0 || !faceUpOnField(ctx.source())) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", unions, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }).build())));

        // Formation Union — Select and activate 1 of the following effects: ● Equip 1 Union Monster on your side of the field
        // to an appropriate monster on your side of the field as an Equip Spell Card. ● Unequip 1 of your equipped Union
        // Monsters and Special Summon it to your side of the field in face-up Attack Position. (Un bouton par effet ; comme
        // EDOPro, les deux cartes sont ciblées et l'Union est équipée « par son effet » ; si le monstre est parti, face
        // verso ou sans zone libre à la résolution, l'Union est envoyée au Cimetière.)
        add(r, new SimpleScript(26931058L, List.of(
                EffectDefinition.builder("formation_equip", CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0
                                && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> formationPair(ctx, c)))
                        .target(Targeting.exactly(2, Filters.faceUpMonster().and(Filters.controlledByYou()).and(MfcScripts::formationPair))
                                .withSetRule((ctx, two) -> two.size() < 2 || (isUnion(two.get(0)) && ctx.canEquipTo(two.get(0), two.get(1)))
                                        || (isUnion(two.get(1)) && ctx.canEquipTo(two.get(1), two.get(0)))))
                        .resolve(ctx -> {
                            CardInstance a = ctx.target(0), b = ctx.target(1);
                            boolean va = ctx.isStillValidTarget(a) && a.controller() == ctx.controller();
                            boolean vb = ctx.isStillValidTarget(b) && b.controller() == ctx.controller();
                            CardInstance u = isUnion(a) == isUnion(b) ? null : isUnion(a) ? a : b;   // l'Union, si une seule l'est
                            // EDOPro : l'Union encore là, mais monstre parti, face verso ou plus de zone → au Cimetière
                            if (u != null && (u == a ? va : vb) && (!(u == a ? vb : va) || !(u == a ? b : a).isFaceUp()
                                    || ctx.state().player(ctx.controller()).freeSpellTrapZone() < 0)) {
                                ctx.sendToGraveyard(u);
                                return;
                            }
                            if (!va || !vb) return;
                            boolean ab = isUnion(a) && ctx.canEquipTo(a, b), ba = isUnion(b) && ctx.canEquipTo(b, a);
                            if (ab && ba) {                                         // Burning Beast et Freezing Beast : au choix
                                CardInstance pick = ctx.select("ygocraft.select.union_to_equip", List.of(a, b), 1, 1).getFirst();
                                ctx.unionEquip(pick, pick == a ? b : a);
                            } else if (ab) ctx.unionEquip(a, b);
                            else if (ba) ctx.unionEquip(b, a);
                        }).build(),
                EffectDefinition.builder("formation_unequip", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, Filters.controlledByYou().and((ctx, c) -> ctx.isUnionEquipped(c) && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance u = ctx.target(0);
                            if (ctx.isStillValidTarget(u)) ctx.unionUnequip(u, BattlePosition.FACE_UP_ATTACK);
                        }).build())));

        // Combination Attack — During a Battle Phase, you can use this effect on 1 monster that has attacked this turn and is
        // equipped with a Union Monster. Change the Union Monster back to a monster in face-up Attack or Defense Position.
        // Also, the monster that was equipped with the Union Monster may attack again this turn. (Référence EDOPro : la
        // cible est sur l'un ou l'autre Terrain ; toutes ses Unions équipées « par leur effet » sont Invoquées
        // Spécialement par leur contrôleur, position au choix ; il attaque encore autant de fois qu'il a déjà attaqué.)
        add(r, SimpleScript.of(8964854L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> c.attacksThisTurn() > 0 && !combinedUnions(ctx, c).isEmpty())))
                .resolve(ctx -> {
                    CardInstance m = ctx.target(0);
                    if (!ctx.isStillValidTarget(m) || !m.isFaceUp()) return;
                    List<CardInstance> unions = combinedUnions(ctx, m).stream()
                            .filter(u -> ctx.state().player(u.controller()).freeMonsterZone() >= 0).toList();
                    List<BattlePosition> positions = new ArrayList<>();      // tous les choix avant la 1re Invocation
                    for (CardInstance u : unions)
                        positions.add(ctx.chooseOption(u.controller(), "ygocraft.select.position", List.of("ygocraft.option.attack",
                                "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                    for (int i = 0; i < unions.size(); i++)
                        if (ctx.state().player(unions.get(i).controller()).freeMonsterZone() >= 0) ctx.unionUnequip(unions.get(i), positions.get(i));
                    ctx.allowAttackAgain(m);
                }).build()));
    }

    // =========================================================================== compteurs de Magie (24f-5)

    /** Compteurs de Magie : compteur montré aux deux joueurs, remis à 0 quand la carte change de zone ou passe face verso. */
    public static final String SPELL_COUNTER = "shown_spell";
    static final long PITCH_BLACK_POWER_STONE = 34029630L;
    /** Cartes qui peuvent recevoir des compteurs de Magie → nombre maximum. */
    static final java.util.Map<Long, Integer> SPELL_COUNTER_CAP = java.util.Map.ofEntries(
            java.util.Map.entry(46363422L, 3), java.util.Map.entry(73752131L, 3), java.util.Map.entry(70791313L, 3),   // Skilled White / Dark Magician, Royal Magical Library
            java.util.Map.entry(88901771L, 3),   // Skilled Blue Magician (SECE)
            java.util.Map.entry(65338781L, 3),   // Skilled Red Magician (DOCS)
            java.util.Map.entry(40089744L, 6),   // Gateway to Chaos (DOCS)
            java.util.Map.entry(8034697L, Integer.MAX_VALUE),   // Magical Marionette (sans maximum)
            java.util.Map.entry(10239627L, Integer.MAX_VALUE),  // Magical Abductor
            java.util.Map.entry(62154416L, 1),   // Frequency Magician (5DS1)
            java.util.Map.entry(71413901L, 1),   // Breaker the Magical Warrior
            java.util.Map.entry(22923081L, Integer.MAX_VALUE),   // Breaker the Dark Magical Warrior (DUEA, sans maximum)
            java.util.Map.entry(73665146L, 5),   // Silent Magician LV4
            java.util.Map.entry(56321639L, Integer.MAX_VALUE),   // Spellbook Star Hall
            java.util.Map.entry(PITCH_BLACK_POWER_STONE, 3),
            java.util.Map.entry(60258960L, Integer.MAX_VALUE),   // Legendary Flame Lord (DCR, sans maximum)
            java.util.Map.entry(31924889L, Integer.MAX_VALUE),   // Arcanite Magician (CRMS)
            java.util.Map.entry(14553285L, Integer.MAX_VALUE),   // Arcanite Magician/Assault Mode
            java.util.Map.entry(21051146L, Integer.MAX_VALUE),   // Blast Magician (FET, sans maximum)
            java.util.Map.entry(55424270L, Integer.MAX_VALUE),   // Mythical Beast Cerberus (SD6, sans maximum)
            java.util.Map.entry(45462639L, Integer.MAX_VALUE),   // Dark Red Enchanter (PTDN, sans maximum)
            java.util.Map.entry(63101919L, Integer.MAX_VALUE),   // Tempest Magician (CSOC)
            java.util.Map.entry(21113684L, Integer.MAX_VALUE),   // Supreme Arcanite Magician (STBL)
            java.util.Map.entry(5640330L, 1),
            java.util.Map.entry(MfcScripts.CITADEL, Integer.MAX_VALUE),
            java.util.Map.entry(17896384L, 4),   // Arcane Barrier
            java.util.Map.entry(2525268L, 1),    // Defender, the Magical Knight
            java.util.Map.entry(94937430L, 3)    // Extra Buck (CORE)
            );                                      // Hannibal Necromancer (PTDN SE)

    public static int spellCounters(EffectContext ctx, CardInstance c) { return ctx.cardCounter(c, SPELL_COUNTER); }

    /** « face-up card … that you can place a Spell Counter on ». */
    public static boolean canTakeSpellCounter(EffectContext ctx, CardInstance c) {
        Integer cap = SPELL_COUNTER_CAP.get(c.data.id());
        return cap != null && c.zone().isOnField() && c.isFaceUp() && spellCounters(ctx, c) < cap;
    }

    public static void placeSpellCounter(EffectContext ctx, CardInstance c) {
        if (canTakeSpellCounter(ctx, c)) ctx.setCardCounter(c, SPELL_COUNTER, spellCounters(ctx, c) + 1);
    }

    /** Retire {@code n} compteurs de {@code c} ; Pitch-Black Power Stone est détruite quand son dernier compteur part. */
    public static void removeSpellCounters(EffectContext ctx, CardInstance c, int n) {
        int left = Math.max(0, spellCounters(ctx, c) - n);
        ctx.setCardCounter(c, SPELL_COUNTER, left);
        if (left == 0 && c.data.id() == PITCH_BLACK_POWER_STONE && c.zone().isOnField()) ctx.destroy(c);
    }

    /** Cartes face recto de {@code player} qui portent des compteurs de Magie. */
    private static List<CardInstance> spellCounterHolders(EffectContext ctx, int player) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp() && c.controller() == player
                && spellCounters(ctx, c) > 0).toList();
    }

    /**
     * Coût « Remove N Spell Counters on your side of the field » : s'il y a plusieurs cartes, le joueur choisit celles à
     * vider d'abord (dans l'ordre), le reste est pris sur les autres.
     */
    public static EffectParts.Cost removeOwnSpellCounters(int n) {
        return new EffectParts.Cost() {
            public boolean canPay(EffectContext ctx) {
                return spellCounterHolders(ctx, ctx.controller()).stream().mapToInt(c -> spellCounters(ctx, c)).sum() >= n;
            }
            public EffectParts.CostChoice choice(EffectContext ctx) {
                List<CardInstance> h = spellCounterHolders(ctx, ctx.controller());
                return h.size() <= 1 ? null : new EffectParts.CostChoice("ygocraft.select.spell_counter_from", h, 1, h.size());
            }
            public void pay(EffectContext ctx) { pay(ctx, List.of()); }
            public void pay(EffectContext ctx, List<CardInstance> chosen) {
                List<CardInstance> order = new ArrayList<>(chosen);
                for (CardInstance c : spellCounterHolders(ctx, ctx.controller())) if (!order.contains(c)) order.add(c);
                int left = n;
                for (CardInstance c : order) {
                    int take = Math.min(left, spellCounters(ctx, c));
                    if (take > 0) removeSpellCounters(ctx, c, take);
                    left -= take;
                }
            }
        };
    }

    static final long CITADEL = 39910367L;
    private static final String CITADEL_USED = "citadel_turn";

    /** La Citadelle qui peut payer à la place de la source (1 fois par tour), sinon null. */
    private static CardInstance citadelFor(EffectContext ctx, int n) {
        return ctx.state().allCards().stream().filter(c -> c.data.id() == CITADEL && c != ctx.source() && c.zone().isOnField()
                && c.isFaceUp() && c.controller() == ctx.controller() && !ctx.effectsNegated(c) && spellCounters(ctx, c) >= n
                && ctx.cardCounter(c, CITADEL_USED) != ctx.state().turnNumber()).findFirst().orElse(null);
    }

    /** Coût « remove N Spell Counters from this card » (ou, au choix, de Magical Citadel of Endymion). */
    public static EffectParts.Cost removeOwnCounters(int n) {
        return new EffectParts.Cost() {
            public boolean canPay(EffectContext ctx) { return spellCounters(ctx, ctx.source()) >= n || citadelFor(ctx, n) != null; }
            public EffectParts.CostChoice choice(EffectContext ctx) {
                CardInstance citadel = citadelFor(ctx, n);
                return citadel == null || spellCounters(ctx, ctx.source()) < n ? null
                        : new EffectParts.CostChoice("ygocraft.select.spell_counter_from", List.of(ctx.source(), citadel), 1, 1);
            }
            public void pay(EffectContext ctx) { pay(ctx, List.of()); }
            public void pay(EffectContext ctx, List<CardInstance> chosen) {
                CardInstance from = !chosen.isEmpty() ? chosen.getFirst()
                        : spellCounters(ctx, ctx.source()) >= n ? ctx.source() : citadelFor(ctx, n);
                if (from != ctx.source()) ctx.setCardCounter(from, CITADEL_USED, ctx.state().turnNumber());
                removeSpellCounters(ctx, from, n);
            }
        };
    }

    /**
     * « Each time a Spell Card is activated, place 1 Spell Counter on this card when that Spell Card resolves » : sans
     * chaîne ; la carte doit être face recto sur le Terrain quand la Magie est activée et quand elle se résout (pas si
     * l'activation est annulée). Le maximum vient de {@link #SPELL_COUNTER_CAP}.
     */
    public static EffectDefinition spellCounterCharger() { return spellCounterCharger("spell_charge"); }

    /** La même sous une autre clé (« pend_… » : l'Effet Pendule, dans la Zone Pendule). */
    public static EffectDefinition spellCounterCharger(String key) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.ChainLinkAdded a) {
                ctx.setCardCounter(ctx.source(), "spell_link_" + a.number(), ctx.isSpellCardActivation(a) && a.uid() != ctx.source().uid ? 1 : 0);   // pas sa propre activation
            } else if (e instanceof DuelEvent.ChainLinkResolved res) {
                boolean seen = ctx.cardCounter(ctx.source(), "spell_link_" + res.number()) == 1;
                if (seen) ctx.setCardCounter(ctx.source(), "spell_link_" + res.number(), 0);
                if (seen && !res.fizzled()) placeSpellCounter(ctx, ctx.source());
            }
        }).build();
    }

    /** Skilled White / Dark Magician : Sacrifiez cette carte avec 3 compteurs ; Invoque le monstre nommé (main, Deck, Cimetière). */
    private static EffectDefinition skilledSummon(String name) {
        return EffectDefinition.builder("skilled", EffectType.IGNITION).specialSummons()
                .condition(ctx -> !skilledTargets(ctx, name).isEmpty())
                .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && ctx.source().isFaceUp() && spellCounters(ctx, ctx.source()) >= 3, ctx -> ctx.tribute(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> found = skilledTargets(ctx, name);
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean fromDeck = m.zone() == ZoneType.DECK;
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build();
    }

    /** Monstres « name » de la main, du Deck ou du Cimetière (sous Necrovalley, pas du Cimetière) Invocables Spécialement. */
    private static List<CardInstance> skilledTargets(EffectContext ctx, String name) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : me.hand()) if (c.data.name().equals(name) && ctx.canBeSpecialSummoned(c)) out.add(c);
        for (CardInstance c : me.deck()) if (c.data.name().equals(name) && ctx.canBeSpecialSummoned(c)) out.add(c);
        for (CardInstance c : me.graveyard())
            if (c.data.name().equals(name) && ctx.canBeTargeted(c) && ctx.canBeSpecialSummoned(c)) out.add(c);
        return out;
    }

    static void registerSpellCounters(CardScriptRegistry r) {
        // Skilled White Magician — Each time a Spell Card is activated, place 1 Spell Counter on this card when that Spell
        // Card resolves (max. 3). You can Tribute this card with 3 Spell Counters on it; Special Summon 1 "Buster Blader"
        // from your hand, Deck, or Graveyard.
        add(r, new SimpleScript(46363422L, List.of(spellCounterCharger(), skilledSummon("Buster Blader"))));

        // Skilled Dark Magician — … (max. 3). You can Tribute this card with 3 Spell Counters on it; Special Summon 1 "Dark
        // Magician" from your hand, Deck, or GY.
        add(r, new SimpleScript(73752131L, List.of(spellCounterCharger(), skilledSummon("Dark Magician"))));

        // Royal Magical Library — … (max. 3). You can remove 3 Spell Counters from this card; draw 1 card.
        add(r, new SimpleScript(70791313L, List.of(spellCounterCharger(),
                EffectDefinition.builder("library", EffectType.IGNITION)
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .cost(removeOwnCounters(3))
                        .drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), 1)).build())));

        // Magical Marionette — Each time a Spell Card is activated, place 1 Spell Counter on this card when that Spell Card
        // resolves. This card gains 200 ATK for each Spell Counter on it. You can remove 2 Spell Counters from this card,
        // then target 1 monster on the field; destroy that target.
        add(r, new SimpleScript(8034697L, List.of(spellCounterCharger(),
                EffectDefinition.builder("marionette_atk", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 200 * spellCounters(ctx, ctx.source()), ctx -> 0).build(),
                EffectDefinition.builder("marionette", EffectType.IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .cost(removeOwnCounters(2))
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Breaker the Magical Warrior — If this card is Normal Summoned: Place 1 Spell Counter on it (max. 1). Gains 300 ATK
        // for each Spell Counter on it. You can remove 1 Spell Counter from this card, then target 1 Spell/Trap on the
        // field; destroy that target.
        add(r, new SimpleScript(71413901L, List.of(
                EffectDefinition.builder("breaker_charge", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                        .resolve(ctx -> placeSpellCounter(ctx, ctx.source())).build(),
                EffectDefinition.builder("breaker_atk", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 300 * spellCounters(ctx, ctx.source()), ctx -> 0).build(),
                EffectDefinition.builder("breaker", EffectType.IGNITION).destroysTargets()
                        .cost(removeOwnCounters(1))
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Apprentice Magician — If this card is Summoned: Target 1 face-up card on the field that you can place a Spell
        // Counter on; place 1 Spell Counter on that target. If this card is destroyed by battle: You can Special Summon 1
        // Level 2 or lower Spellcaster monster from your Deck in face-down Defense Position.
        add(r, new SimpleScript(9156135L, List.of(
                EffectDefinition.builder("apprentice", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != com.ygocraft.engine.summon.SummonType.SET)
                        .target(Targeting.exactly(1, (ctx, c) -> canTakeSpellCounter(ctx, c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) placeSpellCounter(ctx, ctx.target(0)); }).build(),
                EffectDefinition.builder("apprentice_call", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !apprentices(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = apprentices(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                            ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Magical Plant Mandragola — FLIP: Place 1 Spell Counter on each face-up card on the field that you can place a
        // Spell Counter on.
        add(r, SimpleScript.of(7802006L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> {
                    for (CardInstance c : List.copyOf(ctx.state().allCards())) placeSpellCounter(ctx, c);
                }).build()));

        // Armor Exe — This card cannot attack in the same turn it is Normal Summoned, Flip Summoned, or Special Summoned.
        // During each of your and your opponent's Standby Phases, remove 1 Spell Counter on your side of the field. If you
        // do not, destroy this card. (Retirer est au choix du joueur s'il en a un ; sinon la carte est détruite.)
        add(r, new SimpleScript(7180418L, List.of(
                EffectDefinition.builder("exe_no_attack", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source() && ctx.summonedThisTurn(c)).build(),
                EffectDefinition.builder("exe_upkeep", EffectType.TRIGGER)
                        .threatensMonsters((ctx, below) -> ctx.source().zone() == ZoneType.MONSTER_ZONE)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY)
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            List<CardInstance> holders = spellCounterHolders(ctx, ctx.controller());
                            boolean remove = !holders.isEmpty() && ctx.chooseOption(ctx.controller(), "ygocraft.select.armor_exe",
                                    List.of("ygocraft.option.remove_spell_counter", "ygocraft.option.destroy_card")) == 0;
                            if (!remove) { ctx.destroy(ctx.source()); return; }
                            CardInstance from = holders.size() == 1 ? holders.getFirst()
                                    : ctx.select("ygocraft.select.spell_counter_from", holders, 1, 1).getFirst();
                            removeSpellCounters(ctx, from, 1);
                        }).build())));

        // Mega Ton Magical Cannon — Remove 10 Spell Counters on your side of the field. Destroy all cards on your opponent's
        // side of the field.
        add(r, SimpleScript.of(32062913L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .cost(removeOwnSpellCounters(10))
                .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream()
                        .filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList())).build()));

        // Pitch-Black Power Stone — Activate this card by placing 3 Spell Counters on it. Once per turn, during your turn: You
        // can target 1 other face-up card on the field that you can place a Spell Counter on; remove 1 Spell Counter from
        // this card, and if you do, place 1 Spell Counter on that target. When the last Spell Counter(s) is removed from
        // this card, destroy it.
        add(r, new SimpleScript(PITCH_BLACK_POWER_STONE, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .resolve(ctx -> {
                            if (faceUpOnField(ctx.source())) ctx.setCardCounter(ctx.source(), SPELL_COUNTER, 3);
                        }).build(),
                // effet d'un Piège Continu = vitesse 2 (EDOPro : QUICK_O pendant votre tour)
                EffectDefinition.builder("power_stone", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> ctx.state().turnPlayer() == ctx.controller() && spellCounters(ctx, ctx.source()) > 0)
                        .target(Targeting.exactly(1, Filters.notSelf().and((ctx, c) -> canTakeSpellCounter(ctx, c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!faceUpOnField(ctx.source()) || spellCounters(ctx, ctx.source()) == 0
                                    || !ctx.isStillValidTarget(t) || !canTakeSpellCounter(ctx, t)) return;
                            removeSpellCounters(ctx, ctx.source(), 1);
                            placeSpellCounter(ctx, t);
                        }).build())));

        // Anti-Spell — Remove 2 Spell Counters on your side of the field to negate the activation of a Spell Card and
        // destroy it.
        add(r, SimpleScript.of(53112492L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(MfcScripts::spellActivation)
                .cost(removeOwnSpellCounters(2))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));

        // Exhausting Spell (Piège Normal) — Remove all Spell Counters on both sides of the field. (Seulement s'il y en a au
        // moins 1.)
        add(r, SimpleScript.of(95451366L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !spellCounterHolders(ctx, 0).isEmpty() || !spellCounterHolders(ctx, 1).isEmpty())
                .resolve(ctx -> {
                    for (int p = 0; p < 2; p++)
                        for (CardInstance c : spellCounterHolders(ctx, p)) removeSpellCounters(ctx, c, spellCounters(ctx, c));
                }).build()));

        // Miracle Restoring — Remove 2 Spell Counters from your side of the field, then target 1 "Dark Magician" or "Buster
        // Blader" in your Graveyard; Special Summon that target.
        add(r, SimpleScript.of(68334074L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .cost(removeOwnSpellCounters(2))
                .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> (c.data.name().equals("Dark Magician") || c.data.name().equals("Buster Blader"))
                                && ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));
    }


    private static int amazonessYouControl(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m.isFaceUp() && isAmazoness(m)).count();
    }

    static void registerBatchE(CardScriptRegistry r) {
        // Dark Magician Girl — Gains 300 ATK for every "Dark Magician" or "Magician of Black Chaos" in the GY. (Les deux
        // Cimetières.)
        add(r, SimpleScript.of(38033121L, EffectDefinition.builder("dmg_atk", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> 300 * (int) ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.GRAVEYARD
                        && (c.data.name().equals("Dark Magician") || c.data.name().equals("Magician of Black Chaos"))).count(), ctx -> 0).build()));

        // Decayed Commander — When this card is Normal Summoned: You can Special Summon 1 "Zombie Tiger" from your hand. If
        // this card inflicts battle damage to your opponent by a direct attack: Discard 1 random card from their hand.
        add(r, new SimpleScript(10209545L, List.of(
                EffectDefinition.builder("commander", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !tigersInHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> tigers = tigersInHand(ctx);
                            if (tigers.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", tigers, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }).build(),
                EffectDefinition.builder("commander_discard", EffectType.TRIGGER).makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                                && b.player() == ctx.opponent() && b.victimUid() < 0)
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));

        // Giant Orc — If this card attacks, it is changed to Defense Position at the end of the Battle Phase. You cannot
        // change this battle position until the end of your next turn. (Comme Goblin Attack Force.)
        add(r, SimpleScript.of(73698349L, EffectDefinition.builder("rest", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE
                        && p.step() == com.ygocraft.engine.phase.BattleStep.END
                        && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().attacksThisTurn() > 0)
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() != ZoneType.MONSTER_ZONE) return;
                    if (me.isFaceUp()) ctx.changePosition(me, BattlePosition.FACE_UP_DEFENSE);
                    ctx.lockPositionUntilTurn(me, ctx.state().turnNumber() + 2);
                }).build()));

        // D.D. Crazy Beast — A monster that this card destroys as a result of battle is removed from play.
        add(r, SimpleScript.of(48148828L, EffectDefinition.builder("crazy_beast", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.BANISH_BATTLE_VICTIMS, Filters.self()).build()));

        // Spell Canceller — Spell Cards, and their effects on the field, cannot be activated. Negate all Spell effects on the
        // field.
        add(r, SimpleScript.of(84636823L, EffectDefinition.builder("canceller", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NO_SPELLS, (ctx, c) -> false).build()));

        // Old Vindictive Magician — FLIP: Target 1 monster your opponent controls; destroy that target.
        add(r, SimpleScript.of(45141844L, EffectDefinition.builder("flip", EffectType.FLIP).destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Des Koala — FLIP: Inflict 400 damage to your opponent for each card in their hand.
        add(r, SimpleScript.of(69579761L, EffectDefinition.builder("flip", EffectType.FLIP).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 400 * ctx.state().player(ctx.opponent()).hand().size())).build()));

        // Dark Cat with White Tail — FLIP: Return 2 Monster Cards on your opponent's side of the field and 1 Monster Card on
        // your side of the field to their owners' hands. (Texte actuel / EDOPro : les 3 monstres sont ciblés ; celui de votre
        // côté peut être Dark Cat elle-même.)
        add(r, SimpleScript.of(8634636L, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(3, Filters.monsterOnField()).withSetRule((ctx, chosen) ->
                        chosen.stream().filter(c -> c.controller() == ctx.controller()).count() <= 1
                                && chosen.stream().filter(c -> c.controller() == ctx.opponent()).count() <= 2))
                .condition(ctx -> ctx.state().player(ctx.opponent()).monsters().size() >= 2)
                .resolve(ctx -> {
                    for (CardInstance t : new java.util.ArrayList<>(ctx.targets()))
                        if (t != null && ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                }).build()));

        // Amazoness Paladin — This card gains 100 ATK for each "Amazoness" monster you control. (Face recto, elle comprise.)
        add(r, SimpleScript.of(47480070L, EffectDefinition.builder("paladin_atk", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> 100 * amazonessYouControl(ctx), ctx -> 0).build()));

        // Amazoness Tiger — You can only control 1 "Amazoness Tiger". This card gains 400 ATK for each "Amazoness" monster you
        // control. Your opponent cannot attack any face-up "Amazoness" monsters, except this one.
        add(r, new SimpleScript(10979723L, List.of(
                EffectDefinition.builder("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false).build(),
                EffectDefinition.builder("tiger_atk", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 400 * amazonessYouControl(ctx), ctx -> 0).build(),
                EffectDefinition.builder("tiger_guard", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE
                                && c.controller() == ctx.controller() && c.isFaceUp() && isAmazoness(c)).build())));

        // Amazoness Blowpiper — Select 1 face-up monster your opponent controls during each of your Standby Phases. It loses
        // 500 ATK until the end of this turn. (« Select » d'un ancien texte : cible.)
        add(r, SimpleScript.of(73574678L, EffectDefinition.builder("blowpiper", EffectType.TRIGGER)
                .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.source().zone() == ZoneType.MONSTER_ZONE)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, -500, 0, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Ultimate Obedient Fiend — This card can only attack if this card is the only card on your side of the field and if
        // you also have no cards in your hand. The effects of Effect Monsters that this card destroys are negated.
        add(r, new SimpleScript(32240937L, List.of(
                EffectDefinition.builder("obedient", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source()
                                && (!ctx.state().player(ctx.controller()).hand().isEmpty() || ctx.state().allCards().stream()
                                .anyMatch(o -> o != c && o.zone().isOnField() && o.controller() == ctx.controller()))).build(),
                EffectDefinition.builder("obedient_negate", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.NEGATE_BATTLE_VICTIMS, Filters.self()).build())));

        // Tribe-Infecting Virus — Discard 1 card from your hand and declare 1 Type of monster. Destroy all face-up monsters
        // of the declared Type on the field. (Le Type est déclaré à l'activation, après la défausse, comme EDOPro.)
        add(r, SimpleScript.of(33184167L, EffectDefinition.builder("virus", EffectType.IGNITION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .cost(EffectParts.Cost.declaring(discardOne(), "ygocraft.select.declare_type", ctx -> raceKeys()))
                .resolve(ctx -> {
                    MonsterRace race = MonsterRace.values()[ctx.costValue()];
                    for (CardInstance m : List.copyOf(ctx.state().monstersOnField()))
                        if (m.isFaceUp() && ctx.race(m) == race) ctx.destroy(m);
                }).build()));

        // Magical Merchant — FLIP: Excavate cards from the top of your Deck until you excavate a Spell/Trap, then add that
        // card to your hand, also send the remaining cards to the GY. (Sans Magie/Piège : tout le Deck montré puis mélangé, EDOPro.)
        add(r, SimpleScript.of(32362575L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> {
                    List<CardInstance> deck = List.copyOf(ctx.state().player(ctx.controller()).deck());
                    int i = 0;
                    while (i < deck.size() && deck.get(i).data.isMonster()) i++;
                    if (i == deck.size()) {
                        deck.forEach(ctx::reveal);
                        if (!deck.isEmpty()) ctx.shuffleDeck(ctx.controller());
                        return;
                    }
                    for (int k = 0; k <= i; k++) ctx.reveal(deck.get(k));
                    ctx.returnToHand(deck.get(i));
                    for (int k = 0; k < i; k++) ctx.sendToGraveyard(deck.get(k));
                }).build()));

        // Dimension Jar — FLIP: Both players can remove from play up to 3 monsters from their opponent's Graveyard.
        // (Le contrôleur choisit d'abord ; Necrovalley et Kycoo respectés pour chaque joueur ; Spirit Elimination : Terrain.)
        add(r, SimpleScript.of(73414375L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> {
                    List<CardInstance> mine = ctx.select(ctx.controller(), "ygocraft.select.banish_opponent_graveyard", jarCandidates(ctx, ctx.controller()), 0, 3);
                    List<CardInstance> theirs = ctx.select(ctx.opponent(), "ygocraft.select.banish_opponent_graveyard", jarCandidates(ctx, ctx.opponent()), 0, 3);
                    for (CardInstance c : mine) ctx.banish(c);
                    for (CardInstance c : theirs) ctx.banish(c);
                }).build()));

        // Great Phantom Thief — If this card inflicts battle damage to your opponent: Declare 1 card name; look at your
        // opponent's hand, and if you do, discard all cards with that name in their hand. (Nom déclaré à l'activation,
        // comme EDOPro.)
        add(r, SimpleScript.of(10809984L, EffectDefinition.builder("thief", EffectType.TRIGGER).makesDiscard()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .condition(ctx -> !ctx.allCardNames().isEmpty())
                .cost(declareName(EffectParts.Cost.NONE))
                .resolve(ctx -> {
                    List<com.ygocraft.engine.card.CardData> all = ctx.allCardNames();
                    int i = ctx.costValue();
                    List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                    ctx.selectRevealed("ygocraft.select.look_hand", hand, 0, 1);       // la main est montrée au joueur
                    for (CardInstance c : hand) if (c.data.name().equals(all.get(i).name())) ctx.discard(c);
                }).build()));

        // Pixie Knight — When this card is sent to the Graveyard as a result of battle, your opponent selects 1 Spell Card
        // from your Graveyard, and places that card on the top of your Deck.
        add(r, SimpleScript.of(35429292L, EffectDefinition.builder("pixie", EffectType.TRIGGER)     // ciblée par l'adversaire
                .when(EffectParts.TriggerWhen.by((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD, (ctx, e) -> 1 - ctx.source().owner))
                .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByOpponent()).and((ctx, c) -> c.data.isSpell())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }).build()));

        // Dark Scorpion - Cliff the Trap Remover — When this card inflicts Battle Damage to your opponent, you can activate 1
        // of these effects: ● Target 1 Spell/Trap Card on the field; destroy that target. ● Send the top 2 cards of their
        // Deck to the Graveyard. (Deux déclencheurs ; le premier activé empêche l'autre.)
        EffectParts.Cost oneOfTwo = EffectParts.Cost.of(ctx -> !ctx.usedThisTurn("cliff"),
                ctx -> ctx.markUsedThisTurn("cliff"));
        add(r, new SimpleScript(6967870L, List.of(
                EffectDefinition.builder("cliff_destroy", EffectType.TRIGGER).optional().canMissTiming().destroysTargets().cost(oneOfTwo)
                        .when(MfcScripts::cliffDamage)
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                EffectDefinition.builder("cliff_mill", EffectType.TRIGGER).optional().canMissTiming().cost(oneOfTwo)
                        .when(MfcScripts::cliffDamage)
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 2)).build())));
    }

    private static List<String> raceKeys() {
        return java.util.Arrays.stream(MonsterRace.values()).map(x -> "ygocraft.race." + x.name().toLowerCase(java.util.Locale.ROOT)).toList();
    }

    static void registerBatchEBis(CardScriptRegistry r) {
        // Neko Mane King — During your opponent's turn, when this card in your possession is sent to your Graveyard by an
        // opponent's card effect: It becomes the End Phase of this turn. (Dès la fin de la chaîne.)
        add(r, SimpleScript.of(11021521L, EffectDefinition.builder("neko", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid
                        && s.byPlayer() != ctx.source().owner && ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.state().turnPlayer() != ctx.source().owner)
                .resolve(EffectContext::endPhaseNow).build()));

        // Chaos Command Magician — Negate the effect of a Monster Card that targets this 1 card.
        add(r, SimpleScript.of(72630549L, EffectDefinition.builder("chaos_command", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NEGATE_TARGETING_MONSTER_EFFECTS, Filters.self()).build()));

        // Cat's Ear Tribe — The original ATK of your opponent's monster(s) that battles with this card during his/her turn
        // becomes 200 points during the Damage Step.
        add(r, SimpleScript.of(95841282L, EffectDefinition.builder("cats_ear", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.BATTLER_ORIGINAL_ATK_200, Filters.self()).build()));

        // Amazoness Fighter — You take no battle damage from attacks involving this card.
        add(r, SimpleScript.of(55821894L, EffectDefinition.builder("fighter", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, Filters.self()).build()));

        // Amazoness Swords Woman — Your opponent takes any battle damage you would have taken from battles involving this
        // card instead.
        add(r, SimpleScript.of(94004268L, EffectDefinition.builder("swords_woman", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.REFLECT_BATTLE_DAMAGE, Filters.self()).build()));

        // Magical Scientist — Pay 1000 Life Points to Special Summon 1 level 6 or lower Fusion Monster from your Extra Deck
        // in face-up Attack or Defense Position. That Fusion Monster cannot attack your opponent's Life Points directly, and
        // is returned to your Extra Deck at the end of the turn.
        add(r, SimpleScript.of(34206604L, EffectDefinition.builder("scientist", EffectType.IGNITION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !scientistFusions(ctx).isEmpty())
                .cost(payLp(1000))
                .resolve(ctx -> {
                    List<CardInstance> fusions = scientistFusions(ctx);
                    if (fusions.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", fusions, 1, 1).getFirst();
                    if (!ctx.specialSummonFromExtra(m, ctx.choosePosition(m))) return;
                    int inc = m.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (c2, c) -> c == m && c.incarnation() == inc);
                    ctx.returnToHandAtEndOfTurn(m);                   // une Fusion « renvoyée en main » va dans l'Extra Deck
                }).build()));

        // Helping Robo for Combat — If this card destroys an opponent's monster by battle: Draw 1 card, then return 1 card
        // from your hand to the bottom of the Deck.
        add(r, SimpleScript.of(47025270L, EffectDefinition.builder("robo", EffectType.TRIGGER).drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent()))
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                .resolve(ctx -> {
                    ctx.draw(ctx.controller(), 1);
                    ctx.andThen(c2 -> {
                        List<CardInstance> hand = List.copyOf(c2.state().player(c2.controller()).hand());
                        if (hand.isEmpty()) return;
                        c2.sendToDeckBottom(c2.select("ygocraft.select.to_deck_bottom", hand, 1, 1).getFirst());
                    });
                }).build()));

        // Roulette Barrel — Once per turn: You can roll a six-sided die twice, choose 1 result, and destroy 1 monster on the
        // field whose Level is equal to that result. (Monstre face recto, choisi après les lancers.)
        add(r, SimpleScript.of(46303688L, EffectDefinition.builder("roulette", EffectType.IGNITION).oncePerTurn()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.state().monstersOnField().stream().anyMatch(m -> m.isFaceUp() && ctx.level(m) >= 1 && ctx.levelAtMost(m, 6)))
                .resolve(ctx -> {
                    int a = ctx.rollDie(), b = ctx.rollDie();
                    ctx.andThen(c2 -> {
                        int level = a == b ? a : c2.chooseOption(c2.controller(), "ygocraft.select.roulette",
                                List.of("ygocraft.option.die_" + a, "ygocraft.option.die_" + b)) == 0 ? a : b;
                        List<CardInstance> hits = c2.state().monstersOnField().stream()
                                .filter(m -> m.isFaceUp() && c2.level(m) == level).toList();
                        if (hits.isEmpty()) return;
                        c2.destroy(c2.select("ygocraft.select.destroy", hits, 1, 1).getFirst());
                    });
                }).build()));
    }

    private static List<CardInstance> scientistFusions(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION && c.data.monster().levelAtMost(6) && !com.ygocraft.engine.summon.MaterialRules.fusionFirst(c.data)).toList();
    }

    private static boolean cliffDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent();
    }

    private static List<CardInstance> tigersInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.name().equals("Zombie Tiger") && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Dimension Jar : monstres du Cimetière de l'autre joueur (s'il est sous Spirit Elimination : de son Terrain à la place). */
    private static List<CardInstance> jarCandidates(EffectContext ctx, int player) {
        if (ctx.fieldReplacesGraveyard(1 - player)) return List.copyOf(ctx.state().player(1 - player).monsters());
        if (!ctx.canBanishFromGraveyard(player)) return List.of();
        return ctx.state().player(1 - player).graveyard().stream().filter(c -> c.data.isMonster()).toList();
    }

    private static List<CardInstance> apprentices(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().race() == MonsterRace.SPELLCASTER && c.data.monster().levelAtMost(2) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
    }

    private static boolean isUnion(CardInstance c) {
        return c.data.isMonster() && c.data.monster().has(com.ygocraft.engine.card.MonsterAbility.UNION);
    }

    /** Formation Union : {@code c} est une Union qui peut s'équiper à l'un de vos monstres, ou un monstre qui peut la recevoir. */
    private static boolean formationPair(EffectContext ctx, CardInstance c) {
        return c.isFaceUp() && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(o -> o.isFaceUp()
                && ((isUnion(c) && ctx.canEquipTo(c, o)) || (isUnion(o) && ctx.canEquipTo(o, c))));
    }

    /** Union Rider : l'Union qu'il porte par son effet (monstre Union équipé à lui sans être équipé « par son effet »). */
    private static CardInstance ridden(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && isUnion(c)
                && Integer.valueOf(ctx.source().uid).equals(c.equippedToUid()) && !ctx.isUnionEquipped(c)).findFirst().orElse(null);
    }

    private static List<CardInstance> frontlineUnions(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> isUnion(c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Combination Attack : Unions équipées « par leur effet » à {@code m} et qui peuvent être Invoquées Spécialement. */
    private static List<CardInstance> combinedUnions(EffectContext ctx, CardInstance m) {
        return ctx.state().allCards().stream().filter(c -> ctx.unionHolder(c) == m && ctx.canBeSpecialSummoned(c)).toList();
    }

    /**
     * Même règle, mais le monstre à équiper est choisi par un filtre (ex. Metallizing Parasite - Lunatite : n'importe quel
     * monstre face recto que vous contrôlez, {@link EffectParts.CardFilter#ANY}).
     */
    public static List<EffectDefinition> union(EffectParts.CardFilter partner, int atk, int def, boolean inBattleOnly,
                                               boolean exclusive, EffectDefinition... more) {
        EffectParts.Cost markUsed = EffectParts.Cost.of(ctx -> !ctx.usedThisTurn("union"), ctx -> ctx.markUsedThisTurn("union"));
        List<EffectDefinition> out = new ArrayList<>(List.of(
                EffectDefinition.builder("union_equip", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()
                                && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> partner.test(ctx, c) && ctx.canUnionEquipTo(ctx.source(), c)))
                        .cost(markUsed)
                        .resolve(ctx -> {
                            CardInstance u = ctx.source(), t = ctx.target(0);
                            if (u.zone() != ZoneType.MONSTER_ZONE || !u.isFaceUp()) return;
                            if (ctx.isStillValidTarget(t) && partner.test(ctx, t)) ctx.unionEquip(u, t);
                            else ctx.sendToGraveyard(u);                    // cible partie : au Cimetière (EDOPro)
                        }).build(),
                EffectDefinition.builder("union_unequip", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> ctx.isUnionEquipped(ctx.source()) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(markUsed)
                        .resolve(ctx -> ctx.unionUnequip(ctx.source(), exclusive ? BattlePosition.FACE_UP_ATTACK   // ancien texte
                                : ctx.choosePosition(ctx.source()))).build(),
                EffectDefinition.builder("union_protect", EffectType.CONTINUOUS)
                        .restriction(inBattleOnly ? RestrictionKind.DESTROYED_INSTEAD_IN_BATTLE : RestrictionKind.DESTROYED_INSTEAD,
                                (ctx, c) -> c == ctx.unionHolder(ctx.source())).build()));
        if (atk != 0 || def != 0)
            out.add(EffectDefinition.builder("union_bonus", EffectType.CONTINUOUS)
                    .aura(new EffectParts.StatAura((ctx, c) -> c == ctx.unionHolder(ctx.source()), atk, def)).build());
        if (exclusive)
            out.add(EffectDefinition.builder("union_one", EffectType.CONTINUOUS)
                    .restriction(RestrictionKind.ONE_UNION_PER_MONSTER, EffectParts.CardFilter.ANY).build());
        out.addAll(List.of(more));
        return out;
    }

    /**
     * Monstre Union : « Once per turn, you can either: Target 1 "X" you control; equip this card to that target, OR:
     * Unequip this card and Special Summon it (in face-up Attack Position). » (position au choix pour le texte actuel,
     * sans « Attack Position » : {@code exclusive} faux, comme le {@code oldrule} d'EDOPro). Les deux effets partagent le
     * « once per turn » (même en passant de monstre à Équipement ; plus après avoir quitté le Terrain). Équipée par cet
     * effet : le monstre équipé gagne {@code atk}/{@code def}, et s'il devait être détruit au combat (et aussi par un
     * effet si {@code inBattleOnly} est faux), l'Union est détruite à sa place. {@code exclusive} : « 1 monster can only be equipped with 1 Union Monster at a time ». {@code more} : les
     * autres effets de la carte, qui s'appliquent par {@link EffectContext#unionHolder}. Si la cible n'est plus correcte
     * à la résolution, l'Union est envoyée au Cimetière (EDOPro, {@code aux.UnionOperation}).
     */
    public static List<EffectDefinition> union(java.util.Set<String> partners, int atk, int def, boolean inBattleOnly,
                                               boolean exclusive, EffectDefinition... more) {
        return union((ctx, c) -> partners.contains(c.data.name()), atk, def, inBattleOnly, exclusive, more);
    }

    /** Union : « you can change the equipped monster's battle position once per turn » (Second Goblin, Protective Soul Ailin). */
    public static EffectDefinition unionPositionChange() {
        return EffectDefinition.builder("goblin_position", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> ctx.unionHolder(ctx.source()) != null)
                .resolve(ctx -> {
                    CardInstance m = ctx.unionHolder(ctx.source());
                    if (m != null) ctx.changePosition(m, m.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                }).build();
    }

    /** Union : dommages perçants pour le monstre équipé. */
    private static EffectDefinition unionPiercing() {
        return EffectDefinition.builder("union_pierce", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.PIERCING, (ctx, c) -> c == ctx.unionHolder(ctx.source())).build();
    }

    /** « If the equipped monster destroys an opponent's monster by battle » (Union équipée par son effet). */
    public static boolean holderDestroyedByBattle(EffectContext ctx, DuelEvent e) {
        CardInstance h = ctx.unionHolder(ctx.source());
        return h != null && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                && ctx.destroyedByBattleThisTurn(h).stream().anyMatch(v -> v.uid == d.uid() && v != h);
    }

    /**
     * Burning Beast / Freezing Beast : à chaque fois que le monstre équipé inflige des dommages de combat à l'adversaire,
     * détruit 1 carte face recto / face verso des zones Magie/Piège ou de Terrain (une Union équipée y compte comme Magie
     * d'Équipement).
     */
    private static EffectDefinition beastDestroys(boolean faceUp) {
        return EffectDefinition.builder("beast_destroy", EffectType.TRIGGER)
                .when((ctx, e) -> {
                    CardInstance h = ctx.unionHolder(ctx.source());
                    return h != null && e instanceof DuelEvent.BattleDamage b && b.sourceUid() == h.uid && b.player() == ctx.opponent();
                })
                .condition(ctx -> !spellTrapsOnField(ctx, faceUp).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> cands = spellTrapsOnField(ctx, faceUp);
                    if (cands.isEmpty()) return;
                    ctx.destroy(ctx.select("ygocraft.select.destroy_spell_trap", cands, 1, 1).getFirst());
                }).build();
    }

    private static List<CardInstance> spellTrapsOnField(EffectContext ctx, boolean faceUp) {
        return ctx.state().allCards().stream().filter(c -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                && c.isFaceUp() == faceUp).toList();
    }

    private static List<CardInstance> dendlesInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.id() == DES_DENDLE && ctx.canBeSpecialSummoned(c)).toList();
    }

    static void registerBatchBBis(CardScriptRegistry r) {
        // Rivalry of Warlords — Each player can only control 1 Type of monster. Send all other face-up monsters they control
        // to the GY. (Piège Continu, sans chaîne : chaque joueur garde 1 Type et choisit lequel s'il en a plusieurs ; les
        // Invocations face recto d'un autre Type sont refusées, la Pose reste permise.)
        add(r, new SimpleScript(90846359L, List.of(activate(),
                EffectDefinition.builder("rivalry", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.ONE_TYPE_PER_PLAYER, EffectParts.CardFilter.ANY).build())));

        // Remove Brainwashing — The control of all monsters on the field returns to the owners. (Piège Continu, sans
        // chaîne ; tant qu'il s'applique, le contrôle ne peut plus changer.)
        add(r, new SimpleScript(94739788L, List.of(activate(),
                EffectDefinition.builder("brainwashing", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CONTROL_TO_OWNERS, EffectParts.CardFilter.ANY).build())));
    }

    static void registerBatchB(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Contre-Piège

        // Spell Shield Type-8 — Activate 1 of these effects. ● When a Spell Card is activated that targets exactly 1 monster
        // on the field: Negate the activation, and if you do, destroy it. ● When a Spell Card is activated: Send 1 Spell Card
        // from your hand to the Graveyard; negate the activation, and if you do, destroy it. (Un bouton par effet ; envoyer
        // n'est pas défausser.)
        add(r, new SimpleScript(38275183L, List.of(
                EffectDefinition.builder("shield_target", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> spellActivation(ctx) && soleMonsterTarget(ctx))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build(),
                EffectDefinition.builder("shield_send", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(MfcScripts::spellActivation)
                        .cost(EffectParts.Cost.sending(EffectParts.Cost.choose("ygocraft.select.spell_to_send", ctx -> ctx.state().player(ctx.controller()).hand()
                                .stream().filter(c -> c != ctx.source() && c.data.isSpell()).toList(), 1,
                                (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst()))))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build())));

        // ------------------------------------------------------------------ Pièges Normaux

        // Huge Revolution — This card can only be activated during your Main Phase when "People Running About", "Oppressed
        // People", and "United Resistance" are face-up on your side of the field. Send all cards in your opponent's hand to
        // the Graveyard and destroy all cards your opponent controls on the field. (Envoyer n'est pas défausser.)
        add(r, SimpleScript.of(65396880L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.controller()
                        && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2)
                        && REVOLUTION.stream().allMatch(n -> ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(m -> m.isFaceUp() && m.data.name().equals(n)))
                        && (!ctx.state().player(ctx.opponent()).hand().isEmpty() || !opponentField(ctx).isEmpty()))
                .resolve(ctx -> {
                    List.copyOf(ctx.state().player(ctx.opponent()).hand()).forEach(ctx::sendToGraveyard);
                    ctx.destroyAll(opponentField(ctx));
                }).build()));

        // Thunder of Ruler — During your opponent's Standby Phase: You can activate this card; there is no Battle Phase this
        // turn.
        add(r, SimpleScript.of(91781589L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().phase() == Phase.STANDBY)
                .resolve(EffectContext::noBattlePhaseThisTurn).build()));

        // Meteorain — During this turn, when your monsters attack with an ATK that is higher than the DEF of your opponent's
        // Defense Position monster, inflict the difference as Battle Damage to your opponent's Life Points. (Dommages
        // perçants pour tous vos monstres, ceux qui arrivent ensuite compris, jusqu'à la fin du tour.)
        add(r, SimpleScript.of(64274292L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(ctx -> {
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.PIERCING, (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == me);
                }).build()));

        // Pineapple Blast — When you Normal Summon a monster, if your opponent controls more monsters than you do: Destroy
        // your opponent's monsters so that your opponent controls the same number of monsters as you (your opponent chooses
        // which of their monsters are destroyed). (Nombres comptés à la résolution.)
        add(r, SimpleScript.of(90669991L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> normalSummonedByYou(ctx) && pineappleExcess(ctx) > 0)
                .resolve(ctx -> {
                    int excess = pineappleExcess(ctx);
                    if (excess <= 0) return;
                    ctx.select(ctx.opponent(), "ygocraft.select.pineapple", ctx.state().player(ctx.opponent()).monsters(), excess, excess)
                            .forEach(ctx::destroy);
                }).build()));

        // Secret Barrel — Inflict 200 damage to your opponent for each card in their hand and for each card they control.
        add(r, SimpleScript.of(27053506L, EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> barrelCount(ctx) > 0)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 200 * barrelCount(ctx))).build()));

        // Physical Double — During your opponent's turn: Target 1 face-up monster your opponent controls; Special Summon 1
        // "Mirage Token" with the same Level, Type, Attribute, ATK, and DEF as that target. Destroy this Token during the End
        // Phase. (Valeurs actuelles de la cible à la résolution ; position au choix.)
        add(r, SimpleScript.of(63442604L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    var data = com.ygocraft.engine.card.CardData.monster(MIRAGE_TOKEN, "Mirage Token",
                            new com.ygocraft.engine.card.MonsterData(com.ygocraft.engine.card.MonsterFrame.NORMAL, java.util.Set.of(),
                                    ctx.attribute(t), ctx.race(t), ctx.level(t), Math.max(0, ctx.effectiveAtk(t)),
                                    Math.max(0, ctx.effectiveDef(t))), "");
                    BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                    if (!ctx.specialSummonToken(data, ctx.controller(), pos)) return;
                    ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(m -> m.isToken() && m.data.id() == MIRAGE_TOKEN).max(java.util.Comparator.comparingInt(m -> m.uid))
                            .ifPresent(token -> ctx.destroyAtEndPhaseOfTurn(token, ctx.state().turnNumber()));
                }).build()));

        // Adhesion Trap Hole — When your opponent Summons a monster(s): Halve that monster(s)'s original ATK. (Invocation
        // Normale, Flip ou Spéciale ; ne cible pas : les monstres concernés sont notés à l'activation. ATK d'origine actuelle
        // divisée par 2, arrondie au supérieur, tant qu'il reste face recto sur le Terrain : EDOPro EFFECT_SET_BASE_ATTACK.)
        add(r, SimpleScript.of(62325062L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !summonedByOpponent(ctx).isEmpty())
                .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> summonedByOpponent(ctx)
                        .forEach(m -> ctx.setCardCounter(m, "adhesion_" + ctx.source().uid, 1))))
                .resolve(ctx -> ctx.state().monstersOnField().stream()
                        .filter(m -> m.isFaceUp() && ctx.cardCounter(m, "adhesion_" + ctx.source().uid) == 1).toList()
                        .forEach(m -> ctx.setOriginalAtk(m, (ctx.originalAtk(m) + 1) / 2, null))).build()));

        // Amazoness Archers — When an opponent's monster declares an attack, while you control an "Amazoness" monster: Change
        // all monsters your opponent currently controls to face-up Attack Position (Flip Effects are not activated), they
        // lose 500 ATK, also they must attack this turn, if able.
        add(r, SimpleScript.of(67987611L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> opponentDeclaredAttack(ctx) && ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(m -> m.isFaceUp() && isAmazoness(m)))
                .resolve(ctx -> {
                    List<CardInstance> theirs = List.copyOf(ctx.state().player(ctx.opponent()).monsters());
                    for (CardInstance m : theirs) ctx.flipWithoutEffect(m, BattlePosition.FACE_UP_ATTACK);
                    java.util.Map<Integer, Integer> archers = new java.util.HashMap<>();
                    for (CardInstance m : theirs) {
                        if (m.zone() != ZoneType.MONSTER_ZONE || !m.isFaceUp()) continue;
                        ctx.modifyStats(m, -500, 0);
                        archers.put(m.uid, m.incarnation());
                    }
                    ctx.restrictThisTurn(RestrictionKind.MUST_ATTACK, (c2, c) -> archers.containsKey(c.uid)
                            && archers.get(c.uid) == c.incarnation());
                }).build()));

        // Dramatic Rescue — Activate only when a card is activated that targets an "Amazoness" monster. Return the targeted
        // monster to its owner's hand and Special Summon 1 other monster from your hand. (Une activation de carte ou d'effet
        // qui cible un « Amazoness » face recto sur le Terrain, de n'importe quel joueur.)
        add(r, SimpleScript.of(80193355L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !rescued(ctx).isEmpty() && !summonableFromHand(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> amazoness = rescued(ctx);           // EDOPro : tous les « Amazoness » ciblés
                    if (amazoness.isEmpty()) return;
                    boolean room = ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                            || amazoness.stream().anyMatch(a -> a.controller() == ctx.controller());
                    List<CardInstance> fromHand = room ? summonableFromHand(ctx) : List.of();
                    CardInstance m = fromHand.isEmpty() ? null
                            : ctx.select("ygocraft.select.special_summon_hand", fromHand, 1, 1).getFirst();
                    BattlePosition pos = m == null ? null : ctx.choosePosition(m);
                    boolean back = false;                 // l'Invocation seulement si un monstre est revenu dans la main (EDOPro)
                    for (CardInstance a : amazoness) {
                        ctx.returnToHand(a);
                        CardInstance now = ctx.state().card(a.uid);
                        back |= now != null && now.zone() == ZoneType.HAND;
                    }
                    if (back && m != null && m.zone() == ZoneType.HAND) ctx.specialSummon(m, ctx.controller(), pos);
                }).build()));

        // Hidden Spellbook — During your turn: Target 2 Spell Cards in your Graveyard; shuffle those targets into the Deck.
        add(r, SimpleScript.of(21840375L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.controller())
                .target(Targeting.exactly(2, Filters.cardInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> c.data.isSpell())))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList()
                        .forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))).build()));

        // Disarmament — Destroy all Equip Cards on the field. (Magies d'Équipement et cartes devenues des Cartes
        // d'Équipement : monstres, Pièges.)
        add(r, SimpleScript.of(20727787L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysSpellTraps(ctx -> true)
                .condition(ctx -> !equipCards(ctx).isEmpty())
                .resolve(ctx -> equipCards(ctx).forEach(ctx::destroy)).build()));

        // The Spell Absorbing Life — Flip all face-down Defense Position Monster Cards on the field face-up. Flip Effects are
        // not activated at this time. Increase your Life Points by 400 points for each Effect Monster Card on the field.
        // (Monstres à Effet face recto comptés après le retournement.)
        add(r, SimpleScript.of(99517131L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .resolve(ctx -> {
                    ctx.state().monstersOnField().stream().filter(m -> m.position() == BattlePosition.FACE_DOWN_DEFENSE).toList()
                            .forEach(m -> ctx.flipWithoutEffect(m, BattlePosition.FACE_UP_DEFENSE));
                    long effects = ctx.state().monstersOnField().stream().filter(m -> m.isFaceUp() && ctx.isEffectMonster(m)).count();
                    if (effects > 0) ctx.gainLifePoints(ctx.controller(), 400 * (int) effects);
                }).build()));
    }

    static void registerBatchATer(CardScriptRegistry r) {
        // My Body as a Shield — When your opponent activates a Spell/Trap Card or monster effect that would destroy a
        // monster(s) on the field: Pay 1500 LP; negate the activation, and if you do, destroy it. (Effets déclarés
        // « threatensMonsters » ; l'effet d'une Magie / d'un Piège déjà face recto n'est pas une activation de carte.)
        add(r, SimpleScript.of(69279219L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .cost(payLp(1500)).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() == ctx.opponent()
                            && (link.source().data.isMonster() || link.effect().type() == CARD_ACTIVATION) && ctx.threatensMonsters(link);
                })
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));
    }

    static void registerBatchABis(CardScriptRegistry r) {
        // Kaiser Colosseum — If there is 1 or more monster(s) on the field of the controller of this card, his/her opponent
        // cannot place a monster on the field if his/her number of monsters would exceed the number of monsters that are on
        // the field of this card's controller. The cards that are already on the field before this card's activation are
        // unaffected by this effect. (Sacrifices comptés : ils quittent le Terrain avant. Prendre le contrôle d'un monstre
        // et un monstre placé chez l'adversaire par le contrôleur de la carte ne sont pas limités : référence EDOPro.)
        add(r, new SimpleScript(35059553L, List.of(activate(),
                EffectDefinition.builder("colosseum", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.LIMITS_OPPONENT_MONSTERS, EffectParts.CardFilter.ANY).build())));

        // Double Spell — Discard 1 Spell Card, then target 1 Spell Card in your opponent's Graveyard; place that target in
        // the appropriate Zone on your side of the field, and as this card's effect resolution, follow its card text as if
        // you had used it yourself. (Seulement une Magie dont l'activation serait possible maintenant : condition, coût,
        // cibles, zone libre ; ses cibles et son coût sont choisis à la résolution, sans nouvelle chaîne.)
        add(r, SimpleScript.of(24096228L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand()
                        .stream().filter(c -> c != ctx.source() && c.data.isSpell()).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByOpponent())
                        .and((ctx, c) -> ctx.canUseAsOwnSpell(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.useAsOwnSpell(t);
                }).build()));

        // Diffusion Wave-Motion — (This card is not treated as a "Fusion" card.) If your opponent controls a monster: Pay
        // 1000 LP, then target 1 Level 7 or higher Spellcaster monster you control; this turn, it must attack all monsters
        // your opponent controls once each, also other monsters you control cannot attack. The effects of monsters destroyed
        // by these attacks cannot activate and are negated. (Pour finir la Battle Phase, il doit avoir attaqué chaque monstre
        // adverse qu'il peut attaquer.)
        add(r, SimpleScript.of(87880531L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(payLp(1000))
                .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())
                        .and(Filters.race(MonsterRace.SPELLCASTER)).and((ctx, c) -> ctx.level(c) >= 7)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || t.controller() != ctx.controller()) return;
                    int inc = t.incarnation(), me = ctx.controller();
                    EffectParts.CardFilter it = (c2, c) -> c == t && c.incarnation() == inc;
                    ctx.restrictThisTurn(RestrictionKind.MUST_ATTACK, it);
                    ctx.restrictThisTurn(RestrictionKind.ATTACKS_ALL_MONSTERS, it);
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_BATTLE_VICTIMS, it);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == me && !it.test(c2, c));
                }).build()));
    }

    static void registerBatchA(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Magies Continues

        // Kishido Spirit — Monsters on your side of the field cannot be destroyed in a battle if the monsters' ATK are
        // equal. (Comparaison des ATK des deux monstres du combat, quelle que soit la position : référence EDOPro.)
        add(r, new SimpleScript(60519422L, List.of(activate(),
                EffectDefinition.builder("kishido", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                            if (c.zone() != ZoneType.MONSTER_ZONE || c.controller() != ctx.controller()) return false;
                            CardInstance other = ctx.attacker() == c ? ctx.attackTarget() : ctx.attackTarget() == c ? ctx.attacker() : null;
                            return other != null && other.zone() == ZoneType.MONSTER_ZONE && ctx.effectiveAtk(other) == ctx.effectiveAtk(c);
                        }).build())));

        // Wave-Motion Cannon — During your Main Phase: You can send this face-up card to the GY; inflict 1000 damage to
        // your opponent for each of your Standby Phases that have passed since this card was activated. (Les Standby
        // Phases sont comptées sans chaîne, même effets annulés comme EDOPro ; il en faut au moins une pour l'utiliser.)
        add(r, new SimpleScript(38992735L, List.of(activate(),
                EffectDefinition.builder("count", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller())
                        ctx.setCardCounter(ctx.source(), "standby", ctx.cardCounter(ctx.source(), "standby") + 1);
                })).build(),
                EffectDefinition.builder("cannon", EffectType.IGNITION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> ctx.cardCounter(ctx.source(), "standby") > 0)
                        .cost(EffectParts.Cost.sending(EffectParts.Cost.of(ctx -> faceUpOnField(ctx.source()), ctx -> {
                            ctx.setCostValue(1000 * ctx.cardCounter(ctx.source(), "standby"));
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())).build())));

        // Continuous Destruction Punch — If the DEF of the attacked Defense Position monster on your side of the field is
        // higher than the ATK of the attacking monster on your opponent's side of the field, destroy the attacking monster.
        // Damage calculation is applied normally. (À la fin du Damage Step, sans chaîne.)
        add(r, new SimpleScript(68057622L, List.of(activate(),
                EffectDefinition.builder("punch", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.DESTROYS_WEAKER_ATTACKERS, Filters.controlledByYou()).build())));

        // Mass Driver — Tribute 1 monster on your side of the field to inflict 400 points of damage to your opponent's Life
        // Points. (Effet d'Ignition, autant de fois qu'on le veut.)
        add(r, new SimpleScript(34906152L, List.of(activate(),
                EffectDefinition.builder("driver", EffectType.IGNITION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .cost(EffectParts.Cost.choose("ygocraft.select.tribute", MfcScripts::myMonsters, 1,
                                (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.inflictDamage(ctx.opponent(), 400); }).build())));

        // Senri Eye — Once per turn, during each of your Standby Phases, you can pay 100 Life Points to look at 1 card on
        // the top of your opponent's Deck and return it to its original position. Your opponent cannot look at the card.
        add(r, new SimpleScript(60391791L, List.of(activate(),
                EffectDefinition.builder("eye", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                        .cost(payLp(100))
                        .resolve(ctx -> {
                            List<CardInstance> deck = ctx.state().player(ctx.opponent()).deck();
                            if (!faceUpOnField(ctx.source()) || deck.isEmpty()) return;
                            ctx.selectRevealed("ygocraft.select.look_at", List.of(deck.getFirst()), 1, 1);
                        }).build())));

        // ------------------------------------------------------------------ Magies d'Équipement

        // Demotion — Downgrade the monster equipped with this card by 2 Levels. (Niveau 1 au minimum.)
        add(r, new SimpleScript(72575145L, List.of(equip(Filters.faceUpMonster(), 0),
                EffectDefinition.builder("demote", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.LEVEL_MINUS_TWO, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build())));

        // Autonomous Action Unit — Pay 1500 Life Points, then target 1 monster in your opponent's Graveyard; Special Summon
        // that target to your side of the field in face-up Attack Position, and equip it with this card. When this card
        // leaves the field, destroy the equipped monster. (Équipée seulement à ce monstre : elle ne peut pas être déplacée.)
        add(r, new SimpleScript(71453557L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons().cost(payLp(1500))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByOpponent())
                                .and((ctx, c) -> ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!faceUpOnField(ctx.source()) || !ctx.isStillValidTarget(t)
                                    || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            remember(ctx, t);
                        }).build(),
                leavesField("unit", ctx -> {
                    CardInstance m = remembered(ctx);
                    if (m != null) ctx.destroy(m);
                }))).threatensMonsters("unit", MonsterThreat.ANY_MONSTER));

        // Raregold Armor — As long as you control the monster equipped with this card, your opponent cannot attack other
        // monsters other than the equipped monster. (Ses autres monstres ne peuvent pas être choisis comme cible d'une
        // attaque ; l'attaque directe reste impossible tant que vous avez un monstre.)
        add(r, new SimpleScript(7625614L, List.of(equip(Filters.faceUpMonster(), 0),
                EffectDefinition.builder("raregold", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && m.controller() == ctx.controller() && c != m && c.zone() == ZoneType.MONSTER_ZONE
                                    && c.controller() == ctx.controller();
                        }).build())));

        // Metalsilver Armor — As long as you control the monster equipped with this card, your opponent cannot use the effect
        // of a Spell, Trap, or Effect Monster that targets 1 monster, except the equipped monster. (Référence EDOPro : aucun
        // autre monstre — Terrain, Cimetières, bannis face recto — ne peut être ciblé par les effets de l'adversaire.)
        add(r, new SimpleScript(33114323L, List.of(equip(Filters.faceUpMonster(), 0),
                EffectDefinition.builder("metalsilver", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT, (ctx, c) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && m.controller() == ctx.controller() && c != m;
                        }).build())));

        // Big Bang Shot — The equipped monster gains 400 ATK. If the equipped monster attacks a Defense Position monster,
        // inflict piercing battle damage to your opponent. When this card leaves the field, banish the equipped monster.
        // (Le monstre banni est celui qu'elle équipait au moment de quitter le Terrain : suivi si elle est déplacée.)
        add(r, new SimpleScript(61127349L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!faceUpOnField(ctx.source()) || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 400, 0);
                            remember(ctx, t);
                        }).build(),
                EffectDefinition.builder("follow", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.EquipMoved m) || m.equipUid() != ctx.source().uid) return;
                    CardInstance now = ctx.equippedMonster(ctx.source());
                    if (now != null) remember(ctx, now);
                }).build(),
                EffectDefinition.builder("pierce", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.PIERCING, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                leavesField("big_bang", ctx -> {
                    CardInstance m = remembered(ctx);
                    if (m != null) ctx.banish(m);
                }))));

        // ------------------------------------------------------------------ Magies Normales

        // Ante — Each Player reveals 1 card from their hand. If one card is higher Level than the other, the card with the
        // lower Level is sent to the Graveyard, and the player who revealed it takes 1000 damage. (Non-Monster Cards are
        // treated as Level 0.) (Chaque joueur choisit sa carte ; égalité : rien.)
        add(r, SimpleScript.of(34236961L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .inflictsDamage(EffectParts.DamageThreat.BOTH)
                .condition(ctx -> ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> c != ctx.source())
                        && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> mine = ctx.state().player(ctx.controller()).hand();
                    List<CardInstance> theirs = ctx.state().player(ctx.opponent()).hand();
                    if (mine.isEmpty() || theirs.isEmpty()) return;
                    CardInstance a = ctx.select(ctx.controller(), "ygocraft.select.ante", mine, 1, 1).getFirst();
                    CardInstance b = ctx.select(ctx.opponent(), "ygocraft.select.ante", theirs, 1, 1).getFirst();
                    ctx.reveal(a);
                    ctx.reveal(b);
                    int la = anteLevel(ctx, a), lb = anteLevel(ctx, b);
                    if (la == lb) return;
                    CardInstance lower = la < lb ? a : b;
                    int loser = la < lb ? ctx.controller() : ctx.opponent();
                    ctx.inflictDamage(loser, 1000);
                    if (lower.zone() == ZoneType.HAND) ctx.sendToGraveyard(lower);
                }).build()));

        // Dark Core — Discard 1 card, then target 1 face-up monster on the field; banish that target.
        add(r, SimpleScript.of(70231910L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(discardOne())
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.banish(t);
                }).build()));

        // Tribute Doll — Tribute 1 monster; Special Summon 1 Level 7 monster from your hand that can be Normal Summoned/Set.
        // It cannot attack this turn. (Si vos zones sont pleines, le Sacrifice doit libérer une zone Monstre principale.)
        add(r, SimpleScript.of(2903036L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !levelSevens(ctx).isEmpty())
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", MfcScripts::dollTributes, 1,
                        (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                .resolve(ctx -> {
                    List<CardInstance> sevens = levelSevens(ctx);
                    if (sevens.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon_hand", sevens, 1, 1).getFirst();
                    BattlePosition pos = ctx.choosePosition(m);
                    if (ctx.specialSummon(m, ctx.controller(), pos)) ctx.forbidAttackUntilTurn(m, ctx.state().turnNumber());
                }).build()));

        // Amazoness Spellcaster — Target 1 "Amazoness" monster you control and 1 face-up monster your opponent controls;
        // switch the original ATK of those targets until the end of this turn.
        add(r, SimpleScript.of(81325903L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && c.controller() == ctx.controller()
                        && isAmazoness(c) && ctx.canBeTargeted(c))
                        && ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && c.controller() == ctx.opponent()
                        && ctx.canBeTargeted(c)))
                .target(new Targeting(2, 2, Filters.faceUpMonster().and((ctx, c) -> c.controller() == ctx.opponent()
                        || (c.controller() == ctx.controller() && isAmazoness(c))))
                        .withSetRule((ctx, chosen) -> chosen.stream().filter(c -> c.controller() == ctx.controller()).count() <= 1
                                && chosen.stream().filter(c -> c.controller() == ctx.opponent()).count() <= 1))
                .resolve(ctx -> {
                    CardInstance mine = null, theirs = null;
                    for (CardInstance t : ctx.targets()) if (t.controller() == ctx.controller()) mine = t; else theirs = t;
                    if (mine == null || theirs == null || !ctx.isStillValidTarget(mine) || !ctx.isStillValidTarget(theirs)
                            || !mine.isFaceUp() || !theirs.isFaceUp()) return;
                    int a = ctx.originalAtk(mine), b = ctx.originalAtk(theirs);
                    ctx.setOriginalAtk(mine, b, EffectContext.Until.END_OF_TURN);
                    ctx.setOriginalAtk(theirs, a, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Gather Your Mind — Add 1 "Gather Your Mind" card from your Deck to your hand. Your Deck is then shuffled. You can
        // only use 1 "Gather Your Mind" per turn. (Une seule activation par tour, même annulée.)
        add(r, SimpleScript.of(GATHER_YOUR_MIND, EffectDefinition.builder("activate", CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> !named(ctx, GATHER_YOUR_MIND, false).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> copies = named(ctx, GATHER_YOUR_MIND, false);
                    if (copies.isEmpty()) return;
                    ctx.returnToHand(ctx.select("ygocraft.select.search_deck", copies, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Emblem of Dragon Destroyer — Add 1 "Buster Blader" from your Deck or Graveyard to your hand. (Sous Necrovalley,
        // seulement depuis le Deck.)
        add(r, SimpleScript.of(6390406L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !named(ctx, BUSTER_BLADER, true).stream().filter(ctx::addable).toList().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = named(ctx, BUSTER_BLADER, true).stream().filter(ctx::addable).toList();
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck_or_graveyard", found, 1, 1).getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    ctx.returnToHand(c);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // ------------------------------------------------------------------ Magies Jeu-Rapide

        // Poison of the Old Man — Activate 1 of these effects; ● Gain 1200 LP. ● Inflict 800 damage to your opponent.
        // (L'effet est choisi à l'activation : un bouton par effet.)
        add(r, new SimpleScript(8842266L, List.of(
                EffectDefinition.builder("heal", CARD_ACTIVATION).recoversLp(EffectParts.DamageThreat.CONTROLLER)
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1200)).build(),
                EffectDefinition.builder("burn", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)).build())));

        // Jar Robber — You can only activate this card when "Pot of Greed" is activated. Negate the effect of the "Pot of
        // Greed" and draw 1 card from your Deck. (L'activation n'est pas annulée : Pot of Greed va au Cimetière sans effet.)
        add(r, SimpleScript.of(33784505L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.effect().type() == CARD_ACTIVATION && link.source().data.id() == POT_OF_GREED
                            && !ctx.state().player(ctx.controller()).deck().isEmpty();
                })
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null || link.source().data.id() != POT_OF_GREED) return;
                    if (ctx.negateEffect(link)) ctx.draw(ctx.controller(), 1);
                }).build()));

        // Spellbook Organization — Look at the top 3 cards of your Deck, then return them to the top of the Deck in any
        // order.
        add(r, SimpleScript.of(96677818L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 3)
                .resolve(ctx -> {
                    List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                    if (deck.size() < 3) return;
                    List<CardInstance> top = deck.subList(0, 3);
                    List<CardInstance> order = ctx.selectRevealed("ygocraft.select.big_eye", top, 3, 3);
                    ctx.reorderDeckTop(ctx.controller(), order);
                }).build()));

        // ------------------------------------------------------------------ Rituel

        // White Dragon Ritual — This card is used to Ritual Summon "Paladin of White Dragon". You must also Tribute monsters
        // from your hand or field whose total Levels equal 4 or more.
        add(r, com.ygocraft.cards.mrl.MrlScripts.ritualSpell(9786492L, PALADIN_OF_WHITE_DRAGON));

        // Paladin of White Dragon — You can Ritual Summon this card with "White Dragon Ritual". At the start of the Damage
        // Step, if this card attacks a face-down Defense Position monster: Destroy that face-down monster. You can Tribute
        // this card; Special Summon 1 "Blue-Eyes White Dragon" from your hand or Deck, but "Blue-Eyes White Dragons" cannot
        // attack for the rest of this turn. (Tous les « Blue-Eyes White Dragon » du Terrain, même si l'Invocation échoue.)
        add(r, new SimpleScript(PALADIN_OF_WHITE_DRAGON, List.of(
                EffectDefinition.builder("cut", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && ctx.attacker() == ctx.source() && ctx.attackTarget() != null
                                && ctx.attackTarget().position() == BattlePosition.FACE_DOWN_DEFENSE)
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (t != null && t.zone() == ZoneType.MONSTER_ZONE && t.position() == BattlePosition.FACE_DOWN_DEFENSE) ctx.destroy(t);
                        }).threatensMonsters(MonsterThreat.ANY_MONSTER).build(),
                EffectDefinition.builder("white_dragon", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> !blueEyesToSummon(ctx).isEmpty()
                                && (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 || ctx.source().sequence() < 5))
                        .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE
                                && ctx.source().isFaceUp(), ctx -> ctx.tribute(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> blue = blueEyesToSummon(ctx);
                            if (!blue.isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0) {
                                CardInstance m = ctx.select("ygocraft.select.special_summon", blue, 1, 1).getFirst();
                                boolean fromDeck = m.zone() == ZoneType.DECK;
                                BattlePosition pos = ctx.choosePosition(m);
                                ctx.specialSummon(m, ctx.controller(), pos);
                                if (fromDeck) ctx.shuffleDeck(ctx.controller());
                            }
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE
                                    && c.data.id() == BLUE_EYES);
                        }).build())));
    }

    // =========================================================================== outils

    public static final long MIRAGE_TOKEN = 63442605L;
    private static final List<String> REVOLUTION = List.of("People Running About", "Oppressed People", "United Resistance");

    /** Le maillon auquel on répond est l'activation d'une carte Magie. */
    private static boolean spellActivation(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.effect().type() == CARD_ACTIVATION && link.source().data.isSpell();
    }

    /** Ce maillon cible exactement 1 carte, un monstre du Terrain (toujours le même). */
    private static boolean soleMonsterTarget(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.targetUids().size() != 1) return false;
        CardInstance t = ctx.state().card(link.targetUids().getFirst());
        return t != null && t.zone() == ZoneType.MONSTER_ZONE
                && (link.targetIncarnations().isEmpty() || t.incarnation() == link.targetIncarnations().getFirst());
    }

    /** Cartes de l'adversaire sur le Terrain (monstres, Magies / Pièges, Terrain). */
    private static List<CardInstance> opponentField(EffectContext ctx) {
        var them = ctx.state().player(ctx.opponent());
        List<CardInstance> out = new ArrayList<>(them.monsters());
        out.addAll(them.spellTraps());
        return out.stream().distinct().toList();             // un Piège-Monstre est dans les deux listes
    }

    /** Secret Barrel : cartes dans la main de l'adversaire + cartes qu'il contrôle. */
    private static int barrelCount(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).hand().size() + opponentField(ctx).size();
    }

    /** Vous venez d'Invoquer Normalement un monstre (par Sacrifice compris ; pas une Pose). */
    private static boolean normalSummonedByYou(EffectContext ctx) {
        return ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.controller()
                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE));
    }

    /** Pineapple Blast : monstres de l'adversaire en trop par rapport aux vôtres. */
    private static int pineappleExcess(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().size() - ctx.state().player(ctx.controller()).monsters().size();
    }

    /** Monstres que l'adversaire vient d'Invoquer (Normale, Flip, Spéciale), face recto sur le Terrain. */
    private static List<CardInstance> summonedByOpponent(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.opponent()) continue;
            CardInstance c = ctx.state().card(s.uid());
            if (c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && !out.contains(c)) out.add(c);
        }
        return out;
    }

    /** Un monstre de l'adversaire vient de déclarer une attaque. */
    private static boolean opponentDeclaredAttack(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.AttackDeclared a)) continue;
            CardInstance attacker = ctx.state().card(a.attackerUid());
            if (attacker != null && attacker.controller() == ctx.opponent() && attacker.zone() == ZoneType.MONSTER_ZONE) return true;
        }
        return false;
    }

    /** Dramatic Rescue : les « Amazoness » face recto ciblés par le maillon auquel on répond. */
    private static List<CardInstance> rescued(EffectContext ctx) {
        var link = ctx.respondingTo();
        List<CardInstance> out = new ArrayList<>();
        if (link == null) return out;
        for (int i = 0; i < link.targetUids().size(); i++) {
            CardInstance t = ctx.state().card(link.targetUids().get(i));
            if (t != null && t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp() && isAmazoness(t)
                    && (link.targetIncarnations().size() <= i || t.incarnation() == link.targetIncarnations().get(i))) out.add(t);
        }
        return out;
    }

    /** Dramatic Rescue : monstres de votre main que vous pouvez Invoquer Spécialement. */
    private static List<CardInstance> summonableFromHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Disarmament : Cartes d'Équipement sur le Terrain (équipées à un monstre). */
    private static List<CardInstance> equipCards(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (int p = 0; p < 2; p++)
            for (CardInstance c : ctx.state().player(p).spellTraps()) if (ctx.equippedMonster(c) != null) out.add(c);
        return out;
    }

    /** « Level 7 monster from your hand that can be Normal Summoned/Set » (Niveau actuel), Invocable Spécialement. */
    private static List<CardInstance> levelSevens(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && ctx.level(c) == 7
                && ctx.canBeNormalSummonedOrSet(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Tribute Doll : un monstre à Sacrifier ; si toutes les zones sont prises, il doit être dans une zone principale. */
    private static List<CardInstance> dollTributes(EffectContext ctx) {
        boolean free = ctx.state().player(ctx.controller()).freeMonsterZone() >= 0;
        return myMonsters(ctx).stream().filter(m -> free || m.sequence() < 5).toList();
    }

    private static List<CardInstance> myMonsters(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    /** Ante : Niveau actuel d'un monstre, 0 pour une Magie / un Piège (ou un monstre sans Niveau). */
    private static int anteLevel(EffectContext ctx, CardInstance c) { return c.data.isMonster() ? ctx.level(c) : 0; }

    static boolean isAmazoness(CardInstance c) { return c.data.name().startsWith("Amazoness"); }

    /** Exemplaires de cette carte dans votre Deck (et votre Cimetière si {@code graveyardToo}, hors Necrovalley). */
    private static List<CardInstance> named(EffectContext ctx, long id, boolean graveyardToo) {
        List<CardInstance> out = new ArrayList<>();
        var me = ctx.state().player(ctx.controller());
        for (CardInstance c : me.deck()) if (c.data.id() == id) out.add(c);
        // Necrovalley : une carte du Cimetière ne peut pas en être déplacée (le test de ciblage le reflète)
        if (graveyardToo) for (CardInstance c : me.graveyard()) if (c.data.id() == id && ctx.canBeTargeted(c)) out.add(c);
        return out;
    }

    private static List<CardInstance> blueEyesToSummon(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        var me = ctx.state().player(ctx.controller());
        for (CardInstance c : me.hand()) if (c.data.id() == BLUE_EYES && ctx.canBeSpecialSummoned(c)) out.add(c);
        for (CardInstance c : me.deck()) if (c.data.id() == BLUE_EYES && ctx.canBeSpecialSummoned(c)) out.add(c);
        return out;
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

    /** « When this card leaves the field, … » : déclencheur obligatoire (comme Premature Burial / Call of the Haunted). */
    private static EffectDefinition leavesField(String key, EffectParts.Resolution r) {
        return EffectDefinition.builder(key, EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && !m.to().isOnField() && remembered(ctx) != null)
                .resolve(r).build();
    }

    private static final java.util.Map<Long, String> CARD_KEYS = new java.util.concurrent.ConcurrentHashMap<>();

    /** « Declare 1 card name » à l'activation (après {@code inner}), parmi tous les noms du jeu ; index lu avec {@code ctx.costValue()}. */
    public static EffectParts.Cost declareName(EffectParts.Cost inner) {
        return EffectParts.Cost.declaring(inner, "ygocraft.select.declare_name",
                ctx -> ctx.allCardNames().stream().map(c -> CARD_KEYS.computeIfAbsent(c.id(), id -> "card:" + id)).toList());
    }

    /** Coût « Défaussez 1 carte » (une autre carte que celle-ci). */
    public static EffectParts.Cost discardOne() {
        return EffectParts.Cost.choose("ygocraft.select.discard_cost",
                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                (ctx, chosen) -> chosen.forEach(ctx::discard));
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

    /** Activation d'une Magie d'Équipement : cible 1 monstre, s'équipe (bonus d'ATK). */
    private static EffectDefinition equip(EffectParts.CardFilter target, int atk) {
        return EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, 0);
                }).build();
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
