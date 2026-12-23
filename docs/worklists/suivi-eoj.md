**EN COURS : 51/60 cartes**

# Suivi EOJ (case 24q, branche `agent/eoj`)

- [x] Import (60 cartes, 5 Fusions à effet comprises) et câblage
- [x] Lot A : 23 cartes, Magies et Pièges (`EojScriptsA`, `EojBatchATest`)
- [x] Lot B : 28 cartes, monstres et Fusions (`EojScriptsB`, `EojBatchBTest`)
- [ ] Lot C : 9 cartes (Layard, Voltanis, Victory Viper + Power Capsule, Clock Tower Prison + Dreadmaster, Doom Lord, Captain Tenacious, Diamond Dude)

## Notes pour le chef

- **Bug de données hors EOJ** : des Fusions citent des matériels dont l'identifiant n'existe pas dans le mod (autre illustration), donc
  elles sont impossibles à Invoquer avec les vrais matériels. À corriger dans `cards/<set>.json` : Rampart Blaster (een, 58932615 → 58932616),
  Tempest (een, 21844576 → 21844577), Dark Flare Knight (dcr) et Dark Paladin (mfc, 46986414 = Dark Magician), Gatling Dragon (fet, 81480461 = Barrel Dragon).
  Corrigé pour les Fusions EOJ. Un test « chaque `materials` existe dans le catalogue » le signalerait.
- Cartes absentes des données du mod : « Elemental HERO Necroshade » (matériel de Necroid Shaman : substitut obligatoire) et
  « Helios - The Primordial Sun » (Macro Cosmos : l'Invocation facultative est sans effet).
