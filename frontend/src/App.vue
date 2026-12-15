<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { fetchChainStatus } from './api'

const chain = ref({ connected: false, blockNumber: -1, contractAddress: '' })
let timer = null

const shortAddress = computed(() => {
  const address = chain.value.contractAddress
  if (!address) return '未部署'
  return `${address.slice(0, 6)}…${address.slice(-4)}`
})

const loadStatus = async () => {
  try {
    chain.value = await fetchChainStatus()
  } catch {
    chain.value = { connected: false, blockNumber: -1, contractAddress: '' }
  }
}

onMounted(() => {
  loadStatus()
  timer = setInterval(loadStatus, 10000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="brand">
        <div class="brand-mark">链</div>
        <div class="brand-text">
          <h1>数字作品确权</h1>
          <p>Document · Image · SHA-256 · Blockchain</p>
        </div>
      </div>

      <nav class="app-nav">
        <router-link to="/" exact-active-class="active">作品登记</router-link>
        <router-link to="/verify" active-class="active">图片验真</router-link>
      </nav>

      <div class="chain-pill" :class="{ offline: !chain.connected }">
        <span class="dot"></span>
        <template v-if="chain.connected">
          区块 #{{ chain.blockNumber }} · 合约 {{ shortAddress }}
        </template>
        <template v-else>链节点未连接</template>
      </div>
    </header>

    <main class="app-main">
      <router-view />
    </main>

    <footer class="app-footer">
      图片仅计算哈希上链，原图保存于本地存储；链上数据不可篡改，可用于确权与验真。
    </footer>
  </div>
</template>
