<template>
  <div>
    <el-card>
      <template #header>
        <div style="display:flex;justify-content:space-between;align-items:center">
          <span style="font-weight:600">商品管理</span>
          <el-button type="primary" @click="openAdd">发布商品</el-button>
        </div>
      </template>

      <el-form :inline="true" style="margin-bottom:16px">
        <el-form-item>
          <el-input v-model="keyword" placeholder="搜索商品名称" clearable style="width:200px" @keyup.enter="loadGoods" />
        </el-form-item>
        <el-form-item>
          <el-select v-model="category" placeholder="全部分类" clearable style="width:160px" @change="loadGoods">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
                <el-form-item>
          <el-select v-model="statusFilter" placeholder="全部状态" clearable style="width:150px" @change="handleSearch">
            <el-option label="在售" value="在售" />
            <el-option label="待审核" value="待审核" />
            <el-option label="审核未通过" value="审核未通过" />
            <el-option label="已下架" value="已下架" />
            <el-option label="已售出" value="已售出" />
            <el-option label="草稿箱" value="草稿" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadGoods">搜索</el-button>
          <el-button @click="resetFilter">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="goods" style="width:100%" v-loading="loading">
        <el-table-column prop="id" label="编号" width="80" />
      <el-table-column label="图片" width="130">
          <template #default="{ row }">
            <div v-if="row.imageUrl" style="display:flex;gap:4px;flex-wrap:wrap">
              <SafeImage
                v-for="(u, i) in row.imageUrl.split(',')" :key="i"
                :src="u" :preview-src-list="row.imageUrl.split(',')" :initial-index="i"
                fit="cover" width="40px" height="40px" radius="6px"
              />
            </div>
            <span v-else style="color:#cbd5e1">无图</span>
          </template>
        </el-table-column>

        <el-table-column prop="title" label="商品名称" />
        <el-table-column prop="category" label="分类" width="120" />
        <el-table-column prop="price" label="价格(元)" width="110">
          <template #default="{ row }">¥{{ row.price }}</template>
        </el-table-column>
        <el-table-column label="卖家" width="120">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openSellerReviews(row)">{{ row.sellerName || '未知' }}</el-link>
          </template>
        </el-table-column>
        <el-table-column label="卖家信用分" width="120">
          <template #default="{ row }">
            <el-tag :type="creditColor(creditOf(row.sellerId))" size="small">
              ★ {{ creditOf(row.sellerId).toFixed(1) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="120">
          <template #default="{ row }">
            <el-tooltip v-if="row.status === '审核未通过' && row.auditReason" :content="'驳回原因：' + row.auditReason" placement="top">
              <el-tag :type="statusTag(row.status)">{{ row.status }}</el-tag>
            </el-tooltip>
            <el-tag v-else :type="statusTag(row.status)">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="发布时间" width="170" />
        <el-table-column label="操作" width="490">
          <template #default="{ row }">
            <el-button v-if="row.status === '在售' && !canManage(row)" type="success" link size="small" @click="buyGoods(row)">下单</el-button>
            <el-button v-if="row.status !== '草稿'" :type="favoriteIds.has(row.id) ? 'warning' : 'info'" link size="small" @click="toggleFavorite(row)">
             {{ favoriteIds.has(row.id) ? '已收藏' : '收藏' }}
            </el-button>
            <el-button type="danger" link size="small" @click="openReport(row)">举报</el-button>
            <template v-if="canManage(row)">
              <el-button type="primary" link size="small" @click="openEdit(row)">编辑</el-button>
              <el-button v-if="row.status === '草稿' || row.status === '审核未通过'" type="success" link size="small" @click="submitDraft(row)">提交审核</el-button>
              <el-button v-if="isAdmin && row.status === '待审核'" type="success" link size="small" @click="auditGoods(row, true)">通过</el-button>
              <el-button v-if="isAdmin && row.status === '待审核'" type="danger" link size="small" @click="auditGoods(row, false)">驳回</el-button>
              <el-button v-if="['在售', '已下架'].includes(row.status)" :type="row.status === '在售' ? 'warning' : 'success'" link size="small" @click="toggleStatus(row)">
                {{ row.status === '在售' ? '下架' : '上架' }}
              </el-button>
              <el-button type="danger" link size="small" @click="remove(row)">删除</el-button>
            </template>
          </template>
        </el-table-column>


      </el-table>
            <div style="display:flex;justify-content:flex-end;margin-top:16px">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[5, 10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          background
          @current-change="loadGoods"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editMode ? '编辑商品' : '发布商品'" width="560px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="商品名称">
          <el-input v-model="form.title" placeholder="请输入商品名称" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.category" placeholder="请选择分类" style="width:100%">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="价格">
          <el-input-number v-model="form.price" :min="0" :precision="2" style="width:100%" />
        </el-form-item>
        <el-form-item label="卖家">
          <el-input v-model="form.sellerName" placeholder="卖家昵称" readonly />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="商品描述" />
        </el-form-item>
        <el-form-item label="商品图片">
          <el-upload
          :action="'/api/upload'"
          v-model:file-list="imageList"
          list-type="picture-card"
          :on-success="handleUploadSuccess"
          :on-remove="handleRemove"
          :on-preview="handlePreview"
          accept="image/*"
        >
          <div style="font-size:28px;color:#8c939d;line-height:1">+
          </div>
          </el-upload>
          <div style="font-size:12px;color:#94a3b8;margin-top:4px">可传多张 · 点图片预览 · 点右上角 × 删除</div>
          </el-form-item>

      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="warning" @click="submitForm(true)">保存草稿</el-button>
        <el-button type="primary" @click="submitForm(false)">确定</el-button>
      </template>
    </el-dialog>
    <el-dialog v-model="reportVisible" title="举报商品" width="480px">
      <el-form :model="reportForm" label-width="76px">
        <el-form-item label="商品">
          <span>{{ reportForm.goodsTitle }}</span>
        </el-form-item>
        <el-form-item label="举报理由">
          <el-input v-model="reportForm.reason" type="textarea" :rows="4" placeholder="请填写举报理由，如：虚假信息、违规商品等" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reportVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReport">提交举报</el-button>
      </template>
    </el-dialog>
        <el-dialog v-model="previewVisible" title="图片预览" width="600px">
      <img :src="previewUrl" style="width:100%;max-height:70vh;object-fit:contain" />
    </el-dialog>

    <ReviewDialog v-model="reviewDialogVisible" :user-id="reviewUserId" :user-name="reviewUserName" :credit-score="reviewCreditScore" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../utils/request'
import { creditOf, creditColor, fetchCredits } from '../../utils/credit'
import ReviewDialog from '../../components/ReviewDialog.vue'
import SafeImage from '../../components/SafeImage.vue'

const goods = ref([])
const favoriteIds = ref(new Set())   // 当前用户已收藏的商品 id 集合
const reportVisible = ref(false)
const reportForm = ref({ goodsId: null, goodsTitle: '', reason: '' })
const loading = ref(false)
const currentPage = ref(1)   // 当前页，从 1 开始
const pageSize = ref(5)      // 每页条数
const total = ref(0)         // 商品总条数
const keyword = ref('')
const category = ref('')
const statusFilter = ref('')   // 状态筛选，草稿箱=草稿
const categories = ['数码产品', '图书教材', '生活用品', '服装鞋帽', '运动健身', '其他']
const dialogVisible = ref(false)
const editMode = ref(false)
const form = ref({ id: null, title: '', category: '', price: 0, sellerId: null, sellerName: '', description: '' ,imageUrl: ''})
const imageList = ref([])          // 上传组件的文件列表
const previewVisible = ref(false)  // 预览弹窗开关
const previewUrl = ref('')         // 预览的大图地址
const reviewDialogVisible = ref(false)
const reviewUserId = ref(null)
const reviewUserName = ref('')
const reviewCreditScore = ref(null)

// 点击卖家名称查看其收到的评价
const openSellerReviews = (row) => {
  reviewUserId.value = row.sellerId
  reviewUserName.value = row.sellerName || '未知'
  reviewCreditScore.value = creditOf(row.sellerId)
  reviewDialogVisible.value = true
}
const isAdmin = (localStorage.getItem('role') || 'USER') === 'ADMIN'
const currentUserId = Number(localStorage.getItem('userId'))
const currentUserName = localStorage.getItem('username') || ''
const currentRole = localStorage.getItem('role') || 'USER'
// 写操作统一带上身份参数，供后端做归属校验
const manageScope = { userId: currentUserId, role: currentRole }
// 只有管理员，或商品的发布者本人，才能编辑/下架/删除/提交审核
const canManage = (row) => isAdmin || (currentUserId != null && row.sellerId === currentUserId)

const statusTag = (status) => ({
  '在售': 'success', '待审核': 'warning', '审核未通过': 'danger',
  '已下架': 'info', '已售出': 'info', '草稿': 'info'
}[status] || 'info')

const loadGoods = async () => {
  loading.value = true
  try {
    const res = await request.get('/goods/page', {
      params: {
        page: currentPage.value,
        size: pageSize.value,
        keyword: keyword.value,
        category: category.value,
        status: statusFilter.value,
        userId: currentUserId,
        userName: currentUserName,
        role: currentRole
      }
    })
    goods.value = res.data
    total.value = res.total
    await fetchCredits(goods.value.map(g => g.sellerId))
    await loadFavoriteIds()
  } finally {
    loading.value = false
  }
}

const resetFilter = () => {
  keyword.value = ''
  category.value = ''
  statusFilter.value = ''
  currentPage.value = 1
  loadGoods()
}

// 每页条数变化：回到第 1 页
const handleSizeChange = () => {
  currentPage.value = 1
  loadGoods()
}

const handleSearch = () => {
  currentPage.value = 1
  loadGoods()
}



const openAdd = () => {
  editMode.value = false
  // 卖家信息取当前登录用户，不再手填，避免冒充他人发布
  form.value = { id: null, title: '', category: '', price: 0, sellerId: currentUserId, sellerName: currentUserName, description: '', imageUrl: '' }
  dialogVisible.value = true
  imageList.value = []
}


const openEdit = (row) => {
  editMode.value = true
  form.value = {
    id: row.id, title: row.title, category: row.category, price: row.price,
    sellerId: row.sellerId, sellerName: row.sellerName, description: row.description,
    imageUrl: row.imageUrl
  }
  imageList.value = row.imageUrl
    ? row.imageUrl.split(',').map((url, i) => ({ name: `图${i + 1}`, url }))
    : []
  dialogVisible.value = true
}

const submitForm = async (isDraft = false) => {
  if (!form.value.title) {
    ElMessage.warning('请输入商品名称')
    return
  }

  const payload = { ...form.value }
  if (isDraft) {
    payload.status = '草稿'
  }
  let res
  if (editMode.value) {
    res = await request.put(`/goods/${form.value.id}`, payload, { params: manageScope })
  } else {
    res = await request.post('/goods', payload)
  }
  if (res && res.code !== 200) {
    ElMessage.error(res.message || (editMode.value ? '修改失败' : '发布失败'))
    return
  }
  ElMessage.success(editMode.value ? '修改成功' : (isDraft ? '草稿已保存' : '发布成功，已进入审核，请等待管理员审核'))
  dialogVisible.value = false
  loadGoods()
}

// 草稿/审核未通过：提交审核
const submitDraft = async (row) => {
  const res = await request.patch(`/goods/${row.id}/submit`, null, { params: manageScope })
  if (res && res.code !== 200) {
    ElMessage.error(res.message || '提交失败')
    return
  }
  ElMessage.success('已提交审核，请等待管理员审核')
  loadGoods()
}

// 管理员审核：通过 / 驳回
const auditGoods = async (row, approve) => {
  let reason = ''
  if (!approve) {
    try {
      const { value } = await ElMessageBox.prompt('请输入驳回原因（选填）', '驳回商品', {
        confirmButtonText: '确认驳回',
        cancelButtonText: '取消',
        inputPlaceholder: '例如：商品信息不完整、图片不清晰等'
      })
      reason = value || ''
    } catch {
      return   // 用户取消
    }
  }
  const res = await request.patch(`/goods/${row.id}/audit`, null, {
    params: { approve, reason, role: 'ADMIN', auditorName: localStorage.getItem('username') || '管理员' }
  })
  if (res && res.code !== 200) {
    ElMessage.error(res.message || '审核失败')
    return
  }
  ElMessage.success(res.message || (approve ? '审核通过' : '已驳回'))
  loadGoods()
}

const toggleStatus = async (row) => {
  const next = row.status === '在售' ? '已下架' : '在售'
  const res = await request.patch(`/goods/${row.id}/status`, null, { params: { status: next, ...manageScope } })
  if (res && res.code !== 200) {
    ElMessage.error(res.message || '操作失败')
    return
  }
  ElMessage.success(`已${next === '在售' ? '上架' : '下架'}`)
  loadGoods()
}


// 加载"我已收藏"的商品 id，用来把按钮显示成"已收藏"
const loadFavoriteIds = async () => {
  const uid = localStorage.getItem('userId')
  if (!uid) return
  const list = await request.get(`/favorite/user/${uid}`)
  favoriteIds.value = new Set(list.map(f => f.goodsId))
}

// 点收藏 / 取消收藏
const toggleFavorite = async (row) => {
  const uid = localStorage.getItem('userId')
  const uname = localStorage.getItem('username')
  if (!uid) { ElMessage.warning('请先登录'); return }
  if (favoriteIds.value.has(row.id)) {
    await request.delete(`/favorite/${uid}/${row.id}`)
    favoriteIds.value.delete(row.id)
    favoriteIds.value = new Set(favoriteIds.value)   // 触发界面刷新
    ElMessage.success('已取消收藏')
  } else {
    const res = await request.post('/favorite', {
      userId: Number(uid), userName: uname, goodsId: row.id
    })
    if (res.code === 200) {
      favoriteIds.value.add(row.id)
      favoriteIds.value = new Set(favoriteIds.value)
      ElMessage.success('收藏成功')
    } else {
      ElMessage.error(res.message || '收藏失败')
    }
  }
}

// 打开举报弹窗
const openReport = (row) => {
  const uid = localStorage.getItem('userId')
  if (!uid) { ElMessage.warning('请先登录'); return }
  reportForm.value = { goodsId: row.id, goodsTitle: row.title, reason: '' }
  reportVisible.value = true
}

// 提交举报
const submitReport = async () => {
  if (!reportForm.value.reason.trim()) {
    ElMessage.warning('请填写举报理由')
    return
  }
  const uid = localStorage.getItem('userId')
  const uname = localStorage.getItem('username')
  const res = await request.post('/report', {
    goodsId: reportForm.value.goodsId,
    reporterId: Number(uid),
    reporterName: uname,
    reason: reportForm.value.reason
  })
  if (res.code === 200) {
    ElMessage.success('举报已提交')
    reportVisible.value = false
  } else {
    ElMessage.error(res.message || '举报失败')
  }
}

const buyGoods = async (row) => {
  const userId = localStorage.getItem('userId')
  const username = localStorage.getItem('username')
  if (!userId) {
    ElMessage.warning('请先登录')
    return
  }
  if (row.status !== '在售') {
    ElMessage.warning('该商品已下架或已售出，无法下单')
    return
  }
  if (canManage(row)) {
    ElMessage.warning('不能购买自己发布的商品')
    return
  }
  await ElMessageBox.confirm(`确定购买「${row.title}」吗？`, '提示', { type: 'info' })
  const res = await request.post('/order', {
    goodsId: row.id,
    buyerId: Number(userId),
    buyerName: username
  })
  if (res.code === 200) {
    ElMessage.success('下单成功，请到订单管理查看')
    loadGoods()
  } else {
    ElMessage.error(res.message || '下单失败')
  }
}

const remove = async (row) => {
  await ElMessageBox.confirm('确定删除该商品？', '提示', { type: 'warning' })
  const res = await request.delete(`/goods/${row.id}`, { params: manageScope })
  if (res && res.code !== 200) {
    ElMessage.error(res.message || '删除失败')
    return
  }
  ElMessage.success('删除成功')
  loadGoods()
}

onMounted(loadGoods)
// 把文件列表同步到 form.imageUrl（多张用逗号拼接）
const syncImageUrl = () => {
  form.value.imageUrl = imageList.value
    .filter(f => f.url)
    .map(f => f.url)
    .join(',')
}

// 上传成功：给当前文件挂上 url，再同步
const handleUploadSuccess = (response, uploadFile) => {
  if (response.code === 200) {
    uploadFile.url = response.url
    syncImageUrl()
    ElMessage.success('图片上传成功')
  } else {
    ElMessage.error(response.message || '上传失败')
  }
}

// 删除图片后同步
const handleRemove = () => {
  syncImageUrl()
}

// 点击缩略图预览大图
const handlePreview = (uploadFile) => {
  previewUrl.value = uploadFile.url
  previewVisible.value = true
}


</script>
