import { apiGet, apiPost } from '@/api/http'

export const achatsApi = {
  produits: () => apiGet('/achats/produits'),
  creerProduit: (body) => apiPost('/achats/produits', body),
  fournisseurs: () => apiGet('/achats/fournisseurs'),
  creerFournisseur: (body) => apiPost('/achats/fournisseurs', body),

  bonsReception: () => apiGet('/achats/bons-reception'),
  bonReception: (id) => apiGet(`/achats/bons-reception/${id}`),
  creerBonReception: (body) => apiPost('/achats/bons-reception', body),
  validerBonReception: (id) => apiPost(`/achats/bons-reception/${id}/valider`),
  deciderSurplus: (id, body) => apiPost(`/achats/bons-reception/${id}/surplus`, body),

  factures: () => apiGet('/achats/factures'),
  facture: (id) => apiGet(`/achats/factures/${id}`),
  creerFacture: (body) => apiPost('/achats/factures', body),
  controlerFacture: (id) => apiPost(`/achats/factures/${id}/controler`),
  validerFacture: (id) => apiPost(`/achats/factures/${id}/valider`),
  exceptionFacture: (id, body) => apiPost(`/achats/factures/${id}/exception`, body),
  avoir: (id, body) => apiPost(`/achats/factures/${id}/avoir`, body),

  paiements: () => apiGet('/achats/paiements'),
  payer: (body) => apiPost('/achats/paiements', body),
}
