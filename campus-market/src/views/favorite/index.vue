<template>
  <div>
    <el-card>
      <template #header>
        <span style="font-weight:600">我的收藏</span>
      </template>
      <el-table :data="list" style="width:100%" v-loading="loading">
        <el-table-column label="商品图片" width="100">
          <template #default="{ row }">
            <SafeImage v-if="coverOf(row)" :src="row.goodsImage" :preview="false" width="44px" height="44px" radius="6px" />
            <span v-else style="color:#cbd5e1">无图</span>
          </template>
        </el-table-column>
        <el-table-column prop="goodsTitle" label="商品名称" />
        <el-table-column prop="userName" label="收藏人" width="140" />
        <el-table-column prop="createTime" label="收藏时间" width="180" />
        <el-table-column label="操作" width="200">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="buy(row)">去购买</el-button>
            <el-button type="danger" link size="small" @click="remove(row)">取消收藏</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && list.length === 0" description="还没有收藏任何商品" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../utils/request'
import SafeImage from '../../components/SafeImage.vue'

const router = useRouter()
const list = ref([])
const loading = ref(false)

// 判断是否配图（兜底展示交给 SafeImage）
const coverOf = (row) => (row.goodsImage || '').split(',').map(u => u.trim()).filter(Boolean)[0] || ''

// 从收藏直接下单，成功后跳订单页自动弹收银台
const buy = async (row) => {
  const uid = localStorage.getItem('userId')
  const username = localStorage.getItem('username')
  if (!uid) {
    ElMessage.warning('请先登录')
    return
  }
  try {
    await ElMessageBox.confirm(`确定购买「${row.goodsTitle}」吗？`, '提示', { type: 'info' })
  } catch {
    return
  }
  const res = await request.post('/order', {
    goodsId: row.goodsId,
    buyerId: Number(uid),
    buyerName: username
  })
  if (res.code === 200) {
    ElMessage.success('下单成功，请完成支付')
    router.push({ path: '/order', query: { pay: res.data.id } })
  } else {
    ElMessage.error(res.message || '下单失败')
  }
}

const load = async () => {
  const uid = localStorage.getItem('userId')
  if (!uid) return
  loading.value = true
  const res = await request.get(`/favorite/user/${uid}`)
  list.value = res
  loading.value = false
}

const remove = async (row) => {
  const uid = localStorage.getItem('userId')
  await ElMessageBox.confirm(`取消收藏「${row.goodsTitle}」吗？`, '提示', { type: 'warning' })
  const res = await request.delete(`/favorite/${uid}/${row.goodsId}`)
  if (res.code === 200) {
    ElMessage.success('已取消收藏')
    load()
  }
}

onMounted(load)
</script>
