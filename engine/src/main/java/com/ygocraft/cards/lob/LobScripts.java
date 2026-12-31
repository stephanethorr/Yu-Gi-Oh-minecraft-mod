package com.ygocraft.cards.lob;

import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.card.MonsterRace.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts des cartes à effet de « Legend of Blue Eyes White Dragon » (LOB).
 * Les 72 Monstres Normaux n'ont pas de script.
 *
 * <p>Convention : 1 méthode courte par carte, le commentaire reprend le texte PSCT en
 * séparant [condition] : [coût/cible] ; [résolution].</p>
 *
 * Toutes les cartes à effet du LOB sont scriptées (Polymerization, Swords of Revealing Light, Dragon Capture Jar,
 * Two-Pronged Attack et Exodia comprises).
 */
public final class LobScripts {
    private LobScripts() {}

    /** Compteur posé sur un monstre ramené par Monster Reborn (Call of Darkness). */
    public static final String RESTORED_BY_REBORN = "reborn";

    public static void registerAll(CardScriptRegistry r) {
        // --- Magies : dommages / LP / pioche --------------------------------------------
        r.register(spell(55144522L, Condition.ALWAYS.and(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2),
                Targeting.NONE, ctx -> ctx.draw(ctx.controller(), 2)).drawsCards("activate"));                   // Pot of Greed
        r.register(burn(46130346L, 500));   // Hinotama
        r.register(burn(76103675L, 200));   // Sparks
        r.register(burn(73134081L, 600));   // Final Flame
        r.register(heal(11868825L, 600));   // Goblin's Secret Remedy
        r.register(heal(38199696L, 500));   // Red Medicine

        // --- Magies : destruction ---------------------------------------------------------
        // Dark Hole : Destroy all monsters on the field.
        r.register(spell(53129443L, ctx -> !ctx.state().monstersOnField().isEmpty(), Targeting.NONE,
                ctx -> ctx.destroyAll(ctx.state().monstersOnField())).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));
        // Raigeki : Destroy all monsters your opponent controls.
        r.register(spell(12580477L, ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty(), Targeting.NONE,
                ctx -> ctx.destroyAll(List.copyOf(ctx.state().player(ctx.opponent()).monsters()))).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));
        // Fissure : Destroy the 1 face-up monster your opponent controls that has the lowest ATK.
        r.register(spell(66788016L, ctx -> !opponentFaceUpMonsters(ctx).isEmpty(), Targeting.NONE,
                ctx -> {
                    List<CardInstance> faceUp = opponentFaceUpMonsters(ctx);
                    if (faceUp.isEmpty()) return;
                    int lowest = faceUp.stream().mapToInt(ctx::effectiveAtk).min().orElseThrow();
                    List<CardInstance> tied = faceUp.stream().filter(c -> ctx.effectiveAtk(c) == lowest).toList();
                    // égalité : le joueur qui active Fissure choisit lequel détruire
                    CardInstance victim = tied.size() == 1 ? tied.getFirst()
                            : ctx.select("ygocraft.select.fissure", tied, 1, 1).getFirst();
                    ctx.destroy(victim);
                }).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));
        // Remove Trap : Target 1 face-up Trap on the field ; destroy it.
        r.register(SimpleScript.of(51482758L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.faceUpTrap())).threatensTraps(LobScripts::targetsTrapOf).destroysTargets()
                .destroysSpellTraps(ctx -> !ctx.targets().isEmpty())
                .resolve(ctx -> destroyIfValid(ctx, ctx.target(0))).build()));

        // --- Magies : ciblage divers -------------------------------------------------------
        // Monster Reborn : Target 1 monster in either GY ; Special Summon it.
        r.register(summoningSpell(83764718L, ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0,
                Targeting.exactly(1, Filters.monsterInGraveyard().and((ctx, c) -> ctx.canBeSpecialSummoned(c))),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    BattlePosition pos = ctx.choosePosition(t);                // Attaque ou Défense, au choix du joueur
                    if (ctx.specialSummon(t, ctx.controller(), pos)) ctx.setCardCounter(t, RESTORED_BY_REBORN, 1);   // Call of Darkness
                }));
        // Stop Defense : Target 1 Defense Position monster your opponent controls ; change it to Attack Position.
        r.register(spell(63102017L, Condition.ALWAYS,
                Targeting.exactly(1, Filters.defensePosition().and(Filters.controlledByOpponent())),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                }));
        // Gravedigger Ghoul : Target up to 2 monsters in your opponent's GY ; banish them.
        r.register(spell(82542267L, Condition.ALWAYS,
                Targeting.upTo(2, Filters.monsterInGraveyard().and(Filters.ownedByOpponent())),
                ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::banish)));

        // --- Magies d'Équipement (+300 ATK/DEF à un Type) ---------------------------------
        r.register(equip(46009906L, BEAST));          // Beast Fangs
        r.register(equip(91595718L, SPELLCASTER));    // Book of Secret Arts
        r.register(equip(4614116L, FIEND));           // Dark Energy
        r.register(equip(1435851L, DRAGON));          // Dragon Treasure
        r.register(equip(37820550L, THUNDER));        // Electro-Whip
        r.register(equip(98252586L, WINGED_BEAST));   // Follow Wind
        r.register(equip(77007920L, INSECT));         // Laser Cannon Armor
        r.register(equip(61854111L, WARRIOR));        // Legendary Sword
        r.register(equip(25769732L, MACHINE));        // Machine Conversion Factory
        r.register(equip(36607978L, BEAST_WARRIOR));  // Mystical Moon
        r.register(equip(77027445L, AQUA));           // Power of Kaishin
        r.register(equip(51267887L, DINOSAUR));       // Raise Body Heat
        r.register(equip(1557499L, FAIRY));           // Silver Bow and Arrow
        r.register(equip(39774685L, PLANT));          // Vile Germs
        r.register(equip(15052462L, ZOMBIE));         // Violet Crystal

        // --- Magies de Terrain (effets continus) -------------------------------------------
        r.register(field(87430998L, aura(200, INSECT, BEAST, PLANT, BEAST_WARRIOR)));                  // Forest
        r.register(field(50913601L, aura(200, DRAGON, WINGED_BEAST, THUNDER)));                         // Mountain
        r.register(field(86318356L, aura(200, WARRIOR, BEAST_WARRIOR)));                                // Sogen
        r.register(field(23424603L, aura(200, DINOSAUR, ZOMBIE, ROCK)));                                // Wasteland
        r.register(field(59197169L, aura(200, FIEND, SPELLCASTER), aura(-200, FAIRY)));                 // Yami
        r.register(field(22702055L, aura(200, FISH, SEA_SERPENT, THUNDER, AQUA), aura(-200, MACHINE, PYRO))); // Umi

        // --- Monstres FLIP -------------------------------------------------------------------
        // Man-Eater Bug — FLIP: Target 1 monster on the field ; destroy it.
        r.register(flip(54652250L, Targeting.exactly(1, Filters.monsterOnField()), ctx -> destroyIfValid(ctx, ctx.target(0))).threatensMonsters("flip", MonsterThreat.TARGETED_MONSTER));
        // Hane-Hane — FLIP: Target 1 monster on the field ; return it to the hand.
        r.register(flip(7089711L, Targeting.exactly(1, Filters.monsterOnField()), ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
        }));
        // Armed Ninja — FLIP: Target 1 Spell on the field ; destroy it (si posée : révélée, détruite seulement si Magie).
        r.register(flip(9076207L, Targeting.exactly(1, Filters.setOrFaceUpSpell()), ctx -> {
            CardInstance t = ctx.target(0);
            if (!ctx.isStillValidTarget(t)) return;
            if (!t.isFaceUp()) ctx.reveal(t);
            if (ctx.isSpellCard(t)) ctx.destroy(t);
        }));
        // Reaper of the Cards — FLIP: Target 1 Trap on the field ; destroy it (même logique de révélation).
        r.register(SimpleScript.of(33066139L, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(1, Filters.setOrFaceUpTrap())).threatensTraps(LobScripts::targetsTrapOf).destroysTargets()
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    if (!t.isFaceUp()) ctx.reveal(t);
                    if (t.data.isTrap()) ctx.destroy(t);
                }).build()));

        // --- Pièges -------------------------------------------------------------------------
        // Trap Hole : When your opponent Normal or Flip Summons 1 monster with 1000 or more ATK:
        //             Target that monster ; destroy that target.
        r.register(SimpleScript.of(4206964L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> trapHoleTarget(ctx) != null)
                .target(Targeting.exactly(1, (ctx, c) -> c == trapHoleTarget(ctx)))
                .resolve(ctx -> {       // revérifié à la résolution : toujours face recto avec 1000+ ATK
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.effectiveAtk(t) >= 1000) ctx.destroy(t);
                })
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).build()));

        // Two-Pronged Attack (texte actuel) : Target 2 monsters you control and 1 monster your opponent controls;
        // destroy them.
        r.register(SimpleScript.of(83887306L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().size() >= 2
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                .target(Targeting.exactly(3, Filters.monsterOnField()).withSetRule((ctx, chosen) ->
                        chosen.stream().filter(c -> c.controller() == ctx.controller()).count() == 2
                                && chosen.stream().filter(c -> c.controller() == ctx.opponent()).count() == 1))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::destroy))
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).build()));

        // Dragon Capture Jar : Change all face-up Dragon-Type monsters on the field to Defense Position,
        // also they cannot change their battle positions. (Piège Continu : restriction tant qu'il est face recto)
        r.register(new SimpleScript(50045299L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("jar", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.FORCED_DEFENSE, Filters.faceUpMonster().and(Filters.race(DRAGON)))
                        .build())));

        // Swords of Revealing Light : reste sur le Terrain jusqu'à la fin du 3e tour adverse ; à l'activation, si
        // l'adversaire contrôle un monstre face verso, retourne tous ses monstres face recto ; tant qu'elle est face
        // recto, les monstres adverses ne peuvent pas déclarer d'attaque.
        r.register(new SimpleScript(72302403L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).resolve(ctx -> {
                    List<CardInstance> theirs = ctx.state().player(ctx.opponent()).monsters();
                    if (theirs.stream().anyMatch(c -> !c.isFaceUp()))
                        for (CardInstance c : theirs)
                            if (!c.isFaceUp()) ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE);
                    ctx.keepOnFieldForOpponentTurns(ctx.source(), 3);
                }).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK, Filters.controlledByOpponent())
                        .build())));

        // Polymerization : Fusion Summon 1 Fusion Monster from your Extra Deck, using monsters from your hand
        // or field as Fusion Material. (choix à la résolution : le monstre Fusion, puis ses matériels)
        r.register(SimpleScript.of(24094653L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(LobScripts::canFuse)
                .resolve(ctx -> fuse(ctx, false))
                .build()));

        // Exodia the Forbidden One : If you have this card and the 4 other pieces in your hand, you win the Duel.
        r.register(SimpleScript.of(33396948L, EffectDefinition.builder("exodia", EffectType.CONTINUOUS)
                .winCondition(ctx -> {
                    if (ctx.source().zone() != ZoneType.HAND) return false;
                    java.util.Set<Long> hand = new java.util.HashSet<>();
                    for (CardInstance c : ctx.state().player(ctx.controller()).hand()) hand.add(c.data.id());
                    return hand.containsAll(EXODIA_PIECES);
                })
                .build()));
    }

    /** Right Leg, Left Leg, Right Arm, Left Arm of the Forbidden One. */
    static final List<Long> EXODIA_PIECES = List.of(8124921L, 44519536L, 70903634L, 7902349L);

    /** Monstres de la main (sauf la carte source) et du Terrain du contrôleur, utilisables comme matériels. */
    private static List<CardInstance> materialPool(EffectContext ctx) {
        List<CardInstance> pool = new java.util.ArrayList<>();
        for (CardInstance c : ctx.state().player(ctx.controller()).hand())
            if (c.data.isMonster() && c != ctx.source()) pool.add(c);
        pool.addAll(ctx.state().player(ctx.controller()).monsters());
        if (ctx.chainMaterial()) addChainMaterials(ctx, pool);
        return pool;
    }

    /** Chain Material : les monstres du Deck et du Cimetière servent aussi de Matériels. */
    public static void addChainMaterials(EffectContext ctx, List<CardInstance> pool) {
        var me = ctx.state().player(ctx.controller());
        for (var zone : List.of(me.deck(), me.graveyard())) for (CardInstance c : zone) if (c.data.isMonster() && !pool.contains(c)) pool.add(c);
    }

    private static boolean supported(EffectContext ctx, CardInstance fusion) {
        return ctx.machineFusionSupport() && fusion.data.monster().race() == com.ygocraft.engine.card.MonsterRace.MACHINE;
    }

    /** Cybernetic Fusion Support : pour une Fusion Machine, main, Terrain et Cimetière (bannis). */
    public static List<CardInstance> supportPool(EffectContext ctx, CardInstance fusion, List<CardInstance> pool) {
        if (!supported(ctx, fusion)) return pool;
        List<CardInstance> out = new java.util.ArrayList<>(pool);
        var me = ctx.state().player(ctx.controller());
        for (CardInstance c : me.hand()) if (c.data.isMonster() && c != ctx.source() && !out.contains(c)) out.add(c);
        for (CardInstance c : me.monsters()) if (!out.contains(c)) out.add(c);
        if (ctx.canBanishFromGraveyard(ctx.controller())) for (CardInstance c : me.graveyard()) if (c.data.isMonster() && !out.contains(c)) out.add(c);
        return out;
    }

    /** Les Matériels sont-ils bannis par le support ? Obligatoire s'il y en a au Cimetière, sinon au choix (« you can »). */
    public static boolean supportBanishes(EffectContext ctx, CardInstance fusion, List<CardInstance> mats) {
        return supported(ctx, fusion) && (mats.stream().anyMatch(m -> m.zone() == ZoneType.GRAVEYARD)
                || ctx.chooseOption(ctx.controller(), "ygocraft.select.fusion_support", List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0);
    }

    /**
     * Cybernetic Fusion Support ou Chain Material avec une Fusion qui impose ses Matériels (Flash Fusion, Super
     * Polymerization) : comme dans EDOPro (EFFECT_CHAIN_MATERIAL), l'effet remplace ces Matériels par ses propres cartes
     * (support : main / Terrain / Cimetière, Machine ; Chain Material : aussi le Deck), bannies.
     */
    public static List<CardInstance> supportOptions(EffectContext ctx) {
        if (!ctx.machineFusionSupport() && !ctx.chainMaterial()
                || ctx.isRuleActive(com.ygocraft.engine.effect.EffectParts.RestrictionKind.NO_FUSION_SUMMONS)) return List.of();
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(f -> f.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION && !ctx.controlsUniqueCopy(f)
                        && !f.data.text().contains("You do not use \"Polymerization\"")
                        && (cyberCan(ctx, f) || chainCan(ctx, f))).toList();
    }

    private static List<CardInstance> chainPool(EffectContext ctx) {
        List<CardInstance> pool = new java.util.ArrayList<>(ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && c != ctx.source()).toList());
        pool.addAll(ctx.state().player(ctx.controller()).monsters());
        addChainMaterials(ctx, pool);
        return pool;
    }

    private static boolean possible(EffectContext ctx, CardInstance fusion, List<CardInstance> pool) {
        return com.ygocraft.engine.summon.MaterialRules.fusionPossible(fusion.data, pool.stream().map(ctx::materialData).toList());
    }

    private static boolean cyberCan(EffectContext ctx, CardInstance f) { return supported(ctx, f) && possible(ctx, f, supportPool(ctx, f, List.of())); }

    private static boolean chainCan(EffectContext ctx, CardInstance f) { return ctx.chainMaterial() && possible(ctx, f, chainPool(ctx)); }

    private static boolean yes(EffectContext ctx, String question) {
        return ctx.chooseOption(ctx.controller(), question, List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0;
    }

    /**
     * Propose le support puis Chain Material pour la Fusion choisie (obligatoire s'il n'y a pas d'autre façon).
     * @return false : à Invoquer avec les Matériels de la carte elle-même
     */
    public static boolean fuseByEffect(EffectContext ctx, CardInstance fusion, boolean otherwisePossible) {
        boolean cyber = cyberCan(ctx, fusion), chain = chainCan(ctx, fusion);
        if (cyber && (!otherwisePossible && !chain || yes(ctx, "ygocraft.select.fusion_support"))) chain = false;
        else {
            cyber = false;
            if (chain && otherwisePossible) chain = yes(ctx, "ygocraft.select.fusion_chain");
        }
        if (!cyber && !chain) return false;
        List<CardInstance> pool = (chain ? chainPool(ctx) : supportPool(ctx, fusion, List.of())).stream()
                .filter(c -> com.ygocraft.engine.summon.MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))).toList();
        List<CardInstance> mats = selectMaterials(ctx, fusion, pool, com.ygocraft.engine.summon.MaterialRules.fusionCount(fusion.data));
        BattlePosition pos = ctx.choosePosition(fusion);
        if (ctx.fusionSummonBanishing(fusion, mats)) {
            ctx.summonedInPosition(fusion, pos);
            if (chain) chainMaterialPrice(ctx, fusion);
            else if (ctx.chainMaterial()) ctx.consumeMachineFusionSupport();      // sinon le moteur l'a déjà consommé
        }
        return true;
    }

    /** Zones d'une Fusion ordinaire (main + Terrain). */
    public static final java.util.Set<ZoneType> HAND_AND_FIELD = java.util.Set.of(ZoneType.HAND, ZoneType.MONSTER_ZONE);

    /**
     * Chain Material est au choix (« you can ») : utilisé d'office seulement si des Matériels viennent d'une zone que la carte
     * de Fusion ({@code normal}) ne permet pas, et que le support ne couvre pas.
     */
    public static boolean useChain(EffectContext ctx, CardInstance fusion, List<CardInstance> mats, java.util.Set<ZoneType> normal) {
        return ctx.chainMaterial() && (mats.stream().anyMatch(m -> !normal.contains(m.zone())
                && !(m.zone() != ZoneType.DECK && supported(ctx, fusion))) || yes(ctx, "ygocraft.select.fusion_chain"));
    }

    /** Avec Chain Material si le joueur le choisit (ou y est obligé), sinon par {@code invoke} de la carte de Fusion. */
    public static boolean chainOr(EffectContext ctx, CardInstance fusion, List<CardInstance> mats, java.util.Set<ZoneType> normal,
                                  java.util.function.Predicate<List<CardInstance>> invoke) {
        if (!useChain(ctx, fusion, mats, normal)) return invoke.test(mats);
        if (!ctx.fusionSummonBanishing(fusion, mats)) return false;
        chainMaterialPrice(ctx, fusion);
        return true;
    }

    /** Chain Material utilisé : la Fusion est détruite à l'End Phase (l'interdiction d'attaquer vient de l'activation). */
    public static void chainMaterialPrice(EffectContext ctx, CardInstance fusion) {
        int uid = fusion.uid;
        ctx.atEndPhase(c2 -> {
            CardInstance m = c2.state().card(uid);
            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) c2.destroy(m);
        });
    }

    /** « Fusion Summon …, using monsters you control as Fusion Materials, including this card » : {@code self} est un Matériel. */
    public static List<CardInstance> fusionsIncluding(EffectContext ctx, CardInstance self) {
        return fusionOptions(ctx, f -> true, true).stream().filter(f -> {
            List<CardInstance> pool = poolFor(ctx, f);
            return pool.contains(self) && completes(ctx, f, pool, List.of(self), 0, materialNumber(f), true);
        }).toList();
    }

    public static void fuseIncluding(EffectContext ctx, CardInstance self) {
        List<CardInstance> options = fusionsIncluding(ctx, self);
        if (options.isEmpty()) return;
        CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
        List<CardInstance> pool = poolFor(ctx, fusion);
        List<CardInstance> mats = new java.util.ArrayList<>(List.of(self));
        int n = materialNumber(fusion);
        while (mats.size() < n) {
            var next = pool.stream().filter(c -> !mats.contains(c)).filter(c -> {
                var with = new java.util.ArrayList<>(mats);
                with.add(c);
                return completes(ctx, fusion, pool, with, 0, n, true);
            }).toList();
            if (next.isEmpty()) return;
            mats.add(ctx.select("ygocraft.select.fusion_materials", next, 1, 1).getFirst());
        }
        BattlePosition pos = ctx.choosePosition(fusion);
        if (ctx.fusionSummonFromField(fusion, mats)) ctx.summonedInPosition(fusion, pos);
    }

    private static int materialNumber(CardInstance fusion) { return com.ygocraft.engine.summon.MaterialRules.fusionCount(fusion.data); }

    private static List<CardInstance> poolFor(EffectContext ctx, CardInstance fusion) {
        return supportPool(ctx, fusion, materialPool(ctx, true)).stream()
                .filter(c -> com.ygocraft.engine.summon.MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))).toList();
    }

    /** {@code n} Matériels : en une fois si toute combinaison convient, sinon un par un (jamais 2 « Gaia » pour Gaia + Curse). */
    public static List<CardInstance> selectMaterials(EffectContext ctx, CardInstance fusion, List<CardInstance> pool, int n) {
        if (pool.size() <= n || com.ygocraft.engine.summon.MaterialRules.openEnded(fusion.data)   // « 1+ » : le moteur complète
                || completes(ctx, fusion, pool, List.of(), 0, n, false))
            return ctx.select("ygocraft.select.fusion_materials", pool, n, n);
        List<CardInstance> chosen = new java.util.ArrayList<>();
        while (chosen.size() < n) {
            var next = pool.stream().filter(c -> !chosen.contains(c)).filter(c -> {
                var with = new java.util.ArrayList<>(chosen);
                with.add(c);
                return completes(ctx, fusion, pool, with, 0, n, true);
            }).toList();
            if (next.isEmpty()) return ctx.select("ygocraft.select.fusion_materials", pool, n, n);
            chosen.add(ctx.select("ygocraft.select.fusion_materials", next, 1, 1).getFirst());
        }
        return chosen;
    }

    /** {@code any} : une complétion de {@code chosen} est valide ; sinon : toutes le sont. */
    private static boolean completes(EffectContext ctx, CardInstance fusion, List<CardInstance> pool, List<CardInstance> chosen,
                                     int from, int n, boolean any) {
        if (chosen.size() == n)
            return com.ygocraft.engine.summon.MaterialRules.fusion(fusion.data, chosen.stream().map(ctx::materialData).toList());
        for (int i = from; i < pool.size(); i++) {
            if (chosen.contains(pool.get(i))) continue;
            var with = new java.util.ArrayList<>(chosen);
            with.add(pool.get(i));
            if (completes(ctx, fusion, pool, with, i + 1, n, any) == any) return any;
        }
        return !any;
    }

    /** Au moins une Invocation Fusion est possible avec la main et le Terrain. */
    public static boolean canFuse(EffectContext ctx) { return !fusionOptions(ctx).isEmpty(); }

    /** {@code which} limite les Monstres Fusion ; {@code fieldOnly} : « using monsters you control » (Fusion Substitute). */
    public static boolean canFuse(EffectContext ctx, java.util.function.Predicate<CardInstance> which, boolean fieldOnly) {
        return !fusionOptions(ctx, which, fieldOnly).isEmpty();
    }

    /** Invocation Fusion (Polymerization) ; {@code banish} : les Matériels sont bannis (Fusion Gate). */
    public static void fuse(EffectContext ctx, boolean banish) { fuse(ctx, banish, f -> true, false); }

    public static void fuse(EffectContext ctx, boolean banish, java.util.function.Predicate<CardInstance> which, boolean fieldOnly) {
        List<CardInstance> options = fusionOptions(ctx, which, fieldOnly);
        if (options.isEmpty()) return;
        CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
        if (!com.ygocraft.cards.duea.DueaScriptsB.borrowable(ctx, fusion).isEmpty()) {          // Prison de l'Ombre
            com.ygocraft.cards.duea.DueaScriptsB.summon(ctx, fusion, materialPool(ctx, fieldOnly), m -> chainOr(ctx, fusion, m,
                    fieldOnly ? java.util.Set.of(ZoneType.MONSTER_ZONE) : HAND_AND_FIELD, x -> banish ? ctx.fusionSummonBanishing(fusion, x)
                            : fieldOnly ? ctx.fusionSummonFromField(fusion, x) : ctx.fusionSummon(fusion, x)));
            return;
        }
        List<CardInstance> pool = supportPool(ctx, fusion, materialPool(ctx, fieldOnly)).stream()
                .filter(c -> com.ygocraft.engine.summon.MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))).toList();
        int n = com.ygocraft.engine.summon.MaterialRules.fusionCount(fusion.data);
        List<CardInstance> mats = selectMaterials(ctx, fusion, pool, n);
        BattlePosition pos = ctx.choosePosition(fusion);             // choisi avant toute modification
        // revérifie tout (matériels, zone)
        boolean chain = useChain(ctx, fusion, mats, fieldOnly ? java.util.Set.of(ZoneType.MONSTER_ZONE) : HAND_AND_FIELD);
        boolean support = !chain && supportBanishes(ctx, fusion, mats);
        if (banish || chain || support ? ctx.fusionSummonBanishing(fusion, mats)
                : fieldOnly ? ctx.fusionSummonFromField(fusion, mats) : ctx.fusionSummon(fusion, mats)) {
            ctx.summonedInPosition(fusion, pos);
            if (chain) chainMaterialPrice(ctx, fusion);
            else if (support && ctx.chainMaterial()) ctx.consumeMachineFusionSupport();   // sinon le moteur l'a déjà consommé
        }
    }

    /** Monstres Fusion de l'Extra Deck dont les matériels nommés sont tous disponibles (main + Terrain). */
    private static List<CardInstance> materialPool(EffectContext ctx, boolean fieldOnly) {
        if (!fieldOnly) return materialPool(ctx);
        return new java.util.ArrayList<>(ctx.state().player(ctx.controller()).monsters());
    }

    private static List<CardInstance> fusionOptions(EffectContext ctx) { return fusionOptions(ctx, f -> true, false); }

    private static List<CardInstance> fusionOptions(EffectContext ctx, java.util.function.Predicate<CardInstance> which, boolean fieldOnly) {
        if (ctx.isRuleActive(com.ygocraft.engine.effect.EffectParts.RestrictionKind.NO_FUSION_SUMMONS)) return List.of();   // Non-Fusion Area
        List<CardInstance> pool = materialPool(ctx, fieldOnly);
        List<CardInstance> out = new java.util.ArrayList<>();
        for (CardInstance f : ctx.state().player(ctx.controller()).extraDeck()) {
            if (f.data.monster().frame() != com.ygocraft.engine.card.MonsterFrame.FUSION || !which.test(f) || ctx.controlsUniqueCopy(f) || ctx.specialSummonBlocked(f)) continue;
            if (f.data.text().contains("You do not use \"Polymerization\"")) continue;   // Canons X-Y-Z, Armityle : jamais par une Magie
            List<CardInstance> own = new java.util.ArrayList<>(supportPool(ctx, f, pool));
            own.addAll(com.ygocraft.cards.duea.DueaScriptsB.borrowable(ctx, f));   // Prison de l'Ombre
            if (com.ygocraft.engine.summon.MaterialRules.fusionPossible(f.data, own.stream().map(ctx::materialData).toList())) out.add(f);
        }
        return out;
    }

    // =========================================================================== helpers

    /** Magie / Piège qui Invoque Spécialement à sa résolution (Royal Oppression peut l'annuler). */
    private static SimpleScript summoningSpell(long id, Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return spell(id, cond, targeting, res).specialSummons("activate");
    }

    private static SimpleScript spell(long id, Condition cond, Targeting targeting,
                                      com.ygocraft.engine.effect.EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }

    public static SimpleScript burn(long id, int amount) {
        return spell(id, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.inflictDamage(ctx.opponent(), amount))
                .inflictsDamage("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT);
    }

    public static SimpleScript heal(long id, int amount) {
        return spell(id, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.gainLifePoints(ctx.controller(), amount))
                .recoversLp("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER);
    }

    /** Équipement : cible 1 monstre face recto du Type ; s'équipe et donne +300 ATK/DEF ; détruit si le Type change. */
    private static SimpleScript equip(long id, MonsterRace race) { return equip(id, race, 300, 300); }

    public static SimpleScript equip(long id, MonsterRace race, int atk, int def) {
        return new SimpleScript(id, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.race(race))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
                }).build(), equipOnlyTo(Filters.race(race))));
    }

    /**
     * « Equip only to … » : la Carte d'Équipement est détruite (règle, sans chaîne) dès que le monstre équipé ne remplit
     * plus la condition (ex. Type changé par DNA Surgery).
     */
    public static EffectDefinition equipOnlyTo(EffectParts.CardFilter allowed) {
        return EffectDefinition.builder("equip_only", EffectType.CONTINUOUS).restriction(EffectParts.RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
            CardInstance m = ctx.equippedMonster(ctx.source());
            return m == null || allowed.test(ctx, m);
        }).build();
    }

    private static StatAura aura(int amount, MonsterRace first, MonsterRace... more) {
        return new StatAura(Filters.faceUpMonster().and(Filters.race(first, more)), amount, amount);
    }

    private static SimpleScript field(long id, StatAura... auras) {
        List<EffectDefinition> effects = new java.util.ArrayList<>();
        effects.add(EffectDefinition.builder("activate", CARD_ACTIVATION).build());
        for (int i = 0; i < auras.length; i++)
            effects.add(EffectDefinition.builder("aura" + i, EffectType.CONTINUOUS).aura(auras[i]).build());
        return new SimpleScript(id, effects);
    }

    /** Pour Fake Trap : une des cibles est un Piège contrôlé par {@code player}. */
    public static boolean targetsTrapOf(com.ygocraft.engine.effect.EffectContext ctx, int player) {
        return ctx.targets().stream().anyMatch(t -> t != null && t.controller() == player && t.data.isTrap());
    }

    private static SimpleScript flip(long id, Targeting targeting, com.ygocraft.engine.effect.EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(targeting).resolve(res).build());
    }

    private static void destroyIfValid(EffectContext ctx, CardInstance t) {
        if (ctx.isStillValidTarget(t)) ctx.destroy(t);
    }

    private static List<CardInstance> opponentFaceUpMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
    }

    /** Monstre que l'adversaire vient d'Invoquer Normalement/par Flip avec 1000+ ATK, sinon null. */
    private static CardInstance trapHoleTarget(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                    && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP)) {
                CardInstance c = ctx.state().card(s.uid());
                if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.effectiveAtk(c) >= 1000) return c;
            }
        }
        return null;
    }
}
