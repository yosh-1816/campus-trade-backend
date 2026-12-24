<template>
  <div class="register-page">
    <div class="brand-panel">
      <div class="decor decor-1"></div>
      <div class="decor decor-2"></div>
      <div class="brand-content">
        <div class="brand-logo">
          <el-icon :size="30"><Shop /></el-icon>
        </div>
        <h1>加入忙鱼</h1>
        <p class="brand-en">Join Mangyu</p>
        <p class="brand-desc">注册账号，开启你的闲置流转之旅<br/>发现好物 · 结交同好 · 环保省心</p>
      </div>
    </div>

    <div class="form-panel">
      <div class="register-card">
        <div class="card-head">
          <h2>创建账号</h2>
          <p>填写信息，马上开始使用</p>
        </div>
        <el-form :model="form" @keyup.enter="handleRegister" class="register-form">
          <el-form-item>
            <el-input v-model="form.username" placeholder="请输入用户名" size="large" clearable>
              <template #prefix><el-icon><User /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-form-item>
            <el-input v-model="form.password" type="password" placeholder="请输入密码" show-password size="large">
              <template #prefix><el-icon><Lock /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-form-item>
            <el-input v-model="confirmPassword" type="password" placeholder="请再次输入密码" show-password size="large">
              <template #prefix><el-icon><Key /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" class="register-btn" size="large" :loading="loading" @click="handleRegister">
              注 册
            </el-button>
          </el-form-item>
        </el-form>
        <div class="login-link">
          已有账号？<el-button type="primary" link @click="$router.push('/login')">立即登录</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Shop, User, Lock, Key } from '@element-plus/icons-vue'
import request from '../../utils/request'

const router = useRouter()
const loading = ref(false)
const confirmPassword = ref('')
const form = reactive({
  username: '',
  password: ''
})

const handleRegister = async () => {
  if (!form.username || !form.password) {
    ElMessage.warning('请填写用户名和密码')
    return
  }
  if (form.password !== confirmPassword.value) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    const res = await request.post('/user/register', {
      username: form.username,
      password: form.password
    })
    if (res.includes('成功')) {
      ElMessage.success('注册成功，请登录')
      router.push('/login')
    } else {
      ElMessage.error(res)
    }
  } catch (error) {
    ElMessage.error('注册失败，请稍后重试')
    console.error(error)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.register-page { display: flex; min-height: 100vh; background: #fff; }
.brand-panel {
  position: relative; flex: 1; min-height: 100vh; overflow: hidden;
  background: linear-gradient(135deg, #ffc107 0%, #f5b300 100%);
  display: flex; flex-direction: column; justify-content: center;
  padding: 60px; color: #fff;
}
.decor { position: absolute; border-radius: 50%; background: rgba(255,255,255,0.08); }
.decor-1 { width: 360px; height: 360px; top: -120px; right: -100px; }
.decor-2 { width: 240px; height: 240px; bottom: -80px; left: -60px; background: rgba(255,255,255,0.06); }
.brand-content { position: relative; z-index: 1; max-width: 480px; }
.brand-logo {
  width: 60px; height: 60px; border-radius: 16px;
  background: rgba(255,255,255,0.18);
  display: flex; align-items: center; justify-content: center;
  margin-bottom: 28px; backdrop-filter: blur(4px);
}
.brand-content h1 { font-size: 36px; margin: 0 0 8px; font-weight: 600; }
.brand-en { font-size: 14px; opacity: .75; margin: 0 0 32px; letter-spacing: 1px; }
.brand-desc { font-size: 16px; line-height: 2; opacity: .9; margin: 0; }
.form-panel {
  flex: 1; display: flex; align-items: center; justify-content: center;
  padding: 40px; background: #fffdf7;
}
.register-card { width: 100%; max-width: 400px; padding: 12px 8px; }
.card-head { margin-bottom: 32px; }
.card-head h2 { font-size: 28px; margin: 0 0 8px; color: #1e293b; font-weight: 600; }
.card-head p { color: #94a3b8; margin: 0; font-size: 14px; }
.register-form .el-form-item { margin-bottom: 20px; }
.register-btn {
  width: 100%; height: 46px; font-size: 16px; letter-spacing: 4px;
  border-radius: 10px; background: linear-gradient(135deg, #ffc107 0%, #f5b300 100%); border: none;
}
.login-link { margin-top: 24px; text-align: center; color: #94a3b8; font-size: 13px; }
@media (max-width: 900px) { .brand-panel { display: none; } .form-panel { flex: 1; } }
</style>
