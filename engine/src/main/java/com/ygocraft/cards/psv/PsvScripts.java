package com.ygocraft.cards.psv;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;

/**
 * Scripts de PSV. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class PsvScripts {
    private PsvScripts() {}

    /** IDs des cartes à effet de PSV déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
    }

    /** Lot A. */
    static void registerBatchA(CardScriptRegistry r) {
        // Jinzo (77585513L) — Trap Cards, and their effects on the field, cannot be activated. Negate all Trap effects
        // on the field.
        // Parasite Paracide (27911549L) — FLIP: Put this card face-up in your opponent's Deck and shuffle it. When
        // your opponent draws this card, it is Special Summoned to their side of the field in face-up Defense
        // Position, and inflicts 1000 damage to them. Then, while this card is face-up on the field, all monsters your
        // opponent controls become Insect-Type monsters.
        // 7 Completed (86198326L) — Activate this card by choosing ATK or DEF; equip only to a Machine monster. It
        // gains 700 ATK or DEF, depending on the choice.
        // Lightforce Sword (49587034L) — Banish 1 random card from your opponent's hand, face-down. During your
        // opponent's 4th Standby Phase after this card's activation, return that card to their hand.
        // Chain Destruction (1248895L) — When a monster(s) with 2000 or less ATK is Summoned: Target 1 of them;
        // destroy all cards with that name in its controller's hand and Main Deck.
        // Time Seal (35316708L) — Skip the Draw Phase of your opponent's next turn.
        // Graverobber (61705417L) — Select 1 Spell Card from your opponent's Graveyard. You can use it as your hand
        // until the end of the turn. If you use it, you take 2000 points of damage.
        // Gift of The Mystical Elf (98299011L) — Increase your Life Points by 300 points for each monster on the field.
        // The Eye of Truth (34694160L) — Your opponent must keep their hand revealed. Once per turn, during your
        // opponent's Standby Phase, if they have a Spell(s) in their hand: They gain 1000 LP if they have a Spell(s)
        // in their hand at resolution.
        // Dust Tornado (60082869L) — Target 1 Spell/Trap your opponent controls; destroy that target, then you can Set
        // 1 Spell/Trap from your hand.
        // Call of the Haunted (97077563L) — Activate this card by targeting 1 monster in your GY; Special Summon that
        // target in Attack Position. When this card leaves the field, destroy that monster. When that monster is
        // destroyed, destroy this card.
        // Solomon's Lawbook (23471572L) — Skip your next Standby Phase.
        // Earthshaker (60866277L) — Select 2 Monster Card Attributes. Your opponent then selects 1 of the 2 Attributes
        // and destroys all face-up monsters with that Attribute on the field.
        // Enchanted Javelin (96355986L) — Select 1 attacking monster. Gain Life Points equal to its ATK.
        // Mirror Wall (22359980L) — Each of your opponent's monsters that conducted an attack while this card was
        // face-up on the field has its ATK halved as long as this card remains on the field. During each of your
        // Standby Phases, pay 2000 LP or destroy this card.
        // Gust (73079365L) — You can activate this card when 1 or more of your Spell Cards are destroyed and sent from
        // the field to the Graveyard by a card effect your opponent controls. Destroy 1 Spell or Trap Card on the
        // field.
        // Driving Snow (473469L) — You can only activate this card when 1 or more of your Trap Cards are destroyed and
        // sent from the field to the Graveyard by a card effect your opponent controls. Destroy 1 Spell or Trap Card
        // on the field.
        // Armored Glass (36868108L) — You can only activate this card when a monster is equipped with an Equip Card.
        // Negate the effects of all Equip Cards on the field during the turn this card is activated.
        // World Suppression (12253117L) — You can only activate this card when a Field Spell Card is activated. Negate
        // the Field Spell Card during the turn this card is activated.
        // Mystic Probe (49251811L) — You can only activate this card when a Continuous Spell Card is activated. Negate
        // all Continuous Spell Cards during the turn this card is activated.
        // Metal Detector (75646520L) — You can only activate this card when a Continuous Trap Card is activated.
        // Negate all Continuous Trap Cards during the turn this card is activated.
        // Numinous Healer (2130625L) — You can only activate this card when you take damage to your Life Points.
        // Increase your Life Points by 1000 points. Also, increase your Life Points by 500 points for each "Numinous
        // Healer" card in your Graveyard.
        // Appropriate (48539234L) — Activate only when your opponent draws a card(s) outside of either Draw Phase.
        // After that, each time your opponent draws a card(s) outside of either Draw Phase, immediately draw 2 cards.
        // Forced Requisition (74923978L) — You can activate this card when you discard from your hand. After that,
        // each time you discard from your hand, your opponent must also discard the same number of cards from his/her
        // hand.
        // DNA Surgery (74701381L) — Activate this card by declaring 1 Monster Type. All face-up monsters on the field
        // become that Type.
        // The Regulation of Tribe (296499L) — Declare 1 Type of monster. Monsters of the declared Type cannot attack.
        // Tribute 1 monster from your side of the field during each of your Standby Phases. If you do not, this card
        // is destroyed.
        // Backup Soldier (36280194L) — While there are 5 or more monsters in your Graveyard: Target up to 3 non-Effect
        // Monsters with 1500 or less ATK in your Graveyard; add them to your hand.
        // Major Riot (9074847L) — You can activate this card when 1 or more of your monsters are returned from the
        // field to your hand by your opponent's effect. Return all Monster Cards on the field to your respective
        // hands. Both you and your opponent then Special Summon from your hand the same number of Monster Cards on the
        // field in face-down Defense Position.
        // Ceasefire (36468556L) — If a face-down Defense Position monster or an Effect Monster is on the field: Change
        // all face-down Defense Position monsters on the field to face-up Defense Position (Flip monsters' effects are
        // not activated at this time), also inflict 500 damage to your opponent for each Effect Monster on the field.
        // Light of Intervention (62867251L) — While this card is on the field, Monster Cards cannot be Set or flipped
        // face-down. If a Monster Card would be Set, it must be Normal Summoned in face-up Defense Position.
        // Respect Play (8951260L) — During their respective turns, each player must show their opponent their hand.
        // Magical Hats (81210420L) — During your opponent's Battle Phase: Choose 2 Spell/Trap Cards from your Deck and
        // 1 monster in your Main Monster Zone. Special Summon them as Normal Monsters (ATK 0/DEF 0) in face-down
        // Defense Position, Set the chosen monster if it is face-up, and shuffle them on the field. The 2 cards chosen
        // from your Deck are destroyed at the end of the Battle Phase, and cannot remain on the field except during
        // this Battle Phase.
        // Nobleman of Crossout (71044499L) — Target 1 face-down monster on the field; destroy that target, and if you
        // do, banish it, then, if it was a Flip monster, each player reveals their Main Deck, then banishes all cards
        // from it with that monster's name.
        // Nobleman of Extermination (17449108L) — Select, destroy, and remove from play 1 face-down Spell or Trap
        // Card. If it was a Trap Card, both players must remove from play all copies of that card from their Decks.
        // The Shallow Grave (43434803L) — Each player targets 1 monster in their own GY; each player Special Summons
        // the target from their GY in face-down Defense Position.
        // Premature Burial (70828912L) — Activate this card by paying 800 LP, then target 1 monster in your Graveyard;
        // Special Summon that target in Attack Position and equip it with this card. When this card is destroyed,
        // destroy the equipped monster.
        // Inspection (16227556L) — During your opponent's Standby Phase, you can pay 500 Life Points to randomly
        // select 1 card in your opponent's hand and look at it.
        // Prohibition (43711255L) — Activate by declaring 1 card name. Cards with that name, and their effects, cannot
        // be used. Cards already on the field are not affected (including face-down cards).
        // Morphing Jar #2 (79106360L) — FLIP: Shuffle all monsters on the field into the Deck. Then, each player
        // excavates cards from the top of their Deck, until they excavate the same number of monsters they shuffled
        // into their Main Deck. Special Summon all excavated Level 4 or lower monsters in face-down Defense Position,
        // also send the remaining cards to the Graveyard.
        // Kiseitai (4266839L) — When your opponent's monster attacks this card in face-down Defense Position, this
        // card becomes an Equip Spell Card equipped to the attacking monster (No damage calculation is conducted).
        // During each of your opponent's Standby Phases, increase your Life Points by half of the ATK of the monster
        // equipped with this card.
        // Buster Blader (78193831L) — Gains 500 ATK for each Dragon monster your opponent controls or is in their GY.
        // Michizure (37580756L) — When a monster is sent from the field to your GY, even during the Damage Step:
        // Target 1 monster on the field; destroy it.
        // Minor Goblin Official (1918087L) — You can only activate this card when your opponent's Life Points are 3000
        // or less. Inflict 500 points of damage to your opponent's Life Points during each of his/her Standby Phases.
        // Gamble (37313786L) — You can only activate this card when your opponent's hand is 6 or more cards and your
        // hand is 2 or less. Toss a coin and call heads or tails. If you call it right, draw until your hand has 5
        // cards. If you call it wrong, skip your next turn.
        // Attack and Receive (63689843L) — You can only activate this card when you take damage to your Life Points.
        // Inflict 700 points of damage to your opponent's Life Points. Also, inflict 300 points of damage to your
        // opponent's Life Points for each "Attack and Receive" card in your Graveyard.
        // Solemn Wishes (35346968L) — Increase your Life Points by 500 points each time you draw a card (or cards).
        // Skull Invitation (98139712L) — Each time a card(s) is sent to the Graveyard, inflict 300 damage to its owner
        // for each card sent.
        // Bubonic Vermin (6104968L) — FLIP: You can Special Summon 1 "Bubonic Vermin" from your Deck in face-down
        // Defense Position. Then shuffle your Deck.
        // Burning Land (24294108L) — When this card is activated: If there are any Field Spell Cards on the field,
        // destroy them. During each player's Standby Phase: The turn player takes 500 damage.
        // Cold Wave (60682203L) — This card can only be activated at the start of Main Phase 1. Until your next turn,
        // you and your opponent cannot play or Set any Spell or Trap Cards.
        // Fairy Meteor Crush (97687912L) — If the equipped monster attacks a Defense Position monster, inflict
        // piercing battle damage to your opponent.
        // Limiter Removal (23171610L) — Double the ATK of all Machine monsters you currently control, until the end of
        // this turn. During the End Phase of this turn, destroy those monsters.
        // Rain of Mercy (66719324L) — Increases the Life Points of both players by 1000 points.
        // Monster Recovery (93108433L) — Target 1 monster you control that is owned by you; if that monster is still
        // on the field, shuffle it and your entire hand into the Deck, also, after that, draw cards equal to the
        // number of cards you shuffled from your hand into the Deck by this effect. (You cannot activate this card if
        // you have a card in your hand that is owned by your opponent.)
        // Shift (59560625L) — When your opponent targets exactly 1 monster you control (and no other cards) for an
        // attack, or with a Spell/Trap effect: Target another monster you control that would be an appropriate target;
        // that attack/Spell/Trap now targets the new target.
        // Insect Imitation (96965364L) — Tribute 1 monster. Special Summon 1 Insect-Type monster from your Deck whose
        // Level is 1 higher than the Tributed monster's.
        // Dimensionhole (22959079L) — Select 1 monster on your side of the field and remove it from play until your
        // next Standby Phase. While the monster is removed from play, the Monster Card Zone of the selected monster
        // cannot be used.
        // Ground Collapse (90502999L) — Select 2 Main Monster Zones on the field. Neither player can use the selected
        // zones. You cannot select a zone that is occupied by a Monster Card.
        // Magic Drain (59344077L) — When your opponent activates a Spell Card: They can discard 1 Spell Card to negate
        // this card's effect, otherwise negate the activation of their Spell Card, and if you do, destroy it.
        // Infinite Dismissal (54109233L) — Level 3 or lower monsters are destroyed during the End Phase of the turn
        // that they are Normal Summoned or Flip Summoned.
        // Gravity Bind (85742772L) — Level 4 or higher monsters cannot attack.
        // Type Zero Magic Crusher (21237481L) — Discard 1 Spell Card from your hand to inflict 500 points of damage to
        // your opponent's Life Points.
        // Shadow of Eyes (58621589L) — When a monster(s) is Set on your opponent's field: Target 1 of those Set
        // monsters; change that Set monster to face-up Attack Position. (Flip Effects are not activated.)
        // The Legendary Fisherman (3643300L) — While "Umi" is on the field, this card is unaffected by Spell effects
        // and cannot be targeted for attacks, but does not prevent your opponent from attacking you directly.
        // Sword Hunter (51345461L) — At the end of the Battle Phase, if this card destroyed a monster(s) by battle and
        // sent it to the Graveyard this Battle Phase: Equip all those monsters from the Graveyard to this card as an
        // Equip Spell Card(s) with this effect. ● The equipped monster gains 200 ATK.
        // Drill Bug (88733579L) — When this card inflicts Battle Damage to your opponent's Life Points, you can select
        // 1 "Parasite Paracide" card from your Deck, shuffle the Deck, and place "Parasite Paracide" on top of the
        // Deck.
        // Deepsea Warrior (24128274L) — As long as "Umi" is face-up on the field, this card is unaffected by any Spell
        // Cards.
        // Bite Shoes (50122883L) — FLIP: Change the battle position of 1 face-up monster on the field.
        // Invitation to a Dark Sleep (52675689L) — When this monster is summoned (excluding Special Summon), select 1
        // of your opponent's monsters. As long as this card remains face-up on the field, the selected monster cannot
        // attack.
        // Hayabusa Knight (21015833L) — This card can make a second attack during each Battle Phase.
        // Bombardment Beetle (57409948L) — FLIP: Pick up and see 1 face-down Defense Position Monster Card on your
        // opponent's side of the field. If it is an Effect Monster, destroy it (its Flip Effect is not activated), and
        // if the card is not, return it to its original position.
        // 4-Starred Ladybug of Doom (83994646L) — FLIP: Destroy all Level 4 monsters your opponent controls.
        // Vampire Baby (56387350L) — At the end of the Battle Phase, if this card destroyed a monster by battle and
        // sent it to the Graveyard this turn: You can Special Summon that monster to your side of the field.
        // Mad Sword Beast (79870141L) — If this card attacks a Defense Position monster, inflict piercing battle
        // damage.
        // Goblin Attack Force (78658564L) — If this card attacks, it is changed to Defense Position at the end of the
        // Battle Phase, and its battle position cannot be changed until the End Phase of your next turn.
        // The Fiend Megacyber (66362965L) — If your opponent controls at least 2 more monsters than you do, you can
        // Special Summon this card (from your hand).
        // Gearfried the Iron Knight (423705L) — If either player equips an Equip Card(s) to this card: Destroy that
        // Equip Card(s).
        // Insect Barrier (23615409L) — Insect-Type monsters your opponent controls cannot declare an attack.
        // Imperial Order (61740673L) — Negate all Spell effects on the field. Once per turn, during the Standby Phase,
        // you must pay 700 LP (this is not optional), or this card is destroyed.
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
