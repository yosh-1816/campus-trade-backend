<template>
  <div>
    <el-card>
      <template #header>
        <div style="display:flex;justify-content:space-between;align-items:center">
          <span style="font-weight:600">举报管理</span>
          <el-select v-model="status" placeholder="全部状态" clearable style="width:140px" @change="load">
            <el-option label="待处理" value="待处理" />
            <el-option label="已处理" value="已处理" />
          </el-select>
        </div>
      </template>
      <el-table :data="list" style="width:100%" v-loading="loading">
        <el-table-column prop="id" label="编号" width="80" />
        <el-table-column prop="goodsTitle" label="商品" />
        <el-table-column prop="reporterName" label="举报人" width="120" />
        <el-table-column prop="reason" label="举报理由" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === '待处理' ? 'danger' : 'info'">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="举报时间" width="170" />
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button v-if="row.status === '待处理'" type="success" link size="small" @click="handle(row)">处理</el-button>
            <el-button type="warning" link size="small" @click="offline(row)">下架商品</el-button>
            <el-button type="danger" link size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && list.length === 0" description="暂无举报记录" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../utils/request'

const list = ref([])
const loading = ref(false)
const status = ref('')

const load = async () => {
  loading.value = true
  try {
    const url = status.value ? `/report/status/${status.value}` : '/report'
    const res = await request.get(url, { params: { role: 'ADMIN' } })
    if (res && res.code !== 200) {
      ElMessage.error(res.message || '加载举报记录失败')
      list.value = []
      return
    }
    list.value = Array.isArray(res) ? res : (res.data || [])
  } finally {
    loading.value = false
  }
}

const handle = async (row) => {
  const { value } = await ElMessageBox.prompt('请输入处理结果', '处理举报', {
    inputPlaceholder: '例如：已核实，商品已下架'
  })
  const res = await request.patch(`/report/${row.id}/handle`, null, { params: { result: value, role: 'ADMIN' } })
  if (res.code === 200) {
    ElMessage.success('处理成功')
    load()
  } else {
    ElMessage.error(res.message || '处理失败')
  }
}

const offline = async (row) => {
  await ElMessageBox.confirm(
    `确定下架商品「${row.goodsTitle}」吗？下架后买家将无法再看到或购买，同时该举报会标记为已处理。`,
    '下架商品',
    { type: 'warning', confirmButtonText: '确定下架', cancelButtonText: '取消' }
  )
  const res = await request.patch(`/report/${row.id}/offline`)
  if (res.code === 200) {
    ElMessage.success(res.message || '商品已下架')
    load()
  } else {
    ElMessage.error(res.message || '下架失败')
  }
}

const remove = async (row) => {
  await ElMessageBox.confirm('确定删除这条举报记录？', '提示', { type: 'warning' })
  const res = await request.delete(`/report/${row.id}`, { params: { role: 'ADMIN' } })
  if (res.code === 200) {
    ElMessage.success('删除成功')
    load()
  } else {
    ElMessage.error(res.message || '删除失败')
  }
}

onMounted(load)
</script>
