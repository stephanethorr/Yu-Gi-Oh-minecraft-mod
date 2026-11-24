package com.ygocraft.engine.effect.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Découpe un texte d'effet selon la ponctuation PSCT (Problem-Solving Card Text) :
 * <ul>
 *   <li>« . » sépare les phrases/effets (hors guillemets et parenthèses) ;</li>
 *   <li>« : » : ce qui précède est la condition d'activation / le déclencheur / le timing ;</li>
 *   <li>« ; » : ce qui précède est le coût et/ou le ciblage, ce qui suit est la résolution ;</li>
 *   <li>dans la résolution, « and if you do », « then », « also, after that », « also », « and »
 *       expriment des liens de dépendance/séquence/simultanéité ({@link ResolutionLink}).</li>
 * </ul>
 * Le résultat sert à l'affichage (couleurs coût/cible/résolution) et à la validation des scripts ;
 * il ne remplace pas le script Java, qui reste la vérité du comportement.
 */
public final class EffectTextParser {
    private EffectTextParser() {}

    private static final Pattern LINKS = Pattern.compile(
            ",?\\s*\\b(and if you do|also, after that|then|also)\\b,?\\s+",
            Pattern.CASE_INSENSITIVE);

    public static ParsedEffect parse(String text) {
        List<EffectClause> clauses = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        for (String sentence : splitTopLevel(text, '.', notes)) {
            String s = sentence.strip();
            if (s.isEmpty()) continue;
            clauses.add(parseClause(s));
        }
        return new ParsedEffect(text, List.copyOf(clauses), List.copyOf(notes));
    }

    static EffectClause parseClause(String sentence) {
        int colon = indexTopLevel(sentence, ':', 0);
        String condition = colon >= 0 ? sentence.substring(0, colon).strip() : null;
        String rest = colon >= 0 ? sentence.substring(colon + 1).strip() : sentence;

        int semi = lastIndexTopLevel(rest, ';');
        String costOrTarget = semi >= 0 ? rest.substring(0, semi).strip() : null;
        String resolutionText = semi >= 0 ? rest.substring(semi + 1).strip() : rest;

        String lower = sentence.toLowerCase(Locale.ROOT);
        boolean optional = lower.contains("you can");
        boolean canMissTiming = condition != null && optional
                && condition.toLowerCase(Locale.ROOT).startsWith("when");
        boolean opt = lower.contains("once per turn");
        boolean hardOpt = lower.contains("you can only use this effect") || lower.contains("you can only activate");

        return new EffectClause(sentence, condition, costOrTarget, splitResolution(resolutionText),
                optional, canMissTiming, opt, hardOpt);
    }

    static List<ResolutionPart> splitResolution(String text) {
        List<ResolutionPart> parts = new ArrayList<>();
        Matcher m = LINKS.matcher(text);
        int last = 0;
        ResolutionLink link = ResolutionLink.FIRST;
        while (m.find()) {
            String piece = text.substring(last, m.start()).strip();
            if (!piece.isEmpty()) parts.add(new ResolutionPart(piece, link));
            link = ResolutionLink.fromKeyword(m.group(1));
            last = m.end();
        }
        String tail = text.substring(last).strip();
        if (!tail.isEmpty()) parts.add(new ResolutionPart(tail, link));
        return List.copyOf(parts);
    }

    // ---- outils de découpe respectant "guillemets" et (parenthèses) ----

    static List<String> splitTopLevel(String text, char sep, List<String> notesOut) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int paren = 0;
        boolean quote = false;
        StringBuilder note = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '"') quote = !quote;
            if (!quote && ch == '(') { paren++; if (paren == 1) { note.setLength(0); continue; } }
            if (!quote && ch == ')' && paren > 0) {
                paren--;
                if (paren == 0) { notesOut.add(note.toString().strip()); continue; }
            }
            if (paren > 0) { note.append(ch); continue; }
            boolean endOfSentence = ch == sep && !quote
                    && (i + 1 >= text.length() || Character.isWhitespace(text.charAt(i + 1)));
            if (endOfSentence) { out.add(cur.toString()); cur.setLength(0); }
            else cur.append(ch);
        }
        if (!cur.isEmpty()) out.add(cur.toString());
        return out;
    }

    static int indexTopLevel(String s, char target, int from) {
        boolean quote = false;
        int paren = 0;
        for (int i = from; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '"') quote = !quote;
            else if (!quote && ch == '(') paren++;
            else if (!quote && ch == ')') paren--;
            else if (!quote && paren == 0 && ch == target) return i;
        }
        return -1;
    }

    static int lastIndexTopLevel(String s, char target) {
        int idx = -1, i = -1;
        while ((i = indexTopLevel(s, target, i + 1)) >= 0) idx = i;
        return idx;
    }
}
