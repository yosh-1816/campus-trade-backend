<template>
  <div class="home">
    <div class="welcome-banner">
      <div class="banner-decor decor-a"></div>
      <div class="banner-decor decor-b"></div>
      <div class="banner-content">
        <div>
          <h1>你好，{{ username }}</h1>
          <p>欢迎回到忙鱼，今天也来发现好物吧</p>
        </div>
        <div class="banner-date">{{ today }}</div>
      </div>
    </div>

    <el-row :gutter="20" class="stat-row">
      <el-col :span="6" v-for="s in stats" :key="s.label">
        <div class="stat-card" :style="{ '--stat-color': s.color, '--stat-bg': s.bg }">
          <div class="stat-icon"><el-icon :size="26"><component :is="s.icon" /></el-icon></div>
          <div class="stat-info">
            <div class="stat-label">{{ s.label }}</div>
            <div class="stat-value">{{ s.value }}</div>
          </div>
          <div class="stat-ring"></div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top:20px">
      <el-col :span="16">
        <el-card class="panel-card">
          <template #header>
            <div class="card-header">
              <div class="header-title"><span class="title-bar"></span>最新上架商品</div>
              <el-button type="primary" link @click="$router.push('/goods')">查看全部 →</el-button>
            </div>
          </template>
          <div v-if="latestGoods.length" class="goods-grid">
            <div class="goods-item" v-for="g in latestGoods" :key="g.id">
                           <div class="goods-thumb">
                <SafeImage :src="g.imageUrl" :preview="false" fit="cover" width="100%" height="100%" radius="8px" />
              </div>
              <div class="goods-info">
                <div class="goods-title">{{ g.title }}</div>
                <div class="goods-meta">
                  <span class="goods-price">¥{{ g.price }}</span>
                  <el-tag size="small" effect="plain">{{ g.category || '其他' }}</el-tag>
                </div>
              </div>
            </div>
          </div>
          <el-empty v-else description="暂无商品，去商品管理发布一个吧" :image-size="80" />
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card class="panel-card quick-card">
          <template #header>
            <div class="header-title"><span class="title-bar"></span>快捷入口</div>
          </template>
          <div class="quick-list">
            <div class="quick-item" v-for="q in visibleQuickLinks" :key="q.label" @click="$router.push(q.path)">
              <div class="quick-icon" :style="{ background: q.bg, color: q.color }">
                <el-icon :size="20"><component :is="q.icon" /></el-icon>
              </div>
              <div class="quick-text">
                <strong>{{ q.label }}</strong>
                <span>{{ q.desc }}</span>
              </div>
              <el-icon class="quick-arrow"><ArrowRight /></el-icon>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>
    <Charts />
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import Charts from '../../components/Charts.vue'
import SafeImage from '../../components/SafeImage.vue'
import {
  Goods, Document, ChatDotRound, User, ArrowRight,
  Plus, List, Setting
} from '@element-plus/icons-vue'
import request from '../../utils/request'

const username = localStorage.getItem('username') || '同学'
const isAdmin = (localStorage.getItem('role') || 'USER') === 'ADMIN'
const goodsCount = ref(0)
const orderCount = ref(0)
const messageCount = ref(0)
const userCount = ref(0)
const latestGoods = ref([])

// 商品图片兜底已统一交给 SafeImage 组件处理（多图切换 + 失败占位图）

const today = computed(() => {
  const d = new Date()
  const week = ['星期日','星期一','星期二','星期三','星期四','星期五','星期六']
  return `${d.getFullYear()}年${d.getMonth()+1}月${d.getDate()}日 ${week[d.getDay()]}`
})

const stats = computed(() => [
  { label: '商品总数', value: goodsCount.value, icon: Goods, color: '#ffc107', bg: '#fffae8' },
  { label: '订单总数', value: orderCount.value, icon: Document, color: '#f5b400', bg: '#fff8e1' },
  { label: '留言总数', value: messageCount.value, icon: ChatDotRound, color: '#ffbf2f', bg: '#fff9e6' },
  { label: '用户总数', value: userCount.value, icon: User, color: '#e5a800', bg: '#fff6db' }
])

const quickLinks = [
  { label: '发布商品', desc: '上架闲置好物', path: '/goods', icon: Plus, bg: '#fffae8', color: '#ffc107' },
  { label: '订单管理', desc: '跟踪交易状态', path: '/order', icon: List, bg: '#fff8e1', color: '#f5b400' },
  { label: '留言咨询', desc: '回复买家提问', path: '/message', icon: ChatDotRound, bg: '#fff9e6', color: '#ffbf2f' },
  { label: '系统设置', desc: '查看操作日志', path: '/system', icon: Setting, bg: '#fff6db', color: '#e5a800', adminOnly: true }
]

// 系统设置仅管理员可见，与普通用户导航菜单保持一致
const visibleQuickLinks = computed(() => quickLinks.filter(q => !q.adminOnly || isAdmin))

