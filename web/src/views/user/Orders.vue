<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { payApi, type Order } from '@/api/pay'

const orders = ref<Order[]>([])
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    orders.value = await payApi.myOrders()
  } finally {
    loading.value = false
  }
})

const statusMap: Record<string, { text: string; type: any }> = {
  pending: { text: '待支付', type: 'warning' },
  paid: { text: '已支付', type: 'success' },
  cancelled: { text: '已取消', type: 'info' },
  refunded: { text: '已退款', type: 'danger' }
}
const channelMap: Record<string, string> = {
  alipay: '支付宝',
  wechat: '微信'
}

function fmtYuan(fen: number) {
  return '¥ ' + (fen / 100).toFixed(2)
}
</script>

<template>
  <div class="orders page-wrap">
    <el-card shadow="never">
      <div class="card-title">我的订单</div>
      <el-table :data="orders" v-loading="loading" stripe>
        <el-table-column prop="outTradeNo" label="订单号" min-width="200" />
        <el-table-column label="金额" width="120">
          <template #default="{ row }">{{ fmtYuan(row.amountFen) }}</template>
        </el-table-column>
        <el-table-column label="渠道" width="100">
          <template #default="{ row }">{{ channelMap[row.channel] }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusMap[row.status]?.type" effect="light">
              {{ statusMap[row.status]?.text }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="180" />
        <el-table-column prop="paidAt" label="支付时间" width="180">
          <template #default="{ row }">{{ row.paidAt || '-' }}</template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.orders {
  padding: 16px 20px;
}
</style>
