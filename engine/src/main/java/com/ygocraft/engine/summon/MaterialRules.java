package com.ygocraft.engine.summon;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Règles de matériels des invocations « procédurales », indépendantes de l'état du duel (Java pur, testable).
 * Les restrictions propres à une carte (« 1 monstre Dragon + … », « 2+ monstres à effet ») sont vérifiées
 * EN PLUS par son script ; ici ne figurent que les règles générales de chaque mécanique.
 */
public final class MaterialRules {
    private MaterialRules() {}

    /** « Must first be Fusion Summoned » : depuis l'Extra Deck, seule une Invocation Fusion l'amène (EDOPro : aux.fuslimit). */
    public static boolean fusionFirst(CardData m) { return m.text().contains("Must first be Fusion Summoned"); }

    /** « Cannot Special Summon Fusion, Synchro, or Xyz Monsters using this card as material, except "X" monsters » (Luster Pendulum). */
    public static boolean allowedAsMaterialFor(CardData summoned, CardData material) {
        var only = ONLY_SUMMONS.matcher(material.text());
        return !only.find() || summoned.name().contains(only.group(1));
    }

    private static final java.util.regex.Pattern ONLY_SUMMONS = java.util.regex.Pattern.compile(
            "Cannot Special Summon Fusion, Synchro, or Xyz Monsters using this card as material, except \"([^\"]+)\" monsters");

    public static boolean neverFusionMaterial(CardData m) {
        return noExtraMaterial(m) || m.text().contains("Cannot be used as Fusion Material") || m.text().contains("cannot be used as a Fusion Material");
    }

    /** « Cannot be used as a Fusion, Synchro, or Xyz Material » (Red Duston). */
    private static boolean noExtraMaterial(CardData m) { return m.text().contains("used as a Fusion, Synchro, or Xyz Material"); }

    /** « Must be Special Summoned with "Dark Fusion" » : ni Polymerization ni autre carte Fusion ({@code darkFusionSummon} seulement). */
    public static boolean darkOnly(CardData fusion) {
        return fusion.isMonster() && fusion.text().contains("Special Summoned with \"Dark Fusion\"");
    }

    private static final java.util.regex.Pattern LEVELED = java.util.regex.Pattern.compile("^\"[^\n]*\" \\+ 1 Level (\\d) or higher ([A-Z][a-z-]+) monster");

    /** Fusion : matériels nommés = exactement ces cartes (un exemplaire par ID listé). Génériques : au moins 2. */
    private static final java.util.regex.Pattern TWO_SYNCHROS_OF_ATTRIBUTE = java.util.regex.Pattern.compile("^2 ([A-Z]+) (?:([A-Z][a-z-]+)-Type )?Synchro Monsters");

    public static boolean fusion(CardData fusion, List<CardData> materials) {
        if (!isFrame(fusion, MonsterFrame.FUSION) || materials.isEmpty() || !allMonsters(materials)) return false;
        if (materials.stream().anyMatch(MaterialRules::neverFusionMaterial)) return false;
        if (materials.stream().anyMatch(m -> !allowedAsMaterialFor(fusion, m))) return false;
        if (divine(fusion)) return materials.size() == 5 && materials.stream().allMatch(MaterialRules::divineMaterial) && divineRoles(materials);
        if (fusion.text().startsWith(DRAGON_SYNCHRO_AND_WARRIOR))                            // Dragon Knight Draco-Equiste
            return materials.size() == 2 && java.util.stream.IntStream.range(0, 2).anyMatch(i -> dragonSynchro(materials.get(i))
                    && materials.get(1 - i).monster().race() == MonsterRace.WARRIOR);
        List<Long> named = fusion.monster().namedMaterials();
        var synchros = TWO_SYNCHROS_OF_ATTRIBUTE.matcher(fusion.text());      // Naturia Gaiastrio
        if (synchros.find()) return materials.size() == 2 && materials.stream().allMatch(x -> isFrame(x, MonsterFrame.SYNCHRO)
                && x.monster().attribute().name().equals(synchros.group(1))
                && (synchros.group(2) == null || x.monster().race() == MonsterRace.parse(synchros.group(2))));
        if (vanillaSynchroPair(fusion))     // Gaia Drake
            return materials.size() == 2 && java.util.stream.IntStream.range(0, 2).anyMatch(i -> named.contains(materials.get(i).id())
                    && vanillaSynchro(materials.get(1 - i)));
        if (fusion.text().startsWith("Must be Special Summoned with")) return false;        // Masked HERO : jamais par Fusion
        Roles roles = roles(fusion);
        if (roles != null) return (roles.open ? materials.size() >= 2 : materials.size() == 2)
                && java.util.stream.IntStream.range(0, materials.size()).anyMatch(i -> roles.first.test(materials.get(i))
                && java.util.stream.IntStream.range(0, materials.size()).filter(j -> j != i).allMatch(j -> roles.rest.test(materials.get(j))));
        var trio = NAMED_GROUP.matcher(fusion.text());                        // Vision HERO Trinity : « 3 "HERO" monsters »
        if (trio.find()) return materials.size() == Integer.parseInt(trio.group(1))
                && (!differentNames(fusion) || materials.stream().map(CardData::name).distinct().count() == materials.size())
                && materials.stream().allMatch(x -> inArchetype(x, trio.group(3))
                && (trio.group(2) == null || x.monster().race() == race(trio.group(2))));
        MonsterRace twin = sameNameRace(fusion);                          // Pair Cycroid
        if (twin != null) return materials.size() == 2 && materials.stream().allMatch(x -> x.monster().race() == twin)
                && materials.get(0).name().equals(materials.get(1).name());
        String pair = pairOf(fusion);
        if (pair != null) return materials.size() == 2 && materials.stream().allMatch(x -> x.name().contains(pair));
        if (fusion.text().startsWith("1 Gemini Monster + 1 Gemini Monster"))                 // Superalloy Beast Raptinus
            return materials.size() == 2 && materials.stream().allMatch(CardData::isGemini);
        if (fusion.text().startsWith(DARK_DRAGON_AND_BEAST))                  // Beast-Eyes Pendulum Dragon
            return materials.size() == 2 && java.util.stream.IntStream.range(0, 2).anyMatch(i ->
                    darkDragon(materials.get(i)) && materials.get(1 - i).monster().race() == MonsterRace.BEAST);
        var two = TWO_TYPES.matcher(fusion.text());                           // Dark Gaia, Blaze Fenix
        if (two.find()) return materials.size() == 2 && java.util.stream.IntStream.range(0, 2).anyMatch(i ->
                materials.get(i).monster().race() == race(two.group(1)) && materials.get(1 - i).monster().race() == race(two.group(2)));
        var both = archetypePair(fusion);
        if (both != null) return materials.size() == 2 && java.util.stream.IntStream.range(0, 2).anyMatch(i ->
                materials.get(i).name().contains(both.group(1)) && materials.get(1 - i).name().contains(both.group(2)));
        var heroA = archetypeAndAttribute(fusion);
        if (heroA != null) return materials.size() == 2
                && (archetypeOf(materials.get(0), heroA) && attributeOf(materials.get(1), heroA)
                || archetypeOf(materials.get(1), heroA) && attributeOf(materials.get(0), heroA));
        var group = N_OR_MORE_ARCHETYPE.matcher(fusion.text());                // Worm Zero
        if (group.find()) return materials.size() >= Integer.parseInt(group.group(1)) && materials.stream().allMatch(x -> inGroup(group, x));
        int only = onlyCount(fusion);
        if (only > 0) return materials.size() == only && materials.stream().allMatch(x -> x.monster().race() == onlyRace(fusion));
        MonsterRace typed = synchroPairRace(fusion);
        if (typed != null) return materials.size() == 2 && materials.stream().allMatch(x -> x.monster().race() == typed)
                && materials.stream().anyMatch(x -> x.monster().frame() == MonsterFrame.SYNCHRO);
        if (twoNormals(fusion)) return materials.size() == 2 && materials.stream().allMatch(CardData::isNormalMonster);   // First of the Dragons
        var typed2 = leveledNormals(fusion);
        if (typed2 != null) return materials.size() == 2 && java.util.stream.IntStream.range(0, 2).anyMatch(i ->
                leveledNormal(typed2, materials.get(i)) && otherNormal(typed2, materials.get(1 - i)));
        if (named.isEmpty()) return materials.size() >= Math.max(2, fusion.monster().materialCount());
        int arch = archetypeCount(fusion);
        if (arch > 0) {
            if (openEnded(fusion) ? materials.size() < named.size() + arch : materials.size() != named.size() + arch) return false;
            List<CardData> rest = new ArrayList<>(materials);
            for (long id : named) {
                CardData x = rest.stream().filter(c -> c.id() == id).findFirst().orElse(null);
                if (x == null) return false;
                rest.remove(x);
            }
            return rest.stream().allMatch(c -> ofArchetype(fusion, c));
        }
        var leveled = LEVELED.matcher(fusion.text());
        if (leveled.find()) {                                       // Malicious Fiend : 1 nommé + 1 Démon de Niveau 6 ou plus
            if (materials.size() != named.size() + 1) return false;
            for (int i = 0; i < materials.size(); i++) {
                MonsterData g = materials.get(i).monster();
                if (g.race() != race(leveled.group(2)) || g.level() < Integer.parseInt(leveled.group(1))) continue;
                List<CardData> others = new ArrayList<>(materials);
                others.remove(i);
                if (namedFusion(fusion, named, others, true)) return true;
            }
            return false;
        }
        MonsterRace any = genericRace(fusion);
        if (any == null) return namedFusion(fusion, named, materials, false);
        if (openEnded(fusion)) {                                    // 1 matériel nommé (ou substitut), tous les autres du Type
            for (CardData x : materials) {
                List<CardData> others = new ArrayList<>(materials);
                others.remove(x);
                if (!others.isEmpty() && namedFusion(fusion, named, List.of(x), true) && others.stream().allMatch(o -> o.monster().race() == any)) return true;
            }
            return false;
        }
        for (int i = 0; i < materials.size(); i++) {               // le matériel générique : chaque monstre du Type est essayé
            if (materials.get(i).monster().race() != any) continue;
            List<CardData> others = new ArrayList<>(materials);
            others.remove(i);
            if (namedFusion(fusion, named, others, true)) return true;
        }
        return false;
    }

