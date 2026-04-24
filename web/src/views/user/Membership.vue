<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Check, CircleCheckFilled } from '@element-plus/icons-vue'
import { payApi, type Order, type Plan } from '@/api/pay'

const plans = ref<Plan[]>([])
const loading = ref(false)
const payDialog = ref(false)
const currentPlan = ref<Plan | null>(null)
const channel = ref<'alipay' | 'wechat'>('alipay')
const order = ref<Order | null>(null)
const polling = ref(false)
let timer: number | null = null

onMounted(async () => {
  loading.value = true
  try {
    plans.value = await payApi.plans()
  } finally {
    loading.value = false
  }
})

onUnmounted(() => stopPoll())

async function buy(p: Plan) {
  currentPlan.value = p
  channel.value = 'alipay'
  order.value = null
  payDialog.value = true
}

async function createOrder() {
  if (!currentPlan.value) return
  order.value = await payApi.createOrder({ planId: currentPlan.value.id, channel: channel.value })
  startPoll()
}

function startPoll() {
  stopPoll()
  polling.value = true
  timer = window.setInterval(async () => {
    if (!order.value) return
    try {
      const o = await payApi.queryOrder(order.value.outTradeNo)
      order.value = o
      if (o.status === 'paid') {
        stopPoll()
        ElMessage.success('支付成功，额度已到账')
        setTimeout(() => (payDialog.value = false), 800)
      }
    } catch {}
  }, 2000)
}

function stopPoll() {
  if (timer) window.clearInterval(timer)
  timer = null
  polling.value = false
}

function closeDialog() {
  stopPoll()
  payDialog.value = false
}

function fmtPrice(fen: number) {
  return (fen / 100).toFixed(0)
}
</script>

<template>
  <div class="mem page-wrap">
    <div class="hero">
      <div class="title">升级会员，解锁更多对话额度</div>
      <div class="desc">按日配额，购买后立即生效；免费用户每日 2 次。</div>
    </div>

    <div class="plans" v-loading="loading">
      <div v-for="p in plans" :key="p.id" class="plan" :class="{ hot: p.priceFen === 2500 }">
        <div v-if="p.priceFen === 2500" class="badge">最受欢迎</div>
        <div class="name">{{ p.name }}</div>
        <div class="price">
          <span class="cur">¥</span>
          <span class="num">{{ fmtPrice(p.priceFen) }}</span>
          <span class="unit">/月</span>
        </div>
        <ul class="feats">
          <li><el-icon><Check /></el-icon>每日 <b>{{ p.dailyQuota }}</b> 次对话</li>
          <li><el-icon><Check /></el-icon>全量模型可用</li>
          <li><el-icon><Check /></el-icon>知识库 RAG 检索</li>
          <li><el-icon><Check /></el-icon>附件上传与图像识别</li>
        </ul>
        <el-button v-if="p.priceFen > 0" type="primary" class="btn" size="large" @click="buy(p)">立即购买</el-button>
        <el-button v-else class="btn" size="large" disabled>免费使用</el-button>
      </div>
    </div>

    <el-dialog v-model="payDialog" :title="`购买 · ${currentPlan?.name}`" width="440px" :before-close="closeDialog">
      <div v-if="!order" class="pay-pick">
        <div class="sum">
          <div class="k">套餐</div>
          <div class="v">{{ currentPlan?.name }} · 每日 {{ currentPlan?.dailyQuota }} 次</div>
        </div>
        <div class="sum">
          <div class="k">金额</div>
          <div class="v price">¥ {{ fmtPrice(currentPlan?.priceFen || 0) }}</div>
        </div>
        <div class="channel">
          <div class="k">支付方式</div>
          <div class="options">
            <div
              class="opt"
              :class="{ active: channel === 'alipay' }"
              @click="channel = 'alipay'"
            >
              <div class="opt-logo alipay">支</div>
              <span>支付宝</span>
              <el-icon v-if="channel === 'alipay'" class="c"><CircleCheckFilled /></el-icon>
            </div>
            <div
              class="opt"
              :class="{ active: channel === 'wechat' }"
              @click="channel = 'wechat'"
            >
              <div class="opt-logo wechat">微</div>
              <span>微信</span>
              <el-icon v-if="channel === 'wechat'" class="c"><CircleCheckFilled /></el-icon>
            </div>
          </div>
        </div>
        <el-button type="primary" size="large" class="confirm-btn" @click="createOrder">确认下单</el-button>
      </div>
      <div v-else class="pay-qr">
        <div class="qr-wrap" :class="channel">
          <img v-if="order.qrCode" :src="order.qrCode" alt="支付二维码" />
          <div v-else class="qr-fallback">{{ order.outTradeNo }}</div>
        </div>
        <div class="tip">
          使用
          <b v-if="channel === 'alipay'">支付宝</b>
          <b v-else>微信</b>
          扫码支付 ¥ {{ fmtPrice(currentPlan?.priceFen || 0) }}
        </div>
        <div class="status">
          <el-tag v-if="order.status === 'paid'" type="success">支付成功</el-tag>
          <el-tag v-else-if="polling" type="info">等待支付…</el-tag>
          <el-tag v-else type="warning">已取消</el-tag>
        </div>
        <div class="no">订单号：{{ order.outTradeNo }}</div>
      </div>
    </el-dialog>
  </div>
