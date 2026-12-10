<script setup>
import { onMounted, reactive, ref } from 'vue'
import { achatsApi } from '@/api/achats'
import { useToastStore } from '@/stores/toast'
import ModalDialog from '@/components/ModalDialog.vue'
import { ar, date as dateFmt, nb } from '@/utils/format'

const props = defineProps({
  produits: { type: Array, default: () => [] },
  fournisseurs: { type: Array, default: () => [] },
  peutCreer: { type: Boolean, default: false },
  peutValider: { type: Boolean, default: false },
  peutDeciderSurplus: { type: Boolean, default: false }
})

const toast = useToastStore()
const bons = ref([])
const chargement = ref(true)
const erreur = ref('')
const envoi = ref(false)
const modalCreation = ref(false)
const modalSurplus = ref(null)
const detail = ref(null)

function aujourdHui() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function ligneVide() {
  return {
    produitId: '',
    quantiteCommandee: 1,
    quantiteRecue: 1,
    quantiteAcceptee: 1,
    prixUnitaire: 0,
    prixSurplusUnitaire: ''
  }
}

function formulaireVide() {
  return {
    numero: '',
    dateReception: aujourdHui(),
    fournisseurId: '',
    referenceCommande: '',
    delaiPaiementJours: 30,
    delaiPaiementSurplusJours: 15,
    lignes: [ligneVide()]
  }
}

const creation = reactive(formulaireVide())
const surplus = reactive({ id: null, numero: '', accepte: true, motif: '' })

