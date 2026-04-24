<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { adminApi } from '@/api/admin'

const q = reactive({ ymd: '', page: 1, size: 10 })
const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await adminApi.quotaOverview({ page: q.page, size: q.size, ymd: q.ymd || undefined })
    rows.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>

<template>
  <el-card shadow="never">
    <div class="bar">
      <el-date-picker
        v-model="q.ymd"
        type="date"
        value-format="YYYY-MM-DD"
        placeholder="选择日期"
        style="width: 180px"
        @change="(q.page = 1, load())"
      />
    </div>
    <el-table :data="rows" v-loading="loading" stripe>
      <el-table-column prop="username" label="用户" min-width="160" />
      <el-table-column prop="ymd" label="日期" width="140" />
      <el-table-column label="配额" width="120">
        <template #default="{ row }">{{ row.quotaUsed }} / {{ row.quotaTotal }}</template>
      </el-table-column>
      <el-table-column label="使用率" min-width="220">
        <template #default="{ row }">
          <el-progress
            :percentage="row.quotaTotal ? Math.round((row.quotaUsed / row.quotaTotal) * 100) : 0"
            :status="row.quotaUsed >= row.quotaTotal ? 'exception' : ''"
          />
        </template>
      </el-table-column>
      <el-table-column prop="planName" label="套餐" width="140" />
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

<style scoped>
.bar {
  margin-bottom: 14px;
}
.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
