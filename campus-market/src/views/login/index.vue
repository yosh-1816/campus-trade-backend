<template>
  <div class="login-page">
    <div class="brand-panel">
      <div class="decor decor-1"></div>
      <div class="decor decor-2"></div>
      <div class="decor decor-3"></div>
      <div class="brand-content">
        <div class="brand-logo">
          <el-icon :size="30"><Shop /></el-icon>
        </div>
        <h1>忙鱼</h1>
        <p class="brand-en">Mangyu · 校园闲置交易平台</p>
        <p class="brand-desc">让闲置流转，让好物新生<br/>安全 · 便捷 · 家门口的二手集市</p>
        <div class="brand-features">
          <div class="feature"><el-icon><Goods /></el-icon><span>发布闲置</span></div>
          <div class="feature"><el-icon><ChatDotRound /></el-icon><span>在线沟通</span></div>
          <div class="feature"><el-icon><Document /></el-icon><span>交易管理</span></div>
        </div>
      </div>
      <div class="brand-footer">© 2026 忙鱼 · 校园闲置交易平台</div>
    </div>

    <div class="form-panel">
      <div class="login-card">
        <div class="card-head">
          <h2>欢迎回来</h2>
          <p>登录你的账号，继续探索好物</p>
        </div>
        <el-form :model="form" @keyup.enter="handleLogin" class="login-form">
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
            <el-button type="primary" class="login-btn" size="large" :loading="loading" @click="handleLogin">
              登 录
            </el-button>
          </el-form-item>
        </el-form>
        <div class="tip">
          <el-icon><InfoFilled /></el-icon>
          测试账号：xiaoming / 123456
        </div>
                <div class="register-link">
          还没有账号？<el-button type="primary" link @click="$router.push('/register')">立即注册</el-button>
        </div>

      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Shop, User, Lock, Goods, ChatDotRound, Document, InfoFilled } from '@element-plus/icons-vue'
import request from '../../utils/request'

const router = useRouter()
const loading = ref(false)
const form = reactive({
  username: '',
  password: ''
})

const handleLogin = async () => {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const res = await request.post('/user/login', {
      username: form.username,
      password: form.password
    })
    if (res.code === 200) {
      localStorage.setItem('userId', res.userId)
      localStorage.setItem('username', form.username)
      localStorage.setItem('role', res.role || 'USER')
      if (res.token) localStorage.setItem('authToken', res.token)
      ElMessage.success('登录成功')
      router.push('/home')
    } else {
      ElMessage.error(res.message || '用户名或密码错误')
    }
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  display: flex;
  min-height: 100vh;
  background: #fff;
}

.brand-panel {
  position: relative;
  flex: 1;
  min-height: 100vh;
  overflow: hidden;
  background: linear-gradient(135deg, #ffc107 0%, #f5b300 100%);
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 60px;
  color: #000;
}
/* 品牌区文字改黑：噪点圆形装饰保持原样，文字用不透明黑保证清晰 */
.brand-panel .brand-content h1,
.brand-panel .brand-en,
.brand-panel .brand-desc,
.brand-panel .brand-footer,
.brand-panel .feature { color: #000; opacity: 1; }
.decor { position: absolute; border-radius: 50%; background: rgba(255,255,255,0.08); }
.decor-1 { width: 360px; height: 360px; top: -120px; right: -100px; }
.decor-2 { width: 240px; height: 240px; bottom: -80px; left: -60px; background: rgba(255,255,255,0.06); }
.decor-3 { width: 120px; height: 120px; top: 45%; right: 12%; background: rgba(255,255,255,0.05); }
.brand-content { position: relative; z-index: 1; max-width: 480px; }
.brand-logo {
  width: 60px; height: 60px; border-radius: 16px;
  background: rgba(255,255,255,0.18);
  display: flex; align-items: center; justify-content: center;
  margin-bottom: 28px;
  backdrop-filter: blur(4px);
}
.brand-content h1 { font-size: 38px; margin: 0 0 8px; font-weight: 600; letter-spacing: 2px; }
.brand-en { font-size: 14px; opacity: .75; margin: 0 0 32px; letter-spacing: 1px; }
.brand-desc { font-size: 16px; line-height: 2; opacity: .9; margin: 0 0 40px; }
.brand-features { display: flex; gap: 14px; flex-wrap: wrap; }
.feature {
  display: flex; align-items: center; gap: 8px;
  background: rgba(255,255,255,0.14);
  padding: 10px 16px; border-radius: 10px;
  font-size: 14px;
  backdrop-filter: blur(4px);
}
.brand-footer { position: relative; z-index: 1; margin-top: auto; font-size: 12px; opacity: .6; }

.form-panel {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px;
  background: #fffdf7;
}
.login-card {
  width: 100%;
  max-width: 400px;
  padding: 12px 8px;
}
.card-head { margin-bottom: 32px; }
.card-head h2 { font-size: 28px; margin: 0 0 8px; color: #1e293b; font-weight: 600; }
.card-head p { color: #94a3b8; margin: 0; font-size: 14px; }
.login-form .el-form-item { margin-bottom: 22px; }
.login-btn {
  width: 100%;
  height: 46px;
  font-size: 16px;
  letter-spacing: 4px;
  border-radius: 10px;
  background: linear-gradient(135deg, #ffc107 0%, #f5b300 100%);
  border: none;
}
.tip {
  margin-top: 24px;
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
}

@media (max-width: 900px) {
  .brand-panel { display: none; }
  .form-panel { flex: 1; }
}
.register-link {
  margin-top: 12px;
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
}

</style>
