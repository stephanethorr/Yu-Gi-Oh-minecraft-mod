package com.ygocraft.mod.client.data;

import com.ygocraft.core.rules.Banlist;

/**
 * Liste de cartes interdites / limitées du serveur auquel on est connecté ({@code Message.BanlistState}), pour les
 * icônes des cartes. Thread client ; remise à zéro à chaque connexion.
 */
public final class ClientBanlist {
    private ClientBanlist() {}

    private static volatile Banlist current = Banlist.NONE;

    public static Banlist get() { return current; }

    public static void set(Banlist banlist) { current = banlist == null ? Banlist.NONE : banlist; }

    /** 0 = interdite, 1 = limitée, 2 = semi-limitée, -1 = pas d'icône. */
    public static int limit(long cardId) { return current.listedLimit(ClientCardData.ruleId(cardId)); }
}
