<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({ username: '', password: '', confirm: '' })
const rules: FormRules = {
  username: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { min: 3, max: 20, message: '3-20 个字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '6-32 位', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_r, v, cb) => (v === form.password ? cb() : cb(new Error('两次密码不一致'))),
      trigger: 'blur'
    }
  ]
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await auth.register(form.username, form.password)
    ElMessage.success('注册成功')
    router.replace('/chat')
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
        <div class="title">创建账号</div>
        <div class="subtitle">加入智学助手，开启 AI 学习旅程</div>
      </div>
      <el-form ref="formRef" :model="form" :rules="rules" @submit.prevent="submit" size="large">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="账号" prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="密码" prefix-icon="Lock" />
        </el-form-item>
        <el-form-item prop="confirm">
          <el-input v-model="form.confirm" type="password" show-password placeholder="确认密码" prefix-icon="Lock" />
        </el-form-item>
        <el-button type="primary" :loading="loading" class="btn-main" @click="submit">注册</el-button>
        <div class="foot">
          已有账号？<router-link to="/login">登录</router-link>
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
}
.brand {
  text-align: center;
  margin-bottom: 28px;
  .logo {
    width: 56px;
    height: 56px;
    line-height: 56px;
    margin: 0 auto 12px;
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
