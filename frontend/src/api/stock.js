import{ apiGet, apiPost} from '@/api/http'
export const stockApi = {
    verifierDemande: (demandeId)=>
        apiPost(`/api/stocks/demandes/${demandeId}/verifier`)
}