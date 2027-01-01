package com.ygocraft.core;

import com.ygocraft.engine.card.CardData;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Relecture automatique (peu coûteuse) : pour chaque carte scriptée, les mots-clés de son texte officiel doivent se
 * retrouver dans le code de son script (commentaires retirés) : « negate » → une annulation, « destroy » → une
 * destruction, « banish » → un bannissement… et les nombres du texte (LP, dégâts, tours) doivent y figurer.
 * Ne remplace pas les tests de comportement : attrape les fautes de lecture (annuler au lieu de détruire, 1000 au lieu
 * de 2, mauvais montant). Une exception justifiée va dans {@link #EXCEPTIONS}.
 */
class CardTextAuditTest {

    /** mot-clé du texte → l'une de ces chaînes doit apparaître dans le code du script (minuscules). */
    private static final Map<String, List<String>> KEYWORDS = new LinkedHashMap<>();
    static {
        KEYWORDS.put("negate", List.of("negat"));
        KEYWORDS.put("destroy", List.of("destroy", "destruct", "negateactivation", "negatesummon"));   // annuler l'activation détruit la carte
        KEYWORDS.put("banish", List.of("banish"));
        KEYWORDS.put("remove from play", List.of("banish"));
        KEYWORDS.put("removed from play", List.of("banish"));
        KEYWORDS.put("draw", List.of("draw"));
        KEYWORDS.put("special summon", List.of("special", "lvup"));
        KEYWORDS.put("discard", List.of("discard"));
        KEYWORDS.put("inflict", List.of("damage", "burn", "pierc", "reverse_recovery"));
        // « détruire, et si vous le faites, bannir » : bannie directement, jamais au Cimetière (sinon Sangan se déclenche)
        KEYWORDS.put("and if you do, banish", List.of("destroyandbanish", "negatesummonandbanish"));
        KEYWORDS.put("destroy, and remove from play", List.of("destroyandbanish"));
    }

    /** « id:motclé » ou « id:nombre » → raison (relue à la main). */
    static final Map<String, String> EXCEPTIONS = Map.ofEntries(
            Map.entry("90452877:and if you do, banish", "bannit une AUTRE carte (au choix), pas celle détruite"),
            Map.entry("10117149:005", "Deskbot 005 : le numéro fait partie du nom de la carte"),
            Map.entry("55106249:006", "Deskbot 006 : le numéro fait partie du nom de la carte"),
            Map.entry("51194046:000", "Qliphort Monolith : texte d'ambiance (message d'erreur), aucun effet"),
            Map.entry("51194046:666", "Qliphort Monolith : texte d'ambiance (message d'erreur), aucun effet"),
            Map.entry("20292186:destroy", "Artifact : « détruite » est la condition de retour, l'effet ne détruit rien"),
            Map.entry("48086335:destroy", "Artifact : « détruite » est la condition de retour"),
            Map.entry("11475049:destroy", "Artifact : « détruite » est la condition de retour"),
            Map.entry("76372778:destroy", "Merrowgeist : « destroys … by battle » est le combat ; le remplacement est une règle moteur"),
            Map.entry("77153811:banish", "Djinn : le bannissement depuis le Cimetière est une règle moteur (RITUAL_FROM_GRAVEYARD)"),
            Map.entry("4141820:banish", "Djinn : le bannissement depuis le Cimetière est une règle moteur (RITUAL_FROM_GRAVEYARD)"),
            Map.entry("3167573:draw", "« except by drawing » : la pioche ne déclenche pas la carte (elle écoute CardMoved, pas CardDrawn)"),
            Map.entry("71564252:draw", "« except by drawing them » : exception à l'interdiction de recherche (NO_SEARCH), pas une pioche"),
            Map.entry("59305593:draw", "« except by drawing them » : exception à l'interdiction de recherche (NO_SEARCH), pas une pioche"),
            Map.entry("62892347:destroy", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("62892347:negate", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("69831560:destroy", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("89235196:special summon", "procédure « by sending » (alsoSendingProcedure, moteur)"),
            Map.entry("69831560:special summon", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("8396952:500", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("35781051:special summon", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("61175706:500", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("60953118:discard", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("97452817:special summon", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("23846921:draw", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("73206827:negate", "Arcana Force LODT : effets de pièce partagés (LodtScriptsA.coinEffects)"),
            Map.entry("23309606:2000", "Sacrifice à 2000 ATK : condition du moteur (NORMAL_SUMMON_DISCARDS_HAND)"),
            Map.entry("69296555:special summon", "condition (« Special Summoned » ce tour), pas une action"),
            Map.entry("10509340:destroy", "condition « détruit au combat » (NEGATE_BATTLE_VICTIMS)"),
            Map.entry("18937875:200", "aide SpecialScriptsA.equip (400, -200)"),
            Map.entry("39897277:200", "aide SpecialScriptsA.equip (400, -200)"),
            Map.entry("55321970:200", "aide SpecialScriptsA.equip (400, -200)"),
            Map.entry("2370081:200", "aide SpecialScriptsA.equip (400, -200)"),
            Map.entry("7165085:negate", "jamais activée : la détruire suffit (référence EDOPro)"),
            Map.entry("53982768:destroy", "condition « détruit au combat » (règle NEGATE_BATTLE_VICTIMS)"),
            Map.entry("93599951:negate", "replaceAttacker annule l'attaque d'origine"),
            Map.entry("42578427:special summon", "« excluding Special Summon »"),
            Map.entry("11324436:discard", "condition « défaussée par l'adversaire »"),
            Map.entry("32539892:discard", "condition « défaussée par l'adversaire »"),
            Map.entry("49681811:destroy", "règle NEGATE_TARGETING_SPELLS : le moteur annule et détruit (resolveLink)"),
            Map.entry("38742075:destroy", "règle NEGATE_TARGETING_SPELLS : le moteur annule et détruit (resolveLink)"),
            Map.entry("94568601:destroy", "règle de ciblage protégé : le moteur annule et détruit (resolveLink)"),
            Map.entry("83986578:special summon", "condition « Invoqué Spécialement »"),
            Map.entry("16475472:destroy", "condition « détruit au combat » (BANISH_BATTLE_VICTIMS)"),
            Map.entry("88132637:destroy", "condition « détruit au combat » (NEGATE_BATTLE_VICTIMS)"),
            Map.entry("63789924:destroy", "condition « détruite par un effet »"),
            Map.entry("72302403:destroy", "destruction à la 3e End Phase adverse par le moteur (keepOnFieldForOpponentTurns)"),
            Map.entry("47355498:negate", "règle NECROVALLEY appliquée par le moteur"),
            Map.entry("76848240:special summon", "interdiction (CONTROLLER_CANNOT_SUMMON), pas une Invocation"),
            Map.entry("74191942:discard", "« discard » des cartes du Deck = envoi au Cimetière (sendToGraveyard)"),
            Map.entry("38369349:special summon", "procédure d'Invocation Spéciale Toon (moteur)"),
            Map.entry("65458948:special summon", "procédure d'Invocation Spéciale Toon (moteur)"),
            Map.entry("91842653:special summon", "procédure d'Invocation Spéciale Toon (moteur)"),
            Map.entry("53183600:special summon", "procédure d'Invocation Spéciale Toon (moteur)"),
            Map.entry("93016201:destroy", "résolution « oppress » définie au-dessus : negateActivation / negateSummon détruisent"),
            Map.entry("42647539:special summon", "condition « Invoqué (y compris Spécialement) »"),
            Map.entry("87880531:destroy", "condition « détruits par ces attaques » (NEGATE_BATTLE_VICTIMS)"),
            Map.entry("7180418:special summon", "condition « Invoqué ce tour-ci » (summonedThisTurn), pas une Invocation"),
            Map.entry("48148828:destroy", "condition « détruit au combat » (BANISH_BATTLE_VICTIMS)"),
            Map.entry("32240937:destroy", "condition « détruits au combat » (NEGATE_BATTLE_VICTIMS)"),
            Map.entry("84636823:negate", "règle NO_SPELLS : le moteur annule les Magies (effectsNegated)"),
            Map.entry("95515060:destroy", "règle NEGATE_TARGETING_SPELLS : le moteur annule et détruit (resolveLink)"),
            Map.entry("68427465:destroy", "condition « détruits au combat » (NEGATE_BATTLE_VICTIMS)"),
            Map.entry("91070115:300", "Compteurs A : perte appliquée par le moteur (aCounterLoss)"),
            Map.entry("25920413:300", "Compteurs A : perte appliquée par le moteur (aCounterLoss)"),
            Map.entry("98719226:300", "Compteurs A : perte appliquée par le moteur (aCounterLoss)"),
            Map.entry("51192573:300", "Compteurs A : perte appliquée par le moteur (aCounterLoss)"),
            Map.entry("74367458:special summon", "condition « Normal or Special Summoned », pas une Invocation"),
            Map.entry("92510265:and if you do, banish", "Black Luster Soldier Sacred Soldier : RENVOIE la carte bannie au Cimetière, puis bannit ; rien n'est détruit"),
            Map.entry("14799437:and if you do, banish", "Infernoid Onuncu : annule l'activation puis bannit la carte, rien n'est détruit"),
            Map.entry("55063751:and if you do, banish", "Gameciel : annule l'activation puis bannit la carte, rien n'est détruit"),
            Map.entry("23440231:and if you do, banish", "Infernoid Devyaty : annule l'activation puis bannit la carte, rien n'est détruit"),
            Map.entry("55599882:and if you do, banish", "Bujintervention : bannit le monstre déjà détruit au combat, puis les homonymes (rien n'est détruit par l'effet)"),
            Map.entry("61488417:and if you do, banish", "Chiwen : « banish it when it leaves the field » (banishWhenItLeaves), pas un envoi immédiat"),
            Map.entry("96930127:and if you do, banish", "Chain Dog : « banish it when it leaves the field » (banishWhenItLeaves), pas un envoi immédiat"),
            Map.entry("10560119:and if you do, banish", "Fishborg Doctor : « banish it when it leaves the field » (banishWhenItLeaves), rien n'est détruit"),
            Map.entry("91148083:and if you do, banish", "détruit le monstre donné, puis bannit les AUTRES cartes adverses"),
            Map.entry("66499018:and if you do, banish", "Flame Tiger : « banish it when it leaves the field » (banishWhenItLeaves)"),
            Map.entry("60080151:and if you do, banish", "Memory of an Adversary : subit les dommages puis bannit l'attaquant (rien n'est détruit)"),
            Map.entry("20785975:and if you do, banish", "Ragnafinity : inflige l'écart d'ATK puis bannit la cible (rien n'est détruit)"),
            Map.entry("91349449:and if you do, banish", "Lightray Sorcerer : mélange la cible 1 puis bannit la cible 2 (rien n'est détruit)"),
            Map.entry("99188141:and if you do, banish", "Huge Revolution : annule l'activation puis bannit la carte (rien n'est détruit)"),
            Map.entry("65703851:and if you do, banish", "Debunk : annule l'activation (negateActivationOnly) puis bannit la carte : rien n'est détruit"),
            Map.entry("3429238:and if you do, banish", "« discard, and if you do, banish this card » : rien n'est détruit"),
            Map.entry("51865604:and if you do, banish", "ZS - Vanish Sage : Invoque la cible puis bannit un monstre adverse (rien n'est détruit)"),
            Map.entry("41930553:and if you do, banish", "Dark Smog : « discard 1 Fiend, and if you do, banish » : rien n'est détruit"),
            Map.entry("72648810:and if you do, banish", "Unwavering Bond : annule l'activation puis bannit la carte, rien n'est détruit"),
            Map.entry("16825874:negate", "règle SYNCHRO_HAND_PARTNER : le moteur annule le Synchro (applySynchroGrants)"),
            Map.entry("87319876:400", "règle SYNCHRO_GUARD : -400 appliqués par le moteur (backToBattleStep)"));

    private static final Pattern ID = Pattern.compile("\\b(\\d{5,9})L\\b");
    private static final Pattern NUMBER = Pattern.compile("\\b(\\d{3,5})\\b");
    private static final Pattern TURNS = Pattern.compile("\\b(\\d+|two|three|four|five) (?:turns|standby phases)\\b");

    @Test
    void scriptsMatchTheirCardText() throws IOException {
        Map<Long, String> blocks = scriptBlocks();
        Map<String, String> problems = new TreeMap<>();
        for (CardData c : RealDuel.catalog().all()) {
            String code = blocks.get(c.id());
            if (code == null || c.text() == null) continue;
            String text = c.text().toLowerCase(Locale.ROOT).replace("non-", "non");
            String low = code.toLowerCase(Locale.ROOT);
            for (Map.Entry<String, List<String>> k : KEYWORDS.entrySet()) {
                if (!text.contains(k.getKey()) || onlyNegative(text, k.getKey())) continue;
                if (k.getValue().stream().noneMatch(low::contains)) flag(problems, c, k.getKey(), "texte « " + k.getKey() + " », rien de tel dans le script");
            }
            Matcher n = NUMBER.matcher(text);
            while (n.find()) {
                String num = n.group(1);
                if (c.isMonster() && (num.equals(String.valueOf(c.monster().atk())) || num.equals(String.valueOf(c.monster().def())))) continue;
                if (!code.contains(num) && !code.contains(num.replaceAll("(\\d)(\\d{3})$", "$1_$2")))
                    flag(problems, c, num, "nombre " + num + " absent du script");
            }
            Matcher t = TURNS.matcher(text);
            while (t.find()) {
                String num = switch (t.group(1)) { case "two" -> "2"; case "three" -> "3"; case "four" -> "4"; case "five" -> "5"; default -> t.group(1); };
                if (!code.matches("(?s).*\\b" + num + "\\b.*")) flag(problems, c, "turns" + num, "« " + t.group() + " » : " + num + " absent du script");
            }
        }
        StringBuilder sb = new StringBuilder();
        problems.forEach((k, v) -> sb.append(k).append(" : ").append(v).append('\n'));
        System.out.println("=== RELECTURE : " + problems.size() + " points ===\n" + sb);
        assertTrue(problems.isEmpty(), "Relecture : texte et script ne concordent pas (corriger ou justifier dans EXCEPTIONS)\n" + sb);
    }

    private static void flag(Map<String, String> problems, CardData c, String what, String why) {
        String key = c.id() + ":" + what;
        if (!EXCEPTIONS.containsKey(key)) problems.put(c.name() + " [" + key + "]", why);
    }

    /** « cannot be destroyed », « is not destroyed », « cannot be negated » : pas d'action à trouver dans le script. */
    private static boolean onlyNegative(String text, String kw) {
        String rest = text.replaceAll("(cannot|can't|is not|are not|be) (be )?" + kw + "(ed|d)?", "")
                .replaceAll("(cannot|can't) " + kw, "");
        return !rest.contains(kw);
    }

    /** Code de chaque carte : du littéral {@code <id>L} jusqu'au littéral d'une autre carte, commentaires retirés,
     *  plus le corps des aides qu'il appelle (3 niveaux). Une carte nommée par une constante prend les blocs qui l'utilisent. */
    static Map<Long, String> scriptBlocks() throws IOException {
        Path root = Path.of("..", "engine", "src", "main", "java", "com", "ygocraft", "cards");
        if (!Files.isDirectory(root)) root = Path.of("engine", "src", "main", "java", "com", "ygocraft", "cards");
        List<String> sources = new ArrayList<>();
        try (Stream<Path> s = Files.walk(root)) {
            for (Path f : s.filter(p -> p.toString().matches(".*Scripts[A-Z0-9]*\\.java")).sorted().toList())   // ordre stable (CI)
                sources.add(Files.readString(f).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", ""));
        }
        Index all = new Index(String.join("\n", sources));
        Map<Long, String> out = new LinkedHashMap<>();
        Pattern constant = Pattern.compile("\\b([A-Z][A-Z0-9_]+)\\s*=\\s*$");
        for (String src : sources) {
            Matcher m = ID.matcher(src);
            Index own = new Index(src);                         // aide du même fichier d'abord
            List<Integer> spots = new ArrayList<>();
            List<Long> ids = new ArrayList<>();
            while (m.find()) {                                  // un id comparé dans un script (« id() == 50045299L ») ne coupe pas
                String line = src.substring(src.lastIndexOf('\n', m.start()) + 1, m.start());
                if (line.matches(".*(add\\(r|SimpleScript|register|static final long|, ).*") && !line.matches(".*(==|!=)\\s*$"))
                    { spots.add(m.start()); ids.add(Long.parseLong(m.group(1))); }
            }
            for (int i = 0; i < ids.size(); i++) {
                int end = i + 1 < ids.size() ? spots.get(i + 1) : src.length();
                String block = src.substring(src.lastIndexOf('\n', spots.get(i)) + 1, end);   // depuis le début de la ligne (« recruiter(id… »)
                Matcher k = constant.matcher(src.substring(Math.max(0, spots.get(i) - 60), spots.get(i)));
                if (k.find()) {                                     // « GIANT_GERM = 95178994L » : les blocs qui l'emploient
                    Matcher use = Pattern.compile("\\(" + k.group(1) + "\\b").matcher(src);
                    StringBuilder sb = new StringBuilder();
                    while (use.find()) {
                        int stop = src.indexOf("\n        add(r", use.end());
                        int from = src.lastIndexOf('\n', use.start()) + 1;
                        sb.append(src, from, stop < 0 ? Math.min(src.length(), use.start() + 1500) : stop);
                    }
                    block = sb.toString();
                }
                out.merge(ids.get(i), block + expandHelpers(block, own, all, 3), String::concat);
            }
        }
        return out;
    }

    private static final Pattern CONSTANT = Pattern.compile("\\b([A-Z][A-Z0-9_]{2,})(?=(\\s*=[^;]*;))");
    private static final Pattern HELPER = Pattern.compile("static [\\w<>\\[\\], .?]*?\\b(\\w+)\\(");

    /** Premières définitions (constantes, aides statiques) d'un texte, lues en une passe : chercher chaque nom par regex prenait des minutes. */
    private static final class Index {
        final Map<String, String> constants = new java.util.HashMap<>(), helpers = new java.util.HashMap<>();

        Index(String text) {
            Matcher c = CONSTANT.matcher(text);
            while (c.find()) constants.putIfAbsent(c.group(1), "\n" + c.group(1) + c.group(2));
            Matcher h = HELPER.matcher(text);
            while (h.find()) {
                int end = text.indexOf("\n    }", h.start());
                helpers.putIfAbsent(h.group(1), end < 0 ? "" : text.substring(h.start(), end));
            }
        }
    }

    /** Ajoute le corps des aides appelées par le code (récursivement), pour lire « destroyIfValid » comme une destruction. */
    private static String expandHelpers(String code, Index own, Index all, int depth) {
        if (depth == 0) return "";
        StringBuilder sb = new StringBuilder();
        Matcher constant = Pattern.compile("\\b([A-Z][A-Z0-9_]{2,})\\b").matcher(code);   // jetons, montants nommés
        java.util.Set<String> consts = new java.util.HashSet<>();
        while (constant.find()) {
            String n = constant.group(1);
            if (consts.add(n)) sb.append(own.constants.getOrDefault(n, all.constants.getOrDefault(n, "")));
        }
        Matcher call = Pattern.compile("\\b([a-z]\\w*)\\(|::([a-z]\\w*)").matcher(code);
        java.util.Set<String> seen = new java.util.HashSet<>();
        while (call.find()) {
            String name = call.group(1) != null ? call.group(1) : call.group(2);
            if (!seen.add(name)) continue;
            String body = own.helpers.getOrDefault(name, all.helpers.getOrDefault(name, ""));
            if (!body.isEmpty()) sb.append('\n').append(body).append(expandHelpers(body, own, all, depth - 1));
        }
        return sb.toString();
    }
}
