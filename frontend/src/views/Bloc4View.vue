<script setup>
import { onMounted, ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { bloc4Api } from '@/api/bloc4'

const auth = useAuthStore()
const bons = ref([])
const selected = ref(null)
const error = ref('')
const info = ref('')
const busy = ref(false)
const brForm = ref(null)
const motifs = ref({})
const role = auth.role
const ar = (n) => new Intl.NumberFormat('fr-FR').format(Number(n || 0)) + ' Ar'
const libelleReception = (s) => ({ NON_RECU: 'Non reçu', PARTIELLEMENT_RECU: 'Partiellement reçu', ENTIEREMENT_RECU: 'Entièrement reçu' }[s] || s)

async function charger(keepId = selected.value?.id) {
  bons.value = await bloc4Api.lister()
  if (keepId) selected.value = bons.value.find(b => b.id === keepId) || null
}
function nouvelleReception(bc) {
  brForm.value = { bcId: bc.id, numeroBl: '', observations: '', lignes: bc.lignes.map(l => ({ ligneCommandeId: l.id, designation: l.designation, reliquat: l.reliquat, recue: 0, acceptee: 0, refusee: 0, surplus: 0, surplusPrix: null, surplusDelai: null })) }
}
async function run(action, success) {
  error.value = ''; info.value = ''; busy.value = true
  try { await action(); await charger(); info.value = success }
  catch (e) { error.value = e.message }
  finally { busy.value = false }
}
async function creerBr() {
  const f = brForm.value
  await run(() => bloc4Api.reception(f.bcId, { arriveeLe: new Date().toISOString(), numeroBl: f.numeroBl, receptionnaire: auth.user?.nom || auth.user?.email || 'RH', observations: f.observations, lignes: f.lignes.filter(l => Number(l.recue) > 0).map(({ ligneCommandeId, recue, acceptee, refusee, surplus, surplusPrix, surplusDelai }) => ({ ligneCommandeId, recue: Number(recue), acceptee: Number(acceptee), refusee: Number(refusee), surplus: Number(surplus || 0), surplusPrix: surplus ? Number(surplusPrix) : null, surplusDelai: surplus ? Number(surplusDelai) : null })) }), 'Bon de réception enregistré. Décidez les surplus avant validation.')
  brForm.value = null
}
async function decision(br, ligne, accepter) {
  const motif = motifs.value[ligne.id] || ''
  await run(() => bloc4Api.deciderSurplus(br.id, ligne.id, accepter, motif), `Surplus ${accepter ? 'accepté' : 'refusé'}.`)
}
onMounted(() => charger().catch(e => { error.value = e.message }))
</script>

<template>
  <section class="purchase">
    <header class="page-head">
      <div><h1 class="page-title">Commandes et réceptions</h1><p class="page-sub">Bloc 4 · bons de commande fournisseur et suivi des BR</p></div>
      <button class="btn btn-ghost" :disabled="busy" @click="charger()">Actualiser</button>
    </header>
    <p v-if="error" class="notice error">{{ error }}</p><p v-if="info" class="notice success">{{ info }}</p>
    <div class="layout">
      <section class="card list">
        <div class="card-head"><h2>Bons de commande</h2></div>
        <div v-if="!bons.length" class="empty">Aucun bon de commande. Le Bloc 3 peut transmettre un pro-forma validé via le contrat d’intégration.</div>
        <button v-for="bc in bons" :key="bc.id" class="bc-row" :class="{ active: selected?.id === bc.id }" @click="selected = bc; brForm = null">
          <strong>{{ bc.numero }}</strong><span>{{ bc.fournisseur }}</span><small>{{ bc.statut }} · {{ libelleReception(bc.statutReception) }}</small>
        </button>
      </section>
      <section class="card detail">
        <template v-if="selected">
          <div class="card-head"><div><h2>{{ selected.numero }}</h2><p class="page-sub">{{ selected.fournisseur }} · DA {{ selected.daRef || '—' }} · Pro-forma {{ selected.proformaRef }} · {{ libelleReception(selected.statutReception) }}</p></div><strong>{{ ar(selected.totalInitial) }}</strong></div>
          <div class="actions">
            <button v-if="role === 'FINANCE' && selected.statut === 'EN_ATTENTE_BUDGET'" class="btn" :disabled="busy" @click="run(() => bloc4Api.budget(selected.id, true, 'Disponibilité confirmée'), 'Budget confirmé.')">Confirmer le budget</button>
            <button v-if="role === 'FINANCE' && selected.statut === 'EN_ATTENTE_BUDGET'" class="btn btn-danger" :disabled="busy" @click="run(() => bloc4Api.budget(selected.id, false, 'Budget indisponible'), 'Budget refusé.')">Refuser le budget</button>
            <button v-if="role === 'DIRECTION' && selected.statut === 'A_APPROUVER'" class="btn" :disabled="busy" @click="run(() => bloc4Api.approuver(selected.id), 'Bon de commande approuvé.')">Approuver le BC</button>
            <button v-if="role === 'RH' && selected.statut === 'APPROUVE'" class="btn" @click="nouvelleReception(selected)">Créer un BR</button>
            <button v-if="role === 'RH' && selected.statut !== 'ANNULE' && !selected.receptions?.length" class="btn btn-danger" :disabled="busy" @click="run(() => bloc4Api.annuler(selected.id), 'BC annulé.')">Annuler</button>
            <button v-if="['RH','FINANCE'].includes(role) && selected.statutReception === 'ENTIEREMENT_RECU' && selected.statut !== 'CLOTURE'" class="btn btn-ghost" :disabled="busy" @click="run(() => bloc4Api.cloturer(selected.id), 'BC clôturé.')">Clôturer</button>
          </div>
          <div class="table-wrap"><table class="table"><thead><tr><th>Produit</th><th>Quantité</th><th>PU</th><th>Reliquat</th></tr></thead><tbody><tr v-for="l in selected.lignes" :key="l.id"><td>{{ l.designation }} <small>{{ l.produitRef }}</small></td><td>{{ l.quantite }} {{ l.unite }}</td><td>{{ ar(l.prixUnitaire) }}</td><td>{{ l.reliquat }}</td></tr></tbody></table></div>
          <form v-if="brForm" class="br-form" @submit.prevent="creerBr">
            <h3>Nouveau bon de réception</h3><label>Numéro du BL fournisseur<input v-model="brForm.numeroBl" class="input"></label>
            <div v-for="l in brForm.lignes" :key="l.ligneCommandeId" class="receive-line"><strong>{{ l.designation }}</strong><small>Reliquat {{ l.reliquat }}</small><div class="receive-grid"><label>Reçue<input v-model.number="l.recue" type="number" min="0" step="0.001" class="input"></label><label>Acceptée<input v-model.number="l.acceptee" type="number" min="0" step="0.001" class="input"></label><label>Refusée<input v-model.number="l.refusee" type="number" min="0" step="0.001" class="input"></label><label>Surplus<input v-model.number="l.surplus" type="number" min="0" step="0.001" class="input"></label></div><div v-if="l.surplus" class="receive-grid"><label>Prix unitaire surplus<input v-model.number="l.surplusPrix" type="number" min="0" step="0.01" class="input"></label><label>Délai paiement (jours)<input v-model.number="l.surplusDelai" type="number" min="0" class="input"></label></div></div>
            <label>Observations (obligatoires si refus/surplus)<textarea v-model="brForm.observations" class="textarea" /></label><div class="actions"><button class="btn" :disabled="busy">Enregistrer le BR</button><button type="button" class="btn btn-ghost" @click="brForm = null">Fermer</button></div>
          </form>
          <section v-for="br in selected.receptions" :key="br.id" class="receipt"><h3>BR #{{ br.id }} · BL {{ br.numeroBl || '—' }} · {{ br.statut }}</h3><p>{{ br.arriveeLe }} · {{ br.receptionnaire }}</p><p>{{ br.observations }}</p><div v-for="l in br.lignes" :key="l.id" class="surplus-row"><span>{{ l.produitRef }} · reçue {{ l.recue }}, acceptée {{ l.acceptee }}, refusée {{ l.refusee }}<template v-if="l.surplus"> · surplus {{ l.surplus }} ({{ l.surplusDecision }})</template><template v-if="l.retourTrace"> · retour tracé</template></span><div v-if="role === 'DIRECTION' && l.surplus > 0 && l.surplusDecision === 'EN_ATTENTE'" class="actions"><input v-model="motifs[l.id]" class="input" placeholder="Motif obligatoire si refus"><button class="btn btn-success btn-sm" @click="decision(br,l,true)">Accepter</button><button class="btn btn-danger btn-sm" @click="decision(br,l,false)">Refuser</button></div></div><button v-if="role === 'RH' && br.statut === 'BROUILLON'" class="btn btn-sm" :disabled="busy" @click="run(() => bloc4Api.validerReception(br.id), 'BR validé ; événements d’intégration créés.')">Valider le BR</button></section>
          <p class="integration-note">Aucun stock ni paiement n’est géré ici. Les événements d’entrée, de retour et de surplus accepté sont émis à destination des Blocs 2 et 5.</p>
        </template><div v-else class="empty">Sélectionnez un bon de commande.</div>
      </section>
    </div>
  </section>
</template>

<style scoped>
.layout{display:grid;grid-template-columns:minmax(230px,300px) 1fr;gap:1rem}.bc-row{width:100%;display:flex;flex-direction:column;gap:.25rem;text-align:left;border:0;border-bottom:1px solid var(--border);background:white;padding:1rem;cursor:pointer}.bc-row.active{background:var(--primary-50)}.bc-row span,.bc-row small,.receipt p{color:var(--muted)}.detail{min-width:0}.actions{display:flex;gap:.5rem;align-items:center;flex-wrap:wrap;padding:1rem}.notice{padding:.8rem 1rem;border-radius:10px;margin-bottom:1rem}.error{background:var(--danger-50);color:var(--danger)}.success{background:var(--success-50);color:var(--success)}.br-form,.receipt{padding:1rem 1.4rem;border-top:1px solid var(--border);display:grid;gap:.8rem}.br-form label{display:grid;gap:.35rem;font-weight:600;font-size:.85rem}.receive-line{padding:1rem;background:var(--surface-2);border-radius:10px;display:grid;gap:.6rem}.receive-line small{color:var(--muted)}.receive-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:.6rem}.receive-grid label{font-size:.78rem}.surplus-row{padding:.7rem 0;border-bottom:1px solid var(--border)}.surplus-row .actions{padding:.4rem 0}.integration-note{padding:1rem;color:var(--muted);font-size:.82rem}@media(max-width:850px){.layout{grid-template-columns:1fr}.receive-grid{grid-template-columns:repeat(2,minmax(0,1fr))}}
</style>
