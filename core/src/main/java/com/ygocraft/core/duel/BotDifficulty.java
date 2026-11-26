package com.ygocraft.core.duel;

/**
 * Niveau de jeu des duellistes bots (étape 23b). Clé de traduction : {@code ygocraft.bot.difficulty.<nom en minuscules>}.
 * <ul>
 *   <li>{@link #BEGINNER} : joue au hasard (monstre, cibles, attaques), ne répond jamais, garde ses Pièges en main ;</li>
 *   <li>{@link #CONFIRMED} : le bot historique — meilleur monstre, attaques rentables, Pièges posés, répond si l'effet
 *       vise l'adversaire ;</li>
 *   <li>{@link #EXPERT} : se protège (pose en défense un monstre trop faible), meilleurs sacrifices et cibles (la plus
 *       grosse menace), attaques ordonnées (le plus petit attaquant suffisant), Pièges gardés pour les attaques et
 *       les invocations adverses, repasse en défense ses monstres exposés ;</li>
 *   <li>{@link #MASTER} : Expert + coup de grâce calculé (attaques directes d'abord quand elles suffisent), défausse
 *       raisonnée, Retournements opportuns, répond aux activations adverses avec ses Contre-Pièges.</li>
 * </ul>
 * Aucun niveau ne « triche » : les cartes face verso adverses sont estimées (1500), jamais lues.
 */
public enum BotDifficulty {
    BEGINNER, CONFIRMED, EXPERT, MASTER;

    public String translationKey() { return "ygocraft.bot.difficulty." + name().toLowerCase(java.util.Locale.ROOT); }

    public boolean atLeast(BotDifficulty other) { return ordinal() >= other.ordinal(); }
}
