import { apiGet, apiPost } from '@/api/http'

export const bloc4Api = {
  lister: () => apiGet('/bloc4/bons-commande'),
  creer: (proforma) => apiPost('/bloc4/bons-commande', proforma),
  budget: (id, disponible, commentaire) => apiPost(`/bloc4/bons-commande/${id}/budget`, { disponible, commentaire }),
  approuver: (id) => apiPost(`/bloc4/bons-commande/${id}/approuver`),
  annuler: (id) => apiPost(`/bloc4/bons-commande/${id}/annuler`),
  cloturer: (id) => apiPost(`/bloc4/bons-commande/${id}/cloturer`),
  reception: (id, data) => apiPost(`/bloc4/bons-commande/${id}/receptions`, data),
  deciderSurplus: (brId, ligneId, accepter, motif) => apiPost(`/bloc4/receptions/${brId}/lignes/${ligneId}/decision-surplus`, { accepter, motif }),
  validerReception: (id) => apiPost(`/bloc4/receptions/${id}/valider`)
}
