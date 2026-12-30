package com.ygocraft.core.duel;

/**
 * Niveau de jeu des duellistes bots (étape 23b). Clé de traduction : {@code ygocraft.bot.difficulty.<nom en minuscules>}.
 * Aucun niveau ne fait d'erreur grossière (combat perdant, effet contre soi, carte gaspillée) : la difficulté vient de la
 * planification.
 * <ul>
 *   <li>{@link #BEGINNER} : attaques dans le désordre et parfois oubliées, Magies pas toujours vues, Pièges joués à la
 *       première occasion ;</li>
 *   <li>{@link #CONFIRMED} : toutes les attaques rentables, la plus grosse cible d'abord ;</li>
 *   <li>{@link #EXPERT} : plus petit attaquant suffisant, sonde les monstres Posés, cache ses petits monstres au premier
 *       tour, garde Pièges et destructions de masse pour les vraies menaces, Retournements ;</li>
 *   <li>{@link #MASTER} : Expert, sonde plus hardiment, échange à égalité contre les grosses menaces, Contre-Pièges
 *       d'abord, deck d'archétype ;</li>
 *   <li>{@link #LEGEND} : Maître, et il planifie ses attaques (létal compris), ordonne ses cartes (pioche, puis
 *       destructions, puis Invocation, puis Équipements), active les effets de ses monstres, garde les pièges de masse
 *       pour les attaques groupées, et joue le deck le plus fort permis par les déblocages et la banlist. Le Gardien du
 *       Royaume des ombres joue à ce niveau ; aucun duelliste errant.</li>
 * </ul>
 * Aucun niveau ne « triche » : les cartes face verso adverses sont estimées (1500), jamais lues.
 */
public enum BotDifficulty {
    BEGINNER, CONFIRMED, EXPERT, MASTER, LEGEND;

    public String translationKey() { return "ygocraft.bot.difficulty." + name().toLowerCase(java.util.Locale.ROOT); }

    public boolean atLeast(BotDifficulty other) { return ordinal() >= other.ordinal(); }
}
