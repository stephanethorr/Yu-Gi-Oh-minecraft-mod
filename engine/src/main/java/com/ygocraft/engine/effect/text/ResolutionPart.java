package com.ygocraft.engine.effect.text;

/** Morceau de résolution et son lien avec le morceau précédent. */
public record ResolutionPart(String text, ResolutionLink linkToPrevious) {}
