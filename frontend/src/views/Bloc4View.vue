<script setup>
import { onMounted, ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { bloc4Api } from '@/api/bloc4'

const auth = useAuthStore()
const role = auth.role
const bons = ref([])
const selected = ref(null)
const proformas = ref([])
const proformaForm = ref(null)
const brForm = ref(null)
const avenantForm = ref(null)
const motifs = ref({})
const error = ref('')
const info = ref('')
const busy = ref(false)
const ar = (n) => new Intl.NumberFormat('fr-FR').format(Number(n || 0)) + ' Ar'
const libelleReception = (s) => ({ NON_RECU: 'Non reçu', PARTIELLEMENT_RECU: 'Partiellement reçu', ENTIEREMENT_RECU: 'Entièrement reçu' }[s] || s)

async function charger(keepId = selected.value?.id) {
  bons.value = await bloc4Api.lister()
  if (keepId) selected.value = bons.value.find(b => b.id === keepId) || null
}

async function ouvrirImportProforma() {
  error.value = ''
  busy.value = true
  try {
    proformas.value = await bloc4Api.proformasValidees()
    proformaForm.value = { proformaRef: '' }
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}

async function creerBC() {
  error.value = ''; info.value = ''; busy.value = true
  try {
    const bc = await bloc4Api.creer(proformaForm.value.proformaRef)
    proformaForm.value = null
    await charger()
    selected.value = bons.value.find(b => b.id === bc.id) || bc
    info.value = 'BC créé à partir du pro-forma enregistré dans la source.'
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}

function nouvelleReception(bc) {
  brForm.value = {
    bcId: bc.id,
    numeroBl: '',
    observations: '',
    lignes: bc.lignes.map(l => ({
      ligneCommandeId: l.id, designation: l.designation, reliquat: l.reliquat,
      recue: 0, acceptee: 0, refusee: 0, surplus: 0,
      surplusPrix: null, surplusDelai: null, observations: ''
    }))
  }
}

async function creerBr() {
  const f = brForm.value
  await run(() => bloc4Api.reception(f.bcId, {
    numeroBl: f.numeroBl, observations: f.observations,
    lignes: f.lignes.filter(l => Number(l.recue) > 0).map(l => ({
      ligneCommandeId: l.ligneCommandeId, recue: Number(l.recue), acceptee: Number(l.acceptee),
      refusee: Number(l.refusee), surplus: Number(l.surplus || 0),
      surplusPrix: Number(l.surplus) > 0 ? Number(l.surplusPrix) : null,
      surplusDelai: Number(l.surplus) > 0 ? Number(l.surplusDelai) : null,
      observations: l.observations
    }))
  }), 'BR enregistré. Une décision de la Direction est requise pour chaque surplus.')
  brForm.value = null
}

async function decisionSurplus(br, ligne, accepter) {
  await run(() => bloc4Api.deciderSurplus(br.id, ligne.id, accepter, motifs.value[ligne.id] || ''),
    `Surplus ${accepter ? 'accepté' : 'refusé'}.`)
}

async function run(action, success) {
  error.value = ''; info.value = ''; busy.value = true
  try { await action(); await charger(); info.value = success }
  catch (e) { error.value = e.message }
  finally { busy.value = false }
}

async function annulerBc(bc) {
  const motif = window.prompt('Motif obligatoire de l’annulation du BC :')
  if (!motif?.trim()) return
  await run(() => bloc4Api.annuler(bc.id, motif.trim()), 'BC annulé avec motif et auteur tracés.')
}

function ouvrirAvenant(bc) {
  avenantForm.value = {
    bcId: bc.id, motif: '', dateLivraison: bc.dateLivraison || '',
    delaiPaiement: bc.delaiPaiement, tauxTva: Number(bc.tauxTva || 0),
    conditions: bc.conditions || '',
    lignes: bc.lignes.map(l => ({ ligneCommandeId: l.id, designation: l.designation, quantite: Number(l.quantite), prixUnitaire: Number(l.prixUnitaire) }))
  }
}

async function proposerAvenant() {
  const f = avenantForm.value
  await run(() => bloc4Api.proposerAvenant(f.bcId, {
    motif: f.motif, dateLivraison: f.dateLivraison || null,
    delaiPaiement: f.delaiPaiement === '' ? null : Number(f.delaiPaiement),
    tauxTva: Number(f.tauxTva), conditions: f.conditions,
    lignes: f.lignes.map(l => ({ ligneCommandeId: l.ligneCommandeId, quantite: Number(l.quantite), prixUnitaire: Number(l.prixUnitaire) }))
  }), 'Avenant soumis à la Finance pour validation budgétaire.')
  avenantForm.value = null
}

function snapshotAvenant(a) {
  try { return JSON.parse(a.snapshot) } catch { return null }
}

function etapeWorkflow(bc) {
  if (bc.statut === 'EN_ATTENTE_BUDGET') return 2
  if (bc.statut === 'A_APPROUVER') return 3
  if (bc.statut === 'APPROUVE' && bc.statutReception === 'ENTIEREMENT_RECU') return 5
  if (bc.statut === 'APPROUVE') return 4
  if (bc.statut === 'CLOTURE') return 6
  return 0
}

onMounted(() => charger().catch(e => { error.value = e.message }))
</script>

<template>
  <section class="purchase">
    <header class="page-head">
      <div><h1 class="page-title">Commandes et réceptions</h1><p class="page-sub">Achats · Bloc 4</p></div>
      <button class="btn btn-ghost" :disabled="busy" @click="charger()">Actualiser</button>
    </header>
    <p v-if="error" class="notice error">{{ error }}</p><p v-if="info" class="notice success">{{ info }}</p>
    <section class="workflow card">
      <h2>Workflow Achats</h2>
      <ol class="workflow-steps"><li>Pro-forma validé<span>Source Bloc 3</span></li><li>Budget<span>Finance</span></li><li>Émission du BC<span>Achats / RH</span></li><li>Réceptions et surplus<span>RH + Direction</span></li><li>Clôture<span>Reliquat nul</span></li></ol>
    </section>
    <div class="layout">
      <section class="card list">
        <div class="card-head"><h2>Bons de commande</h2><button v-if="role === 'RH'" class="btn btn-sm" :disabled="busy" @click="ouvrirImportProforma">Créer depuis un pro-forma</button></div>
        <form v-if="proformaForm" class="br-form" @submit.prevent="creerBC">
          <h3>Pro-formas validés disponibles</h3>
          <p class="integration-note">Les références et conditions proviennent du port Bloc 3; elles ne sont pas saisies dans l’écran Achats.</p>
          <label>Pro-forma
            <select v-model="proformaForm.proformaRef" class="input" required>
              <option value="" disabled>Sélectionner un pro-forma validé</option>
              <option v-for="p in proformas" :key="p.proformaRef" :value="p.proformaRef">{{ p.proformaRef }} · {{ p.fournisseur }} · DA {{ p.daRef }}</option>
            </select>
          </label>
          <div v-if="proformas.find(p => p.proformaRef === proformaForm.proformaRef)" class="receive-line">
            <strong>{{ proformas.find(p => p.proformaRef === proformaForm.proformaRef).fournisseur }}</strong>
            <span>Livraison : {{ proformas.find(p => p.proformaRef === proformaForm.proformaRef).dateLivraison || 'Non précisée' }}</span>
            <span>{{ proformas.find(p => p.proformaRef === proformaForm.proformaRef).lignes.length }} ligne(s) · TVA {{ proformas.find(p => p.proformaRef === proformaForm.proformaRef).tauxTva || 0 }} %</span>
          </div>
          <div class="actions"><button class="btn" :disabled="busy || !proformaForm.proformaRef">Générer le BC</button><button type="button" class="btn btn-ghost" @click="proformaForm = null">Fermer</button></div>
        </form>
        <div v-if="!bons.length" class="empty">Aucun bon de commande.</div>
        <button v-for="bc in bons" :key="bc.id" class="bc-row" :class="{ active: selected?.id === bc.id }" @click="selected = bc; brForm = null; avenantForm = null">
          <strong>{{ bc.numero }}</strong><span>{{ bc.fournisseur }}</span><small>{{ bc.statut }} · {{ libelleReception(bc.statutReception) }}</small>
        </button>
      </section>
      <section class="card detail">
        <template v-if="selected">
          <div class="card-head"><div><h2>{{ selected.numero }} · v{{ selected.version }}</h2><p class="page-sub">{{ selected.fournisseur }} · DA {{ selected.daRef || '—' }} · PF {{ selected.proformaRef }} · {{ libelleReception(selected.statutReception) }}</p></div><strong>{{ ar(selected.totalAPayer) }} à payer</strong></div>
          <div class="totals"><span>HT : {{ ar(selected.montantHT) }}</span><span>TVA ({{ selected.tauxTva || 0 }} %) : {{ ar(selected.montantTva) }}</span><span>Total initial TTC : {{ ar(selected.totalInitial) }}</span><span>Surplus accepté : {{ ar(selected.montantSurplusAccepte) }}</span></div>
          <div class="actions">
            <button v-if="role === 'FINANCE' && selected.statut === 'EN_ATTENTE_BUDGET'" class="btn" :disabled="busy" @click="run(() => bloc4Api.budget(selected.id, true, 'Disponibilité confirmée'), 'Budget confirmé.')">Confirmer le budget</button>
            <button v-if="role === 'FINANCE' && selected.statut === 'EN_ATTENTE_BUDGET'" class="btn btn-danger" :disabled="busy" @click="run(() => bloc4Api.budget(selected.id, false, 'Budget indisponible'), 'Budget refusé.')">Refuser le budget</button>
            <button v-if="role === 'RH' && selected.statut === 'A_APPROUVER'" class="btn" :disabled="busy" @click="run(() => bloc4Api.approuver(selected.id), 'BC émis.')">Émettre le BC</button>
            <button v-if="role === 'RH' && selected.statut === 'APPROUVE'" class="btn" @click="nouvelleReception(selected)">Créer un BR</button>
            <button v-if="role === 'RH' && selected.statut === 'APPROUVE'" class="btn btn-ghost" @click="ouvrirAvenant(selected)">Proposer un avenant</button>
            <button v-if="role === 'RH' && !selected.receptions?.length && !['ANNULE','CLOTURE'].includes(selected.statut)" class="btn btn-danger" :disabled="busy" @click="annulerBc(selected)">Annuler le BC</button>
            <button v-if="['RH','FINANCE'].includes(role) && selected.statutReception === 'ENTIEREMENT_RECU' && selected.statut === 'APPROUVE'" class="btn btn-ghost" :disabled="busy" @click="run(() => bloc4Api.cloturer(selected.id), 'BC clôturé.')">Clôturer</button>
          </div>
          <ol class="workflow-steps current"><li v-for="(step, i) in ['BC créé','Budget confirmé','BC émis','Réceptions validées','Clôturé']" :key="step" :class="{ done: i < etapeWorkflow(selected), current: i + 1 === etapeWorkflow(selected) }">{{ step }}</li></ol>
          <div class="table-wrap"><table class="table"><thead><tr><th>Produit</th><th>Quantité BC</th><th>PU</th><th>HT</th><th>Reliquat</th></tr></thead><tbody><tr v-for="l in selected.lignes" :key="l.id"><td>{{ l.designation }} <small>{{ l.produitRef }} · origine {{ l.sourceLigneRef }}</small></td><td>{{ l.quantite }} {{ l.unite }}</td><td>{{ ar(l.prixUnitaire) }}</td><td>{{ ar(l.montantHT) }}</td><td>{{ l.reliquat }}</td></tr></tbody></table></div>

          <form v-if="brForm" class="br-form" @submit.prevent="creerBr">
            <h3>Nouveau bon de réception</h3><label>Numéro du BL fournisseur<input v-model="brForm.numeroBl" class="input"></label>
            <div v-for="l in brForm.lignes" :key="l.ligneCommandeId" class="receive-line"><strong>{{ l.designation }}</strong><small>Reliquat {{ l.reliquat }}</small>
              <div class="receive-grid"><label>Reçue<input v-model.number="l.recue" type="number" min="0" step="0.001" class="input"></label><label>Acceptée<input v-model.number="l.acceptee" type="number" min="0" step="0.001" class="input"></label><label>Refusée<input v-model.number="l.refusee" type="number" min="0" step="0.001" class="input"></label><label>Surplus<input v-model.number="l.surplus" type="number" min="0" step="0.001" class="input"></label></div>
              <div v-if="l.surplus" class="receive-grid"><label>Prix unitaire surplus<input v-model.number="l.surplusPrix" type="number" min="0" step="0.01" class="input" required></label><label>Délai paiement (jours)<input v-model.number="l.surplusDelai" type="number" min="0" class="input" required></label></div>
              <label>Observations sur cette ligne<textarea v-model="l.observations" class="textarea" /></label>
            </div>
            <label>Observations générales<textarea v-model="brForm.observations" class="textarea" /></label>
            <div class="actions"><button class="btn" :disabled="busy">Enregistrer le BR</button><button type="button" class="btn btn-ghost" @click="brForm = null">Fermer</button></div>
          </form>

          <form v-if="avenantForm" class="br-form" @submit.prevent="proposerAvenant">
            <h3>Avenant · nouvelle version proposée</h3><label>Motif<textarea v-model="avenantForm.motif" class="textarea" required /></label>
            <div class="receive-grid"><label>Date de livraison<input v-model="avenantForm.dateLivraison" type="date" class="input"></label><label>Délai paiement<input v-model.number="avenantForm.delaiPaiement" type="number" min="0" class="input"></label><label>Taux TVA (%)<input v-model.number="avenantForm.tauxTva" type="number" min="0" step="0.01" class="input" required></label></div>
            <label>Conditions<textarea v-model="avenantForm.conditions" class="textarea" /></label>
            <div v-for="l in avenantForm.lignes" :key="l.ligneCommandeId" class="receive-line"><strong>{{ l.designation }}</strong><div class="receive-grid"><label>Quantité<input v-model.number="l.quantite" type="number" min="0.001" step="0.001" class="input" required></label><label>Prix unitaire<input v-model.number="l.prixUnitaire" type="number" min="0" step="0.01" class="input" required></label></div></div>
            <div class="actions"><button class="btn" :disabled="busy">Soumettre à la Finance</button><button type="button" class="btn btn-ghost" @click="avenantForm = null">Fermer</button></div>
          </form>

          <section v-for="br in selected.receptions" :key="br.id" class="receipt"><h3>BR #{{ br.id }} · BL {{ br.numeroBl || '—' }} · {{ br.statut }}</h3><p>{{ br.arriveeLe }} · réceptionnaire {{ br.receptionnaire }} · créé par {{ br.creePar }} · validé par {{ br.validePar || '—' }}</p><p>{{ br.observations }}</p>
            <div v-for="l in br.lignes" :key="l.id" class="surplus-row"><span>{{ l.produitRef }} · reçue {{ l.recue }}, acceptée {{ l.acceptee }}, refusée {{ l.refusee }}<template v-if="l.surplus"> · surplus {{ l.surplus }} ({{ l.surplusDecision }})</template><template v-if="l.retourTrace"> · retour tracé</template><small v-if="l.observations"> · {{ l.observations }}</small></span>
              <div v-if="role === 'DIRECTION' && l.surplus > 0 && l.surplusDecision === 'EN_ATTENTE'" class="actions"><input v-model="motifs[l.id]" class="input" placeholder="Motif si refus"><button class="btn btn-success btn-sm" @click="decisionSurplus(br,l,true)">Accepter</button><button class="btn btn-danger btn-sm" @click="decisionSurplus(br,l,false)">Refuser</button></div>
            </div><button v-if="role === 'RH' && br.statut === 'BROUILLON'" class="btn btn-sm" :disabled="busy" @click="run(() => bloc4Api.validerReception(br.id), 'BR validé; événements d’intégration émis.')">Valider le BR</button>
          </section>

          <section v-if="selected.avenants?.length" class="receipt"><h3>Historique des avenants</h3>
            <article v-for="a in selected.avenants" :key="a.id" class="receive-line"><strong>Version {{ a.versionCible }} · {{ a.statut }}</strong><span>{{ a.motif }} · proposé par {{ a.creePar }} le {{ a.creeLe }}</span><span v-if="a.decidePar">Décidé par {{ a.decidePar }} le {{ a.decideLe }} · {{ a.motifDecision }}</span>
              <div v-if="role === 'FINANCE' && a.statut === 'EN_ATTENTE_FINANCE'" class="actions"><button class="btn btn-success btn-sm" @click="run(() => bloc4Api.deciderAvenant(a.id, true, 'Budget confirmé'), 'Avenant appliqué.')">Confirmer et appliquer</button><button class="btn btn-danger btn-sm" @click="run(() => bloc4Api.deciderAvenant(a.id, false, window.prompt('Motif du refus') || ''), 'Avenant refusé.')">Refuser</button></div>
              <details><summary>Version proposée</summary><pre>{{ JSON.stringify(snapshotAvenant(a), null, 2) }}</pre></details>
            </article>
          </section>
          <p class="integration-note">Aucun stock, facture ou paiement n’est géré ici. Les événements de stock, retour et surplus sont destinés aux Blocs 2 et 5.</p>
        </template>
        <div v-else class="empty">Sélectionnez un bon de commande.</div>
      </section>
    </div>
  </section>
</template>

<style scoped>
.layout{display:grid;grid-template-columns:minmax(280px,360px) 1fr;gap:1rem}.workflow{margin-bottom:1rem;padding:1rem}.workflow h2{margin:0 0 .8rem}.workflow-steps{display:grid;grid-template-columns:repeat(5,minmax(0,1fr));gap:.5rem;list-style:none;padding:0;margin:0}.workflow-steps li{padding:.75rem;border-radius:10px;background:var(--surface-2);font-weight:700;font-size:.82rem}.workflow-steps li span{display:block;margin-top:.3rem;font-weight:400;color:var(--muted)}.workflow-steps li.done{background:var(--success-50);color:var(--success)}.workflow-steps li.current{outline:2px solid var(--primary)}.bc-row{width:100%;display:flex;flex-direction:column;gap:.25rem;text-align:left;border:0;border-bottom:1px solid var(--border);background:white;padding:1rem;cursor:pointer}.bc-row.active{background:var(--primary-50)}.bc-row span,.bc-row small,.receipt p{color:var(--muted)}.detail{min-width:0}.actions{display:flex;gap:.5rem;align-items:center;flex-wrap:wrap;padding:1rem}.notice{padding:.8rem 1rem;border-radius:10px;margin-bottom:1rem}.error{background:var(--danger-50);color:var(--danger)}.success{background:var(--success-50);color:var(--success)}.br-form,.receipt{padding:1rem 1.4rem;border-top:1px solid var(--border);display:grid;gap:.8rem}.br-form label{display:grid;gap:.35rem;font-weight:600;font-size:.85rem}.receive-line{padding:1rem;background:var(--surface-2);border-radius:10px;display:grid;gap:.6rem}.receive-line small{color:var(--muted)}.receive-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:.6rem}.receive-grid label{font-size:.78rem}.surplus-row{padding:.7rem 0;border-bottom:1px solid var(--border)}.surplus-row .actions{padding:.4rem 0}.integration-note{padding:1rem;color:var(--muted);font-size:.82rem}.totals{display:flex;gap:.6rem;flex-wrap:wrap;padding:0 1rem 1rem}.totals span{background:var(--surface-2);padding:.5rem .7rem;border-radius:8px;font-size:.85rem}details pre{white-space:pre-wrap;overflow-wrap:anywhere;font-size:.75rem}@media(max-width:850px){.layout{grid-template-columns:1fr}.receive-grid{grid-template-columns:repeat(2,minmax(0,1fr))}.workflow-steps{grid-template-columns:1fr}}
</style>
