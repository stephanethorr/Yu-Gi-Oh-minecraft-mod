# Audit des cartes depuis LODT (consigne du propriétaire : « beaucoup d'effets ne marchent pas »)

Branche `audit/<n>` partie de `origin/lot/base-audit`. Lis CLAUDE.md, docs/AGENT_START.md (§3, §5, recettes), ta liste
`docs/worklists/audit-<n>.md`. Active le skill ponytail. PAS d'autres agents.

But : trouver et corriger les effets qui ne marchent pas POUR LE JOUEUR. Ordre, pour ne pas brûler de tokens :
1. Détecteur d'abord : un test jetable (non commité) qui fait jouer des centaines de duels de bots avec les cartes de ta
   liste et note, par carte et clé d'effet, si l'effet a été PROPOSÉ au moins une fois. Jamais proposé = premier suspect.
2. Puis relis script contre texte pour chaque carte (chaque phrase : condition, coût, cible, « once per turn »,
   obligatoire/optionnel, effets depuis la main ou le Cimetière, restrictions).
3. Puis l'écran : ce que `ClientCardData` / `DuelScreen` devinent d'après le texte (procédures d'Invocation, Sacrifices,
   Cimetière, boutons, plusieurs effets à choisir). Connu : Dragon Armé des Ténèbres (l'écran demandait un monstre),
   Hérisson à Boulons (effet depuis le Cimetière introuvable à l'écran).
4. Chaque bug = un test qui le reproduit comme en jeu (effet proposé, cibles surlignées), puis la correction à la racine.
- Suite complète `tools/local-test.sh --parallel` verte avant de pousser ; `tools/mod-compile.sh` si `mod/` change.
- Ne touche PAS : ROADMAP, ordre_chronologique, banlist, test_decks.json. Jamais sur main, jamais de push forcé.
- Fin : rapport au chef par `send_message`, 20 lignes max : nb de cartes vérifiées (et celles que tu n'as PAS vues), bugs
  corrigés (noms français), ce qu'il faut essayer en jeu.
