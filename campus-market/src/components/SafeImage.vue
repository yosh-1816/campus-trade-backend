<template>
  <!--
    安全图片组件：解决答辩现场图片加载不稳定导致的破图问题。
    - 传入逗号拼接的多图 URL，某张加载失败时自动切换到下一张
    - 全部失败时显示内联 SVG 占位图（data URI，不依赖任何网络/文件，绝不破图）
    -  preview 开启时保留 el-image 的大图预览能力
  -->
  <el-image
    v-if="preview"
    :src="currentSrc"
    :preview-src-list="previewList"
    :initial-index="initialIndex != null ? initialIndex : currentIndex"
    :fit="fit"
    preview-teleported
    :style="imgStyle"
    @error="onError"
  >
    <template #error>
      <img :src="PLACEHOLDER" :style="placeholderStyle" alt="暂无图片" />
    </template>
  </el-image>
  <div v-else :style="wrapperStyle">
    <img
      :src="currentSrc"
      :style="imgStyle"
      @error="onError"
      @load="onLoad"
      alt=""
    />
    <img v-if="failed" :src="PLACEHOLDER" :style="placeholderStyle" alt="暂无图片" />
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'

const props = defineProps({
  // 图片地址：单张 URL，或逗号拼接的多张
  src: { type: String, default: '' },
  // 是否开启点击预览大图
  preview: { type: Boolean, default: true },
  // 可选的整组预览列表（逗号拼接或数组）；不传则用自身 src
  previewSrcList: { type: [String, Array], default: '' },
  // 预览起始下标
  initialIndex: { type: Number, default: null },
  // object-fit 取值
  fit: { type: String, default: 'cover' },
  // 尺寸，如 '40px' / '100%'
  width: { type: String, default: '40px' },
  height: { type: String, default: '40px' },
  radius: { type: String, default: '6px' }
})

// 内联 SVG 占位图：灰底 + 图片图标，永不依赖网络
const PLACEHOLDER = 'data:image/svg+xml;charset=UTF-8,' + encodeURIComponent(
  '<svg xmlns="http://www.w3.org/2000/svg" width="120" height="120" viewBox="0 0 120 120">' +
  '<rect width="120" height="120" fill="#f5f7fa"/>' +
  '<g fill="none" stroke="#c0c4cc" stroke-width="4" stroke-linejoin="round">' +
  '<rect x="24" y="30" width="72" height="60" rx="6"/>' +
  '<circle cx="46" cy="50" r="8"/>' +
  '<path d="M30 82 L52 60 L68 74 L82 60 L92 72"/>' +
  '</g></svg>'
)

const normalizeUrls = (v) => {
  if (Array.isArray(v)) return v.filter(Boolean)
  return (v || '').split(',').map(u => u.trim()).filter(Boolean)
}
const validUrls = computed(() => normalizeUrls(props.src))
const previewList = computed(() => {
  const external = normalizeUrls(props.previewSrcList)
  return external.length ? external : validUrls.value
})
const currentIndex = ref(0)
const failed = ref(false) // 非预览模式：当前图是否加载失败

const currentSrc = computed(() => {
  if (validUrls.value.length === 0) return PLACEHOLDER
  return validUrls.value[currentIndex.value] || PLACEHOLDER
})

const imgStyle = computed(() => ({
  width: props.width,
  height: props.height,
  borderRadius: props.radius,
  objectFit: props.fit,
  display: 'block'
}))
const placeholderStyle = computed(() => ({
  width: props.width,
  height: props.height,
  borderRadius: props.radius,
  objectFit: 'cover',
  display: 'block'
}))
const wrapperStyle = computed(() => ({
  width: props.width,
  height: props.height,
  position: 'relative'
}))

// src 变化时重置状态
watch(() => props.src, () => {
  currentIndex.value = 0
  failed.value = false
})

const onError = () => {
  // 还有下一张就切换，否则标记失败显示占位图
  if (currentIndex.value < validUrls.value.length - 1) {
    currentIndex.value += 1
  } else {
    failed.value = true
  }
}
const onLoad = () => { failed.value = false }
</script>
