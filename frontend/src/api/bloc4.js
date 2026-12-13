import { apiGet, apiPost } from '@/api/http'

export const bloc4Api = {
  proformasValidees: () => apiGet('/bloc4/proformas-validees'),
  lister: () => apiGet('/bloc4/bons-commande'),
  creer: (proformaRef) => apiPost('/bloc4/bons-commande', { proformaRef }),
  budget: (id, disponible, commentaire) => apiPost(`/bloc4/bons-commande/${id}/budget`, { disponible, commentaire }),
  approuver: (id) => apiPost(`/bloc4/bons-commande/${id}/approuver`),
  annuler: (id, motif) => apiPost(`/bloc4/bons-commande/${id}/annuler`, { motif }),
  cloturer: (id) => apiPost(`/bloc4/bons-commande/${id}/cloturer`),
  reception: (id, data) => apiPost(`/bloc4/bons-commande/${id}/receptions`, data),
  deciderSurplus: (brId, ligneId, accepter, motif) => apiPost(`/bloc4/receptions/${brId}/lignes/${ligneId}/decision-surplus`, { accepter, motif }),
  validerReception: (id) => apiPost(`/bloc4/receptions/${id}/valider`),
  proposerAvenant: (id, data) => apiPost(`/bloc4/bons-commande/${id}/avenants`, data),
  deciderAvenant: (id, budgetDisponible, motif) => apiPost(`/bloc4/avenants/${id}/decision-budget`, { budgetDisponible, motif })
}
