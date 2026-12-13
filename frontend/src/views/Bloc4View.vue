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
const proformaForm = ref(null)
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
function ouvrirImportProforma() {
  proformaForm.value = { fournisseur: '', proformaRef: '', daRef: '', validee: false, dateLivraison: '', delaiPaiement: 0, taxes: 0, conditions: '', lignes: [{ ligneRef: '', produitRef: '', designation: '', quantite: 1, prixUnitaire: 0, unite: 'pièce' }] }
}
function ajouterLigneProforma() {
  proformaForm.value.lignes.push({ ligneRef: '', produitRef: '', designation: '', quantite: 1, prixUnitaire: 0, unite: 'pièce' })
}
async function creerBC() {
  const f = proformaForm.value
  error.value = ''; info.value = ''; busy.value = true
  try {
    const bc = await bloc4Api.creer({ ...f, dateLivraison: f.dateLivraison || null, delaiPaiement: Number(f.delaiPaiement), taxes: Number(f.taxes), lignes: f.lignes.map(l => ({ ...l, quantite: Number(l.quantite), prixUnitaire: Number(l.prixUnitaire) })) })
    proformaForm.value = null
    await charger()
    selected.value = bons.value.find(b => b.id === bc.id) || bc
    info.value = 'Bon de commande créé. Il attend la confirmation budgétaire de la Finance.'
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
const etapeWorkflow = (bc) => {
  if (bc.statut === 'EN_ATTENTE_BUDGET') return 2
  if (bc.statut === 'A_APPROUVER') return 3
  if (bc.statut === 'APPROUVE' && bc.statutReception === 'ENTIEREMENT_RECU') return 5
  if (bc.statut === 'APPROUVE') return 4
  if (bc.statut === 'CLOTURE') return 6
  return 0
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
    <section class="workflow card">
      <h2>Workflow du Bloc 4</h2>
      <ol class="workflow-steps"><li>Pro-forma validé<span>RH · création du BC</span></li><li>Contrôle budgétaire<span>Finance</span></li><li>Approbation<span>Direction générale</span></li><li>Réceptions et surplus<span>RH + Direction</span></li><li>Clôture<span>Reliquat nul</span></li></ol>
    </section>
    <div class="layout">
      <section class="card list">
        <div class="card-head"><h2>Bons de commande</h2><button v-if="role === 'RH'" class="btn btn-sm" @click="ouvrirImportProforma">Importer un pro-forma</button></div>
        <form v-if="proformaForm" class="br-form" @submit.prevent="creerBC">
          <h3>Pro-forma fournisseur validé</h3><p class="integration-note">Saisie de transition pour transmettre les données du Bloc 3. Recopiez les références du pro-forma validé ; aucune donnée fournisseur n’est préremplie.</p>
          <label class="check-line"><input v-model="proformaForm.validee" type="checkbox" required> Je confirme que ce pro-forma a été validé par le Bloc 3</label>
          <label>Fournisseur<input v-model.trim="proformaForm.fournisseur" class="input" required></label>
          <div class="receive-grid"><label>Référence pro-forma<input v-model.trim="proformaForm.proformaRef" class="input" required></label><label>Référence DA<input v-model.trim="proformaForm.daRef" class="input" required></label><label>Livraison prévue<input v-model="proformaForm.dateLivraison" type="date" class="input"></label><label>Délai paiement (jours)<input v-model.number="proformaForm.delaiPaiement" type="number" min="0" class="input"></label><label>Taxes<input v-model.number="proformaForm.taxes" type="number" min="0" step="0.01" class="input"></label></div>
          <label>Conditions<textarea v-model="proformaForm.conditions" class="textarea" /></label>
          <div v-for="(l, i) in proformaForm.lignes" :key="i" class="receive-line"><strong>Ligne {{ i + 1 }}</strong><div class="receive-grid"><label>Réf. ligne source<input v-model.trim="l.ligneRef" class="input" required></label><label>Réf. produit<input v-model.trim="l.produitRef" class="input" required></label><label>Désignation<input v-model.trim="l.designation" class="input" required></label><label>Quantité<input v-model.number="l.quantite" type="number" min="0.001" step="0.001" class="input" required></label><label>Prix unitaire<input v-model.number="l.prixUnitaire" type="number" min="0" step="0.01" class="input" required></label><label>Unité<input v-model.trim="l.unite" class="input"></label></div><button v-if="proformaForm.lignes.length > 1" type="button" class="btn btn-danger btn-sm" @click="proformaForm.lignes.splice(i, 1)">Retirer la ligne</button></div>
          <div class="actions"><button type="button" class="btn btn-ghost" @click="ajouterLigneProforma">Ajouter une ligne</button><button class="btn" :disabled="busy || !proformaForm.validee">Créer le BC</button><button type="button" class="btn btn-ghost" @click="proformaForm = null">Annuler</button></div>
        </form>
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
          <ol class="workflow-steps current"><li v-for="(step, i) in ['BC créé','Budget confirmé','BC approuvé','Réceptions validées','Clôturé']" :key="step" :class="{ done: i < etapeWorkflow(selected), current: i + 1 === etapeWorkflow(selected) }">{{ step }}</li></ol>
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
.layout{display:grid;grid-template-columns:minmax(280px,360px) 1fr;gap:1rem}.workflow{margin-bottom:1rem;padding:1rem}.workflow h2{margin:0 0 .8rem}.workflow-steps{display:grid;grid-template-columns:repeat(5,minmax(0,1fr));gap:.5rem;list-style:none;padding:0;margin:0}.workflow-steps li{padding:.75rem;border-radius:10px;background:var(--surface-2);font-weight:700;font-size:.82rem}.workflow-steps li span{display:block;margin-top:.3rem;font-weight:400;color:var(--muted)}.workflow-steps li.done{background:var(--success-50);color:var(--success)}.workflow-steps li.current{outline:2px solid var(--primary)}.bc-row{width:100%;display:flex;flex-direction:column;gap:.25rem;text-align:left;border:0;border-bottom:1px solid var(--border);background:white;padding:1rem;cursor:pointer}.bc-row.active{background:var(--primary-50)}.bc-row span,.bc-row small,.receipt p{color:var(--muted)}.detail{min-width:0}.actions{display:flex;gap:.5rem;align-items:center;flex-wrap:wrap;padding:1rem}.notice{padding:.8rem 1rem;border-radius:10px;margin-bottom:1rem}.error{background:var(--danger-50);color:var(--danger)}.success{background:var(--success-50);color:var(--success)}.br-form,.receipt{padding:1rem 1.4rem;border-top:1px solid var(--border);display:grid;gap:.8rem}.br-form label{display:grid;gap:.35rem;font-weight:600;font-size:.85rem}.br-form .check-line{display:flex;align-items:center}.receive-line{padding:1rem;background:var(--surface-2);border-radius:10px;display:grid;gap:.6rem}.receive-line small{color:var(--muted)}.receive-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:.6rem}.receive-grid label{font-size:.78rem}.surplus-row{padding:.7rem 0;border-bottom:1px solid var(--border)}.surplus-row .actions{padding:.4rem 0}.integration-note{padding:1rem;color:var(--muted);font-size:.82rem}@media(max-width:850px){.layout{grid-template-columns:1fr}.receive-grid{grid-template-columns:repeat(2,minmax(0,1fr))}.workflow-steps{grid-template-columns:1fr}}
</style>
