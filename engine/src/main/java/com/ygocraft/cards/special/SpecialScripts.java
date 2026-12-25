package com.ygocraft.cards.special;

import com.ygocraft.engine.effect.CardScriptRegistry;

/**
 * Scripts des cartes sorties d'abord dans un produit spécial (decks de démarrage et de structure, packs de tournoi,
 * promos), un fichier par lot de produits, dans l'ordre de sortie ({@code docs/worklists/ordre_chronologique.md}).
 */
public final class SpecialScripts {
    private SpecialScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        SpecialScriptsA.register(r);
        SpecialScriptsB.register(r);
        SpecialScriptsC.register(r);
        SpecialScriptsD.register(r);
        SpecialScriptsE.register(r);
        SpecialScriptsF.register(r);
        SpecialScriptsG.register(r);
        SpecialScriptsH.register(r);
        SpecialScriptsI.register(r);
        SpecialScriptsJ.register(r);
        SpecialScriptsK.register(r);
        SpecialScriptsL.register(r);
        SpecialScriptsM.register(r);
        SpecialScriptsN.register(r);
        SpecialScriptsO.register(r);
        SpecialScriptsP.register(r);
        SpecialScriptsQ.register(r);
        SpecialScriptsR.register(r);
        SpecialScriptsS.register(r);
        SpecialScriptsT.register(r);
        SpecialScriptsU.register(r);
        SpecialScriptsV.register(r);
        SpecialScriptsW.register(r);
        SpecialScriptsY.register(r);
        SpecialScriptsX.register(r);
        SpecialScriptsAD.register(r);
        SpecialScriptsZ.register(r);
        SpecialScriptsAA.register(r);
        SpecialScriptsAB.register(r);
        SpecialScriptsLot04.register(r);
        SpecialScriptsLot01.register(r);
        SpecialScriptsLot03.register(r);
        SpecialScriptsLot06.register(r);
        SpecialScriptsLot05.register(r);
        SpecialScriptsLot08.register(r);
        SpecialScriptsLot02.register(r);
        SpecialScriptsLot10.register(r);
        SpecialScriptsSynchro.register(r);
        SpecialScriptsLot11.register(r);
        SpecialScriptsLot12.register(r);
        SpecialScripts10A.register(r);
        SpecialScripts10B.register(r);
        SpecialScripts10C.register(r);
        SpecialScripts10D.register(r);
        SpecialScripts10E.register(r);
        SpecialScripts10F.register(r);
        SpecialScripts10G.register(r);
        SpecialScripts10H.register(r);
        SpecialScriptsYs11.register(r);
    }
}
