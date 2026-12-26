# Agents de revue (après les lots) : joueur, écran, fidélité

Branche de départ `lot/chef-<set>` (lots fusionnés) ; travaille sur `lot/<rôle>-<set>`. Économie de tokens : section
« Économie de tokens » de docs/AGENT_CONSIGNES.md et docs/AGENT_API.md. Commit + push dès le 1er correctif puis après chacun.
Chaque bug trouvé = un test qui le reproduit, puis le correctif. Aucun raccourci : l'impossible va dans docs/CARD_FIDELITY
« Écarts restants (connus) ». Ne touche pas ROADMAP, ordre_chronologique, banlist, test_decks. Pas d'autres agents.
Cartes : les `docs/worklists/lot-*.md` (un test ne les lit jamais). Fin : rapport de 20 lignes au chef par send_message.

- **joueur-1 / joueur-2** (protocole réseau, `Bp01WireKit`, `WireDuelTest`) : joue les cartes (1 : lots A-D, 2 : E-H) comme un
  joueur avec et sans « passer automatiquement » ; règle « proposé ⇒ accepté » (aucun bouton refusé au clic), bonnes
  cibles, rien de caché visible, depuis la main ET le Cimetière. Fuzz joueur croisé entre lots (classe par groupe, listes
  dans `core/src/test/resources/abyr/`, < 90 s).
- **ecran** (`mod/`, test client `DuelScreenClientTest`, captures CI, `tools/mod-compile.sh`) : libellés ≤ 16 caractères,
  marqueurs avec glyphe + en_us + fr_fr, effet du Cimetière par clic sur la carte ET bouton en bas à gauche, pas de phrase
  dans `ClientCardData`, pas de débordement. Déjà signalés : « Brotherhood of the Fire Fist - Swallow » propose le bouton sans
  3 Formations (refusé ensuite) ; « Lion Emperor » garde le bouton Invoquer d'un même nom (refusé au clic). Corrige au moteur.
- **fidelite** : relis script contre texte (EDOPro / rulings) un échantillon de chaque lot et tous les « écarts » écrits :
  corrige ceux qui sont faisables. Regarde en particulier : Cattle Drive / Star Cradle (restriction si activation annulée),
  Tenken, Heroic Advance, Dododo Bot, Kickfire, Cash Back.
