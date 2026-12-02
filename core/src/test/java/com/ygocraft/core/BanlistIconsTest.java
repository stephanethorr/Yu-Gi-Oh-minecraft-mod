package com.ygocraft.core;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.config.ServerConfigParser;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.rules.Banlist;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Icônes de la liste de cartes interdites / limitées (Classeur, constructeur de deck) : statut et envoi au client. */
class BanlistIconsTest {

    private static final long RAIGEKI = 12580477L, POT_OF_GREED = 55144522L, NOBLEMAN = 71044499L, KURIBOH = 40640057L;
    private static final Banlist LIST = new Banlist(Set.of(RAIGEKI), Set.of(POT_OF_GREED), Set.of(NOBLEMAN));

    @Test
    void listedLimitGivesTheIconOfEachCard() {
        assertEquals(0, LIST.listedLimit(RAIGEKI), "interdite : rond rouge barré");
        assertEquals(1, LIST.listedLimit(POT_OF_GREED), "limitée : « 1 »");
        assertEquals(2, LIST.listedLimit(NOBLEMAN), "semi-limitée : « 2 »");
        assertEquals(-1, LIST.listedLimit(KURIBOH), "hors liste : pas d'icône");
        assertTrue(Banlist.NONE.isEmpty());
        assertFalse(LIST.isEmpty());
    }

    @Test
    void banlistStateSurvivesTheCodec() {
        var msg = new Message.BanlistState(LIST);
        assertEquals(msg, ProtocolCodec.decode(ProtocolCodec.encode(msg)));
        assertEquals(new Message.BanlistState(Banlist.NONE), ProtocolCodec.decode(ProtocolCodec.encode(new Message.BanlistState(null))));
    }

    @Test
    void playersSeeOnlyTheListTheServerEnforces() {
        String json = """
                { "banlist": { "enforce_in_duels": %s, "forbidden": [12580477], "limited": [55144522], "semi_limited": [71044499] } }
                """;
        ServerConfig enforced = ServerConfigParser.parse(new StringReader(json.formatted("true"))).config();
        assertEquals(LIST, enforced.effectiveBanlist());
        ServerConfig loose = ServerConfigParser.parse(new StringReader(json.formatted("false"))).config();
        assertEquals(Banlist.NONE, loose.effectiveBanlist(), "liste non appliquée : aucune icône (elle ne refuse aucun deck)");
        ServerConfig swapped = loose.withBanlist(new Banlist(Set.of(KURIBOH), Set.of(), Set.of()), true);
        assertEquals(0, swapped.effectiveBanlist().listedLimit(KURIBOH));
        assertEquals(loose.deckRules(), swapped.deckRules(), "le reste de la config est gardé");
        assertEquals(loose.economy(), swapped.economy());
    }
}
