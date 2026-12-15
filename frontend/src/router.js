import { createRouter, createWebHistory } from 'vue-router'
import Workspace from './views/Workspace.vue'
import Verify from './views/Verify.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'workspace', component: Workspace },
    { path: '/verify', name: 'verify', component: Verify }
  ]
})

export default router
