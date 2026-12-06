<script setup>
import { Plus, Collection, Grid } from '@element-plus/icons-vue'
import './demandWorkspace.css'

defineProps({ section: { type: String, default: '' } })
</script>

<template>
  <div class="demand-workspace">
    <header class="dw-header">
      <div class="dw-container dw-header-inner">
        <RouterLink class="dw-brand" :to="{ name: 'home' }">
          <span class="dw-brand-icon" aria-hidden="true"><Grid /></span> CampusHub
        </RouterLink>
        <nav class="dw-nav" aria-label="需求管理">
          <RouterLink :to="{ name: 'home' }">需求广场</RouterLink>
          <RouterLink :class="{ 'dw-current': section === 'manage' }" :to="{ name: 'myDemands' }">
            <Collection aria-hidden="true" /> 我的需求
          </RouterLink>
        </nav>
        <RouterLink class="dw-btn dw-primary dw-header-action" :to="{ name: 'createDemand' }">
          <Plus aria-hidden="true" /> 发布需求
        </RouterLink>
      </div>
    </header>
    <main class="dw-container dw-main">
      <slot />
    </main>
  </div>
</template>
