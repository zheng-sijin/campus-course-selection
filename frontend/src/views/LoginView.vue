<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const loading = ref(false)
const form = reactive({
  username: 'student01',
  password: '123456'
})

async function onSubmit() {
  if (!form.username.trim() || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    await authStore.login(form.username.trim(), form.password)
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/dashboard'
    router.push(redirect)
  } catch {
    // 错误提示已由 request.ts 的响应拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-card">
      <h1 class="login-title">校园课程抢选平台</h1>
      <p class="login-subtitle">SpringBoot 3 + Vue 3 · 高并发选课</p>

      <el-form label-position="top" @submit.prevent="onSubmit">
        <el-form-item label="账号">
          <el-input v-model="form.username" placeholder="请输入账号" autocomplete="username" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            show-password
            autocomplete="current-password"
            @keyup.enter="onSubmit"
          />
        </el-form-item>
        <el-button type="primary" class="login-button" :loading="loading" @click="onSubmit">登录</el-button>
      </el-form>

      <p class="login-hint">演示账号：student01 / teacher01 / admin，密码均为 123456</p>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100%;
  background: linear-gradient(135deg, #2b5876 0%, #4e4376 100%);
}

.login-card {
  width: 380px;
  padding: 36px 32px 24px;
  border-radius: 12px;
  background-color: #fff;
  box-shadow: 0 18px 40px rgba(0, 0, 0, 0.2);
}

.login-title {
  margin: 0;
  font-size: 22px;
  text-align: center;
}

.login-subtitle {
  margin: 8px 0 28px;
  font-size: 13px;
  color: #909399;
  text-align: center;
}

.login-button {
  width: 100%;
  margin-top: 8px;
}

.login-hint {
  margin-top: 20px;
  font-size: 12px;
  color: #a8abb2;
  text-align: center;
}
</style>
