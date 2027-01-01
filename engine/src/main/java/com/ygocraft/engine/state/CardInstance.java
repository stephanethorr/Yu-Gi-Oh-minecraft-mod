package com.ygocraft.engine.state;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Exemplaire physique d'une carte pendant un duel. {@code uid} est unique dans le duel et
 * n'est PAS l'ID de la carte : c'est ce que le réseau utilise pour désigner une carte, ce qui
 * permet de cacher l'identité d'une carte face verso (le client reçoit l'uid, pas l'ID).
 *
 * <p>Les setters sont publics pour le moteur ({@code com.ygocraft.engine}) ; les scripts de
 * cartes ne reçoivent jamais d'accès direct : ils passent par {@code EffectContext}.</p>
 */
public final class CardInstance {
    /** Constant, sauf quand des cartes face verso sont mélangées sur le Terrain (Magical Hats) : il change alors. */
    public int uid;
    /** Carte actuelle : celle imprimée, ou son déguisement de monstre (Magical Hats) tant qu'elle est en zone Monstre. */
    public CardData data;
    private final CardData printed;
    private boolean token;
    private boolean copying;              // nom et effets d'une autre carte (copy)
    private int copyUntil;                // dernier tour dont la End Phase met fin à la copie (CXyz Barian Hope)
    public final int owner;

    private int controller;
    private ZoneType zone;
    private int sequence = -1;            // index de zone sur le terrain, -1 sinon
    private BattlePosition position;      // monstres sur le terrain uniquement
    private boolean faceUp;               // Magie/Piège sur le terrain, cartes bannies face verso…
    private int turnPlaced = -1;
    private boolean summonedThisTurn;
    private boolean positionChangedThisTurn;
    private boolean turnedToDefense;
    private int attacksThisTurn;
    private int atkModifier;
    private int defModifier;
    private int rankLoss;                  // Yellow-Bellied Oni
    private int rankSet, rankLossBefore;   // Xiangsheng : « Rank becomes equal to … » jusqu'à la fin du tour
    /** ATK d'origine remplacées par des effets (Adhesion Trap Hole…) : la dernière l'emporte ; perdues avec l'incarnation. */
    private final List<int[]> originalAtk = new ArrayList<>();
    private final List<int[]> originalDef = new ArrayList<>();
    private Integer equippedToUid;
    private boolean properlySummoned;     // Invoqué correctement (Fusion, Rituel…) : condition pour le ressusciter
    private int incarnation;
    private int turnedDown;              // Magie/Piège remise face verso sur le Terrain (n'est plus « la même » pour Zerofyne)
    public int turnedDown() { return turnedDown; }
    private boolean geminiUnlocked;       // Gemini Invoqué Normalement une 2e fois : perdu en quittant le Terrain ou face verso
    private boolean equipAwakened;        // Gemini équipé de Supervise
    final List<CardInstance> overlay = new ArrayList<>();   // unités de matériel Xyz attachées à cette carte

    /** 2v2 : siège (0 ou 1) du Duelliste propriétaire dans son camp — sa main / son Deck ; toujours 0 en 1v1. */
    int seat;

    public int seat() { return seat; }

    // caches du script de la carte actuelle (périmés quand data change) : le moteur les demande des millions de fois par duel
    private CardData ruledData, scriptedData;
    private Set<EffectParts.RestrictionKind> rules;
    private List<EffectDefinition> scripted;

    public Set<EffectParts.RestrictionKind> declared(CardScriptRegistry scripts) {
        if (ruledData != data) { rules = scripts.declared(data.id()); ruledData = data; }
        return rules;
    }

    public List<EffectDefinition> scriptEffects(CardScriptRegistry scripts) {
        if (scriptedData != data) { scripted = scripts.effectsOf(data.id()); scriptedData = data; }
        return scripted;
    }

    CardInstance(int uid, CardData data, int owner, ZoneType zone) {
        this.uid = uid;
        this.data = data;
        this.printed = data;
        this.owner = owner;
        this.controller = owner;
        this.zone = zone;
    }

