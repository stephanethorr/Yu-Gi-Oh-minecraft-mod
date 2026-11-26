package com.ygocraft.engine.chain;

import com.ygocraft.engine.card.SpellSpeed;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Pile de chaîne LIFO : le dernier maillon ajouté est le premier résolu.
 */
public final class Chain {
    private final Deque<ChainLink> stack = new ArrayDeque<>();

    public boolean isEmpty() { return stack.isEmpty(); }

    /** Remplace un maillon (même position dans la chaîne), ex. Fairy's Hand Mirror qui change sa cible. */
    public void replace(ChainLink old, ChainLink replacement) {
        java.util.List<ChainLink> all = new java.util.ArrayList<>(stack);       // du dessus vers le bas
        int i = all.indexOf(old);
        if (i < 0) return;
        all.set(i, replacement);
        stack.clear();
        for (int k = all.size() - 1; k >= 0; k--) stack.push(all.get(k));
    }
    public int size() { return stack.size(); }
    public ChainLink top() { return stack.peek(); }
    public int nextNumber() { return stack.size() + 1; }

    /** Vitesse du dernier maillon, {@code null} si chaîne vide. */
    public SpellSpeed topSpeed() { return stack.isEmpty() ? null : stack.peek().speed(); }

    /** Un effet de cette vitesse peut-il être ajouté maintenant ? */
    public boolean accepts(SpellSpeed speed) { return speed.canBeChainedTo(topSpeed()); }

    public void push(ChainLink link) {
        if (!accepts(link.speed()))
            throw new IllegalStateException("Spell Speed " + link.speed() + " cannot respond to " + topSpeed());
        stack.push(link);
    }


    /**
     * Déclencheurs simultanés (SEGOC) : ils forment une même chaîne quelle que soit leur vitesse
     * (deux effets FLIP de vitesse 1 peuvent se suivre).
     */
    public void pushSimultaneous(ChainLink link) { stack.push(link); }
    public ChainLink pop() { return stack.pop(); }

    /** Maillons du premier (CL1) au dernier. */
    public List<ChainLink> links() {
        List<ChainLink> l = new ArrayList<>(stack);
        Collections.reverse(l);
        return l;
    }
}
