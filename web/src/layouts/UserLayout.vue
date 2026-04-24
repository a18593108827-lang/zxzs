<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  ChatDotRound,
  Folder,
  Medal,
  List,
  User,
  SwitchButton
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const active = computed(() => route.path)

const menus = [
  { path: '/chat', title: '对话', icon: ChatDotRound },
  { path: '/kb', title: '知识库', icon: Folder },
  { path: '/membership', title: '会员套餐', icon: Medal },
  { path: '/orders', title: '我的订单', icon: List },
  { path: '/profile', title: '个人中心', icon: User }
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
        <div class="logo">智</div>
        <span>智学助手</span>
      </div>
      <el-menu :default-active="active" router class="menu">
        <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
          <el-icon><component :is="m.icon" /></el-icon>
          <span>{{ m.title }}</span>
        </el-menu-item>
      </el-menu>
      <div class="user-bar">
        <el-avatar :size="32" class="avatar">{{ auth.user?.username?.charAt(0).toUpperCase() }}</el-avatar>
        <div class="info">
          <div class="name">{{ auth.user?.username }}</div>
          <div class="role">普通用户</div>
        </div>
        <el-button link @click="logout" :icon="SwitchButton" />
      </div>
    </el-aside>
    <el-container>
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
  background: #fff;
  border-right: 1px solid #e5e7eb;
  display: flex;
  flex-direction: column;
}
.brand {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 18px;
  border-bottom: 1px solid #f1f5f9;
  font-weight: 700;
  font-size: 16px;
  color: #1f2937;
  .logo {
    width: 32px;
    height: 32px;
    line-height: 32px;
    text-align: center;
    color: #fff;
    border-radius: 8px;
    background: linear-gradient(135deg, #6366f1, #8b5cf6);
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
  border-top: 1px solid #f1f5f9;
  .avatar {
    background: linear-gradient(135deg, #6366f1, #8b5cf6);
    color: #fff;
  }
  .info {
    flex: 1;
    min-width: 0;
    .name {
      font-size: 13px;
      font-weight: 600;
      color: #111827;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
    .role {
      font-size: 12px;
      color: #9ca3af;
    }
  }
}
.main {
  padding: 0;
  background: #f5f7fa;
  overflow: hidden;
}
</style>
