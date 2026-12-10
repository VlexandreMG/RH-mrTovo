<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { achatsApi } from '@/api/achats'
import { useToastStore } from '@/stores/toast'
import ModalDialog from '@/components/ModalDialog.vue'
import { ar, date as dateFmt } from '@/utils/format'

const toast = useToastStore()
const paiements = ref([])
const factures = ref([])
const chargement = ref(true)
const erreur = ref('')
const envoi = ref(false)
const modalCreation = ref(false)

function aujourdHui() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function affectationVide() {
  return { factureId: '', montant: '' }
}

function formulaireVide() {
  return {
    reference: '',
    datePaiement: aujourdHui(),
    modePaiement: 'Virement',
    affectations: [affectationVide()]
  }
}

const creation = reactive(formulaireVide())

const facturesPayables = computed(() =>
  factures.value.filter(
    (f) => f.statutValidation === 'VALIDEE' && f.statutReglement !== 'SOLDEE' && Number(f.montantDu) > 0
  )
)

const totalSaisi = computed(() =>
  creation.affectations.reduce((total, a) => total + (Number(a.montant) || 0), 0)
)

async function charger() {
  chargement.value = true
  erreur.value = ''
  try {
    const [listePaiements, listeFactures] = await Promise.all([
      achatsApi.paiements(),
      achatsApi.factures()
    ])
    paiements.value = listePaiements
    factures.value = listeFactures
  } catch (e) {
    erreur.value = e.message
  } finally {
    chargement.value = false
  }
}

function ouvrirCreation() {
  Object.assign(creation, formulaireVide())
  modalCreation.value = true
}

function ajouterAffectation() {
  creation.affectations.push(affectationVide())
}

function retirerAffectation(index) {
  if (creation.affectations.length > 1) creation.affectations.splice(index, 1)
}

function choisirFacture(affectation) {
  const facture = facturesPayables.value.find((f) => f.id === Number(affectation.factureId))
  if (facture) affectation.montant = Number(facture.montantDu)
}

async function enregistrer() {
  const affectations = creation.affectations
    .filter((a) => a.factureId && Number(a.montant) > 0)
    .map((a) => ({ factureId: Number(a.factureId), montant: Number(a.montant) }))
  if (!affectations.length) {
    toast.error('Sélectionnez au moins une facture et un montant.')
    return
  }
  envoi.value = true
  try {
    await achatsApi.payer({
      reference: creation.reference.trim() || null,
      datePaiement: creation.datePaiement,
      modePaiement: creation.modePaiement || null,
      affectations
    })
    toast.success('Paiement enregistré.')
    modalCreation.value = false
    await charger()
  } catch (e) {
    toast.error(e.message)
  } finally {
    envoi.value = false
  }
}

function libelleAffectations(affectations) {
  return affectations.map((a) => a.numeroFournisseur).join(', ')
}

onMounted(charger)
</script>

<template>
  <div>
    <div class="b3-actions" style="justify-content: space-between; margin-bottom: 1rem">
      <p class="b3-muted" style="margin: 0">
        Un paiement peut être partiel et couvrir plusieurs factures. Les factures bloquées ou non validées ne sont pas payables.
      </p>
      <button class="b3-btn is-primary" :disabled="!facturesPayables.length" @click="ouvrirCreation">
        + Enregistrer un paiement
      </button>
    </div>

    <div v-if="erreur" class="b3-alert is-error">{{ erreur }}</div>

    <div class="b3-card">
      <div v-if="chargement" class="b3-empty">Chargement…</div>
      <div v-else-if="!paiements.length" class="b3-empty">Aucun paiement enregistré.</div>
      <div v-else class="b3-table-wrapper">
        <table class="b3-table">
          <thead>
            <tr>
              <th>Référence</th>
              <th>Date</th>
              <th>Montant</th>
              <th>Mode</th>
              <th>Factures</th>
              <th>Auteur</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="paiement in paiements" :key="paiement.id">
              <td><strong>{{ paiement.reference }}</strong></td>
              <td>{{ dateFmt(paiement.datePaiement) }}</td>
              <td>{{ ar(paiement.montant) }}</td>
              <td>{{ paiement.modePaiement || '—' }}</td>
              <td>{{ libelleAffectations(paiement.affectations) }}</td>
              <td>{{ paiement.auteur || '—' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <ModalDialog v-if="modalCreation" title="Enregistrer un paiement"
      subtitle="Répartissez le montant sur une ou plusieurs factures validées." @close="modalCreation = false">
      <div class="b3-form-grid">
        <label class="b3-field">
          <span>Référence (facultatif)</span>
          <input v-model="creation.reference" placeholder="Générée automatiquement" />
        </label>
        <label class="b3-field">
          <span>Date du paiement</span>
          <input v-model="creation.datePaiement" type="date" />
        </label>
        <label class="b3-field">
          <span>Mode</span>
          <select v-model="creation.modePaiement">
            <option>Virement</option>
            <option>Chèque</option>
            <option>Espèces</option>
            <option>Mobile money</option>
          </select>
        </label>
      </div>

      <h3 style="margin: 1.2rem 0 0.6rem; font-size: 0.95rem">Affectations</h3>
      <div class="b3-table-wrapper">
        <table class="b3-table">
          <thead>
            <tr>
              <th>Facture</th>
              <th>Reste à payer</th>
              <th>Montant affecté</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(affectation, index) in creation.affectations" :key="index">
              <td>
                <select v-model="affectation.factureId" style="min-width: 230px" @change="choisirFacture(affectation)">
                  <option value="">Choisir une facture…</option>
                  <option v-for="facture in facturesPayables" :key="facture.id" :value="facture.id">
                    {{ facture.numeroFournisseur }} — {{ facture.fournisseur }} ({{ ar(facture.montantDu) }})
                  </option>
                </select>
              </td>
              <td>
                {{ ar(facturesPayables.find((f) => f.id === Number(affectation.factureId))?.montantDu || 0) }}
              </td>
              <td><input v-model.number="affectation.montant" type="number" min="0" step="1" style="width: 140px" /></td>
              <td>
                <button class="b3-btn is-danger" :disabled="creation.affectations.length === 1" @click="retirerAffectation(index)">
                  Retirer
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="b3-actions" style="margin-top: 0.7rem; justify-content: space-between">
        <button class="b3-btn is-ghost" @click="ajouterAffectation">+ Ajouter une facture</button>
        <strong>Total : {{ ar(totalSaisi) }}</strong>
      </div>

      <template #footer>
        <button class="b3-btn is-ghost" @click="modalCreation = false">Annuler</button>
        <button class="b3-btn is-primary" :disabled="envoi" @click="enregistrer">
          {{ envoi ? 'Enregistrement…' : 'Enregistrer le paiement' }}
        </button>
      </template>
    </ModalDialog>
  </div>
</template>