    /** Jeton : n'existe que dans une zone Monstre, toujours face recto. */
    public boolean isToken() { return token; }
    void markToken() { this.token = true; }
    /** Magie/Piège traité comme un Monstre Normal : ses propres effets n'existent plus. */
    public boolean isDisguised() { return data != printed && !copying && data.spellType() != com.ygocraft.engine.card.SpellType.PENDULUM; }
    /** Monstre Pendule (la carte imprimée, où qu'elle soit). */
    public boolean isPendulumCard() { return printed.isMonster() && printed.monster().isPendulum(); }
    /** La carte telle qu'imprimée (Échelle, Attribut… d'un Pendule devenu Magie en zone Pendule). */
    public CardData printedCard() { return printed; }
    /** Piège Invoqué comme monstre (Embodiment of Apophis) : toujours un Piège aussi. */
    public boolean isTrapMonster() { return isDisguised() && data.isTrap(); }
    /** Prend le nom et les effets d'origine de {@code of} (Neo-Spacian Dark Panther), ses propres stats restent ; moteur uniquement. */
    public void copy(CardInstance of) {
        data = printed.isSpell() ? CardData.spell(of.printed.id(), of.printed.name(), printed.spellType(), of.printed.text())
                : CardData.monster(of.printed.id(), of.printed.name(), printed.monster(), of.printed.text());
        copying = true;
        copyUntil = 0;
    }
    public void endCopy() { if (copying) { data = printed; copying = false; } }
    /** End Phase du tour {@code turn} : la copie finit, sauf si elle doit durer plus longtemps. */
    public void endCopy(int turn) { if (turn >= copyUntil) endCopy(); }
    public void keepCopyUntil(int turn) { copyUntil = turn; }
    public boolean isCopying() { return copying; }
    CardData printed() { return printed; }
    /** Hors du Terrain : joueur dont la main / le Deck contient la carte (le propriétaire, sauf carte prêtée). */
    public int controller() { return controller; }
    public ZoneType zone() { return zone; }
    public int sequence() { return sequence; }
    public BattlePosition position() { return position; }
    /** Un monstre en cours de placement n'a pas encore de position : il compte comme face verso. */
    public boolean isFaceUp() { return zone == ZoneType.MONSTER_ZONE ? position != null && position.isFaceUp() : faceUp; }
    public int turnPlaced() { return turnPlaced; }
    public boolean summonedThisTurn() { return summonedThisTurn; }
    public boolean positionChangedThisTurn() { return positionChangedThisTurn; }
    public int attacksThisTurn() { return attacksThisTurn; }
    /** Passé d'Attaque face recto en Défense face recto pendant ce tour (Prevention Star). */
    public boolean turnedToDefenseThisTurn() { return turnedToDefense; }
    public Integer equippedToUid() { return equippedToUid; }
    public boolean properlySummoned() { return properlySummoned; }
    /**
     * Identité de la carte pour les effets : change quand elle change de zone ou est remise face verso. Une cible dont
     * l'incarnation a changé entre l'activation et la résolution n'est plus la même carte (l'effet ne l'affecte pas).
     */
    public int incarnation() { return incarnation; }
    public boolean isGemini() { return data.isMonster() && data.monster().has(com.ygocraft.engine.card.MonsterAbility.GEMINI); }
    public boolean geminiUnlocked() { return geminiUnlocked; }
    public void unlockGemini() { geminiUnlocked = true; }
    public void setEquipAwakened(boolean b) { equipAwakened = b; }
    /** Gemini « traité comme un Monstre Normal » : au Cimetière, ou face recto sur le Terrain sans 2e Invocation. */
    public boolean isDormantGemini() {
        return isGemini() && (zone == ZoneType.GRAVEYARD || zone == ZoneType.MONSTER_ZONE && !geminiUnlocked && !equipAwakened)
                || isNormalOnField() && zone == ZoneType.MONSTER_ZONE && !equipAwakened;
    }
    /** Noble Knight Medraut : Monstre Normal tant que face recto sur le Terrain, sauf équipé d'une « Noble Arms » (réveillé). */
    public boolean isNormalOnField() {
        return data.isMonster() && !isGemini() && data.text().startsWith("This card is treated as a Normal Monster while face-up on the field.");
    }
    /** Dragon Spirit of White : Monstre Normal en main et au Cimetière. */
    public boolean isNormalInHandOrGraveyard() {
        return (zone == ZoneType.HAND || zone == ZoneType.GRAVEYARD) && data.isMonster() && data.text().contains("This card is treated as a Normal Monster while in the hand or GY.");
    }
    /** Monstre Normal là où la carte se trouve (imprimé, ou Gemini endormi). */
    public boolean isNormalMonster() { return data.isNormalMonster() || isDormantGemini() || isNormalInHandOrGraveyard(); }
    /** Unités de matériel Xyz attachées (vide pour les autres cartes). */
    public List<CardInstance> overlayUnits() { return List.copyOf(overlay); }

