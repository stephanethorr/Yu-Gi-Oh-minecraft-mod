package com.ygocraft.tools;

import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Préparation du travail de script d'une extension (hors jeu) — il ne génère AUCUNE logique de carte, seulement :
 * <ol>
 *   <li>la liste compacte des cartes à effet encore sans script (texte exact, type, Niveau/ATK/DEF), rangées par lots
 *       (Magies, Pièges, FLIP, autres monstres à effet) ; les réimpressions déjà scriptées sont signalées à part ;</li>
 *   <li>pour chacune, les cartes DÉJÀ scriptées au texte le plus proche, avec {@code fichier:ligne} de leur script :
 *       on lit seulement ces quelques lignes pour réutiliser le bon modèle, au lieu de parcourir les gros fichiers ;</li>
 *   <li>avec {@code --scaffold} : le squelette {@code <Set>Scripts.java} (paquet, imports, {@code registerAll},
 *       texte de chaque carte en commentaire) et le test de couverture, si ces fichiers n'existent pas encore.</li>
 * </ol>
 * Chaque script reste écrit et vérifié à la main contre le texte : la qualité ne dépend pas de cet outil.
 * <pre>
 *   gradle :tools:worklist --args="--set PSV"              # écrit build/worklist-psv.md (et l'affiche en résumé)
 *   gradle :tools:worklist --args="--set PSV --scaffold"
 * </pre>
 */
public final class ScriptWorklist {
    private ScriptWorklist() {}

    static final Path DATA = Path.of("mod", "src", "main", "resources", "data", "ygocraft", "ygocraft");
    static final Path CARDS_SRC = Path.of("engine", "src", "main", "java", "com", "ygocraft", "cards");

    /** Carte de l'extension + son état. */
    record Entry(CardData card, String batch, boolean scripted, List<Similar> similar) {}

    /** Carte déjà scriptée au texte proche : score de similarité (0-1) et emplacement de son script. */
    record Similar(CardData card, double score, String location) {}

