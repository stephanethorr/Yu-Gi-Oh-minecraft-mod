package com.ygocraft.core.protocol;

import com.ygocraft.core.protocol.Message.ActionRejected;
import com.ygocraft.core.protocol.Message.DuelActionMsg;
import com.ygocraft.core.protocol.Message.DuelClosed;
import com.ygocraft.core.protocol.Message.DuelOpened;
import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.DuelSnapshot;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.core.profile.CollectionQuery;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardKind;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Codec binaire de tous les {@link Message}. Format : varint type, puis champs dans l'ordre.
 * Les identifiants de type sont FIGÉS : ne jamais renuméroter, seulement en ajouter
 * (et incrémenter protocol_version).
 */
public final class ProtocolCodec {
    private ProtocolCodec() {}

    public static final int MAX_C2S_BYTES = 8 * 1024;

    // identifiants de messages
    static final int DUEL_ACTION = 1, COLLECTION_REQUEST = 2, DECK_EDIT = 3, SHOP_REQUEST = 4, BUY_BOOSTER = 5, TRADE_ACTION = 6, CARD_FILES_REQUEST = 7, BOOSTER_CONTENTS_REQUEST = 8, CHALLENGE_REQUEST = 9, CHALLENGE_ANSWER = 10, SET_SLEEVE = 11, SELL_SURPLUS = 12, LOBBY_ACTION = 13, DISK_INVITE = 14, DISK_PLAYERS_REQUEST = 15, SPECTATE_REQUEST = 16, IMAGE_REQUEST = 17, MILLENNIUM_ACTION = 18;
    static final int COLLECTION_PAGE = 105, DECK_STATE = 106, SHOP_STATE = 107, BOOSTER_OPENED = 108, TRADE_STATE = 109, CARD_FILES_OFFER = 110, CARD_FILE_CHUNK = 111, BOOSTER_CONTENTS = 112, DISK_WEARERS = 113, CHALLENGE_OFFER = 114, DUEL_SLEEVES = 115, WALLET_STATE = 116, SURPLUS_SOLD = 117, LOBBY_STATE = 118, DISK_PLAYERS = 119, BANLIST_STATE = 120, IMAGE_CHUNK = 121, MILLENNIUM_STATE = 122, MILLENNIUM_WEARERS = 123, CONFIG_SAVE = 124, CONFIG_STATE = 125, TUTORIAL_STATE = 141, HOLOGRAM_STATE = 130;
    static final int CAREER_CHALLENGE = 30, CAREER_STATE = 140;
    static final int DUEL_OPENED = 100, DUEL_SNAPSHOT = 101, DUEL_PROMPT = 102, ACTION_REJECTED = 103, DUEL_CLOSED = 104;

    // ===================================================================== messages

