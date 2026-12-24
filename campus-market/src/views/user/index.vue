<template>
  <div>
    <el-card>
      <template #header>
        <span style="font-weight:600">用户与权限管理</span>
      </template>

      <el-table :data="users" style="width:100%" v-loading="loading">
        <el-table-column prop="id" label="编号" width="90" />
        <el-table-column prop="username" label="用户名" />
        <el-table-column prop="role" label="角色" width="120">
          <template #default="{ row }">
            <el-tag :type="row.role === 'ADMIN' ? 'danger' : 'info'">{{ row.role || 'USER' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="信用分" width="110">
          <template #default="{ row }">
            <el-tag :type="(row.creditScore ?? 5) >= 4 ? 'success' : (row.creditScore ?? 5) >= 3 ? 'warning' : 'danger'">
              ★ {{ row.creditScore ?? 5 }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="账号状态" width="110">
          <template #default="{ row }">
            <el-tooltip :content="row.freezeReason ? '冻结原因：' + row.freezeReason : ''" :disabled="!row.freezeReason" placement="top">
              <el-tag :type="row.frozen ? 'danger' : 'success'">{{ row.frozen ? '已冻结' : '正常' }}</el-tag>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="470">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="openPosts(row)">发布记录</el-button>
            <el-button type="warning" link size="small" @click="openReviews(row)">查看评价</el-button>
            <el-button v-if="row.role !== 'ADMIN'" :type="row.frozen ? 'success' : 'danger'" link size="small" @click="toggleFreeze(row)">
              {{ row.frozen ? '解冻' : '冻结' }}
            </el-button>
            <el-button type="primary" link size="small" @click="openEdit(row)">编辑角色</el-button>
            <el-button type="danger" link size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="editVisible" title="编辑用户" width="500px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="用户名">
          <el-input v-model="form.username" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.role" style="width:100%">
            <el-option label="普通用户 USER" value="USER" />
            <el-option label="管理员 ADMIN" value="ADMIN" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 用户发布记录 -->
    <el-dialog v-model="postsVisible" :title="postsUser + ' 的发布记录'" width="820px">
      <el-table :data="posts" v-loading="postsLoading" max-height="480" style="width:100%">
        <el-table-column prop="id" label="编号" width="80" />
        <el-table-column prop="title" label="商品标题" min-width="180" show-overflow-tooltip />
        <el-table-column label="价格" width="100">
          <template #default="{ row }">¥{{ row.price }}</template>
        </el-table-column>
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="postTag(row.status)" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="发布时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
      </el-table>
      <div style="margin-top:12px;color:#94a3b8;font-size:13px">共 {{ posts.length }} 条发布记录</div>
      <template #footer>
        <el-button @click="postsVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <ReviewDialog v-model="reviewsVisible" :user-id="reviewsUserId" :user-name="reviewsUser" :credit-score="reviewsUserScore" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../utils/request'
import ReviewDialog from '../../components/ReviewDialog.vue'

const users = ref([])
const loading = ref(false)
const editVisible = ref(false)
const form = ref({ id: null, username: '', password: '', role: 'USER' })
const postsVisible = ref(false)
const postsLoading = ref(false)
const posts = ref([])
const postsUser = ref('')
const reviewsVisible = ref(false)
const reviewsUser = ref('')
const reviewsUserId = ref(null)
const reviewsUserScore = ref(null)

const postTag = (status) => ({
  '在售': 'success', '待审核': 'warning', '审核未通过': 'danger',
  '已下架': 'info', '已售出': 'info', '草稿': 'info'
}[status] || 'info')

const formatTime = (t) => t ? String(t).replace('T', ' ').slice(0, 16) : '-'

// 冻结 / 解冻账号
const toggleFreeze = async (row) => {
  try {
    let reason = ''
    if (row.frozen) {
      await ElMessageBox.confirm(`确定解冻账号「${row.username}」？解冻后用户可重新登录，商品需重新上架。`, '解冻账号', { type: 'warning' })
    } else {
      const { value } = await ElMessageBox.prompt(`确定冻结账号「${row.username}」？冻结后该用户无法登录、下单、留言或发布商品，在售商品会自动下架。`, '冻结账号', {
        type: 'warning',
        inputPlaceholder: '请输入冻结原因，如：发布违规商品',
        inputValidator: v => !!v?.trim() || '请填写冻结原因'
      })
      reason = value
    }
    const res = await request.patch(`/user/${row.id}/freeze`, null, {
      params: { frozen: !row.frozen, reason, role: 'ADMIN' }
    })
    if (res && res.code !== 200) {
      ElMessage.error(res.message || '操作失败')
      return
    }
    ElMessage.success(res.message || '操作成功')
    loadUsers()
  } catch (e) {
    // 用户取消弹窗，不作处理
  }
}

// 查看用户发布记录
const openPosts = async (row) => {
  postsUser.value = row.username
  posts.value = []
  postsVisible.value = true
  postsLoading.value = true
  try {
    const res = await request.get(`/user/${row.id}/posts`, { params: { role: 'ADMIN' } })
    if (res && res.code !== 200) {
      ElMessage.error(res.message || '加载发布记录失败')
      return
    }
    posts.value = res.data || []
  } finally {
    postsLoading.value = false
  }
}

// 查看用户收到的评价（弹窗组件内部负责加载数据）
const openReviews = (row) => {
  reviewsUser.value = row.username
  reviewsUserId.value = row.id
  reviewsUserScore.value = row.creditScore ?? 5
  reviewsVisible.value = true
}

const loadUsers = async () => {
  loading.value = true
  try {
    users.value = await request.get('/user/list')
  } finally {
    loading.value = false
  }
}

const openEdit = (row) => {
  form.value = {
    id: row.id,
    username: row.username,
    password: row.password,
    role: row.role || 'USER'
  }
  editVisible.value = true
}

const submitEdit = async () => {
  await request.put(`/user/${form.value.id}`, {
    username: form.value.username,
    password: form.value.password,
    role: form.value.role
  })
  ElMessage.success('修改成功')
  editVisible.value = false
  loadUsers()
}

const remove = async (row) => {
  await ElMessageBox.confirm('确定删除该用户？', '提示', { type: 'warning' })
  await request.delete(`/user/${row.id}`)
  ElMessage.success('删除成功')
  loadUsers()
}

onMounted(loadUsers)
</script>
