package com.ygocraft.core;

import com.ygocraft.core.economy.SurplusSale;
import com.ygocraft.core.profile.CollectionQuery;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SurplusSaleTest {
    static final long BLUE_EYES = 89631139L, DARK_MAGICIAN = 46986414L, KURIBOH = 40640057L;

    private static PlayerProfile profile(long wallet) {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        p.lock().lock();
        try {
            p.setWallet(wallet);
            p.addCards(BLUE_EYES, 7);       // 4 en trop
            p.addCards(DARK_MAGICIAN, 3);   // pile 3 : rien à vendre
            p.addCards(KURIBOH, 5);         // 2 en trop
        } finally {
            p.lock().unlock();
        }
        return p;
    }

    @Test
    void onlyCopiesBeyondThreeCanBeSoldOneByOne() {
        PlayerProfile p = profile(10);
        assertEquals(6, SurplusSale.totalSurplus(p.collectionView()));
        var r = SurplusSale.sell(p, BLUE_EYES, false, id -> false, 1000);
        assertNull(r.errorKey());
        assertEquals(1, r.sold());
        assertEquals(6, p.count(BLUE_EYES));
        assertEquals(11, p.wallet(), "1 point par exemplaire");
        assertEquals("ygocraft.binder.sell.not_surplus", SurplusSale.sell(p, DARK_MAGICIAN, false, id -> false, 1000).errorKey());
        assertEquals(3, p.count(DARK_MAGICIAN));
        assertEquals("ygocraft.binder.sell.not_surplus", SurplusSale.sell(p, 12345L, false, id -> false, 1000).errorKey(),
                "carte non possédée");
    }

    @Test
    void sellingAWholeCardOrEverythingKeepsThreeOfEach() {
        PlayerProfile p = profile(0);
        var one = SurplusSale.sell(p, KURIBOH, true, id -> false, 1000);
        assertEquals(2, one.sold());
        assertEquals(3, p.count(KURIBOH));
        var all = SurplusSale.sellAll(p, id -> false, 1000);
        assertEquals(4, all.sold());
        assertEquals(4, all.credited());
        assertEquals(3, p.count(BLUE_EYES));
        assertEquals(3, p.count(DARK_MAGICIAN));
        assertEquals(6, p.wallet());
        assertEquals(0, SurplusSale.totalSurplus(p.collectionView()));
        assertEquals("ygocraft.binder.sell.nothing", SurplusSale.sellAll(p, id -> false, 1000).errorKey());
    }

    @Test
    void lockedCardsAndTheBalanceCapAreRespected() {
        PlayerProfile p = profile(998);
        assertEquals("ygocraft.binder.sell.in_trade", SurplusSale.sell(p, BLUE_EYES, false, id -> id == BLUE_EYES, 1000).errorKey());
        var all = SurplusSale.sellAll(p, id -> false, 1000);
        assertEquals(2, all.sold(), "seulement ce qui rentre sous le plafond");
        assertEquals(1000, p.wallet());
        assertEquals(15 - 2, p.totalCards());
        assertEquals("ygocraft.binder.sell.cap", SurplusSale.sell(p, BLUE_EYES, false, id -> false, 1000).errorKey());
        assertEquals("ygocraft.binder.sell.cap", SurplusSale.sellAll(p, id -> false, 1000).errorKey());
    }

    @Test
    void duelMarkersAndRevealsSurviveTheCodec() {
        var view = new com.ygocraft.engine.state.DuelView(0, 3, 1, "MAIN1", List.of(8000, 7000), List.of(5, 4), List.of(30, 31),
                List.of(0, 0), List.of(), List.of(), List.of(new com.ygocraft.engine.state.DuelView.Marker(12,
                com.ygocraft.engine.state.DuelView.Marker.TURNS_LEFT, 2)));
        var snap = new Message.DuelSnapshot("d", 4, view, List.of(new com.ygocraft.engine.event.DuelEvent.CardRevealed(1, 7, BLUE_EYES)));
        assertEquals(snap, ProtocolCodec.decode(ProtocolCodec.encode(snap)));
    }

    @Test
    void saleMessagesSurviveTheCodec() {
        var req = new Message.SellSurplus(BLUE_EYES, true, false);
        assertEquals(req, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(req)));
        var sold = new Message.SurplusSold(4, 4, "");
        assertEquals(sold, ProtocolCodec.decode(ProtocolCodec.encode(sold)));
        var page = new Message.CollectionPage(false, 0, 1, 1, 7, 1, 10, CollectionQuery.Filter.ALL, Set.of(), Set.of(), Set.of(),
                List.of(new Message.CollectionEntry(BLUE_EYES, 7)), Set.of(), Set.of(), 4);
        assertEquals(page, ProtocolCodec.decode(ProtocolCodec.encode(page)));
    }
}