    // Elemental HERO Divine Neos : 5 monstres « Neos / Neo Space / Neo-Spacian / HERO », dont 1 de chacune des 3 familles.
    private static boolean divine(CardData fusion) { return fusion.text().startsWith("Must be Fusion Summoned using any 5 \"Neos\""); }

    private static boolean neos(CardData m) { return m.name().contains("Neos") || m.name().contains("Neo Space"); }

    public static boolean divineMaterial(CardData m) {
        return m.isMonster() && (neos(m) || m.name().contains("Neo-Spacian") || m.name().contains("HERO"));
    }

    /** 3 cartes distinctes : Neos (ou Neo Space), Neo-Spacian, HERO. */
    private static boolean divineRoles(List<CardData> cards) {
        for (int a = 0; a < cards.size(); a++)
            for (int b = 0; b < cards.size(); b++)
                for (int c = 0; c < cards.size(); c++)
                    if (a != b && b != c && a != c && neos(cards.get(a)) && cards.get(b).name().contains("Neo-Spacian")
                            && cards.get(c).name().contains("HERO")) return true;
        return false;
    }

    private static final java.util.regex.Pattern TWO_OF = java.util.regex.Pattern.compile("^(?:1 \"([^\"]+)\" monster \\+ 1 \"\\1\" monster|2 \"([^\"]+)\" monsters)");

    /** « 1 "Ojama" monster + 1 "Ojama" monster » (Ojama Knight), « 2 "Gladiator Beast" monsters » (Essedarii) : deux monstres de l'archétype, sinon {@code null}. */
    private static final java.util.regex.Pattern NAMED_GROUP = java.util.regex.Pattern.compile("^([3-9]) (?:([A-Z][a-z-]+)-Type )?\"([^\"]+)\" monsters(?![^\\r\\n]* \\+)");

    /** « 3 "X" monsters with different names » (Dante, Pilgrim of the Burning Abyss). */
    private static boolean differentNames(CardData fusion) {
        int line = fusion.text().indexOf('\n');
        return fusion.text().substring(0, line < 0 ? fusion.text().length() : line).contains("with different names");
    }

    private static String pairOf(CardData fusion) {
        var m = TWO_OF.matcher(fusion.text());
        return fusion.monster().namedMaterials().isEmpty() && m.find() ? m.group(1) != null ? m.group(1) : m.group(2) : null;
    }

    /** « 1 "A" monster + 1 "B" monster » (deux archétypes différents : Ritual Beast Ulti-) ; {@code null} sinon. */
    private static java.util.regex.MatchResult archetypePair(CardData fusion) {
        var m = ARCH_PAIR.matcher(fusion.text());
        return m.find() && !m.group(1).equals(m.group(2)) ? m.toMatchResult() : null;
    }

    private static final java.util.regex.Pattern ARCH_PAIR = java.util.regex.Pattern.compile("^1 \"([^\"]+)\" monster \\+ 1 \"([^\"]+)\" monster");

    private static final java.util.regex.Pattern ARCH_ATTR = java.util.regex.Pattern.compile("^1 \"([^\"]+)\" monster \\+ 1 ([A-Z]+|[A-Z][a-z-]+(?=-Type))(?:-Type)? monster");

    /** « 1 "Elemental HERO" monster + 1 EARTH monster » (Elemental HERO Gaia) : (archétype, Attribut ou Type : Gem-Knight Citrine), sinon {@code null}. */
    private static java.util.regex.MatchResult archetypeAndAttribute(CardData fusion) {
        var m = ARCH_ATTR.matcher(fusion.text());
        return fusion.monster().namedMaterials().isEmpty() && m.find() ? m.toMatchResult() : null;
    }

    private static boolean archetypeOf(CardData m, java.util.regex.MatchResult r) { return m.name().contains(r.group(1)); }

    /** Marque posée par le moteur sur le Noyau des Marionnettes de l'Ombre Invoqué en monstre : vaut l'Attribut demandé. */
    public static final String ANY_ATTRIBUTE = "Stands for any Attribute on a Shaddoll Fusion.";

    private static boolean attributeOf(CardData m, java.util.regex.MatchResult r) { return r.group(1).equals("Shaddoll") && m.text().contains(ANY_ATTRIBUTE) || m.monster().attribute().name().equals(r.group(2)) || m.monster().race() == race(r.group(2)); }

    private static final java.util.regex.Pattern N_OR_MORE_ARCHETYPE =
            java.util.regex.Pattern.compile("^(\\d)(?: or more|\\+) (?:([A-Z][a-z-]+?)-Type )?\"([^\"]+)\" monsters");

    private static boolean inGroup(java.util.regex.MatchResult group, CardData m) {
        return (group.group(2) == null || m.monster().race() == race(group.group(2))) && inArchetype(m, group.group(3));
    }

    private static final java.util.regex.Pattern ONLY = java.util.regex.Pattern.compile("^(\\d) ([A-Z][a-z-]+) monsters\\b");

    /** « 5 Dragon monsters » (Five-Headed Dragon) : nombre de matériels d'un même Type, sans matériel nommé ; 0 sinon. */
    private static int onlyCount(CardData fusion) {
        var m = ONLY.matcher(fusion.text());
        return fusion.monster().namedMaterials().isEmpty() && m.find() && race(m.group(2)) != null ? Integer.parseInt(m.group(1)) : 0;
    }

    private static MonsterRace onlyRace(CardData fusion) {
        var m = ONLY.matcher(fusion.text());
        return m.find() ? race(m.group(2)) : null;
    }

    /** Nom anglais du Type (« winged-beast », casse ignorée) → Type ; lu à chaque essai de matériels. */
    private static final java.util.Map<String, MonsterRace> RACES = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    static { for (MonsterRace r : MonsterRace.values()) RACES.put(r.name().replace('_', '-'), r); }

    private static final java.util.regex.Pattern SAME_NAME = java.util.regex.Pattern.compile("^2 (\\S+?)-Type monsters with the same name");

    private static MonsterRace sameNameRace(CardData fusion) {
        var m = SAME_NAME.matcher(fusion.text());
        return m.find() ? race(m.group(1)) : null;
    }

    private static MonsterRace race(String word) { return word == null ? null : RACES.get(word.replace(' ', '-')); }

    private static final java.util.regex.Pattern GENERIC = java.util.regex.Pattern.compile("^(?:1 )?\"[^\n]*\" \\+ 1(?: ([A-Za-z -]+?)(?:-Type)? monster(?!s)|\\+ ([A-Za-z -]+?) monsters)");

    /** « "X" + 1 &lt;Type&gt;-Type monster » (UFOroid Fighter) : Type du matériel générique en plus des nommés, sinon {@code null}. */
    private static MonsterRace genericRace(CardData fusion) {
        var m = GENERIC.matcher(fusion.text());
        return m.find() ? MonsterRace.parse(m.group(1) != null ? m.group(1) : m.group(2)) : null;
    }

    private static final java.util.regex.Pattern ARCHETYPE = java.util.regex.Pattern.compile("^(?:\"[^\"\n]+\" \\+ )+(\\d)( or more)? \"([^\"]+)\" monsters?\\b");

    /** « "X" + 2 "Ancient Gear" monsters » : nombre de matériels d'archétype en plus des nommés, 0 sinon. */
    /** Nom qui contient {@code x}, ou « always treated as a(n) "x" card » (Edge Imp Frightfuloid). */
    /** 2 rôles de Matériels décrits en toutes lettres : {@code first} + 1 (ou « 1+ » : {@code open}) {@code rest}. */
    private record Roles(java.util.function.Predicate<CardData> first, java.util.function.Predicate<CardData> rest, boolean open) {}

    private static Roles roles(CardData fusion) {
        String text = fusion.text();
        if (text.startsWith("1 Synchro or Xyz Monster + 1 Synchro or Xyz Monster")) {          // Elder Entity Norden
            java.util.function.Predicate<CardData> p = m -> isFrame(m, MonsterFrame.SYNCHRO) || m.monster().isXyz();
            return new Roles(p, p, false);
        }
        if (text.startsWith("1 \"Dracoslayer\" Pendulum Monster + 1 Pendulum Monster"))       // Dinoster Power
            return new Roles(m -> inArchetype(m, "Dracoslayer") && m.monster().isPendulum(), m -> m.monster().isPendulum(), false);
        if (text.startsWith("1 \"Odd-Eyes\" monster + 1 Pendulum Monster"))                    // Odd-Eyes Vortex Dragon
            return new Roles(m -> inArchetype(m, "Odd-Eyes"), m -> m.monster().isPendulum(), false);
        if (text.startsWith("1 \"Frightfur\" Fusion Monster + 1+ \"Fluffal\" and/or \"Edge Imp\" monsters"))   // Frightfur Sabre-Tooth
            return new Roles(m -> isFrame(m, MonsterFrame.FUSION) && inArchetype(m, "Frightfur"),
                    m -> inArchetype(m, "Fluffal") || inArchetype(m, "Edge Imp"), true);
        return null;
    }