    public int currentAtk() { return Math.max(0, originalAtk() + atkModifier); }

    /** ATK d'origine : l'ATK imprimée, sauf si un effet l'a remplacée (la dernière appliquée l'emporte). */
    public int originalAtk() { return originalAtk.isEmpty() ? data.monster() == null ? 0 : Math.max(0, data.monster().atk()) : originalAtk.getLast()[0]; }

    public int atkModifier() { return atkModifier; }
    public int defModifier() { return defModifier; }
    /** Une ATK (DEF) d'origine posée par un effet remplace l'ATK imprimée. */
    public boolean originalReplaced(boolean atk) { return !(atk ? originalAtk : originalDef).isEmpty(); }

    public int currentDef() { return Math.max(0, originalDef() + defModifier); }

    /** DEF d'origine : la DEF imprimée, sauf si un effet l'a remplacée (la dernière appliquée l'emporte). */
    public int originalDef() { return originalDef.isEmpty() ? data.monster() == null ? 0 : Math.max(0, data.monster().def()) : originalDef.getLast()[0]; }

    private String nameOverride;
    /** Nom donné par un effet jusqu'à la fin du tour (Elemental HERO Prisma), ou null. */
    public String nameOverride() { return nameOverride; }

    // ---- mutations (moteur uniquement) ----
    public void setNameOverride(String name) { this.nameOverride = name; }
    private int flippedLife = -1;          // incarnation retournée face recto (Gravekeeper's Ambusher)

    /** Cette carte vient de quitter le Terrain après y avoir été retournée face recto (et pas remise face verso depuis). */
    public boolean leftFieldAfterBeingFlippedUp() { return flippedLife >= 0 && flippedLife == incarnation - 1; }

    public void setPosition(BattlePosition p) {
        if (position != null && position.isFaceUp() && p != null && !p.isFaceUp()) {   // remise face verso : nouvelle carte
            incarnation++;
            geminiUnlocked = false;
            originalAtk.clear();
            originalDef.clear();
            nameOverride = null;
            endCopy();                                                      // la copie finit aussi (CXyz Barian Hope)
            endCopy();
        }
        if (position == BattlePosition.FACE_UP_ATTACK && p == BattlePosition.FACE_UP_DEFENSE) turnedToDefense = true;
        if (zone == ZoneType.MONSTER_ZONE && position != null && !position.isFaceUp() && p != null && p.isFaceUp()) flippedLife = incarnation;
        this.position = p;
    }
    /** Déguise la carte en monstre ; elle reprend sa vraie nature dès qu'elle quitte la zone Monstre. */
    public void disguise(CardData as) { this.data = as; copying = false; }
    public void setFaceUp(boolean faceUp) {
        if (this.faceUp && !faceUp && zone.isOnField()) turnedDown++;
        this.faceUp = faceUp;
    }
    public void setTurnPlaced(int turn) { this.turnPlaced = turn; }
    public void markSummonedThisTurn() { this.summonedThisTurn = true; }
    public void markPositionChanged() { this.positionChangedThisTurn = true; }
    public void markAttacked() { this.attacksThisTurn++; }

