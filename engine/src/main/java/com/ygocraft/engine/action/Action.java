package com.ygocraft.engine.action;

import java.util.List;

/**
 * Intention d'un joueur. C'est exactement ce que le client envoie au serveur (après
 * sérialisation) : le moteur valide TOUT, le client ne décide jamais du résultat.
 * Les cartes sont désignées par leur {@code uid} de duel, jamais par leur ID de carte.
 */
public sealed interface Action {

    /** Zone non précisée : le moteur prend la première libre. */
    int ANY_ZONE = -1;

    /**
     * Invocation Normale ; si {@code tributeUids} non vide → Invocation Sacrifice.
     * {@code zone} = case choisie (glisser-déposer) ou {@link #ANY_ZONE}.
     */
    record NormalSummon(int handUid, List<Integer> tributeUids, int zone) implements Action {
        public NormalSummon { tributeUids = List.copyOf(tributeUids); }
        public NormalSummon(int handUid, List<Integer> tributeUids) { this(handUid, tributeUids, ANY_ZONE); }
    }

    /** Pose d'un monstre en Verso DEF (avec sacrifices si Niveau 5+). */
    record SetMonster(int handUid, List<Integer> tributeUids, int zone) implements Action {
        public SetMonster { tributeUids = List.copyOf(tributeUids); }
        public SetMonster(int handUid, List<Integer> tributeUids) { this(handUid, tributeUids, ANY_ZONE); }
    }

    /** Invocation par Retournement (Flip Summon) d'un monstre Verso DEF. */
    record FlipSummon(int uid) implements Action {}

    /** Changement de position manuel (Recto ATK ↔ Recto DEF). */
    record ChangePosition(int uid) implements Action {}

    /** Pose d'une Magie/Piège face verso. */
    record SetSpellTrap(int handUid, int zone) implements Action {
        public SetSpellTrap(int handUid) { this(handUid, ANY_ZONE); }
    }

    /** Activation d'une carte ou d'un effet ; les cibles correspondent à la partie avant « ; ». */
    record Activate(int uid, String effectKey, List<Integer> targetUids) implements Action {
        public Activate { targetUids = List.copyOf(targetUids); }
    }

    /** Déclaration d'attaque ; {@code targetUid = -1} = attaque directe. */
    record DeclareAttack(int attackerUid, int targetUid) implements Action {
        public static final int DIRECT = -1;
    }

    /** Passer la priorité / ne pas répondre. */
    record Pass() implements Action {}

    /** Passer à la phase suivante (joueur du tour, chaîne vide). */
    record NextPhase() implements Action {}

    record Surrender() implements Action {}

    /** Défausse pour la limite de main (6) en End Phase : exactement le nombre de cartes demandé. */
    record Discard(List<Integer> handUids) implements Action {
        public Discard { handUids = List.copyOf(handUids); }
    }

    /** Réponse à un choix demandé pendant la résolution d'un effet (cartes désignées par leur uid). */
    record Select(List<Integer> uids) implements Action {
        public Select { uids = List.copyOf(uids); }
    }

    /**
     * Activer un monstre Pendule de la main comme Échelle Pendule, dans la zone Pendule de gauche ({@code zone = 0})
     * ou de droite ({@code zone = 4}). Comme une Magie sans effet, cela ne crée pas de chaîne.
     */
    record ActivatePendulumScale(int handUid, int zone) implements Action {}

    /**
     * Invocation Synchro, Xyz ou Lien du monstre {@code extraUid} (Extra Deck) avec ces matériels (monstres face recto
     * contrôlés). La mécanique est déduite du cadre de la carte. {@code zone} = case voulue ou {@link #ANY_ZONE}.
     */
    record ProcedureSummon(int extraUid, List<Integer> materialUids, int zone) implements Action {
        /** {@code extraUid} : « un monstre de mon Deck » (Familiar-Possessed) ; le moteur demande lequel, puis ses matériels. */
        public static final int FROM_DECK = -1;
        public ProcedureSummon { materialUids = List.copyOf(materialUids); }
    }

    /** Invocation Pendule (une fois par tour) : monstres de la main et/ou Pendules face recto de l'Extra Deck. */
    record PendulumSummon(List<Integer> uids, List<Integer> zones) implements Action {
        public PendulumSummon { uids = List.copyOf(uids); zones = List.copyOf(zones); }
        /** Sans cases : le moteur les attribue (bots). Sinon {@code zones.get(i)} est la case de {@code uids.get(i)}. */
        public PendulumSummon(List<Integer> uids) { this(uids, List.of()); }
    }
}
