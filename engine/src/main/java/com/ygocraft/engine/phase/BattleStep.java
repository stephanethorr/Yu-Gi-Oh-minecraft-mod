package com.ygocraft.engine.phase;

/**
 * Étapes de la Battle Phase. On revient à {@link #BATTLE} après chaque Damage Step
 * tant que le joueur déclare des attaques ; {@link #END} mène à la Main Phase 2.
 */
public enum BattleStep { START, BATTLE, DAMAGE, END }
