package com.ygocraft.engine.state;

/** Accès réservé aux tests (même paquet) : mettre un état précis sans passer par le moteur. */
public final class StateTestAccess {
    private StateTestAccess() {}

    public static void setLifePoints(PlayerState p, int lp) { p.lifePoints = lp; }
}