    private static boolean inArchetype(CardData m, String x) {
        return m.name().contains(x) || m.text().contains("always treated as a \"" + x + "\" card")
                || m.text().contains("always treated as an \"" + x + "\" card");
    }

    private static int archetypeCount(CardData fusion) {
        var m = ARCHETYPE.matcher(fusion.text());
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private static boolean ofArchetype(CardData fusion, CardData m) {
        var x = ARCHETYPE.matcher(fusion.text());
        return !fusion.monster().namedMaterials().isEmpty() && x.find() && m.isMonster()
                && inArchetype(m, x.group(3));
    }

    /** « "X" + 1+ &lt;Type&gt; monsters » (Chimeratech Overdragon) : autant de matériels génériques que voulu. */
    public static boolean openEnded(CardData fusion) {
        Roles roles = roles(fusion);
        if (roles != null) return roles.open;
        if (N_OR_MORE_ARCHETYPE.matcher(fusion.text()).find()) return true;
        var arch = ARCHETYPE.matcher(fusion.text());                        // « "X" + 1 or more "Y" monsters » (Frightfur Wolf)
        if (arch.find() && arch.group(2) != null) return true;
        var m = GENERIC.matcher(fusion.text());
        return m.find() && m.group(2) != null;
    }

    /** {@code m} peut s'ajouter aux matériels d'une Fusion {@link #openEnded}. */
    public static boolean extraMaterial(CardData fusion, CardData m) {
        Roles roles = roles(fusion);
        if (roles != null) return roles.open && m.isMonster() && roles.rest.test(m);
        var group = N_OR_MORE_ARCHETYPE.matcher(fusion.text());
        if (group.find()) return m.isMonster() && inGroup(group, m);
        return openEnded(fusion) && m.isMonster() && (m.monster().race() == genericRace(fusion) || ofArchetype(fusion, m));
    }

    /** « 1 Level N "X" Normal Monster + 1 "Y" Normal Monster » (Archfiend Black Skull Dragon). */
    private static final java.util.regex.Pattern LEVELED_NORMALS =
            java.util.regex.Pattern.compile("^1 Level (\\d+) \"([^\"]+)\" Normal Monster \\+ 1 \"([^\"]+)\" Normal Monster");

    private static java.util.regex.MatchResult leveledNormals(CardData fusion) {
        var m = LEVELED_NORMALS.matcher(fusion.text());
        return m.find() ? m.toMatchResult() : null;
    }

    private static boolean leveledNormal(java.util.regex.MatchResult t, CardData m) {
        return m.isNormalMonster() && m.monster().level() == Integer.parseInt(t.group(1)) && inArchetype(m, t.group(2));
    }

    private static boolean otherNormal(java.util.regex.MatchResult t, CardData m) { return m.isNormalMonster() && inArchetype(m, t.group(3)); }

    private static boolean twoNormals(CardData fusion) { return fusion.text().startsWith("2 Normal Monsters"); }

    /** « 1 X-Type Synchro Monster + 1 X-Type monster » (Ultimate Axon Kicker). */
    private static final java.util.regex.Pattern TYPED_PAIR = java.util.regex.Pattern.compile("^1 ([A-Za-z-]+)-Type Synchro Monster \\+ 1 \\1-Type monster");

    private static MonsterRace synchroPairRace(CardData fusion) {
        var m = TYPED_PAIR.matcher(fusion.text());
        return m.find() ? race(m.group(1)) : null;
    }

    /** Nombre exact de matériels d'une Fusion à matériels nommés (le générique compris) ; le minimum si {@link #openEnded}. */
    public static int fusionCount(CardData fusion) {
        if (roles(fusion) != null) return 2;
        var group = N_OR_MORE_ARCHETYPE.matcher(fusion.text());
        if (group.find()) return Integer.parseInt(group.group(1));
        if (divine(fusion)) return 5;
        if (archetypePair(fusion) != null || sameNameRace(fusion) != null || pairOf(fusion) != null || archetypeAndAttribute(fusion) != null || fusion.text().startsWith(DRAGON_SYNCHRO_AND_WARRIOR)
                || synchroPairRace(fusion) != null || vanillaSynchroPair(fusion) || fusion.text().startsWith(DARK_DRAGON_AND_BEAST) || TWO_SYNCHROS_OF_ATTRIBUTE.matcher(fusion.text()).find()) return 2;
        if (onlyCount(fusion) > 0) return onlyCount(fusion);
        var trio = NAMED_GROUP.matcher(fusion.text());
        if (trio.find()) return Integer.parseInt(trio.group(1));
        if (genericPair(fusion) || twoNormals(fusion) || leveledNormals(fusion) != null) return 2;
        return fusion.monster().namedMaterials().size() + archetypeCount(fusion) + (genericRace(fusion) != null || LEVELED.matcher(fusion.text()).find() ? 1 : 0);
    }

    /** {@code m} peut servir de matériel (nommé, substitut ou générique) pour cette Fusion. */
    public static boolean fusionMaterial(CardData fusion, CardData m) {
        if (neverFusionMaterial(m) || !allowedAsMaterialFor(fusion, m)) return false;
        Roles roles = roles(fusion);
        if (roles != null) return m.isMonster() && (roles.first.test(m) || roles.rest.test(m));
        if (divine(fusion)) return divineMaterial(m);
        var group = N_OR_MORE_ARCHETYPE.matcher(fusion.text());
        if (group.find()) return m.isMonster() && inGroup(group, m);
        if (fusion.text().startsWith(DRAGON_SYNCHRO_AND_WARRIOR)) return m.isMonster() && (dragonSynchro(m) || m.monster().race() == MonsterRace.WARRIOR);
        if (fusion.text().startsWith(DARK_DRAGON_AND_BEAST)) return m.isMonster() && (darkDragon(m) || m.monster().race() == MonsterRace.BEAST);
        if (sameNameRace(fusion) != null) return m.isMonster() && m.monster().race() == sameNameRace(fusion);
        if (pairOf(fusion) != null) return m.isMonster() && m.name().contains(pairOf(fusion));
        var trio = NAMED_GROUP.matcher(fusion.text());
        if (trio.find()) return m.isMonster() && inArchetype(m, trio.group(3))
                && (trio.group(2) == null || m.monster().race() == race(trio.group(2)));
        if (vanillaSynchroPair(fusion)) return fusion.monster().namedMaterials().contains(m.id()) || vanillaSynchro(m);
        var both = archetypePair(fusion);
        if (both != null) return m.isMonster() && (m.name().contains(both.group(1)) || m.name().contains(both.group(2)));
        var heroA = archetypeAndAttribute(fusion);
        if (heroA != null) return m.isMonster() && (archetypeOf(m, heroA) || attributeOf(m, heroA));
        if (onlyCount(fusion) > 0) return m.isMonster() && m.monster().race() == onlyRace(fusion);
        if (synchroPairRace(fusion) != null) return m.isMonster() && m.monster().race() == synchroPairRace(fusion);
        if (twoNormals(fusion)) return m.isNormalMonster();
        var typed2 = leveledNormals(fusion);
        if (typed2 != null) return leveledNormal(typed2, m) || otherNormal(typed2, m);
        if (genericPair(fusion)) return m.isMonster() && (fusion.text().startsWith("1 Gemini") ? m.isGemini()
                : typeOfPair(fusion, m));
        var leveled = LEVELED.matcher(fusion.text());
        if (leveled.find() && m.isMonster() && m.monster().race() == race(leveled.group(2)) && m.monster().level() >= Integer.parseInt(leveled.group(1))) return true;
        return m.isMonster() && (fusion.monster().namedMaterials().contains(m.id()) || substitute(m, fusion) || m.monster().race() == genericRace(fusion)
                || ofArchetype(fusion, m));
    }

    private static boolean namedFusion(CardData fusion, List<Long> named, List<CardData> materials, boolean generic) {
        // « substitute for any 1 Fusion Material » (King of the Swamp) : remplace n'importe quel nom, les autres matériels restent exacts
        java.util.List<Long> need = new ArrayList<>(fusion.monster().namedMaterials());
        int substitutes = 0, real = 0;
        for (CardData m : materials) {
            if (substitute(m, fusion)) substitutes++;
            else if (need.remove(Long.valueOf(m.id()))) real++;
            else return false;
        }
        return need.size() == substitutes && (substitutes == 0 || real > 0 || generic);
    }

    /** Ce monstre peut remplacer 1 Matériel Fusion nommé (texte « substitute for any 1 Fusion Material »). */
    public static boolean substitute(CardData m) {
        return m.isMonster() && (m.text().contains("substitute for any 1 Fusion Material")
                || m.text().contains("substitute this card for any 1 Fusion Material"));   // Hex-Sealed Fusion
    }

    /** « can only be conducted / done with the above Fusion Material Monsters » : aucun substitut (Cyber End Dragon, D.3.S. Frog). */
    private static boolean exactMaterials(CardData fusion) { return fusion.text().contains("with the above Fusion Material"); }
    /** … et {@code fusion} l'accepte. */
    public static boolean substitute(CardData m, CardData fusion) { return substitute(m) && !exactMaterials(fusion); }

    /** « 1 Gemini Monster + 1 Gemini Monster », « 1 Fiend-Type monster + 1 Rock-Type monster » : deux monstres génériques. */
    private static boolean genericPair(CardData fusion) {
        return fusion.text().startsWith("1 Gemini Monster + 1 Gemini Monster") || TWO_TYPES.matcher(fusion.text()).find();
    }

    private static final java.util.regex.Pattern TWO_TYPES =
            java.util.regex.Pattern.compile("^1 ([A-Za-z-]+?)(?:-Type)? monster \\+ 1 ([A-Za-z-]+?)(?:-Type)? monster[ \\t]*(?=\\r|\\n|$)");

    private static boolean typeOfPair(CardData fusion, CardData m) {
        var two = TWO_TYPES.matcher(fusion.text());
        return two.find() && (m.monster().race() == race(two.group(1)) || m.monster().race() == race(two.group(2)));
    }

    /** Les cartes {@code available} (main + Terrain) suffisent-elles à Invoquer ce monstre Fusion (substituts compris) ? */
    public static boolean fusionPossible(CardData fusion, List<CardData> available) {
        if (!isFrame(fusion, MonsterFrame.FUSION) || darkOnly(fusion) || fusion.text().startsWith("Must be Special Summoned with")) return false;
        available = available.stream().filter(c -> !neverFusionMaterial(c)).toList();
        if (roles(fusion) != null) {
            for (int i = 0; i < available.size(); i++)
                for (int j = 0; j < available.size(); j++)
                    if (i != j && fusion(fusion, List.of(available.get(i), available.get(j)))) return true;
            return false;
        }
        var group = N_OR_MORE_ARCHETYPE.matcher(fusion.text());
        if (group.find()) return available.stream().filter(c -> fusionMaterial(fusion, c)).count() >= Integer.parseInt(group.group(1));
        if (divine(fusion)) {
            List<CardData> pool = available.stream().filter(MaterialRules::divineMaterial).toList();
            return pool.size() >= 5 && divineRoles(pool);
        }
        if (sameNameRace(fusion) != null) {                              // 2 exemplaires : mêmes données, comparés par position
            for (int i = 0; i < available.size(); i++)
                for (int j = i + 1; j < available.size(); j++)
                    if (fusion(fusion, List.of(available.get(i), available.get(j)))) return true;
            return false;
        }
        if (archetypeAndAttribute(fusion) != null || vanillaSynchroPair(fusion) || fusion.text().startsWith(DRAGON_SYNCHRO_AND_WARRIOR)
                || fusion.text().startsWith(DARK_DRAGON_AND_BEAST)) {
            for (CardData a : available) for (CardData b : available) if (a != b && fusion(fusion, List.of(a, b))) return true;
            return false;
        }
        if (pairOf(fusion) != null) return available.stream().filter(c -> fusionMaterial(fusion, c)).count() >= 2;
        var trio = NAMED_GROUP.matcher(fusion.text());
        if (trio.find()) return available.stream().filter(c -> fusionMaterial(fusion, c)).map(CardData::name)
                .collect(java.util.stream.Collectors.toCollection(differentNames(fusion) ? java.util.HashSet::new : ArrayList::new))
                .size() >= Integer.parseInt(trio.group(1));
        if (onlyCount(fusion) > 0) return available.stream().filter(c -> fusionMaterial(fusion, c)).count() >= onlyCount(fusion);
        if (twoNormals(fusion)) return available.stream().filter(CardData::isNormalMonster).count() >= 2;
        List<Long> need = new ArrayList<>(fusion.monster().namedMaterials());
        if (genericPair(fusion) || synchroPairRace(fusion) != null || leveledNormals(fusion) != null) {
            for (CardData a : available) for (CardData b : available) if (a != b && fusion(fusion, List.of(a, b))) return true;
            return false;
        }
        if (need.isEmpty()) return false;
        if (archetypeCount(fusion) > 0) {
            List<CardData> rest = new ArrayList<>(available);
            for (long id : need) if (!rest.removeIf(new java.util.function.Predicate<CardData>() {
                private boolean done;
                public boolean test(CardData c) { boolean hit = !done && c.id() == id; done |= hit; return hit; }
            })) return false;
            return rest.stream().filter(c -> ofArchetype(fusion, c)).count() >= archetypeCount(fusion);
        }
        if (genericRace(fusion) != null) {                         // 1 matériel nommé (ou substitut) + 1 autre monstre du Type
            for (CardData a : available) for (CardData b : available) if (a != b && fusion(fusion, List.of(a, b))) return true;
            return false;
        }
        int spare = 0;
        for (CardData c : available) if (!need.remove(Long.valueOf(c.id())) && substitute(c, fusion)) spare++;
        return need.size() <= spare && need.size() < fusion.monster().namedMaterials().size();
    }

    /**
     * Rituel : total des Niveaux des monstres sacrifiés ≥ Niveau du monstre Rituel (ou = si {@code exact}),
     * et aucun sacrifice superflu (on ne peut pas sacrifier un monstre dont on n'a pas besoin pour atteindre le total).
     */
    /** Nekroz of Sophia : 3 monstres que vous contrôlez de Types différents, sans Niveaux à additionner. */
    public static boolean ritualThreeTypes(CardData ritual) { return ritual.text().contains("by using 3 monsters you control with different Types"); }

    public static boolean ritual(CardData ritual, List<CardData> tributes, boolean exact) {
        if (!isFrame(ritual, MonsterFrame.RITUAL) || !allMonsters(tributes)) return false;
        return ritual(ritual, tributes, exact, ritual.monster().level(), tributes.stream().map(t -> t.monster().level()).toList());
    }

    /** Même règle avec les Niveaux actuels du Rituel ({@code need}) et des Sacrifices ({@code levels}) : A Legendary Ocean, Cost Down. */
    public static boolean ritual(CardData ritual, List<CardData> tributes, boolean exact, int need, List<Integer> levels) {
        for (int i = 0; i < tributes.size(); i++) if (ritualForbids(ritual, tributes.get(i), levels.get(i))) return false;
        if (!isFrame(ritual, MonsterFrame.RITUAL) || tributes.isEmpty() || !allMonsters(tributes)) return false;
        if (tributes.stream().anyMatch(t -> !t.monster().hasLevel())) return false;
        int sum = levels.stream().mapToInt(Integer::intValue).sum();
        if (exact ? sum != need : sum < need) return false;
        for (int l : levels) if (sum - l >= need) return false;   // superflu
        return true;
    }

    private static final java.util.regex.Pattern RITUAL_WITHOUT = java.util.regex.Pattern.compile(
            "Ritual Summoned,? without using (?:any Level (\\d+) monsters|\"([^\"]+)\")");

    /** « Must be Ritual Summoned, without using any Level 7 monsters / without using "Nekroz of Brionac" » ({@code level} actuel). */
    public static boolean ritualForbids(CardData ritual, CardData tribute, int level) {
        var m = RITUAL_WITHOUT.matcher(ritual.text());
        return m.find() && (m.group(1) != null ? level == Integer.parseInt(m.group(1)) : tribute.name().equals(m.group(2)));
    }

    private static final java.util.regex.Pattern ONE_TUNER_AND_NAMED = java.util.regex.Pattern.compile("1 Tuner \\+ \"([^\"]+)\"");
    private static final java.util.regex.Pattern TWO_TUNERS = java.util.regex.Pattern.compile("^2 Tuners \\+ \"([^\"]+)\"");
    private static final java.util.regex.Pattern TWO_TUNERS_TYPED =
            java.util.regex.Pattern.compile("^2 Tuners \\+ 1 non-Tuner ([A-Z]+) ([A-Za-z]+) Synchro Monster");
    private static final java.util.regex.Pattern TWO_TUNERS_FAMILY = java.util.regex.Pattern.compile("^2 Tuners \\+ 1 non-Tuner \"([^\"]+)\" monster");
    private static final java.util.regex.Pattern SYNCHRO_TUNER = java.util.regex.Pattern.compile("^1 Tuner Synchro Monster \\+ \"([^\"]+)\"");
    private static final String DRAGON_SYNCHRO_AND_WARRIOR = "1 Dragon-Type Synchro Monster + 1 Warrior-Type monster";

    private static final String NAMED_AND_VANILLA_SYNCHRO = "+ 1 non-Effect Synchro Monster";

    private static final String DARK_DRAGON_AND_BEAST = "1 DARK Dragon-Type monster + 1 Beast-Type monster";
    private static boolean darkDragon(CardData m) {
        return m.monster().race() == MonsterRace.DRAGON && m.monster().attribute() == com.ygocraft.engine.card.Attribute.DARK;
    }
    private static boolean vanillaSynchroPair(CardData fusion) { return fusion.text().lines().findFirst().orElse("").endsWith(NAMED_AND_VANILLA_SYNCHRO); }

    private static boolean vanillaSynchro(CardData m) { return isFrame(m, MonsterFrame.SYNCHRO) && !m.needsScript(); }

    private static boolean dragonSynchro(CardData m) { return isFrame(m, MonsterFrame.SYNCHRO) && m.monster().race() == MonsterRace.DRAGON; }

    /** Synchro : exactement 1 Syntoniseur + au moins 1 non-Syntoniseur, somme des Niveaux = Niveau du Synchro. */
    public static boolean synchro(CardData synchro, List<CardData> materials) {
        return synchro(synchro, materials, materials.stream().map(m -> m.isMonster() ? m.monster().level() : 0).toList());
    }

    private static final java.util.regex.Pattern TYPED_SYNCHRO =
            java.util.regex.Pattern.compile("^1(?: ([A-Za-z-]+?)(?:-Type)?)? Tuner \\+ (?:1|2)(?: or more|\\+| (?=non-Tuner))(?: ?non-Tuner)?(?: ((?:Winged )?[A-Za-z-]+?))?(?:-Type)? [Mm]onsters?");

    private static final java.util.regex.Pattern ATTRIBUTE_NON_TUNERS =          // « 1 Tuner + 1 or more EARTH monsters » (Gottoms)
            java.util.regex.Pattern.compile("^1 (?:\"[^\"]+\" )?Tuner \\+ 1(?: or more|\\+)(?: non-Tuner)? (EARTH|WATER|FIRE|WIND|LIGHT|DARK) monsters");
    private static final java.util.regex.Pattern ONE_NON_TUNER = java.util.regex.Pattern.compile("^1 Tuner \\+ 1 Level (\\d) non-Tuner monster");

    /** « "X" + 1 non-Tuner "Y" monster » (Malefic Paradox Dragon). */
    private static final java.util.regex.Pattern NAMED_PLUS_ONE_FAMILY =
            java.util.regex.Pattern.compile("^\"([^\"]+)\" \\+ 1 non-Tuner \"([^\"]+)\" monster");
    /** « … + 1 non-Tuner … » : exactement 1 non-Syntoniseur (Frozen Fitzgerald). */
    private static final java.util.regex.Pattern EXACTLY_ONE_NON_TUNER = java.util.regex.Pattern.compile("^1 [A-Z]+ Tuner \\+ 1 non-Tuner ");

    private static final java.util.regex.Pattern ARCHETYPE_NON_TUNERS =
            java.util.regex.Pattern.compile("^(?:\"[^\"]+\"|1 Tuner) \\+ \\d(?: or more|\\+) non-Tuner \"([^\"]+)\" monsters");

    private static final java.util.regex.Pattern ARCHETYPE_TUNER = java.util.regex.Pattern.compile("^1 \"([^\"]+)\" Tuner ");

    private static final java.util.regex.Pattern NAMED_TUNER = java.util.regex.Pattern.compile("^\"([^\"]+)\" \\+ (\\d)(?: or more|\\+) non-Tuner");

    private static final java.util.regex.Pattern TYPED_TUNER_NAMED_OTHERS =
            java.util.regex.Pattern.compile("^1 ([A-Za-z-]+?)(?:-Type)? Tuner \\+ \\d(?: or more|\\+) non-Tuner \"([^\"]+)\" monsters");
    private static final java.util.regex.Pattern NAMED_NON_TUNERS =
            java.util.regex.Pattern.compile("^(?:1 )?\"[^\"]+\"(?: Tuner)? \\+ \\d(?: or more|\\+) non-Tuner ([A-Za-z-]+?)(?:-Type)? monsters");

    /** « … + 2 or more non-Tuner … » : au moins 2 non-Syntoniseurs (Mist Wurm, Silverwind). */
    private static final java.util.regex.Pattern MIN_NON_TUNERS = java.util.regex.Pattern.compile("^[^\n]*? \\+ (\\d)(?: or more|\\+) ");
    /** « "X" + "Y" + 1 non-Tuner monster » (Majestic Star Dragon) : Syntoniseur X, Y nommé et exactement 1 autre. */
    private static final java.util.regex.Pattern TWO_NAMED =
            java.util.regex.Pattern.compile("^\"([^\"]+)\" \\+ \"([^\"]+)\" \\+ 1 non-Tuner monster");
    /** « substitute this card for any 1 "Nordic" Tuner » (Vanadis). */
    private static final String NORDIC_WILD = "substitute this card for any 1 \"Nordic\" Tuner";

    /** « substitute this card for any 1 "Synchron" Tuner » (Quickdraw Synchron). */
    private static final String SYNCHRON_WILD = "substitute this card for any 1 \"Synchron\" Tuner";

    private static final java.util.regex.Pattern OTHERS_ARE =
            java.util.regex.Pattern.compile("The other Synchro Material Monster\\(s\\) are \"([^\"]+)\" monsters in your hand or on your side");
    private static final java.util.regex.Pattern ONLY_FOR_TYPE =
            java.util.regex.Pattern.compile("[Cc]annot be used as (?:a )?Synchro Material(?: Monster)?, except for the Synchro Summon of an? ([A-Za-z-]+?)(?:-Type)? monster");
    private static final java.util.regex.Pattern ONLY_FOR_ARCHETYPE =
            java.util.regex.Pattern.compile("except for the Synchro Summon of an? \"([^\"]+)\" (?:Synchro )?[Mm]onster");
    private static final java.util.regex.Pattern NAMED_PAIR =              // « "Majestic Dragon" + "Stardust Dragon" + 1 non-Tuner »
            java.util.regex.Pattern.compile("^\"([^\"]+)\" \\+ \"([^\"]+)\" \\+ 1 non-Tuner monster");
    private static final java.util.regex.Pattern OTHERS_NOT_LEVEL =
            java.util.regex.Pattern.compile("The other Synchro Material\\(s\\) cannot be Level (\\d+)");

    /** Même règle avec les Niveaux actuels des matériels ; « "Junk Synchron" + 1 or more non-Tuner monsters » : Syntoniseur nommé. */
    public static boolean synchro(CardData synchro, List<CardData> materials, List<Integer> levels) {
        return synchro(synchro, materials, levels, materials.stream().map(m -> m.isMonster() && m.monster().isTuner()).toList());
    }

    /** {@code tuning} : matériels traités comme Syntoniseurs (Lightwave Tuning compris). */
    public static boolean synchro(CardData synchro, List<CardData> materials, List<Integer> levels, List<Boolean> tuning) {
        return synchro(synchro, materials, levels, tuning, (i, need) -> false);
    }

    /** {@code also} : le matériel n° i compte aussi comme {@code need} (Attribut « also treated as », Sphere of Chaos). */
    public static boolean synchro(CardData synchro, List<CardData> materials, List<Integer> levels, List<Boolean> tuning,
                                  java.util.function.BiPredicate<Integer, String> also) {
        if (!isFrame(synchro, MonsterFrame.SYNCHRO) || materials.size() < 2 || !allMonsters(materials)
                || synchro.text().contains("Cannot be Synchro Summoned")) return false;
        if (materials.stream().anyMatch(m -> !allowedAsMaterialFor(synchro, m))) return false;
        for (CardData mono : materials) {                              // Mono Synchron : les AUTRES, Niveau 4 max, comptent Niveau 1
            if (!mono.text().contains("the other Synchro Material(s) must be Level 4 or lower Warrior or Machine-Type monsters")) continue;
            List<Integer> real = levels;
            for (int i = 0; i < materials.size(); i++) {
                CardData o = materials.get(i);
                if (o != mono && (real.get(i) > 4 || o.monster().race() != MonsterRace.WARRIOR && o.monster().race() != MonsterRace.MACHINE)) return false;
            }
            levels = java.util.stream.IntStream.range(0, materials.size())
                    .mapToObj(i -> materials.get(i) == mono ? real.get(i) : 1).toList();
            break;
        }
        if (materials.stream().anyMatch(m -> !m.monster().hasLevel())) return false;
        if (materials.stream().anyMatch(m -> !m.monster().hasLevel())) return false;
        long tuners = tuning.stream().filter(t -> t).count();
        var typed2 = TWO_TUNERS_TYPED.matcher(synchro.text());              // King Calamity
        var double2 = TWO_TUNERS.matcher(synchro.text());                   // « 2 Tuners + "Red Dragon Archfiend" » (Red Nova)
        if (typed2.find()) {
            if (tuners != 2 || materials.size() != 3 || java.util.stream.IntStream.range(0, 3).noneMatch(i -> !tuning.get(i)
                    && isFrame(materials.get(i), MonsterFrame.SYNCHRO) && materials.get(i).monster().attribute() == attribute(typed2.group(1))
                    && materials.get(i).monster().race() == race(typed2.group(2)))) return false;
        } else if (double2.find()) {
            if (tuners != 2 || materials.size() != 3 || java.util.stream.IntStream.range(0, 3)
                    .noneMatch(i -> !tuning.get(i) && materials.get(i).name().equals(double2.group(1)))) return false;
        } else if (TWO_TUNERS_FAMILY.matcher(synchro.text()).find()) {                // Vylon Omega
            var fam = TWO_TUNERS_FAMILY.matcher(synchro.text());
            if (!fam.find() || tuners != 2 || materials.size() != 3 || java.util.stream.IntStream.range(0, 3)
                    .noneMatch(i -> !tuning.get(i) && materials.get(i).name().contains(fam.group(1)))) return false;
        } else if (tuners != 1) return false;
        var synTuner = SYNCHRO_TUNER.matcher(synchro.text());               // « 1 Tuner Synchro Monster + "Stardust Dragon" »
        if (synTuner.find() && (materials.size() != 2 || java.util.stream.IntStream.range(0, 2)
                .noneMatch(i -> tuning.get(i) && isFrame(materials.get(i), MonsterFrame.SYNCHRO)
                        && !tuning.get(1 - i) && materials.get(1 - i).name().equals(synTuner.group(1))))) return false;
        for (CardData m : materials)                                        // Scrap Chimera : les AUTRES Matériels sont « Scrap »
            if ((m.text().contains("all other Synchro Material Monsters must be \"Scrap\"")        // Chimera
                    || m.text().contains("all other Synchro Material Monsters must also be \"Scrap\""))  // Mind Reader
                    && materials.stream().anyMatch(o -> o != m && !o.name().contains("Scrap"))) return false;
        var group = ARCHETYPE_TUNER.matcher(synchro.text());                // « 1 "Blackwing" Tuner + … »
        if (group.find()) for (int i = 0; i < materials.size(); i++)
            if (tuning.get(i) && !materials.get(i).name().contains(group.group(1))
                    && !(group.group(1).startsWith("Nordic") && materials.get(i).text().contains(NORDIC_WILD))) return false;
        for (CardData m : materials)                                        // Vanadis : les AUTRES Matériels sont « Nordic »
            if (m.text().contains("all other Synchro Materials must be \"Nordic\" monsters")
                    && materials.stream().anyMatch(o -> o != m && !o.name().contains("Nordic"))) return false;
        boolean warrior = synchro.monster().race() == MonsterRace.WARRIOR;                  // Torapart
        if (!warrior && materials.stream().anyMatch(m -> m.text().contains("except for the Synchro Summon of a Warrior-Type Synchro Monster")))
            return false;
        if (synchro.monster().level() < 7 && materials.stream().anyMatch(m -> m.text().contains("except for the Synchro Summon of a Level 7 or higher")))
            return false;                                                   // Trust Guardian
        for (CardData m : materials)                                        // Fishborg Blaster : les AUTRES Matériels sont EAU
            if (m.text().contains("all other Synchro Material Monsters must be WATER")
                    && materials.stream().anyMatch(o -> o != m && o.monster().attribute() != com.ygocraft.engine.card.Attribute.WATER)) return false;
        for (CardData m : materials) {                                      // Blue Impala : les AUTRES Matériels sont de l'archétype
            var theirs = OTHERS_ARE.matcher(m.text());
            if (theirs.find() && materials.stream().anyMatch(o -> o != m && !o.name().contains(theirs.group(1)))) return false;
        }
        for (CardData m : materials)                                        // Royal Swamp Eel : les AUTRES Matériels sont des Poissons
            if (m.text().contains("all the other Synchro Material Monsters must be Fish-Type")
                    && materials.stream().anyMatch(o -> o != m && o.monster().race() != MonsterRace.FISH)) return false;
        var typed = TYPED_SYNCHRO.matcher(synchro.text());                  // « 1 EARTH Tuner + 1 or more non-Tuner LIGHT monsters »
        if (typed.find()) for (int i = 0; i < materials.size(); i++) {
            CardData m = materials.get(i);
            String need = typed.group(tuning.get(i) ? 1 : 2);
            if ("Gemini".equals(need)) { if (!m.isGemini()) return false; }
            else if ("Pendulum".equals(need)) { if (!m.monster().isPendulum()) return false; }   // Ignister Prominence
            else if (need != null && !(need.equals("Normal") && m.isNormalMonster()) && !m.monster().attribute().name().equals(need) && !m.monster().race().name().equalsIgnoreCase(need.replace('-', '_').replace(' ', '_')) && !also.test(i, need))
                return false;
        }
        var tunerAndFamily = TYPED_TUNER_NAMED_OTHERS.matcher(synchro.text());   // « 1 FIRE Tuner + … non-Tuner "Fire Fist" monsters »
        if (tunerAndFamily.find()) for (int i = 0; i < materials.size(); i++) {
            CardData m = materials.get(i);
            String need = tunerAndFamily.group(1);
            if (tuning.get(i) ? !m.monster().attribute().name().equals(need) && !m.monster().race().name().equalsIgnoreCase(need.replace('-', '_')) && !also.test(i, need)
                    : !m.name().contains(tunerAndFamily.group(2))) return false;
        }
        if (EXACTLY_ONE_NON_TUNER.matcher(synchro.text()).find() && materials.size() != 2) return false;
        var plusOne = NAMED_PLUS_ONE_FAMILY.matcher(synchro.text());
        if (plusOne.find() && (materials.size() != 2 || materials.stream().noneMatch(m -> namedTuner(m, plusOne.group(1)))
                || materials.stream().noneMatch(m -> !m.monster().isTuner() && m.name().contains(plusOne.group(2))))) return false;
        var attr = ATTRIBUTE_NON_TUNERS.matcher(synchro.text());
        if (attr.find()) for (int i = 0; i < materials.size(); i++)
            if (!tuning.get(i) && !materials.get(i).monster().attribute().name().equals(attr.group(1)) && !also.test(i, attr.group(1))) return false;
        if (materials.stream().anyMatch(m -> noExtraMaterial(m) || m.text().contains("face-up card on the field cannot be used as a Synchro Material")
                || m.text().contains("Cannot be used as a Synchro Material.") || m.text().contains("Cannot be used as Synchro Material.")
                || m.text().contains("cannot be used as a Synchro Material Monster."))) return false;
        var single = ONE_NON_TUNER.matcher(synchro.text());                 // « 1 Tuner + 1 Level 3 non-Tuner monster »
        if (single.find()) {
            if (materials.size() != 2) return false;
            for (int i = 0; i < 2; i++) if (!tuning.get(i) && levels.get(i) != Integer.parseInt(single.group(1))) return false;
        }
        var family = ARCHETYPE_NON_TUNERS.matcher(synchro.text());          // « "X" + 1 or more non-Tuner "Alien" monsters »
        if (family.find()) for (int i = 0; i < materials.size(); i++)
            if (!tuning.get(i) && !materials.get(i).name().contains(family.group(1))) return false;
        var others = NAMED_NON_TUNERS.matcher(synchro.text());              // « "X" + 1 or more non-Tuner Zombie-Type monsters »
        if (others.find()) for (int i = 0; i < materials.size(); i++)
            if (!tuning.get(i) && !materials.get(i).monster().race().name().equalsIgnoreCase(others.group(1).replace('-', '_'))
                    && !materials.get(i).monster().attribute().name().equals(others.group(1)) && !also.test(i, others.group(1))) return false;   // « non-Tuner WATER monsters »
        for (int i = 0; i < materials.size(); i++) {                        // restrictions du matériel (Debris Dragon)
            var only = ONLY_FOR_TYPE.matcher(materials.get(i).text());
            if (only.find() && !synchro.monster().race().name().equalsIgnoreCase(only.group(1).replace('-', '_'))
                    && !synchro.monster().attribute().name().equalsIgnoreCase(only.group(1))) return false;
            var family2 = ONLY_FOR_ARCHETYPE.matcher(materials.get(i).text());
            if (family2.find() && !synchro.name().contains(family2.group(1))) return false;
            var others2 = OTHERS_NOT_LEVEL.matcher(materials.get(i).text());
            if (others2.find()) for (int j = 0; j < materials.size(); j++)
                if (j != i && levels.get(j) == Integer.parseInt(others2.group(1))) return false;
        }
        var pair = NAMED_PAIR.matcher(synchro.text());
        if (pair.find() && (materials.size() != 3
                || java.util.stream.IntStream.range(0, 3).noneMatch(i -> tuning.get(i) && materials.get(i).name().equals(pair.group(1)))
                || java.util.stream.IntStream.range(0, 3).noneMatch(i -> !tuning.get(i) && materials.get(i).name().equals(pair.group(2)))))
            return false;
        var min = MIN_NON_TUNERS.matcher(synchro.text());
        if (min.find() && materials.size() - 1 < Integer.parseInt(min.group(1))) return false;
        String firstLine = synchro.text().split("\n", 2)[0].strip();
        var named2 = ONE_TUNER_AND_NAMED.matcher(firstLine);                 // « 1 Tuner + "Power Tool Dragon" » (Life Stream)
        if (named2.matches() && (materials.size() != 2 || java.util.stream.IntStream.range(0, 2)
                .noneMatch(i -> !tuning.get(i) && materials.get(i).name().equals(named2.group(1))))) return false;
        if (firstLine.contains("non-Tuner Synchro Monster")                  // « 1 Tuner Synchro Monster + … non-Tuner Synchro Monsters »
                && materials.stream().anyMatch(m -> !isFrame(m, MonsterFrame.SYNCHRO))) return false;
        for (CardData m : materials)                                        // Quickdraw : seulement pour un « Synchron » nommé
            if (m.text().contains(SYNCHRON_WILD) && !firstLine.contains("Synchron\"")) return false;
        var named = NAMED_TUNER.matcher(synchro.text());
        if (named.find() && materials.stream().noneMatch(m -> namedTuner(m, named.group(1)))) return false;
        var two = TWO_NAMED.matcher(synchro.text());
        if (two.find() && (materials.size() != 3 || materials.stream().noneMatch(m -> namedTuner(m, two.group(1)))
                || materials.stream().noneMatch(m -> !m.monster().isTuner() && m.name().equals(two.group(2))))) return false;
        return levels.stream().mapToInt(Integer::intValue).sum() == synchro.monster().level();
    }

    private static boolean namedTuner(CardData m, String name) {
        return m.monster().isTuner() && (m.name().equals(name) || name.contains("Synchron") && m.text().contains(SYNCHRON_WILD));
    }

    private static final java.util.regex.Pattern XYZ_ON_TOP =
            java.util.regex.Pattern.compile("[Yy]ou can also Xyz Summon (?:this card|\"[^\"]+\") by using (?:a )?\"([^\"]+)\" you control as (?:the Xyz )?[Mm]aterial");

    /** « … with "Number C101" through "Number C107" in its name » (CXyz Barian Hope). */
    private static final java.util.regex.Pattern XYZ_ON_NUMBERS = java.util.regex.Pattern.compile(
            "using 1 monster you control with \"Number C(\\d+)\" through \"Number C(\\d+)\" in its name as the Xyz Material");
    /**
     * « … by discarding 1 "Rank-Up-Magic" Spell Card and using a "Utopia" monster » (Utopic Dragon), « … "Rank-Up-Magic"
     * Normal Spell Card, then using … » (Utopic ZEXAL), « … by sending 1 "Burning Abyss" monster from your hand to the
     * Graveyard, then using 1 "Dante" monster » (Beatrice) : verbe, nom de la carte payée, sa nature, nom du Matériel.
     */
    private static final java.util.regex.Pattern XYZ_ON_PAYING = java.util.regex.Pattern.compile(
            "by (discarding|sending) 1 \"([^\"]+)\" (Spell Card|Normal Spell Card|monster)(?: from your hand to the Graveyard)?,? "
                    + "(?:and|then) using (?:a|1) \"([^\"]+)\" monster you control as the Xyz Material");
    private static final java.util.regex.Pattern NUMBER_C = java.util.regex.Pattern.compile("^Number C(\\d+):");

    /** Ce Xyz peut-il aussi être Invoqué sur ce seul monstre ? */
    public static boolean xyzOnTop(CardData xyz, CardData material) {
        var named = XYZ_ON_TOP.matcher(xyz.text());
        if (named.find()) return material.name().equals(named.group(1));
        var range = XYZ_ON_NUMBERS.matcher(xyz.text());
        if (range.find()) {
            var n = NUMBER_C.matcher(material.name());
            if (!n.find()) return false;
            int no = Integer.parseInt(n.group(1));
            return no >= Integer.parseInt(range.group(1)) && no <= Integer.parseInt(range.group(2));
        }
        var paying = XYZ_ON_PAYING.matcher(xyz.text());
        return paying.find() && material.name().contains(paying.group(4));
    }

    /** Ce Xyz demande-t-il en plus une carte de la main pour être Invoqué sur un monstre ? */
    public static boolean xyzOnTopPays(CardData xyz) { return XYZ_ON_PAYING.matcher(xyz.text()).find(); }

    /** La carte de la main payée est envoyée au Cimetière (Beatrice) et non défaussée. */
    public static boolean xyzOnTopSends(CardData xyz) {
        var m = XYZ_ON_PAYING.matcher(xyz.text());
        return m.find() && m.group(1).equals("sending");
    }

    public static boolean xyzOnTopFee(CardData xyz, CardData paid) {
        var m = XYZ_ON_PAYING.matcher(xyz.text());
        if (!m.find() || !paid.name().contains(m.group(2))) return false;
        return switch (m.group(3)) {
            case "monster" -> paid.isMonster();
            case "Normal Spell Card" -> paid.isSpell() && paid.spellType() == com.ygocraft.engine.card.SpellType.NORMAL;
            default -> paid.isSpell();
        };
    }

    /** « 2 Level 4 monsters », « 3+ Level 5 LIGHT monsters », « 2 or more Level 4 Dragon-Type monsters ». */
    private static final java.util.regex.Pattern XYZ_LINE = java.util.regex.Pattern.compile(
            "^(\\d+)(\\+| or more)?(?: \\(max\\. (\\d+)\\))? Level (\\d+) (?:(\"[^\"\n]+\"|[A-Za-z -]+?) )?[Mm]onsters(?=[ \\t]*(?:\\r|\\n|$)| /| \\()");

    /**
     * Matériels Xyz décrits par le texte : {@code count} monstres de Niveau {@code level} ({@code orMore} : au moins autant),
     * éventuellement d'un Attribut ou d'un Type ({@code qualifier}, vide sinon).
     */
    public record XyzLine(int count, boolean orMore, int max, int level, String qualifier) {}

    /**
     * Ligne de Matériels d'un Xyz, ou null si elle n'est pas comprise (cette carte ne peut alors pas être Invoquée). Sans
     * texte (cartes factices des tests) : {@code materialCount} monstres (2 par défaut) de Niveau = Rang.
     */
    public static XyzLine xyzLine(CardData xyz) {
        if (!isFrame(xyz, MonsterFrame.XYZ)) return null;
        if (xyz.text().isBlank())
            return new XyzLine(xyz.monster().materialCount() > 0 ? xyz.monster().materialCount() : 2, false, Integer.MAX_VALUE, xyz.monster().rank(), "");
        if (SAME_RANK.matcher(xyz.text()).find()) return new XyzLine(2, false, 2, 0, SAME_RANK_QUALIFIER);
        if (xyz.text().startsWith("3 \"Number\" Xyz Monsters with the same Rank"))   // Utopic ZEXAL
            return new XyzLine(3, false, 3, 0, NUMBER_SAME_RANK_QUALIFIER);
        int effect = xyz.text().indexOf("[ Monster Effect ]");   // Xyz Pendule : les matériels sont en tête de la partie monstre
        String text = effect < 0 ? xyz.text() : xyz.text().substring(effect + "[ Monster Effect ]".length()).strip();
        var m = XYZ_LINE.matcher(TYPE_BEFORE_LEVEL.matcher(text).replaceFirst("$1 Level $3 $2 "));
        if (!m.find()) return null;
        String q = m.group(5) == null ? "" : m.group(5).replace("-Type", "");
        if (!q.isEmpty() && !q.startsWith("\"") && !q.equals("Normal") && !q.equals("Pendulum") && attribute(q) == null && race(q) == null
                && attributeAndRace(q) == null) return null;
        int max = m.group(3) == null ? Integer.MAX_VALUE : Integer.parseInt(m.group(3));
        return new XyzLine(Integer.parseInt(m.group(1)), m.group(2) != null, max, Integer.parseInt(m.group(4)), q);
    }

    /** « 2 Xyz Monsters with the same Rank, except "Number" monsters » (Number F0) : les « Niveaux » comparés sont alors les Rangs. */
    private static final java.util.regex.Pattern SAME_RANK =
            java.util.regex.Pattern.compile("^2 Xyz Monsters with the same Rank, except \"Number\" monsters");
    public static final String SAME_RANK_QUALIFIER = "same-rank";
    public static final String NUMBER_SAME_RANK_QUALIFIER = "number-same-rank";

    /** Les « Niveaux » comparés sont les Rangs. */
    public static boolean comparesRanks(XyzLine line) {
        return line != null && (line.qualifier().equals(SAME_RANK_QUALIFIER) || line.qualifier().equals(NUMBER_SAME_RANK_QUALIFIER));
    }

    /** « 2 Pyro-Type Level 4 monsters » : le Type écrit avant le Niveau. */
    private static final java.util.regex.Pattern TYPE_BEFORE_LEVEL = java.util.regex.Pattern.compile("^(\\d+) ([A-Za-z-]+-Type) Level (\\d+) ");
    private static final java.util.regex.Pattern ONLY_FOR_XYZ_OF = java.util.regex.Pattern.compile(
            "except (?:for )?the Xyz Summon of an? (?:([A-Z]+) )?([A-Za-z-]+?)(?:-Type)? monster");

    private static Object[] attributeAndRace(String q) {
        int space = q.indexOf(' ');
        if (space < 0) return null;
        var a = attribute(q.substring(0, space));
        var r = race(q.substring(space + 1));
        return a == null || r == null ? null : new Object[]{a, r};
    }

    private static com.ygocraft.engine.card.Attribute attribute(String word) {
        for (var a : com.ygocraft.engine.card.Attribute.values()) if (a.name().equals(word)) return a;
        return null;
    }

    private static final java.util.regex.Pattern XYZ_OVER = java.util.regex.Pattern.compile(
            "You can also Xyz Summon this card by using a Rank (\\d+) or (\\d+) Xyz Monster you control as material");

    /** « During your Main Phase 2, you can also … by using a Rank 3 or lower Xyz Monster » (Downerd Magician) : la phase est vérifiée par le moteur. */
    private static final java.util.regex.Pattern XYZ_OVER_LOW = java.util.regex.Pattern.compile(
            "During your Main Phase 2, you can also Xyz Summon this card by using a Rank (\\d+) or lower Xyz Monster");

    /** « … by using a Rank 6 Spellcaster-Type Xyz Monster you control as the Xyz Material » (Ebon Illusion Magician). */
    private static final java.util.regex.Pattern XYZ_OVER_TYPED = java.util.regex.Pattern.compile(
            "You can also Xyz Summon this card by using a Rank (\\d+) ([A-Za-z-]+)-Type Xyz Monster you control as the Xyz Material");

    public static boolean onlyInMainPhase2(CardData xyz) {
        return XYZ_OVER_LOW.matcher(xyz.text()).find() || XYZ_OVER_EXCEPT.matcher(xyz.text()).find();
    }

    /** « During your Main Phase 2, you can also … by using a "X" Xyz Monster you control as the Xyz Material, except "Y" » (Constellar Diamond). */
    private static final java.util.regex.Pattern XYZ_OVER_EXCEPT = java.util.regex.Pattern.compile(
            "During your Main Phase 2, you can also Xyz Summon this card by using a \"([^\"]+)\" Xyz Monster you control as the Xyz Material, except \"([^\"]+)\"");

    /** « … by using a "Constellar" Xyz Monster you control as the Xyz Material, other than "…" » (Ptolemy M7). */
    private static final java.util.regex.Pattern XYZ_OVER_NAMED = java.util.regex.Pattern.compile(
            "You can also Xyz Summon this card by using a \"([^\"]+)\" Xyz Monster you control as (?:the Xyz Material|material)(?:, (?:other than|except) \"([^\"]+)\")?");

    /** « cannot be used as an Xyz Material …, except for the Xyz Summon of a "Constellar" monster » (Constellar Siat). */
    private static final java.util.regex.Pattern XYZ_ONLY_FOR =
            java.util.regex.Pattern.compile("except for the Xyz Summon of a \"([^\"]+)\" monster");

    /** « … by using a Rank 4 or lower "Madolche" Xyz Monster you control as the material » (Chocolat-a-la-Mode). */
    private static final java.util.regex.Pattern XYZ_OVER_NAMED_LOW = java.util.regex.Pattern.compile(
            "You can also Xyz Summon this card by using a Rank (\\d+) or lower \"([^\"]+)\" Xyz Monster you control as the material");

    /** « … by using a Rank 4 "D/D/D" Xyz Monster you control as the Xyz Material » (D/D/D Marksman King Tell). */
    private static final java.util.regex.Pattern XYZ_OVER_NAMED_RANK = java.util.regex.Pattern.compile(
            "You can also Xyz Summon this card by using a Rank (\\d+) \"([^\"]+)\" (?:Xyz Monster|monster) you control as (?:the Xyz Material|material)");

    public static boolean xyzOverNamed(CardData xyz, CardData material) {
        var m = XYZ_OVER_NAMED.matcher(xyz.text());
        return m.find() && material.isMonster() && material.monster().isXyz() && !noXyzMaterial(material)
                && material.name().contains(m.group(1)) && !material.name().equals(m.group(2));
    }

    /** « … by using a Rank 5 or 6 Xyz Monster you control as material » (Gaia Dragon) : ce monstre seul suffit. */
    public static boolean xyzOver(CardData xyz, CardData material) {
        return xyzOver(xyz, material, material.isMonster() && material.monster().isXyz() ? material.monster().rank() : 0);
    }

    /** « … by detaching 1 Xyz Material from a Rank 5 Xyz Monster you control, then using that Xyz Monster » (Number 21). */
    private static final java.util.regex.Pattern XYZ_OVER_DETACH = java.util.regex.Pattern.compile(
            "You can also Xyz Summon this card by detaching 1 Xyz Material from a Rank (\\d+) Xyz Monster you control, then using that Xyz Monster");

    /** « … by using a Rank 8, 9, or 10 DARK Xyz Monster you control with 2 or more Xyz Materials » (Number 84). */
    private static final java.util.regex.Pattern XYZ_OVER_LOADED = java.util.regex.Pattern.compile(
            "You can also Xyz Summon this card by using a Rank (\\d+), (\\d+), or (\\d+) ([A-Z]+) Xyz Monster you control with (\\d+) or more Xyz Materials");

    /** Nombre de Matériels que doit avoir le Xyz remplacé (0 : aucun minimum). */
    public static int xyzOverMinMaterials(CardData xyz) {
        var m = XYZ_OVER_LOADED.matcher(xyz.text());
        return m.find() ? Integer.parseInt(m.group(5)) : 0;
    }

    public static boolean xyzOverDetaches(CardData xyz) { return XYZ_OVER_DETACH.matcher(xyz.text()).find(); }

    /** « Cannot be used as an Xyz Material for an Xyz Summon » (Number 95). */
    private static boolean noXyzMaterial(CardData m) { return m.text().contains("Cannot be used as an Xyz Material for an Xyz Summon")
            || m.text().contains("Cannot be used as material for an Xyz Summon."); }   // « …, except … » : ONLY_FOR_XYZ_OF et le script

    /** Avec le Rang actuel du Matériel (réduit par Yellow-Bellied Oni). */
    public static boolean xyzOver(CardData xyz, CardData material, int rank) {
        if (noXyzMaterial(material)) return false;
        if (xyzOverNamed(xyz, material)) return true;
        var namedRank = XYZ_OVER_NAMED_RANK.matcher(xyz.text());
        if (namedRank.find()) return material.isMonster() && material.monster().isXyz() && rank == Integer.parseInt(namedRank.group(1))
                && material.name().contains(namedRank.group(2));
        var namedLow = XYZ_OVER_NAMED_LOW.matcher(xyz.text());
        if (namedLow.find()) return material.isMonster() && material.monster().isXyz() && rank <= Integer.parseInt(namedLow.group(1))
                && material.name().contains(namedLow.group(2));
        var except = XYZ_OVER_EXCEPT.matcher(xyz.text());
        if (except.find()) return material.isMonster() && material.monster().isXyz()
                && material.name().contains(except.group(1)) && !material.name().equals(except.group(2));
        var detach = XYZ_OVER_DETACH.matcher(xyz.text());
        if (detach.find()) return material.isMonster() && material.monster().isXyz() && rank == Integer.parseInt(detach.group(1));
        var loaded = XYZ_OVER_LOADED.matcher(xyz.text());
        if (loaded.find()) return material.isMonster() && material.monster().isXyz() && material.monster().attribute() == attribute(loaded.group(4))
                && (rank == Integer.parseInt(loaded.group(1)) || rank == Integer.parseInt(loaded.group(2)) || rank == Integer.parseInt(loaded.group(3)));
        var typed = XYZ_OVER_TYPED.matcher(xyz.text());
        if (typed.find()) return material.isMonster() && material.monster().isXyz()
                && rank == Integer.parseInt(typed.group(1)) && material.monster().race() == race(typed.group(2));
        var low = XYZ_OVER_LOW.matcher(xyz.text());
        if (low.find()) return material.isMonster() && material.monster().isXyz() && rank <= Integer.parseInt(low.group(1));
        var m = XYZ_OVER.matcher(xyz.text());
        return m.find() && material.isMonster() && material.monster().isXyz()
                && (rank == Integer.parseInt(m.group(1)) || rank == Integer.parseInt(m.group(2)));
    }

    public static boolean xyz(CardData xyz, List<CardData> materials) {
        if (!allMonsters(materials)) return false;
        return xyz(xyz, materials, materials.stream().map(m -> m.monster().hasLevel() ? m.monster().level() : 0).toList());
    }

    /** Même règle avec les Niveaux ACTUELS des matériels (0 = pas de Niveau : Xyz, Lien). */
    public static boolean xyz(CardData xyz, List<CardData> materials, List<Integer> levels) {
        XyzLine line = xyzLine(xyz);
        if (materials.stream().anyMatch(m -> noExtraMaterial(m) || noXyzMaterial(m) || !allowedAsMaterialFor(xyz, m))) return false;
        for (CardData mat : materials) {                                                            // Constellar Siat
            var only = XYZ_ONLY_FOR.matcher(mat.text());
            if (only.find() && !xyz.name().contains(only.group(1))) return false;
        }
        for (CardData m : materials) {                               // « … except for the Xyz Summon of a Warrior / DARK monster »
            var only = ONLY_FOR_XYZ_OF.matcher(m.text());
            if (only.find() && (only.group(1) != null && xyz.monster().attribute() != attribute(only.group(1))      // « a FIRE Warrior »
                    || xyz.monster().attribute() != attribute(only.group(2)) && xyz.monster().race() != race(only.group(2)))) return false;
        }
        if (line == null || !allMonsters(materials) || materials.size() < line.count()
                || !line.orMore() && materials.size() != line.count() || materials.size() > line.max()) return false;
        if (line.qualifier().equals(SAME_RANK_QUALIFIER))
            return levels.stream().distinct().count() == 1
                    && materials.stream().allMatch(m -> m.monster().isXyz() && !m.name().startsWith("Number"));
        if (line.qualifier().equals(NUMBER_SAME_RANK_QUALIFIER))
            return levels.stream().distinct().count() == 1
                    && materials.stream().allMatch(m -> m.monster().isXyz() && m.name().startsWith("Number "));
        if (levels.stream().anyMatch(l -> l != line.level())) return false;
        String q = line.qualifier();
        if (q.isEmpty()) return true;
        var a = attribute(q);
        if (q.startsWith("\"")) return materials.stream().allMatch(m -> m.name().contains(q.substring(1, q.length() - 1))
                || q.equals("\"Noble Knight\"") && m.name().contains("Ignoble Knight"));   // « "Six Samurai" monsters »
        if (q.equals("Normal")) return materials.stream().allMatch(m -> m.isNormalMonster());
        if (q.equals("Pendulum")) return materials.stream().allMatch(m -> m.monster().isPendulum());
        Object[] both = attributeAndRace(q);                               // « LIGHT Machine monsters » (Cyber Dragon Infinity)
        if (both != null) return materials.stream().allMatch(m -> m.monster().attribute() == both[0] && m.monster().race() == both[1]);
        return materials.stream().allMatch(m -> a != null ? m.monster().attribute() == a : m.monster().race() == race(q));
    }

    /**
     * Lien : la somme des valeurs des matériels = Note Lien, chaque matériel comptant pour 1, ou pour sa Note Lien
     * s'il s'agit d'un monstre Lien ; au moins {@code materialCount} matériels (1 par défaut).
     */
    public static boolean link(CardData link, List<CardData> materials) {
        if (!isFrame(link, MonsterFrame.LINK) || materials.isEmpty() || !allMonsters(materials)) return false;
        int min = Math.max(1, link.monster().materialCount());
        int rating = link.monster().linkRating();
        if (materials.size() < min || materials.size() > rating) return false;
        // chaque monstre Lien peut valoir 1 ou sa Note : on cherche une combinaison qui donne exactement la Note
        List<Integer> options = new ArrayList<>();
        int base = 0;
        for (CardData m : materials) {
            base += 1;
            if (m.monster().isLink() && m.monster().linkRating() > 1) options.add(m.monster().linkRating() - 1);
        }
        return reachable(base, options, 0, rating);
    }

    /** Pendule : un monstre est Invocable par Pendule si son Niveau est strictement entre les deux Échelles. */
    public static boolean pendulumSummonable(CardData monster, int leftScale, int rightScale) {
        if (!monster.isMonster() || !monster.monster().hasLevel()) return false;
        int low = Math.min(leftScale, rightScale), high = Math.max(leftScale, rightScale);
        int level = monster.monster().level();
        return level > low && level < high;
    }

    // ------------------------------------------------------------------ utilitaires

    private static boolean reachable(int sum, List<Integer> extras, int i, int target) {
        if (sum == target) return true;
        if (sum > target || i == extras.size()) return false;
        return reachable(sum + extras.get(i), extras, i + 1, target) || reachable(sum, extras, i + 1, target);
    }

    private static boolean isFrame(CardData c, MonsterFrame f) { return c.isMonster() && c.monster().frame() == f; }

    private static boolean allMonsters(List<CardData> cards) { return cards.stream().allMatch(CardData::isMonster); }

    private static Map<Long, Integer> multiset(List<Long> ids) {
        Map<Long, Integer> m = new HashMap<>();
        for (long id : ids) m.merge(id, 1, Integer::sum);
        return m;
    }

    /** Niveau ou Rang (pour l'affichage) ; Note Lien pour un monstre Lien. */
    public static int stars(MonsterData m) {
        return m.isXyz() ? m.rank() : m.isLink() ? m.linkRating() : m.level();
    }
}