onMounted(async () => {
  try {
    // 身份参数必须带 userName，否则后端的「ID + 用户名」双重校验会过滤掉全部订单/留言
    const userScope = {
      userId: Number(localStorage.getItem('userId')),
      userName: localStorage.getItem('username') || '',
      role: localStorage.getItem('role') || 'USER'
    }
    const [goods, orders, messages, userCountRes] = await Promise.all([
      request.get('/goods'),
      request.get('/order', { params: userScope }),
      request.get('/message', { params: userScope }),
      request.get('/user/count')
    ])
    // 首页只展示审核通过的在售商品
    const publicGoods = goods.filter(g => g.status === '在售')
    goodsCount.value = publicGoods.length
    orderCount.value = orders.length
    messageCount.value = messages.length
    userCount.value = userCountRes.count || 0
    latestGoods.value = publicGoods.slice(0, 4)
  } catch (error) {
    console.error(error)
  }
})
</script>

<style scoped>
.welcome-banner {
  position: relative;
  overflow: hidden;
  border-radius: 16px;
  padding: 28px 32px;
  margin-bottom: 20px;
  background: linear-gradient(120deg, #ffc107 0%, #f5b300 100%);
  color: #fff;
}
.banner-decor { position: absolute; border-radius: 50%; background: rgba(255,255,255,0.1); }
.decor-a { width: 220px; height: 220px; right: 60px; top: -90px; }
.decor-b { width: 140px; height: 140px; right: 200px; bottom: -80px; background: rgba(255,255,255,0.06); }
.banner-content { position: relative; z-index: 1; display: flex; justify-content: space-between; align-items: center; }
.banner-content h1 { font-size: 24px; margin: 0 0 8px; font-weight: 600; }
.banner-content p { margin: 0; font-size: 14px; opacity: .85; }
.banner-date { font-size: 13px; opacity: .85; padding: 10px 18px; background: rgba(255,255,255,0.15); border-radius: 20px; }

.stat-card {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  gap: 16px;
  background: #fff;
  border-radius: 14px;
  padding: 22px;
  box-shadow: 0 2px 16px rgba(17,24,39,0.05);
  transition: transform .25s ease, box-shadow .25s ease;
}
.stat-card:hover { transform: translateY(-4px); box-shadow: 0 8px 24px rgba(17,24,39,0.1); }
.stat-icon {
  width: 58px; height: 58px; border-radius: 14px;
  background: var(--stat-bg); color: var(--stat-color);
  display: flex; align-items: center; justify-content: center;
  flex-shrink: 0;
}
.stat-info { position: relative; z-index: 1; }
.stat-label { color: #94a3b8; font-size: 13px; }
.stat-value { font-size: 30px; font-weight: 700; color: #1e293b; margin-top: 2px; line-height: 1.2; }
.stat-ring {
  position: absolute; right: -30px; bottom: -40px;
  width: 110px; height: 110px; border-radius: 50%;
  border: 18px solid var(--stat-bg); opacity: .6;
}

.panel-card { border-radius: 14px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.header-title { display: flex; align-items: center; gap: 8px; font-weight: 600; color: #1e293b; }
.title-bar { width: 4px; height: 16px; border-radius: 2px; background: linear-gradient(180deg, #ffc107, #f5b300); }

.goods-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 14px; }
.goods-item {
  display: flex; align-items: center; gap: 12px;
  padding: 12px; border: 1px solid #fff6e0; border-radius: 10px;
  transition: border-color .2s, box-shadow .2s;
}
.goods-item:hover { border-color: #ffe082; box-shadow: 0 4px 14px rgba(255,193,7,0.12); }
.goods-thumb {
  width: 52px; height: 52px; border-radius: 8px; flex-shrink: 0;
  background: linear-gradient(135deg, #fffae8, #fff3d1);
  color: #ffcf4f; display: flex; align-items: center; justify-content: center;
}
.goods-info { min-width: 0; flex: 1; }
.goods-title { font-size: 13px; color: #334155; font-weight: 500; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.goods-meta { display: flex; align-items: center; gap: 10px; margin-top: 6px; }
.goods-price { color: #ef4444; font-weight: 600; font-size: 14px; }

.quick-list { display: flex; flex-direction: column; gap: 6px; }
.quick-item {
  display: flex; align-items: center; gap: 12px;
  padding: 12px 10px; border-radius: 10px; cursor: pointer;
  transition: background .2s;
}
.quick-item:hover { background: #fffdf5; }
.quick-icon { width: 42px; height: 42px; border-radius: 10px; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.quick-text { display: flex; flex-direction: column; gap: 2px; flex: 1; }
.quick-text strong { font-size: 13px; color: #334155; font-weight: 500; }
.quick-text span { font-size: 11px; color: #94a3b8; }
.quick-arrow { color: #cbd5e1; }
</style>
