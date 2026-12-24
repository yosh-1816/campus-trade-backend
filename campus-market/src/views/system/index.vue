<template>
  <div>
    <el-card>
      <template #header>
        <div style="display:flex;justify-content:space-between;align-items:center">
          <span style="font-weight:600">操作日志</span>
          <el-button type="primary" size="small" @click="openAdd">手动记录一条</el-button>
        </div>
      </template>

      <el-table :data="logs" style="width:100%" v-loading="loading">
        <el-table-column prop="id" label="编号" width="90" />
        <el-table-column prop="username" label="操作人" width="130" />
        <el-table-column prop="operation" label="操作" width="150" />
        <el-table-column prop="detail" label="详情" show-overflow-tooltip />
        <el-table-column prop="createTime" label="时间" width="180" />
      </el-table>
    </el-card>

    <el-dialog v-model="addVisible" title="记录操作" width="500px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="操作人">
          <el-input v-model="form.username" />
        </el-form-item>
        <el-form-item label="操作">
          <el-input v-model="form.operation" placeholder="如：发布商品" />
        </el-form-item>
        <el-form-item label="详情">
          <el-input v-model="form.detail" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="primary" @click="submitAdd">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../../utils/request'

const logs = ref([])
const loading = ref(false)
const addVisible = ref(false)
const form = ref({ username: '', operation: '', detail: '' })

const loadLogs = async () => {
  loading.value = true
  try {
    logs.value = await request.get('/system/logs')
  } finally {
    loading.value = false
  }
}

const openAdd = () => {
  form.value = { username: localStorage.getItem('username') || '', operation: '', detail: '' }
  addVisible.value = true
}

const submitAdd = async () => {
  await request.post('/system/log', {
    username: form.value.username,
    operation: form.value.operation,
    detail: form.value.detail
  })
  ElMessage.success('记录成功')
  addVisible.value = false
  loadLogs()
}

onMounted(loadLogs)
</script>
