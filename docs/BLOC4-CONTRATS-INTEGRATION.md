# Bloc 4 — contrats d’intégration MVP

Le Bloc 4 est dans la même application RH et réutilise ses comptes/autorités (`RH`, `FINANCE`, `DIRECTION`). Le dépôt ne contient pas le modèle métier pro-forma fournisseur : le Bloc 3 visible porte sur les propositions d’emploi. Aucune donnée fournisseur ou DA n’est donc fabriquée ici.

## Entrée Bloc 3 → Bloc 4

`POST /api/bloc4/bons-commande` (autorité `RH`) reçoit l’objet `ProformaValide` suivant. Le producteur doit garantir que `validee=true` signifie le choix de pro-forma confirmé par le workflow du Bloc 3. La référence source, la DA et les références de lignes sont conservées.

```json
{
  "fournisseur": "Fournisseur référencé",
  "proformaRef": "PF-2026-001",
  "daRef": "DA-2026-010",
  "validee": true,
  "dateLivraison": "2026-12-20",
  "delaiPaiement": 30,
  "taxes": 2000,
  "conditions": "Livraison au magasin central",
  "lignes": [{
    "ligneRef": "PF-L1", "produitRef": "ART-10", "designation": "Article",
    "quantite": 100, "prixUnitaire": 10000, "unite": "pièce"
  }]
}
```

Le contrat ne copie pas les données de produit dans un inventaire : ce sont des références/valeurs historiques du document source. Un pro-forma ne peut créer qu’un BC non annulé. Le contrôle budgétaire est configurable par décision (`POST /bons-commande/{id}/budget`) : la Finance confirme/refuse explicitement; une confirmation seule rend le BC approuvable par la Direction. Le montant initial du BC est figé; aucun endpoint de modification après approbation n’est fourni dans ce MVP.

## Sortie Bloc 4 → Bloc 2 et Bloc 5

À la validation d’un BR, les événements sont ajoutés dans `b4_evenement_outbox`, dans la même transaction que le BR et le recalcul du BC. `GET /api/bloc4/evenements-integration` expose les événements `A_TRANSMETTRE` au consommateur connecté. Les types sont :

- `STOCK_ENTREE` (Bloc 2) : uniquement les quantités ordinaires acceptées et les surplus acceptés.
- `FOURNISSEUR_RETOUR` (Bloc 2) : quantités refusées ordinaires et surplus refusés, avec références de produit/ligne BC.
- `BLOC5_SURPLUS_ACCEPTE` (Bloc 5) : une entrée par surplus accepté avec `quantite`, `prixUnitaire`, `delaiPaiementJours`, `bcId` et `brId`, distincte des lignes initiales.

Exemple de payload stock :

```json
[{"produitRef":"ART-10","ligneBCId":1,"quantite":55}]
```

Les événements ne signifient pas que le Bloc 2 a effectivement comptabilisé le stock ou que le Bloc 5 a créé une facture/paiement. Les deux consommateurs doivent traiter de manière idempotente la clé `(type, referenceType, referenceId)`, puis acquitter l’événement via `POST /api/bloc4/evenements-integration/{id}/acquitter` (autorité RH MVP) pour le passer à `TRANSMIS`. Le statut de paiement n’est pas stocké dans le Bloc 4.

## Règles de quantités

Le BR porte `recue = acceptee + refusee + surplus`. Seule `acceptee` est ajoutée au cumul commandé. Le reliquat est `quantité BC − cumul accepté ordinaire validé`; le surplus accepté ne le réduit pas. Un BR avec surplus ne peut être validé qu’après décision de la Direction. Refuser le surplus exige un motif, et génère un événement de retour fournisseur.

## Rôles opérationnels

Le projet ne définit pas de rôle Achat ou Magasinier. Par défaut MVP documenté, `RH` correspond au service achats/réceptionnaire, `FINANCE` confirme le budget et `DIRECTION` approuve le BC et tranche les surplus. Les comptes RH existants restent les seuls comptes nécessaires au test fonctionnel initial.
