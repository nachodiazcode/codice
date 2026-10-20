<script setup>
import { ref } from "vue";

const n = ref(0);
</script>

<template>
  <button class="contador" @click="n++">Llevas {{ n }}</button>
</template>

<style scoped>
.contador {
  background: #e0b07a;
  color: #1b1a18;
  border: 0;
  padding: 0.5rem 1rem;
}
</style>
