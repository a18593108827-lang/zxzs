<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { User, Tickets, ChatDotRound, Money, Folder, Document } from '@element-plus/icons-vue'
import { adminApi } from '@/api/admin'

const stats = ref({
  userCount: 0,
  todayOrders: 0,
  todayRevenueFen: 0,
  todayChatCount: 0,
  kbDatasetCount: 0,
  kbFileCount: 0
})
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    stats.value = await adminApi.stats()
  } catch {} finally {
    loading.value = false
  }
})

const cards = [
  { k: 'userCount', title: '注册用户', icon: User, color: '#6366f1', bg: '#eef2ff' },
  { k: 'todayOrders', title: '今日订单', icon: Tickets, color: '#10b981', bg: '#ecfdf5' },
  { k: 'todayRevenueFen', title: '今日收入', icon: Money, color: '#f59e0b', bg: '#fffbeb', yuan: true },
  { k: 'todayChatCount', title: '今日对话', icon: ChatDotRound, color: '#ec4899', bg: '#fdf2f8' },
  { k: 'kbDatasetCount', title: '知识库', icon: Folder, color: '#06b6d4', bg: '#ecfeff' },
  { k: 'kbFileCount', title: '知识库文件', icon: Document, color: '#8b5cf6', bg: '#f5f3ff' }
]
</script>

<template>
  <div v-loading="loading">
    <div class="grid">
      <div v-for="c in cards" :key="c.k" class="stat-card">
        <div class="icon" :style="{ background: c.bg, color: c.color }">
          <el-icon :size="22"><component :is="c.icon" /></el-icon>
        </div>
        <div class="ct">
          <div class="t">{{ c.title }}</div>
          <div class="v">
            <template v-if="c.yuan">¥ {{ ((stats as any)[c.k] / 100).toFixed(2) }}</template>
            <template v-else>{{ (stats as any)[c.k] }}</template>
          </div>
        </div>
      </div>
    </div>

    <el-card shadow="never" class="hint">
      <div class="h-title">欢迎使用管理后台</div>
      <div class="h-desc">在左侧菜单中管理用户、订单、配额与知识库。</div>
    </el-card>
  </div>
</template>

<style lang="scss" scoped>
.grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 16px;
}
.stat-card {
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  padding: 18px 20px;
  display: flex;
  align-items: center;
  gap: 14px;
  transition: all 0.2s;
  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.06);
  }
  .icon {
    width: 48px;
    height: 48px;
    border-radius: 12px;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .t {
    font-size: 13px;
    color: #6b7280;
    margin-bottom: 4px;
  }
  .v {
    font-size: 24px;
    font-weight: 700;
    color: #111827;
  }
}
.hint {
  margin-top: 16px;
  border-radius: 12px;
  border: 1px solid #e5e7eb;
  .h-title {
    font-size: 15px;
    font-weight: 600;
    color: #111827;
  }
  .h-desc {
    margin-top: 6px;
    font-size: 13px;
    color: #6b7280;
  }
}
</style>
