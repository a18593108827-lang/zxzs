<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Key, Lock, Unlock } from '@element-plus/icons-vue'
import { adminApi } from '@/api/admin'

const q = reactive({ keyword: '', page: 1, size: 10 })
const total = ref(0)
const loading = ref(false)
const rows = ref<any[]>([])

async function load() {
  loading.value = true
  try {
    const data = await adminApi.users({ keyword: q.keyword, page: q.page, size: q.size })
    rows.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

onMounted(load)

async function toggleStatus(row: any) {
  const next = row.status === 1 ? 0 : 1
  await adminApi.updateUser(row.id, { status: next })
  row.status = next
  ElMessage.success('操作成功')
}

async function resetPwd(row: any) {
  const { value } = await ElMessageBox.prompt('请输入新密码', '重置密码', {
    inputPattern: /^.{6,32}$/,
    inputErrorMessage: '6-32 位'
  }).catch(() => ({ value: null as any }))
  if (!value) return
  await adminApi.resetPwd(row.id, value)
  ElMessage.success('已重置')
}
</script>

<template>
  <el-card shadow="never">
    <div class="bar">
      <el-input
        v-model="q.keyword"
        placeholder="搜索账号"
        :prefix-icon="Search"
        clearable
        style="width: 260px"
        @keyup.enter="(q.page = 1, load())"
      />
      <el-button type="primary" :icon="Search" @click="(q.page = 1, load())">搜索</el-button>
      <el-button :icon="Refresh" @click="load" />
    </div>

    <el-table :data="rows" v-loading="loading" stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="账号" min-width="160" />
      <el-table-column label="角色" width="100">
        <template #default="{ row }">
          <el-tag :type="row.role === 'admin' ? 'danger' : 'primary'">
            {{ row.role === 'admin' ? '管理员' : '用户' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '正常' : '已禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="注册时间" width="180" />
      <el-table-column label="操作" width="220" align="right">
        <template #default="{ row }">
          <el-button
            link
            :type="row.status === 1 ? 'danger' : 'success'"
            :icon="row.status === 1 ? Lock : Unlock"
            @click="toggleStatus(row)"
            :disabled="row.role === 'admin'"
          >
            {{ row.status === 1 ? '禁用' : '启用' }}
          </el-button>
          <el-button link type="primary" :icon="Key" @click="resetPwd(row)">重置密码</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="q.page"
        v-model:page-size="q.size"
        :page-sizes="[10, 20, 50]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        background
        @current-change="load"
        @size-change="load"
      />
    </div>
  </el-card>
</template>

<style lang="scss" scoped>
.bar {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
}
.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
