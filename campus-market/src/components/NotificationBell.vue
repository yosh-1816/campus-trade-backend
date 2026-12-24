<template>
  <el-popover placement="bottom-end" :width="360" trigger="click" v-model:visible="visible">
    <template #reference>
      <div class="bell-wrap">
        <el-badge :value="unreadCount" :hidden="unreadCount === 0" :max="99">
          <el-button class="bell-btn" circle>
            <el-icon :size="18"><Bell /></el-icon>
          </el-button>
        </el-badge>
      </div>
    </template>

    <div class="panel">
      <div class="panel-head">
        <span class="panel-title">消息通知</span>
        <el-button v-if="unreadCount > 0" link type="primary" size="small" @click="markAllRead">全部已读</el-button>
      </div>
      <div class="panel-body" v-loading="loading">
        <div v-if="list.length === 0" class="empty">暂无通知</div>
        <div
          v-for="n in list"
          :key="n.id"
          class="notify-item"
          :class="{ unread: !n.read }"
          @click="openNotify(n)"
        >
          <div class="notify-icon" :class="n.type.toLowerCase()">
            <el-icon :size="16">
              <ShoppingCart v-if="n.type === 'ORDER'" />
              <ChatDotRound v-else-if="n.type === 'MESSAGE'" />
              <Bell v-else-if="n.type === 'AUDIT'" />
              <ChatLineRound v-else />
            </el-icon>
          </div>
          <div class="notify-main">
            <div class="notify-top">
              <span class="notify-title">{{ n.title }}</span>
              <span class="notify-time">{{ timeText(n.createTime) }}</span>
            </div>
            <div class="notify-content">{{ n.content }}</div>
          </div>
          <span v-if="!n.read" class="dot"></span>
        </div>
      </div>
    </div>
  </el-popover>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElNotification } from 'element-plus'
import { Bell, ShoppingCart, ChatDotRound, ChatLineRound } from '@element-plus/icons-vue'
import request from '../utils/request'

const router = useRouter()
const userId = Number(localStorage.getItem('userId'))
const list = ref([])
const unreadCount = ref(0)
const visible = ref(false)
const loading = ref(false)
let timer = null
let knownIds = null   // 已见过的通知ID集合，用于识别新通知弹窗

const typeIcon = { ORDER: '🧾', PAY: '💰', MESSAGE: '💬', REPLY: '↩️', AUDIT: '✅', SYSTEM: '🔔' }

const load = async (popup = false) => {
  if (!userId) return
  try {
    const data = await request.get(`/notification/${userId}`)
    list.value = Array.isArray(data) ? data : []
    unreadCount.value = list.value.filter(n => !n.read).length

    // 新通知弹窗：只在非首次、且是新出现的通知时弹
    if (popup && knownIds !== null) {
      const fresh = list.value.filter(n => !knownIds.has(n.id))
      fresh.slice(0, 3).forEach(n => {
        ElNotification({
          title: (typeIcon[n.type] || '🔔') + ' ' + n.title,
          message: n.content,
          type: 'info',
          duration: 4500,
          position: 'bottom-right'
        })
      })
    }
    knownIds = new Set(list.value.map(n => n.id))
  } catch (e) {
    // 静默失败，不影响主界面
  }
}

const markAllRead = async () => {
  await request.post(`/notification/read-all/${userId}`)
  list.value.forEach(n => { n.read = true })
  unreadCount.value = 0
}

const openNotify = async (n) => {
  if (!n.read) {
    await request.patch(`/notification/${n.id}/read`)
    n.read = true
    unreadCount.value = Math.max(0, unreadCount.value - 1)
  }
  visible.value = false
  // 按类型跳转到对应页面
  const pathMap = { ORDER: '/order', PAY: '/order', MESSAGE: '/message', REPLY: '/message', AUDIT: '/goods' }
  router.push(pathMap[n.type] || '/home')
}

const timeText = (t) => {
  if (!t) return ''
  const d = new Date(t)
  const diff = (Date.now() - d.getTime()) / 1000
  if (diff < 60) return '刚刚'
  if (diff < 3600) return Math.floor(diff / 60) + '分钟前'
  if (diff < 86400) return Math.floor(diff / 3600) + '小时前'
  return `${d.getMonth() + 1}-${d.getDate()}`
}

onMounted(() => {
  load(false)              // 首次加载不弹窗
  timer = setInterval(() => load(true), 15000)   // 每15秒轮询，有新通知弹窗
})
onUnmounted(() => { if (timer) clearInterval(timer) })
</script>

<style scoped>
.bell-wrap { display: flex; align-items: center; }
.bell-btn { color: #64748b; border: none; background: #fffdf5; }
.bell-btn:hover { color: #ffc107; background: #fff6db; }
.panel-head { display: flex; align-items: center; justify-content: space-between; padding: 2px 4px 10px; border-bottom: 1px solid #fff6e0; }
.panel-title { font-size: 15px; font-weight: 600; color: #1e293b; }
.panel-body { max-height: 380px; overflow-y: auto; margin: 0 -12px; }
.empty { text-align: center; color: #94a3b8; padding: 30px 0; font-size: 13px; }
.notify-item { display: flex; gap: 10px; padding: 10px 12px; cursor: pointer; border-bottom: 1px solid #fffdf5; position: relative; transition: background .15s; }
.notify-item:hover { background: #fffef9; }
.notify-item.unread { background: #fffdf7; }
.notify-icon { width: 32px; height: 32px; border-radius: 8px; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.notify-icon.order { background: #fff6db; color: #e5a800; }
.notify-icon.message { background: #fff3c4; color: #e5a800; }
.notify-icon.reply { background: #dcfce7; color: #16a34a; }
.notify-icon.audit { background: #dcfce7; color: #16a34a; }
.notify-icon.system { background: #fef2f2; color: #dc2626; }
.notify-icon.pay { background: #fff6db; color: #e5a800; }
.notify-main { flex: 1; min-width: 0; }
.notify-top { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.notify-title { font-size: 13px; font-weight: 600; color: #1e293b; }
.notify-time { font-size: 11px; color: #94a3b8; flex-shrink: 0; }
.notify-content { font-size: 12px; color: #64748b; margin-top: 3px; line-height: 1.4; overflow: hidden; text-overflow: ellipsis; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; }
.dot { position: absolute; right: 8px; top: 50%; width: 6px; height: 6px; border-radius: 50%; background: #ef4444; transform: translateY(-50%); }
</style>
