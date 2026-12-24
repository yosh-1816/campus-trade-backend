<template>
  <el-container class="layout">
    <el-aside width="230px" class="aside">
      <div class="logo">
        <div class="logo-icon"><el-icon :size="22"><Shop /></el-icon></div>
        <div class="logo-text">
          <strong>忙鱼</strong>
          <span>Mangyu</span>
        </div>
      </div>
      <div class="menu-label">导航菜单</div>
      <el-menu
        :default-active="route.path"
        router
        background-color="transparent"
        text-color="#c7d0e0"
        active-text-color="#ffffff"
      >
        <el-menu-item index="/home">
          <el-icon><DataBoard /></el-icon>
          <span>首页概览</span>
        </el-menu-item>
        <el-menu-item index="/goods">
          <el-icon><Goods /></el-icon>
          <span>商品管理</span>
        </el-menu-item>
        <el-menu-item index="/order">
          <el-icon><Document /></el-icon>
          <span>订单管理</span>
        </el-menu-item>
        <el-menu-item index="/message">
          <el-icon><ChatDotRound /></el-icon>
          <span>留言咨询</span>
        </el-menu-item>
        <el-menu-item index="/favorite">
          <el-icon><Star /></el-icon>
          <span>我的收藏</span>
        </el-menu-item>
        <el-menu-item v-if="isAdmin" index="/report">
          <el-icon><Warning /></el-icon>
          <span>举报管理</span>
        </el-menu-item>
        <el-menu-item v-if="isAdmin" index="/user">
          <el-icon><User /></el-icon>
          <span>用户管理</span>
        </el-menu-item>
        <el-menu-item v-if="isAdmin" index="/system">
          <el-icon><Setting /></el-icon>
          <span>系统设置</span>
        </el-menu-item>
      </el-menu>
      <div class="aside-footer">
        <div class="online-dot"></div>
        系统运行正常
      </div>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-left">
          <el-icon class="breadcrumb-icon"><DataBoard /></el-icon>
          <span class="breadcrumb">{{ titleMap[route.path] || '首页概览' }}</span>
        </div>
        <div class="header-right">
          <NotificationBell v-if="userId" />
          <div class="user-info">
            <div class="avatar">{{ (username || '游').charAt(0).toUpperCase() }}</div>
            <div class="user-meta">
              <span class="user-name">{{ username || '未登录' }}</span>
              <div class="user-badges">
                <el-tag size="small" class="role-tag" effect="plain" :type="isAdmin ? 'danger' : 'info'">{{ isAdmin ? '管理员' : '普通用户' }}</el-tag>
                <el-tooltip content="我的信用分（交易完成后由对方评价累计）" placement="bottom">
                  <el-tag size="small" class="credit-tag" effect="plain" :type="creditColor(myCredit)">★ {{ myCredit.toFixed(1) }}</el-tag>
                </el-tooltip>
              </div>
            </div>
          </div>
          <el-divider direction="vertical" />
          <el-tooltip content="退出登录" placement="bottom">
            <el-button class="logout-btn" circle @click="logout">
              <el-icon><SwitchButton /></el-icon>
            </el-button>
          </el-tooltip>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Shop, DataBoard, Goods, Document, ChatDotRound, User, Setting, SwitchButton, Star, Warning
} from '@element-plus/icons-vue'
import NotificationBell from '../components/NotificationBell.vue'
import { creditOf, creditColor, fetchCredit, DEFAULT_CREDIT } from '../utils/credit'
import request from '../utils/request'

const route = useRoute()
const router = useRouter()
const userId = localStorage.getItem('userId')
const username = localStorage.getItem('username')
const role = localStorage.getItem('role') || 'USER'
const isAdmin = role === 'ADMIN'

// 我的信用分：登录时后端也返回了 creditScore，这里再按 id 查一次保证最新
const myCredit = ref(DEFAULT_CREDIT)
onMounted(async () => {
  const uid = localStorage.getItem('userId')
  if (uid) {
    await fetchCredit(Number(uid))
    myCredit.value = creditOf(Number(uid))
  }
})

const titleMap = {
  '/home': '首页概览',
  '/goods': '商品管理',
  '/order': '订单管理',
  '/message': '留言咨询',
  '/user': '用户管理',
  '/system': '系统设置',
  '/favorite': '我的收藏',
  '/report': '举报管理',
}

const logout = async () => {
  try {
    await request.post('/user/logout')
  } catch (e) {
    // 退出登录即使后端请求失败，也要清掉本地身份
  }
  localStorage.clear()
  router.push('/login')
}
</script>

<style scoped>
.layout { min-height: 100vh; }
.aside {
  background: linear-gradient(180deg, #7a5000 0%, #4a2f00 100%);
  display: flex;
  flex-direction: column;
  position: relative;
}
.logo {
  height: 72px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 20px;
  border-bottom: 1px solid rgba(255,255,255,0.08);
}
.logo-icon {
  width: 38px; height: 38px; border-radius: 10px;
  background: linear-gradient(135deg, #ffc107 0%, #f5b300 100%);
  display: flex; align-items: center; justify-content: center;
  color: #fff;
  flex-shrink: 0;
}
.logo-text { display: flex; flex-direction: column; line-height: 1.3; }
.logo-text strong { color: #fff; font-size: 15px; font-weight: 600; }
.logo-text span { color: rgba(255,255,255,0.45); font-size: 10px; letter-spacing: 1px; }
.menu-label {
  color: rgba(255,255,255,0.35);
  font-size: 11px;
  padding: 22px 24px 8px;
  letter-spacing: 2px;
}
.el-menu { border-right: none; background: transparent; }
.el-menu :deep(.el-menu-item) { height: 48px; margin: 3px 10px; border-radius: 8px; }
.el-menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(135deg, #ffc107 0%, #f5b300 100%) !important;
  box-shadow: 0 4px 12px rgba(245,166,35,0.35);
}
.aside-footer {
  margin-top: auto;
  padding: 18px 24px;
  color: rgba(255,255,255,0.4);
  font-size: 12px;
  display: flex;
  align-items: center;
  gap: 8px;
  border-top: 1px solid rgba(255,255,255,0.08);
}
.online-dot { width: 7px; height: 7px; border-radius: 50%; background: #52d6a0; box-shadow: 0 0 8px #52d6a0; }

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #fff6e0;
  height: 72px;
}
.header-left { display: flex; align-items: center; gap: 10px; }
.breadcrumb-icon { color: #ffc107; font-size: 18px; }
.breadcrumb { font-size: 17px; color: #1e293b; font-weight: 600; }
.header-right { display: flex; align-items: center; gap: 12px; }
.user-info { display: flex; align-items: center; gap: 10px; }
.avatar {
  width: 38px; height: 38px; border-radius: 50%;
  background: linear-gradient(135deg, #ffc107 0%, #f5b300 100%);
  color: #fff; display: flex; align-items: center; justify-content: center;
  font-size: 16px; font-weight: 600;
}
.user-meta { display: flex; flex-direction: column; gap: 2px; }
.user-name { color: #334155; font-size: 13px; font-weight: 500; }
.user-badges { display: flex; align-items: center; gap: 2px; }
.role-tag { --el-tag-font-size: 10px; transform: scale(.9); transform-origin: left; }
.credit-tag { --el-tag-font-size: 10px; transform: scale(.9); transform-origin: left; }
.logout-btn { color: #94a3b8; }
.logout-btn:hover { color: #ffc107; background: #fffaee; }
.main { background: #fffdf5; padding: 24px; }
</style>
