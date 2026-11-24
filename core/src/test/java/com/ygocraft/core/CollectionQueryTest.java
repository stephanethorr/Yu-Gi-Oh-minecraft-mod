package com.ygocraft.core;

import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.profile.CollectionQuery;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CollectionQueryTest {

    @Test
    void filtersSortsAndPaginatesTheRealSet() throws Exception {
        InMemoryCardCatalog lob = LobDataAndBotTest.loadLob();
        Map<Long, Integer> all = new HashMap<>();
        lob.printingsInSet("LOB").forEach(p -> all.put(p.cardId(), 2));

        CollectionQuery.Page first = CollectionQuery.query(all, lob, CollectionQuery.Filter.ALL, 0);
        assertEquals(126, first.matching());
        assertEquals(4, first.pageCount(), "126 cartes / 40 par page");
        assertEquals(40, first.entries().size());
        assertEquals(252, first.totalCards());
        assertTrue(lob.get(first.entries().getFirst().cardId()).isMonster(), "les monstres d'abord");

        CollectionQuery.Page last = CollectionQuery.query(all, lob, CollectionQuery.Filter.ALL, 99);
        assertEquals(3, last.page(), "page hors limites ramenée à la dernière");
        assertEquals(6, last.entries().size());

        CollectionQuery.Page dragons = CollectionQuery.query(all, lob, new CollectionQuery.Filter("dragon", "monster"), 0);
        assertTrue(dragons.matching() >= 3);
        assertTrue(dragons.entries().stream().allMatch(e -> lob.get(e.cardId()).name().toLowerCase().contains("dragon")));

        CollectionQuery.Page traps = CollectionQuery.query(all, lob, new CollectionQuery.Filter("", "trap"), 0);
        assertEquals(3, traps.matching(), "LOB contient 3 Pièges");
    }

    @Test
    void collectionMessagesSurviveTheCodec() {
        Message.CollectionPage page = new Message.CollectionPage(true, 1, 4, 126, 252, 126, 500, "dra", "monster",
                List.of(new Message.CollectionEntry(89631139L, 3)));
        assertEquals(page, ProtocolCodec.decode(ProtocolCodec.encode(page)));
        Message.CollectionRequest req = new Message.CollectionRequest(2, "blue", "all");
        assertEquals(req, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(req)));
    }
}