</template>

<style lang="scss" scoped>
.mem {
  padding: 32px 40px;
  overflow: auto;
  height: 100%;
}
.hero {
  text-align: center;
  margin-bottom: 36px;
  .title {
    font-size: 28px;
    font-weight: 700;
    color: #111827;
    background: linear-gradient(135deg, #4f46e5, #ec4899);
    -webkit-background-clip: text;
    background-clip: text;
    -webkit-text-fill-color: transparent;
  }
  .desc {
    margin-top: 10px;
    color: #6b7280;
    font-size: 14px;
  }
}
.plans {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 20px;
  max-width: 1100px;
  margin: 0 auto;
}
.plan {
  position: relative;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 16px;
  padding: 28px 24px;
  transition: all 0.2s ease;
  &:hover {
    border-color: #6366f1;
    transform: translateY(-4px);
    box-shadow: 0 16px 40px rgba(99, 102, 241, 0.15);
  }
  &.hot {
    border-color: #6366f1;
    background: linear-gradient(180deg, #eef2ff 0%, #fff 60%);
  }
  .badge {
    position: absolute;
    top: 12px;
    right: 12px;
    background: linear-gradient(135deg, #ec4899, #f97316);
    color: #fff;
    font-size: 11px;
    padding: 3px 8px;
    border-radius: 999px;
  }
  .name {
    font-size: 18px;
    font-weight: 700;
    color: #111827;
  }
  .price {
    margin: 16px 0 18px;
    .cur {
      font-size: 18px;
      color: #6b7280;
      margin-right: 2px;
    }
    .num {
      font-size: 40px;
      font-weight: 700;
      color: #111827;
    }
    .unit {
      font-size: 13px;
      color: #6b7280;
      margin-left: 4px;
    }
  }
  .feats {
    list-style: none;
    padding: 0;
    margin: 0 0 22px;
    li {
      display: flex;
      align-items: center;
      gap: 8px;
      padding: 6px 0;
      font-size: 13.5px;
      color: #374151;
      .el-icon {
        color: #10b981;
      }
      b {
        color: #4338ca;
        margin: 0 2px;
      }
    }
  }
  .btn {
    width: 100%;
  }
}
.pay-pick {
  .sum {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 10px 0;
    border-bottom: 1px dashed #e5e7eb;
    .k {
      color: #6b7280;
      font-size: 13px;
    }
    .v {
      color: #111827;
      font-weight: 500;
      &.price {
        color: #ef4444;
        font-size: 20px;
        font-weight: 700;
      }
    }
  }
  .channel {
    margin-top: 14px;
    .k {
      color: #6b7280;
      font-size: 13px;
      margin-bottom: 10px;
    }
  }
  .options {
    display: flex;
    gap: 10px;
  }
  .opt {
    flex: 1;
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 12px 14px;
    border: 2px solid #e5e7eb;
    border-radius: 10px;
    cursor: pointer;
    transition: all 0.15s;
    position: relative;
    &:hover {
      border-color: #c7d2fe;
    }
    &.active {
      border-color: #6366f1;
      background: #eef2ff;
    }
    .c {
      position: absolute;
      right: 8px;
      top: 8px;
      color: #6366f1;
    }
  }
  .opt-logo {
    width: 32px;
    height: 32px;
    line-height: 32px;
    text-align: center;
    color: #fff;
    border-radius: 8px;
    font-weight: 700;
    &.alipay {
      background: #1677ff;
    }
    &.wechat {
      background: #09bb07;
    }
  }
  .confirm-btn {
    width: 100%;
    margin-top: 22px;
  }
}
.pay-qr {
  text-align: center;
  padding: 8px 0 4px;
  .qr-wrap {
    display: inline-block;
    padding: 16px;
    border-radius: 12px;
    background: #fff;
    border: 1px solid #e5e7eb;
    img {
      width: 200px;
      height: 200px;
      display: block;
    }
    &.alipay {
      border-color: #1677ff;
    }
    &.wechat {
      border-color: #09bb07;
    }
  }
  .qr-fallback {
    width: 200px;
    height: 200px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 12px;
    color: #9ca3af;
    background: #f3f4f6;
    word-break: break-all;
    padding: 8px;
  }
  .tip {
    margin-top: 14px;
    font-size: 14px;
    color: #374151;
  }
  .status {
    margin: 10px 0 6px;
  }
  .no {
    font-size: 12px;
    color: #9ca3af;
  }
}
</style>
