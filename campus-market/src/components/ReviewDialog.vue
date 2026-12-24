<template>
  <el-dialog v-model="visible" :title="title" width="860px" @closed="onClosed">
    <div v-if="!loading" style="margin-bottom:12px">
      <el-tag size="large" :type="scoreTag(score)">
        ★ {{ score }} 综合信用分
      </el-tag>
      <span style="margin-left:12px;color:#94a3b8;font-size:13px">共 {{ reviews.length }} 条评价</span>
    </div>
    <el-table :data="reviews" v-loading="loading" max-height="480" style="width:100%">
      <el-table-column label="评价人" width="130">
        <template #default="{ row }">{{ row.fromUserName || ('用户' + row.fromUserId) }}</template>
      </el-table-column>
      <el-table-column label="评分" width="120">
        <template #default="{ row }">
          <el-rate :model-value="row.rating" disabled size="small" />
        </template>
      </el-table-column>
      <el-table-column label="评价内容" min-width="220" show-overflow-tooltip>
        <template #default="{ row }">{{ row.comment || '（未填写评价内容）' }}</template>
      </el-table-column>
      <el-table-column prop="goodsTitle" label="相关商品" min-width="160" show-overflow-tooltip />
      <el-table-column label="评价类型" width="130">
        <template #default="{ row }">
          <el-tag size="small" :type="row.type === 'buyerToSeller' ? 'success' : 'info'">
            {{ typeLabel(row.type) }}
          </el-tag>
      </template>
      </el-table-column>
      <el-table-column label="评价时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && reviews.length === 0" description="该用户还没有收到评价" />
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import request from '../utils/request'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  userId: { type: [Number, String], default: null },
  userName: { type: String, default: '' },
  creditScore: { type: [Number, String], default: null }
})
const emit = defineEmits(['update:modelValue'])

const visible = ref(props.modelValue)
watch(() => props.modelValue, v => { visible.value = v })
watch(visible, v => { emit('update:modelValue', v) })

const loading = ref(false)
const reviews = ref([])
const score = ref(5)

const typeLabel = (t) => t === 'buyerToSeller' ? '买家评卖家' : t === 'sellerToBuyer' ? '卖家评买家' : (t || '-')
const scoreTag = (s) => (s ?? 5) >= 4 ? 'success' : (s ?? 5) >= 3 ? 'warning' : 'danger'
const formatTime = (t) => t ? String(t).replace('T', ' ').slice(0, 16) : '-'

// 用户点击「查看评价」时由父组件设置 modelValue=true、userId/userName，这里加载数据
watch(() => props.modelValue, (v) => { if (v) loadReviews() })

const loadReviews = async () => {
  if (props.userId == null || props.userId === '') {
    reviews.value = []
    score.value = props.creditScore ?? 5
    return
  }
  loading.value = true
  score.value = props.creditScore ?? 5
  reviews.value = []
  try {
    const res = await request.get(`/review/user/${props.userId}`)
    reviews.value = Array.isArray(res) ? res : (res?.data || [])
    const rated = reviews.value.filter(r => r.rating != null)
    if (rated.length) {
      score.value = Math.round((rated.reduce((s, r) => s + r.rating, 0) / rated.length) * 10) / 10
    }
  } catch (e) {
    reviews.value = []
  } finally {
    loading.value = false
  }
}

const onClosed = () => { reviews.value = [] }
</script>