    public static void main(String[] args) throws Exception {
        String set = null;
        boolean scaffold = false;
        Path root = Path.of("");
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--set" -> set = args[++i].toLowerCase(Locale.ROOT);
                case "--scaffold" -> scaffold = true;
                case "--root" -> root = Path.of(args[++i]);
                default -> throw new IllegalArgumentException("argument inconnu : " + args[i]);
            }
        }
        if (set == null) throw new IllegalArgumentException("--set <CODE> obligatoire");
        List<Entry> work = build(root, set);
        Path out = root.resolve("build").resolve("worklist-" + set + ".md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, markdown(set, work), StandardCharsets.UTF_8);
        long todo = work.stream().filter(e -> !e.scripted()).count();
        System.out.println(set.toUpperCase(Locale.ROOT) + " : " + todo + " carte(s) à scripter, "
                + (work.size() - todo) + " déjà scriptée(s) → " + out);
        if (scaffold) for (Path p : scaffold(root, set, work)) System.out.println("créé : " + p);
    }

    // ------------------------------------------------------------------ analyse

    /** Cartes de l'extension qui demandent un script (pas les Monstres Normaux ni les Fusions sans effet). */
    static boolean needsScript(CardData c) {
        return !c.isNormalMonster() && !(c.isMonster() && c.monster().frame() == MonsterFrame.FUSION);
    }

    /**
     * Script de la carte dans EDOPro (ProjectIgnis), qui suit les décisions officielles : sert à vérifier timing, cibles,
     * coûts et cas limites pendant l'écriture et l'audit de fidélité. Lien seulement, rien n'est copié dans le projet.
     */
    static String referenceUrl(long id) {
        return "https://github.com/ProjectIgnis/CardScripts/blob/master/official/c" + id + ".lua";
    }

    static List<Entry> build(Path root, String set) throws IOException {
        Map<Long, CardData> all = new LinkedHashMap<>();
        List<CardData> target = null;
        try (Stream<Path> files = Files.list(root.resolve(DATA).resolve("cards"))) {
            for (Path f : files.sorted().toList()) {
                List<CardData> cards;
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    cards = CardJsonParser.parseCards(r, f.getFileName().toString()).cards();
                }
                cards.forEach(c -> all.putIfAbsent(c.id(), c));
                if (f.getFileName().toString().equals(set + ".json")) target = cards;
            }
        }
        if (target == null) throw new IllegalArgumentException("pas de cards/" + set + ".json : importer d'abord l'extension (SetImporter)");
        CardScriptRegistry scripts = registry(root);
        Map<Long, String> locations = scriptLocations(root);
        List<CardData> scriptedCards = all.values().stream().filter(c -> scripts.has(c.id()) && needsScript(c)).toList();
        List<Entry> out = new ArrayList<>();
        for (CardData c : target) {
            if (!needsScript(c)) continue;
            List<Similar> sim = scriptedCards.stream().filter(o -> o.id() != c.id())
                    .map(o -> new Similar(o, similarity(c.text(), o.text()), locations.getOrDefault(o.id(), "?")))
                    .filter(x -> x.score() >= 0.25)
                    .sorted(Comparator.comparingDouble(Similar::score).reversed()).limit(3).toList();
            out.add(new Entry(c, batchOf(c), scripts.has(c.id()), sim));
        }
        return out;
    }

    /** Lot de travail : regroupe les cartes qui se scriptent de la même façon. */
    static String batchOf(CardData c) {
        if (c.isSpell()) return "Magies " + c.spellType();
        if (c.isTrap()) return "Pièges " + c.trapType();
        String t = c.text() == null ? "" : c.text().toUpperCase(Locale.ROOT);
        if (t.startsWith("FLIP")) return "Monstres FLIP";
        if (c.monster().frame() == MonsterFrame.RITUAL) return "Monstres Rituels";
        return "Monstres à effet";
    }

    /** Similarité de deux textes (Jaccard sur les mots, nombres remplacés par « # » pour rapprocher 500/1000 dégâts). */
    static double similarity(String a, String b) {
        Set<String> x = words(a), y = words(b);
        if (x.isEmpty() || y.isEmpty()) return 0;
        Set<String> inter = new HashSet<>(x);
        inter.retainAll(y);
        Set<String> union = new HashSet<>(x);
        union.addAll(y);
        return (double) inter.size() / union.size();
    }

    static Set<String> words(String text) {
        Set<String> out = new HashSet<>();
        if (text == null) return out;
        for (String w : text.toLowerCase(Locale.ROOT).replaceAll("\\d+", "#").split("[^a-z#']+"))
            if (w.length() > 2 || w.equals("#")) out.add(w);
        return out;
    }

    /** Tous les scripts existants, chargés par convention de nommage {@code com.ygocraft.cards.<set>.<Set>Scripts}. */
    static CardScriptRegistry registry(Path root) throws IOException {
        CardScriptRegistry r = new CardScriptRegistry();
        Path dir = root.resolve(CARDS_SRC);
        if (!Files.isDirectory(dir)) return r;
        try (Stream<Path> pkgs = Files.list(dir)) {
            for (Path p : pkgs.sorted().toList()) {
                String pkg = p.getFileName().toString();
                String cls = "com.ygocraft.cards." + pkg + "." + Character.toUpperCase(pkg.charAt(0)) + pkg.substring(1) + "Scripts";
                try {
                    Class.forName(cls).getMethod("registerAll", CardScriptRegistry.class).invoke(null, r);
                } catch (ReflectiveOperationException e) {
                    System.err.println("scripts non chargés : " + cls + " (" + e + ")");
                }
            }
        }
        return r;
    }

    /** id de carte → {@code fichier:ligne} de la première mention {@code <id>L} dans les sources des scripts. */
    static Map<Long, String> scriptLocations(Path root) throws IOException {
        Map<Long, String> out = new LinkedHashMap<>();
        Path dir = root.resolve(CARDS_SRC);
        if (!Files.isDirectory(dir)) return out;
        java.util.regex.Pattern id = java.util.regex.Pattern.compile("\\b(\\d{4,9})L\\b");
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path f : files.filter(x -> x.toString().endsWith(".java")).sorted().toList()) {
                List<String> lines = Files.readAllLines(f, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    var m = id.matcher(lines.get(i));
                    String where = CARDS_SRC.resolve(dir.relativize(f)).toString().replace('\\', '/') + ":" + (i + 1);
                    while (m.find()) out.putIfAbsent(Long.parseLong(m.group(1)), where);
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ sorties

    static String markdown(String set, List<Entry> work) {
        StringBuilder sb = new StringBuilder("# Scripts à écrire : " + set.toUpperCase(Locale.ROOT) + "\n\n");
        long todo = work.stream().filter(e -> !e.scripted()).count();
        sb.append(todo).append(" carte(s) à scripter ; ").append(work.size() - todo).append(" déjà scriptée(s) (réimpressions).\n");
        Map<String, List<Entry>> batches = new LinkedHashMap<>();
        work.stream().filter(e -> !e.scripted()).sorted(Comparator.comparing(Entry::batch))
                .forEach(e -> batches.computeIfAbsent(e.batch(), k -> new ArrayList<>()).add(e));
        for (var b : batches.entrySet()) {
            sb.append("\n## ").append(b.getKey()).append(" (").append(b.getValue().size()).append(")\n");
            for (Entry e : b.getValue()) {
                CardData c = e.card();
                sb.append("\n- **").append(c.name()).append("** `").append(c.id()).append("L`");
                if (c.isMonster()) sb.append(" — Niv. ").append(c.monster().level()).append(", ").append(c.monster().attribute())
                        .append(" ").append(c.monster().race()).append(", ").append(c.monster().atk()).append("/").append(c.monster().def());
                sb.append("\n  > ").append(c.text() == null ? "" : c.text().replace("\n", " ")).append('\n');
                sb.append("  - référence des règles (à lire, jamais à copier) : ").append(referenceUrl(c.id())).append('\n');
                for (Similar s : e.similar())
                    sb.append("  - proche (").append(Math.round(s.score() * 100)).append(" %) : ").append(s.card().name())
                            .append(" → `").append(s.location()).append("`\n");
            }
        }
        List<Entry> reprints = work.stream().filter(Entry::scripted).toList();
        if (!reprints.isEmpty()) {
            sb.append("\n## Réimpressions déjà scriptées (vérifier seulement que le texte n'a pas changé)\n\n");
            for (Entry e : reprints) sb.append("- ").append(e.card().name()).append(" `").append(e.card().id()).append("L`\n");
        }
        return sb.toString();
    }

    static String className(String set) { return Character.toUpperCase(set.charAt(0)) + set.substring(1) + "Scripts"; }

    /** Squelettes (jamais d'écrasement d'un fichier existant). @return les fichiers créés */
    static List<Path> scaffold(Path root, String set, List<Entry> work) throws IOException {
        List<Path> created = new ArrayList<>();
        String cls = className(set), code = set.toUpperCase(Locale.ROOT);
        Path src = root.resolve(CARDS_SRC).resolve(set).resolve(cls + ".java");
        if (!Files.exists(src)) {
            StringBuilder sb = new StringBuilder();
            sb.append("package com.ygocraft.cards.").append(set).append(";\n\n")
              .append("import com.ygocraft.engine.effect.CardScriptRegistry;\n")
              .append("import com.ygocraft.engine.effect.EffectDefinition;\n")
              .append("import com.ygocraft.engine.effect.EffectType;\n")
              .append("import com.ygocraft.engine.effect.Filters;\n")
              .append("import com.ygocraft.engine.effect.SimpleScript;\n\n")
              .append("/**\n * Scripts de ").append(code).append(". Écrit par lots ; une carte n'est scriptée que si TOUT son texte\n")
              .append(" * (version actuelle, affichée par le mod) est géré.\n */\n")
              .append("public final class ").append(cls).append(" {\n    private ").append(cls).append("() {}\n\n")
              .append("    /** IDs des cartes à effet de ").append(code).append(" déjà scriptées (suivi des lots, tests). */\n")
              .append("    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();\n\n")
              .append("    public static void registerAll(CardScriptRegistry r) {\n        registerBatchA(r);\n    }\n\n")
              .append("    /** Lot A. */\n    static void registerBatchA(CardScriptRegistry r) {\n");
            for (Entry e : work) {
                if (e.scripted()) continue;
                sb.append("        // ").append(e.card().name()).append(" (").append(e.card().id()).append("L) — ")
                  .append(e.card().text() == null ? "" : e.card().text().replace("\n", " ")).append("\n");
            }
            sb.append("    }\n\n    static void add(CardScriptRegistry r, SimpleScript s) {\n")
              .append("        r.register(s);\n        SCRIPTED.add(s.cardId());\n    }\n}\n");
            Files.createDirectories(src.getParent());
            Files.writeString(src, wrapComments(sb.toString()), StandardCharsets.UTF_8);
            created.add(src);
        }
        Path test = root.resolve("core/src/test/java/com/ygocraft/core").resolve(code.charAt(0) + set.substring(1) + "ScriptCoverageTest.java");
        if (!Files.exists(test)) {
            String t = """
                    package com.ygocraft.core;

                    import com.ygocraft.core.catalog.CardJsonParser;
                    import com.ygocraft.engine.card.CardData;
                    import com.ygocraft.engine.card.MonsterFrame;
                    import com.ygocraft.engine.effect.CardScriptRegistry;
                    import org.junit.jupiter.api.Test;

                    import java.io.Reader;
                    import java.nio.charset.StandardCharsets;
                    import java.nio.file.Files;
                    import java.util.List;

                    import static org.junit.jupiter.api.Assertions.*;

                    /** Toutes les cartes à effet de @CODE@ (Magies, Pièges, monstres à effet) ont un script. */
                    class @Name@ScriptCoverageTest {
                        @Test
                        void every@Name@EffectCardHasAScript() throws Exception {
                            List<CardData> cards;
                            try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/@set@.json"), StandardCharsets.UTF_8)) {
                                cards = CardJsonParser.parseCards(r, "cards/@set@.json").cards();
                            }
                            CardScriptRegistry scripts = new CardScriptRegistry();
                            // TODO : enregistrer ici les scripts de TOUTES les extensions précédentes, puis :
                            com.ygocraft.cards.@set@.@Cls@.registerAll(scripts);
                            List<String> missing = cards.stream()
                                    .filter(c -> !c.isNormalMonster() && !(c.isMonster() && c.monster().frame() == MonsterFrame.FUSION))
                                    .filter(c -> !scripts.has(c.id()))
                                    .map(c -> c.id() + " " + c.name()).toList();
                            assertTrue(missing.isEmpty(), () -> "cartes @CODE@ sans script : " + missing);
                        }
                    }
                    """.replace("@CODE@", code).replace("@set@", set).replace("@Cls@", cls)
                    .replace("@Name@", code.charAt(0) + set.substring(1));
            Files.createDirectories(test.getParent());
            Files.writeString(test, t, StandardCharsets.UTF_8);
            created.add(test);
        }
        return created;
    }

    /** Coupe les longues lignes de commentaire (texte des cartes) à 120 colonnes. */
    static String wrapComments(String src) {
        StringBuilder out = new StringBuilder();
        for (String line : src.split("\n", -1)) {
            if (!line.stripLeading().startsWith("// ") || line.length() <= 120) { out.append(line).append('\n'); continue; }
            String indent = line.substring(0, line.indexOf("//")) + "// ";
            StringBuilder cur = new StringBuilder(indent);
            for (String w : line.substring(indent.length()).split(" ")) {
                if (cur.length() + w.length() + 1 > 120 && cur.length() > indent.length()) {
                    out.append(cur.toString().stripTrailing()).append('\n');
                    cur = new StringBuilder(indent);
                }
                cur.append(w).append(' ');
            }
            out.append(cur.toString().stripTrailing()).append('\n');
        }
        return out.substring(0, out.length() - 1);
    }
}
