package com.ygocraft.mod.client.duel;

import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.core.settings.ClientSettings;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Traduit une {@link DuelPrompt} en invite « style Master Duel » : titre, boutons explicites,
 * cartes en surbrillance, passage automatique optionnel. Aucune règle de jeu ici : uniquement
 * de la présentation, d'après ce que le serveur a autorisé.
 */
public final class ResponsePrompt {
    private ResponsePrompt() {}

    public enum ButtonAction { CHOOSE_CARD, PASS, ACTIVATE_TRIGGER, DECLINE_TRIGGER, NEXT_PHASE }

    public record Button(String labelKey, ButtonAction action) {}

    /**
     * @param modal            true = fenêtre centrale bloquante (réponse attendue), false = barre discrète
     * @param highlightedUids  cartes à faire briller (vide si l'aide est désactivée)
     * @param autoPassDelayMs  &gt; 0 : envoyer « Passer » automatiquement après ce délai
     */
    public record PromptUi(String titleKey, String detailKey, boolean modal, List<Button> buttons,
                           Set<Integer> highlightedUids, int secondsLeft, long autoPassDelayMs) {
        public static final PromptUi NONE = new PromptUi(null, null, false, List.of(), Set.of(), 0, 0);
    }

    public static PromptUi build(DuelPrompt p, ClientSettings settings, RandomGenerator rng) {
        if (p == null) return PromptUi.NONE;
        Set<Integer> highlight = new LinkedHashSet<>();
        if (settings.highlightPlayable()) for (ActivatableEffect e : p.activatable()) highlight.add(e.uid());
        boolean hasOptions = !p.activatable().isEmpty();
        List<Button> buttons = new ArrayList<>();

        return switch (p.kind()) {
            case RESPOND -> {
                if (hasOptions) buttons.add(new Button("ygocraft.prompt.choose_card", ButtonAction.CHOOSE_CARD));
                buttons.add(new Button("ygocraft.prompt.pass", ButtonAction.PASS));
                // délai ALÉATOIRE : l'adversaire ne peut pas deviner qu'on n'avait aucune option
                long auto = !hasOptions && settings.autoPassWhenNone() ? 600 + rng.nextLong(900) : 0;
                yield new PromptUi(hasOptions ? "ygocraft.prompt.respond.title" : "ygocraft.prompt.respond.none",
                        triggerKey(p.trigger()), settings.responsePrompts(), buttons, highlight, p.deadlineSeconds(), auto);
            }
            case TRIGGER -> {
                buttons.add(new Button("ygocraft.prompt.activate", ButtonAction.ACTIVATE_TRIGGER));
                if (p.optional()) buttons.add(new Button("ygocraft.prompt.decline", ButtonAction.DECLINE_TRIGGER));
                if (settings.highlightPlayable())
                    for (ActivatableEffect e : p.activatable()) highlight.addAll(e.targetCandidates());
                yield new PromptUi("ygocraft.prompt.trigger.title", null, true, buttons, highlight, p.deadlineSeconds(), 0);
            }
            case OPEN -> {
                buttons.add(new Button("ygocraft.prompt.next_phase", ButtonAction.NEXT_PHASE));
                yield new PromptUi("ygocraft.prompt.your_turn", null, false, buttons, highlight, p.deadlineSeconds(), 0);
            }
            case WAIT -> new PromptUi("ygocraft.prompt.wait", null, false, List.of(), Set.of(), p.deadlineSeconds(), 0);
            case OVER -> PromptUi.NONE;
            case DISCARD -> new PromptUi("ygocraft.prompt.discard", null, true, List.of(), highlight, p.deadlineSeconds(), 0);
            case SELECT -> new PromptUi(p.trigger(), null, true, List.of(), Set.of(), p.deadlineSeconds(), 0);
        };
    }

    /** "summon:12" → "ygocraft.prompt.trigger.summon" (le uid sert à pointer la carte à l'écran). */
    static String triggerKey(String trigger) {
        if (trigger == null) return null;
        int colon = trigger.indexOf(':');
        return "ygocraft.prompt.trigger." + (colon < 0 ? trigger : trigger.substring(0, colon));
    }
}