    /** Seconde Battle Phase (Weather Report) : chaque monstre peut de nouveau attaquer. */
    public void resetAttacks() { this.attacksThisTurn = 0; }
    public void addStatModifier(int atk, int def) { atkModifier += atk; defModifier += def; }
    /** Remplace l'ATK d'origine ; l'objet rendu permet de retirer ce remplacement à son échéance. */
    public int[] setOriginalAtk(int value) { int[] e = {Math.max(0, value)}; originalAtk.add(e); return e; }
    public void removeOriginal(int[] entry) { originalAtk.remove(entry); originalDef.remove(entry); }
    public int[] setOriginalDef(int value) { int[] e = {Math.max(0, value)}; originalDef.add(e); return e; }
    /** Retournée face verso par un effet : les modifications d'ATK/DEF qui s'appliquaient à elle sont perdues. */
    public void clearStatModifiers() { atkModifier = 0; defModifier = 0; rankLoss = 0; rankSet = 0; rankLossBefore = 0; }
    /** Rang actuel d'un Monstre Xyz (0 sinon). */
    public int rank() { return data.isMonster() && data.monster().isXyz() ? Math.max(1, (rankSet > 0 ? rankSet : data.monster().rank()) - rankLoss) : 0; }
    public boolean rankReduced() { return rankLoss > 0 || rankSet > 0; }
    /** Le Rang devient {@code n} jusqu'à la fin du tour (les réductions déjà là sont écrasées, puis reviennent). */
    public void setRankThisTurn(int n) { if (rankSet == 0) rankLossBefore = rankLoss; rankSet = n; rankLoss = 0; }
    public void reduceRank(int n) { rankLoss += n; }
    public void setEquippedTo(Integer uid) { this.equippedToUid = uid; }
    public void markProperlySummoned() { this.properlySummoned = true; }
    /** Annule une marque posée pour une simple vérification (voir {@code EffectContext.canBeSpecialSummonedProperly}). */
    public void clearProperlySummoned() { this.properlySummoned = false; }

    void place(ZoneType zone, int controller, int sequence) {
        if (this.zone == ZoneType.MONSTER_ZONE && zone != ZoneType.MONSTER_ZONE) { data = printed; copying = false; }
        boolean toScale = zone == ZoneType.SPELL_TRAP_ZONE && sequence >= PlayerState.PENDULUM_LEFT && isPendulumCard();
        if (toScale) data = printed.asPendulumScale();
        else if (data.spellType() == com.ygocraft.engine.card.SpellType.PENDULUM) data = printed;
        boolean leavingField = this.zone.isOnField() && !zone.isOnField();
        if (this.zone != zone) { equipAwakened = false; incarnation++; geminiUnlocked = false; originalAtk.clear(); originalDef.clear(); nameOverride = null; }   // changer de zone = devenir une « nouvelle » carte
        // revenu dans l'Extra Deck ou la main : il faut de nouveau l'Invoquer correctement (Synchro, Fusion, Rituel)
        if ((zone == ZoneType.EXTRA_DECK || zone == ZoneType.HAND) && this.zone != zone) properlySummoned = false;
        this.zone = zone;
        this.controller = controller;
        this.sequence = sequence;
        if (leavingField) { resetOnLeaveField(); turnedToDefense = false; }
        // Cimetière et bannies : face recto, d'où que vienne la carte (main, Deck…) ; un effet qui bannit face verso
        // appelle setFaceUp(false) ensuite
        if (zone == ZoneType.GRAVEYARD || zone == ZoneType.BANISHED) faceUp = true;
        if (zone == ZoneType.OVERLAY) { this.sequence = sequence; faceUp = true; }   // séquence = uid du monstre Xyz porteur
        // dans l'Extra Deck, seuls les monstres Pendule revenus du terrain sont face recto
        if (zone == ZoneType.EXTRA_DECK && !(leavingField && data.isMonster() && data.monster().isPendulum())) faceUp = false;
    }

    void resetTurnFlags() {
        if (rankSet > 0) { rankSet = 0; rankLoss += rankLossBefore; rankLossBefore = 0; }
        summonedThisTurn = false;
        positionChangedThisTurn = false;
        turnedToDefense = false;
        attacksThisTurn = 0;
    }

    /** Une carte qui quitte le terrain redevient une « nouvelle » carte (perd ses modificateurs). */
    private void resetOnLeaveField() {
        sequence = -1;
        position = null;
        faceUp = true;
        atkModifier = 0;
        defModifier = 0;
        rankLoss = 0; rankSet = 0; rankLossBefore = 0;
        equippedToUid = null;
        controller = owner;
    }

    @Override public String toString() { return data.name() + "#" + uid; }
}
