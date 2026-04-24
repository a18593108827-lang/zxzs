<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const loading = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({ username: '', password: '' })
const rules: FormRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const u = await auth.login(form.username, form.password)
    ElMessage.success('登录成功')
    const redirect = (route.query.redirect as string) || (u.role === 'admin' ? '/admin' : '/chat')
    router.replace(redirect)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-wrap">
    <div class="auth-card">
      <div class="brand">
        <div class="logo">智</div>
        <div class="title">智学助手</div>
        <div class="subtitle">知识库对话 · AI 学习伙伴</div>
      </div>
      <el-form ref="formRef" :model="form" :rules="rules" @submit.prevent="submit" size="large">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="账号" prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="密码" prefix-icon="Lock" />
        </el-form-item>
        <el-button type="primary" :loading="loading" class="btn-main" @click="submit">登录</el-button>
        <div class="foot">
          没有账号？<router-link to="/register">注册</router-link>
        </div>
      </el-form>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.auth-wrap {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #4f46e5 0%, #7c3aed 60%, #ec4899 100%);
}
.auth-card {
  width: 380px;
  padding: 36px 32px;
  background: rgba(255, 255, 255, 0.95);
  border-radius: 16px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.18);
  backdrop-filter: blur(12px);
}
.brand {
  text-align: center;
  margin-bottom: 28px;
  .logo {
    width: 56px;
    height: 56px;
    line-height: 56px;
    margin: 0 auto 12px;
    text-align: center;
    font-size: 26px;
    color: #fff;
    font-weight: 700;
    background: linear-gradient(135deg, #6366f1, #8b5cf6);
    border-radius: 14px;
  }
  .title {
    font-size: 22px;
    font-weight: 700;
    color: #1f2937;
  }
  .subtitle {
    margin-top: 4px;
    font-size: 13px;
    color: #6b7280;
  }
}
.btn-main {
  width: 100%;
  height: 42px;
  font-size: 15px;
}
.foot {
  margin-top: 16px;
  text-align: center;
  font-size: 13px;
  color: #6b7280;
  a {
    color: var(--brand);
    margin-left: 4px;
    text-decoration: none;
  }
}
</style>