async function charger() {
  chargement.value = true
  erreur.value = ''
  try {
    bons.value = await achatsApi.bonsReception()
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

function ajouterLigne() {
  creation.lignes.push(ligneVide())
}

function retirerLigne(index) {
  if (creation.lignes.length > 1) creation.lignes.splice(index, 1)
}

function clamp(ligne) {
  const commandee = Number(ligne.quantiteCommandee) || 0
  const recue = Number(ligne.quantiteRecue) || 0
  const max = Math.min(commandee, recue)
  if (Number(ligne.quantiteAcceptee) > max) ligne.quantiteAcceptee = max
}

function surplusRecu(ligne) {
  return Math.max(0, (Number(ligne.quantiteRecue) || 0) - (Number(ligne.quantiteCommandee) || 0))
}

async function creer() {
  envoi.value = true
  try {
    const payload = {
      numero: creation.numero.trim() || null,
      dateReception: creation.dateReception,
      fournisseurId: Number(creation.fournisseurId),
      referenceCommande: creation.referenceCommande.trim() || null,
      delaiPaiementJours: Number(creation.delaiPaiementJours) || 0,
      delaiPaiementSurplusJours:
        creation.delaiPaiementSurplusJours === '' ? null : Number(creation.delaiPaiementSurplusJours),
      lignes: creation.lignes.map((l) => ({
        produitId: Number(l.produitId),
        quantiteCommandee: Number(l.quantiteCommandee) || 0,
        quantiteRecue: Number(l.quantiteRecue) || 0,
        quantiteAcceptee: l.quantiteAcceptee === '' ? null : Number(l.quantiteAcceptee),
        prixUnitaire: Number(l.prixUnitaire) || 0,
        prixSurplusUnitaire:
          l.prixSurplusUnitaire === '' || l.prixSurplusUnitaire === null
            ? null
            : Number(l.prixSurplusUnitaire)
      }))
    }
    await achatsApi.creerBonReception(payload)
    toast.success('Bon de réception enregistré.')
    modalCreation.value = false
    await charger()
  } catch (e) {
    toast.error(e.message)
  } finally {
    envoi.value = false
  }
}

function ouvrirSurplus(bon) {
  surplus.id = bon.id
  surplus.numero = bon.numero
  surplus.accepte = true
  surplus.motif = ''
  modalSurplus.value = bon
}

async function deciderSurplus() {
  envoi.value = true
  try {
    await achatsApi.deciderSurplus(surplus.id, { accepte: surplus.accepte, motif: surplus.motif })
    toast.success(surplus.accepte ? 'Surplus accepté.' : 'Surplus refusé.')
    modalSurplus.value = null
    await charger()
  } catch (e) {
    toast.error(e.message)
  } finally {
    envoi.value = false
  }
}

async function valider(bon) {
  if (!window.confirm(`Valider la réception ${bon.numero} ? Les quantités acceptées entreront en stock.`)) return
  try {
    await achatsApi.validerBonReception(bon.id)
    toast.success('Réception validée, stock mis à jour.')
    await charger()
  } catch (e) {
    toast.error(e.message)
  }
}

function badgeStatut(statut) {
  return statut === 'VALIDEE' ? 'is-success' : 'is-warning'
}

function libelleStatut(statut) {
  return statut === 'VALIDEE' ? 'Validée' : 'En attente'
}

function badgeSurplus(statut) {
  return {
    NON_CONCERNE: '',
    EN_ATTENTE: 'is-warning',
    ACCEPTE: 'is-success',
    REFUSE: 'is-danger'
  }[statut] ?? ''
}

function libelleSurplus(statut) {
  return {
    NON_CONCERNE: 'Aucun',
    EN_ATTENTE: 'À décider',
    ACCEPTE: 'Accepté',
    REFUSE: 'Refusé'
  }[statut] ?? statut
}

onMounted(charger)
</script>

<template>
  <div>
    <div class="b3-actions" style="justify-content: space-between; margin-bottom: 1rem">
      <p class="b3-muted" style="margin: 0">
        Réception fournisseur : quantités reçues, acceptées, refusées et surplus éventuel.
      </p>
      <button v-if="props.peutCreer" class="b3-btn is-primary" @click="ouvrirCreation">
        + Nouveau bon de réception
      </button>
    </div>

    <div v-if="erreur" class="b3-alert is-error">{{ erreur }}</div>

    <div class="b3-card">
      <div v-if="chargement" class="b3-empty">Chargement…</div>
      <div v-else-if="!bons.length" class="b3-empty">
        Aucun bon de réception. Créez le premier à la réception d'une commande.
      </div>
      <div v-else class="b3-table-wrapper">
        <table class="b3-table">
          <thead>
            <tr>
              <th>N°</th>
              <th>Date</th>
              <th>Fournisseur</th>
              <th>Réf. BC</th>
              <th>Statut</th>
              <th>Surplus</th>
              <th>Accepté HT</th>
              <th>Facturé TTC</th>
              <th>Reste à payer</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="bon in bons" :key="bon.id">
              <td><strong>{{ bon.numero }}</strong></td>
              <td>{{ dateFmt(bon.dateReception) }}</td>
              <td>{{ bon.fournisseur }}</td>
              <td>{{ bon.referenceCommande || '—' }}</td>
              <td><span class="b3-badge" :class="badgeStatut(bon.statut)">{{ libelleStatut(bon.statut) }}</span></td>
              <td>
                <span class="b3-badge" :class="badgeSurplus(bon.statutSurplus)">
                  {{ libelleSurplus(bon.statutSurplus) }}
                </span>
              </td>
              <td>{{ ar(bon.totalAccepteHT) }}</td>
              <td>{{ ar(bon.montantFactureTTC) }}</td>
              <td>{{ ar(bon.resteAPayer) }}</td>
              <td>
                <div class="b3-actions" style="justify-content: flex-end">
                  <button class="b3-btn is-ghost" @click="detail = bon">Détails</button>
                  <button
                    v-if="props.peutDeciderSurplus && bon.statutSurplus === 'EN_ATTENTE'"
                    class="b3-btn"
                    @click="ouvrirSurplus(bon)"
                  >
                    Surplus
                  </button>
                  <button
                    v-if="props.peutValider && bon.statut !== 'VALIDEE'"
                    class="b3-btn is-success"
                    @click="valider(bon)"
                  >
                    Valider
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- Création -->
    <ModalDialog v-if="modalCreation" title="Nouveau bon de réception"
      subtitle="Le surplus est calculé automatiquement : quantité reçue − quantité commandée."
      @close="modalCreation = false">
      <div class="b3-form-grid">
        <label class="b3-field">
          <span>Numéro (facultatif)</span>
          <input v-model="creation.numero" placeholder="Généré automatiquement" />
        </label>
        <label class="b3-field">
          <span>Date de réception</span>
          <input v-model="creation.dateReception" type="date" />
        </label>
        <label class="b3-field">
          <span>Fournisseur</span>
          <select v-model="creation.fournisseurId">
            <option value="">Choisir…</option>
            <option v-for="f in props.fournisseurs" :key="f.id" :value="f.id">
              {{ f.nom }} {{ f.prenom }}
            </option>
          </select>
        </label>
        <label class="b3-field">
          <span>Référence bon de commande</span>
          <input v-model="creation.referenceCommande" placeholder="BC-2026-001" />
        </label>
        <label class="b3-field">
          <span>Délai de paiement normal (jours)</span>
          <input v-model.number="creation.delaiPaiementJours" type="number" min="0" />
        </label>
        <label class="b3-field">
          <span>Délai de paiement du surplus (jours)</span>
          <input v-model.number="creation.delaiPaiementSurplusJours" type="number" min="0" />
        </label>
      </div>

      <h3 style="margin: 1.2rem 0 0.6rem; font-size: 0.95rem">Produits reçus</h3>
      <div class="b3-table-wrapper">
        <table class="b3-table">
          <thead>
            <tr>
              <th>Produit</th>
              <th>Commandée</th>
              <th>Reçue</th>
              <th>Acceptée</th>
              <th>Surplus</th>
              <th>Prix unitaire</th>
              <th>Prix surplus</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(ligne, index) in creation.lignes" :key="index">
              <td>
                <select v-model="ligne.produitId" style="min-width: 170px">
                  <option value="">Choisir…</option>
                  <option v-for="p in props.produits" :key="p.id" :value="p.id">{{ p.nom }}</option>
                </select>
              </td>
              <td><input v-model.number="ligne.quantiteCommandee" type="number" min="0" step="0.01" style="width: 90px" @input="clamp(ligne)" /></td>
              <td><input v-model.number="ligne.quantiteRecue" type="number" min="0" step="0.01" style="width: 90px" @input="clamp(ligne)" /></td>
              <td><input v-model.number="ligne.quantiteAcceptee" type="number" min="0" step="0.01" style="width: 90px" @input="clamp(ligne)" /></td>
              <td>{{ nb(surplusRecu(ligne)) }}</td>
              <td><input v-model.number="ligne.prixUnitaire" type="number" min="0" step="1" style="width: 100px" /></td>
              <td><input v-model.number="ligne.prixSurplusUnitaire" type="number" min="0" step="1" style="width: 100px" /></td>
              <td>
                <button class="b3-btn is-danger" :disabled="creation.lignes.length === 1" @click="retirerLigne(index)">
                  Retirer
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="b3-actions" style="margin-top: 0.7rem">
        <button class="b3-btn is-ghost" @click="ajouterLigne">+ Ajouter une ligne</button>
      </div>

      <template #footer>
        <button class="b3-btn is-ghost" @click="modalCreation = false">Annuler</button>
        <button class="b3-btn is-primary" :disabled="envoi" @click="creer">
          {{ envoi ? 'Enregistrement…' : 'Enregistrer la réception' }}
        </button>
      </template>
    </ModalDialog>

    <!-- Décision surplus -->
    <ModalDialog v-if="modalSurplus" title="Décision sur le surplus"
      :subtitle="`Réception ${surplus.numero} — la direction accepte ou refuse le surplus.`"
      @close="modalSurplus = null">
      <div class="b3-field">
        <span>Décision</span>
        <div class="b3-actions">
          <label><input v-model="surplus.accepte" type="radio" :value="true" /> Accepter</label>
          <label><input v-model="surplus.accepte" type="radio" :value="false" /> Refuser</label>
        </div>
        <p class="b3-field-hint">
          Accepté : le surplus entre en stock et sera facturé à son propre prix et délai. Refusé : il est retourné et jamais facturé.
        </p>
      </div>
      <label class="b3-field" style="margin-top: 0.8rem">
        <span>Motif (facultatif)</span>
        <textarea v-model="surplus.motif" rows="2" placeholder="Ex. besoin ponctuel du département"></textarea>
      </label>
      <template #footer>
        <button class="b3-btn is-ghost" @click="modalSurplus = null">Annuler</button>
        <button class="b3-btn is-primary" :disabled="envoi" @click="deciderSurplus">Confirmer</button>
      </template>
    </ModalDialog>

    <!-- Détail -->
    <ModalDialog v-if="detail" :title="`Réception ${detail.numero}`"
      :subtitle="`${detail.fournisseur} — ${dateFmt(detail.dateReception)}`" @close="detail = null">
      <div class="b3-form-grid" style="margin-bottom: 1rem">
        <div><span class="b3-muted">Statut :</span> {{ libelleStatut(detail.statut) }}</div>
        <div><span class="b3-muted">Surplus :</span> {{ libelleSurplus(detail.statutSurplus) }}</div>
        <div><span class="b3-muted">Bon de commande :</span> {{ detail.referenceCommande || '—' }}</div>
        <div><span class="b3-muted">Stock appliqué :</span> {{ detail.stockApplique ? 'Oui' : 'Non' }}</div>
      </div>
      <div class="b3-table-wrapper">
        <table class="b3-table">
          <thead>
            <tr>
              <th>Produit</th>
              <th>Commandée</th>
              <th>Reçue</th>
              <th>Acceptée</th>
              <th>Refusée</th>
              <th>Surplus reçu</th>
              <th>Surplus accepté</th>
              <th>Déjà facturé</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="ligne in detail.lignes" :key="ligne.id">
              <td>{{ ligne.produit }}</td>
              <td>{{ nb(ligne.quantiteCommandee) }}</td>
              <td>{{ nb(ligne.quantiteRecue) }}</td>
              <td>{{ nb(ligne.quantiteAcceptee) }}</td>
              <td>{{ nb(ligne.quantiteRefusee) }}</td>
              <td>{{ nb(ligne.surplusRecu) }}</td>
              <td>{{ nb(ligne.surplusAccepte) }}</td>
              <td>{{ nb(ligne.quantiteDejaFacturee) }} / {{ nb(ligne.surplusDejaFacture) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <p v-if="detail.motifSurplus" class="b3-muted" style="margin-top: 0.8rem">
        Motif surplus : {{ detail.motifSurplus }}
      </p>
    </ModalDialog>
  </div>
</template>
