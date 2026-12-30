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
    public static int limit(long cardId) {
        Banlist list = current;
        if (list != namedFor) {                 // recalculé quand la liste change
            java.util.Map<String, Integer> out = new java.util.HashMap<>();
            for (var ids : java.util.List.of(list.forbidden(), list.limited(), list.semiLimited()))
                for (long id : ids) {
                    String name = ClientCardData.limitName(id);
                    if (name != null) out.merge(name, list.listedLimit(id), Math::min);
                }
            named = out;
            namedFor = list;
        }
        String name = ClientCardData.limitName(ClientCardData.ruleId(cardId));
        return name == null ? -1 : named.getOrDefault(name, -1);
    }

    private static Banlist namedFor;
    private static java.util.Map<String, Integer> named = java.util.Map.of();
}
