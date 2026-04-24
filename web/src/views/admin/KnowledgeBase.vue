<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { adminApi } from '@/api/admin'

const q = reactive({ page: 1, size: 10 })
const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await adminApi.kbOverview({ page: q.page, size: q.size })
    rows.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}
onMounted(load)

function fmtSize(n: number) {
  if (!n) return '-'
  if (n < 1024) return n + ' B'
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB'
  if (n < 1024 * 1024 * 1024) return (n / 1024 / 1024).toFixed(1) + ' MB'
  return (n / 1024 / 1024 / 1024).toFixed(2) + ' GB'
}
</script>

<template>
  <el-card shadow="never">
    <el-table :data="rows" v-loading="loading" stripe>
      <el-table-column prop="username" label="所属用户" min-width="140" />
      <el-table-column prop="folderName" label="文件夹" min-width="160" />
      <el-table-column prop="datasetName" label="知识库" min-width="160" />
      <el-table-column prop="fileCount" label="文件数" width="100" />
      <el-table-column label="总大小" width="120">
        <template #default="{ row }">{{ fmtSize(row.totalSize) }}</template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="180" />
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
.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