    public static byte[] encode(Message m) {
        WireWriter w = new WireWriter();
        switch (m) {
            case DuelActionMsg a -> { w.varInt(DUEL_ACTION).string(a.duelId()).varInt(a.expectedSeq()); writeAction(w, a.action()); }
            case DuelOpened o -> w.varInt(DUEL_OPENED).string(o.duelId()).varInt(o.seat()).list(o.playerNames(), WireWriter::string)
                    .list(o.seatTags(), WireWriter::string).list(o.memberNames(), WireWriter::string);
            case DuelSnapshot s -> {
                w.varInt(DUEL_SNAPSHOT).string(s.duelId()).varInt(s.seq());
                writeView(w, s.view());
                w.list(s.events(), ProtocolCodec::writeEvent);
            }
            case DuelPrompt p -> w.varInt(DUEL_PROMPT).string(p.duelId()).varInt(p.seq()).enumOrNull(p.kind())
                    .varInt(p.actingPlayer()).nullableString(p.trigger()).bool(p.optional())
                    .list(p.activatable(), ProtocolCodec::writeActivatable).varInt(p.deadlineSeconds());
            case ActionRejected r -> w.varInt(ACTION_REJECTED).string(r.duelId()).varInt(r.seq()).string(r.errorKey());
            case DuelClosed c -> w.varInt(DUEL_CLOSED).string(c.duelId()).varInt(c.winner()).string(c.reasonKey());
            case Message.CollectionRequest q -> { w.varInt(COLLECTION_REQUEST).varInt(q.page()); writeFilter(w, q.filter()); w.varInt(q.pageSize()); }
            case Message.CollectionPage p -> {
                w.varInt(COLLECTION_PAGE).bool(p.open()).varInt(p.page()).varInt(p.pageCount())
                        .varInt(p.matching()).varInt(p.totalCards()).varInt(p.uniqueCards()).varLong(p.wallet());
                writeFilter(w, p.filter());
                w.varLong(enumMask(p.availableAttributes())).varLong(enumMask(p.availableRaces())).varLong(levelMask(p.availableLevels()))
                        .list(p.entries(), (ww, e) -> ww.varLong(e.cardId()).varInt(e.count()))
                        .list(List.copyOf(p.availableSets()), WireWriter::string).list(List.copyOf(p.availableRarities()), WireWriter::string)
                        .varInt(p.surplusCards());
            }
            case Message.DeckEdit e -> w.varInt(DECK_EDIT).enumOrNull(e.op()).string(e.deckId()).string(e.name())
                    .varLong(e.cardId()).enumOrNull(e.section());
            case Message.DeckState d -> {
                w.varInt(DECK_STATE).list(d.decks(), (ww, s) -> ww.string(s.id()).string(s.name()).varInt(s.main())
                                .varInt(s.extra()).varInt(s.side()).bool(s.valid()).varLong(s.coverCardId()))
                        .string(d.activeDeckId()).string(d.selectedDeckId())
                        .list(d.main(), WireWriter::varLong).list(d.extra(), WireWriter::varLong).list(d.side(), WireWriter::varLong)
                        .list(d.problems(), (ww, p) -> ww.enumOrNull(p.code()).varLong(p.cardId()).varInt(p.expected()).varInt(p.actual()))
                        .nullableString(d.errorKey());
            }
            case Message.ShopRequest s -> w.varInt(SHOP_REQUEST);
            case Message.BuyBooster b -> w.varInt(BUY_BOOSTER).string(b.boosterId()).varInt(b.count());
            case Message.BoosterContentsRequest q -> w.varInt(BOOSTER_CONTENTS_REQUEST).string(q.boosterId());
            case Message.ChallengeRequest c -> w.varInt(CHALLENGE_REQUEST).string(c.targetUuid()).enumOrNull(c.kind());
            case Message.SetSleeve s -> w.varInt(SET_SLEEVE).string(s.sleeveId());
            case Message.ConfigSave c -> w.varInt(CONFIG_SAVE).string(c.version()).bytes(c.changes().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            case Message.ConfigState c -> w.varInt(CONFIG_STATE).bool(c.open()).bytes(c.json().getBytes(java.nio.charset.StandardCharsets.UTF_8))
                    .string(c.version()).list(c.sets(), WireWriter::string).list(c.boosters(), WireWriter::string)
                    .string(c.statusKey()).string(c.detail());
            case Message.WalletState s -> w.varInt(WALLET_STATE).varLong(s.balance());
            case Message.SellSurplus s -> w.varInt(SELL_SURPLUS).varLong(s.cardId()).bool(s.wholeCard()).bool(s.all());
            case Message.LobbyAction a -> w.varInt(LOBBY_ACTION).enumOrNull(a.op()).varInt(a.value());
            case Message.DiskPlayersRequest d -> w.varInt(DISK_PLAYERS_REQUEST);
            case Message.SpectateRequest s -> w.varInt(SPECTATE_REQUEST).string(s.duelId());
            case Message.ImageRequest q -> w.varInt(IMAGE_REQUEST).varInt(q.requestId()).enumOrNull(q.kind()).varLong(q.cardId()).string(q.packUrl());
            case Message.CareerChallenge c -> w.varInt(CAREER_CHALLENGE).varInt(c.step());
            case Message.CareerState c -> w.varInt(CAREER_STATE).bool(c.open()).varInt(c.cleared()).varInt(c.playable());
            case Message.MillenniumAction a -> w.varInt(MILLENNIUM_ACTION).enumOrNull(a.op()).varInt(a.index());
            case Message.TutorialState t -> w.varInt(TUTORIAL_STATE).bool(t.pending());
            case Message.MillenniumState ms -> w.varInt(MILLENNIUM_STATE).list(ms.stats(), WireWriter::varLong)
                    .varInt(ms.claimed()).varInt(ms.equipped()).varInt(ms.hidden()).varInt(ms.charged()).varInt(ms.order());
            case Message.MillenniumWearers mw -> w.varInt(MILLENNIUM_WEARERS).list(mw.wearers(), (ww, x) -> ww.string(x.playerUuid()).varInt(x.shown()));
            case Message.ImageChunk c -> w.varInt(IMAGE_CHUNK).varInt(c.requestId()).varInt(c.index()).varInt(c.count()).bytes(c.data());
            case Message.DiskInvite d -> w.varInt(DISK_INVITE).bool(d.tag()).list(d.playerUuids(), WireWriter::string);
            case Message.DiskPlayers d -> w.varInt(DISK_PLAYERS).varInt(d.range())
                    .list(d.players(), (ww, x) -> ww.string(x.playerUuid()).string(x.name()))
                    .list(d.duels(), (ww, x) -> ww.string(x.duelId()).list(x.names(), WireWriter::string).bool(x.tag()).varInt(x.turn()));
            case Message.LobbyState l -> w.varInt(LOBBY_STATE).bool(l.open()).bool(l.tag())
                    .list(l.members(), (ww, x) -> ww.string(x.name()).varInt(x.team()).bool(x.ready())).varInt(l.you()).string(l.reasonKey());
            case Message.BanlistState b -> w.varInt(BANLIST_STATE).list(sortedIds(b.banlist().forbidden()), WireWriter::varLong)
                    .list(sortedIds(b.banlist().limited()), WireWriter::varLong).list(sortedIds(b.banlist().semiLimited()), WireWriter::varLong);
            case Message.SurplusSold s -> w.varInt(SURPLUS_SOLD).varInt(s.sold()).varLong(s.credited()).string(s.errorKey());
            case Message.HologramState h -> w.varInt(HOLOGRAM_STATE).string(h.duelId()).string(h.sleeve0()).string(h.sleeve1())
                    .list(h.monsters(), (ww, x) -> {
                        ww.varInt(x.uid()).varLong(x.cardId()).varInt(x.camp()).enumOrNull(x.position());
                        for (double d : new double[]{x.x(), x.y(), x.z(), x.yaw(), x.scale()}) ww.varLong(Double.doubleToLongBits(d));
                        ww.varInt(x.atk()).varInt(x.def());
                    })
                    .list(h.attacks(), (ww, a) -> {
                        ww.varInt(a.uid());
                        for (double d : new double[]{a.x(), a.y(), a.z()}) ww.varLong(Double.doubleToLongBits(d));
                    });
            case Message.DuelSleeves s -> w.varInt(DUEL_SLEEVES).string(s.duelId()).string(s.sleeve0()).string(s.sleeve1());
            case Message.ChallengeAnswer a -> w.varInt(CHALLENGE_ANSWER).enumOrNull(a.kind()).bool(a.accept());
            case Message.ChallengeOffer o -> w.varInt(CHALLENGE_OFFER).string(o.fromName()).enumOrNull(o.kind()).varInt(o.seconds());
            case Message.DiskWearers d -> w.varInt(DISK_WEARERS).list(d.wearers(), (ww, x) -> ww.string(x.playerUuid()).varInt(x.rgb() & 0xFFFFFF));
            case Message.BoosterContents c -> w.varInt(BOOSTER_CONTENTS).string(c.boosterId())
                    .list(c.cards(), (ww, x) -> ww.varLong(x.cardId()).string(x.rarity()).varInt(x.owned()));
            case Message.ShopState s -> w.varInt(SHOP_STATE).bool(s.open()).varLong(s.wallet())
                    .list(s.items(), (ww, it) -> ww.string(it.id()).string(it.name()).varLong(it.price()).varLong(it.coverCard())
                            .varInt(it.cardsPerPack()).list(it.odds(), (w3, o) -> w3.string(o.rarity()).varInt(o.permille()))
                            .string(it.imageUrl()).string(it.setCode()).bool(it.locked()).bool(it.special()))
                    .string(s.errorKey());
            case Message.BoosterOpened o -> w.varInt(BOOSTER_OPENED).string(o.boosterId()).varLong(o.wallet())
                    .list(o.cards(), (ww, c) -> ww.varLong(c.cardId()).string(c.rarity())).varInt(o.packs());
            case Message.TradeAction t -> w.varInt(TRADE_ACTION).enumOrNull(t.op()).varLong(t.cardId()).varLong(t.amount());
            case Message.CardFilesOffer o -> w.varInt(CARD_FILES_OFFER)
                    .list(o.files(), (ww, f) -> ww.string(f.fileId()).string(f.sha256()).varInt(f.size()));
            case Message.CardFilesRequest q -> w.varInt(CARD_FILES_REQUEST).list(q.fileIds(), WireWriter::string);
            case Message.CardFileChunk c -> w.varInt(CARD_FILE_CHUNK).string(c.fileId()).string(c.sha256())
                    .varInt(c.index()).varInt(c.count()).bytes(c.data());
            case Message.TradeState t -> w.varInt(TRADE_STATE).bool(t.open()).string(t.partnerName()).varLong(t.wallet())
                    .list(t.myCollection(), ProtocolCodec::writeEntry).list(t.myOffer(), ProtocolCodec::writeEntry).varLong(t.myCurrency())
                    .list(t.theirOffer(), ProtocolCodec::writeEntry).varLong(t.theirCurrency())
                    .varInt(t.myStage()).varInt(t.theirStage()).varInt(t.lockMs()).string(t.messageKey());
        }
        return w.toBytes();
    }

    /** Décode un message venant d'un client : seuls les messages C2S sont acceptés. */
    public static Message.C2S decodeFromClient(byte[] data) {
        if (data.length > MAX_C2S_BYTES) throw new ProtocolException("message too large: " + data.length);
        if (decode(data) instanceof Message.C2S c) return c;
        throw new ProtocolException("server-bound message expected");
    }

    public static Message decode(byte[] data) {
        WireReader r = new WireReader(data);
        Message m = switch (r.varInt()) {
            case DUEL_ACTION -> new DuelActionMsg(r.string(), r.varInt(), readAction(r));
            case DUEL_OPENED -> new DuelOpened(r.string(), r.varInt(), r.list(WireReader::string), r.list(WireReader::string),
                    r.list(WireReader::string));
            case DUEL_SNAPSHOT -> new DuelSnapshot(r.string(), r.varInt(), readView(r), r.list(ProtocolCodec::readEvent));
            case DUEL_PROMPT -> new DuelPrompt(r.string(), r.varInt(), r.enumValue(PromptKind.class), r.varInt(),
                    r.nullableString(), r.bool(), r.list(ProtocolCodec::readActivatable), r.varInt());
            case ACTION_REJECTED -> new ActionRejected(r.string(), r.varInt(), r.string());
            case DUEL_CLOSED -> new DuelClosed(r.string(), r.varInt(), r.string());
            case COLLECTION_REQUEST -> new Message.CollectionRequest(r.varInt(), readFilter(r), r.varInt());
            case COLLECTION_PAGE -> new Message.CollectionPage(r.bool(), r.varInt(), r.varInt(), r.varInt(), r.varInt(), r.varInt(),
                    r.varLong(), readFilter(r), enumSet(r.varLong(), Attribute.class), enumSet(r.varLong(), MonsterRace.class),
                    levels(r.varLong()), r.list(rr -> new Message.CollectionEntry(rr.varLong(), rr.varInt())),
                    Set.copyOf(r.list(WireReader::string)), Set.copyOf(r.list(WireReader::string)), r.varInt());
            case DECK_EDIT -> new Message.DeckEdit(r.enumValue(Message.DeckOp.class), r.string(), r.string(), r.varLong(),
                    r.enumValue(com.ygocraft.core.deck.DeckEditor.Section.class));
            case DECK_STATE -> new Message.DeckState(
                    r.list(rr -> new Message.DeckSummary(rr.string(), rr.string(), rr.varInt(), rr.varInt(), rr.varInt(), rr.bool(), rr.varLong())),
                    r.string(), r.string(), r.list(WireReader::varLong), r.list(WireReader::varLong), r.list(WireReader::varLong),
                    r.list(rr -> new com.ygocraft.core.deck.DeckProblem(rr.enumValue(com.ygocraft.core.deck.DeckProblem.Code.class),
                            rr.varLong(), rr.varInt(), rr.varInt())),
                    r.nullableString());
            case SHOP_REQUEST -> new Message.ShopRequest();
            case BUY_BOOSTER -> new Message.BuyBooster(r.string(), r.varInt());
            case BOOSTER_CONTENTS_REQUEST -> new Message.BoosterContentsRequest(r.string());
            case CHALLENGE_REQUEST -> new Message.ChallengeRequest(r.string(), r.enumValue(Message.ChallengeKind.class));
            case SET_SLEEVE -> new Message.SetSleeve(r.string());
            case CONFIG_SAVE -> new Message.ConfigSave(r.string(), new String(r.bytes(), java.nio.charset.StandardCharsets.UTF_8));
            case CONFIG_STATE -> new Message.ConfigState(r.bool(), new String(r.bytes(), java.nio.charset.StandardCharsets.UTF_8),
                    r.string(), r.list(WireReader::string), r.list(WireReader::string), r.string(), r.string());
            case WALLET_STATE -> new Message.WalletState(r.varLong());
            case SELL_SURPLUS -> new Message.SellSurplus(r.varLong(), r.bool(), r.bool());
            case LOBBY_ACTION -> new Message.LobbyAction(r.enumValue(Message.LobbyOp.class), r.varInt());
            case DISK_PLAYERS_REQUEST -> new Message.DiskPlayersRequest();
            case SPECTATE_REQUEST -> new Message.SpectateRequest(r.string());
            case IMAGE_REQUEST -> new Message.ImageRequest(r.varInt(), r.enumValue(com.ygocraft.core.images.ImageMirror.Kind.class), r.varLong(), r.string());
            case CAREER_CHALLENGE -> new Message.CareerChallenge(r.varInt());
            case CAREER_STATE -> new Message.CareerState(r.bool(), r.varInt(), r.varInt());
            case MILLENNIUM_ACTION -> new Message.MillenniumAction(r.enumValue(Message.MillenniumOp.class), r.varInt());
            case TUTORIAL_STATE -> new Message.TutorialState(r.bool());
            case MILLENNIUM_STATE -> new Message.MillenniumState(r.list(WireReader::varLong), r.varInt(), r.varInt(), r.varInt(), r.varInt(), r.varInt());
            case MILLENNIUM_WEARERS -> new Message.MillenniumWearers(r.list(rr -> new Message.MillenniumWearer(rr.string(), rr.varInt())));
            case IMAGE_CHUNK -> new Message.ImageChunk(r.varInt(), r.varInt(), r.varInt(), r.bytes());
            case DISK_INVITE -> new Message.DiskInvite(r.bool(), r.list(WireReader::string));
            case DISK_PLAYERS -> new Message.DiskPlayers(r.varInt(), r.list(rr -> new Message.DiskPlayer(rr.string(), rr.string())),
                    r.list(rr -> new Message.DiskDuel(rr.string(), rr.list(WireReader::string), rr.bool(), rr.varInt())));
            case LOBBY_STATE -> new Message.LobbyState(r.bool(), r.bool(),
                    r.list(rr -> new Message.LobbyMember(rr.string(), rr.varInt(), rr.bool())), r.varInt(), r.string());
            case BANLIST_STATE -> new Message.BanlistState(new com.ygocraft.core.rules.Banlist(Set.copyOf(r.list(WireReader::varLong, 100_000)),
                    Set.copyOf(r.list(WireReader::varLong, 100_000)), Set.copyOf(r.list(WireReader::varLong, 100_000))));
            case SURPLUS_SOLD -> new Message.SurplusSold(r.varInt(), r.varLong(), r.string());
            case HOLOGRAM_STATE -> new Message.HologramState(r.string(), r.string(), r.string(),
                    r.list(rr -> new Message.Holo(rr.varInt(), rr.varLong(), rr.varInt(), rr.enumOrNull(BattlePosition.class),
                            Double.longBitsToDouble(rr.varLong()), Double.longBitsToDouble(rr.varLong()), Double.longBitsToDouble(rr.varLong()),
                            (float) Double.longBitsToDouble(rr.varLong()), (float) Double.longBitsToDouble(rr.varLong()), rr.varInt(), rr.varInt())),
                    r.list(rr -> new Message.HoloAttack(rr.varInt(), Double.longBitsToDouble(rr.varLong()),
                            Double.longBitsToDouble(rr.varLong()), Double.longBitsToDouble(rr.varLong()))));
            case DUEL_SLEEVES -> new Message.DuelSleeves(r.string(), r.string(), r.string());
            case CHALLENGE_ANSWER -> new Message.ChallengeAnswer(r.enumValue(Message.ChallengeKind.class), r.bool());
            case CHALLENGE_OFFER -> new Message.ChallengeOffer(r.string(), r.enumValue(Message.ChallengeKind.class), r.varInt());
            case DISK_WEARERS -> new Message.DiskWearers(r.list(rr -> new Message.DiskWearer(rr.string(), rr.varInt())));
            case BOOSTER_CONTENTS -> new Message.BoosterContents(r.string(), r.list(rr -> new Message.ContentCard(rr.varLong(), rr.string(), rr.varInt())));
            case SHOP_STATE -> new Message.ShopState(r.bool(), r.varLong(), r.list(rr -> new Message.ShopItem(rr.string(), rr.string(),
                    rr.varLong(), rr.varLong(), rr.varInt(), rr.list(r3 -> new Message.RarityOdds(r3.string(), r3.varInt())),
                    rr.string(), rr.string(), rr.bool(), rr.bool())), r.string());
            case BOOSTER_OPENED -> new Message.BoosterOpened(r.string(), r.varLong(),
                    r.list(rr -> new Message.OpenedCard(rr.varLong(), rr.string())), r.varInt());
            case TRADE_ACTION -> new Message.TradeAction(r.enumValue(Message.TradeOp.class), r.varLong(), r.varLong());
            case CARD_FILES_OFFER -> new Message.CardFilesOffer(r.list(rr ->
                    new com.ygocraft.core.sync.CardFileSync.FileRef(rr.string(), rr.string(), rr.varInt())));
            case CARD_FILES_REQUEST -> new Message.CardFilesRequest(r.list(WireReader::string));
            case CARD_FILE_CHUNK -> new Message.CardFileChunk(r.string(), r.string(), r.varInt(), r.varInt(), r.bytes());
            case TRADE_STATE -> new Message.TradeState(r.bool(), r.string(), r.varLong(), r.list(ProtocolCodec::readEntry),
                    r.list(ProtocolCodec::readEntry), r.varLong(), r.list(ProtocolCodec::readEntry), r.varLong(),
                    r.varInt(), r.varInt(), r.varInt(), r.string());
            default -> throw new ProtocolException("unknown message type");
        };
        r.expectEnd();
        return m;
    }


    private static List<Long> sortedIds(Set<Long> ids) { return ids.stream().sorted().toList(); }

    private static void writeEntry(WireWriter w, Message.CollectionEntry e) { w.varLong(e.cardId()).varInt(e.count()); }
    private static Message.CollectionEntry readEntry(WireReader r) { return new Message.CollectionEntry(r.varLong(), r.varInt()); }
    // ===================================================================== filtre du Classeur

    static void writeFilter(WireWriter w, CollectionQuery.Filter f) {
        w.string(f.search()).varLong(enumMask(f.kinds())).varLong(enumMask(f.attributes())).varLong(levelMask(f.levels()))
                .varLong(enumMask(f.races())).varLong(enumMask(f.spellTypes())).varLong(enumMask(f.trapTypes()))
                .enumOrNull(f.sort()).bool(f.descending());
        CollectionQuery.More m = f.more();
        w.varInt(m.atkMin() + 1).varInt(m.atkMax() + 1).varInt(m.defMin() + 1).varInt(m.defMax() + 1)
                .varLong(enumMask(m.frames())).varLong(enumMask(m.abilities())).varLong(levelMask(m.linkRatings()))
                .varLong(levelMask(m.scales())).list(List.copyOf(m.sets()), WireWriter::string)
                .list(List.copyOf(m.rarities()), WireWriter::string).varInt(m.minCopies()).bool(m.inText());
    }

    static CollectionQuery.Filter readFilter(WireReader r) {
        return new CollectionQuery.Filter(r.string(), enumSet(r.varLong(), CardKind.class), enumSet(r.varLong(), Attribute.class),
                levels(r.varLong()), enumSet(r.varLong(), MonsterRace.class), enumSet(r.varLong(), SpellType.class),
                enumSet(r.varLong(), TrapType.class), r.enumValue(CollectionQuery.SortKey.class), r.bool(),
                new CollectionQuery.More(r.varInt() - 1, r.varInt() - 1, r.varInt() - 1, r.varInt() - 1,
                        enumSet(r.varLong(), com.ygocraft.engine.card.MonsterFrame.class),
                        enumSet(r.varLong(), com.ygocraft.engine.card.MonsterAbility.class), levels(r.varLong()), levels(r.varLong()),
                        Set.copyOf(r.list(WireReader::string)), Set.copyOf(r.list(WireReader::string)), r.varInt(), r.bool()));
    }

    /** Ensemble d'enum → masque de bits par ordinal (tous les enums concernés ont moins de 64 valeurs). */
    static long enumMask(Set<? extends Enum<?>> set) {
        long m = 0;
        for (Enum<?> e : set) m |= 1L << e.ordinal();
        return m;
    }

    /** Masque → ensemble ; les bits inconnus (client modifié) sont ignorés. */
    public static <E extends Enum<E>> Set<E> enumSet(long mask, Class<E> type) {
        EnumSet<E> s = EnumSet.noneOf(type);
        for (E e : type.getEnumConstants()) if ((mask & (1L << e.ordinal())) != 0) s.add(e);
        return s;
    }

    static long levelMask(Set<Integer> levels) {
        long m = 0;
        for (int l : levels) if (l >= 0 && l <= CollectionQuery.MAX_LEVEL) m |= 1L << l;
        return m;
    }

    public static Set<Integer> levels(long mask) {
        Set<Integer> s = new TreeSet<>();
        for (int l = 0; l <= CollectionQuery.MAX_LEVEL; l++) if ((mask & (1L << l)) != 0) s.add(l);
        return s;
    }

    // ===================================================================== actions

    public static void writeAction(WireWriter w, Action a) {
        switch (a) {
            case Action.NormalSummon s -> w.varInt(0).varInt(s.handUid()).intList(s.tributeUids()).varInt(s.zone());
            case Action.SetMonster s -> w.varInt(1).varInt(s.handUid()).intList(s.tributeUids()).varInt(s.zone());
            case Action.FlipSummon f -> w.varInt(2).varInt(f.uid());
            case Action.ChangePosition c -> w.varInt(3).varInt(c.uid());
            case Action.SetSpellTrap s -> w.varInt(4).varInt(s.handUid()).varInt(s.zone());
            case Action.Activate ac -> w.varInt(5).varInt(ac.uid()).string(ac.effectKey()).intList(ac.targetUids());
            case Action.DeclareAttack d -> w.varInt(6).varInt(d.attackerUid()).varInt(d.targetUid());
            case Action.Pass p -> w.varInt(7);
            case Action.NextPhase n -> w.varInt(8);
            case Action.Surrender s -> w.varInt(9);
            case Action.Discard dc -> w.varInt(10).intList(dc.handUids());
            case Action.Select se -> w.varInt(11).intList(se.uids());
            case Action.ActivatePendulumScale ps -> w.varInt(12).varInt(ps.handUid()).varInt(ps.zone());
            case Action.ProcedureSummon pr -> w.varInt(13).varInt(pr.extraUid()).intList(pr.materialUids()).varInt(pr.zone());
            case Action.PendulumSummon pe -> w.varInt(14).intList(pe.uids()).intList(pe.zones());
        }
    }

    public static Action readAction(WireReader r) {
        return switch (r.varInt()) {
            case 0 -> new Action.NormalSummon(r.varInt(), r.intList(), r.varInt());
            case 1 -> new Action.SetMonster(r.varInt(), r.intList(), r.varInt());
            case 2 -> new Action.FlipSummon(r.varInt());
            case 3 -> new Action.ChangePosition(r.varInt());
            case 4 -> new Action.SetSpellTrap(r.varInt(), r.varInt());
            case 5 -> new Action.Activate(r.varInt(), r.string(), r.intList());
            case 6 -> new Action.DeclareAttack(r.varInt(), r.varInt());
            case 7 -> new Action.Pass();
            case 8 -> new Action.NextPhase();
            case 9 -> new Action.Surrender();
            case 10 -> new Action.Discard(r.intList());
            case 11 -> new Action.Select(r.intList());
            case 12 -> new Action.ActivatePendulumScale(r.varInt(), r.varInt());
            case 13 -> new Action.ProcedureSummon(r.varInt(), r.intList(), r.varInt());
            case 14 -> new Action.PendulumSummon(r.intList(), r.intList());
            default -> throw new ProtocolException("unknown action");
        };
    }

    // ===================================================================== vues

    static void writeView(WireWriter w, DuelView v) {
        w.varInt(v.viewer()).varInt(v.turnNumber()).varInt(v.turnPlayer()).string(v.phase())
                .intList(v.lifePoints()).intList(v.handSizes()).intList(v.deckSizes()).intList(v.extraSizes())
                .list(v.cards(), ProtocolCodec::writeCard).list(v.chain(), WireWriter::string)
                .list(v.markers(), (ww, m) -> ww.varInt(m.uid()).string(m.key()).varInt(m.value()))
                .intList(v.activeSeats()).intList(v.partnerHandSizes());
    }

    static DuelView readView(WireReader r) {
        return new DuelView(r.varInt(), r.varInt(), r.varInt(), r.string(), r.intList(), r.intList(), r.intList(),
                r.intList(), r.list(ProtocolCodec::readCard), r.list(WireReader::string),
                r.list(rr -> new DuelView.Marker(rr.varInt(), rr.string(), rr.varInt())), r.intList(), r.intList());
    }

    static void writeCard(WireWriter w, CardView c) {
        w.varInt(c.uid()).varLong(c.cardId()).varInt(c.controller()).enumOrNull(c.zone()).varInt(c.sequence())
                .enumOrNull(c.position()).bool(c.faceUp()).varInt(c.atk()).varInt(c.def()).varInt(c.level())
                .enumOrNull(c.attribute()).enumOrNull(c.race());
    }

    static CardView readCard(WireReader r) {
        return new CardView(r.varInt(), r.varLong(), r.varInt(), r.enumValue(ZoneType.class), r.varInt(),
                r.enumOrNull(BattlePosition.class), r.bool(), r.varInt(), r.varInt(), r.varInt(),
                r.enumOrNull(com.ygocraft.engine.card.Attribute.class), r.enumOrNull(com.ygocraft.engine.card.MonsterRace.class));
    }

    static void writeActivatable(WireWriter w, ActivatableEffect e) {
        w.varInt(e.uid()).string(e.effectKey()).varInt(e.minTargets()).varInt(e.maxTargets()).intList(e.targetCandidates());
    }

    static ActivatableEffect readActivatable(WireReader r) {
        return new ActivatableEffect(r.varInt(), r.string(), r.varInt(), r.varInt(), r.intList());
    }

    // ===================================================================== événements

    static void writeEvent(WireWriter w, DuelEvent e) {
        switch (e) {
            case DuelEvent.TurnStarted t -> w.varInt(0).varInt(t.turn()).varInt(t.player());
            case DuelEvent.PhaseChanged p -> w.varInt(1).enumOrNull(p.phase()).enumOrNull(p.step()).enumOrNull(p.timing());
            case DuelEvent.CardDrawn d -> w.varInt(2).varInt(d.player()).varInt(d.uid());
            case DuelEvent.CardMoved m -> w.varInt(3).varInt(m.uid()).enumOrNull(m.from()).enumOrNull(m.to());
            case DuelEvent.Summoned s -> w.varInt(4).varInt(s.uid()).varInt(s.player()).enumOrNull(s.type());
            case DuelEvent.MonsterSet s -> w.varInt(5).varInt(s.uid()).varInt(s.player());
            case DuelEvent.SpellTrapSet s -> w.varInt(6).varInt(s.uid()).varInt(s.player());
            case DuelEvent.PositionChanged p -> w.varInt(7).varInt(p.uid()).enumOrNull(p.position()).enumOrNull(p.from());
            case DuelEvent.ChainLinkAdded c -> w.varInt(8).varInt(c.number()).varInt(c.uid()).string(c.effectKey()).varInt(c.player());
            case DuelEvent.ChainLinkResolved c -> w.varInt(9).varInt(c.number()).varInt(c.uid()).bool(c.fizzled());
            case DuelEvent.ChainResolved c -> { w.varInt(10); w.varInt(c.links()); w.bool(c.repeatedName()); }
            case DuelEvent.PriorityPassed p -> w.varInt(11).varInt(p.player());
            case DuelEvent.AttackDeclared a -> w.varInt(12).varInt(a.attackerUid()).varInt(a.targetUid());
            case DuelEvent.BattleDamage b -> w.varInt(13).varInt(b.player()).varInt(b.amount()).varInt(b.sourceUid()).varInt(b.victimUid());
            case DuelEvent.CardDestroyed d -> w.varInt(14).varInt(d.uid()).bool(d.byBattle());
            case DuelEvent.LifePointsChanged l -> w.varInt(15).varInt(l.player()).varInt(l.oldLp()).varInt(l.newLp());
            case DuelEvent.DuelEnded d -> w.varInt(16).varInt(d.winner()).nullableString(d.reason());
            case DuelEvent.AttackReplay a -> w.varInt(17).varInt(a.attackerUid());
            case DuelEvent.AttackNegated a -> w.varInt(33).varInt(a.attackerUid()).varInt(a.targetUid());
            case DuelEvent.CardDiscarded d -> w.varInt(18).varInt(d.uid()).varInt(d.player());
            case DuelEvent.PendulumScaleActivated p -> w.varInt(19).varInt(p.uid()).varInt(p.player()).varInt(p.zone());
            case DuelEvent.CoinTossed c -> w.varInt(20).varInt(c.player()).bool(c.heads());
            case DuelEvent.ActivationNegated n -> w.varInt(21).varInt(n.chainLink()).varInt(n.uid()).varInt(n.by() + 1);
            case DuelEvent.SummonNegated n -> w.varInt(22).varInt(n.uid());
            case DuelEvent.CardRevealed c -> w.varInt(23).varInt(c.player()).varInt(c.uid()).varLong(c.cardId());
            case DuelEvent.SentByEffect s -> w.varInt(24).varInt(s.uid()).enumOrNull(s.from()).varInt(s.byPlayer());
            case DuelEvent.ControlChanged c -> w.varInt(25).varInt(c.uid()).varInt(c.from()).varInt(c.to());
            case DuelEvent.EquipMoved m -> w.varInt(26).varInt(m.equipUid()).varInt(m.fromUid()).varInt(m.toUid());
            case DuelEvent.EffectDamage d -> w.varInt(27).varInt(d.player()).varInt(d.amount()).varInt(d.sourceUid());
            case DuelEvent.TurnSkipped t -> w.varInt(28).varInt(t.player());
            case DuelEvent.DiceRolled d -> w.varInt(29).varInt(d.player()).varInt(d.value());
            case DuelEvent.Equipped q -> w.varInt(30).varInt(q.equipUid()).varInt(q.monsterUid());
            case DuelEvent.Declared q -> w.varInt(31).varInt(q.player()).string(q.optionKey());
            case DuelEvent.LevelIncreased l -> w.varInt(32).varInt(l.uid());
            case DuelEvent.TributedForCost t -> w.varInt(36).varInt(t.uid()).varInt(t.player()).varInt(t.sourceUid());
            case DuelEvent.ReturnedByEffect x -> w.varInt(34).varInt(x.uid()).enumOrNull(x.from()).varInt(x.controller()).bool(x.faceUp()).varInt(x.byPlayer());
            case DuelEvent.MaterialDetached m -> w.varInt(35).varInt(m.xyzUid());
            case DuelEvent.AttackRedirected x -> w.varInt(37).varInt(x.attackerUid()).varInt(x.targetUid());
            case DuelEvent.GraveByCardEffect g -> w.varInt(38).varInt(g.uid()).enumOrNull(g.from());
            case DuelEvent.TributedByEffect t -> w.varInt(39).varInt(t.uid());
            case DuelEvent.Tributed t -> w.varInt(40).varInt(t.uid());
        }
    }

    static DuelEvent readEvent(WireReader r) {
        return switch (r.varInt()) {
            case 0 -> new DuelEvent.TurnStarted(r.varInt(), r.varInt());
            case 1 -> new DuelEvent.PhaseChanged(r.enumValue(Phase.class), r.enumOrNull(BattleStep.class), r.enumOrNull(DamageStepTiming.class));
            case 2 -> new DuelEvent.CardDrawn(r.varInt(), r.varInt());
            case 3 -> new DuelEvent.CardMoved(r.varInt(), r.enumValue(ZoneType.class), r.enumValue(ZoneType.class));
            case 4 -> new DuelEvent.Summoned(r.varInt(), r.varInt(), r.enumValue(SummonType.class));
            case 5 -> new DuelEvent.MonsterSet(r.varInt(), r.varInt());
            case 6 -> new DuelEvent.SpellTrapSet(r.varInt(), r.varInt());
            case 7 -> new DuelEvent.PositionChanged(r.varInt(), r.enumValue(BattlePosition.class), r.enumOrNull(BattlePosition.class));
            case 8 -> new DuelEvent.ChainLinkAdded(r.varInt(), r.varInt(), r.string(), r.varInt());
            case 9 -> new DuelEvent.ChainLinkResolved(r.varInt(), r.varInt(), r.bool());
            case 10 -> new DuelEvent.ChainResolved(r.varInt(), r.bool());
            case 11 -> new DuelEvent.PriorityPassed(r.varInt());
            case 12 -> new DuelEvent.AttackDeclared(r.varInt(), r.varInt());
            case 13 -> new DuelEvent.BattleDamage(r.varInt(), r.varInt(), r.varInt(), r.varInt());
            case 14 -> new DuelEvent.CardDestroyed(r.varInt(), r.bool());
            case 15 -> new DuelEvent.LifePointsChanged(r.varInt(), r.varInt(), r.varInt());
            case 16 -> new DuelEvent.DuelEnded(r.varInt(), r.nullableString());
            case 17 -> new DuelEvent.AttackReplay(r.varInt());
            case 33 -> new DuelEvent.AttackNegated(r.varInt(), r.varInt());
            case 18 -> new DuelEvent.CardDiscarded(r.varInt(), r.varInt());
            case 19 -> new DuelEvent.PendulumScaleActivated(r.varInt(), r.varInt(), r.varInt());
            case 20 -> new DuelEvent.CoinTossed(r.varInt(), r.bool());
            case 21 -> new DuelEvent.ActivationNegated(r.varInt(), r.varInt(), r.varInt() - 1);
            case 22 -> new DuelEvent.SummonNegated(r.varInt());
            case 23 -> new DuelEvent.CardRevealed(r.varInt(), r.varInt(), r.varLong());
            case 24 -> new DuelEvent.SentByEffect(r.varInt(), r.enumValue(ZoneType.class), r.varInt());
            case 25 -> new DuelEvent.ControlChanged(r.varInt(), r.varInt(), r.varInt());
            case 26 -> new DuelEvent.EquipMoved(r.varInt(), r.varInt(), r.varInt());
            case 27 -> new DuelEvent.EffectDamage(r.varInt(), r.varInt(), r.varInt());
            case 28 -> new DuelEvent.TurnSkipped(r.varInt());
            case 29 -> new DuelEvent.DiceRolled(r.varInt(), r.varInt());
            case 30 -> new DuelEvent.Equipped(r.varInt(), r.varInt());
            case 31 -> new DuelEvent.Declared(r.varInt(), r.string());
            case 32 -> new DuelEvent.LevelIncreased(r.varInt());
            case 36 -> new DuelEvent.TributedForCost(r.varInt(), r.varInt(), r.varInt());
            case 34 -> new DuelEvent.ReturnedByEffect(r.varInt(), r.enumValue(ZoneType.class), r.varInt(), r.bool(), r.varInt());
            case 35 -> new DuelEvent.MaterialDetached(r.varInt());
            case 37 -> new DuelEvent.AttackRedirected(r.varInt(), r.varInt());
            case 38 -> new DuelEvent.GraveByCardEffect(r.varInt(), r.enumValue(ZoneType.class));
            case 39 -> new DuelEvent.TributedByEffect(r.varInt());
            case 40 -> new DuelEvent.Tributed(r.varInt());
            default -> throw new ProtocolException("unknown event");
        };
    }
}
