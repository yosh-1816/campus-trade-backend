<template>
  <el-row v-if="isAdmin" :gutter="20" style="margin-top:20px">
    <el-col :span="12">
      <el-card class="panel-card">
        <template #header>
          <div class="header-title"><span class="title-bar"></span>商品分类占比</div>
        </template>
        <div ref="pieRef" class="chart"></div>
      </el-card>
    </el-col>
    <el-col :span="12">
      <el-card class="panel-card">
        <template #header>
          <div class="header-title"><span class="title-bar"></span>订单状态分布</div>
        </template>
        <div ref="barRef" class="chart"></div>
      </el-card>
    </el-col>
  </el-row>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import * as echarts from 'echarts'
import request from '../utils/request'

const pieRef = ref(null)
const barRef = ref(null)
let pieChart = null
let barChart = null

// 分类占比 / 订单状态分布属于全站统计，仅管理员可见
const isAdmin = (localStorage.getItem('role') || 'USER') === 'ADMIN'

onMounted(async () => {
  if (!isAdmin) return
  // 订单查询必须带 userName：后端按「ID + 用户名」双重校验归属，
  // 缺少 userName 会把老数据或同名 ID 复用的订单全部过滤掉，导致图表空白。
  const orderScope = {
    userId: Number(localStorage.getItem('userId')),
    userName: localStorage.getItem('username') || '',
    role: 'ADMIN'
  }
  const [goods, orders] = await Promise.all([
    request.get('/goods', { params: { role: 'ADMIN' } }),
    request.get('/order', { params: orderScope })
  ])

  // 饼图：按分类统计商品数
  const categoryMap = {}
  goods.forEach(g => {
    const c = g.category || '其他'
    categoryMap[c] = (categoryMap[c] || 0) + 1
  })
  const pieData = Object.keys(categoryMap).map(name => ({
    name, value: categoryMap[name]
  }))

  pieChart = echarts.init(pieRef.value)
  pieChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} 件 ({d}%)' },
    legend: { bottom: 0, left: 'center', itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 11 } },
    color: ['#ffc107', '#ffc02f', '#ffbf2f', '#e5a800', '#ffdd80', '#d99500'],
    series: [{
      type: 'pie',
      radius: ['42%', '68%'],
      center: ['50%', '44%'],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: '#fff', borderWidth: 2, borderRadius: 4 },
      label: { show: false },
      emphasis: { label: { show: true, fontSize: 14, fontWeight: 'bold' } },
      data: pieData
    }]
  })

  // 柱状图：按状态统计订单数
  const statuses = ['待付款', '已付款', '待收货', '已完成', '待退款', '已退款', '已取消']
  const barData = statuses.map(s => orders.filter(o => o.status === s).length)
  const hasOrder = orders.some(o => statuses.includes(o.status))

  barChart = echarts.init(barRef.value)
  barChart.setOption({
    title: hasOrder ? undefined : {
      text: '暂无订单数据',
      left: 'center', top: 'middle',
      textStyle: { color: '#94a3b8', fontSize: 13, fontWeight: 'normal' }
    },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 40, right: 20, top: 30, bottom: 30 },
    xAxis: {
      type: 'category',
      data: statuses,
      axisLabel: { fontSize: 11, color: '#64748b' },
      axisLine: { lineStyle: { color: '#e2e8f0' } }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { fontSize: 11, color: '#94a3b8' },
      splitLine: { lineStyle: { color: '#fffdf5' } }
    },
    series: [{
      type: 'bar',
      data: barData,
      barWidth: '45%',
      itemStyle: {
        borderRadius: [6, 6, 0, 0],
        color: {
          type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [
            { offset: 0, color: '#ffc107' },
            { offset: 1, color: '#ffdd80' }
          ]
        }
      }
    }]
  })

  window.addEventListener('resize', handleResize)
})

const handleResize = () => {
  pieChart?.resize()
  barChart?.resize()
}

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  pieChart?.dispose()
  barChart?.dispose()
})
</script>

<style scoped>
.chart { width: 100%; height: 280px; }
</style>
