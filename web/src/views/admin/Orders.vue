<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { adminApi } from '@/api/admin'

const q = reactive({ status: '', page: 1, size: 10 })
const total = ref(0)
const rows = ref<any[]>([])
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await adminApi.orders({ status: q.status || undefined, page: q.page, size: q.size })
    rows.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}
onMounted(load)

const statusMap: Record<string, { text: string; type: any }> = {
  pending: { text: '待支付', type: 'warning' },
  paid: { text: '已支付', type: 'success' },
  cancelled: { text: '已取消', type: 'info' },
  refunded: { text: '已退款', type: 'danger' }
}
const channelMap: Record<string, string> = { alipay: '支付宝', wechat: '微信' }

function fmtYuan(fen: number) {
  return '¥ ' + (fen / 100).toFixed(2)
}
</script>

<template>
  <el-card shadow="never">
    <div class="bar">
      <el-select v-model="q.status" placeholder="订单状态" clearable style="width: 180px" @change="(q.page = 1, load())">
        <el-option label="待支付" value="pending" />
        <el-option label="已支付" value="paid" />
        <el-option label="已取消" value="cancelled" />
        <el-option label="已退款" value="refunded" />
      </el-select>
    </div>

    <el-table :data="rows" v-loading="loading" stripe>
      <el-table-column prop="outTradeNo" label="订单号" min-width="220" />
      <el-table-column prop="username" label="用户" width="140" />
      <el-table-column prop="planName" label="套餐" width="140" />
      <el-table-column label="金额" width="120">
        <template #default="{ row }">{{ fmtYuan(row.amountFen) }}</template>
      </el-table-column>
      <el-table-column label="渠道" width="100">
        <template #default="{ row }">{{ channelMap[row.channel] }}</template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="statusMap[row.status]?.type" effect="light">{{ statusMap[row.status]?.text }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="180" />
      <el-table-column prop="paidAt" label="支付时间" width="180">
        <template #default="{ row }">{{ row.paidAt || '-' }}</template>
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
