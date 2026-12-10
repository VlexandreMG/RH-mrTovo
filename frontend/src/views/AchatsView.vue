<script setup>
import { computed, onMounted, ref } from 'vue'
import { achatsApi } from '@/api/achats'
import { useAuthStore } from '@/stores/auth'
import BonsReceptionTab from '@/components/achats/BonsReceptionTab.vue'
import FacturesTab from '@/components/achats/FacturesTab.vue'
import PaiementsTab from '@/components/achats/PaiementsTab.vue'

const auth = useAuthStore()
const produits = ref([])
const fournisseurs = ref([])
const erreur = ref('')
const onglet = ref('receptions')

const estFinance = computed(() => ['FINANCE', 'DIRECTION'].includes(auth.role))
const estDirection = computed(() => auth.role === 'DIRECTION')
const peutGererReception = computed(() => ['MANAGER', 'RH'].includes(auth.role))
const peutCreerFacture = computed(() => ['FINANCE', 'DIRECTION'].includes(auth.role))

async function chargerReferentiels() {
  try {
    const [listeProduits, listeFournisseurs] = await Promise.all([
      achatsApi.produits(),
      achatsApi.fournisseurs()
    ])
    produits.value = listeProduits
    fournisseurs.value = listeFournisseurs
  } catch (e) {
    erreur.value = e.message
  }
}

onMounted(chargerReferentiels)
</script>

<template>
  <div>
    <header class="b3-page-header">
      <div>
        <h1>Achats et factures</h1>
        <p>
          Réceptions fournisseur, rapprochement des factures et paiements.
          Règles : une facture bloquée n'est pas payable, un paiement peut être partiel.
        </p>
      </div>
    </header>

    <div v-if="erreur" class="b3-alert is-error">{{ erreur }}</div>

    <div class="b3-actions" style="margin-bottom: 1rem">
      <button class="b3-btn" :class="{ 'is-primary': onglet === 'receptions' }" @click="onglet = 'receptions'">
        Bons de réception
      </button>
      <button class="b3-btn" :class="{ 'is-primary': onglet === 'factures' }" @click="onglet = 'factures'">
        Factures
      </button>
      <button
        v-if="estFinance"
        class="b3-btn"
        :class="{ 'is-primary': onglet === 'paiements' }"
        @click="onglet = 'paiements'"
      >
        Paiements
      </button>
    </div>

    <BonsReceptionTab
      v-if="onglet === 'receptions'"
      :produits="produits"
      :fournisseurs="fournisseurs"
      :peut-creer="peutGererReception"
      :peut-valider="peutGererReception"
      :peut-decider-surplus="estDirection"
    />

    <FacturesTab
      v-else-if="onglet === 'factures'"
      :peut-creer="peutCreerFacture"
      :peut-valider="estFinance"
    />

    <PaiementsTab v-else-if="onglet === 'paiements' && estFinance" />

    <div v-else class="b3-card b3-empty">Cet onglet est réservé à la finance et à la direction.</div>
  </div>
</template>
