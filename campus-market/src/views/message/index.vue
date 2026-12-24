<template>
  <div>
    <el-card>
      <template #header>
                <div style="display:flex;justify-content:space-between;align-items:center">
          <span style="font-weight:600">留言咨询管理</span>
          <el-button type="primary" @click="openAdd">发表留言</el-button>
        </div>

      </template>

      <el-table :data="messages" style="width:100%" v-loading="loading">
        <el-table-column prop="id" label="编号" width="80" />
        <el-table-column prop="goodsTitle" label="商品" />
        <el-table-column prop="fromUserName" label="提问人" width="120" />
        <el-table-column prop="content" label="留言内容" show-overflow-tooltip />
        <el-table-column prop="reply" label="卖家回复" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.reply">{{ row.reply }}</span>
            <el-tag v-else type="warning" size="small">待回复</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="时间" width="170" />
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button v-if="isAdmin || isSeller(row)" type="primary" link size="small" @click="openReply(row)">回复</el-button>
            <el-button v-if="isAdmin || isAsker(row) || isSeller(row)" type="danger" link size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="replyVisible" title="回复留言" width="500px">
      <div style="margin-bottom:12px;color:#606266">留言内容：{{ current.content }}</div>
      <el-input v-model="replyText" type="textarea" :rows="4" placeholder="请输入回复内容" />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReply">确定回复</el-button>
      </template>
    </el-dialog>
        <el-dialog v-model="addVisible" title="发表留言" width="500px">
      <el-form :model="addForm" label-width="80px">
        <el-form-item label="商品">
          <el-select v-model="addForm.goodsId" placeholder="请选择商品" style="width:100%">
            <el-option v-for="g in goodsList" :key="g.id" :label="g.title" :value="g.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="留言内容">
          <el-input v-model="addForm.content" type="textarea" :rows="4" placeholder="想问卖家什么问题？" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="primary" @click="submitAdd">确定发表</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../utils/request'

const uidRaw = localStorage.getItem('userId')
const currentUserId = uidRaw ? Number(uidRaw) : null
const currentUserName = localStorage.getItem('username') || ''
const currentRole = localStorage.getItem('role') || 'USER'
const isAdmin = currentRole === 'ADMIN'
const msgScope = { userId: currentUserId, userName: currentUserName, role: currentRole }

// 身份比对：ID 相同，且昵称都非空时必须一致（兼容历史无昵称数据）
const sameUser = (id, name, rowId, rowName) => {
  if (id == null || rowId == null || id !== rowId) return false
  if (!name || !rowName) return true
  return name === rowName
}
// 我是提问人 / 我是这条留言对应商品的卖家
const isAsker = (row) => sameUser(currentUserId, currentUserName, row.fromUserId, row.fromUserName)
const isSeller = (row) => sameUser(currentUserId, currentUserName, row.toUserId, row.toUserName)

const messages = ref([])
const addVisible = ref(false)
const addForm = ref({ goodsId: null, content: '' })
const goodsList = ref([])

const loadGoodsList = async () => {
  goodsList.value = await request.get('/goods')
}

const openAdd = () => {
  if (!localStorage.getItem('userId')) {
    ElMessage.warning('请先登录')
    return
  }
  addForm.value = { goodsId: null, content: '' }
  addVisible.value = true
}

const submitAdd = async () => {
  if (!addForm.value.goodsId) {
    ElMessage.warning('请选择商品')
    return
  }
  if (!addForm.value.content) {
    ElMessage.warning('请输入留言内容')
    return
  }
  const res = await request.post('/message', {
    goodsId: addForm.value.goodsId,
    fromUserId: Number(localStorage.getItem('userId')),
    fromUserName: localStorage.getItem('username'),
    content: addForm.value.content
  })
  if (res && res.code !== 200) {
    ElMessage.error(res.message || '留言失败')
    return
  }
  ElMessage.success('留言成功')
  addVisible.value = false
  loadMessages()
}

const loading = ref(false)
const replyVisible = ref(false)
const current = ref({})
const replyText = ref('')

const loadMessages = async () => {
  loading.value = true
  try {
    messages.value = await request.get('/message', { params: msgScope })
  } finally {
    loading.value = false
  }
}

const openReply = (row) => {
  current.value = row
  replyText.value = row.reply || ''
  replyVisible.value = true
}

const submitReply = async () => {
  if (!replyText.value) {
    ElMessage.warning('请输入回复内容')
    return
  }
  const res = await request.patch(`/message/${current.value.id}/reply`, null, { params: { reply: replyText.value, ...msgScope } })
  if (res && res.code !== 200) {
    ElMessage.error(res.message || '回复失败')
    return
  }
  ElMessage.success('回复成功')
  replyVisible.value = false
  loadMessages()
}

const remove = async (row) => {
  await ElMessageBox.confirm('确定删除该留言？', '提示', { type: 'warning' })
  const res = await request.delete(`/message/${row.id}`, { params: msgScope })
  if (res && res.code !== 200) {
    ElMessage.error(res.message || '删除失败')
    return
  }
  ElMessage.success('删除成功')
  loadMessages()
}

onMounted(() => {
  loadMessages()
  loadGoodsList()
})

</script>
