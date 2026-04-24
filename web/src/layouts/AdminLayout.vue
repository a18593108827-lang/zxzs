<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  DataBoard,
  User,
  Tickets,
  DataAnalysis,
  Folder,
  SwitchButton
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const active = computed(() => route.path)

const menus = [
  { path: '/admin/dashboard', title: '概览', icon: DataBoard },
  { path: '/admin/users', title: '用户管理', icon: User },
  { path: '/admin/orders', title: '订单管理', icon: Tickets },
  { path: '/admin/quota', title: '配额统计', icon: DataAnalysis },
  { path: '/admin/kb', title: '知识库概览', icon: Folder }
]

async function logout() {
  await ElMessageBox.confirm('确定退出登录？', '提示', { type: 'warning' }).catch(() => null)
  auth.logout()
  router.replace('/login')
}
</script>

<template>
  <el-container class="app-layout">
    <el-aside class="aside" width="220px">
      <div class="brand">
        <div class="logo">A</div>
        <span>管理后台</span>
      </div>
      <el-menu :default-active="active" router class="menu" background-color="#1e293b" text-color="#cbd5e1" active-text-color="#fff">
        <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
          <el-icon><component :is="m.icon" /></el-icon>
          <span>{{ m.title }}</span>
        </el-menu-item>
      </el-menu>
      <div class="user-bar">
        <el-avatar :size="32" class="avatar">{{ auth.user?.username?.charAt(0).toUpperCase() }}</el-avatar>
        <div class="info">
          <div class="name">{{ auth.user?.username }}</div>
          <div class="role">管理员</div>
        </div>
        <el-button link @click="logout" :icon="SwitchButton" style="color:#cbd5e1" />
      </div>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span class="title">{{ route.meta?.title || '管理后台' }}</span>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style lang="scss" scoped>
.app-layout {
  height: 100vh;
}
.aside {
  background: #1e293b;
  display: flex;
  flex-direction: column;
  color: #cbd5e1;
}
.brand {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 18px;
  font-weight: 700;
  font-size: 16px;
  color: #f8fafc;
  border-bottom: 1px solid #334155;
  .logo {
    width: 32px;
    height: 32px;
    line-height: 32px;
    text-align: center;
    color: #fff;
    border-radius: 8px;
    background: linear-gradient(135deg, #f97316, #ef4444);
    font-size: 14px;
  }
}
.menu {
  flex: 1;
  border-right: none;
}
.user-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  border-top: 1px solid #334155;
  .avatar {
    background: #f97316;
    color: #fff;
  }
  .info {
    flex: 1;
    min-width: 0;
    .name {
      font-size: 13px;
      font-weight: 600;
      color: #f8fafc;
    }
    .role {
      font-size: 12px;
      color: #94a3b8;
    }
  }
}
.header {
  background: #fff;
  border-bottom: 1px solid #e5e7eb;
  display: flex;
  align-items: center;
  .title {
    font-size: 15px;
    font-weight: 600;
    color: #111827;
  }
}
.main {
  background: #f5f7fa;
  padding: 16px;
}
</style>
