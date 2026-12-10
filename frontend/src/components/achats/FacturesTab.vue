<script setup>
import { onMounted, reactive, ref } from 'vue'
import { achatsApi } from '@/api/achats'
import { useToastStore } from '@/stores/toast'
import ModalDialog from '@/components/ModalDialog.vue'
import { ar, date as dateFmt, nb } from '@/utils/format'

const props = defineProps({
  peutCreer: { type: Boolean, default: false },
  peutValider: { type: Boolean, default: false }
})

const toast = useToastStore()
const factures = ref([])
const bons = ref([])
const chargement = ref(true)
const erreur = ref('')
const envoi = ref(false)
const modalCreation = ref(false)
const detail = ref(null)
const modalException = ref(null)
const modalAvoir = ref(null)

function aujourdHui() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function formulaireVide() {
  return {
    numeroFournisseur: '',
    dateFacture: aujourdHui(),
    bonReceptionId: '',
    referenceBC: '',
    tauxTVA: 20,
    lignes: []
  }
}

const creation = reactive(formulaireVide())
const exception = reactive({ id: null, numero: '', motif: '' })
const avoir = reactive({ id: null, numeroFacture: '', numero: '', dateAvoir: aujourdHui(), montant: '', motif: '' })

async function charger() {
  chargement.value = true
  erreur.value = ''
  try {
    const [listeFactures, listeBons] = await Promise.all([
      achatsApi.factures(),
      achatsApi.bonsReception()
    ])
    factures.value = listeFactures
    bons.value = listeBons.filter((b) => b.statut === 'VALIDEE')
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

async function changerBon() {
  creation.lignes = []
  creation.referenceBC = ''
  if (!creation.bonReceptionId) return
  try {
    const bon = await achatsApi.bonReception(Number(creation.bonReceptionId))
    creation.referenceBC = bon.referenceCommande || ''
    const lignes = []
    bon.lignes.forEach((ligne) => {
      const resteNormal = Math.max(0, Number(ligne.quantiteAcceptee) - Number(ligne.quantiteDejaFacturee))
      if (resteNormal > 0) {
        lignes.push({
          inclure: true,
          produitId: ligne.produitId,
          produit: ligne.produit,
          type: 'NORMALE',
          quantite: resteNormal,
          quantiteMax: resteNormal,
          prixUnitaire: Number(ligne.prixUnitaire),
          prixReference: Number(ligne.prixUnitaire)
        })
      }
      const resteSurplus = Math.max(0, Number(ligne.surplusAccepte) - Number(ligne.surplusDejaFacture))
      if (bon.statutSurplus === 'ACCEPTE' && resteSurplus > 0) {
        lignes.push({
          inclure: true,
          produitId: ligne.produitId,
          produit: `${ligne.produit} (surplus)`,
          type: 'SURPLUS',
          quantite: resteSurplus,
          quantiteMax: resteSurplus,
          prixUnitaire: Number(ligne.prixSurplusUnitaire || 0),
          prixReference: Number(ligne.prixSurplusUnitaire || 0)
        })
      }
    })
    creation.lignes = lignes
    if (!lignes.length) {
      toast.error("Ce bon de réception n'a plus de quantité facturable.")
    }
  } catch (e) {
    toast.error(e.message)
  }
}

async function creer() {
  const lignes = creation.lignes
    .filter((ligne) => ligne.inclure && Number(ligne.quantite) > 0)
    .map((ligne) => ({
      produitId: ligne.produitId,
      type: ligne.type,
      quantite: Number(ligne.quantite),
      prixUnitaire: Number(ligne.prixUnitaire)
    }))
  if (!lignes.length) {
    toast.error('Sélectionnez au moins une ligne à facturer.')
    return
  }
  envoi.value = true
  try {
    const facture = await achatsApi.creerFacture({
      numeroFournisseur: creation.numeroFournisseur,
      dateFacture: creation.dateFacture,
      bonReceptionId: Number(creation.bonReceptionId),
      referenceBC: creation.referenceBC || null,
      tauxTVA: Number(creation.tauxTVA) || 0,
      lignes
    })
    if (facture.statutValidation === 'BLOQUEE') {
      toast.error(`Facture enregistrée mais bloquée : ${facture.motifBlocage}`)
    } else {
      toast.success('Facture enregistrée, en attente de contrôle.')
    }
    modalCreation.value = false
    await charger()
  } catch (e) {
    toast.error(e.message)
  } finally {
    envoi.value = false
  }
}

async function controler(facture) {
  try {
    const resultat = await achatsApi.controlerFacture(facture.id)
    if (resultat.statutValidation === 'BLOQUEE') {
      toast.error(`Facture toujours bloquée : ${resultat.motifBlocage}`)
    } else {
      toast.success('Rapprochement effectué : la facture est contrôlable.')
    }
    await charger()
  } catch (e) {
    toast.error(e.message)
  }
}

async function valider(facture) {
  try {
    await achatsApi.validerFacture(facture.id)
    toast.success('Facture validée : le paiement est désormais autorisé.')
    await charger()
  } catch (e) {
    toast.error(e.message)
  }
}

function ouvrirException(facture) {
  exception.id = facture.id
  exception.numero = facture.numeroFournisseur
  exception.motif = ''
  modalException.value = facture
}

async function enregistrerException() {
  envoi.value = true
  try {
    await achatsApi.exceptionFacture(exception.id, { motif: exception.motif })
    toast.success('Exception autorisée, facture validée.')
    modalException.value = null
    await charger()
  } catch (e) {
    toast.error(e.message)
  } finally {
    envoi.value = false
  }
}

function ouvrirAvoir(facture) {
  avoir.id = facture.id
  avoir.numeroFacture = facture.numeroFournisseur
  avoir.numero = ''
  avoir.dateAvoir = aujourdHui()
  avoir.montant = facture.montantDu
  avoir.motif = ''
  modalAvoir.value = facture
}

async function enregistrerAvoir() {
  envoi.value = true
  try {
    await achatsApi.avoir(avoir.id, {
      numero: avoir.numero || null,
      dateAvoir: avoir.dateAvoir,
      montant: Number(avoir.montant) || 0,
      motif: avoir.motif || null
    })
    toast.success('Avoir enregistré, montant dû mis à jour.')
    modalAvoir.value = null
    await charger()
  } catch (e) {
    toast.error(e.message)
  } finally {
    envoi.value = false
  }
}

function badgeValidation(statut) {
  return {
    A_CONTROLER: 'is-warning',
    VALIDEE: 'is-success',
    BLOQUEE: 'is-danger'
  }[statut] ?? ''
}

function libelleValidation(statut) {
  return {
    A_CONTROLER: 'À contrôler',
    VALIDEE: 'Validée',
    BLOQUEE: 'Bloquée'
  }[statut] ?? statut
}

function badgeReglement(statut) {
  return {
    A_PAYER: 'is-warning',
    PARTIELLEMENT_PAYEE: 'is-info',
    SOLDEE: 'is-success'
  }[statut] ?? ''
}

function libelleReglement(statut) {
  return {
    A_PAYER: 'À payer',
    PARTIELLEMENT_PAYEE: 'Partiellement payée',
    SOLDEE: 'Soldée'
  }[statut] ?? statut
}

onMounted(charger)
</script>

<template>
  <div>
    <div class="b3-actions" style="justify-content: space-between; margin-bottom: 1rem">
      <p class="b3-muted" style="margin: 0">
        Facture rattachée à un bon de réception validé. Le rapprochement BC / réception / facture est automatique.
      </p>
      <button v-if="props.peutCreer" class="b3-btn is-primary" @click="ouvrirCreation">
        + Nouvelle facture
      </button>
    </div>

    <div v-if="erreur" class="b3-alert is-error">{{ erreur }}</div>

    <div class="b3-card">
      <div v-if="chargement" class="b3-empty">Chargement…</div>
      <div v-else-if="!factures.length" class="b3-empty">
        Aucune facture enregistrée. Créez une facture depuis un bon de réception validé.
      </div>
      <div v-else class="b3-table-wrapper">
        <table class="b3-table">
          <thead>
            <tr>
              <th>N° fournisseur</th>
              <th>Date</th>
              <th>BR</th>
              <th>Fournisseur</th>
              <th>HT</th>
              <th>TVA</th>
              <th>TTC</th>
              <th>Validation</th>
              <th>Règlement</th>
              <th>Reste</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="facture in factures" :key="facture.id">
              <td><strong>{{ facture.numeroFournisseur }}</strong></td>
              <td>{{ dateFmt(facture.dateFacture) }}</td>
              <td>{{ facture.numeroBonReception }}</td>
              <td>{{ facture.fournisseur }}</td>
              <td>{{ ar(facture.montantHT) }}</td>
              <td>{{ ar(facture.montantTVA) }}</td>
              <td>{{ ar(facture.montantTTC) }}</td>
              <td>
                <span class="b3-badge" :class="badgeValidation(facture.statutValidation)">
                  {{ libelleValidation(facture.statutValidation) }}
                </span>
              </td>
              <td>
                <span class="b3-badge" :class="badgeReglement(facture.statutReglement)">
                  {{ libelleReglement(facture.statutReglement) }}
                </span>
              </td>
              <td>{{ ar(facture.montantDu) }}</td>
              <td>
                <div class="b3-actions" style="justify-content: flex-end">
                  <button class="b3-btn is-ghost" @click="detail = facture">Détails</button>
                  <button v-if="props.peutValider" class="b3-btn is-ghost" @click="controler(facture)">
                    Contrôler
                  </button>
                  <button
                    v-if="props.peutValider && facture.statutValidation !== 'VALIDEE' && facture.statutValidation !== 'BLOQUEE'"
                    class="b3-btn is-success"
                    @click="valider(facture)"
                  >
                    Valider
                  </button>
                  <button
                    v-if="props.peutValider && facture.statutValidation === 'BLOQUEE'"
                    class="b3-btn is-danger"
                    @click="ouvrirException(facture)"
                  >
                    Exception
                  </button>
                  <button
                    v-if="props.peutValider && facture.statutValidation === 'VALIDEE' && facture.montantDu > 0"
                    class="b3-btn"
                    @click="ouvrirAvoir(facture)"
                  >
                    Avoir
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- Création -->
    <ModalDialog v-if="modalCreation" title="Nouvelle facture fournisseur"
      subtitle="Les lignes sont reprises du bon de réception ; seuls les surplus acceptés sont facturables."
      @close="modalCreation = false">
      <div class="b3-form-grid">
        <label class="b3-field">
          <span>N° de facture fournisseur</span>
          <input v-model="creation.numeroFournisseur" placeholder="FAC-2026-001" />
        </label>
        <label class="b3-field">
          <span>Date de la facture</span>
          <input v-model="creation.dateFacture" type="date" />
        </label>
        <label class="b3-field">
          <span>Bon de réception</span>
          <select v-model="creation.bonReceptionId" @change="changerBon">
            <option value="">Choisir un BR validé…</option>
            <option v-for="bon in bons" :key="bon.id" :value="bon.id">
              {{ bon.numero }} — {{ bon.fournisseur }}
            </option>
          </select>
          <span v-if="!bons.length" class="b3-field-hint">
            Aucun bon de réception validé : validez d'abord une réception.
          </span>
        </label>
        <label class="b3-field">
          <span>Référence BC</span>
          <input v-model="creation.referenceBC" placeholder="BC-2026-001" />
        </label>
        <label class="b3-field">
          <span>Taux de TVA (%)</span>
          <input v-model.number="creation.tauxTVA" type="number" min="0" max="100" step="0.01" />
        </label>
      </div>

      <template v-if="creation.lignes.length">
        <h3 style="margin: 1.2rem 0 0.6rem; font-size: 0.95rem">Lignes facturées</h3>
        <div class="b3-table-wrapper">
          <table class="b3-table">
            <thead>
              <tr>
                <th>Inclure</th>
                <th>Produit</th>
                <th>Type</th>
                <th>Quantité</th>
                <th>Max</th>
                <th>Prix unitaire</th>
                <th>Montant HT</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(ligne, index) in creation.lignes" :key="index">
                <td><input v-model="ligne.inclure" type="checkbox" /></td>
                <td>{{ ligne.produit }}</td>
                <td>{{ ligne.type === 'SURPLUS' ? 'Surplus' : 'Normale' }}</td>
                <td><input v-model.number="ligne.quantite" type="number" min="0" :max="ligne.quantiteMax" step="0.01" style="width: 90px" /></td>
                <td>{{ nb(ligne.quantiteMax) }}</td>
                <td><input v-model.number="ligne.prixUnitaire" type="number" min="0" step="1" style="width: 110px" /></td>
                <td>{{ ar((Number(ligne.quantite) || 0) * (Number(ligne.prixUnitaire) || 0)) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>

      <template #footer>
        <button class="b3-btn is-ghost" @click="modalCreation = false">Annuler</button>
        <button class="b3-btn is-primary" :disabled="envoi" @click="creer">
          {{ envoi ? 'Enregistrement…' : 'Enregistrer la facture' }}
        </button>
      </template>
    </ModalDialog>

    <!-- Détail -->
    <ModalDialog v-if="detail" :title="`Facture ${detail.numeroFournisseur}`"
      :subtitle="`${detail.fournisseur} — BR ${detail.numeroBonReception}`" @close="detail = null">
      <div class="b3-form-grid" style="margin-bottom: 1rem">
        <div><span class="b3-muted">Validation :</span> {{ libelleValidation(detail.statutValidation) }}</div>
        <div><span class="b3-muted">Règlement :</span> {{ libelleReglement(detail.statutReglement) }}</div>
        <div><span class="b3-muted">Échéance normale :</span> {{ dateFmt(detail.dateEcheanceNormale) }}</div>
        <div><span class="b3-muted">Échéance surplus :</span> {{ detail.dateEcheanceSurplus ? dateFmt(detail.dateEcheanceSurplus) : '—' }}</div>
        <div><span class="b3-muted">HT :</span> {{ ar(detail.montantHT) }}</div>
        <div><span class="b3-muted">TVA :</span> {{ ar(detail.montantTVA) }} ({{ nb(detail.tauxTVA) }} %)</div>
        <div><span class="b3-muted">TTC :</span> {{ ar(detail.montantTTC) }}</div>
        <div><span class="b3-muted">Payé :</span> {{ ar(detail.montantPaye) }}</div>
        <div><span class="b3-muted">Avoirs :</span> {{ ar(detail.montantAvoir) }}</div>
        <div><span class="b3-muted">Reste à payer :</span> {{ ar(detail.montantDu) }}</div>
      </div>
      <div v-if="detail.motifBlocage" class="b3-alert" :class="detail.statutValidation === 'BLOQUEE' ? 'is-error' : 'is-info'">{{ detail.motifBlocage }}</div>
      <div class="b3-table-wrapper">
        <table class="b3-table">
          <thead>
            <tr>
              <th>Produit</th>
              <th>Type</th>
              <th>Quantité</th>
              <th>Prix unitaire</th>
              <th>Montant HT</th>
              <th>Échéance</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="ligne in detail.lignes" :key="ligne.id">
              <td>{{ ligne.produit }}</td>
              <td>{{ ligne.type === 'SURPLUS' ? 'Surplus' : 'Normale' }}</td>
              <td>{{ nb(ligne.quantite) }}</td>
              <td>{{ ar(ligne.prixUnitaire) }}</td>
              <td>{{ ar(ligne.montantHT) }}</td>
              <td>{{ dateFmt(ligne.dateEcheance) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-if="detail.avoirs.length" style="margin-top: 1rem">
        <h3 style="margin: 0 0 0.5rem; font-size: 0.95rem">Avoirs</h3>
        <ul class="b3-muted" style="margin: 0; padding-left: 1.2rem">
          <li v-for="a in detail.avoirs" :key="a.id">
            {{ a.numero || 'Avoir' }} — {{ ar(a.montant) }} — {{ a.motif || 'sans motif' }}
          </li>
        </ul>
      </div>
    </ModalDialog>

    <!-- Exception -->
    <ModalDialog v-if="modalException" title="Autoriser une exception"
      :subtitle="`Facture ${exception.numero} — réservé à la finance et à la direction.`"
      @close="modalException = null">
      <label class="b3-field">
        <span>Motif de l'exception (obligatoire)</span>
        <textarea v-model="exception.motif" rows="3" placeholder="Ex. écart de prix validé par le directeur financier"></textarea>
      </label>
      <template #footer>
        <button class="b3-btn is-ghost" @click="modalException = null">Annuler</button>
        <button class="b3-btn is-danger" :disabled="envoi" @click="enregistrerException">Valider l'exception</button>
      </template>
    </ModalDialog>

    <!-- Avoir -->
    <ModalDialog v-if="modalAvoir" title="Enregistrer un avoir"
      :subtitle="`Facture ${avoir.numeroFacture} — l'avoir vient en déduction du montant dû.`"
      @close="modalAvoir = null">
      <div class="b3-form-grid">
        <label class="b3-field">
          <span>Numéro d'avoir (facultatif)</span>
          <input v-model="avoir.numero" placeholder="AV-2026-001" />
        </label>
        <label class="b3-field">
          <span>Date</span>
          <input v-model="avoir.dateAvoir" type="date" />
        </label>
        <label class="b3-field">
          <span>Montant</span>
          <input v-model.number="avoir.montant" type="number" min="0" step="1" />
        </label>
        <label class="b3-field is-full">
          <span>Motif</span>
          <input v-model="avoir.motif" placeholder="Retour, produit défectueux…" />
        </label>
      </div>
      <template #footer>
        <button class="b3-btn is-ghost" @click="modalAvoir = null">Annuler</button>
        <button class="b3-btn is-primary" :disabled="envoi" @click="enregistrerAvoir">Enregistrer l'avoir</button>
      </template>
    </ModalDialog>
  </div>
</template>
