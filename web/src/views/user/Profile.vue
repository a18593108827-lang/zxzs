<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { payApi } from '@/api/pay'

const auth = useAuthStore()
const quota = ref({ ymd: '', total: 0, used: 0, remain: 0 })

onMounted(async () => {
  try {
    const q = await payApi.myQuota()
    quota.value = q as any
  } catch {}
})
</script>

<template>
  <div class="profile page-wrap">
    <div class="grid">
      <el-card shadow="never" class="card">
        <div class="card-title">账号信息</div>
        <div class="info">
          <el-avatar :size="64" class="avt">{{ auth.user?.username?.charAt(0).toUpperCase() }}</el-avatar>
          <div class="meta">
            <div class="name">{{ auth.user?.username }}</div>
            <el-tag size="small" :type="auth.isAdmin ? 'danger' : 'primary'">
              {{ auth.isAdmin ? '管理员' : '普通用户' }}
            </el-tag>
          </div>
        </div>
      </el-card>

      <el-card shadow="never" class="card">
        <div class="card-title">今日额度</div>
        <div class="quota">
          <el-progress
            type="circle"
            :percentage="quota.total ? Math.round((quota.used / quota.total) * 100) : 0"
            :stroke-width="10"
            :width="130"
            :status="quota.remain === 0 ? 'exception' : 'success'"
          />
          <div class="stats">
            <div class="row"><span>已用</span><b>{{ quota.used }}</b></div>
            <div class="row"><span>剩余</span><b>{{ quota.remain }}</b></div>
            <div class="row"><span>总额</span><b>{{ quota.total }}</b></div>
          </div>
        </div>
        <div class="tip">
          想要更多对话次数？
          <router-link to="/membership">立即升级</router-link>
        </div>
      </el-card>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.profile {
  padding: 20px;
}
.grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: 16px;
}
.card {
  border-radius: 12px;
  border: 1px solid #e5e7eb;
}
.info {
  display: flex;
  align-items: center;
  gap: 16px;
  .avt {
    background: linear-gradient(135deg, #6366f1, #8b5cf6);
    color: #fff;
    font-size: 24px;
  }
  .name {
    font-size: 18px;
    font-weight: 600;
    color: #111827;
    margin-bottom: 6px;
  }
}
.quota {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 8px 0;
  .stats {
    flex: 1;
    .row {
      display: flex;
      justify-content: space-between;
      padding: 6px 0;
      border-bottom: 1px dashed #e5e7eb;
      font-size: 13px;
      color: #6b7280;
      b {
        color: #111827;
        font-size: 15px;
      }
      &:last-child {
        border-bottom: none;
      }
    }
  }
}
.tip {
  margin-top: 12px;
  font-size: 13px;
  color: #6b7280;
  a {
    color: var(--brand);
    text-decoration: none;
    margin-left: 4px;
  }
}
</style>
