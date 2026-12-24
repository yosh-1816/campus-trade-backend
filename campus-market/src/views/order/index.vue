<template>
  <div>
    <el-card>
      <template #header>
        <div style="display:flex;justify-content:space-between;align-items:center">
          <span style="font-weight:600">订单管理</span>
          <div style="display:flex;gap:8px;align-items:center">
            <el-select v-model="statusFilter" placeholder="按状态筛选" clearable style="width:180px">
              <el-option v-for="s in statuses" :key="s" :label="s" :value="s" />
            </el-select>
            <el-checkbox v-if="isAdmin" v-model="abnormalOnly" style="margin-left:4px">仅看自买订单</el-checkbox>
            <el-button type="primary" plain @click="loadOrders">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="filteredOrders" style="width:100%" v-loading="loading">
        <el-table-column prop="id" label="订单号" width="90" />
        <el-table-column prop="goodsTitle" label="商品" />
        <el-table-column prop="price" label="价格" width="100" />
        <el-table-column label="买家" width="120">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openUserReviews(row.buyerId, row.buyerName)">{{ row.buyerName || '未知' }}</el-link>
          </template>
        </el-table-column>
        <el-table-column label="卖家" width="120">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openUserReviews(row.sellerId, row.sellerName)">{{ row.sellerName || '未知' }}</el-link>
          </template>
        </el-table-column>
        <el-table-column label="对方信用分" width="120">
          <template #default="{ row }">
            <el-tag :type="creditColor(creditOf(partnerId(row)))" size="small">
              ★ {{ creditOf(partnerId(row)).toFixed(1) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="tagType(row.status)">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="下单时间" width="170" />
        <el-table-column label="支付信息" min-width="180">
          <template #default="{ row }">
            <template v-if="row.payNo">
              <div style="font-size:12px;color:#606266">{{ row.payMethod }} · ¥{{ row.price }}</div>
              <div style="font-size:12px;color:#909399">{{ row.payNo }}</div>
              <div v-if="row.payTime" style="font-size:12px;color:#909399">{{ String(row.payTime).replace('T',' ').slice(0,16) }}</div>
            </template>
            <span v-else style="color:#cbd5e1">—</span>
          </template>
        </el-table-column>
        <el-table-column label="退款信息" min-width="180">
          <template #default="{ row }">
            <template v-if="row.refundReason">
              <div style="font-size:12px;color:#606266">原因：{{ row.refundReason }}</div>
              <div v-if="row.handleResult" style="font-size:12px;color:#909399">审核：{{ row.handleResult }}</div>
            </template>
            <span v-else style="color:#cbd5e1">—</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="360">
          <template #default="{ row }">
            <el-button v-if="row.status === '待付款' && asBuyer(row)" type="warning" link size="small" @click="openPay(row)">去支付</el-button>
            <!-- 发货：仅卖家，已付款 → 待收货 -->
            <el-button v-if="row.status === '已付款' && asSeller(row)" type="primary" link size="small" @click="changeStatus(row, '待收货', '发货')">发货</el-button>
            <!-- 确认收货：仅买家，待收货 → 已完成 -->
            <el-button v-if="row.status === '待收货' && asBuyer(row)" type="success" link size="small" @click="changeStatus(row, '已完成', '确认收货')">确认收货</el-button>
            <el-button v-if="row.status === '已完成'" type="success" link size="small" @click="openReview(row)">评价</el-button>
            <!-- 申请退款：仅买家 -->
            <el-button v-if="['已付款','待收货','已完成'].includes(row.status) && asBuyer(row)" type="warning" link size="small" @click="openRefund(row)">申请退款</el-button>
            <!-- 审核退款：仅卖家 -->
            <template v-if="row.status === '待退款' && asSeller(row)">
              <el-button type="success" link size="small" @click="openAudit(row, true)">同意</el-button>
              <el-button type="danger" link size="small" @click="openAudit(row, false)">拒绝</el-button>
            </template>
            <el-button type="danger" link size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>

      </el-table>
    </el-card>
        <el-dialog v-model="refundVisible" title="申请退款" width="460px">
      <el-form :model="refundForm" label-width="80px">
        <el-form-item label="订单号">{{ refundForm.id }}</el-form-item>
        <el-form-item label="商品">{{ refundForm.goodsTitle }}</el-form-item>
        <el-form-item label="退款原因">
          <el-input v-model="refundForm.reason" type="textarea" :rows="3" placeholder="请填写退款原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="refundVisible = false">取消</el-button>
        <el-button type="primary" @click="submitRefund">提交申请</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="auditVisible" :title="auditApprove ? '同意退款' : '拒绝退款'" width="460px">
      <el-form :model="auditForm" label-width="80px">
        <el-form-item label="审核说明">
          <el-input v-model="auditForm.handleResult" type="textarea" :rows="3" placeholder="可填写审核说明（选填）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button :type="auditApprove ? 'success' : 'danger'" @click="confirmAudit">确定</el-button>
      </template>
    </el-dialog>

    <!-- 模拟收银台 -->
    <el-dialog v-model="payVisible" title="模拟收银台" width="460px">
      <div class="pay-box">
        <div class="pay-goods">{{ payForm.goodsTitle }}</div>
        <div class="pay-amount">¥{{ payForm.price }}</div>
        <el-radio-group v-model="payForm.method" class="pay-methods">
          <el-radio-button value="微信支付">微信支付</el-radio-button>
          <el-radio-button value="支付宝">支付宝</el-radio-button>
          <el-radio-button value="校园卡">校园卡</el-radio-button>
        </el-radio-group>
        <div class="pay-qr"><span>忙鱼<br/>模拟支付</span></div>
        <div class="pay-tip">本页面为模拟支付环境，不会真实扣款；确认后订单将自动变为「已付款」</div>
      </div>
      <template #footer>
        <el-button @click="payVisible = false">取消</el-button>
        <el-button type="primary" :loading="paying" @click="confirmPay">我已完成支付（模拟）</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="reviewVisible" title="交易评价" width="480px">
      <el-form :model="reviewForm" label-width="90px">
        <el-form-item label="商品">{{ reviewForm.goodsTitle }}</el-form-item>
        <el-form-item label="评价对象">{{ reviewForm.toUserName }}</el-form-item>
        <el-form-item label="评分">
          <el-rate v-model="reviewForm.rating" :colors="['#99A9BF', '#FFD54F', '#FFC107']" show-text />
        </el-form-item>
        <el-form-item label="评价内容">
          <el-input v-model="reviewForm.comment" type="textarea" :rows="3" placeholder="说说你的交易体验" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReview">提交评价</el-button>
      </template>
    </el-dialog>

    <ReviewDialog v-model="reviewDialogVisible" :user-id="reviewUserId" :user-name="reviewUserName" :credit-score="reviewCreditScore" />

  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../utils/request'
import { creditOf, creditColor, fetchCredits, clearCreditCache } from '../../utils/credit'
import ReviewDialog from '../../components/ReviewDialog.vue'

const currentUserId = Number(localStorage.getItem('userId'))
const currentUserName = localStorage.getItem('username') || ''
const currentRole = localStorage.getItem('role') || 'USER'
const isAdmin = currentRole === 'ADMIN'
// 订单查询范围：管理员全部，普通用户仅自己。带 userName 做双重校验，防止 userId 被复用后串单
const orderScope = { userId: currentUserId, userName: currentUserName, role: currentRole }
const route = useRoute()
const router = useRouter()

// 判断当前用户在这笔订单里的身份（ID + 用户名双重校验，防止 userId 复用串单）
const asBuyer = (row) => row.buyerId === currentUserId
  && (!row.buyerName || row.buyerName === currentUserName)
const asSeller = (row) => row.sellerId === currentUserId
  && (!row.sellerName || row.sellerName === currentUserName)
// 交易对方：当前用户是买家就取卖家，是卖家就取买家
const partnerId = (row) => asBuyer(row) ? row.sellerId : row.buyerId

const reviewDialogVisible = ref(false)
const reviewUserId = ref(null)
const reviewUserName = ref('')
const reviewCreditScore = ref(null)

// 点击买家/卖家名称查看其收到的评价
const openUserReviews = (userId, userName) => {
  reviewUserId.value = userId
  reviewUserName.value = userName || '未知'
  reviewCreditScore.value = creditOf(userId)
  reviewDialogVisible.value = true
}

const orders = ref([])
const loading = ref(false)
const statusFilter = ref('')
const abnormalOnly = ref(false)   // 管理员：仅看自买异常订单
const statuses = ['待付款', '已付款', '待收货', '已完成', '已取消', '待退款', '已退款']

// 自买订单：买家与卖家为同一人（ID 相同，昵称一致或任一为空兼容老数据）
const isSelfBuy = (o) => o.buyerId === o.sellerId &&
  (!o.buyerName || !o.sellerName || o.buyerName === o.sellerName)

const filteredOrders = computed(() =>
  orders.value.filter(o =>
    (!statusFilter.value || o.status === statusFilter.value) &&
    (!abnormalOnly.value || isSelfBuy(o))
  )
)
const tagType = (status) => ({
  '待付款': 'warning', '已付款': 'primary', '待收货': 'info',
  '已完成': 'success', '已取消': 'info',
  '待退款': 'warning', '已退款': 'danger'
}[status] || 'info')

let orderRetryTimer = null
const stopRetry = () => {
  if (orderRetryTimer) { clearInterval(orderRetryTimer); orderRetryTimer = null }
}
const startRetry = () => {
  stopRetry()
  orderRetryTimer = setInterval(async () => {
    try {
      const list = await request.get('/order', { params: orderScope })
      if (Array.isArray(list) && list.length > 0) {
        orders.value = list
        await fetchCredits(list.map(partnerId))
        stopRetry()
      }
    } catch (e) { /* 静默重试 */ }
  }, 2000)
}

const loadOrders = async () => {
  loading.value = true
  try {
    const list = await request.get('/order', { params: orderScope })
    orders.value = Array.isArray(list) ? list : []
    await fetchCredits(orders.value.map(partnerId))
    if (orders.value.length > 0) {
      stopRetry()
    } else {
      startRetry()
    }
  } catch (e) {
    ElMessage.error('订单加载失败，正在自动重试')
    startRetry()
  } finally {
    loading.value = false
  }
}

// 发货/确认收货：带动作名，后端按角色校验
const changeStatus = async (row, target, label) => {
  const res = await request.patch(`/order/${row.id}/status`, null, {
    params: { status: target, ...orderScope }
  })
  if (res && res.code !== 200) {
    ElMessage.error(res.message || `${label}失败`)
    return
  }
  ElMessage.success(`${label}成功`)
  loadOrders()
}


const remove = async (row) => {
  await ElMessageBox.confirm('确定删除该订单？', '提示', { type: 'warning' })
  await request.delete(`/order/${row.id}`, { params: orderScope })
  ElMessage.success('删除成功')
  loadOrders()
}

const refundVisible = ref(false)
const refundForm = ref({ id: null, goodsTitle: '', reason: '' })
const auditVisible = ref(false)
const auditApprove = ref(true)
const auditForm = ref({ id: null, handleResult: '' })

const reviewVisible = ref(false)
const reviewForm = ref({ orderId: null, goodsTitle: '', toUserId: null, toUserName: '', rating: 5, comment: '', type: '' })

const openRefund = (row) => {
  refundForm.value = { id: row.id, goodsTitle: row.goodsTitle, reason: '' }
  refundVisible.value = true
}

const submitRefund = async () => {
  if (!refundForm.value.reason.trim()) {
    ElMessage.warning('请填写退款原因')
    return
  }
  const res = await request.post(`/order/${refundForm.value.id}/refund`, null, {
    params: { reason: refundForm.value.reason, ...orderScope }
  })
  if (res.code === 200) {
    ElMessage.success(res.message)
    refundVisible.value = false
    loadOrders()
  } else {
    ElMessage.error(res.message || '申请失败')
  }
}

const openAudit = (row, approve) => {
  auditForm.value = { id: row.id, handleResult: '' }
  auditApprove.value = approve
  auditVisible.value = true
}

const confirmAudit = async () => {
  const res = await request.post(`/order/${auditForm.value.id}/audit`, null, {
    params: { approve: auditApprove.value, handleResult: auditForm.value.handleResult, ...orderScope }
  })
  if (res.code === 200) {
    ElMessage.success(res.message)
    auditVisible.value = false
    loadOrders()
  } else {
    ElMessage.error(res.message || '审核失败')
  }
}

// ===== 模拟支付 =====
const payVisible = ref(false)
const paying = ref(false)
const payForm = ref({ id: null, goodsTitle: '', price: 0, method: '微信支付' })

const openPay = (row) => {
  payForm.value = { id: row.id, goodsTitle: row.goodsTitle, price: row.price, method: '微信支付' }
  payVisible.value = true
}

const confirmPay = async () => {
  paying.value = true
  try {
    const res = await request.post(`/order/${payForm.value.id}/pay`, null, {
      params: { payMethod: payForm.value.method, buyerId: currentUserId, buyerName: currentUserName }
    })
    if (res && res.code !== 200) {
      ElMessage.error(res.message || '支付失败')
      return
    }
    ElMessage.success(res.message || '支付成功（模拟）')
    payVisible.value = false
    loadOrders()
  } finally {
    paying.value = false
  }
}

// ===== 交易评价 =====
const openReview = async (row) => {
  // 当前用户是买家就评卖家，是卖家就评买家；两者都不是则默认评卖家
  const isBuyer = asBuyer(row)
  const toUserId = isBuyer ? row.sellerId : row.buyerId
  const toUserName = isBuyer ? row.sellerName : row.buyerName
  const type = isBuyer ? 'buyerToSeller' : 'sellerToBuyer'

  // 查是否已评价过
  const check = await request.get('/review/check', { params: { orderId: row.id, fromUserId: currentUserId } })
  if (check.rated) {
    ElMessage.info('你已经评价过这笔订单了')
    return
  }
  reviewForm.value = {
    orderId: row.id, goodsTitle: row.goodsTitle,
    toUserId, toUserName, rating: 5, comment: '', type
  }
  reviewVisible.value = true
}

const submitReview = async () => {
  if (!reviewForm.value.rating) {
    ElMessage.warning('请先打分')
    return
  }
  const res = await request.post('/review', {
    orderId: reviewForm.value.orderId,
    goodsTitle: reviewForm.value.goodsTitle,
    fromUserId: currentUserId,
    fromUserName: currentUserName,
    toUserId: reviewForm.value.toUserId,
    toUserName: reviewForm.value.toUserName,
    rating: reviewForm.value.rating,
    comment: reviewForm.value.comment,
    type: reviewForm.value.type
  })
  if (res.code === 200) {
    ElMessage.success(res.message)
    reviewVisible.value = false
    clearCreditCache()   // 对方信用分变了，清缓存重新查
    loadOrders()
  } else {
    ElMessage.error(res.message || '评价失败')
  }
}

onMounted(async () => {
  await loadOrders()
  // 从收藏页下单后带 pay 参数过来，自动弹出收银台
  const payId = Number(route.query.pay)
  if (payId) {
    const target = orders.value.find(o => o.id === payId && o.status === '待付款')
    if (target) openPay(target)
    router.replace('/order')   // 清掉参数，避免刷新后重复弹窗
  }
})
onUnmounted(stopRetry)
</script>

<style scoped>
.pay-box { text-align: center; padding: 8px 0; }
.pay-goods { font-size: 14px; color: #606266; margin-bottom: 6px; }
.pay-amount { font-size: 34px; font-weight: 700; color: #e5a800; margin-bottom: 18px; }
.pay-methods { margin-bottom: 18px; }
.pay-qr {
  width: 150px; height: 150px; margin: 0 auto 14px;
  border: 1px solid #fff0c2; border-radius: 10px;
  background:
    repeating-linear-gradient(0deg, #3f3f46 0 6px, transparent 6px 12px),
    repeating-linear-gradient(90deg, #3f3f46 0 6px, #fff 6px 12px);
  background-blend-mode: difference;
  display: flex; align-items: center; justify-content: center;
}
.pay-qr span {
  background: #fff; padding: 8px 6px; border-radius: 6px;
  font-size: 13px; line-height: 1.5; color: #92400e;
}
.pay-tip { font-size: 12px; color: #94a3b8; line-height: 1.6; }
</style>
